// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock

import android.app.job.JobScheduler
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import io.github.hebecked.weatherclock.widget.ClockWidgetProvider
import io.github.hebecked.weatherclock.work.WeatherScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ProviderTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun placingAWidgetRendersItAndSchedulesWeatherJobs() {
        val manager = AppWidgetManager.getInstance(ctx)
        val shadow = shadowOf(manager)
        val id = shadow.createWidget(ClockWidgetProvider::class.java, R.layout.widget_loading)
        ClockWidgetProvider().onUpdate(ctx, manager, intArrayOf(id))
        assertNotNull(shadow.getViewFor(id))
        val js = ctx.getSystemService(JobScheduler::class.java)
        val periodic = js.getPendingJob(WeatherScheduler.JOB_PERIODIC)
        assertNotNull("periodic job", periodic)
        assertTrue(periodic!!.isPeriodic)
        assertEquals(60 * 60_000L, periodic.intervalMillis)
        assertTrue(periodic.isPersisted)
        assertNotNull("initial one-off refresh", js.getPendingJob(WeatherScheduler.JOB_ONE_OFF))
    }

    @Test
    fun disablingCancelsJobs() {
        WeatherScheduler.schedulePeriodic(ctx)
        ClockWidgetProvider().onDisabled(ctx)
        val js = ctx.getSystemService(JobScheduler::class.java)
        assertEquals(null, js.getPendingJob(WeatherScheduler.JOB_PERIODIC))
    }

    @Test
    fun manifestDeclaresMinimalPermissions() {
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)
        val perms = info.requestedPermissions!!.toSet()
        val allowed = setOf(
            "android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE",
            "android.permission.RECEIVE_BOOT_COMPLETED", "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.ACCESS_BACKGROUND_LOCATION",
            "${ctx.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
        )
        assertTrue("unexpected: ${perms - allowed}", (perms - allowed).isEmpty())
        val receivers = ctx.packageManager.queryBroadcastReceivers(
            Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).setPackage(ctx.packageName), 0,
        )
        assertTrue(receivers.any { it.activityInfo.name == ComponentName(ctx, ClockWidgetProvider::class.java).className })
    }
}
