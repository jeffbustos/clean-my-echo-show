package dev.spaceblack.launcher.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import dev.spaceblack.launcher.R
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Brushed titanium wallpaper: static gradient + grain bitmap + vignette, drawn once into a cached bitmap (no live effects). */
class BackgroundView(ctx: Context) : View(ctx) {
    var mode = Mode.TEXTURE
        set(v) { if (field != v) { field = v; invalidate() } }
    enum class Mode { TEXTURE, BLACK }
    private companion object {
        // All full-screen pages use the same artwork. Build it once per display size.
        var wallpaper: Bitmap? = null
    }

    override fun onDraw(c: Canvas) {
        if (mode == Mode.BLACK) { c.drawColor(0xFF050506.toInt()); return }
        val b = wallpaper?.takeIf { it.width == width && it.height == height }
            ?: build().also { wallpaper = it }
        c.drawBitmap(b, 0f, 0f, null)
    }

    private fun build(): Bitmap {
        val w = width.coerceAtLeast(1); val h = height.coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // 165deg gradient, darker toward the bottom (D-13)
        p.shader = LinearGradient(w * 0.37f, 0f, w * 0.63f, h.toFloat(), intArrayOf(Sb.BG_TOP, Sb.BG_MID, Sb.BG_BOTTOM), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        val grain = BitmapFactory.decodeResource(resources, R.drawable.sb_grain, BitmapFactory.Options().apply { inScaled = false })
        if (grain != null) {
            val scaled = Bitmap.createScaledBitmap(grain, w, h, true)
            c.drawBitmap(scaled, 0f, 0f, null)
            if (scaled !== grain) scaled.recycle(); grain.recycle()
        }
        p.shader = RadialGradient(w / 2f, h * 0.35f, w * 0.75f, intArrayOf(0x00000000, 0x00000000, 0x61000000), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        return bmp
    }
}

/** On = blue-gray track with silver thumb on the right. Off = graphite with muted thumb on the left. */
class SbSwitch(ctx: Context, on: Boolean = false, private val onChange: ((Boolean) -> Unit)? = null) : View(ctx) {
    var checked = on
        set(v) { field = v; animateTo(if (v) 1f else 0f) }
    private var pos = if (on) 1f else 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()

    init { isClickable = true; setOnClickListener { Tap.play(this); checked = !checked; onChange?.invoke(checked) } ; contentDescription = "switch" }

    private fun animateTo(t: Float) {
        ValueAnimator.ofFloat(pos, t).setDuration(Sb.T_DIALOG).apply { addUpdateListener { pos = it.animatedValue as Float; invalidate() } }.start()
    }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(Sb.px(70), Sb.px(38))
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        r.set(0f, 0f, w, h)
        p.color = blend(0xFF46474D.toInt(), Sb.SELECT, pos); c.drawRoundRect(r, h / 2, h / 2, p)   // off track visible on the solid panel colour
        val tr = h / 2 - Sb.pxf(5)
        val cx = h / 2 + (w - h) * pos
        p.color = blend(0xFF8A8A90.toInt(), 0xFFE6E6EA.toInt(), pos); c.drawCircle(cx, h / 2, tr, p)
    }
}

fun blend(a: Int, b: Int, t: Float): Int {
    fun ch(s: Int) = ((a shr s and 0xFF) * (1 - t) + (b shr s and 0xFF) * t).toInt() shl s
    return ch(24) or ch(16) or ch(8) or ch(0)
}

/** Track 10 px, blue-gray fill, silver thumb r13, with a larger invisible touch target. Value 0..100. */
class SbSlider(ctx: Context, value: Int = 50, private val onChange: ((Int, Boolean) -> Unit)? = null) : View(ctx) {
    var value = value
        set(v) { field = v.coerceIn(0, 100); invalidate() }
    var showThumb = true
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), Sb.px(44))
    override fun onDraw(c: Canvas) {
        val pad = Sb.pxf(13); val cy = height / 2f; val th = Sb.pxf(5)
        val x = pad + (width - 2 * pad) * value / 100f
        p.color = 0xFF46474D.toInt(); r.set(pad - th, cy - th, width - pad + th, cy + th); c.drawRoundRect(r, th, th, p)   // empty track, visible on the solid panel colour
        p.color = Sb.FILL; r.set(pad - th, cy - th, x, cy + th); c.drawRoundRect(r, th, th, p)
        if (showThumb) {
            p.color = 0x80000000.toInt(); c.drawCircle(x, cy + Sb.pxf(1), Sb.pxf(13), p)
            p.color = 0xFFE2E2E6.toInt(); c.drawCircle(x, cy, Sb.pxf(13), p)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!isEnabled || onChange == null) return false
        val pad = Sb.pxf(13)
        val v = (((e.x - pad) / (width - 2 * pad)) * 100).toInt().coerceIn(0, 100)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { parent.requestDisallowInterceptTouchEvent(true); Tap.play(this); value = v; onChange.invoke(v, false) }
            MotionEvent.ACTION_MOVE -> { value = v; onChange.invoke(v, false) }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { value = v; onChange.invoke(v, true) }
        }
        return true
    }
}

