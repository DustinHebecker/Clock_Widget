// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock

import android.app.AlarmManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.SizeF
import io.github.hebecked.weatherclock.data.WeatherSnapshot
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import io.github.hebecked.weatherclock.data.BackgroundStyle
import io.github.hebecked.weatherclock.data.ThemePreset
import io.github.hebecked.weatherclock.data.WidgetSettings
import io.github.hebecked.weatherclock.data.colors
import io.github.hebecked.weatherclock.widget.RenderState
import io.github.hebecked.weatherclock.widget.WidgetRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Inflates the real RemoteViews (as a launcher would) for many sizes and settings. This catches
 * non-remotable method calls, missing views and layout overflows; it also writes PNG previews.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h914dp-xxhdpi")
class WidgetRendererTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val snap = TestData.berlinSnapshot()
    private val evening = TestData.at(snap, snap.forecast.daily.first().sunset!!.plusHours(2))
    private val alarm = AlarmManager.AlarmClockInfo(evening.toEpochMilli() + 10 * 3600_000L, null)
    private val state = RenderState(
        snapshot = snap, now = evening, batteryPercent = 87, nextAlarm = alarm,
        zone = ZoneId.of("Europe/Berlin"), locale = Locale.GERMANY,
    )

    private val sizes = listOf(
        SizeF(320f, 180f), // 4x2 (default)
        SizeF(380f, 200f), // 5x2
        SizeF(250f, 150f), // 3x2 narrow
        SizeF(320f, 75f),  // 4x1 compact
        SizeF(400f, 320f), // 4x3+
        SizeF(180f, 60f),  // smallest
        SizeF(420f, 160f), // flat 5x2 / landscape -> no forecast row
    )

    private val originalZone: java.util.TimeZone = java.util.TimeZone.getDefault()

    @org.junit.After
    fun restoreDefaultZone() = java.util.TimeZone.setDefault(originalZone)

    private fun inflate(s: WidgetSettings, size: SizeF, st: RenderState = state): View {
        val rv = WidgetRenderer.buildForSize(ctx, s, st, size)
        val parent = FrameLayout(ctx)
        val view = rv.apply(ctx, parent)
        val density = ctx.resources.displayMetrics.density
        val w = (size.width * density).roundToInt()
        val h = (size.height * density).roundToInt()
        parent.addView(view, FrameLayout.LayoutParams(w, h))
        parent.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        parent.layout(0, 0, w, h)
        return view
    }

    private fun topIn(view: View, root: View): Int {
        var y = 0
        var cur: View = view
        while (cur !== root) {
            y += cur.top
            cur = cur.parent as View
        }
        return y
    }

    private fun leftIn(view: View, root: View): Int {
        var x = 0
        var cur: View = view
        while (cur !== root) {
            x += cur.left
            cur = cur.parent as View
        }
        return x
    }

    private fun texts(v: View): List<String> = when (v) {
        is TextView -> listOf(v.text.toString())
        is ViewGroup -> (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        else -> emptyList()
    }

    @Test
    fun allPresetsAndSizesInflate() {
        for (preset in ThemePreset.entries) {
            val c = preset.colors()
            val s = if (c == null) WidgetSettings(preset = preset) else WidgetSettings(
                preset = preset, cardColor = c.card, digitColor = c.digit, textColor = c.text,
                backgroundColor = c.background, backgroundOpacity = c.bgOpacity, cardOpacity = c.cardOpacity, backgroundStyle = c.style,
            )
            for (size in sizes) inflate(s, size)
        }
        for (style in BackgroundStyle.entries) inflate(WidgetSettings(backgroundStyle = style), sizes[0])
        for (style in io.github.hebecked.weatherclock.data.DateStyle.entries) for (size in sizes) inflate(WidgetSettings(dateStyle = style), size)
        for (mode in io.github.hebecked.weatherclock.data.TimeZoneMode.entries) inflate(WidgetSettings(timeZoneMode = mode, customZone = "America/New_York"), sizes[0])
        inflate(WidgetSettings(timeZoneMode = io.github.hebecked.weatherclock.data.TimeZoneMode.CUSTOM, customZone = "Not/AZone"), sizes[0])
        for (scale in listOf(0.6f, 1.6f)) for (size in sizes) inflate(WidgetSettings(fontScale = scale, use24h = false, showWeekNumber = true, showBattery = true), size)
    }

    @Test
    fun fullLayoutShowsWeatherForecastAndExtras() {
        val v = inflate(WidgetSettings(showWeekNumber = true, showBattery = true), sizes[0])
        val all = texts(v)
        assertTrue(all.toString(), all.contains("Berlin"))
        val temp = WidgetRenderer.formatTemp(snap.conditionsAt(evening).first)
        assertTrue(all.toString(), all.contains(temp))
        assertTrue(all.toString(), all.any { Regex("(KW |W)\\d+").matches(it) })
        assertTrue(all.toString(), all.contains("87%"))
        val forecast = v.findViewById<ViewGroup>(R.id.forecast_container)
        // default: 5 days over the full width (no corner icons any more)
        assertEquals(5, forecast.childCount)
        assertEquals(View.VISIBLE, v.findViewById<View>(R.id.alarm_block).visibility)
        assertEquals(View.VISIBLE, v.findViewById<View>(R.id.moon).visibility)
        // clickable hotspots
        for (id in intArrayOf(R.id.card_hours, R.id.card_minutes, R.id.weather_icon, R.id.temp_block, R.id.hot_left_edge, R.id.hot_right_edge,
            R.id.date_block, R.id.location_block)) {
            assertTrue("clickable $id", v.findViewById<View>(id).hasOnClickListeners())
        }
        // every forecast day is its own tap area
        for (i in 0 until forecast.childCount) assertTrue("day tile $i clickable", forecast.getChildAt(i).hasOnClickListeners())
        // texts must not be clipped horizontally at the default size
        for (id in intArrayOf(R.id.clock_hours, R.id.clock_minutes, R.id.temperature)) {
            val tv = v.findViewById<TextView>(id)
            assertTrue("$id has ${tv.lineCount} lines", tv.lineCount <= 1)
        }
    }

    @Test
    fun flatLayoutDropsForecastAndUsesPlatformCorners() {
        assertEquals(View.VISIBLE, inflate(WidgetSettings(), sizes[0]).findViewById<View>(R.id.bottom_row).visibility)
        for (size in listOf(sizes[0], sizes[6])) cornersOnPlatformEdge(inflate(WidgetSettings(), size))
        val v = inflate(WidgetSettings(), sizes[6])
        assertEquals(View.GONE, v.findViewById<View>(R.id.bottom_row).visibility)
        assertFalse(WidgetRenderer.showsForecastRow(WidgetSettings(), sizes[6]))
        assertTrue(WidgetRenderer.showsForecastRow(WidgetSettings(), sizes[0]))
        assertFalse(WidgetRenderer.showsForecastRow(WidgetSettings(showForecast = false), sizes[0]))
        assertEquals(View.GONE, inflate(WidgetSettings(showForecast = false), sizes[0]).findViewById<View>(R.id.bottom_row).visibility)
    }

    private fun cornersOnPlatformEdge(v: View) {
        for (id in intArrayOf(R.id.hot_left_edge, R.id.hot_right_edge)) {
            val hot = v.findViewById<View>(id)
            assertEquals(View.VISIBLE, hot.visibility)
            assertTrue(hot.hasOnClickListeners())
            assertTrue("hotspot $id too small: ${hot.width}x${hot.height}", hot.width > 0 && hot.height > 0)
        }
        // hotspots must not cover the clock cards (they lie in the platform's front edge below them)
        val card = v.findViewById<View>(R.id.card_hours)
        val hot = v.findViewById<View>(R.id.hot_left_edge)
        val cardBottom = topIn(card, v) + card.height
        val hotTop = topIn(hot, v)
        assertTrue("card bottom $cardBottom <= hotspot top $hotTop", cardBottom <= hotTop + 1)
        assertTrue("hotspot inside widget", hotTop + hot.height <= v.height)
    }

    @Test
    fun clockAndWeatherShareTheWidthHalfAndHalf() {
        val probe = listOf(sizes[0], sizes[1], sizes[2], sizes[4], sizes[6], SizeF(320f, 110f), SizeF(300f, 300f),
            SizeF(400f, 100f), SizeF(400f, 110f), SizeF(500f, 110f), SizeF(600f, 140f), SizeF(700f, 150f), SizeF(700f, 500f),
            SizeF(320f, 100f), SizeF(360f, 110f))
        // alarm: none / 24 h / 12 h (longest label on the minute card)
        for (size in probe) for (alarmMode in listOf("none", "24h", "12h")) for (scale in listOf(0.6f, 1.0f, 1.6f)) {
            val tag = "size $size alarm $alarmMode scale $scale"
            val st = state.copy(nextAlarm = if (alarmMode != "none") alarm else null)
            val s = WidgetSettings(fontScale = scale, use24h = alarmMode != "12h")
            val v = inflate(s, size, st)
            val g = WidgetRenderer.fullGeometry(s, size)
            val icon = v.findViewById<View>(R.id.weather_icon)
            val card = v.findViewById<View>(R.id.card_hours)
            val minutes = v.findViewById<View>(R.id.card_minutes)
            val temp = v.findViewById<View>(R.id.temp_block)
            val topRow = v.findViewById<ViewGroup>(R.id.top_row)
            val stage = v.findViewById<View>(R.id.stage)
            val half = stage.width / 2f
            val mid = leftIn(stage, v) + half
            // cards: never narrow towers, never flat slabs
            val aspect = card.width.toFloat() / card.height
            assertTrue("$tag: card aspect $aspect", aspect in 0.95f..1.67f)
            // the clock fills the left half (no big gap before the middle) ...
            val cardsRight = leftIn(minutes, v) + minutes.width
            val cardsW = cardsRight - leftIn(card, v)
            assertTrue("$tag: cards stay in the left half ($cardsRight > $mid)", cardsRight <= mid + 1)
            assertTrue("$tag: cards fill the left half ($cardsW of $half)", cardsW >= half * 0.80f)
            // ... and the wide 3:2 scene (plus the temperature beside it on flat widgets) the right half
            assertEquals("$tag: wide scene", 1.5f, icon.width.toFloat() / icon.height, 0.05f)
            assertTrue("$tag: scene in the right half", leftIn(icon, v) >= mid - 1)
            val used = icon.width + if (g.beside) temp.width else 0
            // just below the "beside" threshold the height limits the 3:2 scene (temperature below it)
            val minFill = if (g.hasForecast || g.beside) 0.90f else 0.84f
            assertTrue("$tag: right half filled ($used of $half)", used >= half * minFill)
            assertTrue("$tag: scene inside the stage", topIn(icon, v) >= topIn(stage, v) &&
                topIn(icon, v) + icon.height <= topIn(stage, v) + stage.height + 1)
            if (g.beside) {
                assertTrue("$tag: temp right of the scene", leftIn(temp, v) >= leftIn(icon, v) + icon.width - 1)
            } else {
                // temperature below the clouds (precipitation may fall behind it)
                assertTrue("$tag: temp below clouds", topIn(temp, v) >= topIn(icon, v) + icon.height * 0.6f)
            }
            // next alarm in the lower part of the minute card, completely on the card
            val alarmView = v.findViewById<View>(R.id.alarm_block)
            if (alarmView.visibility == View.VISIBLE) {
                assertTrue("$tag: alarm on the minute card", leftIn(alarmView, v) >= leftIn(minutes, v) &&
                    leftIn(alarmView, v) + alarmView.width <= leftIn(minutes, v) + minutes.width &&
                    topIn(alarmView, v) >= topIn(minutes, v) + minutes.height * 0.6f &&
                    topIn(alarmView, v) + alarmView.height <= topIn(minutes, v) + minutes.height)
            }
            assertTrue("$tag: temp inside", topIn(temp, v) + temp.height <= v.height &&
                leftIn(temp, v) + temp.width <= v.width)
            // top texts stay in the left half
            assertTrue("$tag: top row in the left half", leftIn(topRow, v) + topRow.width - topRow.paddingEnd <= mid + 1)
            for (id in intArrayOf(R.id.temperature, R.id.location, R.id.date)) {
                assertTrue("$tag: $id one line", v.findViewById<TextView>(id).lineCount <= 1)
            }
        }
    }

    /** Lowest row (relative to the view) holding a solid glyph pixel; the soft text shadow does not count. */
    private fun lowestInkRow(view: View): Int {
        val bmp = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bmp))
        for (y in bmp.height - 1 downTo 0) for (x in 0 until bmp.width) {
            if (android.graphics.Color.alpha(bmp.getPixel(x, y)) > 160) return y
        }
        return -1
    }

    private fun highestInkRow(view: View): Int {
        val bmp = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bmp))
        for (y in 0 until bmp.height) for (x in 0 until bmp.width) {
            if (android.graphics.Color.alpha(bmp.getPixel(x, y)) > 160) return y
        }
        return bmp.height
    }

    @Test
    fun cardLabelsNeverCoverTheDigits() {
        // next alarm (minute card, bottom right) and moon (hour card, bottom left) stay below the digits,
        // and the alarm text is never cut: shorter text ("06:30") or none on very small cards
        val probe = listOf(SizeF(110f, 100f), SizeF(140f, 120f), SizeF(180f, 100f), SizeF(220f, 150f), SizeF(250f, 150f),
            sizes[0], SizeF(320f, 180f), SizeF(400f, 100f), SizeF(700f, 150f), SizeF(700f, 500f), SizeF(800f, 350f))
        // moon on (default) / off (alarm alone sizes the digits) / off with a Korean weekday (taller line)
        val configs = listOf(true to Locale.GERMANY, false to Locale.GERMANY, false to Locale.KOREA)
        var shown = 0
        for (size in probe) for (scale in listOf(0.6f, 1.0f, 1.3f, 1.6f)) for (h24 in listOf(true, false)) for ((moonOn, locale) in configs) {
            val v = inflate(WidgetSettings(fontScale = scale, use24h = h24, showMoonPhase = moonOn), size,
                state.copy(nextAlarm = alarm, locale = locale))
            if (v.findViewById<View>(R.id.card_minutes) == null) continue   // compact layout
            val tag = "size $size scale $scale 24h $h24 moon $moonOn $locale"
            val block = v.findViewById<View>(R.id.alarm_block)
            val minutes = v.findViewById<View>(R.id.clock_minutes)
            if (block.visibility == View.VISIBLE) {
                shown++
                val ink = topIn(minutes, v) + lowestInkRow(minutes)
                assertTrue("$tag: digits (to $ink) above the alarm (from ${topIn(block, v)})", ink < topIn(block, v))
                val tv = v.findViewById<TextView>(R.id.alarm_text)
                val w = tv.width
                val natural = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                tv.measure(natural, natural)
                assertTrue("$tag: alarm '${tv.text}' width $w < natural ${tv.measuredWidth}", w >= tv.measuredWidth - 1)
            }
            val moon = v.findViewById<View>(R.id.moon)
            if (moon.visibility == View.VISIBLE) {
                val hours = v.findViewById<View>(R.id.clock_hours)
                val ink = topIn(hours, v) + lowestInkRow(hours)
                assertTrue("$tag: digits (to $ink) above the moon (from ${topIn(moon, v)})", ink < topIn(moon, v))
            }
            val ampm = v.findViewById<View>(R.id.ampm)
            if (!h24 && (block.visibility == View.VISIBLE || moon.visibility == View.VISIBLE)) {
                assertEquals("$tag: 12 h shows AM/PM before moon or alarm", View.VISIBLE, ampm.visibility)
            }
            if (ampm.visibility == View.VISIBLE) {
                val hours = v.findViewById<View>(R.id.clock_hours)
                val top = topIn(hours, v) + highestInkRow(hours)
                assertTrue("$tag: digits (from $top) below AM/PM (to ${topIn(ampm, v) + ampm.height})", top >= topIn(ampm, v) + ampm.height)
            }
        }
        assertTrue("alarm shown on the usual sizes ($shown)", shown >= 90)
    }

    @Test
    fun temperatureTextsKeepTheirNaturalWidthInFrost() {
        // worst case for the width: three-character temperatures with minus signs
        val frost = state.copy(snapshot = snap.copy(forecast = snap.forecast.copy(
            current = snap.forecast.current.copy(temperature = -12.0),
            hourly = snap.forecast.hourly.map { it.copy(temperature = -12.0) },
            daily = snap.forecast.daily.map { it.copy(tempMax = -10.0, tempMin = -18.0) },
        )))
        val probe = listOf(sizes[0], sizes[2], sizes[6], SizeF(310f, 100f), SizeF(330f, 105f), SizeF(360f, 110f),
            SizeF(400f, 100f), SizeF(420f, 120f), SizeF(500f, 110f), SizeF(600f, 140f), SizeF(700f, 150f))
        for (size in probe) for (scale in listOf(1.0f, 1.6f)) for (withAlarm in listOf(true, false)) for (h24 in listOf(true, false)) {
            if (!withAlarm && !h24) continue
            val v = inflate(WidgetSettings(fontScale = scale, use24h = h24), size, frost.copy(nextAlarm = if (withAlarm) alarm else null))
            for (id in intArrayOf(R.id.temperature, R.id.high_low, R.id.alarm_text)) {
                val tv = v.findViewById<TextView>(id) ?: continue
                if (!tv.isShown || tv.text.isNullOrEmpty()) continue
                val natural = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                val w = tv.width
                val h = tv.height
                tv.measure(natural, natural)
                val label = "size $size scale $scale alarm $withAlarm 24h $h24 id ${ctx.resources.getResourceEntryName(id)} '${tv.text}'"
                assertTrue("$label: width $w < natural ${tv.measuredWidth}", w >= tv.measuredWidth - 1)
                assertTrue("$label: height $h < natural ${tv.measuredHeight}", h >= tv.measuredHeight - 1)
            }
        }
    }

    @Test
    fun forecastTileOpensItsDayInTheWeatherDetails() {
        val v = inflate(WidgetSettings(), sizes[0])
        val forecast = v.findViewById<ViewGroup>(R.id.forecast_container)
        val today = snap.localNow(evening).toLocalDate()
        for (i in 0 until 2) {
            forecast.getChildAt(i).performClick()
            val started = org.robolectric.Shadows.shadowOf(ctx as android.app.Application).nextStartedActivity
            assertNotNull("tile $i starts an activity", started)
            assertEquals(io.github.hebecked.weatherclock.ui.WeatherDetailActivity::class.java.name, started.component?.className)
            assertEquals(today.plusDays(i + 1L).toEpochDay(),
                started.getLongExtra(io.github.hebecked.weatherclock.ui.WeatherDetailActivity.EXTRA_DAY, -1))
        }
        // a forecast day can also get another widget function
        val linked = WidgetSettings(actions = WidgetSettings.DEFAULT_ACTIONS +
            (io.github.hebecked.weatherclock.data.ClickArea.DAY_1 to io.github.hebecked.weatherclock.data.ClickAction(
                io.github.hebecked.weatherclock.data.ActionType.SETTINGS)))
        inflate(linked, sizes[0]).findViewById<ViewGroup>(R.id.forecast_container).getChildAt(0).performClick()
        val started = org.robolectric.Shadows.shadowOf(ctx as android.app.Application).nextStartedActivity
        assertEquals(io.github.hebecked.weatherclock.ui.SettingsActivity::class.java.name, started.component?.className)
    }

    @Test
    fun platformIsOneBodyWithoutNotches() {
        // the outline of base and shade must not leave transparent gaps where top and front face meet
        fun render(res: Int): android.graphics.Bitmap {
            val iv = android.widget.ImageView(ctx)
            iv.setImageResource(res)
            iv.scaleType = android.widget.ImageView.ScaleType.FIT_XY
            iv.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(120, View.MeasureSpec.EXACTLY))
            iv.layout(0, 0, 400, 120)
            return android.graphics.Bitmap.createBitmap(400, 120, android.graphics.Bitmap.Config.ARGB_8888).also { iv.draw(android.graphics.Canvas(it)) }
        }
        val base = render(R.drawable.shelf_base)
        // from the edge between the faces (y = 47/60) down to the rounded bottom corners the body
        // reaches (almost) to the outer side: the rounded side edge must not open a notch there
        for (y in 95..108) for (x in intArrayOf(3, 396)) {
            assertTrue("x=$x y=$y transparent", android.graphics.Color.alpha(base.getPixel(x, y)) > 200)
        }
        // the shade covers the same outline (apart from antialiasing along the sloped sides)
        val shade = render(R.drawable.shelf_shade)
        for (y in 0 until 120) for (x in 0 until 400 step 3) {
            if (android.graphics.Color.alpha(base.getPixel(x, y)) == 0) {
                val a = android.graphics.Color.alpha(shade.getPixel(x, y))
                assertTrue("shade outside the body at $x,$y (alpha $a)", a <= 16)
            }
        }
    }

    @Test
    fun alarmsOfOtherAppsAreFilteredOut() {
        val am = ctx.getSystemService(AlarmManager::class.java)
        // an "alarm clock" registered by a non-clock app (here: this app, like a reminder app would)
        val reminder = android.app.PendingIntent.getActivity(ctx, 7, android.content.Intent(ctx,
            io.github.hebecked.weatherclock.ui.SettingsActivity::class.java), android.app.PendingIntent.FLAG_IMMUTABLE)
        val info = AlarmManager.AlarmClockInfo(System.currentTimeMillis() + 3_600_000L, reminder)
        am.setAlarmClock(info, reminder)
        assertFalse(io.github.hebecked.weatherclock.system.AlarmSource.isFromClockApp(ctx, info))
        assertNull(io.github.hebecked.weatherclock.system.AlarmSource.nextAlarm(ctx, clockAppsOnly = true))
        assertNotNull(io.github.hebecked.weatherclock.system.AlarmSource.nextAlarm(ctx, clockAppsOnly = false))
        // unknown origin: shown (we cannot tell)
        assertTrue(io.github.hebecked.weatherclock.system.AlarmSource.isFromClockApp(ctx, AlarmManager.AlarmClockInfo(1L, null)))
        am.cancel(reminder)
    }

    @Test
    fun textShadowsAreNeverClippedIntoBoxes() {
        // a parent that clips its children cuts the text halo off at the TextView's bounds,
        // which shows up as a hard-edged dark box behind the text on light wallpapers
        for (size in listOf(sizes[0], sizes[3])) {
            val v = inflate(WidgetSettings(), size)
            fun check(view: View) {
                if (view is TextView && view.visibility == View.VISIBLE && view.shadowRadius > 0f) {
                    var p = view.parent
                    while (p is ViewGroup) {
                        assertFalse("${ctx.resources.getResourceEntryName(view.id)}: parent clips children", p.clipChildren)
                        if (p === v) break
                        p = p.parent
                    }
                }
                if (view is ViewGroup) for (i in 0 until view.childCount) check(view.getChildAt(i))
            }
            check(v)
        }
    }

    @Test
    fun cardShadeKeepsTheCardColor() {
        // regression: an oversized gradient layer once darkened the whole card by ~28 %
        val iv = android.widget.ImageView(ctx)
        iv.setImageResource(R.drawable.card_shade)
        iv.scaleType = android.widget.ImageView.ScaleType.FIT_XY
        val spec = View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.EXACTLY)
        iv.measure(spec, spec)
        iv.layout(0, 0, 200, 200)
        val bm = android.graphics.Bitmap.createBitmap(200, 200, android.graphics.Bitmap.Config.ARGB_8888)
        iv.draw(android.graphics.Canvas(bm))
        val top = bm.getPixel(100, 30)
        assertTrue("upper leaf is lightened", android.graphics.Color.red(top) > 200 && android.graphics.Color.alpha(top) >= 0x20)
        for (y in intArrayOf(30, 80, 130, 180)) {
            val c = bm.getPixel(100, y)
            val darkening = if (android.graphics.Color.red(c) < 128) android.graphics.Color.alpha(c) else 0
            assertTrue("y=$y darkens by $darkening", darkening <= 0x30)
        }
    }

    @Test
    fun forecastDaysSitOnContrastingTiles() {
        val light = inflate(WidgetSettings(), sizes[0]).findViewById<ViewGroup>(R.id.forecast_container)
        val dark = inflate(WidgetSettings(textColor = 0xFF202124.toInt()), sizes[0]).findViewById<ViewGroup>(R.id.forecast_container)
        fun tileColor(g: ViewGroup) = (g.getChildAt(0).background as android.graphics.drawable.GradientDrawable).color!!.defaultColor
        // light text on a dark tile, dark text on a light tile
        assertTrue(android.graphics.Color.luminance(tileColor(light)) < 0.2f)
        assertTrue(android.graphics.Color.luminance(tileColor(dark)) > 0.6f)
        // mid-tone text colors keep the better-contrasting (dark) tile
        for (c in intArrayOf(0xFF2196F3.toInt(), 0xFFFF5722.toInt(), 0xFF4CAF50.toInt(), 0xFF9E9E9E.toInt())) {
            val g = inflate(WidgetSettings(textColor = c), sizes[0]).findViewById<ViewGroup>(R.id.forecast_container)
            assertTrue("text ${Integer.toHexString(c)}", android.graphics.Color.luminance(tileColor(g)) < 0.2f)
        }
        // the tiles are separate: a gap between neighbours
        val a = light.getChildAt(0)
        val b = light.getChildAt(1)
        assertTrue("gap between tiles", leftIn(b, light) - (leftIn(a, light) + a.width) >= 2)
    }

    @Test
    fun textsKeepTheirNaturalHeightAtAllFontScales() {
        val probe = sizes + listOf(SizeF(250f, 150f), SizeF(700f, 100f), SizeF(700f, 500f), SizeF(110f, 50f), SizeF(250f, 75f))
        val cold = state.copy(snapshot = snap.copy(forecast = snap.forecast.copy(
            current = snap.forecast.current.copy(temperature = -12.0),
            hourly = snap.forecast.hourly.map { it.copy(temperature = -12.0) },
        )))
        for (scale in listOf(0.6f, 1.0f, 1.1f, 1.3f, 1.6f)) for (size in probe) {
            val v = inflate(WidgetSettings(fontScale = scale), size, cold)
            for (id in intArrayOf(R.id.location, R.id.condition, R.id.date, R.id.temperature, R.id.high_low)) {
                val tv = v.findViewById<TextView>(id) ?: continue
                if (tv.visibility != View.VISIBLE || tv.text.isNullOrEmpty()) continue
                val natural = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                tv.measure(natural, natural)
                val label = "scale $scale size $size id ${ctx.resources.getResourceEntryName(id)}"
                assertTrue("$label: height ${tv.height} < natural ${tv.measuredHeight}", tv.height >= tv.measuredHeight - 1)
                assertTrue("$label: ${tv.lineCount} lines", tv.lineCount <= (if (id == R.id.high_low) 2 else 1))
            }
        }
    }

    @Test
    fun foreignTimeZoneShowsBadge() {
        val ny = WidgetSettings(timeZoneMode = io.github.hebecked.weatherclock.data.TimeZoneMode.CUSTOM, customZone = "America/New_York")
        assertEquals("America/New_York", WidgetRenderer.displayZoneId(ny, snap))
        val v = inflate(ny, sizes[0])
        assertEquals(View.VISIBLE, v.findViewById<View>(R.id.zone_badge).visibility)
        val local = inflate(WidgetSettings(), sizes[0])
        assertEquals(View.GONE, local.findViewById<View>(R.id.zone_badge).visibility)
        val weather = WidgetSettings(timeZoneMode = io.github.hebecked.weatherclock.data.TimeZoneMode.WEATHER_LOCATION)
        assertEquals("Europe/Berlin", WidgetRenderer.displayZoneId(weather, snap))
    }

    @Test
    fun nightShowsMoonIcon() {
        // clear sky all day: sun at noon, moon after sunset
        val clear = snap.copy(forecast = snap.forecast.copy(
            current = snap.forecast.current.copy(weatherCode = 0),
            hourly = snap.forecast.hourly.map { it.copy(weatherCode = 0) },
        ))
        val noon = TestData.at(clear, clear.forecast.daily.first().date.atTime(12, 0))
        assertEquals(R.drawable.wxw_clear_day, WidgetRenderer.weatherPicture(clear, noon))
        assertEquals(R.drawable.wxw_clear_night, WidgetRenderer.weatherPicture(clear, evening))
        val v = inflate(WidgetSettings(), sizes[0], state.copy(snapshot = clear))
        assertNotNull(v.findViewById<android.widget.ImageView>(R.id.weather_icon).drawable)
    }

    @Test
    fun compactLayoutHasNoForecast() {
        val v = inflate(WidgetSettings(), sizes[3])
        assertEquals(null, v.findViewById<View>(R.id.forecast_container))
        assertTrue(v.findViewById<View>(R.id.card_hours).hasOnClickListeners())
    }

    @Test
    fun noDataShowsPlaceholders() {
        val v = inflate(WidgetSettings(), sizes[0], state.copy(snapshot = null, needsLocation = true))
        val all = texts(v)
        assertTrue(all.toString(), all.contains(ctx.getString(R.string.tap_to_set_location)))
        assertTrue(all.contains(ctx.getString(R.string.temp_placeholder)))
    }

    @Test
    fun responsiveRemoteViewsForTwoSizes() {
        val rv = WidgetRenderer.build(ctx, WidgetSettings(), state, listOf(SizeF(300f, 190f), SizeF(420f, 110f)))
        assertNotNull(rv)
        val single = WidgetRenderer.build(ctx, WidgetSettings(), state, emptyList())
        assertNotNull(single.apply(ctx, FrameLayout(ctx)))
    }

    /** Renders previews to app/build/previews (inspected manually / used as store-like screenshots). */
    @Test
    fun renderPreviews() {
        // Show a nice time (10:08 local) instead of the test clock's 1970 epoch.
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Europe/Berlin"))
        android.os.SystemClock.setCurrentTimeMillis(TestData.at(snap, snap.forecast.daily.first().date.atTime(10, 8)).toEpochMilli())
        val out = File("build/previews").apply { mkdirs() }
        val variants = mapOf(
            "classic_4x2" to (WidgetSettings() to sizes[0]),
            "classic_5x2" to (WidgetSettings(showWeekNumber = true, showBattery = true) to sizes[1]),
            "dark_4x2" to (ThemePreset.DARK.colors()!!.let { c ->
                WidgetSettings(preset = ThemePreset.DARK, cardColor = c.card, digitColor = c.digit, textColor = c.text,
                    backgroundColor = c.background, backgroundOpacity = c.bgOpacity, cardOpacity = c.cardOpacity, backgroundStyle = c.style)
            } to sizes[0]),
            "light_4x2" to (ThemePreset.LIGHT.colors()!!.let { c ->
                WidgetSettings(preset = ThemePreset.LIGHT, cardColor = c.card, digitColor = c.digit, textColor = c.text,
                    backgroundColor = c.background, backgroundOpacity = c.bgOpacity, cardOpacity = c.cardOpacity, backgroundStyle = c.style)
            } to sizes[0]),
            "compact_4x1" to (WidgetSettings() to sizes[3]),
            "large_4x3" to (WidgetSettings(forecastDays = 5) to sizes[4]),
            "flat_5x2" to (WidgetSettings(showWeekNumber = true) to sizes[6]),
        )
        for ((name, pair) in variants) {
            val (s, size) = pair
            val day = state.copy(now = TestData.at(snap, snap.forecast.current.time!!))
            val v = inflate(s, size, day)
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            // wallpaper-like gradient behind the widget
            val paint = android.graphics.Paint().apply {
                shader = android.graphics.LinearGradient(0f, 0f, 0f, bmp.height.toFloat(),
                    Color.rgb(62, 109, 156), Color.rgb(91, 138, 78), android.graphics.Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat(), paint)
            v.draw(canvas)
            File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    /** Transparent renders of several weather situations, for composing showcase images (build/showcase). */
    @Test
    fun renderShowcase() {
        // writes the README/preview images; only with ./gradlew testDebugUnitTest -Pshowcase
        org.junit.Assume.assumeTrue(System.getProperty("showcase") == "true")
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Europe/Berlin"))
        val out = File("build/showcase").apply { mkdirs() }
        val date = snap.forecast.daily.first().date
        fun weather(code: Int, temp: Double) = snap.copy(forecast = snap.forecast.copy(
            current = snap.forecast.current.copy(weatherCode = code, temperature = temp),
            hourly = snap.forecast.hourly.map { it.copy(weatherCode = code, temperature = temp) },
        ))
        fun preset(p: ThemePreset) = p.colors()!!.let { c ->
            WidgetSettings(preset = p, cardColor = c.card, digitColor = c.digit, textColor = c.text,
                backgroundColor = c.background, backgroundOpacity = c.bgOpacity, cardOpacity = c.cardOpacity, backgroundStyle = c.style)
        }
        val dark = preset(ThemePreset.DARK)
        data class V(val s: WidgetSettings, val size: SizeF, val snap: WeatherSnapshot, val h: Int, val m: Int, val alarm: Boolean)
        // chronological: Robolectric's clock cannot be set backwards
        val variants = linkedMapOf(
            "compact_fog" to V(WidgetSettings(), sizes[3], weather(45, 1.0), 8, 15, false),
            "snow_day" to V(WidgetSettings(), sizes[0], weather(73, -3.0), 9, 30, true),
            "flat_clear_day" to V(WidgetSettings(), sizes[6], weather(1, 6.0), 11, 41, false),
            "wide_rain" to V(WidgetSettings(), SizeF(600f, 140f), snap, 11, 52, true),
            "low_partly" to V(WidgetSettings(), SizeF(320f, 110f), weather(2, 4.0), 11, 58, false),
            "rain_day" to V(WidgetSettings(), sizes[0], snap, 12, 9, false),
            "partly_day" to V(WidgetSettings(), sizes[0], weather(2, 4.0), 13, 25, false),
            "big_font_alarm" to V(WidgetSettings(fontScale = 1.3f), SizeF(320f, 180f), weather(2, 4.0), 13, 38, true),
            "small_alarm_12h" to V(WidgetSettings(use24h = false), SizeF(180f, 110f), weather(2, 4.0), 13, 44, true),
            "thunder_dark" to V(dark, sizes[0], weather(95, 14.0), 14, 2, false),
            "showers_graphite" to V(preset(ThemePreset.GRAPHITE), sizes[0], weather(80, 8.0), 16, 10, false),
            "clear_night" to V(WidgetSettings(), sizes[0], weather(0, -1.0), 21, 47, true),
        )
        for ((name, v) in variants) {
            val now = TestData.at(v.snap, date.atTime(v.h, v.m))
            android.os.SystemClock.setCurrentTimeMillis(now.toEpochMilli())
            val fresh = v.snap.copy(fetchedAtMillis = now.toEpochMilli() - 15 * 60_000L)
            val st = state.copy(snapshot = fresh, now = now, nextAlarm = if (v.alarm) alarm else null)
            val view = inflate(v.s, v.size, st)
            val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bmp))
            File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
