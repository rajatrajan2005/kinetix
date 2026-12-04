package com.example.ai

import android.util.Log
import androidx.compose.runtime.Immutable
import com.example.domain.calculator.ResolvedDietaryMode
import com.example.domain.model.ActivityLevel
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
import kotlin.math.roundToInt

private const val TAG = "AiMealPlanner"

@Immutable
data class SuggestedPlanMeal(
    val name: String,
    val mealSlot: MealSlot,
    val servingSummary: String,
    val kcal: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val ingredientsNote: String
)

@Immutable
data class TailoredMealPlan(
    val planTitle: String,
    val rationale: String,
    val totalKcal: Int,
    val totalProteinG: Double,
    val totalCarbsG: Double,
    val totalFatG: Double,
    val meals: List<SuggestedPlanMeal>
)

@Immutable
data class MealPlanProfileInput(
    val age: Int,
    val sex: Sex,
    val heightCm: Double,
    val weightKg: Double,
    val activityLevel: ActivityLevel,
    val nutritionGoal: NutritionGoal,
    val targetKcal: Int,
    val proteinTargetG: Int,
    val carbsTargetG: Int,
    val fatTargetG: Int,
    val dietaryMode: ResolvedDietaryMode,
    val focusPrompt: String = ""
)

interface MealPlanner {
    suspend fun generateMealPlan(input: MealPlanProfileInput): Result<TailoredMealPlan>
}

class FirebaseAiMealPlannerClient : MealPlanner {

