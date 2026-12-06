package dev.codex.aaservershortcut

object Config {
    const val DEFAULT_HOTSPOT_SSID = ""
    const val DEFAULT_HOTSPOT_PASSWORD = ""
    const val HOTSPOT_OFF_CMD = "cmd wifi stop-softap"
    const val CAR_BT_MAC = ""

    fun hotspotOnCommand(ssid: String, password: String): String {
        if (ssid.isBlank() || password.length < 8) return ""
        return "cmd wifi start-softap ${shellQuote(ssid.trim())} wpa2 ${shellQuote(password)} -b 2"
    }

    private fun shellQuote(value: String): String = "'${value.replace("'", "'\\''")}'"
}
