package dev.spaceblack.launcher

import android.graphics.Bitmap
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.ImageView
import dev.spaceblack.launcher.core.Bg
import dev.spaceblack.launcher.core.Prefs
import dev.spaceblack.launcher.data.WeatherRepo
import dev.spaceblack.launcher.home.MusicView
import dev.spaceblack.launcher.pages.Wheel
import dev.spaceblack.launcher.ui.Sb
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w960dp-h480dp-land-mdpi")
class DecemberAuditTest {
    private fun activity() = Robolectric.buildActivity(MainActivity::class.java).setup().get()
    private fun field(o: Any, name: String) = o.javaClass.getDeclaredField(name).apply { isAccessible = true }

    @Test fun hiddenMediaPageReleasesItsArtwork() {
        val page = MusicView(activity(), { "12" }, {})
        val art = field(page, "art").get(page) as ImageView
        art.setImageBitmap(Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888))
        page.onHide()
        assertNull(art.drawable)
    }

    @Test fun emptyMediaPageDoesNotPoll() {
        val page = MusicView(activity(), { "12" }, {})
        page.onShow()
        try { assertFalse(Bg.main.hasCallbacks(field(page, "tick").get(page) as Runnable)) }
        finally { page.onHide() }
    }

    @Test fun stationarySecondFingerCannotTurnWheel() {
        val ctx = activity()
        val w = Wheel(ctx, (0..59).map(Int::toString), 15)
        FrameLayout(ctx).addView(w)
        w.layout(0, 0, Sb.px(84), Sb.px(204))
        fun send(action: Int, vararg fingers: Pair<Int, Int>) {
            val ids = fingers.map { MotionEvent.PointerProperties().apply { id = it.first; toolType = MotionEvent.TOOL_TYPE_FINGER } }.toTypedArray()
            val xy = fingers.map { MotionEvent.PointerCoords().apply { x = 30f; y = Sb.pxf(it.second); pressure = 1f; size = 1f } }.toTypedArray()
            val e = MotionEvent.obtain(0, 100, action, fingers.size, ids, xy, 0, 0, 1f, 1f, 0, 0, 0, 0)
            try { w.onTouchEvent(e) } finally { e.recycle() }
        }
        send(MotionEvent.ACTION_DOWN, 0 to 180)
        send(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 0 to 180, 1 to 78)
        send(MotionEvent.ACTION_POINTER_UP, 0 to 180, 1 to 78)
        send(MotionEvent.ACTION_MOVE, 1 to 78)
        send(MotionEvent.ACTION_UP, 1 to 78)
        assertEquals(15, w.value)
    }

    @Test fun obsoleteWeatherCacheIsNotRelabeled() {
        val ctx = activity()
        val prefs = Prefs.of(ctx)
        prefs.weatherLat = "40"; prefs.weatherLon = "-74"; prefs.fahrenheit = false
        val body = """{"current":{"temperature_2m":75,"apparent_temperature":77,"relative_humidity_2m":55,"wind_speed_10m":4,"weather_code":1},"daily":{"time":["2026-12-01"],"weather_code":[1],"temperature_2m_max":[77],"temperature_2m_min":[70]}}"""
        prefs.sp.edit().putString("weather_cache", body).putString("weather_cache_key","40|-74|true").putLong("weather_cache_time",1000L).commit()
        field(WeatherRepo, "current").set(null,null)
        WeatherRepo.javaClass.getDeclaredMethod("restore",android.content.Context::class.java).apply { isAccessible = true }.invoke(WeatherRepo,ctx)
        assertNull(WeatherRepo.current)
    }

    @Test fun tappingRightRecentCardTargetsThatApp() {
        val ctx = activity()
        val page = dev.spaceblack.launcher.pages.MultitaskPage(ctx)
        page.build()
        val stage = field(page, "stage").get(page) as FrameLayout
        val cards = listOf("centre.app", "right.app").map {
            dev.spaceblack.launcher.data.AppEntry(it, android.content.ComponentName(it, "$it.Main"), false)
        }
        field(page, "apps").set(page, cards)
        stage.layout(0, 0, 960, 290)
        cards.forEachIndexed { i, app ->
            val card = FrameLayout(ctx)
            stage.addView(card)
            card.tag = app
            if (i == 0) card.layout(256, 48, 704, 272) else card.layout(736, 48, 1100, 272)
        }
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(0, 100, action, 800f, 100f, 0)
            try { stage.dispatchTouchEvent(event) } finally { event.recycle() }
        }
        assertEquals(cards[1].component, org.robolectric.Shadows.shadowOf(ctx).nextStartedActivity?.component)
    }
}
