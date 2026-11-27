package dev.orbit.launcher.ui.home

import android.graphics.Rect
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.orbit.launcher.LauncherViewModel
import dev.orbit.launcher.data.AppInfo
import dev.orbit.launcher.data.GestureAction
import dev.orbit.launcher.data.HomeItem
import dev.orbit.launcher.data.LauncherSettings
import dev.orbit.launcher.data.PageIndicatorStyle
import dev.orbit.launcher.data.SearchBarPosition
import dev.orbit.launcher.data.toComposeShape
import dev.orbit.launcher.system.SystemActions
import dev.orbit.launcher.ui.components.AppMenu
import dev.orbit.launcher.ui.components.AppTile
import dev.orbit.launcher.ui.components.BaseIconSize
import dev.orbit.launcher.ui.components.MenuAction
import dev.orbit.launcher.ui.components.SearchPill
import dev.orbit.launcher.ui.drawer.AppDrawer
import kotlinx.coroutines.launch
import kotlin.math.floor

@Composable
fun HomeScreen(vm: LauncherViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val home by vm.home.collectAsStateWithLifecycle()
    val appMap by vm.appMap.collectAsStateWithLifecycle()
    val drawerOpen by vm.drawerOpen.collectAsStateWithLifecycle()
    val renameTarget by vm.renameTarget.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState { s.homePages }
    var homeMenuAt by remember { mutableStateOf<Offset?>(null) }

    LaunchedEffect(Unit) {
        vm.homePressed.collect {
            when {
                vm.drawerOpen.value -> vm.closeDrawer()
                pagerState.currentPage != 0 -> pagerState.animateScrollToPage(0)
            }
        }
    }
    BackHandler(enabled = drawerOpen) { vm.closeDrawer() }

    val perform: (GestureAction) -> Unit = { action ->
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.APP_DRAWER -> vm.openDrawer(search = false)
            GestureAction.SEARCH -> vm.openDrawer(search = true)
            GestureAction.NOTIFICATIONS -> SystemActions.expandNotifications(context)
            GestureAction.QUICK_SETTINGS -> SystemActions.expandQuickSettings(context)
            GestureAction.LOCK_SCREEN -> SystemActions.lockScreen(context)
            GestureAction.LAUNCHER_SETTINGS -> SystemActions.openLauncherSettings(context)
        }
    }
    val currentPerform by rememberUpdatedState(perform)
    val currentSettings by rememberUpdatedState(s)

    val contentColor = if (s.darkHomeText) Color(0xFF1B1B1F) else Color.White

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = s.wallpaperDim))
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        val threshold = 56.dp.toPx()
                        if (total < -threshold) currentPerform(currentSettings.swipeUp)
                        else if (total > threshold) currentPerform(currentSettings.swipeDown)
                    },
                    onVerticalDrag = { _, dy -> total += dy },
                )
            }
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                if (s.searchBar == SearchBarPosition.TOP) {
                    SearchPill(
                        onClick = { vm.openDrawer(search = true) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    beyondViewportPageCount = 1,
                    key = { it },
                ) { page ->
                    HomePage(
                        page = page,
                        s = s,
                        items = home.items,
                        appMap = appMap,
                        vm = vm,
                        contentColor = contentColor,
                        onEmptyLongPress = { homeMenuAt = it },
                        onDoubleTap = { currentPerform(currentSettings.doubleTap) },
                        onPageRequest = { target -> scope.launch { pagerState.animateScrollToPage(target) } },
                    )
                }
                PageIndicator(pagerState, s.pageIndicator, contentColor)
                if (s.dockEnabled) Dock(s, home.dock, appMap, vm, contentColor)
                if (s.searchBar == SearchBarPosition.BOTTOM) {
                    SearchPill(
                        onClick = { vm.openDrawer(search = true) },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
                    )
                } else {
                    Box(Modifier.height(8.dp))
                }
            }

            HomeOptionsMenu(
                at = homeMenuAt,
                locked = s.lockLayout,
                onDismiss = { homeMenuAt = null },
                onWallpaper = { SystemActions.openWallpaperPicker(context) },
                onSettings = { SystemActions.openLauncherSettings(context) },
                onDrawer = { vm.openDrawer(false) },
                onToggleLock = { vm.setLockLayout(!s.lockLayout) },
            )
        }

        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInVertically { it / 5 } + fadeIn(),
            exit = slideOutVertically { it / 5 } + fadeOut(),
        ) {
            AppDrawer(vm)
        }

        renameTarget?.let { app -> RenameDialog(app, s, vm) }
    }
}

// ---- One page of the home grid ----------------------------------------------------------------

