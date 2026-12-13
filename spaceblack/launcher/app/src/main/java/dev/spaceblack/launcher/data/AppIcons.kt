package dev.spaceblack.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import dev.spaceblack.launcher.core.Bg
import dev.spaceblack.launcher.core.Prefs
import kotlin.math.roundToInt

/**
 * App icons in Space Black's style (D-15, owner 2026-11-29, proposal 4D): every icon, other apps' and Space Black's own,
 * is drawn edge to edge in the rounded square (radius 20 at 76 px), in its own colours. The graphite filter is optional
 * (off by default since the owner preferred the colours, 2026-11-29).
 *
 * - Adaptive icons: both layers drawn to the square's edges, the way Android draws them into any launcher shape.
 * - Older icons: their transparent margin is trimmed and the colour along their edge fills the rest of the square.
 * - Filter: the D-15 muting (Launcher Settings brightness and saturation), then the icon's brightness mapped onto
 *   Space Black's graphite ramp, near-black through mid grey to light grey. Launcher Settings' Graphite slider blends
 *   between the muted colour icon (0) and full graphite (100).
 *
 * Nothing is redrawn per app, so a newly installed app gets the same treatment automatically.
 */
object AppIcons {
    private val cache = HashMap<String, Bitmap>()
    private var look = ""   // the Launcher Settings icon values the cached bitmaps were drawn with

    /** Called when apps are installed, updated or removed: drops that package's icons, or every icon for null. */
    private val pending = HashMap<String, MutableList<(Bitmap) -> Unit>>()

    fun clear(pkg: String? = null) {
        if (pkg == null) {
            cache.clear()
            pending.clear()
        } else {
            val prefix = "app:$pkg/"
            cache.keys.removeAll { it.startsWith(prefix) }
            pending.keys.removeAll { it.startsWith(prefix) }
        }
    }

    private fun key(ctx: Context, id: String, size: Int): String {
        val p = Prefs.of(ctx)
        val now = "${p.iconBrightness}/${p.iconSaturation}/${p.iconGraphite}"
        if (now != look) { clear(); look = now }
        return "$id@$size"
    }

    fun of(ctx: Context, app: AppEntry, sizePx: Int): Bitmap =
        cache.getOrPut(key(ctx, "app:" + app.key, sizePx)) { drawApp(ctx, app, sizePx) }

    /** Main-thread cache hits bind immediately. Duplicate misses share one worker render. */
    fun load(ctx: Context, app: AppEntry, sizePx: Int, bind: (Bitmap) -> Unit) {
        val id = key(ctx, "app:" + app.key, sizePx)
        cache[id]?.let { bind(it); return }
        pending[id]?.let { it.add(bind); return }
        val callbacks = mutableListOf(bind)
        pending[id] = callbacks
        val appContext = ctx.applicationContext
        Bg.run({ drawApp(appContext, app, sizePx) }) { result ->
            if (pending[id] !== callbacks) return@run
            pending.remove(id)
            result.onSuccess { bitmap ->
                cache[id] = bitmap
                callbacks.forEach { it(bitmap) }
            }.onFailure { android.util.Log.w("AppIcons", "Could not load ${app.key}", it) }
        }
    }

