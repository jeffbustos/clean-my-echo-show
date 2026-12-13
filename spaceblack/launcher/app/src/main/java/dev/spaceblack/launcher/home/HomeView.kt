package dev.spaceblack.launcher.home

import android.content.Context
import android.graphics.LinearGradient
import android.graphics.Shader
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.TextView
import dev.spaceblack.launcher.R
import dev.spaceblack.launcher.alarm.AlarmStore
import dev.spaceblack.launcher.alarm.TimerStore
import dev.spaceblack.launcher.core.Fmt
import dev.spaceblack.launcher.core.Prefs
import dev.spaceblack.launcher.data.MarketRepo
import dev.spaceblack.launcher.data.WeatherRepo
import dev.spaceblack.launcher.ui.Tap
import dev.spaceblack.launcher.ui.longPressFeedback
import dev.spaceblack.launcher.ui.MATCH
import dev.spaceblack.launcher.ui.Sb
import dev.spaceblack.launcher.ui.TickerView
import dev.spaceblack.launcher.ui.VoiceLightBar
import dev.spaceblack.launcher.ui.frame
import dev.spaceblack.launcher.ui.icon
import dev.spaceblack.launcher.ui.label
import dev.spaceblack.launcher.ui.place
import dev.spaceblack.launcher.ui.row
import java.util.Date
import kotlin.math.abs

/** Home (D-13): date upper left, weather upper right, central clock, alarm line, continuous translucent ticker. */
class HomeView(ctx: Context, private val actions: Actions) : FrameLayout(ctx) {
    interface Actions { fun openWeather(); fun openMarkets(); fun openAlarms(); fun openTimer(); fun openWeatherSettings() }
    enum class Mode { ACTIVE, AOD, NIGHT }

    var mode = Mode.ACTIVE; private set
    private val weekday = ctx.label("", 30, 500)
    private val date = ctx.label("", 20, 400, Sb.TEXT3)
    private val weatherBox = ctx.frame()
    private val wIcon = ctx.icon(R.drawable.sb_ic_partly, 44)
    private val wTemp = ctx.label("", 48, 500, gravity = Gravity.END)
    private val wDesc = ctx.label("", 17, 400, Sb.TEXT2, gravity = Gravity.END)
    private val wHiLo = ctx.label("", 20, 400, Sb.TEXT3, gravity = Gravity.END)
    private val clock = ctx.label("", 212, 500, gravity = Gravity.CENTER).apply { letterSpacing = -0.028f }
    private val line = ctx.row(0, Gravity.CENTER)
    private val alarmText = ctx.label("", 22, 400, Sb.TEXT2)
    private val timerText = ctx.label("", 22, 400, Sb.TEXT2)
    private val timerSep = ctx.label("|", 22, 400, Sb.TEXT3).apply { setPadding(Sb.px(14), 0, Sb.px(14), 0) }
    private val timerIcon = ctx.icon(R.drawable.sb_ic_clock, 20)
    val ticker = TickerView(ctx)
    val voiceBar = VoiceLightBar(ctx)
    val voiceText = ctx.label("", 24, 500, gravity = Gravity.CENTER)
    private val clockShader = LinearGradient(0f, Sb.pxf(30), 0f, Sb.pxf(200), intArrayOf(0xFFF6F6F8.toInt(), 0xFFDADADF.toInt(), 0xFFB9B9C0.toInt()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)

    init {
        clipChildren = false
        place(weekday, 40, 30, 400); place(date, 40, 70, 400)
        val wr = ctx.row(12, Gravity.END or Gravity.CENTER_VERTICAL).apply { addView(wIcon); addView(wTemp); addView(wDesc) }
        weatherBox.place(wr, 0, 0, 360); weatherBox.place(wHiLo, 0, 51, 360)
        // "Clear" tucks under the degree sign, sharing the temperature's baseline
        listOf(wTemp, wDesc).forEach { it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            wDesc.translationY = (wTemp.top + wTemp.baseline - wDesc.top - wDesc.baseline).toFloat(); wDesc.translationX = Sb.pxf(2) } }
        weatherBox.setOnClickListener { Tap.play(it); if (WeatherRepo.configured(context)) actions.openWeather() else actions.openWeatherSettings() }
        place(weatherBox, 560, 26, 360, 120)
        place(clock, 0, 100, 960)
        line.addView(alarmText); line.addView(timerSep); line.addView(timerIcon); line.addView(timerText)
        timerText.setPadding(Sb.px(8), 0, 0, 0)
        alarmText.setOnClickListener { Tap.play(it); actions.openAlarms() }
        timerText.setOnClickListener { Tap.play(it); actions.openTimer() }
        place(line, 0, 314, 960, 40)
        ticker.onTap = { actions.openMarkets() }
        place(ticker, 28, 396, 904, 56)
        place(voiceBar, 0, 300, 960, 180).visibility = GONE
        place(voiceText, 0, 308, 960).visibility = GONE
        refresh()
    }

