package com.example.domain.calculator

import androidx.compose.runtime.Immutable
import com.example.data.local.entity.FoodItemCacheEntity
import com.example.data.local.entity.FoodLogEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Immutable
data class MealBuilderIngredient(
    val id: String,
    val foodKey: String,
    val name: String,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val servingSizeG: Double,
    val servingLabel: String,
    val grams: Double,
    val isDirectTotal: Boolean = false
) {
    val kcal: Int
        get() {
            val ratio = grams / 100.0
            return (kcalPer100g * ratio).roundToInt().coerceAtLeast(0)
        }
    val proteinG: Double get() = (proteinPer100g * (grams / 100.0)).coerceAtLeast(0.0)
    val carbsG: Double get() = (carbsPer100g * (grams / 100.0)).coerceAtLeast(0.0)
    val fatG: Double get() = (fatPer100g * (grams / 100.0)).coerceAtLeast(0.0)
}

@Immutable
data class MealBuilderSummary(
    val totalGrams: Double = 0.0,
    val totalKcal: Int = 0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0
)

@Immutable
data class DayNutritionSummary(
    val epochDay: Long,
    val itemCount: Int,
    val totalKcal: Int,
    val totalProteinG: Double,
    val totalCarbsG: Double,
    val totalFatG: Double,
    val previewNames: String
)

object MealCalculatorEngine {

    private val shortDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

    fun formatDayLabel(epochDay: Long, todayEpochDay: Long = LocalDate.now().toEpochDay()): String =
        when (epochDay) {
            todayEpochDay -> "Today"
            todayEpochDay - 1L -> "Yesterday"
            else -> LocalDate.ofEpochDay(epochDay).format(shortDateFormatter)
        }

    fun fromFoodCache(
        food: FoodItemCacheEntity,
        servings: Double = 1.0,
        id: String = "${food.barcodeOrKey}_${System.nanoTime()}"
    ): MealBuilderIngredient {
        val isDirect = food.barcodeOrKey.startsWith("custom_total_")
        val baseG = if (isDirect) 100.0 else food.servingSizeG.coerceAtLeast(1.0)
        val grams = (baseG * servings.coerceAtLeast(0.25)).coerceIn(1.0, 2000.0)
        return MealBuilderIngredient(
            id = id,
            foodKey = food.barcodeOrKey,
            name = food.name,
            kcalPer100g = food.kcalPer100g,
            proteinPer100g = food.proteinPer100g,
            carbsPer100g = food.carbsPer100g,
            fatPer100g = food.fatPer100g,
            servingSizeG = baseG,
            servingLabel = food.brand,
            grams = grams,
            isDirectTotal = isDirect
        )
    }

    fun stepGrams(ingredient: MealBuilderIngredient, deltaSteps: Int): Double {
        val step = when {
            ingredient.isDirectTotal -> 50.0 // 0.5x serving steps for custom total meals
            ingredient.servingSizeG in 25.0..120.0 -> (ingredient.servingSizeG * 0.5).coerceAtLeast(10.0)
            ingredient.servingSizeG > 120.0 -> 50.0
            else -> 25.0
        }
        return (ingredient.grams + deltaSteps * step).coerceIn(5.0, 2000.0)
    }

    fun summarize(ingredients: List<MealBuilderIngredient>): MealBuilderSummary {
        if (ingredients.isEmpty()) return MealBuilderSummary()
        return MealBuilderSummary(
            totalGrams = ingredients.sumOf { it.grams },
            totalKcal = ingredients.sumOf { it.kcal },
            proteinG = ingredients.sumOf { it.proteinG },
            carbsG = ingredients.sumOf { it.carbsG },
            fatG = ingredients.sumOf { it.fatG }
        )
    }

    fun computeKcalFromMacros(
        proteinG: Double,
        carbsG: Double,
        fatG: Double
    ): Int = ((proteinG.coerceAtLeast(0.0) * 4.0) +
        (carbsG.coerceAtLeast(0.0) * 4.0) +
        (fatG.coerceAtLeast(0.0) * 9.0)).roundToInt()

    fun summarizeLoggedDays(logs: List<FoodLogEntity>): List<DayNutritionSummary> {
        if (logs.isEmpty()) return emptyList()
        return logs
            .groupBy { it.dateEpochDay }
            .entries
            .sortedByDescending { it.key }
            .map { (day, dayLogs) ->
                val ordered = dayLogs.sortedBy { it.loggedAtEpochMs }
                val names = ordered.map { it.foodName }.distinct()
                val preview = when {
                    names.size <= 2 -> names.joinToString(", ")
                    else -> "${names[0]}, ${names[1]} +${names.size - 2} more"
                }
                DayNutritionSummary(
                    epochDay = day,
                    itemCount = dayLogs.size,
                    totalKcal = dayLogs.sumOf { it.kcal },
                    totalProteinG = dayLogs.sumOf { it.proteinG },
                    totalCarbsG = dayLogs.sumOf { it.carbsG },
                    totalFatG = dayLogs.sumOf { it.fatG },
                    previewNames = preview
                )
            }
    }
}
