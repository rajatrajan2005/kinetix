package com.example.domain.calculator

import com.example.domain.model.ActivityLevel
import com.example.domain.model.MacroTargets
import com.example.domain.model.NutritionGoal
import com.example.domain.model.Sex
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure deterministic calculator for Mifflin-St Jeor BMR, TDEE, and daily macro targets.
 * Supports optional user overrides for calorie and protein targets.
 */
object MacroCalculator {

    fun calculate(
        age: Int,
        sex: Sex,
        heightCm: Double,
        weightKg: Double,
        activityLevel: ActivityLevel,
        nutritionGoal: NutritionGoal,
        cutDeficitPct: Double = 0.175,
        proteinPerKg: Double = 2.0,
        customKcalTarget: Int = 0,
        customProteinTargetG: Int = 0
    ): MacroTargets {
        val safeAge = age.coerceIn(14, 100)
        val safeHeight = heightCm.coerceIn(120.0, 240.0)
        val safeWeight = weightKg.coerceIn(35.0, 250.0)
        val safeProteinPerKg = proteinPerKg.coerceIn(1.6, 2.2)
        val safeCutDeficit = cutDeficitPct.coerceIn(0.15, 0.20)

        // Mifflin-St Jeor equation
        val sexOffset = if (sex == Sex.MALE) 5.0 else -161.0
        val bmr = (10.0 * safeWeight) + (6.25 * safeHeight) - (5.0 * safeAge) + sexOffset
        val tdee = bmr * activityLevel.factor

        val adjustedKcal = when (nutritionGoal) {
            NutritionGoal.CUT -> tdee * (1.0 - safeCutDeficit)
            NutritionGoal.MAINTAIN -> tdee
            NutritionGoal.RECOMP -> tdee * 0.97
            NutritionGoal.BULK -> tdee * 1.10
        }

        val targetKcal = if (customKcalTarget > 0) {
            customKcalTarget.coerceIn(1000, 8000)
        } else {
            max(1200, adjustedKcal.roundToInt())
        }
        val proteinG = if (customProteinTargetG > 0) {
            customProteinTargetG.coerceIn(40, 450)
        } else {
            (safeWeight * safeProteinPerKg).roundToInt()
        }
        val fatG = (safeWeight * 0.8).roundToInt()

        val proteinAndFatKcal = (proteinG * 4) + (fatG * 9)
        val remainingKcal = max(0, targetKcal - proteinAndFatKcal)
        val carbsG = (remainingKcal / 4.0).roundToInt()

        return MacroTargets(
            bmrKcal = bmr.roundToInt(),
            tdeeKcal = tdee.roundToInt(),
            targetKcal = targetKcal,
            proteinG = proteinG,
            fatG = fatG,
            carbsG = carbsG
        )
    }
}
