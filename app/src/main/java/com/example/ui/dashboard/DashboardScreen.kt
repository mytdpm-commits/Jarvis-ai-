package com.example.ui.dashboard

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.actions.AllowedActionType
import com.example.actions.AssistantAction
import com.example.data.JarvisSettings
import com.example.data.SystemTelemetry
import com.example.memory.ActionLog
import com.example.memory.MemoryEntry
import com.example.memory.ReminderItem
import com.example.ui.WeatherUiState
import com.example.ui.orb.FibonacciOrb
import com.example.ui.orb.OrbState
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ExpandableHudPanel
import com.example.ui.theme.HudPanel
import com.example.ui.theme.IceBlue
import com.example.ui.theme.MidnightPanel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusBadge
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.voice.SpeechState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    orbState: OrbState,
    amplitude: Float,
    frequencyBands: List<Float>,
    settings: JarvisSettings,
    telemetry: SystemTelemetry,
    weatherState: WeatherUiState,
    memories: List<MemoryEntry>,
    reminders: List<ReminderItem>,
    recentActions: List<ActionLog>,
    latestUserText: String,
    latestAssistantText: String,
    streamingText: String,
    speechState: SpeechState,
    isSpeaking: Boolean,
    statusBanner: String?,
    onDismissBanner: () -> Unit,
    onStartVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onStopSpeaking: () -> Unit,
    onQuickAction: (AssistantAction) -> Unit,
    onAddReminder: (String, String) -> Unit,
    onToggleReminder: (ReminderItem) -> Unit,
    onDeleteReminder: (ReminderItem) -> Unit,
    onNavigateToChat: () -> Unit,
    onNavigateToMemory: () -> Unit,
    onNavigateToWeather: () -> Unit,
    onNavigateToSystem: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartVoice()
    }

    fun triggerMic() {
        when (orbState) {
            OrbState.LISTENING -> onStopVoice()
            OrbState.SPEAKING -> {
                onStopSpeaking()
                val granted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) onStartVoice() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
            else -> {
                val granted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) onStartVoice() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    // Live ticking clock
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    val timeText = remember(nowMs) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMs)) }
    val dateText = remember(nowMs) { SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(Date(nowMs)).uppercase() }

    // Expandable panel states
    var expSystem by remember { mutableStateOf(false) }
    var expMemories by remember { mutableStateOf(false) }
    var expReminders by remember { mutableStateOf(false) }
    var expWeather by remember { mutableStateOf(false) }
    var expNetwork by remember { mutableStateOf(false) }
    var expBattery by remember { mutableStateOf(false) }
    var expActions by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideLayout = maxWidth >= 720.dp

        Column(modifier = Modifier.fillMaxSize()) {
            TopHudBar(
                timeText = timeText,
                dateText = dateText,
                telemetry = telemetry,
                orbState = orbState,
                onBatteryClick = onNavigateToSystem
            )

            AnimatedVisibility(visible = !statusBanner.isNullOrBlank()) {
                statusBanner?.let { banner ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(ElectricBlue.copy(alpha = 0.16f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.bodySmall,
                            color = IceBlue,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = onDismissBanner) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Dismiss notification",
                                tint = NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (isWideLayout) {
                // 3-Column Holographic HUD for Landscape / Tablet / Foldable
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SystemExpandable(telemetry, expSystem, { expSystem = !expSystem }, onNavigateToSystem)
                        NetworkExpandable(telemetry, expNetwork) { expNetwork = !expNetwork }
                        BatteryExpandable(telemetry, expBattery) { expBattery = !expBattery }
                        WeatherExpandable(weatherState, expWeather, { expWeather = !expWeather }, onNavigateToWeather)
                    }

                    Column(
                        modifier = Modifier
                            .weight(1.35f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CentralOrbSection(
                            orbState = orbState,
                            amplitude = amplitude,
                            frequencyBands = frequencyBands,
                            settings = settings,
                            speechState = speechState,
                            isSpeaking = isSpeaking,
                            orbHeight = 280.dp,
                            onMicClick = ::triggerMic,
                            onStopSpeaking = onStopSpeaking
                        )
                        ConversationSnippetCard(
                            latestUserText = latestUserText,
                            latestAssistantText = streamingText.ifBlank { latestAssistantText },
                            onOpenChat = onNavigateToChat
                        )
                        QuickActionsBar(onQuickAction = onQuickAction)
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MemoriesExpandable(memories, expMemories, { expMemories = !expMemories }, onNavigateToMemory)
                        RemindersExpandable(
                            reminders = reminders,
                            expanded = expReminders,
                            onToggleExpand = { expReminders = !expReminders },
                            onAdd = onAddReminder,
                            onToggleDone = onToggleReminder,
                            onDelete = onDeleteReminder
                        )
                        RecentActionsExpandable(recentActions, expActions) { expActions = !expActions }
                    }
                }
            } else {
                // Mobile-first vertical HUD layout
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CentralOrbSection(
                        orbState = orbState,
                        amplitude = amplitude,
                        frequencyBands = frequencyBands,
                        settings = settings,
                        speechState = speechState,
                        isSpeaking = isSpeaking,
                        orbHeight = 270.dp,
                        onMicClick = ::triggerMic,
                        onStopSpeaking = onStopSpeaking
                    )

                    ConversationSnippetCard(
                        latestUserText = latestUserText,
                        latestAssistantText = streamingText.ifBlank { latestAssistantText },
                        onOpenChat = onNavigateToChat
                    )

                    QuickActionsBar(onQuickAction = onQuickAction)

                    Text(
                        text = "HOLOGRAPHIC TELEMETRY MODULES",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )

                    SystemExpandable(telemetry, expSystem, { expSystem = !expSystem }, onNavigateToSystem)
                    MemoriesExpandable(memories, expMemories, { expMemories = !expMemories }, onNavigateToMemory)
                    RemindersExpandable(
                        reminders = reminders,
                        expanded = expReminders,
                        onToggleExpand = { expReminders = !expReminders },
                        onAdd = onAddReminder,
                        onToggleDone = onToggleReminder,
                        onDelete = onDeleteReminder
                    )
                    WeatherExpandable(weatherState, expWeather, { expWeather = !expWeather }, onNavigateToWeather)
                    NetworkExpandable(telemetry, expNetwork) { expNetwork = !expNetwork }
                    BatteryExpandable(telemetry, expBattery) { expBattery = !expBattery }
                    RecentActionsExpandable(recentActions, expActions) { expActions = !expActions }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun TopHudBar(
    timeText: String,
    dateText: String,
    telemetry: SystemTelemetry,
    orbState: OrbState,
    onBatteryClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "JARVIS AI",
                    style = MaterialTheme.typography.titleLarge,
                    color = IceBlue
                )
                val statusLabel = when {
                    orbState == OrbState.ERROR -> "ERR"
                    !telemetry.isOnline -> "OFFLINE"
                    else -> "ONLINE"
                }
                val statusColor = when {
                    orbState == OrbState.ERROR -> StatusError
                    !telemetry.isOnline -> StatusOffline
                    else -> StatusOnline
                }
                StatusBadge(label = statusLabel, color = statusColor)
            }
            Text(
                text = "$dateText  •  $timeText",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }

        Surface(
            onClick = onBatteryClick,
            shape = CutCornerShape(6.dp),
            color = MidnightPanel.copy(alpha = 0.8f),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("battery_status_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (telemetry.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    contentDescription = "Battery ${telemetry.batteryPercent} percent",
                    tint = if (telemetry.batteryPercent <= 20) StatusError else NeonCyan,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "${telemetry.batteryPercent}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = PureWhite
                )
            }
        }
    }
}

