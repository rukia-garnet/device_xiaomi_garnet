/*
 * SPDX-FileCopyrightText: The Evolution X Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper

/** Re-applies the boost after each charger handshake and holds it off while the battery is hot. */
class ChargeBoostService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var wired: Boolean? = null
    private var hot = true
    private val applyAll = Runnable {
        if (wired == true && !hot && ChargeBoostUtils.isEnabled(this)) {
            ChargeBoostUtils.applyBoost(true)
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            updateBattery(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let {
            updateBattery(it)
        }
    }

    private fun updateBattery(status: Intent) {
        val plugged = status.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val connected = plugged == BatteryManager.BATTERY_PLUGGED_AC ||
            plugged == BatteryManager.BATTERY_PLUGGED_USB
        val temp = status.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MAX_VALUE)
        val blocked = temp >= ChargeBoostUtils.TEMP_HOT ||
            (hot && temp > ChargeBoostUtils.TEMP_RESUME)
        if (wired == connected && hot == blocked) return
        wired = connected
        hot = blocked
        handler.removeCallbacks(applyAll)
        if (wired == true && !hot) {
            // The charger handshake can reset the nodes after plug-in.
            APPLY_DELAYS_MS.forEach { handler.postDelayed(applyAll, it) }
        } else {
            ChargeBoostUtils.applyBoost(false)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        handler.removeCallbacks(applyAll)
        unregisterReceiver(receiver)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private val APPLY_DELAYS_MS = longArrayOf(2000, 5000, 12000)
    }
}
