/*
 * SPDX-FileCopyrightText: The Evolution X Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.preference.PreferenceManager
import org.lineageos.settings.utils.FileUtils

/**
 * Wired fast charge boost, written to the nodes HyperOS uses (SecurityCenter through the
 * MiCharge HAL): sport_mode 1/0 and thermal_message/charger_temp 8/0.
 */
object ChargeBoostUtils {
    private const val TAG = "ChargeBoost"

    const val KEY_BOOST = "charge_boost_enabled"

    private const val NODE_SPORT_MODE = "/sys/class/qcom-battery/sport_mode"
    private const val NODE_CHARGER_TEMP = "/sys/class/thermal/thermal_message/charger_temp"

    // HyperOS tells the thermal driver about boost with charger_temp 8, and 0 without it.
    private const val CHARGER_TEMP_BOOST = "8"

    // Battery temperature guard, in tenths of a degree Celsius.
    const val TEMP_HOT = 420
    const val TEMP_RESUME = 400

    fun isSupported(): Boolean =
        FileUtils.isFileWritable(NODE_SPORT_MODE) && FileUtils.isFileWritable(NODE_CHARGER_TEMP)

    fun isEnabled(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context).getBoolean(KEY_BOOST, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean(KEY_BOOST, enabled).apply()
        if (enabled) {
            startService(context)
        } else {
            context.stopService(Intent(context, ChargeBoostService::class.java))
            applyBoost(false)
        }
    }

    fun applyBoost(on: Boolean) {
        val sport = FileUtils.writeLine(NODE_SPORT_MODE, if (on) "1" else "0")
        val temp = FileUtils.writeLine(NODE_CHARGER_TEMP, if (on && sport) CHARGER_TEMP_BOOST else "0")
        if (!sport || !temp) {
            Log.w(TAG, "Charge Boost write failed (sport=$sport, temp=$temp)")
            if (on) applyBoost(false)
        }
    }

    fun startService(context: Context) {
        if (isEnabled(context) && isSupported()) {
            context.startService(Intent(context, ChargeBoostService::class.java))
        }
    }
}
