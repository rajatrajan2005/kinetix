package com.example

import android.content.Context
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.di.AppContainer
import com.example.steps.widget.StepsWidgetUpdater
import com.example.water.widget.WaterWidgetUpdater
import com.example.ui.components.GlassSurface
import com.example.ui.components.GlassVariant
import com.example.ui.components.applePressScale
import com.example.ui.navigation.KinetixRoute
import com.example.ui.screens.GoalProfilesSheet
import com.example.ui.screens.GoalSwitchDiffDialog
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.NutritionScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.screens.WorkoutScreen
import com.example.ui.theme.AppleRingColor
import com.example.ui.theme.KinetixTheme
import com.example.ui.theme.KinetixTokens
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.LocalReduceMotionOverride
import com.example.ui.theme.LocalReduceTransparency
import com.example.ui.theme.LocalRingColors
import com.example.ui.theme.RingColorConfig
import com.example.ui.theme.performKinetixHaptic
import com.example.ui.theme.rememberReduceAnimations
import com.example.ui.theme.rememberReduceTransparency
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.NutritionViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.WorkoutViewModel
import com.example.workout.AutoFinishWorkoutWorker

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            KinetixTheme {
                KinetixRoot()
            }
        }
    }
}

private data class NavItem(
    val route: KinetixRoute,
    val label: String,
    val icon: ImageVector,
    val activeAccent: Color,
    val tag: String
)

private val NAV_ITEMS = listOf(
    NavItem(KinetixRoute.Today, "Today", Icons.Outlined.Home, KinetixTokens.Colors.Accent, "nav_today"),
    NavItem(KinetixRoute.Workout, "Workout", Icons.Outlined.FitnessCenter, KinetixTokens.Colors.Accent, "nav_workout"),
    NavItem(KinetixRoute.Nutrition, "Nutrition", Icons.Outlined.Restaurant, KinetixTokens.Colors.Accent, "nav_nutrition"),
    NavItem(KinetixRoute.Insights, "Insights", Icons.Outlined.Insights, KinetixTokens.Colors.Accent, "nav_insights"),
    NavItem(KinetixRoute.Settings, "Profile", Icons.Outlined.Person, KinetixTokens.Colors.Accent, "nav_settings")
)

private fun tabIndexFor(route: KinetixRoute): Int {
    return NAV_ITEMS.indexOfFirst { it.route == route }.coerceAtLeast(0)
}

private val KinetixRouteSaver: Saver<KinetixRoute, Int> = Saver(
    save = { tabIndexFor(it) },
    restore = { idx -> NAV_ITEMS.getOrElse(idx) { NAV_ITEMS.first() }.route }
)

