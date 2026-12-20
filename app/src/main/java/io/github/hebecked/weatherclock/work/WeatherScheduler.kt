// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.work

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.util.Log
import io.github.hebecked.weatherclock.data.SettingsStore

/**
 * Weather updates via the platform JobScheduler: the OS batches them with other work, honours
 * Doze/App Standby and only runs them with network. No permanently running service.
 */
object WeatherScheduler {
    const val JOB_PERIODIC = 1
    const val JOB_ONE_OFF = 2
    private const val TAG = "WeatherScheduler"

    private fun scheduler(context: Context) = context.getSystemService(JobScheduler::class.java)

    fun schedulePeriodic(context: Context, force: Boolean = false) {
        val js = scheduler(context) ?: return
        val intervalMs = SettingsStore(context).load().updateIntervalMin.coerceAtLeast(15) * 60_000L
        val existing = js.getPendingJob(JOB_PERIODIC)
        if (!force && existing != null && existing.intervalMillis == intervalMs) return
        val flexMs = (intervalMs / 4).coerceAtLeast(JobInfo.getMinFlexMillis())
        val job = JobInfo.Builder(JOB_PERIODIC, ComponentName(context, WeatherJobService::class.java))
            .setPeriodic(intervalMs, flexMs)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setEstimatedNetworkBytes(12_000, 600)
            .setPersisted(true)
            .build()
        val result = js.schedule(job)
        if (result != JobScheduler.RESULT_SUCCESS) Log.w(TAG, "periodic job not scheduled")
    }

    /** One-off refresh as soon as a network is available. */
    fun refreshNow(context: Context, expedited: Boolean) {
        val js = scheduler(context) ?: return
        fun builder() = JobInfo.Builder(JOB_ONE_OFF, ComponentName(context, WeatherJobService::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setEstimatedNetworkBytes(12_000, 600)
            .setBackoffCriteria(60_000L, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
        if (expedited) {
            val ok = runCatching { js.schedule(builder().setExpedited(true).build()) }.getOrNull()
            if (ok == JobScheduler.RESULT_SUCCESS) return
        }
        runCatching { js.schedule(builder().build()) }.onFailure { Log.w(TAG, "one-off job failed", it) }
    }

    fun cancelAll(context: Context) {
        scheduler(context)?.apply {
            cancel(JOB_PERIODIC)
            cancel(JOB_ONE_OFF)
        }
    }
}
