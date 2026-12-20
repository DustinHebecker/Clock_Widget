// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.ui

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import io.github.hebecked.weatherclock.BuildConfig
import io.github.hebecked.weatherclock.R
import io.github.hebecked.weatherclock.data.ActionType
import io.github.hebecked.weatherclock.data.BackgroundStyle
import io.github.hebecked.weatherclock.data.ClickAction
import io.github.hebecked.weatherclock.data.ClickArea
import io.github.hebecked.weatherclock.data.DateStyle
import io.github.hebecked.weatherclock.data.TimeZoneMode
import io.github.hebecked.weatherclock.system.AlarmSource
import io.github.hebecked.weatherclock.widget.WidgetRenderer
import io.github.hebecked.weatherclock.data.GeoResult
import io.github.hebecked.weatherclock.data.LocationMode
import io.github.hebecked.weatherclock.data.LocationProvider
import io.github.hebecked.weatherclock.data.OpenMeteoClient
import io.github.hebecked.weatherclock.data.SettingsStore
import io.github.hebecked.weatherclock.data.TempUnit
import io.github.hebecked.weatherclock.data.ThemePreset
import io.github.hebecked.weatherclock.data.WeatherCache
import io.github.hebecked.weatherclock.data.WeatherRepository
import io.github.hebecked.weatherclock.data.WidgetSettings
import io.github.hebecked.weatherclock.data.WindUnit
import io.github.hebecked.weatherclock.data.colors
import io.github.hebecked.weatherclock.widget.WidgetUpdater
import io.github.hebecked.weatherclock.work.WeatherScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

/** Main screen of the app; also the widget's configuration activity. */
class SettingsActivity : ComponentActivity() {

    private lateinit var store: SettingsStore

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        store = SettingsStore(this)

        // Opened as widget configuration: accept immediately, so leaving the screen never removes the widget.
        val widgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        }

        setContent {
            AppTheme {
                SettingsScreen(
                    initial = store.load(),
                    onChange = ::applySettings,
                    onRefresh = { refreshWeather() },
                    onDone = { finish() },
                    isConfiguration = widgetId != AppWidgetManager.INVALID_APPWIDGET_ID,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // In the foreground we may use the location: refresh if the data is older than 15 minutes.
        val snap = WeatherCache(this).load()
        if (snap == null || System.currentTimeMillis() - snap.fetchedAtMillis > 15 * 60_000L) refreshWeather()
    }

    private fun applySettings(old: WidgetSettings, new: WidgetSettings) {
        store.save(new)
        WidgetUpdater.updateAll(this)
        if (old.updateIntervalMin != new.updateIntervalMin && hasWidgets()) WeatherScheduler.schedulePeriodic(this, force = true)
        val weatherChanged = old.locationMode != new.locationMode || old.manualLat != new.manualLat ||
            old.manualLon != new.manualLon || old.tempUnit != new.tempUnit || old.windUnit != new.windUnit
        if (weatherChanged) refreshWeather()
    }

    private fun hasWidgets() = WidgetUpdater.widgetIds(this).isNotEmpty()

    private fun refreshWeather() {
        RefreshState.running.value = true
        lifecycleScope.launch {
            val result = WeatherRepository(this@SettingsActivity).refresh(interactive = true)
            WidgetUpdater.updateAll(this@SettingsActivity)
            // the periodic job only exists while a widget is placed (battery / data)
            if (hasWidgets()) WeatherScheduler.schedulePeriodic(this@SettingsActivity)
            RefreshState.running.value = false
            RefreshState.lastResult.value = result
            RefreshState.version.intValue++
        }
    }
}

/** Tiny shared UI state for the refresh indicator. */
object RefreshState {
    val running = mutableStateOf(false)
    val lastResult = mutableStateOf<WeatherRepository.Result?>(null)
    val version = mutableIntStateOf(0)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(
    initial: WidgetSettings,
    onChange: (WidgetSettings, WidgetSettings) -> Unit,
    onRefresh: () -> Unit,
    onDone: () -> Unit,
    isConfiguration: Boolean,
) {
    var s by remember { mutableStateOf(initial) }
    fun update(transform: (WidgetSettings) -> WidgetSettings) {
        val old = s
        val new = transform(old)
        if (new != old) {
            s = new
            onChange(old, new)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                navigationIcon = {
                    if (isConfiguration) IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.done))
                    }
                },
                actions = {
                    if (RefreshState.running.value) {
                        CircularProgressIndicator(Modifier.padding(12.dp).width(24.dp), strokeWidth = 2.dp)
                    } else IconButton(onClick = onRefresh) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.refresh_weather))
                    }
                    if (isConfiguration) IconButton(onClick = onDone) {
                        Icon(Icons.Default.Check, contentDescription = stringResource(R.string.done))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { WidgetPreview(s, RefreshState.version.intValue) }
            item { LocationSection(s, ::update) }
            item { ClockSection(s, ::update) }
            item { AppearanceSection(s, ::update) }
            item { ContentSection(s, ::update) }
            item { WeatherSection(s, ::update) }
            item { ClickSection(s, ::update) }
            item { AboutSection() }
        }
    }
}