    /** Called once a minute and when data changes. No seconds are shown (P-02). */
    fun refresh() {
        val now = Date(); val c = context
        weekday.text = Fmt.weekday(now); date.text = Fmt.date(now)
        clock.text = Fmt.clock(c, now)
        clock.paint.shader = if (mode == Mode.ACTIVE) clockShader else null
        clock.setTextColor(when (mode) { Mode.ACTIVE -> Sb.TEXT; Mode.AOD -> Sb.AOD_TEXT; Mode.NIGHT -> Sb.NIGHT_TEXT })
        clock.invalidate()

        val next = AlarmStore.next(c)
        // No AM/PM under the clock (owner, 2026-11-29): the line shows only the next alarm and a running timer
        alarmText.text = if (next != null) {
            val (t, ap) = Fmt.hm(c, next.first.hour, next.first.minute); "Alarm $t${if (ap.isNotEmpty()) " $ap" else ""}"
        } else ""
        alarmText.visibility = if (next != null) VISIBLE else GONE
        val tm = TimerStore.get(c)
        val showTimer = tm != null && mode == Mode.ACTIVE
        listOf(timerIcon, timerText).forEach { it.visibility = if (showTimer) VISIBLE else GONE }
        timerSep.visibility = if (showTimer && next != null) VISIBLE else GONE
        if (showTimer) timerText.text = "${tm!!.label} ${Fmt.mmss(tm.remaining())}"
        if (alarmText.text.isEmpty() && !showTimer) line.visibility = INVISIBLE else line.visibility = VISIBLE
        val subColor = when (mode) { Mode.ACTIVE -> Sb.TEXT2; Mode.AOD -> 0xFF6E6E73.toInt(); Mode.NIGHT -> 0xFF4E4643.toInt() }
        alarmText.setTextColor(subColor)

        val w = WeatherRepo.current
        if (w != null) {
            wIcon.setImageResource(WeatherRepo.icon(w.code, w.isDay)); wIcon.visibility = VISIBLE
            wTemp.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Sb.pxf(48)); wTemp.setTextColor(Sb.TEXT)
            wTemp.text = "${w.temp}°"; wDesc.text = WeatherRepo.describe(w.code)
            val margin = -Sb.px(4) - wTemp.paint.measureText("°").toInt()
            (wDesc.layoutParams as? android.widget.LinearLayout.LayoutParams)?.let {
                if (it.leftMargin != margin) { it.leftMargin = margin; wDesc.layoutParams = it } }   // setting it always forces a layout pass
            wHiLo.text = "H: ${w.hi}°  L: ${w.lo}°"
        } else if (!WeatherRepo.configured(c)) {
            wIcon.visibility = GONE; wTemp.text = ""; wDesc.text = ""; wHiLo.text = ""
            wTemp.text = "Set weather location"; wTemp.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Sb.pxf(19)); wTemp.setTextColor(Sb.TEXT2)
        }
        refreshTicker()
    }

    /** The once-a-second update while a timer runs: only the timer text changes, so don't redo the whole of Home. */
    fun refreshTimer(tm: TimerStore.State) {
        if (mode != Mode.ACTIVE || timerText.visibility != VISIBLE) { refresh(); return }
        timerText.text = "${tm.label} ${Fmt.mmss(tm.remaining())}"
    }

    fun refreshTicker() {
        val p = Prefs.of(context)
        if (!p.tickerOn || mode != Mode.ACTIVE || voiceBar.visibility == VISIBLE) {
            ticker.visibility = GONE
            return
        }
        val groups = listOf("Indexes" to p.tickerIndexes, "Crypto" to p.tickerCrypto, "Stocks" to p.tickerStocks).mapNotNull { (n, s) ->
            val items = MarketRepo.list(s).mapNotNull { sym -> MarketRepo.quotes[sym]?.let { TickerView.Item(sym, MarketRepo.pct(it), it.changePct >= 0) } }
            if (items.isEmpty()) null else TickerView.Group(n, items)
        }
        ticker.setData(groups)
        val show = groups.isNotEmpty()
        ticker.visibility = if (show) VISIBLE else GONE
    }

    /** Always-On and Night hide texture, weather and ticker; restoring fades back in (400 ms). */
    fun setMode(m: Mode, refreshContent: Boolean = true) {
        if (m == mode) return
        mode = m
        val active = m == Mode.ACTIVE
        weatherBox.animate().alpha(if (active) 1f else 0f).setDuration(Sb.T_DIM).start()
        weekday.setTextColor(if (active) Sb.TEXT else Sb.AOD_TEXT)
        weekday.visibility = if (m == Mode.NIGHT) INVISIBLE else VISIBLE
        date.visibility = if (m == Mode.NIGHT) INVISIBLE else VISIBLE
        if (refreshContent) refresh()
        ticker.setRunning(active && ticker.visibility == VISIBLE)
    }

    /** Hide the ticker while a temporary overlay (volume, toast, voice) occupies the bottom edge. */
    fun overlayActive(on: Boolean) { ticker.animate().alpha(if (on) 0f else 1f).setDuration(Sb.T_NOTIFY).start() }

    fun showVoice(state: VoiceLightBar.State, text: String) {
        val on = state != VoiceLightBar.State.IDLE
        voiceBar.visibility = if (on) VISIBLE else GONE
        voiceText.visibility = if (on) VISIBLE else GONE
        line.visibility = if (on) INVISIBLE else VISIBLE
        voiceBar.state = state; voiceText.text = text
        refreshTicker()
    }
}

