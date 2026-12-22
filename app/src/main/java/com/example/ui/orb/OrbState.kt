package com.example.ui.orb

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.SubtleViolet

enum class OrbState(
    val label: String,
    val primaryColor: Color,
    val secondaryColor: Color
) {
    IDLE("Standby", ElectricBlue, NeonCyan),
    LISTENING("Listening", NeonCyan, StatusOnline),
    THINKING("Thinking", ElectricBlue, SubtleViolet),
    SPEAKING("Speaking", NeonCyan, ElectricBlue),
    EXECUTING("Executing", ElectricBlue, NeonCyan),
    ERROR("Alert", StatusError, Color(0xFFFF8A9B)),
    OFFLINE("Offline", StatusOffline, Color(0xFF2D4363))
}
