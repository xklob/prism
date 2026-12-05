package com.caleb.prism

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.klob.design.KlobShape
import io.klob.design.KlobTheme
import kotlinx.coroutines.delay
import java.util.Locale

/** Recording controls sit outside the GL surface and return when Immerse ends. */
@Composable
fun SessionRecordControl(state: RecordingState, activeSource: AudioSource?, connecting: Boolean,
                         record: () -> Unit, stop: () -> Unit, modifier: Modifier = Modifier) {
    val colors = KlobTheme.colors
    var seconds by remember(state.startedNs) { mutableLongStateOf(0L) }
    LaunchedEffect(state.phase, state.startedNs) {
        while (state.phase == RecordingPhase.RECORDING) {
            seconds = (System.nanoTime() - state.startedNs).coerceAtLeast(0) / 1_000_000_000L
            delay(250)
        }
    }
    val action = when (state.phase) {
        RecordingPhase.IDLE -> "Record session"
        RecordingPhase.RECORDING -> "Stop recording"
        RecordingPhase.SAVING -> "Saving video"
        else -> "Cancel recording"
    }
    val source = if (state.busy) state.source else activeSource
    Box(modifier.prismPanel(0.92f)) {
        OutlinedButton(
            onClick = if (state.busy) stop else record,
            enabled = !connecting && state.phase != RecordingPhase.SAVING,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { contentDescription = action },
            shape = KlobShape,
            border = BorderStroke(1.dp, if (state.phase == RecordingPhase.RECORDING) colors.error else colors.edge),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.Transparent,
                contentColor = colors.text,
                disabledContainerColor = Color.Transparent,
                disabledContentColor = colors.muted,
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Box(Modifier.size(9.dp).background(colors.error,
                if (state.phase == RecordingPhase.RECORDING) KlobShape else CircleShape))
            Spacer(Modifier.width(9.dp))
            Column {
                Text(when (state.phase) {
                    RecordingPhase.RECORDING -> "Stop // ${String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60)}"
                    RecordingPhase.SAVING -> "Saving video…"
                    RecordingPhase.CONNECTING, RecordingPhase.PREPARING -> "Cancel // preparing"
                    else -> "Record session"
                }, fontSize = 11.sp)
                if (state.busy && state.format != null) Text(state.format, fontSize = 9.sp)
                Text(if (connecting) "Connecting audio…" else source?.label ?: "Silent video", fontSize = 10.sp,
                    color = colors.muted)
            }
        }
    }
}

@Composable
fun RecordingLibrary(state: RecordingState, open: (SavedRecording) -> Unit, share: (SavedRecording) -> Unit) {
    if (!state.busy) state.saved?.let { saved ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { open(saved) }, shape = KlobShape) { Text("Last video", fontSize = 12.sp) }
            TextButton(onClick = { share(saved) }, shape = KlobShape) { Text("Share", fontSize = 12.sp) }
        }
    }
}
