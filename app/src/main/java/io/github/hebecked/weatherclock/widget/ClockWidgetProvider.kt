// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import io.github.hebecked.weatherclock.data.SettingsStore
import io.github.hebecked.weatherclock.data.WeatherCache
import io.github.hebecked.weatherclock.work.WeatherScheduler

class ClockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.update(context, appWidgetIds)
        ensureWeather(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        WidgetUpdater.update(context, intArrayOf(appWidgetId))
    }

    override fun onEnabled(context: Context) {
        WeatherScheduler.schedulePeriodic(context)
        WeatherScheduler.refreshNow(context, expedited = true)
    }

    override fun onDisabled(context: Context) {
        WeatherScheduler.cancelAll(context)
        WidgetUpdater.updateAll(context) // no widgets left -> cancels the redraw alarm
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REFRESH -> {
                WeatherScheduler.refreshNow(context, expedited = true)
                WidgetUpdater.updateAll(context)
            }
            ACTION_REDRAW,
            AlarmManagerNextAlarmChanged,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_LOCALE_CHANGED -> WidgetUpdater.updateAll(context)
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                WidgetUpdater.updateAll(context)
                ensureWeather(context)
            }
            else -> super.onReceive(context, intent)
        }
    }

    private fun ensureWeather(context: Context) {
        if (WidgetUpdater.widgetIds(context).isEmpty()) return
        WeatherScheduler.schedulePeriodic(context)
        val settings = SettingsStore(context).load()
        val snap = WeatherCache(context).load()
        val maxAge = settings.updateIntervalMin * 60_000L
        if (snap == null || System.currentTimeMillis() - snap.fetchedAtMillis > maxAge) {
            WeatherScheduler.refreshNow(context, expedited = false)
        }
    }

    companion object {
        const val ACTION_REFRESH = "io.github.hebecked.weatherclock.action.REFRESH"
        const val ACTION_REDRAW = "io.github.hebecked.weatherclock.action.REDRAW"
        const val AlarmManagerNextAlarmChanged = android.app.AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED
    }
}
