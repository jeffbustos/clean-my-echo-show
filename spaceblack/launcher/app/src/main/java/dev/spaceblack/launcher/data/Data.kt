package dev.spaceblack.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.graphics.drawable.Drawable
import android.os.Process
import dev.spaceblack.launcher.R
import dev.spaceblack.launcher.core.Bg
import dev.spaceblack.launcher.core.Http
import dev.spaceblack.launcher.core.Prefs
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.roundToInt

// ---------------------------------------------------------------- apps

data class AppEntry(val label: String, val component: ComponentName, val system: Boolean, val shortcut: ShortcutInfo? = null, val iconRes: Int = 0) {
    val key: String get() = if (shortcut == null) component.flattenToShortString()
        else component.packageName + "/shortcut:" + android.net.Uri.encode(shortcut.id)
    fun icon(ctx: Context): Drawable {
        if (iconRes != 0) return ctx.getDrawable(iconRes)!!
        if (shortcut != null) {
            val launcher = ctx.getSystemService(LauncherApps::class.java)
            return launcher.getShortcutIconDrawable(shortcut, ctx.resources.displayMetrics.densityDpi)
                ?: ctx.packageManager.getApplicationIcon(shortcut.`package`)
        }
        return ctx.packageManager.getActivityIcon(component)
    }
}

object Apps {
    private var cache: List<AppEntry>? = null

    // Cache and callbacks belong to the UI thread. Only package discovery runs on a worker.
    private var generation = 0
    private var loading = false
    private val waiting = mutableListOf<(Boolean) -> Unit>()

    fun invalidate() { generation++; cache = null }

    fun prepare(ctx: Context, ready: (Boolean) -> Unit = {}) {
        if (cache != null) { ready(true); return }
        waiting += ready
        if (loading) return
        loadAsync(ctx.applicationContext)
    }

    private fun loadAsync(ctx: Context) {
        val requested = generation
        loading = true
        Bg.run({ load(ctx) }) { result ->
            if (requested != generation && cache == null) {
                loadAsync(ctx)
                return@run
            }
            loading = false
            if (cache == null) cache = result.getOrNull()
            val success = cache != null
            val callbacks = waiting.toList()
            waiting.clear()
            callbacks.forEach { it(success) }
        }
    }

    fun all(ctx: Context): List<AppEntry> = cache ?: load(ctx).also { cache = it }

    private fun load(ctx: Context): List<AppEntry> {
        val la = ctx.getSystemService(LauncherApps::class.java)
        val list = la.getActivityList(null, Process.myUserHandle()).filter { it.componentName.packageName != ctx.packageName }.map {
            val component = it.componentName
            val system = it.applicationInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            when (component.packageName) {
                "com.weawow" -> AppEntry("Weather", component, system, iconRes = R.drawable.weather_tile)
                "org.cromite.cromite" -> AppEntry("Chrome", component, system, iconRes = R.drawable.chrome_tile)
                else -> AppEntry(it.label.toString(), component, system)
            }
        }
        val query = LauncherApps.ShortcutQuery().setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
        val shortcuts = if (la.hasShortcutHostPermission()) la.getShortcuts(query, Process.myUserHandle()).orEmpty() else emptyList()
        val pinned = shortcuts.filter { it.isEnabled }.map {
            AppEntry(it.shortLabel.toString(), it.activity ?: ComponentName(it.`package`, ""), false, it)
        }
        val order = Prefs.of(ctx).appOrder.split('|').filter { it.isNotEmpty() }
        return (list + pinned).sortedWith(compareBy<AppEntry> { val i = order.indexOf(it.key); if (i < 0) Int.MAX_VALUE else i }.thenBy { it.label.lowercase(Locale.getDefault()) })
    }

    fun visible(ctx: Context): List<AppEntry> { val h = Prefs.of(ctx).hidden; return all(ctx).filter { it.key !in h } }
    fun hiddenApps(ctx: Context): List<AppEntry> { val h = Prefs.of(ctx).hidden; return all(ctx).filter { it.key in h } }

    fun setHidden(ctx: Context, app: AppEntry, hide: Boolean) {
        val p = Prefs.of(ctx); p.hidden = if (hide) p.hidden + app.key else p.hidden - app.key
    }

