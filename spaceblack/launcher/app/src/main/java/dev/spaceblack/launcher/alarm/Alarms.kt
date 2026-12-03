package dev.spaceblack.launcher.alarm

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.spaceblack.launcher.MainActivity
import dev.spaceblack.launcher.R
import dev.spaceblack.launcher.core.Prefs
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/**
 * Alarm (D-18). Non-negotiable: works offline, survives restarts, rings regardless of Silent Mode, Night Mode
 * or Home Assistant. Scheduling uses AlarmManager.setAlarmClock (exact, allowed in Doze) and the alarm audio stream.
 */
data class Alarm(
    val id: Int, val hour: Int, val minute: Int, val label: String = "Alarm",
    val days: Int = 0,               // bit 0 = Monday ... bit 6 = Sunday; 0 = once
    val enabled: Boolean = true, val sound: String = "", val soundName: String = "Default",
    val snoozeMin: Int = 9, val volume: Int = 80, val gradual: Boolean = true, val vibrate: Boolean = false,
) {
    fun daysText(): String {
        if (days == 0) return "Once"
        if (days == 0b0011111) return "Mon – Fri"
        if (days == 0b1100000) return "Sat – Sun"
        if (days == 0b1111111) return "Every day"
        val n = arrayOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        return (0..6).filter { days and (1 shl it) != 0 }.joinToString(", ") { n[it] }
    }

    fun toJson() = JSONObject().put("id", id).put("h", hour).put("m", minute).put("label", label).put("days", days).put("on", enabled)
        .put("sound", sound).put("soundName", soundName).put("snooze", snoozeMin).put("vol", volume).put("gradual", gradual).put("vib", vibrate)

    companion object {
        fun from(o: JSONObject) = Alarm(o.getInt("id"), o.getInt("h"), o.getInt("m"), o.optString("label", "Alarm"), o.optInt("days"), o.optBoolean("on", true),
            o.optString("sound"), o.optString("soundName", "Default"), o.optInt("snooze", 9), o.optInt("vol", 80), o.optBoolean("gradual", true), o.optBoolean("vib"))
    }
}

object AlarmStore {
    fun all(ctx: Context): List<Alarm> {
        val a = JSONArray(Prefs.of(ctx).sp.getString("alarms", "[]"))
        return (0 until a.length()).map { Alarm.from(a.getJSONObject(it)) }.sortedBy { it.hour * 60 + it.minute }
    }

    fun get(ctx: Context, id: Int) = all(ctx).firstOrNull { it.id == id }

    fun save(ctx: Context, list: List<Alarm>) {
        val previous = all(ctx).associateBy { it.id }
        Prefs.of(ctx).sp.edit().putString("alarms", JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()).commit()
        for (id in previous.keys - list.map { it.id }.toSet()) AlarmScheduler.cancel(ctx, id)
        for (alarm in list) {
            if (previous[alarm.id] == alarm) continue
            if (alarm.enabled) AlarmScheduler.schedule(ctx, alarm) else AlarmScheduler.cancel(ctx, alarm.id)
        }
    }

    fun upsert(ctx: Context, a: Alarm) = save(ctx, all(ctx).filter { it.id != a.id } + a)
    fun delete(ctx: Context, id: Int) = save(ctx, all(ctx).filter { it.id != id })
    fun newId(ctx: Context) = (all(ctx).maxOfOrNull { it.id } ?: 0) + 1

    /** Next enabled alarm and its trigger time, for the Home alarm line. */
    fun next(ctx: Context): Pair<Alarm, Long>? =
        all(ctx).filter { it.enabled }.map { it to AlarmScheduler.nextTrigger(it) }.minByOrNull { it.second }
}

object AlarmScheduler {
    const val ACTION_ALARM = "dev.spaceblack.launcher.ALARM"
    const val ACTION_TIMER = "dev.spaceblack.launcher.TIMER"
    const val EXTRA_ID = "id"
    const val SNOOZE_BASE = 100_000

    fun nextTrigger(a: Alarm, from: Long = System.currentTimeMillis()): Long {
        val c = Calendar.getInstance().apply { timeInMillis = from; set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0); set(Calendar.HOUR_OF_DAY, a.hour); set(Calendar.MINUTE, a.minute) }
        if (c.timeInMillis <= from) c.add(Calendar.DAY_OF_YEAR, 1)
        if (a.days != 0) {
            repeat(7) {
                val dow = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7   // Monday = 0
                if (a.days and (1 shl dow) != 0) return c.timeInMillis
                c.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return c.timeInMillis
    }

    private fun pi(ctx: Context, requestCode: Int, action: String, id: Int): PendingIntent =
        PendingIntent.getBroadcast(ctx, requestCode, Intent(ctx, AlarmReceiver::class.java).setAction(action).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun showIntent(ctx: Context) = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java).putExtra("open", "alarms"), PendingIntent.FLAG_IMMUTABLE)

