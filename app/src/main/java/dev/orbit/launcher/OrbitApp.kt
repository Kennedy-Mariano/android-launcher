package dev.orbit.launcher

import android.app.Application
import android.content.Context
import dev.orbit.launcher.data.AppRepository
import dev.orbit.launcher.data.IconLoader
import dev.orbit.launcher.data.IconPackManager
import dev.orbit.launcher.data.LauncherStore

class OrbitApp : Application() {
    lateinit var store: LauncherStore
        private set
    lateinit var apps: AppRepository
        private set
    lateinit var iconPacks: IconPackManager
        private set
    lateinit var icons: IconLoader
        private set

    override fun onCreate() {
        super.onCreate()
        store = LauncherStore(this)
        apps = AppRepository(this)
        iconPacks = IconPackManager(this)
        icons = IconLoader(this, apps, iconPacks)
        apps.onPackageUpdated = { pkg ->
            icons.evictPackage(pkg)
            // An updated icon pack should be re-read too.
            iconPacks.clear()
        }
    }
}

val Context.orbit: OrbitApp get() = applicationContext as OrbitApp
