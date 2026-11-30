package dev.spaceblack.launcher

import android.content.ComponentName
import android.provider.Settings
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import dev.spaceblack.launcher.core.Prefs
import dev.spaceblack.launcher.data.AppIcons
import dev.spaceblack.launcher.pages.LauncherSettingsPage
import dev.spaceblack.launcher.pages.MultitaskPage
import dev.spaceblack.launcher.pages.NotificationsPage
import dev.spaceblack.launcher.system.NotificationService
import dev.spaceblack.launcher.ui.Page
import dev.spaceblack.launcher.ui.SbSlider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/** Regression tests for defects found in the 0.1.11 code audit (fixed in 0.1.12). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w960dp-h480dp-land-mdpi")
class AuditRegressionTest {
    private fun activity(): MainActivity = Robolectric.buildActivity(MainActivity::class.java).setup().get().also {
        Prefs.of(it).aodAfterMin = 600; Prefs.of(it).tickerOn = false
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> field(o: Any, name: String): T {
        var c: Class<*>? = o.javaClass
        while (c != null) {
            c.declaredFields.firstOrNull { it.name == name }?.let { it.isAccessible = true; return it.get(o) as T }
            c = c.superclass
        }
        error("no field $name")
    }

    private fun texts(v: View): List<TextView> = when (v) {
        is TextView -> listOf(v)
        is ViewGroup -> (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        else -> emptyList()
    }

    /** The "Tap to allow" handler used to stay on the container above the list after access was granted. */
    @Test fun notificationSetupPromptLeavesWithItsEmptyState() {
        val a = activity()
        Settings.Secure.putString(a.contentResolver, "enabled_notification_listeners", "")
        val page = NotificationsPage(a); a.open(page)
        val empty: FrameLayout = field(page, "empty")
        assertTrue("the prompt is tappable", empty.getChildAt(0).hasOnClickListeners())
        Settings.Secure.putString(a.contentResolver, "enabled_notification_listeners", ComponentName(a, NotificationService::class.java).flattenToString())
        page.onHide(); page.onShow()   // back from Settings with access granted
        assertFalse("the container above the list takes no taps", empty.isClickable || empty.hasOnClickListeners())
    }

    /** pressable() on the stage replaced its swipe listener; the prompt now carries its own handler. */
    @Test fun recentsSetupPromptKeepsTheStageSwipeListener() {
        val a = activity()
        val page = MultitaskPage(a); a.open(page)
        val stage: FrameLayout = field(page, "stage")
        assertFalse(stage.hasOnClickListeners())
    }

    @Test fun iconCacheHoldsOneLookAtATime() {
        val a = activity()
        val cache = AppIcons::class.java.getDeclaredField("cache").apply { isAccessible = true }.get(AppIcons) as Map<*, *>
        AppIcons.clear()
        for (b in 50..59) { Prefs.of(a).iconBrightness = b; AppIcons.own(a, R.drawable.sb_app_alarms, 76) }
        assertEquals(1, cache.size)
    }

    @Test fun sliderReportsOnlyChanges() {
        val a = activity()
        var calls = 0
        val s = SbSlider(a, 50) { _, _ -> calls++ }
        (a.window.decorView as ViewGroup).addView(s, ViewGroup.LayoutParams(300, 44))
        s.layout(0, 0, 300, 44)
        s.dispatchTouchEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 150f, 22f, 0))
        repeat(20) { s.dispatchTouchEvent(MotionEvent.obtain(0, 1L + it, MotionEvent.ACTION_MOVE, 150f + (it % 2) * 0.5f, 22f, 0)) }
        s.dispatchTouchEvent(MotionEvent.obtain(0, 30, MotionEvent.ACTION_UP, 150f, 22f, 0))
        assertEquals("press and release only", 2, calls)
    }

    @Test fun settingsShowsAnEditedValueAtOnce() {
        val a = activity()
        Prefs.of(a).tickerStocks = "NVDA"
        val settings = LauncherSettingsPage(a); a.open(settings)
        LauncherSettingsPage::class.java.getDeclaredField("current").apply { isAccessible = true }.setInt(settings, 2)
        settings.onShow()
        val detail: FrameLayout = field(settings, "detail")
        (texts(detail).first { it.text == "Stocks" }.parent as View).performClick()
        val input = field<ArrayList<Page>>(a, "stack").last()
        field<EditText>(input, "field").apply { setText("AAPL"); onEditorAction(EditorInfo.IME_ACTION_DONE) }
        ShadowLooper.idleMainLooper()
        assertTrue(texts(detail).any { it.text == "AAPL" })
    }

    /** A toast used to clear the whole overlay layer, volume popup included. */
    @Test fun toastLeavesTheVolumePopup() {
        val a = activity()
        a.onKeyDown(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP))
        val vol: View? = field(a, "volView")
        assertNotNull(vol)
        a.toast("Saved")
        assertNotNull("volume popup still on screen", vol!!.parent)
    }
}
