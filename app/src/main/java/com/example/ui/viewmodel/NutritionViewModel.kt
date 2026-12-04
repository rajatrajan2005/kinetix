package com.example.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.DietOptimizeAiInput
import com.example.ai.DietOptimizerAi
import com.example.ai.FirebaseAiDietOptimizerClient
import com.example.ai.FirebaseAiMealEstimatorClient
import com.example.ai.FirebaseAiMealPlannerClient
import com.example.ai.MealEstimateResult
import com.example.ai.MealEstimator
import com.example.ai.MealPlanProfileInput
import com.example.ai.MealPlanner
import com.example.ai.SuggestedPlanMeal
import com.example.ai.TailoredMealPlan
import com.example.data.local.entity.EverydayDietItemEntity
import com.example.data.local.entity.FoodItemCacheEntity
import com.example.data.local.entity.FoodLogEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.repository.NutritionRepository
import com.example.domain.calculator.DayNutritionSummary
import com.example.domain.calculator.DietOptimizationPlan
import com.example.domain.calculator.DietOptimizerEngine
import com.example.domain.calculator.DietaryPreferenceOverride
import com.example.domain.calculator.MacroCalculator
import com.example.domain.calculator.MacroSummary
import com.example.domain.calculator.MealBuilderIngredient
import com.example.domain.calculator.MealBuilderSummary
import com.example.domain.calculator.MealCalculatorEngine
import com.example.domain.calculator.ResolvedDietaryMode
import com.example.domain.model.ActivityLevel
import com.example.domain.model.MacroTargets
import com.example.domain.model.MealSlot
import com.example.domain.model.NutritionGoal
import com.example.domain.model.Sex
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

sealed interface MealAiEstimateUiState {
    data object Idle : MealAiEstimateUiState
    data object Loading : MealAiEstimateUiState
    data class Success(val result: MealEstimateResult) : MealAiEstimateUiState
    data class Error(val message: String) : MealAiEstimateUiState
}

@Immutable
data class MealCalculatorUiState(
    val description: String = "",
    val servings: Int = 1,
    val aiState: MealAiEstimateUiState = MealAiEstimateUiState.Idle,
    val ingredients: List<MealBuilderIngredient> = emptyList(),
    val mealName: String = "",
    val mealSlot: MealSlot = MealSlot.LUNCH,
    val kcalText: String = "",
    val proteinText: String = "",
    val carbsText: String = "",
    val fatText: String = "",
    val statusMessage: String? = null
) {
    val builderSummary: MealBuilderSummary
        get() = MealCalculatorEngine.summarize(ingredients)
}

sealed interface MealPlanAiUiState {
    data object Idle : MealPlanAiUiState
    data object Loading : MealPlanAiUiState
    data class Success(val plan: TailoredMealPlan) : MealPlanAiUiState
    data class Error(val message: String) : MealPlanAiUiState
}

@Immutable
data class DietOptimizerUiState(
    val templateItems: List<EverydayDietItemEntity> = emptyList(),
    val preferenceOverride: DietaryPreferenceOverride = DietaryPreferenceOverride.AUTO,
    val inferredMode: ResolvedDietaryMode = ResolvedDietaryMode.VEG,
    val effectiveMode: ResolvedDietaryMode = ResolvedDietaryMode.VEG,
    val baselineTotals: MacroSummary = MacroSummary(),
    val optimizationPlan: DietOptimizationPlan? = null,
    val acceptedSwapIds: Set<String> = emptySet(),
    val latestImportableEpochDay: Long? = null,
    val recentLoggedDays: List<DayNutritionSummary> = emptyList(),
    val todayEpochDay: Long = LocalDate.now().toEpochDay(),
    val statusMessage: String? = null,
    val catalogFoods: List<FoodItemCacheEntity> = emptyList(),
    val activityLevelLabel: String = ActivityLevel.MODERATE.label,
    val nutritionGoalLabel: String = NutritionGoal.MAINTAIN.label,
    val optimizeFocusText: String = "",
    val isOptimizing: Boolean = false,
    val optimizeError: String? = null,
    val mealPlanFocusText: String = "",
    val mealPlanState: MealPlanAiUiState = MealPlanAiUiState.Idle
) {
    val optimizedTotals: MacroSummary?
        get() = optimizationPlan?.totalsWithAcceptedSwaps(acceptedSwapIds)

    val yesterdaySummary: DayNutritionSummary?
        get() = recentLoggedDays.firstOrNull { it.epochDay == todayEpochDay - 1L }
}

