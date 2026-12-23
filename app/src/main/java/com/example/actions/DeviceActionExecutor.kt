package com.example.actions

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.example.model.DeviceAction
import com.example.model.DeviceActionType
import com.example.security.DeviceLockController
import com.example.security.ScreenLockResult
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

data class ParsedAssistantResponse(
    val displayText: String,
    val action: DeviceAction?
)

object ActionTagParser {
    private val fullTag = Regex("\\[ACTION:([^\\]]+)\\]", RegexOption.IGNORE_CASE)
    private val openTagTail = Regex("\\[ACTION:?[^\\]]*$", RegexOption.IGNORE_CASE)

    fun stripForStreamingDisplay(raw: String): String {
        val cleaned = raw.replace(fullTag, "").replace(openTagTail, "")
        return cleaned.replace(Regex("\\s{2,}"), " ").trim()
    }

    fun parseFinal(raw: String): ParsedAssistantResponse {
        val found = fullTag.find(raw)
        val cleanReply = raw
            .replace(fullTag, "")
            .replace(openTagTail, "")
            .trim()
            .ifEmpty { "All set." }

        val parsedAction = found?.groupValues?.getOrNull(1)?.let(::decodePayload)
        return ParsedAssistantResponse(displayText = cleanReply, action = parsedAction)
    }

    private fun decodePayload(payload: String): DeviceAction? {
        val tokens = payload.split("|").map(String::trim)
        val actionType = tokens.firstOrNull()?.let(DeviceActionType::fromWireName) ?: return null
        val arg1 = tokens.getOrNull(1).orEmpty()
        val arg2 = tokens.getOrNull(2).orEmpty()
        val arg3 = tokens.getOrNull(3).orEmpty()

        val label = when (actionType) {
            DeviceActionType.SET_ALARM -> {
                val hh = (arg1.toIntOrNull() ?: 8).coerceIn(0, 23)
                val mm = (arg2.toIntOrNull() ?: 0).coerceIn(0, 59)
                val clock = String.format(Locale.US, "%02d:%02d", hh, mm)
                if (arg3.isEmpty()) "Alarm at $clock" else "Alarm $clock ($arg3)"
            }
            DeviceActionType.SET_TIMER -> {
                val duration = formatSeconds(arg1.toIntOrNull() ?: 60)
                if (arg2.isEmpty()) "$duration timer" else "$duration timer ($arg2)"
            }
            DeviceActionType.WEB_SEARCH -> "Web: $arg1"
            DeviceActionType.MAPS -> "Map: $arg1"
            DeviceActionType.YOUTUBE -> "Video: $arg1"
            DeviceActionType.DIAL -> if (arg1.isEmpty()) "Dialer" else "Call $arg1"
            DeviceActionType.SMS -> if (arg1.isEmpty()) "New message" else "Text $arg1"
            DeviceActionType.OPEN_SETTINGS -> settingsTitle(arg1)
            DeviceActionType.OPEN_CAMERA -> "Camera"
            DeviceActionType.OPEN_CALENDAR -> "Calendar"
            DeviceActionType.LOCK_PHONE -> "Lock Screen"
            DeviceActionType.OPEN_VOICE_LOCK -> "Voice Lock"
        }

        return DeviceAction(actionType, arg1, arg2, arg3, label)
    }

    private fun settingsTitle(section: String): String = when (section.lowercase(Locale.US)) {
        "wifi" -> "Wi-Fi Settings"
        "bluetooth" -> "Bluetooth Settings"
        "display" -> "Display Settings"
        "sound" -> "Sound Settings"
        "battery" -> "Battery Settings"
        else -> "Settings"
    }

    private fun formatSeconds(rawSeconds: Int): String {
        val total = rawSeconds.coerceAtLeast(1)
        val hrs = total / 3600
        val mins = (total % 3600) / 60
        val secs = total % 60
        val chunks = mutableListOf<String>()
        if (hrs > 0) chunks.add("${hrs}h")
        if (mins > 0) chunks.add("${mins}m")
        if (secs > 0 || chunks.isEmpty()) chunks.add("${secs}s")
        return chunks.joinToString(" ")
    }
}

sealed interface ActionExecutionResult {
    data class Success(val message: String) : ActionExecutionResult
    data class Unavailable(val message: String) : ActionExecutionResult
}

