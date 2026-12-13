package dev.spaceblack.launcher.pages

import android.graphics.Bitmap
import android.util.Log
import dev.spaceblack.launcher.system.TaskPreviews
import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import android.service.notification.StatusBarNotification
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dev.spaceblack.launcher.R
import dev.spaceblack.launcher.core.Bg
import dev.spaceblack.launcher.core.Prefs
import dev.spaceblack.launcher.data.AppEntry
import dev.spaceblack.launcher.data.AppIcons
import dev.spaceblack.launcher.data.Apps
import dev.spaceblack.launcher.data.MarketRepo
import dev.spaceblack.launcher.data.WeatherRepo
import dev.spaceblack.launcher.system.DeviceControls
import dev.spaceblack.launcher.system.NotificationService
import dev.spaceblack.launcher.system.SbAccessibilityService
import dev.spaceblack.launcher.ui.ButtonKind
import dev.spaceblack.launcher.ui.Host
import dev.spaceblack.launcher.ui.MATCH
import dev.spaceblack.launcher.ui.Page
import dev.spaceblack.launcher.ui.Sb
import dev.spaceblack.launcher.ui.SbSlider
import dev.spaceblack.launcher.ui.SbSwitch
import dev.spaceblack.launcher.ui.ToastKind
import dev.spaceblack.launcher.ui.button
import dev.spaceblack.launcher.ui.emptyState
import dev.spaceblack.launcher.ui.frame
import dev.spaceblack.launcher.ui.groupLabel
import dev.spaceblack.launcher.ui.hline
import dev.spaceblack.launcher.ui.icon
import dev.spaceblack.launcher.ui.label
import dev.spaceblack.launcher.ui.oval
import dev.spaceblack.launcher.ui.panel
import dev.spaceblack.launcher.ui.place
import dev.spaceblack.launcher.ui.pressable
import dev.spaceblack.launcher.ui.rounded
import dev.spaceblack.launcher.ui.row
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private fun timeOf(ms: Long) = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ms))

// ------------------------------------------------------------------------------------------------ Markets (D-19)

class MarketsPage(host: Host) : Page(host) {
    private var unsubscribe: (() -> Unit)? = null
    private lateinit var p: FrameLayout
    override fun onBuild(r: FrameLayout) { header(r, "Markets"); p = ctx.panel(); r.place(p, 28, 76, 904, 332); nav(r) }
    override fun onShow() {
        if (unsubscribe == null) unsubscribe = MarketRepo.listen { render() }
        render()
        MarketRepo.refresh(ctx)
    }

    override fun onHide() {
        unsubscribe?.invoke()
        unsubscribe = null
    }

    private fun render() {
        p.removeAllViews()
        val pr = Prefs.of(ctx)
        val cols = listOf("Market Indexes" to pr.tickerIndexes, "Crypto" to pr.tickerCrypto, "Stocks" to pr.tickerStocks)
        if (MarketRepo.quotes.isEmpty()) {
            p.place(ctx.emptyState(R.drawable.sb_ic_chart, if (MarketRepo.error != null) "Market data unavailable" else "Loading markets…", MarketRepo.error?.let { "Check the network connection." } ?: ""), 0, 30, 904, 260)
            return
        }
        cols.forEachIndexed { ci, (title, syms) ->
            val x = 24 + ci * 292
            if (ci > 0) p.place(View(ctx).apply { setBackgroundColor(0x29FFFFFF) }, x - 12, 22, 1, 264)   // 1 px dividers at 16%
            p.place(ctx.label(title, 20, 600), x, 20, 268)
            MarketRepo.list(syms).take(5).forEachIndexed { ri, s ->
                val q = MarketRepo.quotes[s]
                val row = ctx.row(0)
                row.addView(ctx.label(s, 19, 600), LinearLayout.LayoutParams(Sb.px(76), -2))
                row.addView(ctx.label(MarketRepo.price(q), 19, 400, Sb.TEXT2, gravity = Gravity.END), LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(ctx.label(MarketRepo.pct(q), 19, 400, if ((q?.changePct ?: 0.0) >= 0) Sb.UP else Sb.DOWN, gravity = Gravity.END), LinearLayout.LayoutParams(Sb.px(92), -2))
                p.place(row, x, 64 + ri * 46, 268, 30)
            }
        }
        p.place(ctx.label(if (MarketRepo.marketOpen(ctx)) "Market Open" else "Market Closed", 15, 400, Sb.TEXT3), 24, 298, 300)
        if (MarketRepo.updated > 0) p.place(ctx.label("Last updated ${timeOf(MarketRepo.updated)}", 15, 400, Sb.TEXT3, gravity = Gravity.END), 560, 298, 320)
    }
}

// ------------------------------------------------------------------------------------------------ Weather (D-20, Open-Meteo)

class WeatherPage(host: Host) : Page(host) {
    private var unsubscribe: (() -> Unit)? = null
    private lateinit var p: FrameLayout
    override fun onBuild(r: FrameLayout) { header(r, "Weather"); p = ctx.panel(); r.place(p, 28, 76, 904, 332); nav(r) }
    override fun onShow() {
        if (unsubscribe == null) unsubscribe = WeatherRepo.listen { render() }
        render()
        WeatherRepo.refresh(ctx)
    }

