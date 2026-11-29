package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.ExerciseEntity
import com.example.data.local.entity.ExerciseOverrideEntity
import com.example.ui.components.BottomSheet
import com.example.ui.components.Card
import com.example.ui.components.EmptyState
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SegmentedControl
import com.example.ui.components.StatChip
import com.example.ui.theme.KinetixTokens
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.performKinetixHaptic

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ExercisePickerSheet(
    muscleGroups: List<String>,
    muscleHeads: List<String>,
    selectedMuscle: String,
    selectedHead: String,
    query: String,
    exercises: List<ExerciseEntity>,
    onSelectMuscle: (String) -> Unit,
    onSelectHead: (String) -> Unit,
    onQueryChange: (String) -> Unit,
    onAddExercise: (ExerciseEntity) -> Unit,
    onDismiss: () -> Unit,
    title: String = "Add Exercise",
    subtitle: String = "Filter by muscle or head · Tap + to add",
    suggestedForDayTitle: String? = null,
    suggestedExercises: List<ExerciseEntity> = emptyList(),
    overriddenExerciseIds: Set<String> = emptySet(),
    overridesMap: Map<String, ExerciseOverrideEntity> = emptyMap(),
    onCreateCustomExercise: ((name: String, muscleGroup: String, muscleHead: String, secondaryMuscles: String, equipment: String, mechanic: String, instructions: String) -> Unit)? = null,
    onSaveExerciseOverride: ((exerciseId: String, name: String, muscleGroup: String, muscleHead: String, secondaryMuscles: String, equipment: String, mechanic: String, instructions: String, defaultRestSeconds: Int) -> Unit)? = null,
    onResetExerciseOverride: ((String) -> Unit)? = null
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    var largeDetent by remember { mutableStateOf(false) }
    var showCreateCustomDialog by remember { mutableStateOf(false) }
    var editingLibraryExercise by remember { mutableStateOf<ExerciseEntity?>(null) }

    BottomSheet(
        title = title,
        subtitle = subtitle,
        largeDetent = largeDetent,
        headerAction = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onCreateCustomExercise != null) {
                    TextButton(
                        onClick = { showCreateCustomDialog = true },
                        modifier = Modifier.testTag("create_custom_exercise_btn")
                    ) {
                        Icon(
                            Icons.Outlined.Add,
                            contentDescription = null,
                            tint = KinetixTokens.Colors.Accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text("Custom", color = KinetixTokens.Colors.Accent)
                    }
                }
                TextButton(onClick = { largeDetent = !largeDetent }) {
                    Icon(
                        Icons.Outlined.SwapVert,
                        contentDescription = null,
                        tint = KinetixTokens.Colors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (largeDetent) "Medium" else "Expand",
                        color = KinetixTokens.Colors.TextSecondary
                    )
                }
            }
        },
        onDismiss = onDismiss
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            placeholder = { Text("Search offline DB (e.g. incline, row, calves)") },
            singleLine = true,
            shape = KinetixTokens.Radius.NestedShape,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("exercise_picker_search")
        )

        if (suggestedExercises.isNotEmpty() && query.isBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "SUGGESTED FOR ${(suggestedForDayTitle ?: "THIS DAY").uppercase()}",
                style = MaterialTheme.typography.labelMedium,
                color = KinetixTokens.Colors.TextSecondary
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(suggestedExercises, key = { "sug_${it.id}" }) { ex ->
                    Surface(
                        onClick = {
                            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.KEYBOARD_TAP)
                            onAddExercise(ex)
                        },
                        shape = KinetixTokens.Radius.PillShape,
                        color = KinetixTokens.Colors.AccentSoft,
                        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Accent.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = KinetixTokens.Colors.Accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = ex.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = KinetixTokens.Colors.Accent
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(muscleGroups, key = { it }) { muscle ->
                FilterChip(
                    selected = selectedMuscle == muscle,
                    onClick = {
                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                        onSelectMuscle(muscle)
                    },
                    label = { Text(muscle) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = KinetixTokens.Colors.AccentSoft,
                        selectedLabelColor = KinetixTokens.Colors.Accent
                    )
                )
            }
        }

        if (muscleHeads.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(muscleHeads, key = { it }) { head ->
                    FilterChip(
                        selected = selectedHead == head,
                        onClick = {
                            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                            onSelectHead(head)
                        },
                        label = { Text(head) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = KinetixTokens.Colors.AccentSoft,
                            selectedLabelColor = KinetixTokens.Colors.Accent
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        if (exercises.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.Search,
                message = "No matching exercises in offline library.",
                actionLabel = if (onCreateCustomExercise != null) "Create Custom" else null,
                onAction = if (onCreateCustomExercise != null) {
                    { showCreateCustomDialog = true }
                } else null
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (largeDetent) 460.dp else 310.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(exercises, key = { it.id }) { exercise ->
                    val isEdited = exercise.isCustom == 1 || exercise.id in overriddenExerciseIds
                    Card(
                        containerColor = KinetixTokens.Colors.Surface2,
                        contentPadding = 12.dp,
                        modifier = Modifier.combinedClickable(
                            onClick = {
                                view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.KEYBOARD_TAP)
                                onAddExercise(exercise)
                            },
                            onLongClick = {
                                view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.LONG_PRESS)
                                onAddExercise(exercise)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DragIndicator,
                                contentDescription = "Tap or hold to add",
                                tint = KinetixTokens.Colors.TextTertiary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = exercise.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = KinetixTokens.Colors.TextPrimary,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isEdited) {
                                        StatChip(
                                            text = if (exercise.isCustom == 1) "Custom" else "Edited",
                                            foregroundColor = KinetixTokens.Colors.Accent,
                                            backgroundColor = KinetixTokens.Colors.AccentSoft
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatChip(
                                        text = exercise.muscleGroup,
                                        foregroundColor = KinetixTokens.Colors.TextPrimary,
                                        backgroundColor = KinetixTokens.Colors.Surface
                                    )
                                    Text(
                                        text = "${exercise.muscleHead} · ${exercise.equipment}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = KinetixTokens.Colors.TextSecondary
                                    )
                                }
                            }
                            if (onSaveExerciseOverride != null) {
                                IconButton(
                                    onClick = { editingLibraryExercise = exercise },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .semantics { contentDescription = "Edit ${exercise.name}" }
                                ) {
                                    Icon(
                                        Icons.Outlined.Edit,
                                        contentDescription = null,
                                        tint = KinetixTokens.Colors.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.KEYBOARD_TAP)
                                    onAddExercise(exercise)
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .semantics { contentDescription = "Add ${exercise.name}" }
                            ) {
                                Icon(
                                    Icons.Outlined.Add,
                                    contentDescription = null,
                                    tint = KinetixTokens.Colors.Accent
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateCustomDialog && onCreateCustomExercise != null) {
        var name by remember { mutableStateOf(query.trim()) }
        var muscleGroup by remember { mutableStateOf(selectedMuscle.ifBlank { "Chest" }) }
        var muscleHead by remember { mutableStateOf("Overall") }
        var secondaryMuscles by remember { mutableStateOf("") }
        var equipment by remember { mutableStateOf("Barbell") }
        var mechanic by remember { mutableStateOf("Compound") }
        var instructions by remember { mutableStateOf("") }

        val muscleChoices = remember(muscleGroups) {
            (muscleGroups + listOf("Chest", "Back", "Shoulders", "Biceps", "Triceps", "Legs", "Abs")).distinct()
        }

        AlertDialog(
            onDismissRequest = { showCreateCustomDialog = false },
            containerColor = KinetixTokens.Colors.Surface,
            title = { Text("Create Custom Exercise", color = KinetixTokens.Colors.TextPrimary) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Exercise name") },
                        placeholder = { Text("e.g. Cable Bayesian Curl") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_exercise_name_input")
                    )
                    Text("Primary Muscle", style = MaterialTheme.typography.labelMedium, color = KinetixTokens.Colors.TextSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        muscleChoices.take(8).forEach { m ->
                            FilterChip(
                                selected = muscleGroup == m,
                                onClick = { muscleGroup = m },
                                label = { Text(m) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = KinetixTokens.Colors.AccentSoft,
                                    selectedLabelColor = KinetixTokens.Colors.Accent
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = muscleHead,
                        onValueChange = { muscleHead = it },
                        label = { Text("Target head / area") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = secondaryMuscles,
                        onValueChange = { secondaryMuscles = it },
                        label = { Text("Secondary muscles (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = equipment,
                        onValueChange = { equipment = it },
                        label = { Text("Equipment") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    SegmentedControl(
                        options = listOf("Compound", "Isolation"),
                        selected = mechanic,
                        labelFor = { it },
                        onSelect = { mechanic = it }
                    )
                    OutlinedTextField(
                        value = instructions,
                        onValueChange = { instructions = it },
                        label = { Text("Form notes / instructions") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreateCustomExercise(
                                name.trim(),
                                muscleGroup,
                                muscleHead.trim().ifBlank { "Overall" },
                                secondaryMuscles.trim(),
                                equipment.trim().ifBlank { "Bodyweight" },
                                mechanic,
                                instructions.trim()
                            )
                            showCreateCustomDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KinetixTokens.Colors.Accent,
                        contentColor = KinetixTokens.Colors.TextPrimary
                    ),
                    modifier = Modifier.testTag("save_custom_exercise_btn")
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateCustomDialog = false }) { Text("Cancel") }
            }
        )
    }

    editingLibraryExercise?.let { target ->
        val existingOverride = overridesMap[target.id]
        var name by remember(target.id) { mutableStateOf(target.name) }
        var muscleGroup by remember(target.id) { mutableStateOf(target.muscleGroup) }
        var muscleHead by remember(target.id) { mutableStateOf(target.muscleHead) }
        var secondaryMuscles by remember(target.id) { mutableStateOf(target.secondaryMuscles) }
        var equipment by remember(target.id) { mutableStateOf(target.equipment) }
        var mechanic by remember(target.id) { mutableStateOf(target.mechanic.ifBlank { "Compound" }) }
        var instructions by remember(target.id) { mutableStateOf(target.instructions) }
        var restSecText by remember(target.id) {
            mutableStateOf((existingOverride?.defaultRestSeconds ?: 0).takeIf { it > 0 }?.toString() ?: "")
        }

        BottomSheet(
            title = "Edit Library Exercise",
            subtitle = if (target.isCustom == 1) "Custom exercise" else "Non-destructive override (can reset anytime)",
            largeDetent = true,
            onDismiss = { editingLibraryExercise = null }
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Exercise name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = muscleGroup,
                        onValueChange = { muscleGroup = it },
                        label = { Text("Primary muscle") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = muscleHead,
                        onValueChange = { muscleHead = it },
                        label = { Text("Target head") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = secondaryMuscles,
                    onValueChange = { secondaryMuscles = it },
                    label = { Text("Secondary muscles") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = equipment,
                        onValueChange = { equipment = it },
                        label = { Text("Equipment") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = restSecText,
                        onValueChange = { restSecText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Default rest (s)") },
                        placeholder = { Text("Auto") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                SegmentedControl(
                    options = listOf("Compound", "Isolation"),
                    selected = if (mechanic.equals("Isolation", ignoreCase = true)) "Isolation" else "Compound",
                    labelFor = { it },
                    onSelect = { mechanic = it }
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Instructions / Notes") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (target.isCustom == 0 && target.id in overriddenExerciseIds && onResetExerciseOverride != null) {
                        OutlinedButton(
                            onClick = {
                                onResetExerciseOverride(target.id)
                                editingLibraryExercise = null
                            },
                            shape = KinetixTokens.Radius.ControlShape,
                            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Reset Default", color = KinetixTokens.Colors.Destructive)
                        }
                    }
                    PrimaryButton(
                        text = "Save",
                        onClick = {
                            onSaveExerciseOverride?.invoke(
                                target.id,
                                name.trim().ifBlank { target.name },
                                muscleGroup.trim().ifBlank { target.muscleGroup },
                                muscleHead.trim().ifBlank { target.muscleHead },
                                secondaryMuscles.trim(),
                                equipment.trim().ifBlank { target.equipment },
                                mechanic,
                                instructions.trim(),
                                restSecText.toIntOrNull()?.coerceIn(15, 600) ?: 0
                            )
                            editingLibraryExercise = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
