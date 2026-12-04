package com.example.domain.calculator

import androidx.compose.runtime.Immutable
import com.example.data.local.entity.EverydayDietItemEntity
import com.example.data.local.entity.FoodLogEntity
import com.example.domain.model.MacroTargets
import com.example.domain.model.MealSlot
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt

enum class DietaryPreferenceOverride(val label: String) {
    AUTO("Auto"),
    VEG("Veg"),
    EGGETARIAN("Eggetarian"),
    NON_VEG("Non-Veg")
}

enum class ResolvedDietaryMode(val label: String) {
    VEG("Veg"),
    EGGETARIAN("Eggetarian"),
    NON_VEG("Non-Veg")
}

@Immutable
data class MacroSummary(
    val kcal: Int = 0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0
)

@Immutable
data class ServingUnitSpec(
    val unitSingular: String,
    val unitPlural: String,
    val unitGrams: Double,
    val stepGrams: Double,
    val minGrams: Double,
    val maxGrams: Double,
    val isMultiplierUnit: Boolean = false
) {
    fun formatQuantity(grams: Double): String {
        if (isMultiplierUnit) {
            val mult = grams / unitGrams.coerceAtLeast(1.0)
            val rounded = round(mult * 10.0) / 10.0
            val text = if (rounded % 1.0 == 0.0) "${rounded.toInt()}" else "$rounded"
            return "${text}×"
        }
        if (unitSingular == "g") {
            return "${grams.roundToInt()}g"
        }
        val units = grams / unitGrams.coerceAtLeast(1.0)
        val rounded = round(units * 10.0) / 10.0
        val qtyText = if (rounded % 1.0 == 0.0) "${rounded.toInt()}" else "$rounded"
        val word = if (abs(rounded - 1.0) < 0.05) unitSingular else unitPlural
        return "$qtyText $word"
    }

    fun formatQuantityWithGrams(grams: Double): String {
        val qty = formatQuantity(grams)
        return if (isMultiplierUnit || unitSingular == "g") qty else "$qty (${grams.roundToInt()}g)"
    }
}

@Immutable
data class OptimizedItemAdjustment(
    val itemId: Long,
    val foodKey: String,
    val foodName: String,
    val mealSlot: String,
    val originalGrams: Double,
    val optimizedGrams: Double,
    val originalLabel: String,
    val optimizedLabel: String,
    val originalKcal: Int,
    val optimizedKcal: Int,
    val originalProteinG: Double,
    val optimizedProteinG: Double,
    val optimizedCarbsG: Double,
    val optimizedFatG: Double,
    val isLocked: Boolean,
    val servingSizeG: Double,
    val servingLabel: String,
    val reason: String = ""
) {
    val isChanged: Boolean get() = abs(optimizedGrams - originalGrams) >= 1.0
    val kcalDelta: Int get() = optimizedKcal - originalKcal
    val proteinDeltaG: Double get() = optimizedProteinG - originalProteinG
}

@Immutable
data class SmartSwapSuggestion(
    val id: String,
    val title: String,
    val rationale: String,
    val allowedModes: Set<ResolvedDietaryMode>,
    val replacesItemId: Long?,
    val replacesItemName: String?,
    val addedFoodKey: String,
    val addedFoodName: String,
    val addedGrams: Double,
    val addedMealSlot: MealSlot,
    val kcalDelta: Int,
    val proteinDeltaG: Double,
    val carbsDeltaG: Double,
    val fatDeltaG: Double,
    val addedKcal: Int,
    val addedProteinG: Double,
    val addedCarbsG: Double,
    val addedFatG: Double,
    val addedServingLabel: String
)