/**
 * Home pager (P-01): Music | Home | Smart Home, wallpaper stays still while pages slide (250 ms).
 * Vertical swipes on the Home page open the app drawer (up) and Quick Controls (down).
 */
class HomePager(ctx: Context, private val pages: List<View>, private val onVertical: (up: Boolean) -> Unit, private val onPage: (Int) -> Unit) : FrameLayout(ctx) {
    var index = 1; private set
    private var downX = 0f; private var downY = 0f; private var dragging = 0  // 0 none, 1 horizontal, 2 vertical
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop * 2
    private var vt: VelocityTracker? = null
    private var pointer = MotionEvent.INVALID_POINTER_ID   // the finger that started the gesture; a second finger is ignored
    private fun MotionEvent.dx() = findPointerIndex(pointer).takeIf { it >= 0 }?.let { getX(it) - downX }
    private fun MotionEvent.dy() = findPointerIndex(pointer).takeIf { it >= 0 }?.let { getY(it) - downY }
    private fun putBack() { if (dragging == 1) settleHorizontal(index) else if (dragging == 2) settle(); dragging = 0; pointer = MotionEvent.INVALID_POINTER_ID }

    init { pages.forEach { addView(it, LayoutParams(MATCH, MATCH)) }; layoutPages(0f) }

