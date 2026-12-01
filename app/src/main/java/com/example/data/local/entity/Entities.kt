package com.example.data.local.entity

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Immutable
@Entity(
    tableName = "exercises",
    indices = [
        Index(value = ["muscleGroup"]),
        Index(value = ["muscleGroup", "muscleHead"])
    ]
)
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val muscleGroup: String,
    val muscleHead: String,
    val secondaryMuscles: String,
    val equipment: String,
    val level: String,
    val mechanic: String,
    val instructions: String,
    val isCustom: Int = 0
)

/**
 * Non-destructive overrides for built-in exercises so users can customize any built-in
 * exercise's name, muscles, equipment, instructions, or default rest time without
 * mutating the canonical prepopulated catalog.
 */
@Immutable
@Entity(tableName = "exercise_overrides")
data class ExerciseOverrideEntity(
    @PrimaryKey val exerciseId: String,
    val name: String,
    val muscleGroup: String,
    val muscleHead: String,
    val secondaryMuscles: String,
    val equipment: String,
    val mechanic: String,
    val instructions: String,
    val defaultRestSeconds: Int = 0,
    val updatedAtEpochMs: Long = 0L
)

/**
 * Editable Goal Rep Range Profiles persisted in Room (Strength, Hypertrophy, Body Recomp,
 * Fat Loss, Endurance, Custom).
 */
@Immutable
@Entity(tableName = "goal_rep_profiles")
data class GoalRepProfileEntity(
    @PrimaryKey val goalKey: String,
    val label: String,
    val defaultSets: Int,
    val repMin: Int,
    val repMax: Int,
    val restSeconds: Int,
    val notes: String = ""
)

@Immutable
@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val displayName: String = "Athlete",
    val profilePhotoPath: String = "",
    val age: Int = 27,
    val sex: String = "MALE",
    val heightCm: Double = 178.0,
    val weightKg: Double = 76.0,
    val activityLevel: String = "MODERATE",
    val nutritionGoal: String = "MAINTAIN",
    val trainingGoal: String = "HYPERTROPHY",
    val cutDeficitPct: Double = 0.175,
    val proteinPerKg: Double = 2.0,
    val wakeTimeMinutes: Int = 7 * 60,
    val bedTimeMinutes: Int = 23 * 60,
    val manualWakeOverride: Int = 0,
    val waterMlPerKg: Double = 33.0,
    val stepGoal: Int = 9000,
    val trackCycle: Int = 0,
    val cycleLengthDays: Int = 28,
    val periodLengthDays: Int = 5,
    val sportType: String = "NONE",
    val hasCompletedOnboarding: Int = 0,
    val weightUnit: String = "KG",
    val defaultRestSeconds: Int = 90,
    val hapticsEnabled: Int = 1,
    val reduceMotionEnabled: Int = 0,
    val customKcalTarget: Int = 0,
    val customProteinTargetG: Int = 0,
    val dietaryPreference: String = "AUTO"
)

@Immutable
@Entity(tableName = "split_days")
data class SplitDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val dayOrder: Int,
    val targetMusclesCsv: String,
    val notes: String = "",
    val isRestDay: Boolean = false
)