    override fun onHide() {
        unsubscribe?.invoke()
        unsubscribe = null
    }

    private fun render() {
        p.removeAllViews()
        val w = WeatherRepo.current
        if (w == null) { p.place(ctx.emptyState(R.drawable.sb_ic_cloud, "No weather yet", WeatherRepo.lastError?.let { "Weather is unavailable right now." } ?: "Loading…"), 0, 30, 904, 260); return }
        p.place(ctx.label(Prefs.of(ctx).weatherPlace.substringBefore(','), 21, 600), 26, 20, 290)
        val t = ctx.row(10); t.addView(ctx.label("${w.temp}°", 92, 500).apply { letterSpacing = -0.03f }); t.addView(ctx.icon(WeatherRepo.icon(w.code, w.isDay), 64))
        p.place(t, 24, 52, 300, 100)
        p.place(ctx.label(WeatherRepo.describe(w.code), 21), 26, 162, 290)
        p.place(ctx.label("H: ${w.hi}°  L: ${w.lo}°", 18, 400, Sb.TEXT3), 26, 194, 290)
        p.place(ctx.label("Feels like ${w.feels}°", 17, 400, Sb.TEXT2), 26, 240, 290)
        p.place(ctx.label("Humidity ${w.humidity}% · Wind ${w.wind} ${w.windUnit}", 17, 400, Sb.TEXT2), 26, 266, 300)
        p.place(View(ctx).apply { setBackgroundColor(0x1FFFFFFF) }, 330, 22, 1, 264)
        p.place(ctx.label("5-Day Forecast", 21, 600), 360, 20, 300)
        w.days.forEachIndexed { i, d ->
            val c = ctx.frame()
            c.place(ctx.label(d.name, 19, 400, Sb.TEXT2, gravity = Gravity.CENTER), 0, 0, 104)
            val sunny = d.code <= 1
            c.place(ctx.icon(WeatherRepo.icon(d.code), 42, if (sunny) 0xFFCDB98E.toInt() else Sb.TEXT2), 31, 36)
            c.place(ctx.label("${d.hi}°", 24, 600, gravity = Gravity.CENTER), 0, 96, 104)
            c.place(ctx.label("${d.lo}°", 19, 400, Sb.TEXT3, gravity = Gravity.CENTER), 0, 130, 104)
            p.place(c, 360 + i * 104, 80, 104, 160)
        }
        // Attribution required by Open-Meteo (CC BY 4.0), clearly separated from the timestamp
        p.place(ctx.label("Weather data by Open-Meteo.com", 15, 400, Sb.TEXT3), 360, 298, 280)
        p.place(ctx.label("Last updated ${timeOf(w.updated)}", 15, 400, Sb.TEXT3, gravity = Gravity.END), 660, 298, 220)
    }
}

// ------------------------------------------------------------------------------------------------ Notifications (Part 1 + Part 6)

class NotificationsPage(host: Host) : Page(host) {
    private var unsubscribe: (() -> Unit)? = null
    private val renderSoon = Runnable { render() }   // one rebuild per burst, not one per progress update
    private lateinit var list: LinearLayout
    private lateinit var clear: TextView
    private lateinit var empty: FrameLayout
    override fun onBuild(r: FrameLayout) {
        header(r, "Notifications")
        val sv = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false; clipToPadding = false }
        list = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        sv.addView(list); r.place(sv, 28, 76, 904, 332)   // ends at y 408 like every page
        empty = ctx.frame(); r.place(empty, 0, 110, 960, 280)
        nav(r)
        clear = rightButton(r, "Clear All") { NotificationService.clearAll(); Bg.main.postDelayed({ render() }, 300) }
    }

    override fun onShow() {
        if (unsubscribe == null) unsubscribe = NotificationService.listen { Bg.main.removeCallbacks(renderSoon); Bg.main.postDelayed(renderSoon, 300) }
        render()
    }

    override fun onHide() {
        unsubscribe?.invoke()
        unsubscribe = null
        Bg.main.removeCallbacks(renderSoon)
    }

