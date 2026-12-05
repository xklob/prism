package com.caleb.prism

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.klob.design.KlobShape
import io.klob.design.KlobTheme

@Composable
fun CrowdOverlay(client: CrowdClient, status: CrowdStatus, incoming: String,
    join: (String, Boolean) -> Unit, leave: () -> Unit, brightness: (Float) -> Unit, dismiss: () -> Unit) {
    val colors = KlobTheme.colors
    val focusChanged = LocalTextFieldFocusChanged.current
    DisposableEffect(Unit) { onDispose { focusChanged(false) } }
    var text by remember(incoming) { mutableStateOf(incoming) }
    var automaticWifi by remember { mutableStateOf(true) }
    var flashEnabled by remember { mutableStateOf(client.flashes) }
    var light by remember { mutableFloatStateOf(client.brightness) }
    var blank by remember { mutableStateOf(client.localBlackout) }
    @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(16.dp)) {
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = 560.dp)
                .heightIn(max = maxHeight * .68f)
                .prismPanel()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text("prism", fontSize = 20.sp, color = colors.text, fontWeight = FontWeight.Medium)
                    Text(" // ", fontSize = 20.sp, color = colors.accent, fontWeight = FontWeight.Medium, modifier = Modifier.clearAndSetSemantics {})
                    Text("Crowd", fontSize = 20.sp, color = colors.text, fontWeight = FontWeight.Medium)
                }
                TextButton(onClick = dismiss, shape = KlobShape) { Text("Done", color = colors.accent) }
            }
            if (status.connected) {
                Text(status.phase + if (status.source) " // Audio input" else " // Following the VJ",
                    color = if (status.phase == "Ready") colors.accent else colors.warning)
                Text(status.message, color = colors.text, fontSize = 13.sp)
                Text("Clock estimate " + (status.clockMs?.let { "±%.1f ms".format(it) } ?: "waiting") +
                    " // %.0f FPS".format(status.fps), color = colors.muted, fontSize = 12.sp)
                Text("Beat %.0f%% // Bar %.0f%% // Phrase %.0f%%".format(status.beatConfidence * 100,
                    status.barConfidence * 100, status.phraseConfidence * 100),
                    color = colors.muted, fontSize = 12.sp)
                if (status.phraseConfidence > 0 && status.phraseBar > 0)
                    Text("Phrase bar " + status.phraseBar, color = colors.text, fontSize = 13.sp)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Flashes and inversion", color = colors.text, modifier = Modifier.weight(1f))
                    Switch(flashEnabled, { flashEnabled = it; client.flashes = it })
                }
                Text("Screen brightness", color = colors.text, fontSize = 13.sp)
                Slider(light, { light = it; brightness(it) }, valueRange = .1f..1f)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { blank = !blank; client.localBlackout = blank },
                        shape = KlobShape,
                        border = BorderStroke(1.dp, colors.edge),
                    ) {
                        Text(if (blank) "Resume display" else "Blank my screen", color = colors.text)
                    }
                    Button(
                        onClick = leave,
                        shape = KlobShape,
                        colors = klobPrimaryButtonColors(),
                        border = klobPrimaryButtonBorder(),
                    ) {
                        Text("LEAVE SHOW", fontWeight = FontWeight.SemiBold)
                    }
                }
                if (status.source) Text("Use Connect audio on the main screen to share microphone or system-audio timing.",
                    color = colors.muted, fontSize = 12.sp)
            } else {
                Text("Scan the invitation on the laptop with your camera, or paste it here.",
                    color = colors.text, fontSize = 13.sp)
                OutlinedTextField(
                    text,
                    { text = it },
                    Modifier.fillMaxWidth().onFocusChanged { focusChanged(it.isFocused) },
                    label = { Text("Show invitation") },
                    maxLines = 3,
                    shape = KlobShape,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(automaticWifi, { automaticWifi = it })
                    Text("Ask Android to join the hotspot", color = colors.text, fontSize = 13.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = { text = clipboard.getText()?.text.orEmpty() }, shape = KlobShape) { Text("Paste") }
                    Button(
                        onClick = { join(text, automaticWifi) },
                        enabled = text.isNotBlank(),
                        shape = KlobShape,
                        colors = klobPrimaryButtonColors(),
                        border = klobPrimaryButtonBorder(text.isNotBlank()),
                    ) {
                        Text("JOIN SHOW", fontWeight = FontWeight.SemiBold)
                    }
                }
                if (status.message.isNotBlank()) Text(status.message, color = colors.warning, fontSize = 13.sp)
            }
        }
    }
}