@Composable
fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, summary: String? = null, onChecked: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (summary != null) Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
fun <T> ChipRow(options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(label(o)) })
        }
    }
}

@Composable
fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int = 0, display: (Float) -> String, onChange: (Float) -> Unit) {
    var local by remember(value) { mutableFloatStateOf(value) }
    Column {
        Row {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(display(local), style = MaterialTheme.typography.bodyMedium)
        }
        Slider(value = local, onValueChange = { local = it }, onValueChangeFinished = { onChange(local) }, valueRange = range, steps = steps)
    }
}

// ----------------------------------------------------------------------------- location

@Composable
private fun LocationSection(s: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) {
    val ctx = LocalContext.current
    val provider = remember { LocationProvider(ctx) }
    var permTick by remember { mutableIntStateOf(0) }
    val hasFg = remember(permTick) { provider.hasForegroundPermission() }
    val hasBg = remember(permTick) { provider.hasBackgroundPermission() }
    val fgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permTick++
        if (it.values.any { granted -> granted }) RefreshState.version.intValue++
    }
    val bgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permTick++ }

    LaunchedEffect(s.locationMode) {
        if (s.locationMode == LocationMode.AUTO && !provider.hasForegroundPermission()) {
            fgLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    Section(stringResource(R.string.section_location)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = s.locationMode == LocationMode.AUTO, onClick = { update { it.copy(locationMode = LocationMode.AUTO) } })
            Text(stringResource(R.string.location_auto))
            Spacer(Modifier.width(16.dp))
            RadioButton(selected = s.locationMode == LocationMode.MANUAL, onClick = { update { it.copy(locationMode = LocationMode.MANUAL) } })
            Text(stringResource(R.string.location_manual))
        }
        if (s.locationMode == LocationMode.AUTO) {
            if (!hasFg) {
                Text(stringResource(R.string.location_permission_needed), style = MaterialTheme.typography.bodySmall)
                Button(onClick = { fgLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION)) }) {
                    Text(stringResource(R.string.grant_location))
                }
            } else if (!provider.isLocationEnabled()) {
                Text(stringResource(R.string.location_disabled), style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }) {
                    Text(stringResource(R.string.open_location_settings))
                }
            }
            if (hasFg) {
                SwitchRow(
                    label = stringResource(R.string.background_location),
                    summary = stringResource(if (hasBg) R.string.background_location_on else R.string.background_location_off),
                    checked = hasBg,
                ) { enable ->
                    if (enable) bgLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    else ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)))
                }
            }
        }
        if (s.locationMode == LocationMode.MANUAL) {
            CitySearch(s, update)
        }
        WeatherStatus(s)
    }
}

