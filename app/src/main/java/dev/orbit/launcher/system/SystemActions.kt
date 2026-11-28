package dev.orbit.launcher.system

import android.annotation.SuppressLint
import android.app.Activity
import android.app.SearchManager
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.Toast
import dev.orbit.launcher.BuildConfig
import dev.orbit.launcher.settings.SettingsActivity

object SystemActions {

    private fun Context.startSafely(intent: Intent): Boolean = try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }

    @SuppressLint("WrongConstant")
    private fun statusBar(context: Context, method: String) {
        runCatching {
            val service = context.getSystemService("statusbar")
            Class.forName("android.app.StatusBarManager").getMethod(method).invoke(service)
        }
    }

    fun expandNotifications(context: Context) = statusBar(context, "expandNotificationsPanel")

    fun expandQuickSettings(context: Context) = statusBar(context, "expandSettingsPanel")

    fun openLauncherSettings(context: Context) {
        context.startSafely(Intent(context, SettingsActivity::class.java))
    }

    fun openWallpaperPicker(context: Context) {
        val intent = Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Choose wallpaper")
        if (!context.startSafely(intent)) toast(context, "No wallpaper picker found")
    }

    fun lockScreen(context: Context) {
        if (!BuildConfig.HAS_LOCK_GESTURE) {
            toast(context, "Lock screen gesture isn't included in this build")
            return
        }
        if (LockScreenService.lock()) return
        toast(context, "Turn on “Orbit gestures” to lock the screen with a gesture")
        context.startSafely(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    fun openAccessibilitySettings(context: Context) {
        context.startSafely(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    fun webSearch(context: Context, query: String) {
        val ok = context.startSafely(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query))
        if (!ok) {
            context.startSafely(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query)))
            )
        }
    }

    fun storeSearch(context: Context, query: String) {
        val ok = context.startSafely(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=" + Uri.encode(query))))
        if (!ok) toast(context, "No app store found")
    }

    fun voiceSearch(context: Context) {
        val ok = context.startSafely(Intent(RecognizerIntent.ACTION_WEB_SEARCH))
        if (!ok) toast(context, "Voice search isn't available")
    }

    fun openClock(context: Context) {
        context.startSafely(Intent(AlarmClock.ACTION_SHOW_ALARMS))
    }

    fun openCalendar(context: Context) {
        context.startSafely(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR))
    }

    fun openBatterySettings(context: Context) {
        context.startSafely(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
    }

    fun isDefaultLauncher(context: Context): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val info = context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        return info?.activityInfo?.packageName == context.packageName
    }

    fun requestDefaultLauncher(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = activity.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                runCatching { activity.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 42) }
                    .onSuccess { return }
            }
        }
        activity.startSafely(Intent(Settings.ACTION_HOME_SETTINGS))
    }

    fun toast(context: Context, text: String) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }
}
