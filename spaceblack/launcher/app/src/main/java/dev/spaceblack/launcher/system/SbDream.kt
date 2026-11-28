package dev.spaceblack.launcher.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.service.dreams.DreamService
import dev.spaceblack.launcher.home.HomeView
import dev.spaceblack.launcher.ui.Sb

/** Screensaver reuses the Always-On Display (D-07): dim clock, date and alarm only, minute updates. */
class SbDream : DreamService() {
    private var view: HomeView? = null
    private val tick = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { view?.refresh() } }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        Sb.init(this)
        isInteractive = false; isFullscreen = true; isScreenBright = false
        val v = HomeView(this, object : HomeView.Actions {
            override fun openWeather() {}; override fun openMarkets() {}; override fun openAlarms() {}; override fun openTimer() {}; override fun openWeatherSettings() {}
        })
        v.setBackgroundColor(0xFF050506.toInt()); v.setMode(HomeView.Mode.AOD)
        setContentView(v); view = v
    }

    override fun onDreamingStarted() { super.onDreamingStarted(); registerReceiver(tick, IntentFilter(Intent.ACTION_TIME_TICK)) }
    override fun onDreamingStopped() { runCatching { unregisterReceiver(tick) }; super.onDreamingStopped() }
}