@Composable
private fun CitySearch(s: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<GeoResult>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun search() {
        if (query.isBlank()) return
        searching = true
        error = null
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { OpenMeteoClient().searchLocation(query) } }
            searching = false
            r.onSuccess { results = it; if (it.isEmpty()) error = "∅" }.onFailure { error = it.message }
        }
    }
    if (s.hasManualLocation) {
        Text(stringResource(R.string.current_location, s.manualName), fontWeight = FontWeight.Medium)
    }
    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text(stringResource(R.string.search_city)) },
        singleLine = true,
        trailingIcon = {
            if (searching) CircularProgressIndicator(Modifier.width(20.dp), strokeWidth = 2.dp)
            else IconButton(onClick = ::search) { Icon(Icons.Default.Search, contentDescription = stringResource(R.string.search_city)) }
        },
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { search() }),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
        modifier = Modifier.fillMaxWidth(),
    )
    error?.let { Text(if (it == "∅") stringResource(R.string.no_results) else stringResource(R.string.error_prefix, it), color = MaterialTheme.colorScheme.error) }
    results.forEach { r ->
        ListItem(
            headlineContent = { Text(r.name) },
            supportingContent = { Text(r.label) },
            modifier = Modifier.fillMaxWidth().then(Modifier.padding(0.dp)),
            trailingContent = {
                TextButton(onClick = {
                    update { it.copy(manualName = r.name, manualLat = r.latitude, manualLon = r.longitude, locationMode = LocationMode.MANUAL) }
                    results = emptyList()
                    query = ""
                }) { Text(stringResource(R.string.select)) }
            },
        )
    }
}

@Composable
private fun WeatherStatus(s: WidgetSettings) {
    val ctx = LocalContext.current
    val version = RefreshState.version.intValue
    val snap = remember(version, s) { WeatherCache(ctx).load() }
    val last = RefreshState.lastResult.value
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    if (snap != null) {
        val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(snap.fetchedAtMillis))
        Text(stringResource(R.string.weather_status_ok, snap.locationName, time), style = MaterialTheme.typography.bodySmall)
    }
    when (last) {
        is WeatherRepository.Result.NoLocation -> Text(stringResource(R.string.weather_status_no_location), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        is WeatherRepository.Result.Failure -> Text(stringResource(R.string.error_prefix, last.error.message ?: last.error.javaClass.simpleName), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        else -> {}
    }
}

// ----------------------------------------------------------------------------- appearance

@Composable
private fun AppearanceSection(s: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) {
    var editing by remember { mutableStateOf<ColorTarget?>(null) }
    Section(stringResource(R.string.section_appearance)) {
        Text(stringResource(R.string.theme), style = MaterialTheme.typography.labelLarge)
        ChipRow(ThemePreset.entries, s.preset, { stringResource(presetName(it)) }) { p ->
            update { cur ->
                val c = p.colors()
                if (c == null) cur.copy(preset = p)
                else cur.copy(
                    preset = p, cardColor = c.card, digitColor = c.digit, textColor = c.text, backgroundColor = c.background,
                    backgroundOpacity = c.bgOpacity, cardOpacity = c.cardOpacity, backgroundStyle = c.style,
                )
            }
        }
        Text(stringResource(R.string.colors), style = MaterialTheme.typography.labelLarge)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ColorTarget.entries.forEach { t ->
                ColorButton(stringResource(t.label), t.get(s), enabled = s.preset != ThemePreset.DYNAMIC) { editing = t }
            }
        }
        if (s.preset == ThemePreset.DYNAMIC) {
            Text(stringResource(R.string.dynamic_hint), style = MaterialTheme.typography.bodySmall)
        }
        Text(stringResource(R.string.background_style), style = MaterialTheme.typography.labelLarge)
        ChipRow(BackgroundStyle.entries, s.backgroundStyle, { stringResource(styleName(it)) }) { st -> update { it.copy(backgroundStyle = st) } }
        LabeledSlider(stringResource(R.string.background_opacity), s.backgroundOpacity.toFloat(), 0f..100f, display = { "${it.roundToInt()} %" }) { v ->
            update { it.copy(backgroundOpacity = v.roundToInt()) }
        }
        LabeledSlider(stringResource(R.string.card_opacity), s.cardOpacity.toFloat(), 0f..100f, display = { "${it.roundToInt()} %" }) { v ->
            update { it.copy(cardOpacity = v.roundToInt()) }
        }
        LabeledSlider(stringResource(R.string.font_size), s.fontScale, 0.6f..1.6f, steps = 9, display = { "${(it * 100).roundToInt()} %" }) { v ->
            update { it.copy(fontScale = (v * 10).roundToInt() / 10f) }
        }
    }
    editing?.let { target ->
        ColorPickerDialog(
            title = stringResource(target.label),
            initial = target.get(s),
            onDismiss = { editing = null },
            onPick = { color ->
                editing = null
                update { target.set(it, color).copy(preset = ThemePreset.CUSTOM) }
            },
        )
    }
}