@Immutable
data class DietOptimizationPlan(
    val targets: MacroTargets,
    val baselineTotals: MacroSummary,
    val stage1Totals: MacroSummary,
    val adjustments: List<OptimizedItemAdjustment>,
    val smartSwaps: List<SmartSwapSuggestion>,
    val inferredMode: ResolvedDietaryMode,
    val effectiveMode: ResolvedDietaryMode,
    val summaryNote: String = "",
    val isAiGenerated: Boolean = false
) {
    fun totalsWithAcceptedSwaps(acceptedSwapIds: Set<String>): MacroSummary {
        val accepted = smartSwaps.filter { it.id in acceptedSwapIds }
        val kcal = (stage1Totals.kcal + accepted.sumOf { it.kcalDelta }).coerceAtLeast(0)
        val protein = (stage1Totals.proteinG + accepted.sumOf { it.proteinDeltaG }).coerceAtLeast(0.0)
        val carbs = (stage1Totals.carbsG + accepted.sumOf { it.carbsDeltaG }).coerceAtLeast(0.0)
        val fat = (stage1Totals.fatG + accepted.sumOf { it.fatDeltaG }).coerceAtLeast(0.0)
        return MacroSummary(
            kcal = kcal,
            proteinG = protein,
            carbsG = carbs,
            fatG = fat
        )
    }

    fun buildLogsToApply(
        acceptedSwapIds: Set<String>,
        epochDay: Long,
        nowEpochMs: Long = System.currentTimeMillis()
    ): List<FoodLogEntity> {
        val accepted = smartSwaps.filter { it.id in acceptedSwapIds }
        val replacedIds = accepted.mapNotNull { it.replacesItemId }.toSet()
        val baseLogs = adjustments
            .filter { it.itemId !in replacedIds && it.optimizedGrams > 0.5 }
            .mapIndexed { idx, adj ->
                FoodLogEntity(
                    dateEpochDay = epochDay,
                    foodKey = adj.foodKey,
                    foodName = adj.foodName,
                    grams = adj.optimizedGrams,
                    kcal = adj.optimizedKcal,
                    proteinG = adj.optimizedProteinG,
                    carbsG = adj.optimizedCarbsG,
                    fatG = adj.optimizedFatG,
                    mealSlot = adj.mealSlot,
                    loggedAtEpochMs = nowEpochMs + idx
                )
            }
        val swapLogs = accepted.mapIndexed { idx, swap ->
            FoodLogEntity(
                dateEpochDay = epochDay,
                foodKey = swap.addedFoodKey,
                foodName = swap.addedFoodName,
                grams = swap.addedGrams,
                kcal = swap.addedKcal,
                proteinG = swap.addedProteinG,
                carbsG = swap.addedCarbsG,
                fatG = swap.addedFatG,
                mealSlot = swap.addedMealSlot.name,
                loggedAtEpochMs = nowEpochMs + baseLogs.size + idx
            )
        }
        return baseLogs + swapLogs
    }
}

object DietOptimizerEngine {

    private val NON_VEG_KEYWORDS = listOf(
        "chicken", "mutton", "lamb", "fish", "salmon", "tuna", "rohu", "surmai",
        "prawn", "shrimp", "meat", "keema", "turkey", "pork", "beef", "bacon", "sausage"
    )
    private val EGG_KEYWORDS = listOf("egg", "omelet", "omelette", "anda", "bhurji")

    fun summarizeItems(items: List<EverydayDietItemEntity>): MacroSummary = MacroSummary(
        kcal = items.sumOf { it.kcal },
        proteinG = items.sumOf { it.proteinG },
        carbsG = items.sumOf { it.carbsG },
        fatG = items.sumOf { it.fatG }
    )

    fun inferDietaryMode(items: List<EverydayDietItemEntity>): ResolvedDietaryMode {
        var hasEgg = false
        for (item in items) {
            val hay = "${item.foodName} ${item.foodKey} ${item.servingLabel}".lowercase()
            if (NON_VEG_KEYWORDS.any { hay.contains(it) }) {
                return ResolvedDietaryMode.NON_VEG
            }
            if (!hay.contains("eggless") && !hay.contains("paneer bhurji")) {
                if (EGG_KEYWORDS.any { hay.contains(it) }) {
                    hasEgg = true
                }
            }
        }
        return if (hasEgg) ResolvedDietaryMode.EGGETARIAN else ResolvedDietaryMode.VEG
    }

    fun resolveDietaryMode(
        items: List<EverydayDietItemEntity>,
        override: DietaryPreferenceOverride
    ): ResolvedDietaryMode = when (override) {
        DietaryPreferenceOverride.AUTO -> inferDietaryMode(items)
        DietaryPreferenceOverride.VEG -> ResolvedDietaryMode.VEG
        DietaryPreferenceOverride.EGGETARIAN -> ResolvedDietaryMode.EGGETARIAN
        DietaryPreferenceOverride.NON_VEG -> ResolvedDietaryMode.NON_VEG
    }

