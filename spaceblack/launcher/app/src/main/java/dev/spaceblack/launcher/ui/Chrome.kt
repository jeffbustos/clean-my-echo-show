package dev.spaceblack.launcher.ui

import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import dev.spaceblack.launcher.R

/** What every page can ask of the launcher shell (implemented by MainActivity). */
interface Host {
    val context: Context
    fun back()
    fun home()
    fun multitask()
    fun open(page: Page)
    fun dialog(d: DialogSpec)
    fun toast(text: String, kind: ToastKind = ToastKind.SUCCESS)
    fun timeText(): String
}

/** A full-screen secondary page or overlay hosted inside the launcher activity. */
abstract class Page(val host: Host) {
    val ctx: Context get() = host.context
    open val overlay: Boolean = false          // temporary overlays do not get the navigation bar
    open val navActive: Int = -1               // 2 = Multitask highlighted
    lateinit var root: FrameLayout
    private val clocks = ArrayList<TextView>()

    fun build(): FrameLayout { root = ctx.frame(); onBuild(root); return root }
    protected abstract fun onBuild(r: FrameLayout)
    open fun onShow() {}
    open fun onHide() {}
    open fun onBack(): Boolean = false         // return true when handled inside the page
    open fun onMinute() { val t = host.timeText(); clocks.forEach { it.text = t } }

    /** Shared header: title upper left, time upper right (D-16). */
    protected fun header(r: FrameLayout, title: String, showTime: Boolean = true, small: Boolean = false): TextView? {
        r.place(ctx.heading(title), 40, 32)
        if (!showTime) return null
        val t = ctx.label(host.timeText(), if (small) 20 else 26, if (small) 500 else 600, if (small) Sb.TEXT2 else Sb.TEXT, gravity = Gravity.END)
        clocks += t
        r.place(t, 620, if (small) 32 else 28, 300)
        return t
    }

    protected fun nav(r: FrameLayout) {
        if (overlay) return
        val icons = intArrayOf(R.drawable.sb_ic_back, R.drawable.sb_ic_home_nav, R.drawable.sb_ic_recents_nav)
        val centres = intArrayOf(372, 480, 580)
        for (i in 0..2) {
            val b = ctx.frame()
            if (i == navActive) b.background = rounded(0x1AFFFFFF, 16)
            val ic = ctx.icon(icons[i], 26, Sb.TEXT2)
            b.addView(ic, FrameLayout.LayoutParams(Sb.px(26), Sb.px(26), Gravity.CENTER))
            b.contentDescription = arrayOf("Back", "Home", "Multitask")[i]
            b.pressable { when (i) { 0 -> host.back(); 1 -> host.home(); else -> host.multitask() } }
            r.place(b, centres[i] - 28, 398, 56, 56)
        }
    }

    protected fun leftButton(r: FrameLayout, text: String, kind: ButtonKind = ButtonKind.NORMAL, onClick: (View) -> Unit) =
        r.place(ctx.button(text, kind, onClick = onClick), 28, 398, 184, 56)

    protected fun rightButton(r: FrameLayout, text: String, kind: ButtonKind = ButtonKind.NORMAL, onClick: (View) -> Unit) =
        r.place(ctx.button(text, kind, onClick = onClick), 748, 398, 184, 56)
}

/** Shared empty state: icon circle r54, title 32/600, supporting text 22. */
fun Context.emptyState(iconRes: Int, title: String, body: String): FrameLayout = frame().apply {
    val c = frame().apply { background = oval(0x0FFFFFFF) }
    c.addView(icon(iconRes, 50, Sb.TEXT2), FrameLayout.LayoutParams(Sb.px(50), Sb.px(50), Gravity.CENTER))
    place(c, 426, 0, 108, 108)
    place(label(title, 32, 600, gravity = Gravity.CENTER), 0, 130, 960)
    place(label(body, 22, 400, Sb.TEXT3, gravity = Gravity.CENTER), 0, 176, 960)
}

enum class ToastKind(val icon: Int, val color: Int, val ms: Long) {
    SUCCESS(R.drawable.sb_ic_check_circle, Sb.OK, 2000), INFO(R.drawable.sb_ic_info, Sb.TEXT2, 2000),
    WARNING(R.drawable.sb_ic_alert_tri, Sb.WARN, 4000), ERROR(R.drawable.sb_ic_alert_circle, Sb.ERR, 4000)
}

enum class DialogTone { STANDARD, DESTRUCTIVE, ERROR }

class DialogSpec(
    val iconRes: Int, val title: String, val body: String,
    val cancel: String = "Cancel", val confirm: String, val tone: DialogTone = DialogTone.STANDARD,
    val onConfirm: () -> Unit, val onCancel: () -> Unit = {},
)

/** Builds the dialog view (panel 612 x 296, centred). The host adds scrim, animation and Back handling. */
fun Context.dialogView(d: DialogSpec, dismiss: () -> Unit): FrameLayout = frame().apply {
    background = rounded(Sb.DIALOG, 28, 0x17FFFFFF)
    elevation = Sb.pxf(18)
    val ic = frame().apply { background = oval(if (d.tone == DialogTone.STANDARD) 0xFF4A4B51.toInt() else 0x80754C52.toInt()) }
    val icColor = when (d.tone) { DialogTone.STANDARD -> Sb.TEXT; DialogTone.DESTRUCTIVE -> 0xFFE2B3B9.toInt(); DialogTone.ERROR -> Sb.ERR }
    ic.addView(icon(d.iconRes, 32, icColor), FrameLayout.LayoutParams(Sb.px(32), Sb.px(32), Gravity.CENTER))
    place(ic, 276, 26, 60, 60)
    place(label(d.title, 30, 600, gravity = Gravity.CENTER), 20, 102, 572)
    place(label(d.body, 19, 400, Sb.TEXT2, gravity = Gravity.CENTER, lines = 2).apply { setLineSpacing(Sb.pxf(5), 1f) }, 40, 146, 532)
    place(button(d.cancel) { dismiss(); d.onCancel() }, 32, 212, 264, 56)
    place(button(d.confirm, if (d.tone == DialogTone.DESTRUCTIVE) ButtonKind.DANGER else ButtonKind.PRIMARY) { dismiss(); d.onConfirm() }, 316, 212, 264, 56)
    setOnTouchListener { _, _ -> true }
}

fun Context.toastView(text: String, kind: ToastKind): View = row(14).apply {
    background = rounded(0xF53A3B41.toInt(), 22, Sb.PANEL_EDGE)
    setPadding(Sb.px(22), 0, Sb.px(32), 0)
    addView(icon(kind.icon, 30, kind.color))
    addView(label(text, 23))
    elevation = Sb.pxf(8)
}

/** Swallows touches so content underneath does not react. */
fun View.blockTouches(onOutside: (() -> Unit)? = null): View {
    setOnTouchListener { _, e -> if (e.actionMasked == MotionEvent.ACTION_UP) onOutside?.invoke(); true }
    return this
}