    private fun render() {
        list.removeAllViews(); empty.removeAllViews()
        if (!NotificationService.enabled(ctx)) {
            empty.addView(ctx.emptyState(R.drawable.sb_ic_bell, "Notifications are off", "Tap to allow notification access.")
                .apply { pressable { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
                FrameLayout.LayoutParams(MATCH, MATCH))
            clear.visibility = View.GONE; return
        }
        val items = NotificationService.current()
        clear.visibility = if (items.any { it.isClearable }) View.VISIBLE else View.GONE   // hidden when there is nothing to clear
        if (items.isEmpty()) { empty.addView(ctx.emptyState(R.drawable.sb_ic_bell, "No notifications", "You’re all caught up."), FrameLayout.LayoutParams(MATCH, MATCH)); return }
        items.forEach { list.addView(card(it), LinearLayout.LayoutParams(-1, Sb.px(136)).apply { bottomMargin = Sb.px(16) }) }
    }

    private fun card(n: StatusBarNotification): View {
        val c = ctx.frame().apply { background = rounded(Sb.PANEL_SOLID, 24, Sb.PANEL_EDGE) }
        val ic = ctx.frame().apply { background = rounded(0xFF4A4B51.toInt(), 20) }
        val iv = ImageView(ctx); runCatching { iv.setImageIcon(n.notification.smallIcon); iv.setColorFilter(Sb.TEXT2) }
        ic.addView(iv, FrameLayout.LayoutParams(Sb.px(44), Sb.px(44), Gravity.CENTER)); c.place(ic, 28, 24, 88, 88)
        val app = runCatching { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(n.packageName, 0)).toString() }.getOrDefault(n.packageName)
        val ex = n.notification.extras
        c.place(ctx.label(app.uppercase(), 15, 600, Sb.TEXT3, tracking = 1.8f), 144, 24, 480)
        c.place(ctx.label(ex.getCharSequence("android.title") ?: "", 28, 600), 144, 48, 600)
        c.place(ctx.label(ex.getCharSequence("android.text") ?: "", 21, 400, Sb.TEXT2), 144, 88, 600)
        val age = (System.currentTimeMillis() - n.postTime) / 60_000
        c.place(ctx.label(if (age < 1) "Now" else if (age < 60) "$age min ago" else timeOf(n.postTime), 17, 400, Sb.TEXT3, gravity = Gravity.END), 640, 24, 236)
        // swipe left to dismiss (no individual X in the center); non-dismissible notifications spring back. The card claims
        // the gesture only once it is clearly sideways, so a vertical drag scrolls the list instead of opening the app.
        var downX = 0f; var downY = 0f; var swiping = false
        val slop = android.view.ViewConfiguration.get(ctx).scaledTouchSlop
        c.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; swiping = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (!swiping && abs(dx) > slop && abs(dx) > abs(dy)) { swiping = true; v.parent.requestDisallowInterceptTouchEvent(true) }
                    if (swiping) v.translationX = dx.coerceAtMost(0f)
                }
                MotionEvent.ACTION_UP -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    when {
                        swiping && dx < -Sb.px(200) && n.isClearable -> v.animate().translationX(-v.width.toFloat()).alpha(0f).setDuration(Sb.T_NOTIFY).withEndAction { NotificationService.dismiss(n) }.start()
                        swiping -> v.animate().translationX(0f).setDuration(Sb.T_NOTIFY).start()
                        abs(dx) < slop && abs(dy) < slop -> runCatching { n.notification.contentIntent?.send() }
                    }
                }
                MotionEvent.ACTION_CANCEL -> v.animate().translationX(0f).setDuration(Sb.T_NOTIFY).start()   // the list took over to scroll
            }
            true
        }
        return c
    }
}

// ------------------------------------------------------------------------------------------------ Recent apps (Part 1 + Part 6)

/**
 * Recent apps from usage history, with Android task snapshots when the system supplies one.
 * Swiping a card up or Clear All hides the app here until it is used again
 * ([ClosedRecents], saved across visits) and kills its background processes, never essential services.
 */
class MultitaskPage(host: Host) : Page(host) {
    override val navActive = 2
    private lateinit var stage: FrameLayout
    private lateinit var dots: LinearLayout
    private lateinit var clear: TextView
    private var apps: List<AppEntry> = emptyList()
    private var idx = 0
    private val dismissed = HashSet<String>()
    private val closed = ClosedRecents(host.context)
    @Volatile private var generation = 0
    private data class Preview(val taskId: Int, val bitmap: Bitmap)
    private val previews = mutableMapOf<String, Preview>()
    private val previewViews = mutableMapOf<String, ImageView>()

    private var taskIds = emptyMap<String, Int>()
    private val attempted = mutableSetOf<String>()
    private var loading = false