enum class ColorTarget(val label: Int, val get: (WidgetSettings) -> Int, val set: (WidgetSettings, Int) -> WidgetSettings) {
    CARD(R.string.color_card, { it.cardColor }, { s, c -> s.copy(cardColor = c) }),
    DIGITS(R.string.color_digits, { it.digitColor }, { s, c -> s.copy(digitColor = c) }),
    TEXT(R.string.color_text, { it.textColor }, { s, c -> s.copy(textColor = c) }),
    BACKGROUND(R.string.color_background, { it.backgroundColor }, { s, c -> s.copy(backgroundColor = c) }),
}

fun presetName(p: ThemePreset) = when (p) {
    ThemePreset.CLASSIC -> R.string.preset_classic
    ThemePreset.GRAPHITE -> R.string.preset_graphite
    ThemePreset.DARK -> R.string.preset_dark
    ThemePreset.LIGHT -> R.string.preset_light
    ThemePreset.GLASS -> R.string.preset_glass
    ThemePreset.DYNAMIC -> R.string.preset_dynamic
    ThemePreset.CUSTOM -> R.string.preset_custom
}

fun styleName(s: BackgroundStyle) = when (s) {
    BackgroundStyle.SHELF -> R.string.style_shelf
    BackgroundStyle.PANEL -> R.string.style_panel
    BackgroundStyle.NONE -> R.string.style_none
}

// ----------------------------------------------------------------------------- clock & date

