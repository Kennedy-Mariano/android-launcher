package dev.orbit.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings

/** Builds a sensible first-run layout: dialer, messages, browser, photos, camera in the dock. */
object DefaultLayout {

    fun build(context: Context, apps: List<AppInfo>, settings: LauncherSettings): HomeLayout {
        val pm = context.packageManager
        val byPackage = apps.filter { !it.isWork }.groupBy { it.packageName }

        fun resolve(intent: Intent): String? = runCatching {
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        }.getOrNull()?.let { byPackage[it]?.firstOrNull()?.key }

        fun category(c: String) = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, c)
        fun pkg(p: String) = byPackage[p]?.firstOrNull()?.key

        val dock = listOfNotNull(
            resolve(Intent(Intent.ACTION_DIAL)),
            resolve(category(Intent.CATEGORY_APP_MESSAGING)),
            resolve(category(Intent.CATEGORY_APP_BROWSER))
                ?: resolve(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))),
            resolve(category(Intent.CATEGORY_APP_GALLERY)),
            resolve(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
        ).distinct().take(settings.dockIcons)

        val homeCandidates = listOfNotNull(
            pkg("com.android.vending"),
            resolve(category(Intent.CATEGORY_APP_EMAIL)),
            resolve(category(Intent.CATEGORY_APP_MAPS)),
            resolve(category(Intent.CATEGORY_APP_CALENDAR)),
            resolve(Intent(AlarmClock.ACTION_SHOW_ALARMS)),
            resolve(category(Intent.CATEGORY_APP_MUSIC)),
            resolve(Intent(Settings.ACTION_SETTINGS)),
        ).distinct().filter { it !in dock }

        val cols = settings.homeColumns
        val rows = settings.homeRows
        val items = homeCandidates.take(cols * 2).mapIndexed { i, key ->
            HomeItem(key, page = 0, x = i % cols, y = rows - 1 - i / cols)
        }
        val finalDock = dock.ifEmpty { apps.take(settings.dockIcons).map { it.key } }
        return HomeLayout(items = items, dock = finalDock)
    }
}
