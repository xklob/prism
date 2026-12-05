package com.caleb.prism

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.klob.design.KlobShape
import io.klob.design.KlobTheme
import kotlin.math.*

internal fun trackTime(seconds: Double): String = "%d:%02d".format(java.util.Locale.ROOT, seconds.toInt().coerceAtLeast(0) / 60, seconds.toInt().coerceAtLeast(0) % 60)

@Composable fun LocalFileSettings(choose: () -> Unit, locked: Boolean) {
    val colors = KlobTheme.colors
    val state by LocalAudio.state.collectAsStateWithLifecycle()
    val tablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(state.title, color = colors.text, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (!state.ready && !state.analyzing) Text("Mono/stereo // up to one hour", color = colors.muted, fontSize = 10.sp)
        Text(state.message, color = colors.muted, fontSize = 11.sp)
        if (state.analyzing) {
            LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Track analysis progress" })
            TextButton(onClick = LocalAudio::cancelAnalysis, shape = KlobShape) { Text("Cancel analysis", fontSize = 11.sp) }
        } else Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = choose, enabled = !locked, shape = KlobShape) { Text("Choose file", fontSize = 11.sp) }
            TextButton(onClick = { LocalAudio.reanalyze() }, enabled = !locked && LocalAudio.hasPreviousFile, shape = KlobShape) { Text("Analyze again", fontSize = 11.sp) }
            SettingHelp("Local file")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Track waveform", color = colors.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
            SettingHelp("Track waveform")
            Switch(state.waveform ?: tablet, LocalAudio::waveform, Modifier.semantics { contentDescription = "Track waveform" })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Meter", color = colors.text, fontSize = 11.sp, modifier = Modifier.weight(1f)); SettingHelp("Beats per bar")
            for (meter in listOf(0, 3, 4)) TextButton(onClick = { LocalAudio.configure(meter = meter) }, enabled = !locked && !state.analyzing, shape = KlobShape, contentPadding = PaddingValues(4.dp)) {
                Text(if (meter == 0) "Auto" else "$meter", color = if (state.meter == meter) colors.accent else colors.muted, fontSize = 10.sp)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Phrase length", color = colors.text, fontSize = 11.sp, modifier = Modifier.weight(1f)); SettingHelp("Phrase length")
            for (bars in listOf(8, 16, 32)) TextButton(onClick = { LocalAudio.configure(phraseBars = bars) }, enabled = !locked && !state.analyzing, shape = KlobShape, contentPadding = PaddingValues(4.dp)) {
                Text("$bars", color = if (state.phraseBars == bars) colors.accent else colors.muted, fontSize = 10.sp)
            }
        }
        Text("Markers are estimates. Analyze again applies meter and phrase changes.", color = colors.muted, fontSize = 10.sp)
    }
}

@Composable fun LocalPlaybackControls(choose: () -> Unit, locked: Boolean, modifier: Modifier = Modifier) {
    val colors = KlobTheme.colors
    val state by LocalAudio.state.collectAsStateWithLifecycle()
    Column(modifier.semantics { contentDescription = "Local playback controls" }.prismPanel(0.92f).padding(horizontal = 4.dp, vertical = 4.dp)) {
        Text(state.title, Modifier.padding(horizontal = 8.dp), color = colors.text, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!state.ready) TextButton(onClick = choose, enabled = !locked && !state.analyzing, shape = KlobShape, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text(if (state.analyzing) "Analyzing ${(state.progress * 100).roundToInt()}%" else "Choose file", color = colors.text, fontSize = 10.sp)
        } else Row(Modifier.fillMaxWidth()) {
            TextButton(onClick = { LocalAudio.seek(0.0) }, enabled = !locked, shape = KlobShape,
                modifier = Modifier.weight(1f).height(48.dp).semantics { contentDescription = "Restart local track" }, contentPadding = PaddingValues(0.dp)) { Text("|‹", color = colors.text, fontSize = 18.sp) }
            TextButton(onClick = { if (state.playing) LocalAudio.pause() else LocalAudio.play() }, enabled = state.playing || !locked, shape = KlobShape,
                modifier = Modifier.weight(1f).height(48.dp).semantics { contentDescription = if (state.playing) "Pause local playback" else "Play local playback" }, contentPadding = PaddingValues(0.dp)) {
                Text(if (state.playing) "Ⅱ" else "▶", color = colors.text, fontSize = 18.sp)
            }
            TextButton(onClick = { LocalAudio.seek(state.position + 10) }, enabled = !locked, shape = KlobShape,
                modifier = Modifier.weight(1f).height(48.dp).semantics { contentDescription = "Forward ten seconds" }, contentPadding = PaddingValues(0.dp)) { Text("+10", color = colors.text, fontSize = 12.sp) }
        }
    }
}