/** Silver arc on a graphite track. Stops animating as soon as it is detached or hidden. */
class LoadingRing(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val anim = ValueAnimator.ofFloat(0f, 360f).setDuration(1100).apply {
        repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator(); addUpdateListener { invalidate() }
    }
    private val ringRect = RectF()
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(Sb.px(84), Sb.px(84))
    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }
    override fun onVisibilityChanged(v: View, vis: Int) { super.onVisibilityChanged(v, vis); if (vis == VISIBLE && isAttachedToWindow) anim.start() else anim.cancel() }
    override fun onDraw(c: Canvas) {
        val s = Sb.pxf(6); p.strokeWidth = s
        val r = ringRect.apply { set(s / 2 + Sb.pxf(1), s / 2 + Sb.pxf(1), width - s / 2 - Sb.pxf(1), height - s / 2 - Sb.pxf(1)) }
        p.color = 0xFF3A3B41.toInt(); c.drawOval(r, p)
        p.color = 0xFFD8D8DC.toInt(); c.drawArc(r, anim.animatedValue as Float - 90f, 110f, false, p)
    }
}

/**
 * Continuous market ticker (O-01: owner chose continuous scrolling). The strip is rendered once into a bitmap and
 * scrolled with a cheap per-frame bitmap draw at a fixed slow speed. It stops entirely when hidden, in Always-On or Night.
 */
class TickerView(ctx: Context) : View(ctx) {
    data class Item(val symbol: String, val change: String, val up: Boolean)
    data class Group(val name: String, val items: List<Item>)

    private var strip: Bitmap? = null
    private var groups: List<Group> = emptyList()
    private var offset = 0f
    private var running = false
    private var lastNs = 0L
    private val speed get() = Sb.pxf(28)  // design px per second: calm, readable
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x0BFFFFFF }
    private val fade = Paint()
    var onTap: (() -> Unit)? = null

    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(now: Long) {
            if (!running) return
            if (!isShown) { running = false; lastNs = 0L; return }
            if (lastNs != 0L) offset += speed * (now - lastNs) / 1e9f
            lastNs = now
            val sw = strip?.width ?: 0
            if (sw > 0 && offset > sw / 2f) offset -= sw / 2f
            invalidate()
            // At 28 design pixels/s, two display refreshes move the strip about one pixel.
            Choreographer.getInstance().postFrameCallbackDelayed(this, 24L)
        }
    }

    init { setLayerType(LAYER_TYPE_HARDWARE, null); isClickable = true; setOnClickListener { Tap.play(this); onTap?.invoke() } }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val f = Sb.pxf(56)
        fade.shader = LinearGradient(0f, 0f, w.toFloat(), 0f, intArrayOf(0, -0x1000000, -0x1000000, 0), floatArrayOf(0f, f / w, 1 - f / w, 1f), Shader.TileMode.CLAMP)
        fade.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
        strip?.recycle(); strip = null
    }

    fun setData(g: List<Group>) {
        if (groups == g) return
        groups = g
        strip = null
        invalidate()
    }

    /** Runs only while actually on screen with data; anything else stops the frame callbacks entirely. */
    fun setRunning(want: Boolean) {
        val r = want && groups.isNotEmpty() && visibility == VISIBLE && isAttachedToWindow
        if (r == running) return
        running = r; lastNs = 0L
        if (r) Choreographer.getInstance().postFrameCallback(frame) else Choreographer.getInstance().removeFrameCallback(frame)
    }

    override fun onVisibilityChanged(v: View, vis: Int) { super.onVisibilityChanged(v, vis); if (vis != VISIBLE) setRunning(false) }
    override fun onDetachedFromWindow() { setRunning(false); super.onDetachedFromWindow() }

    private fun buildStrip(): Bitmap? {
        if (groups.isEmpty() || height == 0) return null
        val cat = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Fonts.inter(700); textSize = Sb.pxf(13); color = Sb.TEXT3; letterSpacing = 0.2f }
        val sym = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Fonts.inter(500); textSize = Sb.pxf(20); color = Sb.TEXT; fontFeatureSettings = "tnum" }
        val chg = Paint(sym).apply { typeface = Fonts.inter(400) }
        fun one(c: Canvas?, x0: Float): Float {
            var x = x0; val base = height / 2f + Sb.pxf(7)
            for (g in groups) {
                x += Sb.pxf(18); val t = g.name.uppercase()
                c?.drawText(t, x, height / 2f + Sb.pxf(5), cat); x += cat.measureText(t) + Sb.pxf(22)
                for (i in g.items) {
                    c?.drawText(i.symbol, x, base, sym); x += sym.measureText(i.symbol + " ")
                    chg.color = if (i.up) Sb.UP else Sb.DOWN
                    c?.drawText(i.change, x, base, chg); x += chg.measureText(i.change) + Sb.pxf(30)
                }
            }
            return x - x0
        }
        val w = one(null, 0f).toInt().coerceAtLeast(width)
        val b = Bitmap.createBitmap(w * 2, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); one(c, 0f); one(c, w.toFloat())
        return b
    }

    override fun onDraw(c: Canvas) {
        val r = Sb.pxf(16)
        c.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, bg)
        val s = strip ?: buildStrip().also { strip = it } ?: return
        val save = c.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
        c.drawBitmap(s, -offset, 0f, null)
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fade)
        c.restoreToCount(save)
    }
}