    fun schedule(ctx: Context, a: Alarm) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        if (!a.enabled) { am.cancel(pi(ctx, a.id, ACTION_ALARM, a.id)); return }
        am.setAlarmClock(AlarmManager.AlarmClockInfo(nextTrigger(a), showIntent(ctx)), pi(ctx, a.id, ACTION_ALARM, a.id))
    }

    fun snooze(ctx: Context, a: Alarm) {
        val at = System.currentTimeMillis() + a.snoozeMin * 60_000L
        ctx.getSystemService(AlarmManager::class.java).setAlarmClock(AlarmManager.AlarmClockInfo(at, showIntent(ctx)), pi(ctx, SNOOZE_BASE + a.id, ACTION_ALARM, a.id))
    }

    fun cancel(ctx: Context, id: Int) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(pi(ctx, id, ACTION_ALARM, id)); am.cancel(pi(ctx, SNOOZE_BASE + id, ACTION_ALARM, id))
    }

    fun rescheduleAll(ctx: Context) { AlarmStore.all(ctx).forEach { schedule(ctx, it) }; TimerStore.reschedule(ctx) }

    fun scheduleTimer(ctx: Context, at: Long) =
        ctx.getSystemService(AlarmManager::class.java).setAlarmClock(AlarmManager.AlarmClockInfo(at, showIntent(ctx)), pi(ctx, 900_001, ACTION_TIMER, 0))

    fun cancelTimer(ctx: Context) = ctx.getSystemService(AlarmManager::class.java).cancel(pi(ctx, 900_001, ACTION_TIMER, 0))
}

/** Timer (D-10 / Part 6): keeps counting off-screen; completion is an exact alarm. */
object TimerStore {
    data class State(val label: String, val totalMs: Long, val endAt: Long, val pausedRemaining: Long) {
        val running get() = endAt > 0
        fun remaining(now: Long = System.currentTimeMillis()) = if (running) (endAt - now).coerceAtLeast(0) else pausedRemaining
    }

    fun get(ctx: Context): State? {
        val sp = Prefs.of(ctx).sp
        val total = sp.getLong("timer_total", 0); if (total <= 0) return null
        return State(sp.getString("timer_label", "Timer")!!, total, sp.getLong("timer_end", 0), sp.getLong("timer_paused", 0))
    }

    private fun put(ctx: Context, s: State?) {
        val e = Prefs.of(ctx).sp.edit()
        if (s == null) e.remove("timer_total").remove("timer_end").remove("timer_paused").remove("timer_label")
        else e.putLong("timer_total", s.totalMs).putLong("timer_end", s.endAt).putLong("timer_paused", s.pausedRemaining).putString("timer_label", s.label)
        e.commit()
    }

    fun start(ctx: Context, label: String, ms: Long) { val end = System.currentTimeMillis() + ms; put(ctx, State(label, ms, end, 0)); AlarmScheduler.scheduleTimer(ctx, end) }
    fun pause(ctx: Context) { val s = get(ctx) ?: return; put(ctx, s.copy(endAt = 0, pausedRemaining = s.remaining())); AlarmScheduler.cancelTimer(ctx) }
    fun resume(ctx: Context) { val s = get(ctx) ?: return; val end = System.currentTimeMillis() + s.pausedRemaining; put(ctx, s.copy(endAt = end, pausedRemaining = 0)); AlarmScheduler.scheduleTimer(ctx, end) }
    fun cancel(ctx: Context) { put(ctx, null); AlarmScheduler.cancelTimer(ctx) }
    fun reschedule(ctx: Context) { val s = get(ctx) ?: return; if (s.running) AlarmScheduler.scheduleTimer(ctx, s.endAt.coerceAtLeast(System.currentTimeMillis() + 1000)) }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        val id = i.getIntExtra(AlarmScheduler.EXTRA_ID, 0)
        val timer = i.action == AlarmScheduler.ACTION_TIMER
        if (timer) {
            val state = TimerStore.get(ctx) ?: return
            if (!state.running || state.remaining() > 0) return
            TimerStore.cancel(ctx)
            ring(ctx, -1, state.label)
        } else {
            val a = AlarmStore.get(ctx, id) ?: return
            if (a.days == 0) AlarmStore.upsert(ctx, a.copy(enabled = false)) else AlarmScheduler.schedule(ctx, a)
            ring(ctx, id)
        }
    }

    companion object {
        private const val CHANNEL = "alarms"
        const val EXTRA_DELIVERY = "ring_delivery"
        const val EXTRA_TIMER_LABEL = "timer_label"
        fun ring(ctx: Context, id: Int, timerLabel: String? = null) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Alarms and timers", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null); setBypassDnd(true) })
            val open = Intent(ctx, AlarmActivity::class.java)
                .putExtra(EXTRA_DELIVERY, java.util.UUID.randomUUID().toString())
                .putExtra(AlarmScheduler.EXTRA_ID, id).putExtra(EXTRA_TIMER_LABEL, timerLabel).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
            val full = PendingIntent.getActivity(ctx, 2, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = Notification.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.sb_ic_alarm).setContentTitle(if (id < 0) "Timer complete" else "Alarm")
                .setCategory(Notification.CATEGORY_ALARM).setFullScreenIntent(full, true).setContentIntent(full).setOngoing(true).build()
            nm.notify(NOTIFY_ID, n)
            runCatching { ctx.startActivity(open) }   // Space Black is the Home app, so this normally succeeds directly
        }
        const val NOTIFY_ID = 7301
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        if (i.action in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED)) AlarmScheduler.rescheduleAll(ctx)
    }
}
