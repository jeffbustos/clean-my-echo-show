package dev.spaceblack.launcher.system

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.net.wifi.WifiManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import dev.spaceblack.launcher.R
import dev.spaceblack.launcher.core.Bg
import dev.spaceblack.launcher.ui.Sb
import dev.spaceblack.launcher.ui.SbSlider
import dev.spaceblack.launcher.ui.icon
import dev.spaceblack.launcher.ui.label
import dev.spaceblack.launcher.ui.rounded
import dev.spaceblack.launcher.ui.row
import java.io.File

/** Notification access: feeds the notification center and banner, and grants MediaSession access for Now Playing. */
class NotificationService : NotificationListenerService() {
    override fun onListenerConnected() { instance = this; changed(null) }
    override fun onListenerDisconnected() { instance = null; changed(null) }
    override fun onNotificationPosted(sbn: StatusBarNotification) { changed(sbn) }
    override fun onNotificationRemoved(sbn: StatusBarNotification) { changed(null) }

    companion object {
        var instance: NotificationService? = null; private set
        private val listeners = ArrayList<(StatusBarNotification?) -> Unit>()
        fun listen(l: (StatusBarNotification?) -> Unit): () -> Unit {
            listeners += l
            return { listeners.remove(l) }
        }
        private fun changed(posted: StatusBarNotification?) = Bg.main.post { listeners.forEach { it(posted) } }

        fun enabled(ctx: Context) = Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners")
            ?.contains(ComponentName(ctx, NotificationService::class.java).flattenToString()) == true

        /** Visible notifications: skip group summaries, our own alarm notification and empty ones. */
        fun current(): List<StatusBarNotification> = instance?.runCatching { activeNotifications.toList() }?.getOrNull().orEmpty()
            .filter { it.notification.extras.getCharSequence("android.title") != null && it.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY == 0 }
            .sortedByDescending { it.postTime }

        fun dismiss(sbn: StatusBarNotification) { instance?.cancelNotification(sbn.key) }
        fun clearAll() { instance?.cancelAllNotifications() }   // the system keeps non-dismissible notifications

        fun media(ctx: Context): MediaController? = runCatching {
            ctx.getSystemService(MediaSessionManager::class.java).getActiveSessions(ComponentName(ctx, NotificationService::class.java)).firstOrNull()
        }.getOrNull()
    }
}

/**
 * Optional accessibility service. It is the supported way for a launcher to:
 *  - show the Space Black volume overlay on hardware volume keys (the key is consumed, so the system panel stays hidden),
 *  - put the screen to sleep (GLOBAL_ACTION_LOCK_SCREEN) for the power menu's Sleep,
 * It reads no window content (canRetrieveWindowContent = false).
 */
class SbAccessibilityService : AccessibilityService() {
    private var overlay: FrameLayout? = null
    private var slider: SbSlider? = null
    private var pct: android.widget.TextView? = null
    private val hide = Runnable { removeOverlay() }

    override fun onServiceConnected() {
        instance = this
        serviceInfo = serviceInfo.apply { flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS }
    }
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() { instance = null; removeOverlay(); super.onDestroy() }

    override fun onKeyEvent(e: KeyEvent): Boolean {
        val up = e.keyCode == KeyEvent.KEYCODE_VOLUME_UP; val down = e.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        if (!up && !down) return false
        if (e.action == KeyEvent.ACTION_DOWN) {
            val am = getSystemService(AudioManager::class.java)
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0)
            showVolume()
        }
        return true
    }

    /** Volume overlay (Part 1): bottom centre 500 x 76, speaker, slider, percent; auto-dismiss after 3 s. */
    fun showVolume() {
        Sb.init(this)
        val v = DeviceControls.volume(this)
        if (overlay == null) {
            val r = row(20).apply { background = rounded(0xF73A3B41.toInt(), 24, Sb.PANEL_EDGE); setPadding(Sb.px(26), 0, Sb.px(26), 0) }
            r.addView(icon(R.drawable.sb_ic_speaker, 32))
            val s = DeviceControls.volumeSlider(this) { value -> pct?.text = "$value%"; restartTimer() }
            r.addView(s, android.widget.LinearLayout.LayoutParams(0, Sb.px(44), 1f))
            val t = label("$v%", 20, 400, gravity = Gravity.END); r.addView(t, android.widget.LinearLayout.LayoutParams(Sb.px(72), -2))
            val f = FrameLayout(this); f.addView(r, FrameLayout.LayoutParams(Sb.px(500), Sb.px(76)))
            val lp = WindowManager.LayoutParams(Sb.px(500), Sb.px(76), WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; y = Sb.px(28) }
            runCatching { getSystemService(WindowManager::class.java).addView(f, lp); f.alpha = 0f; f.animate().alpha(1f).setDuration(Sb.T_NOTIFY).start() }
            overlay = f; slider = s; pct = t
        }
        slider?.value = v; pct?.text = "$v%"
        restartTimer()
    }

    private fun restartTimer() { Bg.main.removeCallbacks(hide); Bg.main.postDelayed(hide, Sb.VOLUME_TIMEOUT) }
    private fun removeOverlay() { overlay?.let { runCatching { getSystemService(WindowManager::class.java).removeView(it) } }; overlay = null; slider = null; pct = null }

    companion object {
        var instance: SbAccessibilityService? = null; private set
        fun sleep(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) == true
    }
}

