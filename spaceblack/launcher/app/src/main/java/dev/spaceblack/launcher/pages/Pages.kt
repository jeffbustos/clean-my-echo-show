package dev.spaceblack.launcher.pages

import android.content.SharedPreferences
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import dev.spaceblack.launcher.R
import dev.spaceblack.launcher.alarm.Alarm
import dev.spaceblack.launcher.alarm.AlarmStore
import dev.spaceblack.launcher.alarm.TimerStore
import dev.spaceblack.launcher.core.Bg
import dev.spaceblack.launcher.core.Prefs
import dev.spaceblack.launcher.core.Fmt
import dev.spaceblack.launcher.data.AppEntry
import dev.spaceblack.launcher.data.AppIcons
import dev.spaceblack.launcher.data.Apps
import dev.spaceblack.launcher.system.DeviceControls
import dev.spaceblack.launcher.system.SbAccessibilityService
import dev.spaceblack.launcher.ui.Tap
import dev.spaceblack.launcher.ui.longPressFeedback
import dev.spaceblack.launcher.ui.ButtonKind
import dev.spaceblack.launcher.ui.DialogSpec
import dev.spaceblack.launcher.ui.DialogTone
import dev.spaceblack.launcher.ui.Host
import dev.spaceblack.launcher.ui.MATCH
import dev.spaceblack.launcher.ui.Page
import dev.spaceblack.launcher.ui.Sb
import dev.spaceblack.launcher.ui.SbSlider
import dev.spaceblack.launcher.ui.SbSwitch
import dev.spaceblack.launcher.ui.ToastKind
import dev.spaceblack.launcher.ui.blockTouches
import dev.spaceblack.launcher.ui.button
import dev.spaceblack.launcher.ui.emptyState
import dev.spaceblack.launcher.ui.frame
import dev.spaceblack.launcher.ui.heading
import dev.spaceblack.launcher.ui.hline
import dev.spaceblack.launcher.ui.icon
import dev.spaceblack.launcher.ui.label
import dev.spaceblack.launcher.ui.oval
import dev.spaceblack.launcher.ui.panel
import dev.spaceblack.launcher.ui.place
import dev.spaceblack.launcher.ui.pressable
import dev.spaceblack.launcher.ui.rounded
import dev.spaceblack.launcher.ui.row
import kotlin.math.abs

/** Internal entries shown in the drawer next to installed apps (KS ships no clock app). */
enum class Internal(val label: String, val icon: Int) {
    ALARMS("Alarms", R.drawable.sb_app_alarms), TIMER("Timer", R.drawable.sb_app_timer),
    SETTINGS("Launcher", R.drawable.sb_app_launcher)   // full app icons, filtered like every other app (AppIcons)
}

// ------------------------------------------------------------------------------------------------ App drawer (D-15)

class DrawerPage(host: Host) : Page(host) {
    private lateinit var grid: FrameLayout
    private lateinit var dots: LinearLayout
    private var pageIndex = 0
    private var editMode = false
    private var swapFrom: AppEntry? = null
    private val perPage = 10