private data class DragState(val key: String, val x: Int, val y: Int, val offset: Offset)

@Composable
private fun HomePage(
    page: Int,
    s: LauncherSettings,
    items: List<HomeItem>,
    appMap: Map<String, AppInfo>,
    vm: LauncherViewModel,
    contentColor: Color,
    onEmptyLongPress: (Offset) -> Unit,
    onDoubleTap: () -> Unit,
    onPageRequest: (Int) -> Unit,
) {
    val cols = s.homeColumns
    val rows = s.homeRows
    val reserved = if (page == 0) s.clockStyle.rows.coerceAtMost(rows - 1) else 0
    val haptics = LocalHapticFeedback.current
    val pageItems = items.filter { it.page == page }
    val currentItems by rememberUpdatedState(pageItems)
    val currentSettings by rememberUpdatedState(s)
    val longPressEmpty by rememberUpdatedState(onEmptyLongPress)
    val doubleTap by rememberUpdatedState(onDoubleTap)
    var drag by remember { mutableStateOf<DragState?>(null) }
    var menuKey by remember { mutableStateOf<String?>(null) }
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val lastTap = remember { longArrayOf(0L) }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords = it }
            .pointerInput(page, cols, rows, reserved) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val cellW = size.width.toFloat() / cols
                    val cellH = size.height.toFloat() / rows
                    val cx = (down.position.x / cellW).toInt().coerceIn(0, cols - 1)
                    val cy = (down.position.y / cellH).toInt().coerceIn(0, rows - 1)
                    val item = currentItems.firstOrNull { it.x == cx && it.y == cy }
                    val inWidget = item == null && cy < reserved

                    val longPress = awaitLongPressOrCancellation(down.id)
                    if (longPress == null) {
                        val up = currentEvent.changes.firstOrNull { it.id == down.id }
                        if (up != null && up.changedToUp() && !up.isConsumed) {
                            if (item != null) {
                                up.consume()
                                val origin = coords?.positionInWindow() ?: Offset.Zero
                                val bounds = Rect(
                                    (origin.x + cx * cellW).toInt(), (origin.y + cy * cellH).toInt(),
                                    (origin.x + (cx + 1) * cellW).toInt(), (origin.y + (cy + 1) * cellH).toInt(),
                                )
                                vm.launchKey(item.key, bounds)
                            } else if (!inWidget) {
                                val now = up.uptimeMillis
                                if (now - lastTap[0] < 320) {
                                    lastTap[0] = 0
                                    doubleTap()
                                } else {
                                    lastTap[0] = now
                                }
                            }
                        }
                        return@awaitEachGesture
                    }

                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (item == null) {
                        longPressEmpty((coords?.positionInWindow() ?: Offset.Zero) + longPress.position)
                        drag(longPress.id) { it.consume() }
                        return@awaitEachGesture
                    }

                    menuKey = item.key
                    if (currentSettings.lockLayout) {
                        drag(longPress.id) { it.consume() }
                        return@awaitEachGesture
                    }

                    drag = DragState(item.key, item.x, item.y, Offset.Zero)
                    var total = Offset.Zero
                    val slop = viewConfiguration.touchSlop * 1.5f
                    drag(longPress.id) { change ->
                        total += change.positionChange()
                        change.consume()
                        if (total.getDistance() > slop) menuKey = null
                        drag = drag?.copy(offset = total)
                    }
                    val d = drag
                    drag = null
                    if (d != null && total.getDistance() > slop) {
                        val centerX = (d.x + 0.5f) * cellW + total.x
                        val centerY = (d.y + 0.5f) * cellH + total.y
                        when {
                            // Dropped below the grid: move to the dock.
                            centerY > size.height && currentSettings.dockEnabled -> vm.addToDock(d.key, removeFromHome = true)
                            centerX < 0 && page > 0 -> { vm.moveToPage(d.key, page - 1); onPageRequest(page - 1) }
                            centerX > size.width && page < currentSettings.homePages - 1 -> {
                                vm.moveToPage(d.key, page + 1); onPageRequest(page + 1)
                            }
                            else -> {
                                val tx = floor(centerX / cellW).toInt()
                                val ty = floor(centerY / cellH).toInt()
                                if (tx in 0 until cols && ty in reserved until rows) vm.moveHomeItem(d.key, page, tx, ty)
                            }
                        }
                    }
                }
            }
    ) {
        val cellW = maxWidth / cols
        val cellH = maxHeight / rows
        val density = LocalDensity.current

        if (reserved > 0) {
            ClockWidget(s, contentColor, Modifier.width(maxWidth).height(cellH * reserved))
        }

        // Drop target highlight.
        drag?.let { d ->
            val cellWpx = with(density) { cellW.toPx() }
            val cellHpx = with(density) { cellH.toPx() }
            val tx = floor(((d.x + 0.5f) * cellWpx + d.offset.x) / cellWpx).toInt()
            val ty = floor(((d.y + 0.5f) * cellHpx + d.offset.y) / cellHpx).toInt()
            if (tx in 0 until cols && ty in reserved until rows) {
                Box(
                    Modifier
                        .offset(cellW * tx, cellH * ty)
                        .size(cellW, cellH)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                )
            }
        }

        pageItems.forEach { item ->
            val app = appMap[item.key] ?: return@forEach
            val dragging = drag?.key == item.key
            androidx.compose.runtime.key(item.key) {
                val x by animateDpAsState(cellW * item.x, label = "x")
                val y by animateDpAsState(cellH * item.y, label = "y")
                Box(
                    Modifier
                        .offset { IntOffset(x.roundToPx(), y.roundToPx()) }
                        .size(cellW, cellH)
                        .zIndex(if (dragging) 2f else 0f)
                        .graphicsLayer {
                            val d = drag
                            if (d != null && d.key == item.key) {
                                translationX = d.offset.x
                                translationY = d.offset.y
                                scaleX = 1.12f
                                scaleY = 1.12f
                                alpha = 0.92f
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    AppTile(app, showLabel = s.showHomeLabels, labelColor = contentColor, shadow = !s.darkHomeText)
                    AppMenu(
                        expanded = menuKey == item.key,
                        app = app,
                        repo = vm.repo,
                        onDismiss = { menuKey = null },
                        actions = buildList {
                            add(MenuAction("Remove", Icons.Outlined.Close) { vm.removeFromHome(app.key) })
                            if (s.dockEnabled) add(MenuAction("Move to dock", Icons.Outlined.Apps) { vm.addToDock(app.key, removeFromHome = true) })
                            if (page > 0) add(MenuAction("Move to previous page", Icons.AutoMirrored.Outlined.ArrowBack) {
                                vm.moveToPage(app.key, page - 1); onPageRequest(page - 1)
                            })
                            if (page < s.homePages - 1) add(MenuAction("Move to next page", Icons.AutoMirrored.Outlined.ArrowForward) {
                                vm.moveToPage(app.key, page + 1); onPageRequest(page + 1)
                            })
                            add(MenuAction("Rename", Icons.Outlined.Edit) { vm.renameTarget.value = app })
                            add(MenuAction("App info", Icons.Outlined.Info) { vm.repo.openAppInfo(app) })
                            add(MenuAction("Uninstall", Icons.Outlined.Delete) { vm.repo.uninstall(app) })
                        },
                    )
                }
            }
        }
    }
}

// ---- Dock ------------------------------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Dock(s: LauncherSettings, dock: List<String>, appMap: Map<String, AppInfo>, vm: LauncherViewModel, contentColor: Color) {
    val haptics = LocalHapticFeedback.current
    var menuKey by remember { mutableStateOf<String?>(null) }
    val bg = if (s.dockBackground) {
        Modifier
            .clip(RoundedCornerShape(30.dp))
            .background((if (s.darkHomeText) Color.Black else Color.White).copy(alpha = s.dockOpacity))
    } else Modifier

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .then(bg)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until s.dockIcons) {
            val app = dock.getOrNull(i)?.let { appMap[it] }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (app != null) {
                    AppTile(
                        app,
                        showLabel = false,
                        labelColor = contentColor,
                        modifier = Modifier
                            .clip(CircleShape)
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { vm.launch(app) },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    menuKey = app.key
                                },
                            ),
                    )
                    AppMenu(
                        expanded = menuKey == app.key,
                        app = app,
                        repo = vm.repo,
                        onDismiss = { menuKey = null },
                        actions = buildList {
                            add(MenuAction("Remove from dock", Icons.Outlined.Close) { vm.removeFromDock(app.key) })
                            add(MenuAction("Move to home screen", Icons.Outlined.Home) { vm.dockToHome(app.key) })
                            if (i > 0) add(MenuAction("Move left", Icons.AutoMirrored.Outlined.ArrowBack) { vm.moveDockItem(app.key, -1) })
                            if (i < dock.size - 1) add(MenuAction("Move right", Icons.AutoMirrored.Outlined.ArrowForward) { vm.moveDockItem(app.key, 1) })
                            add(MenuAction("Rename", Icons.Outlined.Edit) { vm.renameTarget.value = app })
                            add(MenuAction("App info", Icons.Outlined.Info) { vm.repo.openAppInfo(app) })
                            add(MenuAction("Uninstall", Icons.Outlined.Delete) { vm.repo.uninstall(app) })
                        },
                    )
                } else {
                    // Empty slot placeholder keeps spacing even.
                    Box(
                        Modifier
                            .size(BaseIconSize * s.iconScale)
                            .clip(s.iconShape.toComposeShape())
                            .background(contentColor.copy(alpha = 0.08f))
                    )
                }
            }
        }
    }
}

