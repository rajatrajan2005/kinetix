package com.example.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.EverydayDietItemEntity
import com.example.data.local.entity.FoodItemCacheEntity
import com.example.data.local.entity.FoodLogEntity
import com.example.data.repository.NutritionRepository
import com.example.domain.calculator.DietOptimizationPlan
import com.example.domain.calculator.DietOptimizerEngine
import com.example.domain.calculator.DietaryPreferenceOverride
import com.example.domain.calculator.MacroCalculator
import com.example.domain.calculator.MacroSummary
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
import kotlinx.coroutines.launch
import java.time.LocalDate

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
    val statusMessage: String? = null,
    val catalogFoods: List<FoodItemCacheEntity> = emptyList()
) {
    val optimizedTotals: MacroSummary?
        get() = optimizationPlan?.totalsWithAcceptedSwaps(acceptedSwapIds)
}

@Immutable
data class NutritionUiState(
    val targets: MacroTargets = MacroCalculator.calculate(
        27, Sex.MALE, 178.0, 76.0, ActivityLevel.MODERATE, NutritionGoal.MAINTAIN
    ),
    val todayLogs: List<FoodLogEntity> = emptyList(),
    val recentFoods: List<FoodItemCacheEntity> = emptyList(),
    val customFoods: List<FoodItemCacheEntity> = emptyList(),
    val searchResults: List<FoodItemCacheEntity> = emptyList(),
    val query: String = "",
    val isRefreshingRemote: Boolean = false,
    val remoteError: String? = null,
    val optimizer: DietOptimizerUiState = DietOptimizerUiState()
) {
    val consumedKcal: Int get() = todayLogs.sumOf { it.kcal }
    val consumedProteinG: Double get() = todayLogs.sumOf { it.proteinG }
    val consumedCarbsG: Double get() = todayLogs.sumOf { it.carbsG }
    val consumedFatG: Double get() = todayLogs.sumOf { it.fatG }
}