/** Device controls behind Quick Controls and the power menu. Every call reports real success or failure. */
object DeviceControls {
    fun wifiOn(ctx: Context) = ctx.applicationContext.getSystemService(WifiManager::class.java).isWifiEnabled
    @Suppress("DEPRECATION")
    fun setWifi(ctx: Context, on: Boolean): Boolean = ctx.applicationContext.getSystemService(WifiManager::class.java).setWifiEnabled(on)

    @Suppress("DEPRECATION")
    fun btOn(): Boolean = BluetoothAdapter.getDefaultAdapter()?.isEnabled == true
    @Suppress("DEPRECATION", "MissingPermission")
    fun setBt(on: Boolean): Boolean = BluetoothAdapter.getDefaultAdapter()?.let { if (on) it.enable() else it.disable() } == true

    fun canWriteSettings(ctx: Context) = Settings.System.canWrite(ctx)
    fun autoBright(ctx: Context) = Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
    fun setAutoBright(ctx: Context, on: Boolean) = canWriteSettings(ctx) && Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
        if (on) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
    fun rawBrightness(ctx: Context) = Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
    fun brightness(ctx: Context) = (rawBrightness(ctx) * 100 + 254) / 255
    fun setRawBrightness(ctx: Context, raw: Int) =
        runCatching { Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, raw) }.getOrDefault(false)

    /** Silent Mode: Do Not Disturb (priority). Alarms still sound because they use the alarm stream (D-18). */
    fun silent(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
    fun canSilence(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
    fun setSilent(ctx: Context, on: Boolean): Boolean {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (!nm.isNotificationPolicyAccessGranted) return false
        nm.setInterruptionFilter(if (on) NotificationManager.INTERRUPTION_FILTER_ALARMS else NotificationManager.INTERRUPTION_FILTER_ALL); return true
    }

    internal fun volumePercent(step: Int, max: Int) =
        if (max > 0) (step * 100 + max / 2) / max else 0

    internal fun volumeStep(percent: Int, max: Int) = (percent.coerceIn(0, 100) * max + 50) / 100

    fun volume(ctx: Context): Int {
        val audio = ctx.getSystemService(AudioManager::class.java)
        return volumePercent(audio.getStreamVolume(AudioManager.STREAM_MUSIC), audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC))
    }

    fun volumeSlider(ctx: Context, display: (Int) -> Unit): SbSlider {
        val audio = ctx.getSystemService(AudioManager::class.java)
        val stream = AudioManager.STREAM_MUSIC
        var max = audio.getStreamMaxVolume(stream)
        var original = audio.getStreamVolume(stream)
        var last = original
        fun applyStep(step: Int) {
            if (step != last) {
                audio.setStreamVolume(stream, step, 0)
                last = step
            }
            display(volumePercent(step, max))
        }
        return SbSlider(ctx, volumePercent(original, max)) { value, _ -> applyStep(volumeStep(value, max)) }.apply {
            onGestureStart = {
                max = audio.getStreamMaxVolume(stream)
                original = audio.getStreamVolume(stream)
                last = original
                value = volumePercent(original, max)
            }
            onGestureCancel = { applyStep(original) }
        }
    }

    /**
     * Restart / shut down need system privileges. Without them we try root (`su`), which LineageOS offers only when
     * enabled in developer options. Returns false when neither is available; the caller shows an honest error.
     */
    fun reboot(shutdown: Boolean): Boolean {
        if (!listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/debug_ramdisk/su").any { File(it).exists() }) return false
        return runCatching {
            Runtime.getRuntime().exec(arrayOf("su", "-c", if (shutdown) "reboot -p" else "svc power reboot || reboot")).waitFor() == 0
        }.getOrDefault(false)
    }

    fun openSettingsIntent(action: String, ctx: Context) = Intent(action).apply {
        if (action == Settings.ACTION_MANAGE_WRITE_SETTINGS) data = android.net.Uri.parse("package:" + ctx.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
