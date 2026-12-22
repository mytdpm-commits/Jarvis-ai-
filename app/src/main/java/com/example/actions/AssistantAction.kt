package com.example.actions

import org.json.JSONObject

/**
 * Strict allowlist of supported device and assistant actions.
 * Arbitrary shell commands or unapproved operations are impossible to represent here.
 */
enum class AllowedActionType(val requiresConfirmation: Boolean, val displayLabel: String) {
    OPEN_APP(false, "Open App"),
    OPEN_CAMERA(false, "Open Camera"),
    OPEN_GALLERY(false, "Open Gallery"),
    OPEN_SETTINGS(false, "Open Settings"),
    OPEN_YOUTUBE(false, "Open YouTube"),
    OPEN_WHATSAPP(false, "Open WhatsApp"),
    OPEN_MAPS(false, "Open Maps"),
    OPEN_WEBSITE(false, "Open Website"),
    PREPARE_CALL(true, "Prepare Phone Call"),
    PREPARE_MESSAGE(true, "Prepare Message"),
    SET_ALARM(false, "Set Alarm"),
    SET_TIMER(false, "Set Timer"),
    CREATE_REMINDER(false, "Create Reminder"),
    ADJUST_VOLUME(false, "Adjust Volume"),
    MEDIA_CONTROL(false, "Media Control"),
    GET_BATTERY(false, "Check Battery"),
    GET_DEVICE_INFO(false, "Device Info"),
    LAUNCH_NAVIGATION(false, "Launch Navigation"),
    SAVE_MEMORY(false, "Save Memory"),
    RECALL_MEMORIES(false, "Recall Memories"),
    FORGET_MEMORY(true, "Forget Memory")
}

data class AssistantAction(
    val type: AllowedActionType,
    val params: Map<String, String> = emptyMap(),
    val summary: String = type.displayLabel
) {
    val requiresConfirmation: Boolean get() = type.requiresConfirmation

    companion object {
        /**
         * Parses and strictly validates an AI-generated action JSON object against the allowlist.
         */
        fun parseAndValidate(jsonText: String): AssistantAction? {
            return try {
                val obj = JSONObject(jsonText.trim())
                val rawType = obj.optString("action", "").uppercase().trim()
                val actionType = AllowedActionType.entries.firstOrNull { it.name == rawType }
                    ?: return null
                val paramsObj = obj.optJSONObject("params")
                val params = mutableMapOf<String, String>()
                if (paramsObj != null) {
                    val keys = paramsObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = paramsObj.optString(k, "").take(300)
                        if (v.isNotBlank()) params[k] = v
                    }
                }
                val summary = obj.optString("summary", actionType.displayLabel)
                    .take(120)
                    .ifBlank { actionType.displayLabel }
                AssistantAction(actionType, params, summary)
            } catch (_: Exception) {
                null
            }
        }
    }
}

data class ActionExecutionResult(
    val action: AssistantAction,
    val verifiedSuccess: Boolean,
    val message: String
)
