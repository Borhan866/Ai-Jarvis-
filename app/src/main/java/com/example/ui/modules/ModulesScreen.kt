package com.example.ui.modules

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.border
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.IntentModule
import com.example.data.model.IntentModuleDraft
import com.example.data.model.ModuleActionType
import com.example.ui.UiState
import com.example.ui.theme.CardPlum
import com.example.ui.theme.VioletBorder
import kotlin.math.roundToInt

@Composable
fun ModulesScreen(
    modulesState: UiState<List<IntentModule>>,
    onToggleModule: (String, Boolean) -> Unit,
    onCreateModule: (IntentModuleDraft, () -> Unit) -> Unit,
    onUpdateModule: (String, IntentModuleDraft, () -> Unit) -> Unit,
    onDeleteModule: (String, () -> Unit) -> Unit,
    onRestoreStarterModules: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var editingDraft by remember { mutableStateOf<IntentModuleDraft?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editingDraft = IntentModuleDraft() },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("New Module") },
                modifier = Modifier.testTag("create_module_fab")
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (onBack != null) {
                            Surface(
                                color = CardPlum,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .size(44.dp)
                                    .border(1.dp, VioletBorder, RoundedCornerShape(14.dp))
                                    .clip(RoundedCornerShape(14.dp))
                                    .minimumInteractiveComponentSize()
                                    .clickable(onClick = onBack)
                                    .testTag("modules_back_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Intent Modules",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            val countText = when (modulesState) {
                                is UiState.Success -> {
                                    val active = modulesState.data.count { it.enabled }
                                    "$active of ${modulesState.data.size} active in voice router"
                                }
                                is UiState.Loading -> "Loading intent registry…"
                                is UiState.Error -> "Could not load modules"
                            }
                            Text(
                                text = countText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TextButton(
                        onClick = onRestoreStarterModules,
                        modifier = Modifier.testTag("restore_starters_button")
                    ) {
                        Text("Restore Starters")
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter modules, keys, or triggers…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("module_search_input")
                )

                when (modulesState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    is UiState.Error -> {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = modulesState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    is UiState.Success -> {
                        val filtered = remember(modulesState.data, searchQuery) {
                            if (searchQuery.isBlank()) {
                                modulesState.data
                            } else {
                                val q = searchQuery.trim().lowercase()
                                modulesState.data.filter { mod ->
                                    mod.name.lowercase().contains(q) ||
                                        mod.intentKey.lowercase().contains(q) ||
                                        mod.description.lowercase().contains(q) ||
                                        mod.triggerPhrases.any { it.lowercase().contains(q) }
                                }
                            }
                        }

                        if (filtered.isEmpty()) {
                            EmptyModulesState(
                                hasAny = modulesState.data.isNotEmpty(),
                                onCreate = { editingDraft = IntentModuleDraft() }
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(bottom = 88.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filtered, key = { it.id }) { module ->
                                    IntentModuleCard(
                                        module = module,
                                        onToggle = { enabled ->
                                            onToggleModule(module.id, enabled)
                                        },
                                        onEdit = {
                                            editingDraft = IntentModuleDraft(
                                                id = module.id,
                                                name = module.name,
                                                intentKey = module.intentKey,
                                                description = module.description,
                                                triggerPhrases = module.triggerPhrases,
                                                slotNames = module.slotNames,
                                                actionType = module.resolvedActionType(),
                                                responseTemplate = module.responseTemplate,
                                                enabled = module.enabled,
                                                priorityWeight = module.priorityWeight.toInt().coerceIn(1, 10)
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val currentDraft = editingDraft
    if (currentDraft != null) {
        ModuleEditorSheet(
            initialDraft = currentDraft,
            onDismiss = { editingDraft = null },
            onSave = { updatedDraft ->
                val existingId = updatedDraft.id
                if (existingId.isNullOrBlank()) {
                    onCreateModule(updatedDraft) { editingDraft = null }
                } else {
                    onUpdateModule(existingId, updatedDraft) { editingDraft = null }
                }
            },
            onDelete = if (!currentDraft.id.isNullOrBlank()) {
                {
                    onDeleteModule(currentDraft.id) { editingDraft = null }
                }
            } else {
                null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntentModuleCard(
    module: IntentModule,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit
) {
    val actionType = module.resolvedActionType()

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (module.enabled) {
                CardPlum
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, VioletBorder, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onEdit)
            .testTag("module_card_${module.intentKey}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = module.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "P${module.priorityWeight}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "${module.intentKey} • ${actionType.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Switch(
                    checked = module.enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("module_switch_${module.intentKey}")
                )
            }

            Text(
                text = module.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (module.triggerPhrases.isNotEmpty() || module.slotNames.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    module.triggerPhrases.take(3).forEach { trigger ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "\"$trigger\"",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    module.slotNames.take(3).forEach { slot ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "{$slot}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Customize Module")
                }
            }
        }
    }
}

@Composable
private fun EmptyModulesState(
    hasAny: Boolean,
    onCreate: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Extension,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = if (hasAny) "No Matching Modules" else "No Intent Modules Yet",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = if (hasAny) {
                    "Try clearing your search filter or create a new intent module."
                } else {
                    "Create customizable intent recognition modules to teach OpenJarvis new skills and slot extractors."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onCreate) {
                Text("Create Intent Module")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ModuleEditorSheet(
    initialDraft: IntentModuleDraft,
    onDismiss: () -> Unit,
    onSave: (IntentModuleDraft) -> Unit,
    onDelete: (() -> Unit)?
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initialDraft.name) }
    var intentKey by remember { mutableStateOf(initialDraft.intentKey) }
    var description by remember { mutableStateOf(initialDraft.description) }
    var responseTemplate by remember { mutableStateOf(initialDraft.responseTemplate) }
    var actionType by remember { mutableStateOf(initialDraft.actionType) }
    var priority by remember { mutableFloatStateOf(initialDraft.priorityWeight.toFloat()) }
    var enabled by remember { mutableStateOf(initialDraft.enabled) }

    val triggers = remember {
        mutableStateListOf<String>().apply { addAll(initialDraft.triggerPhrases) }
    }
    var triggerInput by remember { mutableStateOf("") }

    val slots = remember {
        mutableStateListOf<String>().apply { addAll(initialDraft.slotNames) }
    }
    var slotInput by remember { mutableStateOf("") }

    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (initialDraft.id == null) "New Intent Module" else "Customize Intent Module",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = name,
                onValueChange = { newVal ->
                    name = newVal.take(60)
                    if (initialDraft.id == null && intentKey.isBlank()) {
                        // Suggest key lightly only when user hasn't typed one
                    }
                },
                label = { Text("Module Name") },
                placeholder = { Text("e.g., Smart Home Lights") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_name_input")
            )

            OutlinedTextField(
                value = intentKey,
                onValueChange = {
                    intentKey = it.lowercase().replace(Regex("[^a-z0-9_]"), "_").take(48)
                },
                label = { Text("Intent Key (snake_case)") },
                placeholder = { Text("e.g., toggle_home_lights") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_key_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(240) },
                label = { Text("Semantic Routing Criteria") },
                placeholder = { Text("Describe when OpenJarvis should match this intent module…") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_description_input")
            )

            // Action Type Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Action Handler",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModuleActionType.entries.forEach { type ->
                        FilterChip(
                            selected = actionType == type,
                            onClick = { actionType = type },
                            label = { Text(type.label) }
                        )
                    }
                }
                Text(
                    text = actionType.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Trigger Phrases Chip Editor
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Trigger Phrases / Hotwords (${triggers.size}/10)",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = triggerInput,
                        onValueChange = { triggerInput = it.take(80) },
                        placeholder = { Text("Add phrase e.g. turn on lights") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val clean = triggerInput.trim()
                            if (clean.isNotBlank() && triggers.size < 10 && clean !in triggers) {
                                triggers.add(clean)
                                triggerInput = ""
                            }
                        }
                    ) {
                        Text("Add")
                    }
                }
                if (triggers.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        triggers.forEach { phrase ->
                            InputChip(
                                selected = false,
                                onClick = { triggers.remove(phrase) },
                                label = { Text(phrase) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove trigger",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Extracted Slots Chip Editor
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Extracted Slot Parameters (${slots.size}/8)",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = slotInput,
                        onValueChange = {
                            slotInput = it.lowercase().replace(Regex("[^a-z0-9_]"), "_").take(40)
                        },
                        placeholder = { Text("Add slot e.g. room_name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val clean = slotInput.trim('_')
                            if (clean.isNotBlank() && slots.size < 8 && clean !in slots) {
                                slots.add(clean)
                                slotInput = ""
                            }
                        }
                    ) {
                        Text("Add")
                    }
                }
                if (slots.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        slots.forEach { slot ->
                            InputChip(
                                selected = true,
                                onClick = { slots.remove(slot) },
                                label = { Text("{$slot}") },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove slot",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = responseTemplate,
                onValueChange = { responseTemplate = it.take(300) },
                label = { Text("Response Style / Prompt Instruction") },
                placeholder = { Text("e.g., Confirm room and brightness state concisely.") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Routing Priority Weight",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "${priority.roundToInt()} / 10",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = priority,
                    onValueChange = { priority = it },
                    valueRange = 1f..10f,
                    steps = 8
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Module Active",
                    style = MaterialTheme.typography.titleSmall
                )
                Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it }
                )
            }

            if (validationError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onDelete != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_module_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete")
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val derivedKey = intentKey.ifBlank {
                            name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                        }
                        when {
                            name.trim().length < 2 ->
                                validationError = "Module name must be at least 2 characters."
                            derivedKey.length < 2 ->
                                validationError = "Intent key must be at least 2 lowercase characters."
                            description.trim().length < 4 ->
                                validationError = "Please enter at least 4 characters for routing criteria."
                            else -> {
                                validationError = null
                                onSave(
                                    IntentModuleDraft(
                                        id = initialDraft.id,
                                        name = name.trim(),
                                        intentKey = derivedKey,
                                        description = description.trim(),
                                        triggerPhrases = triggers.toList(),
                                        slotNames = slots.toList(),
                                        actionType = actionType,
                                        responseTemplate = responseTemplate.trim(),
                                        enabled = enabled,
                                        priorityWeight = priority.roundToInt().coerceIn(1, 10)
                                    )
                                )
                            }
                        }
                    },
                    modifier = Modifier.testTag("save_module_button")
                ) {
                    Text("Save Module")
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
