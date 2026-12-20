// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.widget

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import io.github.hebecked.weatherclock.data.ActionType
import io.github.hebecked.weatherclock.data.ClickAction
import io.github.hebecked.weatherclock.data.ClickArea
import io.github.hebecked.weatherclock.ui.SettingsActivity
import io.github.hebecked.weatherclock.ui.SystemInfoActivity
import io.github.hebecked.weatherclock.ui.WeatherDetailActivity
import java.time.LocalDate

/** Builds the intents/PendingIntents behind the widget's tap areas. */
object ClickActions {

    /** Intent for an action, or null for [ActionType.NONE] / an app that is no longer installed. */
    fun intentFor(context: Context, action: ClickAction, day: LocalDate? = null): Intent? {
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK
        return when (action.type) {
            ActionType.NONE -> null
            ActionType.APP -> {
                val cn = action.component ?: return null
                val intent = Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(cn)
                    .addFlags(flags or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                if (intent.resolveActivity(context.packageManager) != null) intent
                else context.packageManager.getLaunchIntentForPackage(cn.packageName)?.addFlags(flags)
            }
            ActionType.ALARMS -> Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(flags)
            ActionType.CALENDAR -> {
                val uri = ContentUris.appendId(
                    CalendarContract.CONTENT_URI.buildUpon().appendPath("time"), System.currentTimeMillis()
                ).build()
                val view = Intent(Intent.ACTION_VIEW, uri).addFlags(flags)
                if (view.resolveActivity(context.packageManager) != null) view
                else Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR).addFlags(flags)
            }
            ActionType.WEATHER_DETAILS -> Intent(context, WeatherDetailActivity::class.java)
                .addFlags(flags or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .apply { if (day != null) putExtra(WeatherDetailActivity.EXTRA_DAY, day.toEpochDay()) }
            ActionType.SYSTEM_INFO -> Intent(context, SystemInfoActivity::class.java)
                .addFlags(flags or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            ActionType.SETTINGS -> Intent(context, SettingsActivity::class.java).addFlags(flags)
            ActionType.REFRESH_WEATHER -> null // broadcast, see pendingIntent()
        }
    }

    /** [day]: the forecast day behind a forecast tile; the weather details open with it expanded. */
    fun pendingIntent(context: Context, area: ClickArea, action: ClickAction, day: LocalDate? = null): PendingIntent? {
        val requestCode = 1000 + area.ordinal
        val piFlags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        if (action.type == ActionType.REFRESH_WEATHER) {
            val intent = Intent(context, ClockWidgetProvider::class.java).setAction(ClockWidgetProvider.ACTION_REFRESH)
            return PendingIntent.getBroadcast(context, requestCode, intent, piFlags)
        }
        val intent = intentFor(context, action, day) ?: return if (action.type == ActionType.APP) {
            // The linked app was uninstalled: open the settings so it can be re-linked.
            PendingIntent.getActivity(
                context, requestCode,
                Intent(context, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), piFlags,
            )
        } else null
        return PendingIntent.getActivity(context, requestCode, intent, piFlags)
    }
}