    fun servingSpecFor(item: EverydayDietItemEntity): ServingUnitSpec {
        val hay = "${item.foodName} ${item.foodKey} ${item.servingLabel}".lowercase()
        val g = item.grams.coerceAtLeast(1.0)
        val serving = item.servingSizeG.coerceAtLeast(1.0)

        if (item.foodKey.startsWith("custom_total_")) {
            return ServingUnitSpec(
                unitSingular = "serving",
                unitPlural = "servings",
                unitGrams = 100.0,
                stepGrams = 50.0,
                minGrams = 50.0,
                maxGrams = max(250.0, g * 1.6),
                isMultiplierUnit = true
            )
        }

        if (hay.contains("roti") || hay.contains("chapati") || hay.contains("phulka")) {
            val oneRoti = if (serving in 25.0..60.0) serving else 40.0
            return ServingUnitSpec(
                unitSingular = "roti",
                unitPlural = "rotis",
                unitGrams = oneRoti,
                stepGrams = oneRoti * 0.5,
                minGrams = oneRoti * 0.5,
                maxGrams = max(oneRoti * 6.0, g * 1.6)
            )
        }

        if ((hay.contains("egg") && !hay.contains("eggless")) || item.foodKey == "indian_default_boiled_eggs") {
            val isEggWhite = hay.contains("white")
            val oneEgg = if (isEggWhite) 33.0 else 50.0
            return ServingUnitSpec(
                unitSingular = if (isEggWhite) "egg white" else "egg",
                unitPlural = if (isEggWhite) "egg whites" else "eggs",
                unitGrams = oneEgg,
                stepGrams = oneEgg,
                minGrams = oneEgg,
                maxGrams = max(oneEgg * 8.0, g * 1.6)
            )
        }

        if (hay.contains("idli")) {
            val oneIdli = 40.0
            return ServingUnitSpec(
                unitSingular = "idli",
                unitPlural = "idlis",
                unitGrams = oneIdli,
                stepGrams = oneIdli,
                minGrams = oneIdli,
                maxGrams = max(oneIdli * 6.0, g * 1.6)
            )
        }

        if (hay.contains("paratha")) {
            val oneParatha = if (serving in 50.0..150.0) serving else 70.0
            return ServingUnitSpec(
                unitSingular = "paratha",
                unitPlural = "parathas",
                unitGrams = oneParatha,
                stepGrams = oneParatha * 0.5,
                minGrams = oneParatha * 0.5,
                maxGrams = max(oneParatha * 4.0, g * 1.5)
            )
        }

        if (hay.contains("dosa") || hay.contains("chilla")) {
            val unitWord = if (hay.contains("dosa")) "dosa" else "chilla"
            val unitG = if (serving in 50.0..140.0) serving else 85.0
            return ServingUnitSpec(
                unitSingular = unitWord,
                unitPlural = "${unitWord}s",
                unitGrams = unitG,
                stepGrams = unitG * 0.5,
                minGrams = unitG * 0.5,
                maxGrams = max(unitG * 4.0, g * 1.6)
            )
        }

        if (hay.contains("whey") || hay.contains("protein shake") || hay.contains("scoop")) {
            val oneScoop = if (serving in 20.0..400.0 && serving != 100.0) serving else g.coerceIn(25.0, 350.0)
            return ServingUnitSpec(
                unitSingular = "scoop",
                unitPlural = "scoops",
                unitGrams = oneScoop,
                stepGrams = oneScoop * 0.5,
                minGrams = oneScoop * 0.5,
                maxGrams = max(oneScoop * 3.0, g * 1.8)
            )
        }

        if (hay.contains("milk") || hay.contains("lassi") || hay.contains("buttermilk")) {
            val oneGlass = if (serving in 150.0..350.0) serving else 250.0
            return ServingUnitSpec(
                unitSingular = "glass",
                unitPlural = "glasses",
                unitGrams = oneGlass,
                stepGrams = oneGlass * 0.5,
                minGrams = oneGlass * 0.5,
                maxGrams = max(oneGlass * 3.0, g * 1.6)
            )
        }

        if (item.servingLabel.contains("bowl", ignoreCase = true) ||
            hay.contains("dal") || hay.contains("rice") || hay.contains("curd") ||
            hay.contains("rajma") || hay.contains("chole") || hay.contains("khichdi") ||
            hay.contains("sabzi") || hay.contains("upma") || hay.contains("sprouts") || hay.contains("poha")
        ) {
            val oneBowl = if (serving in 75.0..250.0) serving else 150.0
            return ServingUnitSpec(
                unitSingular = "bowl",
                unitPlural = "bowls",
                unitGrams = oneBowl,
                stepGrams = oneBowl * 0.5,
                minGrams = oneBowl * 0.5,
                maxGrams = max(oneBowl * 3.0, g * 1.6)
            )
        }

        val step = when {
            serving <= 55.0 -> 10.0
            else -> 25.0
        }
        return ServingUnitSpec(
            unitSingular = "g",
            unitPlural = "g",
            unitGrams = 1.0,
            stepGrams = step,
            minGrams = max(step, round((g * 0.4) / step) * step),
            maxGrams = max(g * 1.8, serving * 2.5)
        )
    }

