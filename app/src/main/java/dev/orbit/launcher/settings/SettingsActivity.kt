package dev.orbit.launcher.settings

import android.app.Activity
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Dock
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.orbit.launcher.data.AppInfo
import dev.orbit.launcher.data.AccentPresets
import dev.orbit.launcher.data.ClockStyle
import dev.orbit.launcher.data.DrawerSort
import dev.orbit.launcher.data.FontStyle
import dev.orbit.launcher.data.GestureAction
import dev.orbit.launcher.data.IconShape
import dev.orbit.launcher.data.LauncherSettings
import dev.orbit.launcher.data.LauncherStore
import dev.orbit.launcher.data.PageIndicatorStyle
import dev.orbit.launcher.data.SearchBarPosition
import dev.orbit.launcher.data.ThemeMode
import dev.orbit.launcher.data.toComposeShape
import dev.orbit.launcher.BuildConfig
import dev.orbit.launcher.orbit
import dev.orbit.launcher.system.LockScreenService
import dev.orbit.launcher.system.SystemActions
import dev.orbit.launcher.ui.components.AppIcon
import dev.orbit.launcher.ui.theme.LocalIconLoader
import dev.orbit.launcher.ui.theme.OrbitTheme
import kotlinx.coroutines.launch

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val store = orbit.store
        setContent {
            val settings by store.settings.collectAsStateWithLifecycle(LauncherSettings())
            OrbitTheme(settings) {
                CompositionLocalProvider(LocalIconLoader provides orbit.icons) {
                    SettingsApp(settings, store)
                }
            }
        }
    }
}

private enum class Page(val title: String, val summary: String, val icon: ImageVector) {
    STYLE("Style", "Theme, colors, fonts, icon shape & pack", Icons.Outlined.Palette),
    HOME("Home screen", "Grid, pages, labels, wallpaper", Icons.Outlined.Home),
    CLOCK("Clock widget", "Circle, digital, analog or minimal", Icons.Outlined.Schedule),
    DOCK("Dock & search", "Dock icons, background, search bar", Icons.Outlined.Dock),
    DRAWER("App drawer", "Columns, sorting, suggestions, A–Z", Icons.Outlined.Apps),
    GESTURES("Gestures", "Swipe and double-tap actions", Icons.Outlined.Swipe),
    HIDDEN("Hidden apps", "Choose apps to hide from the drawer", Icons.Outlined.VisibilityOff),
    BACKUP("Backup & reset", "Export, import or reset your setup", Icons.Outlined.SettingsBackupRestore),
    ABOUT("About", "Version and information", Icons.Outlined.Info),
}

private typealias Update = ((LauncherSettings) -> LauncherSettings) -> Unit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsApp(s: LauncherSettings, store: LauncherStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var page by rememberSaveable { mutableStateOf<Page?>(null) }
    val update: Update = { f -> scope.launch { store.updateSettings(f) } }
    BackHandler(enabled = page != null) { page = null }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(page?.title ?: "Personalize") },
                navigationIcon = {
                    IconButton(onClick = { if (page == null) (context as? Activity)?.finish() else page = null }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                if (targetState != null) (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
                else (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it / 3 } + fadeOut())
            },
            modifier = Modifier.padding(padding),
            label = "settingsPage",
        ) { current ->
            if (current == Page.HIDDEN) {
                HiddenAppsPage(s, update)
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp)
                ) {
                    when (current) {
                        null -> MainPage(s) { page = it }
                        Page.STYLE -> StylePage(s, update)
                        Page.HOME -> HomePage(s, update)
                        Page.CLOCK -> ClockPage(s, update)
                        Page.DOCK -> DockPage(s, update)
                        Page.DRAWER -> DrawerPage(s, update)
                        Page.GESTURES -> GesturesPage(s, update)
                        Page.BACKUP -> BackupPage(store)
                        Page.ABOUT -> AboutPage()
                        Page.HIDDEN -> Unit
                    }
                }
            }
        }
    }
}

// ---- Main ------------------------------------------------------------------------------------

