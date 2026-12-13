package dev.spaceblack.launcher

import android.os.SystemClock
import android.view.MotionEvent
import dev.spaceblack.launcher.alarm.TimerStore
import dev.spaceblack.launcher.core.Bg
import dev.spaceblack.launcher.core.Prefs
import dev.spaceblack.launcher.home.HomeView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w960dp-h480dp-land-mdpi")
class ClockSchedulingTest {
    private fun field(name: String) = MainActivity::class.java.getDeclaredField(name).apply { isAccessible = true }

    @Test fun countdownRunsOnlyWhileActiveAndVisible() {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        val tick = field("secondTick").get(a) as Runnable
        fun ticking() = Bg.main.hasCallbacks(tick)
        try {
            assertFalse(ticking())
            TimerStore.start(a, "Test", 120_000)
            assertTrue(ticking())
            a.openTimer()
            assertFalse(ticking())
            a.back()
            assertTrue(ticking())
            ctl.pause()
            assertFalse(ticking())
            ctl.resume()
            assertTrue(ticking())
            TimerStore.pause(a)
            assertFalse(ticking())
            TimerStore.resume(a)
            assertTrue(ticking())
            TimerStore.cancel(a)
            assertFalse(ticking())
        } finally { ctl.pause().stop().destroy() }
    }

    @Test fun dimClockSleepsUntilInputAndRearmsOnWake() {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        val idle = field("idleCheck").get(a) as Runnable
        val home = field("home").get(a) as HomeView
        try {
            assertTrue(Bg.main.hasCallbacks(idle))
            field("lastTouch").setLong(a, SystemClock.elapsedRealtime() - Prefs.of(a).aodAfterMin * 60_000L)
            idle.run()
            assertNotEquals(HomeView.Mode.ACTIVE, home.mode)
            assertFalse(Bg.main.hasCallbacks(idle))
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(0, 1, action, 400f, 200f, 0)
                try { a.dispatchTouchEvent(event) } finally { event.recycle() }
            }
            assertEquals(HomeView.Mode.ACTIVE, home.mode)
            assertTrue(Bg.main.hasCallbacks(idle))
            ctl.pause()
            assertFalse(Bg.main.hasCallbacks(idle))
            ctl.resume()
        } finally { ctl.pause().stop().destroy() }
    }
}
