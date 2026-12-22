package com.example.ui.memory

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.memory.MemoryCategory
import com.example.memory.MemoryEntry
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
fun MemoryScreen(
    memories: List<MemoryEntry>,
    memoryEnabled: Boolean,
    onToggleMemoryEnabled: (Boolean) -> Unit,
    onAddMemory: (String, String, MemoryCategory, Boolean) -> Unit,
    onUpdateMemory: (MemoryEntry, String, String, MemoryCategory, Boolean) -> Unit,
    onDeleteMemory: (MemoryEntry) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<MemoryCategory?>(null) }
    var editingEntry by remember { mutableStateOf<MemoryEntry?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val filtered = remember(memories, search, selectedCategory) {
        memories.filter { m ->
            val catOk = selectedCategory == null || m.category == selectedCategory!!.name
            val q = search.trim().lowercase()
            val textOk = q.isEmpty() || m.title.lowercase().contains(q) || m.content.lowercase().contains(q)
            catOk && textOk
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = ElectricBlue,
                contentColor = PureWhite,
                shape = CutCornerShape(10.dp),
                modifier = Modifier.testTag("add_memory_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add memory")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("PERSISTENT MEMORY", style = MaterialTheme.typography.titleLarge, color = IceBlue)
                    Text("${memories.size} local Room entries", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                IconButton(
                    onClick = { if (memories.isNotEmpty()) showClearConfirm = true },
                    modifier = Modifier.testTag("clear_memories_button")
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = "Clear all memories", tint = if (memories.isNotEmpty()) StatusError else TextMuted)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Enable/Disable switch
            HudPanel(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Use Memory in AI Context", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                        Text("Retrieve relevant facts before Gemini replies", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Switch(
                        checked = memoryEnabled,
                        onCheckedChange = onToggleMemoryEnabled,
                        colors = SwitchDefaults.colors(checkedThumbColor = NeonCyan, checkedTrackColor = ElectricBlue.copy(alpha = 0.5f)),
                        modifier = Modifier.testTag("memory_enabled_switch")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = NeonCyan) },
                placeholder = { Text("Search saved memories...", style = MaterialTheme.typography.bodyMedium) },
                singleLine = true,
                colors = hudTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("memory_search_field")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All", style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ElectricBlue.copy(alpha = 0.35f), selectedLabelColor = PureWhite)
                )
                MemoryCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat.displayName, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ElectricBlue.copy(alpha = 0.35f), selectedLabelColor = PureWhite)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.Psychology, contentDescription = null, tint = NeonCyan.copy(alpha = 0.6f), modifier = Modifier.size(44.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("No memories found", style = MaterialTheme.typography.titleMedium, color = IceBlue)
                    Text(
                        "Say \"Jarvis, remember that I prefer Telugu\" or tap + to add one.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { entry ->
                        HudPanel(
                            title = entry.title,
                            icon = if (entry.isSensitiveEncrypted) Icons.Rounded.Lock else Icons.Rounded.Psychology,
                            accentColor = if (entry.isSensitiveEncrypted) StatusOnline else NeonCyan,
                            headerAction = {
                                Row {
                                    StatusBadge(entry.category, ElectricBlue)
                                    IconButton(onClick = { editingEntry = entry }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit memory", tint = NeonCyan, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDeleteMemory(entry) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete memory", tint = StatusError, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        ) {
                            Text(entry.content, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            if (entry.isSensitiveEncrypted) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Encrypted with Android Keystore AES-256-GCM", style = MaterialTheme.typography.labelSmall, color = StatusOnline)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        MemoryEditorDialog(
            titleHeader = "ADD MEMORY",
            initialTitle = "",
            initialContent = "",
            initialCategory = MemoryCategory.FACT,
            initialSensitive = false,
            onDismiss = { showAddDialog = false },
            onSave = { t, c, cat, s ->
                onAddMemory(t, c, cat, s)
                showAddDialog = false
            }
        )
    }

    editingEntry?.let { entry ->
        MemoryEditorDialog(
            titleHeader = "EDIT MEMORY",
            initialTitle = entry.title,
            initialContent = entry.content,
            initialCategory = MemoryCategory.entries.firstOrNull { it.name == entry.category } ?: MemoryCategory.FACT,
            initialSensitive = entry.isSensitiveEncrypted,
            onDismiss = { editingEntry = null },
            onSave = { t, c, cat, s ->
                onUpdateMemory(entry, t, c, cat, s)
                editingEntry = null
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = MidnightPanel,
            title = { Text("CLEAR ALL MEMORIES?", style = MaterialTheme.typography.titleMedium, color = StatusError) },
            text = { Text("This permanently deletes all ${memories.size} saved local memories from Room.", style = MaterialTheme.typography.bodyMedium, color = TextPrimary) },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAll()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) {
                    Text("DELETE ALL")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("CANCEL", color = NeonCyan)
                }
            }
        )
    }
}

@Composable
private fun MemoryEditorDialog(
    titleHeader: String,
    initialTitle: String,
    initialContent: String,
    initialCategory: MemoryCategory,
    initialSensitive: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, MemoryCategory, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var content by remember { mutableStateOf(initialContent) }
    var category by remember { mutableStateOf(initialCategory) }
    var sensitive by remember { mutableStateOf(initialSensitive) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightPanel,
        title = { Text(titleHeader, style = MaterialTheme.typography.titleMedium, color = IceBlue) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Fact or note") },
                    minLines = 2,
                    maxLines = 4,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MemoryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = sensitive,
                        onCheckedChange = { sensitive = it },
                        colors = CheckboxDefaults.colors(checkedColor = NeonCyan)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Encrypt with Keystore (sensitive)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Text(
                    "Do not store passwords, PINs, card numbers, or API secrets here.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (content.isNotBlank()) onSave(title, content, category, sensitive)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
            ) { Text("SAVE") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = NeonCyan) }
        }
    )
}