@Immutable
@Entity(
    tableName = "split_exercises",
    foreignKeys = [
        ForeignKey(
            entity = SplitDayEntity::class,
            parentColumns = ["id"],
            childColumns = ["splitDayId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["splitDayId"])]
)
data class SplitExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val splitDayId: Long,
    val exerciseId: String,
    val exerciseName: String,
    val muscleGroup: String,
    val muscleHead: String,
    val sortOrder: Int,
    val targetSets: Int = 0,
    val repMin: Int = 0,
    val repMax: Int = 0,
    val restSeconds: Int = 0,
    val secondaryMusclesCsv: String = "",
    val equipment: String = "",
    val notes: String = "",
    val supersetGroupId: String? = null,
    val isCustom: Boolean = false
)

@Immutable
@Entity(
    tableName = "split_sets",
    foreignKeys = [
        ForeignKey(
            entity = SplitExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["splitExerciseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["splitExerciseId"])]
)
data class SplitSetTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val splitExerciseId: Long,
    val sortOrder: Int,
    val setType: String = "WORKING",
    val targetReps: Int = 10,
    val targetWeightKg: Double = 0.0,
    val targetRpe: Double? = null,
    val tempo: String = "",
    val done: Boolean = false,
    val actualReps: Int = 0,
    val actualWeightKg: Double = 0.0
)

@Immutable
@Entity(
    tableName = "workout_sessions",
    indices = [Index(value = ["startedAtEpochMs"])]
)
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val splitDayId: Long,
    val splitDayName: String,
    val startedAtEpochMs: Long,
    val completedAtEpochMs: Long? = null,
    val isActive: Int = 1,
    val trainingGoalSnapshot: String
)

@Immutable
@Entity(
    tableName = "workout_sets",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["sessionId"]),
        Index(value = ["exerciseId", "completedAtEpochMs"]),
        Index(value = ["muscleGroup", "completedAtEpochMs"])
    ]
)
data class WorkoutSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: String,
    val exerciseName: String,
    val muscleGroup: String,
    val muscleHead: String,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val isHardSet: Boolean = true,
    val isWarmup: Boolean = false,
    val completedAtEpochMs: Long,
    val isAdHoc: Boolean = false,
    val setType: String = "WORKING",
    val targetRpe: Double? = null,
    val tempo: String = "",
    val supersetGroupId: String? = null
)

@Immutable
@Entity(
    tableName = "food_item_cache",
    indices = [Index(value = ["name"]), Index(value = ["lastUsedAtEpochMs"])]
)
data class FoodItemCacheEntity(
    @PrimaryKey val barcodeOrKey: String,
    val name: String,
    val brand: String,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val servingSizeG: Double = 100.0,
    val cachedAtEpochMs: Long,
    val lastUsedAtEpochMs: Long = 0L,
    val isCustom: Int = 0
)

@Immutable
@Entity(
    tableName = "food_logs",
    indices = [Index(value = ["dateEpochDay"])]
)
data class FoodLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateEpochDay: Long,
    val foodKey: String,
    val foodName: String,
    val grams: Double,
    val kcal: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val mealSlot: String,
    val loggedAtEpochMs: Long
)

@Immutable
@Entity(
    tableName = "everyday_diet_items",
    indices = [Index(value = ["sortOrder"])]
)
data class EverydayDietItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val foodKey: String,
    val foodName: String,
    val mealSlot: String,
    val grams: Double,
    val kcal: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val servingSizeG: Double = 100.0,
    val servingLabel: String = "",
    val isLocked: Boolean = false,
    val sortOrder: Int = 0,
    val updatedAtEpochMs: Long = 0L
)

@Immutable
@Entity(
    tableName = "water_logs",
    indices = [Index(value = ["dateEpochDay"])]
)
data class WaterLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateEpochDay: Long,
    val amountMl: Int,
    val loggedAtEpochMs: Long,
    val source: String
)

@Immutable
@Entity(tableName = "water_schedule_state")
data class WaterScheduleStateEntity(
    @PrimaryKey val dateEpochDay: Long,
    val wakeMinutes: Int,
    val bedMinutes: Int,
    val targetMl: Int,
    val nextReminderAtEpochMs: Long?,
    val nextReminderAmountMl: Int,
    val snoozedUntilEpochMs: Long? = null,
    val isConfirmedAwake: Int = 0
)

@Immutable
@Entity(tableName = "step_records")
data class StepRecordEntity(
    @PrimaryKey val dateEpochDay: Long,
    val stepsToday: Long,
    val lastHardwareCounter: Long,
    val hardwareOffset: Long,
    val updatedAtEpochMs: Long
)

@Immutable
@Entity(
    tableName = "progress_photos",
    indices = [Index(value = ["dateEpochDay"])]
)
data class ProgressPhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val weekLabel: String,
    val dateEpochDay: Long,
    val filePath: String,
    val weightKgSnapshot: Double,
    val notes: String,
    val createdAtEpochMs: Long
)

@Immutable
@Entity(
    tableName = "cycle_logs",
    indices = [Index(value = ["startDateEpochDay"])]
)
data class CycleLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long? = null,
    val flowIntensity: String,
    val symptomsCsv: String,
    val notes: String
)
