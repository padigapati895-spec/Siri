package com.example.model

enum class AppDestination {
    AURA,
    HISTORY,
    VOICE_LOCK,
    SETTINGS
}

enum class AssistantStyle(
    val displayName: String,
    val subtitle: String,
    val instruction: String
) {
    CONCISE(
        displayName = "Concise",
        subtitle = "Crisp, quick answers built for speaking aloud",
        instruction = "Keep responses brief, natural, and conversational—typically 1 to 3 short sentences—so they sound effortless when read aloud."
    ),
    FRIENDLY(
        displayName = "Friendly",
        subtitle = "Warm, encouraging, and naturally expressive",
        instruction = "Respond with warmth, clarity, and approachable energy in 2 to 4 smooth conversational sentences."
    ),
    EXPERT(
        displayName = "Detailed",
        subtitle = "Deeper explanations when you want full context",
        instruction = "Give clear, well-structured, accurate answers with helpful context while avoiding bloated markdown symbols."
    )
}

enum class DeviceActionType(val wireName: String, val label: String) {
    SET_ALARM("SET_ALARM", "Set Alarm"),
    SET_TIMER("SET_TIMER", "Start Timer"),
    WEB_SEARCH("WEB_SEARCH", "Web Search"),
    MAPS("MAPS", "Open Maps"),
    YOUTUBE("YOUTUBE", "YouTube Search"),
    DIAL("DIAL", "Open Dialer"),
    SMS("SMS", "Draft Message"),
    OPEN_SETTINGS("OPEN_SETTINGS", "Open Settings"),
    OPEN_CAMERA("OPEN_CAMERA", "Open Camera"),
    OPEN_CALENDAR("OPEN_CALENDAR", "Open Calendar"),
    LOCK_PHONE("LOCK_PHONE", "Lock Phone"),
    OPEN_VOICE_LOCK("OPEN_VOICE_LOCK", "Voice Lock");

    companion object {
        fun fromWireName(name: String): DeviceActionType? =
            entries.firstOrNull { it.wireName.equals(name.trim(), ignoreCase = true) }
    }
}

data class DeviceAction(
    val type: DeviceActionType,
    val primaryArg: String = "",
    val secondaryArg: String = "",
    val extraArg: String = "",
    val summary: String = type.label
)

enum class AssistantPhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR
}

data class ActiveExchange(
    val userPrompt: String = "",
    val assistantReply: String = "",
    val action: DeviceAction? = null,
    val actionExecutedMessage: String? = null,
    val errorMessage: String? = null,
    val isStreaming: Boolean = false
)

data class QuickPrompt(
    val text: String,
    val tag: String
)

val DEFAULT_QUICK_PROMPTS = listOf(
    QuickPrompt("Lock my phone", "Lock"),
    QuickPrompt("Set a 5 minute timer", "Timer"),
    QuickPrompt("Set an alarm for 7:30 AM", "Alarm"),
    QuickPrompt("Open Wi-Fi settings", "Settings"),
    QuickPrompt("What's a quick 15-minute dinner idea?", "Ideas"),
    QuickPrompt("Find coffee shops nearby on maps", "Maps"),
    QuickPrompt("Explain black holes like I'm 10", "Learn"),
    QuickPrompt("Draft a polite text saying I'm running 10 minutes late", "Draft")
)
