package dev.spaceblack.launcher.home

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Outline
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import dev.spaceblack.launcher.R
import dev.spaceblack.launcher.core.Bg
import dev.spaceblack.launcher.core.Fmt
import dev.spaceblack.launcher.data.Device
import dev.spaceblack.launcher.data.HomeAssistant
import dev.spaceblack.launcher.system.DeviceControls
import dev.spaceblack.launcher.system.NotificationService
import dev.spaceblack.launcher.ui.Tap
import dev.spaceblack.launcher.ui.longPressFeedback
import dev.spaceblack.launcher.ui.MATCH
import dev.spaceblack.launcher.ui.Sb
import dev.spaceblack.launcher.ui.SbSlider
import dev.spaceblack.launcher.ui.emptyState
import dev.spaceblack.launcher.ui.frame
import dev.spaceblack.launcher.ui.heading
import dev.spaceblack.launcher.ui.icon
import dev.spaceblack.launcher.ui.label
import dev.spaceblack.launcher.ui.panel
import dev.spaceblack.launcher.ui.place
import dev.spaceblack.launcher.ui.pressable
import dev.spaceblack.launcher.ui.rounded
import dev.spaceblack.launcher.ui.row

/** Shared header for the Home-level pages (no navigation bar; they are part of Home). */
private fun FrameLayout.pageHeader(title: String, time: () -> String): android.widget.TextView {
    place(context.heading(title), 40, 32)
    val t = context.label(time(), 26, 600, gravity = Gravity.END)
    place(t, 620, 28, 300); return t
}

