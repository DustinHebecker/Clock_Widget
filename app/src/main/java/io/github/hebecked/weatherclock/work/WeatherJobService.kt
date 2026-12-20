// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.work

import android.app.job.JobParameters
import android.app.job.JobService
import io.github.hebecked.weatherclock.data.WeatherRepository
import io.github.hebecked.weatherclock.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Runs a single weather refresh, redraws the widgets and finishes (typically < 2 s). */
class WeatherJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = mutableMapOf<Int, Job>()

    override fun onStartJob(params: JobParameters): Boolean {
        if (WidgetUpdater.widgetIds(applicationContext).isEmpty()) {
            // No widget placed (any more): stop the persisted schedule instead of fetching for nobody.
            WeatherScheduler.cancelAll(applicationContext)
            return false
        }
        running[params.jobId] = scope.launch {
            val result = WeatherRepository(applicationContext).refresh(interactive = false)
            WidgetUpdater.updateAll(applicationContext)
            val retry = result is WeatherRepository.Result.Failure && params.jobId == WeatherScheduler.JOB_ONE_OFF
            jobFinished(params, retry)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running.remove(params.jobId)?.cancel()
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