    private fun layoutPages(drag: Float) {
        val w = (width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels).toFloat()
        pages.forEachIndexed { i, v -> v.translationX = (i - index) * w + drag }
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { pages.forEach { it.animate().cancel() }; layoutPages(0f) }

    fun goTo(i: Int, animate: Boolean = true) {
        index = i.coerceIn(0, pages.size - 1)
        positionPages(animate)
        onPage(index)
    }

    private fun settleHorizontal(target: Int) {
        val next = target.coerceIn(pages.indices)
        if (next == index) positionPages(true) else goTo(next)
    }

    private fun positionPages(animate: Boolean) {
        // Before the first layout the pager's width is still 0, which stacked every page on the clock on a cold start
        val w = (width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels).toFloat()
        pages.forEachIndexed { k, v ->
            val x = (k - index) * w
            if (animate && v.translationX != x) {
                v.animate().translationX(x).setDuration(Sb.T_SWIPE).start()
            } else {
                v.animate().cancel()
                v.translationX = x
            }
        }
    }

    /** A swipe up lifts the clock with the finger (half the distance, fading), so it is already on its way out when the
     *  drawer rises (MainActivity.open). */
    private fun lift(dy: Float) {
        val y = (dy.coerceAtMost(0f) * 0.5f).coerceAtLeast(-Sb.pxf(LIFT))
        translationY = y; alpha = 1f + y / Sb.pxf(LIFT) * 0.6f
    }

    private fun settle() { if (translationY != 0f || alpha != 1f) animate().translationY(0f).alpha(1f).setDuration(Sb.T_DIALOG).start() }

    companion object { const val LIFT = 160 }   // how far the clock rises as it leaves for the drawer

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; dragging = 0; pointer = e.getPointerId(0); vt?.recycle(); vt = VelocityTracker.obtain(); vt?.addMovement(e) }
            MotionEvent.ACTION_MOVE -> {
                vt?.addMovement(e)
                val dx = e.dx() ?: return false; val dy = e.dy() ?: return false
                if (dragging == 0 && abs(dx) > slop && abs(dx) > abs(dy) * 1.2f) dragging = 1
                else if (dragging == 0 && index == 1 && abs(dy) > slop && abs(dy) > abs(dx) * 1.2f) dragging = 2
                if (dragging != 0) return true
            }
        }
        return false
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        vt?.addMovement(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> return true
            MotionEvent.ACTION_MOVE -> {
                val dx = e.dx() ?: return true; val dy = e.dy() ?: return true
                if (dragging == 0) { if (abs(dx) > slop && abs(dx) > abs(dy)) dragging = 1 else if (index == 1 && abs(dy) > slop) dragging = 2 }
                if (dragging == 2) lift(dy)
                if (dragging == 1) {
                    var d = dx
                    if ((index == 0 && d > 0) || (index == pages.size - 1 && d < 0)) d *= 0.25f   // resistance at the ends
                    layoutPages(d)
                }
            }
            MotionEvent.ACTION_POINTER_UP -> if (e.getPointerId(e.actionIndex) == pointer) putBack()   // the tracking finger lifted first
            MotionEvent.ACTION_CANCEL -> putBack()
            MotionEvent.ACTION_UP -> {
                vt?.computeCurrentVelocity(1000, Float.MAX_VALUE)
                val vx = vt?.getXVelocity(pointer) ?: 0f; val vy = vt?.getYVelocity(pointer) ?: 0f
                val dx = e.dx() ?: run { dragging = 0; return true }; val dy = e.dy() ?: 0f
                if (dragging == 1) {
                    val target = when {
                        dx < -width / 4f || vx < -1200 -> index + 1     // swipe left: Smart Home side
                        dx > width / 4f || vx > 1200 -> index - 1       // swipe right: Music side
                        else -> index
                    }
                    settleHorizontal(target)
                } else if (dragging == 2 && (abs(dy) > height / 6f || abs(vy) > 1000)) {
                    if (dy > 0) settle()
                    onVertical(dy < 0)   // up: MainActivity carries the lift on into the drawer
                } else if (dragging == 2) settle()
                dragging = 0
            }
        }
        return true
    }
}

