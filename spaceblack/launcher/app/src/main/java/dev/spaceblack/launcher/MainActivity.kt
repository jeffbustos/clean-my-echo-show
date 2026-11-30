package dev.spaceblack.launcher

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.service.notification.StatusBarNotification
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import dev.spaceblack.launcher.alarm.TimerStore
import dev.spaceblack.launcher.core.Bg
import dev.spaceblack.launcher.core.Fmt
import dev.spaceblack.launcher.core.Prefs
import dev.spaceblack.launcher.data.AppIcons
import dev.spaceblack.launcher.data.Apps
import dev.spaceblack.launcher.data.MarketRepo
import dev.spaceblack.launcher.data.WeatherRepo
import dev.spaceblack.launcher.home.HomePager
import dev.spaceblack.launcher.home.HomeView
import dev.spaceblack.launcher.home.MusicView
import dev.spaceblack.launcher.home.SmartHomeView
import dev.spaceblack.launcher.pages.AlarmsPage
import dev.spaceblack.launcher.pages.DrawerPage
import dev.spaceblack.launcher.pages.LauncherSettingsPage
import dev.spaceblack.launcher.pages.MarketsPage
import dev.spaceblack.launcher.pages.MultitaskPage
import dev.spaceblack.launcher.pages.NotificationsPage
import dev.spaceblack.launcher.pages.PowerPage
import dev.spaceblack.launcher.pages.QuickControlsPage
import dev.spaceblack.launcher.pages.RingtoneHost
import dev.spaceblack.launcher.pages.TimerPage
import dev.spaceblack.launcher.pages.WeatherPage
import dev.spaceblack.launcher.system.DeviceControls
import dev.spaceblack.launcher.system.NotificationService
import dev.spaceblack.launcher.ui.Tap
import dev.spaceblack.launcher.ui.longPressFeedback
import dev.spaceblack.launcher.ui.BackgroundView
import dev.spaceblack.launcher.ui.DialogSpec
import dev.spaceblack.launcher.ui.Host
import dev.spaceblack.launcher.ui.MATCH
import dev.spaceblack.launcher.ui.Page
import dev.spaceblack.launcher.ui.Sb
import dev.spaceblack.launcher.ui.SbSlider
import dev.spaceblack.launcher.ui.ToastKind
import dev.spaceblack.launcher.ui.dialogView
import dev.spaceblack.launcher.ui.frame
import dev.spaceblack.launcher.ui.icon
import dev.spaceblack.launcher.ui.label
import dev.spaceblack.launcher.ui.place
import dev.spaceblack.launcher.ui.rounded
import dev.spaceblack.launcher.ui.row
import dev.spaceblack.launcher.ui.toastView

class MainActivity : Activity(), Host, RingtoneHost, HomeView.Actions {
    override val context: Context get() = this

    private lateinit var root: FrameLayout
    private lateinit var bg: BackgroundView
    private lateinit var home: HomeView
    private lateinit var music: MusicView
    private lateinit var smart: SmartHomeView
    private lateinit var pager: HomePager
    private lateinit var pageLayer: FrameLayout
    private lateinit var dialogLayer: FrameLayout
    private lateinit var toastLayer: FrameLayout
    private val stack = ArrayList<Page>()
    private companion object {
        const val NAV_STATE = "dev.spaceblack.NAV_STATE"                 // to SystemUI's bar (spaceblack/systemui-patch SbNav)
        const val NAV_STATE_REQUEST = "dev.spaceblack.NAV_STATE_REQUEST" // from SystemUI when it creates its bar
    }
    private var dialogOpen: (() -> Unit)? = null
    private var lastTouch = System.currentTimeMillis()
    private var resumed = false
    private var lux = 100f
    private var ringtoneCb: ((String, String) -> Unit)? = null