    fun saveOrder(ctx: Context, apps: List<AppEntry>) { Prefs.of(ctx).appOrder = apps.joinToString("|") { it.key }; invalidate() }

    /** Opens an app. With [from], the app grows out of that icon or card instead of popping in. */
    fun launch(ctx: Context, app: AppEntry, from: android.view.View? = null, fromDrawer: Boolean = false) {
        val opts = from?.let { android.app.ActivityOptions.makeClipRevealAnimation(it, 0, 0, it.width, it.height).toBundle() }
        app.shortcut?.let {
            ctx.getSystemService(LauncherApps::class.java).startShortcut(it, null, opts)
            return
        }
        if (fromDrawer && app.component.packageName == "com.spotify.music") {
            val home = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("spotify:home"))
                .setPackage(app.component.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                ctx.startActivity(home, opts)
                return
            } catch (_: android.content.ActivityNotFoundException) {
                // Spotify versions without the Home deep link open their normal launcher activity.
            }
        }
        ctx.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app.component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED), opts)
    }

    // D-15 muting and the graphite filter are applied in AppIcons
}

// ---------------------------------------------------------------- weather (Open-Meteo, no key, CC BY 4.0)

data class Day(val name: String, val code: Int, val hi: Int, val lo: Int)
data class Weather(
    val temp: Int, val feels: Int, val humidity: Int, val wind: Int, val code: Int, val isDay: Boolean,
    val hi: Int, val lo: Int, val days: List<Day>, val updated: Long, val unit: String, val windUnit: String,
)

object WeatherRepo {
    private var requestGeneration = 0L
    var current: Weather? = null; private set
    var lastError: String? = null; private set
    private var lastFetch = 0L
    private val listeners = ArrayList<() -> Unit>()
    fun listen(l: () -> Unit): () -> Unit {
        listeners += l
        return { listeners.remove(l) }
    }

    fun configured(ctx: Context) = Prefs.of(ctx).weatherLat.isNotEmpty()

    /** Refresh at most every 30 minutes; callers only ask while the screen is on. */
    fun refresh(ctx: Context, force: Boolean = false) {
        val p = Prefs.of(ctx)
        if (!configured(ctx)) return
        if (current == null) restore(ctx)
        if (!force && System.currentTimeMillis() - lastFetch < 30 * 60_000) return
        lastFetch = System.currentTimeMillis()
        val f = p.fahrenheit
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${p.weatherLat}&longitude=${p.weatherLon}" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min&forecast_days=6&timezone=auto" +
            (if (f) "&temperature_unit=fahrenheit&wind_speed_unit=mph" else "&wind_speed_unit=kmh")
        val cacheKey = cacheKey(p)
        val generation = ++requestGeneration
        Bg.run({
            val body = Http.get(url)
            body to parse(body, f, System.currentTimeMillis())
        }) { result ->
            if (generation != requestGeneration) return@run
            result.onSuccess { (body, weather) ->
                current = weather
                lastError = null
                p.sp.edit().putString("weather_cache", body)
                    .putString("weather_cache_key", cacheKey)
                    .putLong("weather_cache_time", weather.updated).apply()
            }.onFailure {
                lastError = it.message
                lastFetch = 0L
            }
            notifyListeners()
        }
    }

    private fun cacheKey(p: Prefs) = "${p.weatherLat}|${p.weatherLon}|${p.fahrenheit}"

    private fun restore(ctx: Context) {
        val p = Prefs.of(ctx)
        if (p.sp.getString("weather_cache_key", null) != cacheKey(p)) return
        val fetchedAt = p.sp.getLong("weather_cache_time", 0L)
        if (fetchedAt <= 0) return
        p.sp.getString("weather_cache", null)?.let { runCatching { current = parse(it, p.fahrenheit, fetchedAt) } }
    }

    private fun notifyListeners() = listeners.forEach { it() }