    private val mealItemSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Clear dish or meal name"),
            "mealSlot" to Schema.string(description = "One of BREAKFAST, LUNCH, DINNER, SNACK"),
            "servingSummary" to Schema.string(description = "Portion summary e.g. '2 rotis + 1 bowl dal + 100g paneer'"),
            "kcal" to Schema.integer(description = "Meal calories"),
            "proteinG" to Schema.double(description = "Protein grams"),
            "carbsG" to Schema.double(description = "Carbohydrates grams"),
            "fatG" to Schema.double(description = "Fat grams"),
            "ingredientsNote" to Schema.string(description = "Brief ingredient list and prep note")
        ),
        optionalProperties = listOf("ingredientsNote")
    )

    private val mealPlanSchema = Schema.obj(
        properties = mapOf(
            "planTitle" to Schema.string(description = "Short descriptive title for the full day plan"),
            "rationale" to Schema.string(description = "1-2 sentences explaining how this plan fits the user's goal, weight, activity level, and dietary rule"),
            "totalKcal" to Schema.integer(description = "Sum of calories across all meals"),
            "totalProteinG" to Schema.double(description = "Total protein in grams"),
            "totalCarbsG" to Schema.double(description = "Total carbohydrates in grams"),
            "totalFatG" to Schema.double(description = "Total fat in grams"),
            "meals" to Schema.array(
                items = mealItemSchema,
                description = "4 to 5 balanced meals covering Breakfast, Lunch, Snack, and Dinner"
            )
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = mealPlanSchema
                temperature = 0.35f
            }
        )
    }

    override suspend fun generateMealPlan(input: MealPlanProfileInput): Result<TailoredMealPlan> {
        val dietaryRule = when (input.dietaryMode) {
            ResolvedDietaryMode.VEG -> "STRICTLY VEGETARIAN (no meat, fish, poultry, or eggs; dairy/paneer/tofu/soya/dal allowed)"
            ResolvedDietaryMode.EGGETARIAN -> "EGGETARIAN (eggs and dairy allowed; no meat, fish, or poultry)"
            ResolvedDietaryMode.NON_VEG -> "NON-VEGETARIAN (chicken, fish, eggs, paneer, legumes all allowed)"
        }
        val focusLine = input.focusPrompt.trim().takeIf { it.isNotBlank() }
            ?: "Practical everyday Indian and international high-protein whole-food meals"

        val prompt = """
            Build a personalized 1-day meal plan tailored strictly to this user's profile and targets:
            - Profile: ${input.age} yrs, ${input.sex.label}, ${input.heightCm.roundToInt()} cm, ${input.weightKg.roundToInt()} kg
            - Activity Level: ${input.activityLevel.label} (${input.activityLevel.subtitle})
            - Nutrition Goal: ${input.nutritionGoal.label} (${input.nutritionGoal.subtitle})
            - Daily Targets: ~${input.targetKcal} kcal | Protein ${input.proteinTargetG}g | Carbs ${input.carbsTargetG}g | Fat ${input.fatTargetG}g
            - Dietary Rule: $dietaryRule
            - User Preference / Focus: $focusLine

            Provide 4 or 5 distinct, practical meals across BREAKFAST, LUNCH, SNACK, and DINNER whose combined calories and macros closely match the daily targets above.
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) {
                model.generateContent(prompt)
            }
            val jsonText = response.text?.trim()
            if (jsonText.isNullOrBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty meal plan response."))
            }
            val parsed = parseMealPlanJson(jsonText)
            if (parsed.meals.isEmpty()) {
                return Result.failure(IllegalStateException("AI returned a plan with no meals. Please try again."))
            }
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Meal plan generation timed out", e)
            Result.failure(Exception("Meal plan generation timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI meal plan generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Failed to generate tailored meal plan."))
        }
    }

    companion object {
        fun parseMealSlot(raw: String): MealSlot {
            val normalized = raw.trim().uppercase()
            return when {
                normalized.contains("BREAKFAST") -> MealSlot.BREAKFAST
                normalized.contains("LUNCH") -> MealSlot.LUNCH
                normalized.contains("DINNER") -> MealSlot.DINNER
                normalized.contains("SNACK") -> MealSlot.SNACK
                else -> MealSlot.LUNCH
            }
        }

        fun parseMealPlanJson(jsonString: String): TailoredMealPlan {
            val root = JSONObject(jsonString)
            val mealsArr = root.optJSONArray("meals")
            val parsedMeals = if (mealsArr != null) {
                (0 until mealsArr.length()).map { idx ->
                    val obj = mealsArr.getJSONObject(idx)
                    val p = obj.optDouble("proteinG", 0.0).coerceAtLeast(0.0)
                    val c = obj.optDouble("carbsG", 0.0).coerceAtLeast(0.0)
                    val f = obj.optDouble("fatG", 0.0).coerceAtLeast(0.0)
                    val rawKcal = obj.optInt("kcal", 0)
                    val kcal = if (rawKcal > 0) rawKcal else ((p * 4.0) + (c * 4.0) + (f * 9.0)).roundToInt()
                    SuggestedPlanMeal(
                        name = obj.optString("name", "Suggested Meal").ifBlank { "Suggested Meal" },
                        mealSlot = parseMealSlot(obj.optString("mealSlot", "LUNCH")),
                        servingSummary = obj.optString("servingSummary", "1 serving").ifBlank { "1 serving" },
                        kcal = kcal,
                        proteinG = p,
                        carbsG = c,
                        fatG = f,
                        ingredientsNote = obj.optString("ingredientsNote", "")
                    )
                }
            } else {
                emptyList()
            }

            val sumProtein = parsedMeals.sumOf { it.proteinG }
            val sumCarbs = parsedMeals.sumOf { it.carbsG }
            val sumFat = parsedMeals.sumOf { it.fatG }
            val sumKcal = parsedMeals.sumOf { it.kcal }

            val totalProtein = root.optDouble("totalProteinG", sumProtein).takeIf { it > 0.0 } ?: sumProtein
            val totalCarbs = root.optDouble("totalCarbsG", sumCarbs).takeIf { it > 0.0 } ?: sumCarbs
            val totalFat = root.optDouble("totalFatG", sumFat).takeIf { it > 0.0 } ?: sumFat
            val rawTotalKcal = root.optInt("totalKcal", 0)
            val totalKcal = when {
                rawTotalKcal > 0 -> rawTotalKcal
                sumKcal > 0 -> sumKcal
                else -> ((totalProtein * 4.0) + (totalCarbs * 4.0) + (totalFat * 9.0)).roundToInt()
            }

            return TailoredMealPlan(
                planTitle = root.optString("planTitle", "Tailored Daily Meal Plan").ifBlank { "Tailored Daily Meal Plan" },
                rationale = root.optString("rationale", "Balanced around your calorie, macro, and activity profile."),
                totalKcal = totalKcal,
                totalProteinG = totalProtein,
                totalCarbsG = totalCarbs,
                totalFatG = totalFat,
                meals = parsedMeals
            )
        }
    }
}
