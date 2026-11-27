package dev.orbit.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Everything that affects how an icon is rendered. Used as part of the cache key. */
data class IconSpec(
    val shape: IconShape,
    val pack: String?,
    val themed: Boolean,
    val themedFg: Int,
    val themedBg: Int,
)

/** Renders app icons with the selected shape / icon pack / themed colors, with an LRU cache. */
class IconLoader(
    private val context: Context,
    private val repo: AppRepository,
    private val packs: IconPackManager,
) {
    private val cache = LruCache<String, ImageBitmap>(600)
    private val densityDpi = context.resources.displayMetrics.densityDpi
    private val sizePx = (72 * context.resources.displayMetrics.density).toInt().coerceIn(96, 256)

    private fun cacheKey(key: String, spec: IconSpec) = "$key|$spec"

    fun cached(key: String, spec: IconSpec): ImageBitmap? = cache.get(cacheKey(key, spec))

    /** Drops cached icons for one package (e.g. after an app update). */
    fun evictPackage(packageName: String) {
        cache.snapshot().keys.filter { it.startsWith("$packageName/") }.forEach { cache.remove(it) }
    }

    fun clear() {
        cache.evictAll()
        packs.clear()
    }

    suspend fun load(app: AppInfo, spec: IconSpec): ImageBitmap {
        cached(app.key, spec)?.let { return it }
        return withContext(Dispatchers.IO) {
            val bmp = runCatching { render(app, spec) }.getOrElse { fallback() }
            cache.put(cacheKey(app.key, spec), bmp)
            bmp
        }
    }

    private fun fallback(): ImageBitmap =
        context.packageManager.defaultActivityIcon.toBitmap(sizePx, sizePx).asImageBitmap()

    private fun render(app: AppInfo, spec: IconSpec): ImageBitmap {
        val packIcon = spec.pack?.let { packs.get(it)?.drawable(app.component, densityDpi) }
        var bitmap = if (packIcon != null) {
            packIcon.toBitmap(sizePx, sizePx)
        } else {
            val drawable = repo.activityInfo(app.key)?.getIcon(densityDpi)
                ?: context.packageManager.defaultActivityIcon
            shapeIcon(drawable, spec, sizePx)
        }
        if (app.isWork) {
            bitmap = context.packageManager
                .getUserBadgedIcon(BitmapDrawable(context.resources, bitmap), app.user)
                .toBitmap(sizePx, sizePx)
        }
        return bitmap.asImageBitmap()
    }

    companion object {
        fun shapeIcon(drawable: Drawable, spec: IconSpec, size: Int): Bitmap {
            val adaptive = drawable as? AdaptiveIconDrawable
            if (spec.shape == IconShape.SYSTEM && !(spec.themed && adaptive != null)) {
                return drawable.toBitmap(size, size)
            }

            // 1. Draw the full-bleed content.
            val content = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(content)
            if (adaptive != null) {
                // Adaptive layers are 108dp with the visible area being the inner 72dp.
                val inset = size / 4
                val monochrome = if (Build.VERSION.SDK_INT >= 33) adaptive.monochrome else null
                if (spec.themed && monochrome != null) {
                    c.drawColor(spec.themedBg)
                    monochrome.setBounds(-inset, -inset, size + inset, size + inset)
                    monochrome.colorFilter = PorterDuffColorFilter(spec.themedFg, PorterDuff.Mode.SRC_IN)
                    monochrome.draw(c)
                } else {
                    adaptive.background?.let {
                        it.setBounds(-inset, -inset, size + inset, size + inset)
                        it.draw(c)
                    }
                    adaptive.foreground?.let {
                        it.setBounds(-inset, -inset, size + inset, size + inset)
                        it.draw(c)
                    }
                }
            } else {
                // Legacy icon: place it on a white plate so every icon matches the chosen shape.
                c.drawColor(if (spec.themed) spec.themedBg else android.graphics.Color.WHITE)
                val pad = (size * 0.16f).toInt()
                val inner = drawable.toBitmap(size - pad * 2, size - pad * 2)
                c.drawBitmap(inner, pad.toFloat(), pad.toFloat(), Paint(Paint.FILTER_BITMAP_FLAG))
            }

            // 2. Mask it with an anti-aliased shape.
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val oc = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val shape = if (spec.shape == IconShape.SYSTEM) IconShape.CIRCLE else spec.shape
            oc.drawPath(IconShapes.path(shape, size.toFloat()), paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            oc.drawBitmap(content, 0f, 0f, paint)
            content.recycle()
            return out
        }
    }
}