    override fun onBuild(r: FrameLayout) {
        header(r, "Applications")
        val p = ctx.panel(); r.place(p, 28, 76, 904, 332)    // ends at y 408, with the bar centred below it (owner, 2026-11-29)
        // Horizontal swipe between pages. The grid takes a clearly sideways drag from the icon under the finger (which then
        // gets CANCEL: no click, no long-press), so a swipe works anywhere on the page, not only in the gaps.
        grid = object : FrameLayout(ctx) {
            private var downX = 0f; private var downY = 0f
            private val slop = android.view.ViewConfiguration.get(ctx).scaledTouchSlop
            override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
                if (e.actionMasked == MotionEvent.ACTION_DOWN) { downX = e.x; downY = e.y }
                return e.actionMasked == MotionEvent.ACTION_MOVE && abs(e.x - downX) > slop && abs(e.x - downX) > abs(e.y - downY)
            }
            override fun onTouchEvent(e: MotionEvent): Boolean {
                if (e.actionMasked == MotionEvent.ACTION_DOWN) { downX = e.x; downY = e.y }
                if (e.actionMasked == MotionEvent.ACTION_UP) { val dx = e.x - downX; if (abs(dx) > Sb.px(80)) turn(if (dx < 0) 1 else -1) }
                return true
            }
        }.apply { clipChildren = false; clipToPadding = false }
        p.place(grid, 0, 0, 904, 302)
        dots = ctx.row(8, Gravity.CENTER); p.place(dots, 0, 310, 904, 12)
        nav(r)
    }

    private fun entries(): List<Any> = Apps.visible(ctx) + Internal.values().toList()

    private var renderRequest = 0
    private var pageCount = 1

    override fun onShow() { render() }
    override fun onHide() { renderRequest++ }

    private fun turn(d: Int) {
        val lastPage = pageCount - 1
        val nextPage = (pageIndex + d).coerceIn(0, lastPage)
        if (nextPage == pageIndex) return
        pageIndex = nextPage
        render()
    }

    fun render(highlight: Any? = null) {
        val request = ++renderRequest
        Apps.prepare(ctx) { ready ->
            if (request != renderRequest) return@prepare
            if (ready) bindEntries(highlight)
            else host.toast("Couldn’t load applications.", ToastKind.ERROR)
        }
    }

    private fun bindEntries(highlight: Any?) {
        grid.removeAllViews()
        val all = entries(); val pages = ((all.size + perPage - 1) / perPage).coerceAtLeast(1)
        pageCount = pages
        pageIndex = pageIndex.coerceAtMost(pages - 1)
        all.drop(pageIndex * perPage).take(perPage).forEachIndexed { i, e ->
            val t = ctx.frame()
            val tile = ImageView(ctx)
            val name: String
            when (e) {
                is AppEntry -> {
                    name = e.label
                    AppIcons.load(ctx, e, Sb.px(76), tile::setImageBitmap)
                }
                is Internal -> {
                    name = e.label
                    tile.setImageBitmap(AppIcons.own(ctx, e.icon, Sb.px(76)))
                }
                else -> name = ""
            }
            t.place(tile, 37, 0, 76, 76)
            t.place(ctx.label(name, 18, 400, Sb.TEXT2, gravity = Gravity.CENTER), 0, 86, 150)
            if (highlight != null && highlight != e) t.alpha = 0.32f
            if (editMode && swapFrom == e) tile.foreground = rounded(Color.TRANSPARENT, 20, 0x99FFFFFF.toInt(), 2)
            t.setOnClickListener { Tap.play(it); click(e, tile) }
            t.setOnLongClickListener { it.longPressFeedback(); if (e is AppEntry) menu(e, t); true }
            grid.place(t, 30 + (i % 5) * 170, 26 + (i / 5) * 140, 150, 120)
        }
        dots.removeAllViews()
        if (pages > 1) repeat(pages) { k -> dots.addView(View(ctx).apply { background = oval(if (k == pageIndex) Sb.TEXT2 else 0xFF55565C.toInt()) }, LinearLayout.LayoutParams(Sb.px(7), Sb.px(7))) }
        if (editMode) host.toast("Tap two apps to swap them. Back to finish.", ToastKind.INFO)
    }

    private fun click(e: Any, from: View? = null) {
        if (editMode && e is AppEntry) {
            val from = swapFrom
            if (from == null) { swapFrom = e; render(); return }
            val list = Apps.visible(ctx).toMutableList(); val a = list.indexOf(from); val b = list.indexOf(e)
            if (a >= 0 && b >= 0) { list[a] = e; list[b] = from; Apps.saveOrder(ctx, list + Apps.hiddenApps(ctx)) }
            swapFrom = null; render(); return
        }
        when (e) {
            is AppEntry -> runCatching { Apps.launch(ctx, e, from, fromDrawer = true) }.onFailure { host.toast("Couldn’t open ${e.label}", ToastKind.ERROR) }
            Internal.ALARMS -> host.open(AlarmsPage(host))
            Internal.TIMER -> host.open(TimerPage(host))
            Internal.SETTINGS -> host.open(LauncherSettingsPage(host))
        }
    }

    /** Context menu (Part 1 + IMG_7380): Edit Home Screen, Hide App, App Info, Uninstall (muted red, removable apps only). */
    private fun menu(app: AppEntry, anchor: View) {
        render(app)
        val m = ctx.frame().apply { background = rounded(Sb.POPUP, 18, 0x17FFFFFF); elevation = Sb.pxf(14) }
        val rows = mutableListOf(Triple(R.drawable.sb_ic_grid4, "Edit Home Screen", false), Triple(R.drawable.sb_ic_eye_off, "Hide App", false), Triple(R.drawable.sb_ic_info, "App Info", false))
        if (!app.system && app.shortcut == null) rows += Triple(R.drawable.sb_ic_trash, "Uninstall", true)
        val scrim = ctx.frame().apply { setBackgroundColor(Color.TRANSPARENT) }
        fun close() { (scrim.parent as? FrameLayout)?.removeView(scrim); render() }
        rows.forEachIndexed { i, (ic, t, danger) ->
            val row = ctx.row(16).apply { setPadding(Sb.px(22), 0, Sb.px(22), 0) }
            val c = if (danger) Sb.DANGER_TEXT else Sb.TEXT
            row.addView(ctx.icon(ic, 26, if (danger) Sb.DANGER_TEXT else Sb.TEXT2)); row.addView(ctx.label(t, 22, 400, c))
            row.pressable {
                close()
                when (i) {
                    0 -> { editMode = true; swapFrom = app; render() }
                    1 -> { Apps.setHidden(ctx, app, true); render(); host.toast("${app.label} hidden. Unhide it in Launcher Settings.", ToastKind.INFO) }
                    2 -> ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + app.component.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    3 -> host.dialog(DialogSpec(R.drawable.sb_ic_trash, "Uninstall application?", "${app.label} and its local data\nwill be removed from your device.", confirm = "Uninstall", tone = DialogTone.DESTRUCTIVE,
                        onConfirm = { ctx.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:" + app.component.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }))
                }
            }
            if (i > 0) m.place(ctx.hline(), 22, i * 68, 302, 1)
            m.place(row, 0, i * 68, 346, 68)
        }
        scrim.blockTouches { close() }
        root.place(scrim, 0, 0, 960, 480)
        // anchor beside the selected app, repositioned to avoid clipping
        val loc = IntArray(2); anchor.getLocationInWindow(loc)
        val ax = loc[0] / Sb.scale; val ay = loc[1] / Sb.scale
        val h = rows.size * 68
        val x = if (ax + 150 + 346 < 940) ax + 120 else ax - 346 + 30
        val y = ay.coerceAtMost(470f - h).coerceAtLeast(20f)
        scrim.place(m, x, y, 346, h)
        m.setOnTouchListener { _, _ -> true }
    }

    override fun onBack(): Boolean { if (editMode) { editMode = false; swapFrom = null; render(); return true }; return false }
}

// ------------------------------------------------------------------------------------------------ Quick Controls (D-17)

class QuickControlsPage(host: Host, private val openNotifications: () -> Unit, private val openPower: () -> Unit) : Page(host) {
    override val overlay = true
    private val tiles = ArrayList<Triple<FrameLayout, ImageView, () -> Boolean>>()
    private lateinit var bright: SbSlider
    private lateinit var brightPct: TextView
    private lateinit var vol: SbSlider
    private lateinit var volPct: TextView

    override fun onBuild(r: FrameLayout) {
        header(r, "Quick Controls", showTime = false)
        val hr = ctx.row(22, Gravity.END or Gravity.CENTER_VERTICAL)
        val t = ctx.label(host.timeText(), 26, 600); hr.addView(t)
        hr.addView(ctx.icon(R.drawable.sb_ic_bell, 28).also { it.contentDescription = "Notifications"; it.pressable { openNotifications() } })
        hr.addView(ctx.icon(R.drawable.sb_ic_power, 28).also { it.contentDescription = "Power"; it.pressable { openPower() } })
        r.place(hr, 560, 26, 360, 34)
        val p = ctx.panel(); r.place(p, 28, 76, 904, 372)          // taller panel, so the handle sits near the bottom edge
        val defs = listOf(
            Triple(R.drawable.sb_ic_wifi, "Wi-Fi", { DeviceControls.wifiOn(ctx) } to { on: Boolean -> DeviceControls.setWifi(ctx, on) || run { ctx.startActivity(Intent(Settings.Panel.ACTION_WIFI).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); false } }),
            Triple(R.drawable.sb_ic_bluetooth, "Bluetooth", { DeviceControls.btOn() } to { on: Boolean -> DeviceControls.setBt(on) }),
            Triple(R.drawable.sb_ic_bright_auto, "Auto Bright", { DeviceControls.autoBright(ctx) } to { on: Boolean -> needWrite() && DeviceControls.setAutoBright(ctx, on) }),
            Triple(R.drawable.sb_ic_bell_off, "Silent Mode", { DeviceControls.silent(ctx) } to { on: Boolean -> needDnd() && DeviceControls.setSilent(ctx, on) }),
        )
        defs.forEachIndexed { i, (ic, name, fns) ->
            val box = ctx.frame()
            val iv = ctx.icon(ic, 34)
            box.addView(iv, FrameLayout.LayoutParams(Sb.px(34), Sb.px(34), Gravity.CENTER))
            box.pressable {
                val target = !fns.first()
                if (!fns.second(target)) host.toast("$name couldn’t be changed", ToastKind.WARNING)
                Bg.main.postDelayed({ refresh() }, 400)
            }
            p.place(box, 24 + i * 218, 32, 202, 92)
            p.place(ctx.label(name, 20, 400, Sb.TEXT2, gravity = Gravity.CENTER), 24 + i * 218, 136, 202)
            tiles += Triple(box, iv, fns.first)
        }
        var original = 0
        var applied = 0
        var pending = 0
        var writable = false
        var queued = false
        val flush = Runnable {
            queued = false
            if (pending != applied && DeviceControls.setRawBrightness(ctx, pending)) applied = pending
        }
        bright = SbSlider(ctx, DeviceControls.brightness(ctx)) { v, done ->
            if (writable) {
                brightPct.text = "$v%"
                pending = if (v == (original * 100 + 254) / 255) original else ((v * 255 + 50) / 100).coerceIn(1, 255)
                if (done) {
                    bright.removeCallbacks(flush)
                    flush.run()
                } else if (!queued) {
                    queued = true
                    bright.postOnAnimation(flush)
                }
            } else if (done) { refresh(); needWrite() }
        }.apply {
            onGestureStart = {
                writable = DeviceControls.canWriteSettings(ctx)
                original = DeviceControls.rawBrightness(ctx)
                applied = original
                value = (original * 100 + 254) / 255
            }
            onGestureCancel = {
                removeCallbacks(flush)
                pending = original
                if (writable) flush.run()
                brightPct.text = "$value%"
            }
        }
        brightPct = ctx.label("", 20, 400, Sb.TEXT2, gravity = Gravity.END)
        vol = DeviceControls.volumeSlider(ctx) { v -> volPct.text = "$v%" }
        volPct = ctx.label("", 20, 400, Sb.TEXT2, gravity = Gravity.END)
        listOf(Triple(R.drawable.sb_ic_sun, bright, brightPct), Triple(R.drawable.sb_ic_speaker, vol, volPct)).forEachIndexed { i, (ic, s, pct) ->
            val row = ctx.row(22); row.addView(ctx.icon(ic, 30)); row.addView(s, LinearLayout.LayoutParams(0, Sb.px(44), 1f)); row.addView(pct, LinearLayout.LayoutParams(Sb.px(72), -2))
            p.place(row, 28, 196 + i * 76, 848, 44)   // 24 px closer to the tiles (owner, 2026-11-29)
        }
        val handle = View(ctx).apply { background = rounded(0x66BDBDC3, 3) }
        r.place(handle, 450, 462, 60, 6)            // 14 px under the panel, 12 px above the screen edge
        // swipe up anywhere closes the panel
        var downY = 0f
        r.setOnTouchListener { _, e -> if (e.actionMasked == MotionEvent.ACTION_DOWN) downY = e.y; if (e.actionMasked == MotionEvent.ACTION_UP && downY - e.y > Sb.px(60)) host.back(); true }
    }

    private fun needWrite(): Boolean {
        if (DeviceControls.canWriteSettings(ctx)) return true
        host.dialog(DialogSpec(R.drawable.sb_ic_sun, "Allow brightness control?", "Space Black needs permission to\nmodify system settings.", confirm = "Open Settings",
            onConfirm = { ctx.startActivity(DeviceControls.openSettingsIntent(Settings.ACTION_MANAGE_WRITE_SETTINGS, ctx)) }))
        return false
    }

    private fun needDnd(): Boolean {
        if (DeviceControls.canSilence(ctx)) return true
        host.dialog(DialogSpec(R.drawable.sb_ic_bell_off, "Allow Silent Mode?", "Space Black needs Do Not Disturb access.\nAlarms will still sound.", confirm = "Open Settings",
            onConfirm = { ctx.startActivity(DeviceControls.openSettingsIntent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, ctx)) }))
        return false
    }

    private fun refresh() {
        tiles.forEach { (box, iv, state) -> val on = runCatching { state() }.getOrDefault(false); box.background = rounded(if (on) Sb.TILE_ON else Sb.TILE, 18); iv.setColorFilter(if (on) Sb.TEXT else Sb.TEXT2) }
        bright.value = DeviceControls.brightness(ctx); brightPct.text = "${bright.value}%"
        vol.value = DeviceControls.volume(ctx); volPct.text = "${vol.value}%"
    }

    /** Wi-Fi and Bluetooth finish switching a second or two after the call returns, so the 400 ms re-read above still sees
     *  the old state. These broadcasts carry the real one while the panel is open. */
    private val stateReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: android.content.Context, i: Intent) = refresh()
    }

    override fun onShow() {
        refresh()
        ctx.registerReceiver(stateReceiver, android.content.IntentFilter().apply {
            addAction(android.net.wifi.WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(android.app.NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        })
    }

    override fun onHide() { runCatching { ctx.unregisterReceiver(stateReceiver) } }
}

// ------------------------------------------------------------------------------------------------ Power menu (Part 1)

class PowerPage(host: Host) : Page(host) {
    override val overlay = true
    override fun onBuild(r: FrameLayout) {
        r.setBackgroundColor(Sb.SCRIM); r.blockTouches { host.back() }
        val d = ctx.frame().apply { background = rounded(Sb.DIALOG, 28, 0x17FFFFFF); elevation = Sb.pxf(18); setOnTouchListener { _, _ -> true } }
        r.place(d, 134, 82, 692, 316)
        d.place(ctx.heading("Power", Sb.TEXT).apply { gravity = Gravity.CENTER }, 0, 30, 692)
        d.place(ctx.icon(R.drawable.sb_ic_x, 28).also { it.contentDescription = "Close"; it.pressable { host.back() } }, 636, 22)
        val items = listOf(Triple(R.drawable.sb_ic_moon, "Sleep", 134), Triple(R.drawable.sb_ic_restart, "Restart", 346), Triple(R.drawable.sb_ic_power, "Shut Down", 558))
        items.forEachIndexed { i, (ic, t, cx) ->
            val c = ctx.frame().apply { background = oval(0xFF4A4B51.toInt()) }
            c.addView(ctx.icon(ic, 50, Sb.TEXT), FrameLayout.LayoutParams(Sb.px(50), Sb.px(50), Gravity.CENTER))
            c.pressable { act(i) }
            d.place(c, cx - 60, 104, 120, 120)
            d.place(ctx.label(t, 22, 400, gravity = Gravity.CENTER), cx - 100, 240, 200)
        }
    }

    private fun act(i: Int) {
        when (i) {
            0 -> { host.back(); if (!SbAccessibilityService.sleep()) host.toast("Enable the Space Black accessibility service to use Sleep.", ToastKind.WARNING) }
            else -> {
                val shut = i == 2
                host.dialog(DialogSpec(if (shut) R.drawable.sb_ic_power else R.drawable.sb_ic_restart, if (shut) "Shut down device?" else "Restart device?",
                    if (shut) "Your Echo Show will turn off." else "Your Echo Show will restart.\nAny unsaved changes may be lost.", confirm = if (shut) "Shut Down" else "Restart",
                    onConfirm = {
                        if (!DeviceControls.reboot(shut)) host.dialog(DialogSpec(R.drawable.sb_ic_alert_circle, "Not available", "This needs system privileges.\nUse the hardware button instead.",
                            cancel = "Dismiss", confirm = "OK", tone = DialogTone.ERROR, onConfirm = {}))
                    }))
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ Alarms (D-18)

class AlarmsPage(host: Host) : Page(host) {
    override val fullScreen = true
    private lateinit var list: FrameLayout
    override fun onBuild(r: FrameLayout) {
        header(r, "Alarms")
        list = ctx.panel(flat = true); r.place(list, 28, 76, 904, 332)   // ends at y 408 like the drawer (owner, 2026-11-29)
        nav(r)
    }

    override fun onShow() = render()

    private fun render() {
        list.removeAllViews()
        val alarms = AlarmStore.all(ctx)
        val visible = alarms.take(2)
        visible.forEachIndexed { i, a ->
            val row = ctx.frame().apply { background = rounded(0x0BFFFFFF, 16) }
            val (t, ap) = Fmt.hm(ctx, a.hour, a.minute)
            val tl = ctx.row(8, Gravity.BOTTOM)
            tl.addView(ctx.label(t, 56, 500, if (a.enabled) Sb.TEXT else Sb.TEXT3).apply { letterSpacing = -0.02f })
            if (ap.isNotEmpty()) tl.addView(ctx.label(ap, 20, 400, Sb.TEXT3).apply { setPadding(0, 0, 0, Sb.px(8)) })
            row.place(tl, 26, 14, 230, 70)
            row.place(ctx.label(a.label, 23, 500, if (a.enabled) Sb.TEXT else Sb.TEXT2), 260, 22, 480)
            row.place(ctx.label(a.daysText(), 18, 400, Sb.TEXT3), 260, 54, 480)
            row.place(SbSwitch(ctx, a.enabled) { on -> AlarmStore.upsert(ctx, a.copy(enabled = on)); render() }, 788, 29)
            row.pressable { host.open(AlarmEditPage(host, a)) }
            list.place(row, 20, 24 + i * 108, 864, 96)
        }
        val more = alarms.size - visible.size
        val add = ctx.row(10, Gravity.CENTER).apply { background = rounded(0x09FFFFFF, 16) }
        add.addView(ctx.icon(R.drawable.sb_ic_plus, 22)); add.addView(ctx.label(if (more > 0) "Add Alarm  ·  $more more" else "Add Alarm", 20))
        add.pressable { host.open(AlarmEditPage(host, null)) }
        list.place(add, 20, 24 + visible.size * 108, 864, 64)
        if (more > 0) add.setOnLongClickListener { it.longPressFeedback(); host.open(AllAlarmsPage(host)); true }
    }
}

/** Overflow list when more than two alarms exist (scrolls; same row design). */
class AllAlarmsPage(host: Host) : Page(host) {
    override val fullScreen = true
    override fun onBuild(r: FrameLayout) {
        header(r, "All Alarms")
        val sv = android.widget.ScrollView(ctx).apply { isVerticalScrollBarEnabled = false }
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        AlarmStore.all(ctx).forEach { a ->
            val (t, ap) = Fmt.hm(ctx, a.hour, a.minute)
            val row = ctx.row(24).apply { setPadding(Sb.px(26), 0, Sb.px(26), 0); background = rounded(0x0BFFFFFF, 16) }
            row.addView(ctx.label("$t $ap", 34, 500, if (a.enabled) Sb.TEXT else Sb.TEXT3), LinearLayout.LayoutParams(Sb.px(220), -2))
            row.addView(ctx.label("${a.label} · ${a.daysText()}", 20, 400, Sb.TEXT2), LinearLayout.LayoutParams(0, -2, 1f))
            row.pressable { host.open(AlarmEditPage(host, a)) }
            col.addView(row, LinearLayout.LayoutParams(-1, Sb.px(76)).apply { bottomMargin = Sb.px(12) })
        }
        sv.addView(col); r.place(sv, 28, 76, 904, 332)
        nav(r)
    }
}

/** Alarm editor (Part 1 + Part 6): wheel picker and day chips left; Label, Sound, Snooze, Vibration right. */
class AlarmEditPage(host: Host, private val existing: Alarm?) : Page(host) {
    override val fullScreen = true
    private var a = existing ?: Alarm(AlarmStore.newId(host.context), 7, 0, "Alarm", 0b0011111)
    private lateinit var hours: Wheel
    private lateinit var mins: Wheel
    private lateinit var ampm: Wheel
    private lateinit var right: FrameLayout
    private val use24 get() = dev.spaceblack.launcher.core.Prefs.of(ctx).use24h

    override fun onBuild(r: FrameLayout) {
        header(r, if (existing == null) "New Alarm" else "Edit Alarm")
        val left = ctx.panel(flat = true); r.place(left, 28, 76, 440, 332)   // ends at y 408 like every page (owner, 2026-11-29)
        left.place(View(ctx).apply { background = rounded(0x12FFFFFF, 14) }, 24, 106, 392, 76)
        val hourVals = if (use24) (0..23).map { "%02d".format(it) } else (1..12).map { "%02d".format(it) }
        hours = Wheel(ctx, hourVals, if (use24) a.hour else (if (a.hour % 12 == 0) 11 else a.hour % 12 - 1))
        mins = Wheel(ctx, (0..59).map { "%02d".format(it) }, a.minute)
        ampm = Wheel(ctx, listOf("AM", "PM"), if (a.hour < 12) 0 else 1, wrap = false, small = true)
        left.place(hours, 70, 42, 90, 204); left.place(ctx.label(":", 46, 500, Sb.TEXT3, gravity = Gravity.CENTER), 160, 116, 30)
        left.place(mins, 190, 42, 90, 204)
        if (!use24) left.place(ampm, 300, 42, 80, 204)
        val days = ctx.row(0, Gravity.CENTER_VERTICAL)
        "MTWTFSS".forEachIndexed { i, ch ->
            val c = ctx.label(ch.toString(), 17, 600, gravity = Gravity.CENTER)
            fun paint() { val on = a.days and (1 shl i) != 0; c.background = oval(if (on) Sb.SELECT else 0xFF3E3F45.toInt()); c.setTextColor(if (on) Sb.TEXT else Sb.TEXT3) }
            paint(); c.pressable { a = a.copy(days = a.days xor (1 shl i)); paint() }
            days.addView(c, LinearLayout.LayoutParams(Sb.px(44), Sb.px(44)).apply { if (i > 0) leftMargin = Sb.px(14) })
        }
        left.place(days, 24, 266, 392, 44)
        right = ctx.panel(flat = true); r.place(right, 492, 76, 440, 332)
        r.place(View(ctx).apply { setBackgroundColor(0x14FFFFFF) }, 480, 96, 1, 292)   // divider between the halves
        renderRight()
        leftButton(r, "Cancel") { host.back() }
        rightButton(r, "Save", ButtonKind.PRIMARY) { save() }
        if (existing != null) r.place(ctx.icon(R.drawable.sb_ic_trash, 26, Sb.TEXT3).also { it.contentDescription = "Delete"; it.pressable { confirmDelete() } }, 790, 30)   // left of the header time
        nav(r)
    }

    private fun renderRight() {
        right.removeAllViews()
        // No Vibration row: the Echo Show has no vibration motor (Alarm.vibrate stays in the data for other hardware)
        val rows = listOf("Label" to a.label, "Sound" to a.soundName, "Snooze" to "${a.snoozeMin} min", "Gradual volume" to null)
        rows.forEachIndexed { i, (k, v) ->
            val row = ctx.row(0)
            row.addView(ctx.label(k, 21, 400, Sb.TEXT2), LinearLayout.LayoutParams(0, -2, 1f))
            if (v != null) { row.addView(ctx.label(v, 21)); row.addView(ctx.icon(R.drawable.sb_ic_chev, 18, Sb.TEXT3).apply { setPadding(Sb.px(8), 0, 0, 0) }) }
            else row.addView(SbSwitch(ctx, a.gradual) { on -> a = a.copy(gradual = on) })
            if (v != null) row.pressable { edit(k) }
            if (i > 0) right.place(ctx.hline(), 26, 20 + i * 74, 388, 1)
            right.place(row, 26, 20 + i * 74, 388, 74)
        }
    }

    private fun edit(k: String) {
        when (k) {
            "Label" -> host.open(TextInputPage(host, "Alarm Label", a.label) { a = a.copy(label = it.ifBlank { "Alarm" }); renderRight() })
            "Snooze" -> { val opts = listOf(5, 9, 10, 15, 20); a = a.copy(snoozeMin = opts[(opts.indexOf(a.snoozeMin) + 1) % opts.size]); renderRight() }
            "Sound" -> host.pickRingtone(a.sound) { uri, name -> a = a.copy(sound = uri, soundName = name); renderRight() }
        }
    }

    private fun save() {
        val h = if (use24) hours.value else (hours.value + 1) % 12 + (if (ampm.value == 1) 12 else 0)
        a = a.copy(hour = h, minute = mins.value, enabled = true)
        AlarmStore.upsert(ctx, a)
        val diff = dev.spaceblack.launcher.alarm.AlarmScheduler.nextTrigger(a) - System.currentTimeMillis()
        host.toast("Alarm set for ${diff / 3_600_000} h ${diff / 60_000 % 60} min from now")
        host.back()
    }

    private fun confirmDelete() = host.dialog(DialogSpec(R.drawable.sb_ic_trash, "Delete alarm?", "This alarm will be removed.", confirm = "Delete", tone = DialogTone.DESTRUCTIVE,
        onConfirm = { AlarmStore.delete(ctx, a.id); host.back() }))
}

private fun Host.pickRingtone(current: String, done: (String, String) -> Unit) = (this as? RingtoneHost)?.pickRingtone(current, done) ?: Unit
interface RingtoneHost { fun pickRingtone(current: String, done: (String, String) -> Unit) }

/** Scrolling wheel: selected row in a raised band, neighbours faded. */
class Wheel(ctx: android.content.Context, private val values: List<String>, start: Int, private val wrap: Boolean = true, small: Boolean = false) : FrameLayout(ctx) {
    var value = start.coerceIn(0, values.size - 1); private set
    private val prev = ctx.label("", if (small) 22 else 30, 500, Sb.TEXT3, gravity = Gravity.CENTER)
    private val cur = ctx.label("", if (small) 26 else 54, 500, gravity = Gravity.CENTER)
    private val next = ctx.label("", if (small) 22 else 30, 500, Sb.TEXT3, gravity = Gravity.CENTER)
    private var downY = 0f
    private var acc = 0f
    private var tapStartY = 0f
    private var tapCandidate = false
    private var ignoreUntilDown = false
    private val tapSlop = android.view.ViewConfiguration.get(ctx).scaledTouchSlop

    init { place(prev, 0, 18, MATCH); place(cur, 0, if (small) 86 else 72, MATCH); place(next, 0, 154, MATCH); show() }

    private fun at(i: Int): String = if (wrap) values[(i % values.size + values.size) % values.size] else values.getOrNull(i) ?: ""
    private fun show() { prev.text = at(value - 1); cur.text = at(value); next.text = at(value + 1) }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { ignoreUntilDown = false; downY = e.y; tapStartY = e.y; tapCandidate = true; acc = 0f; parent.requestDisallowInterceptTouchEvent(true) }
            MotionEvent.ACTION_MOVE -> {
                if (ignoreUntilDown) return true
                if (abs(e.y - tapStartY) > tapSlop) tapCandidate = false
                acc += downY - e.y; downY = e.y
                val step = Sb.pxf(34)
                while (abs(acc) >= step) { tapCandidate = false; move(if (acc > 0) 1 else -1); acc -= if (acc > 0) step else -step }
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> {
                tapCandidate = false
                ignoreUntilDown = true
            }
            MotionEvent.ACTION_UP -> if (tapCandidate && abs(e.y - tapStartY) <= tapSlop) { val y = e.y; if (y < height / 3f) move(-1) else if (y > height * 2 / 3f) move(1) }
        }
        return true
    }

    private fun move(d: Int) {
        value = if (wrap) ((value + d) % values.size + values.size) % values.size else (value + d).coerceIn(0, values.size - 1)
        show(); Tap.play(this)
    }
}

// ------------------------------------------------------------------------------------------------ Timer (Part 1 + Part 6)

class TimerPage(host: Host) : Page(host) {
    override val fullScreen = true
    private lateinit var big: TextView
    private lateinit var name: TextView
    private lateinit var bar: View
    private lateinit var barTrack: FrameLayout
    private lateinit var total: TextView
    private lateinit var left: TextView
    private lateinit var right: TextView
    private lateinit var presets: LinearLayout
    private lateinit var setter: FrameLayout
    private lateinit var start: TextView
    private lateinit var wh: Wheel
    private lateinit var wm: Wheel
    private lateinit var ws: Wheel
    private var state: TimerStore.State? = null
    private var displayedSecond = -1L
    private val tick = Runnable { state?.let(::drawRemaining) }
    private val timerChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key.startsWith("timer_")) update()
    }

    override fun onBuild(r: FrameLayout) {
        header(r, "Timer")
        val p = ctx.panel(flat = true); r.place(p, 28, 76, 904, 332)   // ends at y 408 like every page (owner, 2026-11-29)
        name = ctx.label("", 22, 400, Sb.TEXT2, gravity = Gravity.CENTER); p.place(name, 0, 30, 904)
        big = ctx.label("", 160, 500, gravity = Gravity.CENTER).apply { letterSpacing = -0.025f }; p.place(big, 0, 66, 904)
        barTrack = ctx.frame().apply { background = rounded(0xFF46474D.toInt(), 4) }; p.place(barTrack, 142, 250, 620, 8)
        bar = View(ctx).apply { background = rounded(Sb.FILL, 4) }; barTrack.place(bar, 0, 0, 0, 8)
        total = ctx.label("", 19, 400, Sb.TEXT3, gravity = Gravity.CENTER); p.place(total, 0, 276, 904)
        // Set any duration (owner, 2026-11-29): hour, minute and second wheels like the alarm editor's
        setter = ctx.frame(); p.place(setter, 0, 0, 904, 250)
        setter.place(View(ctx).apply { background = rounded(0x12FFFFFF, 14) }, 162, 82, 580, 76)
        wh = Wheel(ctx, (0..23).map { "$it" }, 0, wrap = false)
        wm = Wheel(ctx, (0..59).map { "%02d".format(it) }, 5)
        ws = Wheel(ctx, (0..59).map { "%02d".format(it) }, 0)
        listOf(wh to "hr", wm to "min", ws to "sec").forEachIndexed { i, (w, unit) ->
            val x = 217 + i * 168
            setter.place(w, x, 18, 84, 204)
            setter.place(ctx.label(unit, 20, 400, Sb.TEXT3), x + 94, 107, 50)
        }
        presets = ctx.row(16, Gravity.CENTER); p.place(presets, 0, 250, 904, 52)
        listOf(1, 3, 5, 10, 15, 30).forEach { m ->
            presets.addView(ctx.button("$m min", size = 19) { TimerStore.start(ctx, "Timer", m * 60_000L) }, LinearLayout.LayoutParams(Sb.px(118), Sb.px(52)))
        }
        left = leftButton(r, "Cancel") { TimerStore.cancel(ctx) }
        right = rightButton(r, "Pause", ButtonKind.PRIMARY) { val s = TimerStore.get(ctx); if (s?.running == true) TimerStore.pause(ctx) else TimerStore.resume(ctx) }
        start = rightButton(r, "Start", ButtonKind.PRIMARY) {
            val ms = ((wh.value * 3600L) + (wm.value * 60L) + ws.value) * 1000L
            if (ms <= 0) host.toast("Set a duration first", ToastKind.INFO) else { TimerStore.start(ctx, "Timer", ms) }
        }
        nav(r)
    }

    override fun onShow() {
        Prefs.of(ctx).sp.registerOnSharedPreferenceChangeListener(timerChanged)
        update(force = true)
    }

    override fun onHide() {
        Prefs.of(ctx).sp.unregisterOnSharedPreferenceChangeListener(timerChanged)
        Bg.main.removeCallbacks(tick)
    }

    private fun update(force: Boolean = false) {
        val s = TimerStore.get(ctx)
        if (!force && state == s) return
        state = s
        Bg.main.removeCallbacks(tick)
        if (s == null) {
            name.visibility = View.GONE; big.visibility = View.GONE; barTrack.visibility = View.GONE; total.visibility = View.GONE
            setter.visibility = View.VISIBLE; presets.visibility = View.VISIBLE; start.visibility = View.VISIBLE
            left.visibility = View.GONE; right.visibility = View.GONE; return
        }
        setter.visibility = View.GONE; presets.visibility = View.GONE; start.visibility = View.GONE
        name.visibility = View.VISIBLE; big.visibility = View.VISIBLE; barTrack.visibility = View.VISIBLE; total.visibility = View.VISIBLE
        left.visibility = View.VISIBLE; right.visibility = View.VISIBLE
        name.text = s.label
        total.text = "${Fmt.mmss(s.totalMs).trimStart('0').ifEmpty { "0" }} total"
        right.text = if (s.running) "Pause" else "Resume"
        drawRemaining(s)
    }

    private fun drawRemaining(s: TimerStore.State) {
        val rem = s.remaining()
        val second = rem / 1000
        if (second != displayedSecond) {
            displayedSecond = second
            big.text = Fmt.mmss(rem)
        }
        val width = (Sb.px(620) * rem / s.totalMs.coerceAtLeast(1)).toInt()
        val params = bar.layoutParams
        if (params.width != width) {
            params.width = width
            bar.layoutParams = params
        }
        if (s.running && rem > 0) Bg.main.postDelayed(tick, 250)
    }
}
