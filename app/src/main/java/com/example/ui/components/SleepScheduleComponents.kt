package com.example.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.calculator.WaterScheduleCalculator
import com.example.ui.theme.KinetixTokens
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.performKinetixHaptic
import java.time.LocalTime

private const val MINUTES_PER_DAY = 24 * 60

fun normalizeDayMinutes(minutes: Int): Int {
    val mod = minutes % MINUTES_PER_DAY
    return if (mod < 0) mod + MINUTES_PER_DAY else mod
}

fun formatTime12h(minutesOfDay: Int): String {
    val safe = normalizeDayMinutes(minutesOfDay)
    val h24 = safe / 60
    val m = safe % 60
    val amPm = if (h24 < 12) "AM" else "PM"
    val h12 = when {
        h24 == 0 -> 12
        h24 > 12 -> h24 - 12
        else -> h24
    }
    return "%d:%02d %s".format(h12, m, amPm)
}

fun hydrationCutoffMinutes(bedMinutes: Int): Int =
    normalizeDayMinutes(bedMinutes - WaterScheduleCalculator.BEDTIME_CUTOFF_MINUTES.toInt())

fun sleepDurationMinutes(wakeMinutes: Int, bedMinutes: Int): Int {
    val wake = normalizeDayMinutes(wakeMinutes)
    val bed = normalizeDayMinutes(bedMinutes)
    val diff = (wake - bed + MINUTES_PER_DAY) % MINUTES_PER_DAY
    return if (diff == 0) MINUTES_PER_DAY else diff
}

fun formatSleepDuration(wakeMinutes: Int, bedMinutes: Int): String {
    val total = sleepDurationMinutes(wakeMinutes, bedMinutes)
    val hours = total / 60
    val mins = total % 60
    return if (mins == 0) "${hours}h" else "${hours}h ${mins}m"
}

