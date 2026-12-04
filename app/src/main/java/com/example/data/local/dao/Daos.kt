package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.CycleLogEntity
import com.example.data.local.entity.EverydayDietItemEntity
import com.example.data.local.entity.ExerciseEntity
import com.example.data.local.entity.ExerciseOverrideEntity
import com.example.data.local.entity.FoodItemCacheEntity
import com.example.data.local.entity.FoodLogEntity
import com.example.data.local.entity.GoalRepProfileEntity
import com.example.data.local.entity.ProgressPhotoEntity
import com.example.data.local.entity.SplitDayEntity
import com.example.data.local.entity.SplitExerciseEntity
import com.example.data.local.entity.SplitSetTemplateEntity
import com.example.data.local.entity.StepRecordEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.local.entity.WaterLogEntity
import com.example.data.local.entity.WaterScheduleStateEntity
import com.example.data.local.entity.WorkoutSessionEntity
import com.example.data.local.entity.WorkoutSetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT DISTINCT muscleGroup FROM exercises ORDER BY muscleGroup ASC")
    fun observeMuscleGroups(): Flow<List<String>>

    @Query("SELECT DISTINCT muscleHead FROM exercises WHERE muscleGroup = :muscleGroup ORDER BY muscleHead ASC")
    fun observeHeadsForMuscle(muscleGroup: String): Flow<List<String>>

    @Query(
        """
        SELECT * FROM exercises
        WHERE (:muscleGroup = '' OR muscleGroup = :muscleGroup)
          AND (:muscleHead = '' OR muscleHead = :muscleHead)
          AND (:query = '' OR name LIKE '%' || :query || '%' OR muscleHead LIKE '%' || :query || '%' OR equipment LIKE '%' || :query || '%')
        ORDER BY name ASC
        """
    )
    fun observeFiltered(
        muscleGroup: String,
        muscleHead: String,
        query: String
    ): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ExerciseEntity?

    @Query("SELECT * FROM exercises WHERE LOWER(name) LIKE '%' || LOWER(:nameQuery) || '%' LIMIT 1")
    suspend fun findFirstByName(nameQuery: String): ExerciseEntity?

    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(exercises: List<ExerciseEntity>)

    @Query("DELETE FROM exercises WHERE id = :id AND isCustom = 1")
    suspend fun deleteCustomExercise(id: String)

    @Query("UPDATE exercises SET muscleGroup = 'Back', muscleHead = 'Mid-back' WHERE LOWER(name) LIKE '%chest-supported%'")
    suspend fun repairChestSupportedRowTags()

    // Non-destructive built-in exercise overrides
    @Query("SELECT * FROM exercise_overrides")
    fun observeAllOverrides(): Flow<List<ExerciseOverrideEntity>>

    @Query("SELECT * FROM exercise_overrides")
    suspend fun getAllOverridesOnce(): List<ExerciseOverrideEntity>

    @Query("SELECT * FROM exercise_overrides WHERE exerciseId = :exerciseId LIMIT 1")
    suspend fun getOverrideById(exerciseId: String): ExerciseOverrideEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOverride(override: ExerciseOverrideEntity)

    @Query("DELETE FROM exercise_overrides WHERE exerciseId = :exerciseId")
    suspend fun deleteOverride(exerciseId: String)
}

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    suspend fun getProfile(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("UPDATE user_profile SET dietaryPreference = :preference WHERE id = 1")
    suspend fun updateDietaryPreference(preference: String)
}

@Dao
interface SplitDao {
    @Query("SELECT * FROM split_days ORDER BY dayOrder ASC")
    fun observeSplitDays(): Flow<List<SplitDayEntity>>

    @Query("SELECT * FROM split_days ORDER BY dayOrder ASC")
    suspend fun getSplitDaysOnce(): List<SplitDayEntity>

    @Query("SELECT * FROM split_days WHERE id = :dayId LIMIT 1")
    suspend fun getDayById(dayId: Long): SplitDayEntity?

