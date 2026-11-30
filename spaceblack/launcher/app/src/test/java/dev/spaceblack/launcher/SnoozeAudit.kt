package dev.spaceblack.launcher

import android.app.AlarmManager
import android.content.Context
import dev.spaceblack.launcher.alarm.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class SnoozeAudit {
    @Test fun editingAnotherAlarmKeepsTheOneTimeSnooze() {
        val ctx: Context = RuntimeEnvironment.getApplication()
        val am = shadowOf(ctx.getSystemService(AlarmManager::class.java))
        val first = Alarm(1, 6, 0, enabled = false)
        AlarmStore.upsert(ctx, first)
        AlarmScheduler.snooze(ctx, first)
        fun hasSnooze() = am.scheduledAlarms.any {
            shadowOf(it.operation).requestCode == AlarmScheduler.SNOOZE_BASE + first.id
        }
        assertTrue("Snooze was scheduled initially", hasSnooze())
        AlarmStore.upsert(ctx, Alarm(2, 9, 0))
        assertTrue("Saving another alarm should preserve the snooze", hasSnooze())
        AlarmScheduler.rescheduleAll(ctx)
        assertTrue("Refreshing regular schedules should preserve the snooze", hasSnooze())
        AlarmStore.delete(ctx, first.id)
        assertFalse("Deleting the snoozed alarm should cancel its snooze", hasSnooze())
    }
}
