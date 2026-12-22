package com.example.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AnimationQuality
import com.example.data.AssistantLanguage
import com.example.data.GeminiModelOption
import com.example.data.JarvisSettings
import com.example.ui.ConnectionTestState
import com.example.ui.dashboard.InfoRow
import com.example.ui.dashboard.hudTextFieldColors
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.HudPanel
import com.example.ui.theme.IceBlue
import com.example.ui.theme.MidnightPanel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusBadge
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    settings: JarvisSettings,
    hasElevenLabsKey: Boolean,
    geminiTestState: ConnectionTestState,
    elevenLabsTestState: ConnectionTestState,
    onSelectGeminiModel: (String) -> Unit,
    onSelectLanguage: (AssistantLanguage) -> Unit,
    onSaveElevenLabsKey: (String) -> Unit,
    onSaveElevenLabsVoice: (String, String) -> Unit,
    onSaveVoiceTuning: (Float, Float, Float) -> Unit,
    onToggleVoiceOutput: (Boolean) -> Unit,
    onToggleWakeWord: (Boolean) -> Boolean,
    onToggleMemory: (Boolean) -> Unit,
    onSelectAnimationQuality: (AnimationQuality) -> Unit,
    onToggleBatterySaver: (Boolean) -> Unit,
    onToggleScanlines: (Boolean) -> Unit,
    onTestGemini: () -> Unit,
    onTestElevenLabs: () -> Unit,
    onPreviewSpeech: () -> Unit,
    onClearAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var apiKeyInput by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }
    var voiceIdInput by remember(settings.elevenLabsVoiceId) { mutableStateOf(settings.elevenLabsVoiceId) }
    var speed by remember(settings.speechSpeed) { mutableFloatStateOf(settings.speechSpeed) }
    var stability by remember(settings.voiceStability) { mutableFloatStateOf(settings.voiceStability) }
    var similarity by remember(settings.voiceSimilarity) { mutableFloatStateOf(settings.voiceSimilarity) }
    var showWipeConfirm by remember { mutableStateOf(false) }

    val wakePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms[Manifest.permission.RECORD_AUDIO] == true) {
            onToggleWakeWord(true)
        }
    }

    val micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val locGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("CONFIGURATION", style = MaterialTheme.typography.titleLarge, color = IceBlue)

        // 1. Gemini AI Configuration
        HudPanel(title = "Gemini AI Engine", icon = Icons.Rounded.AutoAwesome) {
            Text(
                "Connected securely via Firebase AI Logic + App Check. No client-side Gemini API key is required or stored in the APK.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            GeminiModelOption.entries.forEach { option ->
                val selected = settings.geminiModel == option.modelId
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectGeminiModel(option.modelId) },
                        label = { Text(option.label, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag("model_${option.name.lowercase()}")
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(option.description, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onTestGemini,
                    enabled = !geminiTestState.testing,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    modifier = Modifier.testTag("test_gemini_button")
                ) {
                    if (geminiTestState.testing) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = PureWhite)
                        Spacer(modifier = Modifier.size(6.dp))
                    }
                    Text("TEST AI CONNECTION", style = MaterialTheme.typography.labelMedium)
                }
            }
            geminiTestState.message?.let { msg ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = when (geminiTestState.success) {
                        true -> StatusOnline
                        false -> StatusError
                        null -> TextSecondary
                    }
                )
            }
        }

        // 2. ElevenLabs Voice Integration
        HudPanel(
            title = "ElevenLabs Voice Engine",
            icon = Icons.Rounded.GraphicEq,
            headerAction = {
                StatusBadge(
                    label = if (hasElevenLabsKey) "KEY VAULTED" else "DEVICE TTS",
                    color = if (hasElevenLabsKey) StatusOnline else ElectricBlue
                )
            }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Spoken Voice Output", style = MaterialTheme.typography.bodyMedium, color = PureWhite, modifier = Modifier.weight(1f))
                Switch(
                    checked = settings.voiceOutputEnabled,
                    onCheckedChange = onToggleVoiceOutput,
                    colors = SwitchDefaults.colors(checkedThumbColor = NeonCyan)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Keys are encrypted with Android Keystore AES-256-GCM. Client-side keys cannot be completely inaccessible on rooted devices; use a backend proxy for production.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = { apiKeyInput = it },
                label = { Text(if (hasElevenLabsKey) "Replace ElevenLabs API Key" else "ElevenLabs API Key") },
                singleLine = true,
                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showApiKey = !showApiKey }) {
                        Icon(if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle key visibility", tint = NeonCyan)
                    }
                },
                colors = hudTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("elevenlabs_key_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                Button(
                    onClick = {
                        onSaveElevenLabsKey(apiKeyInput)
                        apiKeyInput = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) { Text("SAVE KEY", style = MaterialTheme.typography.labelMedium) }
                if (hasElevenLabsKey) {
                    TextButton(onClick = { onSaveElevenLabsKey("") }) {
                        Text("REMOVE", color = StatusError, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = voiceIdInput,
                onValueChange = { voiceIdInput = it },
                label = { Text("Authorized Voice ID") },
                singleLine = true,
                colors = hudTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            TextButton(onClick = { onSaveElevenLabsVoice(voiceIdInput, settings.elevenLabsModelId) }) {
                Text("SAVE VOICE ID (${settings.elevenLabsModelId})", color = NeonCyan, style = MaterialTheme.typography.labelSmall)
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text("Speed: ${String.format("%.2f", speed)}x", style = MaterialTheme.typography.labelSmall, color = IceBlue)
            Slider(
                value = speed,
                onValueChange = { speed = it },
                onValueChangeFinished = { onSaveVoiceTuning(speed, stability, similarity) },
                valueRange = 0.7f..1.2f,
                colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = ElectricBlue)
            )
            Text("Stability: ${String.format("%.2f", stability)}", style = MaterialTheme.typography.labelSmall, color = IceBlue)
            Slider(
                value = stability,
                onValueChange = { stability = it },
                onValueChangeFinished = { onSaveVoiceTuning(speed, stability, similarity) },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = ElectricBlue)
            )
            Text("Similarity Boost: ${String.format("%.2f", similarity)}", style = MaterialTheme.typography.labelSmall, color = IceBlue)
            Slider(
                value = similarity,
                onValueChange = { similarity = it },
                onValueChangeFinished = { onSaveVoiceTuning(speed, stability, similarity) },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = ElectricBlue)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onTestElevenLabs,
                    enabled = !elevenLabsTestState.testing,
                    modifier = Modifier.testTag("test_voice_button")
                ) {
                    Text("TEST VOICE API", color = NeonCyan, style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onPreviewSpeech) {
                    Text("PREVIEW SPEECH", color = IceBlue, style = MaterialTheme.typography.labelSmall)
                }
            }
            elevenLabsTestState.message?.let { msg ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = when (elevenLabsTestState.success) {
                        true -> StatusOnline
                        false -> StatusError
                        null -> TextSecondary
                    }
                )
            }
        }

        // 3. Language
        HudPanel(title = "Language Preference", icon = Icons.Rounded.Language) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistantLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = settings.language == lang,
                        onClick = { onSelectLanguage(lang) },
                        label = { Text(lang.label, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        }

        // 4. Wake Word
        HudPanel(title = "Wake Word (\"Hey Jarvis\")", icon = Icons.Rounded.Mic) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Background Wake Detection", style = MaterialTheme.typography.bodyMedium, color = PureWhite)
                    Text(
                        "Runs an on-device foreground service with a visible notification. No continuous cloud audio upload.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Switch(
                    checked = settings.wakeWordEnabled,
                    onCheckedChange = { enable ->
                        if (enable) {
                            val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                needed.add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            val allGranted = needed.all {
                                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                            }
                            if (allGranted) onToggleWakeWord(true)
                            else wakePermLauncher.launch(needed.toTypedArray())
                        } else {
                            onToggleWakeWord(false)
                        }
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = NeonCyan),
                    modifier = Modifier.testTag("wake_word_switch")
                )
            }
        }

        // 5. Visuals & Performance
        HudPanel(title = "HUD Visuals & Battery", icon = Icons.Rounded.Tune) {
            Text("Fibonacci Orb Particle Quality", style = MaterialTheme.typography.labelMedium, color = IceBlue)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnimationQuality.entries.forEach { q ->
                    FilterChip(
                        selected = settings.animationQuality == q,
                        onClick = { onSelectAnimationQuality(q) },
                        label = { Text(q.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            SettingSwitchRow("Battery Saver (Reduced Motion)", "Lowers orb particles & pulse intensity", settings.batterySaverMode, onToggleBatterySaver)
            SettingSwitchRow("Holographic Scanlines", "Subtle CRT overlay on HUD backdrop", settings.scanlinesEnabled, onToggleScanlines)
        }

        // 6. Memory & Privacy
        HudPanel(title = "Permissions & Privacy", icon = Icons.Rounded.Security) {
            SettingSwitchRow("Persistent AI Memory", "Inject relevant Room memories into prompts", settings.memoryEnabled, onToggleMemory)
            Spacer(modifier = Modifier.height(6.dp))
            InfoRow("Microphone Permission", if (micGranted) "Granted" else "Not Granted")
            InfoRow("Location Permission", if (locGranted) "Granted (Coarse)" else "Not Granted")
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("MANAGE ANDROID PERMISSIONS", color = NeonCyan, style = MaterialTheme.typography.labelMedium)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showWipeConfirm = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wipe_all_data_button")
            ) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = StatusError, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("ERASE ALL LOCAL DATA & KEYS", color = StatusError, style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            containerColor = MidnightPanel,
            title = { Text("ERASE ALL DATA?", style = MaterialTheme.typography.titleMedium, color = StatusError) },
            text = {
                Text(
                    "Deletes all conversations, memories, reminders, action logs, preferences, and encrypted keys from this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllData()
                        showWipeConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) { Text("ERASE EVERYTHING") }
            },
            dismissButton = {
                TextButton(onClick = { showWipeConfirm = false }) { Text("CANCEL", color = NeonCyan) }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = PureWhite)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = NeonCyan)
        )
    }
}
