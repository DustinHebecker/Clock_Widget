// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

package io.github.hebecked.weatherclock.ui

import android.content.ComponentName
import android.content.Intent
import android.graphics.Color as AColor
import android.util.SizeF
import android.widget.FrameLayout
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import io.github.hebecked.weatherclock.R
import io.github.hebecked.weatherclock.data.ActionType
import io.github.hebecked.weatherclock.data.ClickAction
import io.github.hebecked.weatherclock.data.WidgetSettings
import io.github.hebecked.weatherclock.widget.WidgetRenderer
import io.github.hebecked.weatherclock.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Live preview: renders the real RemoteViews (same code as the home-screen widget). */
@Composable
fun WidgetPreview(s: WidgetSettings, version: Int) {
    val ctx = LocalContext.current
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(200.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF3E6D9C), Color(0xFF7FA7C9), Color(0xFF5B8A4E)))),
        contentAlignment = Alignment.Center,
    ) {
        val w = (maxWidth.value - 16f).coerceAtMost(420f)
        val h = 184f
        AndroidView(
            factory = { FrameLayout(it) },
            modifier = Modifier.size(w.dp, h.dp),
            update = { frame ->
                val state = WidgetUpdater.currentState(ctx, s)
                val rv = WidgetRenderer.buildForSize(ctx, s, state, SizeF(w, h))
                frame.removeAllViews()
                runCatching { frame.addView(rv.apply(ctx, frame)) }
                frame.tag = version
            },
        )
    }
}