@Composable
private fun MainPage(s: LauncherSettings, open: (Page) -> Unit) {
    val context = LocalContext.current
    var isDefault by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        isDefault = SystemActions.isDefaultLauncher(context)
        onPauseOrDispose { }
    }

    if (!isDefault) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp)) {
                Text("Make Orbit your home app", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Set Orbit Launcher as the default home app to use it when you press Home. App shortcuts also need this.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = { (context as? Activity)?.let { SystemActions.requestDefaultLauncher(it) } }) {
                    Text("Set as default")
                }
            }
        }
    }

    PreviewCard(s)

    PrefGroup(null) {
        Page.entries.forEach { p ->
            ListItem(
                headlineContent = { Text(p.title) },
                supportingContent = { Text(p.summary) },
                leadingContent = {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) { Icon(p.icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable { open(p) },
            )
        }
    }
    PrefGroup(null) {
        ActionPref("Change wallpaper", icon = Icons.Outlined.Wallpaper) { SystemActions.openWallpaperPicker(context) }
    }
}

/** A small mock-up of the home screen reflecting the current style choices. */
@Composable
private fun PreviewCard(s: LauncherSettings) {
    val apps by LocalContext.current.orbit.apps.apps.collectAsStateWithLifecycle()
    val sample = remember(apps) { apps.filter { !it.isWork }.take(5) }
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(),
    ) {
        Box(
            Modifier
                .background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(scheme.primary, scheme.tertiary.copy(alpha = 0.7f), scheme.primaryContainer)
                    )
                )
                .padding(vertical = 20.dp, horizontal = 12.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                if (s.clockStyle != ClockStyle.NONE) {
                    Box(
                        Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = s.widgetOpacity))
                            .border(2.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("10:08", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Light)
                            Text("Fri, Nov 27", color = Color.White.copy(alpha = 0.85f), fontSize = 9.sp)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    sample.forEach { app -> AppIcon(app, 46.dp * s.iconScale) }
                }
            }
        }
    }
}

// ---- Style -----------------------------------------------------------------------------------

