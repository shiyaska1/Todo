package com.quicknet.mytodo.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings

/**
 * The "allow battery full / unrestricted" request the user asked for.
 * This opens the OS's own system dialog (Android, not this app, owns
 * that UI) asking to exempt My To-Do from Doze / App Standby battery
 * optimizations — without this, Android can delay or silently drop
 * background alarms on many devices, especially aggressive OEM skins
 * (Xiaomi/Oppo/Vivo/Samsung "sleeping apps" lists, etc.).
 */
object BatteryOptimizationHelper {

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    /** Launches the OS dialog that lets the user grant the exemption directly. */
    fun requestIgnoreBatteryOptimizationsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:" + context.packageName)
        }
    }

    /** Fallback: plain battery-optimization settings list, for devices/ROMs that reject the direct-request intent. */
    fun batteryOptimizationSettingsIntent(): Intent {
        return Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    }
}