@Composable
private fun ClockSection(s: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) {
    val ctx = LocalContext.current
    var pickingZone by remember { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    Section(stringResource(R.string.section_clock)) {
        SwitchRow(stringResource(R.string.use_24h), s.use24h) { v -> update { it.copy(use24h = v) } }
        Text(stringResource(R.string.date_format), style = MaterialTheme.typography.labelLarge)
        val now = remember { java.util.Date() }
        ChipRow(DateStyle.entries, s.dateStyle, { style ->
            android.text.format.DateFormat.format(WidgetRenderer.datePattern(style, locale), now).toString()
        }) { st -> update { it.copy(dateStyle = st) } }
        Text(stringResource(R.string.time_zone), style = MaterialTheme.typography.labelLarge)
        TimeZoneMode.entries.forEach { mode ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable {
                if (mode == TimeZoneMode.CUSTOM) pickingZone = true
                else update { it.copy(timeZoneMode = mode) }
            }) {
                RadioButton(selected = s.timeZoneMode == mode, onClick = null)
                Column(Modifier.padding(start = 8.dp, top = 8.dp, bottom = 8.dp)) {
                    Text(stringResource(zoneModeName(mode)))
                    val detail = when (mode) {
                        TimeZoneMode.SYSTEM -> java.util.TimeZone.getDefault().id
                        TimeZoneMode.WEATHER_LOCATION -> WeatherCache(ctx).load()?.forecast?.timezone?.id ?: "–"
                        TimeZoneMode.CUSTOM -> s.customZone.ifBlank { stringResource(R.string.choose_zone) }
                    }
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    if (pickingZone) {
        ZonePickerDialog(onDismiss = { pickingZone = false }) { id ->
            pickingZone = false
            update { it.copy(timeZoneMode = TimeZoneMode.CUSTOM, customZone = id) }
        }
    }
}

fun zoneModeName(m: TimeZoneMode) = when (m) {
    TimeZoneMode.SYSTEM -> R.string.tz_system
    TimeZoneMode.WEATHER_LOCATION -> R.string.tz_weather
    TimeZoneMode.CUSTOM -> R.string.tz_custom
}

// ----------------------------------------------------------------------------- content

@Composable
private fun ContentSection(s: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) {
    Section(stringResource(R.string.section_content)) {
        SwitchRow(stringResource(R.string.show_date), s.showDate) { v -> update { it.copy(showDate = v) } }
        SwitchRow(stringResource(R.string.show_location), s.showLocation) { v -> update { it.copy(showLocation = v) } }
        SwitchRow(stringResource(R.string.show_condition), s.showCondition) { v -> update { it.copy(showCondition = v) } }
        SwitchRow(stringResource(R.string.show_high_low), s.showHighLow) { v -> update { it.copy(showHighLow = v) } }
        SwitchRow(stringResource(R.string.show_forecast), s.showForecast, stringResource(R.string.show_forecast_summary)) { v -> update { it.copy(showForecast = v) } }
        if (s.showForecast) {
            LabeledSlider(stringResource(R.string.forecast_days), s.forecastDays.toFloat(), 2f..6f, steps = 3, display = { it.roundToInt().toString() }) { v ->
                update { it.copy(forecastDays = v.roundToInt()) }
            }
        }
        SwitchRow(stringResource(R.string.show_alarm), s.showAlarm) { v -> update { it.copy(showAlarm = v) } }
        if (s.showAlarm) {
            SwitchRow(stringResource(R.string.alarm_clock_apps_only), s.alarmClockAppsOnly) { v -> update { it.copy(alarmClockAppsOnly = v) } }
            NextAlarmHint()
        }
        SwitchRow(stringResource(R.string.show_moon), s.showMoonPhase) { v -> update { it.copy(showMoonPhase = v) } }
        SwitchRow(stringResource(R.string.show_week), s.showWeekNumber) { v -> update { it.copy(showWeekNumber = v) } }
        SwitchRow(stringResource(R.string.show_battery), s.showBattery, stringResource(R.string.show_battery_summary)) { v -> update { it.copy(showBattery = v) } }
    }
}

@Composable
private fun WeatherSection(s: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) {
    Section(stringResource(R.string.section_weather)) {
        Text(stringResource(R.string.temp_unit), style = MaterialTheme.typography.labelLarge)
        ChipRow(TempUnit.entries, s.tempUnit, { if (it == TempUnit.CELSIUS) "°C" else "°F" }) { u -> update { it.copy(tempUnit = u) } }
        Text(stringResource(R.string.wind_unit), style = MaterialTheme.typography.labelLarge)
        ChipRow(WindUnit.entries, s.windUnit, { stringResource(Format.windUnitRes(it)) }) { u -> update { it.copy(windUnit = u) } }
        Text(stringResource(R.string.update_interval), style = MaterialTheme.typography.labelLarge)
        ChipRow(WidgetSettings.INTERVALS, s.updateIntervalMin, { intervalLabel(it) }) { m -> update { it.copy(updateIntervalMin = m) } }
        Text(stringResource(R.string.update_interval_summary), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun intervalLabel(min: Int): String =
    if (min < 60) stringResource(R.string.minutes_short, min) else stringResource(R.string.hours_short, min / 60)

/** Which app registered the system's next "alarm clock" (reminder apps do that too). */
@Composable
private fun NextAlarmHint() {
    val ctx = LocalContext.current
    // (time, app label or null, from a clock app) – read once, texts resolved below
    val next = remember {
        runCatching { ctx.getSystemService(android.app.AlarmManager::class.java)?.nextAlarmClock }.getOrNull()?.let { info ->
            val time = DateUtils.formatDateTime(ctx, info.triggerTime,
                DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_WEEKDAY or DateUtils.FORMAT_SHOW_TIME)
            val app = AlarmSource.creator(info)?.let { p ->
                runCatching { ctx.packageManager.getApplicationInfo(p, 0).loadLabel(ctx.packageManager).toString() }.getOrDefault(p)
            }
            Triple(time, app, AlarmSource.isFromClockApp(ctx, info))
        }
    }
    val text = if (next == null) stringResource(R.string.next_alarm_none) else {
        val (time, app, clock) = next
        val who = app ?: stringResource(R.string.unknown_app)
        stringResource(if (clock) R.string.next_alarm_source_clock else R.string.next_alarm_source_other, time, who)
    }
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp))
}

// ----------------------------------------------------------------------------- tap areas

@Composable
private fun ClickSection(s: WidgetSettings, update: ((WidgetSettings) -> WidgetSettings) -> Unit) {
    var editing by remember { mutableStateOf<ClickArea?>(null) }
    val ctx = LocalContext.current
    Section(stringResource(R.string.section_clicks)) {
        Text(stringResource(R.string.clicks_summary), style = MaterialTheme.typography.bodySmall)
        // forecast tiles only as many as the widget shows
        ClickArea.entries.filter { !it.isForecastDay || it.dayOffset <= s.forecastDays }.forEach { area ->
            val action = s.action(area)
            ListItem(
                leadingContent = action.component?.takeIf { action.type == ActionType.APP }?.let { cn -> { AppIcon(cn) } },
                headlineContent = { Text(areaLabel(area)) },
                supportingContent = { Text(actionLabel(ctx, action)) },
                trailingContent = {
                    IconButton(onClick = { editing = area }) {
                        Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.change_action))
                    }
                },
                modifier = Modifier.fillMaxWidth().clickable { editing = area },
            )
        }
    }
    editing?.let { area ->
        ActionPickerDialog(areaLabel(area), s.action(area), onDismiss = { editing = null }) { picked ->
            editing = null
            update { it.copy(actions = it.actions + (area to picked)) }
        }
    }
}

@Composable
fun areaLabel(a: ClickArea): String = when (a) {
    ClickArea.HOURS -> stringResource(R.string.area_hours)
    ClickArea.MINUTES -> stringResource(R.string.area_minutes)
    ClickArea.HEADER -> stringResource(R.string.area_header)
    ClickArea.WEATHER -> stringResource(R.string.area_weather)
    ClickArea.BOTTOM_LEFT -> stringResource(R.string.area_bottom_left)
    ClickArea.BOTTOM_RIGHT -> stringResource(R.string.area_bottom_right)
    else -> if (a.dayOffset == 1) stringResource(R.string.area_day_tomorrow) else stringResource(R.string.area_day_n, a.dayOffset)
}

fun actionTypeName(t: ActionType) = when (t) {
    ActionType.NONE -> R.string.action_none
    ActionType.APP -> R.string.action_app
    ActionType.ALARMS -> R.string.action_alarms
    ActionType.CALENDAR -> R.string.action_calendar
    ActionType.WEATHER_DETAILS -> R.string.action_weather
    ActionType.SYSTEM_INFO -> R.string.action_sysinfo
    ActionType.SETTINGS -> R.string.action_settings
    ActionType.REFRESH_WEATHER -> R.string.action_refresh
}

fun actionLabel(ctx: android.content.Context, a: ClickAction): String {
    if (a.type == ActionType.APP) {
        val cn = a.component ?: return ctx.getString(R.string.action_app)
        val label = runCatching {
            ctx.packageManager.getActivityInfo(cn, 0).loadLabel(ctx.packageManager).toString()
        }.getOrElse { ctx.getString(R.string.app_missing, cn.packageName) }
        return ctx.getString(R.string.action_app_named, label)
    }
    return ctx.getString(actionTypeName(a.type))
}

// ----------------------------------------------------------------------------- about

private const val SOURCE_URL = "https://github.com/DustinHebecker/Clock_Widget"

@Composable
private fun AboutSection() {
    val uriHandler = LocalUriHandler.current
    val small = MaterialTheme.typography.bodySmall
    Section(stringResource(R.string.section_about)) {
        Text(stringResource(R.string.about_text, BuildConfig.VERSION_NAME), style = small)
        Text(stringResource(R.string.about_copyright), style = small)
        Text(stringResource(R.string.about_license), style = small)
        Text(stringResource(R.string.about_ai), style = small)
        Text(
            stringResource(R.string.about_source, SOURCE_URL),
            style = small.copy(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline),
            // No browser installed: openUri throws; the URL stays readable in the text.
            modifier = Modifier.clickable(role = Role.Button) { runCatching { uriHandler.openUri(SOURCE_URL) } },
        )
        Text(stringResource(R.string.attribution), style = small)
    }
}