    override fun onHide() {
        generation++
        taskIds = emptyMap()
        attempted.clear()
        loading = false
        previews.clear()
        previewViews.clear()
    }

    override fun onBuild(r: FrameLayout) {
        header(r, "Recent Apps")
        stage = ctx.frame(); r.place(stage, 0, 88, 960, 290)
        dots = ctx.row(10, Gravity.CENTER); r.place(dots, 0, 384, 960, 10)
        nav(r)
        clear = rightButton(r, "Clear All") {
            val am = ctx.getSystemService(ActivityManager::class.java)
            apps.forEach { runCatching { am.killBackgroundProcesses(it.component.packageName) }; dismissed += it.key; closed.close(it.component.packageName) }
            flyAway(stage.childCount) { render(enter = 0) }
        }
        var downX = 0f; var downY = 0f
        var singleFinger = false
        stage.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; singleFinger = true }
                MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> singleFinger = false
                MotionEvent.ACTION_UP -> {
                    if (!singleFinger) return@setOnTouchListener true
                    singleFinger = false
                    val dx = e.x - downX; val dy = e.y - downY
                    when {
                        dy < -Sb.px(80) && abs(dy) > abs(dx) -> apps.getOrNull(idx)?.let { dismissed += it.key; closed.close(it.component.packageName); runCatching { ctx.getSystemService(ActivityManager::class.java).killBackgroundProcesses(it.component.packageName) }; flyAway(1, centre) { render(enter = 0) } }
                        abs(dx) > Sb.px(60) -> { val d = if (dx < 0) 1 else -1; val n = (idx + d).coerceIn(0, (apps.size - 1).coerceAtLeast(0)); if (n != idx) { idx = n; render(enter = d) } }
                        abs(dx) < 10 && abs(dy) < 10 -> {
                            val hit = android.graphics.Rect()
                            for (i in stage.childCount - 1 downTo 0) {
                                val card = stage.getChildAt(i)
                                val app = card.tag as? AppEntry ?: continue
                                card.getHitRect(hit)
                                if (hit.contains(e.x.toInt(), e.y.toInt())) {
                                    openRecent(app, card)
                                    break
                                }
                            }
                        }
                    }
                }
            }
            true
        }
    }

    private fun openRecent(app: AppEntry, card: View) {
        val preview = previews[app.component.packageName]
        if (preview != null) {
            val am = ctx.getSystemService(ActivityManager::class.java)
            val current = TaskPreviews.taskIds(ctx)[app.component.packageName]
            if (current == preview.taskId && runCatching { am.moveTaskToFront(current, 0) }.isSuccess) return
        }
        Apps.launch(ctx, app, card)
    }

    override fun onShow() {
        val current = ++generation
        taskIds = emptyMap(); attempted.clear(); loading = false
        val usm = ctx.getSystemService(UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        Bg.run({
            val lastUsed = HashMap<String, Long>()
            for (stat in usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 2 * 86_400_000L, now).orEmpty()) {
                if (stat.lastTimeUsed > 0)
                    lastUsed[stat.packageName] = maxOf(lastUsed[stat.packageName] ?: 0L, stat.lastTimeUsed)
            }
            lastUsed
        }) { result ->
            if (current != generation) return@run
            Apps.prepare(ctx) { ready ->
                if (current != generation) return@prepare
                if (!ready) {
                    host.toast("Couldn’t load recent applications.", ToastKind.ERROR)
                    return@prepare
                }
                val all = Apps.all(ctx).filter { it.shortcut == null }.associateBy { it.component.packageName }
                val lastUsed = result.getOrNull().orEmpty().filterKeys { it in all }
                if (result.isSuccess) closed.forget(lastUsed)
                apps = lastUsed.entries.filter { !closed.isClosed(it.key, it.value) }
                    .sortedByDescending { it.value }.mapNotNull { all[it.key] }.take(8)
                showRecentCards(current)
            }
        }
    }

    private fun showRecentCards(current: Int) {
        previews.clear()
        idx = 0; render()
        if (apps.isEmpty()) return
        Bg.run({ TaskPreviews.taskIds(ctx) }) { result ->
            if (current == generation) {
                taskIds = result.getOrDefault(emptyMap())
                loadVisiblePreview()
            }
        }
    }

    private fun loadVisiblePreview() {
        if (loading) return
        val name = sequenceOf(idx, idx - 1, idx + 1)
            .mapNotNull { apps.getOrNull(it)?.component?.packageName }
            .firstOrNull { it in taskIds && it !in attempted } ?: return
        val id = taskIds.getValue(name)
        val current = generation
        attempted += name
        loading = true
        Bg.run({ TaskPreviews.load(id, name) }) { result ->
            if (current != generation) return@run
            loading = false
            result.onSuccess { bitmap ->
                if (bitmap != null) {
                    previews[name] = Preview(id, bitmap)
                    previewViews[name]?.setImageBitmap(bitmap)
                }
            }.onFailure { Log.w("SbRecents", "Snapshot unavailable for task $id", it) }
            loadVisiblePreview()
        }
    }

    private var centre: View? = null

    /** Animate dismissed cards before rebuilding the remaining list. */
    private fun flyAway(count: Int, only: View? = null, then: () -> Unit) {
        val views = if (only != null) listOf(only) else (0 until stage.childCount).map { stage.getChildAt(it) }.take(count.coerceAtLeast(1))
        if (views.isEmpty()) { then(); return }
        views.forEachIndexed { i, v -> v.animate().translationY(-Sb.pxf(260)).alpha(0f).setStartDelay(i * 30L).setDuration(Sb.T_MULTITASK)
            .withEndAction(if (i == views.size - 1) Runnable { then() } else null).start() }
    }

    /** enter: 1 = cards arrive from the right (moved forward), -1 = from the left, 0 = the next card settles into the centre. */
    private fun render(enter: Int? = null) {
        stage.removeAllViews(); dots.removeAllViews(); previewViews.clear(); centre = null
        val list = apps.filter { it.key !in dismissed }; apps = list
        clear.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
        if (list.isEmpty()) {
            val needsAccess = !hasUsageAccess()
            // On the empty state itself: pressable on the stage replaced its swipe listener for good
            stage.place(ctx.emptyState(R.drawable.sb_ic_layers, "No recent apps", if (needsAccess) "Tap to allow usage access." else "Recently opened apps will appear here.")
                .apply { if (needsAccess) pressable { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
                0, 50, 960, 240)
            return
        }
        idx = idx.coerceIn(0, list.size - 1)
        for (k in -1..1) {
            val a = list.getOrNull(idx + k) ?: continue
            val centre = k == 0
            val x = when (k) { -1 -> -140; 0 -> 256; else -> 736 }; val w = if (centre) 448 else 364
            val card = ctx.frame().apply { background = rounded(if (centre) 0xFF2F3035.toInt() else 0xFF2A2B30.toInt(), 22, if (centre) 0x73DCDCE2 else 0, 2); alpha = if (centre) 1f else 0.5f }
            val iv = ImageView(ctx)
            card.place(iv, (w - 120) / 2, 52, 120, 120)
            card.clipToOutline = true
            val preview = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
            val name = a.component.packageName
            previews[name]?.let { preview.setImageBitmap(it.bitmap) }
            previewViews[name] = preview
            card.place(preview, 2, 2, w - 4, 220)
            card.tag = a
            stage.place(card, x, 48, w, 224)
            if (centre) this.centre = card
            val labelIcon = ImageView(ctx)
            val lab = ctx.row(10); lab.addView(labelIcon, LinearLayout.LayoutParams(Sb.px(26), Sb.px(26)))
            AppIcons.load(ctx, a, Sb.px(120)) { icon ->
                iv.setImageBitmap(icon)
                labelIcon.setImageBitmap(icon)
            }
            lab.addView(ctx.label(a.label, if (centre) 21 else 20, if (centre) 500 else 400, if (centre) Sb.TEXT else Sb.TEXT2)); lab.alpha = if (centre) 1f else 0.55f
            stage.place(lab, if (k == -1) 40 else x + if (k == 1) 16 else 0, 8, 300, 30)
        }
        loadVisiblePreview()
        if (enter != null) for (i in 0 until stage.childCount) stage.getChildAt(i).let { v ->
            val a = v.alpha
            if (enter == 0) { v.alpha = 0f; v.scaleX = 0.94f; v.scaleY = 0.94f; v.animate().alpha(a).scaleX(1f).scaleY(1f).setDuration(Sb.T_MULTITASK).start() }
            else { v.translationX = Sb.pxf(240) * enter; v.alpha = 0f; v.animate().translationX(0f).alpha(a).setDuration(Sb.T_MULTITASK).start() }
        }
        if (list.size > 1) list.indices.forEach { i -> dots.addView(View(ctx).apply { background = oval(if (i == idx) Sb.TEXT2 else 0xFF55565C.toInt()) }, LinearLayout.LayoutParams(Sb.px(7), Sb.px(7))) }
    }

    private fun hasUsageAccess(): Boolean {
        val aom = ctx.getSystemService(android.app.AppOpsManager::class.java)
        return aom.unsafeCheckOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), ctx.packageName) == android.app.AppOpsManager.MODE_ALLOWED
    }
}

