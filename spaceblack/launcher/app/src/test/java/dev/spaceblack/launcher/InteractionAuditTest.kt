package dev.spaceblack.launcher

import android.content.ComponentName
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import dev.spaceblack.launcher.data.AppEntry
import dev.spaceblack.launcher.home.HomePager
import dev.spaceblack.launcher.pages.MultitaskPage
import dev.spaceblack.launcher.ui.SbSlider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w960dp-h480dp-land-mdpi")
class InteractionAuditTest {
    private fun activity() = Robolectric.buildActivity(MainActivity::class.java).setup().get()

    private fun stationaryFingers(send: (MotionEvent) -> Unit) {
        fun event(action: Int, vararg fingers: Int) {
            val ids = fingers.map { MotionEvent.PointerProperties().apply { id = it } }.toTypedArray()
            val points = fingers.map { MotionEvent.PointerCoords().apply {
                x = if (it == 0) 40f else 160f
                y = if (it == 0) 240f else 30f
            } }.toTypedArray()
            val e = MotionEvent.obtain(0, 100, action, fingers.size, ids, points, 0, 0, 1f, 1f, 0, 0, 0, 0)
            try { send(e) } finally { e.recycle() }
        }
        event(MotionEvent.ACTION_DOWN, 0)
        event(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 0, 1)
        event(MotionEvent.ACTION_POINTER_UP, 0, 1)
        event(MotionEvent.ACTION_MOVE, 1)
        event(MotionEvent.ACTION_UP, 1)
    }

    @Test fun secondFingerCannotCommitAnotherSliderValue() {
        val ctx = activity()
        val changes = mutableListOf<Pair<Int, Boolean>>()
        val slider = SbSlider(ctx, 50) { value, final -> changes += value to final }
        FrameLayout(ctx).addView(slider)
        slider.layout(0, 0, 200, 280)
        stationaryFingers { slider.onTouchEvent(it) }
        assertEquals(listOf(changes.first().first to false, changes.first().first to true), changes)
    }

    @Test fun twoStationaryFingersCannotDismissAnApp() {
        val ctx = activity()
        val page = MultitaskPage(ctx)
        page.build()
        fun field(name: String) = page.javaClass.getDeclaredField(name).apply { isAccessible = true }
        val app = AppEntry("App", ComponentName("example", "example.Main"), false)
        field("apps").set(page, listOf(app))
        val stage = field("stage").get(page) as FrameLayout
        stage.layout(0, 0, 960, 290)
        stationaryFingers { stage.dispatchTouchEvent(it) }
        assertTrue((field("dismissed").get(page) as Set<*>).isEmpty())
    }

    @Test fun outwardSwipeOnSmartHomeDoesNotReloadThePage() {
        val ctx = activity()
        val entries = mutableListOf<Int>()
        val pager = HomePager(ctx, List(3) { View(ctx) }, {}, { entries += it })
        pager.layout(0, 0, 960, 480)
        pager.goTo(2, false)
        val sequence = listOf(MotionEvent.ACTION_DOWN to 850f, MotionEvent.ACTION_MOVE to 300f, MotionEvent.ACTION_UP to 100f)
        sequence.forEachIndexed { i, (action, x) ->
            val e = MotionEvent.obtain(0, i * 100L, action, x, 100f, 0)
            try { pager.dispatchTouchEvent(e) } finally { e.recycle() }
        }
        assertEquals(listOf(2), entries)
    }

    @Test fun overlappingAlarmSurvivesDuplicateDeliveryAndRecreation() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        val type = dev.spaceblack.launcher.alarm.AlarmActivity::class.java
        fun ring(id: Int, delivery: String) = android.content.Intent(ctx, type)
            .putExtra(dev.spaceblack.launcher.alarm.AlarmScheduler.EXTRA_ID, id)
            .putExtra("ring_delivery", delivery)
        val first = ring(-1, "first")
        val second = ring(13, "second")
        val controller = Robolectric.buildActivity(type, first).setup()
        controller.newIntent(second)
        controller.newIntent(second)
        controller.recreate()
        val alarm = controller.get()
        val stop = type.getDeclaredMethod("finishAlarm").apply { isAccessible = true }
        stop.invoke(alarm)
        assertFalse(alarm.isFinishing)
        assertEquals(13, alarm.intent.getIntExtra(dev.spaceblack.launcher.alarm.AlarmScheduler.EXTRA_ID, 0))
        stop.invoke(alarm)
        assertTrue(alarm.isFinishing)
    }
}
