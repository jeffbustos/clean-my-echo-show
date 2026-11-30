package dev.spaceblack.launcher.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Space Black design tokens. All geometry is in "design px": the native 960 x 480 preview grid
 * (DESIGN.md logical units x 2). [px] converts to device pixels so screens match the previews exactly.
 */
object Sb {
    var scale = 1f
        private set

    fun init(ctx: Context) {
        val dm = ctx.resources.displayMetrics
        scale = max(dm.widthPixels, dm.heightPixels) / 960f
        Fonts.init(ctx)
    }

    fun px(v: Number): Int = (v.toFloat() * scale).roundToInt()
    fun pxf(v: Number): Float = v.toFloat() * scale

    // Palette (DESIGN.md Part 1, refined in Part 6)
    const val BG_TOP = 0xFF292A2E.toInt()
    const val BG_MID = 0xFF1C1D20.toInt()
    const val BG_BOTTOM = 0xFF101113.toInt()
    const val PANEL_SOLID = 0xFF2E2F34.toInt()    // opaque panels on every page (owner, 2026-11-29; was #303136 at 78%)
    const val PANEL_EDGE = 0x12FFFFFF
    const val DIALOG = 0xF838393F.toInt()
    const val POPUP = 0xFA3C3D43.toInt()
    const val RAISED = 0xFF45464C.toInt()
    const val INPUT = 0xFF25262A.toInt()
    const val TILE = 0xFF3A3B41.toInt()
    const val TILE_ON = 0xFF59636F.toInt()
    const val TEXT = 0xFFEDEDF0.toInt()
    const val TEXT2 = 0xFFBDBDC3.toInt()
    const val TEXT3 = 0xFF98989D.toInt()
    const val SELECT = 0xFF626D7B.toInt()
    const val FILL = 0xFF8C96A4.toInt()
    const val DANGER = 0xFF754C52.toInt()
    const val DANGER_TEXT = 0xFFD59BA2.toInt()
    const val OK = 0xFFA4BCAE.toInt()
    const val WARN = 0xFFC5B28D.toInt()
    const val ERR = 0xFFD4A0A5.toInt()
    const val UP = 0xFF34C759.toInt()     // ticker and Markets, owner 2026-11-29 (was #9CC3A8)
    const val DOWN = 0xFFFF453A.toInt()   // (was #D59BA2)
    const val WARM = 0xFFC9B48A.toInt()
    const val LINE = 0x14FFFFFF
    const val SCRIM = 0x8C08080A.toInt()
    const val AOD_TEXT = 0xFF8E8E93.toInt()
    const val NIGHT_TEXT = 0xFF6A5D57.toInt()

    // Motion (DESIGN.md Part 6, consistency review)
    const val T_PRESS = 80L
    const val T_DIALOG = 180L
    const val T_NOTIFY = 180L
    const val T_DRAWER = 220L
    const val T_MULTITASK = 220L
    const val T_SWIPE = 250L
    const val T_DIM = 400L
    const val VOLUME_TIMEOUT = 3000L
}

object Fonts {
    private val cache = HashMap<Int, Typeface>()
    private lateinit var app: Context
    fun init(ctx: Context) { app = ctx.applicationContext }

    /** Inter variable font at the given weight (D-12 working typeface). */
    fun inter(weight: Int): Typeface = cache.getOrPut(weight) {
        try {
            Typeface.Builder(app.assets, "fonts/Inter-VF.ttf").setFontVariationSettings("'wght' $weight").build()
        } catch (e: Exception) {
            Typeface.create(Typeface.SANS_SERIF, if (weight >= 600) Typeface.BOLD else Typeface.NORMAL)
        }
    }
}

const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT

fun Context.label(
    text: CharSequence = "", size: Number = 20, weight: Int = 400, color: Int = Sb.TEXT,
    tnum: Boolean = true, tracking: Float = 0f, upper: Boolean = false, gravity: Int = Gravity.START, lines: Int = 1,
): TextView = TextView(this).apply {
    this.text = if (upper) text.toString().uppercase() else text
    setTextSize(TypedValue.COMPLEX_UNIT_PX, Sb.pxf(size))
    typeface = Fonts.inter(weight)
    setTextColor(color)
    includeFontPadding = false
    if (tnum) fontFeatureSettings = "tnum"
    if (tracking != 0f) letterSpacing = tracking / size.toFloat()
    this.gravity = gravity
    if (lines == 1) { isSingleLine = true; ellipsize = TextUtils.TruncateAt.END } else maxLines = lines
}

