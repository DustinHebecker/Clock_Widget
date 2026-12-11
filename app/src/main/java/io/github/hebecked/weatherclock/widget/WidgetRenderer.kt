package io.github.hebecked.weatherclock.widget

import android.app.AlarmManager
import android.content.Context
import android.graphics.Color
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.IdRes
import io.github.hebecked.weatherclock.R
import io.github.hebecked.weatherclock.data.ActionType
import io.github.hebecked.weatherclock.data.BackgroundStyle
import io.github.hebecked.weatherclock.data.ClickAction
import io.github.hebecked.weatherclock.data.ClickArea
import io.github.hebecked.weatherclock.data.MoonPhase
import io.github.hebecked.weatherclock.data.ThemePreset
import io.github.hebecked.weatherclock.data.WeatherCodes
import io.github.hebecked.weatherclock.data.WeatherSnapshot
import io.github.hebecked.weatherclock.data.WidgetSettings
import io.github.hebecked.weatherclock.data.colors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Everything the renderer needs that is not part of the settings. */
data class RenderState(
    val snapshot: WeatherSnapshot?,
    val now: Instant = Instant.now(),
    val batteryPercent: Int? = null,
    val nextAlarm: AlarmManager.AlarmClockInfo? = null,
    /** True when no location is available at all (prompt the user to configure one). */
    val needsLocation: Boolean = false,
    val zone: ZoneId = ZoneId.systemDefault(),
    val locale: Locale = Locale.getDefault(),
)

data class ResolvedColors(
    val card: Int, val digit: Int, val text: Int, val background: Int,
    val bgAlpha: Int, val cardAlpha: Int, val style: BackgroundStyle,
)

/**
 * Builds the widget's RemoteViews. The time is shown with TextClock views, which the launcher
 * updates by itself every minute: no alarms, no wake-ups, no background service.
 */
object WidgetRenderer {

    /** Default size (dp) used when the launcher reports none (roughly a 4x2 widget). */
    val DEFAULT_SIZE = SizeF(320f, 180f)
    const val COMPACT_MAX_HEIGHT = 100f
    const val FORECAST_MIN_HEIGHT = 150f