    @Query("SELECT * FROM split_exercises ORDER BY splitDayId ASC, sortOrder ASC")
    fun observeAllSplitExercises(): Flow<List<SplitExerciseEntity>>

    @Query("SELECT * FROM split_exercises ORDER BY splitDayId ASC, sortOrder ASC")
    suspend fun getAllSplitExercisesOnce(): List<SplitExerciseEntity>

    @Query("SELECT * FROM split_exercises WHERE splitDayId = :dayId ORDER BY sortOrder ASC")
    suspend fun getExercisesForDay(dayId: Long): List<SplitExerciseEntity>

    @Query("SELECT * FROM split_exercises WHERE id = :id LIMIT 1")
    suspend fun getSplitExerciseById(id: Long): SplitExerciseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDay(day: SplitDayEntity): Long

    @Update
    suspend fun updateDay(day: SplitDayEntity)

    @Update
    suspend fun updateDays(days: List<SplitDayEntity>)

    @Update
    suspend fun updateSplitExercise(exercise: SplitExerciseEntity)

    @Update
    suspend fun updateSplitExercises(exercises: List<SplitExerciseEntity>)

    @Query("DELETE FROM split_days WHERE id = :dayId")
    suspend fun deleteDay(dayId: Long)

    @Query("DELETE FROM split_days")
    suspend fun clearAllDays()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSplitExercise(exercise: SplitExerciseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSplitExercises(exercises: List<SplitExerciseEntity>): List<Long>

    @Query("DELETE FROM split_exercises WHERE id = :id")
    suspend fun deleteSplitExercise(id: Long)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM split_exercises WHERE splitDayId = :dayId")
    suspend fun nextSortOrder(dayId: Long): Int

    @Query("UPDATE split_exercises SET muscleGroup = 'Back', muscleHead = 'Mid-back' WHERE LOWER(exerciseName) LIKE '%chest-supported%'")
    suspend fun repairChestSupportedRowTags()

    // Normalized Split Set Templates
    @Query("SELECT * FROM split_sets ORDER BY splitExerciseId ASC, sortOrder ASC")
    fun observeAllSplitSets(): Flow<List<SplitSetTemplateEntity>>

    @Query("SELECT * FROM split_sets ORDER BY splitExerciseId ASC, sortOrder ASC")
    suspend fun getAllSplitSetsOnce(): List<SplitSetTemplateEntity>

    @Query("SELECT * FROM split_sets WHERE splitExerciseId = :splitExerciseId ORDER BY sortOrder ASC")
    suspend fun getSetsForSplitExercise(splitExerciseId: Long): List<SplitSetTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSplitSet(set: SplitSetTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSplitSets(sets: List<SplitSetTemplateEntity>)

    @Update
    suspend fun updateSplitSet(set: SplitSetTemplateEntity)

    @Update
    suspend fun updateSplitSets(sets: List<SplitSetTemplateEntity>)

    @Query("DELETE FROM split_sets WHERE id = :setId")
    suspend fun deleteSplitSet(setId: Long)

    @Query("DELETE FROM split_sets WHERE splitExerciseId = :splitExerciseId")
    suspend fun deleteSetsForSplitExercise(splitExerciseId: Long)

    // Editable Goal Rep Profiles
    @Query("SELECT * FROM goal_rep_profiles")
    fun observeGoalProfiles(): Flow<List<GoalRepProfileEntity>>

    @Query("SELECT * FROM goal_rep_profiles")
    suspend fun getGoalProfilesOnce(): List<GoalRepProfileEntity>

    @Query("SELECT * FROM goal_rep_profiles WHERE goalKey = :goalKey LIMIT 1")
    suspend fun getGoalProfileByKey(goalKey: String): GoalRepProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoalProfiles(profiles: List<GoalRepProfileEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoalProfile(profile: GoalRepProfileEntity)

    @Transaction
    suspend fun replaceEntireSplit(daysWithExercises: List<Pair<SplitDayEntity, List<SplitExerciseEntity>>>) {
        clearAllDays()
        daysWithExercises.forEach { (day, exercises) ->
            val newDayId = insertDay(day.copy(id = 0))
            exercises.forEachIndexed { idx, ex ->
                val newExId = insertSplitExercise(ex.copy(id = 0, splitDayId = newDayId, sortOrder = idx))
                val setCount = (if (ex.targetSets > 0) ex.targetSets else 3).coerceIn(1, 12)
                val targetReps = when {
                    ex.repMax > 0 -> ex.repMax
                    ex.repMin > 0 -> ex.repMin
                    else -> 10
                }
                val initialSets = (0 until setCount).map { sIdx ->
                    SplitSetTemplateEntity(
                        splitExerciseId = newExId,
                        sortOrder = sIdx,
                        setType = "WORKING",
                        targetReps = targetReps,
                        targetWeightKg = 0.0
                    )
                }
                if (initialSets.isNotEmpty()) insertSplitSets(initialSets)
            }
        }
    }
}

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workout_sessions WHERE isActive = 1 ORDER BY startedAtEpochMs DESC LIMIT 1")
    fun observeActiveSession(): Flow<WorkoutSessionEntity?>

    @Query("SELECT * FROM workout_sessions WHERE isActive = 1 ORDER BY startedAtEpochMs DESC LIMIT 1")
    suspend fun getActiveSessionOnce(): WorkoutSessionEntity?

    @Query("SELECT * FROM workout_sessions WHERE isActive = 0 ORDER BY startedAtEpochMs DESC LIMIT 30")
    fun observeCompletedSessions(): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM workout_sets WHERE sessionId = :sessionId ORDER BY completedAtEpochMs ASC, setNumber ASC")
    fun observeSetsForSession(sessionId: Long): Flow<List<WorkoutSetEntity>>

    @Query("SELECT * FROM workout_sets WHERE sessionId = :sessionId ORDER BY completedAtEpochMs ASC, setNumber ASC")
    suspend fun getSetsForSessionOnce(sessionId: Long): List<WorkoutSetEntity>

    @Query(
        """
        SELECT ws.* FROM workout_sets ws
        INNER JOIN workout_sessions s ON ws.sessionId = s.id
        WHERE s.isActive = 0 AND ws.exerciseId = :exerciseId
        ORDER BY ws.completedAtEpochMs DESC
        LIMIT 20
        """
    )
    suspend fun getRecentCompletedSetsForExercise(exerciseId: String): List<WorkoutSetEntity>

    @Query(
        """
        SELECT ws.* FROM workout_sets ws
        INNER JOIN workout_sessions s ON ws.sessionId = s.id
        WHERE s.isActive = 0 AND ws.sessionId = (
            SELECT s2.id FROM workout_sessions s2
            INNER JOIN workout_sets ws2 ON ws2.sessionId = s2.id
            WHERE s2.isActive = 0 AND ws2.exerciseId = :exerciseId
            ORDER BY s2.startedAtEpochMs DESC
            LIMIT 1
        ) AND ws.exerciseId = :exerciseId
        ORDER BY ws.setNumber ASC
        """
    )
    suspend fun getLastSessionSetsForExercise(exerciseId: String): List<WorkoutSetEntity>

    @Query("SELECT * FROM workout_sets WHERE completedAtEpochMs >= :sinceEpochMs ORDER BY completedAtEpochMs DESC")
    fun observeSetsSince(sinceEpochMs: Long): Flow<List<WorkoutSetEntity>>

    @Query("SELECT * FROM workout_sets WHERE sessionId IN (SELECT id FROM workout_sessions WHERE isActive = 0 ORDER BY startedAtEpochMs DESC LIMIT 30)")
    fun observeRecentHistorySets(): Flow<List<WorkoutSetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    @Query("UPDATE workout_sessions SET isActive = 0, completedAtEpochMs = :completedAtEpochMs WHERE id = :sessionId")
    suspend fun finishSession(sessionId: Long, completedAtEpochMs: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSet(set: WorkoutSetEntity): Long

    @Update
    suspend fun updateSet(set: WorkoutSetEntity)

    @Query("DELETE FROM workout_sets WHERE id = :setId")
    suspend fun deleteSet(setId: Long)

    @Query("DELETE FROM workout_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Long)

    @Query("SELECT COUNT(*) FROM workout_sessions")
    suspend fun countAllSessions(): Int

    @Query("UPDATE workout_sets SET muscleGroup = 'Back', muscleHead = 'Mid-back' WHERE LOWER(exerciseName) LIKE '%chest-supported%'")
    suspend fun repairChestSupportedRowTags()
}

@Dao
interface NutritionDao {
    @Query("SELECT * FROM food_logs WHERE dateEpochDay = :epochDay ORDER BY loggedAtEpochMs DESC")
    fun observeFoodLogsForDay(epochDay: Long): Flow<List<FoodLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodLog(log: FoodLogEntity): Long

    @Update
    suspend fun updateFoodLog(log: FoodLogEntity)

    @Query("DELETE FROM food_logs WHERE id = :id")
    suspend fun deleteFoodLog(id: Long)

    @Query(
        """
        SELECT * FROM food_item_cache
        WHERE name LIKE '%' || :query || '%' OR brand LIKE '%' || :query || '%'
        ORDER BY lastUsedAtEpochMs DESC, cachedAtEpochMs DESC
        LIMIT 40
        """
    )
    fun observeCachedSearch(query: String): Flow<List<FoodItemCacheEntity>>

    @Query("SELECT * FROM food_item_cache WHERE lastUsedAtEpochMs > 0 OR isCustom = 1 ORDER BY lastUsedAtEpochMs DESC, cachedAtEpochMs DESC LIMIT 15")
    fun observeRecentFoods(): Flow<List<FoodItemCacheEntity>>

    @Query("SELECT * FROM food_item_cache WHERE isCustom = 1 ORDER BY lastUsedAtEpochMs DESC, cachedAtEpochMs DESC")
    fun observeCustomFoods(): Flow<List<FoodItemCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFoodCache(items: List<FoodItemCacheEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFoodCacheIfAbsent(items: List<FoodItemCacheEntity>)

    @Query("UPDATE food_item_cache SET lastUsedAtEpochMs = :usedAtEpochMs WHERE barcodeOrKey = :key")
    suspend fun markFoodUsed(key: String, usedAtEpochMs: Long)

    @Query("DELETE FROM food_item_cache WHERE barcodeOrKey = :key")
    suspend fun deleteCachedFood(key: String)

    @Query("SELECT * FROM food_item_cache WHERE barcodeOrKey = :key LIMIT 1")
    suspend fun getCachedFoodByKey(key: String): FoodItemCacheEntity?

    @Query("SELECT * FROM food_logs WHERE dateEpochDay = :epochDay ORDER BY loggedAtEpochMs ASC")
    suspend fun getFoodLogsForDayOnce(epochDay: Long): List<FoodLogEntity>

    @Query("SELECT * FROM food_logs WHERE dateEpochDay >= :minEpochDay ORDER BY dateEpochDay DESC, loggedAtEpochMs DESC")
    fun observeAllFoodLogsSince(minEpochDay: Long): Flow<List<FoodLogEntity>>

    @Query("SELECT MAX(dateEpochDay) FROM food_logs")
    fun observeLatestLoggedEpochDay(): Flow<Long?>

    @Query("SELECT MAX(dateEpochDay) FROM food_logs")
    suspend fun getLatestLoggedEpochDayOnce(): Long?

    @Transaction
    suspend fun replaceFoodLogsForDay(epochDay: Long, logs: List<FoodLogEntity>) {
        deleteFoodLogsForDay(epochDay)
        if (logs.isNotEmpty()) insertFoodLogs(logs)
    }

    @Query("DELETE FROM food_logs WHERE dateEpochDay = :epochDay")
    suspend fun deleteFoodLogsForDay(epochDay: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodLogs(logs: List<FoodLogEntity>)

    // Everyday Diet Template
    @Query("SELECT * FROM everyday_diet_items ORDER BY sortOrder ASC, id ASC")
    fun observeEverydayDietItems(): Flow<List<EverydayDietItemEntity>>

    @Query("SELECT * FROM everyday_diet_items ORDER BY sortOrder ASC, id ASC")
    suspend fun getEverydayDietItemsOnce(): List<EverydayDietItemEntity>

    @Query("SELECT * FROM everyday_diet_items WHERE id = :id LIMIT 1")
    suspend fun getEverydayDietItemById(id: Long): EverydayDietItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEverydayDietItem(item: EverydayDietItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEverydayDietItems(items: List<EverydayDietItemEntity>)

    @Update
    suspend fun updateEverydayDietItem(item: EverydayDietItemEntity)

    @Query("DELETE FROM everyday_diet_items WHERE id = :id")
    suspend fun deleteEverydayDietItem(id: Long)

    @Query("DELETE FROM everyday_diet_items")
    suspend fun clearEverydayDietItems()

    @Transaction
    suspend fun replaceEverydayDietItems(items: List<EverydayDietItemEntity>) {
        clearEverydayDietItems()
        if (items.isNotEmpty()) insertEverydayDietItems(items)
    }
}

@Dao
interface WaterDao {
    @Query("SELECT * FROM water_logs WHERE dateEpochDay = :epochDay ORDER BY loggedAtEpochMs DESC")
    fun observeWaterLogsForDay(epochDay: Long): Flow<List<WaterLogEntity>>

    @Query("SELECT COALESCE(SUM(amountMl), 0) FROM water_logs WHERE dateEpochDay = :epochDay")
    fun observeTotalWaterForDay(epochDay: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(amountMl), 0) FROM water_logs WHERE dateEpochDay = :epochDay")
    suspend fun getTotalWaterForDayOnce(epochDay: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWaterLog(log: WaterLogEntity): Long

    @Query("DELETE FROM water_logs WHERE id = :id")
    suspend fun deleteWaterLog(id: Long)

    @Query("SELECT * FROM water_schedule_state WHERE dateEpochDay = :epochDay LIMIT 1")
    fun observeScheduleState(epochDay: Long): Flow<WaterScheduleStateEntity?>

    @Query("SELECT * FROM water_schedule_state WHERE dateEpochDay = :epochDay LIMIT 1")
    suspend fun getScheduleStateOnce(epochDay: Long): WaterScheduleStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScheduleState(state: WaterScheduleStateEntity)
}

@Dao
interface StepDao {
    @Query("SELECT * FROM step_records WHERE dateEpochDay = :epochDay LIMIT 1")
    fun observeStepRecord(epochDay: Long): Flow<StepRecordEntity?>

    @Query("SELECT * FROM step_records WHERE dateEpochDay = :epochDay LIMIT 1")
    suspend fun getStepRecordOnce(epochDay: Long): StepRecordEntity?

    @Query("SELECT * FROM step_records ORDER BY dateEpochDay DESC LIMIT 14")
    fun observeRecentSteps(): Flow<List<StepRecordEntity>>

    @Query("SELECT * FROM step_records ORDER BY dateEpochDay DESC LIMIT 7")
    suspend fun getRecentStepsOnce(): List<StepRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStepRecord(record: StepRecordEntity)
}

@Dao
interface ProgressPhotoDao {
    @Query("SELECT * FROM progress_photos ORDER BY dateEpochDay DESC, createdAtEpochMs DESC")
    fun observeAllPhotos(): Flow<List<ProgressPhotoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(photo: ProgressPhotoEntity): Long

    @Query("DELETE FROM progress_photos WHERE id = :id")
    suspend fun deletePhoto(id: Long)
}

@Dao
interface CycleDao {
    @Query("SELECT * FROM cycle_logs ORDER BY startDateEpochDay DESC LIMIT 24")
    fun observeCycleLogs(): Flow<List<CycleLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCycleLog(log: CycleLogEntity): Long

    @Query("DELETE FROM cycle_logs WHERE id = :id")
    suspend fun deleteCycleLog(id: Long)
}
