package dev.orbit.launcher

import android.app.Application
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.orbit.launcher.data.AppInfo
import dev.orbit.launcher.data.DefaultLayout
import dev.orbit.launcher.data.DrawerSort
import dev.orbit.launcher.data.HomeItem
import dev.orbit.launcher.data.HomeLayout
import dev.orbit.launcher.data.LauncherSettings
import dev.orbit.launcher.system.SystemActions
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private data class Cell(val page: Int, val x: Int, val y: Int)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val orbit = application as OrbitApp
    val repo = orbit.apps
    private val store = orbit.store

    val settings: StateFlow<LauncherSettings> =
        store.settings.stateIn(viewModelScope, SharingStarted.Eagerly, LauncherSettings())

    private val launchCounts = store.launchCounts.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    private val rawLayout = store.layout.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** All apps with user-defined labels applied. */
    private val labeledApps: StateFlow<List<AppInfo>> = combine(repo.apps, settings) { apps, s ->
        if (s.customLabels.isEmpty()) apps
        else apps.map { a -> s.customLabels[a.key]?.let { a.copy(label = it) } ?: a }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val appMap: StateFlow<Map<String, AppInfo>> = labeledApps.map { list -> list.associateBy { it.key } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val drawerApps: StateFlow<List<AppInfo>> = combine(labeledApps, settings, launchCounts) { apps, s, counts ->
        val visible = apps.filter { it.key !in s.hiddenApps }
        when (s.drawerSort) {
            DrawerSort.ALPHABETICAL -> visible.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
            DrawerSort.MOST_USED -> visible.sortedWith(
                compareByDescending<AppInfo> { counts[it.key] ?: 0 }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
            )
            DrawerSort.RECENTLY_INSTALLED -> visible.sortedByDescending { it.installTime }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val suggestions: StateFlow<List<AppInfo>> = combine(drawerApps, launchCounts) { apps, counts ->
        apps.filter { (counts[it.key] ?: 0) > 0 }.sortedByDescending { counts[it.key] ?: 0 }.take(8)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Layout normalized against the current grid size and installed apps. */
    val home: StateFlow<HomeLayout> = combine(rawLayout, settings, appMap) { layout, s, apps ->
        normalize(layout ?: HomeLayout(), s, apps)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HomeLayout())

    // UI state
    val drawerOpen = MutableStateFlow(false)
    var searchRequested = false
        private set
    val homePressed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val renameTarget = MutableStateFlow<AppInfo?>(null)

    init {
        // Create the default layout on first run (and after "reset layout").
        viewModelScope.launch {
            combine(store.layout, repo.apps) { l, a -> l == null && a.isNotEmpty() }.collect { needed ->
                if (needed) store.setLayoutIfAbsent(DefaultLayout.build(application, repo.apps.value, settings.value))
            }
        }
        // Optionally pin newly installed apps.
        viewModelScope.launch {
            repo.installedPackages.collect { pkg ->
                if (!settings.value.addNewAppsToHome) return@collect
                val app = withTimeoutOrNull(5_000) {
                    appMap.first { m -> m.values.any { it.packageName == pkg } }.values.first { it.packageName == pkg }
                } ?: return@collect
                addToHome(app.key, 0, silent = true)
            }
        }
    }

    // ---- Drawer ---------------------------------------------------------------------------

    fun openDrawer(search: Boolean) {
        searchRequested = search
        drawerOpen.value = true
    }

    fun closeDrawer() {
        drawerOpen.value = false
    }

    fun onHomePressed() {
        homePressed.tryEmit(Unit)
    }

    // ---- Launching ------------------------------------------------------------------------

    fun launch(app: AppInfo, bounds: Rect? = null) {
        if (repo.launch(app, bounds)) {
            viewModelScope.launch { store.recordLaunch(app.key) }
        } else {
            SystemActions.toast(getApplication(), "Couldn't open ${app.label}")
        }
    }

    fun launchKey(key: String, bounds: Rect? = null) {
        appMap.value[key]?.let { launch(it, bounds) }
    }

    fun launchShortcut(shortcut: ShortcutInfo) = repo.startShortcut(shortcut)

    // ---- Layout editing -------------------------------------------------------------------

    private fun mutate(transform: (HomeLayout) -> HomeLayout) {
        val base = home.value
        viewModelScope.launch { store.updateLayout { transform(base) } }
    }

    private fun reservedRows(s: LauncherSettings) = s.clockStyle.rows.coerceAtMost(s.homeRows - 1)

    private fun freeCell(layout: HomeLayout, s: LauncherSettings, startPage: Int): Cell? {
        val occupied = layout.items.map { Cell(it.page, it.x, it.y) }.toHashSet()
        return findFree(occupied, s, startPage)
    }

    private fun findFree(occupied: Set<Cell>, s: LauncherSettings, startPage: Int): Cell? {
        val pages = (startPage until s.homePages) + (0 until startPage.coerceAtMost(s.homePages))
        for (p in pages) {
            val firstRow = if (p == 0) reservedRows(s) else 0
            for (y in firstRow until s.homeRows) for (x in 0 until s.homeColumns) {
                val c = Cell(p, x, y)
                if (c !in occupied) return c
            }
        }
        return null
    }

    fun isOnHome(key: String) = home.value.items.any { it.key == key }

    fun addToHome(key: String, page: Int, silent: Boolean = false) {
        val layout = home.value
        if (layout.items.any { it.key == key }) {
            if (!silent) SystemActions.toast(getApplication(), "Already on the home screen")
            return
        }
        val cell = freeCell(layout, settings.value, page)
        if (cell == null) {
            if (!silent) SystemActions.toast(getApplication(), "No room on the home screen")
            return
        }
        mutate { it.copy(items = it.items + HomeItem(key, cell.page, cell.x, cell.y)) }
        if (!silent) SystemActions.toast(getApplication(), "Added to home screen")
    }

    fun removeFromHome(key: String) = mutate { l -> l.copy(items = l.items.filterNot { it.key == key }) }

    fun moveHomeItem(key: String, page: Int, x: Int, y: Int) = mutate { l ->
        val moving = l.items.firstOrNull { it.key == key } ?: return@mutate l
        val occupant = l.items.firstOrNull { it.page == page && it.x == x && it.y == y && it.key != key }
        l.copy(items = l.items.map {
            when {
                it.key == key -> it.copy(page = page, x = x, y = y)
                occupant != null && it.key == occupant.key -> it.copy(page = moving.page, x = moving.x, y = moving.y)
                else -> it
            }
        })
    }

    fun moveToPage(key: String, page: Int) {
        val s = settings.value
        if (page !in 0 until s.homePages) return
        val layout = home.value
        val occupied = layout.items.filter { it.key != key }.map { Cell(it.page, it.x, it.y) }.toHashSet()
        val firstRow = if (page == 0) reservedRows(s) else 0
        val cell = (firstRow until s.homeRows).firstNotNullOfOrNull { y ->
            (0 until s.homeColumns).firstNotNullOfOrNull { x -> Cell(page, x, y).takeIf { it !in occupied } }
        }
        if (cell == null) {
            SystemActions.toast(getApplication(), "That page is full")
            return
        }
        moveHomeItem(key, cell.page, cell.x, cell.y)
    }

    fun addToDock(key: String, removeFromHome: Boolean = false) {
        val layout = home.value
        val s = settings.value
        if (key in layout.dock) return
        if (layout.dock.size >= s.dockIcons) {
            SystemActions.toast(getApplication(), "Dock is full")
            return
        }
        mutate { l ->
            l.copy(
                dock = l.dock + key,
                items = if (removeFromHome) l.items.filterNot { it.key == key } else l.items,
            )
        }
    }

    fun removeFromDock(key: String) = mutate { l -> l.copy(dock = l.dock - key) }

    fun dockToHome(key: String) {
        val cell = freeCell(home.value, settings.value, 0)
        if (cell == null) {
            SystemActions.toast(getApplication(), "No room on the home screen")
            return
        }
        mutate { l ->
            l.copy(
                dock = l.dock - key,
                items = l.items.filterNot { it.key == key } + HomeItem(key, cell.page, cell.x, cell.y),
            )
        }
    }

    fun moveDockItem(key: String, delta: Int) = mutate { l ->
        val i = l.dock.indexOf(key)
        val j = i + delta
        if (i < 0 || j !in l.dock.indices) return@mutate l
        val list = l.dock.toMutableList()
        list[i] = list[j].also { list[j] = list[i] }
        l.copy(dock = list)
    }

    // ---- App customization -----------------------------------------------------------------

    fun hideApp(key: String) {
        viewModelScope.launch { store.updateSettings { it.copy(hiddenApps = it.hiddenApps + key) } }
        SystemActions.toast(getApplication(), "Hidden from app drawer. Manage in Settings › Hidden apps")
    }

    fun rename(key: String, label: String?) {
        viewModelScope.launch {
            store.updateSettings {
                it.copy(customLabels = if (label.isNullOrBlank()) it.customLabels - key else it.customLabels + (key to label.trim()))
            }
        }
    }

    fun setLockLayout(locked: Boolean) {
        viewModelScope.launch { store.updateSettings { it.copy(lockLayout = locked) } }
    }

    // ---- Normalization --------------------------------------------------------------------

    private fun normalize(layout: HomeLayout, s: LauncherSettings, apps: Map<String, AppInfo>): HomeLayout {
        if (apps.isEmpty()) return HomeLayout()
        val reserved = reservedRows(s)
        val occupied = HashSet<Cell>()
        val seen = HashSet<String>()
        val result = ArrayList<HomeItem>()
        val overflow = ArrayList<String>()
        for (item in layout.items) {
            if (item.key !in apps || !seen.add(item.key)) continue
            val valid = item.page in 0 until s.homePages &&
                item.x in 0 until s.homeColumns &&
                item.y in 0 until s.homeRows &&
                !(item.page == 0 && item.y < reserved)
            if (valid && occupied.add(Cell(item.page, item.x, item.y))) result += item else overflow += item.key
        }
        for (key in overflow) {
            val cell = findFree(occupied, s, 0) ?: break
            occupied += cell
            result += HomeItem(key, cell.page, cell.x, cell.y)
        }
        val dock = layout.dock.filter { it in apps }.distinct().take(s.dockIcons)
        return HomeLayout(result, dock)
    }
}