/** Now Playing (D-17): artwork left; title, artist, album, progress, transport and volume right. Uses MediaSession. */
class MusicView(ctx: Context, private val time: () -> String, private val askAccess: () -> Unit) : FrameLayout(ctx) {
    private val clock = pageHeader("Now Playing", time)
    private val card = ctx.panel()
    private val empty = ctx.frame()
    private val art = ImageView(ctx).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(0xFF3A3B41.toInt())
        outlineProvider = object : ViewOutlineProvider() { override fun getOutline(v: View, o: Outline) = o.setRoundRect(0, 0, v.width, v.height, Sb.pxf(14)) }
        clipToOutline = true
    }
    private val title = ctx.label("", 40, 600)
    private val artist = ctx.label("", 22, 400, Sb.TEXT2)
    private val album = ctx.label("", 18, 400, Sb.TEXT3)
    private val progress = SbSlider(ctx, 0) { v, done -> if (done) seek(v) }
    private val elapsed = ctx.label("", 16, 400, Sb.TEXT3)
    private val total = ctx.label("", 16, 400, Sb.TEXT3, gravity = Gravity.END)
    private val play = ctx.icon(R.drawable.sb_ic_pause, 48, Sb.TEXT)
    private val volPct = ctx.label("", 18, 400, Sb.TEXT2, gravity = Gravity.END)
    private val vol = DeviceControls.volumeSlider(ctx) { v -> volPct.text = "$v%" }
    private var controller: MediaController? = null
    private val sessions = ctx.getSystemService(MediaSessionManager::class.java)
    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { attach() }   // a player started or stopped
    private var shown = false
    private var playback: PlaybackState? = null
    private var duration = 0L
    private val tick = Runnable { updateProgress() }
    private val cb = object : MediaController.Callback() {
        override fun onMetadataChanged(m: MediaMetadata?) = bindMetadata(m)
        override fun onPlaybackStateChanged(s: PlaybackState?) = bindPlayback(s)
        override fun onSessionDestroyed() {
            controller = null
            bindMetadata(null)
            bindPlayback(null)
        }
    }

    init {
        place(card, 28, 76, 904, 300)
        card.place(art, 24, 24, 252, 252)
        val r = ctx.frame()
        r.place(title, 0, 0, 562); r.place(artist, 0, 52, 562); r.place(album, 0, 82, 562)
        progress.showThumb = true
        r.place(progress, -13, 104, 588); r.place(elapsed, 0, 150, 200); r.place(total, 362, 150, 200)
        val transport = ctx.row(58, Gravity.CENTER)
        transport.addView(ctx.icon(R.drawable.sb_ic_prev, 40, Sb.TEXT).also { it.pressable { controller?.transportControls?.skipToPrevious() } })
        transport.addView(play.also { it.pressable { toggle() } })
        transport.addView(ctx.icon(R.drawable.sb_ic_next, 40, Sb.TEXT).also { it.pressable { controller?.transportControls?.skipToNext() } })
        r.place(transport, 0, 168, 562, 60)
        val vr = ctx.row(16); vr.addView(ctx.icon(R.drawable.sb_ic_speaker, 26))
        vr.addView(vol, LinearLayout.LayoutParams(0, Sb.px(44), 1f)); vr.addView(volPct, LinearLayout.LayoutParams(Sb.px(72), -2))
        r.place(vr, 0, 232, 562, 44)
        card.place(r, 312, 24, 562, 270)
        place(empty, 0, 110, 960, 300)
    }

    private fun attach() {
        controller?.unregisterCallback(cb)
        controller = NotificationService.media(context)
        controller?.registerCallback(cb, Bg.main)
        bindMetadata(controller?.metadata)
        bindPlayback(controller?.playbackState)
    }

    fun onShow() {
        if (!shown) {
            shown = true
            // Needs notification access; without it the empty state asks for it
            runCatching { sessions.addOnActiveSessionsChangedListener(sessionsChanged, ComponentName(context, NotificationService::class.java), Bg.main) }
        }
        attach()
        vol.value = DeviceControls.volume(context); volPct.text = "${vol.value}%"
        clock.text = time()
    }

    /** Hidden: no progress tick and no media callbacks rebuilding a page nobody sees. */
    fun onHide() {
        Bg.main.removeCallbacks(tick)
        if (shown) { shown = false; runCatching { sessions.removeOnActiveSessionsChangedListener(sessionsChanged) } }
        controller?.unregisterCallback(cb); controller = null
        playback = null; duration = 0L
        art.setImageDrawable(null)
    }
    fun onMinute() { clock.text = time() }

    private fun bindMetadata(m: MediaMetadata?) {
        Bg.main.removeCallbacks(tick)
        duration = m?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        empty.removeAllViews()
        if (m == null) {
            art.setImageDrawable(null)
            card.visibility = GONE
            if (!NotificationService.enabled(context)) {
                // The handler belongs to the empty state, so it goes when the card replaces it (the container stays on top)
                empty.addView(context.emptyState(R.drawable.sb_ic_music, "Nothing playing", "Allow notification access to show music.")
                    .apply { pressable { askAccess() } }, LayoutParams(MATCH, MATCH))
            } else empty.addView(context.emptyState(R.drawable.sb_ic_music, "Nothing playing", "Music from your apps will appear here."), LayoutParams(MATCH, MATCH))
            return
        }
        card.visibility = VISIBLE
        title.text = m.getString(MediaMetadata.METADATA_KEY_TITLE) ?: ""
        artist.text = m.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: ""
        album.text = m.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
        val bmp: Bitmap? = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: m.getBitmap(MediaMetadata.METADATA_KEY_ART)
        if (bmp != null) { art.setImageBitmap(bmp); art.setPadding(0, 0, 0, 0); art.clearColorFilter() }
        else { art.setImageResource(R.drawable.sb_ic_disc); art.setColorFilter(0xFF6A6B71.toInt()); art.setPadding(Sb.px(70), Sb.px(70), Sb.px(70), Sb.px(70)) }
        total.text = if (duration > 0) formatPosition(duration) else ""
        updateProgress()
    }

    private fun formatPosition(ms: Long) = Fmt.mmss(ms).trimStart('0').let { if (it.startsWith(":")) "0$it" else it }

    private fun bindPlayback(state: PlaybackState?) {
        playback = state
        Bg.main.removeCallbacks(tick)
        play.setImageResource(if (state?.state == PlaybackState.STATE_PLAYING) R.drawable.sb_ic_pause else R.drawable.sb_ic_play)
        updateProgress()
    }

    private fun updateProgress() {
        val s = playback
        val dur = duration
        progress.visibility = if (dur > 0 && s != null) VISIBLE else INVISIBLE
        if (dur <= 0 || s == null) { elapsed.text = ""; return }
        var pos = s.position
        if (s.state == PlaybackState.STATE_PLAYING) pos += ((android.os.SystemClock.elapsedRealtime() - s.lastPositionUpdateTime) * s.playbackSpeed).toLong()
        pos = pos.coerceIn(0, dur)
        progress.value = (pos * 100 / dur).toInt()
        elapsed.text = formatPosition(pos)
        if (shown && dur > 0 && s.state == PlaybackState.STATE_PLAYING && s.playbackSpeed != 0f)
            Bg.main.postDelayed(tick, 1000)
    }

    private fun seek(pct: Int) { val d = duration; if (d <= 0) return; controller?.transportControls?.seekTo(d * pct / 100) }
    private fun toggle() { val c = controller ?: return; if (playback?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause() else c.transportControls.play() }
}