    // ---------------------------------------------------------------- lifecycle

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Tap.init(this)
        Sb.init(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)   // Always-On while Space Black is in front
        root = frame()
        bg = BackgroundView(this); root.addView(bg, FrameLayout.LayoutParams(MATCH, MATCH))
        home = HomeView(this, this)
        music = MusicView(this, ::timeText) { startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        smart = SmartHomeView(this, ::timeText, { openSettingsSection() }) { toast(it, ToastKind.WARNING) }
        pager = HomePager(this, listOf(music, home, smart), { up -> if (up) open(DrawerPage(this)) else openQuick() }) { i -> onPagerPage(i) }
        root.addView(pager, FrameLayout.LayoutParams(MATCH, MATCH))
        pageLayer = frame(); root.addView(pageLayer, FrameLayout.LayoutParams(MATCH, MATCH))
        dialogLayer = frame(); root.addView(dialogLayer, FrameLayout.LayoutParams(MATCH, MATCH))
        toastLayer = frame(); root.addView(toastLayer, FrameLayout.LayoutParams(MATCH, MATCH))
        setContentView(root)
        setUpSystemBars()
        registerReceiver(navStateRequest, IntentFilter(NAV_STATE_REQUEST))

        WeatherRepo.listen { home.refresh() }
        MarketRepo.listen { home.refreshTicker(); home.ticker.setRunning(resumed && home.mode == HomeView.Mode.ACTIVE && pager.index == 1 && stack.isEmpty()) }
        NotificationService.listen { posted -> if (posted != null) banner(posted) }
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume(); resumed = true
        updateSystemBars()
        getSystemService(android.net.ConnectivityManager::class.java).registerDefaultNetworkCallback(netCallback)
        registerReceiver(tickReceiver, IntentFilter().apply { addAction(Intent.ACTION_TIME_TICK); addAction(Intent.ACTION_TIME_CHANGED); addAction(Intent.ACTION_TIMEZONE_CHANGED) })
        registerReceiver(pkgReceiver, IntentFilter().apply { addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REMOVED); addDataScheme("package") })
        (getSystemService(SENSOR_SERVICE) as SensorManager).let { sm -> sm.getDefaultSensor(Sensor.TYPE_LIGHT)?.let { sm.registerListener(lightListener, it, SensorManager.SENSOR_DELAY_NORMAL) } }
        lastTouch = System.currentTimeMillis()
        wake()
        refreshData()
        stack.lastOrNull()?.onShow()
        Bg.main.post(idleCheck); Bg.main.post(secondTick)
    }

    override fun onPause() {
        resumed = false
        sendNavState()   // front = false: the bar takes its app position and texture
        runCatching { getSystemService(android.net.ConnectivityManager::class.java).unregisterNetworkCallback(netCallback) }
        runCatching { unregisterReceiver(tickReceiver) }; runCatching { unregisterReceiver(pkgReceiver) }
        (getSystemService(SENSOR_SERVICE) as SensorManager).unregisterListener(lightListener)
        Bg.main.removeCallbacks(idleCheck); Bg.main.removeCallbacks(secondTick)
        home.ticker.setRunning(false); music.onHide()
        stack.lastOrNull()?.onHide()
        super.onPause()
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); handleIntent(i) }

    private fun handleIntent(i: Intent?) {
        when (i?.getStringExtra("open")) {
            "alarms" -> { closeAll(); open(AlarmsPage(this)) }
            "multitask" -> { closeAll(); pager.goTo(1, false); open(MultitaskPage(this)) }   // from the nav row over other apps
            else -> if (i?.hasCategory(Intent.CATEGORY_HOME) == true) home()   // Home always returns to the clock. Android pauses the launcher before delivering this intent, so a resumed check missed it
        }
    }

    override fun onWindowFocusChanged(f: Boolean) { super.onWindowFocusChanged(f); if (f) updateSystemBars() }

    // ---------------------------------------------------------------- Android's navigation bar (O-06)
    // One navigation bar everywhere: SystemUI's own, styled like Space Black by spaceblack/systemui-patch. Space Black
    // shows it on full pages (Page.hasNav) and hides it on the clock and on overlays such as Quick Controls. The status
    // bar is always hidden. With BEHAVIOR_SHOW_BARS_BY_SWIPE an edge swipe asks this window to show the bars rather than
    // SystemUI showing them itself, so a bar Space Black doesn't want is hidden again (the gesture overlay stops edge
    // swipes from asking in the first place).
    private fun wantsNavBar() = stack.lastOrNull()?.hasNav == true

    private var barsFixedAt = 0L

    private fun setUpSystemBars() {
        window.setDecorFitsSystemWindows(false)   // the bar never takes space from Space Black's 960 x 480 layout
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        window.isNavigationBarContrastEnforced = false
        window.decorView.setOnApplyWindowInsetsListener { v, ins ->
            // Put the bars back if Android changed them, at most twice a second, so a window that can't get the bar
            // (no control, or a test harness) never loops
            if ((ins.isVisible(WindowInsets.Type.statusBars()) || !ins.isVisible(WindowInsets.Type.navigationBars())) &&
                android.os.SystemClock.uptimeMillis() - barsFixedAt > 500) { barsFixedAt = android.os.SystemClock.uptimeMillis(); Bg.main.post { updateSystemBars() } }
            v.onApplyWindowInsets(ins)
        }
        updateSystemBars()
    }

    /** Android's navigation bar always stays shown for this window: Space Black asks SystemUI's bar to fade out on the
     *  clock and overlays instead (NAV_STATE "bar", spaceblack/systemui-patch), so an edge swipe over Space Black has
     *  nothing to bring up, while full-screen apps keep Android's swipe-up-to-show (owner, 2026-11-29). [onStart] runs
     *  at once; the bar fades in and out with the page's 220 ms open and 180 ms close. With [after], SystemUI is told
     *  once that view's first frame is drawn, so the bar doesn't start ahead of a page that is slow to draw. */
    private fun updateSystemBars(onStart: (() -> Unit)? = null, after: View? = null) {
        window.insetsController?.let {
            it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_BARS_BY_SWIPE
            it.hide(WindowInsets.Type.statusBars())
            it.show(WindowInsets.Type.navigationBars())
        }
        onStart?.invoke()
        if (after != null) after.post { sendNavState() } else sendNavState()
    }

    /** Tells SystemUI's bar whether Space Black is in front, whether this screen shows the bar, which button to
     *  highlight and whether to play the tap tick. */
    private fun sendNavState() {
        val top = stack.lastOrNull()
        sendBroadcast(Intent(NAV_STATE).setPackage("com.android.systemui")
            .putExtra("front", resumed)
            .putExtra("bar", wantsNavBar())
            .putExtra("active", if (top?.hasNav == true) top.navActive else -1)
            .putExtra("sound", Prefs.of(this).tapSound))
    }

    private val navStateRequest = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = sendNavState()   // SystemUI (re)created its bar
    }

    // ---------------------------------------------------------------- data and timing

    private fun refreshData() { WeatherRepo.refresh(this); if (Prefs.of(this).tickerOn) MarketRepo.refresh(this); home.refresh() }

    private val tickReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            home.refresh(); music.onMinute(); smart.onMinute(); stack.forEach { it.onMinute() }
            if (home.mode == HomeView.Mode.ACTIVE) refreshData()   // repositories throttle themselves (30 / 15 min)
        }
    }

    private val pkgReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { Apps.invalidate(); AppIcons.clear(); (stack.lastOrNull() as? DrawerPage)?.render() }
    }

    /** Running timer on Home updates once a second, only while visible. */
    /** When the network comes up (Wi-Fi joins after a reboot), fetch whatever is still missing. */
    private val netCallback = object : android.net.ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: android.net.Network) { Bg.main.post {
            if (MarketRepo.quotes.isEmpty() && Prefs.of(this@MainActivity).tickerOn) MarketRepo.refresh(this@MainActivity, true)
            if (WeatherRepo.current == null) WeatherRepo.refresh(this@MainActivity, true)
        } }
    }

    private val secondTick = object : Runnable {
        override fun run() {
            val t = TimerStore.get(this@MainActivity)
            if (t != null && t.running && pager.index == 1 && stack.isEmpty() && home.mode == HomeView.Mode.ACTIVE) home.refresh()
            if (resumed) Bg.main.postDelayed(this, 1000)
        }
    }

    // ---------------------------------------------------------------- Always-On and Night (D-07, D-14, P-02)

    private val lightListener = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) { lux = e.values[0] }
        override fun onAccuracyChanged(s: Sensor?, a: Int) {}
    }

    private val idleCheck = object : Runnable {
        override fun run() {
            val p = Prefs.of(this@MainActivity)
            val idle = System.currentTimeMillis() - lastTouch > p.aodAfterMin * 60_000L
            if (idle && dialogOpen == null) {
                if (stack.isNotEmpty() || pager.index != 1) { closeAll(); pager.goTo(1, false) }
                dim(if (p.autoNight && lux <= p.nightLux) HomeView.Mode.NIGHT else HomeView.Mode.AOD)
            }
            if (resumed) Bg.main.postDelayed(this, 15_000)
        }
    }

    private fun dim(m: HomeView.Mode) {
        if (home.mode == m) return
        home.setMode(m)
        bg.mode = BackgroundView.Mode.BLACK
        val lp = window.attributes
        lp.screenBrightness = if (m == HomeView.Mode.NIGHT) 0.01f else 0.06f
        window.attributes = lp
    }

    private fun wake() {
        if (home.mode == HomeView.Mode.ACTIVE) { home.ticker.setRunning(resumed && pager.index == 1 && stack.isEmpty()); return }
        val lp = window.attributes; lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE; window.attributes = lp
        bg.mode = BackgroundView.Mode.TEXTURE
        home.alpha = 0f; home.setMode(HomeView.Mode.ACTIVE); home.animate().alpha(1f).setDuration(Sb.T_DIM).start()
        home.ticker.setRunning(resumed && pager.index == 1 && stack.isEmpty())
        refreshData()
    }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        lastTouch = System.currentTimeMillis()
        if (home.mode != HomeView.Mode.ACTIVE) { if (e.actionMasked == MotionEvent.ACTION_UP) wake(); return true }   // first tap only wakes
        return super.dispatchTouchEvent(e)
    }

    // ---------------------------------------------------------------- Host

    override fun timeText(): String = Fmt.clock(this)

    override fun open(page: Page) {
        val fromHome = stack.isEmpty()
        stack.lastOrNull()?.onHide()
        val v = page.build()
        stack += page
        pageLayer.addView(v, FrameLayout.LayoutParams(MATCH, MATCH))
        if (page.fullScreen) v.setBackgroundColor(Sb.PANEL_SOLID) else if (page !is PowerPage) v.setBackgroundOrTexture()
        var withBar: (() -> Unit)? = null
        if (page is QuickControlsPage) { v.translationY = -Sb.pxf(480); v.animate().translationY(0f).setDuration(Sb.T_DRAWER).start() }
        else if (page is DrawerPage && fromHome) {
            // The clock slides up and fades out while the drawer rises into place, with the navigation bar fading in
            v.alpha = 0f; v.content().forEach { it.translationY = Sb.pxf(HomePager.LIFT) }
            withBar = {
                pager.animate().translationY(-Sb.pxf(HomePager.LIFT)).alpha(0f).setDuration(Sb.T_DRAWER).start()
                v.animate().alpha(1f).setDuration(Sb.T_DRAWER).start()
                v.content().forEach { it.animate().translationY(0f).setDuration(Sb.T_DRAWER).setInterpolator(DecelerateInterpolator(1.5f)).start() }
            }
        } else { v.alpha = 0f; v.animate().alpha(1f).setDuration(if (page is MultitaskPage) Sb.T_MULTITASK else Sb.T_DRAWER).start() }
        updateSystemBars(withBar, v)
        home.ticker.setRunning(false)
        page.onShow()
    }

    /** Full pages draw their own brushed background so the Home pager underneath never shows through. */
    private fun View.setBackgroundOrTexture() { if (background == null) { val b = BackgroundView(context); (this as FrameLayout).addView(b, 0, FrameLayout.LayoutParams(MATCH, MATCH)) } }

    /** A page's views other than its brushed background, which stays put while the content moves. */
    private fun View.content(): List<View> = (this as FrameLayout).let { g -> (0 until g.childCount).map { g.getChildAt(it) }.filter { it !is BackgroundView } }

    private fun pop(animate: Boolean = true) {
        val p = stack.removeLastOrNull() ?: return
        p.onHide()
        val v = p.root
        when {
            !animate -> pageLayer.removeView(v)
            p is QuickControlsPage -> v.animate().translationY(-Sb.pxf(480)).setDuration(Sb.T_DRAWER).withEndAction { pageLayer.removeView(v) }.start()   // slides back up, as it came
            p is DrawerPage && stack.isEmpty() -> {   // drops back down as the clock returns
                v.content().forEach { it.animate().translationY(Sb.pxf(HomePager.LIFT)).setDuration(Sb.T_DIALOG).start() }
                v.animate().alpha(0f).setDuration(Sb.T_DIALOG).withEndAction { pageLayer.removeView(v) }.start()
            }
            else -> v.animate().alpha(0f).setDuration(Sb.T_DIALOG).withEndAction { pageLayer.removeView(v) }.start()
        }
        updateSystemBars()
        stack.lastOrNull()?.onShow()
        if (stack.isEmpty()) {
            if (animate) pager.animate().translationY(0f).alpha(1f).setDuration(Sb.T_DIALOG).start()
            else { pager.animate().cancel(); pager.translationY = 0f; pager.alpha = 1f }
            home.refresh(); onPagerPage(pager.index)
        }
    }

    private fun closeAll() { dialogOpen?.invoke(); while (stack.isNotEmpty()) pop(false) }

    override fun back() {
        when {
            dialogOpen != null -> dialogOpen?.invoke()                      // Back dismisses overlays first
            stack.isNotEmpty() -> if (stack.last().onBack().not()) pop()
            pager.index != 1 -> pager.goTo(1)
        }
    }

    override fun home() { closeAll(); pager.goTo(1); home.refresh() }

    override fun multitask() { if (stack.lastOrNull() is MultitaskPage) back() else open(MultitaskPage(this)) }

    @Deprecated("Activity back handling")
    override fun onBackPressed() = back()

    override fun dialog(d: DialogSpec) {
        dialogOpen?.invoke()
        val scrim = frame().apply { setBackgroundColor(Sb.SCRIM); alpha = 0f; isClickable = true }
        lateinit var dismiss: () -> Unit
        val dv = dialogView(d) { dismiss() }
        scrim.place(dv, 174, 92, 612, 296)
        dialogLayer.addView(scrim, FrameLayout.LayoutParams(MATCH, MATCH))
        dv.scaleX = 0.96f; dv.scaleY = 0.96f
        scrim.animate().alpha(1f).setDuration(Sb.T_DIALOG).start(); dv.animate().scaleX(1f).scaleY(1f).setDuration(Sb.T_DIALOG).start()
        dismiss = { dialogOpen = null; scrim.animate().alpha(0f).setDuration(Sb.T_DIALOG).withEndAction { dialogLayer.removeView(scrim) }.start() }
        dialogOpen = dismiss
    }

    override fun toast(text: String, kind: ToastKind) {
        toastLayer.removeAllViews()
        val t = toastView(text, kind)
        toastLayer.addView(t, FrameLayout.LayoutParams(-2, Sb.px(72), Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = Sb.px(376) })
        home.overlayActive(true)
        t.alpha = 0f; t.animate().alpha(1f).setDuration(Sb.T_NOTIFY).start()
        Bg.main.postDelayed({ t.animate().alpha(0f).setDuration(Sb.T_NOTIFY).withEndAction { toastLayer.removeView(t); home.overlayActive(false) }.start() }, kind.ms)
    }

    // ---------------------------------------------------------------- Home actions

    private fun onPagerPage(i: Int) {
        if (i == 0) music.onShow() else music.onHide()
        if (i == 2) smart.onShow()
        home.ticker.setRunning(i == 1 && stack.isEmpty() && resumed && home.mode == HomeView.Mode.ACTIVE)
    }

    private fun openQuick() = open(QuickControlsPage(this, { back(); open(NotificationsPage(this)) }, { back(); open(PowerPage(this)) }))
    private fun openSettingsSection() = open(LauncherSettingsPage(this))
    override fun openWeather() = open(WeatherPage(this))
    override fun openMarkets() = open(MarketsPage(this))
    override fun openAlarms() = open(AlarmsPage(this))
    override fun openTimer() = open(TimerPage(this))
    override fun openWeatherSettings() = openSettingsSection()

    /** Notification banner (Part 1 + Part 6): top centre 540 x 112, only over Home; tap opens the center. */
    private fun banner(n: StatusBarNotification) {
        if (!resumed || stack.isNotEmpty() || home.mode != HomeView.Mode.ACTIVE || n.packageName == packageName || n.isOngoing) return
        val ex = n.notification.extras
        val title = ex.getCharSequence("android.title") ?: return
        val b = frame().apply { background = rounded(0xF73C3D43.toInt(), 22, 0x17FFFFFF); elevation = Sb.pxf(12) }
        val ic = frame().apply { background = rounded(0xFF4A4B51.toInt(), 16) }
        val iv = ImageView(this); runCatching { iv.setImageIcon(n.notification.smallIcon); iv.setColorFilter(Sb.TEXT2) }
        ic.addView(iv, FrameLayout.LayoutParams(Sb.px(36), Sb.px(36), Gravity.CENTER)); b.place(ic, 24, 22, 68, 68)
        val app = runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(n.packageName, 0)).toString() }.getOrDefault("")
        b.place(label("${app.uppercase()} · NOW", 14, 600, Sb.TEXT3, tracking = 1.6f), 112, 18, 370)
        b.place(label(title, 23, 600), 112, 40, 400); b.place(label(ex.getCharSequence("android.text") ?: "", 19, 400, Sb.TEXT2), 112, 72, 400)
        val x = icon(R.drawable.sb_ic_x, 24); b.place(x, 496, 18)
        toastLayer.addView(b, FrameLayout.LayoutParams(Sb.px(540), Sb.px(112), Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = Sb.px(20) })
        b.translationY = -Sb.pxf(140); b.animate().translationY(0f).setDuration(Sb.T_NOTIFY).start()
        val remove = { b.animate().translationY(-Sb.pxf(140)).setDuration(Sb.T_NOTIFY).withEndAction { toastLayer.removeView(b) }.start(); Unit }
        x.setOnClickListener { Tap.play(it); remove() }
        b.setOnClickListener { Tap.play(it); remove(); open(NotificationsPage(this)) }
        Bg.main.postDelayed({ if (b.isAttachedToWindow) remove() }, 5000)
    }

    // ---------------------------------------------------------------- volume keys (in-app fallback when the accessibility service is off)

    private var volView: View? = null
    private val hideVol = Runnable { volView?.let { v -> v.animate().alpha(0f).setDuration(Sb.T_NOTIFY).withEndAction { toastLayer.removeView(v); home.overlayActive(false) }.start() }; volView = null }

    override fun onKeyDown(code: Int, e: KeyEvent): Boolean {
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) {
            val am = getSystemService(android.media.AudioManager::class.java)
            am.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, if (code == KeyEvent.KEYCODE_VOLUME_UP) android.media.AudioManager.ADJUST_RAISE else android.media.AudioManager.ADJUST_LOWER, 0)
            showVolume(); return true
        }
        return super.onKeyDown(code, e)
    }

    private fun showVolume() {
        val v = DeviceControls.volume(this)
        if (volView == null) {
            val r = row(20).apply { background = rounded(0xF73A3B41.toInt(), 24, Sb.PANEL_EDGE); setPadding(Sb.px(26), 0, Sb.px(26), 0); elevation = Sb.pxf(8) }
            r.addView(icon(R.drawable.sb_ic_speaker, 32))
            val pct = label("$v%", 20, 400, gravity = Gravity.END)
            val s = SbSlider(this, v) { value, _ -> DeviceControls.setVolume(this, value); pct.text = "$value%"; Bg.main.removeCallbacks(hideVol); Bg.main.postDelayed(hideVol, Sb.VOLUME_TIMEOUT) }
            r.addView(s, LinearLayout.LayoutParams(0, Sb.px(44), 1f)); r.addView(pct, LinearLayout.LayoutParams(Sb.px(72), -2))
            r.tag = s to pct
            toastLayer.place(r, 230, 376, 500, 76); volView = r; home.overlayActive(true)
        }
        @Suppress("UNCHECKED_CAST") (volView?.tag as? Pair<SbSlider, android.widget.TextView>)?.let { it.first.value = v; it.second.text = "$v%" }
        Bg.main.removeCallbacks(hideVol); Bg.main.postDelayed(hideVol, Sb.VOLUME_TIMEOUT)
    }

    // ---------------------------------------------------------------- ringtone picker for the alarm editor

    override fun pickRingtone(current: String, done: (String, String) -> Unit) {
        ringtoneCb = done
        startActivityForResult(Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, if (current.isEmpty()) null else Uri.parse(current)), 41)
    }

    @Deprecated("Activity result")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == 41 && res == RESULT_OK) {
            @Suppress("DEPRECATION") val uri = data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI) ?: return
            val name = RingtoneManager.getRingtone(this, uri)?.getTitle(this) ?: "Custom"
            ringtoneCb?.invoke(uri.toString(), name)
        }
    }
}
