package com.example.ui.system

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.SystemTelemetry
import com.example.ui.dashboard.InfoRow
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.HudPanel
import com.example.ui.theme.IceBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StatusBadge
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.TextSecondary
import com.example.wakeword.WakeWordService

@Composable
fun SystemScreen(
    telemetry: SystemTelemetry,
    activeVoiceEngine: String,
    hasElevenLabsKey: Boolean,
    memoryCount: Int,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val storageUsedRatio = if (telemetry.totalStorageGb > 0f) {
        ((telemetry.totalStorageGb - telemetry.availableStorageGb) / telemetry.totalStorageGb).coerceIn(0f, 1f)
    } else 0f
    val ramUsedRatio = if (telemetry.totalRamGb > 0f) {
        ((telemetry.totalRamGb - telemetry.availableRamGb) / telemetry.totalRamGb).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text("SYSTEM DIAGNOSTICS", style = MaterialTheme.typography.titleLarge, color = IceBlue)
                Text("Live hardware telemetry", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("refresh_telemetry_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh telemetry", tint = NeonCyan)
            }
        }

        HudPanel(
            title = "Power & Battery",
            icon = if (telemetry.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
            accentColor = if (telemetry.batteryPercent <= 20) StatusError else NeonCyan,
            headerAction = {
                StatusBadge(
                    label = if (telemetry.isCharging) "CHARGING" else "${telemetry.batteryPercent}%",
                    color = if (telemetry.batteryPercent <= 20) StatusError else StatusOnline
                )
            }
        ) {
            LinearProgressIndicator(
                progress = { (telemetry.batteryPercent / 100f).coerceIn(0f, 1f) },
                color = if (telemetry.batteryPercent <= 20) StatusError else NeonCyan,
                trackColor = DeepNavy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            InfoRow("Battery Level", "${telemetry.batteryPercent}%")
            InfoRow("Status", if (telemetry.isCharging) "Charging / Full" else "Discharging")
            InfoRow("Temperature", "${telemetry.batteryTempC}°C")
            InfoRow("Voltage", "${telemetry.batteryVoltageMv} mV")
            InfoRow("Health", telemetry.batteryHealth)
        }

        HudPanel(
            title = "Connectivity",
            icon = if (telemetry.isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
            accentColor = if (telemetry.isOnline) StatusOnline else StatusOffline
        ) {
            InfoRow("Internet Status", telemetry.networkStatus)
            InfoRow("Active Transport", telemetry.networkType)
            InfoRow("Media Volume", "${telemetry.volumePercent}%")
        }

        HudPanel(
            title = "Device Identity",
            icon = Icons.Rounded.PhoneAndroid
        ) {
            InfoRow("Model", telemetry.deviceModel)
            InfoRow("Operating System", telemetry.androidVersion)
        }

        HudPanel(
            title = "Storage & Memory",
            icon = Icons.Rounded.Storage
        ) {
            Text(
                "Internal Storage: ${String.format("%.1f", telemetry.availableStorageGb)} GB free / ${String.format("%.1f", telemetry.totalStorageGb)} GB",
                style = MaterialTheme.typography.bodySmall,
                color = IceBlue
            )
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { storageUsedRatio },
                color = ElectricBlue,
                trackColor = DeepNavy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                "System RAM: ${String.format("%.1f", telemetry.availableRamGb)} GB free / ${String.format("%.1f", telemetry.totalRamGb)} GB",
                style = MaterialTheme.typography.bodySmall,
                color = IceBlue
            )
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { ramUsedRatio },
                color = NeonCyan,
                trackColor = DeepNavy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
            )
        }

        HudPanel(
            title = "Assistant Services",
            icon = Icons.Rounded.Security
        ) {
            InfoRow("Gemini AI Engine", "Firebase AI Logic (App Check)")
            InfoRow("Voice Synthesizer", if (hasElevenLabsKey) "ElevenLabs (+ TTS fallback)" else activeVoiceEngine)
            InfoRow("Room Local Memory", "$memoryCount stored entry(s)")
            InfoRow("Wake Word Service", if (WakeWordService.isRunning) "Active (Foreground)" else "Paused")
            InfoRow("Credential Vault", "Android Keystore AES-256-GCM")
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
