package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.KinetixDatabase
import com.example.data.local.entity.CycleLogEntity
import com.example.data.local.entity.ProgressPhotoEntity
import com.example.data.remote.OpenFoodFactsClient
import com.example.data.repository.NutritionRepository
import com.example.data.repository.StepRepository
import com.example.data.repository.WorkoutRepository
import com.example.domain.calculator.CycleCalculator
import com.example.domain.calculator.CyclePhase
import com.example.domain.calculator.MacroCalculator
import com.example.domain.calculator.TrainingTuningCalculator
import com.example.data.local.entity.UserProfileEntity
import com.example.domain.model.ActivityLevel
import com.example.domain.model.MealSlot
import com.example.domain.model.NutritionGoal
import com.example.domain.model.SetType
import com.example.domain.model.Sex
import com.example.domain.model.SplitPreset
import com.example.domain.model.SportDiscipline
import com.example.domain.model.TrainingGoal
import com.example.domain.model.WeightUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    private lateinit var db: KinetixDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.databaseBuilder(
            context,
            KinetixDatabase::class.java,
            "test_kinetix_${System.nanoTime()}.db"
        )
            .createFromAsset("databases/kinetix.db")
            .addMigrations(
                KinetixDatabase.MIGRATION_1_2,
                KinetixDatabase.MIGRATION_2_3,
                KinetixDatabase.MIGRATION_3_4,
                KinetixDatabase.MIGRATION_4_5
            )
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Kinetix", appName)
    }

    @Test
    fun `prepopulated room asset opens cleanly and filters by muscle head`() = runTest {
        val count = db.exerciseDao().countAll()
        assertTrue("Expected >= 60 pre-populated exercises, got $count", count >= 60)

        val upperChest = db.exerciseDao()
            .observeFiltered(muscleGroup = "Chest", muscleHead = "Upper Chest", query = "")
            .first()
        assertTrue(upperChest.isNotEmpty())
        assertTrue(upperChest.all { it.muscleHead == "Upper Chest" })
    }

    @Test
    fun `step repository accumulates across hardware counter reboot reset`() = runTest {
        val repo = StepRepository(db.stepDao())

        val day = 20500L
        repo.recordHardwareCounter(10_000L, epochDay = day)
        val afterWalk = repo.recordHardwareCounter(12_400L, epochDay = day)
        assertEquals(2_400L, afterWalk.stepsToday)

        // Simulate device reboot: hardware step counter resets to 350
        val afterReboot = repo.recordHardwareCounter(350L, epochDay = day)
        assertEquals(2_750L, afterReboot.stepsToday)
    }

    @Test
    fun `nutrition repository logs and edits direct total macros`() = runTest {
        val repo = NutritionRepository(
            nutritionDao = db.nutritionDao(),
            userProfileDao = db.userProfileDao(),
            offClient = OpenFoodFactsClient()
        )
        val day = 20501L
        repo.addCustomMealTotalAndLog(
            name = "Paneer Bowl",
            totalKcal = 665.0,
            totalProteinG = 42.0,
            totalCarbsG = 40.0,
            totalFatG = 23.0,
            mealSlot = MealSlot.DINNER,
            epochDay = day
        )

        val initial = repo.observeTodayLogs(day).first()
        assertEquals(1, initial.size)
        assertEquals(665, initial.first().kcal)

        repo.updateFoodLog(
            initial.first().copy(foodName = "Paneer Rice Bowl", kcal = 720, proteinG = 45.0)
        )
        val updated = repo.observeTodayLogs(day).first()
        assertEquals("Paneer Rice Bowl", updated.first().foodName)
        assertEquals(720, updated.first().kcal)
        assertEquals(45.0, updated.first().proteinG, 0.01)
    }

    @Test
    fun `workout repository edits split day name and reorders exercises`() = runTest {
        val repo = WorkoutRepository(
            exerciseDao = db.exerciseDao(),
            splitDao = db.splitDao(),
            workoutDao = db.workoutDao()
        )
        repo.ensureStarterSplitIfEmpty()
        val days = repo.observeSplitDays().first()
        val firstDay = days.first()
        repo.updateSplitDay(firstDay.id, "Heavy Upper Push", "Chest, Front Delts")

        val updatedDay = repo.observeSplitDays().first().first { it.id == firstDay.id }
        assertEquals("Heavy Upper Push", updatedDay.name)

        val exercises = db.splitDao().getExercisesForDay(firstDay.id)
        assertTrue(exercises.size >= 2)
        val secondId = exercises[1].id
        repo.moveSplitExercise(firstDay.id, secondId, moveUp = true)
        val reordered = db.splitDao().getExercisesForDay(firstDay.id)
        assertEquals(secondId, reordered[0].id)
    }

    @Test
    fun `cycle calculator and progress photo dao persist cleanly`() = runTest {
        val todayDay = 20510L
        db.cycleDao().upsertCycleLog(
            CycleLogEntity(
                startDateEpochDay = todayDay - 2L,
                flowIntensity = "Medium",
                symptomsCsv = "Fatigue",
                notes = ""
            )
        )
        val logs = db.cycleDao().observeCycleLogs().first()
        val summary = CycleCalculator.summarize(logs, cycleLengthDays = 28, periodLengthDays = 5, todayEpochDay = todayDay)
        assertNotNull(summary)
        assertEquals(3, summary!!.cycleDay)
        assertEquals(CyclePhase.MENSTRUAL, summary.phase)

        val photoId = db.progressPhotoDao().insertPhoto(
            ProgressPhotoEntity(
                weekLabel = "Week 1",
                dateEpochDay = todayDay,
                filePath = "/tmp/w1.jpg",
                weightKgSnapshot = 68.5,
                notes = "Baseline",
                createdAtEpochMs = 1_000L
            )
        )
        val photos = db.progressPhotoDao().observeAllPhotos().first()
        assertEquals(1, photos.size)
        assertEquals(photoId, photos.first().id)
    }

    @Test
    fun `progress and cycle repository saves cropped profile avatar bitmap`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = com.example.data.repository.ProgressAndCycleRepository(
            appContext = context,
            userProfileDao = db.userProfileDao(),
            progressPhotoDao = db.progressPhotoDao(),
            cycleDao = db.cycleDao()
        )
        val bmp = android.graphics.Bitmap.createBitmap(128, 128, android.graphics.Bitmap.Config.ARGB_8888)
        val savedPath = repo.saveProfileAvatarBitmap(bmp).getOrThrow()
        assertTrue(java.io.File(savedPath).exists())
        val profile = db.userProfileDao().getProfile()
        assertNotNull(profile)
        assertEquals(savedPath, profile!!.profilePhotoPath)
    }

    @Test
    fun `custom food save-only persists with auto-kcal fallback and supports deletion`() = runTest {
        val repo = NutritionRepository(
            nutritionDao = db.nutritionDao(),
            userProfileDao = db.userProfileDao(),
            offClient = OpenFoodFactsClient()
        )
        val day = 20515L
        val saved = repo.saveCustomMealTotal(
            name = "Oat Shake",
            totalKcal = 0.0,
            totalProteinG = 42.0,
            totalCarbsG = 40.0,
            totalFatG = 23.0,
            mealSlot = MealSlot.BREAKFAST,
            alsoLog = false,
            epochDay = day
        )

        // 42*4 + 40*4 + 23*9 = 168 + 160 + 207 = 535 kcal
        assertEquals(535.0, saved.kcalPer100g, 0.01)
        val customFoods = repo.observeCustomFoods().first()
        assertTrue(customFoods.any { it.barcodeOrKey == saved.barcodeOrKey && it.name == "Oat Shake" })
        // Save Only should not add to today's intake log
        assertTrue(repo.observeTodayLogs(day).first().isEmpty())

        repo.deleteCustomFood(saved.barcodeOrKey)
        assertTrue(repo.observeCustomFoods().first().none { it.barcodeOrKey == saved.barcodeOrKey })
    }

    @Test
    fun `six day double muscle split preset populates exact schedule prescriptions and auto-upgrades untouched splits`() = runTest {
        val repo = WorkoutRepository(
            exerciseDao = db.exerciseDao(),
            splitDao = db.splitDao(),
            workoutDao = db.workoutDao()
        )
        // Simulate untouched legacy Push/Pull/Legs starter split before upgrade
        repo.importSplitFromText(
            """
            Push (Chest / Delts / Triceps): Barbell Bench Press
            Pull (Back / Rear Delts / Biceps): Pull-Up
            Legs (Quads / Hamstrings / Calves): Barbell Back Squat
            """.trimIndent()
        )
        repo.repairSplitAndExerciseTags()

        val days = repo.observeSplitDays().first()
        assertEquals(7, days.size)
        assertEquals("Monday: Chest + Triceps", days[0].name)
        assertEquals("Tuesday: Back + Biceps", days[1].name)
        assertEquals("Wednesday: Shoulders + Abs", days[2].name)
        assertEquals("Thursday: Chest + Triceps", days[3].name)
        assertEquals("Friday: Back + Biceps", days[4].name)
        assertEquals("Saturday: Legs", days[5].name)
        assertEquals("Sunday: Rest", days[6].name)

        // Mon-Sat each have 5 exact exercises, Sunday Rest has 0 exercises
        for (i in 0..5) {
            val exList = db.splitDao().getExercisesForDay(days[i].id)
            assertEquals("Expected 5 exercises on ${days[i].name}", 5, exList.size)
            assertTrue(
                "Zero exercises should fall back to Full Body",
                exList.none { it.muscleGroup == "Full Body" || it.muscleHead == "General" }
            )
        }
        assertTrue(db.splitDao().getExercisesForDay(days[6].id).isEmpty())
        assertTrue(days[6].isRestDay)
        assertTrue(days[6].notes.contains("Light walking"))

        // Verify per-exercise reps & Compound (150s) vs Isolation (75s) rest times
        val monday = db.splitDao().getExercisesForDay(days[0].id)
        assertEquals("Flat Bench Press", monday[0].exerciseName)
        assertEquals(3, monday[0].targetSets)
        assertEquals(8, monday[0].repMin)
        assertEquals(10, monday[0].repMax)
        assertEquals(WorkoutRepository.COMPOUND_REST_SECONDS, monday[0].restSeconds)

        assertEquals("Pec Deck", monday[2].exerciseName)
        assertEquals(12, monday[2].repMin)
        assertEquals(15, monday[2].repMax)
        assertEquals(WorkoutRepository.ISOLATION_REST_SECONDS, monday[2].restSeconds)

        val tuesday = db.splitDao().getExercisesForDay(days[1].id)
        val row = tuesday.first { it.exerciseName == "Chest-Supported Row" }
        assertEquals("Back", row.muscleGroup)
        assertEquals("Mid-back", row.muscleHead)
        assertEquals(10, row.repMin)
        assertEquals(10, row.repMax)
        assertEquals(WorkoutRepository.COMPOUND_REST_SECONDS, row.restSeconds)

        val wednesday = db.splitDao().getExercisesForDay(days[2].id)
        assertEquals("Shoulder Press", wednesday[0].exerciseName)
        assertEquals(WorkoutRepository.COMPOUND_REST_SECONDS, wednesday[0].restSeconds)
        assertEquals("Cable Crunches", wednesday[3].exerciseName)
        assertEquals(15, wednesday[3].repMin)
        assertEquals(15, wednesday[3].repMax)
        assertEquals(WorkoutRepository.ISOLATION_REST_SECONDS, wednesday[3].restSeconds)

        val saturday = db.splitDao().getExercisesForDay(days[5].id)
        assertEquals("Barbell Squats", saturday[0].exerciseName)
        assertEquals("Standing Calf Raises", saturday[4].exerciseName)
        assertEquals(15, saturday[4].repMax)
        assertEquals(WorkoutRepository.ISOLATION_REST_SECONDS, saturday[4].restSeconds)

        repo.addRestDay()
        val withRest = repo.observeSplitDays().first()
        assertEquals(8, withRest.size)
        assertEquals("Rest Day", withRest.last().name)
        assertTrue(withRest.last().isRestDay)

        repo.ensureSportExercisesSeeded()
        val allExercises = repo.observeAllExercises().first()
        val football = repo.recommendedForSport(SportDiscipline.FOOTBALL, allExercises)
        assertTrue(football.isNotEmpty())
        assertTrue(football.any { it.id == "sport_nordic_curl" })
    }

    @Test
    fun `body recomp goal aligns nutrition protein water steps and carbs`() {
        val targets = TrainingTuningCalculator.recommendedTargetsFor(TrainingGoal.BODY_RECOMP)
        assertEquals(NutritionGoal.RECOMP, targets.nutritionGoal)
        assertEquals(2.1, targets.proteinPerKg, 0.001)
        assertEquals(35.0, targets.waterMlPerKg, 0.001)
        assertEquals(9500, targets.stepGoal)

        val macros = MacroCalculator.calculate(
            age = 26,
            sex = Sex.MALE,
            heightCm = 178.0,
            weightKg = 75.0,
            activityLevel = ActivityLevel.MODERATE,
            nutritionGoal = targets.nutritionGoal,
            cutDeficitPct = 0.175,
            proteinPerKg = targets.proteinPerKg
        )
        assertTrue(kotlin.math.abs(macros.targetKcal - (macros.tdeeKcal * 0.97)) <= 2.0)
        assertTrue(macros.carbsG > 0)
        assertTrue(macros.proteinG >= 157)
    }

    @Test
    fun `split sets seed automatically and support inline add duplicate update and delete`() = runTest {
        val repo = WorkoutRepository(
            exerciseDao = db.exerciseDao(),
            splitDao = db.splitDao(),
            workoutDao = db.workoutDao()
        )
        repo.ensureStarterSplitIfEmpty()
        repo.ensureSplitSetsSeeded()

        val firstDay = repo.observeSplitDays().first().first()
        val firstEx = db.splitDao().getExercisesForDay(firstDay.id).first()
        val initialSets = repo.observeAllSplitSets().first().filter { it.splitExerciseId == firstEx.id }
        assertTrue("Expected seeded split_sets for ${firstEx.exerciseName}", initialSets.isNotEmpty())

        repo.addSplitSet(
            splitExerciseId = firstEx.id,
            setType = SetType.DROP.name,
            targetReps = 15,
            targetWeightKg = 50.0,
            targetRpe = 9.0,
            tempo = "3-1-1-0"
        )
        val afterAdd = repo.observeAllSplitSets().first().filter { it.splitExerciseId == firstEx.id }
        assertEquals(initialSets.size + 1, afterAdd.size)
        val addedSet = afterAdd.last()
        assertEquals(SetType.DROP.name, addedSet.setType)
        assertEquals(9.0, addedSet.targetRpe!!, 0.01)
        assertEquals("3-1-1-0", addedSet.tempo)

        repo.duplicateSplitSet(addedSet.id)
        val afterDup = repo.observeAllSplitSets().first().filter { it.splitExerciseId == firstEx.id }
        assertEquals(initialSets.size + 2, afterDup.size)

        repo.updateSplitSet(addedSet.copy(setType = SetType.FAILURE.name, targetReps = 12, done = true))
        val updated = repo.observeAllSplitSets().first().first { it.id == addedSet.id }
        assertEquals(SetType.FAILURE.name, updated.setType)
        assertEquals(12, updated.targetReps)
        assertTrue(updated.done)

        repo.deleteSplitSet(addedSet.id)
        assertTrue(repo.observeAllSplitSets().first().none { it.id == addedSet.id })
    }

    @Test
    fun `split days and exercises support reorder duplicate rest toggle replace move and superset`() = runTest {
        val repo = WorkoutRepository(
            exerciseDao = db.exerciseDao(),
            splitDao = db.splitDao(),
            workoutDao = db.workoutDao()
        )
        repo.applySplitPreset(SplitPreset.FOUR_DAY)
        repo.repairSplitAndExerciseTags() // FOUR_DAY preset should not be overwritten

        val days = repo.observeSplitDays().first()
        assertEquals(4, days.size)

        // Reorder days: swap day 0 and day 1
        repo.reorderSplitDays(listOf(days[1].id, days[0].id, days[2].id, days[3].id))
        val reordered = repo.observeSplitDays().first()
        assertEquals(days[1].id, reordered[0].id)

        // Duplicate day & toggle rest day
        repo.duplicateSplitDay(reordered[0].id)
        val withDup = repo.observeSplitDays().first()
        assertEquals(5, withDup.size)
        assertTrue(withDup.last().name.contains("Copy"))

        val targetDay = withDup.last()
        repo.toggleSplitDayRest(targetDay.id)
        assertTrue(repo.observeSplitDays().first().first { it.id == targetDay.id }.isRestDay)

        // Exercise duplicate, replace, move, superset link/unlink
        val d0 = reordered[0]
        val d1 = reordered[1]
        val exList0 = db.splitDao().getExercisesForDay(d0.id)
        assertTrue(exList0.size >= 2)

        repo.linkSuperset(exList0[0].id, exList0[1].id)
        val linked = db.splitDao().getExercisesForDay(d0.id)
        assertNotNull(linked[0].supersetGroupId)
        assertEquals(linked[0].supersetGroupId, linked[1].supersetGroupId)

        repo.unlinkSuperset(linked[0].id)
        val unlinked = db.splitDao().getExercisesForDay(d0.id)
        assertNull(unlinked[0].supersetGroupId)
        assertNull(unlinked[1].supersetGroupId)

        val altEx = repo.observeAllExercises().first().last()
        repo.replaceSplitExercise(unlinked[0].id, altEx)
        assertEquals(altEx.name, db.splitDao().getExercisesForDay(d0.id).first { it.id == unlinked[0].id }.exerciseName)

        repo.moveSplitExerciseToDay(unlinked[0].id, d1.id)
        assertTrue(db.splitDao().getExercisesForDay(d1.id).any { it.id == unlinked[0].id })
    }

    @Test
    fun `custom exercise creation and non destructive built in override work cleanly`() = runTest {
        val repo = WorkoutRepository(
            exerciseDao = db.exerciseDao(),
            splitDao = db.splitDao(),
            workoutDao = db.workoutDao()
        )
        val custom = repo.createCustomExercise(
            name = "Single-Arm Landmine Press",
            muscleGroup = "Shoulders",
            muscleHead = "Front Delts",
            secondaryMuscles = "Upper Chest, Triceps",
            equipment = "Barbell",
            mechanic = "Compound",
            instructions = "Brace core and drive diagonally."
        )
        assertEquals(1, custom.isCustom)
        assertTrue(repo.observeAllExercises().first().any { it.id == custom.id })

        val builtIn = repo.observeAllExercises().first().first { it.isCustom == 0 }
        val origName = builtIn.name
        repo.saveExerciseOverride(
            exerciseId = builtIn.id,
            name = "$origName (Paused)",
            muscleGroup = builtIn.muscleGroup,
            muscleHead = builtIn.muscleHead,
            secondaryMuscles = builtIn.secondaryMuscles,
            equipment = builtIn.equipment,
            mechanic = builtIn.mechanic,
            instructions = "2-second pause at the bottom.",
            defaultRestSeconds = 120
        )
        val overridden = repo.observeAllExercises().first().first { it.id == builtIn.id }
        assertEquals("$origName (Paused)", overridden.name)
        assertEquals("2-second pause at the bottom.", overridden.instructions)

        repo.resetExerciseOverride(builtIn.id)
        val reverted = repo.observeAllExercises().first().first { it.id == builtIn.id }
        assertEquals(origName, reverted.name)
    }

    @Test
    fun `goal profile switch diff preserves days and updates exercise prescriptions`() = runTest {
        val repo = WorkoutRepository(
            exerciseDao = db.exerciseDao(),
            splitDao = db.splitDao(),
            workoutDao = db.workoutDao()
        )
        repo.ensureGoalProfilesSeeded()
        repo.ensureStarterSplitIfEmpty()

        val profiles = repo.observeGoalProfiles().first()
        val strength = profiles.first { it.goalKey == TrainingGoal.STRENGTH.name }
        repo.saveGoalProfile(strength.copy(defaultSets = 5, repMin = 3, repMax = 5, restSeconds = 210))

        val (targetProfile, diffs) = repo.computeGoalSwitchDiff(TrainingGoal.STRENGTH.name)
        assertEquals(5, targetProfile.defaultSets)
        assertTrue(diffs.isNotEmpty())

        val dayCountBefore = repo.observeSplitDays().first().size
        repo.applyGoalProfileToSplit(TrainingGoal.STRENGTH.name)
        assertEquals(dayCountBefore, repo.observeSplitDays().first().size)

        val firstDay = repo.observeSplitDays().first().first { !it.isRestDay }
        val updatedEx = db.splitDao().getExercisesForDay(firstDay.id).first()
        assertEquals(5, updatedEx.targetSets)
        assertEquals(3, updatedEx.repMin)
        assertEquals(5, updatedEx.repMax)
        assertEquals(210, updatedEx.restSeconds)
    }

    @Test
    fun `weight unit converts kg and lb accurately and profile v5 settings persist`() = runTest {
        assertEquals(132.5, WeightUnit.LB.toDisplay(60.0), 0.01)
        assertEquals(60.0, WeightUnit.KG.toDisplay(60.0), 0.01)
        assertEquals(60.0, WeightUnit.LB.toKg(132.277), 0.1)
        assertFalse(WeightUnit.KG == WeightUnit.LB)

        db.userProfileDao().upsertProfile(
            UserProfileEntity(
                displayName = "Alex",
                weightUnit = WeightUnit.LB.name,
                defaultRestSeconds = 120,
                hapticsEnabled = 0,
                reduceMotionEnabled = 1,
                customKcalTarget = 2450,
                customProteinTargetG = 190
            )
        )
        val saved = db.userProfileDao().getProfile()!!
        assertEquals("LB", saved.weightUnit)
        assertEquals(120, saved.defaultRestSeconds)
        assertEquals(0, saved.hapticsEnabled)
        assertEquals(1, saved.reduceMotionEnabled)
        assertEquals(2450, saved.customKcalTarget)
        assertEquals(190, saved.customProteinTargetG)
    }
}
