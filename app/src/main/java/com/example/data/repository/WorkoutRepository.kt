package com.example.data.repository

import com.example.ai.SuggestedWorkoutExercise
import com.example.ai.TailoredWorkoutSuggestion
import com.example.data.local.dao.ExerciseDao
import com.example.data.local.dao.SplitDao
import com.example.data.local.dao.WorkoutDao
import com.example.data.local.entity.ExerciseEntity
import com.example.data.local.entity.ExerciseOverrideEntity
import com.example.data.local.entity.GoalRepProfileEntity
import com.example.data.local.entity.SplitDayEntity
import com.example.data.local.entity.SplitExerciseEntity
import com.example.data.local.entity.SplitSetTemplateEntity
import com.example.data.local.entity.WorkoutSessionEntity
import com.example.data.local.entity.WorkoutSetEntity
import com.example.domain.calculator.TrainingTuningCalculator
import com.example.domain.model.MuscleWeeklyVolume
import com.example.domain.model.OverloadSuggestion
import com.example.domain.model.SetType
import com.example.domain.model.SplitGoalDiffItem
import com.example.domain.model.SplitPreset
import com.example.domain.model.SportDiscipline
import com.example.domain.model.TrainingGoal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

data class AutoFinishedWorkoutResult(
    val session: WorkoutSessionEntity,
    val sets: List<WorkoutSetEntity>
)

