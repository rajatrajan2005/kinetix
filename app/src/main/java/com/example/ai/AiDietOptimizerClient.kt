package com.example.ai

import android.util.Log
import androidx.compose.runtime.Immutable
import com.example.data.local.entity.EverydayDietItemEntity
import com.example.domain.calculator.DietOptimizationPlan
import com.example.domain.calculator.DietOptimizerEngine
import com.example.domain.calculator.MacroSummary
import com.example.domain.calculator.OptimizedItemAdjustment
import com.example.domain.calculator.ResolvedDietaryMode
import com.example.domain.calculator.SmartSwapSuggestion
import com.example.domain.model.ActivityLevel
import com.example.domain.model.MacroTargets
import com.example.domain.model.MealSlot
import com.example.domain.model.NutritionGoal
import com.example.domain.model.Sex
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt

private const val TAG = "AiDietOptimizer"

@Immutable
data class DietOptimizeAiInput(
    val age: Int,
    val sex: Sex,
    val heightCm: Double,
    val weightKg: Double,
    val activityLevel: ActivityLevel,
    val nutritionGoal: NutritionGoal,
    val targets: MacroTargets,
    val dietaryMode: ResolvedDietaryMode,
    val items: List<EverydayDietItemEntity>,
    val focusPrompt: String = ""
)

interface DietOptimizerAi {
    suspend fun optimizeDiet(input: DietOptimizeAiInput): Result<DietOptimizationPlan>
}

class FirebaseAiDietOptimizerClient : DietOptimizerAi {

    private val adjustmentSchema = Schema.obj(
        properties = mapOf(
            "itemId" to Schema.integer(description = "Exact numeric itemId from the provided Everyday Diet list"),
            "optimizedGrams" to Schema.double(description = "Recommended daily portion in grams (keep exact original grams if item is locked)"),
            "reason" to Schema.string(description = "Brief 3-8 word explanation, e.g. 'Reduced from 3 to 2 rotis'")
        ),
        optionalProperties = listOf("reason")
    )

