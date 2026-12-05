package com.caleb.prism

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.klob.design.KlobTheme
import kotlin.math.roundToInt

/** Draws directly over the scene in Tune, with the same status in the main audio controls. */
@Composable fun RhythmMonitor(running: Boolean, timing: RhythmState, now: Double, energy: Float, details: Boolean=true, showPhrase: Boolean=true) {
    val colors = KlobTheme.colors
    val onStatusFill = MaterialTheme.colorScheme.onPrimary
    val feedback=RhythmFeedback.from(running,timing,now)
    Column(Modifier.fillMaxWidth().padding(vertical=4.dp), verticalArrangement=Arrangement.spacedBy(5.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text(feedback.inputLabel,color=colors.muted,fontSize=10.sp)
            Spacer(Modifier.width(10.dp))
            Canvas(Modifier.weight(1f).height(12.dp).semantics { contentDescription=if (running) "Audio level ${(energy*100).roundToInt()} percent" else "Audio level unknown" }) {
                val y=size.height/2
                drawLine(colors.line,Offset(0f,y),Offset(size.width,y),3.dp.toPx(),StrokeCap.Butt)
                if (running && energy > 0f) drawLine(colors.accent,Offset(0f,y),Offset(size.width*energy.coerceIn(0f,1f),y),3.dp.toPx(),StrokeCap.Butt)
            }
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text(if (running && timing.bpm > 0f) "%.1f BPM".format(timing.bpm) else "··· BPM",
                color=if (running && timing.bpm > 0f) colors.text else colors.muted,
                fontSize=if (details) 20.sp else 16.sp,style=readoutStyle(),modifier=Modifier.weight(1f))
            val active=if (feedback.beatReady) timing.beatInBar(now) else 0
            Row(horizontalArrangement=Arrangement.spacedBy(7.dp),modifier=Modifier.semantics {
                contentDescription=if (feedback.barReady) "Beat $active of ${timing.beatsPerBar}" else "Bar not locked"
            }) {
                for (beat in 1..timing.beatsPerBar) {
                    val lit=beat == active
                    Box(Modifier.size(if (details) 25.dp else 21.dp)
                        .border(1.dp,if (feedback.barReady && beat == 1) colors.accent else colors.edge,CircleShape)
                        .background(if (lit) if (feedback.barReady) colors.accent else colors.warning else Color.Transparent,CircleShape),contentAlignment=Alignment.Center) {
                        Text(if (feedback.barReady) "$beat" else "·",color=if (lit) onStatusFill else colors.text,fontSize=11.sp)
                    }
                }
            }
        }
        Text(if (running) "${feedback.beatLabel} // ${feedback.barLabel}" else feedback.beatLabel,
            color=if (feedback.barReady) colors.accent else if (running) colors.warning else colors.muted,fontSize=10.sp)
        Row(horizontalArrangement=Arrangement.spacedBy(14.dp)) {
            ConfidenceMeter("Beat",feedback.beatConfidence,feedback.beatReady,timing.manualTempo && feedback.beatReady,Modifier.weight(1f),known=running)
            ConfidenceMeter("Bar",feedback.barConfidence,feedback.barReady,timing.manualBar && feedback.barReady,Modifier.weight(1f),known=running)
        }
        if (details) Text(feedback.help,color=colors.muted,fontSize=10.sp,lineHeight=14.sp)
        if (running) {
            if (timing.tempoAssisted) Text("Tempo assisted by song lookup // phase follows audio", color=colors.muted, fontSize=10.sp)
            if (showPhrase) PhraseMonitor(AudioEngine.phrase)
        }
    }
}

/** With no input there is nothing to measure, so [known] false shows the value as unknown, never as 0%. */
@Composable internal fun ConfidenceMeter(label: String, value: Float, ready: Boolean, manual: Boolean, modifier: Modifier, known: Boolean = true) {
    val colors = KlobTheme.colors
    val description=if (!known) "unknown" else if (manual) "manual" else "${(value*100).roundToInt()}%"
    val color=if (ready) colors.accent else colors.warning
    Column(modifier.semantics { contentDescription="$label confidence $description" },verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Text("$label confidence // ${if (known) description else "···"}",fontSize=9.sp,color=if (manual || !known) colors.muted else color)
        Canvas(Modifier.fillMaxWidth().height(4.dp)) {
            val y=size.height/2
            drawLine(colors.line,Offset(0f,y),Offset(size.width,y),3.dp.toPx(),StrokeCap.Butt)
            if (known && value > 0f) drawLine(color,Offset(0f,y),Offset(size.width*value,y),3.dp.toPx(),StrokeCap.Butt)
        }
    }
}