/** Apps closed in Recent Apps, with the time they were closed. Saved, so a closed card stays gone the next time the
 *  page opens, until the app is used again. */
private class ClosedRecents(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("recents_closed", Context.MODE_PRIVATE)
    fun close(pkg: String) { sp.edit().putLong(pkg, System.currentTimeMillis()).apply() }
    fun isClosed(pkg: String, lastUsed: Long) = sp.getLong(pkg, 0L) >= lastUsed
    /** Drops entries for apps used since they were closed, or no longer in the recent window. */
    fun forget(lastUsed: Map<String, Long>) {
        val stale = sp.all.keys.filter { k -> lastUsed[k]?.let { it > sp.getLong(k, 0L) } ?: true }
        if (stale.isNotEmpty()) sp.edit().apply { stale.forEach { remove(it) } }.apply()
    }
}

// ------------------------------------------------------------------------------------------------ Launcher Settings (proposed)

class LauncherSettingsPage(host: Host) : Page(host) {
    override val fullScreen = true
    private lateinit var detail: FrameLayout
    private val sections = listOf(
        R.drawable.sb_ic_check_circle to "Setup", R.drawable.sb_ic_palette to "Appearance", R.drawable.sb_ic_home to "Home & Ticker",
        R.drawable.sb_ic_cloud to "Weather", R.drawable.sb_ic_bulb to "Smart Home", R.drawable.sb_ic_mic to "Voice Assistant", R.drawable.sb_ic_eye_off to "Hidden Apps",
    )
    private var current = 0
    private lateinit var side: LinearLayout