/** Shared section header: uppercase, bold 700, 22 px, 4.8 px tracking (D-16). */
fun Context.heading(text: String, color: Int = Sb.TEXT2, size: Number = 22) =
    label(text, size, 700, color, tracking = 4.8f * size.toFloat() / 22f, upper = true)

fun Context.groupLabel(text: String) = label(text, 13, 700, Sb.TEXT3, tracking = 2.4f, upper = true)

fun Context.icon(res: Int, size: Number = 24, color: Int = Sb.TEXT2): ImageView = ImageView(this).apply {
    setImageResource(res)
    setColorFilter(color)
    scaleType = ImageView.ScaleType.FIT_CENTER
    layoutParams = FrameLayout.LayoutParams(Sb.px(size), Sb.px(size))
}

fun rounded(color: Int, radius: Number, strokeColor: Int = 0, strokeWidth: Number = 1): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = Sb.pxf(radius)
        if (strokeColor != 0) setStroke(Sb.px(strokeWidth).coerceAtLeast(1), strokeColor)
    }

fun oval(color: Int, strokeColor: Int = 0, strokeWidth: Number = 2): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.OVAL; setColor(color)
    if (strokeColor != 0) setStroke(Sb.px(strokeWidth), strokeColor)
}

/** Absolute placement in design px, matching the preview CSS. */
fun <T : View> ViewGroup.place(v: T, x: Number, y: Number, w: Number = WRAP, h: Number = WRAP): T {
    val lw = if (w.toInt() < 0) w.toInt() else Sb.px(w)
    val lh = if (h.toInt() < 0) h.toInt() else Sb.px(h)
    val lp = FrameLayout.LayoutParams(lw, lh).apply { leftMargin = Sb.px(x); topMargin = Sb.px(y) }
    (v.parent as? ViewGroup)?.removeView(v)
    addView(v, lp)
    return v
}

fun Context.frame(): FrameLayout = FrameLayout(this).apply { clipChildren = false; clipToPadding = false }

fun Context.panel(radius: Number = 24, flat: Boolean = false): FrameLayout = frame().apply {
    if (!flat) background = rounded(Sb.PANEL_SOLID, radius, Sb.PANEL_EDGE)   // flat: full-screen pages, no card
    clipChildren = true; clipToOutline = true   // panel content never spills outside the rounded panel
}

fun Context.row(gap: Number = 0, gravity: Int = Gravity.CENTER_VERTICAL): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL; this.gravity = gravity
    if (gap.toFloat() > 0f) {
        showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
        dividerDrawable = GradientDrawable().apply { setSize(Sb.px(gap), 1); setColor(Color.TRANSPARENT) }
    }
}

fun Context.column(gap: Number = 0): LinearLayout = row(0).apply {
    orientation = LinearLayout.VERTICAL; gravity = Gravity.START
    if (gap.toFloat() > 0f) {
        showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
        dividerDrawable = GradientDrawable().apply { setSize(1, Sb.px(gap)); setColor(Color.TRANSPARENT) }
    }
}

fun Context.hline(): View = View(this).apply { setBackgroundColor(Sb.LINE) }

/** Press feedback: quick dim (80 ms) plus the tap tick and haptic (Tap). */
fun View.pressable(onClick: (View) -> Unit): View {
    isClickable = true
    setOnClickListener { Tap.play(it); onClick(it) }
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> v.animate().alpha(0.72f).setDuration(Sb.T_PRESS).start()
            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> v.animate().alpha(1f).setDuration(Sb.T_PRESS).start()
        }
        false
    }
    return this
}

enum class ButtonKind { NORMAL, PRIMARY, DANGER }

fun Context.button(text: String, kind: ButtonKind = ButtonKind.NORMAL, size: Number = 21, onClick: (View) -> Unit): TextView =
    label(text, size, 500, if (kind == ButtonKind.DANGER) 0xFFF1E3E5.toInt() else Sb.TEXT, gravity = Gravity.CENTER).apply {
        background = rounded(
            when (kind) { ButtonKind.PRIMARY -> Sb.SELECT; ButtonKind.DANGER -> Sb.DANGER; else -> Sb.RAISED }, 16, Sb.PANEL_EDGE,
        )
        pressable(onClick)
    }
