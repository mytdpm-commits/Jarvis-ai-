package com.example.actions

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import com.example.data.SystemTelemetryProvider
import com.example.memory.MemoryCategory
import com.example.memory.MemoryRepository

/**
 * Safely executes only allowlisted Android actions using standard Intents and system services.
 * Never claims success unless verified via Intent resolution or system API readback.
 */
class ActionExecutor(
    private val context: Context,
    private val memoryRepository: MemoryRepository,
    private val telemetryProvider: SystemTelemetryProvider
) {

    suspend fun execute(action: AssistantAction): ActionExecutionResult {
        return try {
            when (action.type) {
                AllowedActionType.OPEN_CAMERA -> {
                    launchIntent(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), action, "Opened camera.")
                }
                AllowedActionType.OPEN_GALLERY -> {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        type = "image/*"
                    }
                    launchIntent(intent, action, "Opened gallery.")
                }
                AllowedActionType.OPEN_SETTINGS -> {
                    launchIntent(Intent(Settings.ACTION_SETTINGS), action, "Opened device settings.")
                }
                AllowedActionType.OPEN_YOUTUBE -> {
                    val query = action.params["query"]
                    val intent = if (!query.isNullOrBlank()) {
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}"))
                    } else {
                        context.packageManager.getLaunchIntentForPackage("com.google.android.youtube")
                            ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com"))
                    }
                    launchIntent(intent, action, if (query.isNullOrBlank()) "Opened YouTube." else "Opened YouTube search for '$query'.")
                }
                AllowedActionType.OPEN_WHATSAPP -> {
                    val intent = context.packageManager.getLaunchIntentForPackage("com.whatsapp")
                        ?: return fail(action, "WhatsApp is not installed on this device.")
                    launchIntent(intent, action, "Opened WhatsApp.")
                }
                AllowedActionType.OPEN_MAPS -> {
                    val query = action.params["query"].orEmpty()
                    val uri = if (query.isNotBlank()) Uri.parse("geo:0,0?q=${Uri.encode(query)}") else Uri.parse("geo:0,0")
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        setPackage("com.google.android.apps.maps")
                    }
                    if (intent.resolveActivity(context.packageManager) != null) {
                        launchIntent(intent, action, "Opened Google Maps.")
                    } else {
                        val fallback = Intent(Intent.ACTION_VIEW, uri)
                        launchIntent(fallback, action, "Opened maps.")
                    }
                }
                AllowedActionType.LAUNCH_NAVIGATION -> {
                    val dest = action.params["destination"].orEmpty().trim()
                    if (dest.isEmpty()) return fail(action, "Missing navigation destination.")
                    val uri = Uri.parse("google.navigation:q=${Uri.encode(dest)}")
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        setPackage("com.google.android.apps.maps")
                    }
                    launchIntent(intent, action, "Launched navigation to $dest.")
                }
                AllowedActionType.OPEN_WEBSITE -> {
                    val rawUrl = action.params["url"].orEmpty().trim()
                    if (rawUrl.isEmpty()) return fail(action, "No URL specified.")
                    val safeUrl = if (rawUrl.startsWith("https://")) rawUrl
                    else if (rawUrl.startsWith("http://")) rawUrl.replaceFirst("http://", "https://")
                    else "https://$rawUrl"
                    val parsed = Uri.parse(safeUrl)
                    if (parsed.scheme != "https" || parsed.host.isNullOrBlank()) {
                        return fail(action, "Invalid or unsafe URL rejected.")
                    }
                    launchIntent(Intent(Intent.ACTION_VIEW, parsed), action, "Opened ${parsed.host}.")
                }
                AllowedActionType.OPEN_APP -> {
                    val appName = action.params["name"].orEmpty().trim()
                    if (appName.isEmpty()) return fail(action, "No app name provided.")
                    val resolved = findInstalledAppIntent(appName)
                        ?: return fail(action, "Could not find installed app '$appName'.")
                    launchIntent(resolved, action, "Opened $appName.")
                }
                AllowedActionType.PREPARE_CALL -> {
                    val number = action.params["number"].orEmpty().replace(Regex("[^0-9+*#]"), "")
                    if (number.isEmpty()) return fail(action, "No valid phone number provided.")
                    launchIntent(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")), action, "Prepared dialer for $number.")
                }
                AllowedActionType.PREPARE_MESSAGE -> {
                    val recipient = action.params["recipient"].orEmpty().replace(Regex("[^0-9+]"), "")
                    val body = action.params["message"].orEmpty()
                    val uri = Uri.parse("smsto:${Uri.encode(recipient)}")
                    val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                        if (body.isNotBlank()) putExtra("sms_body", body)
                    }
                    launchIntent(intent, action, "Opened messaging composer.")
                }
                AllowedActionType.SET_ALARM -> {
                    val hour = action.params["hour"]?.toIntOrNull()?.coerceIn(0, 23) ?: 6
                    val minute = action.params["minute"]?.toIntOrNull()?.coerceIn(0, 59) ?: 0
                    val label = action.params["label"].orEmpty().ifBlank { "JARVIS Alarm" }
                    val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_HOUR, hour)
                        putExtra(AlarmClock.EXTRA_MINUTES, minute)
                        putExtra(AlarmClock.EXTRA_MESSAGE, label)
                        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    }
                    val formatted = String.format("%02d:%02d", hour, minute)
                    launchIntent(intent, action, "Opened alarm setup for $formatted ($label).")
                }
                AllowedActionType.SET_TIMER -> {
                    val seconds = action.params["seconds"]?.toIntOrNull()?.coerceIn(1, 86400) ?: 60
                    val label = action.params["label"].orEmpty().ifBlank { "JARVIS Timer" }
                    val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                        putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                        putExtra(AlarmClock.EXTRA_MESSAGE, label)
                        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    }
                    launchIntent(intent, action, "Opened timer setup for ${seconds}s.")
                }
                AllowedActionType.CREATE_REMINDER -> {
                    val title = action.params["title"].orEmpty().trim()
                    val timeLabel = action.params["time"].orEmpty().ifBlank { "Today" }
                    if (title.isEmpty()) return fail(action, "Reminder title is empty.")
                    memoryRepository.addReminder(title, timeLabel)
                    memoryRepository.logAction(action.type.name, "$title ($timeLabel)", "EXECUTED")
                    ActionExecutionResult(action, true, "Reminder saved: '$title' ($timeLabel).")
                }
                AllowedActionType.ADJUST_VOLUME -> {
                    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                        ?: return fail(action, "Audio service unavailable.")
                    val direction = action.params["direction"].orEmpty().lowercase()
                    when (direction) {
                        "up", "increase" -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                        "down", "decrease" -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                        "mute" -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                        "unmute" -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                        else -> {
                            val pct = action.params["percent"]?.toIntOrNull()
                            if (pct != null) {
                                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                val target = (max * pct.coerceIn(0, 100) / 100)
                                audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
                            } else {
                                return fail(action, "Unrecognized volume command.")
                            }
                        }
                    }
                    val cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                    val pctNow = cur * 100 / max
                    memoryRepository.logAction(action.type.name, "Media volume $pctNow%", "EXECUTED")
                    ActionExecutionResult(action, true, "Media volume adjusted to $pctNow%.")
                }
                AllowedActionType.MEDIA_CONTROL -> {
                    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                        ?: return fail(action, "Audio service unavailable.")
                    val cmd = action.params["command"].orEmpty().lowercase()
                    val keyCode = when (cmd) {
                        "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
                        "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
                        "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
                        "previous", "prev" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                        "stop" -> KeyEvent.KEYCODE_MEDIA_STOP
                        else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                    }
                    audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
                    audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
                    memoryRepository.logAction(action.type.name, "Media $cmd", "EXECUTED")
                    ActionExecutionResult(action, true, "Dispatched media command: $cmd.")
                }
                AllowedActionType.GET_BATTERY -> {
                    val t = telemetryProvider.snapshot()
                    val state = if (t.isCharging) "charging" else "on battery"
                    memoryRepository.logAction(action.type.name, "${t.batteryPercent}% ($state)", "EXECUTED")
                    ActionExecutionResult(action, true, "Battery is at ${t.batteryPercent}% ($state, ${t.batteryTempC}°C).")
                }
                AllowedActionType.GET_DEVICE_INFO -> {
                    val t = telemetryProvider.snapshot()
                    memoryRepository.logAction(action.type.name, t.deviceModel, "EXECUTED")
                    ActionExecutionResult(
                        action,
                        true,
                        "${t.deviceModel} running ${t.androidVersion}. Battery ${t.batteryPercent}%, RAM ${String.format("%.1f", t.availableRamGb)}/${String.format("%.1f", t.totalRamGb)} GB free, Storage ${String.format("%.1f", t.availableStorageGb)} GB free."
                    )
                }
                AllowedActionType.SAVE_MEMORY -> {
                    val content = action.params["content"].orEmpty().trim()
                    val title = action.params["title"].orEmpty().trim()
                    val catName = action.params["category"].orEmpty().uppercase()
                    val cat = MemoryCategory.entries.firstOrNull { it.name == catName } ?: MemoryCategory.FACT
                    if (content.isEmpty()) return fail(action, "Memory content is empty.")
                    memoryRepository.saveMemory(title, content, cat)
                    memoryRepository.logAction(action.type.name, title.ifBlank { content.take(40) }, "EXECUTED")
                    ActionExecutionResult(action, true, "Saved to memory: ${title.ifBlank { content }}.")
                }
                AllowedActionType.RECALL_MEMORIES -> {
                    val memories = memoryRepository.retrieveRelevantMemories(action.params["query"].orEmpty(), 8)
                    val summary = if (memories.isEmpty()) {
                        "No memories saved yet."
                    } else {
                        memories.joinToString("\n") { "• ${it.title}: ${it.content}" }
                    }
                    memoryRepository.logAction(action.type.name, "Recalled ${memories.size} memories", "EXECUTED")
                    ActionExecutionResult(action, true, summary)
                }
                AllowedActionType.FORGET_MEMORY -> {
                    val kw = action.params["keyword"].orEmpty().trim()
                    if (kw.isEmpty()) return fail(action, "No memory keyword provided.")
                    val deleted = memoryRepository.deleteMemoryByKeyword(kw)
                    memoryRepository.logAction(action.type.name, "Deleted $deleted matching '$kw'", "EXECUTED")
                    ActionExecutionResult(
                        action,
                        deleted > 0,
                        if (deleted > 0) "Removed $deleted matching memory item(s)." else "No memories matched '$kw'."
                    )
                }
            }
        } catch (e: Exception) {
            fail(action, e.localizedMessage ?: "Action failed.")
        }
    }

    private suspend fun launchIntent(intent: Intent, action: AssistantAction, successMessage: String): ActionExecutionResult {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
            memoryRepository.logAction(action.type.name, successMessage, "EXECUTED")
            ActionExecutionResult(action, true, successMessage)
        } else {
            fail(action, "No app available on this device to handle ${action.type.displayLabel}.")
        }
    }

    private fun findInstalledAppIntent(queryName: String): Intent? {
        val needle = queryName.lowercase().trim()
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(mainIntent, 0)
        val match = apps.firstOrNull {
            val label = it.loadLabel(pm).toString().lowercase()
            label == needle || label.contains(needle)
        }
        return match?.activityInfo?.packageName?.let { pm.getLaunchIntentForPackage(it) }
    }

    private suspend fun fail(action: AssistantAction, msg: String): ActionExecutionResult {
        memoryRepository.logAction(action.type.name, msg, "FAILED")
        return ActionExecutionResult(action, false, msg)
    }
}
