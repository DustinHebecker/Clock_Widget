// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock

/** Snapshot of device information; needs no permission besides ACCESS_NETWORK_STATE. */
data class SystemInfo(
    val batteryLevel: Int?,
    val batteryStatus: Int,
    val plugged: Int,
    val batteryTempC: Float?,
    val batteryVoltageMv: Int?,
    val batteryHealth: Int,
    val chargeCycles: Int?,
    val ramAvail: Long,
    val ramTotal: Long,
    val storageFree: Long,
    val storageTotal: Long,
    val uptimeMs: Long,
    val thermalStatus: Int,
    val network: NetworkKind,
    val device: String,
    val androidVersion: String,
    val securityPatch: String,
    val cpuCores: Int,
    val abi: String,
) {
    enum class NetworkKind { NONE, WIFI, CELLULAR, ETHERNET, VPN, OTHER }

    companion object {
        fun read(context: Context): SystemInfo {
            val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = battery?.let {
                val l = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val s = it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (l >= 0 && s > 0) l * 100 / s else null
            }
            val cycles = if (Build.VERSION.SDK_INT >= 34) battery?.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1)?.takeIf { it >= 0 } else null
            val mem = ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
            val stat = StatFs(Environment.getDataDirectory().path)
            val pm = context.getSystemService(PowerManager::class.java)
            return SystemInfo(
                batteryLevel = level,
                batteryStatus = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1,
                plugged = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0,
                batteryTempC = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
                    ?.takeIf { it != Int.MIN_VALUE }?.let { it / 10f },
                batteryVoltageMv = battery?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)?.takeIf { it > 0 },
                batteryHealth = battery?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1,
                chargeCycles = cycles,
                ramAvail = mem.availMem,
                ramTotal = mem.totalMem,
                storageFree = stat.availableBytes,
                storageTotal = stat.totalBytes,
                uptimeMs = SystemClock.elapsedRealtime(),
                thermalStatus = pm?.currentThermalStatus ?: 0,
                network = networkKind(context),
                device = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                securityPatch = Build.VERSION.SECURITY_PATCH,
                cpuCores = Runtime.getRuntime().availableProcessors(),
                abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "",
            )
        }

        private fun networkKind(context: Context): NetworkKind {
            val cm = context.getSystemService(ConnectivityManager::class.java) ?: return NetworkKind.NONE
            val caps = runCatching { cm.getNetworkCapabilities(cm.activeNetwork) }.getOrNull() ?: return NetworkKind.NONE
            return when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> NetworkKind.VPN
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkKind.WIFI
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkKind.CELLULAR
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkKind.ETHERNET
                else -> NetworkKind.OTHER
            }
        }
    }
}
