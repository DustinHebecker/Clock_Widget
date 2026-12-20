// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.ui

import android.content.Intent
import android.os.Bundle
import android.text.format.DateUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import io.github.hebecked.weatherclock.R
import io.github.hebecked.weatherclock.data.DailyWeather
import io.github.hebecked.weatherclock.data.MoonPhase
import io.github.hebecked.weatherclock.data.SettingsStore
import io.github.hebecked.weatherclock.data.WeatherCache
import io.github.hebecked.weatherclock.data.WeatherCodes
import io.github.hebecked.weatherclock.data.WeatherRepository
import io.github.hebecked.weatherclock.data.WeatherSnapshot
import io.github.hebecked.weatherclock.widget.WidgetUpdater
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import kotlin.math.roundToInt

/** Detailed weather: current conditions, 24 h, 7 days, sun and moon. */
class WeatherDetailActivity : ComponentActivity() {
    private var snapshot by mutableStateOf<WeatherSnapshot?>(null)
    private var loading by mutableStateOf(false)
    private var error by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        snapshot = WeatherCache(this).load()
        // opened from a forecast tile: show that day expanded
        val focusDay = intent.getLongExtra(EXTRA_DAY, Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }?.let(LocalDate::ofEpochDay)
        setContent {
            AppTheme {
                DetailScreen(
                    snapshot, loading, error, focusDay,
                    onBack = { finish() },
                    onRefresh = { refresh() },
                    onSettings = { startActivity(Intent(this, SettingsActivity::class.java)) },
                    onSystemInfo = { startActivity(Intent(this, SystemInfoActivity::class.java)) },
                )
            }
        }
        val age = snapshot?.let { System.currentTimeMillis() - it.fetchedAtMillis } ?: Long.MAX_VALUE
        if (age > 15 * 60_000L) refresh()
    }

    companion object {
        /** Epoch day (Long) of the forecast day to show expanded. */
        const val EXTRA_DAY = "io.github.hebecked.weatherclock.DAY"
    }

    private fun refresh() {
        if (loading) return
        loading = true
        error = null
        lifecycleScope.launch {
            when (val r = WeatherRepository(this@WeatherDetailActivity).refresh(interactive = true)) {
                is WeatherRepository.Result.Success -> snapshot = r.snapshot
                is WeatherRepository.Result.NoLocation -> error = getString(R.string.weather_status_no_location)
                is WeatherRepository.Result.Failure -> error = getString(R.string.error_prefix, r.error.message ?: "")
            }
            WidgetUpdater.updateAll(this@WeatherDetailActivity)
            loading = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailScreen(
    snap: WeatherSnapshot?, loading: Boolean, error: String?, focusDay: LocalDate?,
    onBack: () -> Unit, onRefresh: () -> Unit, onSettings: () -> Unit, onSystemInfo: () -> Unit,
) {
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(snap?.locationName ?: stringResource(R.string.weather_details)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.done)) } },
            actions = {
                if (loading) CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), strokeWidth = 2.dp)
                else IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, stringResource(R.string.refresh_weather)) }
                IconButton(onClick = onSystemInfo) { Icon(Icons.Default.Info, stringResource(R.string.system_info)) }
                IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, stringResource(R.string.settings)) }
            },
        )
    }) { padding ->
        val listState = rememberLazyListState()
        // scroll the daily forecast into view when a forecast day was tapped
        LaunchedEffect(focusDay, snap != null) {
            if (focusDay != null && snap != null) listState.scrollToItem(if (error != null) 3 else 2)
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            state = listState,
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (error != null) item { Text(error, color = MaterialTheme.colorScheme.error) }
            if (snap == null) {
                item { Text(stringResource(if (loading) R.string.loading else R.string.no_weather_yet)) }
                return@LazyColumn
            }
            val now = Instant.now()
            item { CurrentCard(snap, now) }
            item { HourlyCard(snap, now) }
            item { DailyCard(snap, now, focusDay) }
            item { SunMoonCard(snap, now) }
            item { LocationCard(snap) }
            item {
                Text(
                    stringResource(R.string.attribution) + " · " + stringResource(
                        R.string.updated_ago,
                        DateUtils.getRelativeTimeSpanString(snap.fetchedAtMillis, now.toEpochMilli(), DateUtils.MINUTE_IN_MILLIS),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CurrentCard(snap: WeatherSnapshot, now: Instant) {
    val c = snap.forecast.current
    val (temp, code) = snap.conditionsAt(now)
    val today = snap.today(snap.localNow(now).toLocalDate())
    val wind = stringResource(Format.windUnitRes(snap.windUnit))
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(WeatherCodes.wideIcon(code, snap.isDaylight(now))), null, Modifier.size(width = 132.dp, height = 88.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(Format.temp(temp), fontSize = 56.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(WeatherCodes.description(code)), style = MaterialTheme.typography.titleMedium)
                    if (today != null) Text("↑ ${Format.temp(today.tempMax)}   ↓ ${Format.temp(today.tempMin)}")
                }
            }
            Spacer(Modifier.height(8.dp))
            val rows = listOfNotNull(
                c.apparentTemperature?.let { stringResource(R.string.feels_like) to Format.temp(it) },
                c.humidity?.let { stringResource(R.string.humidity) to "$it %" },
                c.windSpeed?.let { stringResource(R.string.wind) to "${it.roundToInt()} $wind ${Format.compass(c.windDirection)}" },
                c.windGusts?.let { stringResource(R.string.gusts) to "${it.roundToInt()} $wind" },
                c.pressure?.let { stringResource(R.string.pressure) to "${it.roundToInt()} hPa" },
                today?.precipitationSum?.let { stringResource(R.string.precipitation) to "%.1f mm".format(it) + (today.precipitationProbability?.let { p -> " ($p %)" } ?: "") },
                today?.uvIndexMax?.let { stringResource(R.string.uv_index) to "%.0f".format(it) },
            )
            rows.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth()) {
                    pair.forEach { (k, v) ->
                        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                            Text(k, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(v, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HourlyCard(snap: WeatherSnapshot, now: Instant) {
    val local = snap.localNow(now).withMinute(0).withSecond(0).withNano(0)
    val hours = snap.forecast.hourly.filter { !it.time.isBefore(local) }.take(24)
    if (hours.isEmpty()) return
    val fmt = DateTimeFormatter.ofPattern("HH:mm", LocalConfiguration.current.locales[0])
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Text(stringResource(R.string.next_hours), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleSmall)
            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items(hours) { h ->
                    Column(Modifier.width(56.dp).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fmt.format(h.time), style = MaterialTheme.typography.labelMedium)
                        Image(painterResource(WeatherCodes.icon(h.weatherCode, h.isDay)), null, Modifier.size(36.dp))
                        Text(Format.temp(h.temperature), fontWeight = FontWeight.SemiBold)
                        Text(h.precipitationProbability?.let { "$it %" } ?: "", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyCard(snap: WeatherSnapshot, now: Instant, focusDay: LocalDate?) {
    val days = snap.upcomingDays(snap.localNow(now).toLocalDate())
    if (days.isEmpty()) return
    val lo = days.minOf { it.tempMin }
    val hi = days.maxOf { it.tempMax }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.next_days), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.tap_for_details), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            days.forEachIndexed { i, d ->
                var open by remember { mutableStateOf(d.date == focusDay) }
                Column(Modifier.clickable { open = !open }) {
                    DayRow(d, i == 0, lo, hi)
                    if (open) DayDetails(d, snap)
                }
            }
        }
    }
}

@Composable
private fun DayRow(d: DailyWeather, isToday: Boolean, lo: Double, hi: Double) {
    val name = if (isToday) stringResource(R.string.today) else d.date.dayOfWeek.getDisplayName(TextStyle.SHORT, LocalConfiguration.current.locales[0])
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.width(52.dp), fontWeight = FontWeight.SemiBold)
        Image(painterResource(WeatherCodes.icon(d.weatherCode, true)), stringResource(WeatherCodes.description(d.weatherCode)), Modifier.size(32.dp))
        Text(d.precipitationProbability?.let { "$it %" } ?: "", Modifier.width(48.dp).padding(start = 6.dp),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(Format.temp(d.tempMin), Modifier.width(40.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        // temperature range bar relative to the whole week
        Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            val span = (hi - lo).takeIf { it > 0 } ?: 1.0
            val start = ((d.tempMin - lo) / span).toFloat()
            val end = ((d.tempMax - lo) / span).toFloat()
            Row(Modifier.fillMaxWidth()) {
                if (start > 0f) Spacer(Modifier.weight(start))
                Box(Modifier.weight((end - start).coerceAtLeast(0.02f)).height(6.dp).clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.primary))
                if (end < 1f) Spacer(Modifier.weight(1f - end))
            }
        }
        Text(Format.temp(d.tempMax), Modifier.width(40.dp).padding(start = 6.dp), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DayDetails(d: DailyWeather, snap: WeatherSnapshot) {
    val timeFmt = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    val wind = stringResource(Format.windUnitRes(snap.windUnit))
    val items = listOfNotNull(
        stringResource(WeatherCodes.description(d.weatherCode)) to "",
        d.precipitationSum?.let { stringResource(R.string.precipitation) to "%.1f mm".format(it) + (d.precipitationProbability?.let { p -> " ($p %)" } ?: "") },
        d.windSpeedMax?.let { stringResource(R.string.wind_max) to "${it.roundToInt()} $wind" },
        d.uvIndexMax?.let { stringResource(R.string.uv_index) to "%.0f".format(it) },
        d.sunrise?.let { stringResource(R.string.sunrise) to timeFmt.format(it) },
        d.sunset?.let { stringResource(R.string.sunset) to timeFmt.format(it) },
        d.daylightSeconds?.let { sec -> stringResource(R.string.day_length, (sec / 3600).toInt(), ((sec % 3600) / 60).toInt()) to "" },
    )
    Column(
        Modifier.fillMaxWidth().padding(start = 52.dp, top = 2.dp, bottom = 8.dp)
            .clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(10.dp),
    ) {
        items.forEach { (k, v) ->
            Row(Modifier.fillMaxWidth()) {
                Text(k, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                if (v.isNotEmpty()) Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun LocationCard(snap: WeatherSnapshot) {
    val f = snap.forecast
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.location_details), style = MaterialTheme.typography.titleSmall)
            Text(snap.locationName, style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(
                    R.string.coords_line,
                    "%.4f°, %.4f°".format(f.latitude, f.longitude),
                    f.elevation?.roundToInt()?.toString() ?: "–",
                    f.timezone.id,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SunMoonCard(snap: WeatherSnapshot, now: Instant) {
    val today = snap.today(snap.localNow(now).toLocalDate())
    val moon = MoonPhase.at(now)
    val timeFmt = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    val dateFmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault())
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.sun_and_moon), style = MaterialTheme.typography.titleSmall)
            if (today != null) {
                Row {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.sunrise), style = MaterialTheme.typography.labelMedium)
                        Text(today.sunrise?.let { timeFmt.format(it) } ?: "–", style = MaterialTheme.typography.bodyLarge)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.sunset), style = MaterialTheme.typography.labelMedium)
                        Text(today.sunset?.let { timeFmt.format(it) } ?: "–", style = MaterialTheme.typography.bodyLarge)
                    }
                }
                today.daylightSeconds?.let { sec ->
                    val h = (sec / 3600).toInt()
                    val m = ((sec % 3600) / 60).toInt()
                    Text(stringResource(R.string.day_length, h, m))
                    val set = today.sunset
                    val local = snap.localNow(now)
                    if (set != null && local.isBefore(set) && today.sunrise?.isBefore(local) == true) {
                        val left = java.time.Duration.between(local, set)
                        Text(stringResource(R.string.daylight_left, left.toHours().toInt(), (left.toMinutes() % 60).toInt()))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(moonIcon(moon.index)), null, Modifier.size(56.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(stringResource(moon.nameRes), fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.moon_details, (moon.illumination * 100).roundToInt(), "%.1f".format(moon.ageDays)))
                    Text(stringResource(R.string.next_full_moon, dateFmt.format(MoonPhase.next(now, 0.5))))
                    Text(stringResource(R.string.next_new_moon, dateFmt.format(MoonPhase.next(now, 0.0))))
                }
            }
        }
    }
}

fun moonIcon(index: Int) = when (index) {
    0 -> R.drawable.moon_0; 1 -> R.drawable.moon_1; 2 -> R.drawable.moon_2; 3 -> R.drawable.moon_3
    4 -> R.drawable.moon_4; 5 -> R.drawable.moon_5; 6 -> R.drawable.moon_6; else -> R.drawable.moon_7
}
