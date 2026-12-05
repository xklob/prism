package com.caleb.prism

import org.junit.Assert.*
import org.junit.Test

class KonamiEasterEggTest {
    @Test fun sevenQuickTapsToggleRainbowInBothDirections() {
        val egg = KonamiEasterEgg()
        for (i in 0 until 6) {
            assertFalse(egg.onVersionTap(1_000L + i * 200L))
        }
        assertTrue(egg.onVersionTap(2_200L))
        assertTrue(egg.active)

        for (i in 0 until 6) {
            assertTrue(egg.onVersionTap(5_000L + i * 150L))
        }
        assertFalse(egg.onVersionTap(5_900L))
        assertFalse(egg.active)
    }

    @Test fun tapsOutsideThreeSecondWindowResetCounter() {
        val egg = KonamiEasterEgg()
        for (i in 0 until 6) {
            assertFalse(egg.onVersionTap(1_000L + i * 200L))
        }
        // Seventh tap arrives after 3000 ms from the first tap: starts a fresh window.
        assertFalse(egg.onVersionTap(4_001L))
        assertFalse(egg.active)
        for (i in 1..5) {
            assertFalse(egg.onVersionTap(4_001L + i * 200L))
        }
        assertTrue(egg.onVersionTap(5_201L))
    }

    @Test fun keySequenceTogglesAndOnlyConsumesFinalKey() {
        val egg = KonamiEasterEgg()
        val sequence = KonamiEasterEgg.SEQUENCE
        for (i in 0 until sequence.lastIndex) {
            val result = egg.onKeyDown(sequence[i])
            assertFalse("Key $i should not activate", result.active)
            assertFalse("Key $i should not be consumed", result.consume)
        }
        val finalResult = egg.onKeyDown(sequence.last())
        assertTrue(finalResult.active)
        assertTrue(finalResult.consume)

        // Repeating the sequence toggles back off and consumes only the final key.
        for (i in 0 until sequence.lastIndex) {
            val result = egg.onKeyDown(sequence[i])
            assertTrue(result.active)
            assertFalse(result.consume)
        }
        val offResult = egg.onKeyDown(sequence.last())
        assertFalse(offResult.active)
        assertTrue(offResult.consume)
    }

    @Test fun overlappingLeadingUpStillMatchesSequence() {
        val egg = KonamiEasterEgg()
        assertFalse(egg.onKeyDown(KonamiKey.UP).consume)
        for (i in 0 until KonamiEasterEgg.SEQUENCE.lastIndex) {
            assertFalse(egg.onKeyDown(KonamiEasterEgg.SEQUENCE[i]).consume)
        }
        val result = egg.onKeyDown(KonamiEasterEgg.SEQUENCE.last())
        assertTrue(result.active)
        assertTrue(result.consume)
    }

    @Test fun escapeExitsAndConsumesOnlyWhileActive() {
        val egg = KonamiEasterEgg()
        val idleEscape = egg.onKeyDown(KonamiKey.ESCAPE)
        assertFalse(idleEscape.active)
        assertFalse(idleEscape.consume)

        KonamiEasterEgg.SEQUENCE.forEach { egg.onKeyDown(it) }
        assertTrue(egg.active)

        val activeEscape = egg.onKeyDown(KonamiKey.ESCAPE)
        assertFalse(activeEscape.active)
        assertTrue(activeEscape.consume)
    }

    @Test fun unrelatedKeyClearsPartialProgressAndExitTurnsOff() {
        val egg = KonamiEasterEgg()
        egg.onKeyDown(KonamiKey.UP)
        egg.onKeyDown(KonamiKey.UP)
        assertFalse(egg.onKeyDown(KonamiKey.OTHER).consume)
        for (key in KonamiEasterEgg.SEQUENCE.drop(2)) {
            assertFalse(egg.onKeyDown(key).active)
        }
        assertFalse(egg.active)

        KonamiEasterEgg.SEQUENCE.forEach { egg.onKeyDown(it) }
        assertTrue(egg.active)
        assertFalse(egg.exit())
        assertFalse(egg.active)
    }
}