private enum class EditingTimeTarget { WAKE, BED }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepScheduleEditorContent(
    wakeMinutes: Int,
    bedMinutes: Int,
    onWakeMinutesChange: (Int) -> Unit,
    onBedMinutesChange: (Int) -> Unit,
    showSetWakeNow: Boolean = true,
    stepIncrementMinutes: Int = 15,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    var pickerTarget by remember { mutableStateOf<EditingTimeTarget?>(null) }

    val cutoffMins = hydrationCutoffMinutes(bedMinutes)
    val sleepDur = formatSleepDuration(wakeMinutes, bedMinutes)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live plain-English explanation banner
        Surface(
            shape = KinetixTokens.Radius.NestedShape,
            color = KinetixTokens.Colors.Surface2,
            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$sleepDur sleep",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = KinetixTokens.Colors.TextPrimary
                    )
                    Text(
                        text = "Water ${formatTime12h(wakeMinutes)} → ${formatTime12h(cutoffMins)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = KinetixTokens.Colors.Hydration
                    )
                }
                Text(
                    text = "Water reminders stop 2.5h before bed (${formatTime12h(cutoffMins)}) so sleep stays uninterrupted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = KinetixTokens.Colors.TextSecondary
                )
            }
        }

        // Wake Up & Bedtime visual stepper cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TimeStepperCard(
                label = "WAKE UP",
                timeMinutes = wakeMinutes,
                icon = Icons.Outlined.WbSunny,
                accentColor = Color(0xFFFF9F0A),
                stepIncrementMinutes = stepIncrementMinutes,
                onTapTime = { pickerTarget = EditingTimeTarget.WAKE },
                onStep = { delta ->
                    view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                    onWakeMinutesChange(normalizeDayMinutes(wakeMinutes + delta))
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("wake_time_card")
            )
            TimeStepperCard(
                label = "BEDTIME",
                timeMinutes = bedMinutes,
                icon = Icons.Outlined.Bedtime,
                accentColor = Color(0xFF5E5CE6),
                stepIncrementMinutes = stepIncrementMinutes,
                onTapTime = { pickerTarget = EditingTimeTarget.BED },
                onStep = { delta ->
                    view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                    onBedMinutesChange(normalizeDayMinutes(bedMinutes + delta))
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("bed_time_card")
            )
        }

        // Quick actions row (1-tap "Woke up now" + quick bedtime presets)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showSetWakeNow) {
                val now = LocalTime.now()
                val nowMins = now.hour * 60 + now.minute
                Surface(
                    onClick = {
                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.KEYBOARD_TAP)
                        onWakeMinutesChange(nowMins)
                    },
                    shape = KinetixTokens.Radius.PillShape,
                    color = KinetixTokens.Colors.AccentSoft,
                    border = BorderStroke(1.dp, KinetixTokens.Colors.Accent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("wake_now_quick_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WbSunny,
                            contentDescription = null,
                            tint = KinetixTokens.Colors.Accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Woke up now (${formatTime12h(nowMins)})",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = KinetixTokens.Colors.Accent
                        )
                    }
                }
            }

            listOf(
                22 * 60 to "Bed 10 PM",
                23 * 60 to "Bed 11 PM",
                0 to "Bed 12 AM"
            ).forEach { (presetBedMins, label) ->
                val selected = normalizeDayMinutes(bedMinutes) == presetBedMins
                Surface(
                    onClick = {
                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                        onBedMinutesChange(presetBedMins)
                    },
                    shape = KinetixTokens.Radius.PillShape,
                    color = if (selected) KinetixTokens.Colors.Surface3 else KinetixTokens.Colors.Surface2,
                    border = BorderStroke(
                        KinetixTokens.Spacing.SeparatorWidth,
                        if (selected) KinetixTokens.Colors.TextSecondary else KinetixTokens.Colors.Separator
                    ),
                    modifier = Modifier.height(36.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = KinetixTokens.Colors.TextPrimary
                        )
                    }
                }
            }
        }
    }

    pickerTarget?.let { target ->
        val initialMins = if (target == EditingTimeTarget.WAKE) wakeMinutes else bedMinutes
        val safeMins = normalizeDayMinutes(initialMins)
        val pickerState = rememberTimePickerState(
            initialHour = safeMins / 60,
            initialMinute = safeMins % 60,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { pickerTarget = null },
            containerColor = KinetixTokens.Colors.Surface,
            titleContentColor = KinetixTokens.Colors.TextPrimary,
            title = {
                Text(
                    text = if (target == EditingTimeTarget.WAKE) "Select Wake-Up Time" else "Select Bedtime",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(
                        state = pickerState,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = KinetixTokens.Colors.Surface2,
                            clockDialSelectedContentColor = KinetixTokens.Colors.TextPrimary,
                            clockDialUnselectedContentColor = KinetixTokens.Colors.TextSecondary,
                            selectorColor = KinetixTokens.Colors.Accent,
                            containerColor = KinetixTokens.Colors.Surface,
                            periodSelectorBorderColor = KinetixTokens.Colors.Separator,
                            periodSelectorSelectedContainerColor = KinetixTokens.Colors.AccentSoft,
                            periodSelectorSelectedContentColor = KinetixTokens.Colors.Accent,
                            periodSelectorUnselectedContainerColor = KinetixTokens.Colors.Surface2,
                            periodSelectorUnselectedContentColor = KinetixTokens.Colors.TextSecondary,
                            timeSelectorSelectedContainerColor = KinetixTokens.Colors.AccentSoft,
                            timeSelectorSelectedContentColor = KinetixTokens.Colors.Accent,
                            timeSelectorUnselectedContainerColor = KinetixTokens.Colors.Surface2,
                            timeSelectorUnselectedContentColor = KinetixTokens.Colors.TextPrimary
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosen = pickerState.hour * 60 + pickerState.minute
                        if (target == EditingTimeTarget.WAKE) {
                            onWakeMinutesChange(chosen)
                        } else {
                            onBedMinutesChange(chosen)
                        }
                        pickerTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KinetixTokens.Colors.Accent,
                        contentColor = KinetixTokens.Colors.TextPrimary
                    )
                ) {
                    Text("Set Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { pickerTarget = null }) {
                    Text("Cancel", color = KinetixTokens.Colors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun TimeStepperCard(
    label: String,
    timeMinutes: Int,
    icon: ImageVector,
    accentColor: Color,
    stepIncrementMinutes: Int,
    onTapTime: () -> Unit,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val formatted = formatTime12h(timeMinutes)
    Surface(
        shape = KinetixTokens.Radius.NestedShape,
        color = KinetixTokens.Colors.Surface2,
        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = KinetixTokens.Colors.TextSecondary,
                    maxLines = 1
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(KinetixTokens.Radius.ControlShape)
                    .clickable(role = Role.Button, onClick = onTapTime)
                    .padding(vertical = 4.dp)
                    .semantics { contentDescription = "$label $formatted. Tap to open clock picker." },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = KinetixTokens.Colors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = "Pick exact time",
                    tint = KinetixTokens.Colors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { onStep(-stepIncrementMinutes) },
                    shape = CircleShape,
                    color = KinetixTokens.Colors.Surface3,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .semantics { contentDescription = "Decrease $label by $stepIncrementMinutes minutes" }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Remove,
                            contentDescription = null,
                            tint = KinetixTokens.Colors.TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Surface(
                    onClick = { onStep(stepIncrementMinutes) },
                    shape = CircleShape,
                    color = KinetixTokens.Colors.Surface3,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .semantics { contentDescription = "Increase $label by $stepIncrementMinutes minutes" }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = KinetixTokens.Colors.TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SleepScheduleBottomSheet(
    initialWakeMinutes: Int,
    initialBedMinutes: Int,
    onSave: (wakeMinutes: Int, bedMinutes: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var wakeDraft by remember(initialWakeMinutes) {
        mutableIntStateOf(normalizeDayMinutes(initialWakeMinutes))
    }
    var bedDraft by remember(initialBedMinutes) {
        mutableIntStateOf(normalizeDayMinutes(initialBedMinutes))
    }

    BottomSheet(
        title = "Sleep & Wake Schedule",
        subtitle = "Tap any time or use -/+ 15m steppers",
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SleepScheduleEditorContent(
                wakeMinutes = wakeDraft,
                bedMinutes = bedDraft,
                onWakeMinutesChange = { wakeDraft = it },
                onBedMinutesChange = { bedDraft = it },
                showSetWakeNow = true,
                stepIncrementMinutes = 15
            )
            PrimaryButton(
                text = "Save Schedule",
                onClick = {
                    onSave(wakeDraft, bedDraft)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_sleep_schedule_btn")
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}
