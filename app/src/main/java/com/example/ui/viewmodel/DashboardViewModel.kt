package com.example.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.CycleLogEntity
import com.example.data.local.entity.FoodLogEntity
import com.example.data.local.entity.SplitDayEntity
import com.example.data.local.entity.StepRecordEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.local.entity.WaterLogEntity
import com.example.data.local.entity.WaterScheduleStateEntity
import com.example.data.local.entity.WorkoutSessionEntity
import com.example.data.local.entity.WorkoutSetEntity
import com.example.data.repository.NutritionRepository
import com.example.data.repository.ProgressAndCycleRepository
import com.example.data.repository.StepRepository
import com.example.data.repository.UserProfileRepository
import com.example.data.repository.WaterRepository
import com.example.data.repository.WorkoutRepository
import com.example.domain.calculator.CalorieBurnCalculator
import com.example.domain.calculator.CycleCalculator
import com.example.domain.calculator.CycleSummary
import com.example.domain.calculator.DailyBurnPoint
import com.example.domain.calculator.MacroCalculator
import com.example.domain.calculator.TrainingTuningCalculator
import com.example.domain.calculator.WaterScheduleCalculator
import com.example.domain.model.ActivityLevel
import com.example.domain.model.MacroTargets
import com.example.domain.model.MuscleWeeklyVolume
import com.example.domain.model.NutritionGoal
import com.example.domain.model.SetRepPrescription
import com.example.domain.model.Sex
import com.example.domain.model.SportDiscipline
import com.example.domain.model.TrainingGoal
import com.example.domain.model.WaterDoseSlot
import com.example.steps.StepSensorManager
import com.example.water.WaterAlarmScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