    override fun onBuild(r: FrameLayout) {
        header(r, "Launcher")
        val left = ctx.panel(flat = true); r.place(left, 28, 76, 268, 332)   // panels end at y 408 like the drawer (owner, 2026-11-29)
        side = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }; left.place(side, 10, 12, 248, 308)
        val right = ctx.panel(flat = true); r.place(right, 312, 76, 620, 332)
        r.place(View(ctx).apply { setBackgroundColor(0x14FFFFFF) }, 304, 96, 1, 292)   // divider between the list and the detail
        val sv = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false }
        detail = ctx.frame(); sv.addView(detail); right.place(sv, 0, 0, 620, 332)
        nav(r)
    }

    override fun onShow() { renderSide(); select(current) }

    private fun renderSide() {
        side.removeAllViews()
        sections.forEachIndexed { i, (ic, t) ->
            val on = i == current
            val row = ctx.row(14).apply { setPadding(Sb.px(14), 0, Sb.px(14), 0); background = if (on) rounded(0x8C626D7B.toInt(), 12) else null }
            row.addView(ctx.icon(ic, 22, if (on) Sb.TEXT else Sb.TEXT2)); row.addView(ctx.label(t, 19, 400, if (on) Sb.TEXT else Sb.TEXT2))
            row.pressable { if (i == 6) host.open(HiddenAppsPage(host)) else { current = i; renderSide(); select(i) } }
            side.addView(row, LinearLayout.LayoutParams(-1, Sb.px(44)))
        }
    }

    private var y = 0
    private fun item(label: String, control: View?, sub: String? = null, onClick: (() -> Unit)? = null) {
        val row = ctx.frame()
        if (y > 36) row.place(ctx.hline(), 0, 0, 568, 1)
        row.place(ctx.label(label, 20), 0, if (sub != null) 10 else 21, 380)
        if (sub != null) row.place(ctx.label(sub, 15, 400, Sb.TEXT3), 0, 38, 400)
        if (control is SbSlider) row.place(control, 268, 10, 300)
        else if (control != null) row.addView(control, FrameLayout.LayoutParams(-2, -2, Gravity.END or Gravity.CENTER_VERTICAL))
        onClick?.let { row.pressable { it() } }
        detail.place(row, 26, y, 568, 64); y += 64
    }
    private fun group(t: String) { detail.place(ctx.groupLabel(t), 26, y + 16, 400); y += 36 }
    private fun chevron(v: String) = ctx.row(8).apply { addView(ctx.label(v, 19, 400, Sb.TEXT2)); addView(ctx.icon(R.drawable.sb_ic_chev, 18, Sb.TEXT3)) }
    private fun status(ok: Boolean) = ctx.label(if (ok) "On" else "Set up", 19, 500, if (ok) Sb.OK else Sb.WARN)

    private fun open(action: String) = runCatching { ctx.startActivity(DeviceControls.openSettingsIntent(action, ctx)) }

    private fun select(i: Int) {
        detail.removeAllViews(); y = 0
        val p = Prefs.of(ctx)
        when (i) {
            0 -> {
                group("Permissions Space Black uses")
                item("Notification access", status(NotificationService.enabled(ctx)), "Notifications and Now Playing") { open(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) }
                item("Usage access", status(usageOk()), "Recent apps") { open(Settings.ACTION_USAGE_ACCESS_SETTINGS) }
                item("Modify system settings", status(DeviceControls.canWriteSettings(ctx)), "Brightness and Auto Bright") { open(Settings.ACTION_MANAGE_WRITE_SETTINGS) }
                item("Do Not Disturb access", status(DeviceControls.canSilence(ctx)), "Silent Mode (alarms still ring)") { open(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS) }
                item("Accessibility service", status(SbAccessibilityService.instance != null), "Volume overlay and Sleep") { open(Settings.ACTION_ACCESSIBILITY_SETTINGS) }
                item("Space Black keyboard", status(imeOk()), "System keyboard") { open(Settings.ACTION_INPUT_METHOD_SETTINGS) }
                item("Default Home app", status(isHome()), "Keep Trebuchet installed as fallback") { open(Settings.ACTION_HOME_SETTINGS) }
            }
            1 -> {
                group("App icons")
                item("Brightness", SbSlider(ctx, p.iconBrightness) { v, done -> if (done) p.iconBrightness = v.coerceAtLeast(30) })
                item("Saturation", SbSlider(ctx, p.iconSaturation) { v, done -> if (done) p.iconSaturation = v })
                item("Graphite", SbSlider(ctx, p.iconGraphite) { v, done -> if (done) p.iconGraphite = v }, "Space Black's greys")
                group("Clock and display")
                item("24-hour clock", SbSwitch(ctx, p.use24h) { p.use24h = it })
                item("Automatic Night Mode", SbSwitch(ctx, p.autoNight) { p.autoNight = it }, "Uses the light sensor")
                item("Always-On after", chevron("${p.aodAfterMin} min")) { val o = listOf(1, 2, 5, 10); p.aodAfterMin = o[(o.indexOf(p.aodAfterMin) + 1) % o.size]; select(1) }
                group("Touch")
                item("Tap sound", SbSwitch(ctx, p.tapSound) { p.tapSound = it }, "Soft tick on every button")
            }
            2 -> {
                group("Market ticker")
                item("Show ticker", SbSwitch(ctx, p.tickerOn) { p.tickerOn = it })
                item("Indexes", chevron(p.tickerIndexes)) { host.open(TextInputPage(host, "Indexes", p.tickerIndexes) { p.tickerIndexes = it.uppercase(); MarketRepo.refresh(ctx, true) }) }
                item("Crypto", chevron(p.tickerCrypto)) { host.open(TextInputPage(host, "Crypto", p.tickerCrypto) { p.tickerCrypto = it.uppercase(); MarketRepo.refresh(ctx, true) }) }
                item("Stocks", chevron(p.tickerStocks)) { host.open(TextInputPage(host, "Stocks", p.tickerStocks) { p.tickerStocks = it.uppercase(); MarketRepo.refresh(ctx, true) }) }
                group("Data")
                item("Source", ctx.label("Yahoo Finance", 19, 400, Sb.TEXT2), "Refreshes every 15 minutes while the screen is on")
            }
            3 -> {
                group("Location")
                item("Place", chevron(p.weatherPlace.ifEmpty { "Not set" })) {
                    host.open(TextInputPage(host, "Search city", "") { q ->
                        WeatherRepo.search(q) { res ->
                            val first = res.firstOrNull()
                            if (first == null) host.toast("No place found for “$q”", ToastKind.WARNING)
                            else { p.weatherPlace = first.first; p.weatherLat = first.second; p.weatherLon = first.third; WeatherRepo.refresh(ctx, true); host.toast("Weather set to ${first.first}"); select(3) }
                        }
                    })
                }
                item("Fahrenheit", SbSwitch(ctx, p.fahrenheit) { p.fahrenheit = it; WeatherRepo.refresh(ctx, true) })
                group("Data")
                item("Source", ctx.label("Open-Meteo", 19, 400, Sb.TEXT2), "No account or key · refreshes every 30 minutes")
            }
            4 -> {
                group("Home Assistant")
                item("Address", chevron(p.haUrl.ifEmpty { "Not set" })) { host.open(TextInputPage(host, "Home Assistant address", p.haUrl.ifEmpty { "http://homeassistant.local:8123" }) { p.haUrl = it.trim() }) }
                item("Access token", chevron(if (p.haToken.isEmpty()) "Not set" else "Saved"), "Long-lived token, stored on this device only") {
                    host.open(TextInputPage(host, "Long-lived access token", "", password = true) { p.haToken = it.trim() })
                }
                item("Devices", chevron(if (p.haEntities.isEmpty()) "None" else "${p.haEntities.split(',').size} selected"), "Entity IDs, comma separated, in tile order") {
                    host.open(TextInputPage(host, "Entity IDs", p.haEntities.ifEmpty { "light.bedroom,light.living_room,climate.thermostat" }) { p.haEntities = it.replace(" ", "") })
                }
            }
            5 -> {
                group("Assistant")
                item("Backend", ctx.label("Not selected", 19, 400, Sb.TEXT3), "Backend, wake word and speech recognition are still open")
                item("Overlay style", ctx.label("Light bar", 19, 400, Sb.TEXT2), "Approved design, ready for a backend")
            }
        }
        detail.minimumHeight = Sb.px(y + 20)
    }

    private fun usageOk(): Boolean { val aom = ctx.getSystemService(android.app.AppOpsManager::class.java); return aom.unsafeCheckOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), ctx.packageName) == android.app.AppOpsManager.MODE_ALLOWED }
    private fun imeOk() = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.startsWith(ctx.packageName) == true
    private fun isHome() = ctx.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName == ctx.packageName
}