@Composable
private fun StylePage(s: LauncherSettings, update: Update) {
    val context = LocalContext.current
    PrefGroup("Theme") {
        ChoicePref("App theme", s.themeMode, ThemeMode.entries, { it.label }) { v -> update { it.copy(themeMode = v) } }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SwitchPref("Wallpaper colors", "Match the launcher's colors to your wallpaper", s.dynamicColor) { v ->
                update { it.copy(dynamicColor = v) }
            }
        }
        Text(
            "Accent color",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp),
            color = if (s.dynamicColor && Build.VERSION.SDK_INT >= 31) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f) else MaterialTheme.colorScheme.onSurface,
        )
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val enabled = !(s.dynamicColor && Build.VERSION.SDK_INT >= 31)
            AccentPresets.forEach { c ->
                val selected = s.accentColor == c
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(c).copy(alpha = if (enabled) 1f else 0.35f))
                        .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                        .clickable(enabled = enabled) { update { it.copy(accentColor = c) } },
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) Icon(Icons.Outlined.Check, null, tint = Color.White)
                }
            }
        }
    }

    PrefGroup("Font") {
        ChoicePref("Font style", s.fontStyle, FontStyle.entries, { it.label }) { v -> update { it.copy(fontStyle = v) } }
    }

    PrefGroup("Icons") {
        Text("Icon shape", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp, top = 12.dp))
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconShape.entries.forEach { shape ->
                val selected = s.iconShape == shape
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable {
                            context.orbit.icons.clear()
                            update { it.copy(iconShape = shape) }
                        }
                        .padding(8.dp)
                        .width(64.dp),
                ) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(shape.toComposeShape())
                            .background(if (shape == IconShape.SYSTEM) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (shape == IconShape.SYSTEM) Text("A", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(shape.label, style = MaterialTheme.typography.labelSmall, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
        val packs = remember { context.orbit.iconPacks.installed() }
        val packOptions: List<String?> = listOf<String?>(null) + packs.map { it.packageName }
        ChoicePref(
            title = "Icon pack",
            value = s.iconPack,
            options = packOptions,
            label = { pkg -> if (pkg == null) "System icons" else packs.firstOrNull { it.packageName == pkg }?.label ?: pkg },
        ) { v ->
            context.orbit.icons.clear()
            update { it.copy(iconPack = v) }
        }
        if (packs.isEmpty()) {
            Text(
                "Install any ADW/Nova-compatible icon pack from your app store and it will appear here.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        if (Build.VERSION.SDK_INT >= 33) {
            SwitchPref("Themed icons", "Tint supported icons with your accent color", s.themedIcons) { v ->
                context.orbit.icons.clear()
                update { it.copy(themedIcons = v) }
            }
        }
        PercentSliderPref("Icon size", s.iconScale, 0.7f..1.3f) { v -> update { it.copy(iconScale = v) } }
        PercentSliderPref("Label size", s.labelScale, 0.7f..1.4f) { v -> update { it.copy(labelScale = v) } }
    }
}

// ---- Home ------------------------------------------------------------------------------------

@Composable
private fun HomePage(s: LauncherSettings, update: Update) {
    val context = LocalContext.current
    PrefGroup("Layout") {
        IntSliderPref("Columns", s.homeColumns, 3..7) { v -> update { it.copy(homeColumns = v) } }
        IntSliderPref("Rows", s.homeRows, 3..8) { v -> update { it.copy(homeRows = v) } }
        IntSliderPref("Pages", s.homePages, 1..7) { v -> update { it.copy(homePages = v) } }
        ChoicePref("Page indicator", s.pageIndicator, PageIndicatorStyle.entries, { it.label }) { v -> update { it.copy(pageIndicator = v) } }
    }
    PrefGroup("Icons & text") {
        SwitchPref("Show app labels", checked = s.showHomeLabels) { v -> update { it.copy(showHomeLabels = v) } }
        SwitchPref("Dark text", "For light wallpapers", s.darkHomeText) { v -> update { it.copy(darkHomeText = v) } }
    }
    PrefGroup("Behavior") {
        SwitchPref("Lock home screen layout", "Prevent icons from being moved", s.lockLayout) { v -> update { it.copy(lockLayout = v) } }
        SwitchPref("Add new apps to home screen", checked = s.addNewAppsToHome) { v -> update { it.copy(addNewAppsToHome = v) } }
        SwitchPref("Hide status bar", "Swipe down from the top to show it", s.hideStatusBar) { v -> update { it.copy(hideStatusBar = v) } }
    }
    PrefGroup("Wallpaper") {
        PercentSliderPref("Dim wallpaper", s.wallpaperDim, 0f..0.7f) { v -> update { it.copy(wallpaperDim = v) } }
        ActionPref("Change wallpaper", icon = Icons.Outlined.Wallpaper) { SystemActions.openWallpaperPicker(context) }
    }
}

// ---- Clock -----------------------------------------------------------------------------------

@Composable
private fun ClockPage(s: LauncherSettings, update: Update) {
    PrefGroup("Widget") {
        ChoicePref("Style", s.clockStyle, ClockStyle.entries, { it.label }) { v -> update { it.copy(clockStyle = v) } }
        PercentSliderPref("Background opacity", s.widgetOpacity, 0f..0.9f, enabled = s.clockStyle in listOf(ClockStyle.ORBIT_CIRCLE, ClockStyle.ANALOG)) { v ->
            update { it.copy(widgetOpacity = v) }
        }
    }
    PrefGroup("Information") {
        SwitchPref("Use system time format", checked = s.followSystemTimeFormat) { v -> update { it.copy(followSystemTimeFormat = v) } }
        SwitchPref("24-hour clock", checked = s.use24h, enabled = !s.followSystemTimeFormat) { v -> update { it.copy(use24h = v) } }
        SwitchPref("Show battery", "Ring around the circle clock shows charge level", s.clockShowBattery) { v -> update { it.copy(clockShowBattery = v) } }
        SwitchPref("Show next alarm", checked = s.clockShowAlarm) { v -> update { it.copy(clockShowAlarm = v) } }
    }
}

// ---- Dock ------------------------------------------------------------------------------------

@Composable
private fun DockPage(s: LauncherSettings, update: Update) {
    PrefGroup("Dock") {
        SwitchPref("Show dock", checked = s.dockEnabled) { v -> update { it.copy(dockEnabled = v) } }
        IntSliderPref("Dock icons", s.dockIcons, 3..7, enabled = s.dockEnabled) { v -> update { it.copy(dockIcons = v) } }
        SwitchPref("Dock background", checked = s.dockBackground, enabled = s.dockEnabled) { v -> update { it.copy(dockBackground = v) } }
        PercentSliderPref("Background opacity", s.dockOpacity, 0.05f..0.8f, enabled = s.dockEnabled && s.dockBackground) { v ->
            update { it.copy(dockOpacity = v) }
        }
    }
    PrefGroup("Search bar") {
        ChoicePref("Position", s.searchBar, SearchBarPosition.entries, { it.label }) { v -> update { it.copy(searchBar = v) } }
    }
}

// ---- Drawer ----------------------------------------------------------------------------------

@Composable
private fun DrawerPage(s: LauncherSettings, update: Update) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    PrefGroup("Layout") {
        IntSliderPref("Columns", s.drawerColumns, 3..7) { v -> update { it.copy(drawerColumns = v) } }
        SwitchPref("Show app labels", checked = s.showDrawerLabels) { v -> update { it.copy(showDrawerLabels = v) } }
        PercentSliderPref("Background opacity", s.drawerOpacity, 0.3f..1f) { v -> update { it.copy(drawerOpacity = v) } }
    }
    PrefGroup("Organization") {
        ChoicePref("Sort apps", s.drawerSort, DrawerSort.entries, { it.label }) { v -> update { it.copy(drawerSort = v) } }
        SwitchPref("A–Z fast scroller", "Shown when sorting alphabetically", s.showAzScroller) { v -> update { it.copy(showAzScroller = v) } }
        SwitchPref("App suggestions", "Your most-used apps at the top", s.showSuggestions) { v -> update { it.copy(showSuggestions = v) } }
        ActionPref("Clear usage history", "Resets suggestions and \"Most used\" sorting") {
            scope.launch {
                context.orbit.store.resetLaunchCounts()
                SystemActions.toast(context, "Usage history cleared")
            }
        }
    }
    PrefGroup("Search") {
        SwitchPref("Show keyboard automatically", "When opening the app drawer", s.drawerAutoKeyboard) { v -> update { it.copy(drawerAutoKeyboard = v) } }
    }
}

// ---- Gestures --------------------------------------------------------------------------------

@Composable
private fun GesturesPage(s: LauncherSettings, update: Update) {
    val context = LocalContext.current
    val actions = GestureAction.entries.filter { BuildConfig.HAS_LOCK_GESTURE || it != GestureAction.LOCK_SCREEN }
    PrefGroup("Home screen gestures") {
        ChoicePref("Swipe up", s.swipeUp, actions, { it.label }) { v -> update { it.copy(swipeUp = v) } }
        ChoicePref("Swipe down", s.swipeDown, actions, { it.label }) { v -> update { it.copy(swipeDown = v) } }
        ChoicePref("Double tap", s.doubleTap, actions, { it.label }) { v -> update { it.copy(doubleTap = v) } }
    }
    val usesLock = BuildConfig.HAS_LOCK_GESTURE && GestureAction.LOCK_SCREEN in listOf(s.swipeUp, s.swipeDown, s.doubleTap)
    if (usesLock) {
        PrefGroup("Lock screen") {
            ActionPref(
                "Orbit gestures service",
                if (LockScreenService.isEnabled) "Enabled — gestures can lock the screen"
                else "Required for \"Lock screen\" (Android 9+). Tap to turn it on in Accessibility settings.",
            ) { SystemActions.openAccessibilitySettings(context) }
        }
    }
}

// ---- Hidden apps -----------------------------------------------------------------------------

@Composable
private fun HiddenAppsPage(s: LauncherSettings, update: Update) {
    val apps by LocalContext.current.orbit.apps.apps.collectAsStateWithLifecycle()
    val sorted = remember(apps, s.hiddenApps) { apps.sortedWith(compareBy<AppInfo>({ it.key !in s.hiddenApps }, { it.label.lowercase() })) }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Text(
                "Hidden apps stay installed but won't appear in the app drawer or search. Uncheck an app to show it again.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
        items(sorted, key = { it.key }) { app ->
            val hidden = app.key in s.hiddenApps
            ListItem(
                headlineContent = { Text(s.customLabels[app.key] ?: app.label) },
                supportingContent = { Text(app.packageName, maxLines = 1) },
                leadingContent = { AppIcon(app, 40.dp) },
                trailingContent = { Checkbox(checked = hidden, onCheckedChange = null) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable {
                    update { it.copy(hiddenApps = if (hidden) it.hiddenApps - app.key else it.hiddenApps + app.key) }
                },
            )
        }
        item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
    }
}

// ---- Backup ----------------------------------------------------------------------------------

@Composable
private fun BackupPage(store: LauncherStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf<String?>(null) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = runCatching {
                val text = store.exportJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } ?: error("no stream")
            }.isSuccess
            SystemActions.toast(context, if (ok) "Backup saved" else "Couldn't save backup")
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
            val ok = text != null && store.importJson(text)
            if (ok) context.orbit.icons.clear()
            SystemActions.toast(context, if (ok) "Backup restored" else "That file isn't a valid Orbit backup")
        }
    }

    PrefGroup("Backup") {
        ActionPref("Export backup", "Save settings and home layout to a file", Icons.Outlined.Upload) {
            exporter.launch("orbit-launcher-backup.json")
        }
        ActionPref("Import backup", "Restore from a previously exported file", Icons.Outlined.Download) {
            importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
        }
    }
    PrefGroup("Reset") {
        ActionPref("Reset settings", "Restore all customization options to defaults", Icons.Outlined.RestartAlt) { confirm = "settings" }
        ActionPref("Reset home screen layout", "Rebuild the default home screen and dock", Icons.Outlined.Home) { confirm = "layout" }
    }

    confirm?.let { what ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (what == "settings") "Reset settings?" else "Reset layout?") },
            text = { Text("This can't be undone. Consider exporting a backup first.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        if (what == "settings") store.resetSettings() else store.resetLayout()
                        context.orbit.icons.clear()
                    }
                    confirm = null
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}

// ---- About -----------------------------------------------------------------------------------

@Composable
private fun AboutPage() {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    }
    PrefGroup(null) {
        ListItem(
            headlineContent = { Text("Orbit Launcher") },
            supportingContent = { Text("Version $version") },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
        ListItem(
            headlineContent = { Text("A clean, highly customizable home screen") },
            supportingContent = {
                Text("Circle clock widget, icon shapes & packs, themed icons, flexible grid, dock, gestures, hidden apps, and backups.")
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}
