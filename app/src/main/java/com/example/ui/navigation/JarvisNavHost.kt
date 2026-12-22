package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.JarvisViewModel
import com.example.ui.chat.ChatScreen
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.memory.MemoryScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.system.SystemScreen
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.HolographicBackdrop
import com.example.ui.theme.IceBlue
import com.example.ui.theme.MidnightPanel
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.weather.WeatherScreen

enum class JarvisDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("dashboard", "HUD", Icons.Rounded.TrackChanges, Icons.Outlined.TrackChanges),
    CHAT("chat", "Chat", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    MEMORY("memory", "Memory", Icons.Rounded.Psychology, Icons.Outlined.Psychology),
    WEATHER("weather", "Weather", Icons.Rounded.Cloud, Icons.Outlined.Cloud),
    SYSTEM("system", "System", Icons.Rounded.Memory, Icons.Outlined.Memory),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@Composable
fun JarvisAppRoot(viewModel: JarvisViewModel) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: JarvisDestination.DASHBOARD.route

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    val amplitude by viewModel.liveAmplitude.collectAsStateWithLifecycle()
    val bands by viewModel.frequencyBands.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
    val cityResults by viewModel.cityResults.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val recentActions by viewModel.recentActions.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streamingText by viewModel.streamingText.collectAsStateWithLifecycle()
    val latestUserText by viewModel.latestUserText.collectAsStateWithLifecycle()
    val latestAssistantText by viewModel.latestAssistantText.collectAsStateWithLifecycle()
    val speechState by viewModel.speechState.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val pendingAction by viewModel.pendingAction.collectAsStateWithLifecycle()
    val hasElevenLabsKey by viewModel.hasElevenLabsKey.collectAsStateWithLifecycle()
    val activeVoiceEngine by viewModel.activeVoiceEngine.collectAsStateWithLifecycle()
    val geminiTest by viewModel.geminiTestState.collectAsStateWithLifecycle()
    val elevenTest by viewModel.elevenLabsTestState.collectAsStateWithLifecycle()

    val navigateSingle: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(JarvisDestination.DASHBOARD.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    HolographicBackdrop(scanlinesEnabled = settings.scanlinesEnabled) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 720.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = DeepNavy.copy(alpha = 0.94f),
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            JarvisDestination.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateSingle(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = NeonCyan,
                                        selectedTextColor = NeonCyan,
                                        unselectedIconColor = TextMuted,
                                        unselectedTextColor = TextMuted,
                                        indicatorColor = ElectricBlue.copy(alpha = 0.25f)
                                    ),
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = DeepNavy.copy(alpha = 0.92f)
                        ) {
                            JarvisDestination.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateSingle(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = NeonCyan,
                                        selectedTextColor = NeonCyan,
                                        unselectedIconColor = TextMuted,
                                        unselectedTextColor = TextMuted,
                                        indicatorColor = ElectricBlue.copy(alpha = 0.25f)
                                    ),
                                    modifier = Modifier.testTag("rail_${dest.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = JarvisDestination.DASHBOARD.route
                        ) {
                            composable(JarvisDestination.DASHBOARD.route) {
                                DashboardScreen(
                                    orbState = orbState,
                                    amplitude = amplitude,
                                    frequencyBands = bands,
                                    settings = settings,
                                    telemetry = telemetry,
                                    weatherState = weatherState,
                                    memories = memories,
                                    reminders = reminders,
                                    recentActions = recentActions,
                                    latestUserText = latestUserText,
                                    latestAssistantText = latestAssistantText,
                                    streamingText = streamingText,
                                    speechState = speechState,
                                    isSpeaking = isSpeaking,
                                    statusBanner = statusBanner,
                                    onDismissBanner = viewModel::dismissBanner,
                                    onStartVoice = viewModel::startVoiceInput,
                                    onStopVoice = viewModel::stopVoiceInput,
                                    onStopSpeaking = viewModel::stopSpeaking,
                                    onQuickAction = viewModel::executeQuickAction,
                                    onAddReminder = viewModel::addReminder,
                                    onToggleReminder = viewModel::toggleReminder,
                                    onDeleteReminder = viewModel::deleteReminder,
                                    onNavigateToChat = { navigateSingle(JarvisDestination.CHAT.route) },
                                    onNavigateToMemory = { navigateSingle(JarvisDestination.MEMORY.route) },
                                    onNavigateToWeather = { navigateSingle(JarvisDestination.WEATHER.route) },
                                    onNavigateToSystem = { navigateSingle(JarvisDestination.SYSTEM.route) }
                                )
                            }
                            composable(JarvisDestination.CHAT.route) {
                                ChatScreen(
                                    conversations = conversations,
                                    activeConversationId = activeConvId,
                                    messages = messages,
                                    streamingText = streamingText,
                                    orbState = orbState,
                                    onSendMessage = viewModel::sendMessage,
                                    onStartVoice = viewModel::startVoiceInput,
                                    onStopVoice = viewModel::stopVoiceInput,
                                    onCancelRequest = viewModel::cancelActiveRequest,
                                    onNewConversation = viewModel::startNewConversation,
                                    onSelectConversation = viewModel::selectConversation,
                                    onDeleteConversation = viewModel::deleteConversation
                                )
                            }
                            composable(JarvisDestination.MEMORY.route) {
                                MemoryScreen(
                                    memories = memories,
                                    memoryEnabled = settings.memoryEnabled,
                                    onToggleMemoryEnabled = viewModel::setMemoryEnabled,
                                    onAddMemory = viewModel::addMemory,
                                    onUpdateMemory = viewModel::updateMemory,
                                    onDeleteMemory = viewModel::deleteMemory,
                                    onClearAll = viewModel::clearAllMemories
                                )
                            }
                            composable(JarvisDestination.WEATHER.route) {
                                WeatherScreen(
                                    weatherState = weatherState,
                                    cityResults = cityResults,
                                    currentCity = settings.weatherCity,
                                    onRefresh = viewModel::refreshWeather,
                                    onSearchCities = viewModel::searchCities,
                                    onSelectCity = viewModel::selectWeatherCity,
                                    onUseCoordinates = viewModel::updateWeatherCoordinates
                                )
                            }
                            composable(JarvisDestination.SYSTEM.route) {
                                SystemScreen(
                                    telemetry = telemetry,
                                    activeVoiceEngine = activeVoiceEngine,
                                    hasElevenLabsKey = hasElevenLabsKey,
                                    memoryCount = memories.size,
                                    onRefresh = viewModel::refreshTelemetry
                                )
                            }
                            composable(JarvisDestination.SETTINGS.route) {
                                SettingsScreen(
                                    settings = settings,
                                    hasElevenLabsKey = hasElevenLabsKey,
                                    geminiTestState = geminiTest,
                                    elevenLabsTestState = elevenTest,
                                    onSelectGeminiModel = viewModel::setGeminiModel,
                                    onSelectLanguage = viewModel::setLanguage,
                                    onSaveElevenLabsKey = viewModel::saveElevenLabsApiKey,
                                    onSaveElevenLabsVoice = viewModel::setElevenLabsVoice,
                                    onSaveVoiceTuning = viewModel::setVoiceTuning,
                                    onToggleVoiceOutput = viewModel::setVoiceOutputEnabled,
                                    onToggleWakeWord = viewModel::setWakeWordEnabled,
                                    onToggleMemory = viewModel::setMemoryEnabled,
                                    onSelectAnimationQuality = viewModel::setAnimationQuality,
                                    onToggleBatterySaver = viewModel::setBatterySaverMode,
                                    onToggleScanlines = viewModel::setScanlinesEnabled,
                                    onTestGemini = viewModel::testGeminiConnection,
                                    onTestElevenLabs = viewModel::testElevenLabsConnection,
                                    onPreviewSpeech = viewModel::testSpeakSample,
                                    onClearAllData = viewModel::clearAllData
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Security confirmation gate for consequential actions (calls, messages, forget memory)
    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = viewModel::cancelPendingAction,
            containerColor = MidnightPanel,
            icon = { Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusWarning) },
            title = {
                Text(
                    "CONFIRM ACTION",
                    style = MaterialTheme.typography.titleMedium,
                    color = IceBlue
                )
            },
            text = {
                Text(
                    "JARVIS requests permission to execute:\n\n${action.type.displayLabel}\n${action.summary}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
            },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmPendingAction,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    modifier = Modifier.testTag("confirm_action_button")
                ) {
                    Text("PROCEED")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::cancelPendingAction,
                    modifier = Modifier.testTag("cancel_action_button")
                ) {
                    Text("CANCEL", color = NeonCyan)
                }
            }
        )
    }
}