    private fun drawApp(ctx: Context, app: AppEntry, sizePx: Int): Bitmap {
        if (app.shortcut?.`package` == "org.cromite.cromite" && app.label == "YouTube") {
            val tile = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(tile)
            val radius = cornerRadius(sizePx)
            canvas.drawRoundRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), radius, radius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            val logo = ctx.getDrawable(dev.spaceblack.launcher.R.drawable.youtube_shortcut)!!
            val inset = (sizePx * 8f / 76f).roundToInt()
            logo.setBounds(inset, inset, sizePx - inset, sizePx - inset)
            logo.draw(canvas)
            return tile
        }
        return render(app.icon(ctx), sizePx, Prefs.of(ctx))
    }

    fun own(ctx: Context, res: Int, sizePx: Int): Bitmap =
        cache.getOrPut(key(ctx, "own:$res", sizePx)) { render(ctx.getDrawable(res)!!, sizePx, Prefs.of(ctx)) }

    private fun cornerRadius(size: Int) = 20f * size / 76f

    private fun render(d: Drawable, s: Int, p: Prefs): Bitmap {
        val full = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(full)
        if (d is AdaptiveIconDrawable) {
            val e = s / 4                                  // layers are 108 units with the inner 72 showing
            d.background?.let { it.setBounds(-e, -e, s + e, s + e); it.draw(c) }
            d.foreground?.let { it.setBounds(-e, -e, s + e, s + e); it.draw(c) }
        } else drawLegacy(c, d, s)
        graphite(full, p)
        // clip to the rounded square (antialiased) by painting it with the icon as its shader
        val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val r = cornerRadius(s)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(full, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        Canvas(out).drawRoundRect(RectF(0f, 0f, s.toFloat(), s.toFloat()), r, r, paint)
        full.recycle()
        return out
    }

    /** Trims an older icon's transparent margin, fills the square with the colour along its edge and draws it to fill. */
    private fun drawLegacy(c: Canvas, d: Drawable, s: Int) {
        val n = s * 2
        val raw = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, n, n); d.draw(Canvas(raw))
        val px = IntArray(n * n); raw.getPixels(px, 0, n, 0, 0, n, n)
        var l = n; var t = n; var rr = -1; var b = -1
        for (y in 0 until n) for (x in 0 until n) if (Color.alpha(px[y * n + x]) > 32) { if (x < l) l = x; if (x > rr) rr = x; if (y < t) t = y; if (y > b) b = y }
        if (rr < 0) { raw.recycle(); return }
        // square crop around the opaque area
        val w = rr - l + 1; val h = b - t + 1; val side = maxOf(w, h)
        val cl = l - (side - w) / 2; val ct = t - (side - h) / 2
        // average colour of the opaque pixels in a 4 px band inside the crop's edge
        var sr = 0L; var sg = 0L; var sb = 0L; var cnt = 0
        for (y in ct until ct + side) for (x in cl until cl + side) {
            if (x !in 0 until n || y !in 0 until n) continue
            val edge = minOf(x - cl, y - ct, cl + side - 1 - x, ct + side - 1 - y)
            val v = px[y * n + x]
            if (edge < 4 && Color.alpha(v) > 200) { sr += Color.red(v); sg += Color.green(v); sb += Color.blue(v); cnt++ }
        }
        if (cnt > 0) c.drawColor(Color.rgb((sr / cnt).toInt(), (sg / cnt).toInt(), (sb / cnt).toInt()))
        else c.drawColor(0xFF4A4B51.toInt())
        c.drawBitmap(raw, Rect(cl, ct, cl + side, ct + side), Rect(0, 0, s, s), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        raw.recycle()
    }

    // Graphite ramp (proposal 4D): brightness 0 -> 0.06, 0.5 -> 0.26, 1 -> 0.74, with a faint blue cast like the panels
    private val RAMP = arrayOf(floatArrayOf(0.06f, 0.26f, 0.74f), floatArrayOf(0.062f, 0.264f, 0.74f), floatArrayOf(0.07f, 0.28f, 0.76f))

    private fun ramp(ch: Int, v: Float): Float { val k = RAMP[ch]; return if (v < 0.5f) k[0] + (k[1] - k[0]) * v * 2f else k[1] + (k[2] - k[1]) * (v - 0.5f) * 2f }

    private fun graphite(bmp: Bitmap, p: Prefs) {
        if (p.iconBrightness == 100 && p.iconSaturation == 100 && p.iconGraphite == 0) return
        val s = bmp.width; val px = IntArray(s * s); bmp.getPixels(px, 0, s, 0, 0, s, s)
        val bright = p.iconBrightness / 100f; val sat = p.iconSaturation / 100f; val g = p.iconGraphite / 100f
        for (i in px.indices) {
            val v = px[i]; val a = Color.alpha(v); if (a == 0) continue
            // getPixels returns unpremultiplied colours, so each channel can be filtered on its own
            var r = Color.red(v) / 255f; var gr = Color.green(v) / 255f; var b = Color.blue(v) / 255f
            // D-15 muting, as ColorMatrix.setSaturation then a brightness scale
            val l0 = 0.213f * r + 0.715f * gr + 0.072f * b
            r = (l0 + (r - l0) * sat) * bright; gr = (l0 + (gr - l0) * sat) * bright; b = (l0 + (b - l0) * sat) * bright
            if (g > 0f) {
                val l = (0.2126f * r + 0.7152f * gr + 0.0722f * b).coerceIn(0f, 1f)
                r += (ramp(0, l) - r) * g; gr += (ramp(1, l) - gr) * g; b += (ramp(2, l) - b) * g
            }
            px[i] = Color.argb(a, (r.coerceIn(0f, 1f) * 255).roundToInt(), (gr.coerceIn(0f, 1f) * 255).roundToInt(), (b.coerceIn(0f, 1f) * 255).roundToInt())
        }
        bmp.setPixels(px, 0, s, 0, 0, s, s)
    }
}
