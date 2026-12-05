package dev.codex.aaservershortcut

object ToggleState {
    @Volatile var mode: String? = null
    @Volatile var armedAt: Long = 0L

    @Synchronized fun arm(value: String) {
        mode = value
        armedAt = System.currentTimeMillis()
    }

    @Synchronized fun consumeIfFresh(): String? {
        val result = mode
        if (result == null || System.currentTimeMillis() - armedAt > 10_000L) {
            mode = null
            return null
        }
        mode = null
        return result
    }
}
