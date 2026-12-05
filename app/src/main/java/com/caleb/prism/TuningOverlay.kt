package com.caleb.prism

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.klob.design.KlobShape
import io.klob.design.KlobTheme
import io.klob.design.KlobThemeMode
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** One inset, readable panel over the unchanged full-size visual. */
@Composable
fun TuningOverlay(
    s: VisualSettings, status: CaptureStatus, connecting: Boolean,
    change: (VisualSettings) -> Unit, connect: () -> Unit, disconnect: () -> Unit,
    fps: () -> Float, dismiss: () -> Unit, captureLocked: Boolean = false,
    songAssistant: SongAssistant, initialTab: String = "Geometry", tablet: Boolean = false,
    appSettings: Boolean = false, switchScope: () -> Unit = {},
    minimized: Boolean = false, onMinimize: () -> Unit = {},
    performance: () -> RenderQualityReport = { RenderQualityReport() }, looks: LookLibrary,
    topControlsHeight: Dp = 100.dp, bottomInset: Dp = 0.dp, chooseFile: () -> Unit = connect,
    themeMode: KlobThemeMode = KlobThemeMode.System,
    onThemeMode: (KlobThemeMode) -> Unit = {},
    onVersionTap: () -> Unit = {},
) {
    val colors = KlobTheme.colors
    val tabs = if (appSettings) listOf("Audio", "Song", "Effects", "Display", "Diagnostics") else listOf(s.scene.shapeTab, "Color", s.scene.motionTab, "Beat", "Looks")
    var tab by rememberSaveable(appSettings) { mutableStateOf(initialTab.takeIf { it in tabs } ?: tabs.first()) }
    LaunchedEffect(s.scene) { if (tab !in tabs) tab = tabs.first() }
    val contentScroll = key(appSettings, s.scene, tab) { rememberScrollState() }
    var hidden by rememberSaveable { mutableStateOf(false) }
    var activeControl by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf("") }
    var measuredFps by remember { mutableFloatStateOf(0f) }
    var qualityReport by remember { mutableStateOf(RenderQualityReport()) }
    var timing by remember { mutableStateOf(RhythmState()) }
    var timingNow by remember { mutableDoubleStateOf(0.0) }
    var inputEnergy by remember { mutableFloatStateOf(0f) }
    val context = LocalContext.current
    val store = remember(context) { SettingsStore(context) }
    val versionName = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull()?.takeIf { it.isNotBlank() } ?: ""
    }
    var saved by remember(s.scene) { mutableStateOf(store.hasSavedLook(s.scene)) }
    val otherAlpha by animateFloatAsState(if (activeControl == null) 1f else 0f, tween(120), label = "Control visibility")
    LaunchedEffect(notice) { if (notice.isNotEmpty()) { delay(2200); notice = "" } }
    LaunchedEffect(Unit) { while (true) { measuredFps = fps(); qualityReport = performance(); delay(1000) } }
    LaunchedEffect(status.running, tab, hidden) {
        if (!status.running) { timing = RhythmState(); inputEnergy = 0f }
        while (status.running && tab == "Audio" && !hidden) {
            timing = AudioEngine.rhythm
            inputEnergy = AudioEngine.levels.energy
            timingNow = System.nanoTime()/1e9
            delay(50)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(bottom = bottomInset).padding(16.dp)) {
        val sidePanel = tablet || maxWidth >= 600.dp
        val compactHeight = maxHeight < 480.dp
        val controlsWidth = if (sidePanel) Modifier.width(if (tablet) (maxWidth * .38f).coerceIn(328.dp, 408.dp) else (maxWidth * .46f).coerceIn(360.dp, 480.dp)) else Modifier.fillMaxWidth()
        val availableHeight = (maxHeight - topControlsHeight - 12.dp).coerceAtLeast(120.dp)
        val controlsHeight = if (sidePanel || maxHeight < 480.dp) availableHeight else minOf(availableHeight, maxHeight * .68f)
        if (tablet && minimized) {
            SidebarHandle("Settings", false, onMinimize, Modifier.align(Alignment.CenterEnd))
        } else if (hidden) {
            TextButton(
                onClick = { hidden = false },
                shape = KlobShape,
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp).prismPanel(),
            ) {
                Text("Show controls", color = colors.text)
            }
        } else {
            Column(Modifier.align(if (sidePanel) Alignment.BottomEnd else Alignment.BottomCenter)
                .then(controlsWidth).heightIn(max = controlsHeight)
                .prismPanel()
                .semantics { contentDescription = "Tuning panel" }
                .padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth().alpha(otherAlpha), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (appSettings) "prism" else s.scene.title, color = colors.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Text(" // ", color = colors.accent, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.clearAndSetSemantics {})
                            Text(if (appSettings) "Settings" else "Tune", color = colors.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        }
                        Text(
                            if (appSettings) "Input // Song // Effects // Display"
                            else if (notice.isNotEmpty()) notice
                            else if (s.paused) "Paused // changes are live"
                            else "Live // ${measuredFps.roundToInt()} FPS",
                            color = colors.muted, fontSize = 10.sp,
                        )
                    }
                    TextButton(onClick = { if (tablet) onMinimize() else hidden = true }, shape = KlobShape,
                        modifier = Modifier.semantics { contentDescription = if (tablet) "Minimize settings" else "Hide controls" }) {
                        Text(if (tablet) "Minimize ›" else "Hide", color = colors.text, fontSize = 12.sp)
                    }
                    TextButton(onClick = dismiss, shape = KlobShape) { Text("Done", color = colors.accent, fontSize = 12.sp) }
                }
                FlowRow(Modifier.fillMaxWidth().alpha(otherAlpha), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    tabs.forEach { name ->
                        val active = tab == name
                        TextButton(
                            onClick = { tab = name },
                            shape = KlobShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                                .semantics { role = Role.Tab; selected = active }
                                .background(if (active) colors.accentSoft else colors.hover, KlobShape)
                                .border(1.dp, if (active) colors.accentBorder else colors.edge, KlobShape),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                        ) {
                            Text(name, color = if (active) colors.accent else colors.text, fontSize = 12.sp)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                key(tab) {
                    Column(Modifier.weight(1f, fill = false).verticalScroll(contentScroll).padding(horizontal = 3.dp)) {
                        fun editing(label: String?) { activeControl = label }
                        @Composable fun slider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, formatted: String, steps: Int = 0, set: (Float) -> Unit) {
                            OverlaySlider(label, value, range, formatted, steps, activeControl, ::editing, set)
                        }
                        when (tab) {
                            "Looks" -> LookControls(looks, s.scene)
                            "Diagnostics" -> TimingDiagnosticsControls(status.running)
                            "Song" -> SongControls(songAssistant, showManualTiming = !tablet)
                            "Effects" -> EffectsControls(s, change, activeControl, ::editing)
                            "Display" -> {
                                Text("Appearance", color = colors.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.height(4.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        KlobThemeMode.System to "System",
                                        KlobThemeMode.Light to "Light",
                                        KlobThemeMode.Dark to "Dark",
                                    ).forEach { (mode, label) ->
                                        val isSelected = themeMode == mode
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { onThemeMode(mode) },
                                            label = { Text(label, fontSize = 12.sp) },
                                            shape = KlobShape,
                                            colors = klobFilterChipColors(),
                                            border = klobFilterChipBorder(isSelected),
                                        )
                                    }
                                }
                                HorizontalDivider(Modifier.padding(vertical = 8.dp), thickness = 1.dp, color = colors.line)
                                RenderQualityControls(s, qualityReport, change)
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Battery saver", color = colors.text, fontSize = 13.sp)
                                        Text("Lower resolution // 30 fps", color = colors.muted, fontSize = 10.sp)
                                    }
                                    SettingHelp("Battery saver")
                                    Switch(s.batterySaver, { change(s.copy(batterySaver = it)) }, Modifier.semantics { contentDescription = "Battery saver" })
                                }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Tablet monitor", color = colors.text, fontSize = 14.sp)
                                        Text("Song and timing while audio is active", color = colors.muted, fontSize = 12.sp)
                                    }
                                    SettingHelp("Tablet monitor")
                                    Switch(s.tabletMonitor, { change(s.copy(tabletMonitor = it)) },
                                        Modifier.semantics { contentDescription = "Tablet monitor" })
                                }
                            }
                            s.scene.shapeTab -> PatternGeometry(s, change, activeControl, ::editing, otherAlpha)
                            "Color" -> {
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).alpha(otherAlpha), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SettingHelp("Palette")
                                    Palette.entries.forEach { palette ->
                                        val selectedPalette = s.palette == palette
                                        Column(Modifier.weight(1f).clip(KlobShape)
                                            .background(if (selectedPalette) colors.accentSoft else Color.Transparent)
                                            .border(1.dp, if (selectedPalette) colors.accentBorder else colors.edge, KlobShape)
                                            .selectable(selectedPalette, onClick = { change(s.copy(palette = palette)) }, role = Role.RadioButton)
                                            .padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Box(Modifier.fillMaxWidth().height(16.dp).clip(KlobShape).background(Brush.horizontalGradient(palette.colors)))
                                            Text(palette.title, fontSize = 10.sp, color = if (selectedPalette) colors.accent else colors.text, modifier = Modifier.padding(top = 6.dp))
                                        }
                                    }
                                }
                                slider("Hue shift", s.hue, 0f..1f, "${(s.hue * 360).roundToInt()}°") { change(s.copy(hue = it)) }
                                slider("Saturation", s.saturation, 0f..1.6f, "${(s.saturation * 100).roundToInt()}%") { change(s.copy(saturation = it)) }
                                slider("Brightness", s.intensity, 0.25f..1.6f, "${(s.intensity * 100).roundToInt()}%") { change(s.copy(intensity = it)) }
                                slider("Contrast", s.contrast, 0.6f..1.8f, "%.2f×".format(s.contrast)) { change(s.copy(contrast = it)) }
                                slider("Color cycling", s.colorSpeed, 0f..0.2f, if (s.colorSpeed == 0f) "Still" else "%.2f×".format(s.colorSpeed * 10)) { change(s.copy(colorSpeed = it)) }
                            }
                            s.scene.motionTab -> PatternMotion(s, change, activeControl, ::editing)
                            "Beat" -> PatternBeat(s, change, activeControl, ::editing, otherAlpha)
                            "Audio" -> {
                                Row(Modifier.fillMaxWidth().alpha(otherAlpha), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("React to audio", color = colors.text, fontSize = 13.sp)
                                        Text("Remembered for ${s.scene.title}", color = colors.muted, fontSize = 10.sp)
                                    }
                                    SettingHelp("React to audio")
                                    Switch(s.audioEnabled, { change(s.copy(audioEnabled = it)) }, Modifier.semantics { contentDescription = "React to audio" })
                                }
                                Row(Modifier.fillMaxWidth().alpha(otherAlpha), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    AudioSource.entries.forEach { source ->
                                        val selectedSource = source == s.source
                                        TextButton(
                                            onClick = { change(s.copy(source = source)) },
                                            enabled = !captureLocked,
                                            shape = KlobShape,
                                            modifier = Modifier.weight(1f)
                                                .background(if (selectedSource) colors.accentSoft else Color.Transparent, KlobShape)
                                                .border(1.dp, if (selectedSource) colors.accentBorder else colors.edge, KlobShape),
                                            contentPadding = PaddingValues(4.dp),
                                        ) {
                                            Text(source.label, fontSize = 11.sp, color = if (selectedSource) colors.accent else colors.text)
                                        }
                                    }
                                    SettingHelp("Input source")
                                    if (s.source != AudioSource.LOCAL) TextButton(onClick = if (status.running) disconnect else connect, enabled = s.audioEnabled && !connecting && !captureLocked && s.source != AudioSource.LOCAL, shape = KlobShape, contentPadding = PaddingValues(4.dp)) {
                                        Text(if (connecting) "Wait…" else if (status.running) "Stop" else "Connect", fontSize = 11.sp)
                                    }
                                }
                                if (s.source == AudioSource.LOCAL) LocalFileSettings(chooseFile, captureLocked)
                                if (s.source == AudioSource.SYSTEM) SpotifyRelayControls(captureLocked || connecting || status.running)
                                Column(Modifier.alpha(otherAlpha)) {
                                    RhythmMonitor(status.running, timing, timingNow, inputEnergy)
                                    if (!tablet && s.source != AudioSource.LOCAL) TimingControls(s, status.running, timing, change)
                                }
                                if (status.message != null) Text(status.message, color = colors.muted, fontSize = 10.sp, modifier = Modifier.alpha(otherAlpha))
                                slider("Sync offset", s.syncOffsetMs, -250f..250f, "%+.0f ms".format(s.syncOffsetMs)) { change(s.copy(syncOffsetMs = it)) }
                                slider("Input gain", s.sensitivity, 0.4f..4f, "%.1f×".format(s.sensitivity)) { change(s.copy(sensitivity = it)) }
                            }
                        }
                    }
                }
                if (!appSettings && !compactHeight) Row(Modifier.fillMaxWidth().alpha(otherAlpha), horizontalArrangement = Arrangement.SpaceBetween) {
                    SettingHelp("Saved looks")
                    TextButton(onClick = { change(s.randomLook()); notice = "New variation" }, shape = KlobShape) { Text("Shuffle", color = colors.text, fontSize = 11.sp) }
                    TextButton(onClick = { store.saveLook(s); saved = true; notice = "Look saved for ${s.scene.title}" }, shape = KlobShape) { Text("Save", color = colors.text, fontSize = 11.sp) }
                    TextButton(onClick = { change(store.loadLook(s.scene, s.source).copy(paused = s.paused)); notice = "Saved look restored" }, enabled = saved, shape = KlobShape) { Text("Recall", fontSize = 11.sp, color = if (saved) colors.text else colors.muted.copy(alpha = 0.6f)) }
                    TextButton(onClick = { change(s.resetLook()); notice = "Scene defaults restored" }, shape = KlobShape) { Text("Reset", color = colors.text, fontSize = 11.sp) }
                }
                Row(Modifier.fillMaxWidth().alpha(otherAlpha), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    if (appSettings && versionName.isNotEmpty()) {
                        Text(
                            text = "prism // v$versionName",
                            color = colors.muted,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .pointerInput(Unit) { detectTapGestures { onVersionTap() } }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                        )
                        Spacer(Modifier.weight(1f))
                    }
                    if (!appSettings && compactHeight) {
                        var actions by remember { mutableStateOf(false) }
                        Box {
                            TextButton(onClick = { actions = true }, shape = KlobShape) { Text("Look actions", color = colors.text, fontSize = 11.sp) }
                            DropdownMenu(actions, { actions = false }, shape = KlobShape, containerColor = colors.surface) {
                                DropdownMenuItem({ Text("Shuffle") }, { actions = false; change(s.randomLook()) })
                                DropdownMenuItem({ Text("Save") }, { actions = false; store.saveLook(s); saved = true })
                                DropdownMenuItem({ Text("Recall") }, { actions = false; change(store.loadLook(s.scene, s.source).copy(paused = s.paused)) }, enabled = saved)
                                DropdownMenuItem({ Text("Reset") }, { actions = false; change(s.resetLook()) })
                            }
                        }
                    }
                    TextButton(onClick = switchScope, shape = KlobShape) {
                        Text(if (appSettings) "${s.scene.title} settings" else "App settings", color = colors.accent, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun OverlaySlider(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>, formatted: String,
    steps: Int, active: String?, editing: (String?) -> Unit, change: (Float) -> Unit
) {
    val colors = KlobTheme.colors
    val interactions = remember { MutableInteractionSource() }
    val dragging by interactions.collectIsDraggedAsState()
    val alpha by animateFloatAsState(if (active == null || active == label) 1f else 0f, tween(120), label = "Slider visibility")
    LaunchedEffect(dragging) {
        if (dragging) editing(label) else if (active == label) editing(null)
    }
    Column(Modifier.fillMaxWidth().alpha(alpha).padding(top = 4.dp, bottom = 2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
            SettingHelp(label)
            Text(formatted, color = colors.accent, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
        Slider(value, onValueChange = change, onValueChangeFinished = { editing(null) }, valueRange = range, steps = steps,
            interactionSource = interactions, modifier = Modifier.fillMaxWidth().height(48.dp).semantics { contentDescription = label },
            thumb = { Box(Modifier.size(14.dp).background(colors.accent, CircleShape).border(1.dp, colors.surface, CircleShape)) },
            track = {
                Canvas(Modifier.fillMaxWidth().height(24.dp)) {
                    val fraction = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
                    val y = size.height / 2
                    drawLine(colors.line, Offset(0f, y), Offset(size.width, y), 3.dp.toPx(), StrokeCap.Butt)
                    drawLine(colors.accent, Offset(0f, y), Offset(size.width * fraction, y), 3.dp.toPx(), StrokeCap.Butt)
                }
            },
            colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent, inactiveTrackColor = colors.line))
    }
}