/** Smart Home (D-17): 3 x 2 tiles, tap toggles, long-press for details. Real Home Assistant state only; never simulated. */
class SmartHomeView(ctx: Context, private val time: () -> String, private val openSettings: () -> Unit, private val toast: (String) -> Unit) : FrameLayout(ctx) {
    private val clock = pageHeader("Smart Home", time)
    private val card = ctx.panel()
    private val empty = ctx.frame()
    private var devices: List<Device> = emptyList()
    private var loadGeneration = 0L

    init { place(card, 28, 76, 904, 300); place(empty, 0, 110, 960, 300) }

    fun onShow() { clock.text = time(); load() }
    fun onMinute() { clock.text = time() }

    private fun load() {
        val generation = ++loadGeneration
        empty.removeAllViews()
        if (!HomeAssistant.configured(context)) {
            card.visibility = GONE
            empty.addView(context.emptyState(R.drawable.sb_ic_home, "No devices", "Connect Home Assistant in Launcher Settings.")
                .apply { pressable { openSettings() } }, LayoutParams(MATCH, MATCH))
            return
        }
        HomeAssistant.load(context, limit = 6) callback@{ r ->
            if (generation != loadGeneration) return@callback
            r.onSuccess { devices = it; render() }
            r.onFailure {
                card.visibility = GONE; empty.removeAllViews()
                empty.addView(context.emptyState(R.drawable.sb_ic_alert_circle, "Home Assistant unavailable", "Check the address and token in Launcher Settings."), LayoutParams(MATCH, MATCH))
            }
        }
    }

    private fun render() {
        card.visibility = VISIBLE; card.removeAllViews(); empty.removeAllViews()
        devices.forEachIndexed { i, d ->
            val on = d.state == "on" || d.state == "heat" || d.state == "cool" || d.state == "playing"
            val neutral = d.domain == "climate" || d.domain == "sensor"
            val c = if (on && !neutral) Sb.WARM else if (neutral) Sb.TEXT2 else Sb.TEXT3
            val t = context.frame().apply { background = rounded(if (on) 0x16FFFFFF else 0x0AFFFFFF, 16) }
            t.place(context.icon(HomeAssistant.icon(d.domain), 38, c), 18, 16)
            t.place(context.label(d.detail, 19, 400, c, gravity = Gravity.END), 110, 20, 146)
            t.place(context.label(d.name, 21, 500, if (on || neutral) Sb.TEXT else Sb.TEXT2), 18, 78, 238)
            t.pressable {
                if (neutral) return@pressable
                HomeAssistant.toggle(context, d) { ok -> if (ok) Bg.main.postDelayed({ load() }, 600) else toast("Couldn’t reach ${d.name}") }
            }
            t.setOnLongClickListener { it.longPressFeedback(); toast("${d.name}: ${d.detail}"); true }
            card.place(t, 24 + (i % 3) * 290, 24 + (i / 3) * 132, 274, 120)
        }
    }
}
