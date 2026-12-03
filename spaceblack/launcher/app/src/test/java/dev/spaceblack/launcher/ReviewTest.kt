package dev.spaceblack.launcher

import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import dev.spaceblack.launcher.alarm.AlarmActivity
import dev.spaceblack.launcher.core.Bg
import dev.spaceblack.launcher.home.HomePager
import dev.spaceblack.launcher.pages.TimerPage
import dev.spaceblack.launcher.pages.Wheel
import dev.spaceblack.launcher.ui.Sb
import dev.spaceblack.launcher.ui.SbSlider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w960dp-h480dp-land-mdpi")
class ReviewTest {
    private fun send(view: View, action: Int, x: Int, y: Int) {
        val event = MotionEvent.obtain(0L, 25L, action, x.toFloat(), y.toFloat(), 0)
        try { view.onTouchEvent(event) } finally { event.recycle() }
    }
    @Test fun wheelAdvancesOnce() {
        val ctx = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val wheel = Wheel(ctx, (0..59).map { it.toString() }, 5)
        FrameLayout(ctx).addView(wheel)
        wheel.layout(0, 0, Sb.px(84), Sb.px(204))
        send(wheel, 0, 20, Sb.px(200))
        send(wheel, 2, 20, Sb.px(166))
        send(wheel, 1, 20, Sb.px(166))
        assertEquals(6, wheel.value)
    }
    @Test fun canceledPagerDoesNotNavigate() {
        val ctx = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        var opened = 0
        val pager = HomePager(ctx, List(3) { View(ctx) }, { opened++ }, {})
        pager.layout(0, 0, 960, 480)
        val down = MotionEvent.obtain(0,0,0,450f,360f,0)
        pager.onInterceptTouchEvent(down); down.recycle()
        send(pager, 2, 450, 110)
        send(pager, 3, 450, 110)
        assertEquals(0, opened)
    }
    @Test fun canceledSliderRestoresInitialValue() {
        val ctx = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        var commits = 0
        val slider = SbSlider(ctx, 31) { _, done -> if (done) commits++ }
        FrameLayout(ctx).addView(slider)
        slider.layout(0,0,400,44)
        send(slider,0,200,22); send(slider,3,330,22)
        assertEquals(0, commits); assertEquals(31, slider.value)
    }
    @Test fun emptyTimerSchedulesNoTick() {
        val ctx = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        dev.spaceblack.launcher.alarm.TimerStore.cancel(ctx)
        val timer = TimerPage(ctx)
        ctx.open(timer)
        val tick = TimerPage::class.java.getDeclaredField("tick").apply { isAccessible = true }.get(timer) as Runnable
        assertFalse(Bg.main.hasCallbacks(tick))
    }
    @Test fun destructionRemovesAlarmTimeout() {
        val controller = Robolectric.buildActivity(AlarmActivity::class.java).setup()
        val stop = AlarmActivity::class.java.getDeclaredField("autoStop").apply { isAccessible = true }.get(controller.get()) as Runnable
        assertTrue(Bg.main.hasCallbacks(stop))
        controller.pause().stop().destroy()
        assertFalse(Bg.main.hasCallbacks(stop))
    }
    @Test fun staleTimerDeliveryPreservesReplacement() {
        val ctx = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        dev.spaceblack.launcher.alarm.TimerStore.start(ctx, "replacement", 120_000L)
        val delivery = android.content.Intent(dev.spaceblack.launcher.alarm.AlarmScheduler.ACTION_TIMER)
        dev.spaceblack.launcher.alarm.AlarmReceiver().onReceive(ctx, delivery)
        assertEquals("replacement", dev.spaceblack.launcher.alarm.TimerStore.get(ctx)?.label)
    }
    @Test fun unreadableSoundFallsBackToPlayableDefault() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        val missing = android.net.Uri.parse("content://test/missing-sound")
        val fallback = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM)
        org.robolectric.shadows.ShadowMediaPlayer.addException(
            org.robolectric.shadows.util.DataSource.toDataSource(ctx, missing), java.io.IOException("missing"))
        org.robolectric.shadows.ShadowMediaPlayer.addMediaInfo(
            org.robolectric.shadows.util.DataSource.toDataSource(ctx, fallback),
            org.robolectric.shadows.ShadowMediaPlayer.MediaInfo())
        val alarm = dev.spaceblack.launcher.alarm.Alarm(87, 7, 0, sound = missing.toString())
        dev.spaceblack.launcher.alarm.AlarmStore.upsert(ctx, alarm)
        val intent = android.content.Intent(ctx, AlarmActivity::class.java)
            .putExtra(dev.spaceblack.launcher.alarm.AlarmScheduler.EXTRA_ID, alarm.id)
        val activity = Robolectric.buildActivity(AlarmActivity::class.java, intent).setup().get()
        val player = AlarmActivity::class.java.getDeclaredField("player")
            .apply { isAccessible = true }.get(activity) as? android.media.MediaPlayer
        assertTrue("Fallback player started", player?.isPlaying == true)
    }
}