// ---- Page indicator --------------------------------------------------------------------------

@Composable
private fun PageIndicator(state: PagerState, style: PageIndicatorStyle, color: Color) {
    if (style == PageIndicatorStyle.NONE || state.pageCount <= 1) {
        Box(Modifier.height(4.dp))
        return
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (style) {
            PageIndicatorStyle.DOTS -> repeat(state.pageCount) { i ->
                val selected = state.currentPage == i
                val w by animateDpAsState(if (selected) 16.dp else 6.dp, label = "dot")
                Box(
                    Modifier
                        .padding(horizontal = 3.dp)
                        .size(width = w, height = 6.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = if (selected) 0.95f else 0.45f))
                )
            }
            PageIndicatorStyle.LINE -> {
                val total = 96.dp
                val seg = total / state.pageCount
                val pos = (state.currentPage + state.currentPageOffsetFraction).coerceIn(0f, (state.pageCount - 1).toFloat())
                Box(Modifier.width(total).height(3.dp).clip(CircleShape).background(color.copy(alpha = 0.3f))) {
                    Box(
                        Modifier
                            .offset(x = seg * pos)
                            .width(seg)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(color)
                    )
                }
            }
            PageIndicatorStyle.NONE -> Unit
        }
    }
}

// ---- Long-press on empty space ---------------------------------------------------------------

