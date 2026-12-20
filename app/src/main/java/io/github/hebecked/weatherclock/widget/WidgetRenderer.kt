// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.widget

import android.app.AlarmManager
import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import android.text.SpannableString
import android.text.Spanned
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.text.style.ForegroundColorSpan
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
import io.github.hebecked.weatherclock.data.DateStyle
import io.github.hebecked.weatherclock.data.TimeZoneMode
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
import java.time.temporal.ChronoUnit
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
    /** Aspect ratio (width : height) of the wide weather scenes (wxw_*). */
    const val WIDE_ASPECT = 1.5f
    /** Part of a wide scene (from the top) covered by clouds/sun; the temperature may overlap the rest. */
    const val SCENE_CONTENT = 0.78f
    /** Width : height of the right half above which the temperature moves beside the scene. */
    const val FLAT_RATIO = 1.6f
    /** Narrowest temperature column (dp) beside the scene. */
    const val MIN_BESIDE_TEMP_W = 64f
    const val FORECAST_MIN_HEIGHT = 140f
    const val FORECAST_MIN_ASPECT = 0.45f
    /** Margins (dp) around each forecast tile, see widget_forecast_day.xml. */
    const val TILE_MARGIN_H = 2f
    const val TILE_MARGIN_V = 2f
    /** Text luminance above which the forecast tile is dark (equal contrast to black and white). */
    const val TILE_LUMINANCE_SPLIT = 0.18f
    /** Glyph bottom of the centred card digits below the card centre, in em (condensed bold, no font padding). */
    const val GLYPH_BELOW_CENTER = 0.38f
    /** Line height of the small card labels (no font padding), in em. */
    const val LABEL_LINE_HEIGHT = 1.2f
    const val MOON_MARGIN_BOTTOM = 3f
    const val AMPM_MARGIN_TOP = 2f
    const val ALARM_ICON_GAP = 2f
    /** Below this the next alarm is not shown on the minute card (too small to read). */
    const val MIN_ALARM_LABEL = 6.5f
    /** At most this share of the card height goes to moon / alarm (digits keep >= ~half the card height). */
    const val MAX_LABEL_RESERVE = 0.32f
    /** Moon / alarm only where the digits keep at least this share of their size on a plain card. */
    const val DIGIT_KEEP = 0.85f
    /** 12 h: AM/PM is shown where the digits keep at least this share (it is information, not decoration). */
    const val AMPM_KEEP = 0.75f
    /** Line height of the card digits (no font padding) in em; the line must fit into the card. */
    const val DIGIT_LINE_HEIGHT = 1.2f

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

    /** Forecast row only when the widget is tall enough and not flat (height >= 45 % of width). */
    fun showsForecastRow(s: WidgetSettings, size: SizeF): Boolean =
        s.showForecast && size.height >= FORECAST_MIN_HEIGHT && size.height >= size.width * FORECAST_MIN_ASPECT

    private fun buildFull(ctx: Context, s: WidgetSettings, st: RenderState, size: SizeF): RemoteViews {
        val rv = RemoteViews(ctx.packageName, R.layout.widget_full)
        val colors = resolveColors(ctx, s)
        val f = s.fontScale
        val dip = TypedValue.COMPLEX_UNIT_DIP
        val g = fullGeometry(s, size)

        // --- stage: text rows + cards (left half), platform behind everything
        rv.setViewLayoutHeight(R.id.stage, g.stageH, dip)
        rv.setViewLayoutHeight(R.id.top_row, g.topH, dip)
        rv.setViewLayoutHeight(R.id.clock_content, g.clockH, dip)
        rv.setViewLayoutWidth(R.id.clock_content, g.halfW, dip)
        rv.setViewPadding(R.id.clock_content, dp(ctx, g.padStart), 0, 0, dp(ctx, g.padBottom))
        // the top texts stay in the left half, the scene owns the right half
        rv.setViewPadding(R.id.top_row, dp(ctx, g.padStart * 1.5f), 0, dp(ctx, g.rightW), dp(ctx, 2f))
        rv.setViewLayoutHeight(R.id.shelf_base, g.shelfH, dip)
        rv.setViewLayoutHeight(R.id.shelf_shade, g.shelfH, dip)

        rv.setViewLayoutWidth(R.id.card_hours, g.cardW, dip)
        rv.setViewLayoutWidth(R.id.card_minutes, g.cardW, dip)
        rv.setViewLayoutHeight(R.id.card_hours, g.cardH, dip)
        rv.setViewLayoutHeight(R.id.card_minutes, g.cardH, dip)
        rv.setViewLayoutMargin(R.id.card_minutes, RemoteViews.MARGIN_START, g.gap, dip)
        // moon (hour card, bottom left) and next alarm (minute card, bottom right) keep the digits above them
        // on tiny cards they are left out rather than squeezing the digits below ~half the card height
        val maxReserve = g.cardH * MAX_LABEL_RESERVE
        val moonSize = (g.cardH * 0.17f).coerceIn(6f, 22f)
        val moonShown = s.showMoonPhase && moonSize + MOON_MARGIN_BOTTOM + 1f <= maxReserve
        rv.setViewLayoutWidth(R.id.moon, moonSize, dip)
        rv.setViewLayoutHeight(R.id.moon, moonSize, dip)
        val alarmBottom = alarmMarginBottom(g.cardH)
        val label = st.nextAlarm?.takeIf { s.showAlarm }
            ?.let { alarmLabel(s, st, it.triggerTime, g.cardW, g.cardH) }
            ?.let { it.copy(size = min(it.size, (maxReserve - alarmBottom - 1f) / it.lineEm)) }
            ?.takeIf { it.size >= MIN_ALARM_LABEL }
        // the clock comes first. 12 h: AM/PM at the top of the hour card has priority over moon and alarm
        // (without it noon and midnight look alike) and may shrink the digits a bit more (AMPM_KEEP);
        // moon, then alarm are left out where they would shrink the digits by more than DIGIT_KEEP
        // compared to the plain card (font scale up to 100 %)
        val plainDigit = digitSize(g.cardW, g.cardH, min(f, 1f))
        val plain = plainDigit * DIGIT_KEEP
        val ampmSize = (g.cardH * 0.13f).coerceIn(7f, 14f)
        val ampmReserve = ampmSize * lineEm(java.text.DateFormatSymbols.getInstance(st.locale).amPmStrings.joinToString(" ")) +
            AMPM_MARGIN_TOP + 2f
        val ampmOn = !s.use24h && digitSize(g.cardW, g.cardH, f, ampmReserve) >= plainDigit * AMPM_KEEP
        val topReserve = if (ampmOn) ampmReserve else 0f
        val moonReserve = moonSize + MOON_MARGIN_BOTTOM + 1f
        val alarmReserve = label?.let { it.size * it.lineEm + alarmBottom + 1f } ?: 0f
        fun fits(r: Float) = digitSize(g.cardW, g.cardH, f, max(r, topReserve)) >= plain
        var moonOn = moonShown
        var alarmOn = label != null
        if (!s.use24h && !ampmOn) {
            moonOn = false
            alarmOn = false
        }
        if (moonOn && !fits(max(moonReserve, alarmReserve))) moonOn = false
        if (alarmOn && !fits(alarmReserve)) alarmOn = false
        if (moonOn && !alarmOn && !fits(moonReserve)) moonOn = false
        rv.setViewVisibility(R.id.moon, if (moonOn) View.VISIBLE else View.GONE)
        val reserve = maxOf(if (moonOn) moonReserve else 0f, if (alarmOn) alarmReserve else 0f, topReserve)
        val digit = digitSize(g.cardW, g.cardH, f, reserve)
        rv.setTextViewTextSize(R.id.clock_hours, dip, digit)
        rv.setTextViewTextSize(R.id.clock_minutes, dip, digit)
        rv.setTextViewTextSize(R.id.ampm, dip, ampmSize)
        if (label != null && alarmOn) {
            rv.setTextViewText(R.id.alarm_text, label.text)
            rv.setTextViewTextSize(R.id.alarm_text, dip, label.size)
            rv.setViewLayoutWidth(R.id.alarm_icon, label.size, dip)
            rv.setViewLayoutHeight(R.id.alarm_icon, label.size, dip)
            rv.setViewLayoutMargin(R.id.alarm_block, RemoteViews.MARGIN_END, alarmMarginEnd(g.cardW), dip)
            rv.setViewLayoutMargin(R.id.alarm_block, RemoteViews.MARGIN_BOTTOM, alarmBottom, dip)
            rv.setViewVisibility(R.id.alarm_block, View.VISIBLE)
        } else rv.setViewVisibility(R.id.alarm_block, View.GONE)

        // --- weather scene (right half) and temperature block below its clouds
        rv.setViewLayoutWidth(R.id.weather_icon, g.sceneW, dip)
        rv.setViewLayoutHeight(R.id.weather_icon, g.sceneH, dip)
        rv.setViewLayoutMargin(R.id.weather_icon, RemoteViews.MARGIN_TOP, g.sceneTop, dip)
        rv.setViewLayoutMargin(R.id.weather_icon, RemoteViews.MARGIN_END, g.sceneEnd, dip)
        rv.setViewLayoutWidth(R.id.temp_block, g.tempW, dip)
        rv.setViewLayoutMargin(R.id.temp_block, RemoteViews.MARGIN_BOTTOM, g.tempBottom, dip)
        // sizes below already include the font scale and are limited by the available space
        rv.setTextViewTextSize(R.id.temperature, dip, g.tempSize)
        rv.setTextViewTextSize(R.id.high_low, dip, g.hiLoSize)

        // font scale first, then the hard limit: location + condition + date (~3.1 line heights)
        // must always fit into the top rows, otherwise the date gets cut off at large scales
        val locSize = min((g.topH * 0.30f).coerceIn(10f, 22f) * f, (g.topH - 3f) / 3.2f)
        rv.setTextViewTextSize(R.id.location, dip, locSize)
        rv.setTextViewTextSize(R.id.condition, dip, locSize * 0.82f)
        rv.setTextViewTextSize(R.id.date, dip, locSize * 0.84f)
        for (id in intArrayOf(R.id.week_badge, R.id.battery_badge, R.id.zone_badge)) {
            rv.setTextViewTextSize(id, dip, locSize * 0.66f)
        }

        // --- invisible corner tap areas on the platform's front edge (as in the original)
        for (id in intArrayOf(R.id.hot_left_edge, R.id.hot_right_edge)) {
            rv.setViewLayoutWidth(id, g.cornerW, dip)
            rv.setViewLayoutHeight(id, g.padBottom, dip)
        }

        // --- forecast row over the full width
        rv.setViewVisibility(R.id.bottom_row, if (g.hasForecast) View.VISIBLE else View.GONE)
        if (g.hasForecast) rv.setViewLayoutHeight(R.id.bottom_row, g.bottomH, dip)

        applyColors(rv, colors, full = true)
        applyClock(rv, s, st, full = true)
        if (!ampmOn) rv.setViewVisibility(R.id.ampm, View.GONE)
        applyTopInfo(ctx, rv, s, st)
        applyWeather(ctx, rv, s, st, full = true)
        if (g.hasForecast) {
            applyForecast(ctx, rv, s, st, g.iw, g.bottomH, f, colors.text)
        } else {
            rv.removeAllViews(R.id.forecast_container)
        }
        applyClicks(ctx, rv, s, st, full = true)
        return rv
    }

    /**
     * All sizes in dp. Layout "C": the clock fills the left half, the weather scene the right half;
     * both stand on one 3D platform. Texts sit above the cards, the temperature below the scene's
     * clouds, the forecast (if shown) as separate tiles over the full width.
     */
    internal data class FullGeometry(
        val iw: Float, val hasForecast: Boolean, val bottomH: Float, val stageH: Float,
        val topH: Float, val clockH: Float, val padStart: Float, val padBottom: Float,
        val cardW: Float, val cardH: Float, val gap: Float, val halfW: Float, val rightW: Float,
        val sceneW: Float, val sceneH: Float, val sceneTop: Float, val sceneEnd: Float,
        /** Flat widgets: temperature to the right of the scene instead of below its clouds. */
        val beside: Boolean, val tempW: Float,
        val tempSize: Float, val hiLoSize: Float, val tempBottom: Float,
        val cornerW: Float, val shelfH: Float,
    )

    internal fun fullGeometry(s: WidgetSettings, size: SizeF): FullGeometry {
        // inner area (root padding 4dp, column padding 6dp horizontally / 2dp top)
        val iw = size.width - 8f - 12f
        val ih = size.height - 8f - 2f
        val hasForecast = showsForecastRow(s, size)
        var bottomH = if (hasForecast) ih * 0.25f else 0f
        var stageH = ih - bottomH
        // front edge of the platform below the cards; its ends are the corner tap areas
        val padBottom = max(stageH * 0.10f, 12f)
        val halfW = iw / 2f
        val rightW = iw - halfW
        // flat widget (landscape, foldables): a 3:2 scene below which the temperature fits would leave
        // much of the right half empty, so the temperature moves beside the scene
        val beside = !hasForecast && rightW / stageH > FLAT_RATIO
        var topH = if (beside) max(stageH * 0.30f, min(28f, stageH * 0.33f)) else stageH * 0.33f
        // --- left half: two flip cards side by side, as wide as the half allows
        val padStart = iw * 0.02f
        val gap = max(3f, iw * 0.012f)
        val maxCardW = (halfW - padStart - gap - 2f) / 2f
        val cardH = min(maxCardW, stageH - topH - padBottom)
        // never narrow towers: on tall widgets the surplus height goes to the forecast tiles / texts
        val surplus = stageH - topH - padBottom - cardH
        if (surplus > 0f) {
            if (hasForecast) {
                bottomH += surplus * 0.5f
                stageH = ih - bottomH
            }
            topH = stageH - padBottom - cardH
        }
        // cards may be a bit wider than tall (flip-clock look; on flat widgets more), never slabs
        val cardW = min(maxCardW, cardH * (if (beside) 1.65f else 1.3f))
        val clockH = cardH + padBottom
        // --- right half: wide 3:2 scene over the whole half; its lowest ~20 % (precipitation)
        // reaches onto the platform behind the temperature
        val f = s.fontScale
        val tempBottom = padBottom * 0.25f
        val below = tempBottom
        val minTemp = max(14f, cardH * 0.32f)
        val cardTop = stageH - padBottom - cardH
        val sceneH: Float
        val sceneTop: Float
        val sceneEnd: Float
        val tempW: Float
        val tempSize: Float
        if (beside) {
            // scene over the full stage height (at most ~68 % of the half), temperature right of it;
            // the temperature column keeps room for "-12°" plus "↑-10°/↓-18°"
            tempW = max(MIN_BESIDE_TEMP_W, rightW - min(stageH - 2f, rightW * 0.68f / WIDE_ASPECT) * WIDE_ASPECT)
            sceneH = (rightW - tempW) / WIDE_ASPECT
            sceneTop = max(0f, (stageH - sceneH) / 2f)
            sceneEnd = tempW
            tempSize = minOf(cardH * 0.72f * f, tempFittingWidth(tempW), (stageH - below - 2f) / 1.15f).coerceAtLeast(10f)
        } else {
            sceneH = min(rightW * 0.98f / WIDE_ASPECT, (stageH - 2f - below - minTemp * 1.15f) / SCENE_CONTENT).coerceAtLeast(16f)
            tempW = rightW
            sceneTop = (cardTop - sceneH * 0.40f).coerceIn(0f, max(0f, stageH - below - minTemp * 1.15f - sceneH * SCENE_CONTENT))
            sceneEnd = max(0f, (rightW - sceneH * WIDE_ASPECT) / 2f)
            val avail = stageH - below - (sceneTop + sceneH * SCENE_CONTENT)
            tempSize = minOf(cardH * 0.72f * f, avail / 1.15f, rightW / 3.4f, tempFittingWidth(rightW)).coerceAtLeast(10f)
        }
        val sceneW = sceneH * WIDE_ASPECT
        val hiLoSize = hiLoFor(tempSize)
        val cornerW = max(iw * 0.18f, 36f)
        // platform top at ~42 % of the card height (cards stand on it), front edge = padBottom
        val shelfH = cardH * 0.58f + padBottom
        return FullGeometry(
            iw, hasForecast, bottomH, stageH, topH, clockH, padStart, padBottom, cardW, cardH, gap, halfW, rightW,
            sceneW, sceneH, sceneTop, sceneEnd, beside, tempW, tempSize, hiLoSize, tempBottom, cornerW, shelfH,
        )
    }

    private fun hiLoFor(tempSize: Float) = (tempSize * 0.32f).coerceIn(8f, 18f)

    /**
     * Largest temperature size whose row "-12°" + "↑-10°/↓-18°" (bold condensed, worst case) fits
     * into [width] dp: "-12°" is ~1.75x, "↑-10°" ~2.3x its font size wide, plus 4 dp margin.
     */
    internal fun tempFittingWidth(width: Float): Float {
        val usable = (width - 4f) / 1.08f
        val proportional = usable / (1.75f + 2.3f * 0.32f)
        return if (hiLoFor(proportional) > proportional * 0.32f) (usable - 2.3f * 8f) / 1.75f else proportional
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
        val icon = min(ih * 0.95f, weatherW * 0.55f / WIDE_ASPECT)
        rv.setViewLayoutWidth(R.id.weather_icon, icon * WIDE_ASPECT, TypedValue.COMPLEX_UNIT_DIP)
        rv.setViewLayoutHeight(R.id.weather_icon, icon, TypedValue.COMPLEX_UNIT_DIP)
        // text space = what the wide (3:2) picture leaves; ~4 glyphs ("-12°") need ~1.8x the font size
        val temp = min(ih * 0.40f * f, (weatherW - icon * WIDE_ASPECT - 4f) * 0.55f).coerceAtLeast(10f)
        rv.setTextViewTextSize(R.id.temperature, TypedValue.COMPLEX_UNIT_DIP, temp)
        rv.setTextViewTextSize(R.id.date, TypedValue.COMPLEX_UNIT_DIP, (temp * 0.38f).coerceAtLeast(8f))
        rv.setViewVisibility(R.id.date, if (s.showDate && weatherW > 110) View.VISIBLE else View.GONE)

        applyColors(rv, colors, full = false)
        applyClock(rv, s, st, full = false)
        applyWeather(ctx, rv, s, st, full = false)
        applyClicks(ctx, rv, s, st, full = false)
        return rv
    }

    /** Largest digit size that fits two condensed bold digits into the card. */
    /**
     * Digit size on a flip card. [bottomReserve] (dp) at the card's bottom (moon, next alarm) and as much
     * at its top (AM/PM) stay free of the glyphs: the digits are centred, their glyphs reach
     * ~[GLYPH_BELOW_CENTER] em above and below the centre.
     */
    fun digitSize(cardW: Float, cardH: Float, fontScale: Float, bottomReserve: Float = 0f): Float {
        val base = min(cardH * 0.74f, cardW * 0.78f)
        val free = if (bottomReserve > 0f) (cardH / 2f - bottomReserve) / GLYPH_BELOW_CENTER else Float.MAX_VALUE
        // the digit line (~1.17 em without font padding) must fit into the card, otherwise the text is no
        // longer centred and the glyphs move down
        return minOf(base * fontScale, cardH / DIGIT_LINE_HEIGHT, cardW * 0.98f, free).coerceAtLeast(6f)
    }

    /** [lineEm]: line height of [text] in em, including fallback fonts (e.g. Korean weekdays). */
    internal data class AlarmLabel(val text: String, val size: Float, val lineEm: Float)

    private fun labelPaint() = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        textSize = 100f
    }

    /**
     * Line height in em of a small card label showing [text], laid out like the TextView (no font
     * padding, line spacing from fallback fonts, which make e.g. Korean weekdays taller).
     */
    internal fun lineEm(text: String): Float {
        val paint = labelPaint()
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, 100_000)
            .setIncludePad(false)
            .setUseLineSpacingFromFallbacks(true)
            .build()
        return max(LABEL_LINE_HEIGHT, layout.height / 100f * 1.05f)
    }

    private fun alarmMarginEnd(cardW: Float) = (cardW * 0.06f).coerceIn(3f, 6f)
    private fun alarmMarginBottom(cardH: Float) = (cardH * 0.04f).coerceIn(2f, 5f)

    /**
     * Text and size of the next alarm on the minute card: "Sa. 06:30", or only the time when the card
     * is too narrow; null when not even that fits.
     */
    internal fun alarmLabel(s: WidgetSettings, st: RenderState, trigger: Long, cardW: Float, cardH: Float): AlarmLabel? {
        val t = Instant.ofEpochMilli(trigger).atZone(st.zone)
        val time = DateTimeFormatter.ofPattern(if (s.use24h) "HH:mm" else "h:mm a", st.locale).format(t)
        val candidates = buildList {
            add("${t.dayOfWeek.getDisplayName(TextStyle.SHORT, st.locale)} $time")
            add(time)            // 12 h keeps AM/PM: the hour card's marker belongs to the current time
        }
        val wanted = (cardH * 0.11f * min(s.fontScale, 1.2f)).coerceIn(7f, 13f)
        val avail = cardW - alarmMarginEnd(cardW) - 3f - ALARM_ICON_GAP
        val paint = labelPaint()
        for (text in candidates) {
            val em = paint.measureText(text) / 100f * 1.08f          // safety for font differences
            val size = min(wanted, avail / (em + 1f))                 // text plus a square icon
            if (size >= MIN_ALARM_LABEL) return AlarmLabel(text, size, lineEm(text))
        }
        return null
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
                R.id.zone_badge, R.id.high_low)) {
                rv.setTextColor(id, c.text)
            }
            // labels on the cards (AM/PM, next alarm) use the digit color
            rv.setTextColor(R.id.ampm, c.digit)
            rv.setTextColor(R.id.alarm_text, c.digit)
            rv.setInt(R.id.alarm_icon, "setColorFilter", c.digit)
        }
    }

    /** Zone id the clock shows, or null for the device's own (automatic) time zone. */
    fun displayZoneId(s: WidgetSettings, snap: WeatherSnapshot?): String? = when (s.timeZoneMode) {
        TimeZoneMode.SYSTEM -> null
        TimeZoneMode.WEATHER_LOCATION -> snap?.forecast?.timezone?.id
        TimeZoneMode.CUSTOM -> s.customZone.takeIf { id -> id.isNotBlank() && runCatching { ZoneId.of(id) }.isSuccess }
    }

    fun datePattern(style: DateStyle, locale: Locale): String =
        if (style.localized) DateFormat.getBestDateTimePattern(locale, style.skeleton) else style.skeleton

    private fun applyClock(rv: RemoteViews, s: WidgetSettings, st: RenderState, full: Boolean) {
        val zoneId = displayZoneId(s, st.snapshot)
        val clocks = if (full) intArrayOf(R.id.clock_hours, R.id.clock_minutes, R.id.ampm, R.id.date)
        else intArrayOf(R.id.clock_hours, R.id.clock_minutes, R.id.date)
        for (id in clocks) rv.setString(id, "setTimeZone", zoneId)
        // the compact layout has little room: fall back to the short style for long dates
        val style = if (!full && s.dateStyle == DateStyle.LONG) DateStyle.SHORT else s.dateStyle
        val pattern = datePattern(style, st.locale)
        rv.setCharSequence(R.id.date, "setFormat24Hour", pattern)
        rv.setCharSequence(R.id.date, "setFormat12Hour", pattern)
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
        val shownZone = displayZoneId(s, snap)?.let { ZoneId.of(it) } ?: st.zone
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

        // date (TextClock => changes at midnight without any app wake-up); format set in applyClock
        rv.setViewVisibility(R.id.date_block, if (s.showDate || s.showWeekNumber || s.showBattery) View.VISIBLE else View.GONE)
        rv.setViewVisibility(R.id.date, if (s.showDate) View.VISIBLE else View.GONE)

        if (s.showWeekNumber) {
            val week = st.now.atZone(shownZone).toLocalDate().get(WeekFields.of(st.locale).weekOfWeekBasedYear())
            rv.setTextViewText(R.id.week_badge, ctx.getString(R.string.week_short, week))
            rv.setViewVisibility(R.id.week_badge, View.VISIBLE)
        } else rv.setViewVisibility(R.id.week_badge, View.GONE)

        val battery = st.batteryPercent
        if (s.showBattery && battery != null) {
            rv.setTextViewText(R.id.battery_badge, ctx.getString(R.string.battery_percent, battery))
            rv.setViewVisibility(R.id.battery_badge, View.VISIBLE)
        } else rv.setViewVisibility(R.id.battery_badge, View.GONE)

        // badge when the clock shows another time zone than the device
        val zoneDiffers = shownZone.rules.getOffset(st.now) != st.zone.rules.getOffset(st.now)
        if (zoneDiffers) {
            val tz = java.util.TimeZone.getTimeZone(shownZone)
            rv.setTextViewText(R.id.zone_badge, tz.getDisplayName(tz.inDaylightTime(java.util.Date.from(st.now)), java.util.TimeZone.SHORT, st.locale))
            rv.setViewVisibility(R.id.zone_badge, View.VISIBLE)
        } else rv.setViewVisibility(R.id.zone_badge, View.GONE)
        if (s.showDate || s.showWeekNumber || s.showBattery || zoneDiffers) rv.setViewVisibility(R.id.date_block, View.VISIBLE)

        // moon phase on the hour card (visibility: buildFull, depends on the card size)
        if (s.showMoonPhase) rv.setInt(R.id.moon, "setImageLevel", MoonPhase.at(st.now).index)
    }

    private fun applyWeather(ctx: Context, rv: RemoteViews, s: WidgetSettings, st: RenderState, full: Boolean) {
        val snap = st.snapshot
        if (snap == null) {
            rv.setImageViewResource(R.id.weather_icon, R.drawable.wxw_unknown)
            rv.setTextViewText(R.id.temperature, ctx.getString(R.string.temp_placeholder))
            if (full) rv.setViewVisibility(R.id.high_low, View.GONE)
            return
        }
        val (temp, code) = snap.conditionsAt(st.now)
        rv.setImageViewResource(R.id.weather_icon, weatherPicture(snap, st.now))
        rv.setContentDescription(R.id.weather_icon, ctx.getString(WeatherCodes.description(code)))
        rv.setTextViewText(R.id.temperature, formatTemp(temp))
        if (full) {
            val today = snap.today(snap.localNow(st.now).toLocalDate())
            if (s.showHighLow && today != null) {
                rv.setTextViewText(R.id.high_low, "↑${formatTemp(today.tempMax)}\n↓${formatTemp(today.tempMin)}")
                rv.setViewVisibility(R.id.high_low, View.VISIBLE)
            } else rv.setViewVisibility(R.id.high_low, View.GONE)
        }
        // ImageView.setImageAlpha is remotable on every supported API level (View.setAlpha is not)
        rv.setInt(R.id.weather_icon, "setImageAlpha", if (isStale(s, snap, st.now)) 153 else 255)
    }

    private fun applyForecast(
        ctx: Context, rv: RemoteViews, s: WidgetSettings, st: RenderState,
        width: Float, height: Float, f: Float, textColor: Int,
    ) {
        rv.removeAllViews(R.id.forecast_container)
        val snap = st.snapshot
        if (!s.showForecast || snap == null) return
        val tomorrow = snap.localNow(st.now).toLocalDate().plusDays(1)
        // every day sits on its own translucent tile, so the row stays readable on any wallpaper;
        // the tile is dark behind light text and light behind dark text
        val tile = if (Color.luminance(textColor) > TILE_LUMINANCE_SPLIT) R.drawable.forecast_tile_dark
        else R.drawable.forecast_tile_light
        val tileH = height - 2 * TILE_MARGIN_V
        var textSize = (tileH * 0.27f).coerceIn(8f, 16f) * f
        var iconSize = (tileH * 0.66f).coerceIn(14f, 48f)
        // shrink items (down to a readable minimum) so the configured number of days fits
        val wanted = textSize * 3.2f + iconSize + 2 * TILE_MARGIN_H + 6f
        val shrink = (width / (s.forecastDays * wanted)).coerceIn(min(1f, 9f / textSize), 1f)
        textSize *= shrink
        iconSize *= shrink
        val minItemW = wanted * shrink
        val count = min(s.forecastDays, max(1, floor(width / minItemW + 0.01f).toInt()))
        val dimmed = (textColor and 0x00FFFFFF) or ((Color.alpha(textColor) * 0.68f).roundToInt() shl 24)
        val today = tomorrow.minusDays(1)
        snap.upcomingDays(tomorrow).take(count).forEach { d ->
            val item = RemoteViews(ctx.packageName, R.layout.widget_forecast_day)
            ClickArea.forecastDay(ChronoUnit.DAYS.between(today, d.date).toInt())?.let { area ->
                item.setOnClickPendingIntent(R.id.fc_root, ClickActions.pendingIntent(ctx, area, s.action(area), d.date))
            }
            item.setInt(R.id.fc_root, "setBackgroundResource", tile)
            item.setTextViewText(R.id.fc_day, d.date.dayOfWeek.getDisplayName(TextStyle.SHORT, st.locale).trimEnd('.'))
            // "max min" with the minimum slightly dimmed
            val hi = formatTemp(d.tempMax)
            val temps = SpannableString("$hi ${formatTemp(d.tempMin)}")
            temps.setSpan(ForegroundColorSpan(dimmed), hi.length + 1, temps.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            item.setTextViewText(R.id.fc_temps, temps)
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

    private fun applyClicks(ctx: Context, rv: RemoteViews, s: WidgetSettings, st: RenderState, full: Boolean) {
        fun bind(@IdRes id: Int, area: ClickArea) {
            rv.setOnClickPendingIntent(id, ClickActions.pendingIntent(ctx, area, s.action(area)))
        }
        bind(R.id.card_hours, ClickArea.HOURS)
        bind(R.id.card_minutes, ClickArea.MINUTES)
        bind(if (full) R.id.temp_block else R.id.weather_block, ClickArea.WEATHER)
        bind(R.id.weather_icon, ClickArea.WEATHER)
        if (full) {
            // location, condition and date form one tap area
            bind(R.id.date_block, ClickArea.HEADER)
            if (st.snapshot == null && st.needsLocation) {
                // No location yet: the location text invites the user into the settings.
                rv.setOnClickPendingIntent(
                    R.id.location_block,
                    ClickActions.pendingIntent(ctx, ClickArea.HEADER, ClickAction(ActionType.SETTINGS)),
                )
            } else bind(R.id.location_block, ClickArea.HEADER)
            // forecast days: every tile is its own tap area, see applyForecast()
            bind(R.id.hot_left_edge, ClickArea.BOTTOM_LEFT)
            bind(R.id.hot_right_edge, ClickArea.BOTTOM_RIGHT)
        } else {
            bind(R.id.date, ClickArea.HEADER)
        }
    }

    // ------------------------------------------------------------------ helpers

    fun formatTemp(t: Double): String = "${t.roundToInt()}°"

    /** The widget's main picture for [now]: current conditions, moon instead of sun after sunset. */
    @androidx.annotation.DrawableRes
    fun weatherPicture(snap: WeatherSnapshot, now: Instant): Int =
        WeatherCodes.wideIcon(snap.conditionsAt(now).second, snap.isDaylight(now))

    fun isStale(s: WidgetSettings, snap: WeatherSnapshot, now: Instant): Boolean {
        val limit = max(3 * 60L, 3L * s.updateIntervalMin) * 60_000L
        return now.toEpochMilli() - snap.fetchedAtMillis > limit
    }

    private fun dp(ctx: Context, v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics).roundToInt()
}
