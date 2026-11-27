package dev.orbit.launcher.ui.drawer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shop
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.orbit.launcher.LauncherViewModel
import dev.orbit.launcher.data.AppInfo
import dev.orbit.launcher.data.DrawerSort
import dev.orbit.launcher.system.SystemActions
import dev.orbit.launcher.ui.components.AppMenu
import dev.orbit.launcher.ui.components.AppTile
import dev.orbit.launcher.ui.components.MenuAction
import dev.orbit.launcher.ui.theme.LocalDarkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun sectionOf(label: String): Char {
    val c = label.firstOrNull()?.uppercaseChar() ?: '#'
    return if (c.isLetter()) c else '#'
}

@Composable
fun AppDrawer(vm: LauncherViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val apps by vm.drawerApps.collectAsStateWithLifecycle()
    val suggestionsAll by vm.suggestions.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val gridState = rememberLazyGridState()
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current

    LaunchedEffect(Unit) {
        if (vm.searchRequested || s.drawerAutoKeyboard) {
            delay(120)
            runCatching { focusRequester.requestFocus() }
        }
    }

    val filtered = remember(query, apps) {
        val q = query.trim()
        if (q.isEmpty()) apps
        else apps.filter { it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true) }
            .sortedWith(compareBy({ !it.label.startsWith(q, ignoreCase = true) }, { it.label.lowercase() }))
    }
    val showSuggestions = query.isBlank() && s.showSuggestions && suggestionsAll.isNotEmpty()
    val suggestions = if (showSuggestions) suggestionsAll.take(s.drawerColumns) else emptyList()
    val headerCount = if (showSuggestions) suggestions.size + 2 else 0

    val closeConnection = remember {
        object : NestedScrollConnection {
            var pulled = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    pulled += available.y
                    if (pulled > 220f) {
                        pulled = 0f
                        vm.closeDrawer()
                    }
                } else if (consumed.y != 0f) {
                    pulled = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                pulled = 0f
                return Velocity.Zero
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(scheme.surface.copy(alpha = s.drawerOpacity))
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total > 64.dp.toPx()) vm.closeDrawer() },
                    onVerticalDrag = { _, dy -> total += dy },
                )
            }
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
        ) {
            // Search field
            Row(
                Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHighest.copy(alpha = if (dark) 0.9f else 1f))
                    .padding(start = 18.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, null, tint = scheme.primary)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text("Search ${apps.size} apps", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                        cursorBrush = SolidColor(scheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = {
                            val first = filtered.firstOrNull()
                            if (first != null) vm.launch(first)
                            else if (query.isNotBlank()) SystemActions.webSearch(context, query)
                        }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, "Clear", tint = scheme.onSurfaceVariant) }
                } else {
                    IconButton(onClick = { SystemActions.openLauncherSettings(context) }) {
                        Icon(Icons.Outlined.Settings, "Launcher settings", tint = scheme.onSurfaceVariant)
                    }
                }
            }

            Row(Modifier.weight(1f)) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(s.drawerColumns),
                    state = gridState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .nestedScroll(closeConnection),
                    contentPadding = PaddingValues(
                        start = 8.dp, end = if (s.showAzScroller) 0.dp else 8.dp,
                        bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (showSuggestions) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "sugg_header") {
                            SectionLabel("Suggestions")
                        }
                        items(suggestions, key = { "s:" + it.key }) { app -> DrawerItem(app, vm) }
                        item(span = { GridItemSpan(maxLineSpan) }, key = "sugg_divider") {
                            HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = scheme.outlineVariant)
                        }
                    }
                    items(filtered, key = { it.key }) { app -> DrawerItem(app, vm) }
                    if (query.isNotBlank()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "web") {
                            Column(Modifier.padding(16.dp)) {
                                if (filtered.isEmpty()) {
                                    Text("No apps match “$query”", color = scheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                                }
                                TextButton(onClick = { SystemActions.webSearch(context, query) }) {
                                    Icon(Icons.Outlined.Language, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Search the web for “$query”")
                                }
                                TextButton(onClick = { SystemActions.storeSearch(context, query) }) {
                                    Icon(Icons.Outlined.Shop, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Search app store")
                                }
                            }
                        }
                    }
                }
                if (s.showAzScroller && query.isBlank() && s.drawerSort == DrawerSort.ALPHABETICAL && filtered.size > 20) {
                    val index = remember(filtered) {
                        val m = LinkedHashMap<Char, Int>()
                        filtered.forEachIndexed { i, a -> m.putIfAbsent(sectionOf(a.label), i) }
                        m
                    }
                    AzScroller(
                        letters = index.keys.toList(),
                        onLetter = { c ->
                            focusManager.clearFocus()
                            index[c]?.let { scope.launch { gridState.scrollToItem(it + headerCount) } }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerItem(app: AppInfo, vm: LauncherViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    var menu by remember { mutableStateOf(false) }
    Box(contentAlignment = Alignment.Center) {
        AppTile(
            app,
            showLabel = s.showDrawerLabels,
            labelColor = MaterialTheme.colorScheme.onSurface,
            shadow = false,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .combinedClickable(
                    onClick = { vm.launch(app) },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menu = true
                    },
                )
                .padding(vertical = 10.dp),
        )
        AppMenu(
            expanded = menu,
            app = app,
            repo = vm.repo,
            onDismiss = { menu = false },
            actions = buildList {
                add(MenuAction("Add to home screen", Icons.Outlined.Add) { vm.addToHome(app.key, 0) })
                if (s.dockEnabled) add(MenuAction("Add to dock", Icons.Outlined.Apps) { vm.addToDock(app.key) })
                add(MenuAction("Rename", Icons.Outlined.Edit) { vm.renameTarget.value = app })
                add(MenuAction("Hide app", Icons.Outlined.VisibilityOff) { vm.hideApp(app.key) })
                add(MenuAction("App info", Icons.Outlined.Info) { vm.repo.openAppInfo(app) })
                add(MenuAction("Uninstall", Icons.Outlined.Delete) { vm.repo.uninstall(app) })
            },
        )
    }
}

/** Vertical A–Z strip; drag along it to jump through the alphabet. */
@Composable
private fun AzScroller(letters: List<Char>, onLetter: (Char) -> Unit) {
    var active by remember { mutableStateOf<Char?>(null) }
    var activeY by remember { mutableStateOf(0f) }
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxHeight().width(30.dp)) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp)
                .pointerInput(letters) {
                    fun pick(y: Float) {
                        val i = (y / size.height * letters.size).toInt().coerceIn(0, letters.lastIndex)
                        val c = letters[i]
                        activeY = y.coerceIn(0f, size.height.toFloat())
                        if (c != active) {
                            active = c
                            onLetter(c)
                        }
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        pick(down.position.y)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            pick(change.position.y)
                        }
                        active = null
                    }
                },
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            letters.forEach { c ->
                Text(
                    c.toString(),
                    fontSize = 11.sp,
                    fontWeight = if (c == active) FontWeight.Bold else FontWeight.Medium,
                    color = if (c == active) scheme.primary else scheme.onSurfaceVariant,
                )
            }
        }
        // Preview bubble
        AnimatedVisibility(active != null, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .offset { IntOffset((-64).dp.roundToPx(), (activeY - 20.dp.toPx()).toInt()) }
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(scheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Text(active?.toString() ?: "", color = scheme.onPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
