package dev.orbit.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.orbit.launcher.ui.home.HomeScreen
import dev.orbit.launcher.ui.theme.LocalIconLoader
import dev.orbit.launcher.ui.theme.OrbitTheme
import dev.orbit.launcher.ui.theme.isDark

class MainActivity : ComponentActivity() {

    private val vm: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        // The home screen is the root: back never leaves it.
        onBackPressedDispatcher.addCallback(this) { }

        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val drawerOpen by vm.drawerOpen.collectAsStateWithLifecycle()
            OrbitTheme(settings) {
                val dark = isDark(settings)
                LaunchedEffect(settings.hideStatusBar, settings.darkHomeText, drawerOpen, dark, settings.drawerOpacity) {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    if (settings.hideStatusBar && !drawerOpen) {
                        controller.hide(WindowInsetsCompat.Type.statusBars())
                        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    } else {
                        controller.show(WindowInsetsCompat.Type.statusBars())
                    }
                    val lightBars = if (drawerOpen) !dark && settings.drawerOpacity > 0.5f else settings.darkHomeText
                    controller.isAppearanceLightStatusBars = lightBars
                    controller.isAppearanceLightNavigationBars = lightBars
                }
                CompositionLocalProvider(LocalIconLoader provides orbit.icons) {
                    HomeScreen(vm)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            vm.onHomePressed()
        }
    }

    override fun onResume() {
        super.onResume()
        orbit.apps.refresh()
    }

    override fun onStop() {
        super.onStop()
        // Return to a clean home screen when the user comes back.
        vm.closeDrawer()
    }
}
