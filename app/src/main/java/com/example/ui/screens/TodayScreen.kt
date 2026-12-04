package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.calculator.WaterScheduleCalculator
import com.example.domain.model.SportDiscipline
import com.example.domain.model.TrainingGoal
import com.example.ui.components.ActivityRingMetric
import com.example.ui.components.AppleCollapsedNavBar
import com.example.ui.components.AppleCustomSlider
import com.example.ui.components.AppleFitnessRingsHero
import com.example.ui.components.AppleLargeTitleHeader
import com.example.ui.components.BottomSheet
import com.example.ui.components.CalorieRingGauge
import com.example.ui.components.Card
import com.example.ui.components.LocalPhotoImage
import com.example.ui.components.MacroProgressRow
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SegmentedControl
import com.example.ui.components.SleepScheduleBottomSheet
import com.example.ui.components.StatChip
import com.example.ui.components.applePressScale
import com.example.ui.components.formatSleepDuration
import com.example.ui.components.formatTime12h
import com.example.ui.components.hydrationCutoffMinutes
import com.example.ui.theme.KinetixTokens
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.LocalRingColors
import com.example.ui.theme.performKinetixHaptic
import com.example.ui.theme.rememberReduceAnimations
import com.example.ui.viewmodel.TodayUiState
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    state: TodayUiState,
    onLogWater: (Int) -> Unit,
    onMarkWakeUpNow: () -> Unit,
    onSetWakeTime: (Int, Int) -> Unit,
    onSetSleepSchedule: (Int, Int) -> Unit = { wakeMins, _ ->
        onSetWakeTime(wakeMins / 60, wakeMins % 60)
    },
    onRequestExactAlarmSettings: () -> Unit,
    onStartStepListener: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onEditCaloriesGoal: (Int) -> Unit = {},
    onEditProteinGoal: (Int) -> Unit = {},
    onEditStepGoal: (Int) -> Unit = {},
    onEditWaterGoal: (Double) -> Unit = {},
    onNavigateToWorkout: () -> Unit,
    onNavigateToNutrition: () -> Unit,
    onNavigateToInsights: () -> Unit,
    onNavigateToProfile: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reduceMotion = rememberReduceAnimations()
    val listState = rememberLazyListState()
    val navInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomClearance = KinetixTokens.Spacing.NavBarClearance + navInsetBottom

    var hasActivityPerm by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACTIVITY_RECOGNITION
                ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var hasNotificationPerm by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val activityPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasActivityPerm = granted
        if (granted) onStartStepListener()
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPerm = granted
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshPermissions()
                if (hasActivityPerm) onStartStepListener()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var showWakeOverrideDialog by remember { mutableStateOf(false) }
    var showCustomWaterDialog by remember { mutableStateOf(false) }
    var editingGoalMetric by remember { mutableStateOf<ActivityRingMetric?>(null) }
    val ringColors = LocalRingColors.current

    val displayName = remember(state.profile.displayName) {
        val raw = state.profile.displayName.trim().ifBlank { "Athlete" }
        raw.split(Regex("\\s+")).joinToString(" ") { w ->
            w.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase() else ch.toString() }
        }
    }
    val initialChar = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "A"
    val activeGoal = remember(state.profile.trainingGoal) {
        runCatching { TrainingGoal.valueOf(state.profile.trainingGoal) }.getOrDefault(TrainingGoal.HYPERTROPHY)
    }
    val activeSport = remember(state.profile.sportType) {
        runCatching { SportDiscipline.valueOf(state.profile.sportType) }.getOrDefault(SportDiscipline.NONE)
    }

    val moveProgress = if (state.macroTargets.targetKcal > 0) {
        state.consumedKcal.toFloat() / state.macroTargets.targetKcal.toFloat()
    } else 0f
    val proteinProgress = if (state.macroTargets.proteinG > 0) {
        (state.consumedProteinG / state.macroTargets.proteinG.toDouble()).toFloat()
    } else 0f
    val stepRatio = if (state.stepGoal > 0) {
        state.stepsToday.toFloat() / state.stepGoal.toFloat()
    } else 0f
    val waterRatio = if (state.waterTargetMl > 0) {
        state.waterConsumedMl.toFloat() / state.waterTargetMl.toFloat()
    } else 0f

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
            verticalArrangement = Arrangement.spacedBy(KinetixTokens.Spacing.CardGap)
        ) {
            item(key = "header") {
                AppleLargeTitleHeader(
                    title = "Today",
                    subtitle = "Hi, $displayName",
                    trailing = {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .applePressScale()
                                .clickable(onClick = onNavigateToProfile),
                            contentAlignment = Alignment.Center
                        ) {
                            LocalPhotoImage(
                                filePath = state.profile.profilePhotoPath,
                                contentDescription = "$displayName profile photo",
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(KinetixTokens.Colors.Surface2),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = initialChar,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = KinetixTokens.Colors.TextPrimary
                                    )
                                }
                            }
                        }
                        PrimaryButton(
                            text = if (state.hasActiveWorkout) "Resume" else "Train",
                            onClick = onNavigateToWorkout,
                            icon = Icons.Outlined.FitnessCenter,
                            modifier = Modifier.testTag("today_quick_workout_btn")
                        )
                    }
                )
            }

            item(key = "activity_rings_hero") {
                Card {
                    Text(
                        text = "Activity Rings",
                        style = MaterialTheme.typography.titleLarge,
                        color = KinetixTokens.Colors.TextPrimary
                    )
                    Spacer(Modifier.height(12.dp))
                    AppleFitnessRingsHero(
                        caloriesConsumed = state.consumedKcal,
                        caloriesTarget = state.macroTargets.targetKcal,
                        proteinConsumedG = state.consumedProteinG.roundToInt(),
                        proteinTargetG = state.macroTargets.proteinG,
                        stepsToday = state.stepsToday.toInt(),
                        stepsTarget = state.stepGoal,
                        waterConsumedMl = state.waterConsumedMl,
                        waterTargetMl = state.waterTargetMl,
                        onEditMetricGoal = { metric -> editingGoalMetric = metric }
                    )
                }
            }

            if (state.profile.sex == "FEMALE" && state.profile.trackCycle == 1) {
                item(key = "cycle_summary_pill") {
                    val summary = state.cycleSummary
                    Card(onClick = onNavigateToInsights) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FavoriteBorder,
                                    contentDescription = null,
                                    tint = KinetixTokens.Colors.Accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (summary != null) {
                                        "Cycle Day ${summary.cycleDay} · ${summary.phase.label}"
                                    } else {
                                        "Period Cycle Tracker"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = KinetixTokens.Colors.TextPrimary
                                )
                            }
                            StatChip(
                                text = if (summary != null) "Next ${summary.predictedNextDateLabel}" else "Log period",
                                foregroundColor = KinetixTokens.Colors.Accent,
                                backgroundColor = KinetixTokens.Colors.AccentSoft
                            )
                        }
                        if (summary != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = summary.phase.trainingNote,
                                style = MaterialTheme.typography.bodyMedium,
                                color = KinetixTokens.Colors.TextSecondary
                            )
                        }
                    }
                }
            }

            item(key = "calories_macros") {
                Card {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Restaurant,
                                contentDescription = null,
                                tint = ringColors.calories.base,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Calories & Protein",
                                style = MaterialTheme.typography.titleLarge,
                                color = KinetixTokens.Colors.TextPrimary
                            )
                        }
                        TextButton(
                            onClick = onNavigateToNutrition,
                            modifier = Modifier.testTag("today_log_food_btn")
                        ) {
                            Text("Log Food", color = KinetixTokens.Colors.Accent)
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = null,
                                tint = KinetixTokens.Colors.Accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CalorieRingGauge(
                            consumedKcal = state.consumedKcal,
                            targetKcal = state.macroTargets.targetKcal,
                            size = 114.dp,
                            accentColor = ringColors.calories.base
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MacroProgressRow(
                                label = "Protein",
                                consumedG = state.consumedProteinG,
                                targetG = state.macroTargets.proteinG,
                                color = ringColors.protein.base
                            )
                            MacroProgressRow(
                                label = "Carbs",
                                consumedG = state.consumedCarbsG,
                                targetG = state.macroTargets.carbsG,
                                color = KinetixTokens.Colors.Carbs
                            )
                            MacroProgressRow(
                                label = "Fat",
                                consumedG = state.consumedFatG,
                                targetG = state.macroTargets.fatG,
                                color = KinetixTokens.Colors.Fat
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "BMR ${state.macroTargets.bmrKcal} · TDEE ${state.macroTargets.tdeeKcal} kcal",
                        style = MaterialTheme.typography.labelMedium,
                        color = KinetixTokens.Colors.TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    val animatedTotalBurn by animateIntAsState(
                        targetValue = state.totalBurnKcal,
                        animationSpec = KinetixTokens.Motion.standardSpring(reduceMotion),
                        label = "todayTotalBurn"
                    )
                    val animatedNetKcal by animateIntAsState(
                        targetValue = state.netKcal,
                        animationSpec = KinetixTokens.Motion.standardSpring(reduceMotion),
                        label = "todayNetKcal"
                    )
                    Surface(
                        shape = KinetixTokens.Radius.NestedShape,
                        color = KinetixTokens.Colors.Surface2,
                        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("today_active_burn_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LocalFireDepartment,
                                        contentDescription = "Active calories burned",
                                        tint = ringColors.calories.base,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Column {
                                        Text(
                                            text = "Active Burn",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = KinetixTokens.Colors.TextPrimary
                                        )
                                        Text(
                                            text = "Workout ${state.workoutBurnKcal} + Steps ${state.stepBurnKcal} kcal",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = KinetixTokens.Colors.TextSecondary
                                        )
                                    }
                                }
                                Text(
                                    text = "$animatedTotalBurn kcal",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = ringColors.calories.base,
                                    modifier = Modifier.testTag("today_active_burn_text")
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(KinetixTokens.Spacing.SeparatorWidth)
                                    .background(KinetixTokens.Colors.Separator)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Net Calories",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = KinetixTokens.Colors.TextPrimary
                                    )
                                    Text(
                                        text = "Food ${state.consumedKcal} − Burn ${state.totalBurnKcal} · Target unchanged",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = KinetixTokens.Colors.TextSecondary
                                    )
                                }
                                Text(
                                    text = "$animatedNetKcal kcal",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = KinetixTokens.Colors.TextPrimary,
                                    modifier = Modifier.testTag("today_net_kcal_text")
                                )
                            }
                        }
                    }
                }
            }

            item(key = "hydration") {
                val waterProgress by animateFloatAsState(
                    targetValue = waterRatio.coerceIn(0f, 1f),
                    animationSpec = KinetixTokens.Motion.ringSpring(reduceMotion),
                    label = "waterProgress"
                )
                val animatedWaterMl by animateIntAsState(
                    targetValue = state.waterConsumedMl,
                    animationSpec = KinetixTokens.Motion.standardSpring(reduceMotion),
                    label = "waterMl"
                )
                val wakeMins = state.waterSchedule?.wakeMinutes ?: state.profile.wakeTimeMinutes
                val bedMins = state.waterSchedule?.bedMinutes ?: state.profile.bedTimeMinutes

                Card {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.WaterDrop,
                                contentDescription = null,
                                tint = ringColors.water.base,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Hydration",
                                style = MaterialTheme.typography.titleLarge,
                                color = KinetixTokens.Colors.TextPrimary
                            )
                        }
                        Text(
                            text = "$animatedWaterMl / ${state.waterTargetMl} ml",
                            style = MaterialTheme.typography.labelLarge,
                            color = KinetixTokens.Colors.TextPrimary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(ringColors.water.track)
                    ) {
                        val waterScale = waterProgress.coerceAtLeast(if (state.waterConsumedMl > 0) 0.03f else 0f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .graphicsLayer {
                                    scaleX = waterScale
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                }
                                .clip(CircleShape)
                                .background(ringColors.water.base)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WaterQuickPill(
                            label = "1 Glass (250ml)",
                            onClick = {
                                view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.KEYBOARD_TAP)
                                onLogWater(250)
                            },
                            modifier = Modifier.testTag("log_water_250_btn")
                        )
                        WaterQuickPill(
                            label = "Cup (150ml)",
                            onClick = {
                                view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.KEYBOARD_TAP)
                                onLogWater(150)
                            },
                            modifier = Modifier.testTag("log_water_150_btn")
                        )
                        WaterQuickPill(
                            label = "Bottle (500ml)",
                            onClick = {
                                view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.KEYBOARD_TAP)
                                onLogWater(500)
                            },
                            modifier = Modifier.testTag("log_water_500_btn")
                        )
                        Surface(
                            onClick = { showCustomWaterDialog = true },
                            shape = KinetixTokens.Radius.ControlShape,
                            color = KinetixTokens.Colors.Surface2,
                            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                            modifier = Modifier
                                .height(48.dp)
                                .applePressScale()
                                .testTag("log_water_custom_btn")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = "+ Custom",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = KinetixTokens.Colors.TextPrimary
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    val wakeLabel = formatTime12h(wakeMins)
                    val bedLabel = formatTime12h(bedMins)
                    val cutoffLabel = formatTime12h(hydrationCutoffMinutes(bedMins))
                    val sleepDurLabel = formatSleepDuration(wakeMins, bedMins)

                    Surface(
                        onClick = { showWakeOverrideDialog = true },
                        shape = KinetixTokens.Radius.NestedShape,
                        color = KinetixTokens.Colors.Surface2,
                        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sleep_schedule_strip")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Awake $wakeLabel · Bed $bedLabel",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = KinetixTokens.Colors.TextPrimary
                                )
                                Text(
                                    text = "$sleepDurLabel sleep · Reminders stop $cutoffLabel",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = KinetixTokens.Colors.TextSecondary
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    onClick = onMarkWakeUpNow,
                                    shape = KinetixTokens.Radius.PillShape,
                                    color = KinetixTokens.Colors.Surface3,
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("im_up_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.WbSunny,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = KinetixTokens.Colors.TextPrimary
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "I'm up",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = KinetixTokens.Colors.TextPrimary
                                        )
                                    }
                                }
                                Text(
                                    text = "Edit",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = KinetixTokens.Colors.Accent,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                            }
                        }
                    }

                    if (state.upcomingWaterSlots.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        val formatter = remember { DateTimeFormatter.ofPattern("h:mm a") }
                        val slotPreview = state.upcomingWaterSlots.take(3).joinToString(" · ") { slot ->
                            val t = WaterScheduleCalculator.formatTime(slot.triggerEpochMs).format(formatter)
                            val tag = if (slot.isCatchUp) " catch-up" else ""
                            "$t (${slot.amountMl}ml$tag)"
                        }
                        Text(
                            text = "Next: $slotPreview",
                            style = MaterialTheme.typography.labelMedium,
                            color = KinetixTokens.Colors.TextSecondary
                        )
                    }

                    AnimatedVisibility(visible = !hasNotificationPerm || !state.canScheduleExactAlarms) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!hasNotificationPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                OutlinedButton(
                                    onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    shape = KinetixTokens.Radius.ControlShape,
                                    border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator)
                                ) {
                                    Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp), tint = KinetixTokens.Colors.Accent)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Allow Hydration Notifications", color = KinetixTokens.Colors.TextPrimary)
                                }
                            }
                            if (!state.canScheduleExactAlarms) {
                                OutlinedButton(
                                    onClick = onRequestExactAlarmSettings,
                                    shape = KinetixTokens.Radius.ControlShape,
                                    border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("exact_alarm_permission_btn")
                                ) {
                                    Icon(Icons.Outlined.Alarm, contentDescription = null, modifier = Modifier.size(18.dp), tint = KinetixTokens.Colors.Accent)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Grant Exact Alarm Permission", color = KinetixTokens.Colors.TextPrimary)
                                }
                            }
                        }
                    }
                }
            }

            item(key = "steps") {
                val stepProgress by animateFloatAsState(
                    targetValue = stepRatio.coerceIn(0f, 1f),
                    animationSpec = KinetixTokens.Motion.ringSpring(reduceMotion),
                    label = "stepProgress"
                )
                val animatedSteps by animateIntAsState(
                    targetValue = state.stepsToday.toInt(),
                    animationSpec = KinetixTokens.Motion.standardSpring(reduceMotion),
                    label = "stepCount"
                )
                val animatedStepBurn by animateIntAsState(
                    targetValue = state.stepBurnKcal,
                    animationSpec = KinetixTokens.Motion.standardSpring(reduceMotion),
                    label = "stepBurn"
                )
                Card {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.DirectionsWalk,
                                contentDescription = null,
                                tint = ringColors.steps.base,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Steps",
                                style = MaterialTheme.typography.titleLarge,
                                color = KinetixTokens.Colors.TextPrimary
                            )
                        }
                        StatChip(
                            text = if (state.isStepSensorAvailable) "HW Batched" else "No HW Sensor",
                            foregroundColor = KinetixTokens.Colors.TextSecondary,
                            backgroundColor = KinetixTokens.Colors.Surface2
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = "$animatedSteps",
                            style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                            color = KinetixTokens.Colors.TextPrimary
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LocalFireDepartment,
                                    contentDescription = "Step calories burned",
                                    tint = ringColors.calories.base,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "~$animatedStepBurn kcal spent",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = ringColors.calories.base,
                                    modifier = Modifier.testTag("today_step_burn_text")
                                )
                            }
                            Text(
                                text = "Goal ${state.stepGoal}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = KinetixTokens.Colors.TextSecondary
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(ringColors.steps.track)
                    ) {
                        val stepScale = stepProgress.coerceAtLeast(if (state.stepsToday > 0) 0.03f else 0f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .graphicsLayer {
                                    scaleX = stepScale
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                }
                                .clip(CircleShape)
                                .background(ringColors.steps.base)
                        )
                    }
                    if (!hasActivityPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton(
                            text = "Enable Step Counter",
                            onClick = { activityPermLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) },
                            containerColor = KinetixTokens.Colors.AccentSoft,
                            contentColor = KinetixTokens.Colors.Accent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("grant_step_permission_btn")
                        )
                    }
                }
            }

            item(key = "training_tuning") {
                Card(onClick = onNavigateToWorkout) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Bolt,
                                contentDescription = null,
                                tint = KinetixTokens.Colors.Accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                val sportSuffix = if (activeSport != SportDiscipline.NONE) " · ${activeSport.label}" else ""
                                Text(
                                    text = "${activeGoal.label}$sportSuffix",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = KinetixTokens.Colors.TextPrimary
                                )
                                Text(
                                    text = "${state.prescription.sets} sets × ${state.prescription.repMin}–${state.prescription.repMax} reps · ${state.prescription.restSeconds}s rest",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = KinetixTokens.Colors.Accent
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${state.splitDays.size} days",
                                style = MaterialTheme.typography.labelMedium,
                                color = KinetixTokens.Colors.TextSecondary
                            )
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = null,
                                tint = KinetixTokens.Colors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = state.prescription.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = KinetixTokens.Colors.TextSecondary
                    )
                }
            }
        }

        AppleCollapsedNavBar(
            title = "Today",
            listState = listState,
            modifier = Modifier.align(Alignment.TopCenter),
            trailing = {
                TextButton(onClick = onNavigateToWorkout) {
                    Text(
                        text = if (state.hasActiveWorkout) "Resume" else "Train",
                        color = KinetixTokens.Colors.Accent,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        )
    }

    if (showWakeOverrideDialog) {
        val activeWake = state.waterSchedule?.wakeMinutes ?: state.profile.wakeTimeMinutes
        val activeBed = state.waterSchedule?.bedMinutes ?: state.profile.bedTimeMinutes
        SleepScheduleBottomSheet(
            initialWakeMinutes = activeWake,
            initialBedMinutes = activeBed,
            onSave = { wakeMins, bedMins ->
                onSetSleepSchedule(wakeMins, bedMins)
            },
            onDismiss = { showWakeOverrideDialog = false }
        )
    }

    if (showCustomWaterDialog) {
        var mlInput by remember { mutableStateOf("350") }
        AlertDialog(
            onDismissRequest = { showCustomWaterDialog = false },
            containerColor = KinetixTokens.Colors.Surface,
            titleContentColor = KinetixTokens.Colors.TextPrimary,
            textContentColor = KinetixTokens.Colors.TextSecondary,
            title = { Text("Custom Water Amount") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(200 to "Small", 330 to "Can", 750 to "Shaker", 1000 to "1 Liter").forEach { (ml, tag) ->
                            Surface(
                                onClick = { mlInput = ml.toString() },
                                shape = KinetixTokens.Radius.PillShape,
                                color = KinetixTokens.Colors.Surface2,
                                border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator)
                            ) {
                                Text(
                                    text = "$ml ml · $tag",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = KinetixTokens.Colors.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = mlInput,
                        onValueChange = { mlInput = it.filter(Char::isDigit).take(4) },
                        label = { Text("Amount (ml)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_water_ml_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val ml = mlInput.toIntOrNull()?.coerceIn(25, 3000) ?: 250
                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.KEYBOARD_TAP)
                        onLogWater(ml)
                        showCustomWaterDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KinetixTokens.Colors.Accent,
                        contentColor = KinetixTokens.Colors.TextPrimary
                    ),
                    modifier = Modifier.testTag("confirm_custom_water_btn")
                ) { Text("Add Water") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomWaterDialog = false }) { Text("Cancel") }
            }
        )
    }

    editingGoalMetric?.let { metric ->
        EditMetricGoalSheet(
            metric = metric,
            state = state,
            onSaveCaloriesGoal = onEditCaloriesGoal,
            onSaveProteinGoal = onEditProteinGoal,
            onSaveStepGoal = onEditStepGoal,
            onSaveWaterGoal = onEditWaterGoal,
            onDismiss = { editingGoalMetric = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditMetricGoalSheet(
    metric: ActivityRingMetric,
    state: TodayUiState,
    onSaveCaloriesGoal: (Int) -> Unit,
    onSaveProteinGoal: (Int) -> Unit,
    onSaveStepGoal: (Int) -> Unit,
    onSaveWaterGoal: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    when (metric) {
        ActivityRingMetric.CALORIES -> {
            var isAuto by remember(state.profile.customKcalTarget) {
                mutableStateOf(state.profile.customKcalTarget <= 0)
            }
            var kcalText by remember(state.profile.customKcalTarget, state.macroTargets.targetKcal) {
                mutableStateOf(
                    (if (state.profile.customKcalTarget > 0) state.profile.customKcalTarget else state.macroTargets.targetKcal)
                        .toString()
                )
            }
            BottomSheet(
                title = "Calories Goal",
                subtitle = "Switch between goal-based TDEE or custom kcal target",
                onDismiss = onDismiss
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SegmentedControl(
                        options = listOf(true, false),
                        selected = isAuto,
                        labelFor = { if (it) "Auto (TDEE)" else "Custom" },
                        onSelect = { isAuto = it },
                        tagPrefix = "calories_goal_mode"
                    )
                    if (!isAuto) {
                        OutlinedTextField(
                            value = kcalText,
                            onValueChange = { kcalText = it.filter(Char::isDigit).take(4) },
                            label = { Text("Daily Calories (kcal)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = "Calculated automatically from your biometrics & goal (${state.macroTargets.tdeeKcal} kcal TDEE).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = KinetixTokens.Colors.TextSecondary
                        )
                    }
                    PrimaryButton(
                        text = "Save Calories Goal",
                        onClick = {
                            if (isAuto) onSaveCaloriesGoal(0)
                            else onSaveCaloriesGoal(kcalText.toIntOrNull()?.coerceIn(1000, 8000) ?: state.macroTargets.targetKcal)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
        }

        ActivityRingMetric.PROTEIN -> {
            var isAuto by remember(state.profile.customProteinTargetG) {
                mutableStateOf(state.profile.customProteinTargetG <= 0)
            }
            var proteinText by remember(state.profile.customProteinTargetG, state.macroTargets.proteinG) {
                mutableStateOf(
                    (if (state.profile.customProteinTargetG > 0) state.profile.customProteinTargetG else state.macroTargets.proteinG)
                        .toString()
                )
            }
            BottomSheet(
                title = "Protein Goal",
                subtitle = "Auto-scaled by lean target or fixed daily grams",
                onDismiss = onDismiss
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SegmentedControl(
                        options = listOf(true, false),
                        selected = isAuto,
                        labelFor = { if (it) "Auto (${"%.1f".format(state.profile.proteinPerKg)} g/kg)" else "Custom" },
                        onSelect = { isAuto = it },
                        tagPrefix = "protein_goal_mode"
                    )
                    if (!isAuto) {
                        OutlinedTextField(
                            value = proteinText,
                            onValueChange = { proteinText = it.filter(Char::isDigit).take(3) },
                            label = { Text("Daily Protein (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = "Calculated automatically at ${"%.1f".format(state.profile.proteinPerKg)} g/kg (${state.macroTargets.proteinG}g).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = KinetixTokens.Colors.TextSecondary
                        )
                    }
                    PrimaryButton(
                        text = "Save Protein Goal",
                        onClick = {
                            if (isAuto) onSaveProteinGoal(0)
                            else onSaveProteinGoal(proteinText.toIntOrNull()?.coerceIn(40, 450) ?: state.macroTargets.proteinG)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
        }

        ActivityRingMetric.STEPS -> {
            var stepDraft by remember(state.stepGoal) {
                mutableIntStateOf(state.stepGoal.coerceIn(5000, 15000))
            }
            BottomSheet(
                title = "Daily Steps Goal",
                subtitle = "Adjust daily movement target",
                onDismiss = onDismiss
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppleCustomSlider(
                        title = "Step Goal",
                        valueText = "$stepDraft steps",
                        value = stepDraft.toFloat(),
                        valueRange = 5000f..15000f,
                        stepSize = 500f,
                        accentColor = KinetixTokens.Colors.Accent,
                        onValueChange = { stepDraft = ((it / 500f).roundToInt() * 500).coerceIn(5000, 15000) }
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(7500, 10000, 12000).forEach { preset ->
                            Surface(
                                onClick = { stepDraft = preset },
                                shape = KinetixTokens.Radius.PillShape,
                                color = if (stepDraft == preset) KinetixTokens.Colors.AccentSoft else KinetixTokens.Colors.Surface2,
                                border = BorderStroke(
                                    KinetixTokens.Spacing.SeparatorWidth,
                                    if (stepDraft == preset) KinetixTokens.Colors.Accent else KinetixTokens.Colors.Separator
                                )
                            ) {
                                Text(
                                    text = "$preset",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (stepDraft == preset) KinetixTokens.Colors.Accent else KinetixTokens.Colors.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                    PrimaryButton(
                        text = "Save Step Goal",
                        onClick = {
                            onSaveStepGoal(stepDraft)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
        }

        ActivityRingMetric.WATER -> {
            var mlPerKgDraft by remember(state.profile.waterMlPerKg) {
                mutableDoubleStateOf(state.profile.waterMlPerKg.coerceIn(30.0, 35.0))
            }
            val previewMl = WaterScheduleCalculator.dailyTargetMl(state.profile.weightKg, mlPerKgDraft)
            BottomSheet(
                title = "Hydration Goal",
                subtitle = "Anchored to your bodyweight (30–35 ml/kg)",
                onDismiss = onDismiss
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppleCustomSlider(
                        title = "Hydration Rate",
                        valueText = "${mlPerKgDraft.roundToInt()} ml/kg · $previewMl ml",
                        value = mlPerKgDraft.toFloat(),
                        valueRange = 30f..35f,
                        stepSize = 1f,
                        accentColor = KinetixTokens.Colors.Accent,
                        onValueChange = { mlPerKgDraft = it.roundToInt().toDouble().coerceIn(30.0, 35.0) }
                    )
                    PrimaryButton(
                        text = "Save Hydration Goal",
                        onClick = {
                            onSaveWaterGoal(mlPerKgDraft)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun WaterQuickPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = KinetixTokens.Radius.ControlShape,
        color = KinetixTokens.Colors.Surface2,
        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
        modifier = modifier
            .height(48.dp)
            .applePressScale()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = KinetixTokens.Colors.TextPrimary
            )
        }
    }
}
