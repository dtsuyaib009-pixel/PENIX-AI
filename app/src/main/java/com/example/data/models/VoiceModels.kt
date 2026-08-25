package com.example.data.models

import java.util.UUID

enum class AssistantState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    EXECUTING
}

enum class DeviceActionType {
    FLASHLIGHT_ON,
    FLASHLIGHT_OFF,
    OPEN_APP,
    MAKE_CALL,
    OPEN_DIALER,
    SEND_SMS,
    OPEN_WHATSAPP,
    SET_TIMER,
    SET_ALARM,
    SEARCH_WEB,
    SEARCH_YOUTUBE,
    BATTERY_STATUS,
    OPEN_CAMERA,
    VOLUME_UP,
    VOLUME_DOWN,
    MUTE_AUDIO,
    TAKE_NOTE,
    OPEN_SETTINGS,
    NONE
}

data class ParsedCommand(
    val actionType: DeviceActionType = DeviceActionType.NONE,
    val targetParam: String = "",
    val secondaryParam: String = "",
    val speechResponse: String = "",
    val requiresConfirmation: Boolean = false
)

data class VoiceInteraction(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val userQuery: String,
    val aiResponse: String,
    val actionType: DeviceActionType = DeviceActionType.NONE,
    val actionParam: String = "",
    val actionExecutionResult: String? = null,
    val isSuccess: Boolean = true
)

data class BatteryInfo(
    val percentage: Int,
    val isCharging: Boolean,
    val statusDescription: String
)

data class AssistantNote(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class AssistantSettings(
    val handsFreeMode: Boolean = true, // Continuous auto-listen after speaking
    val voiceFeedbackEnabled: Boolean = true,
    val preferredLanguage: String = "bn-BD", // bn-BD or en-US
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val assistantName: String = "পেনিস"
)
