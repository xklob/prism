package com.caleb.prism

import android.annotation.SuppressLint
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.ClipData
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.WindowManager
import io.klob.design.KlobThemeMode
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var store: SettingsStore
    private lateinit var looks: LookLibrary
    private var settings by mutableStateOf(VisualSettings())
    private var renderError by mutableStateOf<String?>(null)
    private var connecting by mutableStateOf(false)
    private var surface: PrismSurface? = null
    private var resumeMicrophone = false
    private lateinit var recording: SessionRecorder
    private lateinit var songAssistant: SongAssistant
    private lateinit var crowd: CrowdClient
    private var crowdInvitation by mutableStateOf("")
    private var pendingCrowdJoin: Pair<String, Boolean>? = null
    private var foreground = false
    private var unlockedOrientation: Int? = null
    private var capturePrompt by mutableStateOf<CapturePrompt?>(null)
    private var themeMode by mutableStateOf(KlobThemeMode.System)
    private val easterEgg = KonamiEasterEgg()
    private var rainbowOn by mutableStateOf(false)
    private var immersive = false
    private val rainbowBack = RainbowBackExit(this) { switchRainbow(easterEgg.exit()) }
    private var textFieldFocused = false

    private fun wantsAudio() = (!crowd.connected || crowd.source) && ((settings.audioEnabled && !settings.paused) || recording.state.value.busy)

    private val audioFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !recording.state.value.busy) {
            changeSettings(settings.copy(source = AudioSource.LOCAL, audioEnabled = true, paused = false))
            LocalAudio.load(uri)
        }
    }

    private val wifiPermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        val granted = results[if (Build.VERSION.SDK_INT >= 33) Manifest.permission.NEARBY_WIFI_DEVICES else Manifest.permission.ACCESS_FINE_LOCATION] == true
        val pending = pendingCrowdJoin
        pendingCrowdJoin = null
        if (granted && pending != null) joinCrowd(pending.first, pending.second)
        else crowd.message("Wi-Fi permission was declined. Join the hotspot in Android Settings and turn off automatic Wi-Fi joining.")
    }

    private val audioPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        connecting = false
        if (granted && wantsAudio()) connectAudio()
        else if (!granted) {
            recording.stop("Recording needs audio permission. You can allow it in Android Settings.")
            AudioEngine.report("Audio permission was declined. You can allow it in Android Settings, or enjoy an ambient scene.")
        }
    }
    private val playbackPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        connecting = false
        if (result.resultCode == Activity.RESULT_OK && result.data != null && wantsAudio() && settings.source == AudioSource.SYSTEM) {
            try {
                ContextCompat.startForegroundService(this, Intent(this, PlaybackCaptureService::class.java).putExtra("consent", result.data).putExtra("spotifyRelay", SpotifyRelay.enabled))
            } catch (_: Exception) {
                AudioEngine.report("Couldn't connect system audio. Reopen prism and try again.")
                recording.stop("Couldn't connect system audio. Try recording again.")
            }
        } else if (result.resultCode != Activity.RESULT_OK) {
            SpotifyRelay.stop()
            recording.stop("System audio recording was canceled.")
            AudioEngine.report("System audio wasn't connected. Tap Connect audio whenever you're ready.")
        }
    }
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        connecting = false
        if (wantsAudio() && settings.source == AudioSource.SYSTEM) requestSystemProjection()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        SpotifyRelay.init(this)
        LocalAudio.init(this)
        themeMode = PrismThemePrefs.load(this)
        store = SettingsStore(this)
        crowd = CrowdClient(this)
        if (intent.data?.scheme == "prism" && intent.data?.host == "crowd") crowdInvitation = intent.dataString.orEmpty()
        songAssistant = SongAssistant(this)
        recording = SessionRecorder(this) {
            if (!isDestroyed) {
                unlockedOrientation?.let { requestedOrientation = it }
                unlockedOrientation = null
                if (settings.source != AudioSource.LOCAL && (!settings.audioEnabled || settings.paused || (!foreground && settings.source == AudioSource.MICROPHONE))) {
                    disconnectAudio()
                    resumeMicrophone = !foreground && settings.audioEnabled && !settings.paused && settings.source == AudioSource.MICROPHONE
                }
                updateWakeLock()
            }
        }
        settings = store.load()
        AudioEngine.sensitivity = settings.sensitivity
        AudioEngine.beatsPerBar = settings.beatsPerBar
        looks = LookLibrary(store, { settings }, ::applyLook)
        if (AudioEngine.status.value.running && AudioEngine.status.value.source in listOf(AudioSource.SYSTEM, AudioSource.LOCAL)) {
            settings = settings.copy(source = AudioEngine.status.value.source!!, audioEnabled = true)
        }
        lifecycleScope.launch { recording.state.collect { LocalAudio.recordingLocked = it.busy } }
        updateWakeLock()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    looks.tick(AudioEngine.timingSample, System.nanoTime() / 1e9,
                        AudioEngine.status.value.running && !crowd.connected,
                        AudioEngine.captureEpoch.toLong() + AudioEngine.songTimingRevision + AudioEngine.manualTimingRevision)
                    delay(20)
                }
            }
        }
        lifecycleScope.launch {
            AudioEngine.status.collect { status ->
                if (status.running) prepareRecording()
                else if (recording.state.value.source != null && recording.state.value.busy) {
                    recording.stop("Audio disconnected. The recording was stopped.")
                }
            }
        }
        setContent {
            PrismApp(settings, renderError, connecting,
                createSurface = {
                    PrismSurface(this) { error -> runOnUiThread { renderError = error } }.also {
                        surface = it; it.update(settings); it.updateCrowd(crowd)
                        it.post { prepareRecording() }
                    }
                },
                onChange = ::changeSettings,
                onConnect = ::requestAudioConnection,
                onChooseFile = ::chooseAudioFile,
                onDisconnect = ::disconnectAudio,
                onImmersive = ::updateImmersive,
                recording = recording,
                onRecord = ::startRecording,
                onOpenRecording = { openRecording(it, false) },
                onShareRecording = { openRecording(it, true) }, songAssistant = songAssistant,
                looks = looks, crowd = crowd, crowdInvitation = crowdInvitation, onCrowdJoin = ::joinCrowd,
                onCrowdLeave = ::leaveCrowd, onCrowdBrightness = ::crowdBrightness,
                themeMode = themeMode,
                onThemeMode = { mode -> themeMode = mode; PrismThemePrefs.save(this, mode) },
                capturePrompt = capturePrompt, onCapturePrompt = ::answerCapturePrompt,
                rainbowOn = rainbowOn,
                onVersionTap = { switchRainbow(easterEgg.onVersionTap(SystemClock.uptimeMillis())) },
                onTextFieldFocusChanged = { focused -> textFieldFocused = focused; if (focused) easterEgg.resetKeys() }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.data?.scheme == "prism" && intent.data?.host == "crowd") crowdInvitation = intent.dataString.orEmpty()
    }

    private fun joinCrowd(text: String, automaticWifi: Boolean) {
        if (recording.state.value.busy) { crowd.message("Finish recording before joining a show."); return }
        try {
            val invite = CrowdInvitation.parse(text)
            if (automaticWifi && invite.ssid != null) {
                val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.NEARBY_WIFI_DEVICES else Manifest.permission.ACCESS_FINE_LOCATION
                if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                    pendingCrowdJoin = text to automaticWifi
                    wifiPermission.launch(if (Build.VERSION.SDK_INT >= 33) arrayOf(permission)
                        else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    return
                }
            }
            looks.cancel()
            crowd.join(text, automaticWifi)
            if (invite.source) changeSettings(settings.copy(audioEnabled = true, paused = false))
            else disconnectAudio()
            surface?.updateCrowd(crowd)
            crowdBrightness(crowd.brightness)
            updateWakeLock()
        } catch (error: Exception) { crowd.message(error.message ?: "Couldn't join the show.") }
    }

    private fun leaveCrowd() {
        crowd.leave(); surface?.updateCrowd(crowd)
        window.attributes = window.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }
        updateWakeLock()
    }

    private fun crowdBrightness(value: Float) {
        crowd.brightness = value.coerceIn(.1f, 1f)
        window.attributes = window.attributes.apply { screenBrightness = crowd.brightness }
    }

    private fun changeSettings(next: VisualSettings) {
        if (recording.state.value.busy && next.source != settings.source) return
        val resolved = if (next.scene != settings.scene) {
            store.save(settings)
            store.loadScene(next.scene, next.source).copy(paused = next.paused)
        } else next
        // Resolve the destination's saved audio toggle before deciding whether to retain capture.
        if (!recording.state.value.busy && (resolved.source != settings.source ||
            (resolved.source != AudioSource.LOCAL && (!resolved.audioEnabled || resolved.paused)))) disconnectAudio()
        if (resolved.source != settings.source && settings.source == AudioSource.LOCAL) LocalAudio.cancelAnalysis()
        settings = resolved
        AudioEngine.sensitivity = resolved.sensitivity
        AudioEngine.beatsPerBar = resolved.beatsPerBar
        store.save(resolved)
        surface?.update(resolved)
        updateWakeLock()
    }

    private fun applyLook(look: VisualSettings, seconds: Float) {
        if (crowd.connected) return
        store.save(settings)
        settings = look.keepingSession(settings)
        store.save(settings)
        surface?.transitionTo(settings, seconds)
    }

    private fun chooseAudioFile() {
        if (recording.state.value.busy || crowd.connected) return
        disconnectAudio()
        audioFile.launch(arrayOf("audio/*"))
    }

    private fun requestAudioConnection() {
        if (settings.source == AudioSource.LOCAL) { chooseAudioFile(); return }
        if (connecting || recording.state.value.busy || !settings.audioEnabled || (crowd.connected && !crowd.source)) return
        if (AudioEngine.status.value.running && AudioEngine.status.value.source == settings.source) return
        val source = settings.source
        val message = CapturePreflight.warning(this, source, AudioEngine.audioSessionId)
        if (message == null) { connectAudio(); return }
        if (capturePrompt != null) return
        capturePrompt = CapturePrompt(source, message)
    }

    private fun answerCapturePrompt(proceed: Boolean) {
        val prompt = capturePrompt ?: return
        capturePrompt = null
        if (proceed && settings.source == prompt.source) connectAudio()
    }

    private fun connectAudio() {
        if (settings.source == AudioSource.LOCAL) { LocalAudio.play(); return }
        if (crowd.connected && !crowd.source) return
        if (recording.state.value.busy) return
        if (connecting || (!settings.audioEnabled && !recording.state.value.busy)) return
        if (settings.paused && !recording.state.value.busy) changeSettings(settings.copy(paused = false))
        if (AudioEngine.status.value.running && AudioEngine.status.value.source == settings.source) {
            prepareRecording()
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            connecting = true
            audioPermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (settings.source == AudioSource.SYSTEM && SpotifyRelay.enabled && !SpotifyRelay.prepared) {
            connecting = true
            SpotifyRelay.prepare { ready ->
                connecting = false
                if (ready && !isDestroyed && wantsAudio() && settings.source == AudioSource.SYSTEM) connectAudio()
                else if (ready) SpotifyRelay.stop()
            }
            return
        }
        AudioEngine.sensitivity = settings.sensitivity
        AudioEngine.beatsPerBar = settings.beatsPerBar
        if (settings.source == AudioSource.MICROPHONE) {
            stopService(Intent(this, PlaybackCaptureService::class.java))
            AudioEngine.startMicrophone(this)
        } else {
            if (AudioEngine.status.value.running && AudioEngine.status.value.source == AudioSource.SYSTEM) return
            AudioEngine.stop()
            val capturePrefs = getSharedPreferences("capture", MODE_PRIVATE)
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED && !capturePrefs.getBoolean("notificationsAsked", false)) {
                capturePrefs.edit().putBoolean("notificationsAsked", true).apply()
                connecting = true
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else requestSystemProjection()
        }
    }

    private fun requestSystemProjection() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        // Device-wide consent is needed to follow music from another app.
        val intent = if (Build.VERSION.SDK_INT >= 34) manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
            else manager.createScreenCaptureIntent()
        connecting = true
        playbackPermission.launch(intent)
    }

    private fun disconnectAudio() {
        connecting = false
        resumeMicrophone = false
        LocalAudio.pause()
        stopService(Intent(this, LocalAudioService::class.java))
        SpotifyRelay.stop()
        AudioEngine.stop()
        stopService(Intent(this, PlaybackCaptureService::class.java))
    }

    private fun startRecording() {
        if (crowd.connected) { crowd.message("Leave the show before starting a local recording."); return }
        if (recording.state.value.busy || connecting) return
        // Snapshot the active capture. Recording never switches sources or opens a microphone.
        val capture = AudioEngine.status.value
        recording.request(capture.source.takeIf { capture.running })
        prepareRecording()
        updateWakeLock()
    }

    private fun prepareRecording() {
        if (!foreground || recording.state.value.phase != RecordingPhase.CONNECTING) return
        val view = surface ?: return
        if (view.width == 0 || view.height == 0) return
        if (recording.state.value.source != null && !AudioEngine.status.value.running) return
        if (unlockedOrientation == null) {
            unlockedOrientation = requestedOrientation
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        }
        recording.prepare(view)
    }

    private fun openRecording(saved: SavedRecording, share: Boolean) {
        try {
            val intent = if (share) Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, saved.uri)
                clipData = ClipData.newRawUri(saved.name, saved.uri)
            } else Intent(Intent.ACTION_VIEW).setDataAndType(saved.uri, "video/mp4")
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(if (share) Intent.createChooser(intent, "Share prism recording") else intent)
        } catch (_: Exception) {
            android.widget.Toast.makeText(this, "Find your recording in Movies/Prism using Photos or Files.", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    /** The one switch for the hidden effect, so Back always has a way out of it. */
    private fun switchRainbow(on: Boolean) {
        rainbowOn = on
        syncRainbowBack()
    }

    // Immerse shows only the visual, so the effect is out of sight there and Back should leave Immerse.
    private fun syncRainbowBack() = rainbowBack.setActive(rainbowOn && !immersive)

    private fun updateImmersive(fullscreen: Boolean) {
        immersive = fullscreen
        syncRainbowBack()
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (fullscreen) controller.hide(WindowInsetsCompat.Type.systemBars())
        else controller.show(WindowInsetsCompat.Type.systemBars())
    }

    private fun updateWakeLock() {
        if (settings.paused && !recording.state.value.busy && !crowd.connected) window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onResume() {
        super.onResume()
        foreground = true
        crowd.setForeground(true)
        surface?.onResume()
        if (resumeMicrophone && settings.audioEnabled && settings.source == AudioSource.MICROPHONE && !settings.paused) {
            resumeMicrophone = false
            requestAudioConnection()
        }
        prepareRecording()
    }

    override fun onPause() {
        foreground = false
        crowd.setForeground(false)
        if (recording.state.value.busy) recording.stop()
        surface?.onPause()
        if (AudioEngine.status.value.source == AudioSource.MICROPHONE) {
            resumeMicrophone = true
            AudioEngine.stop()
        }
        super.onPause()
    }

    // androidx marks this override on ComponentActivity as library-restricted. It is the plain platform key hook.
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (rainbowBack.onKeyEvent(event)) return true
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            if (textFieldFocused || currentFocus?.onCheckIsTextEditor() == true) {
                easterEgg.resetKeys()
            } else if (!event.hasNoModifiers()) {
                easterEgg.resetKeys()
            } else {
                val key = when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> KonamiKey.UP
                    KeyEvent.KEYCODE_DPAD_DOWN -> KonamiKey.DOWN
                    KeyEvent.KEYCODE_DPAD_LEFT -> KonamiKey.LEFT
                    KeyEvent.KEYCODE_DPAD_RIGHT -> KonamiKey.RIGHT
                    KeyEvent.KEYCODE_B, KeyEvent.KEYCODE_BUTTON_B -> KonamiKey.B
                    KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_BUTTON_A -> KonamiKey.A
                    KeyEvent.KEYCODE_ESCAPE -> KonamiKey.ESCAPE
                    else -> KonamiKey.OTHER
                }
                val result = easterEgg.onKeyDown(key)
                switchRainbow(result.active)
                if (result.consume) return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onDestroy() {
        rainbowBack.setActive(false)
        crowd.close()
        songAssistant.close()
        recording.stop()
        if (isFinishing) { disconnectAudio(); LocalAudio.cancelAnalysis() }
        surface = null
        super.onDestroy()
    }
}