    fun resolveColors(context: Context, s: WidgetSettings): ResolvedColors {
        fun pct(p: Int) = (p.coerceIn(0, 100) * 255 / 100f).roundToInt()
        if (s.preset == ThemePreset.DYNAMIC) {
            val night = (context.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
            val c = { id: Int -> context.getColor(id) }
            return if (night) ResolvedColors(
                card = c(android.R.color.system_accent1_200), digit = c(android.R.color.system_accent1_900),
                text = c(android.R.color.system_neutral1_50), background = c(android.R.color.system_neutral2_800),
                bgAlpha = pct(s.backgroundOpacity), cardAlpha = pct(s.cardOpacity), style = s.backgroundStyle,
            ) else ResolvedColors(
                card = c(android.R.color.system_accent1_100), digit = c(android.R.color.system_accent1_800),
                text = c(android.R.color.system_neutral1_900), background = c(android.R.color.system_neutral1_50),
                bgAlpha = pct(s.backgroundOpacity), cardAlpha = pct(s.cardOpacity), style = s.backgroundStyle,
            )
        }
        return ResolvedColors(
            s.cardColor, s.digitColor, s.textColor, s.backgroundColor,
            pct(s.backgroundOpacity), pct(s.cardOpacity), s.backgroundStyle,
        )
    }

    /** Builds a responsive RemoteViews: one variant per size the launcher may display. */
    fun build(context: Context, s: WidgetSettings, state: RenderState, sizes: List<SizeF>): RemoteViews {
        val distinct = sizes.filter { it.width > 0 && it.height > 0 }.distinct().take(8)
        return when (distinct.size) {
            0 -> buildForSize(context, s, state, DEFAULT_SIZE)
            1 -> buildForSize(context, s, state, distinct[0])
            else -> RemoteViews(distinct.associateWith { buildForSize(context, s, state, it) })
        }
    }

    fun buildForSize(context: Context, s: WidgetSettings, state: RenderState, size: SizeF): RemoteViews =
        if (size.height < COMPACT_MAX_HEIGHT) buildCompact(context, s, state, size)
        else buildFull(context, s, state, size)

    // ------------------------------------------------------------------ full layout

    private fun buildFull(ctx: Context, s: WidgetSettings, st: RenderState, size: SizeF): RemoteViews {
        val rv = RemoteViews(ctx.packageName, R.layout.widget_full)
        val colors = resolveColors(ctx, s)
        val f = s.fontScale

        // inner area (root padding 4dp, inner padding 6dp horizontally / 2dp top)
        val iw = size.width - 8f - 12f
        val ih = size.height - 8f - 2f
        val hasBottom = size.height >= FORECAST_MIN_HEIGHT
        val bottomH = if (hasBottom) ih * 0.27f else 0f
        val rest = ih - bottomH
        val topH = rest * 0.42f
        val clockH = rest - topH

        // --- top row
        rv.setViewLayoutHeight(R.id.top_row, topH, TypedValue.COMPLEX_UNIT_DIP)
        val locSize = (topH * 0.27f).coerceIn(9f, 24f) * f
        rv.setTextViewTextSize(R.id.location, TypedValue.COMPLEX_UNIT_DIP, locSize)
        rv.setTextViewTextSize(R.id.condition, TypedValue.COMPLEX_UNIT_DIP, locSize * 0.82f)
        rv.setTextViewTextSize(R.id.date, TypedValue.COMPLEX_UNIT_DIP, locSize * 0.84f)
        rv.setTextViewTextSize(R.id.week_badge, TypedValue.COMPLEX_UNIT_DIP, locSize * 0.66f)
        rv.setTextViewTextSize(R.id.battery_badge, TypedValue.COMPLEX_UNIT_DIP, locSize * 0.66f)
        val iconSize = min(topH * 1.3f, iw * 0.34f)
        rv.setViewLayoutWidth(R.id.weather_icon, iconSize, TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutMargin(R.id.weather_icon, RemoteViews.MARGIN_BOTTOM, -topH * 0.22f, TypedValue.COMPLEX_UNIT_DIP)

        // --- clock row
        rv.setViewLayoutHeight(R.id.clock_row, clockH, TypedValue.COMPLEX_UNIT_DIP)
        val shelfH = clockH * 0.5f
        rv.setViewLayoutHeight(R.id.shelf_base, shelfH, TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutHeight(R.id.shelf_shade, shelfH, TypedValue.COMPLEX_UNIT_DIP)
        val padBottom = clockH * 0.16f
        val padStart = iw * 0.045f
        rv.setViewPadding(R.id.clock_content, dp(ctx, padStart), 0, 0, dp(ctx, padBottom))
        val cardH = clockH - padBottom
        val gap = max(3f, cardH * 0.05f)
        val cardW = min(cardH * 0.98f, (iw * 0.62f - gap) / 2f)
        rv.setViewLayoutWidth(R.id.card_hours, cardW, TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutWidth(R.id.card_minutes, cardW, TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutMargin(R.id.card_minutes, RemoteViews.MARGIN_START, gap, TypedValue.COMPLEX_UNIT_DIP)
        val digit = digitSize(cardW, cardH, f)
        rv.setTextViewTextSize(R.id.clock_hours, TypedValue.COMPLEX_UNIT_DIP, digit)
        rv.setTextViewTextSize(R.id.clock_minutes, TypedValue.COMPLEX_UNIT_DIP, digit)
        val labelSize = (cardH * 0.13f).coerceIn(7f, 14f)
        rv.setTextViewTextSize(R.id.ampm, TypedValue.COMPLEX_UNIT_DIP, labelSize)
        val moonSize = (cardH * 0.17f).coerceIn(8f, 22f)
        rv.setViewLayoutWidth(R.id.moon, moonSize, TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutHeight(R.id.moon, moonSize, TypedValue.COMPLEX_UNIT_DIP)

        val weatherW = iw - padStart - 2 * cardW - gap
        val tempSize = min(clockH * 0.40f, weatherW * 0.36f).coerceAtLeast(12f) * f
        rv.setTextViewTextSize(R.id.temperature, TypedValue.COMPLEX_UNIT_DIP, tempSize)
        rv.setTextViewTextSize(R.id.temp_high, TypedValue.COMPLEX_UNIT_DIP, tempSize * 0.36f)
        rv.setTextViewTextSize(R.id.temp_low, TypedValue.COMPLEX_UNIT_DIP, tempSize * 0.36f)
        val alarmSize = (tempSize * 0.30f).coerceIn(8f, 16f)
        rv.setTextViewTextSize(R.id.alarm_text, TypedValue.COMPLEX_UNIT_DIP, alarmSize)
        rv.setViewLayoutWidth(R.id.alarm_icon, alarmSize, TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutHeight(R.id.alarm_icon, alarmSize, TypedValue.COMPLEX_UNIT_DIP)

        // --- bottom row
        val btnSize = if (hasBottom) (bottomH * 0.75f).coerceIn(20f, 40f) else 0f
        rv.setViewVisibility(R.id.bottom_row, if (hasBottom) View.VISIBLE else View.GONE)
        rv.setViewLayoutWidth(R.id.btn_left, btnSize, TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutWidth(R.id.btn_right, btnSize, TypedValue.COMPLEX_UNIT_DIP)

        applyColors(rv, colors, full = true)
        applyClock(rv, s, full = true)
        applyTopInfo(ctx, rv, s, st)
        applyWeather(ctx, rv, s, st, full = true)
        if (hasBottom) {
            applyForecast(ctx, rv, s, st, iw - 2 * btnSize, bottomH, f, colors.text)
        }
        applyClicks(ctx, rv, s, st, full = true, hasBottom = hasBottom)
        return rv
    }

    // ------------------------------------------------------------------ compact layout

    private fun buildCompact(ctx: Context, s: WidgetSettings, st: RenderState, size: SizeF): RemoteViews {
        val rv = RemoteViews(ctx.packageName, R.layout.widget_compact)
        val colors = resolveColors(ctx, s)
        val f = s.fontScale
        val iw = size.width - 6f - 12f
        val ih = size.height - 6f
        val cardH = ih - 6f
        val gap = 3f
        val cardW = min(cardH * 1.0f, iw * 0.23f)
        rv.setViewLayoutWidth(R.id.card_hours, cardW, TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutWidth(R.id.card_minutes, cardW, TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutMargin(R.id.card_minutes, RemoteViews.MARGIN_START, gap, TypedValue.COMPLEX_UNIT_DIP)
        val digit = digitSize(cardW, cardH, f)
        rv.setTextViewTextSize(R.id.clock_hours, TypedValue.COMPLEX_UNIT_DIP, digit)
        rv.setTextViewTextSize(R.id.clock_minutes, TypedValue.COMPLEX_UNIT_DIP, digit)
        val weatherW = iw - 2 * cardW - gap
        val icon = min(ih * 0.8f, weatherW * 0.4f)
        rv.setViewLayoutWidth(R.id.weather_icon, icon, TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutHeight(R.id.weather_icon, icon, TypedValue.COMPLEX_UNIT_DIP)
        val temp = min(ih * 0.40f, weatherW * 0.24f).coerceAtLeast(10f) * f
        rv.setTextViewTextSize(R.id.temperature, TypedValue.COMPLEX_UNIT_DIP, temp)
        rv.setTextViewTextSize(R.id.date, TypedValue.COMPLEX_UNIT_DIP, (temp * 0.38f).coerceAtLeast(8f))
        rv.setViewVisibility(R.id.date, if (s.showDate && weatherW > 90) View.VISIBLE else View.GONE)

        applyColors(rv, colors, full = false)
        applyClock(rv, s, full = false)
        applyWeather(ctx, rv, s, st, full = false)
        applyClicks(ctx, rv, s, st, full = false, hasBottom = false)
        return rv
    }

    /** Largest digit size that fits two condensed bold digits into the card. */
    fun digitSize(cardW: Float, cardH: Float, fontScale: Float): Float {
        val base = min(cardH * 0.74f, cardW * 0.78f)
        return min(base * fontScale, min(cardH * 0.95f, cardW * 0.98f))
    }

    // ------------------------------------------------------------------ parts

    private fun applyColors(rv: RemoteViews, c: ResolvedColors, full: Boolean) {
        val opaqueCard = c.card or 0xFF000000.toInt()
        val cardAlpha = (Color.alpha(c.card) * c.cardAlpha / 255f).roundToInt()
        for (id in intArrayOf(R.id.card_hours_base, R.id.card_minutes_base)) {
            rv.setInt(id, "setColorFilter", opaqueCard)
            rv.setInt(id, "setImageAlpha", cardAlpha)
        }
        for (id in intArrayOf(R.id.card_hours_shade, R.id.card_minutes_shade)) {
            rv.setInt(id, "setImageAlpha", max(cardAlpha, 60))
        }
        rv.setTextColor(R.id.clock_hours, c.digit)
        rv.setTextColor(R.id.clock_minutes, c.digit)
        rv.setTextColor(R.id.temperature, c.text)
        rv.setTextColor(R.id.date, c.text)

        val opaqueBg = c.background or 0xFF000000.toInt()
        val showShelf = full && c.style == BackgroundStyle.SHELF && c.bgAlpha > 0
        val showPanel = c.style == BackgroundStyle.PANEL && c.bgAlpha > 0
        rv.setViewVisibility(R.id.panel_base, if (showPanel) View.VISIBLE else View.GONE)
        rv.setInt(R.id.panel_base, "setColorFilter", opaqueBg)
        rv.setInt(R.id.panel_base, "setImageAlpha", c.bgAlpha)
        if (full) {
            rv.setViewVisibility(R.id.shelf_base, if (showShelf) View.VISIBLE else View.GONE)
            rv.setViewVisibility(R.id.shelf_shade, if (showShelf) View.VISIBLE else View.GONE)
            rv.setInt(R.id.shelf_base, "setColorFilter", opaqueBg)
            rv.setInt(R.id.shelf_base, "setImageAlpha", c.bgAlpha)
            rv.setInt(R.id.shelf_shade, "setImageAlpha", c.bgAlpha)
            for (id in intArrayOf(R.id.location, R.id.condition, R.id.week_badge, R.id.battery_badge,
                R.id.temp_high, R.id.temp_low, R.id.alarm_text)) {
                rv.setTextColor(id, c.text)
            }
            rv.setTextColor(R.id.ampm, c.digit)
            for (id in intArrayOf(R.id.btn_left, R.id.btn_right, R.id.alarm_icon)) {
                rv.setInt(id, "setColorFilter", c.text)
            }
        }
    }

    private fun applyClock(rv: RemoteViews, s: WidgetSettings, full: Boolean) {
        val hours = if (s.use24h) "HH" else "hh"
        rv.setCharSequence(R.id.clock_hours, "setFormat24Hour", hours)
        rv.setCharSequence(R.id.clock_hours, "setFormat12Hour", hours)
        rv.setCharSequence(R.id.clock_minutes, "setFormat24Hour", "mm")
        rv.setCharSequence(R.id.clock_minutes, "setFormat12Hour", "mm")
        if (full) {
            rv.setViewVisibility(R.id.ampm, if (s.use24h) View.GONE else View.VISIBLE)
        }
    }

    private fun applyTopInfo(ctx: Context, rv: RemoteViews, s: WidgetSettings, st: RenderState) {
        val snap = st.snapshot
        // location
        val locationText = when {
            snap != null -> snap.locationName.ifBlank { ctx.getString(R.string.unknown_location) }
            st.needsLocation -> ctx.getString(R.string.tap_to_set_location)
            else -> ctx.getString(R.string.loading)
        }
        rv.setTextViewText(R.id.location, locationText)
        rv.setViewVisibility(R.id.location, if (s.showLocation || snap == null) View.VISIBLE else View.GONE)

        // condition text, or the age of the data if it is stale
        val condition = when {
            snap == null -> ""
            isStale(s, snap, st.now) -> ctx.getString(
                R.string.updated_ago,
                DateUtils.getRelativeTimeSpanString(snap.fetchedAtMillis, st.now.toEpochMilli(), DateUtils.MINUTE_IN_MILLIS),
            )
            else -> ctx.getString(WeatherCodes.description(snap.conditionsAt(st.now).second))
        }
        rv.setTextViewText(R.id.condition, condition)
        rv.setViewVisibility(R.id.condition, if (s.showCondition && condition.isNotEmpty()) View.VISIBLE else View.GONE)

        // date (TextClock => changes at midnight without any app wake-up)
        val pattern = DateFormat.getBestDateTimePattern(st.locale, "EEEdMMM")
        rv.setCharSequence(R.id.date, "setFormat24Hour", pattern)
        rv.setCharSequence(R.id.date, "setFormat12Hour", pattern)
        rv.setViewVisibility(R.id.date_block, if (s.showDate || s.showWeekNumber || s.showBattery) View.VISIBLE else View.GONE)
        rv.setViewVisibility(R.id.date, if (s.showDate) View.VISIBLE else View.GONE)

        if (s.showWeekNumber) {
            val week = st.now.atZone(st.zone).toLocalDate().get(WeekFields.of(st.locale).weekOfWeekBasedYear())
            rv.setTextViewText(R.id.week_badge, ctx.getString(R.string.week_short, week))
            rv.setViewVisibility(R.id.week_badge, View.VISIBLE)
        } else rv.setViewVisibility(R.id.week_badge, View.GONE)

        val battery = st.batteryPercent
        if (s.showBattery && battery != null) {
            rv.setTextViewText(R.id.battery_badge, ctx.getString(R.string.battery_percent, battery))
            rv.setViewVisibility(R.id.battery_badge, View.VISIBLE)
        } else rv.setViewVisibility(R.id.battery_badge, View.GONE)

        // next alarm on the platform
        val alarm = st.nextAlarm
        if (s.showAlarm && alarm != null) {
            val t = Instant.ofEpochMilli(alarm.triggerTime).atZone(st.zone)
            val day = t.dayOfWeek.getDisplayName(TextStyle.SHORT, st.locale)
            val time = DateTimeFormatter.ofPattern(if (s.use24h) "HH:mm" else "h:mm a", st.locale).format(t)
            rv.setTextViewText(R.id.alarm_text, "$day $time")
            rv.setViewVisibility(R.id.alarm_block, View.VISIBLE)
        } else rv.setViewVisibility(R.id.alarm_block, View.GONE)

        // moon phase on the hour card
        if (s.showMoonPhase) {
            rv.setInt(R.id.moon, "setImageLevel", MoonPhase.at(st.now).index)
            rv.setViewVisibility(R.id.moon, View.VISIBLE)
        } else rv.setViewVisibility(R.id.moon, View.GONE)
    }

    private fun applyWeather(ctx: Context, rv: RemoteViews, s: WidgetSettings, st: RenderState, full: Boolean) {
        val snap = st.snapshot
        if (snap == null) {
            rv.setImageViewResource(R.id.weather_icon, R.drawable.wx_unknown)
            rv.setTextViewText(R.id.temperature, ctx.getString(R.string.temp_placeholder))
            if (full) rv.setViewVisibility(R.id.high_low, View.GONE)
            return
        }
        val (temp, code) = snap.conditionsAt(st.now)
        val day = snap.isDaylight(st.now)
        rv.setImageViewResource(R.id.weather_icon, WeatherCodes.icon(code, day))
        rv.setContentDescription(R.id.weather_icon, ctx.getString(WeatherCodes.description(code)))
        rv.setTextViewText(R.id.temperature, formatTemp(temp))
        if (full) {
            val today = snap.today(snap.localNow(st.now).toLocalDate())
            if (s.showHighLow && today != null) {
                rv.setTextViewText(R.id.temp_high, formatTemp(today.tempMax))
                rv.setTextViewText(R.id.temp_low, formatTemp(today.tempMin))
                rv.setViewVisibility(R.id.high_low, View.VISIBLE)
            } else rv.setViewVisibility(R.id.high_low, View.GONE)
        }
        rv.setFloat(R.id.weather_icon, "setAlpha", if (isStale(s, snap, st.now)) 0.6f else 1f)
    }

    private fun applyForecast(
        ctx: Context, rv: RemoteViews, s: WidgetSettings, st: RenderState,
        width: Float, height: Float, f: Float, textColor: Int,
    ) {
        rv.removeAllViews(R.id.forecast_container)
        val snap = st.snapshot
        if (!s.showForecast || snap == null) return
        val tomorrow = snap.localNow(st.now).toLocalDate().plusDays(1)
        val textSize = (height * 0.25f).coerceIn(8f, 16f) * f
        val iconSize = (height * 0.62f).coerceIn(14f, 48f)
        val minItemW = textSize * 3.2f + iconSize
        val count = min(s.forecastDays, max(1, floor(width / minItemW).toInt()))
        snap.upcomingDays(tomorrow).take(count).forEach { d ->
            val item = RemoteViews(ctx.packageName, R.layout.widget_forecast_day)
            item.setTextViewText(R.id.fc_day, d.date.dayOfWeek.getDisplayName(TextStyle.SHORT, st.locale).trimEnd('.'))
            item.setTextViewText(R.id.fc_temps, "${formatTemp(d.tempMax)}/${formatTemp(d.tempMin)}")
            item.setImageViewResource(R.id.fc_icon, WeatherCodes.icon(d.weatherCode, true))
            item.setContentDescription(R.id.fc_icon, ctx.getString(WeatherCodes.description(d.weatherCode)))
            item.setTextViewTextSize(R.id.fc_day, TypedValue.COMPLEX_UNIT_DIP, textSize)
            item.setTextViewTextSize(R.id.fc_temps, TypedValue.COMPLEX_UNIT_DIP, textSize * 0.95f)
            item.setTextColor(R.id.fc_day, textColor)
            item.setTextColor(R.id.fc_temps, textColor)
            item.setViewLayoutWidth(R.id.fc_icon, iconSize, TypedValue.COMPLEX_UNIT_DIP)
            item.setViewLayoutHeight(R.id.fc_icon, iconSize, TypedValue.COMPLEX_UNIT_DIP)
            rv.addView(R.id.forecast_container, item)
        }
    }

    private fun applyClicks(ctx: Context, rv: RemoteViews, s: WidgetSettings, st: RenderState, full: Boolean, hasBottom: Boolean) {
        fun bind(@IdRes id: Int, area: ClickArea) {
            rv.setOnClickPendingIntent(id, ClickActions.pendingIntent(ctx, area, s.action(area)))
        }
        bind(R.id.card_hours, ClickArea.HOURS)
        bind(R.id.card_minutes, ClickArea.MINUTES)
        bind(R.id.weather_block, ClickArea.WEATHER)
        bind(R.id.weather_icon, ClickArea.WEATHER)
        if (full) {
            bind(R.id.date_block, ClickArea.DATE)
            if (st.snapshot == null && st.needsLocation) {
                // No location yet: the location text invites the user into the settings.
                rv.setOnClickPendingIntent(
                    R.id.location_block,
                    ClickActions.pendingIntent(ctx, ClickArea.LOCATION, ClickAction(ActionType.SETTINGS)),
                )
            } else bind(R.id.location_block, ClickArea.LOCATION)
            if (hasBottom) {
                bind(R.id.forecast_container, ClickArea.FORECAST)
                bind(R.id.btn_left, ClickArea.BOTTOM_LEFT)
                bind(R.id.btn_right, ClickArea.BOTTOM_RIGHT)
            }
        } else {
            bind(R.id.date, ClickArea.DATE)
        }
    }

    // ------------------------------------------------------------------ helpers

    fun formatTemp(t: Double): String = "${t.roundToInt()}°"

    fun isStale(s: WidgetSettings, snap: WeatherSnapshot, now: Instant): Boolean {
        val limit = max(3 * 60L, 3L * s.updateIntervalMin) * 60_000L
        return now.toEpochMilli() - snap.fetchedAtMillis > limit
    }

    private fun dp(ctx: Context, v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics).roundToInt()
}
