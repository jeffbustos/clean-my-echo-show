package dev.spaceblack.launcher.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.view.HapticFeedbackConstants
import android.view.View
import dev.spaceblack.launcher.R
import dev.spaceblack.launcher.core.Prefs

/**
 * Touch feedback for every Space Black control. The Echo Show 5 has no vibration motor, so the
 * haptic call does nothing there; the short tick (res/raw/sb_tap.wav, generated, 18 ms) is what you
 * notice. The tick follows Launcher Settings > Tap sound and stays quiet in Silent or Vibrate mode.
 */
object Tap {
    private var pool: SoundPool? = null
    private var id = 0
    @Volatile private var loaded = false

    fun init(ctx: Context) {
        if (pool != null) return
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        pool = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(attrs).build().also { p ->
            p.setOnLoadCompleteListener { _, _, status -> loaded = status == 0 }
            id = p.load(ctx.applicationContext, R.raw.sb_tap, 1)
        }
    }

    fun play(v: View, keyboard: Boolean = false) {
        v.performHapticFeedback(if (keyboard) HapticFeedbackConstants.KEYBOARD_TAP else HapticFeedbackConstants.VIRTUAL_KEY)
        val ctx = v.context
        if (!Prefs.of(ctx).tapSound) return
        if (ctx.getSystemService(AudioManager::class.java).ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        init(ctx)
        if (loaded) pool?.play(id, 0.45f, 0.45f, 0, 0, 1f)
    }
}

/** Long-press feedback: same tick, heavier haptic constant where a motor exists. */
fun View.longPressFeedback() { performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); Tap.play(this) }
