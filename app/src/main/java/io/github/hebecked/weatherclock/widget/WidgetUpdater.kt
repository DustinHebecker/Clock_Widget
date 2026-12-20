// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Bundle
import android.util.SizeF
import androidx.core.os.BundleCompat
import io.github.hebecked.weatherclock.data.LocationMode
import io.github.hebecked.weatherclock.data.LocationProvider
import io.github.hebecked.weatherclock.data.SettingsStore
import io.github.hebecked.weatherclock.data.WeatherCache
import io.github.hebecked.weatherclock.data.WeatherSnapshot
import io.github.hebecked.weatherclock.data.WidgetSettings
import io.github.hebecked.weatherclock.system.AlarmSource
import java.time.Instant
import java.time.ZoneId

/** Pushes fresh RemoteViews to all placed widgets and plans the next date/sun-dependent redraw. */
object WidgetUpdater {

    fun widgetIds(context: Context): IntArray =
        AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))

    fun updateAll(context: Context) {
        val ids = widgetIds(context)
        if (ids.isEmpty()) {
            cancelRedrawAlarm(context)
            return
        }
        update(context, ids)
    }

    fun update(context: Context, ids: IntArray) {
        val app = context.applicationContext
        val manager = AppWidgetManager.getInstance(app)
        val settings = SettingsStore(app).load()
        val state = currentState(app, settings)
        for (id in ids) {
            val sizes = sizesFor(manager.getAppWidgetOptions(id))
            val views = WidgetRenderer.build(app, settings, state, sizes)
            manager.updateAppWidget(id, views)
        }
        scheduleRedrawAlarm(app, state.snapshot, state.now)
    }

    fun currentState(context: Context, settings: WidgetSettings, snapshot: WeatherSnapshot? = WeatherCache(context).load()): RenderState {
        val battery = if (settings.showBattery) {
            context.getSystemService(BatteryManager::class.java)
                ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }
        } else null
        val alarm = if (settings.showAlarm) AlarmSource.nextAlarm(context, settings.alarmClockAppsOnly) else null
        val needsLocation = snapshot == null && when (settings.locationMode) {
            LocationMode.MANUAL -> !settings.hasManualLocation
            LocationMode.AUTO -> !LocationProvider(context).hasForegroundPermission() && !settings.hasManualLocation
        }
        return RenderState(snapshot = snapshot, batteryPercent = battery, nextAlarm = alarm, needsLocation = needsLocation)
    }

    /** Sizes (dp) at which the launcher may show the widget (portrait + landscape). */
    fun sizesFor(options: Bundle?): List<SizeF> {
        if (options == null) return emptyList()
        val exact = BundleCompat.getParcelableArrayList(options, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
        if (!exact.isNullOrEmpty()) return exact
        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        if (minW <= 0 || maxH <= 0) return emptyList()
        // portrait: narrow & tall, landscape: wide & flat
        return listOf(SizeF(minW.toFloat(), maxH.toFloat()), SizeF(maxW.toFloat(), minH.toFloat())).distinct()
    }

    // ---- one inexact, non-waking alarm at the next midnight / sunrise / sunset -------------

    private const val REDRAW_REQUEST = 42

    private fun redrawIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, REDRAW_REQUEST,
            Intent(context, ClockWidgetProvider::class.java).setAction(ClockWidgetProvider.ACTION_REDRAW),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private const val REDRAW_WINDOW_MS = 10 * 60_000L

    fun nextRedraw(snapshot: WeatherSnapshot?, now: Instant, zone: ZoneId = ZoneId.systemDefault()): Instant {
        val midnight = now.atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().plusSeconds(5)
        val sun = snapshot?.nextSunEvent(now)?.plusSeconds(30)
        return if (sun != null && sun.isBefore(midnight)) sun else midnight
    }

    private fun scheduleRedrawAlarm(context: Context, snapshot: WeatherSnapshot?, now: Instant) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        // RTC (not RTC_WAKEUP): never wakes the device. A 10-minute window keeps the sun/moon switch
        // and the date change close to the real time (plain set() may be deferred by up to an hour)
        // without needing the exact-alarm permission.
        am.setWindow(AlarmManager.RTC, nextRedraw(snapshot, now).toEpochMilli(), REDRAW_WINDOW_MS, redrawIntent(context))
    }

    private fun cancelRedrawAlarm(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(redrawIntent(context))
    }
}