    fun stepItemGrams(item: EverydayDietItemEntity, deltaSteps: Int): Double {
        val spec = servingSpecFor(item)
        val raw = item.grams + (deltaSteps * spec.stepGrams)
        val snapped = snapToStep(raw, spec.stepGrams)
        return snapped.coerceAtLeast(spec.stepGrams.coerceAtMost(spec.minGrams))
    }

    fun optimize(
        items: List<EverydayDietItemEntity>,
        targets: MacroTargets,
        preferenceOverride: DietaryPreferenceOverride
    ): DietOptimizationPlan? {
        if (items.isEmpty()) return null

        val inferredMode = inferDietaryMode(items)
        val effectiveMode = resolveDietaryMode(items, preferenceOverride)
        val baselineTotals = summarizeItems(items)

        val specs = items.map { servingSpecFor(it) }
        val currentGrams = items.map { it.grams.coerceAtLeast(1.0) }.toDoubleArray()
        val rates = items.map { item ->
            val baseG = item.grams.coerceAtLeast(1.0)
            MacroRate(
                kcalPerG = item.kcal.toDouble() / baseG,
                proteinPerG = item.proteinG / baseG,
                carbsPerG = item.carbsG / baseG,
                fatPerG = item.fatG / baseG
            )
        }

        val candidateGrams = items.mapIndexed { idx, item ->
            if (item.isLocked) {
                listOf(item.grams.coerceAtLeast(1.0))
            } else {
                buildCandidateGrams(item.grams.coerceAtLeast(1.0), specs[idx])
            }
        }

        val working = currentGrams.copyOf()

        fun computeTotals(arr: DoubleArray): MacroSummary {
            var k = 0.0
            var p = 0.0
            var c = 0.0
            var f = 0.0
            for (i in arr.indices) {
                k += rates[i].kcalPerG * arr[i]
                p += rates[i].proteinPerG * arr[i]
                c += rates[i].carbsPerG * arr[i]
                f += rates[i].fatPerG * arr[i]
            }
            return MacroSummary(
                kcal = k.roundToInt(),
                proteinG = p,
                carbsG = c,
                fatG = f
            )
        }

        fun objectiveLoss(arr: DoubleArray): Double {
            val tot = computeTotals(arr)
            val targetK = targets.targetKcal.coerceAtLeast(800).toDouble()
            val targetP = targets.proteinG.coerceAtLeast(40).toDouble()
            val targetC = targets.carbsG.coerceAtLeast(40).toDouble()
            val targetF = targets.fatG.coerceAtLeast(25).toDouble()

            val kcalDiff = (tot.kcal - targetK) / targetK
            val kcalLoss = if (kcalDiff > 0) (kcalDiff * 2.4) * (kcalDiff * 2.4) else (kcalDiff * 1.9) * (kcalDiff * 1.9)

            val pDiff = (tot.proteinG - targetP) / targetP
            val proteinLoss = if (pDiff < 0) (pDiff * 2.9) * (pDiff * 2.9) else (pDiff * 0.7) * (pDiff * 0.7)

            val cDiff = (tot.carbsG - targetC) / targetC
            val carbLoss = (cDiff * 0.85) * (cDiff * 0.85)

            val fDiff = (tot.fatG - targetF) / targetF
            val fatLoss = if (fDiff > 0) (fDiff * 1.25) * (fDiff * 1.25) else (fDiff * 0.7) * (fDiff * 0.7)

            // Gentle regularization so the optimizer keeps the user's diet close to their natural portions
            var changePenalty = 0.0
            for (i in arr.indices) {
                val rel = (arr[i] - currentGrams[i]) / currentGrams[i].coerceAtLeast(1.0)
                changePenalty += (rel * rel) * 0.035
            }

            return kcalLoss + proteinLoss + carbLoss + fatLoss + changePenalty
        }

        // Coordinate descent (multiple passes over discrete practical serving candidates)
        repeat(6) {
            var improved = false
            for (i in working.indices) {
                if (items[i].isLocked) continue
                var bestG = working[i]
                var bestLoss = objectiveLoss(working)
                for (cand in candidateGrams[i]) {
                    working[i] = cand
                    val loss = objectiveLoss(working)
                    if (loss + 1e-6 < bestLoss) {
                        bestLoss = loss
                        bestG = cand
                        improved = true
                    }
                }
                working[i] = bestG
            }

            // Pairwise trade-off pass: decrease one high-carb/fat item while increasing a protein-dense item
            for (i in working.indices) {
                if (items[i].isLocked) continue
                for (j in working.indices) {
                    if (i == j || items[j].isLocked) continue
                    val idxI = candidateGrams[i].indexOfFirst { abs(it - working[i]) < 0.5 }
                    val idxJ = candidateGrams[j].indexOfFirst { abs(it - working[j]) < 0.5 }
                    if (idxI > 0 && idxJ >= 0 && idxJ + 1 < candidateGrams[j].size) {
                        val prevI = working[i]
                        val prevJ = working[j]
                        val curLoss = objectiveLoss(working)
                        working[i] = candidateGrams[i][idxI - 1]
                        working[j] = candidateGrams[j][idxJ + 1]
                        if (objectiveLoss(working) + 1e-6 < curLoss) {
                            improved = true
                        } else {
                            working[i] = prevI
                            working[j] = prevJ
                        }
                    }
                }
            }
            if (!improved) return@repeat
        }

        val stage1Totals = computeTotals(working)
        val adjustments = items.mapIndexed { idx, item ->
            val optG = working[idx]
            val spec = specs[idx]
            val r = rates[idx]
            OptimizedItemAdjustment(
                itemId = item.id,
                foodKey = item.foodKey,
                foodName = item.foodName,
                mealSlot = item.mealSlot,
                originalGrams = item.grams,
                optimizedGrams = optG,
                originalLabel = spec.formatQuantity(item.grams),
                optimizedLabel = spec.formatQuantity(optG),
                originalKcal = item.kcal,
                optimizedKcal = (r.kcalPerG * optG).roundToInt(),
                originalProteinG = item.proteinG,
                optimizedProteinG = r.proteinPerG * optG,
                optimizedCarbsG = r.carbsPerG * optG,
                optimizedFatG = r.fatPerG * optG,
                isLocked = item.isLocked,
                servingSizeG = item.servingSizeG,
                servingLabel = item.servingLabel
            )
        }

        val swaps = buildSmartSwaps(
            adjustments = adjustments,
            stage1Totals = stage1Totals,
            targets = targets,
            effectiveMode = effectiveMode
        )

        return DietOptimizationPlan(
            targets = targets,
            baselineTotals = baselineTotals,
            stage1Totals = stage1Totals,
            adjustments = adjustments,
            smartSwaps = swaps,
            inferredMode = inferredMode,
            effectiveMode = effectiveMode
        )
    }