@Composable
fun ColorButton(label: String, color: Int, enabled: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Box(
            Modifier.size(22.dp).clip(CircleShape).background(Color(color))
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
        )
        Text(label, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

private val SWATCHES = listOf(
    0xFFFFFFFF, 0xFFEDEDED, 0xFFBDBDBD, 0xFF757575, 0xFF424242, 0xFF1E1E1E, 0xFF000000,
    0xFFF44336, 0xFFFF9800, 0xFFFFEB3B, 0xFF8BC34A, 0xFF4CAF50, 0xFF009688, 0xFF00BCD4,
    0xFF2196F3, 0xFF3F51B5, 0xFF673AB7, 0xFF9C27B0, 0xFFE91E63, 0xFF795548, 0xFF2A2F36,
).map { it.toInt() }

/** HSV color picker with swatches and hex input. */
@Composable
fun ColorPickerDialog(title: String, initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val hsv0 = remember { FloatArray(3).also { AColor.colorToHSV(initial, it) } }
    var h by remember { mutableFloatStateOf(hsv0[0]) }
    var sat by remember { mutableFloatStateOf(hsv0[1]) }
    var v by remember { mutableFloatStateOf(hsv0[2]) }
    var hex by remember { mutableStateOf("%06X".format(initial and 0xFFFFFF)) }
    val color = AColor.HSVToColor(floatArrayOf(h, sat, v))
    fun setColor(c: Int) {
        val t = FloatArray(3); AColor.colorToHSV(c, t)
        h = t[0]; sat = t[1]; v = t[2]
        hex = "%06X".format(c and 0xFFFFFF)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(10.dp)).background(Color(color)))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SWATCHES.forEach { c ->
                        Box(
                            Modifier.size(28.dp).clip(CircleShape).background(Color(c))
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable { setColor(c) },
                        )
                    }
                }
                Text(stringResource(R.string.hue))
                Box(
                    Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(
                        Brush.horizontalGradient((0..6).map { Color(AColor.HSVToColor(floatArrayOf(it * 60f, 1f, 1f))) }),
                    ),
                )
                Slider(value = h, onValueChange = { h = it; hex = "%06X".format(AColor.HSVToColor(floatArrayOf(h, sat, v)) and 0xFFFFFF) }, valueRange = 0f..360f)
                Text(stringResource(R.string.saturation))
                Slider(value = sat, onValueChange = { sat = it; hex = "%06X".format(AColor.HSVToColor(floatArrayOf(h, sat, v)) and 0xFFFFFF) })
                Text(stringResource(R.string.brightness))
                Slider(value = v, onValueChange = { v = it; hex = "%06X".format(AColor.HSVToColor(floatArrayOf(h, sat, v)) and 0xFFFFFF) })
                OutlinedTextField(
                    value = hex,
                    onValueChange = { t ->
                        hex = t.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                        if (hex.length == 6) setColor(0xFF000000.toInt() or hex.toInt(16))
                    },
                    label = { Text("#RRGGBB") },
                    singleLine = true,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onPick(color) }) { Text(stringResource(android.R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

private data class AppEntry(val label: String, val component: ComponentName)

/**
 * What a tap area should do: the widget's own functions first, then every launchable app
 * (visible through the manifest's <queries> block). One search field filters both lists.
 */
@Composable
fun ActionPickerDialog(title: String, current: ClickAction, onDismiss: () -> Unit, onPick: (ClickAction) -> Unit) {
    val ctx = LocalContext.current
    val apps by produceState<List<AppEntry>?>(null) {
        value = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, 0)
                .map { AppEntry(it.loadLabel(pm).toString(), ComponentName(it.activityInfo.packageName, it.activityInfo.name)) }
                .filter { it.component.packageName != ctx.packageName }
                .sortedBy { it.label.lowercase() }
        }
    }
    val builtIns = ActionType.entries.filter { it != ActionType.APP }.map { it to stringResource(actionTypeName(it)) }
    var filter by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(value = filter, onValueChange = { filter = it }, singleLine = true,
                    label = { Text(stringResource(R.string.filter)) }, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 460.dp)) {
                    val shownBuiltIns = builtIns.filter { it.second.contains(filter, ignoreCase = true) }
                    if (shownBuiltIns.isNotEmpty()) item { PickerHeader(stringResource(R.string.widget_functions)) }
                    items(shownBuiltIns, key = { it.first.name }) { (type, label) ->
                        PickerRow(selected = current.type == type, onClick = { onPick(ClickAction(type)) }) {
                            Text(label, Modifier.padding(start = 8.dp))
                        }
                    }
                    item { PickerHeader(stringResource(R.string.apps)) }
                    val list = apps
                    if (list == null) {
                        item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                    } else {
                        items(list.filter { it.label.contains(filter, ignoreCase = true) }, key = { it.component.flattenToString() }) { app ->
                            val selected = current.type == ActionType.APP && current.component == app.component
                            PickerRow(selected = selected, onClick = { onPick(ClickAction(ActionType.APP, app.component)) }) {
                                AppIcon(app.component)
                                Text(app.label, Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun PickerHeader(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
}

@Composable
private fun PickerRow(selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp)) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(4.dp))
        content()
    }
}

/** Searchable list of all IANA time zones with their current UTC offset. */
@Composable
fun ZonePickerDialog(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val zones = remember {
        val now = java.time.Instant.now()
        java.time.ZoneId.getAvailableZoneIds()
            .filter { it.contains('/') && !it.startsWith("Etc/") && !it.startsWith("SystemV/") }
            .map { id -> id to java.time.ZoneId.of(id).rules.getOffset(now) }
            .sortedWith(compareBy({ it.second.totalSeconds }, { it.first }))
    }
    var filter by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.choose_zone)) },
        text = {
            Column {
                OutlinedTextField(value = filter, onValueChange = { filter = it }, singleLine = true,
                    label = { Text(stringResource(R.string.filter)) }, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    val shown = zones.filter { (id, _) -> id.replace('_', ' ').contains(filter.trim(), ignoreCase = true) }
                    items(shown, key = { it.first }) { (id, offset) ->
                        Row(Modifier.fillMaxWidth().clickable { onPick(id) }.padding(vertical = 10.dp)) {
                            Text(id.replace('_', ' '), Modifier.weight(1f))
                            Text("UTC${if (offset.totalSeconds == 0) "" else offset.id}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
internal fun AppIcon(cn: ComponentName) {
    val ctx = LocalContext.current
    val px = with(LocalDensity.current) { 36.dp.roundToPx() }
    val bmp by produceState<ImageBitmap?>(null, cn) {
        value = withContext(Dispatchers.IO) {
            runCatching { ctx.packageManager.getActivityIcon(cn).toBitmap(px, px).asImageBitmap() }.getOrNull()
        }
    }
    Box(Modifier.size(36.dp)) {
        bmp?.let { Image(it, contentDescription = null, modifier = Modifier.size(36.dp)) }
    }
}