@Composable
private fun CentralOrbSection(
    orbState: OrbState,
    amplitude: Float,
    frequencyBands: List<Float>,
    settings: JarvisSettings,
    speechState: SpeechState,
    isSpeaking: Boolean,
    orbHeight: androidx.compose.ui.unit.Dp,
    onMicClick: () -> Unit,
    onStopSpeaking: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(orbHeight)
                .testTag("fibonacci_orb_view"),
            contentAlignment = Alignment.Center
        ) {
            FibonacciOrb(
                state = orbState,
                amplitude = amplitude,
                frequencyBands = frequencyBands,
                particleCount = settings.animationQuality.particleCount,
                reducedAnimation = settings.batterySaverMode,
                modifier = Modifier.fillMaxSize(),
                onClick = onMicClick
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = orbState.label.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = orbState.secondaryColor
        )

        if (speechState is SpeechState.Listening && speechState.partialText.isNotBlank()) {
            Text(
                text = "\"${speechState.partialText}\"",
                style = MaterialTheme.typography.bodyMedium,
                color = IceBlue,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp, start = 16.dp, end = 16.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Live Voice Waveform strip
        LiveWaveformBar(
            amplitude = amplitude,
            bands = frequencyBands,
            color = orbState.secondaryColor,
            active = orbState == OrbState.LISTENING || orbState == OrbState.SPEAKING,
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(26.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Tap-to-talk Mic & optional Stop Speaking button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                onClick = onMicClick,
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .size(64.dp)
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    (if (orbState == OrbState.LISTENING) StatusOnline else NeonCyan).copy(alpha = 0.35f),
                                    ElectricBlue.copy(alpha = 0.16f)
                                )
                            )
                        )
                        drawCircle(
                            color = if (orbState == OrbState.LISTENING) StatusOnline else NeonCyan,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                    .testTag("mic_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (orbState == OrbState.LISTENING) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (orbState == OrbState.LISTENING) "Stop listening" else "Tap to talk",
                        tint = if (orbState == OrbState.LISTENING) StatusOnline else PureWhite,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            if (isSpeaking) {
                Surface(
                    onClick = onStopSpeaking,
                    shape = CutCornerShape(8.dp),
                    color = StatusError.copy(alpha = 0.18f),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .drawBehind {
                            drawRect(
                                color = StatusError.copy(alpha = 0.7f),
                                style = Stroke(1.2.dp.toPx())
                            )
                        }
                        .testTag("stop_speaking_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Stop,
                            contentDescription = "Stop assistant speech",
                            tint = StatusError,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "STOP AUDIO",
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveWaveformBar(
    amplitude: Float,
    bands: List<Float>,
    color: Color,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val bars = 28
        val spacing = size.width / bars
        val barW = spacing * 0.5f
        val midY = size.height / 2f
        for (i in 0 until bars) {
            val band = bands.getOrElse(i % bands.size.coerceAtLeast(1)) { 0f }
            val hFactor = if (active) {
                (0.18f + (band * 0.65f + amplitude * 0.55f)).coerceIn(0.12f, 1f)
            } else {
                0.10f
            }
            val barH = size.height * hFactor
            drawRoundRect(
                color = color.copy(alpha = if (active) 0.85f else 0.28f),
                topLeft = Offset(i * spacing + (spacing - barW) / 2f, midY - barH / 2f),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }
}

@Composable
private fun ConversationSnippetCard(
    latestUserText: String,
    latestAssistantText: String,
    onOpenChat: () -> Unit
) {
    HudPanel(
        title = "Latest Exchange",
        icon = Icons.Rounded.Psychology,
        headerAction = {
            TextButton(
                onClick = onOpenChat,
                modifier = Modifier.testTag("open_chat_button")
            ) {
                Text("FULL CHAT", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        if (latestUserText.isNotBlank()) {
            Text(
                text = "YOU: $latestUserText",
                style = MaterialTheme.typography.bodySmall,
                color = NeonCyan,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        Text(
            text = latestAssistantText,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickActionsBar(onQuickAction: (AssistantAction) -> Unit) {
    val items = listOf(
        Triple("Camera", Icons.Rounded.CameraAlt, AssistantAction(AllowedActionType.OPEN_CAMERA, summary = "Open Camera")),
        Triple("YouTube", Icons.Rounded.PlayArrow, AssistantAction(AllowedActionType.OPEN_YOUTUBE, summary = "Open YouTube")),
        Triple("Maps", Icons.Rounded.Map, AssistantAction(AllowedActionType.OPEN_MAPS, summary = "Open Google Maps")),
        Triple("Alarm 6AM", Icons.Rounded.Alarm, AssistantAction(AllowedActionType.SET_ALARM, mapOf("hour" to "6", "minute" to "0", "label" to "Morning Alarm"), "Set 6:00 AM Alarm")),
        Triple("Settings", Icons.Rounded.Settings, AssistantAction(AllowedActionType.OPEN_SETTINGS, summary = "Open Device Settings"))
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (label, icon, action) ->
            QuickActionChip(label = label, icon = icon) { onQuickAction(action) }
        }
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CutCornerShape(8.dp),
        color = MidnightPanel.copy(alpha = 0.85f),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .drawBehind {
                drawRect(
                    color = ElectricBlue.copy(alpha = 0.42f),
                    style = Stroke(1.dp.toPx())
                )
            }
            .testTag("quick_action_${label.lowercase().replace(" ", "_")}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = IceBlue)
        }
    }
}

@Composable
private fun SystemExpandable(
    telemetry: SystemTelemetry,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenDetails: () -> Unit
) {
    ExpandableHudPanel(
        title = "System Status",
        summary = "${telemetry.deviceModel} • RAM ${String.format("%.1f", telemetry.availableRamGb)} GB free",
        icon = Icons.Rounded.Memory,
        expanded = expanded,
        onToggle = onToggle,
        testTag = "panel_system_status"
    ) {
        InfoRow("Model", telemetry.deviceModel)
        InfoRow("OS", telemetry.androidVersion)
        InfoRow("Storage Free", "${String.format("%.1f", telemetry.availableStorageGb)} / ${String.format("%.1f", telemetry.totalStorageGb)} GB")
        InfoRow("RAM Free", "${String.format("%.1f", telemetry.availableRamGb)} / ${String.format("%.1f", telemetry.totalRamGb)} GB")
        InfoRow("Media Volume", "${telemetry.volumePercent}%")
        TextButton(onClick = onOpenDetails) {
            Text("OPEN SYSTEM DIAGNOSTICS", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
        }
    }
}

@Composable
private fun MemoriesExpandable(
    memories: List<MemoryEntry>,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenMemory: () -> Unit
) {
    ExpandableHudPanel(
        title = "Saved Memories",
        summary = "${memories.size} local item(s) stored in Room",
        icon = Icons.Rounded.Psychology,
        expanded = expanded,
        onToggle = onToggle,
        testTag = "panel_memories"
    ) {
        if (memories.isEmpty()) {
            Text("Ask JARVIS to remember preferences, Telugu/Hindi choices, or notes.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        } else {
            memories.take(4).forEach { m ->
                Text("• ${m.title}: ${m.content}", style = MaterialTheme.typography.bodySmall, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
        TextButton(onClick = onOpenMemory) {
            Text("MANAGE MEMORIES", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
        }
    }
}

@Composable
private fun RemindersExpandable(
    reminders: List<ReminderItem>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onAdd: (String, String) -> Unit,
    onToggleDone: (ReminderItem) -> Unit,
    onDelete: (ReminderItem) -> Unit
) {
    var draftTitle by remember { mutableStateOf("") }
    var draftTime by remember { mutableStateOf("") }
    val pendingCount = reminders.count { !it.isDone }

    ExpandableHudPanel(
        title = "Reminders",
        summary = if (pendingCount == 0) "No pending reminders" else "$pendingCount active reminder(s)",
        icon = Icons.Rounded.NotificationsActive,
        expanded = expanded,
        onToggle = onToggleExpand,
        testTag = "panel_reminders"
    ) {
        reminders.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onToggleDone(item) }) {
                    Icon(
                        if (item.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (item.isDone) "Mark incomplete" else "Mark done",
                        tint = if (item.isDone) StatusOnline else NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.bodySmall, color = if (item.isDone) TextMuted else TextPrimary)
                    if (item.timeLabel.isNotBlank()) {
                        Text(item.timeLabel, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
                IconButton(onClick = { onDelete(item) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete reminder", tint = TextMuted, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draftTitle,
                onValueChange = { draftTitle = it },
                placeholder = { Text("New reminder", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = hudTextFieldColors()
            )
            OutlinedTextField(
                value = draftTime,
                onValueChange = { draftTime = it },
                placeholder = { Text("Time", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                modifier = Modifier.width(88.dp),
                colors = hudTextFieldColors()
            )
        }
        TextButton(
            onClick = {
                if (draftTitle.isNotBlank()) {
                    onAdd(draftTitle, draftTime.ifBlank { "Today" })
                    draftTitle = ""
                    draftTime = ""
                }
            }
        ) {
            Text("+ ADD REMINDER", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
        }
    }
}

@Composable
private fun WeatherExpandable(
    weatherState: WeatherUiState,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenWeather: () -> Unit
) {
    val summary = when (weatherState) {
        is WeatherUiState.Loading -> "Fetching live forecast..."
        is WeatherUiState.Success -> "${weatherState.data.cityName} • ${weatherState.data.temperatureC}°C • ${weatherState.data.condition}"
        is WeatherUiState.Error -> "Offline / unavailable"
    }
    ExpandableHudPanel(
        title = "Weather",
        summary = summary,
        icon = Icons.Rounded.Cloud,
        expanded = expanded,
        onToggle = onToggle,
        testTag = "panel_weather"
    ) {
        when (weatherState) {
            is WeatherUiState.Success -> {
                InfoRow("City", weatherState.data.cityName)
                InfoRow("Temperature", "${weatherState.data.temperatureC}°C (Feels ${weatherState.data.apparentTempC}°C)")
                InfoRow("Condition", weatherState.data.condition)
                InfoRow("Humidity / Wind", "${weatherState.data.humidityPercent}% • ${weatherState.data.windSpeedKmh} km/h")
            }
            is WeatherUiState.Error -> {
                Text(weatherState.message, style = MaterialTheme.typography.bodySmall, color = StatusError)
            }
            WeatherUiState.Loading -> {
                Text("Contacting Open-Meteo...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
        TextButton(onClick = onOpenWeather) {
            Text("OPEN WEATHER SCREEN", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
        }
    }
}

@Composable
private fun NetworkExpandable(
    telemetry: SystemTelemetry,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    ExpandableHudPanel(
        title = "Network Status",
        summary = "${telemetry.networkStatus} • ${telemetry.networkType}",
        icon = if (telemetry.isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
        expanded = expanded,
        onToggle = onToggle,
        accentColor = if (telemetry.isOnline) StatusOnline else StatusOffline,
        testTag = "panel_network"
    ) {
        InfoRow("Status", telemetry.networkStatus)
        InfoRow("Transport", telemetry.networkType)
        InfoRow("Security", "HTTPS / TLS Enforced")
    }
}

@Composable
private fun BatteryExpandable(
    telemetry: SystemTelemetry,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    ExpandableHudPanel(
        title = "Battery Information",
        summary = "${telemetry.batteryPercent}% • ${if (telemetry.isCharging) "Charging" else "Discharging"}",
        icon = if (telemetry.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
        expanded = expanded,
        onToggle = onToggle,
        accentColor = if (telemetry.batteryPercent <= 20) StatusError else NeonCyan,
        testTag = "panel_battery"
    ) {
        InfoRow("Charge Level", "${telemetry.batteryPercent}%")
        InfoRow("State", if (telemetry.isCharging) "Charging" else "On Battery")
        InfoRow("Temperature", "${telemetry.batteryTempC}°C")
        InfoRow("Health / Voltage", "${telemetry.batteryHealth} • ${telemetry.batteryVoltageMv} mV")
    }
}

@Composable
private fun RecentActionsExpandable(
    actions: List<ActionLog>,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    ExpandableHudPanel(
        title = "Recent Actions",
        summary = if (actions.isEmpty()) "No executed actions yet" else "${actions.size} logged action(s)",
        icon = Icons.Rounded.History,
        expanded = expanded,
        onToggle = onToggle,
        testTag = "panel_recent_actions"
    ) {
        if (actions.isEmpty()) {
            Text("Device commands you run appear here with verified status.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        } else {
            actions.take(6).forEach { log ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = log.status,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (log.status == "EXECUTED") StatusOnline else StatusError,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(68.dp)
                    )
                    Text(
                        text = log.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = IceBlue, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun hudTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NeonCyan,
    unfocusedBorderColor = ElectricBlue.copy(alpha = 0.45f),
    focusedTextColor = PureWhite,
    unfocusedTextColor = TextPrimary,
    cursorColor = NeonCyan,
    focusedContainerColor = DeepNavy.copy(alpha = 0.7f),
    unfocusedContainerColor = DeepNavy.copy(alpha = 0.55f)
)