    private fun buildCandidateGrams(originalGrams: Double, spec: ServingUnitSpec): List<Double> {
        val minG = min(originalGrams, max(spec.minGrams, snapToStep(originalGrams * 0.45, spec.stepGrams))).coerceAtLeast(spec.minGrams.coerceAtMost(originalGrams))
        val maxG = max(originalGrams, min(spec.maxGrams, snapToStep(originalGrams * 1.85, spec.stepGrams)))
        val out = linkedSetOf<Double>()
        var v = minG
        var guard = 0
        while (v <= maxG + 0.01 && guard < 40) {
            out += v
            v += spec.stepGrams
            guard++
        }
        out += originalGrams
        return out.sorted()
    }

    private fun snapToStep(value: Double, step: Double): Double {
        if (step <= 0.0) return value
        return (round(value / step) * step).coerceAtLeast(step)
    }

    private fun buildSmartSwaps(
        adjustments: List<OptimizedItemAdjustment>,
        stage1Totals: MacroSummary,
        targets: MacroTargets,
        effectiveMode: ResolvedDietaryMode
    ): List<SmartSwapSuggestion> {
        val proteinShortfallG = targets.proteinG - stage1Totals.proteinG
        val kcalSurplus = stage1Totals.kcal - targets.targetKcal
        val fatSurplusG = stage1Totals.fatG - targets.fatG

        val needsSwap = proteinShortfallG >= 10.0 || kcalSurplus >= 120 || fatSurplusG >= 14.0
        if (!needsSwap) return emptyList()

        val suggestions = mutableListOf<SmartSwapSuggestion>()
        var simulatedProteinGap = proteinShortfallG
        var simulatedKcalDelta = kcalSurplus.toDouble()

        // 1. Swap Whole Eggs -> Boiled Egg Whites (if Eggetarian or Non-Veg)
        if (effectiveMode == ResolvedDietaryMode.EGGETARIAN || effectiveMode == ResolvedDietaryMode.NON_VEG) {
            val eggAdj = adjustments.firstOrNull {
                !it.isLocked &&
                    it.foodName.contains("egg", ignoreCase = true) &&
                    !it.foodName.contains("white", ignoreCase = true) &&
                    it.optimizedGrams >= 100.0
            }
            if (eggAdj != null && (simulatedProteinGap >= 8.0 || simulatedKcalDelta >= 80.0 || fatSurplusG >= 10.0)) {
                val wholeEggsBefore = (eggAdj.optimizedGrams / 50.0).roundToInt().coerceAtLeast(2)
                val whitesCount = (wholeEggsBefore * 1.5).roundToInt().coerceIn(4, 10)
                val addedGrams = whitesCount * 33.0
                val addedKcal = (addedGrams * 0.52).roundToInt()
                val addedP = addedGrams * 0.109
                val addedC = addedGrams * 0.007
                val addedF = addedGrams * 0.002

                val suggestion = SmartSwapSuggestion(
                    id = "swap_eggs_to_whites",
                    title = "Swap $wholeEggsBefore whole eggs → $whitesCount egg whites",
                    rationale = "Cuts dietary fat and excess calories while keeping lean protein high",
                    allowedModes = setOf(ResolvedDietaryMode.EGGETARIAN, ResolvedDietaryMode.NON_VEG),
                    replacesItemId = eggAdj.itemId,
                    replacesItemName = eggAdj.foodName,
                    addedFoodKey = "indian_default_egg_whites",
                    addedFoodName = "Boiled Egg Whites",
                    addedGrams = addedGrams,
                    addedMealSlot = runCatching { MealSlot.valueOf(eggAdj.mealSlot) }.getOrDefault(MealSlot.BREAKFAST),
                    kcalDelta = addedKcal - eggAdj.optimizedKcal,
                    proteinDeltaG = addedP - eggAdj.optimizedProteinG,
                    carbsDeltaG = addedC - eggAdj.optimizedCarbsG,
                    fatDeltaG = addedF - eggAdj.optimizedFatG,
                    addedKcal = addedKcal,
                    addedProteinG = addedP,
                    addedCarbsG = addedC,
                    addedFatG = addedF,
                    addedServingLabel = "$whitesCount egg whites"
                )
                suggestions += suggestion
                simulatedProteinGap -= suggestion.proteinDeltaG
                simulatedKcalDelta += suggestion.kcalDelta
            }
        }

        // 2. Swap Regular Paneer -> Low-Fat Paneer (All dietary modes)
        val paneerAdj = adjustments.firstOrNull {
            !it.isLocked &&
                it.foodName.contains("paneer", ignoreCase = true) &&
                !it.foodName.contains("low-fat", ignoreCase = true) &&
                !it.foodName.contains("low fat", ignoreCase = true) &&
                (it.optimizedFatG / it.optimizedGrams.coerceAtLeast(1.0)) * 100.0 > 12.0
        }
        if (paneerAdj != null && (simulatedProteinGap >= 6.0 || simulatedKcalDelta >= 70.0 || fatSurplusG >= 10.0)) {
            val g = paneerAdj.optimizedGrams
            val addedKcal = (g * 1.75).roundToInt()
            val addedP = g * 0.22
            val addedC = g * 0.035
            val addedF = g * 0.08
            val suggestion = SmartSwapSuggestion(
                id = "swap_paneer_low_fat",
                title = "Switch to Low-Fat Paneer (${g.roundToInt()}g)",
                rationale = "Saves ~${(paneerAdj.optimizedKcal - addedKcal).coerceAtLeast(0)} kcal and adds +${(addedP - paneerAdj.optimizedProteinG).roundToInt().coerceAtLeast(0)}g protein",
                allowedModes = setOf(ResolvedDietaryMode.VEG, ResolvedDietaryMode.EGGETARIAN, ResolvedDietaryMode.NON_VEG),
                replacesItemId = paneerAdj.itemId,
                replacesItemName = paneerAdj.foodName,
                addedFoodKey = "indian_default_low_fat_paneer",
                addedFoodName = "Low-Fat Paneer",
                addedGrams = g,
                addedMealSlot = runCatching { MealSlot.valueOf(paneerAdj.mealSlot) }.getOrDefault(MealSlot.LUNCH),
                kcalDelta = addedKcal - paneerAdj.optimizedKcal,
                proteinDeltaG = addedP - paneerAdj.optimizedProteinG,
                carbsDeltaG = addedC - paneerAdj.optimizedCarbsG,
                fatDeltaG = addedF - paneerAdj.optimizedFatG,
                addedKcal = addedKcal,
                addedProteinG = addedP,
                addedCarbsG = addedC,
                addedFatG = addedF,
                addedServingLabel = "${g.roundToInt()}g"
            )
            suggestions += suggestion
            simulatedProteinGap -= suggestion.proteinDeltaG
            simulatedKcalDelta += suggestion.kcalDelta
        }

        // 3. Swap Paratha -> Whole Wheat Roti (if calorie or fat surplus persists)
        val parathaAdj = adjustments.firstOrNull {
            !it.isLocked &&
                it.foodName.contains("paratha", ignoreCase = true) &&
                (simulatedKcalDelta >= 100.0 || fatSurplusG >= 10.0)
        }
        if (parathaAdj != null) {
            val rotiCount = max(1, (parathaAdj.optimizedKcal / 180.0).roundToInt()).coerceAtMost(3)
            val addedG = rotiCount * 40.0
            val addedKcal = (addedG * 2.60).roundToInt()
            val addedP = addedG * 0.09
            val addedC = addedG * 0.50
            val addedF = addedG * 0.03
            val suggestion = SmartSwapSuggestion(
                id = "swap_paratha_to_roti",
                title = "Swap ${parathaAdj.foodName} → $rotiCount Whole Wheat Roti",
                rationale = "Trims cooking fat while keeping familiar roti satiety",
                allowedModes = setOf(ResolvedDietaryMode.VEG, ResolvedDietaryMode.EGGETARIAN, ResolvedDietaryMode.NON_VEG),
                replacesItemId = parathaAdj.itemId,
                replacesItemName = parathaAdj.foodName,
                addedFoodKey = "indian_default_roti",
                addedFoodName = "Whole Wheat Roti (Chapati)",
                addedGrams = addedG,
                addedMealSlot = runCatching { MealSlot.valueOf(parathaAdj.mealSlot) }.getOrDefault(MealSlot.BREAKFAST),
                kcalDelta = addedKcal - parathaAdj.optimizedKcal,
                proteinDeltaG = addedP - parathaAdj.optimizedProteinG,
                carbsDeltaG = addedC - parathaAdj.optimizedCarbsG,
                fatDeltaG = addedF - parathaAdj.optimizedFatG,
                addedKcal = addedKcal,
                addedProteinG = addedP,
                addedCarbsG = addedC,
                addedFatG = addedF,
                addedServingLabel = "$rotiCount roti"
            )
            suggestions += suggestion
            simulatedProteinGap -= suggestion.proteinDeltaG
            simulatedKcalDelta += suggestion.kcalDelta
        }

        // 4. Add a lean protein booster if protein still falls short by >= 12g
        if (simulatedProteinGap >= 12.0 && suggestions.size < 3) {
            val booster = when (effectiveMode) {
                ResolvedDietaryMode.NON_VEG -> {
                    val g = if (simulatedProteinGap >= 25.0) 150.0 else 100.0
                    val k = (g * 1.65).roundToInt()
                    val p = g * 0.25
                    val c = g * 0.025
                    val f = g * 0.06
                    SmartSwapSuggestion(
                        id = "boost_tandoori_chicken",
                        title = "Add Tandoori Chicken (${g.roundToInt()}g)",
                        rationale = "Closes +${p.roundToInt()}g of your remaining protein gap with minimal fat",
                        allowedModes = setOf(ResolvedDietaryMode.NON_VEG),
                        replacesItemId = null,
                        replacesItemName = null,
                        addedFoodKey = "indian_default_tandoori_chicken",
                        addedFoodName = "Tandoori Chicken (Skinless)",
                        addedGrams = g,
                        addedMealSlot = MealSlot.DINNER,
                        kcalDelta = k,
                        proteinDeltaG = p,
                        carbsDeltaG = c,
                        fatDeltaG = f,
                        addedKcal = k,
                        addedProteinG = p,
                        addedCarbsG = c,
                        addedFatG = f,
                        addedServingLabel = "${g.roundToInt()}g"
                    )
                }

                ResolvedDietaryMode.EGGETARIAN -> {
                    val whitesCount = if (simulatedProteinGap >= 18.0) 5 else 4
                    val g = whitesCount * 33.0
                    val k = (g * 0.52).roundToInt()
                    val p = g * 0.109
                    val c = g * 0.007
                    val f = g * 0.002
                    SmartSwapSuggestion(
                        id = "boost_egg_whites",
                        title = "Add $whitesCount Boiled Egg Whites",
                        rationale = "Adds +${p.roundToInt()}g pure protein for only $k kcal",
                        allowedModes = setOf(ResolvedDietaryMode.EGGETARIAN, ResolvedDietaryMode.NON_VEG),
                        replacesItemId = null,
                        replacesItemName = null,
                        addedFoodKey = "indian_default_egg_whites",
                        addedFoodName = "Boiled Egg Whites",
                        addedGrams = g,
                        addedMealSlot = MealSlot.SNACK,
                        kcalDelta = k,
                        proteinDeltaG = p,
                        carbsDeltaG = c,
                        fatDeltaG = f,
                        addedKcal = k,
                        addedProteinG = p,
                        addedCarbsG = c,
                        addedFatG = f,
                        addedServingLabel = "$whitesCount egg whites"
                    )
                }

                ResolvedDietaryMode.VEG -> {
                    if (simulatedKcalDelta > 40.0 || adjustments.any { it.foodKey == "indian_default_soya_chunks" }) {
                        val g = 100.0
                        val k = 175
                        val p = 22.0
                        val c = 3.5
                        val f = 8.0
                        SmartSwapSuggestion(
                            id = "boost_low_fat_paneer",
                            title = "Add Low-Fat Paneer (100g)",
                            rationale = "Vegetarian lean protein boost (+22g protein, 175 kcal)",
                            allowedModes = setOf(ResolvedDietaryMode.VEG, ResolvedDietaryMode.EGGETARIAN, ResolvedDietaryMode.NON_VEG),
                            replacesItemId = null,
                            replacesItemName = null,
                            addedFoodKey = "indian_default_low_fat_paneer",
                            addedFoodName = "Low-Fat Paneer",
                            addedGrams = g,
                            addedMealSlot = MealSlot.SNACK,
                            kcalDelta = k,
                            proteinDeltaG = p,
                            carbsDeltaG = c,
                            fatDeltaG = f,
                            addedKcal = k,
                            addedProteinG = p,
                            addedCarbsG = c,
                            addedFatG = f,
                            addedServingLabel = "100g"
                        )
                    } else {
                        val g = 40.0
                        val k = (g * 3.45).roundToInt()
                        val p = g * 0.52
                        val c = g * 0.33
                        val f = g * 0.005
                        SmartSwapSuggestion(
                            id = "boost_soya_chunks",
                            title = "Add Soya Chunks (40g dry)",
                            rationale = "High-efficiency veg protein (+${p.roundToInt()}g protein, $k kcal)",
                            allowedModes = setOf(ResolvedDietaryMode.VEG, ResolvedDietaryMode.EGGETARIAN, ResolvedDietaryMode.NON_VEG),
                            replacesItemId = null,
                            replacesItemName = null,
                            addedFoodKey = "indian_default_soya_chunks",
                            addedFoodName = "Soya Chunks (Dry Weight)",
                            addedGrams = g,
                            addedMealSlot = MealSlot.SNACK,
                            kcalDelta = k,
                            proteinDeltaG = p,
                            carbsDeltaG = c,
                            fatDeltaG = f,
                            addedKcal = k,
                            addedProteinG = p,
                            addedCarbsG = c,
                            addedFatG = f,
                            addedServingLabel = "40g dry"
                        )
                    }
                }
            }
            suggestions += booster
        }

        return suggestions.filter { effectiveMode in it.allowedModes }.take(3)
    }

    private data class MacroRate(
        val kcalPerG: Double,
        val proteinPerG: Double,
        val carbsPerG: Double,
        val fatPerG: Double
    )
}
