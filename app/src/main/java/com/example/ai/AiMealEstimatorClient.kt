package com.example.ai

import android.util.Log
import androidx.compose.runtime.Immutable
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.roundToInt

private const val TAG = "AiMealEstimator"

@Immutable
data class EstimatedMealIngredient(
    val name: String,
    val grams: Double,
    val kcal: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double
)

@Immutable
data class MealEstimateResult(
    val mealName: String,
    val totalKcal: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val notes: String,
    val ingredients: List<EstimatedMealIngredient>
)

interface MealEstimator {
    suspend fun estimateMeal(description: String, servings: Int = 1): Result<MealEstimateResult>
}

class FirebaseAiMealEstimatorClient : MealEstimator {

    private val ingredientSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Ingredient or food item name"),
            "grams" to Schema.double(description = "Estimated weight in grams for the described portion"),
            "kcal" to Schema.integer(description = "Estimated calories for this ingredient portion"),
            "proteinG" to Schema.double(description = "Estimated protein in grams"),
            "carbsG" to Schema.double(description = "Estimated carbohydrates in grams"),
            "fatG" to Schema.double(description = "Estimated fat in grams")
        )
    )

    private val mealSchema = Schema.obj(
        properties = mapOf(
            "mealName" to Schema.string(description = "Concise dish or meal title"),
            "totalKcal" to Schema.integer(description = "Total estimated calories for all servings requested"),
            "proteinG" to Schema.double(description = "Total estimated protein in grams"),
            "carbsG" to Schema.double(description = "Total estimated carbs in grams"),
            "fatG" to Schema.double(description = "Total estimated fat in grams"),
            "notes" to Schema.string(description = "Short serving assumption note"),
            "ingredients" to Schema.array(
                items = ingredientSchema,
                description = "Itemized ingredient breakdown"
            )
        ),
        optionalProperties = listOf("notes")
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = mealSchema
                temperature = 0.2f
            }
        )
    }

    override suspend fun estimateMeal(description: String, servings: Int): Result<MealEstimateResult> {
        val cleanDesc = description.trim()
        if (cleanDesc.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a meal description first."))
        }
        val safeServings = servings.coerceIn(1, 10)
        val prompt = """
            Estimate realistic nutrition calories and macronutrients for the following meal.
            Use standard home-cooked or Indian/international nutrition portion sizes when exact weights are not specified.
            Total macros and ingredients must reflect $safeServings serving(s).
            Meal description: "$cleanDesc"
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) {
                model.generateContent(prompt)
            }
            val jsonText = response.text?.trim()
            if (jsonText.isNullOrBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty response."))
            }
            Result.success(parseMealEstimateJson(jsonText))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Meal estimation timed out", e)
            Result.failure(Exception("Meal estimation timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI meal estimation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Failed to estimate meal macros."))
        }
    }

    companion object {
        fun parseMealEstimateJson(jsonString: String): MealEstimateResult {
            val root = JSONObject(jsonString)
            val arr = root.optJSONArray("ingredients")
            val parsedIngredients = if (arr != null) {
                (0 until arr.length()).map { idx ->
                    val obj = arr.getJSONObject(idx)
                    val grams = obj.optDouble("grams", 100.0).coerceAtLeast(1.0)
                    val p = obj.optDouble("proteinG", 0.0).coerceAtLeast(0.0)
                    val c = obj.optDouble("carbsG", 0.0).coerceAtLeast(0.0)
                    val f = obj.optDouble("fatG", 0.0).coerceAtLeast(0.0)
                    val rawKcal = obj.optInt("kcal", 0)
                    val kcal = if (rawKcal > 0) rawKcal else ((p * 4.0) + (c * 4.0) + (f * 9.0)).roundToInt()
                    EstimatedMealIngredient(
                        name = obj.optString("name", "Ingredient").ifBlank { "Ingredient" },
                        grams = grams,
                        kcal = kcal,
                        proteinG = p,
                        carbsG = c,
                        fatG = f
                    )
                }
            } else {
                emptyList()
            }

            val protein = root.optDouble("proteinG", parsedIngredients.sumOf { it.proteinG }).coerceAtLeast(0.0)
            val carbs = root.optDouble("carbsG", parsedIngredients.sumOf { it.carbsG }).coerceAtLeast(0.0)
            val fat = root.optDouble("fatG", parsedIngredients.sumOf { it.fatG }).coerceAtLeast(0.0)
            val rawTotalKcal = root.optInt("totalKcal", 0)
            val totalKcal = if (rawTotalKcal > 0) {
                rawTotalKcal
            } else {
                ((protein * 4.0) + (carbs * 4.0) + (fat * 9.0)).roundToInt()
            }

            return MealEstimateResult(
                mealName = root.optString("mealName", "Estimated Meal").ifBlank { "Estimated Meal" },
                totalKcal = totalKcal,
                proteinG = protein,
                carbsG = carbs,
                fatG = fat,
                notes = root.optString("notes", ""),
                ingredients = parsedIngredients
            )
        }
    }
}