@Composable
private fun HomeOptionsMenu(
    at: Offset?,
    locked: Boolean,
    onDismiss: () -> Unit,
    onWallpaper: () -> Unit,
    onSettings: () -> Unit,
    onDrawer: () -> Unit,
    onToggleLock: () -> Unit,
) {
    val density = LocalDensity.current
    val offset = at?.let { with(density) { DpOffset(it.x.toDp() - 90.dp, it.y.toDp()) } } ?: DpOffset.Zero
    Box(Modifier.offset(offset.x.coerceAtLeast(8.dp), offset.y)) {
        DropdownMenu(
            expanded = at != null,
            onDismissRequest = onDismiss,
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            DropdownMenuItem(
                text = { Text("Wallpaper") },
                leadingIcon = { Icon(Icons.Outlined.Wallpaper, null) },
                onClick = { onDismiss(); onWallpaper() },
            )
            DropdownMenuItem(
                text = { Text("Personalize") },
                leadingIcon = { Icon(Icons.Outlined.Palette, null) },
                onClick = { onDismiss(); onSettings() },
            )
            DropdownMenuItem(
                text = { Text("All apps") },
                leadingIcon = { Icon(Icons.Outlined.Apps, null) },
                onClick = { onDismiss(); onDrawer() },
            )
            DropdownMenuItem(
                text = { Text(if (locked) "Unlock layout" else "Lock layout") },
                leadingIcon = { Icon(if (locked) Icons.Outlined.LockOpen else Icons.Outlined.Lock, null) },
                onClick = { onDismiss(); onToggleLock() },
            )
            DropdownMenuItem(
                text = { Text("Home settings") },
                leadingIcon = { Icon(Icons.Outlined.Settings, null) },
                onClick = { onDismiss(); onSettings() },
            )
        }
    }
}

// ---- Rename ----------------------------------------------------------------------------------

@Composable
private fun RenameDialog(app: AppInfo, s: LauncherSettings, vm: LauncherViewModel) {
    val original = vm.repo.activityInfo(app.key)?.label?.toString() ?: app.label
    var text by remember(app.key) { mutableStateOf(s.customLabels[app.key] ?: app.label) }
    AlertDialog(
        onDismissRequest = { vm.renameTarget.value = null },
        title = { Text("Rename app") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text("Label") },
                supportingText = { Text("Original: $original") },
            )
        },
        confirmButton = {
            TextButton(onClick = {
                vm.rename(app.key, text.takeIf { it.isNotBlank() && it != original })
                vm.renameTarget.value = null
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (s.customLabels.containsKey(app.key)) {
                    TextButton(onClick = {
                        vm.rename(app.key, null)
                        vm.renameTarget.value = null
                    }) { Text("Reset") }
                }
                TextButton(onClick = { vm.renameTarget.value = null }) { Text("Cancel") }
            }
        },
    )
}

