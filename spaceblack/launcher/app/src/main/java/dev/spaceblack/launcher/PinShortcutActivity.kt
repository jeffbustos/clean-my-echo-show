package dev.spaceblack.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.pm.LauncherApps
import android.os.Bundle
import android.widget.Toast
import dev.spaceblack.launcher.data.Apps

class PinShortcutActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val request = getSystemService(LauncherApps::class.java).getPinItemRequest(intent)
        val shortcut = request?.shortcutInfo
        if (shortcut == null || !request.isValid) {
            finish()
            return
        }
        AlertDialog.Builder(this)
            .setMessage("Add ${shortcut.shortLabel} to the app drawer?")
            .setNegativeButton(android.R.string.cancel) { _, _ -> finish() }
            .setPositiveButton("Add") { _, _ ->
                if (request.isValid && request.accept()) Apps.invalidate()
                else Toast.makeText(this, "Shortcut request expired", Toast.LENGTH_SHORT).show()
                finish()
            }
            .setOnCancelListener { finish() }
            .show()
    }
}