/**
 * Voice light bar: soft blue/violet glow along the bottom edge with a fluid waveform (D-21).
 * States: LISTEN and SPEAK animate with [level]; PROCESS shows a thin line with a travelling pulse; SUCCESS/ERROR/IDLE settle to a glow.
 */
class VoiceLightBar(ctx: Context) : View(ctx) {
    enum class State { IDLE, LISTEN, PROCESS, SPEAK, SUCCESS, ERROR }
    var state = State.IDLE
        set(v) { field = v; if (v == State.LISTEN || v == State.SPEAK || v == State.PROCESS) start() else invalidate() }
    var level = 0f  // 0..1 audio level from the assistant backend
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var t = 0f
    private val anim = ValueAnimator.ofFloat(0f, 1f).setDuration(1000).apply {
        repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener { t += 0.016f; if (state == State.LISTEN || state == State.SPEAK || state == State.PROCESS) invalidate() else cancel() }
    }
    private var pulse: Shader? = null
    private val pulseMatrix = android.graphics.Matrix()
    private var glow: Shader? = null
    private var bar: Shader? = null
    private var waveShader: Shader? = null
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val wf = w.toFloat(); val hf = h.toFloat()
        glow = RadialGradient(wf / 2, hf, wf * 0.6f, intArrayOf(0x47788CD2, 0x1A8C78D2, 0), floatArrayOf(0f, 0.45f, 0.75f), Shader.TileMode.CLAMP)
        bar = LinearGradient(Sb.pxf(40), 0f, wf - Sb.pxf(40), 0f, intArrayOf(0, 0xFF6F86C9.toInt(), 0xFF9FC7E0.toInt(), 0xFF9A86D6.toInt(), 0), null, Shader.TileMode.CLAMP)
        waveShader = LinearGradient(wf / 2 - Sb.pxf(260), 0f, wf / 2 + Sb.pxf(260), 0f,
            intArrayOf(0, 0xFF8FB4DC.toInt(), 0xFFB9DDEB.toInt(), 0xFFA28FDA.toInt(), 0), floatArrayOf(0f, 0.3f, 0.55f, 0.78f, 1f), Shader.TileMode.CLAMP)
    }
    private fun start() { if (!anim.isRunning && isAttachedToWindow) anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        p.style = Paint.Style.FILL; p.strokeWidth = 0f
        p.shader = glow
        c.drawRect(0f, 0f, w, h, p)
        val barY = h - Sb.pxf(32)
        p.shader = bar
        c.drawRoundRect(Sb.pxf(40), barY, w - Sb.pxf(40), barY + Sb.pxf(3), Sb.pxf(2), Sb.pxf(2), p)
        when (state) {
            State.LISTEN, State.SPEAK -> {
                p.shader = waveShader; p.style = Paint.Style.STROKE; p.strokeWidth = Sb.pxf(3.2f); p.strokeCap = Paint.Cap.ROUND
                val amp = Sb.pxf(10 + 26 * level.coerceIn(0f, 1f))
                path.reset()
                val x0 = w / 2 - Sb.pxf(260); val span = Sb.pxf(520)
                var i = 0
                while (i <= 104) {
                    val u = i / 104f; val env = exp(-((u - 0.5f) * (u - 0.5f)) / 0.03f)
                    val y = barY - Sb.pxf(4) - (amp * env * sin(u * 9 * PI + t * 6) * 0.9f + amp * 0.35f * env * sin(u * 17 * PI - t * 4)).toFloat()
                    if (i == 0) path.moveTo(x0 + span * u, y) else path.lineTo(x0 + span * u, y)
                    i++
                }
                c.drawPath(path, p)
            }
            State.PROCESS -> {
                val u = (sin(t * 2.4) * 0.5 + 0.5).toFloat()
                val cx = w / 2 - Sb.pxf(200) + Sb.pxf(400) * u
                val ps = pulse ?: LinearGradient(-Sb.pxf(160), 0f, Sb.pxf(160), 0f, intArrayOf(0, 0xFF9FC7E0.toInt(), 0xFFE6F1F7.toInt(), 0xFF9FC7E0.toInt(), 0), null, Shader.TileMode.CLAMP).also { pulse = it }
                pulseMatrix.setTranslate(cx, 0f); ps.setLocalMatrix(pulseMatrix); p.shader = ps
                c.drawRoundRect(w / 2 - Sb.pxf(230), barY - Sb.pxf(16), w / 2 + Sb.pxf(230), barY - Sb.pxf(13), Sb.pxf(2), Sb.pxf(2), p)
            }
            else -> Unit
        }
        p.shader = null
    }
}