@Composable fun TrackWaveform(locked: Boolean, tablet: Boolean, modifier: Modifier = Modifier) {
    val colors = KlobTheme.colors
    val state by LocalAudio.state.collectAsStateWithLifecycle()
    val track = LocalAudio.track ?: return
    var scrub by remember(track) { mutableStateOf<Double?>(null) }
    val position = scrub ?: state.position
    val peaks = remember(track) {
        FloatArray(1024) { bin ->
            val frames = track.map.frames
            val first = bin * frames.size / 1024
            val end = ((bin + 1) * frames.size / 1024).coerceAtLeast(first + 1).coerceAtMost(frames.size)
            (first until end).maxOfOrNull { frames[it].peak } ?: 0f
        }
    }
    Column(modifier.prismPanel(0.92f).semantics { contentDescription = "Track waveform panel" }.padding(horizontal = 12.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${trackTime(position)} / ${trackTime(state.duration)}", color = colors.text, fontSize = 11.sp)
            Text(if (state.bpm > 0) " // ≈${state.bpm.roundToInt()} BPM" else " // timing unresolved", color = colors.accent, fontSize = 10.sp, modifier = Modifier.weight(1f))
            SettingHelp("Track waveform")
            TextButton(onClick = { LocalAudio.waveform(false) }, shape = KlobShape, contentPadding = PaddingValues(4.dp)) { Text("Hide", fontSize = 10.sp) }
        }
        Canvas(Modifier.fillMaxWidth().height(if (tablet) 48.dp else 36.dp)
            .semantics {
                contentDescription = "Track waveform seek"
                progressBarRangeInfo = ProgressBarRangeInfo(state.position.toFloat(), 0f..state.duration.toFloat())
                if (!locked) setProgress { LocalAudio.seek(it.toDouble()); true }
            }
            .pointerInput(track, locked) { detectTapGestures { if (!locked) LocalAudio.seek(it.x / size.width * track.duration) } }
            .pointerInput(track, locked) { detectDragGestures(
                onDragEnd = { scrub?.let(LocalAudio::seek); scrub = null }, onDragCancel = { scrub = null },
                onDrag = { change, _ -> change.consume(); if (!locked) scrub = (change.position.x / size.width * track.duration).coerceIn(0.0, track.duration) }
            ) }) {
            val bins = peaks.size
            for (bin in 0 until bins) {
                val peak = peaks[bin]
                val x = (bin + .5f) * size.width / bins
                val amplitude = (sqrt(peak) * size.height * .46f).coerceAtLeast(1f)
                drawLine(if (x / size.width < position / track.duration) colors.accent else colors.muted.copy(alpha = .5f),
                    Offset(x, size.height / 2 - amplitude), Offset(x, size.height / 2 + amplitude), (size.width / bins).coerceAtLeast(1f))
            }
            var lastBeat = -10f; var lastBar = -10f
            for (marker in track.map.markers) {
                val x = (marker.time / track.duration * size.width).toFloat()
                if (marker.kind == 0 && x - lastBeat < 5) continue
                if (marker.kind == 1 && x - lastBar < 10) continue
                val color = if (marker.kind == 2) colors.warning else if (marker.kind == 1) colors.accent else colors.muted
                drawLine(color.copy(alpha = .85f), Offset(x, 0f), Offset(x, if (marker.kind > 0) size.height else size.height * .18f), if (marker.kind == 2) 2f else 1f)
                lastBeat = x; if (marker.kind > 0) lastBar = x
            }
            val playhead = (position / track.duration * size.width).toFloat()
            drawLine(colors.text, Offset(playhead, 0f), Offset(playhead, size.height), 2f)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Beat", color = colors.muted, fontSize = 9.sp); Text("Bar", color = colors.accent, fontSize = 9.sp)
            Text("Phrase // estimated", color = colors.warning, fontSize = 9.sp)
            Text(if (locked) "Seek locked while recording" else "Tap or drag to seek", color = colors.muted, fontSize = 9.sp)
        }
    }
}
