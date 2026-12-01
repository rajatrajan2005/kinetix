package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.UserProfileEntity
import com.example.domain.calculator.MacroCalculator
import com.example.domain.calculator.TrainingTuningCalculator
import com.example.domain.model.ActivityLevel
import com.example.domain.model.NutritionGoal
import com.example.domain.model.Sex
import com.example.domain.model.SportDiscipline
import com.example.domain.model.TrainingGoal
import com.example.domain.model.WeightUnit
import com.example.ui.components.ActivityRingMetric
import com.example.ui.components.AppleCollapsedNavBar
import com.example.ui.components.AppleCustomSlider
import com.example.ui.components.AppleGroupedSection
import com.example.ui.components.AppleLargeTitleHeader
import com.example.ui.components.AppleRowDivider
import com.example.ui.components.AppleSavedToast
import com.example.ui.components.AvatarAdjustDialog
import com.example.ui.components.BottomSheet
import com.example.ui.components.Card
import com.example.ui.components.ListRow
import com.example.ui.components.LocalPhotoImage
import com.example.ui.components.SegmentedControl
import com.example.ui.components.SleepScheduleBottomSheet
import com.example.ui.components.Stepper
import com.example.ui.components.applePressScale
import com.example.ui.components.formatPossessiveProfileTitle
import com.example.ui.components.formatSleepDuration
import com.example.ui.components.formatTime12h
import com.example.ui.components.hydrationCutoffMinutes
import com.example.ui.theme.AppleRingColor
import com.example.ui.theme.KinetixTokens
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.RingColorConfig
import com.example.ui.theme.performKinetixHaptic
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    profile: UserProfileEntity,
    onSaveAvatarBitmap: (Bitmap) -> Unit,
    onUpdateProfile: (
        displayName: String?,
        age: Int?,
        sex: Sex?,
        heightCm: Double?,
        weightKg: Double?,
        activityLevel: ActivityLevel?,
        nutritionGoal: NutritionGoal?,
        trainingGoal: TrainingGoal?,
        cutDeficitPct: Double?,
        proteinPerKg: Double?,
        wakeTimeMinutes: Int?,
        bedTimeMinutes: Int?,
        waterMlPerKg: Double?,
        stepGoal: Int?,
        trackCycle: Boolean?,
        cycleLengthDays: Int?,
        periodLengthDays: Int?,
        sportType: SportDiscipline?,
        weightUnit: WeightUnit?,
        defaultRestSeconds: Int?,
        hapticsEnabled: Boolean?,
        reduceMotionEnabled: Boolean?,
        customKcalTarget: Int?,
        customProteinTargetG: Int?
    ) -> Unit,
    onOpenGoalProfiles: () -> Unit = {},
    onOpenExactAlarmSettings: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    canScheduleExactAlarms: Boolean = true,
    hasNotificationListener: Boolean = false,
    reduceTransparency: Boolean = false,
    onToggleReduceTransparency: (Boolean) -> Unit = {},
    ringColors: RingColorConfig = RingColorConfig(),
    onUpdateRingColors: (RingColorConfig) -> Unit = {},
    stepsReminderEnabled: Boolean = true,
    stepsReminderMinutes: Int = 20 * 60 + 30,
    onUpdateStepsReminder: (enabled: Boolean, minutesOfDay: Int) -> Unit = { _, _ -> }
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    val navInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomClearance = KinetixTokens.Spacing.NavBarClearance + navInsetBottom

    val currentSex = runCatching { Sex.valueOf(profile.sex) }.getOrDefault(Sex.MALE)
    val currentActivity = runCatching { ActivityLevel.valueOf(profile.activityLevel) }
        .getOrDefault(ActivityLevel.MODERATE)
    val currentNGoal = runCatching { NutritionGoal.valueOf(profile.nutritionGoal) }
        .getOrDefault(NutritionGoal.MAINTAIN)
    val currentTGoal = runCatching { TrainingGoal.valueOf(profile.trainingGoal) }
        .getOrDefault(TrainingGoal.HYPERTROPHY)
    val currentSport = runCatching { SportDiscipline.valueOf(profile.sportType) }
        .getOrDefault(SportDiscipline.NONE)
    val currentWeightUnit = runCatching { WeightUnit.valueOf(profile.weightUnit) }
        .getOrDefault(WeightUnit.KG)

    val macroPreview = remember(profile) {
        MacroCalculator.calculate(
            age = profile.age,
            sex = currentSex,
            heightCm = profile.heightCm,
            weightKg = profile.weightKg,
            activityLevel = currentActivity,
            nutritionGoal = currentNGoal,
            cutDeficitPct = profile.cutDeficitPct,
            proteinPerKg = profile.proteinPerKg,
            customKcalTarget = profile.customKcalTarget,
            customProteinTargetG = profile.customProteinTargetG
        )
    }

    val hasEnteredName = remember(profile.displayName) {
        val trimmed = profile.displayName.trim()
        trimmed.isNotBlank() && !trimmed.equals("Athlete", ignoreCase = true)
    }
    var nameInput by remember(profile.displayName) {
        mutableStateOf(if (hasEnteredName) profile.displayName else "")
    }
    var weightInput by remember(profile.weightKg, currentWeightUnit) {
        mutableStateOf(currentWeightUnit.formatShort(profile.weightKg))
    }
    var heightInput by remember(profile.heightCm) { mutableStateOf(profile.heightCm.toString()) }
    var ageInput by remember(profile.age) { mutableStateOf(profile.age.toString()) }

    var savedToastCounter by remember { mutableIntStateOf(0) }
    var showSavedToast by remember { mutableStateOf(false) }

    var showRenameDialog by remember { mutableStateOf(false) }
    var showActivitySheet by remember { mutableStateOf(false) }
    var showSportSheet by remember { mutableStateOf(false) }
    var showNutritionGoalSheet by remember { mutableStateOf(false) }
    var showWakeDialog by remember { mutableStateOf(false) }
    var showStepsReminderDialog by remember { mutableStateOf(false) }
    var showCustomTargetsDialog by remember { mutableStateOf(false) }
    var editingRingMetric by remember { mutableStateOf<ActivityRingMetric?>(null) }

    var cropSourceUri by remember { mutableStateOf<Uri?>(null) }
    var cropExistingPath by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(savedToastCounter) {
        if (savedToastCounter > 0) {
            showSavedToast = true
            delay(1_600)
            showSavedToast = false
        }
    }

    fun triggerSavedToast() {
        savedToastCounter += 1
    }

    fun patchProfile(
        displayName: String? = null,
        age: Int? = null,
        sex: Sex? = null,
        heightCm: Double? = null,
        weightKg: Double? = null,
        activityLevel: ActivityLevel? = null,
        nutritionGoal: NutritionGoal? = null,
        trainingGoal: TrainingGoal? = null,
        cutDeficitPct: Double? = null,
        proteinPerKg: Double? = null,
        wakeTimeMinutes: Int? = null,
        bedTimeMinutes: Int? = null,
        waterMlPerKg: Double? = null,
        stepGoal: Int? = null,
        trackCycle: Boolean? = null,
        cycleLengthDays: Int? = null,
        periodLengthDays: Int? = null,
        sportType: SportDiscipline? = null,
        weightUnit: WeightUnit? = null,
        defaultRestSeconds: Int? = null,
        hapticsEnabledOverride: Boolean? = null,
        reduceMotionEnabled: Boolean? = null,
        customKcalTarget: Int? = null,
        customProteinTargetG: Int? = null
    ) {
        onUpdateProfile(
            displayName, age, sex, heightCm, weightKg, activityLevel, nutritionGoal, trainingGoal,
            cutDeficitPct, proteinPerKg, wakeTimeMinutes, bedTimeMinutes, waterMlPerKg, stepGoal,
            trackCycle, cycleLengthDays, periodLengthDays, sportType, weightUnit,
            defaultRestSeconds, hapticsEnabledOverride, reduceMotionEnabled, customKcalTarget, customProteinTargetG
        )
    }

    fun commitNameEntry(raw: String) {
        val cleaned = raw.trim().take(40)
        if (cleaned.isNotBlank()) {
            patchProfile(displayName = cleaned)
            focusManager.clearFocus()
            triggerSavedToast()
        }
    }

    // Auto-save numeric biometrics smoothly when valid values change
    LaunchedEffect(ageInput, heightInput, weightInput, currentWeightUnit) {
        val parsedAge = ageInput.trim().toIntOrNull()?.takeIf { it in 13..100 }
        val parsedHeight = heightInput.trim().toDoubleOrNull()?.takeIf { it in 110.0..240.0 }
        val parsedDisplayWeight = weightInput.trim().toDoubleOrNull()
        val parsedWeightKg = parsedDisplayWeight?.let { currentWeightUnit.toKg(it) }?.takeIf { it in 30.0..280.0 }
        val ageChanged = parsedAge != null && parsedAge != profile.age
        val heightChanged = parsedHeight != null && kotlin.math.abs(parsedHeight - profile.heightCm) > 0.05
        val weightChanged = parsedWeightKg != null && kotlin.math.abs(parsedWeightKg - profile.weightKg) > 0.15
        if (ageChanged || heightChanged || weightChanged) {
            delay(550)
            patchProfile(
                age = if (ageChanged) parsedAge else null,
                heightCm = if (heightChanged) parsedHeight else null,
                weightKg = if (weightChanged) parsedWeightKg else null
            )
            triggerSavedToast()
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            cropExistingPath = null
            cropSourceUri = uri
        }
    }

    val profileTitle = remember(profile.displayName) {
        formatPossessiveProfileTitle(profile.displayName)
    }
    val cleanTitleName = remember(profile.displayName) {
        val raw = profile.displayName.trim().ifBlank { "Athlete" }
        raw.split(Regex("\\s+")).joinToString(" ") { w ->
            w.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase() else ch.toString() }
        }
    }
    val initialChar = cleanTitleName.firstOrNull()?.uppercaseChar()?.toString() ?: "A"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KinetixTokens.Colors.Background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = KinetixTokens.Spacing.ScreenHorizontal,
                top = 12.dp,
                end = KinetixTokens.Spacing.ScreenHorizontal,
                bottom = bottomClearance
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "settings_header") {
                AppleLargeTitleHeader(
                    title = profileTitle,
                    subtitle = "Profile & Preferences",
                    modifier = Modifier.testTag("profile_title_heading")
                )
            }

            // 1. Identity & Avatar Inset Section (Auto-saved)
            item(key = "identity_avatar_card") {
                AppleGroupedSection(header = "ATHLETE") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .applePressScale()
                                .clickable {
                                    avatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            LocalPhotoImage(
                                filePath = profile.profilePhotoPath,
                                contentDescription = "$cleanTitleName avatar",
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(KinetixTokens.Colors.Surface2),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = initialChar,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = KinetixTokens.Colors.TextPrimary
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = cleanTitleName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = KinetixTokens.Colors.TextPrimary,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(KinetixTokens.Radius.PillShape)
                                        .clickable {
                                            view.performKinetixHaptic(
                                                hapticsEnabled,
                                                HapticFeedbackConstants.CLOCK_TICK
                                            )
                                            showRenameDialog = true
                                        }
                                        .testTag("edit_profile_name_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = KinetixTokens.Radius.PillShape,
                                        color = KinetixTokens.Colors.Surface2,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = "Edit athlete name",
                                                tint = KinetixTokens.Colors.TextSecondary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = "${currentTGoal.label} · ${currentWeightUnit.formatValue(profile.weightKg)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = KinetixTokens.Colors.TextSecondary
                            )
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    onClick = {
                                        avatarPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = KinetixTokens.Radius.PillShape,
                                    color = KinetixTokens.Colors.Surface2,
                                    modifier = Modifier
                                        .height(36.dp)
                                        .applePressScale()
                                        .testTag("pick_profile_photo_btn")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.PhotoCamera,
                                            contentDescription = null,
                                            tint = KinetixTokens.Colors.TextPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (profile.profilePhotoPath.isBlank()) "Add Photo" else "Change",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = KinetixTokens.Colors.TextPrimary
                                        )
                                    }
                                }
                                if (profile.profilePhotoPath.isNotBlank()) {
                                    Surface(
                                        onClick = {
                                            cropSourceUri = null
                                            cropExistingPath = profile.profilePhotoPath
                                        },
                                        shape = KinetixTokens.Radius.PillShape,
                                        color = KinetixTokens.Colors.Surface2,
                                        modifier = Modifier
                                            .height(36.dp)
                                            .applePressScale()
                                            .testTag("adjust_profile_photo_btn")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Tune,
                                                contentDescription = null,
                                                tint = KinetixTokens.Colors.TextPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "Adjust",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = KinetixTokens.Colors.TextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    AnimatedVisibility(visible = !hasEnteredName) {
                        Column {
                            AppleRowDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = nameInput,
                                    onValueChange = { nameInput = it.take(40) },
                                    label = { Text("Your Name") },
                                    placeholder = { Text("Enter your name") },
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Words,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { commitNameEntry(nameInput) }
                                    ),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("profile_name_input")
                                )
                                Button(
                                    onClick = { commitNameEntry(nameInput) },
                                    enabled = nameInput.trim().isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KinetixTokens.Colors.Accent,
                                        contentColor = KinetixTokens.Colors.TextPrimary
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("save_profile_name_btn")
                                ) {
                                    Text("Save")
                                }
                            }
                        }
                    }
                }
            }

            // 2. Body & Activity Inset Section
            item(key = "biometrics") {
                AppleGroupedSection(
                    header = "BODY & ACTIVITY",
                    footer = "Changes auto-save and immediately update BMR, TDEE, and hydration targets."
                ) {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        SegmentedControl(
                            options = Sex.entries,
                            selected = currentSex,
                            labelFor = { it.label },
                            onSelect = { sex ->
                                patchProfile(
                                    sex = sex,
                                    trackCycle = if (sex == Sex.MALE) false else null
                                )
                                triggerSavedToast()
                            },
                            tagPrefix = "profile_sex"
                        )
                    }
                    AppleRowDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = ageInput,
                            onValueChange = { ageInput = it.filter(Char::isDigit).take(3) },
                            label = { Text("Age") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = heightInput,
                            onValueChange = { heightInput = it.filter { c -> c.isDigit() || c == '.' }.take(6) },
                            label = { Text("Height (cm)") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Next
                            ),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = weightInput,
                            onValueChange = { weightInput = it.filter { c -> c.isDigit() || c == '.' }.take(6) },
                            label = { Text("Weight (${currentWeightUnit.label})") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { focusManager.clearFocus() }
                            ),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    AppleRowDivider()
                    ListRow(
                        title = "Activity Level",
                        subtitle = currentActivity.subtitle,
                        trailingText = currentActivity.label,
                        showChevron = true,
                        onClick = { showActivitySheet = true }
                    )
                }
            }

            // 3. Units & Workout Defaults
            item(key = "units_and_rest_defaults") {
                AppleGroupedSection(header = "UNITS & WORKOUT DEFAULTS") {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "WEIGHT UNIT",
                            style = MaterialTheme.typography.labelMedium,
                            color = KinetixTokens.Colors.TextSecondary
                        )
                        SegmentedControl(
                            options = WeightUnit.entries,
                            selected = currentWeightUnit,
                            labelFor = { it.label.uppercase() },
                            onSelect = { unit ->
                                patchProfile(weightUnit = unit)
                                triggerSavedToast()
                            },
                            tagPrefix = "settings_weight_unit"
                        )
                        Stepper(
                            label = "Default Rest Time (sec)",
                            valueText = "${profile.defaultRestSeconds}s",
                            onDecrement = {
                                val next = (profile.defaultRestSeconds - 5).coerceAtLeast(5)
                                patchProfile(defaultRestSeconds = next)
                                triggerSavedToast()
                            },
                            onIncrement = {
                                val next = (profile.defaultRestSeconds + 5).coerceAtMost(600)
                                patchProfile(defaultRestSeconds = next)
                                triggerSavedToast()
                            },
                            accentColor = KinetixTokens.Colors.Accent,
                            initialRawValueForTyping = profile.defaultRestSeconds.toString(),
                            onDirectValueCommit = { raw ->
                                raw.toIntOrNull()?.let { sec ->
                                    patchProfile(defaultRestSeconds = sec.coerceIn(5, 600))
                                    triggerSavedToast()
                                }
                            },
                            decrementTestTag = "default_rest_dec",
                            incrementTestTag = "default_rest_inc"
                        )
                    }
                    AppleRowDivider()
                    ListRow(
                        title = "Goal Rep Ranges",
                        subtitle = "Edit sets, rep ranges & rest timers per goal",
                        trailingText = "Customize",
                        showChevron = true,
                        onClick = onOpenGoalProfiles,
                        modifier = Modifier.testTag("settings_goal_profiles_row")
                    )
                }
            }

            // 4. Women's Cycle Tracker Settings (shown only for Female profile)
            if (currentSex == Sex.FEMALE) {
                item(key = "cycle_settings") {
                    AppleGroupedSection(header = "PERIOD CYCLE") {
                        ListRow(
                            title = "Women's Period Cycle",
                            subtitle = "Cycle tracking & Insights predictions",
                            leadingIcon = Icons.Outlined.FavoriteBorder,
                            leadingTint = KinetixTokens.Colors.Accent,
                            leadingBg = KinetixTokens.Colors.AccentSoft,
                            trailingContent = {
                                Switch(
                                    checked = profile.trackCycle == 1,
                                    onCheckedChange = { enabled ->
                                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                                        patchProfile(trackCycle = enabled)
                                        triggerSavedToast()
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = KinetixTokens.Colors.TextPrimary,
                                        checkedTrackColor = KinetixTokens.Colors.Accent,
                                        uncheckedThumbColor = KinetixTokens.Colors.TextSecondary,
                                        uncheckedTrackColor = KinetixTokens.Colors.Surface2,
                                        uncheckedBorderColor = KinetixTokens.Colors.Separator
                                    ),
                                    modifier = Modifier.testTag("settings_cycle_switch")
                                )
                            }
                        )
                        if (profile.trackCycle == 1) {
                            AppleRowDivider()
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                AppleCustomSlider(
                                    title = "Average Cycle Length",
                                    valueText = "${profile.cycleLengthDays} days",
                                    value = profile.cycleLengthDays.toFloat(),
                                    valueRange = 21f..35f,
                                    stepSize = 1f,
                                    accentColor = KinetixTokens.Colors.Accent,
                                    onValueChange = { patchProfile(cycleLengthDays = it.roundToInt()) }
                                )
                                AppleCustomSlider(
                                    title = "Typical Period Duration",
                                    valueText = "${profile.periodLengthDays} days",
                                    value = profile.periodLengthDays.toFloat(),
                                    valueRange = 2f..8f,
                                    stepSize = 1f,
                                    accentColor = KinetixTokens.Colors.Accent,
                                    onValueChange = { patchProfile(periodLengthDays = it.roundToInt()) }
                                )
                            }
                        }
                    }
                }
            }

            // 5. Primary Fitness Goal: 1 Summary Card + Single-Choice List
            item(key = "training_goal") {
                val activeGoalTargets = TrainingTuningCalculator.recommendedTargetsFor(currentTGoal)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "PRIMARY FITNESS GOAL",
                        style = MaterialTheme.typography.labelMedium,
                        color = KinetixTokens.Colors.TextSecondary,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                    Card {
                        Text(
                            text = currentTGoal.label,
                            style = MaterialTheme.typography.titleLarge,
                            color = KinetixTokens.Colors.TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${macroPreview.targetKcal} kcal · ${macroPreview.proteinG}g P · ${macroPreview.carbsG}g C · ${(profile.weightKg * profile.waterMlPerKg).roundToInt()}ml · ${profile.stepGoal} steps",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = KinetixTokens.Colors.Accent
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = activeGoalTargets.summaryNote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = KinetixTokens.Colors.TextSecondary
                        )
                    }
                    AppleGroupedSection {
                        TrainingGoal.entries.forEachIndexed { idx, goal ->
                            if (idx > 0) AppleRowDivider()
                            ListRow(
                                title = goal.label,
                                subtitle = goal.subtitle,
                                selectedCheckmark = currentTGoal == goal,
                                checkmarkTint = KinetixTokens.Colors.Accent,
                                onClick = {
                                    view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                                    patchProfile(trainingGoal = goal)
                                    triggerSavedToast()
                                },
                                modifier = Modifier.testTag("settings_training_goal_${goal.name}")
                            )
                        }
                    }
                }
            }

            // 6. Sport Conditioning Focus (Single-choice BottomSheet)
            item(key = "sport_discipline") {
                AppleGroupedSection(header = "SPORT CONDITIONING") {
                    ListRow(
                        title = "Primary Sport",
                        subtitle = currentSport.subtitle,
                        leadingIcon = Icons.Outlined.DirectionsRun,
                        leadingTint = KinetixTokens.Colors.Accent,
                        leadingBg = KinetixTokens.Colors.AccentSoft,
                        trailingText = currentSport.label,
                        showChevron = true,
                        onClick = { showSportSheet = true }
                    )
                }
            }

            // 7. Macro, Water, Wake & Step Sliders
            item(key = "macro_hydration_tuning") {
                val wakeLabel = formatTime12h(profile.wakeTimeMinutes)
                val bedLabel = formatTime12h(profile.bedTimeMinutes)
                val cutoffLabel = formatTime12h(hydrationCutoffMinutes(profile.bedTimeMinutes))
                val sleepDurLabel = formatSleepDuration(profile.wakeTimeMinutes, profile.bedTimeMinutes)
                val targetOverrideText = if (profile.customKcalTarget > 0 || profile.customProteinTargetG > 0) {
                    val k = if (profile.customKcalTarget > 0) "${profile.customKcalTarget} kcal" else "Auto kcal"
                    val p = if (profile.customProteinTargetG > 0) "${profile.customProteinTargetG}g P" else "Auto P"
                    "$k · $p"
                } else {
                    "Auto"
                }

                AppleGroupedSection(header = "NUTRITION, HYDRATION & STEPS") {
                    ListRow(
                        title = "Calorie Target Mode",
                        subtitle = "${macroPreview.targetKcal} kcal · ${macroPreview.carbsG}g C · ${macroPreview.fatG}g F",
                        trailingText = currentNGoal.label,
                        showChevron = true,
                        onClick = { showNutritionGoalSheet = true }
                    )
                    AppleRowDivider()
                    ListRow(
                        title = "Custom Calorie & Protein Targets",
                        subtitle = "Override auto Mifflin-St Jeor calculation",
                        trailingText = targetOverrideText,
                        showChevron = true,
                        onClick = { showCustomTargetsDialog = true }
                    )
                    AppleRowDivider()
                    ListRow(
                        title = "Sleep & Wake Schedule",
                        subtitle = "$sleepDurLabel sleep · Water reminders stop $cutoffLabel",
                        leadingIcon = Icons.Outlined.Schedule,
                        leadingTint = KinetixTokens.Colors.Accent,
                        leadingBg = KinetixTokens.Colors.AccentSoft,
                        trailingText = "$wakeLabel – $bedLabel",
                        showChevron = true,
                        onClick = { showWakeDialog = true }
                    )
                    AppleRowDivider()
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        if (currentNGoal == NutritionGoal.CUT) {
                            AppleCustomSlider(
                                title = "Cut Deficit",
                                valueText = "${(profile.cutDeficitPct * 100).roundToInt()}%",
                                value = profile.cutDeficitPct.toFloat().coerceIn(0.15f, 0.20f),
                                valueRange = 0.15f..0.20f,
                                stepSize = 0.005f,
                                accentColor = KinetixTokens.Colors.Accent,
                                onValueChange = { patchProfile(cutDeficitPct = it.toDouble()) }
                            )
                        }
                        AppleCustomSlider(
                            title = "Protein Target",
                            valueText = "${"%.1f".format(profile.proteinPerKg)} g/kg (${macroPreview.proteinG}g)",
                            value = profile.proteinPerKg.toFloat().coerceIn(1.6f, 2.2f),
                            valueRange = 1.6f..2.2f,
                            stepSize = 0.1f,
                            accentColor = KinetixTokens.Colors.Accent,
                            onValueChange = { patchProfile(proteinPerKg = it.toDouble()) }
                        )
                        AppleCustomSlider(
                            title = "Water Target",
                            valueText = "${profile.waterMlPerKg.roundToInt()} ml/kg",
                            value = profile.waterMlPerKg.toFloat().coerceIn(30f, 35f),
                            valueRange = 30f..35f,
                            stepSize = 1f,
                            accentColor = KinetixTokens.Colors.Accent,
                            onValueChange = { patchProfile(waterMlPerKg = it.toDouble()) }
                        )
                        AppleCustomSlider(
                            title = "Daily Step Goal",
                            valueText = "${profile.stepGoal}",
                            value = profile.stepGoal.toFloat().coerceIn(5000f, 15000f),
                            valueRange = 5000f..15000f,
                            stepSize = 500f,
                            accentColor = KinetixTokens.Colors.Accent,
                            onValueChange = {
                                val roundedSteps = (it / 500f).roundToInt() * 500
                                patchProfile(stepGoal = roundedSteps)
                            }
                        )
                    }
                    AppleRowDivider()
                    ListRow(
                        title = "Daily Steps Reminder",
                        subtitle = if (stepsReminderEnabled) {
                            "Alerts before midnight if ${profile.stepGoal} steps aren't done"
                        } else {
                            "Evening step goal nudge disabled"
                        },
                        leadingIcon = Icons.AutoMirrored.Outlined.DirectionsWalk,
                        leadingTint = ringColors.steps.base,
                        leadingBg = ringColors.steps.track,
                        trailingContent = {
                            Switch(
                                checked = stepsReminderEnabled,
                                onCheckedChange = { enabled ->
                                    view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                                    onUpdateStepsReminder(enabled, stepsReminderMinutes)
                                    triggerSavedToast()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = KinetixTokens.Colors.TextPrimary,
                                    checkedTrackColor = KinetixTokens.Colors.Accent,
                                    uncheckedThumbColor = KinetixTokens.Colors.TextSecondary,
                                    uncheckedTrackColor = KinetixTokens.Colors.Surface2,
                                    uncheckedBorderColor = KinetixTokens.Colors.Separator
                                ),
                                modifier = Modifier.testTag("settings_steps_reminder_switch")
                            )
                        }
                    )
                    if (stepsReminderEnabled) {
                        AppleRowDivider()
                        ListRow(
                            title = "Steps Reminder Time",
                            subtitle = "Check remaining steps and notify if incomplete",
                            trailingText = formatTime12h(stepsReminderMinutes),
                            showChevron = true,
                            onClick = { showStepsReminderDialog = true },
                            modifier = Modifier.testTag("settings_steps_reminder_time_row")
                        )
                    }
                }
            }

            // 8. Activity Ring Colors
            item(key = "ring_colors_section") {
                AppleGroupedSection(header = "ACTIVITY RING COLORS") {
                    ListRow(
                        title = "Calories Ring",
                        leadingIcon = Icons.Outlined.LocalFireDepartment,
                        leadingTint = ringColors.calories.base,
                        leadingBg = ringColors.calories.track,
                        trailingText = ringColors.calories.label,
                        showChevron = true,
                        onClick = { editingRingMetric = ActivityRingMetric.CALORIES },
                        modifier = Modifier.testTag("ring_color_calories_row")
                    )
                    AppleRowDivider()
                    ListRow(
                        title = "Protein Ring",
                        leadingIcon = Icons.Outlined.FitnessCenter,
                        leadingTint = ringColors.protein.base,
                        leadingBg = ringColors.protein.track,
                        trailingText = ringColors.protein.label,
                        showChevron = true,
                        onClick = { editingRingMetric = ActivityRingMetric.PROTEIN },
                        modifier = Modifier.testTag("ring_color_protein_row")
                    )
                    AppleRowDivider()
                    ListRow(
                        title = "Steps Ring",
                        leadingIcon = Icons.AutoMirrored.Outlined.DirectionsWalk,
                        leadingTint = ringColors.steps.base,
                        leadingBg = ringColors.steps.track,
                        trailingText = ringColors.steps.label,
                        showChevron = true,
                        onClick = { editingRingMetric = ActivityRingMetric.STEPS },
                        modifier = Modifier.testTag("ring_color_steps_row")
                    )
                    AppleRowDivider()
                    ListRow(
                        title = "Water Ring",
                        leadingIcon = Icons.Outlined.WaterDrop,
                        leadingTint = ringColors.water.base,
                        leadingBg = ringColors.water.track,
                        trailingText = ringColors.water.label,
                        showChevron = true,
                        onClick = { editingRingMetric = ActivityRingMetric.WATER },
                        modifier = Modifier.testTag("ring_color_water_row")
                    )
                }
            }

            // 9. Experience & Feedback (Haptics + Reduce Motion)
            item(key = "experience_section") {
                AppleGroupedSection(header = "FEEDBACK & MOTION") {
                    ListRow(
                        title = "Haptic Feedback",
                        subtitle = "Tactile ticks on steppers, sliders & drag reorder",
                        trailingContent = {
                            Switch(
                                checked = profile.hapticsEnabled == 1,
                                onCheckedChange = { enabled ->
                                    patchProfile(hapticsEnabledOverride = enabled)
                                    if (enabled) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    }
                                    triggerSavedToast()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = KinetixTokens.Colors.TextPrimary,
                                    checkedTrackColor = KinetixTokens.Colors.Accent,
                                    uncheckedThumbColor = KinetixTokens.Colors.TextSecondary,
                                    uncheckedTrackColor = KinetixTokens.Colors.Surface2,
                                    uncheckedBorderColor = KinetixTokens.Colors.Separator
                                ),
                                modifier = Modifier.testTag("settings_haptics_switch")
                            )
                        }
                    )
                    AppleRowDivider()
                    ListRow(
                        title = "Reduce Motion",
                        subtitle = "120ms fades without spring or scale effects",
                        trailingContent = {
                            Switch(
                                checked = profile.reduceMotionEnabled == 1,
                                onCheckedChange = { enabled ->
                                    patchProfile(reduceMotionEnabled = enabled)
                                    triggerSavedToast()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = KinetixTokens.Colors.TextPrimary,
                                    checkedTrackColor = KinetixTokens.Colors.Accent,
                                    uncheckedThumbColor = KinetixTokens.Colors.TextSecondary,
                                    uncheckedTrackColor = KinetixTokens.Colors.Surface2,
                                    uncheckedBorderColor = KinetixTokens.Colors.Separator
                                ),
                                modifier = Modifier.testTag("settings_reduce_motion_switch")
                            )
                        }
                    )
                    AppleRowDivider()
                    ListRow(
                        title = "Reduce Transparency",
                        subtitle = "Use solid surfaces on floating bars & sheet headers",
                        trailingContent = {
                            Switch(
                                checked = reduceTransparency,
                                onCheckedChange = { enabled ->
                                    onToggleReduceTransparency(enabled)
                                    triggerSavedToast()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = KinetixTokens.Colors.TextPrimary,
                                    checkedTrackColor = KinetixTokens.Colors.Accent,
                                    uncheckedThumbColor = KinetixTokens.Colors.TextSecondary,
                                    uncheckedTrackColor = KinetixTokens.Colors.Surface2,
                                    uncheckedBorderColor = KinetixTokens.Colors.Separator
                                ),
                                modifier = Modifier.testTag("settings_reduce_transparency_switch")
                            )
                        }
                    )
                }
            }

            // 9. Plain iOS Permission List Rows
            item(key = "permissions_section") {
                AppleGroupedSection(header = "PERMISSIONS") {
                    ListRow(
                        title = "Exact Alarm Reminders",
                        subtitle = "Scheduled hydration & step alerts",
                        leadingIcon = Icons.Outlined.Alarm,
                        leadingTint = KinetixTokens.Colors.Accent,
                        leadingBg = KinetixTokens.Colors.AccentSoft,
                        trailingText = if (canScheduleExactAlarms) "Enabled" else "Off",
                        trailingColor = if (canScheduleExactAlarms) KinetixTokens.Colors.Accent else KinetixTokens.Colors.TextSecondary,
                        showChevron = true,
                        onClick = onOpenExactAlarmSettings
                    )
                    AppleRowDivider()
                    ListRow(
                        title = "Music Control Access",
                        subtitle = "Workout mini-player & headphones badge",
                        leadingIcon = Icons.Outlined.MusicNote,
                        leadingTint = KinetixTokens.Colors.Accent,
                        leadingBg = KinetixTokens.Colors.AccentSoft,
                        trailingText = if (hasNotificationListener) "Enabled" else "Off",
                        trailingColor = if (hasNotificationListener) KinetixTokens.Colors.Accent else KinetixTokens.Colors.TextSecondary,
                        showChevron = true,
                        onClick = onOpenNotificationListenerSettings
                    )
                }
            }
        }

        AppleCollapsedNavBar(
            title = profileTitle,
            listState = listState,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        AppleSavedToast(
            visible = showSavedToast,
            message = "Saved",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
        )
    }

    if (showActivitySheet) {
        BottomSheet(
            title = "Activity Level",
            subtitle = "Adjusts your TDEE multiplier",
            onDismiss = { showActivitySheet = false }
        ) {
            AppleGroupedSection {
                ActivityLevel.entries.forEachIndexed { idx, act ->
                    if (idx > 0) AppleRowDivider()
                    ListRow(
                        title = act.label,
                        subtitle = act.subtitle,
                        selectedCheckmark = currentActivity == act,
                        checkmarkTint = KinetixTokens.Colors.Accent,
                        onClick = {
                            patchProfile(activityLevel = act)
                            triggerSavedToast()
                            showActivitySheet = false
                        }
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showSportSheet) {
        BottomSheet(
            title = "Sport Conditioning",
            subtitle = "Adds tailored drills on Workout",
            largeDetent = true,
            onDismiss = { showSportSheet = false }
        ) {
            AppleGroupedSection {
                SportDiscipline.entries.forEachIndexed { idx, sport ->
                    if (idx > 0) AppleRowDivider()
                    ListRow(
                        title = sport.label,
                        subtitle = sport.subtitle,
                        selectedCheckmark = currentSport == sport,
                        checkmarkTint = KinetixTokens.Colors.Accent,
                        onClick = {
                            patchProfile(sportType = sport)
                            triggerSavedToast()
                            showSportSheet = false
                        }
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showNutritionGoalSheet) {
        BottomSheet(
            title = "Calorie Target Mode",
            subtitle = "Fine-tunes deficit, maintenance, or surplus",
            onDismiss = { showNutritionGoalSheet = false }
        ) {
            AppleGroupedSection {
                NutritionGoal.entries.forEachIndexed { idx, goal ->
                    if (idx > 0) AppleRowDivider()
                    ListRow(
                        title = goal.label,
                        subtitle = goal.subtitle,
                        selectedCheckmark = currentNGoal == goal,
                        checkmarkTint = KinetixTokens.Colors.Accent,
                        onClick = {
                            patchProfile(nutritionGoal = goal)
                            triggerSavedToast()
                            showNutritionGoalSheet = false
                        }
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showWakeDialog) {
        SleepScheduleBottomSheet(
            initialWakeMinutes = profile.wakeTimeMinutes,
            initialBedMinutes = profile.bedTimeMinutes,
            onSave = { wakeMins, bedMins ->
                patchProfile(
                    wakeTimeMinutes = wakeMins,
                    bedTimeMinutes = bedMins
                )
                triggerSavedToast()
            },
            onDismiss = { showWakeDialog = false }
        )
    }

    if (showStepsReminderDialog) {
        val safeMins = stepsReminderMinutes.coerceIn(0, 23 * 60 + 59)
        val pickerState = rememberTimePickerState(
            initialHour = safeMins / 60,
            initialMinute = safeMins % 60,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showStepsReminderDialog = false },
            containerColor = KinetixTokens.Colors.Surface,
            titleContentColor = KinetixTokens.Colors.TextPrimary,
            title = {
                Text(
                    text = "Steps Reminder Time",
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
                        onUpdateStepsReminder(true, chosen)
                        triggerSavedToast()
                        showStepsReminderDialog = false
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
                TextButton(onClick = { showStepsReminderDialog = false }) {
                    Text("Cancel", color = KinetixTokens.Colors.TextSecondary)
                }
            }
        )
    }

    if (showCustomTargetsDialog) {
        var kcalText by remember(profile.customKcalTarget) {
            mutableStateOf(if (profile.customKcalTarget > 0) profile.customKcalTarget.toString() else "")
        }
        var proteinText by remember(profile.customProteinTargetG) {
            mutableStateOf(if (profile.customProteinTargetG > 0) profile.customProteinTargetG.toString() else "")
        }
        AlertDialog(
            onDismissRequest = { showCustomTargetsDialog = false },
            containerColor = KinetixTokens.Colors.Surface,
            titleContentColor = KinetixTokens.Colors.TextPrimary,
            textContentColor = KinetixTokens.Colors.TextSecondary,
            title = { Text("Custom Nutrition Targets") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Leave blank to use your goal-driven Mifflin-St Jeor calculation automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KinetixTokens.Colors.TextSecondary
                    )
                    OutlinedTextField(
                        value = kcalText,
                        onValueChange = { kcalText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Calorie target (kcal, blank = Auto)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = proteinText,
                        onValueChange = { proteinText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Protein target (g, blank = Auto)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        patchProfile(
                            customKcalTarget = kcalText.toIntOrNull()?.coerceIn(1000, 8000) ?: 0,
                            customProteinTargetG = proteinText.toIntOrNull()?.coerceIn(40, 450) ?: 0
                        )
                        triggerSavedToast()
                        showCustomTargetsDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KinetixTokens.Colors.Accent,
                        contentColor = KinetixTokens.Colors.TextPrimary
                    )
                ) { Text("Save") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            patchProfile(customKcalTarget = 0, customProteinTargetG = 0)
                            triggerSavedToast()
                            showCustomTargetsDialog = false
                        }
                    ) { Text("Reset Auto") }
                    TextButton(onClick = { showCustomTargetsDialog = false }) { Text("Cancel") }
                }
            }
        )
    }

    if (showRenameDialog) {
        var renameDraft by remember(showRenameDialog, profile.displayName) {
            mutableStateOf(
                if (profile.displayName.trim().equals("Athlete", ignoreCase = true)) ""
                else profile.displayName
            )
        }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = KinetixTokens.Colors.Surface,
            titleContentColor = KinetixTokens.Colors.TextPrimary,
            textContentColor = KinetixTokens.Colors.TextSecondary,
            title = { Text("Edit Name") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it.take(40) },
                    label = { Text("Athlete Name") },
                    placeholder = { Text("Enter your name") },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            val cleaned = renameDraft.trim().take(40)
                            if (cleaned.isNotBlank()) {
                                patchProfile(displayName = cleaned)
                                triggerSavedToast()
                                showRenameDialog = false
                            }
                        }
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_athlete_dialog_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = renameDraft.trim().take(40)
                        if (cleaned.isNotBlank()) {
                            patchProfile(displayName = cleaned)
                            triggerSavedToast()
                            showRenameDialog = false
                        }
                    },
                    enabled = renameDraft.trim().isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KinetixTokens.Colors.Accent,
                        contentColor = KinetixTokens.Colors.TextPrimary
                    ),
                    modifier = Modifier.testTag("confirm_rename_athlete_btn")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    editingRingMetric?.let { metric ->
        val selectedColor = when (metric) {
            ActivityRingMetric.CALORIES -> ringColors.calories
            ActivityRingMetric.PROTEIN -> ringColors.protein
            ActivityRingMetric.STEPS -> ringColors.steps
            ActivityRingMetric.WATER -> ringColors.water
        }
        BottomSheet(
            title = "${metric.label} Ring Color",
            subtitle = "Curated Apple dark-mode palette",
            onDismiss = { editingRingMetric = null }
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AppleRingColor.entries.forEach { paletteColor ->
                    val isSelected = paletteColor == selectedColor
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(72.dp)
                            .minimumInteractiveComponentSize()
                            .clip(KinetixTokens.Radius.NestedShape)
                            .clickable {
                                view.performKinetixHaptic(
                                    hapticsEnabled,
                                    HapticFeedbackConstants.CLOCK_TICK
                                )
                                val updated = when (metric) {
                                    ActivityRingMetric.CALORIES -> ringColors.copy(calories = paletteColor)
                                    ActivityRingMetric.PROTEIN -> ringColors.copy(protein = paletteColor)
                                    ActivityRingMetric.STEPS -> ringColors.copy(steps = paletteColor)
                                    ActivityRingMetric.WATER -> ringColors.copy(water = paletteColor)
                                }
                                onUpdateRingColors(updated)
                                triggerSavedToast()
                                editingRingMetric = null
                            }
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                            .semantics {
                                selected = isSelected
                                contentDescription = "${paletteColor.label} ring color"
                            }
                            .testTag("ring_palette_${paletteColor.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .then(
                                    if (isSelected) {
                                        Modifier
                                            .border(2.5.dp, KinetixTokens.Colors.TextPrimary, CircleShape)
                                            .padding(4.dp)
                                    } else {
                                        Modifier.padding(4.dp)
                                    }
                                )
                                .clip(CircleShape)
                                .background(paletteColor.base)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = paletteColor.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (isSelected) KinetixTokens.Colors.TextPrimary else KinetixTokens.Colors.TextSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (cropSourceUri != null || !cropExistingPath.isNullOrBlank()) {
        AvatarAdjustDialog(
            sourceUri = cropSourceUri,
            existingFilePath = cropExistingPath,
            onSaveBitmap = { bitmap ->
                onSaveAvatarBitmap(bitmap)
                cropSourceUri = null
                cropExistingPath = null
                triggerSavedToast()
            },
            onDismiss = {
                cropSourceUri = null
                cropExistingPath = null
            }
        )
    }
}