    private fun parse(body: String, f: Boolean, fetchedAt: Long): Weather {
        val j = JSONObject(body); val c = j.getJSONObject("current"); val d = j.getJSONObject("daily")
        val times = d.getJSONArray("time"); val codes = d.getJSONArray("weather_code")
        val max = d.getJSONArray("temperature_2m_max"); val min = d.getJSONArray("temperature_2m_min")
        val days = (1 until times.length()).map { i ->
            val date = java.time.LocalDate.parse(times.getString(i))
            Day(date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()), codes.getInt(i), max.getDouble(i).roundToInt(), min.getDouble(i).roundToInt())
        }.take(5)
        return Weather(
            c.getDouble("temperature_2m").roundToInt(), c.getDouble("apparent_temperature").roundToInt(), c.getInt("relative_humidity_2m"),
            c.getDouble("wind_speed_10m").roundToInt(), c.getInt("weather_code"), c.optInt("is_day", 1) == 1,
            max.getDouble(0).roundToInt(), min.getDouble(0).roundToInt(), days, fetchedAt, if (f) "F" else "C", if (f) "mph" else "km/h",
        )
    }

    /** Place search for Launcher Settings (Open-Meteo geocoding). Returns name, lat, lon. */
    fun search(q: String, done: (List<Triple<String, String, String>>) -> Unit) {
        Bg.run({
            val j = JSONObject(Http.get("https://geocoding-api.open-meteo.com/v1/search?count=5&name=" + URLEncoder.encode(q, "UTF-8")))
            val a = j.optJSONArray("results") ?: return@run emptyList()
            (0 until a.length()).map { i -> val o = a.getJSONObject(i)
                Triple(listOfNotNull(o.getString("name"), o.optString("admin1").ifEmpty { null }, o.optString("country_code").ifEmpty { null }).joinToString(", "),
                    o.getDouble("latitude").toString(), o.getDouble("longitude").toString()) }
        }) { done(it.getOrDefault(emptyList())) }
    }

    fun describe(code: Int): String = when (code) {
        0 -> "Clear"; 1 -> "Mostly Clear"; 2 -> "Partly Cloudy"; 3 -> "Cloudy"; 45, 48 -> "Fog"
        51, 53, 55, 56, 57 -> "Drizzle"; 61, 63, 65, 66, 67, 80, 81, 82 -> "Rain"; 71, 73, 75, 77, 85, 86 -> "Snow"
        95, 96, 99 -> "Thunderstorm"; else -> "—"
    }

    fun icon(code: Int, day: Boolean = true): Int = when (code) {
        0, 1 -> if (day) R.drawable.sb_ic_sun else R.drawable.sb_ic_moon
        2 -> if (day) R.drawable.sb_ic_partly else R.drawable.sb_ic_night_cloud
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82, 95, 96, 99 -> R.drawable.sb_ic_rain
        else -> R.drawable.sb_ic_cloud
    }
}

// ---------------------------------------------------------------- markets

data class Quote(val symbol: String, val price: Double, val changePct: Double, val time: Long)

object MarketRepo {
    val quotes = LinkedHashMap<String, Quote>()
    private var generation = 0L
    var updated = 0L; private set
    var error: String? = null; private set
    private var lastFetch = 0L
    private val listeners = ArrayList<() -> Unit>()
    fun listen(l: () -> Unit): () -> Unit {
        listeners += l
        return { listeners.remove(l) }
    }

    private val INDEX = mapOf("SPX" to "^GSPC", "DJI" to "^DJI", "NDX" to "^NDX", "RUT" to "^RUT", "VIX" to "^VIX", "COMP" to "^IXIC")
    fun list(s: String) = s.split(',').map { it.trim().uppercase() }.filter { it.isNotEmpty() }

    /** Yahoo Finance chart endpoint (no key). Refreshes every 15 minutes while the screen is on. */
    fun refresh(ctx: Context, force: Boolean = false) {
        if (!force && System.currentTimeMillis() - lastFetch < 15 * 60_000) return
        lastFetch = System.currentTimeMillis()
        val p = Prefs.of(ctx)
        val wanted = list(p.tickerIndexes).map { it to (INDEX[it] ?: "^$it") } + list(p.tickerCrypto).map { it to "$it-USD" } + list(p.tickerStocks).map { it to it }
        val current = ++generation
        quotes.keys.retainAll(wanted.mapTo(HashSet()) { it.first })
        Bg.run({
            wanted.mapNotNull { (sym, remote) ->
                runCatching {
                    val j = JSONObject(Http.get("https://query1.finance.yahoo.com/v8/finance/chart/" + URLEncoder.encode(remote, "UTF-8") + "?range=1d&interval=1d"))
                    val meta = j.getJSONObject("chart").getJSONArray("result").getJSONObject(0).getJSONObject("meta")
                    val price = meta.getDouble("regularMarketPrice")
                    val prev = meta.optDouble("chartPreviousClose", meta.optDouble("previousClose", price))
                    Quote(sym, price, if (prev != 0.0) (price - prev) / prev * 100 else 0.0, meta.optLong("regularMarketTime") * 1000)
                }.getOrNull()
            }
        }) { r ->
            if (current != generation) return@run
            // Nothing back (no network yet after a reboot, say): clear lastFetch so the next refresh retries at once.
            r.onSuccess { l -> if (l.isNotEmpty()) { l.forEach { quotes[it.symbol] = it }; updated = System.currentTimeMillis(); error = null } else { error = "No market data"; lastFetch = 0L } }
            r.onFailure { error = it.message; lastFetch = 0L }
            listeners.forEach { it() }
        }
    }

