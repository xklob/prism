package com.caleb.prism

/** Keys recognized by the hidden rainbow easter egg. */
enum class KonamiKey { UP, DOWN, LEFT, RIGHT, B, A, ESCAPE, OTHER }

/** Result of handling a single key-down event. */
data class KonamiKeyResult(
    val active: Boolean,
    val consume: Boolean,
)

/** Holds the 7-tap version-label counter and the Konami key sequence. */
class KonamiEasterEgg(
    private val tapTarget: Int = 7,
    private val tapWindowMs: Long = 3_000L,
) {
    var active: Boolean = false
        private set

    private var tapCount: Int = 0
    private var firstTapMs: Long = 0L
    private val entered = ArrayDeque<KonamiKey>(SEQUENCE.size)

    fun onVersionTap(nowMs: Long): Boolean {
        if (tapCount == 0 || nowMs < firstTapMs || nowMs - firstTapMs > tapWindowMs) {
            tapCount = 0
            firstTapMs = nowMs
        }
        tapCount += 1
        if (tapCount >= tapTarget) {
            toggle()
        }
        return active
    }

    fun onKeyDown(key: KonamiKey): KonamiKeyResult {
        if (key == KonamiKey.ESCAPE) {
            entered.clear()
            if (active) {
                active = false
                tapCount = 0
                return KonamiKeyResult(active = false, consume = true)
            }
            return KonamiKeyResult(active = false, consume = false)
        }
        if (key == KonamiKey.OTHER) {
            entered.clear()
            return KonamiKeyResult(active = active, consume = false)
        }
        entered.addLast(key)
        while (entered.isNotEmpty() && !matchesPrefix()) {
            entered.removeFirst()
        }
        if (entered.size == SEQUENCE.size) {
            toggle()
            return KonamiKeyResult(active = active, consume = true)
        }
        return KonamiKeyResult(active = active, consume = false)
    }

    fun exit(): Boolean {
        entered.clear()
        tapCount = 0
        active = false
        return active
    }

    fun resetKeys() {
        entered.clear()
    }

    private fun toggle() {
        entered.clear()
        tapCount = 0
        active = !active
    }

    private fun matchesPrefix(): Boolean {
        var index = 0
        for (key in entered) {
            if (key != SEQUENCE[index]) return false
            index++
        }
        return true
    }

    companion object {
        val SEQUENCE = listOf(
            KonamiKey.UP, KonamiKey.UP,
            KonamiKey.DOWN, KonamiKey.DOWN,
            KonamiKey.LEFT, KonamiKey.RIGHT,
            KonamiKey.LEFT, KonamiKey.RIGHT,
            KonamiKey.B, KonamiKey.A,
        )
    }
}
