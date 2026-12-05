package com.caleb.prism

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.klob.design.KlobShape
import io.klob.design.KlobTheme
import io.klob.design.KlobThemeMode
import kotlinx.coroutines.delay
import kotlin.math.*

private val VisualizerBackdrop = Color(0xFF171717)

@Composable
fun PrismApp(
    settings: VisualSettings, renderError: String?, connecting: Boolean,
    createSurface: () -> PrismSurface, onChange: (VisualSettings) -> Unit,
    onConnect: () -> Unit, onDisconnect: () -> Unit, onChooseFile: () -> Unit, onImmersive: (Boolean) -> Unit,
    recording: SessionRecorder, onRecord: () -> Unit,
    onOpenRecording: (SavedRecording) -> Unit, onShareRecording: (SavedRecording) -> Unit,
    songAssistant: SongAssistant, looks: LookLibrary, crowd: CrowdClient, crowdInvitation: String,
    onCrowdJoin: (String, Boolean) -> Unit, onCrowdLeave: () -> Unit, onCrowdBrightness: (Float) -> Unit,
    themeMode: KlobThemeMode = KlobThemeMode.System,
    onThemeMode: (KlobThemeMode) -> Unit = {},
    capturePrompt: CapturePrompt? = null,
    onCapturePrompt: (Boolean) -> Unit = {},
    rainbowOn: Boolean = false,
    onVersionTap: () -> Unit = {},
    onTextFieldFocusChanged: (Boolean) -> Unit = {},
) {
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var tuning by rememberSaveable { mutableStateOf(false) }
    var crowdOpen by rememberSaveable { mutableStateOf(false) }
    var tuningTab by rememberSaveable { mutableStateOf("Geometry") }
    var appSettings by rememberSaveable { mutableStateOf(false) }
    val controlsScroll = rememberScrollState()
    val sceneScroll = rememberLazyListState(initialFirstVisibleItemIndex = Scene.entries.indexOf(settings.scene))
    LaunchedEffect(settings.scene) { sceneScroll.animateScrollToItem(Scene.entries.indexOf(settings.scene)) }
    val density = LocalDensity.current
    val context = LocalContext.current
    val reducedMotion = remember(context, rainbowOn) { isReducedMotion(context) }
    val rainbowPhase = rememberRainbowPhase(rainbowOn, reducedMotion)
    var topControlsHeight by remember { mutableStateOf(100.dp) }
    var settingsMinimized by rememberSaveable { mutableStateOf(false) }
    var timingMinimized by rememberSaveable { mutableStateOf(true) }
    var surface by remember { mutableStateOf<PrismSurface?>(null) }
    var measuredFps by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(fullscreen) { while (!fullscreen) { measuredFps = surface?.engine?.measuredFps ?: 0f; delay(500) } }
    val status by AudioEngine.status.collectAsStateWithLifecycle()
    val recordingState by recording.state.collectAsStateWithLifecycle()
    val crowdStatus by crowd.status.collectAsStateWithLifecycle()
    val player by NowPlaying.controls.collectAsStateWithLifecycle()
    val songState by songAssistant.state.collectAsStateWithLifecycle()
    val fileState by LocalAudio.state.collectAsStateWithLifecycle()
    var waveformHeight by remember { mutableStateOf(120.dp) }
    LaunchedEffect(fullscreen) { onImmersive(fullscreen) }
    LaunchedEffect(crowdInvitation) { if (crowdInvitation.isNotBlank()) { crowdOpen = true; fullscreen = false; tuning = false } }
    BackHandler(fullscreen || tuning || crowdOpen) {
        if (crowdOpen) crowdOpen = false else if (tuning) tuning = false else fullscreen = false
    }
    KlobTheme(mode = themeMode, fontFamily = SpaceGrotesk, rainbow = rainbowOn) {
        val colors = KlobTheme.colors
        CompositionLocalProvider(
            LocalPrismRainbow provides rainbowOn,
            LocalPrismRainbowPhase provides rainbowPhase,
            LocalTextFieldFocusChanged provides onTextFieldFocusChanged,
        ) {
            BoxWithConstraints(Modifier.fillMaxSize().background(VisualizerBackdrop)) {
                val landscape = maxWidth > maxHeight
                val tablet = minOf(maxWidth, maxHeight) >= 600.dp
                val compact = landscape && !tablet
                val showWaveform = settings.source == AudioSource.LOCAL && fileState.ready &&
                    (fileState.waveform ?: tablet) && !crowdOpen && !crowdStatus.connected
                val bottomInset = if (showWaveform) waveformHeight + 12.dp else 0.dp
                val showPlayback = !crowdOpen && !crowdStatus.connected
                val hudSlotWidth = ((maxWidth - 48.dp) / 2).coerceAtMost(if (tablet) 206.dp else 260.dp)
                AndroidView(
                    factory = { createSurface().also { surface = it } },
                    update = { it.update(settings); it.updateCrowd(crowd) },
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    Modifier.fillMaxSize()
                        .semantics {
                            contentDescription = "${settings.scene.title} visualizer. Drag to move the scene."
                            if (fullscreen) onClick(label = "Return to controls") {
                                fullscreen = false
                                true
                            }
                        }
                        .pointerInput(fullscreen) { detectTapGestures { if (fullscreen) fullscreen = false } }
                        .pointerInput(Unit) {
                            detectDragGestures(onDragEnd = { surface?.engine?.touchX = 0f; surface?.engine?.touchY = 0f }) { change, _ ->
                                change.consume()
                                surface?.engine?.touchX = change.position.x / size.width * 2 - 1
                                surface?.engine?.touchY = -(change.position.y / size.height * 2 - 1)
                            }
                        }
                )
                if (fullscreen) return@BoxWithConstraints
                AnimatedVisibility(!tuning && !crowdOpen, enter = fadeIn(), exit = fadeOut()) {
                    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(bottom = bottomInset).padding(16.dp)
                        .padding(top = topControlsHeight + 12.dp)) {
                        val sidePanel = landscape || tablet
                        val panelWidth = if (sidePanel) Modifier.width(if (tablet) (maxWidth * .35f).coerceIn(320.dp, 364.dp) else 340.dp) else Modifier.fillMaxWidth()
                        val panelHeight = if (sidePanel) maxHeight else minOf(maxHeight, (maxHeight + topControlsHeight + 12.dp) * .68f)
                        if (!tablet || !settingsMinimized || crowdStatus.connected) Column(
                            Modifier.align(if (sidePanel) Alignment.BottomEnd else Alignment.BottomCenter)
                                .then(panelWidth).heightIn(max = panelHeight)
                                .prismPanel()
                                .semantics { contentDescription = "Pattern controls panel" }.padding(12.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    if (!compact) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("prism", color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                        Text("//", color = colors.accent, fontSize = 11.sp, modifier = Modifier.clearAndSetSemantics {})
                                        Text(if (crowdStatus.connected) "Crowd" else if (settings.paused) "Paused" else if (!settings.audioEnabled) "Ambient" else if (status.running) "Audio on" else "Audio ready",
                                            color = colors.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(if (crowdStatus.connected) crowdStatus.phase else settings.scene.title,
                                        color = colors.text, fontSize = if (landscape && !tablet) 16.sp else 20.sp,
                                        fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                if (tablet && !crowdStatus.connected) TextButton(onClick = { settingsMinimized = true }, shape = KlobShape,
                                    modifier = Modifier.semantics { contentDescription = "Minimize settings" }) {
                                    Text("Minimize ›", color = colors.text, fontSize = 11.sp)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Column(Modifier.weight(1f, fill = false).verticalScroll(controlsScroll)
                                .semantics { contentDescription = "Pattern controls content" }) {
                                if (!crowdStatus.connected) {
                                    if (!landscape && !tablet) Text(settings.scene.subtitle, color = colors.muted, fontSize = 12.sp,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    val selectedIndex = Scene.entries.indexOf(settings.scene)
                                    if (!compact && !tablet) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Patterns", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                        Text("${selectedIndex + 1} / ${Scene.entries.size}", color = colors.muted, fontSize = 11.sp)
                                        IconButton(onClick = { onChange(settings.copy(scene = Scene.entries[selectedIndex - 1], paused = false)) },
                                            enabled = selectedIndex > 0, modifier = Modifier.semantics { contentDescription = "Previous pattern" }) {
                                            Text("‹", color = if (selectedIndex > 0) colors.text else colors.muted.copy(alpha = .4f), fontSize = 25.sp)
                                        }
                                        IconButton(onClick = { onChange(settings.copy(scene = Scene.entries[selectedIndex + 1], paused = false)) },
                                            enabled = selectedIndex < Scene.entries.lastIndex, modifier = Modifier.semantics { contentDescription = "Next pattern" }) {
                                            Text("›", color = if (selectedIndex < Scene.entries.lastIndex) colors.text else colors.muted.copy(alpha = .4f), fontSize = 25.sp)
                                        }
                                    }
                                    if (tablet) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Scene.entries.chunked(2).forEach { pair ->
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    pair.forEach { scene ->
                                                        SceneCard(scene, scene == settings.scene, compact = true, modifier = Modifier.weight(1f)) {
                                                            onChange(settings.copy(scene = scene, paused = false))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    } else LazyRow(state = sceneScroll, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(Scene.entries, key = { it.id }) { scene ->
                                            SceneCard(scene, scene == settings.scene, compact) { onChange(settings.copy(scene = scene, paused = false)) }
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text("React to audio", color = colors.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                        SettingHelp("React to audio")
                                        Switch(settings.audioEnabled, { onChange(settings.copy(audioEnabled = it)) },
                                            Modifier.semantics { contentDescription = "React to audio" })
                                    }
                                } else Text(crowdStatus.message, color = colors.text, fontSize = 13.sp)
                                if (settings.audioEnabled && (!crowdStatus.connected || crowdStatus.source)) {
                                    AudioPanel(settings.source, status, connecting, { onChange(settings.copy(source = it)) }, onConnect, onDisconnect, recordingState.busy, tablet)
                                    if (!tablet && settings.source != AudioSource.LOCAL) SongMonitor(songAssistant) { appSettings = true; tuningTab = "Song"; tuning = true }
                                }
                                if (!crowdStatus.connected) RecordingLibrary(recordingState, onOpenRecording, onShareRecording)
                            }
                            HorizontalDivider(Modifier.padding(vertical = 8.dp), thickness = 1.dp, color = colors.line)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (!crowdStatus.connected) SmallAction(if (settings.paused) "Play" else "Pause", if (settings.paused) "play" else "pause") { onChange(settings.copy(paused = !settings.paused)) }
                                OutlinedButton(
                                    onClick = { if (crowdStatus.connected) crowdOpen = true else { appSettings = false; tuningTab = settings.scene.shapeTab; tuning = true } },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    shape = KlobShape,
                                    border = BorderStroke(1.dp, colors.edge),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.text),
                                ) {
                                    Glyph("tune", Modifier.size(18.dp), colors.text)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (crowdStatus.connected) "Crowd" else "Tune", color = colors.text, fontSize = 12.sp)
                                }
                                Button(
                                    onClick = { fullscreen = true },
                                    modifier = Modifier.weight(1.2f).heightIn(min = 48.dp),
                                    shape = KlobShape,
                                    border = klobPrimaryButtonBorder(),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    colors = klobPrimaryButtonColors(),
                                ) {
                                    Glyph("expand", Modifier.size(17.dp), colors.onBrandGreen)
                                    Spacer(Modifier.width(6.dp))
                                    Text("IMMERSE", color = colors.onBrandGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                                if (compact && !crowdStatus.connected) {
                                    var more by remember { mutableStateOf(false) }
                                    Box {
                                        IconButton(onClick = { more = true }, modifier = Modifier.semantics { contentDescription = "More app controls" }) { Text("⋮", color = colors.text, fontSize = 22.sp) }
                                        DropdownMenu(more, { more = false }, shape = KlobShape, containerColor = floatingSurface()) {
                                            DropdownMenuItem({ Text("App settings") }, { more = false; appSettings = true; tuningTab = "Audio"; tuning = true })
                                            DropdownMenuItem({ Text("Join crowd show") }, { more = false; crowdOpen = true })
                                        }
                                    }
                                }
                            }
                            if (!compact && !crowdStatus.connected) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { appSettings = true; tuningTab = "Audio"; tuning = true }, shape = KlobShape, modifier = Modifier.weight(1f)) { Text("App settings", fontSize = 12.sp) }
                                TextButton(onClick = { crowdOpen = true }, shape = KlobShape, modifier = Modifier.weight(1f)) { Text("Join crowd show", fontSize = 12.sp) }
                            }
                        }
                        if (tablet && settingsMinimized && !crowdStatus.connected) SidebarHandle("Settings", false,
                            { settingsMinimized = false }, Modifier.align(Alignment.CenterEnd))
                    }
                }
                if (renderError != null) Text(
                    renderError,
                    Modifier.align(Alignment.Center).padding(30.dp)
                        .background(colors.errorSoft, KlobShape)
                        .border(1.dp, colors.error, KlobShape)
                        .padding(20.dp),
                    color = colors.error,
                )
                if (crowdOpen) CrowdOverlay(crowd, crowdStatus, crowdInvitation, onCrowdJoin, onCrowdLeave, onCrowdBrightness) { crowdOpen = false }
                if (tuning) TuningOverlay(
                    settings, status, connecting, onChange, onConnect, onDisconnect,
                    fps = { surface?.engine?.measuredFps ?: 0f }, dismiss = { tuning = false }, captureLocked = recordingState.busy,
                    songAssistant = songAssistant, initialTab = tuningTab, tablet = tablet,
                    appSettings = appSettings, switchScope = { appSettings = !appSettings; tuningTab = if (appSettings) "Audio" else settings.scene.shapeTab },
                    minimized = settingsMinimized, onMinimize = { settingsMinimized = !settingsMinimized },
                    performance = { surface?.engine?.qualityReport ?: RenderQualityReport() }, looks = looks, topControlsHeight = topControlsHeight,
                    bottomInset = bottomInset, chooseFile = onChooseFile,
                    themeMode = themeMode, onThemeMode = onThemeMode, onVersionTap = onVersionTap,
                )
                val showTiming = tablet && settings.audioEnabled && settings.source != AudioSource.LOCAL && !crowdStatus.connected
                val showMonitor = tablet && settings.tabletMonitor && (status.running || (settings.source == AudioSource.LOCAL && fileState.ready))
                if (!crowdOpen && (showTiming || showMonitor)) {
                    Column(Modifier.align(Alignment.BottomStart).safeDrawingPadding()
                        .padding(start = 12.dp, top = topControlsHeight + 24.dp, bottom = bottomInset + 12.dp)
                        .width((maxWidth * .29f).coerceIn(164.dp, 272.dp)).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom)) {
                        if (showTiming) TimingSidebar(settings, status.running, onChange,
                            Modifier.weight(1f, fill = false).then(if (timingMinimized) Modifier else Modifier.fillMaxWidth()),
                            minimized = timingMinimized, onMinimize = { timingMinimized = !timingMinimized })
                        if (showMonitor) TabletMonitor(songAssistant, Modifier.fillMaxWidth(), local = settings.source == AudioSource.LOCAL)
                    }
                }
                Row(Modifier.align(Alignment.TopCenter).fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(Modifier.fillMaxWidth().onSizeChanged { topControlsHeight = with(density) { it.height.toDp() } },
                        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        if (showPlayback && settings.source == AudioSource.LOCAL) LocalPlaybackControls(onChooseFile, recordingState.busy, Modifier.width(hudSlotWidth))
                        else if (showPlayback && (!tablet || (songState.notificationAccess && player != null))) PlaybackControls(songState.notificationAccess, Modifier.width(hudSlotWidth))
                        else Spacer(Modifier.weight(1f))
                        if ((compact || tablet) && !crowdStatus.connected && !crowdOpen) Row(Modifier.width(if (tablet) 228.dp else hudSlotWidth),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            SessionRecordControl(recordingState, status.source.takeIf { status.running }, connecting, onRecord,
                                { recording.stop() }, Modifier.weight(1f))
                            FrameRateBadge(measuredFps.roundToInt())
                        } else Column(Modifier.widthIn(max = hudSlotWidth), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!crowdStatus.connected && !crowdOpen) SessionRecordControl(recordingState,
                                status.source.takeIf { status.running }, connecting, onRecord, { recording.stop() }, Modifier.fillMaxWidth())
                            FrameRateBadge(measuredFps.roundToInt())
                        }
                    }
                }
                if (showWaveform) TrackWaveform(recordingState.busy, tablet,
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp)
                        .onSizeChanged { waveformHeight = with(density) { it.height.toDp() } })
                if (!recordingState.busy && recordingState.message != null) {
                    Snackbar(
                        Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(horizontal = 16.dp).padding(top = topControlsHeight + 24.dp),
                        shape = KlobShape,
                        containerColor = floatingSurface(),
                        contentColor = colors.text,
                        actionContentColor = colors.accent,
                        action = { TextButton(onClick = recording::dismissMessage, shape = KlobShape) { Text("Dismiss") } }
                    ) {
                        Text(recordingState.message!!)
                    }
                    LaunchedEffect(recordingState.message) { delay(6000); recording.dismissMessage() }
                }
            }
            capturePrompt?.let { prompt ->
                AlertDialog(
                    onDismissRequest = { onCapturePrompt(false) },
                    shape = KlobShape,
                    containerColor = floatingSurface(),
                    titleContentColor = colors.text,
                    textContentColor = colors.text,
                    title = { Text(if (prompt.source == AudioSource.SYSTEM) "Connect System Audio" else "Microphone Already In Use") },
                    text = { Text(prompt.message) },
                    confirmButton = {
                        Button(onClick = { onCapturePrompt(true) }, shape = KlobShape, colors = klobPrimaryButtonColors(), border = klobPrimaryButtonBorder()) {
                            Text("CONTINUE")
                        }
                    },
                    dismissButton = { TextButton(onClick = { onCapturePrompt(false) }, shape = KlobShape) { Text("Cancel") } },
                )
            }
        }
    }
}

@Composable private fun FrameRateBadge(fps: Int) {
    val colors = KlobTheme.colors
    Text("$fps FPS", modifier = Modifier.prismPanel(0.94f).padding(horizontal = 12.dp, vertical = 6.dp)
        .semantics { contentDescription = "Current frame rate $fps FPS" },
        color = colors.text, fontSize = 14.sp, style = readoutStyle(), fontWeight = FontWeight.Medium, maxLines = 1)
}

@Composable private fun SceneCard(scene: Scene, selected: Boolean, compact: Boolean = false, modifier: Modifier = Modifier, click: () -> Unit) {
    val colors = KlobTheme.colors
    val labelScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    Column(modifier.width((if (scene == Scene.KALEIDOSCOPE) 128.dp else 112.dp) * labelScale)
        .height(if (compact) 48.dp else 90.dp).clip(KlobShape)
        .background(if (selected) colors.accentSoft else colors.hover)
        .border(1.dp, if (selected) colors.accentBorder else colors.edge, KlobShape)
        .selectable(selected, onClick = click, role = Role.RadioButton)
        .semantics { contentDescription = "Pattern ${scene.title}" }.padding(10.dp)) {
        if (!compact) {
            Box(Modifier.weight(1f).fillMaxWidth().background(VisualizerBackdrop), contentAlignment = Alignment.Center) {
                SceneMotif(scene, Modifier.fillMaxSize().padding(4.dp))
            }
            Spacer(Modifier.height(6.dp))
        }
        Row(Modifier.then(if (compact) Modifier.fillMaxHeight() else Modifier), verticalAlignment = Alignment.CenterVertically) {
            Text(scene.title, fontSize = 12.sp, color = if (selected) colors.accent else colors.text,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (selected) Box(Modifier.size(5.dp).background(colors.accent, CircleShape))
        }
    }
}

@Composable private fun SceneMotif(scene: Scene, modifier: Modifier) {
    Canvas(modifier) {
        val c = scene.accent
        val center = Offset(size.width / 2, size.height / 2)
        val radius = min(size.width, size.height) * 0.46f
        when (scene) {

            Scene.WORMHOLE -> for (i in 1..6) drawCircle(c.copy(alpha = i / 7f), radius * i / 6f, center + Offset((6-i) * 1.8f, 0f), style = Stroke(1.2.dp.toPx()))

            Scene.KALEIDOSCOPE -> for (depth in 0..3) {
                val r = radius * (1f - depth * .23f)
                drawRect(c.copy(alpha = .9f - depth * .16f), center - Offset(r, r * .7f),
                    Size(r * 2, r * 1.4f), style = Stroke(1.2.dp.toPx()))
                for (x in listOf(-1f, 1f)) for (y in listOf(-1f, 1f)) {
                    val corner = center + Offset(x * r, y * r * .7f)
                    drawLine(c.copy(alpha = .4f), corner, center, 1.dp.toPx())
                }
            }
            Scene.MANDELBROT -> {
                val path=Path()
                for (i in 0..120) {
                    val a=i*2*PI/120
                    val x=center.x+(cos(a)*.5-cos(2*a)*.25).toFloat()*radius*1.7f
                    val y=center.y+(sin(a)*.5-sin(2*a)*.25).toFloat()*radius*1.7f
                    if (i==0) path.moveTo(x,y) else path.lineTo(x,y)
                }
                path.close(); drawPath(path,c,style=Stroke(1.5.dp.toPx()))
                drawCircle(c.copy(alpha=.7f),radius*.33f,center-Offset(radius,0f),style=Stroke(1.2.dp.toPx()))
            }
            else -> for (ring in 1..3) {
                val path = Path()
                for (i in 0..180) {
                    val a = i * 2 * PI / 180
                    val r = radius * ring / 3f * (0.76 + 0.24 * cos(a * 6))
                    val x = center.x + cos(a).toFloat() * r.toFloat()
                    val y = center.y + sin(a).toFloat() * r.toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, c.copy(alpha = 0.25f + ring * 0.22f), style = Stroke(1.3.dp.toPx()))
            }
        }
    }
}

@Composable private fun AudioPanel(source: AudioSource, status: CaptureStatus, connecting: Boolean, onSource: (AudioSource) -> Unit, onConnect: () -> Unit, onDisconnect: () -> Unit, captureLocked: Boolean, tablet: Boolean) {
    val colors = KlobTheme.colors
    val connectRow = remember { BringIntoViewRequester() }
    // Choosing System audio adds rows above the connect action, so bring it back into view after each source change.
    LaunchedEffect(tablet, source) { if (!tablet) { withFrameNanos { }; connectRow.bringIntoView() } }
    var energy by remember { mutableFloatStateOf(0f) }
    var rhythm by remember { mutableStateOf(RhythmState()) }
    var timingNow by remember { mutableDoubleStateOf(0.0) }
    var silentSeconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(status.running, tablet) {
        var quietTicks = 0
        while (!tablet && status.running) {
            energy = AudioEngine.levels.energy
            rhythm = AudioEngine.rhythm
            timingNow = System.nanoTime()/1e9
            quietTicks = if (energy < 0.015f) quietTicks + 1 else 0
            silentSeconds = quietTicks / 10
            delay(100)
        }
        energy = 0f; silentSeconds = 0; rhythm = RhythmState()
    }
    Column(Modifier.fillMaxWidth().clip(KlobShape).background(colors.hover).border(1.dp, colors.line, KlobShape).padding(if (tablet) 8.dp else 14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AudioSource.entries.forEach { item ->
                val selected = source == item
                Row(
                    Modifier.weight(1f).clip(KlobShape)
                        .background(if (selected) colors.accentSoft else Color.Transparent)
                        .border(1.dp, if (selected) colors.accentBorder else colors.edge, KlobShape)
                        .selectable(selected, enabled = !captureLocked, onClick = { onSource(item) }, role = Role.RadioButton)
                        .heightIn(min = 48.dp).padding(horizontal = if (tablet) 4.dp else 9.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (!tablet) {
                        Glyph(if (item == AudioSource.MICROPHONE) "mic" else "audio", Modifier.size(14.dp), if (selected) colors.accent else colors.muted)
                        Spacer(Modifier.width(7.dp))
                    }
                    Text(item.label, color = if (selected) colors.accent else colors.text, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
        if (source == AudioSource.LOCAL) {
            LocalFileSettings(onConnect, captureLocked)
            return@Column
        }
        if (!tablet && source == AudioSource.SYSTEM) SpotifyRelayControls(captureLocked || connecting || status.running)
        Spacer(Modifier.height(if (tablet) 2.dp else 10.dp))
        Row(Modifier.bringIntoViewRequester(connectRow), verticalAlignment = Alignment.CenterVertically) {
            if (tablet) Spacer(Modifier.weight(1f)) else Text(if (source == AudioSource.SYSTEM) "Device playback" else "Microphone input", color = colors.muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            SettingHelp("Input source")
            TextButton(onClick = if (status.running) onDisconnect else onConnect, enabled = !connecting && !captureLocked, shape = KlobShape, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                Text(if (captureLocked) "Input locked" else if (connecting) "Connecting…" else if (status.running) "Stop" else "Connect audio", fontSize = 11.sp)
            }
        }
        if (tablet) {
            status.message?.let { Text(it, color = colors.muted, fontSize = 11.sp) }
            return@Column
        }
        RhythmMonitor(status.running, rhythm, timingNow, energy, details = false)
        val feedback = RhythmFeedback.from(status.running, rhythm, timingNow)
        val helper = status.message ?: if (status.running && rhythm.signalPresent && !feedback.barReady) feedback.help else if (source == AudioSource.SYSTEM) {
            if (status.running && silentSeconds >= 5) {
                if (AudioEngine.inputRms < .000001f) "Connected, but Android is sending silence. Pause and resume playback. If it stays silent, use Microphone; the player may block capture."
                else "Playback is reaching prism at a very low level. Raise media volume or input gain."
            }
            else "Follows device playback, even with headphones. Some apps block capture."
        } else "Reacts to sound around you. Online song identification is optional."
        Text(helper, color = colors.muted, fontSize = 10.sp, lineHeight = 15.sp)
    }
}

@Composable private fun SmallAction(label: String, glyph: String, onClick: () -> Unit) {
    val colors = KlobTheme.colors
    Box(Modifier.size(48.dp).clip(KlobShape).background(colors.hover).border(1.dp, colors.edge, KlobShape)
        .clickable(role = Role.Button, onClickLabel = label, onClick = onClick).semantics { contentDescription = label }, contentAlignment = Alignment.Center) { Glyph(glyph, Modifier.size(18.dp), colors.text) }
}

@Composable private fun Glyph(name: String, modifier: Modifier, color: Color) {
    Canvas(modifier) {
        val w = size.width; val h = size.height; val stroke = 1.6.dp.toPx()
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, Offset(x1*w, y1*h), Offset(x2*w, y2*h), stroke, StrokeCap.Round)
        when (name) {
            "pause" -> { line(.32f,.17f,.32f,.83f); line(.68f,.17f,.68f,.83f) }
            "play" -> drawPath(Path().apply { moveTo(.25f*w,.12f*h); lineTo(.83f*w,.5f*h); lineTo(.25f*w,.88f*h); close() }, color)
            "expand" -> { line(.05f,.35f,.05f,.05f); line(.05f,.05f,.35f,.05f); line(.65f,.05f,.95f,.05f); line(.95f,.05f,.95f,.35f); line(.05f,.65f,.05f,.95f); line(.05f,.95f,.35f,.95f); line(.65f,.95f,.95f,.95f); line(.95f,.95f,.95f,.65f) }
            "tune" -> { for (i in 0..2) { val x = .2f + i*.3f; val y = if (i == 1) .65f else .35f; line(x,.05f,x,.95f); drawCircle(color, w*.105f, Offset(x*w,y*h)) } }
            "audio" -> { for (i in 0..4) { val x = .1f + i*.2f; val half = if(i==2) .45f else if(i%2==1) .27f else .13f; line(x,.5f-half,x,.5f+half) } }
            "mic" -> { drawRoundRect(color, Offset(w*.34f,h*.03f), Size(w*.32f,h*.58f), androidx.compose.ui.geometry.CornerRadius(w*.16f), style=Stroke(stroke)); drawArc(color,0f,180f,false,Offset(w*.16f,h*.23f),Size(w*.68f,h*.53f),style=Stroke(stroke)); line(.5f,.78f,.5f,.98f); line(.3f,.98f,.7f,.98f) }
        }
    }
}
