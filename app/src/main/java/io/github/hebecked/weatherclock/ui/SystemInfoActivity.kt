// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.format.DateUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.hebecked.weatherclock.R
import io.github.hebecked.weatherclock.system.SystemInfo

/** Quick system information pop-up (opened from the widget's bottom-left hotspot). */
class SystemInfoActivity : ComponentActivity() {
    private var info by mutableStateOf<SystemInfo?>(null)

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            info = SystemInfo.read(context)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        info = SystemInfo.read(this)
        setContent {
            AppTheme {
                Box(
                    Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { finish() },
                    contentAlignment = Alignment.Center,
                ) {
                    info?.let { SystemInfoCard(it, onClose = { finish() }, onOpen = { action -> open(action) }) }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    override fun onStop() {
        unregisterReceiver(batteryReceiver)
        super.onStop()
    }

    private fun open(action: String) {
        runCatching { startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        finish()
    }
}

@Composable
private fun SystemInfoCard(i: SystemInfo, onClose: () -> Unit, onOpen: (String) -> Unit) {
    Card(
        Modifier.padding(24.dp).widthIn(max = 460.dp).fillMaxWidth()
            .clickable(remember { MutableInteractionSource() }, null) { /* consume */ },
    ) {
        Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.system_info), style = MaterialTheme.typography.titleLarge)

            Text(stringResource(R.string.battery), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            i.batteryLevel?.let { lvl ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$lvl %", fontWeight = FontWeight.Bold, modifier = Modifier.widthIn(min = 56.dp))
                    LinearProgressIndicator(progress = { lvl / 100f }, modifier = Modifier.weight(1f))
                }
            }
            InfoRow(stringResource(R.string.status), stringResource(batteryStatusRes(i.batteryStatus)) +
                (if (i.plugged != 0) " · " + stringResource(pluggedRes(i.plugged)) else ""))
            i.batteryTempC?.let { InfoRow(stringResource(R.string.temperature), "%.1f °C".format(it)) }
            i.batteryVoltageMv?.let { InfoRow(stringResource(R.string.voltage), "%.2f V".format(it / 1000f)) }
            InfoRow(stringResource(R.string.health), stringResource(healthRes(i.batteryHealth)))
            i.chargeCycles?.let { InfoRow(stringResource(R.string.charge_cycles), it.toString()) }

            HorizontalDivider()
            Text(stringResource(R.string.memory_storage), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            UsageRow(stringResource(R.string.ram), i.ramTotal - i.ramAvail, i.ramTotal)
            UsageRow(stringResource(R.string.storage), i.storageTotal - i.storageFree, i.storageTotal)

            HorizontalDivider()
            Text(stringResource(R.string.device), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            InfoRow(stringResource(R.string.model), i.device)
            InfoRow(stringResource(R.string.os), i.androidVersion)
            InfoRow(stringResource(R.string.security_patch), i.securityPatch)
            InfoRow(stringResource(R.string.cpu), "${i.cpuCores} × ${i.abi}")
            InfoRow(stringResource(R.string.thermal), stringResource(thermalRes(i.thermalStatus)))
            InfoRow(stringResource(R.string.network), stringResource(networkRes(i.network)))
            InfoRow(stringResource(R.string.uptime), DateUtils.formatElapsedTime(i.uptimeMs / 1000))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { onOpen(Intent.ACTION_POWER_USAGE_SUMMARY) }) { Text(stringResource(R.string.battery)) }
                TextButton(onClick = { onOpen(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) }) { Text(stringResource(R.string.storage)) }
                TextButton(onClick = onClose) { Text(stringResource(R.string.close)) }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(0.45f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(0.55f))
    }
}

@Composable
private fun UsageRow(label: String, used: Long, total: Long) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.used_of, Format.bytes(used), Format.bytes(total)))
        }
        LinearProgressIndicator(progress = { if (total > 0) used.toFloat() / total else 0f }, modifier = Modifier.fillMaxWidth())
    }
}

private fun batteryStatusRes(s: Int) = when (s) {
    BatteryManager.BATTERY_STATUS_CHARGING -> R.string.bat_charging
    BatteryManager.BATTERY_STATUS_DISCHARGING -> R.string.bat_discharging
    BatteryManager.BATTERY_STATUS_FULL -> R.string.bat_full
    BatteryManager.BATTERY_STATUS_NOT_CHARGING -> R.string.bat_not_charging
    else -> R.string.unknown
}

private fun pluggedRes(p: Int) = when (p) {
    BatteryManager.BATTERY_PLUGGED_AC -> R.string.plug_ac
    BatteryManager.BATTERY_PLUGGED_USB -> R.string.plug_usb
    BatteryManager.BATTERY_PLUGGED_WIRELESS -> R.string.plug_wireless
    else -> R.string.plug_other
}

private fun healthRes(h: Int) = when (h) {
    BatteryManager.BATTERY_HEALTH_GOOD -> R.string.health_good
    BatteryManager.BATTERY_HEALTH_OVERHEAT -> R.string.health_overheat
    BatteryManager.BATTERY_HEALTH_DEAD -> R.string.health_dead
    BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> R.string.health_over_voltage
    BatteryManager.BATTERY_HEALTH_COLD -> R.string.health_cold
    else -> R.string.unknown
}

private fun thermalRes(t: Int) = when (t) {
    PowerManager.THERMAL_STATUS_NONE -> R.string.thermal_none
    PowerManager.THERMAL_STATUS_LIGHT -> R.string.thermal_light
    PowerManager.THERMAL_STATUS_MODERATE -> R.string.thermal_moderate
    PowerManager.THERMAL_STATUS_SEVERE -> R.string.thermal_severe
    else -> R.string.thermal_critical
}

private fun networkRes(n: SystemInfo.NetworkKind) = when (n) {
    SystemInfo.NetworkKind.NONE -> R.string.net_none
    SystemInfo.NetworkKind.WIFI -> R.string.net_wifi
    SystemInfo.NetworkKind.CELLULAR -> R.string.net_cellular
    SystemInfo.NetworkKind.ETHERNET -> R.string.net_ethernet
    SystemInfo.NetworkKind.VPN -> R.string.net_vpn
    SystemInfo.NetworkKind.OTHER -> R.string.net_other
}
