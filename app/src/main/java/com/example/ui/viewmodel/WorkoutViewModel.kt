package com.example.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.FirebaseAiWorkoutCoachClient
import com.example.ai.TailoredWorkoutSuggestion
import com.example.ai.WorkoutCoach
import com.example.ai.WorkoutFocusOption
import com.example.ai.WorkoutProfileInput
import com.example.data.local.entity.ExerciseEntity
import com.example.data.local.entity.ExerciseOverrideEntity
import com.example.data.local.entity.GoalRepProfileEntity
import com.example.data.local.entity.SplitDayEntity
import com.example.data.local.entity.SplitExerciseEntity
import com.example.data.local.entity.SplitSetTemplateEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.local.entity.WorkoutSessionEntity
import com.example.data.local.entity.WorkoutSetEntity
import com.example.data.repository.UserProfileRepository
import com.example.data.repository.WorkoutRepository
import com.example.domain.calculator.CalorieBurnCalculator
import com.example.domain.calculator.TrainingTuningCalculator
import com.example.domain.calculator.WorkoutBurnBreakdown
import com.example.domain.model.ActivityLevel
import com.example.domain.model.MuscleWeeklyVolume
import com.example.domain.model.OverloadSuggestion
import com.example.domain.model.SetRepPrescription
import com.example.domain.model.SetType
import com.example.domain.model.Sex
import com.example.domain.model.SplitGoalDiffItem
import com.example.domain.model.SplitPreset
import com.example.domain.model.SportDiscipline
import com.example.domain.model.TrainingGoal
import com.example.domain.model.WeightUnit
import com.example.media.MediaControlRepository
import com.example.media.MediaPlaybackUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Immutable
data class ExerciseSessionConfig(
    val targetSets: Int = 3,
    val repMin: Int = 6,
    val repMax: Int = 12,
    val restSeconds: Int = 90,
    val weightStepKg: Double = 2.5,
    val autoStartRest: Boolean = true,
    val isWarmupNext: Boolean = false,
    val nextSetType: SetType = SetType.WORKING,
    val nextRpe: Double? = null,
    val nextTempo: String = "",
    val note: String = ""
)

@Immutable
data class ActiveExerciseBlock(
    val exerciseId: String,
    val splitExerciseId: Long? = null,
    val exerciseName: String,
    val muscleGroup: String,
    val muscleHead: String,
    val isAdHoc: Boolean,
    val supersetGroupId: String? = null,
    val notes: String = "",
    val templateSets: List<SplitSetTemplateEntity> = emptyList(),
    val loggedSets: List<WorkoutSetEntity>,
    val previousSets: List<WorkoutSetEntity>,
    val overloadSuggestion: OverloadSuggestion?,
    val suggestedWeightKg: Double,
    val suggestedReps: Int,
    val config: ExerciseSessionConfig
)

@Immutable
data class RestTimerState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val remainingSeconds: Int = 0,
    val totalSeconds: Int = 90
)

@Immutable
data class FinishedWorkoutSummary(
    val sessionName: String,
    val burn: WorkoutBurnBreakdown,
    val autoEndedAfterLimit: Boolean = false
)

sealed interface AiWorkoutCoachUiState {
    data object Idle : AiWorkoutCoachUiState
    data object Loading : AiWorkoutCoachUiState
    data class Success(val suggestion: TailoredWorkoutSuggestion) : AiWorkoutCoachUiState
    data class Error(val message: String) : AiWorkoutCoachUiState
}