@Immutable
data class NutritionUiState(
    val targets: MacroTargets = MacroCalculator.calculate(
        27, Sex.MALE, 178.0, 76.0, ActivityLevel.MODERATE, NutritionGoal.MAINTAIN
    ),
    val todayEpochDay: Long = LocalDate.now().toEpochDay(),
    val selectedEpochDay: Long = LocalDate.now().toEpochDay(),
    val selectedDayLogs: List<FoodLogEntity> = emptyList(),
    val todayLogs: List<FoodLogEntity> = emptyList(),
    val recentLoggedDays: List<DayNutritionSummary> = emptyList(),
    val historyStatusMessage: String? = null,
    val recentFoods: List<FoodItemCacheEntity> = emptyList(),
    val customFoods: List<FoodItemCacheEntity> = emptyList(),
    val searchResults: List<FoodItemCacheEntity> = emptyList(),
    val query: String = "",
    val isRefreshingRemote: Boolean = false,
    val remoteError: String? = null,
    val optimizer: DietOptimizerUiState = DietOptimizerUiState(),
    val calculator: MealCalculatorUiState = MealCalculatorUiState()
) {
    val consumedKcal: Int get() = selectedDayLogs.sumOf { it.kcal }
    val consumedProteinG: Double get() = selectedDayLogs.sumOf { it.proteinG }
    val consumedCarbsG: Double get() = selectedDayLogs.sumOf { it.carbsG }
    val consumedFatG: Double get() = selectedDayLogs.sumOf { it.fatG }
    val isViewingToday: Boolean get() = selectedEpochDay == todayEpochDay
    val yesterdaySummary: DayNutritionSummary?
        get() = recentLoggedDays.firstOrNull { it.epochDay == todayEpochDay - 1L }
}

