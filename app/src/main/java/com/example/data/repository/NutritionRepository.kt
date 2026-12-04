package com.example.data.repository

import com.example.ai.SuggestedPlanMeal
import com.example.data.local.dao.NutritionDao
import com.example.data.local.dao.UserProfileDao
import com.example.data.local.entity.EverydayDietItemEntity
import com.example.data.local.entity.FoodItemCacheEntity
import com.example.data.local.entity.FoodLogEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.remote.OpenFoodFactsClient
import com.example.domain.calculator.DayNutritionSummary
import com.example.domain.calculator.DietaryPreferenceOverride
import com.example.domain.calculator.DietOptimizerEngine
import com.example.domain.calculator.MacroCalculator
import com.example.domain.calculator.MealBuilderIngredient
import com.example.domain.calculator.MealCalculatorEngine
import com.example.domain.model.ActivityLevel
import com.example.domain.model.MacroTargets
import com.example.domain.model.MealSlot
import com.example.domain.model.NutritionGoal
import com.example.domain.model.Sex
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import kotlin.math.roundToInt

class NutritionRepository(
    private val nutritionDao: NutritionDao,
    private val userProfileDao: UserProfileDao,
    private val offClient: OpenFoodFactsClient
) {
    fun observeTodayLogs(epochDay: Long = LocalDate.now().toEpochDay()): Flow<List<FoodLogEntity>> =
        nutritionDao.observeFoodLogsForDay(epochDay)

    fun observeRecentLoggedDays(
        days: Int = 30,
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ): Flow<List<DayNutritionSummary>> =
        nutritionDao.observeAllFoodLogsSince(todayEpochDay - days.coerceAtLeast(1))
            .map { logs -> MealCalculatorEngine.summarizeLoggedDays(logs) }

    fun observeRecentFoods(): Flow<List<FoodItemCacheEntity>> =
        nutritionDao.observeRecentFoods()

    fun observeCustomFoods(): Flow<List<FoodItemCacheEntity>> =
        nutritionDao.observeCustomFoods()

    fun observeCachedFoods(query: String): Flow<List<FoodItemCacheEntity>> =
        nutritionDao.observeCachedSearch(query.trim())

    fun observeMacroTargets(): Flow<MacroTargets> =
        userProfileDao.observeProfile().map { profile ->
            val p = profile ?: UserProfileEntity()
            MacroCalculator.calculate(
                age = p.age,
                sex = runCatching { Sex.valueOf(p.sex) }.getOrDefault(Sex.MALE),
                heightCm = p.heightCm,
                weightKg = p.weightKg,
                activityLevel = runCatching { ActivityLevel.valueOf(p.activityLevel) }
                    .getOrDefault(ActivityLevel.MODERATE),
                nutritionGoal = runCatching { NutritionGoal.valueOf(p.nutritionGoal) }
                    .getOrDefault(NutritionGoal.MAINTAIN),
                cutDeficitPct = p.cutDeficitPct,
                proteinPerKg = p.proteinPerKg,
                customKcalTarget = p.customKcalTarget,
                customProteinTargetG = p.customProteinTargetG
            )
        }

    fun observeUserProfile(): Flow<UserProfileEntity> =
        userProfileDao.observeProfile().map { it ?: UserProfileEntity() }

    suspend fun getUserProfileOnce(): UserProfileEntity =
        userProfileDao.getProfile() ?: UserProfileEntity()

    fun observeEverydayDietItems(): Flow<List<EverydayDietItemEntity>> =
        nutritionDao.observeEverydayDietItems()

    fun observeLatestLoggedEpochDay(): Flow<Long?> =
        nutritionDao.observeLatestLoggedEpochDay()

    fun observeDietaryPreference(): Flow<DietaryPreferenceOverride> =
        userProfileDao.observeProfile().map { profile ->
            val raw = profile?.dietaryPreference ?: DietaryPreferenceOverride.AUTO.name
            runCatching { DietaryPreferenceOverride.valueOf(raw) }
                .getOrDefault(DietaryPreferenceOverride.AUTO)
        }

    suspend fun setDietaryPreference(preference: DietaryPreferenceOverride) {
        val existing = userProfileDao.getProfile()
        if (existing == null) {
            userProfileDao.upsertProfile(UserProfileEntity(dietaryPreference = preference.name))
        } else {
            userProfileDao.updateDietaryPreference(preference.name)
        }
    }

    suspend fun importEverydayDietFromDay(epochDay: Long, append: Boolean = false): Int {
        val logs = nutritionDao.getFoodLogsForDayOnce(epochDay)
        if (logs.isEmpty()) return 0
        val now = System.currentTimeMillis()
        if (!append) {
            val mapped = logs.mapIndexed { idx, log ->
                val cached = nutritionDao.getCachedFoodByKey(log.foodKey)
                EverydayDietItemEntity(
                    foodKey = log.foodKey,
                    foodName = log.foodName,
                    mealSlot = log.mealSlot,
                    grams = log.grams.coerceAtLeast(1.0),
                    kcal = log.kcal,
                    proteinG = log.proteinG,
                    carbsG = log.carbsG,
                    fatG = log.fatG,
                    servingSizeG = cached?.servingSizeG ?: if (log.foodKey.startsWith("custom_total_")) 100.0 else log.grams.coerceAtLeast(1.0),
                    servingLabel = cached?.brand ?: "",
                    isLocked = false,
                    sortOrder = idx,
                    updatedAtEpochMs = now
                )
            }
            nutritionDao.replaceEverydayDietItems(mapped)
            return mapped.size
        }

        val existing = nutritionDao.getEverydayDietItemsOnce().toMutableList()
        var nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        var addedOrMerged = 0
        for (log in logs) {
            val cached = nutritionDao.getCachedFoodByKey(log.foodKey)
            val matchIdx = existing.indexOfFirst {
                it.foodKey == log.foodKey && it.mealSlot == log.mealSlot && !it.isLocked
            }
            if (matchIdx >= 0) {
                val cur = existing[matchIdx]
                val updated = cur.copy(
                    grams = cur.grams + log.grams.coerceAtLeast(1.0),
                    kcal = cur.kcal + log.kcal,
                    proteinG = cur.proteinG + log.proteinG,
                    carbsG = cur.carbsG + log.carbsG,
                    fatG = cur.fatG + log.fatG,
                    updatedAtEpochMs = now
                )
                existing[matchIdx] = updated
                nutritionDao.updateEverydayDietItem(updated)
            } else {
                val inserted = EverydayDietItemEntity(
                    foodKey = log.foodKey,
                    foodName = log.foodName,
                    mealSlot = log.mealSlot,
                    grams = log.grams.coerceAtLeast(1.0),
                    kcal = log.kcal,
                    proteinG = log.proteinG,
                    carbsG = log.carbsG,
                    fatG = log.fatG,
                    servingSizeG = cached?.servingSizeG ?: if (log.foodKey.startsWith("custom_total_")) 100.0 else log.grams.coerceAtLeast(1.0),
                    servingLabel = cached?.brand ?: "",
                    isLocked = false,
                    sortOrder = nextOrder++,
                    updatedAtEpochMs = now
                )
                existing.add(inserted)
                nutritionDao.insertEverydayDietItem(inserted)
            }
            addedOrMerged++
        }
        return addedOrMerged
    }

    suspend fun repeatDayLogsToTargetDay(
        sourceEpochDay: Long,
        targetEpochDay: Long = LocalDate.now().toEpochDay()
    ): Int {
        val sourceLogs = nutritionDao.getFoodLogsForDayOnce(sourceEpochDay)
        if (sourceLogs.isEmpty()) return 0
        val now = System.currentTimeMillis()
        val copied = sourceLogs.mapIndexed { idx, log ->
            log.copy(
                id = 0,
                dateEpochDay = targetEpochDay,
                loggedAtEpochMs = now + idx
            )
        }
        nutritionDao.insertFoodLogs(copied)
        copied.map { it.foodKey }.distinct().forEach { key ->
            nutritionDao.markFoodUsed(key, now)
        }
        return copied.size
    }

    suspend fun copySingleLogToDay(
        log: FoodLogEntity,
        targetEpochDay: Long = LocalDate.now().toEpochDay()
    ) {
        val now = System.currentTimeMillis()
        nutritionDao.insertFoodLog(
            log.copy(
                id = 0,
                dateEpochDay = targetEpochDay,
                loggedAtEpochMs = now
            )
        )
        nutritionDao.markFoodUsed(log.foodKey, now)
    }

    suspend fun addCalculatedMealToEverydayDiet(
        name: String,
        totalKcal: Double,
        totalProteinG: Double,
        totalCarbsG: Double,
        totalFatG: Double,
        mealSlot: MealSlot,
        ingredients: List<MealBuilderIngredient>
    ): Int {
        if (ingredients.isNotEmpty()) {
            val existing = nutritionDao.getEverydayDietItemsOnce().toMutableList()
            var nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val now = System.currentTimeMillis()
            for (ing in ingredients) {
                // Ensure custom/AI-estimated ingredients also exist in cache so swaps/previews can look them up
                val cached = nutritionDao.getCachedFoodByKey(ing.foodKey)
                if (cached == null) {
                    nutritionDao.upsertFoodCache(
                        listOf(
                            FoodItemCacheEntity(
                                barcodeOrKey = ing.foodKey,
                                name = ing.name,
                                brand = ing.servingLabel.ifBlank { "Calculated" },
                                kcalPer100g = ing.kcalPer100g,
                                proteinPer100g = ing.proteinPer100g,
                                carbsPer100g = ing.carbsPer100g,
                                fatPer100g = ing.fatPer100g,
                                servingSizeG = ing.servingSizeG.coerceAtLeast(1.0),
                                cachedAtEpochMs = now,
                                lastUsedAtEpochMs = now,
                                isCustom = 1
                            )
                        )
                    )
                }
                val item = EverydayDietItemEntity(
                    foodKey = ing.foodKey,
                    foodName = ing.name,
                    mealSlot = mealSlot.name,
                    grams = ing.grams.coerceAtLeast(1.0),
                    kcal = ing.kcal,
                    proteinG = ing.proteinG,
                    carbsG = ing.carbsG,
                    fatG = ing.fatG,
                    servingSizeG = ing.servingSizeG.coerceAtLeast(1.0),
                    servingLabel = ing.servingLabel,
                    isLocked = false,
                    sortOrder = nextOrder++,
                    updatedAtEpochMs = now
                )
                nutritionDao.insertEverydayDietItem(item)
            }
            return ingredients.size
        }

        val saved = saveCustomMealTotal(
            name = name,
            totalKcal = totalKcal,
            totalProteinG = totalProteinG,
            totalCarbsG = totalCarbsG,
            totalFatG = totalFatG,
            mealSlot = mealSlot,
            alsoLog = false
        )
        addFoodToEverydayDiet(saved, grams = 100.0, mealSlot = mealSlot)
        return 1
    }

    suspend fun logTailoredMealToDay(
        meal: SuggestedPlanMeal,
        epochDay: Long = LocalDate.now().toEpochDay()
    ) {
        logDirectMealTotal(
            name = meal.name,
            totalKcal = meal.kcal.toDouble(),
            totalProteinG = meal.proteinG,
            totalCarbsG = meal.carbsG,
            totalFatG = meal.fatG,
            mealSlot = meal.mealSlot,
            epochDay = epochDay
        )
    }

    suspend fun logTailoredMealPlanToDay(
        meals: List<SuggestedPlanMeal>,
        epochDay: Long = LocalDate.now().toEpochDay()
    ): Int {
        if (meals.isEmpty()) return 0
        val now = System.currentTimeMillis()
        val logs = meals.mapIndexed { idx, meal ->
            val cleanName = meal.name.trim().ifBlank { "Suggested Meal" }
            val slug = cleanName.lowercase().replace(Regex("[^a-z0-9]"), "_").ifBlank { "meal" }
            val p = meal.proteinG.coerceAtLeast(0.0)
            val c = meal.carbsG.coerceAtLeast(0.0)
            val f = meal.fatG.coerceAtLeast(0.0)
            val kcal = if (meal.kcal > 0) meal.kcal else ((p * 4.0) + (c * 4.0) + (f * 9.0)).roundToInt()
            FoodLogEntity(
                dateEpochDay = epochDay,
                foodKey = "custom_total_ai_${slug}_${now + idx}",
                foodName = cleanName,
                grams = 100.0,
                kcal = kcal,
                proteinG = p,
                carbsG = c,
                fatG = f,
                mealSlot = meal.mealSlot.name,
                loggedAtEpochMs = now + idx
            )
        }
        nutritionDao.insertFoodLogs(logs)
        return logs.size
    }

    suspend fun addSuggestedMealToEverydayDiet(meal: SuggestedPlanMeal): Long {
        val now = System.currentTimeMillis()
        val cleanName = meal.name.trim().ifBlank { "Suggested Meal" }
        val slug = cleanName.lowercase().replace(Regex("[^a-z0-9]"), "_").ifBlank { "meal" }
        val p = meal.proteinG.coerceAtLeast(0.0)
        val c = meal.carbsG.coerceAtLeast(0.0)
        val f = meal.fatG.coerceAtLeast(0.0)
        val kcal = if (meal.kcal > 0) meal.kcal else ((p * 4.0) + (c * 4.0) + (f * 9.0)).roundToInt()
        val key = "custom_total_ai_${slug}_$now"

        nutritionDao.upsertFoodCache(
            listOf(
                FoodItemCacheEntity(
                    barcodeOrKey = key,
                    name = cleanName,
                    brand = meal.servingSummary.ifBlank { "AI Plan" },
                    kcalPer100g = kcal.toDouble(),
                    proteinPer100g = p,
                    carbsPer100g = c,
                    fatPer100g = f,
                    servingSizeG = 100.0,
                    cachedAtEpochMs = now,
                    lastUsedAtEpochMs = now,
                    isCustom = 1
                )
            )
        )
        val existing = nutritionDao.getEverydayDietItemsOnce()
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        return nutritionDao.insertEverydayDietItem(
            EverydayDietItemEntity(
                foodKey = key,
                foodName = cleanName,
                mealSlot = meal.mealSlot.name,
                grams = 100.0,
                kcal = kcal,
                proteinG = p,
                carbsG = c,
                fatG = f,
                servingSizeG = 100.0,
                servingLabel = meal.servingSummary,
                isLocked = false,
                sortOrder = nextOrder,
                updatedAtEpochMs = now
            )
        )
    }

    suspend fun setTailoredMealPlanAsEverydayDiet(
        meals: List<SuggestedPlanMeal>,
        replaceExisting: Boolean
    ): Int {
        if (meals.isEmpty()) return 0
        val now = System.currentTimeMillis()
        val startOrder = if (replaceExisting) {
            0
        } else {
            (nutritionDao.getEverydayDietItemsOnce().maxOfOrNull { it.sortOrder } ?: -1) + 1
        }
        val cachedItems = mutableListOf<FoodItemCacheEntity>()
        val dietItems = meals.mapIndexed { idx, meal ->
            val cleanName = meal.name.trim().ifBlank { "Suggested Meal" }
            val slug = cleanName.lowercase().replace(Regex("[^a-z0-9]"), "_").ifBlank { "meal" }
            val ts = now + idx
            val key = "custom_total_ai_${slug}_$ts"
            val p = meal.proteinG.coerceAtLeast(0.0)
            val c = meal.carbsG.coerceAtLeast(0.0)
            val f = meal.fatG.coerceAtLeast(0.0)
            val kcal = if (meal.kcal > 0) meal.kcal else ((p * 4.0) + (c * 4.0) + (f * 9.0)).roundToInt()

            cachedItems.add(
                FoodItemCacheEntity(
                    barcodeOrKey = key,
                    name = cleanName,
                    brand = meal.servingSummary.ifBlank { "AI Plan" },
                    kcalPer100g = kcal.toDouble(),
                    proteinPer100g = p,
                    carbsPer100g = c,
                    fatPer100g = f,
                    servingSizeG = 100.0,
                    cachedAtEpochMs = ts,
                    lastUsedAtEpochMs = ts,
                    isCustom = 1
                )
            )
            EverydayDietItemEntity(
                foodKey = key,
                foodName = cleanName,
                mealSlot = meal.mealSlot.name,
                grams = 100.0,
                kcal = kcal,
                proteinG = p,
                carbsG = c,
                fatG = f,
                servingSizeG = 100.0,
                servingLabel = meal.servingSummary,
                isLocked = false,
                sortOrder = startOrder + idx,
                updatedAtEpochMs = ts
            )
        }
        nutritionDao.upsertFoodCache(cachedItems)
        if (replaceExisting) {
            nutritionDao.replaceEverydayDietItems(dietItems)
        } else {
            nutritionDao.insertEverydayDietItems(dietItems)
        }
        return dietItems.size
    }

    suspend fun importEverydayDietFromTodayOrLatest(
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ): Pair<Long, Int>? {
        val todayLogs = nutritionDao.getFoodLogsForDayOnce(todayEpochDay)
        val sourceDay = if (todayLogs.isNotEmpty()) {
            todayEpochDay
        } else {
            nutritionDao.getLatestLoggedEpochDayOnce() ?: return null
        }
        val count = importEverydayDietFromDay(sourceDay)
        return if (count > 0) sourceDay to count else null
    }

    suspend fun addFoodToEverydayDiet(
        food: FoodItemCacheEntity,
        grams: Double,
        mealSlot: MealSlot
    ) {
        val cleanGrams = grams.coerceAtLeast(1.0)
        val ratio = cleanGrams / 100.0
        val existing = nutritionDao.getEverydayDietItemsOnce()
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        nutritionDao.insertEverydayDietItem(
            EverydayDietItemEntity(
                foodKey = food.barcodeOrKey,
                foodName = food.name,
                mealSlot = mealSlot.name,
                grams = cleanGrams,
                kcal = (food.kcalPer100g * ratio).roundToInt(),
                proteinG = food.proteinPer100g * ratio,
                carbsG = food.carbsPer100g * ratio,
                fatG = food.fatPer100g * ratio,
                servingSizeG = food.servingSizeG.coerceAtLeast(1.0),
                servingLabel = food.brand,
                isLocked = false,
                sortOrder = nextOrder,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun stepEverydayDietItem(itemId: Long, deltaSteps: Int) {
        val item = nutritionDao.getEverydayDietItemById(itemId) ?: return
        val newGrams = DietOptimizerEngine.stepItemGrams(item, deltaSteps)
        updateEverydayDietItemGrams(item, newGrams)
    }

    suspend fun updateEverydayDietItemGrams(itemId: Long, newGrams: Double) {
        val item = nutritionDao.getEverydayDietItemById(itemId) ?: return
        updateEverydayDietItemGrams(item, newGrams)
    }

    private suspend fun updateEverydayDietItemGrams(item: EverydayDietItemEntity, newGrams: Double) {
        val cleanNew = newGrams.coerceAtLeast(1.0)
        val ratio = cleanNew / item.grams.coerceAtLeast(1.0)
        nutritionDao.updateEverydayDietItem(
            item.copy(
                grams = cleanNew,
                kcal = (item.kcal * ratio).roundToInt(),
                proteinG = item.proteinG * ratio,
                carbsG = item.carbsG * ratio,
                fatG = item.fatG * ratio,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleEverydayDietItemLock(itemId: Long) {
        val item = nutritionDao.getEverydayDietItemById(itemId) ?: return
        nutritionDao.updateEverydayDietItem(
            item.copy(
                isLocked = !item.isLocked,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteEverydayDietItem(itemId: Long) {
        nutritionDao.deleteEverydayDietItem(itemId)
    }

    suspend fun applyOptimizedDietToToday(
        logs: List<FoodLogEntity>,
        replaceExistingToday: Boolean,
        epochDay: Long = LocalDate.now().toEpochDay()
    ) {
        val normalized = logs.map { it.copy(id = 0, dateEpochDay = epochDay) }
        if (replaceExistingToday) {
            nutritionDao.replaceFoodLogsForDay(epochDay, normalized)
        } else if (normalized.isNotEmpty()) {
            nutritionDao.insertFoodLogs(normalized)
        }
        val now = System.currentTimeMillis()
        normalized.map { it.foodKey }.distinct().forEach { key ->
            nutritionDao.markFoodUsed(key, now)
        }
    }

    /**
     * Network writes directly into Room cache; UI observes Room Flow for instant cached display.
     */
    suspend fun refreshRemoteSearch(query: String): Result<Int> {
        val result = offClient.searchFoods(query)
        result.onSuccess { items ->
            if (items.isNotEmpty()) {
                nutritionDao.upsertFoodCache(items)
            }
        }
        return result.map { it.size }
    }

    suspend fun logFood(
        food: FoodItemCacheEntity,
        grams: Double,
        mealSlot: MealSlot,
        epochDay: Long = LocalDate.now().toEpochDay()
    ) {
        val ratio = grams.coerceAtLeast(1.0) / 100.0
        val now = System.currentTimeMillis()
        nutritionDao.upsertFoodCache(listOf(food.copy(lastUsedAtEpochMs = now)))
        nutritionDao.insertFoodLog(
            FoodLogEntity(
                dateEpochDay = epochDay,
                foodKey = food.barcodeOrKey,
                foodName = food.name,
                grams = grams,
                kcal = (food.kcalPer100g * ratio).roundToInt(),
                proteinG = food.proteinPer100g * ratio,
                carbsG = food.carbsPer100g * ratio,
                fatG = food.fatPer100g * ratio,
                mealSlot = mealSlot.name,
                loggedAtEpochMs = now
            )
        )
    }

    suspend fun saveCustomFood(
        name: String,
        kcalPer100g: Double,
        proteinPer100g: Double,
        carbsPer100g: Double,
        fatPer100g: Double,
        gramsToLog: Double,
        mealSlot: MealSlot,
        alsoLog: Boolean,
        epochDay: Long = LocalDate.now().toEpochDay()
    ): FoodItemCacheEntity {
        val now = System.currentTimeMillis()
        val cleanName = name.trim().ifBlank { "Custom Ingredient" }
        val p = proteinPer100g.coerceAtLeast(0.0)
        val c = carbsPer100g.coerceAtLeast(0.0)
        val f = fatPer100g.coerceAtLeast(0.0)
        val resolvedKcal = if (kcalPer100g > 0.0) kcalPer100g else (p * 4.0) + (c * 4.0) + (f * 9.0)
        val slug = cleanName.lowercase().replace(Regex("[^a-z0-9]"), "_").ifBlank { "item" }
        val key = "custom_${slug}_$now"
        val item = FoodItemCacheEntity(
            barcodeOrKey = key,
            name = cleanName,
            brand = "Custom",
            kcalPer100g = resolvedKcal,
            proteinPer100g = p,
            carbsPer100g = c,
            fatPer100g = f,
            servingSizeG = gramsToLog.coerceAtLeast(1.0),
            cachedAtEpochMs = now,
            lastUsedAtEpochMs = now,
            isCustom = 1
        )
        nutritionDao.upsertFoodCache(listOf(item))
        if (alsoLog) {
            logFood(item, gramsToLog.coerceAtLeast(1.0), mealSlot, epochDay)
        }
        return item
    }

    suspend fun addCustomFoodAndLog(
        name: String,
        kcalPer100g: Double,
        proteinPer100g: Double,
        carbsPer100g: Double,
        fatPer100g: Double,
        gramsToLog: Double,
        mealSlot: MealSlot
    ) {
        saveCustomFood(
            name = name,
            kcalPer100g = kcalPer100g,
            proteinPer100g = proteinPer100g,
            carbsPer100g = carbsPer100g,
            fatPer100g = fatPer100g,
            gramsToLog = gramsToLog,
            mealSlot = mealSlot,
            alsoLog = true
        )
    }

    /**
     * Saves a custom meal directly from total macros & calories (auto-computing kcal from P/C/F if omitted)
     * into food_item_cache (isCustom = 1) and optionally logs it for today.
     */
    suspend fun saveCustomMealTotal(
        name: String,
        totalKcal: Double,
        totalProteinG: Double,
        totalCarbsG: Double,
        totalFatG: Double,
        mealSlot: MealSlot,
        alsoLog: Boolean,
        epochDay: Long = LocalDate.now().toEpochDay()
    ): FoodItemCacheEntity {
        val now = System.currentTimeMillis()
        val cleanName = name.trim().ifBlank { "Custom Meal" }
        val p = totalProteinG.coerceAtLeast(0.0)
        val c = totalCarbsG.coerceAtLeast(0.0)
        val f = totalFatG.coerceAtLeast(0.0)
        val resolvedKcal = if (totalKcal > 0.0) totalKcal else (p * 4.0) + (c * 4.0) + (f * 9.0)
        val slug = cleanName.lowercase().replace(Regex("[^a-z0-9]"), "_").ifBlank { "meal" }
        val key = "custom_total_${slug}_$now"
        val item = FoodItemCacheEntity(
            barcodeOrKey = key,
            name = cleanName,
            brand = "Custom Meal",
            kcalPer100g = resolvedKcal,
            proteinPer100g = p,
            carbsPer100g = c,
            fatPer100g = f,
            servingSizeG = 100.0,
            cachedAtEpochMs = now,
            lastUsedAtEpochMs = now,
            isCustom = 1
        )
        nutritionDao.upsertFoodCache(listOf(item))
        if (alsoLog) {
            nutritionDao.insertFoodLog(
                FoodLogEntity(
                    dateEpochDay = epochDay,
                    foodKey = key,
                    foodName = cleanName,
                    grams = 100.0,
                    kcal = resolvedKcal.roundToInt(),
                    proteinG = p,
                    carbsG = c,
                    fatG = f,
                    mealSlot = mealSlot.name,
                    loggedAtEpochMs = now
                )
            )
        }
        return item
    }

    suspend fun addCustomMealTotalAndLog(
        name: String,
        totalKcal: Double,
        totalProteinG: Double,
        totalCarbsG: Double,
        totalFatG: Double,
        mealSlot: MealSlot,
        epochDay: Long = LocalDate.now().toEpochDay()
    ) {
        saveCustomMealTotal(
            name = name,
            totalKcal = totalKcal,
            totalProteinG = totalProteinG,
            totalCarbsG = totalCarbsG,
            totalFatG = totalFatG,
            mealSlot = mealSlot,
            alsoLog = true,
            epochDay = epochDay
        )
    }

    suspend fun logDirectMealTotal(
        name: String,
        totalKcal: Double,
        totalProteinG: Double,
        totalCarbsG: Double,
        totalFatG: Double,
        mealSlot: MealSlot,
        epochDay: Long = LocalDate.now().toEpochDay()
    ) {
        val now = System.currentTimeMillis()
        val cleanName = name.trim().ifBlank { "Calculated Meal" }
        val p = totalProteinG.coerceAtLeast(0.0)
        val c = totalCarbsG.coerceAtLeast(0.0)
        val f = totalFatG.coerceAtLeast(0.0)
        val resolvedKcal = if (totalKcal > 0.0) totalKcal else (p * 4.0) + (c * 4.0) + (f * 9.0)
        val slug = cleanName.lowercase().replace(Regex("[^a-z0-9]"), "_").ifBlank { "meal" }
        nutritionDao.insertFoodLog(
            FoodLogEntity(
                dateEpochDay = epochDay,
                foodKey = "custom_total_${slug}_$now",
                foodName = cleanName,
                grams = 100.0,
                kcal = resolvedKcal.roundToInt(),
                proteinG = p,
                carbsG = c,
                fatG = f,
                mealSlot = mealSlot.name,
                loggedAtEpochMs = now
            )
        )
    }

    suspend fun ensureDefaultIndianFoodsSeeded() {
        val now = System.currentTimeMillis()
        val seeded = INDIAN_DEFAULT_FOODS.mapIndexed { idx, spec ->
            FoodItemCacheEntity(
                barcodeOrKey = spec.key,
                name = spec.name,
                brand = spec.servingLabel,
                kcalPer100g = spec.kcalPer100g,
                proteinPer100g = spec.proteinPer100g,
                carbsPer100g = spec.carbsPer100g,
                fatPer100g = spec.fatPer100g,
                servingSizeG = spec.servingSizeG,
                // Slight descending offset preserves clean alphabetical/curated order when unlogged
                cachedAtEpochMs = now - idx,
                lastUsedAtEpochMs = 0L,
                isCustom = 0
            )
        }
        nutritionDao.insertFoodCacheIfAbsent(seeded)
    }

    suspend fun deleteCustomFood(barcodeOrKey: String) {
        nutritionDao.deleteCachedFood(barcodeOrKey)
    }

    suspend fun updateFoodLog(log: FoodLogEntity) {
        nutritionDao.updateFoodLog(log)
    }

    suspend fun deleteFoodLog(logId: Long) {
        nutritionDao.deleteFoodLog(logId)
    }

    private data class IndianFoodSpec(
        val key: String,
        val name: String,
        val servingLabel: String,
        val kcalPer100g: Double,
        val proteinPer100g: Double,
        val carbsPer100g: Double,
        val fatPer100g: Double,
        val servingSizeG: Double
    )

    companion object {
        private val INDIAN_DEFAULT_FOODS = listOf(
            IndianFoodSpec(
                key = "indian_default_roti",
                name = "Whole Wheat Roti (Chapati)",
                servingLabel = "Indian Meal · 1 roti ≈ 40g",
                kcalPer100g = 260.0,
                proteinPer100g = 9.0,
                carbsPer100g = 50.0,
                fatPer100g = 3.0,
                servingSizeG = 40.0
            ),
            IndianFoodSpec(
                key = "indian_default_toor_dal",
                name = "Toor Dal (Yellow Dal Tadka)",
                servingLabel = "Indian Meal · 1 bowl ≈ 150g",
                kcalPer100g = 116.0,
                proteinPer100g = 6.0,
                carbsPer100g = 14.0,
                fatPer100g = 3.6,
                servingSizeG = 150.0
            ),
            IndianFoodSpec(
                key = "indian_default_moong_dal",
                name = "Moong Dal (Cooked)",
                servingLabel = "Indian Meal · 1 bowl ≈ 150g",
                kcalPer100g = 105.0,
                proteinPer100g = 7.0,
                carbsPer100g = 15.0,
                fatPer100g = 1.8,
                servingSizeG = 150.0
            ),
            IndianFoodSpec(
                key = "indian_default_steamed_rice",
                name = "Steamed White Rice",
                servingLabel = "Indian Meal · 1 bowl ≈ 150g",
                kcalPer100g = 130.0,
                proteinPer100g = 2.7,
                carbsPer100g = 28.0,
                fatPer100g = 0.3,
                servingSizeG = 150.0
            ),
            IndianFoodSpec(
                key = "indian_default_brown_rice",
                name = "Steamed Brown Rice",
                servingLabel = "Indian Meal · 1 bowl ≈ 150g",
                kcalPer100g = 112.0,
                proteinPer100g = 2.6,
                carbsPer100g = 23.5,
                fatPer100g = 0.9,
                servingSizeG = 150.0
            ),
            IndianFoodSpec(
                key = "indian_default_paneer_raw",
                name = "Paneer (Fresh Cottage Cheese)",
                servingLabel = "Indian Meal · 1 serving ≈ 100g",
                kcalPer100g = 265.0,
                proteinPer100g = 18.3,
                carbsPer100g = 3.4,
                fatPer100g = 20.8,
                servingSizeG = 100.0
            ),
            IndianFoodSpec(
                key = "indian_default_low_fat_paneer",
                name = "Low-Fat Paneer",
                servingLabel = "Indian Meal · 1 serving ≈ 100g",
                kcalPer100g = 175.0,
                proteinPer100g = 22.0,
                carbsPer100g = 3.5,
                fatPer100g = 8.0,
                servingSizeG = 100.0
            ),
            IndianFoodSpec(
                key = "indian_default_paneer_bhurji",
                name = "Paneer Bhurji",
                servingLabel = "Indian Meal · 1 bowl ≈ 150g",
                kcalPer100g = 225.0,
                proteinPer100g = 14.0,
                carbsPer100g = 5.0,
                fatPer100g = 16.5,
                servingSizeG = 150.0
            ),
            IndianFoodSpec(
                key = "indian_default_paneer_tikka",
                name = "Grilled Paneer Tikka",
                servingLabel = "Indian Meal · 1 plate ≈ 150g",
                kcalPer100g = 215.0,
                proteinPer100g = 16.0,
                carbsPer100g = 4.5,
                fatPer100g = 15.0,
                servingSizeG = 150.0
            ),
            IndianFoodSpec(
                key = "indian_default_curd",
                name = "Plain Curd (Dahi)",
                servingLabel = "Indian Meal · 1 bowl ≈ 150g",
                kcalPer100g = 62.0,
                proteinPer100g = 3.5,
                carbsPer100g = 4.7,
                fatPer100g = 3.2,
                servingSizeG = 150.0
            ),
            IndianFoodSpec(
                key = "indian_default_rajma",
                name = "Rajma (Kidney Bean Curry)",
                servingLabel = "Indian Meal · 1 bowl ≈ 180g",
                kcalPer100g = 135.0,
                proteinPer100g = 6.5,
                carbsPer100g = 18.0,
                fatPer100g = 4.0,
                servingSizeG = 180.0
            ),
            IndianFoodSpec(
                key = "indian_default_chole",
                name = "Chana Masala (Chole)",
                servingLabel = "Indian Meal · 1 bowl ≈ 180g",
                kcalPer100g = 150.0,
                proteinPer100g = 6.8,
                carbsPer100g = 20.5,
                fatPer100g = 4.5,
                servingSizeG = 180.0
            ),
            IndianFoodSpec(
                key = "indian_default_poha",
                name = "Kanda Poha",
                servingLabel = "Indian Meal · 1 plate ≈ 150g",
                kcalPer100g = 145.0,
                proteinPer100g = 3.0,
                carbsPer100g = 24.0,
                fatPer100g = 4.2,
                servingSizeG = 150.0
            ),
            IndianFoodSpec(
                key = "indian_default_upma",
                name = "Vegetable Upma",
                servingLabel = "Indian Meal · 1 bowl ≈ 160g",
                kcalPer100g = 138.0,
                proteinPer100g = 3.5,
                carbsPer100g = 22.0,
                fatPer100g = 4.0,
                servingSizeG = 160.0
            ),
            IndianFoodSpec(
                key = "indian_default_idli",
                name = "Idli (Steamed)",
                servingLabel = "Indian Meal · 2 idlis ≈ 80g",
                kcalPer100g = 146.0,
                proteinPer100g = 4.5,
                carbsPer100g = 30.0,
                fatPer100g = 0.8,
                servingSizeG = 80.0
            ),
            IndianFoodSpec(
                key = "indian_default_plain_dosa",
                name = "Plain Dosa",
                servingLabel = "Indian Meal · 1 dosa ≈ 90g",
                kcalPer100g = 168.0,
                proteinPer100g = 4.2,
                carbsPer100g = 29.0,
                fatPer100g = 3.8,
                servingSizeG = 90.0
            ),
            IndianFoodSpec(
                key = "indian_default_besan_chilla",
                name = "Besan Chilla",
                servingLabel = "Indian Meal · 1 chilla ≈ 85g",
                kcalPer100g = 185.0,
                proteinPer100g = 9.5,
                carbsPer100g = 22.0,
                fatPer100g = 6.5,
                servingSizeG = 85.0
            ),
            IndianFoodSpec(
                key = "indian_default_moong_chilla",
                name = "Moong Dal Chilla",
                servingLabel = "Indian Meal · 1 chilla ≈ 85g",
                kcalPer100g = 152.0,
                proteinPer100g = 10.5,
                carbsPer100g = 18.0,
                fatPer100g = 4.2,
                servingSizeG = 85.0
            ),
            IndianFoodSpec(
                key = "indian_default_khichdi",
                name = "Moong Dal Khichdi",
                servingLabel = "Indian Meal · 1 bowl ≈ 200g",
                kcalPer100g = 122.0,
                proteinPer100g = 4.8,
                carbsPer100g = 19.5,
                fatPer100g = 2.8,
                servingSizeG = 200.0
            ),
            IndianFoodSpec(
                key = "indian_default_plain_paratha",
                name = "Plain Whole Wheat Paratha",
                servingLabel = "Indian Meal · 1 paratha ≈ 70g",
                kcalPer100g = 295.0,
                proteinPer100g = 7.5,
                carbsPer100g = 44.0,
                fatPer100g = 9.8,
                servingSizeG = 70.0
            ),
            IndianFoodSpec(
                key = "indian_default_aloo_paratha",
                name = "Aloo Paratha",
                servingLabel = "Indian Meal · 1 paratha ≈ 110g",
                kcalPer100g = 240.0,
                proteinPer100g = 5.2,
                carbsPer100g = 36.0,
                fatPer100g = 8.5,
                servingSizeG = 110.0
            ),
            IndianFoodSpec(
                key = "indian_default_tandoori_chicken",
                name = "Tandoori Chicken (Skinless)",
                servingLabel = "Indian Meal · 1 serving ≈ 150g",
                kcalPer100g = 165.0,
                proteinPer100g = 25.0,
                carbsPer100g = 2.5,
                fatPer100g = 6.0,
                servingSizeG = 150.0
            ),
            IndianFoodSpec(
                key = "indian_default_chicken_curry",
                name = "Homestyle Chicken Curry",
                servingLabel = "Indian Meal · 1 bowl ≈ 180g",
                kcalPer100g = 148.0,
                proteinPer100g = 15.5,
                carbsPer100g = 4.5,
                fatPer100g = 7.5,
                servingSizeG = 180.0
            ),
            IndianFoodSpec(
                key = "indian_default_soya_chunks",
                name = "Soya Chunks (Dry Weight)",
                servingLabel = "Indian Meal · 1 serving ≈ 50g dry",
                kcalPer100g = 345.0,
                proteinPer100g = 52.0,
                carbsPer100g = 33.0,
                fatPer100g = 0.5,
                servingSizeG = 50.0
            ),
            IndianFoodSpec(
                key = "indian_default_boiled_eggs",
                name = "Boiled Whole Eggs",
                servingLabel = "Indian Meal · 2 eggs ≈ 100g",
                kcalPer100g = 155.0,
                proteinPer100g = 12.6,
                carbsPer100g = 1.1,
                fatPer100g = 10.6,
                servingSizeG = 100.0
            ),
            IndianFoodSpec(
                key = "indian_default_egg_whites",
                name = "Boiled Egg Whites",
                servingLabel = "Indian Meal · 3 egg whites ≈ 99g",
                kcalPer100g = 52.0,
                proteinPer100g = 10.9,
                carbsPer100g = 0.7,
                fatPer100g = 0.2,
                servingSizeG = 99.0
            ),
            IndianFoodSpec(
                key = "indian_default_sprouts",
                name = "Sprouted Moong Salad",
                servingLabel = "Indian Meal · 1 bowl ≈ 100g",
                kcalPer100g = 78.0,
                proteinPer100g = 6.8,
                carbsPer100g = 12.0,
                fatPer100g = 0.6,
                servingSizeG = 100.0
            ),
            IndianFoodSpec(
                key = "indian_default_toned_milk",
                name = "Toned Milk",
                servingLabel = "Indian Meal · 1 glass ≈ 250g",
                kcalPer100g = 60.0,
                proteinPer100g = 3.1,
                carbsPer100g = 4.8,
                fatPer100g = 3.0,
                servingSizeG = 250.0
            )
        )
    }
}
