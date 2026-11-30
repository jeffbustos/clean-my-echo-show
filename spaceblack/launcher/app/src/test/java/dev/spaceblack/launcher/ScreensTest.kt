package dev.spaceblack.launcher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import dev.spaceblack.launcher.alarm.Alarm
import dev.spaceblack.launcher.alarm.AlarmStore
import dev.spaceblack.launcher.alarm.TimerStore
import dev.spaceblack.launcher.pages.AlarmEditPage
import dev.spaceblack.launcher.pages.AlarmsPage
import dev.spaceblack.launcher.pages.DrawerPage
import dev.spaceblack.launcher.pages.HiddenAppsPage
import dev.spaceblack.launcher.pages.LauncherSettingsPage
import dev.spaceblack.launcher.pages.MarketsPage
import dev.spaceblack.launcher.pages.MultitaskPage
import dev.spaceblack.launcher.pages.NotificationsPage
import dev.spaceblack.launcher.pages.PowerPage
import dev.spaceblack.launcher.pages.TimerPage
import dev.spaceblack.launcher.pages.WeatherPage
import dev.spaceblack.launcher.ui.DialogSpec
import dev.spaceblack.launcher.ui.DialogTone
import dev.spaceblack.launcher.ui.Page
import dev.spaceblack.launcher.ui.ToastKind
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File

/**
 * Opens every launcher screen on a 960 x 480 mdpi display (1 design px = 1 device px) and writes PNGs to
 * app/build/screens for comparison with spaceblack/design/previews/screens. Fails on any crash.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30], qualifiers = "w960dp-h480dp-land-mdpi")
class ScreensTest {
    private val out = File("build/screens").apply { mkdirs() }

    private fun shot(a: MainActivity, name: String) {
        repeat(3) { ShadowLooper.idleMainLooper(300, java.util.concurrent.TimeUnit.MILLISECONDS) }
        val root: View = a.window.decorView
        root.measure(View.MeasureSpec.makeMeasureSpec(960, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 960, 480)
        val b = Bitmap.createBitmap(960, 480, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(b))
        File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun allScreens() {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        // Robolectric fast-forwards its clock to run delayed tasks; keep Always-On from triggering mid-test.
        dev.spaceblack.launcher.core.Prefs.of(a).aodAfterMin = 600
        // The ticker redraws every frame once market data arrives over the network, which never lets the looper idle.
        dev.spaceblack.launcher.core.Prefs.of(a).tickerOn = false
        AlarmStore.save(a, listOf(Alarm(1, 7, 30, "Work", 0b0011111), Alarm(2, 9, 0, "Weekend", 0b1100000, enabled = false)))
        a.home(); shot(a, "home")
        TimerStore.start(a, "Kitchen Timer", 7 * 60_000L + 30_000L)
        a.home(); shot(a, "home-timer")
        val pages: List<Pair<String, (MainActivity) -> Page>> = listOf(
            "drawer" to ::DrawerPage, "alarms" to ::AlarmsPage, "alarm-edit" to { h -> AlarmEditPage(h, AlarmStore.get(h, 1)) },
            "timer" to ::TimerPage, "markets" to ::MarketsPage, "weather" to ::WeatherPage, "notif-center" to ::NotificationsPage,
            "multitask" to ::MultitaskPage, "launcher-settings" to ::LauncherSettingsPage, "hidden-apps" to ::HiddenAppsPage, "power" to ::PowerPage,
        )
        for ((n, f) in pages) { a.home(); a.open(f(a)); shot(a, n) }
        a.home(); a.dialog(DialogSpec(R.drawable.sb_ic_trash, "Uninstall application?", "This application and its local data\nwill be removed from your device.", confirm = "Uninstall", tone = DialogTone.DESTRUCTIVE, onConfirm = {})); shot(a, "dialog-destructive")
        a.back(); a.toast("Settings saved", ToastKind.SUCCESS); shot(a, "toast")
        TimerStore.cancel(a); a.home(); a.open(TimerPage(a)); shot(a, "timer-empty")
        // Always-On and Night render paths
        a.home(); a.javaClass.getDeclaredMethod("dim", dev.spaceblack.launcher.home.HomeView.Mode::class.java).apply { isAccessible = true }.invoke(a, dev.spaceblack.launcher.home.HomeView.Mode.AOD); shot(a, "aod")
        a.javaClass.getDeclaredMethod("dim", dev.spaceblack.launcher.home.HomeView.Mode::class.java).apply { isAccessible = true }.invoke(a, dev.spaceblack.launcher.home.HomeView.Mode.NIGHT); shot(a, "night")
        ctl.pause().stop().destroy()
    }
}