@Immutable
data class TodayUiState(
    val profile: UserProfileEntity = UserProfileEntity(),
    val macroTargets: MacroTargets = MacroCalculator.calculate(
        27, Sex.MALE, 178.0, 76.0, ActivityLevel.MODERATE, NutritionGoal.MAINTAIN
    ),
    val consumedKcal: Int = 0,
    val consumedProteinG: Double = 0.0,
    val consumedCarbsG: Double = 0.0,
    val consumedFatG: Double = 0.0,
    val waterConsumedMl: Int = 0,
    val waterTargetMl: Int = 2500,
    val waterSchedule: WaterScheduleStateEntity? = null,
    val upcomingWaterSlots: List<WaterDoseSlot> = emptyList(),
    val waterLogs: List<WaterLogEntity> = emptyList(),
    val stepsToday: Long = 0L,
    val stepGoal: Int = 9000,
    val isStepSensorAvailable: Boolean = true,
    val canScheduleExactAlarms: Boolean = true,
    val splitDays: List<SplitDayEntity> = emptyList(),
    val hasActiveWorkout: Boolean = false,
    val prescription: SetRepPrescription = TrainingTuningCalculator.prescriptionFor(TrainingGoal.HYPERTROPHY),
    val weeklyVolume: List<MuscleWeeklyVolume> = emptyList(),
    val recentSteps: List<StepRecordEntity> = emptyList(),
    val cycleSummary: CycleSummary? = null,
    val stepBurnKcal: Int = 0,
    val workoutBurnKcal: Int = 0,
    val totalBurnKcal: Int = 0,
    val netKcal: Int = 0,
    val recentDailyBurn: List<DailyBurnPoint> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(
    private val userProfileRepository: UserProfileRepository,
    private val nutritionRepository: NutritionRepository,
    private val waterRepository: WaterRepository,
    private val stepRepository: StepRepository,
    private val workoutRepository: WorkoutRepository,
    private val progressAndCycleRepository: ProgressAndCycleRepository,
    private val stepSensorManager: StepSensorManager,
    private val waterAlarmScheduler: WaterAlarmScheduler
) : ViewModel() {

    private var stepListenerJob: Job? = null
    private val upcomingSlotsFlow = MutableStateFlow<List<WaterDoseSlot>>(emptyList())
    private val exactAlarmGrantedFlow = MutableStateFlow(waterAlarmScheduler.canScheduleExactAlarms())

    private val activeWorkoutSetsFlow = workoutRepository.observeActiveSession().flatMapLatest { session ->
        if (session == null) flowOf(emptyList()) else workoutRepository.observeSetsForSession(session.id)
    }

    private val activeTickFlow = workoutRepository.observeActiveSession().flatMapLatest { session ->
        if (session == null) {
            flowOf(0L)
        } else {
            flow {
                while (true) {
                    emit(System.currentTimeMillis())
                    delay(15_000L)
                }
            }
        }
    }

    private data class WorkoutActivitySnapshot(
        val splitDays: List<SplitDayEntity>,
        val activeSession: WorkoutSessionEntity?,
        val activeSets: List<WorkoutSetEntity>,
        val completedSessions: List<WorkoutSessionEntity>,
        val historySets: List<WorkoutSetEntity>,
        val weeklyVolume: List<MuscleWeeklyVolume>,
        val tickMs: Long
    )

    private val workoutActivityFlow = combine(
        workoutRepository.observeSplitDays(),
        workoutRepository.observeActiveSession(),
        activeWorkoutSetsFlow,
        workoutRepository.observeCompletedSessions(),
        workoutRepository.observeRecentHistorySets(),
        workoutRepository.observeWeeklyVolume(),
        activeTickFlow
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val splitDays = arr[0] as List<SplitDayEntity>
        val activeSession = arr[1] as WorkoutSessionEntity?
        @Suppress("UNCHECKED_CAST")
        val activeSets = arr[2] as List<WorkoutSetEntity>
        @Suppress("UNCHECKED_CAST")
        val completedSessions = arr[3] as List<WorkoutSessionEntity>
        @Suppress("UNCHECKED_CAST")
        val historySets = arr[4] as List<WorkoutSetEntity>
        @Suppress("UNCHECKED_CAST")
        val weeklyVolume = arr[5] as List<MuscleWeeklyVolume>
        val tickMs = arr[6] as Long
        WorkoutActivitySnapshot(
            splitDays = splitDays,
            activeSession = activeSession,
            activeSets = activeSets,
            completedSessions = completedSessions,
            historySets = historySets,
            weeklyVolume = weeklyVolume,
            tickMs = tickMs
        )
    }

    val uiState: StateFlow<TodayUiState> = combine(
        userProfileRepository.observeProfile(),
        nutritionRepository.observeTodayLogs(),
        waterRepository.observeTodayTotalMl(),
        waterRepository.observeTodaySchedule(),
        waterRepository.observeTodayLogs(),
        stepRepository.observeTodaySteps(),
        stepRepository.observeRecentSteps(),
        progressAndCycleRepository.observeCycleLogs(),
        upcomingSlotsFlow,
        exactAlarmGrantedFlow,
        workoutActivityFlow
    ) { values ->
        val profile = values[0] as UserProfileEntity
        @Suppress("UNCHECKED_CAST")
        val foodLogs = values[1] as List<FoodLogEntity>
        val waterMl = values[2] as Int
        val waterState = values[3] as WaterScheduleStateEntity?
        @Suppress("UNCHECKED_CAST")
        val waterLogs = values[4] as List<WaterLogEntity>
        val stepRecord = values[5] as StepRecordEntity?
        @Suppress("UNCHECKED_CAST")
        val recentSteps = values[6] as List<StepRecordEntity>
        @Suppress("UNCHECKED_CAST")
        val cycleLogs = values[7] as List<CycleLogEntity>
        @Suppress("UNCHECKED_CAST")
        val slots = values[8] as List<WaterDoseSlot>
        val canExact = values[9] as Boolean
        val workoutSnap = values[10] as WorkoutActivitySnapshot

        val sex = runCatching { Sex.valueOf(profile.sex) }.getOrDefault(Sex.MALE)
        val activity = runCatching { ActivityLevel.valueOf(profile.activityLevel) }
            .getOrDefault(ActivityLevel.MODERATE)
        val nGoal = runCatching { NutritionGoal.valueOf(profile.nutritionGoal) }
            .getOrDefault(NutritionGoal.MAINTAIN)
        val tGoal = runCatching { TrainingGoal.valueOf(profile.trainingGoal) }
            .getOrDefault(TrainingGoal.HYPERTROPHY)

        val macros = MacroCalculator.calculate(
            age = profile.age,
            sex = sex,
            heightCm = profile.heightCm,
            weightKg = profile.weightKg,
            activityLevel = activity,
            nutritionGoal = nGoal,
            cutDeficitPct = profile.cutDeficitPct,
            proteinPerKg = profile.proteinPerKg,
            customKcalTarget = profile.customKcalTarget,
            customProteinTargetG = profile.customProteinTargetG
        )
        val waterTarget = waterState?.targetMl ?: WaterScheduleCalculator.dailyTargetMl(
            profile.weightKg,
            profile.waterMlPerKg
        )
        val cycleSummary = if (sex == Sex.FEMALE && profile.trackCycle == 1) {
            CycleCalculator.summarize(
                logs = cycleLogs,
                cycleLengthDays = profile.cycleLengthDays,
                periodLengthDays = profile.periodLengthDays
            )
        } else {
            null
        }

        val consumedKcal = foodLogs.sumOf { it.kcal }
        val stepsToday = stepRecord?.stepsToday ?: 0L
        val todayEpochDay = LocalDate.now().toEpochDay()
        val nowMs = if (workoutSnap.tickMs > 0L) workoutSnap.tickMs else System.currentTimeMillis()
        val setsBySession = workoutSnap.historySets.groupBy { it.sessionId }

        val dailyBurn = CalorieBurnCalculator.summarizeDailyEnergyBalance(
            epochDay = todayEpochDay,
            consumedKcal = consumedKcal,
            stepsToday = stepsToday,
            weightKg = profile.weightKg,
            heightCm = profile.heightCm,
            sex = sex,
            completedSessions = workoutSnap.completedSessions,
            historySetsBySession = setsBySession,
            activeSession = workoutSnap.activeSession,
            activeSets = workoutSnap.activeSets,
            nowEpochMs = nowMs
        )
        val dailyBurnSeries = CalorieBurnCalculator.buildRecentDailyBurnSeries(
            todayEpochDay = todayEpochDay,
            days = 7,
            recentSteps = recentSteps,
            weightKg = profile.weightKg,
            heightCm = profile.heightCm,
            sex = sex,
            completedSessions = workoutSnap.completedSessions,
            historySetsBySession = setsBySession,
            activeSession = workoutSnap.activeSession,
            activeSets = workoutSnap.activeSets,
            nowEpochMs = nowMs
        )

        TodayUiState(
            profile = profile,
            macroTargets = macros,
            consumedKcal = consumedKcal,
            consumedProteinG = foodLogs.sumOf { it.proteinG },
            consumedCarbsG = foodLogs.sumOf { it.carbsG },
            consumedFatG = foodLogs.sumOf { it.fatG },
            waterConsumedMl = waterMl,
            waterTargetMl = waterTarget,
            waterSchedule = waterState,
            upcomingWaterSlots = slots,
            waterLogs = waterLogs,
            stepsToday = stepsToday,
            stepGoal = profile.stepGoal,
            isStepSensorAvailable = stepSensorManager.isSensorAvailable(),
            canScheduleExactAlarms = canExact,
            splitDays = workoutSnap.splitDays,
            hasActiveWorkout = workoutSnap.activeSession != null,
            prescription = TrainingTuningCalculator.prescriptionFor(tGoal),
            weeklyVolume = workoutSnap.weeklyVolume,
            recentSteps = recentSteps,
            cycleSummary = cycleSummary,
            stepBurnKcal = dailyBurn.stepBurnKcal,
            workoutBurnKcal = dailyBurn.workoutBurnKcal,
            totalBurnKcal = dailyBurn.totalActiveBurnKcal,
            netKcal = dailyBurn.netKcal,
            recentDailyBurn = dailyBurnSeries
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState()
    )

    init {
        refreshWaterSlots()
    }

    fun startForegroundStepListener() {
        if (stepListenerJob?.isActive == true) return
        stepListenerJob = viewModelScope.launch {
            stepSensorManager.observeHardwareCounter().collect { counter ->
                stepRepository.recordHardwareCounter(counter)
            }
        }
    }

    fun refreshPermissionsState() {
        exactAlarmGrantedFlow.value = waterAlarmScheduler.canScheduleExactAlarms()
    }

    fun refreshWaterSlots() {
        viewModelScope.launch {
            upcomingSlotsFlow.value = waterRepository.computeTodaySlots()
        }
    }

    fun logWater(amountMl: Int) {
        viewModelScope.launch {
            waterRepository.logWater(amountMl, source = "app_quick_tap")
            upcomingSlotsFlow.value = waterRepository.computeTodaySlots()
        }
    }

    fun deleteWaterLog(id: Long) {
        viewModelScope.launch {
            waterRepository.deleteWaterLog(id)
            upcomingSlotsFlow.value = waterRepository.computeTodaySlots()
        }
    }

    fun markWakeUpNow() {
        viewModelScope.launch {
            waterRepository.markWakeUpNow(manualOverride = true)
            upcomingSlotsFlow.value = waterRepository.computeTodaySlots()
        }
    }

    fun setWakeTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            waterRepository.setWakeTimeMinutes((hour * 60) + minute, manualOverride = true)
            upcomingSlotsFlow.value = waterRepository.computeTodaySlots()
        }
    }

    fun setSleepSchedule(wakeMinutes: Int, bedMinutes: Int) {
        viewModelScope.launch {
            waterRepository.setSleepSchedule(
                wakeMinutes = wakeMinutes,
                bedMinutes = bedMinutes,
                manualOverride = true
            )
            upcomingSlotsFlow.value = waterRepository.computeTodaySlots()
        }
    }

    fun completeOnboarding(
        displayName: String,
        age: Int,
        sex: Sex,
        heightCm: Double,
        weightKg: Double,
        activityLevel: ActivityLevel,
        nutritionGoal: NutritionGoal,
        trainingGoal: TrainingGoal,
        sportDiscipline: SportDiscipline,
        wakeTime: LocalTime,
        bedTime: LocalTime,
        trackCycle: Boolean
    ) {
        viewModelScope.launch {
            val current = userProfileRepository.getProfileOnce()
            val cleanName = displayName.trim().ifBlank { "Athlete" }
            val goalTargets = TrainingTuningCalculator.recommendedTargetsFor(trainingGoal)
            userProfileRepository.saveProfile(
                current.copy(
                    displayName = cleanName,
                    age = age,
                    sex = sex.name,
                    heightCm = heightCm,
                    weightKg = weightKg,
                    activityLevel = activityLevel.name,
                    nutritionGoal = nutritionGoal.name,
                    trainingGoal = trainingGoal.name,
                    proteinPerKg = goalTargets.proteinPerKg,
                    waterMlPerKg = goalTargets.waterMlPerKg,
                    stepGoal = goalTargets.stepGoal,
                    sportType = sportDiscipline.name,
                    wakeTimeMinutes = wakeTime.hour * 60 + wakeTime.minute,
                    bedTimeMinutes = bedTime.hour * 60 + bedTime.minute,
                    trackCycle = if (sex == Sex.FEMALE && trackCycle) 1 else 0,
                    hasCompletedOnboarding = 1
                )
            )
            waterRepository.rescheduleFromCurrentState()
            refreshWaterSlots()
        }
    }

    class Factory(
        private val userProfileRepository: UserProfileRepository,
        private val nutritionRepository: NutritionRepository,
        private val waterRepository: WaterRepository,
        private val stepRepository: StepRepository,
        private val workoutRepository: WorkoutRepository,
        private val progressAndCycleRepository: ProgressAndCycleRepository,
        private val stepSensorManager: StepSensorManager,
        private val waterAlarmScheduler: WaterAlarmScheduler
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(
                userProfileRepository,
                nutritionRepository,
                waterRepository,
                stepRepository,
                workoutRepository,
                progressAndCycleRepository,
                stepSensorManager,
                waterAlarmScheduler
            ) as T
        }
    }
}