class HiddenAppsPage(host: Host) : Page(host) {
    override val fullScreen = true
    private lateinit var list: LinearLayout
    private lateinit var empty: FrameLayout
    override fun onBuild(r: FrameLayout) {
        header(r, "Hidden Apps")
        val p = ctx.panel(flat = true); r.place(p, 28, 76, 904, 332)
        val sv = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false }
        list = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }; sv.addView(list); p.place(sv, 0, 0, 904, 332)
        empty = ctx.frame(); r.place(empty, 0, 110, 960, 280)
        nav(r)
    }
    override fun onShow() = render()
    private fun render() {
        list.removeAllViews(); empty.removeAllViews()
        val apps = Apps.hiddenApps(ctx)
        (list.parent.parent as View).visibility = if (apps.isEmpty()) View.GONE else View.VISIBLE
        if (apps.isEmpty()) { empty.addView(ctx.emptyState(R.drawable.sb_ic_eye_off, "No hidden apps", "Apps you hide from the drawer appear here."), FrameLayout.LayoutParams(MATCH, MATCH)); return }
        apps.forEachIndexed { i, a ->
            val row = ctx.frame()
            if (i > 0) row.place(ctx.hline(), 24, 0, 856, 1)
            row.place(ImageView(ctx).apply { setImageBitmap(AppIcons.of(ctx, a, Sb.px(52))) }, 24, 16, 52, 52)
            row.place(ctx.label(a.label, 22), 98, 28, 600)
            // Unhide restores immediately; hiding never disables, uninstalls or deletes data.
            row.place(ctx.button("Unhide", size = 19) { Apps.setHidden(ctx, a, false); render() }, 760, 20, 120, 44)
            list.addView(row, LinearLayout.LayoutParams(-1, Sb.px(84)))
        }
    }
}

