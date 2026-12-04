package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SportsScore
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.ai.WorkoutFocusOption
import com.example.data.local.entity.ExerciseEntity
import com.example.data.local.entity.SplitDayEntity
import com.example.data.local.entity.SplitExerciseEntity
import com.example.data.local.entity.SplitSetTemplateEntity
import com.example.data.local.entity.WorkoutSetEntity
import com.example.domain.calculator.CalorieBurnCalculator
import com.example.domain.model.SetType
import com.example.domain.model.SplitPreset
import com.example.domain.model.SportDiscipline
import com.example.domain.model.WeightUnit
import com.example.ui.components.AppleCollapsedNavBar
import com.example.ui.components.AppleContextMenu
import com.example.ui.components.AppleContextMenuGroup
import com.example.ui.components.AppleContextMenuItem
import com.example.ui.components.AppleEllipsisTrigger
import com.example.ui.components.AppleLargeTitleHeader
import com.example.ui.components.AppleRowDivider
import com.example.ui.components.BottomSheet
import com.example.ui.components.Card
import com.example.ui.components.EmptyState
import com.example.ui.components.GlassSurface
import com.example.ui.components.GlassVariant
import com.example.ui.components.ListRow
import com.example.ui.components.MiniMediaPlayerBar
import com.example.ui.components.PrimaryButton
import com.example.ui.components.RingProgress
import com.example.ui.components.SegmentedControl
import com.example.ui.components.StatChip
import com.example.ui.components.Stepper
import com.example.ui.theme.KinetixTokens
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.LocalRingColors
import com.example.ui.theme.performKinetixHaptic
import com.example.ui.theme.rememberReduceAnimations
import com.example.ui.viewmodel.ActiveExerciseBlock
import com.example.ui.viewmodel.ExerciseSessionConfig
import com.example.ui.viewmodel.RestTimerState
import com.example.ui.viewmodel.WorkoutUiState
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun WorkoutScreen(
    state: WorkoutUiState,
    onRefreshMedia: () -> Unit,
    onOpenListenerSettings: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaSeekTo: (Long) -> Unit,
    onStartWorkout: (SplitDayEntity) -> Unit,
    onFinishWorkout: () -> Unit,
    onDiscardWorkout: () -> Unit,
    onSelectActiveExercise: (String) -> Unit,
    onUpdateExerciseConfig: (String, ExerciseSessionConfig) -> Unit,
    onSaveExerciseConfig: (
        exerciseId: String,
        config: ExerciseSessionConfig,
        persistAsDefault: Boolean,
        restartRunningTimer: Boolean
    ) -> Unit = { id, cfg, _, _ -> onUpdateExerciseConfig(id, cfg) },
    onSkipActiveExercise: (String) -> Unit,
    onInspectExercise: (exerciseId: String, name: String, muscle: String, head: String) -> Unit,
    onDismissExerciseInspect: () -> Unit,
    onLogSet: (
        exerciseId: String,
        exerciseName: String,
        muscleGroup: String,
        muscleHead: String,
        setNumber: Int,
        weightKg: Double,
        reps: Int,
        isAdHoc: Boolean,
        isWarmup: Boolean,
        setType: SetType,
        targetRpe: Double?,
        tempo: String,
        supersetGroupId: String?
    ) -> Unit,
    onUpdateLoggedSet: (WorkoutSetEntity) -> Unit,
    onDeleteSet: (Long) -> Unit,
    onToggleRestPause: () -> Unit,
    onAdjustRestTimer: (Int) -> Unit,
    onStopRestTimer: () -> Unit,
    onStartRestTimer: (Int) -> Unit,
    onSelectMuscleFilter: (String) -> Unit,
    onSelectHeadFilter: (String) -> Unit,
    onPickerQueryChange: (String) -> Unit,
    onAddAdHocExercise: (ExerciseEntity) -> Unit,
    onConfirmMakePermanent: (ExerciseEntity) -> Unit,
    onDismissMakePermanent: () -> Unit,
    onAddSplitDay: (name: String, muscles: String, isRestDay: Boolean, notes: String) -> Unit,
    onAddRestDay: () -> Unit,
    onUpdateSplitDay: (dayId: Long, name: String, muscles: String, notes: String, isRestDay: Boolean?) -> Unit,
    onDuplicateSplitDay: (Long) -> Unit,
    onReorderSplitDays: (List<Long>) -> Unit,
    onDeleteSplitDay: (Long) -> Unit,
    onReorderSplitExercises: (Long, List<Long>) -> Unit,
    onRemoveSplitExercise: (Long) -> Unit,
    onAddExerciseToSplitDay: (Long, ExerciseEntity) -> Unit,
    onDuplicateSplitExercise: (Long) -> Unit,
    onReplaceSplitExercise: (Long, ExerciseEntity) -> Unit,
    onMoveSplitExerciseToDay: (Long, Long) -> Unit,
    onUpdateSplitExerciseDetails: (
        splitExerciseId: Long,
        name: String,
        muscleGroup: String,
        muscleHead: String,
        secondaryMusclesCsv: String,
        equipment: String,
        notes: String,
        restSeconds: Int
    ) -> Unit,
    onLinkSuperset: (Long, Long) -> Unit,
    onUnlinkSuperset: (Long) -> Unit,
    onAddSplitSet: (Long) -> Unit,
    onDuplicateSplitSet: (Long) -> Unit,
    onUpdateSplitSet: (SplitSetTemplateEntity) -> Unit,
    onDeleteSplitSet: (Long) -> Unit,
    onCreateCustomExercise: (
        name: String,
        muscleGroup: String,
        muscleHead: String,
        secondaryMuscles: String,
        equipment: String,
        mechanic: String,
        instructions: String,
        addToSplitDayId: Long?
    ) -> Unit,
    onSaveExerciseOverride: (
        exerciseId: String,
        name: String,
        muscleGroup: String,
        muscleHead: String,
        secondaryMuscles: String,
        equipment: String,
        mechanic: String,
        instructions: String,
        defaultRestSeconds: Int
    ) -> Unit,
    onResetExerciseOverride: (String) -> Unit,
    onOpenGoalProfiles: () -> Unit = {},
    onImportSplitText: (String) -> Unit,
    onApplySplitPreset: (SplitPreset) -> Unit,
    onSelectSport: (SportDiscipline) -> Unit,
    onDismissFinishedSummary: () -> Unit = {},
    onSelectCoachFocus: (WorkoutFocusOption) -> Unit = {},
    onSuggestAiWorkout: () -> Unit = {},
    onApplyAiWorkoutToToday: () -> Unit = {},
    onSaveAiWorkoutToSplit: () -> Unit = {},
    onDismissCoachStatus: () -> Unit = {}
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val ringColors = LocalRingColors.current
    val navInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listBottomPadding = KinetixTokens.Spacing.NavBarClearance + navInsetBottom
    val listState = rememberLazyListState()

    var showPickerForDayId by remember { mutableStateOf<Long?>(null) }
    var replacingSplitExercise by remember { mutableStateOf<SplitExerciseEntity?>(null) }
    var showPickerForActive by remember { mutableStateOf(false) }
    var showPasteSplitDialog by remember { mutableStateOf(false) }
    var showAddDayDialog by remember { mutableStateOf(false) }
    var showSplitMenu by remember { mutableStateOf(false) }
    var splitMenuAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var splitHeaderTriggerBounds by remember { mutableStateOf<Rect?>(null) }
    var splitCollapsedTriggerBounds by remember { mutableStateOf<Rect?>(null) }
    var editingDayId by remember { mutableStateOf<Long?>(null) }
    var editingSplitExercise by remember { mutableStateOf<SplitExerciseEntity?>(null) }
    var pendingDeleteExercise by remember { mutableStateOf<SplitExerciseEntity?>(null) }
    var expandedDayId by remember { mutableStateOf<Long?>(null) }
    var showSportPicker by remember { mutableStateOf(false) }
    var showAiCoachSheet by remember { mutableStateOf(false) }

    // Drag-to-reorder split days state
    var localDays by remember(state.splitDays) { mutableStateOf(state.splitDays) }
    var draggingDayId by remember { mutableStateOf<Long?>(null) }
    var dayDragOffsetY by remember { mutableFloatStateOf(0f) }
    val dayHeightsPx = remember { mutableStateMapOf<Long, Float>() }

    val reduceMotion = rememberReduceAnimations()

    AnimatedContent(
        targetState = state.activeSession != null,
        transitionSpec = {
            fadeIn(KinetixTokens.Motion.tabFadeTween(reduceMotion)) togetherWith
                fadeOut(KinetixTokens.Motion.tabFadeTween(reduceMotion))
        },
        label = "workoutSessionTransition"
    ) { isActive ->
        if (isActive && state.activeSession != null) {
            ActiveWorkoutFullScreen(
                state = state,
                bottomClearance = listBottomPadding,
                onSelectExercise = onSelectActiveExercise,
                onUpdateConfig = onUpdateExerciseConfig,
                onSaveConfig = onSaveExerciseConfig,
                onSkipExercise = onSkipActiveExercise,
                onInspectExercise = onInspectExercise,
                onLogSet = onLogSet,
                onUpdateLoggedSet = onUpdateLoggedSet,
                onDeleteSet = onDeleteSet,
                onToggleRestPause = onToggleRestPause,
                onAdjustRestTimer = onAdjustRestTimer,
                onStopRestTimer = onStopRestTimer,
                onStartRestTimer = onStartRestTimer,
                onOpenPicker = { showPickerForActive = true },
                onConfirmMakePermanent = onConfirmMakePermanent,
                onDismissMakePermanent = onDismissMakePermanent,
                onFinishWorkout = {
                    view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.LONG_PRESS)
                    onFinishWorkout()
                },
                onDiscardWorkout = onDiscardWorkout,
                onRefreshMedia = onRefreshMedia,
                onOpenListenerSettings = onOpenListenerSettings,
                onMediaPlayPause = onMediaPlayPause,
                onMediaPrevious = onMediaPrevious,
                onMediaNext = onMediaNext,
                onMediaSeekTo = onMediaSeekTo
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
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
                        bottom = listBottomPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(KinetixTokens.Spacing.CardGap)
                ) {
                    item(key = "workout_large_title") {
                        val activeTrainingDays = localDays.count { day ->
                            !(day.isRestDay || (state.splitExercisesByDay[day.id].isNullOrEmpty() && day.name.contains("rest", ignoreCase = true)))
                        }
                        val headerSubtitle = if (activeTrainingDays > 0) {
                            "${state.trainingGoal.label} · ${activeTrainingDays}-Day Training Schedule"
                        } else {
                            "${state.trainingGoal.label} · ${state.prescription.sets}×${state.prescription.repMin}–${state.prescription.repMax}"
                        }
                        AppleLargeTitleHeader(
                            title = "Workout",
                            subtitle = headerSubtitle,
                            trailing = {
                                AppleEllipsisTrigger(
                                    onClick = {
                                        splitMenuAnchorBounds = splitHeaderTriggerBounds
                                        showSplitMenu = true
                                    },
                                    onBoundsChanged = { splitHeaderTriggerBounds = it },
                                    contentDescription = "Split options",
                                    modifier = Modifier.testTag("split_actions_menu_btn")
                                )
                            }
                        )
                    }

                    item(key = "mini_media_strip") {
                        MiniMediaPlayerBar(
                            mediaState = state.mediaState,
                            onPlayPause = onMediaPlayPause,
                            onPrevious = onMediaPrevious,
                            onNext = onMediaNext,
                            onSeekTo = onMediaSeekTo,
                            onOpenListenerSettings = onOpenListenerSettings
                        )
                    }

                    if (localDays.isEmpty()) {
                        item(key = "empty_split") {
                            Card {
                                EmptyState(
                                    icon = Icons.Outlined.FitnessCenter,
                                    message = "No workout days configured yet.",
                                    accentColor = KinetixTokens.Colors.Accent,
                                    actionLabel = "Load 6-Day Double Muscle",
                                    onAction = { onApplySplitPreset(SplitPreset.DOUBLE_MUSCLE) }
                                )
                            }
                        }
                    } else {
                        items(localDays, key = { it.id }) { day ->
                            val exercises = state.splitExercisesByDay[day.id].orEmpty()
                            val isExpanded = expandedDayId == day.id
                            val dayIdx = localDays.indexOfFirst { it.id == day.id }
                            val isDragging = draggingDayId == day.id
                            val dragScale by animateFloatAsState(
                                targetValue = if (isDragging && !reduceMotion) KinetixTokens.Motion.DRAG_LIFT_SCALE else 1f,
                                animationSpec = KinetixTokens.Motion.pressSpring(reduceMotion),
                                label = "dayDragScale"
                            )

                            Box(
                                modifier = Modifier
                                    .then(
                                        if (isDragging) Modifier else Modifier.animateItem(
                                            placementSpec = KinetixTokens.Motion.intOffsetSpring(reduceMotion)
                                        )
                                    )
                                    .zIndex(if (isDragging) 4f else 0f)
                                    .onSizeChanged { sz ->
                                        if (sz.height > 0 && !isExpanded) {
                                            dayHeightsPx[day.id] = sz.height.toFloat()
                                        }
                                    }
                                    .graphicsLayer {
                                        translationY = if (isDragging) dayDragOffsetY else 0f
                                        scaleX = dragScale
                                        scaleY = dragScale
                                        shadowElevation = if (isDragging) 24f else 0f
                                        shape = KinetixTokens.Radius.CardShape
                                        clip = false
                                    }
                            ) {
                                SplitDayCard(
                                    day = day,
                                    allDays = localDays,
                                    exercises = exercises,
                                    splitSetsByExercise = state.splitSetsByExercise,
                                    weightUnit = state.weightUnit,
                                    prescriptionSets = state.prescription.sets,
                                    prescriptionReps = "${state.prescription.repMin}–${state.prescription.repMax}",
                                    expanded = isExpanded,
                                    isDragging = isDragging,
                                    canMoveUp = dayIdx > 0,
                                    canMoveDown = dayIdx in 0 until localDays.lastIndex,
                                    dragHandleModifier = Modifier.pointerInput(day.id, localDays.size) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                expandedDayId = null
                                                draggingDayId = day.id
                                                dayDragOffsetY = 0f
                                                view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.LONG_PRESS)
                                            },
                                            onDragEnd = {
                                                draggingDayId = null
                                                dayDragOffsetY = 0f
                                                view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                                                onReorderSplitDays(localDays.map { it.id })
                                            },
                                            onDragCancel = {
                                                draggingDayId = null
                                                dayDragOffsetY = 0f
                                                localDays = state.splitDays
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dayDragOffsetY += dragAmount.y
                                                val curIdx = localDays.indexOfFirst { it.id == day.id }
                                                if (curIdx != -1) {
                                                    val avgH = (dayHeightsPx[day.id] ?: 180f).coerceAtLeast(100f)
                                                    val threshold = avgH * 0.65f
                                                    if (dayDragOffsetY > threshold && curIdx < localDays.lastIndex) {
                                                        val mutable = localDays.toMutableList()
                                                        val item = mutable.removeAt(curIdx)
                                                        mutable.add(curIdx + 1, item)
                                                        localDays = mutable
                                                        dayDragOffsetY -= avgH
                                                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                                                    } else if (dayDragOffsetY < -threshold && curIdx > 0) {
                                                        val mutable = localDays.toMutableList()
                                                        val item = mutable.removeAt(curIdx)
                                                        mutable.add(curIdx - 1, item)
                                                        localDays = mutable
                                                        dayDragOffsetY += avgH
                                                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                                                    }
                                                }
                                            }
                                        )
                                    },
                                    onToggleExpand = {
                                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                                        expandedDayId = if (isExpanded) null else day.id
                                    },
                                    onStart = {
                                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.KEYBOARD_TAP)
                                        onStartWorkout(day)
                                    },
                                    onEditDay = { editingDayId = day.id },
                                    onDuplicateDay = { onDuplicateSplitDay(day.id) },
                                    onToggleRestDay = { newIsRest ->
                                        onUpdateSplitDay(
                                            day.id,
                                            day.name,
                                            day.targetMusclesCsv,
                                            day.notes,
                                            newIsRest
                                        )
                                    },
                                    onMoveDay = { delta ->
                                        val curIdx = localDays.indexOfFirst { it.id == day.id }
                                        val nextIdx = (curIdx + delta).coerceIn(0, localDays.lastIndex)
                                        if (curIdx != -1 && nextIdx != curIdx) {
                                            val mutable = localDays.toMutableList()
                                            val item = mutable.removeAt(curIdx)
                                            mutable.add(nextIdx, item)
                                            localDays = mutable
                                            onReorderSplitDays(mutable.map { it.id })
                                        }
                                    },
                                    onAddExercise = { showPickerForDayId = day.id },
                                    onDeleteDay = { onDeleteSplitDay(day.id) },
                                    onInspectExercise = { ex ->
                                        onInspectExercise(
                                            ex.exerciseId,
                                            ex.exerciseName,
                                            ex.muscleGroup,
                                            ex.muscleHead
                                        )
                                    },
                                    onEditExercise = { ex -> editingSplitExercise = ex },
                                    onReplaceExercise = { ex -> replacingSplitExercise = ex },
                                    onDuplicateExercise = { ex -> onDuplicateSplitExercise(ex.id) },
                                    onMoveExerciseToDay = { ex, targetDayId -> onMoveSplitExerciseToDay(ex.id, targetDayId) },
                                    onUpdateExerciseNotes = { ex, newNotes ->
                                        onUpdateSplitExerciseDetails(
                                            ex.id,
                                            ex.exerciseName,
                                            ex.muscleGroup,
                                            ex.muscleHead,
                                            ex.secondaryMusclesCsv,
                                            ex.equipment,
                                            newNotes,
                                            ex.restSeconds
                                        )
                                    },
                                    onLinkSuperset = onLinkSuperset,
                                    onUnlinkSuperset = onUnlinkSuperset,
                                    onRequestDeleteExercise = { ex -> pendingDeleteExercise = ex },
                                    onReorderExercises = { orderedIds ->
                                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                                        onReorderSplitExercises(day.id, orderedIds)
                                    },
                                    onAddSplitSet = onAddSplitSet,
                                    onDuplicateSplitSet = onDuplicateSplitSet,
                                    onUpdateSplitSet = onUpdateSplitSet,
                                    onDeleteSplitSet = onDeleteSplitSet
                                )
                            }
                        }
                    }

                    item(key = "sport_conditioning_compact") {
                        Card(
                            modifier = Modifier.testTag("sport_conditioning_card"),
                            onClick = { showSportPicker = true }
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
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(KinetixTokens.Colors.AccentSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.SportsScore,
                                            contentDescription = null,
                                            tint = KinetixTokens.Colors.Accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Sport Conditioning",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = KinetixTokens.Colors.TextPrimary
                                        )
                                        Text(
                                            text = state.sportDiscipline.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = KinetixTokens.Colors.TextSecondary
                                        )
                                    }
                                }
                                Text(
                                    text = "Change",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = KinetixTokens.Colors.Accent
                                )
                            }

                            if (state.sportDiscipline != SportDiscipline.NONE && state.sportRecommendedExercises.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    state.sportRecommendedExercises.forEach { ex ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(KinetixTokens.Radius.NestedShape)
                                                .background(KinetixTokens.Colors.Surface2)
                                                .clickable {
                                                    onInspectExercise(ex.id, ex.name, ex.muscleGroup, ex.muscleHead)
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = ex.name,
                                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                                    color = KinetixTokens.Colors.TextPrimary
                                                )
                                                Text(
                                                    text = ex.muscleGroup,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = KinetixTokens.Colors.TextSecondary
                                                )
                                            }
                                            Surface(
                                                onClick = { onAddAdHocExercise(ex) },
                                                shape = KinetixTokens.Radius.PillShape,
                                                color = KinetixTokens.Colors.AccentSoft
                                            ) {
                                                Text(
                                                    text = "+ Today",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = KinetixTokens.Colors.Accent,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.completedSessions.isNotEmpty()) {
                        item(key = "recent_finished_workouts") {
                            Card {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.LocalFireDepartment,
                                        contentDescription = "Recent workout burns",
                                        tint = ringColors.calories.base,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Recent Finished Workouts",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = KinetixTokens.Colors.TextPrimary
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    state.completedSessions.take(3).forEach { finished ->
                                        val sets = state.historySetsBySession[finished.id].orEmpty()
                                        val burn = state.sessionBurnById[finished.id] ?: CalorieBurnCalculator.calculateWorkoutBurn(
                                            session = finished,
                                            sets = sets,
                                            weightKg = state.profileWeightKg
                                        )
                                        Surface(
                                            shape = KinetixTokens.Radius.NestedShape,
                                            color = KinetixTokens.Colors.Surface2,
                                            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = finished.splitDayName,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = KinetixTokens.Colors.TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${burn.durationMinutes} min · ${burn.totalSetsCount} sets · ${burn.intensityLabel}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = KinetixTokens.Colors.TextSecondary
                                                    )
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                StatChip(
                                                    text = "~${burn.totalKcal} kcal",
                                                    foregroundColor = ringColors.calories.base,
                                                    backgroundColor = ringColors.calories.track
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AppleCollapsedNavBar(
                    title = "Workout",
                    listState = listState,
                    modifier = Modifier.align(Alignment.TopCenter),
                    trailing = {
                        AppleEllipsisTrigger(
                            onClick = {
                                splitMenuAnchorBounds = splitCollapsedTriggerBounds
                                showSplitMenu = true
                            },
                            onBoundsChanged = { splitCollapsedTriggerBounds = it },
                            contentDescription = "Split options"
                        )
                    }
                )

                AppleContextMenu(
                    expanded = showSplitMenu,
                    onDismissRequest = { showSplitMenu = false },
                    anchorBoundsInWindow = splitMenuAnchorBounds,
                    groups = listOf(
                        AppleContextMenuGroup(
                            listOf(
                                AppleContextMenuItem(
                                    label = "AI Workout Coach",
                                    icon = Icons.Outlined.AutoAwesome,
                                    testTag = "ai_workout_coach_menu_btn",
                                    onClick = { showAiCoachSheet = true }
                                ),
                                AppleContextMenuItem(
                                    label = "Goal Rep Ranges",
                                    icon = Icons.Outlined.Tune,
                                    testTag = "open_goal_profiles_menu_btn",
                                    onClick = onOpenGoalProfiles
                                ),
                                AppleContextMenuItem(
                                    label = "Add split day",
                                    icon = Icons.Outlined.Add,
                                    onClick = { showAddDayDialog = true }
                                ),
                                AppleContextMenuItem(
                                    label = "Add Rest day",
                                    icon = Icons.Outlined.NightsStay,
                                    onClick = onAddRestDay
                                ),
                                AppleContextMenuItem(
                                    label = "Paste custom split",
                                    icon = Icons.Outlined.Edit,
                                    testTag = "paste_split_btn",
                                    onClick = { showPasteSplitDialog = true }
                                )
                            )
                        ),
                        AppleContextMenuGroup(
                            SplitPreset.entries.map { preset ->
                                AppleContextMenuItem(
                                    label = "Use ${preset.label}",
                                    icon = Icons.Outlined.FitnessCenter,
                                    testTag = "split_preset_${preset.name}",
                                    onClick = { onApplySplitPreset(preset) }
                                )
                            }
                        )
                    )
                )
            }
        }
    }

    state.lastFinishedWorkoutSummary?.let { summary ->
        BottomSheet(
            title = "Workout Complete",
            subtitle = if (summary.autoEndedAfterLimit) {
                "${summary.sessionName} · Auto-ended at 150 min"
            } else {
                summary.sessionName
            },
            onDismiss = onDismissFinishedSummary
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = KinetixTokens.Radius.NestedShape,
                    color = ringColors.calories.track,
                    border = BorderStroke(
                        KinetixTokens.Spacing.SeparatorWidth,
                        ringColors.calories.base.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.LocalFireDepartment,
                                contentDescription = "Workout calories burned",
                                tint = ringColors.calories.base,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Calories Burned",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = KinetixTokens.Colors.TextPrimary
                                )
                                Text(
                                    text = "Auto-estimated from weight, duration & sets",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = KinetixTokens.Colors.TextSecondary
                                )
                            }
                        }
                        Text(
                            text = "${summary.burn.totalKcal} kcal",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = ringColors.calories.base,
                            modifier = Modifier.testTag("finished_workout_burn_text")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = KinetixTokens.Radius.NestedShape,
                        color = KinetixTokens.Colors.Surface2,
                        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Duration", style = MaterialTheme.typography.labelMedium, color = KinetixTokens.Colors.TextSecondary)
                            Text(
                                text = "${summary.burn.durationMinutes} min",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                color = KinetixTokens.Colors.TextPrimary
                            )
                        }
                    }
                    Surface(
                        shape = KinetixTokens.Radius.NestedShape,
                        color = KinetixTokens.Colors.Surface2,
                        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Sets", style = MaterialTheme.typography.labelMedium, color = KinetixTokens.Colors.TextSecondary)
                            Text(
                                text = "${summary.burn.totalSetsCount}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                color = KinetixTokens.Colors.TextPrimary
                            )
                        }
                    }
                    Surface(
                        shape = KinetixTokens.Radius.NestedShape,
                        color = KinetixTokens.Colors.Surface2,
                        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Intensity", style = MaterialTheme.typography.labelMedium, color = KinetixTokens.Colors.TextSecondary)
                            Text(
                                text = summary.burn.intensityLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = KinetixTokens.Colors.TextPrimary
                            )
                        }
                    }
                }
                if (summary.burn.volumeKg > 0.0) {
                    Text(
                        text = "Total volume moved: ${state.weightUnit.formatShort(summary.burn.volumeKg)} ${state.weightUnit.label}",
                        style = MaterialTheme.typography.labelLarge,
                        color = KinetixTokens.Colors.TextSecondary
                    )
                }
                PrimaryButton(
                    text = "Done",
                    onClick = onDismissFinishedSummary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finished_workout_summary_done_btn")
                )
                Spacer(Modifier.height(6.dp))
            }
        }
    }

    // Exercise Detail Bottom Sheet
    state.inspectedExercise?.let { ex ->
        BottomSheet(
            title = ex.name,
            subtitle = ex.muscleGroup,
            onDismiss = onDismissExerciseInspect
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatChip(
                        text = "Primary: ${ex.muscleGroup}",
                        foregroundColor = KinetixTokens.Colors.Accent,
                        backgroundColor = KinetixTokens.Colors.AccentSoft
                    )
                    StatChip(
                        text = "Target: ${ex.muscleHead}",
                        foregroundColor = KinetixTokens.Colors.TextPrimary,
                        backgroundColor = KinetixTokens.Colors.Surface2
                    )
                    StatChip(
                        text = ex.equipment,
                        foregroundColor = KinetixTokens.Colors.TextPrimary,
                        backgroundColor = KinetixTokens.Colors.Surface2
                    )
                }
                if (ex.secondaryMuscles.isNotBlank()) {
                    Text(
                        text = "Secondary: ${ex.secondaryMuscles}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KinetixTokens.Colors.TextSecondary
                    )
                }
                Text(
                    text = ex.instructions.ifBlank { "Controlled eccentric, full range of motion." },
                    style = MaterialTheme.typography.bodyLarge,
                    color = KinetixTokens.Colors.TextPrimary
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showSportPicker) {
        BottomSheet(
            title = "Sport Conditioning",
            subtitle = "Choose a sport for supplemental exercises",
            onDismiss = { showSportPicker = false }
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SportDiscipline.entries.forEachIndexed { idx, sport ->
                    ListRow(
                        title = sport.label,
                        subtitle = sport.subtitle,
                        selectedCheckmark = state.sportDiscipline == sport,
                        checkmarkTint = KinetixTokens.Colors.Accent,
                        onClick = {
                            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                            onSelectSport(sport)
                            showSportPicker = false
                        },
                        modifier = Modifier.testTag("sport_chip_${sport.name}")
                    )
                    if (idx < SportDiscipline.entries.lastIndex) AppleRowDivider()
                }
            }
        }
    }

    if (showAiCoachSheet) {
        BottomSheet(
            title = "AI Workout Coach",
            subtitle = "${state.activityLevelLabel} · ${state.trainingGoal.label}",
            onDismiss = { showAiCoachSheet = false }
        ) {
            AiWorkoutCoachCard(
                state = state,
                onSelectFocus = onSelectCoachFocus,
                onSuggestWorkout = onSuggestAiWorkout,
                onApplyToToday = {
                    onApplyAiWorkoutToToday()
                    showAiCoachSheet = false
                },
                onSaveToSplit = onSaveAiWorkoutToSplit,
                onDismissStatus = onDismissCoachStatus,
                inSheet = true
            )
        }
    }

    // Add / Replace Exercise Picker Sheet (with Suggested for Day + Custom + Library Overrides)
    if (showPickerForActive || showPickerForDayId != null || replacingSplitExercise != null) {
        val targetDay = showPickerForDayId?.let { dayId ->
            localDays.firstOrNull { it.id == dayId }
        } ?: replacingSplitExercise?.let { rep ->
            localDays.firstOrNull { it.id == rep.splitDayId }
        }
        val existingIdsForDay = targetDay?.let { d ->
            state.splitExercisesByDay[d.id].orEmpty().map { it.exerciseId }.toSet()
        }.orEmpty()
        val suggestedForDay = remember(targetDay, state.allExercises, existingIdsForDay) {
            if (targetDay == null || targetDay.isRestDay) emptyList()
            else {
                val muscleTags = targetDay.targetMusclesCsv.split(",")
                    .map { it.trim().lowercase() }
                    .filter { it.isNotBlank() }
                if (muscleTags.isEmpty()) emptyList()
                else state.allExercises.filter { ex ->
                    ex.id !in existingIdsForDay && muscleTags.any { tag ->
                        ex.muscleGroup.lowercase().contains(tag) ||
                            ex.muscleHead.lowercase().contains(tag) ||
                            ex.secondaryMuscles.lowercase().contains(tag)
                    }
                }.take(8)
            }
        }

        val isReplaceMode = replacingSplitExercise != null
        ExercisePickerSheet(
            muscleGroups = state.muscleGroups,
            muscleHeads = state.muscleHeads,
            selectedMuscle = state.selectedMuscle,
            selectedHead = state.selectedHead,
            query = state.pickerQuery,
            exercises = state.filteredExercises,
            title = if (isReplaceMode) "Replace Exercise" else "Add Exercise",
            subtitle = if (isReplaceMode) {
                "Choose replacement for ${replacingSplitExercise?.exerciseName}"
            } else {
                "Filter by muscle, pick suggested, or create custom"
            },
            suggestedForDayTitle = targetDay?.name,
            suggestedExercises = suggestedForDay,
            overriddenExerciseIds = state.overriddenExerciseIds,
            overridesMap = state.overridesMap,
            onCreateCustomExercise = { name, muscle, head, sec, equip, mech, instr ->
                onCreateCustomExercise(name, muscle, head, sec, equip, mech, instr, showPickerForDayId)
                if (showPickerForDayId != null) showPickerForDayId = null
            },
            onSaveExerciseOverride = onSaveExerciseOverride,
            onResetExerciseOverride = onResetExerciseOverride,
            onSelectMuscle = onSelectMuscleFilter,
            onSelectHead = onSelectHeadFilter,
            onQueryChange = onPickerQueryChange,
            onAddExercise = { ex ->
                val repTarget = replacingSplitExercise
                val dayId = showPickerForDayId
                when {
                    repTarget != null -> {
                        onReplaceSplitExercise(repTarget.id, ex)
                        replacingSplitExercise = null
                    }
                    dayId != null -> {
                        onAddExerciseToSplitDay(dayId, ex)
                        showPickerForDayId = null
                    }
                    else -> {
                        onAddAdHocExercise(ex)
                        showPickerForActive = false
                    }
                }
            },
            onDismiss = {
                showPickerForActive = false
                showPickerForDayId = null
                replacingSplitExercise = null
            }
        )
    }

    pendingDeleteExercise?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteExercise = null },
            containerColor = KinetixTokens.Colors.Surface,
            title = { Text("Remove Exercise?") },
            text = { Text("Remove \"${target.exerciseName}\" from this split day?") },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveSplitExercise(target.id)
                        pendingDeleteExercise = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KinetixTokens.Colors.Destructive,
                        contentColor = KinetixTokens.Colors.TextPrimary
                    )
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteExercise = null }) { Text("Cancel") }
            }
        )
    }

    editingDayId?.let { dayId ->
        val day = localDays.firstOrNull { it.id == dayId }
        val exercises = state.splitExercisesByDay[dayId].orEmpty()
        if (day != null) {
            EditSplitDaySheet(
                day = day,
                exercises = exercises,
                onSaveDayMeta = { newName, newMuscles, notes, isRest ->
                    onUpdateSplitDay(day.id, newName, newMuscles, notes, isRest)
                },
                onDuplicateDay = { onDuplicateSplitDay(day.id) },
                onDeleteDay = { onDeleteSplitDay(day.id) },
                onAddExercise = {
                    editingDayId = null
                    showPickerForDayId = day.id
                },
                onRemoveExercise = onRemoveSplitExercise,
                onDismiss = { editingDayId = null }
            )
        }
    }

    editingSplitExercise?.let { target ->
        val siblings = state.splitExercisesByDay[target.splitDayId].orEmpty()
        EditSplitExerciseSheet(
            exercise = target,
            sameDaySiblings = siblings,
            allDays = localDays,
            defaultRestSeconds = state.defaultRestSeconds,
            onSaveDetails = { name, mg, mh, sec, equip, notes, restSec ->
                onUpdateSplitExerciseDetails(target.id, name, mg, mh, sec, equip, notes, restSec)
            },
            onReplaceWithPicker = {
                replacingSplitExercise = target
            },
            onDuplicate = { onDuplicateSplitExercise(target.id) },
            onMoveToDay = { targetDayId -> onMoveSplitExerciseToDay(target.id, targetDayId) },
            onLinkSuperset = { partnerId -> onLinkSuperset(target.id, partnerId) },
            onUnlinkSuperset = { onUnlinkSuperset(target.id) },
            onDelete = { onRemoveSplitExercise(target.id) },
            onDismiss = { editingSplitExercise = null }
        )
    }

    if (showPasteSplitDialog) {
        var splitText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPasteSplitDialog = false },
            containerColor = KinetixTokens.Colors.Surface,
            title = { Text("Paste Custom Split") },
            text = {
                Column {
                    Text(
                        text = "One day per line: Day Name: Exercise 1, Exercise 2, ...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KinetixTokens.Colors.TextSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = splitText,
                        onValueChange = { splitText = it },
                        placeholder = { Text("Chest + Triceps: Barbell Bench Press, ...") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("paste_split_textfield")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportSplitText(splitText)
                        showPasteSplitDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KinetixTokens.Colors.Accent,
                        contentColor = KinetixTokens.Colors.TextPrimary
                    )
                ) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { showPasteSplitDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddDayDialog) {
        var dayName by remember { mutableStateOf("") }
        var muscles by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var isRest by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAddDayDialog = false },
            containerColor = KinetixTokens.Colors.Surface,
            title = { Text("New Split Day") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dayName,
                        onValueChange = { dayName = it },
                        label = { Text("Day name (e.g. Arms + Core)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = muscles,
                        onValueChange = { muscles = it },
                        label = { Text("Target muscles (e.g. Biceps, Triceps)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Day notes (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mark as Rest Day", style = MaterialTheme.typography.bodyMedium, color = KinetixTokens.Colors.TextPrimary)
                        Switch(
                            checked = isRest,
                            onCheckedChange = { isRest = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = KinetixTokens.Colors.TextPrimary,
                                checkedTrackColor = KinetixTokens.Colors.Accent
                            )
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (dayName.isNotBlank()) onAddSplitDay(dayName, muscles, isRest, notes)
                        showAddDayDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KinetixTokens.Colors.Accent,
                        contentColor = KinetixTokens.Colors.TextPrimary
                    )
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDayDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun SplitDayCard(
    day: SplitDayEntity,
    allDays: List<SplitDayEntity>,
    exercises: List<SplitExerciseEntity>,
    splitSetsByExercise: Map<Long, List<SplitSetTemplateEntity>>,
    weightUnit: WeightUnit,
    prescriptionSets: Int,
    prescriptionReps: String,
    expanded: Boolean,
    isDragging: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    dragHandleModifier: Modifier,
    onToggleExpand: () -> Unit,
    onStart: () -> Unit,
    onEditDay: () -> Unit,
    onDuplicateDay: () -> Unit,
    onToggleRestDay: (Boolean) -> Unit,
    onMoveDay: (Int) -> Unit,
    onAddExercise: () -> Unit,
    onDeleteDay: () -> Unit,
    onInspectExercise: (SplitExerciseEntity) -> Unit,
    onEditExercise: (SplitExerciseEntity) -> Unit,
    onReplaceExercise: (SplitExerciseEntity) -> Unit,
    onDuplicateExercise: (SplitExerciseEntity) -> Unit,
    onMoveExerciseToDay: (SplitExerciseEntity, Long) -> Unit,
    onUpdateExerciseNotes: (SplitExerciseEntity, String) -> Unit,
    onLinkSuperset: (Long, Long) -> Unit,
    onUnlinkSuperset: (Long) -> Unit,
    onRequestDeleteExercise: (SplitExerciseEntity) -> Unit,
    onReorderExercises: (List<Long>) -> Unit,
    onAddSplitSet: (Long) -> Unit,
    onDuplicateSplitSet: (Long) -> Unit,
    onUpdateSplitSet: (SplitSetTemplateEntity) -> Unit,
    onDeleteSplitSet: (Long) -> Unit
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val reduceMotion = rememberReduceAnimations()
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = KinetixTokens.Motion.standardSpring(reduceMotion),
        label = "expandChevron"
    )
    var showDayMenu by remember { mutableStateOf(false) }
    var dayMenuAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var dayHeaderBounds by remember { mutableStateOf<Rect?>(null) }
    var dayTriggerBounds by remember { mutableStateOf<Rect?>(null) }

    val menuLiftScale by animateFloatAsState(
        targetValue = if (showDayMenu && !reduceMotion) 1.015f else 1f,
        animationSpec = KinetixTokens.Motion.pressSpring(reduceMotion),
        label = "dayMenuLift"
    )

    val isRestDay = day.isRestDay || (exercises.isEmpty() && day.name.contains("rest", ignoreCase = true))

    val distinctMuscles = remember(exercises, day.targetMusclesCsv) {
        val fromCsv = day.targetMusclesCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
        if (fromCsv.isNotEmpty()) fromCsv
        else exercises.map { it.muscleGroup }.distinct()
    }
    val estMinutes = remember(exercises, splitSetsByExercise, prescriptionSets) {
        if (exercises.isEmpty()) 0
        else {
            val totalSec = exercises.sumOf { ex ->
                val tmplCount = splitSetsByExercise[ex.id]?.size ?: 0
                val sets = when {
                    tmplCount > 0 -> tmplCount
                    ex.targetSets > 0 -> ex.targetSets
                    else -> prescriptionSets
                }
                val rest = if (ex.restSeconds > 0) ex.restSeconds else 90
                sets * (40 + rest)
            }
            (totalSec / 60.0).roundToInt().coerceAtLeast(15)
        }
    }

    Card(
        containerColor = if (isDragging) KinetixTokens.Colors.Surface2 else KinetixTokens.Colors.Surface,
        borderColor = if (isDragging || showDayMenu) KinetixTokens.Colors.Accent else KinetixTokens.Colors.Separator,
        modifier = Modifier.graphicsLayer {
            scaleX = menuLiftScale
            scaleY = menuLiftScale
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { dayHeaderBounds = it.boundsInWindow() }
                .combinedClickable(
                    onClick = onToggleExpand,
                    onLongClick = {
                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.LONG_PRESS)
                        dayMenuAnchorBounds = dayTriggerBounds ?: dayHeaderBounds
                        showDayMenu = true
                    }
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.DragHandle,
                contentDescription = "Hold and drag to reorder ${day.name}",
                tint = if (isDragging) KinetixTokens.Colors.Accent else KinetixTokens.Colors.TextSecondary,
                modifier = dragHandleModifier
                    .size(34.dp)
                    .padding(end = 6.dp, top = 4.dp, bottom = 4.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = day.name,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = KinetixTokens.Colors.TextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when {
                        isRestDay -> "Recovery & mobility"
                        exercises.isEmpty() -> "No exercises yet"
                        else -> "${exercises.size} exercises · ~$estMinutes min"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = KinetixTokens.Colors.TextSecondary
                )
                if (day.notes.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = day.notes,
                        style = MaterialTheme.typography.labelMedium,
                        color = KinetixTokens.Colors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = KinetixTokens.Colors.TextSecondary,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(chevronRotation)
                )
                if (isRestDay) {
                    StatChip(
                        text = "Rest",
                        foregroundColor = KinetixTokens.Colors.Accent,
                        backgroundColor = KinetixTokens.Colors.AccentSoft,
                        modifier = Modifier.testTag("rest_split_day_${day.id}")
                    )
                } else {
                    PrimaryButton(
                        text = "Start",
                        onClick = onStart,
                        modifier = Modifier.testTag("start_split_day_${day.id}")
                    )
                }
            }
        }

        if (distinctMuscles.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                distinctMuscles.forEach { muscle ->
                    StatChip(
                        text = muscle,
                        foregroundColor = KinetixTokens.Colors.TextPrimary,
                        backgroundColor = KinetixTokens.Colors.Surface2
                    )
                }
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                HorizontalDivider(
                    thickness = KinetixTokens.Spacing.SeparatorWidth,
                    color = KinetixTokens.Colors.Separator
                )
                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isRestDay) "Recovery focus · Tap menu to customize"
                        else "Tap exercise for inline sets · Hold handle to reorder",
                        style = MaterialTheme.typography.labelMedium,
                        color = KinetixTokens.Colors.TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    AppleEllipsisTrigger(
                        onClick = {
                            dayMenuAnchorBounds = dayTriggerBounds ?: dayHeaderBounds
                            showDayMenu = true
                        },
                        onBoundsChanged = { dayTriggerBounds = it },
                        contentDescription = "Day actions",
                        modifier = Modifier.testTag("edit_split_day_${day.id}")
                    )
                }

                Spacer(Modifier.height(6.dp))
                when {
                    isRestDay -> {
                        val recoveryItems = remember(day.targetMusclesCsv, day.notes) {
                            val fromNotes = day.notes.split(",")
                                .map { it.trim().replaceFirstChar { ch -> ch.uppercase() } }
                                .filter { it.isNotBlank() }
                            val fromTags = day.targetMusclesCsv.split(",")
                                .map { it.trim() }
                                .filter { it.isNotBlank() && !it.equals("Recovery", ignoreCase = true) }
                            when {
                                fromNotes.isNotEmpty() -> fromNotes
                                fromTags.isNotEmpty() -> fromTags
                                else -> listOf(
                                    "Light walking",
                                    "Mobility and stretching",
                                    "Recovery and proper sleep"
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            recoveryItems.forEach { item ->
                                Surface(
                                    shape = KinetixTokens.Radius.NestedShape,
                                    color = KinetixTokens.Colors.Surface2,
                                    border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = item,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = KinetixTokens.Colors.TextPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                    exercises.isEmpty() -> {
                        EmptyState(
                            icon = Icons.Outlined.FitnessCenter,
                            message = "No exercises added to this day.",
                            actionLabel = "Add",
                            onAction = onAddExercise
                        )
                    }
                    else -> {
                        DraggableExerciseList(
                            exercises = exercises,
                            allDays = allDays,
                            splitSetsByExercise = splitSetsByExercise,
                            weightUnit = weightUnit,
                            prescriptionSets = prescriptionSets,
                            prescriptionReps = prescriptionReps,
                            onInspect = onInspectExercise,
                            onEdit = onEditExercise,
                            onReplace = onReplaceExercise,
                            onDuplicate = onDuplicateExercise,
                            onMoveToDay = onMoveExerciseToDay,
                            onUpdateNotes = onUpdateExerciseNotes,
                            onLinkSuperset = onLinkSuperset,
                            onUnlinkSuperset = onUnlinkSuperset,
                            onRequestDelete = onRequestDeleteExercise,
                            onReordered = onReorderExercises,
                            onAddSplitSet = onAddSplitSet,
                            onDuplicateSplitSet = onDuplicateSplitSet,
                            onUpdateSplitSet = onUpdateSplitSet,
                            onDeleteSplitSet = onDeleteSplitSet
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onAddExercise,
                            shape = KinetixTokens.Radius.ControlShape,
                            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, tint = KinetixTokens.Colors.Accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Exercise", color = KinetixTokens.Colors.Accent)
                        }
                    }
                }
            }
        }
    }

    val dayMenuGroups = buildList {
        add(
            AppleContextMenuGroup(
                buildList {
                    add(AppleContextMenuItem("Edit day", Icons.Outlined.Edit, onClick = onEditDay))
                    if (!isRestDay) {
                        add(AppleContextMenuItem("Add exercise", Icons.Outlined.Add, onClick = onAddExercise))
                    }
                    add(AppleContextMenuItem("Duplicate day", Icons.Outlined.ContentCopy, onClick = onDuplicateDay))
                    add(
                        AppleContextMenuItem(
                            label = if (isRestDay) "Convert to training day" else "Mark as rest day",
                            icon = Icons.Outlined.NightsStay,
                            onClick = { onToggleRestDay(!isRestDay) }
                        )
                    )
                }
            )
        )
        val moveItems = buildList {
            if (canMoveUp) add(AppleContextMenuItem("Move day up", Icons.Outlined.ArrowUpward, onClick = { onMoveDay(-1) }))
            if (canMoveDown) add(AppleContextMenuItem("Move day down", Icons.Outlined.ArrowDownward, onClick = { onMoveDay(1) }))
        }
        if (moveItems.isNotEmpty()) {
            add(AppleContextMenuGroup(moveItems))
        }
        add(
            AppleContextMenuGroup(
                listOf(
                    AppleContextMenuItem(
                        label = "Delete day",
                        icon = Icons.Outlined.DeleteOutline,
                        isDestructive = true,
                        onClick = onDeleteDay
                    )
                )
            )
        )
    }

    AppleContextMenu(
        expanded = showDayMenu,
        onDismissRequest = { showDayMenu = false },
        anchorBoundsInWindow = dayMenuAnchorBounds,
        groups = dayMenuGroups
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun DraggableExerciseList(
    exercises: List<SplitExerciseEntity>,
    allDays: List<SplitDayEntity>,
    splitSetsByExercise: Map<Long, List<SplitSetTemplateEntity>>,
    weightUnit: WeightUnit,
    prescriptionSets: Int,
    prescriptionReps: String,
    onInspect: (SplitExerciseEntity) -> Unit,
    onEdit: (SplitExerciseEntity) -> Unit,
    onReplace: (SplitExerciseEntity) -> Unit,
    onDuplicate: (SplitExerciseEntity) -> Unit,
    onMoveToDay: (SplitExerciseEntity, Long) -> Unit,
    onUpdateNotes: (SplitExerciseEntity, String) -> Unit,
    onLinkSuperset: (Long, Long) -> Unit,
    onUnlinkSuperset: (Long) -> Unit,
    onRequestDelete: (SplitExerciseEntity) -> Unit,
    onReordered: (List<Long>) -> Unit,
    onAddSplitSet: (Long) -> Unit,
    onDuplicateSplitSet: (Long) -> Unit,
    onUpdateSplitSet: (SplitSetTemplateEntity) -> Unit,
    onDeleteSplitSet: (Long) -> Unit
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val reduceMotion = rememberReduceAnimations()

    var localList by remember(exercises) { mutableStateOf(exercises) }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var expandedSetExerciseId by remember { mutableStateOf<Long?>(null) }
    var menuOpenExerciseId by remember { mutableStateOf<Long?>(null) }
    var exerciseMenuAnchor by remember { mutableStateOf<Rect?>(null) }
    var notesTargetExercise by remember { mutableStateOf<SplitExerciseEntity?>(null) }
    var supersetTargetExercise by remember { mutableStateOf<SplitExerciseEntity?>(null) }
    var moveDayTargetExercise by remember { mutableStateOf<SplitExerciseEntity?>(null) }
    val rowHeightPx = with(LocalDensity.current) { 68.dp.toPx() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        localList.forEach { ex ->
            val isDragging = draggingId == ex.id
            val isMenuOpen = menuOpenExerciseId == ex.id
            val isSetEditorOpen = expandedSetExerciseId == ex.id
            val templateSets = splitSetsByExercise[ex.id].orEmpty()
            var rowBounds by remember { mutableStateOf<Rect?>(null) }
            var triggerBounds by remember { mutableStateOf<Rect?>(null) }

            val dismissState = rememberSwipeToDismissBoxState(
                confirmValueChange = { value ->
                    when (value) {
                        SwipeToDismissBoxValue.EndToStart -> {
                            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.LONG_PRESS)
                            onRequestDelete(ex)
                            false
                        }
                        SwipeToDismissBoxValue.StartToEnd -> {
                            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.KEYBOARD_TAP)
                            onDuplicate(ex)
                            false
                        }
                        SwipeToDismissBoxValue.Settled -> false
                    }
                }
            )

            val exLiftScale by animateFloatAsState(
                targetValue = when {
                    isDragging && !reduceMotion -> KinetixTokens.Motion.DRAG_LIFT_SCALE
                    isMenuOpen && !reduceMotion -> 1.015f
                    else -> 1f
                },
                animationSpec = KinetixTokens.Motion.pressSpring(reduceMotion),
                label = "exDragScale"
            )

            SwipeToDismissBox(
                state = dismissState,
                enableDismissFromStartToEnd = true,
                enableDismissFromEndToStart = true,
                backgroundContent = {
                    val direction = dismissState.dismissDirection
                    val isDup = direction == SwipeToDismissBoxValue.StartToEnd
                    val bg = if (isDup) KinetixTokens.Colors.AccentSoft else KinetixTokens.Colors.DestructiveSoft
                    val tint = if (isDup) KinetixTokens.Colors.Accent else KinetixTokens.Colors.Destructive
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(KinetixTokens.Radius.NestedShape)
                            .background(bg)
                            .padding(horizontal = 16.dp),
                        contentAlignment = if (isDup) Alignment.CenterStart else Alignment.CenterEnd
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isDup) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Duplicate exercise",
                                    tint = tint
                                )
                                Text(
                                    text = "Duplicate",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tint
                                )
                            } else {
                                Text(
                                    text = "Delete",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tint
                                )
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Remove exercise",
                                    tint = tint
                                )
                            }
                        }
                    }
                },
                modifier = Modifier
                    .zIndex(if (isDragging || isMenuOpen) 2f else 0f)
                    .graphicsLayer {
                        translationY = if (isDragging) dragOffsetY else 0f
                        scaleX = exLiftScale
                        scaleY = exLiftScale
                        shadowElevation = if (isDragging || isMenuOpen) 18f else 0f
                        shape = KinetixTokens.Radius.NestedShape
                        clip = false
                    }
            ) {
                Surface(
                    shape = KinetixTokens.Radius.NestedShape,
                    color = KinetixTokens.Colors.Surface2,
                    border = BorderStroke(
                        KinetixTokens.Spacing.SeparatorWidth,
                        if (isDragging || isSetEditorOpen || isMenuOpen) KinetixTokens.Colors.Accent else KinetixTokens.Colors.Separator
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { rowBounds = it.boundsInWindow() }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                                        expandedSetExerciseId = if (isSetEditorOpen) null else ex.id
                                    },
                                    onLongClick = {
                                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.LONG_PRESS)
                                        exerciseMenuAnchor = triggerBounds ?: rowBounds
                                        menuOpenExerciseId = ex.id
                                    }
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (!ex.supersetGroupId.isNullOrBlank()) {
                                        StatChip(
                                            text = "SS",
                                            foregroundColor = KinetixTokens.Colors.Accent,
                                            backgroundColor = KinetixTokens.Colors.AccentSoft
                                        )
                                    }
                                    Text(
                                        text = ex.exerciseName,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                        color = KinetixTokens.Colors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                val setsCount = when {
                                    templateSets.isNotEmpty() -> templateSets.size
                                    ex.targetSets > 0 -> ex.targetSets
                                    else -> prescriptionSets
                                }
                                val repsLabel = when {
                                    ex.repMin > 0 && ex.repMax > 0 && ex.repMin == ex.repMax -> "${ex.repMin}"
                                    ex.repMin > 0 && ex.repMax > 0 -> "${ex.repMin}–${ex.repMax}"
                                    else -> prescriptionReps
                                }
                                val restLabel = if (ex.restSeconds > 0) {
                                    val mins = ex.restSeconds / 60
                                    val rem = ex.restSeconds % 60
                                    val formatted = when {
                                        mins >= 2 && rem == 0 -> "${mins}m"
                                        mins >= 2 -> "${mins}m ${rem}s"
                                        else -> "${ex.restSeconds}s"
                                    }
                                    " · $formatted rest"
                                } else ""
                                Text(
                                    text = "${ex.muscleGroup} · $setsCount × $repsLabel$restLabel",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = KinetixTokens.Colors.TextSecondary
                                )
                                if (ex.notes.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = ex.notes,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = KinetixTokens.Colors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            IconButton(
                                onClick = { onInspect(ex) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = "Info for ${ex.exerciseName}",
                                    tint = KinetixTokens.Colors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            AppleEllipsisTrigger(
                                onClick = {
                                    exerciseMenuAnchor = triggerBounds ?: rowBounds
                                    menuOpenExerciseId = ex.id
                                },
                                onBoundsChanged = { triggerBounds = it },
                                contentDescription = "Options for ${ex.exerciseName}",
                                modifier = Modifier.testTag("edit_split_exercise_${ex.id}")
                            )

                            Icon(
                                imageVector = Icons.Outlined.DragHandle,
                                contentDescription = "Drag to reorder ${ex.exerciseName}",
                                tint = KinetixTokens.Colors.TextSecondary,
                                modifier = Modifier
                                    .size(36.dp)
                                    .padding(6.dp)
                                    .pointerInput(ex.id, localList.size) {
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                expandedSetExerciseId = null
                                                draggingId = ex.id
                                                dragOffsetY = 0f
                                                view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.LONG_PRESS)
                                            },
                                            onDragEnd = {
                                                draggingId = null
                                                dragOffsetY = 0f
                                                view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                                                onReordered(localList.map { it.id })
                                            },
                                            onDragCancel = {
                                                draggingId = null
                                                dragOffsetY = 0f
                                                localList = exercises
                                            },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetY += dragAmount
                                                val curIdx = localList.indexOfFirst { it.id == ex.id }
                                                if (curIdx != -1) {
                                                    val stepsMoved = (dragOffsetY / rowHeightPx).toInt()
                                                    if (stepsMoved != 0) {
                                                        val targetIdx = (curIdx + stepsMoved).coerceIn(0, localList.lastIndex)
                                                        if (targetIdx != curIdx) {
                                                            val mutable = localList.toMutableList()
                                                            val item = mutable.removeAt(curIdx)
                                                            mutable.add(targetIdx, item)
                                                            localList = mutable
                                                            dragOffsetY -= stepsMoved * rowHeightPx
                                                            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                                                        }
                                                    }
                                                }
                                            }
                                        )
                                    }
                            )
                        }

                        AnimatedVisibility(visible = isSetEditorOpen) {
                            Column {
                                Spacer(Modifier.height(6.dp))
                                HorizontalDivider(
                                    thickness = KinetixTokens.Spacing.SeparatorWidth,
                                    color = KinetixTokens.Colors.Separator
                                )
                                InlineSplitSetEditor(
                                    splitExercise = ex,
                                    sets = templateSets,
                                    weightUnit = weightUnit,
                                    onAddSet = { onAddSplitSet(ex.id) },
                                    onDuplicateSet = onDuplicateSplitSet,
                                    onUpdateSet = onUpdateSplitSet,
                                    onDeleteSet = onDeleteSplitSet
                                )
                            }
                        }
                    }
                }
            }

            val otherSiblings = exercises.filter { it.id != ex.id }
            val otherDays = allDays.filter { it.id != ex.splitDayId && !it.isRestDay }
            val exerciseGroups = buildList {
                add(
                    AppleContextMenuGroup(
                        listOf(
                            AppleContextMenuItem("Edit", Icons.Outlined.Edit, onClick = { onEdit(ex) }),
                            AppleContextMenuItem("Replace exercise", Icons.Outlined.SwapHoriz, onClick = { onReplace(ex) }),
                            AppleContextMenuItem("Notes", Icons.Outlined.Description, onClick = { notesTargetExercise = ex })
                        )
                    )
                )
                add(
                    AppleContextMenuGroup(
                        buildList {
                            add(
                                AppleContextMenuItem(
                                    label = "Add set",
                                    icon = Icons.Outlined.Add,
                                    onClick = {
                                        onAddSplitSet(ex.id)
                                        expandedSetExerciseId = ex.id
                                    }
                                )
                            )
                            add(
                                AppleContextMenuItem(
                                    label = "Duplicate",
                                    icon = Icons.Outlined.ContentCopy,
                                    onClick = { onDuplicate(ex) }
                                )
                            )
                            if (ex.supersetGroupId != null) {
                                add(
                                    AppleContextMenuItem(
                                        label = "Unlink superset",
                                        icon = Icons.Outlined.LinkOff,
                                        onClick = { onUnlinkSuperset(ex.id) }
                                    )
                                )
                            } else if (otherSiblings.isNotEmpty()) {
                                add(
                                    AppleContextMenuItem(
                                        label = "Superset",
                                        icon = Icons.Outlined.Link,
                                        onClick = { supersetTargetExercise = ex }
                                    )
                                )
                            }
                            if (otherDays.isNotEmpty()) {
                                add(
                                    AppleContextMenuItem(
                                        label = "Move to day",
                                        icon = Icons.AutoMirrored.Outlined.DriveFileMove,
                                        onClick = { moveDayTargetExercise = ex }
                                    )
                                )
                            }
                        }
                    )
                )
                add(
                    AppleContextMenuGroup(
                        listOf(
                            AppleContextMenuItem(
                                label = "Delete",
                                icon = Icons.Outlined.DeleteOutline,
                                isDestructive = true,
                                onClick = { onRequestDelete(ex) }
                            )
                        )
                    )
                )
            }

            AppleContextMenu(
                expanded = isMenuOpen,
                onDismissRequest = { menuOpenExerciseId = null },
                anchorBoundsInWindow = exerciseMenuAnchor,
                groups = exerciseGroups
            )
        }
    }

    notesTargetExercise?.let { target ->
        var notesDraft by remember(target.id) { mutableStateOf(target.notes) }
        AlertDialog(
            onDismissRequest = { notesTargetExercise = null },
            containerColor = KinetixTokens.Colors.Surface,
            title = { Text("Exercise Notes", color = KinetixTokens.Colors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = notesDraft,
                    onValueChange = { notesDraft = it },
                    label = { Text(target.exerciseName) },
                    placeholder = { Text("Cues, tempo, or machine setup") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateNotes(target, notesDraft.trim())
                        notesTargetExercise = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KinetixTokens.Colors.Accent,
                        contentColor = KinetixTokens.Colors.TextPrimary
                    )
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { notesTargetExercise = null }) { Text("Cancel") }
            }
        )
    }

    supersetTargetExercise?.let { target ->
        val candidates = exercises.filter { it.id != target.id }
        AlertDialog(
            onDismissRequest = { supersetTargetExercise = null },
            containerColor = KinetixTokens.Colors.Surface,
            title = { Text("Pair Superset", color = KinetixTokens.Colors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Pair ${target.exerciseName} with:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KinetixTokens.Colors.TextSecondary
                    )
                    candidates.forEach { partner ->
                        Surface(
                            onClick = {
                                onLinkSuperset(target.id, partner.id)
                                supersetTargetExercise = null
                            },
                            shape = KinetixTokens.Radius.NestedShape,
                            color = KinetixTokens.Colors.Surface2,
                            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = partner.exerciseName,
                                style = MaterialTheme.typography.bodyLarge,
                                color = KinetixTokens.Colors.TextPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { supersetTargetExercise = null }) { Text("Cancel") }
            }
        )
    }

    moveDayTargetExercise?.let { target ->
        val destinations = allDays.filter { it.id != target.splitDayId && !it.isRestDay }
        AlertDialog(
            onDismissRequest = { moveDayTargetExercise = null },
            containerColor = KinetixTokens.Colors.Surface,
            title = { Text("Move to Day", color = KinetixTokens.Colors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    destinations.forEach { dest ->
                        Surface(
                            onClick = {
                                onMoveToDay(target, dest.id)
                                moveDayTargetExercise = null
                            },
                            shape = KinetixTokens.Radius.NestedShape,
                            color = KinetixTokens.Colors.Surface2,
                            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = dest.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = KinetixTokens.Colors.TextPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveDayTargetExercise = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveWorkoutFullScreen(
    state: WorkoutUiState,
    bottomClearance: Dp,
    onSelectExercise: (String) -> Unit,
    onUpdateConfig: (String, ExerciseSessionConfig) -> Unit,
    onSaveConfig: (String, ExerciseSessionConfig, Boolean, Boolean) -> Unit,
    onSkipExercise: (String) -> Unit,
    onInspectExercise: (String, String, String, String) -> Unit,
    onLogSet: (
        exerciseId: String,
        exerciseName: String,
        muscleGroup: String,
        muscleHead: String,
        setNumber: Int,
        weightKg: Double,
        reps: Int,
        isAdHoc: Boolean,
        isWarmup: Boolean,
        setType: SetType,
        targetRpe: Double?,
        tempo: String,
        supersetGroupId: String?
    ) -> Unit,
    onUpdateLoggedSet: (WorkoutSetEntity) -> Unit,
    onDeleteSet: (Long) -> Unit,
    onToggleRestPause: () -> Unit,
    onAdjustRestTimer: (Int) -> Unit,
    onStopRestTimer: () -> Unit,
    onStartRestTimer: (Int) -> Unit,
    onOpenPicker: () -> Unit,
    onConfirmMakePermanent: (ExerciseEntity) -> Unit,
    onDismissMakePermanent: () -> Unit,
    onFinishWorkout: () -> Unit,
    onDiscardWorkout: () -> Unit,
    onRefreshMedia: () -> Unit,
    onOpenListenerSettings: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaSeekTo: (Long) -> Unit
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val session = state.activeSession ?: return
    val currentBlock = state.activeBlocks.firstOrNull { it.exerciseId == state.selectedActiveExerciseId }
        ?: state.activeBlocks.firstOrNull()

    val maxDurationSec = com.example.data.repository.WorkoutRepository.AUTO_FINISH_WORKOUT_MINUTES * 60
    var elapsedSec by remember(session.id) {
        mutableIntStateOf(((System.currentTimeMillis() - session.startedAtEpochMs) / 1000L).toInt().coerceIn(0, maxDurationSec))
    }
    LaunchedEffect(session.id) {
        onRefreshMedia()
        while (true) {
            delay(1_000L)
            elapsedSec = ((System.currentTimeMillis() - session.startedAtEpochMs) / 1000L).toInt().coerceIn(0, maxDurationSec)
        }
    }

    var customizingBlockId by remember { mutableStateOf<String?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    BackHandler { showDiscardConfirm = true }

    var topChromeHeightPx by remember { mutableIntStateOf(0) }
    val topChromePadding = with(LocalDensity.current) {
        if (topChromeHeightPx > 0) topChromeHeightPx.toDp() + 12.dp else 156.dp
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KinetixTokens.Colors.Background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(
                    start = KinetixTokens.Spacing.ScreenHorizontal,
                    top = topChromePadding,
                    end = KinetixTokens.Spacing.ScreenHorizontal,
                    bottom = bottomClearance
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            AnimatedVisibility(visible = state.pendingMakePermanentExercise != null) {
                state.pendingMakePermanentExercise?.let { ex ->
                    Card(containerColor = KinetixTokens.Colors.Surface2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Added \"${ex.name}\" for today",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = KinetixTokens.Colors.TextPrimary
                                )
                                Text(
                                    text = "Save it to this split day?",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = KinetixTokens.Colors.TextSecondary
                                )
                            }
                            Row {
                                TextButton(onClick = onDismissMakePermanent) { Text("Today only") }
                                TextButton(
                                    onClick = { onConfirmMakePermanent(ex) },
                                    modifier = Modifier.testTag("make_permanent_btn")
                                ) {
                                    Text("Make Permanent", color = KinetixTokens.Colors.Accent)
                                }
                            }
                        }
                    }
                }
            }

            // Exercise switcher strip + "+ Add" button
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(state.activeBlocks, key = { it.exerciseId }) { block ->
                    val isSelected = currentBlock?.exerciseId == block.exerciseId
                    val doneCount = block.loggedSets.size
                    val target = block.config.targetSets
                    Surface(
                        onClick = {
                            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                            onSelectExercise(block.exerciseId)
                        },
                        shape = KinetixTokens.Radius.PillShape,
                        color = if (isSelected) KinetixTokens.Colors.TextPrimary else KinetixTokens.Colors.Surface,
                        border = BorderStroke(
                            KinetixTokens.Spacing.SeparatorWidth,
                            if (doneCount >= target) KinetixTokens.Colors.Accent else KinetixTokens.Colors.Separator
                        ),
                        modifier = Modifier.height(40.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (doneCount >= target) {
                                Icon(
                                    Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = if (isSelected) KinetixTokens.Colors.Background else KinetixTokens.Colors.Accent,
                                    modifier = Modifier.size(15.dp)
                                )
                            } else if (!block.supersetGroupId.isNullOrBlank()) {
                                Icon(
                                    Icons.Outlined.Link,
                                    contentDescription = null,
                                    tint = if (isSelected) KinetixTokens.Colors.Background else KinetixTokens.Colors.Accent,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = "${block.exerciseName} ($doneCount/$target)",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) KinetixTokens.Colors.Background else KinetixTokens.Colors.TextPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
                item(key = "add_exercise_pill") {
                    Surface(
                        onClick = onOpenPicker,
                        shape = KinetixTokens.Radius.PillShape,
                        color = KinetixTokens.Colors.Surface2,
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("open_exercise_picker_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Outlined.Add,
                                contentDescription = "Add Exercise",
                                tint = KinetixTokens.Colors.Accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Add",
                                style = MaterialTheme.typography.labelLarge,
                                color = KinetixTokens.Colors.Accent
                            )
                        }
                    }
                }
            }

            if (currentBlock == null) {
                Card {
                    EmptyState(
                        icon = Icons.Outlined.FitnessCenter,
                        message = "No exercises in this session yet.",
                        accentColor = KinetixTokens.Colors.Accent,
                        actionLabel = "Add Exercise",
                        onAction = onOpenPicker
                    )
                }
            } else {
                val supersetPartner = currentBlock.supersetGroupId?.let { grp ->
                    state.activeBlocks.firstOrNull {
                        it.supersetGroupId == grp && it.exerciseId != currentBlock.exerciseId
                    }
                }
                FocusedExerciseSessionCard(
                    block = currentBlock,
                    supersetPartner = supersetPartner,
                    weightUnit = state.weightUnit,
                    restTimer = state.restTimer,
                    onJumpToExercise = onSelectExercise,
                    onInspect = {
                        onInspectExercise(
                            currentBlock.exerciseId,
                            currentBlock.exerciseName,
                            currentBlock.muscleGroup,
                            currentBlock.muscleHead
                        )
                    },
                    onOpenCustomize = { customizingBlockId = currentBlock.exerciseId },
                    onUpdateConfig = { updated -> onUpdateConfig(currentBlock.exerciseId, updated) },
                    onSaveConfig = { updated, persist, restartTimer ->
                        onSaveConfig(currentBlock.exerciseId, updated, persist, restartTimer)
                    },
                    onLogSet = { setNumber, weightKg, reps, setType, rpe, tempo ->
                        onLogSet(
                            currentBlock.exerciseId,
                            currentBlock.exerciseName,
                            currentBlock.muscleGroup,
                            currentBlock.muscleHead,
                            setNumber,
                            weightKg,
                            reps,
                            currentBlock.isAdHoc,
                            setType == SetType.WARMUP,
                            setType,
                            rpe,
                            tempo,
                            currentBlock.supersetGroupId
                        )
                    },
                    onUpdateLoggedSet = onUpdateLoggedSet,
                    onDeleteSet = onDeleteSet,
                    onToggleRestPause = onToggleRestPause,
                    onAdjustRestTimer = onAdjustRestTimer,
                    onStopRestTimer = onStopRestTimer,
                    onStartRestTimer = onStartRestTimer
                )
            }
        }

        // Floating Liquid Glass Active-Workout Control Bar & Mini-Player (<= 3 glass layers total)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .onSizeChanged { topChromeHeightPx = it.height }
                .padding(
                    start = KinetixTokens.Spacing.ScreenHorizontal,
                    top = 8.dp,
                    end = KinetixTokens.Spacing.ScreenHorizontal
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassSurface(
                shape = KinetixTokens.Radius.GlassFloatingShape,
                variant = GlassVariant.Neutral,
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = session.splitDayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = KinetixTokens.Colors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val mins = elapsedSec / 60
                        val secs = elapsedSec % 60
                        val activeSets = remember(state.activeBlocks) {
                            state.activeBlocks.flatMap { it.loggedSets }
                        }
                        val liveBurn = remember(session, activeSets, state.profileWeightKg, elapsedSec) {
                            CalorieBurnCalculator.calculateWorkoutBurn(
                                session = session,
                                sets = activeSets,
                                weightKg = state.profileWeightKg,
                                nowEpochMs = session.startedAtEpochMs + (elapsedSec * 1000L)
                            )
                        }
                        Text(
                            text = "%02d:%02d / 150m · ${activeSets.size} sets · ~${liveBurn.totalKcal} kcal".format(mins, secs),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = KinetixTokens.Colors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("active_workout_burn_text")
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showDiscardConfirm = true }) {
                            Text("End", color = KinetixTokens.Colors.Destructive)
                        }
                        PrimaryButton(
                            text = "Finish",
                            onClick = onFinishWorkout,
                            strongHaptic = true,
                            modifier = Modifier.testTag("finish_workout_btn")
                        )
                    }
                }
            }

            MiniMediaPlayerBar(
                mediaState = state.mediaState,
                onPlayPause = onMediaPlayPause,
                onPrevious = onMediaPrevious,
                onNext = onMediaNext,
                onSeekTo = onMediaSeekTo,
                onOpenListenerSettings = onOpenListenerSettings,
                useGlass = true
            )
        }
    }

    customizingBlockId?.let { id ->
        val block = state.activeBlocks.firstOrNull { it.exerciseId == id }
        if (block != null) {
            CustomizeExerciseSheet(
                block = block,
                weightUnit = state.weightUnit,
                onSaveConfig = { updated, persist ->
                    onSaveConfig(block.exerciseId, updated, persist, false)
                },
                onSkipToday = {
                    onSkipExercise(block.exerciseId)
                    customizingBlockId = null
                },
                onDismiss = { customizingBlockId = null }
            )
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            containerColor = KinetixTokens.Colors.Surface,
            title = { Text("End Workout Early?") },
            text = { Text("Finish and save logged sets, or discard this session.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardConfirm = false
                        onFinishWorkout()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KinetixTokens.Colors.Accent,
                        contentColor = KinetixTokens.Colors.TextPrimary
                    )
                ) { Text("Finish & Save") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            showDiscardConfirm = false
                            onDiscardWorkout()
                        }
                    ) { Text("Discard", color = KinetixTokens.Colors.Destructive) }
                    TextButton(onClick = { showDiscardConfirm = false }) { Text("Resume") }
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun FocusedExerciseSessionCard(
    block: ActiveExerciseBlock,
    supersetPartner: ActiveExerciseBlock?,
    weightUnit: WeightUnit,
    restTimer: RestTimerState,
    onJumpToExercise: (String) -> Unit,
    onInspect: () -> Unit,
    onOpenCustomize: () -> Unit,
    onUpdateConfig: (ExerciseSessionConfig) -> Unit,
    onSaveConfig: (ExerciseSessionConfig, Boolean, Boolean) -> Unit,
    onLogSet: (Int, Double, Int, SetType, Double?, String) -> Unit,
    onUpdateLoggedSet: (WorkoutSetEntity) -> Unit,
    onDeleteSet: (Long) -> Unit,
    onToggleRestPause: () -> Unit,
    onAdjustRestTimer: (Int) -> Unit,
    onStopRestTimer: () -> Unit,
    onStartRestTimer: (Int) -> Unit
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val reduceMotion = rememberReduceAnimations()
    var weightKg by remember(block.exerciseId, block.suggestedWeightKg) {
        mutableStateOf(block.suggestedWeightKg)
    }
    var reps by remember(block.exerciseId, block.suggestedReps) {
        mutableIntStateOf(block.suggestedReps)
    }
    var showRpeTempoDialog by remember { mutableStateOf(false) }
    var showRestEditorSheet by remember { mutableStateOf(false) }
    var editingLoggedSet by remember { mutableStateOf<WorkoutSetEntity?>(null) }
    var loggedSetMenuId by remember { mutableStateOf<Long?>(null) }
    var loggedSetAnchorBounds by remember { mutableStateOf<Rect?>(null) }

    val displayStep = remember(block.config.weightStepKg, weightUnit) {
        if (weightUnit == WeightUnit.KG) {
            block.config.weightStepKg
        } else {
            val lbs = weightUnit.toDisplay(block.config.weightStepKg)
            if (lbs < 0.5) 2.5 else lbs
        }
    }

    Card {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = block.exerciseName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = KinetixTokens.Colors.TextPrimary
                )
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatChip(
                        text = block.muscleGroup,
                        foregroundColor = KinetixTokens.Colors.TextPrimary,
                        backgroundColor = KinetixTokens.Colors.Surface2
                    )
                    Text(
                        text = "${block.config.targetSets} sets × ${block.config.repMin}–${block.config.repMax} · ${block.config.restSeconds}s rest",
                        style = MaterialTheme.typography.labelMedium,
                        color = KinetixTokens.Colors.TextSecondary,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }
            Row {
                IconButton(onClick = onInspect) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Exercise details",
                        tint = KinetixTokens.Colors.TextSecondary
                    )
                }
                IconButton(
                    onClick = onOpenCustomize,
                    modifier = Modifier.testTag("customize_exercise_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "Customize exercise",
                        tint = KinetixTokens.Colors.Accent
                    )
                }
            }
        }

        if (supersetPartner != null) {
            Spacer(Modifier.height(8.dp))
            Surface(
                onClick = { onJumpToExercise(supersetPartner.exerciseId) },
                shape = KinetixTokens.Radius.PillShape,
                color = KinetixTokens.Colors.AccentSoft
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.Link, contentDescription = null, tint = KinetixTokens.Colors.Accent, modifier = Modifier.size(15.dp))
                    Text(
                        text = "Superset with ${supersetPartner.exerciseName} · Tap to switch",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = KinetixTokens.Colors.Accent
                    )
                }
            }
        }

        if (block.config.note.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = block.config.note,
                style = MaterialTheme.typography.bodyMedium,
                color = KinetixTokens.Colors.TextSecondary
            )
        }

        if (block.overloadSuggestion != null) {
            Spacer(Modifier.height(10.dp))
            val isBoost = block.overloadSuggestion.shouldIncrease
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(KinetixTokens.Radius.NestedShape)
                    .background(if (isBoost) KinetixTokens.Colors.AccentSoft else KinetixTokens.Colors.Surface2)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.TrendingUp,
                    contentDescription = null,
                    tint = if (isBoost) KinetixTokens.Colors.Accent else KinetixTokens.Colors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = block.overloadSuggestion.reason,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isBoost) KinetixTokens.Colors.Accent else KinetixTokens.Colors.TextSecondary
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        val timerActive = restTimer.isRunning || restTimer.isPaused || restTimer.remainingSeconds > 0
        val timerProgress = if (timerActive && restTimer.totalSeconds > 0) {
            restTimer.remainingSeconds.toFloat() / restTimer.totalSeconds.toFloat()
        } else {
            1f
        }
        Surface(
            shape = KinetixTokens.Radius.NestedShape,
            color = KinetixTokens.Colors.Surface2,
            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RingProgress(
                        progress = timerProgress,
                        color = if (timerActive) KinetixTokens.Colors.Accent else KinetixTokens.Colors.TextTertiary,
                        size = 58.dp,
                        strokeWidth = 6.dp
                    ) {
                        val disp = if (timerActive) restTimer.remainingSeconds else block.config.restSeconds
                        Text(
                            text = "%d:%02d".format(disp / 60, disp % 60),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = KinetixTokens.Colors.TextPrimary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showRestEditorSheet = true }
                            .padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = when {
                                restTimer.isRunning -> "Resting"
                                restTimer.isPaused -> "Timer paused"
                                else -> "Rest timer ready"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = KinetixTokens.Colors.TextPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Set #${block.loggedSets.size + 1} · ${block.config.restSeconds}s preset",
                                style = MaterialTheme.typography.bodyMedium,
                                color = KinetixTokens.Colors.TextSecondary
                            )
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = KinetixTokens.Colors.Accent
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (timerActive) {
                        IconButton(onClick = { onAdjustRestTimer(-15) }) {
                            Text("-15", style = MaterialTheme.typography.labelLarge, color = KinetixTokens.Colors.TextSecondary)
                        }
                        IconButton(onClick = onToggleRestPause) {
                            Icon(
                                imageVector = if (restTimer.isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                                contentDescription = if (restTimer.isPaused) "Resume timer" else "Pause timer",
                                tint = KinetixTokens.Colors.Accent
                            )
                        }
                        IconButton(onClick = { onAdjustRestTimer(15) }) {
                            Text("+15", style = MaterialTheme.typography.labelLarge, color = KinetixTokens.Colors.TextSecondary)
                        }
                        IconButton(onClick = onStopRestTimer) {
                            Icon(Icons.Outlined.SkipNext, contentDescription = "Skip rest", tint = KinetixTokens.Colors.TextSecondary)
                        }
                    } else {
                        IconButton(
                            onClick = { showRestEditorSheet = true },
                            modifier = Modifier.testTag("edit_rest_timer_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit rest duration",
                                tint = KinetixTokens.Colors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        TextButton(onClick = { onStartRestTimer(block.config.restSeconds) }) {
                            Text("Start", color = KinetixTokens.Colors.Accent)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        // Big Weight & Reps Steppers (long-press auto-repeat + tap-to-type)
        val stepDisplayLabel = if (displayStep % 1.0 == 0.0) "${displayStep.toInt()}" else "$displayStep"
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Stepper(
                label = "Weight (±$stepDisplayLabel ${weightUnit.label})",
                valueText = weightUnit.formatValue(weightKg),
                onDecrement = {
                    val nextDisp = (weightUnit.toDisplay(weightKg) - displayStep).coerceAtLeast(0.0)
                    weightKg = weightUnit.toKg(nextDisp)
                },
                onIncrement = {
                    val nextDisp = weightUnit.toDisplay(weightKg) + displayStep
                    weightKg = weightUnit.toKg(nextDisp)
                },
                accentColor = KinetixTokens.Colors.TextPrimary,
                initialRawValueForTyping = weightUnit.formatShort(weightKg),
                keyboardType = KeyboardType.Decimal,
                onDirectValueCommit = { raw ->
                    raw.toDoubleOrNull()?.coerceAtLeast(0.0)?.let { weightKg = weightUnit.toKg(it) }
                },
                modifier = Modifier.weight(1f)
            )
            Stepper(
                label = "Reps",
                valueText = "$reps",
                onDecrement = { reps = (reps - 1).coerceAtLeast(1) },
                onIncrement = { reps += 1 },
                accentColor = KinetixTokens.Colors.Accent,
                initialRawValueForTyping = reps.toString(),
                keyboardType = KeyboardType.Number,
                onDirectValueCommit = { raw ->
                    raw.toIntOrNull()?.coerceIn(1, 200)?.let { reps = it }
                },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))
        // SetType selector + RPE/Tempo pill
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            SetType.entries.forEach { setType ->
                val selected = block.config.nextSetType == setType
                FilterChip(
                    selected = selected,
                    onClick = {
                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                        onUpdateConfig(
                            block.config.copy(
                                nextSetType = setType,
                                isWarmupNext = setType == SetType.WARMUP
                            )
                        )
                    },
                    label = { Text(setType.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = KinetixTokens.Colors.AccentSoft,
                        selectedLabelColor = KinetixTokens.Colors.Accent
                    )
                )
            }
            val rpeTag = when {
                block.config.nextRpe != null && block.config.nextTempo.isNotBlank() ->
                    "RPE ${block.config.nextRpe} · ${block.config.nextTempo}"
                block.config.nextRpe != null -> "RPE ${block.config.nextRpe}"
                block.config.nextTempo.isNotBlank() -> block.config.nextTempo
                else -> "RPE / Tempo"
            }
            FilterChip(
                selected = block.config.nextRpe != null || block.config.nextTempo.isNotBlank(),
                onClick = { showRpeTempoDialog = true },
                label = { Text(rpeTag) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = KinetixTokens.Colors.Surface2,
                    selectedLabelColor = KinetixTokens.Colors.TextPrimary
                )
            )
        }

        Spacer(Modifier.height(10.dp))
        PrimaryButton(
            text = "Complete set",
            icon = Icons.Outlined.Check,
            onClick = {
                onLogSet(
                    block.loggedSets.size + 1,
                    weightKg,
                    reps,
                    block.config.nextSetType,
                    block.config.nextRpe,
                    block.config.nextTempo
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("log_set_${block.exerciseId}")
        )

        if (block.loggedSets.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(
                thickness = KinetixTokens.Spacing.SeparatorWidth,
                color = KinetixTokens.Colors.Separator
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                block.loggedSets.forEach { set ->
                    val sType = runCatching { SetType.valueOf(set.setType) }
                        .getOrDefault(if (set.isWarmup) SetType.WARMUP else SetType.WORKING)
                    val metaParts = buildList {
                        set.targetRpe?.let { add("RPE $it") }
                        if (set.tempo.isNotBlank()) add(set.tempo)
                    }
                    val isSetMenuOpen = loggedSetMenuId == set.id
                    val setLiftScale by animateFloatAsState(
                        targetValue = if (isSetMenuOpen && !reduceMotion) 1.015f else 1f,
                        animationSpec = KinetixTokens.Motion.pressSpring(reduceMotion),
                        label = "loggedSetLift"
                    )
                    var rowBounds by remember { mutableStateOf<Rect?>(null) }
                    var triggerBounds by remember { mutableStateOf<Rect?>(null) }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = setLiftScale
                                scaleY = setLiftScale
                            }
                            .onGloballyPositioned { rowBounds = it.boundsInWindow() }
                            .clip(RoundedCornerShape(10.dp))
                            .background(KinetixTokens.Colors.Surface2)
                            .combinedClickable(
                                onClick = { editingLoggedSet = set },
                                onLongClick = {
                                    view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.LONG_PRESS)
                                    loggedSetAnchorBounds = triggerBounds ?: rowBounds
                                    loggedSetMenuId = set.id
                                }
                            )
                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (sType == SetType.WORKING) "Set ${set.setNumber}" else "${sType.label} #${set.setNumber}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (sType == SetType.WARMUP) KinetixTokens.Colors.TextSecondary else KinetixTokens.Colors.Accent
                                )
                                Text(
                                    text = "${weightUnit.formatValue(set.weightKg)} × ${set.reps} reps",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = KinetixTokens.Colors.TextPrimary
                                )
                            }
                            if (metaParts.isNotEmpty()) {
                                Text(
                                    text = metaParts.joinToString(" · "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = KinetixTokens.Colors.TextSecondary
                                )
                            }
                        }
                        AppleEllipsisTrigger(
                            onClick = {
                                loggedSetAnchorBounds = triggerBounds ?: rowBounds
                                loggedSetMenuId = set.id
                            },
                            onBoundsChanged = { triggerBounds = it },
                            contentDescription = "Options for Set ${set.setNumber}",
                            modifier = Modifier.testTag("logged_set_menu_${set.id}")
                        )
                    }

                    AppleContextMenu(
                        expanded = isSetMenuOpen,
                        onDismissRequest = { loggedSetMenuId = null },
                        anchorBoundsInWindow = loggedSetAnchorBounds,
                        groups = listOf(
                            AppleContextMenuGroup(
                                listOf(
                                    AppleContextMenuItem(
                                        label = "Edit set",
                                        icon = Icons.Outlined.Edit,
                                        onClick = { editingLoggedSet = set }
                                    )
                                )
                            ),
                            AppleContextMenuGroup(
                                listOf(
                                    AppleContextMenuItem(
                                        label = "Duplicate set",
                                        icon = Icons.Outlined.ContentCopy,
                                        onClick = {
                                            onLogSet(
                                                block.loggedSets.size + 1,
                                                set.weightKg,
                                                set.reps,
                                                sType,
                                                set.targetRpe,
                                                set.tempo
                                            )
                                        }
                                    )
                                )
                            ),
                            AppleContextMenuGroup(
                                listOf(
                                    AppleContextMenuItem(
                                        label = "Delete set",
                                        icon = Icons.Outlined.DeleteOutline,
                                        isDestructive = true,
                                        onClick = { onDeleteSet(set.id) }
                                    )
                                )
                            )
                        )
                    )
                }
            }
        }
    }

    if (showRpeTempoDialog) {
        var rpeText by remember(showRpeTempoDialog) { mutableStateOf(block.config.nextRpe?.toString() ?: "") }
        var tempoText by remember(showRpeTempoDialog) { mutableStateOf(block.config.nextTempo) }
        AlertDialog(
            onDismissRequest = { showRpeTempoDialog = false },
            containerColor = KinetixTokens.Colors.Surface,
            title = { Text("Next Set RPE & Tempo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rpeText,
                        onValueChange = { rpeText = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
                        label = { Text("RPE (1–10, optional)") },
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
                        onUpdateConfig(
                            block.config.copy(
                                nextRpe = rpeText.toDoubleOrNull()?.coerceIn(1.0, 10.0),
                                nextTempo = tempoText.trim()
                            )
                        )
                        showRpeTempoDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KinetixTokens.Colors.Accent,
                        contentColor = KinetixTokens.Colors.TextPrimary
                    )
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRpeTempoDialog = false }) { Text("Cancel") }
            }
        )
    }

    editingLoggedSet?.let { target ->
        var editWeightText by remember(target.id) { mutableStateOf(weightUnit.formatShort(target.weightKg)) }
        var editRepsText by remember(target.id) { mutableStateOf(target.reps.toString()) }
        var editRpeText by remember(target.id) { mutableStateOf(target.targetRpe?.toString() ?: "") }
        var editTempoText by remember(target.id) { mutableStateOf(target.tempo) }
        var editType by remember(target.id) {
            mutableStateOf(
                runCatching { SetType.valueOf(target.setType) }
                    .getOrDefault(if (target.isWarmup) SetType.WARMUP else SetType.WORKING)
            )
        }
        AlertDialog(
            onDismissRequest = { editingLoggedSet = null },
            containerColor = KinetixTokens.Colors.Surface,
            title = { Text("Edit Set #${target.setNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editWeightText,
                            onValueChange = { editWeightText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Weight (${weightUnit.label})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editRepsText,
                            onValueChange = { editRepsText = it.filter { c -> c.isDigit() } },
                            label = { Text("Reps") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SetType.entries.forEach { t ->
                            FilterChip(
                                selected = editType == t,
                                onClick = { editType = t },
                                label = { Text(t.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = KinetixTokens.Colors.AccentSoft,
                                    selectedLabelColor = KinetixTokens.Colors.Accent
                                )
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editRpeText,
                            onValueChange = { editRpeText = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
                            label = { Text("RPE") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editTempoText,
                            onValueChange = { editTempoText = it.take(12) },
                            label = { Text("Tempo") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val dispW = editWeightText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: weightUnit.toDisplay(target.weightKg)
                        val r = editRepsText.toIntOrNull()?.coerceIn(1, 200) ?: target.reps
                        val isWarm = editType == SetType.WARMUP
                        onUpdateLoggedSet(
                            target.copy(
                                weightKg = weightUnit.toKg(dispW),
                                reps = r,
                                isWarmup = isWarm,
                                isHardSet = !isWarm,
                                setType = editType.name,
                                targetRpe = editRpeText.toDoubleOrNull()?.coerceIn(1.0, 10.0),
                                tempo = editTempoText.trim()
                            )
                        )
                        editingLoggedSet = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KinetixTokens.Colors.Accent,
                        contentColor = KinetixTokens.Colors.TextPrimary
                    )
                ) { Text("Update") }
            },
            dismissButton = {
                TextButton(onClick = { editingLoggedSet = null }) { Text("Cancel") }
            }
        )
    }
    if (showRestEditorSheet) {
        var customRest by remember(block.exerciseId, showRestEditorSheet) {
            mutableIntStateOf(block.config.restSeconds.coerceIn(5, 600))
        }
        var persistDefault by remember(block.exerciseId, showRestEditorSheet) { mutableStateOf(true) }
        val isTimerCurrentlyActive = restTimer.isRunning || restTimer.isPaused || restTimer.remainingSeconds > 0
        BottomSheet(
            title = "Customize Rest Timer",
            subtitle = block.exerciseName,
            onDismiss = { showRestEditorSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Stepper(
                    label = "Rest Duration (sec)",
                    valueText = "${customRest}s",
                    onDecrement = { customRest = (customRest - 5).coerceAtLeast(5) },
                    onIncrement = { customRest = (customRest + 5).coerceAtMost(600) },
                    decrementEnabled = customRest > 5,
                    incrementEnabled = customRest < 600,
                    accentColor = KinetixTokens.Colors.Accent,
                    initialRawValueForTyping = customRest.toString(),
                    onDirectValueCommit = { raw ->
                        raw.toIntOrNull()?.let { customRest = it.coerceIn(5, 600) }
                    },
                    decrementTestTag = "rest_editor_dec",
                    incrementTestTag = "rest_editor_inc",
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(30, 45, 60, 75, 90, 120, 150, 180).forEach { presetSec ->
                        FilterChip(
                            selected = customRest == presetSec,
                            onClick = { customRest = presetSec },
                            label = { Text("${presetSec}s") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KinetixTokens.Colors.AccentSoft,
                                selectedLabelColor = KinetixTokens.Colors.Accent
                            )
                        )
                    }
                }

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
                            text = "Save as default for this exercise",
                            style = MaterialTheme.typography.bodyLarge,
                            color = KinetixTokens.Colors.TextPrimary
                        )
                        Text(
                            text = "Automatically remembered for future workouts",
                            style = MaterialTheme.typography.bodyMedium,
                            color = KinetixTokens.Colors.TextSecondary
                        )
                    }
                    Switch(
                        checked = persistDefault,
                        onCheckedChange = { persistDefault = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = KinetixTokens.Colors.TextPrimary,
                            checkedTrackColor = KinetixTokens.Colors.Accent,
                            uncheckedThumbColor = KinetixTokens.Colors.TextSecondary,
                            uncheckedTrackColor = KinetixTokens.Colors.Surface,
                            uncheckedBorderColor = KinetixTokens.Colors.Separator
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isTimerCurrentlyActive) {
                        OutlinedButton(
                            onClick = {
                                onSaveConfig(block.config.copy(restSeconds = customRest), persistDefault, false)
                                showRestEditorSheet = false
                            },
                            shape = KinetixTokens.Radius.ControlShape,
                            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Save Only", color = KinetixTokens.Colors.TextPrimary)
                        }
                    }
                    PrimaryButton(
                        text = if (isTimerCurrentlyActive) "Apply Now (${customRest}s)" else "Save Rest (${customRest}s)",
                        onClick = {
                            onSaveConfig(
                                block.config.copy(restSeconds = customRest),
                                persistDefault,
                                isTimerCurrentlyActive
                            )
                            showRestEditorSheet = false
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_rest_timer_btn")
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomizeExerciseSheet(
    block: ActiveExerciseBlock,
    weightUnit: WeightUnit,
    onSaveConfig: (ExerciseSessionConfig, Boolean) -> Unit,
    onSkipToday: () -> Unit,
    onDismiss: () -> Unit
) {
    var cfg by remember(block.exerciseId) { mutableStateOf(block.config) }
    var persistAsDefault by remember(block.exerciseId) { mutableStateOf(true) }
    val stepDisplayOptions = remember(weightUnit) {
        if (weightUnit == WeightUnit.KG) listOf(0.5, 1.25, 2.5, 5.0)
        else listOf(1.0, 2.5, 5.0, 10.0)
    }
    val selectedDisplayStep = remember(cfg.weightStepKg, stepDisplayOptions, weightUnit) {
        val currentDisp = if (weightUnit == WeightUnit.KG) cfg.weightStepKg else weightUnit.toDisplay(cfg.weightStepKg)
        stepDisplayOptions.minByOrNull { abs(it - currentDisp) } ?: stepDisplayOptions[2]
    }

    BottomSheet(
        title = "Customize Exercise",
        subtitle = block.exerciseName,
        largeDetent = true,
        headerAction = {
            TextButton(
                onClick = {
                    onSaveConfig(cfg, persistAsDefault)
                    onDismiss()
                }
            ) {
                Text("Done", color = KinetixTokens.Colors.Accent)
            }
        },
        onDismiss = {
            onSaveConfig(cfg, persistAsDefault)
            onDismiss()
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stepper(
                    label = "Target Sets",
                    valueText = "${cfg.targetSets}",
                    onDecrement = { cfg = cfg.copy(targetSets = (cfg.targetSets - 1).coerceAtLeast(1)) },
                    onIncrement = { cfg = cfg.copy(targetSets = (cfg.targetSets + 1).coerceAtMost(12)) },
                    modifier = Modifier.weight(1f)
                )
                Stepper(
                    label = "Rest (sec)",
                    valueText = "${cfg.restSeconds}s",
                    onDecrement = { cfg = cfg.copy(restSeconds = (cfg.restSeconds - 5).coerceAtLeast(5)) },
                    onIncrement = { cfg = cfg.copy(restSeconds = (cfg.restSeconds + 5).coerceAtMost(600)) },
                    decrementEnabled = cfg.restSeconds > 5,
                    incrementEnabled = cfg.restSeconds < 600,
                    accentColor = KinetixTokens.Colors.Accent,
                    initialRawValueForTyping = cfg.restSeconds.toString(),
                    onDirectValueCommit = { raw ->
                        raw.toIntOrNull()?.let { cfg = cfg.copy(restSeconds = it.coerceIn(5, 600)) }
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(30, 45, 60, 75, 90, 120, 150, 180).forEach { sec ->
                    FilterChip(
                        selected = cfg.restSeconds == sec,
                        onClick = { cfg = cfg.copy(restSeconds = sec) },
                        label = { Text("${sec}s") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = KinetixTokens.Colors.AccentSoft,
                            selectedLabelColor = KinetixTokens.Colors.Accent
                        )
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stepper(
                    label = "Min Reps",
                    valueText = "${cfg.repMin}",
                    onDecrement = { cfg = cfg.copy(repMin = (cfg.repMin - 1).coerceAtLeast(1)) },
                    onIncrement = {
                        val next = (cfg.repMin + 1).coerceAtMost(cfg.repMax)
                        cfg = cfg.copy(repMin = next)
                    },
                    modifier = Modifier.weight(1f)
                )
                Stepper(
                    label = "Max Reps",
                    valueText = "${cfg.repMax}",
                    onDecrement = {
                        val next = (cfg.repMax - 1).coerceAtLeast(cfg.repMin)
                        cfg = cfg.copy(repMax = next)
                    },
                    onIncrement = { cfg = cfg.copy(repMax = (cfg.repMax + 1).coerceAtMost(40)) },
                    modifier = Modifier.weight(1f)
                )
            }

            Column {
                Text(
                    text = "Weight Step Increment",
                    style = MaterialTheme.typography.labelLarge,
                    color = KinetixTokens.Colors.TextSecondary
                )
                Spacer(Modifier.height(6.dp))
                SegmentedControl(
                    options = stepDisplayOptions,
                    selected = selectedDisplayStep,
                    labelFor = { "${if (it % 1.0 == 0.0) it.toInt() else it} ${weightUnit.label}" },
                    onSelect = { disp ->
                        val stepKg = if (weightUnit == WeightUnit.KG) disp else weightUnit.toKg(disp)
                        cfg = cfg.copy(weightStepKg = stepKg)
                    }
                )
            }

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
                        text = "Auto-start rest timer",
                        style = MaterialTheme.typography.bodyLarge,
                        color = KinetixTokens.Colors.TextPrimary
                    )
                    Text(
                        text = "Automatically begin ${cfg.restSeconds}s countdown after completing a set",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KinetixTokens.Colors.TextSecondary
                    )
                }
                Switch(
                    checked = cfg.autoStartRest,
                    onCheckedChange = { cfg = cfg.copy(autoStartRest = it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = KinetixTokens.Colors.TextPrimary,
                        checkedTrackColor = KinetixTokens.Colors.Accent,
                        uncheckedThumbColor = KinetixTokens.Colors.TextSecondary,
                        uncheckedTrackColor = KinetixTokens.Colors.Surface,
                        uncheckedBorderColor = KinetixTokens.Colors.Separator
                    )
                )
            }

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
                        text = "Save as default for future workouts",
                        style = MaterialTheme.typography.bodyLarge,
                        color = KinetixTokens.Colors.TextPrimary
                    )
                    Text(
                        text = "Remember sets, reps, rest time, and cues in your split",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KinetixTokens.Colors.TextSecondary
                    )
                }
                Switch(
                    checked = persistAsDefault,
                    onCheckedChange = { persistAsDefault = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = KinetixTokens.Colors.TextPrimary,
                        checkedTrackColor = KinetixTokens.Colors.Accent,
                        uncheckedThumbColor = KinetixTokens.Colors.TextSecondary,
                        uncheckedTrackColor = KinetixTokens.Colors.Surface,
                        uncheckedBorderColor = KinetixTokens.Colors.Separator
                    )
                )
            }

            OutlinedTextField(
                value = cfg.note,
                onValueChange = { cfg = cfg.copy(note = it.take(80)) },
                label = { Text("Session cue or note (optional)") },
                placeholder = { Text("e.g. 2s pause on chest, tempo 3-1-1") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedButton(
                onClick = onSkipToday,
                shape = KinetixTokens.Radius.ControlShape,
                border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Skip Exercise Today", color = KinetixTokens.Colors.Destructive)
            }
        }
    }
}
