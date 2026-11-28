# Orbit Launcher

A clean, highly customizable Android home screen. Its design takes cues from the Moto launcher: a translucent circle clock widget, a tidy dock, a rounded search bar, and an A–Z app drawer. It also has a full **Personalize** settings app.

Built with Kotlin and Jetpack Compose (Material 3). Min SDK 26 (Android 8.0), target SDK 35.

## Features

### Home screen
- **Circle clock widget** with a battery ring. Tap it to flip between the time (with next alarm), battery, and date faces.
- Other clock styles: **large digital**, **analog**, **minimal**, or none.
- Multiple **pages** with dot or line page indicators.
- **Drag and drop** icons: long-press, then drag to a new cell. Drop on an occupied cell to swap, below the grid to move to the dock, or past the screen edge to move to the next or previous page.
- Long-press empty space for **Wallpaper / Personalize / All apps / Lock layout / Home settings**.
- **App shortcuts** in the long-press menu (when Orbit is the default launcher).
- **Rename** any app, **lock the layout**, auto-add newly installed apps.
- Wallpaper dimming, dark text for light wallpapers, hideable status bar.

### Dock & search
- 3–7 dock icons, with an optional frosted background and adjustable opacity.
- Search bar below the dock, at the top of the screen, or hidden. Voice search button.

### App drawer
- Swipe up (or tap search) to open. Swipe down to close.
- Instant search, with web and app store fallback when nothing matches.
- **Suggestions** row with your most-used apps.
- **A–Z fast scroller** with a letter bubble.
- Sort alphabetically, by most used, or by recently installed.
- Adjustable columns, labels, and background opacity.
- **Hide apps** from the drawer and search.

### Style
- Light, dark, or follow system theme.
- **Wallpaper colors** (Material You, Android 12+), or pick from 13 accent colors.
- **Icon shapes**: system, circle, squircle, rounded square, square, teardrop, pebble, leaf, hexagon.
- **Icon packs**: any ADW/Nova-compatible pack.
- **Themed icons** (Android 13+).
- Icon size and label size sliders.
- Font styles: system, sans, serif, monospace, handwritten.

### Gestures
- Configurable **swipe up**, **swipe down**, and **double tap**: app drawer, search, notifications, quick settings, lock screen, launcher settings, or nothing.
- "Lock screen" is only in the **full** build flavor (see below). It uses an accessibility service (*Orbit gestures*) whose only job is to turn the screen off; it reads no screen content.

### Backup
- Export or import all settings and the home layout as a JSON file.
- Reset settings or the layout independently.

## Building

Requirements: JDK 17+ and the Android SDK (platform 35).

```bash
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Install it with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then press Home and choose **Orbit Launcher**, or open **Orbit Settings** from the app list and tap **Set as default**.

### Build flavors
| Flavor | Command | Notes |
|---|---|---|
| `standard` (default) | `./gradlew assembleStandardRelease` | No accessibility service. Sideloads without Google Play Protect blocking it. |
| `full` | `./gradlew assembleFullRelease` | Adds the accessibility service for the "Lock screen" gesture. Play Protect may block sideloading this one. |

### Release signing
Create a `keystore.properties` file in the project root (it is git-ignored):

```
storeFile=orbit-release.jks
storePassword=...
keyAlias=orbit
keyPassword=...
```

Without it, release builds fall back to the debug key. Keep your keystore safe: Android only installs updates signed with the same key.

## Project layout

```
app/src/main/java/dev/orbit/launcher/
├── MainActivity.kt          Home activity (HOME intent)
├── LauncherViewModel.kt     App list, layout editing, drawer state
├── OrbitApp.kt              Application: wires up singletons
├── data/                    Settings model, DataStore persistence, app repository,
│                            icon rendering/shapes, icon packs, default layout
├── system/                  System actions (notifications, wallpaper, search…), lock service
├── ui/home/                 Home screen, grid, dock, page indicator, clock widgets
├── ui/drawer/               App drawer, search, A–Z scroller
├── ui/components/           App icon/tile, long-press menu, search pill
├── ui/theme/                Material 3 theme, accent and dynamic color
└── settings/                Personalize app: settings screens and controls
```

## Not included yet
- Hosting third-party home screen widgets (only the built-in clock widgets).
- Notification dots and folders.
- Weather in the clock widget (it needs an API key and location permission).
