package dev.orbit.launcher.data

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode(val label: String) { SYSTEM("Follow system"), LIGHT("Light"), DARK("Dark") }

@Serializable
enum class IconShape(val label: String) {
    SYSTEM("System default"),
    CIRCLE("Circle"),
    SQUIRCLE("Squircle"),
    ROUNDED_SQUARE("Rounded square"),
    SQUARE("Square"),
    TEARDROP("Teardrop"),
    PEBBLE("Pebble"),
    LEAF("Leaf"),
    HEXAGON("Hexagon"),
}

/** [rows] is how many home-grid rows the widget occupies on the first page. */
@Serializable
enum class ClockStyle(val label: String, val rows: Int) {
    ORBIT_CIRCLE("Circle (tap to flip)", 2),
    LARGE_DIGITAL("Large digital", 2),
    ANALOG("Analog", 2),
    MINIMAL("Minimal", 1),
    NONE("None", 0),
}

@Serializable
enum class FontStyle(val label: String) {
    SYSTEM("System default"),
    SANS("Sans serif"),
    SERIF("Serif"),
    MONOSPACE("Monospace"),
    CURSIVE("Handwritten"),
}

@Serializable
enum class SearchBarPosition(val label: String) { BOTTOM("Below dock"), TOP("Top of screen"), HIDDEN("Hidden") }

@Serializable
enum class PageIndicatorStyle(val label: String) { DOTS("Dots"), LINE("Line"), NONE("Hidden") }

@Serializable
enum class GestureAction(val label: String) {
    NONE("Do nothing"),
    APP_DRAWER("Open app drawer"),
    SEARCH("Search apps"),
    NOTIFICATIONS("Open notifications"),
    QUICK_SETTINGS("Open quick settings"),
    LOCK_SCREEN("Lock screen"),
    LAUNCHER_SETTINGS("Open launcher settings"),
}

@Serializable
enum class DrawerSort(val label: String) {
    ALPHABETICAL("Alphabetical"),
    MOST_USED("Most used"),
    RECENTLY_INSTALLED("Recently installed"),
}

@Serializable
data class LauncherSettings(
    // Style
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val accentColor: Long = 0xFF3D5AFE,
    val fontStyle: FontStyle = FontStyle.SYSTEM,
    val iconShape: IconShape = IconShape.CIRCLE,
    val themedIcons: Boolean = false,
    val iconScale: Float = 1f,
    val labelScale: Float = 1f,
    val iconPack: String? = null,
    val darkHomeText: Boolean = false,

    // Home screen
    val homeColumns: Int = 4,
    val homeRows: Int = 6,
    val homePages: Int = 2,
    val showHomeLabels: Boolean = true,
    val lockLayout: Boolean = false,
    val addNewAppsToHome: Boolean = false,
    val wallpaperDim: Float = 0f,
    val hideStatusBar: Boolean = false,
    val pageIndicator: PageIndicatorStyle = PageIndicatorStyle.DOTS,

    // Clock widget
    val clockStyle: ClockStyle = ClockStyle.ORBIT_CIRCLE,
    val followSystemTimeFormat: Boolean = true,
    val use24h: Boolean = false,
    val clockShowBattery: Boolean = true,
    val clockShowAlarm: Boolean = true,
    val widgetOpacity: Float = 0.35f,

    // Dock & search
    val dockEnabled: Boolean = true,
    val dockIcons: Int = 5,
    val dockBackground: Boolean = false,
    val dockOpacity: Float = 0.2f,
    val searchBar: SearchBarPosition = SearchBarPosition.BOTTOM,

    // App drawer
    val drawerColumns: Int = 4,
    val showDrawerLabels: Boolean = true,
    val drawerOpacity: Float = 0.95f,
    val drawerSort: DrawerSort = DrawerSort.ALPHABETICAL,
    val showAzScroller: Boolean = true,
    val showSuggestions: Boolean = true,
    val drawerAutoKeyboard: Boolean = false,
    val hiddenApps: Set<String> = emptySet(),
    val customLabels: Map<String, String> = emptyMap(),

    // Gestures
    val swipeUp: GestureAction = GestureAction.APP_DRAWER,
    val swipeDown: GestureAction = GestureAction.NOTIFICATIONS,
    val doubleTap: GestureAction = GestureAction.NONE,
)

/** A pinned app on the home grid. [x]/[y] are the cell column/row on [page]. */
@Serializable
data class HomeItem(val key: String, val page: Int, val x: Int, val y: Int)

@Serializable
data class HomeLayout(
    val items: List<HomeItem> = emptyList(),
    val dock: List<String> = emptyList(),
)

@Serializable
data class Backup(
    val version: Int = 1,
    val settings: LauncherSettings,
    val layout: HomeLayout? = null,
)

val AccentPresets: List<Long> = listOf(
    0xFF3D5AFE, // indigo
    0xFF1A73E8, // blue
    0xFF0097A7, // cyan
    0xFF00897B, // teal
    0xFF43A047, // green
    0xFF9E9D24, // olive
    0xFFF9A825, // amber
    0xFFFB8C00, // orange
    0xFFE53935, // red
    0xFFD81B60, // pink
    0xFF8E24AA, // purple
    0xFF6D4C41, // brown
    0xFF546E7A, // slate
)