    private val smartSwapSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short actionable swap or addition title, e.g. 'Swap Whole Eggs -> Boiled Egg Whites'"),
            "rationale" to Schema.string(description = "1 concise sentence explaining the calorie or protein benefit"),
            "replacesItemId" to Schema.integer(description = "Exact itemId of an UNLOCKED item to replace, or -1 if this is an additive food"),
            "addedFoodName" to Schema.string(description = "Name of the replacement or added food"),
            "addedServingLabel" to Schema.string(description = "Practical serving label, e.g. '150g', '4 egg whites', '1 scoop (32g)'"),
            "addedGrams" to Schema.double(description = "Weight in grams"),
            "addedMealSlot" to Schema.string(description = "One of BREAKFAST, LUNCH, DINNER, SNACK"),
            "addedKcal" to Schema.integer(description = "Calories for addedGrams"),
            "addedProteinG" to Schema.double(description = "Protein in grams for addedGrams"),
            "addedCarbsG" to Schema.double(description = "Carbohydrates in grams for addedGrams"),
            "addedFatG" to Schema.double(description = "Fat in grams for addedGrams")
        )
    )

    private val optimizeSchema = Schema.obj(
        properties = mapOf(
            "coachSummary" to Schema.string(description = "1-2 sentences summarizing how the AI adjusted portions and swaps to fit the user's targets"),
            "portionAdjustments" to Schema.array(
                items = adjustmentSchema,
                description = "One entry per item in the Everyday Diet list"
            ),
            "smartSwaps" to Schema.array(
                items = smartSwapSchema,
                description = "0 to 3 high-impact swaps or protein/fiber additions respecting dietary rules and locks"
            )
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = optimizeSchema
                temperature = 0.25f
            }
        )
    }

    override suspend fun optimizeDiet(input: DietOptimizeAiInput): Result<DietOptimizationPlan> {
        if (input.items.isEmpty()) {
            return Result.failure(IllegalArgumentException("Add or import at least one food item before optimizing."))
        }
        val baseline = DietOptimizerEngine.summarizeItems(input.items)
        val dietaryRule = when (input.dietaryMode) {
            ResolvedDietaryMode.VEG -> "STRICTLY VEGETARIAN (no meat, fish, poultry, or eggs; dairy/paneer/tofu/soya/dal allowed)"
            ResolvedDietaryMode.EGGETARIAN -> "EGGETARIAN (eggs and dairy allowed; no meat, fish, or poultry)"
            ResolvedDietaryMode.NON_VEG -> "NON-VEGETARIAN (chicken, fish, eggs, paneer, legumes all allowed)"
        }
        val itemsDescription = input.items.joinToString("\n") { item ->
            val spec = DietOptimizerEngine.servingSpecFor(item)
            val lockTag = if (item.isLocked) "LOCKED (MUST NOT CHANGE)" else "UNLOCKED"
            "- itemId=${item.id} | name=\"${item.foodName}\" | slot=${item.mealSlot} | portion=\"${spec.formatQuantityWithGrams(item.grams)}\" | grams=${item.grams.roundToInt()} | kcal=${item.kcal} | P=${item.proteinG.roundToInt()}g | C=${item.carbsG.roundToInt()}g | F=${item.fatG.roundToInt()}g | $lockTag"
        }
        val focusLine = input.focusPrompt.trim().takeIf { it.isNotBlank() }
            ?: "Keep the user's familiar foods recognizable while hitting calorie and protein targets cleanly"

        val prompt = """
            Optimize this user's Everyday Diet by tuning portion sizes and recommending up to 3 practical smart swaps or additions:

            User Profile & Targets:
            - Profile: ${input.age} yrs, ${input.sex.label}, ${input.heightCm.roundToInt()} cm, ${input.weightKg.roundToInt()} kg
            - Activity Level: ${input.activityLevel.label} (${input.activityLevel.subtitle})
            - Nutrition Goal: ${input.nutritionGoal.label} (${input.nutritionGoal.subtitle})
            - Daily Targets: ${input.targets.targetKcal} kcal | Protein ${input.targets.proteinG}g | Carbs ${input.targets.carbsG}g | Fat ${input.targets.fatG}g
            - Current Baseline Totals: ${baseline.kcal} kcal | Protein ${baseline.proteinG.roundToInt()}g | Carbs ${baseline.carbsG.roundToInt()}g | Fat ${baseline.fatG.roundToInt()}g
            - Dietary Rule for Swaps: $dietaryRule
            - User Preference: $focusLine

            Current Everyday Diet Items:
            $itemsDescription

            Rules:
            1. Return a portionAdjustment for EVERY itemId listed above.
            2. If an item is LOCKED, keep its optimizedGrams equal to its current grams and do NOT replace it in smartSwaps.
            3. Keep portion sizes realistic for everyday eating (avoid shrinking a meal to 0g or inflating beyond 2.2x).
            4. Recommend 0-3 smartSwaps ONLY when portion tuning alone still leaves a noticeable calorie, fat, or protein gap (or a clear quality upgrade). Set replacesItemId to -1 for additive items, or to an UNLOCKED itemId when replacing a food.
            5. All smartSwaps must strictly obey the Dietary Rule above.
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) {
                model.generateContent(prompt)
            }
            val jsonText = response.text?.trim()
            if (jsonText.isNullOrBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty optimization response."))
            }
            val plan = parseOptimizationJson(input, jsonText)
            Result.success(plan)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Diet optimization timed out", e)
            Result.failure(Exception("AI diet optimization timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI diet optimization failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Failed to optimize diet with AI."))
        }
    }

    companion object {
        fun parseOptimizationJson(input: DietOptimizeAiInput, jsonString: String): DietOptimizationPlan {
            val root = JSONObject(jsonString)
            val coachSummary = root.optString(
                "coachSummary",
                "AI tuned your portions and suggested practical swaps toward your daily targets."
            ).ifBlank { "AI tuned your portions and suggested practical swaps toward your daily targets." }

            val adjArr = root.optJSONArray("portionAdjustments")
            val rawAdjById = mutableMapOf<Long, Pair<Double, String>>()
            if (adjArr != null) {
                for (i in 0 until adjArr.length()) {
                    val obj = adjArr.optJSONObject(i) ?: continue
                    val id = obj.optLong("itemId", -1L)
                    if (id >= 0L) {
                        val grams = obj.optDouble("optimizedGrams", -1.0)
                        val reason = obj.optString("reason", "").trim()
                        if (grams > 0.0) {
                            rawAdjById[id] = grams to reason
                        }
                    }
                }
            }

            val baselineTotals = DietOptimizerEngine.summarizeItems(input.items)
            val inferredMode = DietOptimizerEngine.inferDietaryMode(input.items)

            val adjustments = input.items.map { item ->
                val baseG = item.grams.coerceAtLeast(1.0)
                val spec = DietOptimizerEngine.servingSpecFor(item)
                val aiPair = rawAdjById[item.id]

                val optG: Double
                val reason: String
                if (item.isLocked) {
                    optG = baseG
                    reason = "Locked by user"
                } else if (aiPair != null) {
                    val minAllowed = min(baseG, max(spec.minGrams, baseG * 0.35))
                    val maxAllowed = max(baseG, max(spec.maxGrams, baseG * 2.2))
                    val clamped = aiPair.first.coerceIn(minAllowed, maxAllowed)
                    optG = snapPracticalGrams(clamped, spec.unitSingular, spec.stepGrams)
                    reason = aiPair.second
                } else {
                    optG = baseG
                    reason = ""
                }

                val kcalPerG = item.kcal.toDouble() / baseG
                val pPerG = item.proteinG / baseG
                val cPerG = item.carbsG / baseG
                val fPerG = item.fatG / baseG

                OptimizedItemAdjustment(
                    itemId = item.id,
                    foodKey = item.foodKey,
                    foodName = item.foodName,
                    mealSlot = item.mealSlot,
                    originalGrams = baseG,
                    optimizedGrams = optG,
                    originalLabel = spec.formatQuantity(baseG),
                    optimizedLabel = spec.formatQuantity(optG),
                    originalKcal = item.kcal,
                    optimizedKcal = (kcalPerG * optG).roundToInt(),
                    originalProteinG = item.proteinG,
                    optimizedProteinG = pPerG * optG,
                    optimizedCarbsG = cPerG * optG,
                    optimizedFatG = fPerG * optG,
                    isLocked = item.isLocked,
                    servingSizeG = item.servingSizeG,
                    servingLabel = item.servingLabel,
                    reason = reason
                )
            }

            val stage1Totals = MacroSummary(
                kcal = adjustments.sumOf { it.optimizedKcal },
                proteinG = adjustments.sumOf { it.optimizedProteinG },
                carbsG = adjustments.sumOf { it.optimizedCarbsG },
                fatG = adjustments.sumOf { it.optimizedFatG }
            )

            val adjById = adjustments.associateBy { it.itemId }
            val swapsArr = root.optJSONArray("smartSwaps")
            val swaps = mutableListOf<SmartSwapSuggestion>()
            if (swapsArr != null) {
                for (i in 0 until min(swapsArr.length(), 4)) {
                    val obj = swapsArr.optJSONObject(i) ?: continue
                    val addedName = obj.optString("addedFoodName", "").trim()
                    if (addedName.isBlank()) continue

                    val rawReplaceId = obj.optLong("replacesItemId", -1L)
                    val replacedAdj = if (rawReplaceId > 0L) adjById[rawReplaceId] else null
                    // Never allow replacing a locked item
                    if (replacedAdj != null && replacedAdj.isLocked) continue

                    val addedGrams = obj.optDouble("addedGrams", 100.0).coerceIn(10.0, 1000.0)
                    val p = obj.optDouble("addedProteinG", 0.0).coerceAtLeast(0.0)
                    val c = obj.optDouble("addedCarbsG", 0.0).coerceAtLeast(0.0)
                    val f = obj.optDouble("addedFatG", 0.0).coerceAtLeast(0.0)
                    val rawKcal = obj.optInt("addedKcal", 0)
                    val addedKcal = if (rawKcal > 0) rawKcal else ((p * 4.0) + (c * 4.0) + (f * 9.0)).roundToInt()

                    val kcalDelta = addedKcal - (replacedAdj?.optimizedKcal ?: 0)
                    val pDelta = p - (replacedAdj?.optimizedProteinG ?: 0.0)
                    val cDelta = c - (replacedAdj?.optimizedCarbsG ?: 0.0)
                    val fDelta = f - (replacedAdj?.optimizedFatG ?: 0.0)

                    val slug = addedName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                    val slot = FirebaseAiMealPlannerClient.parseMealSlot(obj.optString("addedMealSlot", "SNACK"))
                    val servingLabel = obj.optString("addedServingLabel", "${addedGrams.roundToInt()}g")
                        .ifBlank { "${addedGrams.roundToInt()}g" }
                    val title = obj.optString("title", "").ifBlank {
                        if (replacedAdj != null) "Swap ${replacedAdj.foodName} → $addedName" else "Add $addedName ($servingLabel)"
                    }
                    val rationale = obj.optString("rationale", "Balances your daily calories and protein.")
                        .ifBlank { "Balances your daily calories and protein." }

                    swaps += SmartSwapSuggestion(
                        id = "ai_swap_${i}_$slug",
                        title = title,
                        rationale = rationale,
                        allowedModes = setOf(input.dietaryMode),
                        replacesItemId = replacedAdj?.itemId,
                        replacesItemName = replacedAdj?.foodName,
                        addedFoodKey = "ai_opt_$slug",
                        addedFoodName = addedName,
                        addedGrams = addedGrams,
                        addedMealSlot = slot,
                        kcalDelta = kcalDelta,
                        proteinDeltaG = pDelta,
                        carbsDeltaG = cDelta,
                        fatDeltaG = fDelta,
                        addedKcal = addedKcal,
                        addedProteinG = p,
                        addedCarbsG = c,
                        addedFatG = f,
                        addedServingLabel = servingLabel
                    )
                }
            }

            return DietOptimizationPlan(
                targets = input.targets,
                baselineTotals = baselineTotals,
                stage1Totals = stage1Totals,
                adjustments = adjustments,
                smartSwaps = swaps,
                inferredMode = inferredMode,
                effectiveMode = input.dietaryMode,
                summaryNote = coachSummary,
                isAiGenerated = true
            )
        }

        private fun snapPracticalGrams(grams: Double, unitSingular: String, stepGrams: Double): Double {
            if (unitSingular != "g" && stepGrams > 0.0) {
                return (round(grams / stepGrams) * stepGrams).coerceAtLeast(stepGrams)
            }
            val step = if (grams >= 40.0) 5.0 else 1.0
            return (round(grams / step) * step).coerceAtLeast(5.0)
        }
    }
}
