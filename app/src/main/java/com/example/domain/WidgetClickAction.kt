package com.example.domain

enum class WidgetClickActionType(val storageValue: String) {
    NONE("NONE"),
    OPEN_APP("OPEN_APP"),
    OPEN_ACTIVITY("OPEN_ACTIVITY"),
    OPEN_FUNCTION("OPEN_FUNCTION"),
    OPEN_WEBSITE("OPEN_WEBSITE"),
    OPEN_SHORTCUT("OPEN_SHORTCUT");

    companion object {
        fun fromStorage(raw: String?): WidgetClickActionType {
            return entries.firstOrNull { it.storageValue == raw } ?: NONE
        }
    }
}

data class SupportedAppFunction(
    val id: String,
    val label: String,
    val description: String,
)

object SupportedAppFunctions {
    const val CAMERA_PHOTO = "CAMERA_PHOTO"
    const val CAMERA_VIDEO = "CAMERA_VIDEO"
    const val OPEN_SETTINGS = "OPEN_SETTINGS"
    const val WIFI_SETTINGS = "WIFI_SETTINGS"
    const val BLUETOOTH_SETTINGS = "BLUETOOTH_SETTINGS"
    const val DISPLAY_SETTINGS = "DISPLAY_SETTINGS"
    const val SOUND_SETTINGS = "SOUND_SETTINGS"
    const val SHOW_ALARMS = "SHOW_ALARMS"
    const val SET_TIMER = "SET_TIMER"
    const val OPEN_DIALER = "OPEN_DIALER"
    const val OPEN_CALENDAR = "OPEN_CALENDAR"
    const val WEB_SEARCH = "WEB_SEARCH"
    const val COMPOSE_EMAIL = "COMPOSE_EMAIL"

    val all: List<SupportedAppFunction> = listOf(
        SupportedAppFunction(CAMERA_PHOTO, "Open Camera (Photo)", "Launch camera ready to take a photo"),
        SupportedAppFunction(CAMERA_VIDEO, "Open Camera (Video)", "Launch camera ready to record video"),
        SupportedAppFunction(OPEN_SETTINGS, "System Settings", "Open Android device settings"),
        SupportedAppFunction(WIFI_SETTINGS, "Wi-Fi Settings", "Jump directly to Wi-Fi networks"),
        SupportedAppFunction(BLUETOOTH_SETTINGS, "Bluetooth Settings", "Jump directly to Bluetooth devices"),
        SupportedAppFunction(DISPLAY_SETTINGS, "Display Settings", "Open brightness and display options"),
        SupportedAppFunction(SOUND_SETTINGS, "Sound Settings", "Open volume and sound preferences"),
        SupportedAppFunction(SHOW_ALARMS, "View Alarms", "Open your clock alarms screen"),
        SupportedAppFunction(SET_TIMER, "Quick Timer", "Open the clock timer action"),
        SupportedAppFunction(OPEN_DIALER, "Phone Dialer", "Open the phone keypad"),
        SupportedAppFunction(OPEN_CALENDAR, "Calendar", "Open your calendar app"),
        SupportedAppFunction(WEB_SEARCH, "Web Search", "Launch the system search interface"),
        SupportedAppFunction(COMPOSE_EMAIL, "Compose Email", "Open your email app to write a message"),
    )

    fun labelFor(id: String?): String? = all.firstOrNull { it.id == id }?.label
}

object CornerRadiusPresets {
    const val MIN_DP = 0
    const val MAX_DP = 36

    data class Preset(val label: String, val dp: Int)

    val all: List<Preset> = listOf(
        Preset("Sharp", 0),
        Preset("Slight", 10),
        Preset("Moderate", 20),
        Preset("Heavy", 32),
    )
}
