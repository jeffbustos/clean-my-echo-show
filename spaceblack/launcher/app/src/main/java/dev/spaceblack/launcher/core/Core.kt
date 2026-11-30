package dev.spaceblack.launcher.core

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/** One small background thread for network and disk work; results return on the main thread. */
object Bg {
    private val pool = Executors.newSingleThreadExecutor { r -> Thread(r, "sb-bg").apply { priority = Thread.MIN_PRIORITY } }
    val main = Handler(Looper.getMainLooper())
    fun <T> run(work: () -> T, done: (Result<T>) -> Unit) {
        pool.execute { val r = runCatching(work); main.post { done(r) } }
    }
    fun io(work: () -> Unit) = pool.execute { runCatching(work) }
}

object Http {
    fun get(url: String, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 10_000): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = timeoutMs; c.readTimeout = timeoutMs
        c.setRequestProperty("User-Agent", "SpaceBlackLauncher/0.1")
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        try {
            val code = c.responseCode
            if (code !in 200..299) throw java.io.IOException("HTTP $code")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    fun post(url: String, body: String, headers: Map<String, String> = emptyMap()): Int {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 10_000; c.readTimeout = 10_000
        c.setRequestProperty("Content-Type", "application/json")
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        try { c.outputStream.use { it.write(body.toByteArray()) }; return c.responseCode } finally { c.disconnect() }
    }
}

/** Launcher preferences. Everything stays on the device; nothing personal is bundled in the APK or the repository. */
class Prefs(ctx: Context) {
    val sp: SharedPreferences = ctx.applicationContext.getSharedPreferences("spaceblack", Context.MODE_PRIVATE)

    var iconBrightness by IntPref("icon_brightness", 80)     // D-15: about 20% darker
    var iconSaturation by IntPref("icon_saturation", 85)
    var iconGraphite by IntPref("icon_graphite_v2", 0)       // D-15: graphite filter strength (AppIcons), off by default (owner, 2026-11-29)
    var use24h by BoolPref("use_24h", false)
    var autoNight by BoolPref("auto_night", true)
    var aodAfterMin by IntPref("aod_after_min", 2)
    var nightLux by IntPref("night_lux", 3)
    var tickerOn by BoolPref("ticker_on", true)
    var tickerIndexes by StrPref("ticker_indexes", "SPX,DJI,NDX,RUT,VIX")
    var tickerCrypto by StrPref("ticker_crypto", "BTC,ETH,SOL,XRP,ADA")
    var tickerStocks by StrPref("ticker_stocks", "NVDA,AMZN,GOOGL,SOFI,BAC")
    var weatherPlace by StrPref("weather_place", "")
    var weatherLat by StrPref("weather_lat", "")
    var weatherLon by StrPref("weather_lon", "")
    var fahrenheit by BoolPref("fahrenheit", true)
    var haUrl by StrPref("ha_url", "")
    var haToken by StrPref("ha_token", "")
    var haEntities by StrPref("ha_entities", "")
    var hidden by StrSetPref("hidden_apps")
    var appOrder by StrPref("app_order", "")
    var soundsOn by BoolPref("silent_restore", true)
    var tapSound by BoolPref("tap_sound", true)

    private inner class IntPref(val k: String, val d: Int) { operator fun getValue(t: Any?, p: Any?) = sp.getInt(k, d); operator fun setValue(t: Any?, p: Any?, v: Int) = sp.edit().putInt(k, v).apply() }
    private inner class BoolPref(val k: String, val d: Boolean) { operator fun getValue(t: Any?, p: Any?) = sp.getBoolean(k, d); operator fun setValue(t: Any?, p: Any?, v: Boolean) = sp.edit().putBoolean(k, v).apply() }
    private inner class StrPref(val k: String, val d: String) { operator fun getValue(t: Any?, p: Any?): String = sp.getString(k, d) ?: d; operator fun setValue(t: Any?, p: Any?, v: String) = sp.edit().putString(k, v).apply() }
    private inner class StrSetPref(val k: String) { operator fun getValue(t: Any?, p: Any?): Set<String> = sp.getStringSet(k, emptySet())!!.toSet(); operator fun setValue(t: Any?, p: Any?, v: Set<String>) = sp.edit().putStringSet(k, v).apply() }

    companion object {
        @Volatile private var inst: Prefs? = null
        fun of(ctx: Context) = inst ?: synchronized(this) { inst ?: Prefs(ctx).also { inst = it } }
    }
}

object Fmt {
    fun is24(ctx: Context) = Prefs.of(ctx).use24h || DateFormat.is24HourFormat(ctx) && Prefs.of(ctx).use24h
    fun clock(ctx: Context, d: Date = Date()): String = SimpleDateFormat(if (Prefs.of(ctx).use24h) "H:mm" else "h:mm", Locale.getDefault()).format(d)
    fun ampm(d: Date = Date()): String = SimpleDateFormat("a", Locale.US).format(d).uppercase()
    fun weekday(d: Date = Date()): String = SimpleDateFormat("EEEE", Locale.getDefault()).format(d)
    fun date(d: Date = Date()): String = SimpleDateFormat("MMMM d", Locale.getDefault()).format(d)
    fun fullDate(d: Date = Date()): String = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(d)
    fun hm(ctx: Context, h: Int, m: Int): Pair<String, String> {
        if (Prefs.of(ctx).use24h) return String.format(Locale.US, "%d:%02d", h, m) to ""
        val h12 = if (h % 12 == 0) 12 else h % 12
        return String.format(Locale.US, "%d:%02d", h12, m) to if (h < 12) "AM" else "PM"
    }
    fun mmss(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        return if (s >= 3600) String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) else String.format(Locale.US, "%02d:%02d", s / 60, s % 60)
    }
}
