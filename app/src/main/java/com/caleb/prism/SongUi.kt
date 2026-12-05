package com.caleb.prism

import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.klob.design.KlobShape
import io.klob.design.KlobTheme
import kotlinx.coroutines.delay

@Composable fun SongMonitor(assistant: SongAssistant, onSettings: (() -> Unit)? = null) {
    val colors = KlobTheme.colors
    val state by assistant.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(state.song?.title ?: if (state.options.enabled) "Finding the song" else "Song assist is off",
                    color = colors.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                state.song?.artist?.takeIf { it.isNotBlank() }?.let { Text(it, color = colors.muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            if (onSettings != null) TextButton(onClick = onSettings, shape = KlobShape) { Text("Song", color = colors.accent) }
        }
        if (state.options.enabled) {
            val position = state.positionMs?.let { "${if (state.approximatePosition) "≈ " else ""}${songTime(it)} / ${state.song?.durationMs?.let(::songTime) ?: "?:??"}" }
            Text(listOfNotNull(state.matchLabel.takeIf { it.isNotBlank() }, position,
                state.catalog?.bpm?.let { "Catalog %.1f BPM".format(it) }).joinToString(" // "), color = colors.muted, fontSize = 10.sp)
            val timing = AudioEngine.rhythm
            val hint = AudioEngine.tempoHint
            val message = if (timing.locked && !timing.manualTempo && hint != null && !hint.agrees(timing.bpm.toDouble()))
                "Catalog differs from live tempo; following the audio" else state.message
            Text(message, color = colors.muted, fontSize = 10.sp, lineHeight = 14.sp)
        }
    }
}

@Composable fun SongControls(assistant: SongAssistant, showManualTiming: Boolean = true) {
    val colors = KlobTheme.colors
    val focusChanged = LocalTextFieldFocusChanged.current
    val state by assistant.state.collectAsStateWithLifecycle()
    val capture by AudioEngine.status.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editingKey by remember { mutableStateOf(false) }
    var token by remember { mutableStateOf("") }
    var keyError by remember { mutableStateOf<String?>(null) }
    var phrase by remember { mutableStateOf(AudioEngine.phrase) }
    var timing by remember { mutableStateOf(AudioEngine.rhythm) }
    DisposableEffect(editingKey) { onDispose { focusChanged(false) } }
    LaunchedEffect(Unit) { while (true) { phrase = AudioEngine.phrase; timing = AudioEngine.rhythm; delay(100) } }
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Song assist", color = colors.text, modifier = Modifier.weight(1f))
            SettingHelp("Song assist")
            Switch(state.options.enabled, { assistant.setOptions(state.options.copy(enabled = it)) },
                Modifier.semantics { contentDescription = "Song assist" })
        }
        Text("Look up song length and BPM with ReccoBeats. Song titles or IDs are sent online; live timing keeps working offline.", color = colors.muted, fontSize = 11.sp)
        SongMonitor(assistant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingHelp("Playback info access")
            TextButton(onClick = {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    NotificationListenerService.requestRebind(NowPlaying.component(context))
                }
            }, shape = KlobShape) { Text(if (state.notificationAccess) "Playback info access enabled" else "Allow playback info access", color = colors.accent) }
        }
        Text("For Spotify and YouTube, enable prism in Android’s Notification access settings. prism reads media-session metadata, not notification messages.", color = colors.muted, fontSize = 11.sp)
        HorizontalDivider(thickness = 1.dp, color = colors.line)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Identify audio with AudD", color = colors.text, modifier = Modifier.weight(1f), fontSize = 13.sp)
            SettingHelp("Identify audio with AudD")
            Switch(state.options.recognition, { assistant.setOptions(state.options.copy(recognition = it)) },
                Modifier.semantics { contentDescription = "Identify audio with AudD" }, enabled = state.options.enabled && state.options.hasKey)
        }
        Text("Optional: sends 8–10 seconds of microphone or captured system audio to AudD. Uses your API key and may incur charges. Checks normally run every 90 seconds, with a 30-second minimum and a 40-request hourly limit.", color = colors.muted, fontSize = 11.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("AudD API key", color = colors.text, fontSize = 13.sp)
            SettingHelp("AudD API key")
        }
        if (editingKey) {
            OutlinedTextField(
                token,
                { token = it.take(256) },
                label = { Text("AudD API key") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                singleLine = true,
                shape = KlobShape,
                modifier = Modifier.fillMaxWidth().onFocusChanged { focusChanged(it.isFocused) },
            )
            Text("Stored encrypted on this device. Get a trial key at dashboard.audd.io.", color = colors.muted, fontSize = 11.sp)
            TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://dashboard.audd.io/"))) } }, shape = KlobShape) {
                Text("Get trial key", color = colors.accent)
            }
            Row {
                TextButton(onClick = {
                    keyError = assistant.saveToken(token)
                    if (keyError == null) { editingKey = false; token = "" }
                }, enabled = token.isNotBlank(), shape = KlobShape) { Text("Save key", color = colors.accent) }
                TextButton(onClick = { editingKey = false; token = ""; keyError = null }, shape = KlobShape) { Text("Cancel", color = colors.text) }
            }
        } else Row {
            TextButton(onClick = { editingKey = true }, shape = KlobShape) { Text(if (state.options.hasKey) "Replace AudD key" else "Add AudD key", color = colors.accent) }
            if (state.options.hasKey) TextButton(onClick = { keyError = assistant.saveToken("") }, shape = KlobShape) { Text("Remove key", color = colors.text) }
        }
        keyError?.let { Text(it, color = colors.error, fontSize = 11.sp) }
        TextButton(onClick = assistant::identifyNow, enabled = capture.source != AudioSource.LOCAL && capture.running && state.options.enabled && state.options.recognition && state.options.hasKey && !state.busy, shape = KlobShape) {
            Text("Identify now", color = if (capture.running && state.options.recognition) colors.accent else colors.muted)
        }
        if (state.options.recognition) Text("${state.requestsRemaining} requests left in the current hourly limit", color = colors.muted, fontSize = 10.sp)
        HorizontalDivider(thickness = 1.dp, color = colors.line)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Phrase length", color = colors.text, fontSize = 13.sp)
            SettingHelp("Phrase length")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(8, 16, 32).forEach { bars ->
                val selected = state.options.phraseBars == bars
                FilterChip(
                    selected = selected,
                    onClick = { assistant.setOptions(state.options.copy(phraseBars = bars)) },
                    label = { Text("$bars bars") },
                    shape = KlobShape,
                    colors = klobFilterChipColors(),
                    border = klobFilterChipBorder(selected),
                )
            }
        }
        PhraseMonitor(phrase)
        if (showManualTiming && capture.source != AudioSource.LOCAL) Column {
            TimingAction("Phrase starts here", AudioEngine::alignPhrase, capture.running && timing.locked, Modifier.fillMaxWidth())
            TimingAction("Auto phrase", AudioEngine::automaticPhrase, capture.running, Modifier.fillMaxWidth())
        }
        Text("Phrase estimates use bar-level sound changes and may arrive one bar late. Tap Phrase starts here on a known boundary. Auto phrase uses your alignment as its starting point.", color = colors.muted, fontSize = 11.sp)
        Spacer(Modifier.height(10.dp))
    }
}

@Composable fun PhraseMonitor(phrase: PhraseState) {
    val colors = KlobTheme.colors
    Text(if (phrase.bar == null) phrase.message else "Phrase ${if (phrase.manual) "manual" else if (phrase.guided) "guided" else "estimated"} // bar ${phrase.bar}/${phrase.bars} // ${(phrase.confidence * 100).toInt()}% evidence",
        color = if (phrase.bar == null) colors.muted else if (phrase.manual) colors.accent else colors.warning, fontSize = 10.sp,
        modifier = Modifier.semantics { contentDescription = if (phrase.bar == null) "Phrase not aligned" else "Phrase bar ${phrase.bar} of ${phrase.bars}, ${if (phrase.manual) "manual" else "estimated"}" })
}

private fun songTime(ms: Long): String = "${ms / 60000}:${(ms / 1000 % 60).toString().padStart(2, '0')}"