@OptIn(ExperimentalCoroutinesApi::class)
class NutritionViewModel(
    private val nutritionRepository: NutritionRepository
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val refreshingFlow = MutableStateFlow(false)
    private val remoteErrorFlow = MutableStateFlow<String?>(null)
    private val hasOptimizedFlow = MutableStateFlow(false)
    private val acceptedSwapIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    private val optimizerStatusFlow = MutableStateFlow<String?>(null)
    private var searchJob: Job? = null

    private val cachedSearchFlow = queryFlow.flatMapLatest { q ->
        nutritionRepository.observeCachedFoods(q)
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

    private val coreNutritionFlow = combine(
        nutritionRepository.observeMacroTargets(),
        nutritionRepository.observeTodayLogs(),
        nutritionRepository.observeRecentFoods(),
        nutritionRepository.observeCustomFoods(),
        searchMetaFlow
    ) { targets, logs, recents, customs, searchMeta ->
        CoreNutritionSlice(targets, logs, recents, customs, searchMeta)
    }

    private val optimizerInputFlow = combine(
        nutritionRepository.observeEverydayDietItems(),
        nutritionRepository.observeDietaryPreference(),
        nutritionRepository.observeLatestLoggedEpochDay(),
        hasOptimizedFlow,
        acceptedSwapIdsFlow
    ) { items, pref, latestDay, hasOpt, acceptedSwaps ->
        OptimizerInputs(items, pref, latestDay, hasOpt, acceptedSwaps)
    }

    val uiState: StateFlow<NutritionUiState> = combine(
        coreNutritionFlow,
        optimizerInputFlow,
        nutritionRepository.observeCachedFoods(""),
        optimizerStatusFlow
    ) { core, optIn, catalogFoods, statusMsg ->
        val inferred = DietOptimizerEngine.inferDietaryMode(optIn.items)
        val effective = DietOptimizerEngine.resolveDietaryMode(optIn.items, optIn.pref)
        val baseline = DietOptimizerEngine.summarizeItems(optIn.items)
        val plan = if (optIn.hasOptimized && optIn.items.isNotEmpty()) {
            DietOptimizerEngine.optimize(optIn.items, core.targets, optIn.pref)
        } else {
            null
        }
        val validAccepted = if (plan != null) {
            optIn.acceptedSwaps.intersect(plan.smartSwaps.map { it.id }.toSet())
        } else {
            emptySet()
        }

        NutritionUiState(
            targets = core.targets,
            todayLogs = core.logs,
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
                statusMessage = statusMsg,
                catalogFoods = (core.customs + core.recents + catalogFoods).distinctBy { it.barcodeOrKey }
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NutritionUiState()
    )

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
            nutritionRepository.logFood(food, grams, mealSlot)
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
                alsoLog = alsoLog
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
                alsoLog = alsoLog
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

    // --- Diet Optimizer Actions ---

    fun importEverydayDietFromTodayOrLatest() {
        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            val imported = nutritionRepository.importEverydayDietFromTodayOrLatest(today)
            if (imported == null) {
                optimizerStatusFlow.value = "Log at least one meal first to import your diet."
            } else {
                val (day, count) = imported
                acceptedSwapIdsFlow.value = emptySet()
                hasOptimizedFlow.value = false
                optimizerStatusFlow.value = if (day == today) {
                    "Imported $count items from Today's meals."
                } else {
                    "Imported $count items from your most recent logged day."
                }
            }
        }
    }

    fun importEverydayDietFromToday() {
        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            val count = nutritionRepository.importEverydayDietFromDay(today)
            if (count > 0) {
                acceptedSwapIdsFlow.value = emptySet()
                hasOptimizedFlow.value = false
                optimizerStatusFlow.value = "Saved $count meals from Today as your Everyday Diet."
            } else {
                optimizerStatusFlow.value = "No meals logged today yet."
            }
        }
    }

    fun addFoodToEverydayDiet(food: FoodItemCacheEntity, grams: Double, mealSlot: MealSlot) {
        viewModelScope.launch {
            nutritionRepository.addFoodToEverydayDiet(food, grams, mealSlot)
            optimizerStatusFlow.value = "Added ${food.name} to Everyday Diet."
        }
    }

    fun stepEverydayDietItem(itemId: Long, deltaSteps: Int) {
        viewModelScope.launch {
            nutritionRepository.stepEverydayDietItem(itemId, deltaSteps)
        }
    }

    fun toggleEverydayDietItemLock(itemId: Long) {
        viewModelScope.launch {
            nutritionRepository.toggleEverydayDietItemLock(itemId)
        }
    }

    fun deleteEverydayDietItem(itemId: Long) {
        viewModelScope.launch {
            nutritionRepository.deleteEverydayDietItem(itemId)
        }
    }

    fun setDietaryPreference(preference: DietaryPreferenceOverride) {
        viewModelScope.launch {
            nutritionRepository.setDietaryPreference(preference)
        }
    }

    fun optimizeEverydayDiet() {
        if (uiState.value.optimizer.templateItems.isEmpty()) {
            optimizerStatusFlow.value = "Import or add your everyday foods before optimizing."
            return
        }
        acceptedSwapIdsFlow.value = emptySet()
        hasOptimizedFlow.value = true
        optimizerStatusFlow.value = "Optimized portions against your daily macro targets."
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
            optimizerStatusFlow.value = "Applied ${logs.size} optimized meals to Today's log."
        }
    }

    fun clearOptimizerStatus() {
        optimizerStatusFlow.value = null
    }

    private data class SearchMeta(
        val cached: List<FoodItemCacheEntity>,
        val query: String,
        val refreshing: Boolean,
        val error: String?
    )

    private data class CoreNutritionSlice(
        val targets: MacroTargets,
        val logs: List<FoodLogEntity>,
        val recents: List<FoodItemCacheEntity>,
        val customs: List<FoodItemCacheEntity>,
        val searchMeta: SearchMeta
    )

    private data class OptimizerInputs(
        val items: List<EverydayDietItemEntity>,
        val pref: DietaryPreferenceOverride,
        val latestDay: Long?,
        val hasOptimized: Boolean,
        val acceptedSwaps: Set<String>
    )

    class Factory(
        private val nutritionRepository: NutritionRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NutritionViewModel(nutritionRepository) as T
        }
    }
}
