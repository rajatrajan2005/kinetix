package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.GoalRepProfileEntity
import com.example.data.local.entity.SplitDayEntity
import com.example.data.local.entity.SplitExerciseEntity
import com.example.data.local.entity.SplitSetTemplateEntity
import com.example.domain.model.SetType
import com.example.domain.model.SplitGoalDiffItem
import com.example.domain.model.WeightUnit
import com.example.ui.components.AppleContextMenu
import com.example.ui.components.AppleContextMenuGroup
import com.example.ui.components.AppleContextMenuItem
import com.example.ui.components.AppleEllipsisTrigger
import com.example.ui.components.BottomSheet
import com.example.ui.components.Card
import com.example.ui.components.PrimaryButton
import com.example.ui.components.StatChip
import com.example.ui.components.Stepper
import com.example.ui.theme.KinetixTokens
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.performKinetixHaptic
import com.example.ui.theme.rememberReduceAnimations

private val STANDARD_MUSCLE_TAGS = listOf(
    "Chest", "Back", "Shoulders", "Biceps", "Triceps",
    "Quads", "Hamstrings", "Glutes", "Calves", "Abs", "Legs", "Cardio"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditSplitDaySheet(
    day: SplitDayEntity,
    exercises: List<SplitExerciseEntity>,
    onSaveDayMeta: (name: String, musclesCsv: String, notes: String, isRestDay: Boolean) -> Unit,
    onDuplicateDay: () -> Unit,
    onDeleteDay: () -> Unit,
    onAddExercise: () -> Unit,
    onRemoveExercise: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(day.id) { mutableStateOf(day.name) }
    var notes by remember(day.id) { mutableStateOf(day.notes) }
    var isRestDay by remember(day.id) {
        mutableStateOf(day.isRestDay || (exercises.isEmpty() && day.name.contains("rest", ignoreCase = true)))
    }
    val selectedMuscles = remember(day.id) {
        mutableStateListOf<String>().apply {
            day.targetMusclesCsv.split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .forEach { add(it) }
        }
    }
    var customTagInput by remember(day.id) { mutableStateOf("") }

    BottomSheet(
        title = "Edit Split Day",
        subtitle = "Rename, tag muscles, toggle rest, or manage exercises",
        largeDetent = true,
        headerAction = {
            TextButton(
                onClick = {
                    val tags = selectedMuscles.distinct().joinToString(", ")
                    onSaveDayMeta(
                        name.trim().ifBlank { day.name },
                        tags,
                        notes.trim(),
                        isRestDay
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("save_split_day_btn")
            ) {
                Text("Save", color = KinetixTokens.Colors.Accent)
            }
        },
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Day Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_day_name_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(KinetixTokens.Radius.NestedShape)
                    .background(KinetixTokens.Colors.Surface2)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Rest Day",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = KinetixTokens.Colors.TextPrimary
                    )
                    Text(
                        text = "Shows recovery checklist instead of workout Start",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KinetixTokens.Colors.TextSecondary
                    )
                }
                Switch(
                    checked = isRestDay,
                    onCheckedChange = { isRestDay = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = KinetixTokens.Colors.TextPrimary,
                        checkedTrackColor = KinetixTokens.Colors.Accent,
                        uncheckedThumbColor = KinetixTokens.Colors.TextSecondary,
                        uncheckedTrackColor = KinetixTokens.Colors.Surface,
                        uncheckedBorderColor = KinetixTokens.Colors.Separator
                    ),
                    modifier = Modifier.testTag("edit_day_rest_switch")
                )
            }

            Text(
                text = if (isRestDay) "RECOVERY FOCUS TAGS" else "TARGET MUSCLE GROUPS",
                style = MaterialTheme.typography.labelMedium,
                color = KinetixTokens.Colors.TextSecondary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val allOptions = (STANDARD_MUSCLE_TAGS + selectedMuscles).distinct()
                allOptions.forEach { tag ->
                    val active = selectedMuscles.any { it.equals(tag, ignoreCase = true) }
                    FilterChip(
                        selected = active,
                        onClick = {
                            if (active) selectedMuscles.removeAll { it.equals(tag, ignoreCase = true) }
                            else selectedMuscles.add(tag)
                        },
                        label = { Text(tag) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = KinetixTokens.Colors.AccentSoft,
                            selectedLabelColor = KinetixTokens.Colors.Accent
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customTagInput,
                    onValueChange = { customTagInput = it },
                    label = { Text("Add custom tag") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        val cleaned = customTagInput.trim()
                        if (cleaned.isNotBlank() && selectedMuscles.none { it.equals(cleaned, ignoreCase = true) }) {
                            selectedMuscles.add(cleaned)
                            customTagInput = ""
                        }
                    },
                    shape = KinetixTokens.Radius.ControlShape,
                    border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Add", color = KinetixTokens.Colors.Accent)
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Day notes (optional)") },
                placeholder = { Text("e.g. Heavy compounds first, focus on eccentric") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            if (!isRestDay) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Exercises (${exercises.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = KinetixTokens.Colors.TextPrimary
                    )
                    TextButton(onClick = onAddExercise) {
                        Text("+ Add Exercise", color = KinetixTokens.Colors.Accent)
                    }
                }
                exercises.forEach { ex ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(KinetixTokens.Colors.Surface2)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = ex.exerciseName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = KinetixTokens.Colors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onRemoveExercise(ex.id) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Remove ${ex.exerciseName}",
                                tint = KinetixTokens.Colors.Destructive,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDuplicateDay()
                        onDismiss()
                    },
                    shape = KinetixTokens.Radius.ControlShape,
                    border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = KinetixTokens.Colors.TextPrimary)
                    Spacer(Modifier.width(6.dp))
                    Text("Duplicate", color = KinetixTokens.Colors.TextPrimary)
                }
                OutlinedButton(
                    onClick = {
                        onDeleteDay()
                        onDismiss()
                    },
                    shape = KinetixTokens.Radius.ControlShape,
                    border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = KinetixTokens.Colors.Destructive)
                    Spacer(Modifier.width(6.dp))
                    Text("Delete", color = KinetixTokens.Colors.Destructive)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditSplitExerciseSheet(
    exercise: SplitExerciseEntity,
    sameDaySiblings: List<SplitExerciseEntity>,
    allDays: List<SplitDayEntity>,
    defaultRestSeconds: Int,
    onSaveDetails: (
        name: String,
        muscleGroup: String,
        muscleHead: String,
        secondaryMusclesCsv: String,
        equipment: String,
        notes: String,
        restSeconds: Int
    ) -> Unit,
    onReplaceWithPicker: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveToDay: (Long) -> Unit,
    onLinkSuperset: (Long) -> Unit,
    onUnlinkSuperset: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(exercise.id) { mutableStateOf(exercise.exerciseName) }
    var muscleGroup by remember(exercise.id) { mutableStateOf(exercise.muscleGroup) }
    var muscleHead by remember(exercise.id) { mutableStateOf(exercise.muscleHead) }
    var secondaryMuscles by remember(exercise.id) { mutableStateOf(exercise.secondaryMusclesCsv) }
    var equipment by remember(exercise.id) { mutableStateOf(exercise.equipment) }
    var notes by remember(exercise.id) { mutableStateOf(exercise.notes) }
    var restSeconds by remember(exercise.id) {
        mutableIntStateOf(if (exercise.restSeconds > 0) exercise.restSeconds else defaultRestSeconds)
    }

    BottomSheet(
        title = "Edit Exercise",
        subtitle = "Customize cues, rest, superset, or move day",
        largeDetent = true,
        headerAction = {
            TextButton(
                onClick = {
                    onSaveDetails(
                        name.trim().ifBlank { exercise.exerciseName },
                        muscleGroup.trim().ifBlank { exercise.muscleGroup },
                        muscleHead.trim().ifBlank { exercise.muscleHead },
                        secondaryMuscles.trim(),
                        equipment.trim(),
                        notes.trim(),
                        restSeconds
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("save_split_exercise_btn")
            ) {
                Text("Save", color = KinetixTokens.Colors.Accent)
            }
        },
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = secondaryMuscles,
                    onValueChange = { secondaryMuscles = it },
                    label = { Text("Secondary muscles") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = equipment,
                    onValueChange = { equipment = it },
                    label = { Text("Equipment") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Form cues / notes") },
                placeholder = { Text("e.g. Tuck elbows 45°, 2s eccentric") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Stepper(
                label = "Rest Timer Override",
                valueText = "${restSeconds}s",
                onDecrement = { restSeconds = (restSeconds - 5).coerceAtLeast(5) },
                onIncrement = { restSeconds = (restSeconds + 5).coerceAtMost(600) },
                decrementEnabled = restSeconds > 5,
                incrementEnabled = restSeconds < 600,
                accentColor = KinetixTokens.Colors.Accent,
                initialRawValueForTyping = restSeconds.toString(),
                onDirectValueCommit = { raw ->
                    raw.toIntOrNull()?.let { restSeconds = it.coerceIn(5, 600) }
                },
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(30, 45, 60, 75, 90, 120, 150, 180).forEach { sec ->
                    FilterChip(
                        selected = restSeconds == sec,
                        onClick = { restSeconds = sec },
                        label = { Text("${sec}s") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = KinetixTokens.Colors.AccentSoft,
                            selectedLabelColor = KinetixTokens.Colors.Accent
                        )
                    )
                }
            }

            // Superset section
            Text(
                text = "SUPERSET",
                style = MaterialTheme.typography.labelMedium,
                color = KinetixTokens.Colors.TextSecondary
            )
            if (exercise.supersetGroupId != null) {
                OutlinedButton(
                    onClick = {
                        onUnlinkSuperset()
                        onDismiss()
                    },
                    shape = KinetixTokens.Radius.ControlShape,
                    border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.LinkOff, contentDescription = null, tint = KinetixTokens.Colors.Destructive, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Unlink from Superset", color = KinetixTokens.Colors.Destructive)
                }
            } else {
                val otherSiblings = sameDaySiblings.filter { it.id != exercise.id }
                if (otherSiblings.isEmpty()) {
                    Text(
                        text = "Add another exercise to this day to pair a superset.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KinetixTokens.Colors.TextSecondary
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        otherSiblings.forEach { sib ->
                            Surface(
                                onClick = {
                                    onLinkSuperset(sib.id)
                                    onDismiss()
                                },
                                shape = KinetixTokens.Radius.PillShape,
                                color = KinetixTokens.Colors.Surface2,
                                border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Outlined.Link, contentDescription = null, tint = KinetixTokens.Colors.Accent, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = "Pair with ${sib.exerciseName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = KinetixTokens.Colors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Move to another day
            val otherDays = allDays.filter { it.id != exercise.splitDayId && !it.isRestDay }
            if (otherDays.isNotEmpty()) {
                Text(
                    text = "MOVE TO ANOTHER DAY",
                    style = MaterialTheme.typography.labelMedium,
                    color = KinetixTokens.Colors.TextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    otherDays.forEach { targetDay ->
                        Surface(
                            onClick = {
                                onMoveToDay(targetDay.id)
                                onDismiss()
                            },
                            shape = KinetixTokens.Radius.PillShape,
                            color = KinetixTokens.Colors.Surface2,
                            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator)
                        ) {
                            Text(
                                text = targetDay.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = KinetixTokens.Colors.TextPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onReplaceWithPicker()
                    },
                    shape = KinetixTokens.Radius.ControlShape,
                    border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Outlined.SwapHoriz, contentDescription = null, tint = KinetixTokens.Colors.Accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Replace", color = KinetixTokens.Colors.TextPrimary)
                }
                OutlinedButton(
                    onClick = {
                        onDuplicate()
                        onDismiss()
                    },
                    shape = KinetixTokens.Radius.ControlShape,
                    border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = KinetixTokens.Colors.TextPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Duplicate", color = KinetixTokens.Colors.TextPrimary)
                }
            }

            OutlinedButton(
                onClick = {
                    onDelete()
                    onDismiss()
                },
                shape = KinetixTokens.Radius.ControlShape,
                border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Remove from Split", color = KinetixTokens.Colors.Destructive)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InlineSplitSetEditor(
    splitExercise: SplitExerciseEntity,
    sets: List<SplitSetTemplateEntity>,
    weightUnit: WeightUnit,
    onAddSet: () -> Unit,
    onDuplicateSet: (Long) -> Unit,
    onUpdateSet: (SplitSetTemplateEntity) -> Unit,
    onDeleteSet: (Long) -> Unit
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val reduceMotion = rememberReduceAnimations()
    var editingMetaSet by remember { mutableStateOf<SplitSetTemplateEntity?>(null) }
    var typingNumberTarget by remember { mutableStateOf<Pair<SplitSetTemplateEntity, Boolean>?>(null) } // true = weight, false = reps
    var menuOpenSetId by remember { mutableStateOf<Long?>(null) }
    var menuAnchorBounds by remember { mutableStateOf<Rect?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SET TEMPLATES (${sets.size})",
                style = MaterialTheme.typography.labelMedium,
                color = KinetixTokens.Colors.TextSecondary
            )
            Surface(
                onClick = {
                    view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.KEYBOARD_TAP)
                    onAddSet()
                },
                shape = KinetixTokens.Radius.PillShape,
                color = KinetixTokens.Colors.AccentSoft,
                modifier = Modifier.testTag("add_split_set_${splitExercise.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, tint = KinetixTokens.Colors.Accent, modifier = Modifier.size(14.dp))
                    Text("+ Set", style = MaterialTheme.typography.labelMedium, color = KinetixTokens.Colors.Accent)
                }
            }
        }

        sets.forEachIndexed { idx, setRow ->
            val setType = runCatching { SetType.valueOf(setRow.setType) }.getOrDefault(SetType.WORKING)
            val isWarmup = setType == SetType.WARMUP
            val displayWeight = weightUnit.toDisplay(setRow.targetWeightKg)
            val weightText = if (setRow.targetWeightKg <= 0.0) {
                "— ${weightUnit.label}"
            } else {
                weightUnit.formatValue(setRow.targetWeightKg)
            }
            val isRowMenuOpen = menuOpenSetId == setRow.id
            val liftScale by animateFloatAsState(
                targetValue = if (isRowMenuOpen && !reduceMotion) 1.015f else 1f,
                animationSpec = KinetixTokens.Motion.pressSpring(reduceMotion),
                label = "setRowLift"
            )
            var rowBounds by remember { mutableStateOf<Rect?>(null) }
            var triggerBounds by remember { mutableStateOf<Rect?>(null) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = liftScale
                        scaleY = liftScale
                    }
                    .onGloballyPositioned { rowBounds = it.boundsInWindow() }
                    .clip(RoundedCornerShape(10.dp))
                    .background(KinetixTokens.Colors.Surface)
                    .combinedClickable(
                        onClick = { editingMetaSet = setRow },
                        onLongClick = {
                            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.LONG_PRESS)
                            menuAnchorBounds = triggerBounds ?: rowBounds
                            menuOpenSetId = setRow.id
                        }
                    )
                    .padding(start = 8.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // SetType Badge (tap to cycle W -> S -> D -> F)
                Surface(
                    onClick = {
                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                        onUpdateSet(setRow.copy(setType = setType.next().name))
                    },
                    shape = RoundedCornerShape(8.dp),
                    color = if (isWarmup) KinetixTokens.Colors.Surface2 else KinetixTokens.Colors.AccentSoft,
                    border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                    modifier = Modifier.size(width = 34.dp, height = 32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (setType == SetType.WORKING) "${idx + 1}" else setType.badge,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (isWarmup) KinetixTokens.Colors.TextSecondary else KinetixTokens.Colors.Accent
                        )
                    }
                }

                // Weight control (- [value] +)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        onClick = {
                            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                            val nextDisplay = (displayWeight - weightUnit.stepIncrementDisplay()).coerceAtLeast(0.0)
                            onUpdateSet(setRow.copy(targetWeightKg = weightUnit.toKg(nextDisplay)))
                        },
                        shape = RoundedCornerShape(6.dp),
                        color = KinetixTokens.Colors.Surface2,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Remove, contentDescription = "Decrease weight", tint = KinetixTokens.Colors.TextSecondary, modifier = Modifier.size(14.dp))
                        }
                    }
                    Text(
                        text = weightText,
                        style = MaterialTheme.typography.labelLarge,
                        color = KinetixTokens.Colors.TextPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { typingNumberTarget = setRow to true }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                    Surface(
                        onClick = {
                            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                            val nextDisplay = displayWeight + weightUnit.stepIncrementDisplay()
                            onUpdateSet(setRow.copy(targetWeightKg = weightUnit.toKg(nextDisplay)))
                        },
                        shape = RoundedCornerShape(6.dp),
                        color = KinetixTokens.Colors.Surface2,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Add, contentDescription = "Increase weight", tint = KinetixTokens.Colors.TextPrimary, modifier = Modifier.size(14.dp))
                        }
                    }
                }

                // Reps control (- [reps] +)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        onClick = {
                            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                            onUpdateSet(setRow.copy(targetReps = (setRow.targetReps - 1).coerceAtLeast(1)))
                        },
                        shape = RoundedCornerShape(6.dp),
                        color = KinetixTokens.Colors.Surface2,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Remove, contentDescription = "Decrease reps", tint = KinetixTokens.Colors.TextSecondary, modifier = Modifier.size(14.dp))
                        }
                    }
                    Text(
                        text = "${setRow.targetReps}r",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = KinetixTokens.Colors.Accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { typingNumberTarget = setRow to false }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                    Surface(
                        onClick = {
                            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                            onUpdateSet(setRow.copy(targetReps = (setRow.targetReps + 1).coerceAtMost(100)))
                        },
                        shape = RoundedCornerShape(6.dp),
                        color = KinetixTokens.Colors.Surface2,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Add, contentDescription = "Increase reps", tint = KinetixTokens.Colors.TextPrimary, modifier = Modifier.size(14.dp))
                        }
                    }
                }

                // Done check
                IconButton(
                    onClick = {
                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                        onUpdateSet(setRow.copy(done = !setRow.done))
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (setRow.done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = "Mark set done",
                        tint = if (setRow.done) KinetixTokens.Colors.Accent else KinetixTokens.Colors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                AppleEllipsisTrigger(
                    onClick = {
                        menuAnchorBounds = triggerBounds ?: rowBounds
                        menuOpenSetId = setRow.id
                    },
                    onBoundsChanged = { triggerBounds = it },
                    contentDescription = "Set ${idx + 1} options",
                    modifier = Modifier.testTag("set_template_menu_${setRow.id}")
                )
            }

            AppleContextMenu(
                expanded = isRowMenuOpen,
                onDismissRequest = { menuOpenSetId = null },
                anchorBoundsInWindow = menuAnchorBounds,
                groups = listOf(
                    AppleContextMenuGroup(
                        listOf(
                            AppleContextMenuItem(
                                label = "Edit RPE & Tempo",
                                icon = Icons.Outlined.Edit,
                                onClick = { editingMetaSet = setRow }
                            ),
                            AppleContextMenuItem(
                                label = "Cycle to ${setType.next().label}",
                                icon = Icons.Outlined.Tune,
                                onClick = { onUpdateSet(setRow.copy(setType = setType.next().name)) }
                            ),
                            AppleContextMenuItem(
                                label = if (setRow.done) "Mark Undone" else "Mark Done",
                                icon = if (setRow.done) Icons.Outlined.RadioButtonUnchecked else Icons.Outlined.CheckCircle,
                                onClick = { onUpdateSet(setRow.copy(done = !setRow.done)) }
                            )
                        )
                    ),
                    AppleContextMenuGroup(
                        listOf(
                            AppleContextMenuItem(
                                label = "Duplicate set",
                                icon = Icons.Outlined.ContentCopy,
                                onClick = { onDuplicateSet(setRow.id) }
                            )
                        )
                    ),
                    AppleContextMenuGroup(
                        listOf(
                            AppleContextMenuItem(
                                label = "Delete set",
                                icon = Icons.Outlined.DeleteOutline,
                                isDestructive = true,
                                onClick = { onDeleteSet(setRow.id) }
                            )
                        )
                    )
                )
            )
        }
    }

    typingNumberTarget?.let { (setRow, isWeight) ->
        var raw by remember(setRow.id, isWeight) {
            mutableStateOf(
                if (isWeight) weightUnit.formatShort(setRow.targetWeightKg) else setRow.targetReps.toString()
            )
        }
        AlertDialog(
            onDismissRequest = { typingNumberTarget = null },
            containerColor = KinetixTokens.Colors.Surface,
            title = { Text(if (isWeight) "Target Weight (${weightUnit.label})" else "Target Reps") },
            text = {
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it.filter { ch -> ch.isDigit() || (isWeight && ch == '.') } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = if (isWeight) KeyboardType.Decimal else KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isWeight) {
                            val d = raw.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                            onUpdateSet(setRow.copy(targetWeightKg = weightUnit.toKg(d)))
                        } else {
                            val r = raw.toIntOrNull()?.coerceIn(1, 100) ?: setRow.targetReps
                            onUpdateSet(setRow.copy(targetReps = r))
                        }
                        typingNumberTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KinetixTokens.Colors.Accent,
                        contentColor = KinetixTokens.Colors.TextPrimary
                    )
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { typingNumberTarget = null }) { Text("Cancel") }
            }
        )
    }

    editingMetaSet?.let { setRow ->
        var rpeText by remember(setRow.id) { mutableStateOf(setRow.targetRpe?.toString() ?: "") }
        var tempoText by remember(setRow.id) { mutableStateOf(setRow.tempo) }
        var selectedType by remember(setRow.id) {
            mutableStateOf(runCatching { SetType.valueOf(setRow.setType) }.getOrDefault(SetType.WORKING))
        }
        AlertDialog(
            onDismissRequest = { editingMetaSet = null },
            containerColor = KinetixTokens.Colors.Surface,
            title = { Text("Set Type, RPE & Tempo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SetType.entries.forEach { t ->
                            FilterChip(
                                selected = selectedType == t,
                                onClick = { selectedType = t },
                                label = { Text(t.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = KinetixTokens.Colors.AccentSoft,
                                    selectedLabelColor = KinetixTokens.Colors.Accent
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = rpeText,
                        onValueChange = { rpeText = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
                        label = { Text("Target RPE (e.g. 8.5, optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tempoText,
                        onValueChange = { tempoText = it.take(12) },
                        label = { Text("Tempo (e.g. 3-1-1-0, optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateSet(
                            setRow.copy(
                                setType = selectedType.name,
                                targetRpe = rpeText.toDoubleOrNull()?.coerceIn(1.0, 10.0),
                                tempo = tempoText.trim()
                            )
                        )
                        editingMetaSet = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KinetixTokens.Colors.Accent,
                        contentColor = KinetixTokens.Colors.TextPrimary
                    )
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingMetaSet = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun GoalProfilesSheet(
    profiles: List<GoalRepProfileEntity>,
    activeGoalKey: String,
    onSaveGoalProfile: (GoalRepProfileEntity) -> Unit,
    onPreviewApplyGoal: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedKey by remember(activeGoalKey) { mutableStateOf(activeGoalKey) }
    val selectedProfile = profiles.firstOrNull { it.goalKey == selectedKey } ?: profiles.firstOrNull()

    BottomSheet(
        title = "Goal Rep Ranges",
        subtitle = "Customize sets, reps & rest per goal, then apply safely",
        largeDetent = true,
        onDismiss = onDismiss
    ) {
        if (selectedProfile != null) {
            var sets by remember(selectedProfile) { mutableIntStateOf(selectedProfile.defaultSets) }
            var repMin by remember(selectedProfile) { mutableIntStateOf(selectedProfile.repMin) }
            var repMax by remember(selectedProfile) { mutableIntStateOf(selectedProfile.repMax) }
            var restSec by remember(selectedProfile) { mutableIntStateOf(selectedProfile.restSeconds) }

            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    profiles.forEach { profile ->
                        val active = profile.goalKey == selectedProfile.goalKey
                        FilterChip(
                            selected = active,
                            onClick = { selectedKey = profile.goalKey },
                            label = {
                                Text(
                                    text = profile.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KinetixTokens.Colors.AccentSoft,
                                selectedLabelColor = KinetixTokens.Colors.Accent
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Card(containerColor = KinetixTokens.Colors.Surface2, contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedProfile.label,
                            style = MaterialTheme.typography.titleLarge,
                            color = KinetixTokens.Colors.TextPrimary
                        )
                        if (selectedProfile.goalKey == activeGoalKey) {
                            StatChip(
                                text = "Active Goal",
                                foregroundColor = KinetixTokens.Colors.Accent,
                                backgroundColor = KinetixTokens.Colors.AccentSoft
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Stepper(
                            label = "Default Sets",
                            valueText = "$sets",
                            onDecrement = { sets = (sets - 1).coerceAtLeast(1) },
                            onIncrement = { sets = (sets + 1).coerceAtMost(12) },
                            initialRawValueForTyping = sets.toString(),
                            onDirectValueCommit = { raw -> raw.toIntOrNull()?.let { sets = it.coerceIn(1, 12) } },
                            modifier = Modifier.weight(1f)
                        )
                        Stepper(
                            label = "Rest (sec)",
                            valueText = "${restSec}s",
                            onDecrement = { restSec = (restSec - 15).coerceAtLeast(15) },
                            onIncrement = { restSec = (restSec + 15).coerceAtMost(600) },
                            accentColor = KinetixTokens.Colors.Accent,
                            initialRawValueForTyping = restSec.toString(),
                            onDirectValueCommit = { raw -> raw.toIntOrNull()?.let { restSec = it.coerceIn(15, 600) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Stepper(
                            label = "Min Reps",
                            valueText = "$repMin",
                            onDecrement = { repMin = (repMin - 1).coerceAtLeast(1) },
                            onIncrement = { repMin = (repMin + 1).coerceAtMost(repMax) },
                            modifier = Modifier.weight(1f)
                        )
                        Stepper(
                            label = "Max Reps",
                            valueText = "$repMax",
                            onDecrement = { repMax = (repMax - 1).coerceAtLeast(repMin) },
                            onIncrement = { repMax = (repMax + 1).coerceAtMost(40) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onSaveGoalProfile(
                                selectedProfile.copy(
                                    defaultSets = sets,
                                    repMin = repMin,
                                    repMax = repMax,
                                    restSeconds = restSec
                                )
                            )
                        },
                        shape = KinetixTokens.Radius.ControlShape,
                        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Save Preset", color = KinetixTokens.Colors.TextPrimary)
                    }
                    PrimaryButton(
                        text = "Apply to Split",
                        onClick = {
                            onSaveGoalProfile(
                                selectedProfile.copy(
                                    defaultSets = sets,
                                    repMin = repMin,
                                    repMax = repMax,
                                    restSeconds = restSec
                                )
                            )
                            onDismiss()
                            onPreviewApplyGoal(selectedProfile.goalKey)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("apply_goal_profile_btn")
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
fun GoalSwitchDiffDialog(
    targetGoal: GoalRepProfileEntity,
    diffItems: List<SplitGoalDiffItem>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KinetixTokens.Colors.Surface,
        title = {
            Text(
                text = "Apply ${targetGoal.label} Prescription?",
                color = KinetixTokens.Colors.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Your split days and exercises stay intact. Only sets, reps, and rest times update to ${targetGoal.defaultSets}×${targetGoal.repMin}–${targetGoal.repMax} (${targetGoal.restSeconds}s).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = KinetixTokens.Colors.TextSecondary
                )
                HorizontalDivider(color = KinetixTokens.Colors.Separator)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(diffItems, key = { it.splitExerciseId }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(KinetixTokens.Colors.Surface2)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.exerciseName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = KinetixTokens.Colors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.dayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = KinetixTokens.Colors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${item.oldSets}×${item.oldRepMin}-${item.oldRepMax} → ${item.newSets}×${item.newRepMin}-${item.newRepMax}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = KinetixTokens.Colors.Accent
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = KinetixTokens.Colors.Accent,
                    contentColor = KinetixTokens.Colors.TextPrimary
                ),
                modifier = Modifier.testTag("confirm_goal_diff_btn")
            ) { Text("Confirm Update") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = KinetixTokens.Colors.TextSecondary) }
        }
    )
}
