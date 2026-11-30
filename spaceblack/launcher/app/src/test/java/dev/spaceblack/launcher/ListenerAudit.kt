package dev.spaceblack.launcher
import dev.spaceblack.launcher.data.WeatherRepo
import dev.spaceblack.launcher.data.MarketRepo
import dev.spaceblack.launcher.pages.WeatherPage
import dev.spaceblack.launcher.pages.MarketsPage
import dev.spaceblack.launcher.pages.NotificationsPage
import dev.spaceblack.launcher.system.NotificationService
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w960dp-h480dp-land-mdpi")
class ListenerAudit {
    private fun count(type: Class<*>) = (type.getDeclaredField("listeners").apply { isAccessible = true }.get(null) as List<*>).size
    private fun check(type: Class<*>, open: (MainActivity) -> Unit) {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = ctl.get()
        val start = count(type)
        repeat(12) { open(activity); activity.home() }
        assertEquals("listeners after 12 visits", start, count(type))
    }
    @Test fun weatherReleasesClosedPages() = check(WeatherRepo::class.java) { it.open(WeatherPage(it)) }
    @Test fun marketsReleasesClosedPages() = check(MarketRepo::class.java) { it.open(MarketsPage(it)) }
    @Test fun notificationsReleasesClosedPages() = check(NotificationService::class.java) { it.open(NotificationsPage(it)) }
}
