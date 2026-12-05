package dev.codex.aaservershortcut

object Config {
    // The shell start-softap command is invoked without arguments so it cannot replace
    // the user's hotspot name or security settings. Unsupported devices use the UI fallback.
    const val HOTSPOT_ON_CMD = "cmd wifi start-softap"
    const val HOTSPOT_OFF_CMD = "cmd wifi stop-softap"
    const val CAR_BT_MAC = ""
}