class WorkoutRepository(
    private val exerciseDao: ExerciseDao,
    private val splitDao: SplitDao,
    private val workoutDao: WorkoutDao
) {
    fun observeSplitDays(): Flow<List<SplitDayEntity>> = splitDao.observeSplitDays()

    fun observeAllSplitExercises(): Flow<List<SplitExerciseEntity>> =
        splitDao.observeAllSplitExercises()

    fun observeAllSplitSets(): Flow<List<SplitSetTemplateEntity>> =
        splitDao.observeAllSplitSets()

    fun observeGoalProfiles(): Flow<List<GoalRepProfileEntity>> =
        splitDao.observeGoalProfiles()

    fun observeOverrideIds(): Flow<Set<String>> =
        exerciseDao.observeAllOverrides().map { overrides -> overrides.map { it.exerciseId }.toSet() }

    fun observeOverridesMap(): Flow<Map<String, ExerciseOverrideEntity>> =
        exerciseDao.observeAllOverrides().map { list -> list.associateBy { it.exerciseId } }

    fun observeActiveSession(): Flow<WorkoutSessionEntity?> = workoutDao.observeActiveSession()

    fun observeCompletedSessions(): Flow<List<WorkoutSessionEntity>> =
        workoutDao.observeCompletedSessions()

    fun observeRecentHistorySets(): Flow<List<WorkoutSetEntity>> =
        workoutDao.observeRecentHistorySets()

    fun observeSetsForSession(sessionId: Long): Flow<List<WorkoutSetEntity>> =
        workoutDao.observeSetsForSession(sessionId)

    fun observeWeeklyVolume(): Flow<List<MuscleWeeklyVolume>> {
        val sevenDaysAgoMs = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(7)
        return workoutDao.observeSetsSince(sevenDaysAgoMs).map { sets ->
            TrainingTuningCalculator.analyzeWeeklyVolume(sets)
        }
    }

    fun observeAllExercises(): Flow<List<ExerciseEntity>> =
        combine(
            exerciseDao.observeFiltered(muscleGroup = "", muscleHead = "", query = ""),
            exerciseDao.observeAllOverrides()
        ) { exercises, overrides ->
            val overrideById = overrides.associateBy { it.exerciseId }
            exercises.map { ex -> applyOverride(ex, overrideById[ex.id]) }
                .sortedBy { it.name.lowercase() }
        }

    fun observeMuscleGroups(): Flow<List<String>> =
        observeAllExercises().map { list ->
            list.map { it.muscleGroup }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()
        }

    fun observeHeadsForMuscle(muscleGroup: String): Flow<List<String>> =
        observeAllExercises().map { list ->
            list.filter { muscleGroup.isBlank() || it.muscleGroup.equals(muscleGroup, ignoreCase = true) }
                .map { it.muscleHead }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()
        }

    fun observeFilteredExercises(
        muscleGroup: String,
        muscleHead: String,
        query: String
    ): Flow<List<ExerciseEntity>> =
        observeAllExercises().map { all ->
            val q = query.trim().lowercase()
            all.filter { ex ->
                val matchesMuscle = muscleGroup.isBlank() || ex.muscleGroup.equals(muscleGroup, ignoreCase = true)
                val matchesHead = muscleHead.isBlank() || ex.muscleHead.equals(muscleHead, ignoreCase = true)
                val matchesQuery = q.isBlank() ||
                    ex.name.lowercase().contains(q) ||
                    ex.muscleGroup.lowercase().contains(q) ||
                    ex.muscleHead.lowercase().contains(q) ||
                    ex.equipment.lowercase().contains(q)
                matchesMuscle && matchesHead && matchesQuery
            }
        }

    private fun applyOverride(ex: ExerciseEntity, ov: ExerciseOverrideEntity?): ExerciseEntity {
        if (ov == null) return ex
        return ex.copy(
            name = ov.name.ifBlank { ex.name },
            muscleGroup = ov.muscleGroup.ifBlank { ex.muscleGroup },
            muscleHead = ov.muscleHead.ifBlank { ex.muscleHead },
            secondaryMuscles = ov.secondaryMuscles,
            equipment = ov.equipment.ifBlank { ex.equipment },
            mechanic = ov.mechanic.ifBlank { ex.mechanic },
            instructions = ov.instructions.ifBlank { ex.instructions }
        )
    }

    suspend fun getExerciseById(id: String): ExerciseEntity? {
        val base = exerciseDao.getById(id) ?: return null
        val ov = exerciseDao.getOverrideById(id)
        return applyOverride(base, ov)
    }

    suspend fun getActiveSessionOnce(): WorkoutSessionEntity? = workoutDao.getActiveSessionOnce()

    suspend fun autoFinishExpiredSessionIfNeeded(
        nowEpochMs: Long = System.currentTimeMillis()
    ): AutoFinishedWorkoutResult? {
        val active = workoutDao.getActiveSessionOnce() ?: return null
        val cutoffEpochMs = active.startedAtEpochMs + AUTO_FINISH_WORKOUT_MS
        if (nowEpochMs < cutoffEpochMs) return null
        workoutDao.finishSession(active.id, cutoffEpochMs)
        val sets = workoutDao.getSetsForSessionOnce(active.id)
        return AutoFinishedWorkoutResult(
            session = active.copy(isActive = 0, completedAtEpochMs = cutoffEpochMs),
            sets = sets
        )
    }

    suspend fun startSession(day: SplitDayEntity, goal: TrainingGoal): Long {
        autoFinishExpiredSessionIfNeeded()
        val existing = workoutDao.getActiveSessionOnce()
        if (existing != null) return existing.id
        return workoutDao.insertSession(
            WorkoutSessionEntity(
                splitDayId = day.id,
                splitDayName = day.name,
                startedAtEpochMs = System.currentTimeMillis(),
                isActive = 1,
                trainingGoalSnapshot = goal.name
            )
        )
    }

    suspend fun startCustomSession(sessionTitle: String, goal: TrainingGoal): Long {
        autoFinishExpiredSessionIfNeeded()
        val existing = workoutDao.getActiveSessionOnce()
        if (existing != null) return existing.id
        return workoutDao.insertSession(
            WorkoutSessionEntity(
                splitDayId = -1L,
                splitDayName = sessionTitle.trim().ifBlank { "AI Tailored Workout" },
                startedAtEpochMs = System.currentTimeMillis(),
                isActive = 1,
                trainingGoalSnapshot = goal.name
            )
        )
    }

    suspend fun resolveOrCreateExercise(suggested: SuggestedWorkoutExercise): ExerciseEntity {
        val all = observeAllExercises().first()
        val target = normalizeExerciseName(suggested.name)
        val exact = all.firstOrNull { normalizeExerciseName(it.name) == target }
        if (exact != null) return exact
        val containsMatch = all.firstOrNull { ex ->
            val candidate = normalizeExerciseName(ex.name)
            candidate.isNotBlank() && target.isNotBlank() &&
                (candidate.contains(target) || target.contains(candidate))
        }
        if (containsMatch != null) return containsMatch
        val cleanGroup = TrainingTuningCalculator.normalizeMuscleGroup(suggested.muscleGroup)
            .ifBlank { "Chest" }
        return createCustomExercise(
            name = suggested.name,
            muscleGroup = cleanGroup,
            muscleHead = cleanGroup,
            equipment = "Gym",
            mechanic = "Compound",
            instructions = suggested.notes.ifBlank {
                "Focus on full range of motion and controlled eccentric tempo."
            }
        )
    }

    suspend fun saveAiWorkoutAsSplitDay(
        suggestion: TailoredWorkoutSuggestion,
        resolvedPairs: List<Pair<ExerciseEntity, SuggestedWorkoutExercise>>
    ): Long {
        val existingDays = splitDao.getSplitDaysOnce()
        val musclesCsv = resolvedPairs
            .map { (entity, spec) -> spec.muscleGroup.ifBlank { entity.muscleGroup } }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(", ")
        val notes = listOf(suggestion.intensityGuidance, suggestion.activityAdaptationNote)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .take(240)
        val newDayId = splitDao.insertDay(
            SplitDayEntity(
                name = suggestion.workoutTitle.trim().ifBlank { "AI Tailored Workout" },
                dayOrder = existingDays.size,
                targetMusclesCsv = musclesCsv,
                notes = notes,
                isRestDay = false
            )
        )
        resolvedPairs.forEachIndexed { idx, (entity, spec) ->
            val setsCount = spec.sets.coerceIn(1, 8)
            val repMin = spec.repMin.coerceIn(1, 30)
            val repMax = spec.repMax.coerceIn(repMin, 40)
            val restSecs = spec.restSeconds.coerceIn(30, 300)
            val splitExId = splitDao.insertSplitExercise(
                SplitExerciseEntity(
                    splitDayId = newDayId,
                    exerciseId = entity.id,
                    exerciseName = entity.name,
                    muscleGroup = entity.muscleGroup,
                    muscleHead = entity.muscleHead,
                    sortOrder = idx,
                    targetSets = setsCount,
                    repMin = repMin,
                    repMax = repMax,
                    restSeconds = restSecs,
                    secondaryMusclesCsv = entity.secondaryMuscles,
                    equipment = entity.equipment,
                    notes = spec.notes.trim(),
                    isCustom = entity.isCustom == 1
                )
            )
            seedDefaultSetsForSplitExercise(splitExId, setsCount, repMax)
        }
        return newDayId
    }

    private fun normalizeExerciseName(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9]"), "")

    suspend fun finishSession(sessionId: Long, nowEpochMs: Long = System.currentTimeMillis()) {
        val active = workoutDao.getActiveSessionOnce()
        val completedAt = if (active != null && active.id == sessionId) {
            minOf(nowEpochMs, active.startedAtEpochMs + AUTO_FINISH_WORKOUT_MS)
        } else {
            nowEpochMs
        }
        workoutDao.finishSession(sessionId, completedAt)
    }

    suspend fun discardSession(sessionId: Long) {
        workoutDao.deleteSession(sessionId)
    }

    suspend fun getPreviousSessionData(
        exerciseId: String,
        goal: TrainingGoal,
        targetSetsOverride: Int = 0,
        repMaxOverride: Int = 0
    ): Pair<List<WorkoutSetEntity>, OverloadSuggestion?> {
        val prevSets = workoutDao.getLastSessionSetsForExercise(exerciseId)
        val rx = TrainingTuningCalculator.prescriptionFor(goal)
        val effectiveSets = if (targetSetsOverride > 0) targetSetsOverride else rx.sets
        val effectiveRepMax = if (repMaxOverride > 0) repMaxOverride else rx.repMax
        val suggestion = TrainingTuningCalculator.evaluateDoubleProgression(
            previousSessionSets = prevSets,
            targetSets = effectiveSets,
            repMax = effectiveRepMax
        )
        return prevSets to suggestion
    }

    suspend fun logSet(
        sessionId: Long,
        exerciseId: String,
        exerciseName: String,
        muscleGroup: String,
        muscleHead: String,
        setNumber: Int,
        weightKg: Double,
        reps: Int,
        isWarmup: Boolean = false,
        isAdHoc: Boolean = false,
        setType: String = if (isWarmup) SetType.WARMUP.name else SetType.WORKING.name,
        targetRpe: Double? = null,
        tempo: String = "",
        supersetGroupId: String? = null
    ) {
        val resolvedWarmup = isWarmup || setType == SetType.WARMUP.name
        workoutDao.insertSet(
            WorkoutSetEntity(
                sessionId = sessionId,
                exerciseId = exerciseId,
                exerciseName = exerciseName,
                muscleGroup = TrainingTuningCalculator.normalizeMuscleGroup(muscleGroup),
                muscleHead = muscleHead,
                setNumber = setNumber,
                weightKg = weightKg.coerceAtLeast(0.0),
                reps = reps.coerceAtLeast(0),
                isHardSet = !resolvedWarmup && reps > 0,
                isWarmup = resolvedWarmup,
                completedAtEpochMs = System.currentTimeMillis(),
                isAdHoc = isAdHoc,
                setType = setType,
                targetRpe = targetRpe,
                tempo = tempo.trim(),
                supersetGroupId = supersetGroupId
            )
        )
    }

    suspend fun updateLoggedSet(set: WorkoutSetEntity) {
        val resolvedWarmup = set.setType == SetType.WARMUP.name || set.isWarmup
        workoutDao.updateSet(
            set.copy(
                weightKg = set.weightKg.coerceAtLeast(0.0),
                reps = set.reps.coerceAtLeast(0),
                isWarmup = resolvedWarmup,
                isHardSet = !resolvedWarmup && set.reps > 0
            )
        )
    }

    suspend fun deleteSet(setId: Long) {
        workoutDao.deleteSet(setId)
    }

    // ---- SPLIT DAYS EDITABILITY ----

    suspend fun addSplitDay(
        name: String,
        targetMusclesCsv: String,
        isRestDay: Boolean = false,
        notes: String = ""
    ) {
        val existing = splitDao.getSplitDaysOnce()
        splitDao.insertDay(
            SplitDayEntity(
                name = name.trim().ifBlank { if (isRestDay) "Rest Day" else "Day ${existing.size + 1}" },
                dayOrder = existing.size,
                targetMusclesCsv = targetMusclesCsv.trim(),
                notes = notes.trim(),
                isRestDay = isRestDay
            )
        )
    }

    suspend fun addRestDay() {
        addSplitDay(
            name = "Rest Day",
            targetMusclesCsv = "Recovery",
            isRestDay = true,
            notes = "Light walking, mobility and stretching, recovery and sleep"
        )
    }

    suspend fun updateSplitDay(
        dayId: Long,
        name: String,
        targetMusclesCsv: String,
        notes: String = "",
        isRestDay: Boolean? = null
    ) {
        val existing = splitDao.getDayById(dayId) ?: return
        splitDao.updateDay(
            existing.copy(
                name = name.trim().ifBlank { existing.name },
                targetMusclesCsv = targetMusclesCsv.trim(),
                notes = notes.trim(),
                isRestDay = isRestDay ?: existing.isRestDay
            )
        )
    }

    suspend fun toggleSplitDayRest(dayId: Long) {
        val existing = splitDao.getDayById(dayId) ?: return
        splitDao.updateDay(existing.copy(isRestDay = !existing.isRestDay))
    }

    suspend fun reorderSplitDays(orderedDayIds: List<Long>) {
        val days = splitDao.getSplitDaysOnce()
        val byId = days.associateBy { it.id }
        val ordered = orderedDayIds.mapNotNull { byId[it] }
        val remaining = days.filter { it.id !in orderedDayIds.toSet() }
        val finalOrder = (ordered + remaining).mapIndexed { idx, day ->
            day.copy(dayOrder = idx)
        }
        if (finalOrder.isNotEmpty()) {
            splitDao.updateDays(finalOrder)
        }
    }

    suspend fun duplicateSplitDay(dayId: Long) {
        val days = splitDao.getSplitDaysOnce()
        val sourceDay = days.firstOrNull { it.id == dayId } ?: return
        val newDayId = splitDao.insertDay(
            sourceDay.copy(
                id = 0,
                name = "${sourceDay.name} (Copy)",
                dayOrder = days.size
            )
        )
        val sourceExercises = splitDao.getExercisesForDay(dayId).sortedBy { it.sortOrder }
        val supersetMap = mutableMapOf<String, String>()
        sourceExercises.forEachIndexed { idx, ex ->
            val remappedSuperset = ex.supersetGroupId?.let { oldGroup ->
                supersetMap.getOrPut(oldGroup) { "ss_${System.nanoTime()}_${idx}" }
            }
            val newExId = splitDao.insertSplitExercise(
                ex.copy(
                    id = 0,
                    splitDayId = newDayId,
                    sortOrder = idx,
                    supersetGroupId = remappedSuperset
                )
            )
            val sourceSets = splitDao.getSetsForSplitExercise(ex.id)
            if (sourceSets.isNotEmpty()) {
                splitDao.insertSplitSets(
                    sourceSets.mapIndexed { sIdx, set ->
                        set.copy(
                            id = 0,
                            splitExerciseId = newExId,
                            sortOrder = sIdx,
                            done = false,
                            actualReps = 0
                        )
                    }
                )
            }
        }
    }

    suspend fun deleteSplitDay(dayId: Long) {
        splitDao.deleteDay(dayId)
        val remaining = splitDao.getSplitDaysOnce().sortedBy { it.dayOrder }
        if (remaining.isNotEmpty()) {
            splitDao.updateDays(remaining.mapIndexed { idx, day -> day.copy(dayOrder = idx) })
        }
    }

    // ---- SPLIT EXERCISES EDITABILITY ----

    suspend fun addExerciseToSplitDay(
        splitDayId: Long,
        exercise: ExerciseEntity,
        trainingGoal: TrainingGoal = TrainingGoal.HYPERTROPHY
    ) {
        val nextOrder = splitDao.nextSortOrder(splitDayId)
        val ov = exerciseDao.getOverrideById(exercise.id)
        val eff = applyOverride(exercise, ov)
        val profile = splitDao.getGoalProfileByKey(trainingGoal.name)
        val targetSets = profile?.defaultSets ?: trainingGoal.defaultSets
        val repMin = profile?.repMin ?: trainingGoal.repMin
        val repMax = profile?.repMax ?: trainingGoal.repMax
        val defaultRest = when {
            ov != null && ov.defaultRestSeconds > 0 -> ov.defaultRestSeconds
            profile != null && profile.restSeconds > 0 -> profile.restSeconds
            eff.mechanic.equals("Compound", ignoreCase = true) -> COMPOUND_REST_SECONDS
            else -> ISOLATION_REST_SECONDS
        }
        val newExId = splitDao.insertSplitExercise(
            SplitExerciseEntity(
                splitDayId = splitDayId,
                exerciseId = eff.id,
                exerciseName = eff.name,
                muscleGroup = eff.muscleGroup,
                muscleHead = eff.muscleHead,
                sortOrder = nextOrder,
                targetSets = targetSets,
                repMin = repMin,
                repMax = repMax,
                restSeconds = defaultRest,
                secondaryMusclesCsv = eff.secondaryMuscles,
                equipment = eff.equipment,
                isCustom = eff.isCustom == 1
            )
        )
        seedDefaultSetsForSplitExercise(newExId, targetSets, repMax)
    }

    private suspend fun seedDefaultSetsForSplitExercise(
        splitExerciseId: Long,
        targetSets: Int,
        targetReps: Int
    ) {
        val count = targetSets.coerceIn(1, 12)
        val reps = targetReps.coerceIn(1, 50)
        val sets = (0 until count).map { idx ->
            SplitSetTemplateEntity(
                splitExerciseId = splitExerciseId,
                sortOrder = idx,
                setType = SetType.WORKING.name,
                targetReps = reps,
                targetWeightKg = 0.0
            )
        }
        splitDao.insertSplitSets(sets)
    }

    suspend fun removeExerciseFromSplit(splitExerciseId: Long) {
        val ex = splitDao.getSplitExerciseById(splitExerciseId)
        splitDao.deleteSplitExercise(splitExerciseId)
        if (ex?.supersetGroupId != null) {
            cleanupSingletonSuperset(ex.splitDayId, ex.supersetGroupId)
        }
    }

    suspend fun duplicateSplitExercise(splitExerciseId: Long) {
        val source = splitDao.getSplitExerciseById(splitExerciseId) ?: return
        val dayExercises = splitDao.getExercisesForDay(source.splitDayId).sortedBy { it.sortOrder }.toMutableList()
        val insertIdx = (dayExercises.indexOfFirst { it.id == source.id } + 1).coerceIn(0, dayExercises.size)
        val cloned = source.copy(
            id = 0,
            sortOrder = insertIdx,
            supersetGroupId = null
        )
        val newId = splitDao.insertSplitExercise(cloned)
        val insertedEntity = cloned.copy(id = newId)
        dayExercises.add(insertIdx, insertedEntity)
        splitDao.updateSplitExercises(dayExercises.mapIndexed { i, e -> e.copy(sortOrder = i) })

        val sourceSets = splitDao.getSetsForSplitExercise(source.id)
        if (sourceSets.isNotEmpty()) {
            splitDao.insertSplitSets(
                sourceSets.mapIndexed { idx, s ->
                    s.copy(id = 0, splitExerciseId = newId, sortOrder = idx, done = false, actualReps = 0)
                }
            )
        } else {
            seedDefaultSetsForSplitExercise(
                splitExerciseId = newId,
                targetSets = source.targetSets.takeIf { it > 0 } ?: 3,
                targetReps = source.repMax.takeIf { it > 0 } ?: 10
            )
        }
    }

    suspend fun replaceSplitExercise(splitExerciseId: Long, newExercise: ExerciseEntity) {
        val existing = splitDao.getSplitExerciseById(splitExerciseId) ?: return
        val ov = exerciseDao.getOverrideById(newExercise.id)
        val eff = applyOverride(newExercise, ov)
        splitDao.updateSplitExercise(
            existing.copy(
                exerciseId = eff.id,
                exerciseName = eff.name,
                muscleGroup = eff.muscleGroup,
                muscleHead = eff.muscleHead,
                secondaryMusclesCsv = eff.secondaryMuscles,
                equipment = eff.equipment,
                isCustom = eff.isCustom == 1
            )
        )
    }

    suspend fun moveSplitExerciseToDay(splitExerciseId: Long, targetDayId: Long) {
        val existing = splitDao.getSplitExerciseById(splitExerciseId) ?: return
        if (existing.splitDayId == targetDayId) return
        val oldDayId = existing.splitDayId
        val oldGroup = existing.supersetGroupId
        val nextOrder = splitDao.nextSortOrder(targetDayId)
        splitDao.updateSplitExercise(
            existing.copy(
                splitDayId = targetDayId,
                sortOrder = nextOrder,
                supersetGroupId = null
            )
        )
        val oldRemaining = splitDao.getExercisesForDay(oldDayId).sortedBy { it.sortOrder }
        if (oldRemaining.isNotEmpty()) {
            splitDao.updateSplitExercises(oldRemaining.mapIndexed { idx, ex -> ex.copy(sortOrder = idx) })
        }
        if (oldGroup != null) {
            cleanupSingletonSuperset(oldDayId, oldGroup)
        }
    }

    suspend fun updateSplitExerciseDetails(
        splitExerciseId: Long,
        name: String,
        muscleGroup: String,
        muscleHead: String,
        secondaryMusclesCsv: String,
        equipment: String,
        notes: String,
        restSeconds: Int
    ) {
        val existing = splitDao.getSplitExerciseById(splitExerciseId) ?: return
        val cleanRest = if (restSeconds <= 0) 0 else restSeconds.coerceIn(5, 600)
        splitDao.updateSplitExercise(
            existing.copy(
                exerciseName = name.trim().ifBlank { existing.exerciseName },
                muscleGroup = muscleGroup.trim().ifBlank { existing.muscleGroup },
                muscleHead = muscleHead.trim().ifBlank { existing.muscleHead },
                secondaryMusclesCsv = secondaryMusclesCsv.trim(),
                equipment = equipment.trim(),
                notes = notes.trim(),
                restSeconds = cleanRest
            )
        )
        if (cleanRest > 0) {
            upsertRestOverrideIfBuiltIn(existing.exerciseId, cleanRest)
        }
    }

    suspend fun updateExerciseSessionDefaults(
        exerciseId: String,
        splitExerciseId: Long?,
        targetSets: Int? = null,
        repMin: Int? = null,
        repMax: Int? = null,
        restSeconds: Int? = null,
        notes: String? = null
    ) {
        val cleanRest = restSeconds?.coerceIn(5, 600)
        if (splitExerciseId != null) {
            val existing = splitDao.getSplitExerciseById(splitExerciseId)
            if (existing != null) {
                splitDao.updateSplitExercise(
                    existing.copy(
                        targetSets = targetSets?.coerceIn(1, 12) ?: existing.targetSets,
                        repMin = repMin?.coerceIn(1, 40) ?: existing.repMin,
                        repMax = repMax?.coerceIn(1, 40) ?: existing.repMax,
                        restSeconds = cleanRest ?: existing.restSeconds,
                        notes = notes?.trim() ?: existing.notes
                    )
                )
            }
        } else {
            val matching = splitDao.getAllSplitExercisesOnce().filter { it.exerciseId == exerciseId }
            if (matching.isNotEmpty()) {
                splitDao.updateSplitExercises(
                    matching.map { existing ->
                        existing.copy(
                            targetSets = targetSets?.coerceIn(1, 12) ?: existing.targetSets,
                            repMin = repMin?.coerceIn(1, 40) ?: existing.repMin,
                            repMax = repMax?.coerceIn(1, 40) ?: existing.repMax,
                            restSeconds = cleanRest ?: existing.restSeconds,
                            notes = notes?.trim() ?: existing.notes
                        )
                    }
                )
            }
        }
        if (cleanRest != null) {
            upsertRestOverrideIfBuiltIn(exerciseId, cleanRest)
        }
    }

    private suspend fun upsertRestOverrideIfBuiltIn(exerciseId: String, restSeconds: Int) {
        val cleanRest = restSeconds.coerceIn(5, 600)
        val existingOverride = exerciseDao.getOverrideById(exerciseId)
        if (existingOverride != null) {
            exerciseDao.upsertOverride(
                existingOverride.copy(
                    defaultRestSeconds = cleanRest,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
            return
        }
        val base = exerciseDao.getById(exerciseId) ?: return
        if (base.isCustom == 0) {
            exerciseDao.upsertOverride(
                ExerciseOverrideEntity(
                    exerciseId = exerciseId,
                    name = base.name,
                    muscleGroup = base.muscleGroup,
                    muscleHead = base.muscleHead,
                    secondaryMuscles = base.secondaryMuscles,
                    equipment = base.equipment,
                    mechanic = base.mechanic,
                    instructions = base.instructions,
                    defaultRestSeconds = cleanRest,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun linkSuperset(firstSplitExerciseId: Long, secondSplitExerciseId: Long) {
        if (firstSplitExerciseId == secondSplitExerciseId) return
        val first = splitDao.getSplitExerciseById(firstSplitExerciseId) ?: return
        val second = splitDao.getSplitExerciseById(secondSplitExerciseId) ?: return
        if (first.splitDayId != second.splitDayId) return
        val groupId = first.supersetGroupId
            ?: second.supersetGroupId
            ?: "ss_${System.nanoTime()}"
        val dayItems = splitDao.getExercisesForDay(first.splitDayId)
            .sortedBy { it.sortOrder }
            .map { item ->
                if (item.id == first.id || item.id == second.id) {
                    item.copy(supersetGroupId = groupId)
                } else {
                    item
                }
            }
            .toMutableList()
        // Move second immediately after first if they aren't already adjacent
        val firstIdx = dayItems.indexOfFirst { it.id == first.id }
        val secondIdx = dayItems.indexOfFirst { it.id == second.id }
        if (firstIdx != -1 && secondIdx != -1 && kotlin.math.abs(firstIdx - secondIdx) > 1) {
            val moved = dayItems.removeAt(secondIdx)
            val newFirstIdx = dayItems.indexOfFirst { it.id == first.id }
            dayItems.add((newFirstIdx + 1).coerceIn(0, dayItems.size), moved)
        }
        splitDao.updateSplitExercises(dayItems.mapIndexed { idx, ex -> ex.copy(sortOrder = idx) })
    }

    suspend fun unlinkSuperset(splitExerciseId: Long) {
        val ex = splitDao.getSplitExerciseById(splitExerciseId) ?: return
        val groupId = ex.supersetGroupId ?: return
        splitDao.updateSplitExercise(ex.copy(supersetGroupId = null))
        cleanupSingletonSuperset(ex.splitDayId, groupId)
    }

    private suspend fun cleanupSingletonSuperset(dayId: Long, groupId: String) {
        val members = splitDao.getExercisesForDay(dayId).filter { it.supersetGroupId == groupId }
        if (members.size == 1) {
            splitDao.updateSplitExercise(members.first().copy(supersetGroupId = null))
        }
    }

    suspend fun moveSplitExercise(splitDayId: Long, splitExerciseId: Long, moveUp: Boolean) {
        val items = splitDao.getExercisesForDay(splitDayId).sortedBy { it.sortOrder }.toMutableList()
        val index = items.indexOfFirst { it.id == splitExerciseId }
        if (index == -1) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in items.indices) return
        val swapped = items.removeAt(index)
        items.add(targetIndex, swapped)
        val reindexed = items.mapIndexed { idx, entity -> entity.copy(sortOrder = idx) }
        splitDao.updateSplitExercises(reindexed)
    }

    suspend fun reorderSplitExercises(splitDayId: Long, orderedExerciseIds: List<Long>) {
        val items = splitDao.getExercisesForDay(splitDayId)
        val byId = items.associateBy { it.id }
        val reordered = orderedExerciseIds.mapNotNull { byId[it] }
        val remaining = items.filter { it.id !in orderedExerciseIds.toSet() }
        val finalOrder = (reordered + remaining).mapIndexed { idx, entity ->
            entity.copy(sortOrder = idx)
        }
        splitDao.updateSplitExercises(finalOrder)
    }

    // ---- SPLIT SETS TEMPLATE EDITABILITY ----

    suspend fun addSplitSet(
        splitExerciseId: Long,
        setType: String = SetType.WORKING.name,
        targetReps: Int? = null,
        targetWeightKg: Double? = null,
        targetRpe: Double? = null,
        tempo: String = ""
    ) {
        val existingSets = splitDao.getSetsForSplitExercise(splitExerciseId).sortedBy { it.sortOrder }
        val parent = splitDao.getSplitExerciseById(splitExerciseId)
        val fallbackReps = targetReps ?: existingSets.lastOrNull()?.targetReps ?: parent?.repMax?.takeIf { it > 0 } ?: 10
        val fallbackWeight = targetWeightKg ?: existingSets.lastOrNull()?.targetWeightKg ?: 0.0
        splitDao.insertSplitSet(
            SplitSetTemplateEntity(
                splitExerciseId = splitExerciseId,
                sortOrder = existingSets.size,
                setType = setType,
                targetReps = fallbackReps.coerceIn(1, 100),
                targetWeightKg = fallbackWeight.coerceAtLeast(0.0),
                targetRpe = targetRpe,
                tempo = tempo.trim()
            )
        )
        syncSplitExerciseSummaryFromSets(splitExerciseId)
    }

    suspend fun duplicateSplitSet(setId: Long) {
        val sets = splitDao.getAllSplitSetsOnce()
        val source = sets.firstOrNull { it.id == setId } ?: return
        val siblings = splitDao.getSetsForSplitExercise(source.splitExerciseId).sortedBy { it.sortOrder }.toMutableList()
        val insertIdx = (siblings.indexOfFirst { it.id == setId } + 1).coerceIn(0, siblings.size)
        val cloned = source.copy(
            id = 0,
            sortOrder = insertIdx,
            done = false,
            actualReps = 0
        )
        val newId = splitDao.insertSplitSet(cloned)
        siblings.add(insertIdx, cloned.copy(id = newId))
        splitDao.updateSplitSets(siblings.mapIndexed { idx, s -> s.copy(sortOrder = idx) })
        syncSplitExerciseSummaryFromSets(source.splitExerciseId)
    }

    suspend fun updateSplitSet(set: SplitSetTemplateEntity) {
        splitDao.updateSplitSet(
            set.copy(
                targetReps = set.targetReps.coerceIn(1, 100),
                targetWeightKg = set.targetWeightKg.coerceAtLeast(0.0),
                tempo = set.tempo.trim()
            )
        )
        syncSplitExerciseSummaryFromSets(set.splitExerciseId)
    }

    suspend fun deleteSplitSet(setId: Long) {
        val target = splitDao.getAllSplitSetsOnce().firstOrNull { it.id == setId } ?: return
        splitDao.deleteSplitSet(setId)
        val remaining = splitDao.getSetsForSplitExercise(target.splitExerciseId).sortedBy { it.sortOrder }
        if (remaining.isNotEmpty()) {
            splitDao.updateSplitSets(remaining.mapIndexed { idx, s -> s.copy(sortOrder = idx) })
        }
        syncSplitExerciseSummaryFromSets(target.splitExerciseId)
    }

    private suspend fun syncSplitExerciseSummaryFromSets(splitExerciseId: Long) {
        val parent = splitDao.getSplitExerciseById(splitExerciseId) ?: return
        val sets = splitDao.getSetsForSplitExercise(splitExerciseId)
        if (sets.isEmpty()) return
        val working = sets.filter { it.setType != SetType.WARMUP.name }.ifEmpty { sets }
        val minReps = working.minOf { it.targetReps }
        val maxReps = working.maxOf { it.targetReps }
        splitDao.updateSplitExercise(
            parent.copy(
                targetSets = working.size,
                repMin = minReps,
                repMax = maxReps
            )
        )
    }

    suspend fun ensureSplitSetsSeeded() {
        val exercises = splitDao.getAllSplitExercisesOnce()
        if (exercises.isEmpty()) return
        val existingSetExIds = splitDao.getAllSplitSetsOnce().map { it.splitExerciseId }.toSet()
        val missing = exercises.filter { it.id !in existingSetExIds }
        if (missing.isEmpty()) return
        val toInsert = mutableListOf<SplitSetTemplateEntity>()
        missing.forEach { ex ->
            val count = (if (ex.targetSets > 0) ex.targetSets else 3).coerceIn(1, 12)
            val reps = ex.repMax.takeIf { it > 0 } ?: ex.repMin.takeIf { it > 0 } ?: 10
            repeat(count) { idx ->
                toInsert.add(
                    SplitSetTemplateEntity(
                        splitExerciseId = ex.id,
                        sortOrder = idx,
                        setType = SetType.WORKING.name,
                        targetReps = reps,
                        targetWeightKg = 0.0
                    )
                )
            }
        }
        if (toInsert.isNotEmpty()) {
            splitDao.insertSplitSets(toInsert)
        }
    }

    // ---- EXERCISE LIBRARY: CUSTOM & BUILT-IN OVERRIDES ----

    suspend fun createCustomExercise(
        name: String,
        muscleGroup: String,
        muscleHead: String,
        secondaryMuscles: String = "",
        equipment: String = "Barbell",
        mechanic: String = "Compound",
        instructions: String = ""
    ): ExerciseEntity {
        val cleanName = name.trim().ifBlank { "Custom Exercise" }
        val slug = cleanName.lowercase().replace(Regex("[^a-z0-9]"), "_").ifBlank { "exercise" }
        val entity = ExerciseEntity(
            id = "custom_${slug}_${System.currentTimeMillis()}",
            name = cleanName,
            muscleGroup = muscleGroup.trim().ifBlank { "Chest" },
            muscleHead = muscleHead.trim().ifBlank { muscleGroup.trim().ifBlank { "General" } },
            secondaryMuscles = secondaryMuscles.trim(),
            equipment = equipment.trim().ifBlank { "Custom" },
            level = "Intermediate",
            mechanic = mechanic.trim().ifBlank { "Compound" },
            instructions = instructions.trim().ifBlank {
                "Focus on full range of motion and controlled eccentric tempo."
            },
            isCustom = 1
        )
        exerciseDao.insertAll(listOf(entity))
        return entity
    }

    suspend fun saveExerciseOverride(
        exerciseId: String,
        name: String,
        muscleGroup: String,
        muscleHead: String,
        secondaryMuscles: String,
        equipment: String,
        mechanic: String,
        instructions: String,
        defaultRestSeconds: Int
    ) {
        val base = exerciseDao.getById(exerciseId) ?: return
        val cleanName = name.trim().ifBlank { base.name }
        val cleanGroup = muscleGroup.trim().ifBlank { base.muscleGroup }
        val cleanHead = muscleHead.trim().ifBlank { base.muscleHead }
        val cleanEquipment = equipment.trim().ifBlank { base.equipment }
        val cleanMechanic = mechanic.trim().ifBlank { base.mechanic }
        val cleanInstructions = instructions.trim().ifBlank { base.instructions }

        if (base.isCustom == 1) {
            exerciseDao.insertAll(
                listOf(
                    base.copy(
                        name = cleanName,
                        muscleGroup = cleanGroup,
                        muscleHead = cleanHead,
                        secondaryMuscles = secondaryMuscles.trim(),
                        equipment = cleanEquipment,
                        mechanic = cleanMechanic,
                        instructions = cleanInstructions
                    )
                )
            )
        } else {
            exerciseDao.upsertOverride(
                ExerciseOverrideEntity(
                    exerciseId = exerciseId,
                    name = cleanName,
                    muscleGroup = cleanGroup,
                    muscleHead = cleanHead,
                    secondaryMuscles = secondaryMuscles.trim(),
                    equipment = cleanEquipment,
                    mechanic = cleanMechanic,
                    instructions = cleanInstructions,
                    defaultRestSeconds = defaultRestSeconds.coerceIn(0, 600),
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }

        // Propagate name/muscles/equipment updates to existing split exercises referencing this ID
        val affected = splitDao.getAllSplitExercisesOnce().filter { it.exerciseId == exerciseId }
        if (affected.isNotEmpty()) {
            splitDao.updateSplitExercises(
                affected.map {
                    it.copy(
                        exerciseName = cleanName,
                        muscleGroup = cleanGroup,
                        muscleHead = cleanHead,
                        secondaryMusclesCsv = secondaryMuscles.trim(),
                        equipment = cleanEquipment,
                        restSeconds = if (defaultRestSeconds > 0) defaultRestSeconds else it.restSeconds
                    )
                }
            )
        }
    }

    suspend fun resetExerciseOverride(exerciseId: String) {
        exerciseDao.deleteOverride(exerciseId)
        val base = exerciseDao.getById(exerciseId) ?: return
        val affected = splitDao.getAllSplitExercisesOnce().filter { it.exerciseId == exerciseId }
        if (affected.isNotEmpty()) {
            splitDao.updateSplitExercises(
                affected.map {
                    it.copy(
                        exerciseName = base.name,
                        muscleGroup = base.muscleGroup,
                        muscleHead = base.muscleHead,
                        secondaryMusclesCsv = base.secondaryMuscles,
                        equipment = base.equipment
                    )
                }
            )
        }
    }

    suspend fun deleteCustomExercise(exerciseId: String) {
        exerciseDao.deleteCustomExercise(exerciseId)
    }

    // ---- GOAL REP PROFILES & NON-DESTRUCTIVE PREVIEW DIFF ----

    suspend fun ensureGoalProfilesSeeded() {
        val existing = splitDao.getGoalProfilesOnce().associateBy { it.goalKey }
        val defaults = TrainingGoal.entries.mapNotNull { goal ->
            if (existing.containsKey(goal.name)) null
            else {
                val rx = TrainingTuningCalculator.prescriptionFor(goal)
                GoalRepProfileEntity(
                    goalKey = goal.name,
                    label = goal.label,
                    defaultSets = rx.sets,
                    repMin = rx.repMin,
                    repMax = rx.repMax,
                    restSeconds = rx.restSeconds,
                    notes = rx.note
                )
            }
        }
        if (defaults.isNotEmpty()) {
            splitDao.upsertGoalProfiles(defaults)
        }
    }

    suspend fun saveGoalProfile(profile: GoalRepProfileEntity) {
        splitDao.upsertGoalProfile(
            profile.copy(
                defaultSets = profile.defaultSets.coerceIn(1, 10),
                repMin = profile.repMin.coerceIn(1, 40),
                repMax = profile.repMax.coerceIn(profile.repMin.coerceIn(1, 40), 50),
                restSeconds = profile.restSeconds.coerceIn(15, 600)
            )
        )
    }

    suspend fun computeGoalSwitchDiff(targetGoalKey: String): Pair<GoalRepProfileEntity, List<SplitGoalDiffItem>> {
        ensureGoalProfilesSeeded()
        val goalEnum = runCatching { TrainingGoal.valueOf(targetGoalKey) }.getOrDefault(TrainingGoal.HYPERTROPHY)
        val rx = TrainingTuningCalculator.prescriptionFor(goalEnum)
        val profile = splitDao.getGoalProfileByKey(targetGoalKey) ?: GoalRepProfileEntity(
            goalKey = goalEnum.name,
            label = goalEnum.label,
            defaultSets = rx.sets,
            repMin = rx.repMin,
            repMax = rx.repMax,
            restSeconds = rx.restSeconds,
            notes = rx.note
        )
        val days = splitDao.getSplitDaysOnce().associateBy { it.id }
        val exercises = splitDao.getAllSplitExercisesOnce()
        val overrides = exerciseDao.getAllOverridesOnce().associateBy { it.exerciseId }
        val setsByEx = splitDao.getAllSplitSetsOnce().groupBy { it.splitExerciseId }

        val diffItems = exercises.mapNotNull { ex ->
            val day = days[ex.splitDayId]
            if (day?.isRestDay == true) return@mapNotNull null
            val exSets = setsByEx[ex.id].orEmpty()
            val workingSets = exSets.filter { it.setType != SetType.WARMUP.name }.ifEmpty { exSets }
            val oldSets = when {
                workingSets.isNotEmpty() -> workingSets.size
                ex.targetSets > 0 -> ex.targetSets
                else -> 3
            }
            val oldRepMin = when {
                workingSets.isNotEmpty() -> workingSets.minOf { it.targetReps }
                ex.repMin > 0 -> ex.repMin
                else -> 8
            }
            val oldRepMax = when {
                workingSets.isNotEmpty() -> workingSets.maxOf { it.targetReps }
                ex.repMax > 0 -> ex.repMax
                else -> oldRepMin
            }
            val ovRest = overrides[ex.exerciseId]?.defaultRestSeconds ?: 0
            val newRest = if (ovRest > 0) ovRest else profile.restSeconds
            SplitGoalDiffItem(
                splitExerciseId = ex.id,
                dayName = day?.name ?: "Workout Day",
                exerciseName = ex.exerciseName,
                oldSets = oldSets,
                oldRepMin = oldRepMin,
                oldRepMax = oldRepMax,
                oldRestSeconds = ex.restSeconds.takeIf { it > 0 } ?: 90,
                newSets = profile.defaultSets,
                newRepMin = profile.repMin,
                newRepMax = profile.repMax,
                newRestSeconds = newRest
            )
        }
        return profile to diffItems
    }

    suspend fun applyGoalProfileToSplit(targetGoalKey: String) {
        val (profile, diffs) = computeGoalSwitchDiff(targetGoalKey)
        val diffByExId = diffs.associateBy { it.splitExerciseId }
        val allEx = splitDao.getAllSplitExercisesOnce()
        val updatedEx = mutableListOf<SplitExerciseEntity>()
        allEx.forEach { ex ->
            val diff = diffByExId[ex.id] ?: return@forEach
            updatedEx.add(
                ex.copy(
                    targetSets = diff.newSets,
                    repMin = diff.newRepMin,
                    repMax = diff.newRepMax,
                    restSeconds = diff.newRestSeconds
                )
            )
            // Update working split_sets while preserving existing weights/warmups cleanly
            val currentSets = splitDao.getSetsForSplitExercise(ex.id).sortedBy { it.sortOrder }
            val warmups = currentSets.filter { it.setType == SetType.WARMUP.name }
            val working = currentSets.filter { it.setType != SetType.WARMUP.name }
            val newWorking = (0 until diff.newSets).map { idx ->
                val prev = working.getOrNull(idx) ?: working.lastOrNull()
                SplitSetTemplateEntity(
                    id = 0,
                    splitExerciseId = ex.id,
                    sortOrder = warmups.size + idx,
                    setType = prev?.setType?.takeIf { it != SetType.WARMUP.name } ?: SetType.WORKING.name,
                    targetReps = profile.repMax,
                    targetWeightKg = prev?.targetWeightKg ?: 0.0,
                    targetRpe = prev?.targetRpe,
                    tempo = prev?.tempo ?: ""
                )
            }
            splitDao.deleteSetsForSplitExercise(ex.id)
            splitDao.insertSplitSets(
                (warmups.mapIndexed { idx, w -> w.copy(id = 0, sortOrder = idx) } + newWorking)
            )
        }
        if (updatedEx.isNotEmpty()) {
            splitDao.updateSplitExercises(updatedEx)
        }
    }

    /**
     * Parses a user-pasted split block such as:
     *   Monday: Chest + Triceps: Flat Bench Press (3x8-10), Incline Dumbbell Press (3x10-12), ...
     */
    suspend fun importSplitFromText(rawText: String): Int {
        val lines = rawText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && it != "[PASTE YOUR SPLIT HERE]" }
        if (lines.isEmpty()) return 0

        val repPattern = Regex("""(?:\(|-|\s)(\d+)\s*[x×]\s*(\d+)(?:\s*[-–]\s*(\d+))?\)?$""", RegexOption.IGNORE_CASE)
        val parsed = mutableListOf<Pair<SplitDayEntity, List<SplitExerciseEntity>>>()
        lines.forEachIndexed { dayIndex, line ->
            val colonIdx = line.indexOf(':')
            val hasColon = colonIdx != -1
            val dayName = if (hasColon) line.substring(0, colonIdx).trim().ifBlank { "Day ${dayIndex + 1}" } else line
            val rhs = if (hasColon) line.substring(colonIdx + 1).trim() else ""
            val isRestLine = dayName.contains("rest", ignoreCase = true) &&
                (rhs.isBlank() || rhs.equals("Rest", ignoreCase = true) || rhs.contains("recovery", ignoreCase = true) || rhs.contains("walking", ignoreCase = true))

            val exTokens = if (isRestLine) {
                emptyList()
            } else {
                rhs.split(",", ";")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
            }

            val resolvedExercises = exTokens.mapIndexed { idx, rawEx ->
                val repMatch = repPattern.find(rawEx)
                val cleanName = if (repMatch != null) rawEx.removeRange(repMatch.range).trim() else rawEx
                val parsedSets = repMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 3
                val parsedMin = repMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 8
                val parsedMax = repMatch?.groupValues?.getOrNull(3)?.toIntOrNull() ?: parsedMin

                val resolved = resolveExerciseByNameOrCustom(cleanName)
                val isCompound = resolved.mechanic.equals("Compound", ignoreCase = true)
                val restSec = if (isCompound) COMPOUND_REST_SECONDS else ISOLATION_REST_SECONDS
                SplitExerciseEntity(
                    splitDayId = 0,
                    exerciseId = resolved.id,
                    exerciseName = cleanName,
                    muscleGroup = resolved.muscleGroup,
                    muscleHead = resolved.muscleHead,
                    sortOrder = idx,
                    targetSets = parsedSets,
                    repMin = parsedMin,
                    repMax = parsedMax,
                    restSeconds = restSec,
                    secondaryMusclesCsv = resolved.secondaryMuscles,
                    equipment = resolved.equipment,
                    isCustom = resolved.isCustom == 1
                )
            }

            val muscles = if (isRestLine) {
                "Recovery"
            } else {
                resolvedExercises.map { it.muscleGroup }.distinct().joinToString(", ").ifBlank { "Custom" }
            }
            parsed.add(
                SplitDayEntity(
                    name = dayName,
                    dayOrder = dayIndex,
                    targetMusclesCsv = muscles,
                    notes = if (isRestLine) rhs else "",
                    isRestDay = isRestLine
                ) to resolvedExercises
            )
        }

        if (parsed.isNotEmpty()) {
            splitDao.replaceEntireSplit(parsed)
        }
        return parsed.size
    }

    private suspend fun resolveExerciseByNameOrCustom(exName: String): ExerciseEntity {
        val lookupQuery = when {
            exName.contains("chest-supported", ignoreCase = true) -> "Chest-Supported"
            else -> exName
        }
        val match = exerciseDao.findFirstByName(lookupQuery)
        if (match != null) {
            val ov = exerciseDao.getOverrideById(match.id)
            val effective = applyOverride(match, ov)
            val isChestSupported = exName.contains("chest-supported", ignoreCase = true)
            return if (isChestSupported) {
                effective.copy(muscleGroup = "Back", muscleHead = "Mid-back")
            } else {
                effective
            }
        }
        val (inferredGroup, inferredHead, inferredMechanic) = inferMuscleAndMechanic(exName)
        val customId = "custom_${exName.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
        val created = ExerciseEntity(
            id = customId,
            name = exName,
            muscleGroup = inferredGroup,
            muscleHead = inferredHead,
            secondaryMuscles = "",
            equipment = "Custom",
            level = "Intermediate",
            mechanic = inferredMechanic,
            instructions = "Control the eccentric and focus on progressive overload with clean form.",
            isCustom = 1
        )
        exerciseDao.insertAll(listOf(created))
        return created
    }

    private fun inferMuscleAndMechanic(name: String): Triple<String, String, String> {
        val n = name.lowercase()
        return when {
            "chest-supported" in n -> Triple("Back", "Mid-back", "Compound")
            "pec deck" in n || "fly" in n -> Triple("Chest", "Inner & Mid Chest", "Isolation")
            "bench press" in n || "chest press" in n -> Triple("Chest", if ("incline" in n) "Upper Chest" else "Mid Chest", "Compound")
            "tricep" in n || "pushdown" in n || "skull crusher" in n -> Triple("Triceps", if ("overhead" in n || "skull" in n) "Long Head" else "Lateral Head", "Isolation")
            "pulldown" in n && "straight" in n -> Triple("Back", "Lower Lats", "Isolation")
            "pulldown" in n || "pull-up" in n || "pullup" in n || "row" in n -> Triple("Back", if ("row" in n) "Mid-back" else "Lats", "Compound")
            "reverse curl" in n -> Triple("Biceps", "Brachioradialis & Forearms", "Isolation")
            "hammer curl" in n -> Triple("Biceps", "Brachialis & Forearms", "Isolation")
            "curl" in n && "leg" !in n -> Triple("Biceps", "Biceps", "Isolation")
            "lateral raise" in n || "reverse pec" in n || "face pull" in n -> Triple("Shoulders", if ("reverse" in n || "face" in n) "Rear Delt" else "Lateral Delt", "Isolation")
            "shoulder press" in n || "overhead press" in n -> Triple("Shoulders", "Front & Side Delts", "Compound")
            "crunch" in n || "knee raise" in n || "plank" in n -> Triple("Abs", "Core & Abs", "Isolation")
            "squat" in n || "leg press" in n || "leg extension" in n -> Triple("Quads", "Quadriceps", if ("extension" in n) "Isolation" else "Compound")
            "deadlift" in n -> Triple("Hamstrings", "Hamstrings & Glutes", "Compound")
            "leg curl" in n -> Triple("Hamstrings", "Hamstrings", "Isolation")
            "calf" in n -> Triple("Calves", "Gastrocnemius", "Isolation")
            else -> Triple("Full Body", "General", "Compound")
        }
    }

    /**
     * Repairs mislabeled Chest-Supported Row muscle tags and auto-upgrades untouched
     * legacy starter splits (with Repeat or old Push/Pull/Legs phrasing).
     */
    suspend fun repairSplitAndExerciseTags() {
        exerciseDao.repairChestSupportedRowTags()
        splitDao.repairChestSupportedRowTags()
        workoutDao.repairChestSupportedRowTags()

        ensureGoalProfilesSeeded()
        ensureSplitSetsSeeded()

        val days = splitDao.getSplitDaysOnce()
        if (days.isEmpty()) {
            applySplitPreset(SplitPreset.DOUBLE_MUSCLE)
            return
        }
        val hasSessions = workoutDao.countAllSessions() > 0
        val looksLikeUntouchedOldStarter = !hasSessions && (
            days.any { it.name.contains("(Repeat)", ignoreCase = true) } ||
                (days.size == 3 &&
                    days[0].name.startsWith("Push (", ignoreCase = true) &&
                    days[1].name.startsWith("Pull (", ignoreCase = true) &&
                    days[2].name.startsWith("Legs (", ignoreCase = true))
            )
        if (looksLikeUntouchedOldStarter) {
            applySplitPreset(SplitPreset.DOUBLE_MUSCLE)
        }
    }

    /**
     * Seeds the canonical 6-Day Double Muscle Split if the user has zero split days.
     */
    suspend fun ensureStarterSplitIfEmpty() {
        if (splitDao.getSplitDaysOnce().isNotEmpty()) return
        applySplitPreset(SplitPreset.DOUBLE_MUSCLE)
    }

    suspend fun applySplitPreset(preset: SplitPreset) {
        when (preset) {
            SplitPreset.DOUBLE_MUSCLE -> applyDoubleMusclePreset()
            SplitPreset.FOUR_DAY -> {
                val text = """
                    Chest + Triceps: Flat Bench Press (3x8-10), Incline Dumbbell Press (3x10-12), Pec Deck (3x12-15), Triceps Rope Pushdown (3x10-12), Overhead Cable Triceps Extension (3x12)
                    Back + Biceps: Lat Pulldown (3x10-12), Seated Cable Row (3x10-12), Chest-Supported Row (3x10), Barbell Bicep Curl (3x10-12), Hammer Curl (3x12)
                    Legs: Barbell Squats (3x8-10), Leg Press (3x10-12), Romanian Deadlift (3x10), Leg Curls (3x12), Standing Calf Raises (3x15)
                    Shoulders: Shoulder Press (3x8-10), Dumbbell Lateral Raises (3x12-15), Reverse Pec Deck (3x12-15), Cable Crunches (3x15), Hanging Knee Raises (3x12)
                """.trimIndent()
                importSplitFromText(text)
            }
            SplitPreset.PPL -> {
                val text = """
                    Push (Chest / Delts / Triceps): Barbell Bench Press (3x8-10), Incline Dumbbell Press (3x10-12), Dumbbell Lateral Raise (3x12-15), Overhead Cable Triceps Extension (3x12)
                    Pull (Back / Rear Delts / Biceps): Pull-Up (3x6-10), Chest-Supported Row (3x10), Rope Face Pull (3x12-15), Incline Dumbbell Curl (3x10-12)
                    Legs (Quads / Hamstrings / Calves): Barbell Back Squat (3x8-10), Romanian Deadlift (3x10), Leg Extension Machine (3x12-15), Standing Calf Raise (3x15)
                """.trimIndent()
                importSplitFromText(text)
            }
        }
    }

    private suspend fun applyDoubleMusclePreset() {
        val daysWithExercises = DOUBLE_MUSCLE_SCHEDULE.mapIndexed { dayIndex, daySpec ->
            val resolvedExercises = daySpec.exercises.mapIndexed { exIndex, exSpec ->
                val resolved = resolveDoubleMuscleExercise(exSpec)
                SplitExerciseEntity(
                    splitDayId = 0,
                    exerciseId = resolved.id,
                    exerciseName = exSpec.name,
                    muscleGroup = exSpec.muscleGroup,
                    muscleHead = exSpec.muscleHead,
                    sortOrder = exIndex,
                    targetSets = exSpec.sets,
                    repMin = exSpec.repMin,
                    repMax = exSpec.repMax,
                    restSeconds = exSpec.restSeconds,
                    secondaryMusclesCsv = exSpec.secondaryMuscles,
                    equipment = exSpec.equipment
                )
            }
            SplitDayEntity(
                name = daySpec.dayTitle,
                dayOrder = dayIndex,
                targetMusclesCsv = daySpec.targetMusclesCsv,
                notes = daySpec.notes,
                isRestDay = daySpec.isRestDay
            ) to resolvedExercises
        }
        splitDao.replaceEntireSplit(daysWithExercises)
    }

    private suspend fun resolveDoubleMuscleExercise(spec: DoubleMuscleExerciseSpec): ExerciseEntity {
        for (alias in spec.lookupAliases) {
            val match = exerciseDao.findFirstByName(alias)
            if (match != null && match.muscleGroup.equals(spec.muscleGroup, ignoreCase = true)) {
                return match
            }
        }
        val canonicalId = "dm_${spec.slug}"
        val existing = exerciseDao.getById(canonicalId)
        if (existing != null) return existing
        val created = ExerciseEntity(
            id = canonicalId,
            name = spec.name,
            muscleGroup = spec.muscleGroup,
            muscleHead = spec.muscleHead,
            secondaryMuscles = spec.secondaryMuscles,
            equipment = spec.equipment,
            level = "Intermediate",
            mechanic = spec.mechanic,
            instructions = spec.instructions,
            isCustom = 0
        )
        exerciseDao.insertAll(listOf(created))
        return created
    }

    suspend fun ensureSportExercisesSeeded() {
        exerciseDao.insertAll(SPORT_EXERCISES)
        exerciseDao.repairChestSupportedRowTags()
    }

    fun recommendedForSport(
        sport: SportDiscipline,
        allExercises: List<ExerciseEntity>
    ): List<ExerciseEntity> {
        if (sport == SportDiscipline.NONE) return emptyList()
        val ids = when (sport) {
            SportDiscipline.NONE -> emptyList()
            SportDiscipline.FOOTBALL -> listOf("sport_nordic_curl", "sport_copenhagen_plank", "sport_sled_sprint", "sport_box_jump", "sport_bulgarian_split")
            SportDiscipline.BASKETBALL -> listOf("sport_box_jump", "sport_bulgarian_split", "sport_lateral_bound", "sport_nordic_curl", "sport_tibialis_raise")
            SportDiscipline.RUNNING -> listOf("sport_single_leg_calf", "sport_tibialis_raise", "sport_bulgarian_split", "sport_nordic_curl", "sport_copenhagen_plank")
            SportDiscipline.CRICKET -> listOf("sport_medball_slam", "sport_external_rotation", "sport_lateral_bound", "sport_bulgarian_split", "sport_scapular_pushup")
            SportDiscipline.COMBAT -> listOf("sport_medball_slam", "sport_sled_sprint", "sport_neck_bridge", "sport_towel_pullup", "sport_box_jump")
            SportDiscipline.SWIMMING -> listOf("sport_scapular_pushup", "sport_external_rotation", "sport_straight_arm_pulldown", "sport_hollow_hold", "sport_towel_pullup")
            SportDiscipline.CYCLING -> listOf("sport_bulgarian_split", "sport_nordic_curl", "sport_single_leg_calf", "sport_hollow_hold", "sport_copenhagen_plank")
        }
        val byId = allExercises.associateBy { it.id }
        val direct = ids.mapNotNull { byId[it] }
        return direct.ifEmpty { SPORT_EXERCISES.filter { it.id in ids } }
    }

    companion object {
        const val COMPOUND_REST_SECONDS = 150
        const val ISOLATION_REST_SECONDS = 75
        const val AUTO_FINISH_WORKOUT_MINUTES = 150
        const val AUTO_FINISH_WORKOUT_MS = AUTO_FINISH_WORKOUT_MINUTES * 60_000L

        private data class DoubleMuscleExerciseSpec(
            val slug: String,
            val name: String,
            val sets: Int,
            val repMin: Int,
            val repMax: Int,
            val muscleGroup: String,
            val muscleHead: String,
            val secondaryMuscles: String,
            val equipment: String,
            val mechanic: String,
            val instructions: String,
            val lookupAliases: List<String> = emptyList()
        ) {
            val restSeconds: Int
                get() = if (mechanic.equals("Compound", ignoreCase = true)) {
                    COMPOUND_REST_SECONDS
                } else {
                    ISOLATION_REST_SECONDS
                }
        }

        private data class DoubleMuscleDaySpec(
            val dayTitle: String,
            val targetMusclesCsv: String,
            val exercises: List<DoubleMuscleExerciseSpec>,
            val isRestDay: Boolean = false,
            val notes: String = ""
        )

        private val DOUBLE_MUSCLE_SCHEDULE = listOf(
            DoubleMuscleDaySpec(
                dayTitle = "Monday: Chest + Triceps",
                targetMusclesCsv = "Chest, Triceps",
                exercises = listOf(
                    DoubleMuscleExerciseSpec(
                        slug = "flat_bench_press",
                        name = "Flat Bench Press",
                        sets = 3, repMin = 8, repMax = 10,
                        muscleGroup = "Chest", muscleHead = "Mid Chest",
                        secondaryMuscles = "Anterior Delts, Triceps",
                        equipment = "Barbell", mechanic = "Compound",
                        instructions = "Set shoulder blades down and back, lower bar smoothly to mid-chest, and drive explosively with 1–3 reps in reserve.",
                        lookupAliases = listOf("Barbell Bench Press", "Flat Bench Press")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "incline_dumbbell_press",
                        name = "Incline Dumbbell Press",
                        sets = 3, repMin = 10, repMax = 12,
                        muscleGroup = "Chest", muscleHead = "Upper Chest",
                        secondaryMuscles = "Anterior Delts, Triceps",
                        equipment = "Dumbbell", mechanic = "Compound",
                        instructions = "Use a 30-degree bench angle, lower dumbbells deep with elbows tucked ~45 degrees, and press cleanly.",
                        lookupAliases = listOf("Incline Dumbbell Press")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "pec_deck",
                        name = "Pec Deck",
                        sets = 3, repMin = 12, repMax = 15,
                        muscleGroup = "Chest", muscleHead = "Inner & Mid Chest",
                        secondaryMuscles = "Anterior Delts",
                        equipment = "Machine", mechanic = "Isolation",
                        instructions = "Keep shoulders pinned to the pad and sweep elbows inward through a full controlled chest contraction.",
                        lookupAliases = listOf("Pec Deck", "Chest Fly Machine")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "triceps_rope_pushdown",
                        name = "Triceps Rope Pushdown",
                        sets = 3, repMin = 10, repMax = 12,
                        muscleGroup = "Triceps", muscleHead = "Lateral Head",
                        secondaryMuscles = "Medial Head",
                        equipment = "Cable", mechanic = "Isolation",
                        instructions = "Pin elbows at your sides, extend fully while spreading the rope ends apart at the bottom.",
                        lookupAliases = listOf("Rope Triceps Pushdown", "Triceps Rope Pushdown", "Triceps Pushdown")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "overhead_cable_triceps_extension",
                        name = "Overhead Cable Triceps Extension",
                        sets = 3, repMin = 12, repMax = 12,
                        muscleGroup = "Triceps", muscleHead = "Long Head",
                        secondaryMuscles = "Lateral Head",
                        equipment = "Cable", mechanic = "Isolation",
                        instructions = "Stretch the triceps long head deeply behind your head and extend cleanly without flaring elbows.",
                        lookupAliases = listOf("Overhead Cable Triceps Extension", "Overhead Triceps")
                    )
                )
            ),
            DoubleMuscleDaySpec(
                dayTitle = "Tuesday: Back + Biceps",
                targetMusclesCsv = "Back, Biceps",
                exercises = listOf(
                    DoubleMuscleExerciseSpec(
                        slug = "lat_pulldown",
                        name = "Lat Pulldown",
                        sets = 3, repMin = 10, repMax = 12,
                        muscleGroup = "Back", muscleHead = "Lats",
                        secondaryMuscles = "Biceps, Mid-back",
                        equipment = "Cable", mechanic = "Compound",
                        instructions = "Depress shoulder blades first and pull the bar to your upper chest with controlled tempo.",
                        lookupAliases = listOf("Lat Pulldown", "Wide-Grip Lat Pulldown")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "seated_cable_row",
                        name = "Seated Cable Row",
                        sets = 3, repMin = 10, repMax = 12,
                        muscleGroup = "Back", muscleHead = "Mid-back",
                        secondaryMuscles = "Lats, Biceps, Rear Delts",
                        equipment = "Cable", mechanic = "Compound",
                        instructions = "Keep torso tall, allow full scapular stretch forward, and drive elbows past your ribs.",
                        lookupAliases = listOf("Seated Cable Row", "Cable Row")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "chest_supported_row",
                        name = "Chest-Supported Row",
                        sets = 3, repMin = 10, repMax = 10,
                        muscleGroup = "Back", muscleHead = "Mid-back",
                        secondaryMuscles = "Lats, Rear Delts, Biceps",
                        equipment = "Machine", mechanic = "Compound",
                        instructions = "Anchor chest firmly to the pad to remove momentum and squeeze mid-back through full range.",
                        lookupAliases = listOf("Chest-Supported Row", "Chest-Supported")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "barbell_bicep_curl",
                        name = "Barbell Bicep Curl",
                        sets = 3, repMin = 10, repMax = 12,
                        muscleGroup = "Biceps", muscleHead = "Short & Long Head",
                        secondaryMuscles = "Brachialis, Forearms",
                        equipment = "Barbell", mechanic = "Isolation",
                        instructions = "Keep elbows anchored near your ribs and curl smoothly without swinging your lower back.",
                        lookupAliases = listOf("Barbell Bicep Curl", "Barbell Curl")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "hammer_curl",
                        name = "Hammer Curl",
                        sets = 3, repMin = 12, repMax = 12,
                        muscleGroup = "Biceps", muscleHead = "Brachialis & Forearms",
                        secondaryMuscles = "Brachioradialis",
                        equipment = "Dumbbell", mechanic = "Isolation",
                        instructions = "Maintain a neutral palms-facing grip to build upper-arm thickness and forearm density.",
                        lookupAliases = listOf("Dumbbell Hammer Curl", "Hammer Curl")
                    )
                )
            ),
            DoubleMuscleDaySpec(
                dayTitle = "Wednesday: Shoulders + Abs",
                targetMusclesCsv = "Shoulders, Abs",
                exercises = listOf(
                    DoubleMuscleExerciseSpec(
                        slug = "shoulder_press",
                        name = "Shoulder Press",
                        sets = 3, repMin = 8, repMax = 10,
                        muscleGroup = "Shoulders", muscleHead = "Front & Side Delts",
                        secondaryMuscles = "Triceps, Upper Traps",
                        equipment = "Dumbbell / Barbell", mechanic = "Compound",
                        instructions = "Brace core and glutes, press overhead in a straight vertical path without excessive lumbar arch.",
                        lookupAliases = listOf("Barbell Overhead Press", "Dumbbell Shoulder Press", "Shoulder Press")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "dumbbell_lateral_raises",
                        name = "Dumbbell Lateral Raises",
                        sets = 3, repMin = 12, repMax = 15,
                        muscleGroup = "Shoulders", muscleHead = "Lateral Delt",
                        secondaryMuscles = "Upper Traps",
                        equipment = "Dumbbell", mechanic = "Isolation",
                        instructions = "Lead with elbows slightly forward in the scapular plane and lower slowly with zero swinging.",
                        lookupAliases = listOf("Dumbbell Lateral Raise", "Lateral Raise")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "reverse_pec_deck",
                        name = "Reverse Pec Deck",
                        sets = 3, repMin = 12, repMax = 15,
                        muscleGroup = "Shoulders", muscleHead = "Rear Delt",
                        secondaryMuscles = "Mid-back, Rhomboids",
                        equipment = "Machine", mechanic = "Isolation",
                        instructions = "Sweep arms outward with soft elbows, targeting the posterior delts without shrugging.",
                        lookupAliases = listOf("Reverse Pec Deck", "Rear Delt Fly Machine")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "cable_crunches",
                        name = "Cable Crunches",
                        sets = 3, repMin = 15, repMax = 15,
                        muscleGroup = "Abs", muscleHead = "Upper & Mid Abs",
                        secondaryMuscles = "Obliques",
                        equipment = "Cable", mechanic = "Isolation",
                        instructions = "Keep hips stationary and flex the thoracic spine downward toward your pelvis using your abs.",
                        lookupAliases = listOf("Cable Crunch", "Cable Crunches")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "hanging_knee_raises",
                        name = "Hanging Knee Raises",
                        sets = 3, repMin = 12, repMax = 12,
                        muscleGroup = "Abs", muscleHead = "Lower Abs",
                        secondaryMuscles = "Hip Flexors, Forearms",
                        equipment = "Pull-Up Bar", mechanic = "Isolation",
                        instructions = "Curl your pelvis upward toward your ribcage at the top and lower with control to eliminate swing.",
                        lookupAliases = listOf("Hanging Knee Raise", "Hanging Knee Raises")
                    )
                )
            ),
            DoubleMuscleDaySpec(
                dayTitle = "Thursday: Chest + Triceps",
                targetMusclesCsv = "Chest, Triceps",
                exercises = listOf(
                    DoubleMuscleExerciseSpec(
                        slug = "incline_bench_press",
                        name = "Incline Bench Press",
                        sets = 3, repMin = 8, repMax = 10,
                        muscleGroup = "Chest", muscleHead = "Upper Chest",
                        secondaryMuscles = "Anterior Delts, Triceps",
                        equipment = "Barbell", mechanic = "Compound",
                        instructions = "Lower bar with control to the upper sternum and press smoothly along a steady bar path.",
                        lookupAliases = listOf("Incline Barbell Bench Press", "Incline Bench Press")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "machine_chest_press",
                        name = "Machine Chest Press",
                        sets = 3, repMin = 10, repMax = 12,
                        muscleGroup = "Chest", muscleHead = "Mid Chest",
                        secondaryMuscles = "Triceps, Anterior Delts",
                        equipment = "Machine", mechanic = "Compound",
                        instructions = "Align handles with mid-chest and push safely close to technical failure without losing scapular position.",
                        lookupAliases = listOf("Machine Chest Press", "Chest Press Machine")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "pec_deck_fly",
                        name = "Pec Deck Fly",
                        sets = 3, repMin = 12, repMax = 15,
                        muscleGroup = "Chest", muscleHead = "Inner & Mid Chest",
                        secondaryMuscles = "Anterior Delts",
                        equipment = "Machine", mechanic = "Isolation",
                        instructions = "Focus on a deep horizontal chest stretch and controlled 1-second squeeze at peak contraction.",
                        lookupAliases = listOf("Pec Deck Fly")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "skull_crushers",
                        name = "Skull Crushers",
                        sets = 3, repMin = 10, repMax = 12,
                        muscleGroup = "Triceps", muscleHead = "Long & Medial Head",
                        secondaryMuscles = "Lateral Head",
                        equipment = "EZ Bar / Barbell", mechanic = "Isolation",
                        instructions = "Angle upper arms slightly backward behind vertical for constant triceps tension on every rep.",
                        lookupAliases = listOf("Skull Crusher", "Skull Crushers", "Lying Triceps Extension")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "single_arm_cable_pushdown",
                        name = "Single-Arm Cable Pushdown",
                        sets = 3, repMin = 12, repMax = 12,
                        muscleGroup = "Triceps", muscleHead = "Lateral Head",
                        secondaryMuscles = "Medial Head",
                        equipment = "Cable", mechanic = "Isolation",
                        instructions = "Work one arm at a time with full elbow lockout to even out triceps strength and development.",
                        lookupAliases = listOf("Single-Arm Cable Pushdown", "One-Arm Cable Pushdown")
                    )
                )
            ),
            DoubleMuscleDaySpec(
                dayTitle = "Friday: Back + Biceps",
                targetMusclesCsv = "Back, Biceps",
                exercises = listOf(
                    DoubleMuscleExerciseSpec(
                        slug = "pull_ups",
                        name = "Pull-ups",
                        sets = 3, repMin = 6, repMax = 10,
                        muscleGroup = "Back", muscleHead = "Lats",
                        secondaryMuscles = "Biceps, Mid-back, Core",
                        equipment = "Pull-Up Bar", mechanic = "Compound",
                        instructions = "Start from a full dead-hang shoulder stretch, drive elbows down toward your hips, and clear the bar.",
                        lookupAliases = listOf("Pull-Up", "Pull-ups")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "t_bar_row",
                        name = "T-Bar Row",
                        sets = 3, repMin = 8, repMax = 12,
                        muscleGroup = "Back", muscleHead = "Mid-back",
                        secondaryMuscles = "Lats, Rear Delts, Biceps",
                        equipment = "T-Bar / Barbell", mechanic = "Compound",
                        instructions = "Hinge firmly with a flat back and pull through the elbows for dense upper- and mid-back thickness.",
                        lookupAliases = listOf("T-Bar Row")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "straight_arm_pulldown",
                        name = "Straight-Arm Pulldown",
                        sets = 3, repMin = 12, repMax = 15,
                        muscleGroup = "Back", muscleHead = "Lower Lats",
                        secondaryMuscles = "Teres Major, Triceps Long Head",
                        equipment = "Cable", mechanic = "Isolation",
                        instructions = "Keep elbows softly locked and sweep the bar down to your thighs using pure lat contraction.",
                        lookupAliases = listOf("Straight-Arm Lat Pulldown", "Straight-Arm Pulldown")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "incline_dumbbell_curl",
                        name = "Incline Dumbbell Curl",
                        sets = 3, repMin = 10, repMax = 12,
                        muscleGroup = "Biceps", muscleHead = "Long Head",
                        secondaryMuscles = "Short Head, Forearms",
                        equipment = "Dumbbell", mechanic = "Isolation",
                        instructions = "Let arms hang behind your torso on a 45-degree incline bench for maximum long-head stretch.",
                        lookupAliases = listOf("Incline Dumbbell Curl")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "reverse_curl",
                        name = "Reverse Curl",
                        sets = 3, repMin = 12, repMax = 12,
                        muscleGroup = "Biceps", muscleHead = "Brachioradialis & Forearms",
                        secondaryMuscles = "Brachialis",
                        equipment = "Barbell / EZ Bar", mechanic = "Isolation",
                        instructions = "Use an overhand pronated grip to build outer-arm brachialis and forearm thickness.",
                        lookupAliases = listOf("Reverse Barbell Curl", "Reverse Curl")
                    )
                )
            ),
            DoubleMuscleDaySpec(
                dayTitle = "Saturday: Legs",
                targetMusclesCsv = "Quads, Hamstrings, Calves",
                exercises = listOf(
                    DoubleMuscleExerciseSpec(
                        slug = "barbell_squats",
                        name = "Barbell Squats",
                        sets = 3, repMin = 8, repMax = 10,
                        muscleGroup = "Quads", muscleHead = "Quads & Glutes",
                        secondaryMuscles = "Adductors, Core, Spinal Erectors",
                        equipment = "Barbell", mechanic = "Compound",
                        instructions = "Brace 360 degrees, descend smoothly to parallel or deeper, and drive evenly through mid-foot.",
                        lookupAliases = listOf("Barbell Back Squat", "Barbell Squat")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "leg_press",
                        name = "Leg Press",
                        sets = 3, repMin = 10, repMax = 12,
                        muscleGroup = "Quads", muscleHead = "Quads & Glutes",
                        secondaryMuscles = "Adductors, Hamstrings",
                        equipment = "Machine", mechanic = "Compound",
                        instructions = "Keep lower back and pelvis glued to the seat pad and descend through full knee flexion.",
                        lookupAliases = listOf("Leg Press", "45-Degree Leg Press")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "romanian_deadlift",
                        name = "Romanian Deadlift",
                        sets = 3, repMin = 10, repMax = 10,
                        muscleGroup = "Hamstrings", muscleHead = "Hamstrings & Glutes",
                        secondaryMuscles = "Spinal Erectors, Forearms",
                        equipment = "Barbell", mechanic = "Compound",
                        instructions = "Push hips straight back while keeping the barbell shaved close to legs until hamstrings are fully loaded.",
                        lookupAliases = listOf("Romanian Deadlift")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "leg_curls",
                        name = "Leg Curls",
                        sets = 3, repMin = 12, repMax = 12,
                        muscleGroup = "Hamstrings", muscleHead = "Hamstrings",
                        secondaryMuscles = "Calves",
                        equipment = "Machine", mechanic = "Isolation",
                        instructions = "Pin hips to the pad, curl heels smoothly, and control a 2–3 second eccentric.",
                        lookupAliases = listOf("Seated Leg Curl", "Lying Leg Curl", "Leg Curl")
                    ),
                    DoubleMuscleExerciseSpec(
                        slug = "standing_calf_raises",
                        name = "Standing Calf Raises",
                        sets = 3, repMin = 15, repMax = 15,
                        muscleGroup = "Calves", muscleHead = "Gastrocnemius",
                        secondaryMuscles = "Soleus",
                        equipment = "Machine", mechanic = "Isolation",
                        instructions = "Pause 1 second in the deep bottom stretch on every rep before driving high onto the big toe ball.",
                        lookupAliases = listOf("Standing Calf Raise", "Standing Calf Raises")
                    )
                )
            ),
            DoubleMuscleDaySpec(
                dayTitle = "Sunday: Rest",
                targetMusclesCsv = "Recovery",
                exercises = emptyList(),
                isRestDay = true,
                notes = "Light walking, mobility and stretching, recovery and proper sleep"
            )
        )

        private val SPORT_EXERCISES = listOf(
            ExerciseEntity(
                id = "sport_nordic_curl",
                name = "Nordic Hamstring Curl",
                muscleGroup = "Hamstrings",
                muscleHead = "Proximal & Distal Hamstrings",
                secondaryMuscles = "Glutes, Calves",
                equipment = "Bodyweight",
                level = "Advanced",
                mechanic = "Isolation",
                instructions = "Lower slowly under eccentric tension to bullet-proof sprint hamstrings."
            ),
            ExerciseEntity(
                id = "sport_copenhagen_plank",
                name = "Copenhagen Adductor Plank",
                muscleGroup = "Glutes",
                muscleHead = "Hip Adductors & Core",
                secondaryMuscles = "Abs, Obliques",
                equipment = "Bench",
                level = "Intermediate",
                mechanic = "Isolation",
                instructions = "Stabilize pelvis with top leg on bench to prevent groin strains."
            ),
            ExerciseEntity(
                id = "sport_sled_sprint",
                name = "Resisted Sled / Drive Sprint",
                muscleGroup = "Quads",
                muscleHead = "Acceleration Drive",
                secondaryMuscles = "Glutes, Calves",
                equipment = "Sled / Track",
                level = "Intermediate",
                mechanic = "Compound",
                instructions = "Drive knees forward at 45-degree lean for explosive first-step acceleration."
            ),
            ExerciseEntity(
                id = "sport_box_jump",
                name = "Plyometric Box Jump",
                muscleGroup = "Quads",
                muscleHead = "Fast-Twitch Power",
                secondaryMuscles = "Glutes, Calves",
                equipment = "Plyo Box",
                level = "Intermediate",
                mechanic = "Compound",
                instructions = "Explode vertically with arm swing and land softly in athletic quarter-squat."
            ),
            ExerciseEntity(
                id = "sport_bulgarian_split",
                name = "Bulgarian Split Squat",
                muscleGroup = "Quads",
                muscleHead = "Unilateral Balance",
                secondaryMuscles = "Glutes, Hamstrings",
                equipment = "Dumbbell",
                level = "Intermediate",
                mechanic = "Compound",
                instructions = "Build single-leg strength, knee tracking, and field deceleration stability."
            ),
            ExerciseEntity(
                id = "sport_lateral_bound",
                name = "Lateral Skater Bound",
                muscleGroup = "Glutes",
                muscleHead = "Gluteus Medius / Lateral",
                secondaryMuscles = "Quads, Calves",
                equipment = "Bodyweight",
                level = "Intermediate",
                mechanic = "Compound",
                instructions = "Bound side to side and stick each single-leg landing cleanly."
            ),
            ExerciseEntity(
                id = "sport_single_leg_calf",
                name = "Single-Leg Pogos & Calf Raise",
                muscleGroup = "Calves",
                muscleHead = "Achilles & Soleus",
                secondaryMuscles = "Gastrocnemius",
                equipment = "Step / Plate",
                level = "Beginner",
                mechanic = "Isolation",
                instructions = "Develop tendon stiffness and ground-contact elasticity for running."
            ),
            ExerciseEntity(
                id = "sport_tibialis_raise",
                name = "Tibialis Wall Raise",
                muscleGroup = "Calves",
                muscleHead = "Anterior Tibialis",
                secondaryMuscles = "Ankle Stabilizers",
                equipment = "Bodyweight",
                level = "Beginner",
                mechanic = "Isolation",
                instructions = "Pull toes upward against wall lean to protect knees and shins."
            ),
            ExerciseEntity(
                id = "sport_medball_slam",
                name = "Rotational Med Ball Slam",
                muscleGroup = "Core",
                muscleHead = "Rotational Obliques",
                secondaryMuscles = "Shoulders, Lats",
                equipment = "Medicine Ball",
                level = "Intermediate",
                mechanic = "Compound",
                instructions = "Generate hip-to-shoulder torque and slam explosively for striking or throwing."
            ),
            ExerciseEntity(
                id = "sport_external_rotation",
                name = "Cable External Rotation",
                muscleGroup = "Shoulders",
                muscleHead = "Rotator Cuff / Rear Delt",
                secondaryMuscles = "Scapular Stabilizers",
                equipment = "Cable",
                level = "Beginner",
                mechanic = "Isolation",
                instructions = "Keep elbow pinned at 90 degrees and rotate outward for throwing/overhead longevity."
            ),
            ExerciseEntity(
                id = "sport_scapular_pushup",
                name = "Scapular Serratus Push-Up",
                muscleGroup = "Shoulders",
                muscleHead = "Serratus & Scapula",
                secondaryMuscles = "Chest, Core",
                equipment = "Bodyweight",
                level = "Beginner",
                mechanic = "Isolation",
                instructions = "Protract and retract shoulder blades smoothly with straight elbows."
            ),
            ExerciseEntity(
                id = "sport_straight_arm_pulldown",
                name = "Straight-Arm Lat Pulldown",
                muscleGroup = "Back",
                muscleHead = "Lower Lats",
                secondaryMuscles = "Core, Triceps Long Head",
                equipment = "Cable",
                level = "Beginner",
                mechanic = "Isolation",
                instructions = "Sweep straight arms downward to mimic swim pull and build lat endurance."
            ),
            ExerciseEntity(
                id = "sport_hollow_hold",
                name = "Streamline Hollow Body Hold",
                muscleGroup = "Core",
                muscleHead = "Deep Transverse Abdominis",
                secondaryMuscles = "Hip Flexors",
                equipment = "Bodyweight",
                level = "Intermediate",
                mechanic = "Isolation",
                instructions = "Press lower back into floor and brace arms overhead in sleek streamline."
            ),
            ExerciseEntity(
                id = "sport_towel_pullup",
                name = "Towel / Fat-Grip Pull-Up",
                muscleGroup = "Back",
                muscleHead = "Lats & Crush Grip",
                secondaryMuscles = "Biceps, Forearms",
                equipment = "Pull-Up Bar",
                level = "Advanced",
                mechanic = "Compound",
                instructions = "Build relentless pulling strength and grappling grip endurance."
            ),
            ExerciseEntity(
                id = "sport_neck_bridge",
                name = "Isometric Neck Harness / Hold",
                muscleGroup = "Back",
                muscleHead = "Upper Traps & Neck",
                secondaryMuscles = "Cervical Stabilizers",
                equipment = "Plate / Band",
                level = "Intermediate",
                mechanic = "Isolation",
                instructions = "Controlled multi-angle neck resistance for combat and contact resilience."
            )
        )
    }
}
