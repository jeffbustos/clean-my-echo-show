package dev.spaceblack.launcher.system

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.util.Log
import dev.spaceblack.launcher.MainActivity
import dev.spaceblack.launcher.core.Bg

/**
 * Space Black as Android's recents provider (DESIGN.md O-06). The framework overlay names Space Black in
 * config_recentsComponentName, so SystemUI binds here (action QUICKSTEP_SERVICE) the way it binds to Trebuchet's
 * Quickstep. SystemUI then sends the navigation bar's Multitask button as IOverviewProxy.onOverviewToggle(), which
 * opens Space Black's Recent Apps. Every other call is accepted and ignored. Only SystemUI can bind: the manifest
 * requires STATUS_BAR_SERVICE, a signature permission.
 *
 * Transaction ids come from Android 11's IOverviewProxy.aidl (onOverviewToggle = 6, onOverviewShown = 7), so this
 * binder doesn't need SystemUI's hidden AIDL at build time.
 */
class RecentsProxyService : Service() {
    private val proxy = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            when (code) {
                FIRST_CALL_TRANSACTION + TOGGLE, FIRST_CALL_TRANSACTION + SHOWN -> Bg.main.post { openRecents() }
                INTERFACE_TRANSACTION -> { reply?.writeString(DESCRIPTOR); return true }
            }
            if (Log.isLoggable(TAG, Log.DEBUG)) Log.d(TAG, "IOverviewProxy call ${code - FIRST_CALL_TRANSACTION}")
            return true
        }
    }

    override fun onBind(intent: Intent): IBinder = proxy

    private fun openRecents() {
        if (MainActivity.showRecentsInForeground()) return
        startActivity(Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("open", "multitask"))
    }

    private companion object {
        const val TAG = "SbRecents"
        const val DESCRIPTOR = "com.android.systemui.shared.recents.IOverviewProxy"
        const val TOGGLE = 6
        const val SHOWN = 7
    }
}