@Composable
private fun KinetixRoot() {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val container = AppContainer.get(context)

    val dashboardVm: DashboardViewModel = viewModel(
        factory = DashboardViewModel.Factory(
            userProfileRepository = container.userProfileRepository,
            nutritionRepository = container.nutritionRepository,
            waterRepository = container.waterRepository,
            stepRepository = container.stepRepository,
            workoutRepository = container.workoutRepository,
            progressAndCycleRepository = container.progressAndCycleRepository,
            stepSensorManager = container.stepSensorManager,
            waterAlarmScheduler = container.waterAlarmScheduler
        )
    )
    val workoutVm: WorkoutViewModel = viewModel(
        factory = WorkoutViewModel.Factory(
            workoutRepository = container.workoutRepository,
            userProfileRepository = container.userProfileRepository,
            mediaControlRepository = container.mediaControlRepository,
            workoutCoach = container.workoutCoach,
            onScheduleAutoFinish = { startedAt ->
                AutoFinishWorkoutWorker.scheduleForSession(context, startedAt)
            },
            onCancelAutoFinish = {
                AutoFinishWorkoutWorker.cancel(context)
            }
        )
    )
    val nutritionVm: NutritionViewModel = viewModel(
        factory = NutritionViewModel.Factory(
            nutritionRepository = container.nutritionRepository,
            mealEstimator = container.mealEstimator,
            mealPlanner = container.mealPlanner,
            dietOptimizerAi = container.dietOptimizerAi
        )
    )
    val settingsVm: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            userProfileRepository = container.userProfileRepository,
            waterRepository = container.waterRepository,
            progressAndCycleRepository = container.progressAndCycleRepository
        )
    )

    var canExactAlarm by remember { mutableStateOf(container.waterAlarmScheduler.canScheduleExactAlarms()) }
    var hasMediaListener by remember { mutableStateOf(container.mediaControlRepository.isAccessGranted()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    canExactAlarm = container.waterAlarmScheduler.canScheduleExactAlarms()
                    hasMediaListener = container.mediaControlRepository.isAccessGranted()
                    workoutVm.checkAutoFinishWorkout()
                }
                Lifecycle.Event.ON_STOP -> {
                    WaterWidgetUpdater.pushUpdateAsync(context)
                    StepsWidgetUpdater.pushUpdateAsync(context)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val profileState by settingsVm.profileState.collectAsStateWithLifecycle()
    val hapticsEnabled = profileState.hapticsEnabled == 1
    val reduceMotionOverride = profileState.reduceMotionEnabled == 1
    val uiPrefs = remember(context) {
        context.getSharedPreferences("kinetix_ui_prefs", Context.MODE_PRIVATE)
    }
    var reduceTransparencyPref by remember {
        mutableStateOf(uiPrefs.getBoolean("reduce_transparency", false))
    }
    var stepsReminderEnabledPref by remember {
        mutableStateOf(container.stepsReminderScheduler.isReminderEnabled())
    }
    var stepsReminderMinutesPref by remember {
        mutableStateOf(container.stepsReminderScheduler.getReminderMinutesOfDay())
    }
    var ringColorsPref by remember {
        mutableStateOf(
            RingColorConfig(
                calories = runCatching {
                    AppleRingColor.valueOf(
                        uiPrefs.getString("ring_color_calories", AppleRingColor.RED.name)
                            ?: AppleRingColor.RED.name
                    )
                }.getOrDefault(AppleRingColor.RED),
                protein = runCatching {
                    AppleRingColor.valueOf(
                        uiPrefs.getString("ring_color_protein", AppleRingColor.GREEN.name)
                            ?: AppleRingColor.GREEN.name
                    )
                }.getOrDefault(AppleRingColor.GREEN),
                steps = runCatching {
                    AppleRingColor.valueOf(
                        uiPrefs.getString("ring_color_steps", AppleRingColor.EMERALD.name)
                            ?: AppleRingColor.EMERALD.name
                    )
                }.getOrDefault(AppleRingColor.EMERALD),
                water = runCatching {
                    AppleRingColor.valueOf(
                        uiPrefs.getString("ring_color_water", AppleRingColor.CYAN.name)
                            ?: AppleRingColor.CYAN.name
                    )
                }.getOrDefault(AppleRingColor.CYAN)
            )
        )
    }

    CompositionLocalProvider(
        LocalHapticsEnabled provides hapticsEnabled,
        LocalReduceMotionOverride provides reduceMotionOverride,
        LocalReduceTransparency provides reduceTransparencyPref,
        LocalRingColors provides ringColorsPref
    ) {
        val reduceMotion = rememberReduceAnimations()
        val onboardingDone = profileState.hasCompletedOnboarding != 0

        if (!onboardingDone) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = KinetixTokens.Colors.Background,
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding)) {
                    OnboardingScreen(onComplete = dashboardVm::completeOnboarding)
                }
            }
            return@CompositionLocalProvider
        }

        val workoutState by workoutVm.uiState.collectAsStateWithLifecycle()
        var showGoalProfilesSheet by remember { mutableStateOf(false) }

        var currentRoute by rememberSaveable(stateSaver = KinetixRouteSaver) {
            mutableStateOf<KinetixRoute>(KinetixRoute.Today)
        }
        val tabBackStack = remember { mutableStateListOf<KinetixRoute>() }
        val saveableStateHolder = rememberSaveableStateHolder()

        val navigateTab: (KinetixRoute) -> Unit = remember(hapticsEnabled) {
            { target ->
                if (target != currentRoute) {
                    view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                    if (target == KinetixRoute.Today) {
                        tabBackStack.clear()
                    } else {
                        tabBackStack.remove(target)
                        tabBackStack.add(currentRoute)
                    }
                    currentRoute = target
                }
            }
        }

        val navigateBack: () -> Unit = remember {
            {
                currentRoute = if (tabBackStack.isNotEmpty()) {
                    tabBackStack.removeAt(tabBackStack.lastIndex)
                } else {
                    KinetixRoute.Today
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(KinetixTokens.Colors.Background)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Box(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                    ) {
                        if (useRail) {
                            NavigationRail(containerColor = KinetixTokens.Colors.Surface) {
                                NAV_ITEMS.forEach { item ->
                                    val selected = currentRoute == item.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTab(item.route) },
                                        icon = {
                                            Icon(
                                                imageVector = item.icon,
                                                contentDescription = item.label,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        },
                                        label = { Text(item.label) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = item.activeAccent,
                                            selectedTextColor = item.activeAccent,
                                            indicatorColor = Color.Transparent,
                                            unselectedIconColor = KinetixTokens.Colors.TextSecondary,
                                            unselectedTextColor = KinetixTokens.Colors.TextSecondary
                                        ),
                                        modifier = Modifier.testTag(item.tag)
                                    )
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = currentRoute,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                            transitionSpec = {
                                if (reduceMotion) {
                                    fadeIn(KinetixTokens.Motion.tabFadeTween(true)) togetherWith
                                        fadeOut(KinetixTokens.Motion.tabFadeTween(true))
                                } else {
                                    val direction = if (tabIndexFor(targetState) >= tabIndexFor(initialState)) 1 else -1
                                    val enter = fadeIn(
                                        animationSpec = KinetixTokens.Motion.tabFadeTween(false)
                                    ) + slideInHorizontally(
                                        animationSpec = KinetixTokens.Motion.screenPushTween(false),
                                        initialOffsetX = { width -> (width / 14) * direction }
                                    )
                                    val exit = fadeOut(
                                        animationSpec = KinetixTokens.Motion.tabFadeTween(false)
                                    ) + slideOutHorizontally(
                                        animationSpec = KinetixTokens.Motion.screenPushTween(false),
                                        targetOffsetX = { width -> -(width / 20) * direction }
                                    )
                                    enter togetherWith exit
                                }
                            },
                            contentKey = { route -> tabIndexFor(route) },
                            label = "kinetix_tab_transition"
                        ) { route ->
                            Box(modifier = Modifier.fillMaxSize()) {
                                saveableStateHolder.SaveableStateProvider(key = tabIndexFor(route)) {
                                    when (route) {
                                        KinetixRoute.Today -> {
                                            val todayState by dashboardVm.uiState.collectAsStateWithLifecycle()
                                            TodayScreen(
                                                state = todayState,
                                                onLogWater = dashboardVm::logWater,
                                                onMarkWakeUpNow = dashboardVm::markWakeUpNow,
                                                onSetWakeTime = dashboardVm::setWakeTime,
                                                onSetSleepSchedule = dashboardVm::setSleepSchedule,
                                                onRequestExactAlarmSettings = {
                                                    context.startActivity(container.waterAlarmScheduler.buildExactAlarmPermissionIntent())
                                                },
                                                onStartStepListener = dashboardVm::startForegroundStepListener,
                                                onRefreshPermissions = dashboardVm::refreshPermissionsState,
                                                onEditCaloriesGoal = { kcal ->
                                                    settingsVm.updateProfile(customKcalTarget = kcal)
                                                },
                                                onEditProteinGoal = { grams ->
                                                    settingsVm.updateProfile(customProteinTargetG = grams)
                                                },
                                                onEditStepGoal = { steps ->
                                                    settingsVm.updateProfile(stepGoal = steps)
                                                },
                                                onEditWaterGoal = { mlPerKg ->
                                                    settingsVm.updateProfile(waterMlPerKg = mlPerKg)
                                                },
                                                onNavigateToWorkout = { navigateTab(KinetixRoute.Workout) },
                                                onNavigateToNutrition = { navigateTab(KinetixRoute.Nutrition) },
                                                onNavigateToInsights = { navigateTab(KinetixRoute.Insights) },
                                                onNavigateToProfile = { navigateTab(KinetixRoute.Settings) }
                                            )
                                        }

                                        KinetixRoute.Workout -> {
                                            BackHandler(onBack = navigateBack)
                                            WorkoutScreen(
                                                state = workoutState,
                                                onRefreshMedia = workoutVm::refreshMediaBinding,
                                                onOpenListenerSettings = {
                                                    context.startActivity(container.mediaControlRepository.buildNotificationListenerSettingsIntent())
                                                },
                                                onMediaPlayPause = workoutVm::mediaPlayPause,
                                                onMediaPrevious = workoutVm::mediaPrevious,
                                                onMediaNext = workoutVm::mediaNext,
                                                onMediaSeekTo = workoutVm::mediaSeekTo,
                                                onStartWorkout = workoutVm::startWorkout,
                                                onFinishWorkout = workoutVm::finishWorkout,
                                                onDiscardWorkout = workoutVm::discardWorkout,
                                                onSelectActiveExercise = workoutVm::selectActiveExercise,
                                                onUpdateExerciseConfig = workoutVm::updateExerciseSessionConfig,
                                                onSaveExerciseConfig = workoutVm::saveExerciseSessionConfig,
                                                onSkipActiveExercise = workoutVm::skipExerciseForToday,
                                                onInspectExercise = workoutVm::inspectExerciseById,
                                                onDismissExerciseInspect = workoutVm::dismissExerciseInspection,
                                                onLogSet = workoutVm::logSet,
                                                onUpdateLoggedSet = workoutVm::updateLoggedSet,
                                                onDeleteSet = workoutVm::deleteSet,
                                                onToggleRestPause = workoutVm::toggleRestTimerPause,
                                                onAdjustRestTimer = workoutVm::adjustRestTimer,
                                                onStopRestTimer = workoutVm::stopRestTimer,
                                                onStartRestTimer = workoutVm::startRestTimer,
                                                onSelectMuscleFilter = workoutVm::selectMuscleFilter,
                                                onSelectHeadFilter = workoutVm::selectHeadFilter,
                                                onPickerQueryChange = workoutVm::updatePickerQuery,
                                                onAddAdHocExercise = workoutVm::addAdHocExerciseToToday,
                                                onConfirmMakePermanent = workoutVm::confirmMakePermanent,
                                                onDismissMakePermanent = workoutVm::dismissMakePermanent,
                                                onAddSplitDay = workoutVm::addSplitDay,
                                                onAddRestDay = workoutVm::addRestDay,
                                                onUpdateSplitDay = workoutVm::updateSplitDay,
                                                onDuplicateSplitDay = workoutVm::duplicateSplitDay,
                                                onReorderSplitDays = workoutVm::reorderSplitDays,
                                                onDeleteSplitDay = workoutVm::deleteSplitDay,
                                                onReorderSplitExercises = workoutVm::reorderSplitExercises,
                                                onRemoveSplitExercise = workoutVm::removeExerciseFromSplit,
                                                onAddExerciseToSplitDay = workoutVm::addExerciseToSplitDay,
                                                onDuplicateSplitExercise = workoutVm::duplicateSplitExercise,
                                                onReplaceSplitExercise = workoutVm::replaceSplitExercise,
                                                onMoveSplitExerciseToDay = workoutVm::moveSplitExerciseToDay,
                                                onUpdateSplitExerciseDetails = workoutVm::updateSplitExerciseDetails,
                                                onLinkSuperset = workoutVm::linkExercisesAsSuperset,
                                                onUnlinkSuperset = workoutVm::unlinkSuperset,
                                                onAddSplitSet = { id -> workoutVm.addSplitSet(id) },
                                                onDuplicateSplitSet = workoutVm::duplicateSplitSet,
                                                onUpdateSplitSet = workoutVm::updateSplitSet,
                                                onDeleteSplitSet = workoutVm::deleteSplitSet,
                                                onCreateCustomExercise = workoutVm::createCustomExercise,
                                                onSaveExerciseOverride = workoutVm::saveExerciseOverride,
                                                onResetExerciseOverride = workoutVm::resetExerciseOverride,
                                                onOpenGoalProfiles = { showGoalProfilesSheet = true },
                                                onImportSplitText = workoutVm::importSplitText,
                                                onApplySplitPreset = workoutVm::applySplitPreset,
                                                onSelectSport = workoutVm::selectSport,
                                                onDismissFinishedSummary = workoutVm::dismissFinishedWorkoutSummary,
                                                onSelectCoachFocus = workoutVm::selectCoachFocus,
                                                onSuggestAiWorkout = workoutVm::generateAiWorkoutSuggestion,
                                                onApplyAiWorkoutToToday = workoutVm::applyAiWorkoutToToday,
                                                onSaveAiWorkoutToSplit = workoutVm::saveAiWorkoutToSplit,
                                                onDismissCoachStatus = workoutVm::dismissCoachStatus
                                            )
                                        }

                                        KinetixRoute.Nutrition -> {
                                            BackHandler(onBack = navigateBack)
                                            val nutritionState by nutritionVm.uiState.collectAsStateWithLifecycle()
                                            NutritionScreen(
                                                state = nutritionState,
                                                onQueryChange = nutritionVm::onQueryChanged,
                                                onRefreshSearch = nutritionVm::triggerImmediateRemoteSearch,
                                                onLogFood = nutritionVm::logFood,
                                                onAddCustomMealTotals = nutritionVm::addCustomMealTotals,
                                                onAddCustomFoodPer100g = nutritionVm::addCustomFood,
                                                onDeleteCustomFood = nutritionVm::deleteCustomFood,
                                                onUpdateLog = nutritionVm::updateFoodLog,
                                                onDeleteLog = nutritionVm::deleteLog,
                                                onSelectDay = nutritionVm::selectDay,
                                                onRepeatYesterday = nutritionVm::repeatYesterdayToToday,
                                                onRepeatDayToToday = nutritionVm::repeatDayToToday,
                                                onCopyMealToToday = nutritionVm::copyMealToToday,
                                                onDismissHistoryStatus = nutritionVm::clearHistoryStatus,
                                                onCalcDescriptionChange = nutritionVm::updateCalcDescription,
                                                onCalcServingsChange = nutritionVm::updateCalcServings,
                                                onEstimateMealWithAi = nutritionVm::estimateMealWithAi,
                                                onLoadAiEstimateIntoBuilder = nutritionVm::loadAiEstimateIntoBuilder,
                                                onAddIngredientToCalc = nutritionVm::addIngredientToCalculator,
                                                onStepCalcIngredient = nutritionVm::stepCalculatorIngredient,
                                                onRemoveCalcIngredient = nutritionVm::removeCalculatorIngredient,
                                                onUpdateCalcFields = nutritionVm::updateCalculatorFields,
                                                onLogCalculatedMeal = nutritionVm::logCalculatedMeal,
                                                onSaveCalculatedMeal = nutritionVm::saveCalculatedMealToMyFoods,
                                                onAddCalculatedToEverydayDiet = nutritionVm::addCalculatedMealToEverydayDiet,
                                                onClearCalculator = nutritionVm::clearCalculator,
                                                onDismissCalculatorStatus = nutritionVm::clearCalculatorStatus,
                                                onImportEverydayDietFromTodayOrLatest = nutritionVm::importEverydayDietFromTodayOrLatest,
                                                onImportEverydayDietFromDay = nutritionVm::importEverydayDietFromDay,
                                                onAddFoodToEverydayDiet = nutritionVm::addFoodToEverydayDiet,
                                                onStepEverydayDietItem = nutritionVm::stepEverydayDietItem,
                                                onToggleEverydayDietItemLock = nutritionVm::toggleEverydayDietItemLock,
                                                onDeleteEverydayDietItem = nutritionVm::deleteEverydayDietItem,
                                                onSelectDietaryPreference = nutritionVm::setDietaryPreference,
                                                onRunOptimize = nutritionVm::optimizeEverydayDiet,
                                                onToggleSmartSwap = nutritionVm::toggleSmartSwap,
                                                onApplyOptimizedDietToToday = nutritionVm::applyOptimizedDietToToday,
                                                onDismissOptimizerStatus = nutritionVm::clearOptimizerStatus,
                                                onOptimizeFocusChange = nutritionVm::updateOptimizeFocus,
                                                onMealPlanFocusChange = nutritionVm::updateMealPlanFocus,
                                                onGenerateMealPlan = nutritionVm::generateTailoredMealPlan,
                                                onAddAiMealToToday = nutritionVm::addAiMealToSelectedDay,
                                                onAddAiMealToDiet = nutritionVm::addAiMealToEverydayDiet,
                                                onAddFullAiPlanToToday = nutritionVm::addFullAiPlanToToday,
                                                onUseFullAiPlanAsDiet = nutritionVm::applyFullAiPlanToEverydayDiet
                                            )
                                        }

                                        KinetixRoute.Insights -> {
                                            BackHandler(onBack = navigateBack)
                                            val todayState by dashboardVm.uiState.collectAsStateWithLifecycle()
                                            val progressPhotos by settingsVm.progressPhotos.collectAsStateWithLifecycle()
                                            val cycleLogs by settingsVm.cycleLogs.collectAsStateWithLifecycle()
                                            InsightsScreen(
                                                todayState = todayState,
                                                workoutState = workoutState,
                                                progressPhotos = progressPhotos,
                                                cycleLogs = cycleLogs,
                                                onToggleCycleTracking = { enabled ->
                                                    settingsVm.updateProfile(trackCycle = enabled)
                                                },
                                                onAddProgressPhoto = settingsVm::addProgressPhoto,
                                                onDeleteProgressPhoto = settingsVm::deleteProgressPhoto,
                                                onLogCycle = settingsVm::logCycle,
                                                onDeleteCycleLog = settingsVm::deleteCycleLog
                                            )
                                        }

                                        KinetixRoute.Settings -> {
                                            BackHandler(onBack = navigateBack)
                                            SettingsScreen(
                                                profile = profileState,
                                                onSaveAvatarBitmap = settingsVm::saveProfileAvatarBitmap,
                                                onUpdateProfile = settingsVm::updateProfile,
                                                onOpenGoalProfiles = { showGoalProfilesSheet = true },
                                                onOpenExactAlarmSettings = {
                                                    context.startActivity(container.waterAlarmScheduler.buildExactAlarmPermissionIntent())
                                                },
                                                onOpenNotificationListenerSettings = {
                                                    context.startActivity(container.mediaControlRepository.buildNotificationListenerSettingsIntent())
                                                },
                                                canScheduleExactAlarms = canExactAlarm,
                                                hasNotificationListener = hasMediaListener,
                                                reduceTransparency = reduceTransparencyPref,
                                                onToggleReduceTransparency = { enabled ->
                                                    reduceTransparencyPref = enabled
                                                    uiPrefs.edit().putBoolean("reduce_transparency", enabled).apply()
                                                },
                                                ringColors = ringColorsPref,
                                                onUpdateRingColors = { updated ->
                                                    ringColorsPref = updated
                                                    uiPrefs.edit()
                                                        .putString("ring_color_calories", updated.calories.name)
                                                        .putString("ring_color_protein", updated.protein.name)
                                                        .putString("ring_color_steps", updated.steps.name)
                                                        .putString("ring_color_water", updated.water.name)
                                                        .apply()
                                                    StepsWidgetUpdater.pushUpdateAsync(context)
                                                    WaterWidgetUpdater.pushUpdateAsync(context)
                                                },
                                                stepsReminderEnabled = stepsReminderEnabledPref,
                                                stepsReminderMinutes = stepsReminderMinutesPref,
                                                onUpdateStepsReminder = { enabled, mins ->
                                                    stepsReminderEnabledPref = enabled
                                                    stepsReminderMinutesPref = mins
                                                    container.stepsReminderScheduler.setReminderConfig(enabled, mins)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!useRail) {
                        AppleFloatingTabBar(
                            currentRoute = currentRoute,
                            onSelect = navigateTab,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = KinetixTokens.Spacing.NavBarMargin, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        if (showGoalProfilesSheet && workoutState.goalProfiles.isNotEmpty()) {
            GoalProfilesSheet(
                profiles = workoutState.goalProfiles,
                activeGoalKey = profileState.trainingGoal,
                onSaveGoalProfile = workoutVm::saveGoalProfile,
                onPreviewApplyGoal = workoutVm::previewGoalSwitch,
                onDismiss = { showGoalProfilesSheet = false }
            )
        }

        workoutState.pendingGoalDiff?.let { (targetGoal, diffItems) ->
            GoalSwitchDiffDialog(
                targetGoal = targetGoal,
                diffItems = diffItems,
                onConfirm = workoutVm::confirmGoalSwitch,
                onDismiss = workoutVm::dismissGoalDiff
            )
        }
    }
}

@Composable
private fun AppleFloatingTabBar(
    currentRoute: KinetixRoute,
    onSelect: (KinetixRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = rememberReduceAnimations()
    val reduceTransparency = rememberReduceTransparency()
    val selectedIndex = tabIndexFor(currentRoute)

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp),
        shape = KinetixTokens.Radius.GlassFloatingShape,
        variant = GlassVariant.Neutral,
        shadowElevation = 10.dp
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(KinetixTokens.Spacing.NavBarHeight)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val count = NAV_ITEMS.size.coerceAtLeast(1)
            val tabWidth = maxWidth / count
            val tabWidthPx = with(LocalDensity.current) { tabWidth.toPx() }
            val indicatorOffsetPx by animateFloatAsState(
                targetValue = selectedIndex * tabWidthPx,
                animationSpec = KinetixTokens.Motion.standardSpring(reduceMotion),
                label = "tabGlassPill"
            )

            Box(
                modifier = Modifier
                    .width(tabWidth)
                    .height(50.dp)
                    .graphicsLayer { translationX = indicatorOffsetPx }
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        if (reduceTransparency) KinetixTokens.Colors.AccentSoft
                        else KinetixTokens.Colors.GlassFillAccent
                    )
                    .border(
                        width = 1.dp,
                        color = KinetixTokens.Colors.Accent.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(22.dp)
                    )
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NAV_ITEMS.forEach { item ->
                    val selected = currentRoute == item.route
                    val interactionSource = remember { MutableInteractionSource() }
                    val tint = if (selected) item.activeAccent else KinetixTokens.Colors.TextSecondary

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .applePressScale(interactionSource = interactionSource)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onSelect(item.route) }
                            )
                            .testTag(item.tag),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = tint,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = tint,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
