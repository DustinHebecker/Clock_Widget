// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.system

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock

/**
 * Android's "next alarm clock" is whatever any app registered with AlarmManager.setAlarmClock(),
 * which includes reminder, routine and sleep apps. This tells real clock-app alarms apart.
 */
object AlarmSource {

    /** Well-known clock apps, in case an app does not answer the alarm intents. */
    private val KNOWN_CLOCK_APPS = setOf(
        "com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage",
        "com.oneplus.deskclock", "com.coloros.alarmclock", "com.huawei.deskclock", "com.miui.clock",
        "com.motorola.timeweatherwidget", "com.lge.clock", "com.sonyericsson.organizer",
    )

    /** Packages of the installed clock apps (those handling the system's alarm intents). */
    fun clockPackages(context: Context): Set<String> {
        val pm = context.packageManager
        val handlers = listOf(AlarmClock.ACTION_SHOW_ALARMS, AlarmClock.ACTION_SET_ALARM).flatMap { action ->
            runCatching { pm.queryIntentActivities(Intent(action), 0) }.getOrDefault(emptyList())
                .map { it.activityInfo.packageName }
        }
        return handlers.toSet() + KNOWN_CLOCK_APPS
    }

    /** Package that registered [info], or null if the system does not tell. */
    fun creator(info: AlarmManager.AlarmClockInfo): String? = info.showIntent?.creatorPackage

    /** True if [info] comes from a clock app, or its origin is unknown (then it is shown). */
    fun isFromClockApp(context: Context, info: AlarmManager.AlarmClockInfo): Boolean {
        val pkg = creator(info) ?: return true
        return pkg in clockPackages(context)
    }

    /** The next alarm to show, honouring the "clock apps only" setting. */
    fun nextAlarm(context: Context, clockAppsOnly: Boolean): AlarmManager.AlarmClockInfo? {
        val info = runCatching { context.getSystemService(AlarmManager::class.java)?.nextAlarmClock }.getOrNull()
            ?: return null
        return info.takeIf { !clockAppsOnly || isFromClockApp(context, it) }
    }
}
