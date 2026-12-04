package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.WorkoutFocusOption
import com.example.ui.components.Card
import com.example.ui.components.PrimaryButton
import com.example.ui.components.StatChip
import com.example.ui.theme.KinetixTokens
import com.example.ui.viewmodel.AiWorkoutCoachUiState
import com.example.ui.viewmodel.WorkoutUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiWorkoutCoachCard(
    state: WorkoutUiState,
    onSelectFocus: (WorkoutFocusOption) -> Unit,
    onSuggestWorkout: () -> Unit,
    onApplyToToday: () -> Unit,
    onSaveToSplit: () -> Unit,
    onDismissStatus: () -> Unit,
    inSheet: Boolean = false
) {
    val content: @Composable () -> Unit = {
        val isLoading = state.coachState is AiWorkoutCoachUiState.Loading
        Column(
            modifier = if (inSheet) {
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("ai_workout_coach_card")
            } else {
                Modifier.fillMaxWidth()
            },
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!inSheet) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = KinetixTokens.Colors.Accent
                        )
                        Text(
                            text = "AI Workout Coach",
                            style = MaterialTheme.typography.titleLarge,
                            color = KinetixTokens.Colors.TextPrimary
                        )
                    }
                    StatChip(
                        text = "${state.activityLevelLabel} · ${state.trainingGoal.label}",
                        foregroundColor = KinetixTokens.Colors.Accent,
                        backgroundColor = KinetixTokens.Colors.AccentSoft
                    )
                }
            }

            Text(
                text = "Suggests exercises, sets, reps, and rest tuned to your activity level and recent weekly volume.",
                style = MaterialTheme.typography.bodySmall,
                color = KinetixTokens.Colors.TextSecondary
            )

            if (!state.coachStatusMessage.isNullOrBlank()) {
                Surface(
                    shape = KinetixTokens.Radius.NestedShape,
                    color = KinetixTokens.Colors.Surface2,
                    border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.coachStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = KinetixTokens.Colors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissStatus) {
                            Text("OK", color = KinetixTokens.Colors.Accent)
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WorkoutFocusOption.entries.forEach { option ->
                    FilterChip(
                        selected = state.selectedCoachFocus == option,
                        onClick = { onSelectFocus(option) },
                        label = { Text(option.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = KinetixTokens.Colors.AccentSoft,
                            selectedLabelColor = KinetixTokens.Colors.Accent
                        ),
                        modifier = Modifier.testTag("ai_coach_focus_${option.name}")
                    )
                }
            }

            PrimaryButton(
                text = when {
                    isLoading -> "Tailoring Workout..."
                    state.coachState is AiWorkoutCoachUiState.Success -> "Refresh AI Suggestion"
                    else -> "Suggest Workout for Me"
                },
                onClick = onSuggestWorkout,
                enabled = !isLoading,
                icon = Icons.Outlined.AutoAwesome,
                containerColor = KinetixTokens.Colors.Accent,
                contentColor = KinetixTokens.Colors.TextPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_coach_suggest_btn")
            )

            if (isLoading) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = KinetixTokens.Colors.Accent
                    )
                    Text(
                        text = "Calibrating volume & intensity to your ${state.activityLevelLabel.lowercase()} profile...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KinetixTokens.Colors.TextSecondary
                    )
                }
            }

            when (val coach = state.coachState) {
                is AiWorkoutCoachUiState.Error -> {
                    Surface(
                        shape = KinetixTokens.Radius.NestedShape,
                        color = KinetixTokens.Colors.DestructiveSoft,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = coach.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = KinetixTokens.Colors.Destructive,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                is AiWorkoutCoachUiState.Success -> {
                    val suggestion = coach.suggestion
                    Surface(
                        shape = KinetixTokens.Radius.NestedShape,
                        color = KinetixTokens.Colors.Surface2,
                        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_coach_result_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = suggestion.workoutTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = KinetixTokens.Colors.TextPrimary
                                    )
                                    Text(
                                        text = "${suggestion.estimatedDurationMinutes} min · ${suggestion.intensityGuidance}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = KinetixTokens.Colors.Accent
                                    )
                                }
                                StatChip(
                                    text = "${suggestion.exercises.size} exercises",
                                    foregroundColor = KinetixTokens.Colors.Accent,
                                    backgroundColor = KinetixTokens.Colors.AccentSoft
                                )
                            }

                            if (suggestion.activityAdaptationNote.isNotBlank()) {
                                Text(
                                    text = suggestion.activityAdaptationNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = KinetixTokens.Colors.TextSecondary
                                )
                            }

                            HorizontalDivider(color = KinetixTokens.Colors.Separator)

                            suggestion.exercises.forEachIndexed { idx, ex ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ex.name,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                            color = KinetixTokens.Colors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val cue = if (ex.notes.isNotBlank()) " · ${ex.notes}" else ""
                                        Text(
                                            text = "${ex.muscleGroup}$cue",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = KinetixTokens.Colors.TextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.size(8.dp))
                                    Text(
                                        text = "${ex.sets}×${ex.repMin}–${ex.repMax} · ${ex.restSeconds}s",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                        color = KinetixTokens.Colors.Accent
                                    )
                                }
                                if (idx < suggestion.exercises.lastIndex) {
                                    HorizontalDivider(color = KinetixTokens.Colors.Separator)
                                }
                            }

                            Spacer(Modifier.height(2.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PrimaryButton(
                                    text = if (state.activeSession != null) "Add to Today" else "Start Today",
                                    onClick = onApplyToToday,
                                    icon = Icons.Outlined.PlayArrow,
                                    containerColor = KinetixTokens.Colors.Accent,
                                    contentColor = KinetixTokens.Colors.TextPrimary,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_coach_apply_today_btn")
                                )
                                OutlinedButton(
                                    onClick = onSaveToSplit,
                                    shape = KinetixTokens.Radius.ControlShape,
                                    border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("ai_coach_save_split_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.BookmarkBorder,
                                        contentDescription = null,
                                        tint = KinetixTokens.Colors.TextPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.size(6.dp))
                                    Text(
                                        text = "Save to Split",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = KinetixTokens.Colors.TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                else -> Unit
            }

            if (inSheet) {
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (inSheet) {
        content()
    } else {
        Card(modifier = Modifier.testTag("ai_workout_coach_card")) {
            content()
        }
    }
}