@Immutable
data class WorkoutUiState(
    val trainingGoal: TrainingGoal = TrainingGoal.HYPERTROPHY,
    val activityLevelLabel: String = ActivityLevel.MODERATE.label,
    val weightUnit: WeightUnit = WeightUnit.KG,
    val profileWeightKg: Double = 76.0,
    val defaultRestSeconds: Int = 90,
    val hapticsEnabled: Boolean = true,
    val prescription: SetRepPrescription = TrainingTuningCalculator.prescriptionFor(TrainingGoal.HYPERTROPHY),
    val sportDiscipline: SportDiscipline = SportDiscipline.NONE,
    val sportRecommendedExercises: List<ExerciseEntity> = emptyList(),
    val splitDays: List<SplitDayEntity> = emptyList(),
    val splitExercisesByDay: Map<Long, List<SplitExerciseEntity>> = emptyMap(),
    val splitSetsByExercise: Map<Long, List<SplitSetTemplateEntity>> = emptyMap(),
    val goalProfiles: List<GoalRepProfileEntity> = emptyList(),
    val overriddenExerciseIds: Set<String> = emptySet(),
    val overridesMap: Map<String, ExerciseOverrideEntity> = emptyMap(),
    val pendingGoalDiff: Pair<GoalRepProfileEntity, List<SplitGoalDiffItem>>? = null,
    val activeSession: WorkoutSessionEntity? = null,
    val activeBlocks: List<ActiveExerciseBlock> = emptyList(),
    val selectedActiveExerciseId: String? = null,
    val completedSessions: List<WorkoutSessionEntity> = emptyList(),
    val historySetsBySession: Map<Long, List<WorkoutSetEntity>> = emptyMap(),
    val sessionBurnById: Map<Long, WorkoutBurnBreakdown> = emptyMap(),
    val lastFinishedWorkoutSummary: FinishedWorkoutSummary? = null,
    val weeklyVolume: List<MuscleWeeklyVolume> = emptyList(),
    val restTimer: RestTimerState = RestTimerState(),
    val mediaState: MediaPlaybackUiState = MediaPlaybackUiState(),
    val pendingMakePermanentExercise: ExerciseEntity? = null,
    val inspectedExercise: ExerciseEntity? = null,
    val muscleGroups: List<String> = emptyList(),
    val muscleHeads: List<String> = emptyList(),
    val selectedMuscle: String = "",
    val selectedHead: String = "",
    val pickerQuery: String = "",
    val filteredExercises: List<ExerciseEntity> = emptyList(),
    val allExercises: List<ExerciseEntity> = emptyList(),
    val selectedCoachFocus: WorkoutFocusOption = WorkoutFocusOption.AUTO,
    val coachState: AiWorkoutCoachUiState = AiWorkoutCoachUiState.Idle,
    val coachStatusMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutViewModel(
    private val workoutRepository: WorkoutRepository,
    private val userProfileRepository: UserProfileRepository,
    private val mediaControlRepository: MediaControlRepository,
    private val workoutCoach: WorkoutCoach = FirebaseAiWorkoutCoachClient(),
    private val onScheduleAutoFinish: (Long) -> Unit = {},
    private val onCancelAutoFinish: () -> Unit = {}
) : ViewModel() {

    private val adHocExercisesFlow = MutableStateFlow<List<ExerciseEntity>>(emptyList())
    private val hiddenExerciseIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    private val sessionConfigsFlow = MutableStateFlow<Map<String, ExerciseSessionConfig>>(emptyMap())
    private val selectedActiveExerciseIdFlow = MutableStateFlow<String?>(null)
    private val previousCacheFlow =
        MutableStateFlow<Map<String, Pair<List<WorkoutSetEntity>, OverloadSuggestion?>>>(emptyMap())
    private val restTimerFlow = MutableStateFlow(RestTimerState())
    private val pendingPermanentFlow = MutableStateFlow<ExerciseEntity?>(null)
    private val inspectedExerciseFlow = MutableStateFlow<ExerciseEntity?>(null)
    private val pendingGoalDiffFlow = MutableStateFlow<Pair<GoalRepProfileEntity, List<SplitGoalDiffItem>>?>(null)
    private val lastFinishedSummaryFlow = MutableStateFlow<FinishedWorkoutSummary?>(null)
    private val coachFocusFlow = MutableStateFlow(WorkoutFocusOption.AUTO)
    private val coachStateFlow = MutableStateFlow<AiWorkoutCoachUiState>(AiWorkoutCoachUiState.Idle)
    private val coachStatusFlow = MutableStateFlow<String?>(null)

    private val selectedMuscleFlow = MutableStateFlow("")
    private val selectedHeadFlow = MutableStateFlow("")
    private val pickerQueryFlow = MutableStateFlow("")

    private var timerJob: Job? = null
    private var coachJob: Job? = null
    private val autoFinishMutex = Mutex()

    private val activeSetsFlow = workoutRepository.observeActiveSession().flatMapLatest { session ->
        if (session == null) flowOf(emptyList()) else workoutRepository.observeSetsForSession(session.id)
    }

    private val muscleHeadsFlow = selectedMuscleFlow.flatMapLatest { muscle ->
        if (muscle.isBlank()) flowOf(emptyList()) else workoutRepository.observeHeadsForMuscle(muscle)
    }

    private val filteredExercisesFlow = combine(
        selectedMuscleFlow,
        selectedHeadFlow,
        pickerQueryFlow
    ) { m, h, q -> Triple(m, h, q) }.flatMapLatest { (m, h, q) ->
        workoutRepository.observeFilteredExercises(m, h, q)
    }

    private val sessionCustomizationFlow = combine(
        adHocExercisesFlow,
        hiddenExerciseIdsFlow,
        sessionConfigsFlow,
        selectedActiveExerciseIdFlow,
        inspectedExerciseFlow
    ) { adHoc, hidden, configs, selId, inspected ->
        SessionCustomState(adHoc, hidden, configs, selId, inspected)
    }

    private val summaryAndCoachFlow = combine(
        lastFinishedSummaryFlow,
        coachFocusFlow,
        coachStateFlow,
        coachStatusFlow
    ) { finishedSummary, focus, coachState, coachStatus ->
        SummaryAndCoachState(finishedSummary, focus, coachState, coachStatus)
    }

    private val editMetadataFlow = combine(
        workoutRepository.observeAllSplitSets(),
        workoutRepository.observeGoalProfiles(),
        workoutRepository.observeOverridesMap(),
        pendingGoalDiffFlow,
        summaryAndCoachFlow
    ) { sets, profiles, overridesMap, pendingDiff, summaryCoach ->
        EditMetaState(sets, profiles, overridesMap, pendingDiff, summaryCoach)
    }

    private data class SessionCustomState(
        val adHoc: List<ExerciseEntity>,
        val hiddenIds: Set<String>,
        val configs: Map<String, ExerciseSessionConfig>,
        val selectedActiveId: String?,
        val inspectedExercise: ExerciseEntity?
    )

    private data class SummaryAndCoachState(
        val lastFinishedSummary: FinishedWorkoutSummary?,
        val coachFocus: WorkoutFocusOption,
        val coachState: AiWorkoutCoachUiState,
        val coachStatus: String?
    )

    private data class EditMetaState(
        val splitSets: List<SplitSetTemplateEntity>,
        val goalProfiles: List<GoalRepProfileEntity>,
        val overridesMap: Map<String, ExerciseOverrideEntity>,
        val pendingGoalDiff: Pair<GoalRepProfileEntity, List<SplitGoalDiffItem>>?,
        val summaryAndCoach: SummaryAndCoachState
    )

    val uiState: StateFlow<WorkoutUiState> = combine(
        userProfileRepository.observeProfile(),
        workoutRepository.observeSplitDays(),
        workoutRepository.observeAllSplitExercises(),
        workoutRepository.observeActiveSession(),
        activeSetsFlow,
        workoutRepository.observeCompletedSessions(),
        workoutRepository.observeRecentHistorySets(),
        workoutRepository.observeWeeklyVolume(),
        sessionCustomizationFlow,
        previousCacheFlow,
        restTimerFlow,
        mediaControlRepository.state,
        pendingPermanentFlow,
        workoutRepository.observeMuscleGroups(),
        muscleHeadsFlow,
        filteredExercisesFlow,
        selectedMuscleFlow,
        selectedHeadFlow,
        pickerQueryFlow,
        workoutRepository.observeAllExercises(),
        editMetadataFlow
    ) { arr ->
        val profile = arr[0] as UserProfileEntity
        @Suppress("UNCHECKED_CAST")
        val splitDays = arr[1] as List<SplitDayEntity>
        @Suppress("UNCHECKED_CAST")
        val splitExercises = arr[2] as List<SplitExerciseEntity>
        val activeSession = arr[3] as WorkoutSessionEntity?
        @Suppress("UNCHECKED_CAST")
        val activeSets = arr[4] as List<WorkoutSetEntity>
        @Suppress("UNCHECKED_CAST")
        val completedSessions = arr[5] as List<WorkoutSessionEntity>
        @Suppress("UNCHECKED_CAST")
        val historySets = arr[6] as List<WorkoutSetEntity>
        @Suppress("UNCHECKED_CAST")
        val weeklyVolume = arr[7] as List<MuscleWeeklyVolume>
        val customState = arr[8] as SessionCustomState
        @Suppress("UNCHECKED_CAST")
        val prevMap = arr[9] as Map<String, Pair<List<WorkoutSetEntity>, OverloadSuggestion?>>
        val restTimer = arr[10] as RestTimerState
        val mediaState = arr[11] as MediaPlaybackUiState
        val pendingPermanent = arr[12] as ExerciseEntity?
        @Suppress("UNCHECKED_CAST")
        val muscleGroups = arr[13] as List<String>
        @Suppress("UNCHECKED_CAST")
        val muscleHeads = arr[14] as List<String>
        @Suppress("UNCHECKED_CAST")
        val filteredExercises = arr[15] as List<ExerciseEntity>
        val selMuscle = arr[16] as String
        val selHead = arr[17] as String
        val query = arr[18] as String
        @Suppress("UNCHECKED_CAST")
        val allExercises = arr[19] as List<ExerciseEntity>
        val editMeta = arr[20] as EditMetaState

        val goal = runCatching { TrainingGoal.valueOf(profile.trainingGoal) }
            .getOrDefault(TrainingGoal.HYPERTROPHY)
        val activityLevel = runCatching { ActivityLevel.valueOf(profile.activityLevel) }
            .getOrDefault(ActivityLevel.MODERATE)
        val weightUnit = runCatching { WeightUnit.valueOf(profile.weightUnit) }
            .getOrDefault(WeightUnit.KG)
        val sport = runCatching { SportDiscipline.valueOf(profile.sportType) }
            .getOrDefault(SportDiscipline.NONE)
        val sportExercises = workoutRepository.recommendedForSport(sport, allExercises)

        val activeGoalProfile = editMeta.goalProfiles.firstOrNull { it.goalKey == goal.name }
        val baseRx = TrainingTuningCalculator.prescriptionFor(goal)
        val rx = if (activeGoalProfile != null) {
            baseRx.copy(
                sets = activeGoalProfile.defaultSets,
                repMin = activeGoalProfile.repMin,
                repMax = activeGoalProfile.repMax,
                restSeconds = activeGoalProfile.restSeconds,
                note = activeGoalProfile.notes.ifBlank { baseRx.note }
            )
        } else {
            baseRx
        }

        val byDay = splitExercises.groupBy { it.splitDayId }
        val setsBySplitExercise = editMeta.splitSets.groupBy { it.splitExerciseId }

        val activeBlocks = if (activeSession != null) {
            val baseItems = byDay[activeSession.splitDayId].orEmpty().map {
                ActiveStub(
                    id = it.exerciseId,
                    splitExerciseId = it.id,
                    name = it.exerciseName,
                    muscleGroup = it.muscleGroup,
                    muscleHead = it.muscleHead,
                    isAdHoc = false,
                    supersetGroupId = it.supersetGroupId,
                    notes = it.notes,
                    templateSets = setsBySplitExercise[it.id].orEmpty(),
                    targetSets = it.targetSets,
                    repMin = it.repMin,
                    repMax = it.repMax,
                    restSeconds = it.restSeconds
                )
            }
            val adHocItems = customState.adHoc.map {
                ActiveStub(
                    id = it.id,
                    splitExerciseId = null,
                    name = it.name,
                    muscleGroup = it.muscleGroup,
                    muscleHead = it.muscleHead,
                    isAdHoc = true
                )
            }
            val setExtraItems = activeSets
                .filter { s ->
                    baseItems.none { it.id == s.exerciseId } && adHocItems.none { it.id == s.exerciseId }
                }
                .distinctBy { it.exerciseId }
                .map {
                    ActiveStub(
                        id = it.exerciseId,
                        splitExerciseId = null,
                        name = it.exerciseName,
                        muscleGroup = it.muscleGroup,
                        muscleHead = it.muscleHead,
                        isAdHoc = it.isAdHoc,
                        supersetGroupId = it.supersetGroupId
                    )
                }

            (baseItems + adHocItems + setExtraItems)
                .distinctBy { it.id }
                .filter { it.id !in customState.hiddenIds }
                .map { stub ->
                    val sets = activeSets.filter { it.exerciseId == stub.id }
                    val prevData = prevMap[stub.id]
                    val prevSets = prevData?.first.orEmpty()
                    val overload = prevData?.second
                    val nextIndex = sets.size
                    val matchingTemplate = stub.templateSets.getOrNull(nextIndex)
                    val matchingPrev = prevSets.getOrNull(nextIndex) ?: prevSets.lastOrNull()
                    val defaultWeight = matchingTemplate?.targetWeightKg?.takeIf { it > 0.0 }
                        ?: overload?.takeIf { it.shouldIncrease }?.suggestedWeightKg
                        ?: matchingPrev?.weightKg
                        ?: 20.0
                    val overrideRest = editMeta.overridesMap[stub.id]?.defaultRestSeconds?.takeIf { it > 0 }
                    val fallbackRest = overrideRest
                        ?: if (profile.defaultRestSeconds > 0) profile.defaultRestSeconds else rx.restSeconds
                    val cfg = customState.configs[stub.id] ?: ExerciseSessionConfig(
                        targetSets = if (stub.targetSets > 0) stub.targetSets else rx.sets,
                        repMin = if (stub.repMin > 0) stub.repMin else rx.repMin,
                        repMax = if (stub.repMax > 0) stub.repMax else rx.repMax,
                        restSeconds = if (stub.restSeconds > 0) stub.restSeconds else fallbackRest,
                        weightStepKg = if (weightUnit == WeightUnit.KG) 2.5 else 2.26796,
                        nextSetType = matchingTemplate?.let {
                            runCatching { SetType.valueOf(it.setType) }.getOrNull()
                        } ?: SetType.WORKING,
                        nextRpe = matchingTemplate?.targetRpe,
                        nextTempo = matchingTemplate?.tempo ?: "",
                        note = stub.notes
                    )
                    val defaultReps = matchingTemplate?.targetReps?.takeIf { it > 0 }
                        ?: if (overload?.shouldIncrease == true) cfg.repMin else (matchingPrev?.reps ?: cfg.repMax)

                    ActiveExerciseBlock(
                        exerciseId = stub.id,
                        splitExerciseId = stub.splitExerciseId,
                        exerciseName = stub.name,
                        muscleGroup = stub.muscleGroup,
                        muscleHead = stub.muscleHead,
                        isAdHoc = stub.isAdHoc,
                        supersetGroupId = stub.supersetGroupId,
                        notes = stub.notes,
                        templateSets = stub.templateSets,
                        loggedSets = sets,
                        previousSets = prevSets,
                        overloadSuggestion = overload,
                        suggestedWeightKg = defaultWeight,
                        suggestedReps = defaultReps,
                        config = cfg
                    )
                }
        } else {
            emptyList()
        }

        val resolvedActiveId = customState.selectedActiveId
            ?.takeIf { id -> activeBlocks.any { it.exerciseId == id } }
            ?: activeBlocks.firstOrNull()?.exerciseId

        val historyBySession = historySets.groupBy { it.sessionId }
        val sessionBurnById = completedSessions.associate { sess ->
            sess.id to CalorieBurnCalculator.calculateWorkoutBurn(
                session = sess,
                sets = historyBySession[sess.id].orEmpty(),
                weightKg = profile.weightKg
            )
        }

        WorkoutUiState(
            trainingGoal = goal,
            activityLevelLabel = activityLevel.label,
            weightUnit = weightUnit,
            profileWeightKg = profile.weightKg,
            defaultRestSeconds = profile.defaultRestSeconds,
            hapticsEnabled = profile.hapticsEnabled == 1,
            prescription = rx,
            sportDiscipline = sport,
            sportRecommendedExercises = sportExercises,
            splitDays = splitDays,
            splitExercisesByDay = byDay,
            splitSetsByExercise = setsBySplitExercise,
            goalProfiles = editMeta.goalProfiles,
            overriddenExerciseIds = editMeta.overridesMap.keys,
            overridesMap = editMeta.overridesMap,
            pendingGoalDiff = editMeta.pendingGoalDiff,
            activeSession = activeSession,
            activeBlocks = activeBlocks,
            selectedActiveExerciseId = resolvedActiveId,
            completedSessions = completedSessions,
            historySetsBySession = historyBySession,
            sessionBurnById = sessionBurnById,
            lastFinishedWorkoutSummary = editMeta.summaryAndCoach.lastFinishedSummary,
            weeklyVolume = weeklyVolume,
            restTimer = restTimer,
            mediaState = mediaState,
            pendingMakePermanentExercise = pendingPermanent,
            inspectedExercise = customState.inspectedExercise,
            muscleGroups = muscleGroups,
            muscleHeads = muscleHeads,
            selectedMuscle = selMuscle,
            selectedHead = selHead,
            pickerQuery = query,
            filteredExercises = filteredExercises,
            allExercises = allExercises,
            selectedCoachFocus = editMeta.summaryAndCoach.coachFocus,
            coachState = editMeta.summaryAndCoach.coachState,
            coachStatusMessage = editMeta.summaryAndCoach.coachStatus
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WorkoutUiState()
    )

    init {
        viewModelScope.launch {
            workoutRepository.ensureSportExercisesSeeded()
            workoutRepository.ensureGoalProfilesSeeded()
            workoutRepository.ensureStarterSplitIfEmpty()
            workoutRepository.repairSplitAndExerciseTags()
            autoFinishIfExpiredInternal()
        }
        viewModelScope.launch {
            workoutRepository.observeActiveSession()
                .distinctUntilChangedBy { session -> session?.let { it.id to it.startedAtEpochMs } }
                .collectLatest { session ->
                    if (session == null) {
                        onCancelAutoFinish()
                        return@collectLatest
                    }
                    onScheduleAutoFinish(session.startedAtEpochMs)
                    val deadlineMs = session.startedAtEpochMs + WorkoutRepository.AUTO_FINISH_WORKOUT_MS
                    while (true) {
                        val remainingMs = deadlineMs - System.currentTimeMillis()
                        if (remainingMs <= 0L) {
                            autoFinishIfExpiredInternal()
                            break
                        }
                        delay(minOf(remainingMs, 30_000L))
                    }
                }
        }
    }

    fun checkAutoFinishWorkout() {
        viewModelScope.launch {
            autoFinishIfExpiredInternal()
        }
    }

    private suspend fun autoFinishIfExpiredInternal() {
        autoFinishMutex.withLock {
            val result = workoutRepository.autoFinishExpiredSessionIfNeeded() ?: return
            val weightKg = runCatching { userProfileRepository.getProfileOnce().weightKg }
                .getOrDefault(uiState.value.profileWeightKg)
            val completedAt = result.session.completedAtEpochMs
                ?: (result.session.startedAtEpochMs + WorkoutRepository.AUTO_FINISH_WORKOUT_MS)
            val burn = CalorieBurnCalculator.calculateWorkoutBurn(
                session = result.session,
                sets = result.sets,
                weightKg = weightKg,
                nowEpochMs = completedAt
            )
            lastFinishedSummaryFlow.value = FinishedWorkoutSummary(
                sessionName = result.session.splitDayName,
                burn = burn,
                autoEndedAfterLimit = true
            )
            adHocExercisesFlow.value = emptyList()
            hiddenExerciseIdsFlow.value = emptySet()
            sessionConfigsFlow.value = emptyMap()
            selectedActiveExerciseIdFlow.value = null
            pendingPermanentFlow.value = null
            stopRestTimer()
            onCancelAutoFinish()
        }
    }

    private data class ActiveStub(
        val id: String,
        val splitExerciseId: Long?,
        val name: String,
        val muscleGroup: String,
        val muscleHead: String,
        val isAdHoc: Boolean,
        val supersetGroupId: String? = null,
        val notes: String = "",
        val templateSets: List<SplitSetTemplateEntity> = emptyList(),
        val targetSets: Int = 0,
        val repMin: Int = 0,
        val repMax: Int = 0,
        val restSeconds: Int = 0
    )

    fun refreshMediaBinding() = mediaControlRepository.refreshBinding()
    fun mediaPlayPause() = mediaControlRepository.playPause()
    fun mediaNext() = mediaControlRepository.skipNext()
    fun mediaPrevious() = mediaControlRepository.skipPrevious()
    fun mediaSeekTo(posMs: Long) = mediaControlRepository.seekTo(posMs)

    fun startWorkout(day: SplitDayEntity) {
        viewModelScope.launch {
            val goal = uiState.value.trainingGoal
            workoutRepository.startSession(day, goal)
            adHocExercisesFlow.value = emptyList()
            hiddenExerciseIdsFlow.value = emptySet()
            sessionConfigsFlow.value = emptyMap()
            val exercises = uiState.value.splitExercisesByDay[day.id].orEmpty()
            selectedActiveExerciseIdFlow.value = exercises.firstOrNull()?.exerciseId
            preloadPreviousData(exercises, goal)
        }
    }

    private suspend fun preloadPreviousData(exercises: List<SplitExerciseEntity>, goal: TrainingGoal) {
        val updated = previousCacheFlow.value.toMutableMap()
        exercises.forEach { ex ->
            updated[ex.exerciseId] = workoutRepository.getPreviousSessionData(
                exerciseId = ex.exerciseId,
                goal = goal,
                targetSetsOverride = ex.targetSets,
                repMaxOverride = ex.repMax
            )
        }
        previousCacheFlow.value = updated
    }

    private suspend fun preloadPreviousDataByIds(exerciseIds: List<String>, goal: TrainingGoal) {
        val updated = previousCacheFlow.value.toMutableMap()
        exerciseIds.forEach { id ->
            updated[id] = workoutRepository.getPreviousSessionData(id, goal)
        }
        previousCacheFlow.value = updated
    }

    fun selectActiveExercise(exerciseId: String) {
        selectedActiveExerciseIdFlow.value = exerciseId
    }

    fun updateExerciseSessionConfig(exerciseId: String, config: ExerciseSessionConfig) {
        sessionConfigsFlow.value = sessionConfigsFlow.value + (exerciseId to config)
    }

    fun saveExerciseSessionConfig(
        exerciseId: String,
        config: ExerciseSessionConfig,
        persistAsDefault: Boolean,
        restartRunningTimer: Boolean = false
    ) {
        val cleanConfig = config.copy(restSeconds = config.restSeconds.coerceIn(5, 600))
        sessionConfigsFlow.value = sessionConfigsFlow.value + (exerciseId to cleanConfig)
        if (persistAsDefault) {
            val splitExId = uiState.value.activeBlocks
                .firstOrNull { it.exerciseId == exerciseId }
                ?.splitExerciseId
            viewModelScope.launch {
                workoutRepository.updateExerciseSessionDefaults(
                    exerciseId = exerciseId,
                    splitExerciseId = splitExId,
                    targetSets = cleanConfig.targetSets,
                    repMin = cleanConfig.repMin,
                    repMax = cleanConfig.repMax,
                    restSeconds = cleanConfig.restSeconds,
                    notes = cleanConfig.note
                )
            }
        }
        val timer = restTimerFlow.value
        if (restartRunningTimer && (timer.isRunning || timer.isPaused || timer.remainingSeconds > 0)) {
            startRestTimer(cleanConfig.restSeconds)
        }
    }

    fun skipExerciseForToday(exerciseId: String) {
        hiddenExerciseIdsFlow.value = hiddenExerciseIdsFlow.value + exerciseId
    }

    fun inspectExerciseById(
        exerciseId: String,
        fallbackName: String = "",
        fallbackMuscle: String = "",
        fallbackHead: String = ""
    ) {
        viewModelScope.launch {
            val fromDb = workoutRepository.getExerciseById(exerciseId)
            inspectedExerciseFlow.value = fromDb ?: ExerciseEntity(
                id = exerciseId,
                name = fallbackName,
                muscleGroup = fallbackMuscle,
                muscleHead = fallbackHead.ifBlank { fallbackMuscle },
                secondaryMuscles = "",
                equipment = "Gym Equipment",
                level = "Intermediate",
                mechanic = "Compound",
                instructions = "Control the eccentric and drive through a full range of motion."
            )
        }
    }

    fun dismissExerciseInspection() {
        inspectedExerciseFlow.value = null
    }

    fun logSet(
        exerciseId: String,
        exerciseName: String,
        muscleGroup: String,
        muscleHead: String,
        setNumber: Int,
        weightKg: Double,
        reps: Int,
        isAdHoc: Boolean,
        isWarmup: Boolean = false,
        setType: SetType = if (isWarmup) SetType.WARMUP else SetType.WORKING,
        targetRpe: Double? = null,
        tempo: String = "",
        supersetGroupId: String? = null
    ) {
        val sessionId = uiState.value.activeSession?.id ?: return
        val blockConfig = uiState.value.activeBlocks
            .firstOrNull { it.exerciseId == exerciseId }
            ?.config
        val restSecs = blockConfig?.restSeconds ?: uiState.value.prescription.restSeconds
        val autoRest = blockConfig?.autoStartRest ?: true

        viewModelScope.launch {
            workoutRepository.logSet(
                sessionId = sessionId,
                exerciseId = exerciseId,
                exerciseName = exerciseName,
                muscleGroup = muscleGroup,
                muscleHead = muscleHead,
                setNumber = setNumber,
                weightKg = weightKg,
                reps = reps,
                isWarmup = isWarmup || setType == SetType.WARMUP,
                isAdHoc = isAdHoc,
                setType = setType.name,
                targetRpe = targetRpe,
                tempo = tempo,
                supersetGroupId = supersetGroupId
            )
            if ((isWarmup || setType == SetType.WARMUP) && blockConfig != null) {
                updateExerciseSessionConfig(
                    exerciseId,
                    blockConfig.copy(isWarmupNext = false, nextSetType = SetType.WORKING)
                )
            }
            if (autoRest) {
                startRestTimer(restSecs)
            }
        }
    }

    fun updateLoggedSet(set: WorkoutSetEntity) {
        viewModelScope.launch { workoutRepository.updateLoggedSet(set) }
    }

    fun deleteSet(setId: Long) {
        viewModelScope.launch { workoutRepository.deleteSet(setId) }
    }

    fun finishWorkout() {
        val currentState = uiState.value
        val session = currentState.activeSession ?: return
        val loggedSets = currentState.activeBlocks.flatMap { it.loggedSets }
        val nowMs = minOf(
            System.currentTimeMillis(),
            session.startedAtEpochMs + WorkoutRepository.AUTO_FINISH_WORKOUT_MS
        )
        val burn = CalorieBurnCalculator.calculateWorkoutBurn(
            session = session.copy(isActive = 0, completedAtEpochMs = nowMs),
            sets = loggedSets,
            weightKg = currentState.profileWeightKg,
            nowEpochMs = nowMs
        )
        viewModelScope.launch {
            workoutRepository.finishSession(session.id, nowMs)
            onCancelAutoFinish()
            lastFinishedSummaryFlow.value = FinishedWorkoutSummary(
                sessionName = session.splitDayName,
                burn = burn
            )
            adHocExercisesFlow.value = emptyList()
            hiddenExerciseIdsFlow.value = emptySet()
            sessionConfigsFlow.value = emptyMap()
            selectedActiveExerciseIdFlow.value = null
            pendingPermanentFlow.value = null
            stopRestTimer()
        }
    }

    fun dismissFinishedWorkoutSummary() {
        lastFinishedSummaryFlow.value = null
    }

    fun discardWorkout() {
        val sessionId = uiState.value.activeSession?.id ?: return
        viewModelScope.launch {
            workoutRepository.discardSession(sessionId)
            onCancelAutoFinish()
            adHocExercisesFlow.value = emptyList()
            hiddenExerciseIdsFlow.value = emptySet()
            sessionConfigsFlow.value = emptyMap()
            selectedActiveExerciseIdFlow.value = null
            pendingPermanentFlow.value = null
            stopRestTimer()
        }
    }

    fun startRestTimer(seconds: Int) {
        timerJob?.cancel()
        val safeSeconds = seconds.coerceAtLeast(1)
        restTimerFlow.value = RestTimerState(
            isRunning = true,
            isPaused = false,
            remainingSeconds = safeSeconds,
            totalSeconds = safeSeconds
        )
        launchTimerCountdown(safeSeconds, safeSeconds)
    }

    private fun launchTimerCountdown(startFrom: Int, total: Int) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            var remaining = startFrom
            while (remaining > 0) {
                delay(1_000L)
                remaining--
                restTimerFlow.value = RestTimerState(
                    isRunning = remaining > 0,
                    isPaused = false,
                    remainingSeconds = remaining,
                    totalSeconds = total
                )
            }
        }
    }

    fun toggleRestTimerPause() {
        val cur = restTimerFlow.value
        if (cur.remainingSeconds <= 0) return
        if (cur.isPaused) {
            restTimerFlow.value = cur.copy(isRunning = true, isPaused = false)
            launchTimerCountdown(cur.remainingSeconds, cur.totalSeconds)
        } else {
            timerJob?.cancel()
            restTimerFlow.value = cur.copy(isRunning = false, isPaused = true)
        }
    }

    fun adjustRestTimer(deltaSeconds: Int) {
        val current = restTimerFlow.value
        val next = (current.remainingSeconds + deltaSeconds).coerceAtLeast(0)
        if (next == 0) {
            stopRestTimer()
        } else {
            val newTotal = maxOf(current.totalSeconds, next)
            restTimerFlow.value = RestTimerState(
                isRunning = !current.isPaused,
                isPaused = current.isPaused,
                remainingSeconds = next,
                totalSeconds = newTotal
            )
            if (!current.isPaused) {
                launchTimerCountdown(next, newTotal)
            }
        }
    }

    fun stopRestTimer() {
        timerJob?.cancel()
        restTimerFlow.value = RestTimerState(
            isRunning = false,
            isPaused = false,
            remainingSeconds = 0,
            totalSeconds = uiState.value.prescription.restSeconds
        )
    }

    fun selectMuscleFilter(muscle: String) {
        selectedMuscleFlow.value = if (selectedMuscleFlow.value == muscle) "" else muscle
        selectedHeadFlow.value = ""
    }

    fun selectHeadFilter(head: String) {
        selectedHeadFlow.value = if (selectedHeadFlow.value == head) "" else head
    }

    fun updatePickerQuery(query: String) {
        pickerQueryFlow.value = query
    }

    fun addAdHocExerciseToToday(exercise: ExerciseEntity) {
        viewModelScope.launch {
            if (uiState.value.activeSession == null) {
                val firstDay = uiState.value.splitDays.firstOrNull { !it.isRestDay } ?: uiState.value.splitDays.firstOrNull()
                if (firstDay != null) {
                    workoutRepository.startSession(firstDay, uiState.value.trainingGoal)
                }
            }
            hiddenExerciseIdsFlow.value = hiddenExerciseIdsFlow.value - exercise.id
            if (adHocExercisesFlow.value.none { it.id == exercise.id }) {
                adHocExercisesFlow.value = adHocExercisesFlow.value + exercise
            }
            selectedActiveExerciseIdFlow.value = exercise.id
            preloadPreviousDataByIds(listOf(exercise.id), uiState.value.trainingGoal)
            pendingPermanentFlow.value = exercise
        }
    }

    fun confirmMakePermanent(exercise: ExerciseEntity) {
        val splitDayId = uiState.value.activeSession?.splitDayId
            ?: uiState.value.splitDays.firstOrNull { !it.isRestDay }?.id
            ?: return
        viewModelScope.launch {
            workoutRepository.addExerciseToSplitDay(splitDayId, exercise, uiState.value.trainingGoal)
            pendingPermanentFlow.value = null
        }
    }

    fun dismissMakePermanent() {
        pendingPermanentFlow.value = null
    }

    // ---- SPLIT DAY EDITING ----

    fun addSplitDay(name: String, muscles: String, isRestDay: Boolean = false, notes: String = "") {
        viewModelScope.launch { workoutRepository.addSplitDay(name, muscles, isRestDay, notes) }
    }

    fun addRestDay() {
        viewModelScope.launch { workoutRepository.addRestDay() }
    }

    fun updateSplitDay(dayId: Long, name: String, muscles: String, notes: String = "", isRestDay: Boolean? = null) {
        viewModelScope.launch { workoutRepository.updateSplitDay(dayId, name, muscles, notes, isRestDay) }
    }

    fun toggleSplitDayRest(dayId: Long) {
        viewModelScope.launch { workoutRepository.toggleSplitDayRest(dayId) }
    }

    fun duplicateSplitDay(dayId: Long) {
        viewModelScope.launch { workoutRepository.duplicateSplitDay(dayId) }
    }

    fun reorderSplitDays(orderedDayIds: List<Long>) {
        viewModelScope.launch { workoutRepository.reorderSplitDays(orderedDayIds) }
    }

    fun deleteSplitDay(dayId: Long) {
        viewModelScope.launch { workoutRepository.deleteSplitDay(dayId) }
    }

    // ---- SPLIT EXERCISE & SUPERSET EDITING ----

    fun addExerciseToSplitDay(splitDayId: Long, exercise: ExerciseEntity) {
        viewModelScope.launch {
            workoutRepository.addExerciseToSplitDay(splitDayId, exercise, uiState.value.trainingGoal)
        }
    }

    fun removeExerciseFromSplit(splitExerciseId: Long) {
        viewModelScope.launch { workoutRepository.removeExerciseFromSplit(splitExerciseId) }
    }

    fun duplicateSplitExercise(splitExerciseId: Long) {
        viewModelScope.launch { workoutRepository.duplicateSplitExercise(splitExerciseId) }
    }

    fun replaceSplitExercise(splitExerciseId: Long, newExercise: ExerciseEntity) {
        viewModelScope.launch { workoutRepository.replaceSplitExercise(splitExerciseId, newExercise) }
    }

    fun moveSplitExerciseToDay(splitExerciseId: Long, targetDayId: Long) {
        viewModelScope.launch { workoutRepository.moveSplitExerciseToDay(splitExerciseId, targetDayId) }
    }

    fun updateSplitExerciseDetails(
        splitExerciseId: Long,
        name: String,
        muscleGroup: String,
        muscleHead: String,
        secondaryMusclesCsv: String,
        equipment: String,
        notes: String,
        restSeconds: Int
    ) {
        viewModelScope.launch {
            workoutRepository.updateSplitExerciseDetails(
                splitExerciseId, name, muscleGroup, muscleHead, secondaryMusclesCsv, equipment, notes, restSeconds
            )
        }
    }

    fun linkExercisesAsSuperset(firstSplitExerciseId: Long, secondSplitExerciseId: Long) {
        viewModelScope.launch { workoutRepository.linkSuperset(firstSplitExerciseId, secondSplitExerciseId) }
    }

    fun unlinkSuperset(splitExerciseId: Long) {
        viewModelScope.launch { workoutRepository.unlinkSuperset(splitExerciseId) }
    }

    fun moveSplitExercise(splitDayId: Long, splitExerciseId: Long, moveUp: Boolean) {
        viewModelScope.launch { workoutRepository.moveSplitExercise(splitDayId, splitExerciseId, moveUp) }
    }

    fun reorderSplitExercises(splitDayId: Long, orderedExerciseIds: List<Long>) {
        viewModelScope.launch { workoutRepository.reorderSplitExercises(splitDayId, orderedExerciseIds) }
    }

    // ---- SPLIT SET TEMPLATE EDITING ----

    fun addSplitSet(
        splitExerciseId: Long,
        setType: SetType = SetType.WORKING,
        targetReps: Int? = null,
        targetWeightKg: Double? = null,
        targetRpe: Double? = null,
        tempo: String = ""
    ) {
        viewModelScope.launch {
            workoutRepository.addSplitSet(
                splitExerciseId = splitExerciseId,
                setType = setType.name,
                targetReps = targetReps,
                targetWeightKg = targetWeightKg,
                targetRpe = targetRpe,
                tempo = tempo
            )
        }
    }

    fun duplicateSplitSet(setId: Long) {
        viewModelScope.launch { workoutRepository.duplicateSplitSet(setId) }
    }

    fun updateSplitSet(set: SplitSetTemplateEntity) {
        viewModelScope.launch { workoutRepository.updateSplitSet(set) }
    }

    fun deleteSplitSet(setId: Long) {
        viewModelScope.launch { workoutRepository.deleteSplitSet(setId) }
    }

    // ---- EXERCISE LIBRARY: CUSTOM & BUILT-IN OVERRIDES ----

    fun createCustomExercise(
        name: String,
        muscleGroup: String,
        muscleHead: String,
        secondaryMuscles: String = "",
        equipment: String = "Barbell",
        mechanic: String = "Compound",
        instructions: String = "",
        addToSplitDayId: Long? = null
    ) {
        viewModelScope.launch {
            val created = workoutRepository.createCustomExercise(
                name, muscleGroup, muscleHead, secondaryMuscles, equipment, mechanic, instructions
            )
            if (addToSplitDayId != null) {
                workoutRepository.addExerciseToSplitDay(addToSplitDayId, created, uiState.value.trainingGoal)
            }
        }
    }

    fun saveExerciseOverride(
        exerciseId: String,
        name: String,
        muscleGroup: String,
        muscleHead: String,
        secondaryMuscles: String,
        equipment: String,
        mechanic: String,
        instructions: String,
        defaultRestSeconds: Int
    ) {
        viewModelScope.launch {
            workoutRepository.saveExerciseOverride(
                exerciseId, name, muscleGroup, muscleHead, secondaryMuscles, equipment, mechanic, instructions, defaultRestSeconds
            )
        }
    }

    fun resetExerciseOverride(exerciseId: String) {
        viewModelScope.launch { workoutRepository.resetExerciseOverride(exerciseId) }
    }

    // ---- GOAL PROFILES & PREVIEW DIFF ----

    fun saveGoalProfile(profile: GoalRepProfileEntity) {
        viewModelScope.launch { workoutRepository.saveGoalProfile(profile) }
    }

    fun previewGoalSwitch(goalKey: String) {
        viewModelScope.launch {
            pendingGoalDiffFlow.value = workoutRepository.computeGoalSwitchDiff(goalKey)
        }
    }

    fun confirmGoalSwitch() {
        val pending = pendingGoalDiffFlow.value ?: return
        val goalKey = pending.first.goalKey
        viewModelScope.launch {
            val goalEnum = runCatching { TrainingGoal.valueOf(goalKey) }.getOrDefault(TrainingGoal.HYPERTROPHY)
            val goalPreset = TrainingTuningCalculator.recommendedTargetsFor(goalEnum)
            val cur = userProfileRepository.getProfileOnce()
            userProfileRepository.saveProfile(
                cur.copy(
                    trainingGoal = goalEnum.name,
                    nutritionGoal = goalPreset.nutritionGoal.name,
                    proteinPerKg = goalPreset.proteinPerKg,
                    waterMlPerKg = goalPreset.waterMlPerKg,
                    stepGoal = goalPreset.stepGoal
                )
            )
            workoutRepository.applyGoalProfileToSplit(goalKey)
            pendingGoalDiffFlow.value = null
        }
    }

    fun dismissGoalDiff() {
        pendingGoalDiffFlow.value = null
    }

    fun importSplitText(rawText: String) {
        viewModelScope.launch { workoutRepository.importSplitFromText(rawText) }
    }

    fun applySplitPreset(preset: SplitPreset) {
        viewModelScope.launch { workoutRepository.applySplitPreset(preset) }
    }

    fun selectSport(sport: SportDiscipline) {
        viewModelScope.launch {
            workoutRepository.ensureSportExercisesSeeded()
            val cur = userProfileRepository.getProfileOnce()
            userProfileRepository.saveProfile(cur.copy(sportType = sport.name))
        }
    }

    // ---- AI WORKOUT COACH ----

    fun selectCoachFocus(focus: WorkoutFocusOption) {
        coachFocusFlow.value = focus
    }

    fun dismissCoachStatus() {
        coachStatusFlow.value = null
    }

    fun generateAiWorkoutSuggestion() {
        coachJob?.cancel()
        coachJob = viewModelScope.launch {
            coachStateFlow.value = AiWorkoutCoachUiState.Loading
            coachStatusFlow.value = null
            val profile = userProfileRepository.getProfileOnce()
            val curState = uiState.value
            val sex = runCatching { Sex.valueOf(profile.sex) }.getOrDefault(Sex.MALE)
            val activity = runCatching { ActivityLevel.valueOf(profile.activityLevel) }
                .getOrDefault(ActivityLevel.MODERATE)
            val goal = runCatching { TrainingGoal.valueOf(profile.trainingGoal) }
                .getOrDefault(TrainingGoal.HYPERTROPHY)
            val sport = runCatching { SportDiscipline.valueOf(profile.sportType) }
                .getOrDefault(SportDiscipline.NONE)
            val weeklySummary = if (curState.weeklyVolume.isEmpty()) {
                "No sets logged in last 7 days"
            } else {
                curState.weeklyVolume.joinToString(", ") { "${it.muscleGroup}: ${it.hardSets} sets (${it.status.name.lowercase()})" }
            }
            val input = WorkoutProfileInput(
                age = profile.age,
                sex = sex,
                weightKg = profile.weightKg,
                heightCm = profile.heightCm,
                activityLevel = activity,
                trainingGoal = goal,
                sportDiscipline = sport,
                weeklyVolumeSummary = weeklySummary,
                focusOption = coachFocusFlow.value
            )
            val result = workoutCoach.suggestWorkout(input)
            result.fold(
                onSuccess = { suggestion ->
                    coachStateFlow.value = AiWorkoutCoachUiState.Success(suggestion)
                },
                onFailure = { err ->
                    coachStateFlow.value = AiWorkoutCoachUiState.Error(
                        err.message ?: "Could not generate workout suggestion right now."
                    )
                }
            )
        }
    }

    fun applyAiWorkoutToToday() {
        val success = coachStateFlow.value as? AiWorkoutCoachUiState.Success ?: return
        val suggestion = success.suggestion
        if (suggestion.exercises.isEmpty()) return
        viewModelScope.launch {
            val curState = uiState.value
            val goal = curState.trainingGoal
            val weightStep = if (curState.weightUnit == WeightUnit.KG) 2.5 else 2.26796
            val resolvedPairs = suggestion.exercises.map { spec ->
                workoutRepository.resolveOrCreateExercise(spec) to spec
            }
            val wasSessionAlreadyActive = curState.activeSession != null
            if (!wasSessionAlreadyActive) {
                workoutRepository.startCustomSession(suggestion.workoutTitle, goal)
                adHocExercisesFlow.value = emptyList()
                hiddenExerciseIdsFlow.value = emptySet()
                sessionConfigsFlow.value = emptyMap()
            }

            val existingIds = if (wasSessionAlreadyActive) {
                curState.activeBlocks.map { it.exerciseId }.toSet()
            } else {
                emptySet()
            }
            val toAppend = resolvedPairs.filter { (entity, _) -> entity.id !in existingIds }
                .distinctBy { (entity, _) -> entity.id }
            val currentAdHoc = adHocExercisesFlow.value.toMutableList()
            val updatedConfigs = sessionConfigsFlow.value.toMutableMap()
            toAppend.forEach { (entity, spec) ->
                if (currentAdHoc.none { it.id == entity.id }) {
                    currentAdHoc.add(entity)
                }
                updatedConfigs[entity.id] = ExerciseSessionConfig(
                    targetSets = spec.sets,
                    repMin = spec.repMin,
                    repMax = spec.repMax,
                    restSeconds = spec.restSeconds,
                    weightStepKg = weightStep,
                    note = spec.notes
                )
            }
            adHocExercisesFlow.value = currentAdHoc
            sessionConfigsFlow.value = updatedConfigs
            if (!wasSessionAlreadyActive) {
                selectedActiveExerciseIdFlow.value = resolvedPairs.firstOrNull()?.first?.id
            }
            preloadPreviousDataByIds(resolvedPairs.map { it.first.id }, goal)
            coachStatusFlow.value = if (wasSessionAlreadyActive) {
                "Added ${toAppend.size} AI exercises to Today's workout."
            } else {
                "Started \"${suggestion.workoutTitle}\" (${resolvedPairs.size} exercises)."
            }
        }
    }

    fun saveAiWorkoutToSplit() {
        val success = coachStateFlow.value as? AiWorkoutCoachUiState.Success ?: return
        val suggestion = success.suggestion
        if (suggestion.exercises.isEmpty()) return
        viewModelScope.launch {
            val resolvedPairs = suggestion.exercises.map { spec ->
                workoutRepository.resolveOrCreateExercise(spec) to spec
            }
            workoutRepository.saveAiWorkoutAsSplitDay(suggestion, resolvedPairs)
            coachStatusFlow.value = "Saved \"${suggestion.workoutTitle}\" to your Split."
        }
    }

    class Factory(
        private val workoutRepository: WorkoutRepository,
        private val userProfileRepository: UserProfileRepository,
        private val mediaControlRepository: MediaControlRepository,
        private val workoutCoach: WorkoutCoach = FirebaseAiWorkoutCoachClient(),
        private val onScheduleAutoFinish: (Long) -> Unit = {},
        private val onCancelAutoFinish: () -> Unit = {}
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WorkoutViewModel(
                workoutRepository = workoutRepository,
                userProfileRepository = userProfileRepository,
                mediaControlRepository = mediaControlRepository,
                workoutCoach = workoutCoach,
                onScheduleAutoFinish = onScheduleAutoFinish,
                onCancelAutoFinish = onCancelAutoFinish
            ) as T
        }
    }
}
