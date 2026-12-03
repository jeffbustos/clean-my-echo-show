package dev.spaceblack.launcher.system

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorSpace

/** Android 11 platform calls used by the system-designated Recents component. */
internal object TaskPreviews {
    private val service by lazy { Class.forName("android.app.ActivityTaskManager").getMethod("getService").invoke(null) }
    private val fetch by lazy { Class.forName("android.app.IActivityTaskManager").getMethod("getTaskSnapshot", Int::class.javaPrimitiveType, Boolean::class.javaPrimitiveType) }

    @Suppress("DEPRECATION")
    fun taskIds(ctx: Context): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        for (task in ctx.getSystemService(ActivityManager::class.java).getRecentTasks(32, 0)) {
            val name = task.topActivity?.packageName ?: continue
            if (task.taskId >= 0 && name !in result) result[name] = task.taskId
        }
        return result
    }

    fun load(taskId: Int, packageName: String): Bitmap? {
        val snapshot = fetch.invoke(service, taskId, true) ?: fetch.invoke(service, taskId, false) ?: return null
        val type = snapshot.javaClass
        val buffer = type.getMethod("getSnapshot").invoke(snapshot) ?: return null
        return try {
            if (type.getMethod("isRealSnapshot").invoke(snapshot) != true) return null
            val top = type.getMethod("getTopActivityComponent").invoke(snapshot) as? ComponentName
            if (top?.packageName != packageName) return null
            val color = type.getMethod("getColorSpace").invoke(snapshot)
            Bitmap::class.java.getMethod("wrapHardwareBuffer", buffer.javaClass, ColorSpace::class.java)
                .invoke(null, buffer, color) as? Bitmap
        } finally {
            buffer.javaClass.getMethod("destroy").invoke(buffer)
        }
    }
}