    fun pct(q: Quote?) = if (q == null) "—" else String.format(Locale.US, "%s%.2f%%", if (q.changePct >= 0) "+" else "−", kotlin.math.abs(q.changePct))
    fun price(q: Quote?) = when {
        q == null -> "—"
        q.price >= 1000 -> String.format(Locale.US, "%,.0f", q.price)
        q.price >= 1 -> String.format(Locale.US, "%.2f", q.price)
        else -> String.format(Locale.US, "%.4f", q.price)
    }
    /** US equities: closed when the latest stock quote is older than 20 minutes. */
    fun marketOpen(ctx: Context): Boolean {
        val s = list(Prefs.of(ctx).tickerStocks).mapNotNull { quotes[it] }.maxOfOrNull { it.time } ?: return false
        return System.currentTimeMillis() - s < 20 * 60_000
    }
}

// ---------------------------------------------------------------- Home Assistant (REST API, long-lived token)

data class Device(val id: String, val name: String, val domain: String, val state: String, val detail: String)

object HomeAssistant {
    fun configured(ctx: Context) = Prefs.of(ctx).let { it.haUrl.isNotEmpty() && it.haToken.isNotEmpty() && it.haEntities.isNotEmpty() }

    private fun auth(p: Prefs) = mapOf("Authorization" to "Bearer " + p.haToken)

    fun load(ctx: Context, limit: Int, done: (Result<List<Device>>) -> Unit) {
        val p = Prefs.of(ctx); val base = p.haUrl.trimEnd('/')
        val headers = auth(p)
        val ids = p.haEntities.splitToSequence(',').map { it.trim() }.filter { it.isNotEmpty() }.take(limit).toList()
        Bg.run({
            ids.map { id ->
                val o = JSONObject(Http.get("$base/api/states/$id", headers))
                val a = o.optJSONObject("attributes") ?: JSONObject()
                val domain = id.substringBefore('.')
                val state = o.getString("state")
                val detail = when {
                    domain == "light" && state == "on" && a.has("brightness") -> "${(a.getDouble("brightness") / 2.55).roundToInt()}%"
                    domain == "climate" -> a.optString("temperature", a.optString("current_temperature", "")).let { if (it.isNotEmpty()) "${it.toDouble().roundToInt()}°" else state }
                    domain == "sensor" -> state + (a.optString("unit_of_measurement"))
                    else -> state.replaceFirstChar { it.uppercase() }
                }
                Device(id, a.optString("friendly_name", id), domain, state, detail)
            }
        }, done)
    }

    /** Real service call; the tile only changes after the next state read confirms it. */
    fun toggle(ctx: Context, d: Device, done: (Boolean) -> Unit) {
        val p = Prefs.of(ctx)
        val url = p.haUrl.trimEnd('/') + "/api/services/homeassistant/toggle"
        val headers = auth(p)
        Bg.run({ Http.post(url, "{\"entity_id\":\"${d.id}\"}", headers) }) { done(it.getOrNull() in 200..299) }
    }

    fun icon(domain: String) = when (domain) {
        "light" -> R.drawable.sb_ic_bulb; "switch" -> R.drawable.sb_ic_plug; "climate" -> R.drawable.sb_ic_thermo
        "media_player" -> R.drawable.sb_ic_tv; "sensor" -> R.drawable.sb_ic_chart; else -> R.drawable.sb_ic_home
    }
}
