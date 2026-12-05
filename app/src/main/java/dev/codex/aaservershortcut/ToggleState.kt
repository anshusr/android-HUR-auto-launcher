package dev.codex.aaservershortcut

object ToggleState {
    @Volatile var mode: String? = null
    @Volatile var armedAt: Long = 0L

    @Synchronized fun arm(value: String) {
        mode = value
        armedAt = System.currentTimeMillis()
    }

    @Synchronized fun isFresh(value: String, timestamp: Long): Boolean =
        mode == value && armedAt == timestamp && System.currentTimeMillis() - timestamp <= 10_000L

    @Synchronized fun clear(value: String, timestamp: Long) {
        if (mode == value && armedAt == timestamp) mode = null
    }
}
