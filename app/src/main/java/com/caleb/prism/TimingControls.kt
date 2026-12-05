package com.caleb.prism

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.klob.design.KlobShape
import io.klob.design.KlobTheme
import kotlinx.coroutines.delay

@Composable fun TimingControls(s: VisualSettings, running: Boolean, timing: RhythmState,
                                change: (VisualSettings) -> Unit, phrases: Boolean = false) {
    val colors = KlobTheme.colors
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        TimingAction("Tap tempo", AudioEngine::tapTempo, running, Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth()) {
            TimingAction("Beat starts here", AudioEngine::alignBeat, running && timing.bpm > 0f, Modifier.weight(1f))
            Spacer(Modifier.width(4.dp))
            TimingAction("Bar starts here", AudioEngine::alignBar, running && timing.bpm > 0f, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Tempo", color = colors.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
            SettingHelp("Tempo")
            TextButton(onClick = AudioEngine::halfTempo, enabled = running && timing.bpm > 0f, shape = KlobShape) { Text("½ BPM", fontSize = 12.sp) }
            TextButton(onClick = AudioEngine::doubleTempo, enabled = running && timing.bpm > 0f, shape = KlobShape) { Text("2× BPM", fontSize = 12.sp) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Beats per bar", color = colors.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
            SettingHelp("Beats per bar")
            for ((meter, label) in listOf(0 to "Auto", 3 to "3", 4 to "4"))
                TextButton(onClick = { change(s.copy(beatsPerBar = meter)) }, shape = KlobShape, modifier = Modifier.width(48.dp), contentPadding = PaddingValues(4.dp)) {
                    Text(label, fontSize = 12.sp, color = if (s.beatsPerBar == meter) colors.accent else colors.text)
                }
        }
        if (phrases) {
            TimingAction("Phrase starts here", AudioEngine::alignPhrase, running && timing.locked, Modifier.fillMaxWidth())
            TimingAction("Auto phrase", AudioEngine::automaticPhrase, running, Modifier.fillMaxWidth())
        }
        TimingAction("Auto timing", AudioEngine::automaticTiming, running, Modifier.fillMaxWidth())
        Text("Auto starts from your alignment, then follows the music.", color = colors.muted, fontSize = 11.sp, lineHeight = 15.sp)
    }
}

@Composable internal fun TimingAction(label: String, action: () -> Unit, enabled: Boolean, modifier: Modifier) {
    val colors = KlobTheme.colors
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(
            onClick = action,
            enabled = enabled,
            modifier = Modifier.weight(1f),
            shape = KlobShape,
            border = BorderStroke(1.dp, if (enabled) colors.edge else colors.line),
            contentPadding = PaddingValues(horizontal = 4.dp),
        ) {
            Text(label, fontSize = 12.sp)
        }
        SettingHelp(label)
    }
}

@Composable fun SidebarHandle(label: String, left: Boolean, expand: () -> Unit, modifier: Modifier = Modifier) {
    val colors = KlobTheme.colors
    Box(modifier.width(72.dp).prismPanel(0.92f)) {
        TextButton(onClick = expand, shape = KlobShape, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .semantics { contentDescription = "Expand ${label.lowercase()}" }, contentPadding = PaddingValues(4.dp)) {
            Text(if (left) "$label ›" else "‹ $label", color = colors.text, fontSize = 12.sp)
        }
    }
}

@Composable fun TimingSidebar(s: VisualSettings, running: Boolean, change: (VisualSettings) -> Unit,
                             modifier: Modifier = Modifier, minimized: Boolean = false, onMinimize: () -> Unit = {}) {
    val colors = KlobTheme.colors
    val scroll = rememberScrollState()
    if (minimized) {
        SidebarHandle("Timing", true, onMinimize, modifier)
        return
    }
    var timing by remember { mutableStateOf(RhythmState()) }
    LaunchedEffect(running) {
        while (true) { timing = AudioEngine.rhythm; delay(100) }
    }
    Column(modifier.prismPanel(0.92f)
        .semantics { contentDescription = "Manual timing panel" }.padding(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Timing", color = colors.text, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            TextButton(onClick = onMinimize, shape = KlobShape, modifier = Modifier.semantics { contentDescription = "Minimize timing" }) {
                Text("‹ Minimize", color = colors.text, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Column(Modifier.weight(1f, fill = false).verticalScroll(scroll)) {
            TimingControls(s, running, timing, change, phrases = true)
        }
    }
}