@OptIn(ExperimentalCoroutinesApi::class)
class NutritionViewModel(
    private val nutritionRepository: NutritionRepository,
    private val mealEstimator: MealEstimator = FirebaseAiMealEstimatorClient(),
    private val mealPlanner: MealPlanner = FirebaseAiMealPlannerClient(),
    private val dietOptimizerAi: DietOptimizerAi = FirebaseAiDietOptimizerClient()
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val refreshingFlow = MutableStateFlow(false)
    private val remoteErrorFlow = MutableStateFlow<String?>(null)
    private val selectedEpochDayFlow = MutableStateFlow(LocalDate.now().toEpochDay())
    private val historyStatusFlow = MutableStateFlow<String?>(null)
    private val aiOptimizationPlanFlow = MutableStateFlow<DietOptimizationPlan?>(null)
    private val isOptimizingFlow = MutableStateFlow(false)
    private val optimizeErrorFlow = MutableStateFlow<String?>(null)
    private val optimizeFocusFlow = MutableStateFlow("")
    private val acceptedSwapIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    private val optimizerStatusFlow = MutableStateFlow<String?>(null)
    private val calculatorStateFlow = MutableStateFlow(MealCalculatorUiState())
    private val mealPlanFocusFlow = MutableStateFlow("")
    private val mealPlanStateFlow = MutableStateFlow<MealPlanAiUiState>(MealPlanAiUiState.Idle)

    private var searchJob: Job? = null
    private var aiEstimateJob: Job? = null
    private var mealPlanJob: Job? = null
    private var optimizeJob: Job? = null

    private val cachedSearchFlow = queryFlow.flatMapLatest { q ->
        nutritionRepository.observeCachedFoods(q)
    }

    private val selectedDayLogsFlow = selectedEpochDayFlow.flatMapLatest { day ->
        nutritionRepository.observeTodayLogs(day)
    }

    init {
        viewModelScope.launch {
            nutritionRepository.ensureDefaultIndianFoodsSeeded()
        }
    }

    private val searchMetaFlow = combine(
        cachedSearchFlow,
        queryFlow,
        refreshingFlow,
        remoteErrorFlow
    ) { cached, q, refreshing, error ->
        SearchMeta(cached, q, refreshing, error)
    }

    private val dayHistorySliceFlow = combine(
        nutritionRepository.observeMacroTargets(),
        nutritionRepository.observeTodayLogs(),
        selectedEpochDayFlow,
        selectedDayLogsFlow,
        nutritionRepository.observeRecentLoggedDays(days = 30)
    ) { targets, todayLogs, selectedDay, selectedLogs, recentDays ->
        DayHistorySlice(
            targets = targets,
            todayLogs = todayLogs,
            selectedEpochDay = selectedDay,
            selectedDayLogs = selectedLogs,
            recentLoggedDays = recentDays
        )
    }

    private val coreNutritionFlow = combine(
        dayHistorySliceFlow,
        nutritionRepository.observeRecentFoods(),
        nutritionRepository.observeCustomFoods(),
        searchMetaFlow,
        historyStatusFlow
    ) { dayHistory, recents, customs, searchMeta, historyStatus ->
        CoreNutritionSlice(dayHistory, recents, customs, searchMeta, historyStatus)
    }

    private val aiOptimizeSliceFlow = combine(
        aiOptimizationPlanFlow,
        isOptimizingFlow,
        optimizeErrorFlow,
        optimizeFocusFlow,
        acceptedSwapIdsFlow
    ) { aiPlan, isOptimizing, optimizeError, optimizeFocus, acceptedSwaps ->
        AiOptimizeSlice(aiPlan, isOptimizing, optimizeError, optimizeFocus, acceptedSwaps)
    }

    private val optimizerInputFlow = combine(
        nutritionRepository.observeEverydayDietItems(),
        nutritionRepository.observeDietaryPreference(),
        nutritionRepository.observeLatestLoggedEpochDay(),
        aiOptimizeSliceFlow
    ) { items, pref, latestDay, aiSlice ->
        OptimizerInputs(items, pref, latestDay, aiSlice)
    }

    private val mealPlanSliceFlow = combine(
        mealPlanFocusFlow,
        mealPlanStateFlow,
        nutritionRepository.observeUserProfile()
    ) { focus, aiPlanState, profile ->
        Triple(focus, aiPlanState, profile)
    }

    private val optimizerMetaFlow = combine(
        optimizerInputFlow,
        nutritionRepository.observeCachedFoods(""),
        optimizerStatusFlow,
        mealPlanSliceFlow
    ) { optIn, catalogFoods, statusMsg, mealPlanSlice ->
        OptimizerMeta(optIn, catalogFoods, statusMsg, mealPlanSlice.first, mealPlanSlice.second, mealPlanSlice.third)
    }

    val uiState: StateFlow<NutritionUiState> = combine(
        coreNutritionFlow,
        optimizerMetaFlow,
        calculatorStateFlow
    ) { core, optMeta, calcState ->
        val optIn = optMeta.inputs
        val today = LocalDate.now().toEpochDay()
        val inferred = DietOptimizerEngine.inferDietaryMode(optIn.items)
        val effective = DietOptimizerEngine.resolveDietaryMode(optIn.items, optIn.pref)
        val baseline = DietOptimizerEngine.summarizeItems(optIn.items)
        val plan = if (optIn.items.isNotEmpty()) optIn.aiSlice.plan else null
        val validAccepted = if (plan != null) {
            optIn.aiSlice.acceptedSwaps.intersect(plan.smartSwaps.map { it.id }.toSet())
        } else {
            emptySet()
        }
        val activityEnum = runCatching { ActivityLevel.valueOf(optMeta.profile.activityLevel) }
            .getOrDefault(ActivityLevel.MODERATE)
        val nutritionGoalEnum = runCatching { NutritionGoal.valueOf(optMeta.profile.nutritionGoal) }
            .getOrDefault(NutritionGoal.MAINTAIN)

        NutritionUiState(
            targets = core.dayHistory.targets,
            todayEpochDay = today,
            selectedEpochDay = core.dayHistory.selectedEpochDay,
            selectedDayLogs = core.dayHistory.selectedDayLogs,
            todayLogs = core.dayHistory.todayLogs,
            recentLoggedDays = core.dayHistory.recentLoggedDays,
            historyStatusMessage = core.historyStatus,
            recentFoods = core.recents,
            customFoods = core.customs,
            searchResults = core.searchMeta.cached,
            query = core.searchMeta.query,
            isRefreshingRemote = core.searchMeta.refreshing,
            remoteError = core.searchMeta.error,
            optimizer = DietOptimizerUiState(
                templateItems = optIn.items,
                preferenceOverride = optIn.pref,
                inferredMode = inferred,
                effectiveMode = effective,
                baselineTotals = baseline,
                optimizationPlan = plan,
                acceptedSwapIds = validAccepted,
                latestImportableEpochDay = optIn.latestDay,
                recentLoggedDays = core.dayHistory.recentLoggedDays,
                todayEpochDay = today,
                statusMessage = optMeta.statusMessage,
                catalogFoods = (core.customs + core.recents + optMeta.catalogFoods).distinctBy { it.barcodeOrKey },
                activityLevelLabel = activityEnum.label,
                nutritionGoalLabel = nutritionGoalEnum.label,
                optimizeFocusText = optIn.aiSlice.optimizeFocus,
                isOptimizing = optIn.aiSlice.isOptimizing,
                optimizeError = optIn.aiSlice.optimizeError,
                mealPlanFocusText = optMeta.mealPlanFocus,
                mealPlanState = optMeta.mealPlanState
            ),
            calculator = calcState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NutritionUiState()
    )

    // --- Day Switcher & History Actions ---

    fun selectDay(epochDay: Long) {
        selectedEpochDayFlow.value = epochDay
        historyStatusFlow.value = null
    }

    fun repeatYesterdayToToday() {
        repeatDayToToday(LocalDate.now().toEpochDay() - 1L)
    }

    fun repeatDayToToday(sourceEpochDay: Long) {
        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            val count = nutritionRepository.repeatDayLogsToTargetDay(sourceEpochDay, today)
            val label = MealCalculatorEngine.formatDayLabel(sourceEpochDay, today)
            if (count > 0) {
                selectedEpochDayFlow.value = today
                historyStatusFlow.value = "Copied $count meal(s) from $label to Today."
            } else {
                historyStatusFlow.value = "No logged meals found for $label."
            }
        }
    }

    fun copyMealToToday(log: FoodLogEntity) {
        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            nutritionRepository.copySingleLogToDay(log, today)
            historyStatusFlow.value = "Copied ${log.foodName} to Today."
        }
    }

    fun clearHistoryStatus() {
        historyStatusFlow.value = null
    }

    // --- Search & Food Logging Actions ---

    fun onQueryChanged(newQuery: String) {
        queryFlow.value = newQuery
        remoteErrorFlow.value = null
        searchJob?.cancel()
        if (newQuery.trim().length < 2) {
            refreshingFlow.value = false
            return
        }
        searchJob = viewModelScope.launch {
            delay(350L)
            refreshingFlow.value = true
            val result = nutritionRepository.refreshRemoteSearch(newQuery)
            result.onFailure { err ->
                remoteErrorFlow.value = err.message ?: "Offline · showing cached items"
            }
            refreshingFlow.value = false
        }
    }

    fun triggerImmediateRemoteSearch() {
        val q = queryFlow.value.trim()
        if (q.isBlank()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            refreshingFlow.value = true
            remoteErrorFlow.value = null
            val result = nutritionRepository.refreshRemoteSearch(q)
            result.onFailure { err ->
                remoteErrorFlow.value = err.message ?: "Offline · showing cached items"
            }
            refreshingFlow.value = false
        }
    }

    fun logFood(food: FoodItemCacheEntity, grams: Double, mealSlot: MealSlot) {
        viewModelScope.launch {
            nutritionRepository.logFood(food, grams, mealSlot, epochDay = selectedEpochDayFlow.value)
        }
    }

    fun addCustomFood(
        name: String,
        kcalPer100g: Double,
        proteinPer100g: Double,
        carbsPer100g: Double,
        fatPer100g: Double,
        gramsToLog: Double,
        mealSlot: MealSlot,
        alsoLog: Boolean = true
    ) {
        viewModelScope.launch {
            nutritionRepository.saveCustomFood(
                name = name,
                kcalPer100g = kcalPer100g,
                proteinPer100g = proteinPer100g,
                carbsPer100g = carbsPer100g,
                fatPer100g = fatPer100g,
                gramsToLog = gramsToLog,
                mealSlot = mealSlot,
                alsoLog = alsoLog,
                epochDay = selectedEpochDayFlow.value
            )
        }
    }

    fun addCustomMealTotals(
        name: String,
        totalKcal: Double,
        totalProteinG: Double,
        totalCarbsG: Double,
        totalFatG: Double,
        mealSlot: MealSlot,
        alsoLog: Boolean = true
    ) {
        viewModelScope.launch {
            nutritionRepository.saveCustomMealTotal(
                name = name,
                totalKcal = totalKcal,
                totalProteinG = totalProteinG,
                totalCarbsG = totalCarbsG,
                totalFatG = totalFatG,
                mealSlot = mealSlot,
                alsoLog = alsoLog,
                epochDay = selectedEpochDayFlow.value
            )
        }
    }

    fun deleteCustomFood(barcodeOrKey: String) {
        viewModelScope.launch {
            nutritionRepository.deleteCustomFood(barcodeOrKey)
        }
    }

    fun updateFoodLog(log: FoodLogEntity) {
        viewModelScope.launch {
            nutritionRepository.updateFoodLog(log)
        }
    }

    fun deleteLog(logId: Long) {
        viewModelScope.launch {
            nutritionRepository.deleteFoodLog(logId)
        }
    }

    // --- Meal Calculator & AI Estimator Actions ---

    fun updateCalcDescription(description: String) {
        calculatorStateFlow.update { it.copy(description = description) }
    }

    fun updateCalcServings(servings: Int) {
        calculatorStateFlow.update { it.copy(servings = servings.coerceIn(1, 10)) }
    }

    fun estimateMealWithAi() {
        val snapshot = calculatorStateFlow.value
        val clean = snapshot.description.trim()
        if (clean.isBlank()) {
            calculatorStateFlow.update {
                it.copy(aiState = MealAiEstimateUiState.Error("Describe your meal first (e.g. 2 rotis, dal, 3 boiled eggs)."))
            }
            return
        }
        aiEstimateJob?.cancel()
        aiEstimateJob = viewModelScope.launch {
            calculatorStateFlow.update {
                it.copy(aiState = MealAiEstimateUiState.Loading, statusMessage = null)
            }
            val result = mealEstimator.estimateMeal(clean, snapshot.servings)
            result.fold(
                onSuccess = { estimate ->
                    calculatorStateFlow.update { cur ->
                        cur.copy(
                            aiState = MealAiEstimateUiState.Success(estimate),
                            mealName = estimate.mealName,
                            kcalText = estimate.totalKcal.toString(),
                            proteinText = formatMacroField(estimate.proteinG),
                            carbsText = formatMacroField(estimate.carbsG),
                            fatText = formatMacroField(estimate.fatG),
                            statusMessage = "AI suggested ${estimate.totalKcal} kcal · P ${estimate.proteinG.roundToInt()}g · C ${estimate.carbsG.roundToInt()}g · F ${estimate.fatG.roundToInt()}g."
                        )
                    }
                },
                onFailure = { err ->
                    calculatorStateFlow.update { cur ->
                        cur.copy(
                            aiState = MealAiEstimateUiState.Error(
                                err.message ?: "Could not estimate meal macros right now."
                            )
                        )
                    }
                }
            )
        }
    }

    fun loadAiEstimateIntoBuilder() {
        val cur = calculatorStateFlow.value
        val success = cur.aiState as? MealAiEstimateUiState.Success ?: return
        val est = success.result
        if (est.ingredients.isEmpty()) return
        val now = System.nanoTime()
        val converted = est.ingredients.mapIndexed { idx, ing ->
            val g = ing.grams.coerceAtLeast(1.0)
            val factor = 100.0 / g
            MealBuilderIngredient(
                id = "ai_${now}_$idx",
                foodKey = "ai_ing_${ing.name.lowercase().replace(Regex("[^a-z0-9]"), "_")}",
                name = ing.name,
                kcalPer100g = ing.kcal * factor,
                proteinPer100g = ing.proteinG * factor,
                carbsPer100g = ing.carbsG * factor,
                fatPer100g = ing.fatG * factor,
                servingSizeG = g,
                servingLabel = "AI portion (${g.roundToInt()}g)",
                grams = g,
                isDirectTotal = false
            )
        }
        val merged = cur.ingredients + converted
        val summary = MealCalculatorEngine.summarize(merged)
        calculatorStateFlow.update {
            it.copy(
                ingredients = merged,
                mealName = it.mealName.ifBlank { est.mealName },
                kcalText = summary.totalKcal.toString(),
                proteinText = formatMacroField(summary.proteinG),
                carbsText = formatMacroField(summary.carbsG),
                fatText = formatMacroField(summary.fatG),
                statusMessage = "Loaded ${converted.size} ingredient(s) into the Meal Builder."
            )
        }
    }

    fun addIngredientToCalculator(food: FoodItemCacheEntity, servings: Double = 1.0) {
        val ingredient = MealCalculatorEngine.fromFoodCache(food, servings)
        calculatorStateFlow.update { cur ->
            val updated = cur.ingredients + ingredient
            val summary = MealCalculatorEngine.summarize(updated)
            cur.copy(
                ingredients = updated,
                kcalText = summary.totalKcal.toString(),
                proteinText = formatMacroField(summary.proteinG),
                carbsText = formatMacroField(summary.carbsG),
                fatText = formatMacroField(summary.fatG),
                statusMessage = null
            )
        }
    }

    fun stepCalculatorIngredient(ingredientId: String, deltaSteps: Int) {
        calculatorStateFlow.update { cur ->
            val updated = cur.ingredients.map { ing ->
                if (ing.id == ingredientId) {
                    ing.copy(grams = MealCalculatorEngine.stepGrams(ing, deltaSteps))
                } else ing
            }
            val summary = MealCalculatorEngine.summarize(updated)
            cur.copy(
                ingredients = updated,
                kcalText = summary.totalKcal.toString(),
                proteinText = formatMacroField(summary.proteinG),
                carbsText = formatMacroField(summary.carbsG),
                fatText = formatMacroField(summary.fatG)
            )
        }
    }

    fun setCalculatorIngredientGrams(ingredientId: String, grams: Double) {
        val cleanGrams = grams.coerceIn(1.0, 2000.0)
        calculatorStateFlow.update { cur ->
            val updated = cur.ingredients.map { ing ->
                if (ing.id == ingredientId) ing.copy(grams = cleanGrams) else ing
            }
            val summary = MealCalculatorEngine.summarize(updated)
            cur.copy(
                ingredients = updated,
                kcalText = summary.totalKcal.toString(),
                proteinText = formatMacroField(summary.proteinG),
                carbsText = formatMacroField(summary.carbsG),
                fatText = formatMacroField(summary.fatG)
            )
        }
    }

    fun removeCalculatorIngredient(ingredientId: String) {
        calculatorStateFlow.update { cur ->
            val updated = cur.ingredients.filterNot { it.id == ingredientId }
            if (updated.isEmpty()) {
                cur.copy(
                    ingredients = emptyList(),
                    kcalText = "",
                    proteinText = "",
                    carbsText = "",
                    fatText = ""
                )
            } else {
                val summary = MealCalculatorEngine.summarize(updated)
                cur.copy(
                    ingredients = updated,
                    kcalText = summary.totalKcal.toString(),
                    proteinText = formatMacroField(summary.proteinG),
                    carbsText = formatMacroField(summary.carbsG),
                    fatText = formatMacroField(summary.fatG)
                )
            }
        }
    }

    fun updateCalculatorFields(
        mealName: String? = null,
        mealSlot: MealSlot? = null,
        kcalText: String? = null,
        proteinText: String? = null,
        carbsText: String? = null,
        fatText: String? = null
    ) {
        calculatorStateFlow.update { cur ->
            cur.copy(
                mealName = mealName ?: cur.mealName,
                mealSlot = mealSlot ?: cur.mealSlot,
                kcalText = kcalText ?: cur.kcalText,
                proteinText = proteinText ?: cur.proteinText,
                carbsText = carbsText ?: cur.carbsText,
                fatText = fatText ?: cur.fatText
            )
        }
    }

    fun logCalculatedMeal() {
        val resolved = resolveCalculatorTotals() ?: return
        val targetDay = selectedEpochDayFlow.value
        val dayLabel = MealCalculatorEngine.formatDayLabel(targetDay, LocalDate.now().toEpochDay())
        viewModelScope.launch {
            nutritionRepository.logDirectMealTotal(
                name = resolved.name,
                totalKcal = resolved.kcal,
                totalProteinG = resolved.proteinG,
                totalCarbsG = resolved.carbsG,
                totalFatG = resolved.fatG,
                mealSlot = resolved.slot,
                epochDay = targetDay
            )
            calculatorStateFlow.update {
                it.copy(statusMessage = "Logged \"${resolved.name}\" (${resolved.kcal.roundToInt()} kcal) to $dayLabel.")
            }
        }
    }

    fun saveCalculatedMealToMyFoods() {
        val resolved = resolveCalculatorTotals() ?: return
        viewModelScope.launch {
            nutritionRepository.saveCustomMealTotal(
                name = resolved.name,
                totalKcal = resolved.kcal,
                totalProteinG = resolved.proteinG,
                totalCarbsG = resolved.carbsG,
                totalFatG = resolved.fatG,
                mealSlot = resolved.slot,
                alsoLog = false
            )
            calculatorStateFlow.update {
                it.copy(statusMessage = "Saved \"${resolved.name}\" to Saved Foods.")
            }
        }
    }

    fun addCalculatedMealToEverydayDiet() {
        val cur = calculatorStateFlow.value
        val resolved = resolveCalculatorTotals() ?: return
        viewModelScope.launch {
            val count = nutritionRepository.addCalculatedMealToEverydayDiet(
                name = resolved.name,
                totalKcal = resolved.kcal,
                totalProteinG = resolved.proteinG,
                totalCarbsG = resolved.carbsG,
                totalFatG = resolved.fatG,
                mealSlot = resolved.slot,
                ingredients = cur.ingredients
            )
            invalidateOptimizationPlan()
            calculatorStateFlow.update {
                it.copy(statusMessage = "Added ${if (count > 1) "$count ingredients" else "\"${resolved.name}\""} to Everyday Diet.")
            }
        }
    }

    fun clearCalculator() {
        aiEstimateJob?.cancel()
        calculatorStateFlow.value = MealCalculatorUiState()
    }

    fun clearCalculatorStatus() {
        calculatorStateFlow.update { it.copy(statusMessage = null) }
    }

    private data class ResolvedCalculatorMeal(
        val name: String,
        val kcal: Double,
        val proteinG: Double,
        val carbsG: Double,
        val fatG: Double,
        val slot: MealSlot
    )

    private fun resolveCalculatorTotals(): ResolvedCalculatorMeal? {
        val cur = calculatorStateFlow.value
        val p = cur.proteinText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: cur.builderSummary.proteinG
        val c = cur.carbsText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: cur.builderSummary.carbsG
        val f = cur.fatText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: cur.builderSummary.fatG
        val rawKcal = cur.kcalText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: cur.builderSummary.totalKcal.toDouble()
        val resolvedKcal = if (rawKcal > 0.0) rawKcal else MealCalculatorEngine.computeKcalFromMacros(p, c, f).toDouble()
        if (resolvedKcal <= 0.0 && p <= 0.0 && c <= 0.0 && f <= 0.0) {
            calculatorStateFlow.update {
                it.copy(statusMessage = "Add ingredients, run AI estimate, or enter calories & macros first.")
            }
            return null
        }
        val defaultName = when {
            cur.mealName.isNotBlank() -> cur.mealName.trim()
            cur.ingredients.size == 1 -> cur.ingredients.first().name
            cur.ingredients.size > 1 -> "${cur.ingredients.first().name} + ${cur.ingredients.size - 1} more"
            cur.description.isNotBlank() -> cur.description.trim().take(40)
            else -> "Calculated Meal"
        }
        return ResolvedCalculatorMeal(
            name = defaultName,
            kcal = resolvedKcal,
            proteinG = p,
            carbsG = c,
            fatG = f,
            slot = cur.mealSlot
        )
    }

    private fun formatMacroField(value: Double): String {
        val rounded = (value * 10.0).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString()
        else String.format(Locale.US, "%.1f", rounded)
    }

    // --- Diet Optimizer Actions ---

    private fun invalidateOptimizationPlan() {
        optimizeJob?.cancel()
        isOptimizingFlow.value = false
        optimizeErrorFlow.value = null
        aiOptimizationPlanFlow.value = null
        acceptedSwapIdsFlow.value = emptySet()
    }

    fun updateOptimizeFocus(focus: String) {
        optimizeFocusFlow.value = focus
    }

    fun importEverydayDietFromTodayOrLatest() {
        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            val imported = nutritionRepository.importEverydayDietFromTodayOrLatest(today)
            if (imported == null) {
                optimizerStatusFlow.value = "Log at least one meal first to import your diet."
            } else {
                val (day, count) = imported
                invalidateOptimizationPlan()
                optimizerStatusFlow.value = if (day == today) {
                    "Imported $count items from Today's meals."
                } else {
                    "Imported $count items from ${MealCalculatorEngine.formatDayLabel(day, today)}."
                }
            }
        }
    }

    fun importEverydayDietFromDay(epochDay: Long, append: Boolean) {
        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            val count = nutritionRepository.importEverydayDietFromDay(epochDay, append)
            val label = MealCalculatorEngine.formatDayLabel(epochDay, today)
            if (count > 0) {
                invalidateOptimizationPlan()
                optimizerStatusFlow.value = if (append) {
                    "Added $count meal item(s) from $label to Everyday Diet."
                } else {
                    "Replaced Everyday Diet with $count item(s) from $label."
                }
            } else {
                optimizerStatusFlow.value = "No meals logged for $label."
            }
        }
    }

    fun importEverydayDietFromToday() {
        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            val count = nutritionRepository.importEverydayDietFromDay(today)
            if (count > 0) {
                invalidateOptimizationPlan()
                optimizerStatusFlow.value = "Saved $count meals from Today as your Everyday Diet."
            } else {
                optimizerStatusFlow.value = "No meals logged today yet."
            }
        }
    }

    fun addFoodToEverydayDiet(food: FoodItemCacheEntity, grams: Double, mealSlot: MealSlot) {
        viewModelScope.launch {
            nutritionRepository.addFoodToEverydayDiet(food, grams, mealSlot)
            invalidateOptimizationPlan()
            optimizerStatusFlow.value = "Added ${food.name} to Everyday Diet."
        }
    }

    fun stepEverydayDietItem(itemId: Long, deltaSteps: Int) {
        viewModelScope.launch {
            nutritionRepository.stepEverydayDietItem(itemId, deltaSteps)
            invalidateOptimizationPlan()
        }
    }

    fun toggleEverydayDietItemLock(itemId: Long) {
        viewModelScope.launch {
            nutritionRepository.toggleEverydayDietItemLock(itemId)
            invalidateOptimizationPlan()
        }
    }

    fun deleteEverydayDietItem(itemId: Long) {
        viewModelScope.launch {
            nutritionRepository.deleteEverydayDietItem(itemId)
            invalidateOptimizationPlan()
        }
    }

    fun setDietaryPreference(preference: DietaryPreferenceOverride) {
        viewModelScope.launch {
            nutritionRepository.setDietaryPreference(preference)
            invalidateOptimizationPlan()
        }
    }

    fun optimizeEverydayDiet() {
        val snapshot = uiState.value
        val items = snapshot.optimizer.templateItems
        if (items.isEmpty()) {
            optimizerStatusFlow.value = "Import or add your everyday foods before optimizing."
            return
        }
        optimizeJob?.cancel()
        optimizeJob = viewModelScope.launch {
            isOptimizingFlow.value = true
            optimizeErrorFlow.value = null
            optimizerStatusFlow.value = null
            acceptedSwapIdsFlow.value = emptySet()

            val profile = nutritionRepository.getUserProfileOnce()
            val sex = runCatching { Sex.valueOf(profile.sex) }.getOrDefault(Sex.MALE)
            val activity = runCatching { ActivityLevel.valueOf(profile.activityLevel) }
                .getOrDefault(ActivityLevel.MODERATE)
            val goal = runCatching { NutritionGoal.valueOf(profile.nutritionGoal) }
                .getOrDefault(NutritionGoal.MAINTAIN)

            val input = DietOptimizeAiInput(
                age = profile.age,
                sex = sex,
                heightCm = profile.heightCm,
                weightKg = profile.weightKg,
                activityLevel = activity,
                nutritionGoal = goal,
                targets = snapshot.targets,
                dietaryMode = snapshot.optimizer.effectiveMode,
                items = items,
                focusPrompt = optimizeFocusFlow.value
            )
            val result = dietOptimizerAi.optimizeDiet(input)
            result.fold(
                onSuccess = { plan ->
                    aiOptimizationPlanFlow.value = plan
                    isOptimizingFlow.value = false
                    optimizerStatusFlow.value = "AI optimized your Everyday Diet for ${snapshot.targets.targetKcal} kcal & ${snapshot.targets.proteinG}g protein."
                },
                onFailure = { err ->
                    isOptimizingFlow.value = false
                    optimizeErrorFlow.value = err.message ?: "Could not optimize your diet with AI right now."
                }
            )
        }
    }

    fun toggleSmartSwap(swapId: String) {
        val current = acceptedSwapIdsFlow.value
        acceptedSwapIdsFlow.value = if (swapId in current) current - swapId else current + swapId
    }

    fun applyOptimizedDietToToday(replaceExistingToday: Boolean) {
        val currentOpt = uiState.value.optimizer
        val plan = currentOpt.optimizationPlan ?: return
        val today = LocalDate.now().toEpochDay()
        val logs = plan.buildLogsToApply(
            acceptedSwapIds = currentOpt.acceptedSwapIds,
            epochDay = today
        )
        viewModelScope.launch {
            nutritionRepository.applyOptimizedDietToToday(
                logs = logs,
                replaceExistingToday = replaceExistingToday,
                epochDay = today
            )
            selectedEpochDayFlow.value = today
            optimizerStatusFlow.value = "Applied ${logs.size} AI-optimized meals to Today's log."
        }
    }

    fun clearOptimizerStatus() {
        optimizerStatusFlow.value = null
        optimizeErrorFlow.value = null
    }

    // --- AI Tailored Meal Plan Actions ---

    fun updateMealPlanFocus(focus: String) {
        mealPlanFocusFlow.value = focus
    }

    fun generateTailoredMealPlan() {
        mealPlanJob?.cancel()
        mealPlanJob = viewModelScope.launch {
            mealPlanStateFlow.value = MealPlanAiUiState.Loading
            optimizerStatusFlow.value = null
            val profile = nutritionRepository.getUserProfileOnce()
            val curState = uiState.value
            val sex = runCatching { Sex.valueOf(profile.sex) }.getOrDefault(Sex.MALE)
            val activity = runCatching { ActivityLevel.valueOf(profile.activityLevel) }
                .getOrDefault(ActivityLevel.MODERATE)
            val goal = runCatching { NutritionGoal.valueOf(profile.nutritionGoal) }
                .getOrDefault(NutritionGoal.MAINTAIN)
            val input = MealPlanProfileInput(
                age = profile.age,
                sex = sex,
                heightCm = profile.heightCm,
                weightKg = profile.weightKg,
                activityLevel = activity,
                nutritionGoal = goal,
                targetKcal = curState.targets.targetKcal,
                proteinTargetG = curState.targets.proteinG,
                carbsTargetG = curState.targets.carbsG,
                fatTargetG = curState.targets.fatG,
                dietaryMode = curState.optimizer.effectiveMode,
                focusPrompt = mealPlanFocusFlow.value
            )
            val result = mealPlanner.generateMealPlan(input)
            result.fold(
                onSuccess = { plan ->
                    mealPlanStateFlow.value = MealPlanAiUiState.Success(plan)
                },
                onFailure = { err ->
                    mealPlanStateFlow.value = MealPlanAiUiState.Error(
                        err.message ?: "Could not generate tailored meal plan right now."
                    )
                }
            )
        }
    }

    fun addAiMealToSelectedDay(meal: SuggestedPlanMeal) {
        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            nutritionRepository.logTailoredMealToDay(meal, epochDay = today)
            selectedEpochDayFlow.value = today
            optimizerStatusFlow.value = "Added \"${meal.name}\" (${meal.kcal} kcal) to Today's log."
        }
    }

    fun addAiMealToEverydayDiet(meal: SuggestedPlanMeal) {
        viewModelScope.launch {
            nutritionRepository.addSuggestedMealToEverydayDiet(meal)
            invalidateOptimizationPlan()
            optimizerStatusFlow.value = "Added \"${meal.name}\" to Everyday Diet."
        }
    }

    fun addFullAiPlanToToday() {
        val success = mealPlanStateFlow.value as? MealPlanAiUiState.Success ?: return
        val meals = success.plan.meals
        if (meals.isEmpty()) return
        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            val count = nutritionRepository.logTailoredMealPlanToDay(meals, epochDay = today)
            selectedEpochDayFlow.value = today
            optimizerStatusFlow.value = "Added all $count AI meals (${success.plan.totalKcal} kcal) to Today."
        }
    }

    fun applyFullAiPlanToEverydayDiet(replaceExisting: Boolean) {
        val success = mealPlanStateFlow.value as? MealPlanAiUiState.Success ?: return
        val meals = success.plan.meals
        if (meals.isEmpty()) return
        viewModelScope.launch {
            val count = nutritionRepository.setTailoredMealPlanAsEverydayDiet(meals, replaceExisting)
            invalidateOptimizationPlan()
            optimizerStatusFlow.value = if (replaceExisting) {
                "Loaded all $count AI meals as your Everyday Diet."
            } else {
                "Added $count AI meals to your Everyday Diet."
            }
        }
    }

    private data class SearchMeta(
        val cached: List<FoodItemCacheEntity>,
        val query: String,
        val refreshing: Boolean,
        val error: String?
    )

    private data class DayHistorySlice(
        val targets: MacroTargets,
        val todayLogs: List<FoodLogEntity>,
        val selectedEpochDay: Long,
        val selectedDayLogs: List<FoodLogEntity>,
        val recentLoggedDays: List<DayNutritionSummary>
    )

    private data class CoreNutritionSlice(
        val dayHistory: DayHistorySlice,
        val recents: List<FoodItemCacheEntity>,
        val customs: List<FoodItemCacheEntity>,
        val searchMeta: SearchMeta,
        val historyStatus: String?
    )

    private data class AiOptimizeSlice(
        val plan: DietOptimizationPlan?,
        val isOptimizing: Boolean,
        val optimizeError: String?,
        val optimizeFocus: String,
        val acceptedSwaps: Set<String>
    )

    private data class OptimizerInputs(
        val items: List<EverydayDietItemEntity>,
        val pref: DietaryPreferenceOverride,
        val latestDay: Long?,
        val aiSlice: AiOptimizeSlice
    )

    private data class OptimizerMeta(
        val inputs: OptimizerInputs,
        val catalogFoods: List<FoodItemCacheEntity>,
        val statusMessage: String?,
        val mealPlanFocus: String,
        val mealPlanState: MealPlanAiUiState,
        val profile: UserProfileEntity
    )

    class Factory(
        private val nutritionRepository: NutritionRepository,
        private val mealEstimator: MealEstimator = FirebaseAiMealEstimatorClient(),
        private val mealPlanner: MealPlanner = FirebaseAiMealPlannerClient(),
        private val dietOptimizerAi: DietOptimizerAi = FirebaseAiDietOptimizerClient()
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NutritionViewModel(nutritionRepository, mealEstimator, mealPlanner, dietOptimizerAi) as T
        }
    }
}