object DeviceActionExecutor {
    fun execute(context: Context, action: DeviceAction): ActionExecutionResult {
        if (action.type == DeviceActionType.LOCK_PHONE) {
            return when (val result = DeviceLockController.lockScreenNow(context)) {
                ScreenLockResult.Locked -> ActionExecutionResult.Success("Screen locked")
                ScreenLockResult.AdminNotEnabled -> ActionExecutionResult.Unavailable(
                    "Enable Screen Lock permission in the Lock tab first."
                )
                is ScreenLockResult.Failed -> ActionExecutionResult.Unavailable(result.message)
            }
        }
        if (action.type == DeviceActionType.OPEN_VOICE_LOCK) {
            return ActionExecutionResult.Success("Opening Voice Lock")
        }
        return try {
            val targetIntent = intentFor(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(targetIntent)
            ActionExecutionResult.Success("Launched ${action.summary}")
        } catch (_: ActivityNotFoundException) {
            fallbackLaunch(context, action)
        } catch (_: SecurityException) {
            ActionExecutionResult.Unavailable("Permission denied for ${action.summary}.")
        } catch (err: Exception) {
            ActionExecutionResult.Unavailable(err.localizedMessage ?: "Action failed.")
        }
    }

    private fun intentFor(action: DeviceAction): Intent = when (action.type) {
        DeviceActionType.SET_ALARM -> Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, (action.primaryArg.toIntOrNull() ?: 8).coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, (action.secondaryArg.toIntOrNull() ?: 0).coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            if (action.extraArg.isNotBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, action.extraArg)
        }
        DeviceActionType.SET_TIMER -> Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, (action.primaryArg.toIntOrNull() ?: 60).coerceAtLeast(1))
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            if (action.secondaryArg.isNotBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, action.secondaryArg)
        }
        DeviceActionType.WEB_SEARCH -> Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/search?q=${encode(action.primaryArg)}")
        )
        DeviceActionType.MAPS -> Intent(
            Intent.ACTION_VIEW,
            Uri.parse("geo:0,0?q=${encode(action.primaryArg)}")
        )
        DeviceActionType.YOUTUBE -> Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=${encode(action.primaryArg)}")
        )
        DeviceActionType.DIAL -> {
            val cleaned = action.primaryArg.filter { it.isDigit() || it in listOf('+', '*', '#') }
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned"))
        }
        DeviceActionType.SMS -> Intent(
            Intent.ACTION_SENDTO,
            Uri.parse("smsto:${Uri.encode(action.primaryArg.trim())}")
        ).apply {
            if (action.secondaryArg.isNotBlank()) putExtra("sms_body", action.secondaryArg)
        }
        DeviceActionType.OPEN_SETTINGS -> Intent(
            when (action.primaryArg.lowercase(Locale.US)) {
                "wifi" -> Settings.ACTION_WIFI_SETTINGS
                "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
                "display" -> Settings.ACTION_DISPLAY_SETTINGS
                "sound" -> Settings.ACTION_SOUND_SETTINGS
                "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
                else -> Settings.ACTION_SETTINGS
            }
        )
        DeviceActionType.OPEN_CAMERA -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        DeviceActionType.OPEN_CALENDAR -> Intent(
            Intent.ACTION_VIEW,
            Uri.parse("content://com.android.calendar/time/")
        )
        DeviceActionType.LOCK_PHONE,
        DeviceActionType.OPEN_VOICE_LOCK -> Intent(Settings.ACTION_SECURITY_SETTINGS)
    }

    private fun fallbackLaunch(context: Context, action: DeviceAction): ActionExecutionResult {
        if (action.type == DeviceActionType.MAPS) {
            return try {
                val url = "https://www.google.com/maps/search/?api=1&query=${encode(action.primaryArg)}"
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                ActionExecutionResult.Success("Opened Maps in browser")
            } catch (_: Exception) {
                ActionExecutionResult.Unavailable("No maps or browser app available.")
            }
        }
        return ActionExecutionResult.Unavailable("No compatible app found for ${action.summary}.")
    }

    private fun encode(text: String): String =
        URLEncoder.encode(text, StandardCharsets.UTF_8.name())
}
