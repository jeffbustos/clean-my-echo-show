package dev.spaceblack.launcher.alarm

import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.SpannableStringBuilder
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import dev.spaceblack.launcher.core.Bg
import dev.spaceblack.launcher.core.Fmt
import dev.spaceblack.launcher.ui.BackgroundView
import dev.spaceblack.launcher.ui.ButtonKind
import dev.spaceblack.launcher.ui.MATCH
import dev.spaceblack.launcher.ui.Sb
import dev.spaceblack.launcher.ui.button
import dev.spaceblack.launcher.ui.frame
import dev.spaceblack.launcher.ui.heading
import dev.spaceblack.launcher.ui.label
import dev.spaceblack.launcher.ui.place
import java.util.Date

/** Alarm wake-up screen (D-18, IMG_7358): label, very large time, "Snooze (9 Min)" and muted red "Stop Alarm". */
class AlarmActivity : Activity() {
    private var player: MediaPlayer? = null
    private var alarm: Alarm? = null
    private var timer = false
    private val pending = ArrayDeque<Intent>()
    private val seen = mutableSetOf<String>()
    private val ramp = object : Runnable {
        var step = 0
        override fun run() {
            val p = player ?: return
            step++
            val target = (alarm?.volume ?: 80) / 100f
            val v = (target * step / 30f).coerceAtMost(target)
            p.setVolume(v, v)
            if (v < target) Bg.main.postDelayed(this, 2000)
        }
    }
    private val autoStop = Runnable { finishAlarm() }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Sb.init(this)
        setShowWhenLocked(true); setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        b?.getParcelableArrayList<Intent>("pending")?.let { pending.addAll(it) }
        b?.getStringArrayList("seen")?.let { seen.addAll(it) }
        val current = b?.getParcelable<Intent>("ringing") ?: intent
        current.getStringExtra(AlarmReceiver.EXTRA_DELIVERY)?.let { seen.add(it) }
        present(current)
    }

    override fun onNewIntent(next: Intent) {
        super.onNewIntent(next)
        val token = next.getStringExtra(AlarmReceiver.EXTRA_DELIVERY) ?: return
        if (seen.add(token)) pending.addLast(next)
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putParcelable("ringing", intent)
        out.putParcelableArrayList("pending", ArrayList(pending))
        out.putStringArrayList("seen", ArrayList(seen))
    }

    private fun present(next: Intent) {
        setIntent(next)
        ramp.step = 0
        val id = intent.getIntExtra(AlarmScheduler.EXTRA_ID, 0)
        timer = id < 0
        alarm = if (timer) null else AlarmStore.get(this, id)

        val root = frame()
        root.addView(BackgroundView(this), FrameLayout.LayoutParams(MATCH, MATCH))
        root.place(heading(if (timer) "Timer" else "Alarm"), 40, 32)
        root.place(label(Fmt.fullDate(), 20, 500, Sb.TEXT2, gravity = Gravity.END), 520, 32, 400)
        root.place(label(if (timer) (intent.getStringExtra(AlarmReceiver.EXTRA_TIMER_LABEL) ?: "Timer complete") else alarm?.label ?: "Alarm", 26, 400, Sb.TEXT2, gravity = Gravity.CENTER), 0, 70, 960)
        val now = Date()
        val (t, ap) = if (timer) "0:00" to "" else alarm?.let { Fmt.hm(this, it.hour, it.minute) } ?: (Fmt.clock(this, now) to Fmt.ampm(now))
        val s = SpannableStringBuilder(t)
        if (ap.isNotEmpty()) { val st = s.length; s.append("  ").append(ap); s.setSpan(AbsoluteSizeSpan(Sb.px(34)), st, s.length, 0); s.setSpan(ForegroundColorSpan(Sb.TEXT2), st, s.length, 0) }
        root.place(label(s, 196, 500, gravity = Gravity.CENTER).apply { letterSpacing = -0.03f }, 0, 104, 960)

        if (timer) {
            root.place(button("Stop", ButtonKind.DANGER, 26) { finishAlarm() }.apply { typeface = dev.spaceblack.launcher.ui.Fonts.inter(600) }, 274, 330, 412, 84)
        } else {
            val snz = SpannableStringBuilder("Snooze ").apply {
                val st = length; append("(${alarm?.snoozeMin ?: 9} Min)")
                setSpan(AbsoluteSizeSpan(Sb.px(19)), st, length, 0); setSpan(ForegroundColorSpan(Sb.TEXT2), st, length, 0)
            }
            root.place(button("", ButtonKind.NORMAL, 26) { alarm?.let { AlarmScheduler.snooze(this, it) }; finishAlarm() }.apply { text = snz; typeface = dev.spaceblack.launcher.ui.Fonts.inter(600) }, 56, 330, 412, 84)
            root.place(button("Stop Alarm", ButtonKind.DANGER, 26) { finishAlarm() }.apply { typeface = dev.spaceblack.launcher.ui.Fonts.inter(600) }, 492, 330, 412, 84)
        }
        setContentView(root)
        startSound()
        Bg.main.postDelayed(autoStop, 10 * 60_000L)
    }

    private fun startSound() {
        val a = alarm
        val candidates = listOfNotNull(
            a?.sound?.takeIf { it.isNotEmpty() }?.let(Uri::parse),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        ).distinct()
        player = candidates.firstNotNullOfOrNull { uri ->
            val candidate = MediaPlayer()
            try {
                candidate.setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                candidate.setDataSource(this, uri)
                candidate.isLooping = true
                candidate.prepare()
                val target = (a?.volume ?: 80) / 100f
                val volume = if (a?.gradual == true) minOf(0.05f, target) else target
                candidate.setVolume(volume, volume)
                candidate.start()
                candidate
            } catch (failure: Exception) {
                candidate.release()
                android.util.Log.w("SpaceBlackAlarm", "Alarm audio source unavailable", failure)
                null
            }
        }
        val am = getSystemService(AudioManager::class.java)
        if (am.getStreamVolume(AudioManager.STREAM_ALARM) == 0) am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM) / 2, 0)
        if (a?.gradual == true) Bg.main.postDelayed(ramp, 2000)
        if (a?.vibrate == true) getSystemService(Vibrator::class.java)?.takeIf { it.hasVibrator() }
            ?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600, 800), 0))
    }

    private fun stopPlayback() {
        Bg.main.removeCallbacks(ramp); Bg.main.removeCallbacks(autoStop)
        player?.let { media ->
            try { runCatching { media.stop() } } finally { media.release() }
        }
        player = null
        getSystemService(Vibrator::class.java)?.cancel()
    }

    private fun finishAlarm() {
        stopPlayback()
        val next = pending.removeFirstOrNull()
        if (next != null) {
            present(next)
            return
        }
        getSystemService(NotificationManager::class.java).cancel(AlarmReceiver.NOTIFY_ID)
        finish()
    }

    @Deprecated("Alarm must be dismissed with a button")
    override fun onBackPressed() { /* an alarm must be dismissed with a button */ }
    override fun onDestroy() {
        stopPlayback()
        super.onDestroy()
    }

}
