package dev.orbit.launcher.data

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.drawable.Drawable
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.util.concurrent.ConcurrentHashMap

data class IconPack(val packageName: String, val label: String)

/** Discovers and loads ADW/Nova-compatible icon packs (appfilter.xml). */
class IconPackManager(private val context: Context) {

    private val loaded = ConcurrentHashMap<String, LoadedIconPack>()

    fun installed(): List<IconPack> {
        val pm = context.packageManager
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.teslacoilsw.launcher.THEME",
            "com.gau.go.launcherex.theme",
            "com.anddoes.launcher.THEME",
        )
        return actions
            .flatMap { runCatching { pm.queryIntentActivities(Intent(it), 0) }.getOrDefault(emptyList()) }
            .map { IconPack(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun get(packageName: String): LoadedIconPack? =
        loaded[packageName] ?: runCatching { LoadedIconPack.load(context, packageName) }
            .getOrNull()?.also { loaded[packageName] = it }

    fun clear() = loaded.clear()
}

class LoadedIconPack private constructor(
    private val packageName: String,
    private val res: Resources,
    private val map: Map<String, String>,
) {
    @SuppressLint("DiscouragedApi")
    fun drawable(component: ComponentName, density: Int): Drawable? {
        val name = map[component.flattenToString()] ?: return null
        val id = res.getIdentifier(name, "drawable", packageName)
        if (id == 0) return null
        return runCatching { res.getDrawableForDensity(id, density, null) }.getOrNull()
    }

    companion object {
        @SuppressLint("DiscouragedApi")
        fun load(context: Context, packageName: String): LoadedIconPack {
            val res = context.packageManager.getResourcesForApplication(packageName)
            val map = HashMap<String, String>()
            val xmlId = res.getIdentifier("appfilter", "xml", packageName)
            val parser: XmlPullParser? = if (xmlId != 0) res.getXml(xmlId) else runCatching {
                XmlPullParserFactory.newInstance().newPullParser().apply {
                    setInput(res.assets.open("appfilter.xml"), "utf-8")
                }
            }.getOrNull()

            parser?.let { p ->
                var event = p.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && p.name == "item") {
                        val comp = p.getAttributeValue(null, "component")
                        val drawable = p.getAttributeValue(null, "drawable")
                        if (comp != null && drawable != null && comp.startsWith("ComponentInfo{")) {
                            val inner = comp.removePrefix("ComponentInfo{").removeSuffix("}")
                            ComponentName.unflattenFromString(inner)?.let { map[it.flattenToString()] = drawable }
                        }
                    }
                    event = p.next()
                }
            }
            return LoadedIconPack(packageName, res, map)
        }
    }
}