/** Single-field text entry using the Space Black keyboard. */
class TextInputPage(host: Host, private val title: String, private val initial: String, private val password: Boolean = false, private val done: (String) -> Unit) : Page(host) {
    private lateinit var field: EditText
    override fun onBuild(r: FrameLayout) {
        header(r, title, small = true)
        field = EditText(ctx).apply {
            setText(initial); setSelection(text.length)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Sb.pxf(22)); typeface = dev.spaceblack.launcher.ui.Fonts.inter(400)
            setTextColor(Sb.TEXT); setHintTextColor(Sb.TEXT3); background = rounded(Sb.INPUT, 16, 0x8CDCDCE2.toInt()); setPadding(Sb.px(20), 0, Sb.px(20), 0)
            isSingleLine = true; imeOptions = EditorInfo.IME_ACTION_DONE
            inputType = if (password) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setOnEditorActionListener { _, a, _ -> if (a == EditorInfo.IME_ACTION_DONE) { finish(); true } else false }
        }
        r.place(field, 28, 76, 904, 64)
    }
    private val showKeyboard = Runnable {
        if (field.isAttachedToWindow && field.hasFocus())
            ctx.getSystemService(InputMethodManager::class.java).showSoftInput(field, 0)
    }
    override fun onShow() {
        Bg.main.removeCallbacks(showKeyboard)
        field.requestFocus()
        Bg.main.postDelayed(showKeyboard, 150)
    }
    override fun onHide() {
        Bg.main.removeCallbacks(showKeyboard)
        ctx.getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(field.windowToken, 0)
    }
    // Save first: back() shows the page underneath, which redraws from the saved value
    private fun finish() { val t = field.text.toString(); done(t); host.back() }
}
