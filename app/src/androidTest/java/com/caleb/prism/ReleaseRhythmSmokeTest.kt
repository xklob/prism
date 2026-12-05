package com.caleb.prism

import android.Manifest
import android.content.Intent
import android.media.*
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.regex.Pattern

/** Opt-in test of the installed, signed, R8-minified release in a separate process. */
@RunWith(AndroidJUnit4::class)
class ReleaseRhythmSmokeTest {
    @Test fun signedReleaseTracksCapturedMusicAndAcceptsTimingCorrections() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("releaseSmoke") == "true")
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        val device=UiDevice.getInstance(instrumentation)
        // The persistent monitor updates continuously; accessibility need not wait for
        // the entire screen to become idle before operating a stable control.
        Configurator.getInstance().waitForIdleTimeout=300
        val evidence=File(context.getExternalFilesDir(null),"review").apply { mkdirs() }
        val app="com.caleb.prism"
        fun controls(): UiObject2? = device.findObject(By.desc("Tuning panel"))?.findObject(By.scrollable(true))
            ?: device.findObjects(By.scrollable(true)).filter { it.visibleBounds.height()>150 }
                .maxByOrNull { it.visibleBounds.centerX() }
        fun click(text: String) {
            val selector = if (text in listOf("Record session", "Stop recording")) By.desc(text) else By.text(text)
            instrumentation.uiAutomation.clearCache()
            var target=device.findObject(selector)
            if (target == null || target.visibleBounds.height()<20) {
                controls()?.fling(Direction.UP)
                SystemClock.sleep(200)
                instrumentation.uiAutomation.clearCache()
                target=device.findObject(selector)
            }
            for (attempt in 0 until 7) {
                if (target != null && target.visibleBounds.height() >= 20) break
                controls()?.scroll(Direction.DOWN,.45f)
                SystemClock.sleep(200)
                instrumentation.uiAutomation.clearCache()
                target=device.findObject(selector)
            }
            assertNotNull("Visible release action: $text",target)
            assertTrue("Enabled release action: $text",requireNotNull(target).isEnabled)
            target.click()
            SystemClock.sleep(300)
        }
        fun launch() {
            context.startActivity(Intent().setClassName(app,"$app.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            assertTrue(device.wait(Until.hasObject(By.text("prism")),10000))
            SystemClock.sleep(500)
        }
        fun audioEnabled(): Boolean {
            instrumentation.uiAutomation.clearCache()
            var control=device.findObject(By.desc("React to audio"))
            while (control != null && !control.isCheckable) control=control.parent
            return requireNotNull(control).isChecked
        }
        fun waitText(pattern: String): UiObject2 {
            controls()?.fling(Direction.UP)
            SystemClock.sleep(300)
            val end=SystemClock.elapsedRealtime()+30000
            while (SystemClock.elapsedRealtime()<end) {
                instrumentation.uiAutomation.clearCache()
                val match=device.findObject(By.text(Pattern.compile(pattern)))
                if (match != null) return match
                SystemClock.sleep(250)
            }
            throw AssertionError("Expected release text matching $pattern")
        }
        instrumentation.uiAutomation.grantRuntimePermission(app,Manifest.permission.RECORD_AUDIO)
        instrumentation.uiAutomation.grantRuntimePermission(app,Manifest.permission.POST_NOTIFICATIONS)
        device.wakeUp()
        device.setOrientationNatural()
        device.executeShellCommand("am force-stop $app")
        launch()
        click("Aurora")
        if (!audioEnabled()) device.findObject(By.desc("React to audio")).click()
        click("System audio")
        click("Connect audio")
        click("CONTINUE")
        val consent=device.wait(Until.findObject(By.res("android:id/button1")),5000)
        assertNotNull(consent)
        consent.click()
        assertTrue(device.wait(Until.hasObject(By.text("Stop")),10000))

        val bytes=instrumentation.context.assets.open("rhythm/drums128.pcm").use { it.readBytes() }
        val pcm=ShortArray(bytes.size/2).also { ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(it) }
        val track=AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_ALL).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(48000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size*2).build()
        try {
            assertEquals(pcm.size,track.write(pcm,0,pcm.size))
            track.setLoopPoints(0,pcm.size,-1)
            track.play()
            click("Tune")
            click("App settings")
            waitText("12[6789][.,][0-9] BPM")
            waitText("Beat locked · Bar locked · 4 beats")
            device.takeScreenshot(File(evidence,"release-beat-bar-lock.png"))
            click("½ BPM")
            waitText("6[34][.,][0-9] BPM")
            click("2× BPM")
            waitText("12[6789][.,][0-9] BPM")
            click("Bar starts here")
            waitText("Manual tempo · Bar aligned")
            device.takeScreenshot(File(evidence,"release-manual-alignment.png"))
            click("Auto timing")
            waitText("Beat locked · Bar locked · 4 beats")
            click("Done")
            val previousVideos=device.executeShellCommand("ls -1 /sdcard/Movies/Prism").lines().toSet()
            click("Record session")
            val startedDeadline = SystemClock.elapsedRealtime() + 10000
            while (SystemClock.elapsedRealtime() < startedDeadline) {
                instrumentation.uiAutomation.clearCache()
                if (device.hasObject(By.desc("Stop recording"))) break
                SystemClock.sleep(150)
            }
            assertTrue("Signed release starts recording shared system audio", device.hasObject(By.desc("Stop recording")))
            SystemClock.sleep(6000)
            device.takeScreenshot(File(evidence,"release-recording.png"))
            val label=device.findObject(By.text("IMMERSE"))!!.visibleBounds
            val screen=instrumentation.uiAutomation.takeScreenshot()
            try {
                var readable=0
                for (y in label.top until label.bottom) for (x in label.left until label.right) {
                    val pixel=screen.getPixel(x,y)
                    // The primary action draws near-black text on the bright green fill.
                    if ((pixel shr 16 and 255)<70 && (pixel shr 8 and 255)<70 && (pixel and 255)<70) readable++
                }
                assertTrue("Release fullscreen label remains visible while recording",readable>80)
            } finally { screen.recycle() }
            click("Stop recording")
            val savedDeadline=SystemClock.elapsedRealtime()+10000
            while (SystemClock.elapsedRealtime()<savedDeadline) {
                instrumentation.uiAutomation.clearCache()
                if (device.hasObject(By.text("Last video"))) break
                // Song/phrase status can make the main controls taller than one screen.
                controls()?.scroll(Direction.DOWN,.35f)
                SystemClock.sleep(200)
            }
            assertTrue("Signed release exposes its saved recording",device.hasObject(By.text("Last video")))
            val newVideos=device.executeShellCommand("ls -1 /sdcard/Movies/Prism").lines().filter { it !in previousVideos && it.endsWith(".mp4") }
            assertEquals("One new release recording",1,newVideos.size)
            File(evidence,"release-recording-file.txt").writeText(newVideos.single().trim()+"\n")
            click("Last video")
            SystemClock.sleep(1200)
            assertNotEquals("Saved video opens in a player", app, device.currentPackageName)
            device.pressBack()
            assertTrue(device.wait(Until.hasObject(By.text("prism")),5000))
            click("Tune")
            click("App settings")
            track.pause()
            waitText("Waiting for sound.*")
            // Stop from the main audio panel after leaving the scrollable tuning pane.
            // On tablets the persistent monitor can satisfy waitText while that pane is scrolled.
            click("Done")
            click("Stop")
            device.executeShellCommand("am force-stop $app")
            launch()
            assertTrue("Audio preference survives release restart",audioEnabled())
            assertTrue(device.hasObject(By.text("Connect audio")))
            assertFalse(device.hasObject(By.text("Stop")))
            File(evidence,"release-rhythm-smoke.txt").writeText("Signed release: captured music locked to 128 BPM and 4-beat bars; half/double tempo, manual bar alignment, auto recovery, silence, stop and cold restart passed.\n")
        } finally {
            track.release()
            device.executeShellCommand("am force-stop $app")
        }
    }
}
