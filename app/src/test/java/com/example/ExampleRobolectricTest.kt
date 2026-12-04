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
                KinetixDatabase.MIGRATION_4_5,
                KinetixDatabase.MIGRATION_5_6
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

    @Test
    fun `steps widget ring renderer stays within RemoteViews memory bounds and snapshot computes metrics`() = runTest {
        val ringZero = com.example.steps.widget.StepsWidgetRingRenderer.renderRingBitmap(
            progress = 0f,
            baseColorArgb = android.graphics.Color.parseColor("#30D158"),
            sizePx = 180
        )
        val ringOver = com.example.steps.widget.StepsWidgetRingRenderer.renderRingBitmap(
            progress = 1.35f,
            baseColorArgb = android.graphics.Color.parseColor("#30D158"),
            sizePx = 999 // coerced <= 240px for RemoteViews binder safety
        )
        assertEquals(180, ringZero.width)
        assertEquals(180, ringZero.height)
        assertEquals(240, ringOver.width)
        assertEquals(240, ringOver.height)
        assertTrue(ringOver.allocationByteCount <= 240 * 240 * 4)

        val today = java.time.LocalDate.now().toEpochDay()
        db.stepDao().upsertStepRecord(
            com.example.data.local.entity.StepRecordEntity(
                dateEpochDay = today,
                stepsToday = 6_500L,
                lastHardwareCounter = 12_500L,
                hardwareOffset = 6_000L,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
        val recent = db.stepDao().getRecentStepsOnce()
        assertEquals(1, recent.size)
        assertEquals(6_500L, recent.first().stepsToday)

        val snapshot = com.example.steps.widget.StepsWidgetSnapshot(
            stepsToday = 6_500L,
            stepGoal = 10_000,
            ringColor = com.example.ui.theme.AppleRingColor.EMERALD,
            hasActivityPermission = true,
            isSensorAvailable = true,
            recentDays = emptyList(),
            updatedLabel = "10:15"
        )
        assertEquals(65, snapshot.percentComplete)
        assertEquals(3_500L, snapshot.remainingSteps)
        assertEquals(4.94, snapshot.distanceKm, 0.01)
        assertEquals(260, snapshot.activeKcal)
    }

    @Test
    fun `sleep schedule formatting and water repository schedule sync work cleanly`() = runTest {
        assertEquals("7:00 AM", com.example.ui.components.formatTime12h(7 * 60))
        assertEquals("11:00 PM", com.example.ui.components.formatTime12h(23 * 60))
        assertEquals("8:30 PM", com.example.ui.components.formatTime12h(com.example.ui.components.hydrationCutoffMinutes(23 * 60)))
        assertEquals("8h", com.example.ui.components.formatSleepDuration(7 * 60, 23 * 60))
        assertEquals("7h 30m", com.example.ui.components.formatSleepDuration(7 * 60 + 30, 0))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val waterRepo = com.example.data.repository.WaterRepository(
            waterDao = db.waterDao(),
            userProfileDao = db.userProfileDao(),
            alarmScheduler = com.example.water.WaterAlarmScheduler(context)
        )
        db.userProfileDao().upsertProfile(UserProfileEntity(wakeTimeMinutes = 7 * 60, bedTimeMinutes = 23 * 60))
        waterRepo.onFirstAppOpenToday()

        waterRepo.setSleepSchedule(wakeMinutes = 8 * 60 + 15, bedMinutes = 22 * 60 + 45)
        val today = java.time.LocalDate.now().toEpochDay()
        val state = waterRepo.getScheduleStateOnce(today)!!
        assertEquals(8 * 60 + 15, state.wakeMinutes)
        assertEquals(22 * 60 + 45, state.bedMinutes)

        // Updating profile from Settings and rescheduling with useProfileTimes=true propagates immediately
        val updatedProfile = db.userProfileDao().getProfile()!!.copy(wakeTimeMinutes = 6 * 60 + 30, bedTimeMinutes = 22 * 60)
        db.userProfileDao().upsertProfile(updatedProfile)
        waterRepo.rescheduleFromCurrentState(useProfileTimes = true)
        val synced = waterRepo.getScheduleStateOnce(today)!!
        assertEquals(6 * 60 + 30, synced.wakeMinutes)
        assertEquals(22 * 60, synced.bedMinutes)
    }

    @Test
    fun `default indian meals seed cleanly and search offline without overwriting usage history`() = runTest {
        val repo = NutritionRepository(
            nutritionDao = db.nutritionDao(),
            userProfileDao = db.userProfileDao(),
            offClient = OpenFoodFactsClient()
        )
        repo.ensureDefaultIndianFoodsSeeded()

        val allCached = repo.observeCachedFoods("").first()
        assertTrue("Expected at least 20 Indian staples, got ${allCached.size}", allCached.size >= 20)

        val rotiMatches = repo.observeCachedFoods("roti").first()
        assertTrue(rotiMatches.any { it.name.contains("Roti", ignoreCase = true) })
        val dalMatches = repo.observeCachedFoods("dal").first()
        assertTrue(dalMatches.any { it.name.contains("Dal", ignoreCase = true) })

        val roti = rotiMatches.first()
        repo.logFood(roti, grams = 80.0, mealSlot = MealSlot.DINNER, epochDay = 20520L)
        val loggedTimestamp = repo.observeCachedFoods("roti").first().first { it.barcodeOrKey == roti.barcodeOrKey }.lastUsedAtEpochMs
        assertTrue(loggedTimestamp > 0L)

        // Re-running seed should keep lastUsedAtEpochMs intact
        repo.ensureDefaultIndianFoodsSeeded()
        val afterReseed = repo.observeCachedFoods("roti").first().first { it.barcodeOrKey == roti.barcodeOrKey }.lastUsedAtEpochMs
        assertEquals(loggedTimestamp, afterReseed)
    }

    @Test
    fun `exercise rest timer override persists down to 5s across split and built-in overrides`() = runTest {
        val repo = WorkoutRepository(
            exerciseDao = db.exerciseDao(),
            splitDao = db.splitDao(),
            workoutDao = db.workoutDao()
        )
        repo.ensureStarterSplitIfEmpty()
        val firstDay = repo.observeSplitDays().first().first { !it.isRestDay }
        val firstEx = db.splitDao().getExercisesForDay(firstDay.id).first()

        // Reduce rest timer (e.g. down to 10s) and verify persistence in both split_exercises and exercise_overrides
        repo.updateExerciseSessionDefaults(
            exerciseId = firstEx.exerciseId,
            splitExerciseId = firstEx.id,
            targetSets = 4,
            repMin = 8,
            repMax = 10,
            restSeconds = 10,
            notes = "Fast pace"
        )
        val updatedSplitEx = db.splitDao().getSplitExerciseById(firstEx.id)!!
        assertEquals(10, updatedSplitEx.restSeconds)
        assertEquals(4, updatedSplitEx.targetSets)
        assertEquals("Fast pace", updatedSplitEx.notes)

        val override = db.exerciseDao().getOverrideById(firstEx.exerciseId)
        assertNotNull(override)
        assertEquals(10, override!!.defaultRestSeconds)
    }

    @Test
    fun `steps reminder notifies only when enabled and goal is incomplete`() {
        val today = 20530L
        assertTrue(
            com.example.steps.StepsReminderScheduler.shouldNotifyForSteps(
                enabled = true,
                stepsToday = 4_200L,
                stepGoal = 9_000,
                lastNotifiedDay = -1L,
                todayEpochDay = today
            )
        )
        assertFalse(
            com.example.steps.StepsReminderScheduler.shouldNotifyForSteps(
                enabled = true,
                stepsToday = 9_000L,
                stepGoal = 9_000,
                lastNotifiedDay = -1L,
                todayEpochDay = today
            )
        )
        assertFalse(
            com.example.steps.StepsReminderScheduler.shouldNotifyForSteps(
                enabled = false,
                stepsToday = 2_000L,
                stepGoal = 9_000,
                lastNotifiedDay = -1L,
                todayEpochDay = today
            )
        )
        assertFalse(
            com.example.steps.StepsReminderScheduler.shouldNotifyForSteps(
                enabled = true,
                stepsToday = 2_000L,
                stepGoal = 9_000,
                lastNotifiedDay = today,
                todayEpochDay = today
            )
        )

        val zone = java.time.ZoneId.of("UTC")
        val now = java.time.ZonedDateTime.of(2026, 6, 1, 18, 0, 0, 0, zone).toInstant().toEpochMilli()
        val sameDayTrigger = com.example.steps.StepsReminderScheduler.computeNextTriggerEpochMs(
            minutesOfDay = 20 * 60 + 30,
            nowMs = now,
            zoneId = zone
        )
        val expectedSameDay = java.time.ZonedDateTime.of(2026, 6, 1, 20, 30, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expectedSameDay, sameDayTrigger)

        val laterNow = java.time.ZonedDateTime.of(2026, 6, 1, 21, 0, 0, 0, zone).toInstant().toEpochMilli()
        val nextDayTrigger = com.example.steps.StepsReminderScheduler.computeNextTriggerEpochMs(
            minutesOfDay = 20 * 60 + 30,
            nowMs = laterNow,
            zoneId = zone
        )
        val expectedNextDay = java.time.ZonedDateTime.of(2026, 6, 2, 20, 30, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expectedNextDay, nextDayTrigger)
    }

    @Test
    fun `water widget snapshot computes drank, remaining, encouragement, and logs interactively`() = runTest {
        val emptySnapshot = com.example.water.widget.WaterWidgetSnapshot(
            consumedMl = 0,
            targetMl = 2_400,
            ringColor = com.example.ui.theme.AppleRingColor.CYAN,
            nextReminderEpochMs = null,
            nextReminderAmountMl = 0,
            updatedLabel = "08:00"
        )
        assertEquals(0, emptySnapshot.percentComplete)
        assertEquals(2_400, emptySnapshot.remainingMl)
        assertTrue(emptySnapshot.encouragementMessage().contains("first glass", ignoreCase = true))

        val midSnapshot = emptySnapshot.copy(consumedMl = 1_300)
        assertEquals(54, midSnapshot.percentComplete)
        assertEquals(1_100, midSnapshot.remainingMl)
        assertTrue(midSnapshot.encouragementMessage().contains("Halfway", ignoreCase = true))

        val doneSnapshot = emptySnapshot.copy(consumedMl = 2_500)
        assertEquals(104, doneSnapshot.percentComplete)
        assertEquals(0, doneSnapshot.remainingMl)
        assertTrue(doneSnapshot.encouragementMessage().contains("goal hit", ignoreCase = true))

        val waterRing = com.example.steps.widget.StepsWidgetRingRenderer.renderRingBitmap(
            progress = midSnapshot.progress,
            baseColorArgb = android.graphics.Color.parseColor("#1EEAEF"),
            sizePx = 180
        )
        assertEquals(180, waterRing.width)
        assertEquals(180, waterRing.height)

        val context = ApplicationProvider.getApplicationContext<Context>()
        var callbackInvoked = false
        val waterRepo = com.example.data.repository.WaterRepository(
            waterDao = db.waterDao(),
            userProfileDao = db.userProfileDao(),
            alarmScheduler = com.example.water.WaterAlarmScheduler(context),
            onWaterChanged = { callbackInvoked = true }
        )
        waterRepo.logWater(250, source = "widget")
        waterRepo.logWater(500, source = "widget")
        val today = java.time.LocalDate.now().toEpochDay()
        val total = db.waterDao().getTotalWaterForDayOnce(today)
        assertEquals(750, total)
        assertTrue(callbackInvoked)
    }

    @Test
    fun `widget data loaders emit reactive updates and water repository triggers sync on all mutations`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var changeCount = 0
        val waterRepo = com.example.data.repository.WaterRepository(
            waterDao = db.waterDao(),
            userProfileDao = db.userProfileDao(),
            alarmScheduler = com.example.water.WaterAlarmScheduler(context),
            onWaterChanged = { changeCount++ }
        )

        waterRepo.logWater(250, source = "app_quick_tap")
        assertEquals(1, changeCount)

        val today = java.time.LocalDate.now().toEpochDay()
        val logs = db.waterDao().observeWaterLogsForDay(today).first()
        assertEquals(1, logs.size)

        waterRepo.snoozeMinutes(15, 250)
        assertEquals(2, changeCount)

        waterRepo.rescheduleFromCurrentState()
        assertEquals(3, changeCount)

        waterRepo.deleteWaterLog(logs.first().id)
        assertEquals(4, changeCount)

        // Verify reactive widget snapshot loaders reflect Room writes via AppContainer
        val container = com.example.di.AppContainer.get(context)
        val initialWater = com.example.water.widget.WaterWidgetDataLoader
            .observeSnapshot(context, today)
            .first()
        container.database.waterDao().insertWaterLog(
            com.example.data.local.entity.WaterLogEntity(
                dateEpochDay = today,
                amountMl = 300,
                loggedAtEpochMs = System.currentTimeMillis(),
                source = "test"
            )
        )
        val updatedWater = com.example.water.widget.WaterWidgetDataLoader
            .observeSnapshot(context, today)
            .first()
        assertEquals(initialWater.consumedMl + 300, updatedWater.consumedMl)

        val stepsTarget = 11_000
        val currentProfile = container.userProfileRepository.getProfileOnce()
        container.database.userProfileDao().upsertProfile(currentProfile.copy(stepGoal = stepsTarget))
        val updatedSteps = com.example.steps.widget.StepsWidgetDataLoader
            .observeSnapshot(context, today)
            .first()
        assertEquals(stepsTarget, updatedSteps.stepGoal)
    }

    @Test
    fun `diet optimizer imports logged everyday diet, adjusts portions first, respects locks and dietary rule, and applies to today`() = runTest {
        val repo = NutritionRepository(
            nutritionDao = db.nutritionDao(),
            userProfileDao = db.userProfileDao(),
            offClient = OpenFoodFactsClient()
        )
        repo.ensureDefaultIndianFoodsSeeded()

        val day = 20540L
        val roti = repo.observeCachedFoods("Whole Wheat Roti").first().first()
        val dal = repo.observeCachedFoods("Toor Dal").first().first()
        val eggs = repo.observeCachedFoods("Boiled Whole Eggs").first().first()

        // Log user's everyday baseline: 4 rotis (160g), 2 bowls dal (300g), 5 eggs (250g), 1 whey shake (custom total)
        repo.logFood(roti, grams = 160.0, mealSlot = MealSlot.LUNCH, epochDay = day)
        repo.logFood(dal, grams = 300.0, mealSlot = MealSlot.LUNCH, epochDay = day)
        repo.logFood(eggs, grams = 250.0, mealSlot = MealSlot.BREAKFAST, epochDay = day)
        repo.addCustomMealTotalAndLog(
            name = "Whey Protein Shake",
            totalKcal = 130.0,
            totalProteinG = 25.0,
            totalCarbsG = 3.0,
            totalFatG = 1.5,
            mealSlot = MealSlot.SNACK,
            epochDay = day
        )

        val importedCount = repo.importEverydayDietFromDay(day)
        assertEquals(4, importedCount)

        val template = repo.observeEverydayDietItems().first()
        assertEquals(4, template.size)
        // Eggs + vegetarian items (no meat) -> Eggetarian inferred automatically
        assertEquals(
            com.example.domain.calculator.ResolvedDietaryMode.EGGETARIAN,
            com.example.domain.calculator.DietOptimizerEngine.inferDietaryMode(template)
        )

        // Lock Dal item so optimizer keeps it untouched
        val dalItem = template.first { it.foodName.contains("Toor Dal") }
        repo.toggleEverydayDietItemLock(dalItem.id)
        val lockedTemplate = repo.observeEverydayDietItems().first()
        assertTrue(lockedTemplate.first { it.id == dalItem.id }.isLocked)

        // Optimize for a cut/high-protein target (1600 kcal, 140g protein)
        val cutTargets = com.example.domain.model.MacroTargets(
            bmrKcal = 1750,
            tdeeKcal = 2400,
            targetKcal = 1600,
            proteinG = 140,
            fatG = 45,
            carbsG = 158
        )
        val plan = com.example.domain.calculator.DietOptimizerEngine.optimize(
            items = lockedTemplate,
            targets = cutTargets,
            preferenceOverride = com.example.domain.calculator.DietaryPreferenceOverride.AUTO
        )
        assertNotNull(plan)
        val dalAdj = plan!!.adjustments.first { it.itemId == dalItem.id }
        assertEquals(dalItem.grams, dalAdj.optimizedGrams, 0.01)

        // Override dietary preference to VEG and verify no egg/chicken swaps appear
        repo.setDietaryPreference(com.example.domain.calculator.DietaryPreferenceOverride.VEG)
        assertEquals(
            com.example.domain.calculator.DietaryPreferenceOverride.VEG,
            repo.observeDietaryPreference().first()
        )
        val vegPlan = com.example.domain.calculator.DietOptimizerEngine.optimize(
            items = lockedTemplate,
            targets = cutTargets,
            preferenceOverride = com.example.domain.calculator.DietaryPreferenceOverride.VEG
        )!!
        assertTrue(
            vegPlan.smartSwaps.all {
                com.example.domain.calculator.ResolvedDietaryMode.VEG in it.allowedModes
            }
        )

        // Apply optimized plan to Today (replacing old Today logs)
        val logsToApply = plan.buildLogsToApply(
            acceptedSwapIds = plan.smartSwaps.take(1).map { it.id }.toSet(),
            epochDay = day
        )
        repo.applyOptimizedDietToToday(
            logs = logsToApply,
            replaceExistingToday = true,
            epochDay = day
        )
        val updatedToday = repo.observeTodayLogs(day).first()
        assertEquals(logsToApply.size, updatedToday.size)
    }

    @Test
    fun `calorie burn calculator estimates step and workout burns, net calories, and 7-day trend accurately`() {
        // 1. Step burn: 0 steps -> 0 kcal, scales with steps, bodyweight, and height
        assertEquals(0, com.example.domain.calculator.CalorieBurnCalculator.calculateStepBurnKcal(0L, 76.0, 178.0, Sex.MALE))
        val burn5k = com.example.domain.calculator.CalorieBurnCalculator.calculateStepBurnKcal(5_000L, 76.0, 178.0, Sex.MALE)
        val burn10k = com.example.domain.calculator.CalorieBurnCalculator.calculateStepBurnKcal(10_000L, 76.0, 178.0, Sex.MALE)
        val burn10kHeavy = com.example.domain.calculator.CalorieBurnCalculator.calculateStepBurnKcal(10_000L, 95.0, 178.0, Sex.MALE)
        val burn10kTall = com.example.domain.calculator.CalorieBurnCalculator.calculateStepBurnKcal(10_000L, 76.0, 192.0, Sex.MALE)
        assertTrue(burn5k in 120..220)
        assertTrue(burn10k > burn5k * 1.8)
        assertTrue(burn10kHeavy > burn10k)
        assertTrue(burn10kTall > burn10k)

        // 2. Workout burn: 0 at start, rises with duration, sets, compound intensity, and bodyweight
        val startMs = 1_780_000_000_000L
        val activeSession = com.example.data.local.entity.WorkoutSessionEntity(
            id = 10L,
            splitDayId = 1L,
            splitDayName = "Legs",
            startedAtEpochMs = startMs,
            completedAtEpochMs = null,
            isActive = 1,
            trainingGoalSnapshot = "HYPERTROPHY"
        )
        val zeroBurn = com.example.domain.calculator.CalorieBurnCalculator.calculateWorkoutBurn(
            session = activeSession,
            sets = emptyList(),
            weightKg = 76.0,
            nowEpochMs = startMs
        )
        assertEquals(0, zeroBurn.totalKcal)
        assertEquals(0, zeroBurn.durationMinutes)

        val legSets = (1..12).map { idx ->
            com.example.data.local.entity.WorkoutSetEntity(
                id = idx.toLong(),
                sessionId = 10L,
                exerciseId = "barbell_squat",
                exerciseName = "Barbell Squat",
                muscleGroup = "Legs",
                muscleHead = "Quads",
                setNumber = idx,
                weightKg = 100.0,
                reps = 8,
                isHardSet = idx > 2,
                isWarmup = idx <= 2,
                completedAtEpochMs = startMs + idx * 180_000L,
                setType = if (idx <= 2) "WARMUP" else "WORKING",
                targetRpe = if (idx <= 2) null else 8.5
            )
        }
        val armSets = (1..6).map { idx ->
            com.example.data.local.entity.WorkoutSetEntity(
                id = (100 + idx).toLong(),
                sessionId = 11L,
                exerciseId = "bicep_curl",
                exerciseName = "Bicep Curl",
                muscleGroup = "Arms",
                muscleHead = "Biceps",
                setNumber = idx,
                weightKg = 14.0,
                reps = 12,
                isHardSet = true,
                isWarmup = false,
                completedAtEpochMs = startMs + idx * 120_000L,
                setType = "WORKING",
                targetRpe = 7.0
            )
        }
        val leg45MinBurn = com.example.domain.calculator.CalorieBurnCalculator.calculateWorkoutBurn(
            session = activeSession,
            sets = legSets,
            weightKg = 76.0,
            nowEpochMs = startMs + 45 * 60_000L
        )
        val arm45MinBurn = com.example.domain.calculator.CalorieBurnCalculator.calculateWorkoutBurn(
            session = activeSession.copy(id = 11L, splitDayName = "Arms"),
            sets = armSets,
            weightKg = 76.0,
            nowEpochMs = startMs + 45 * 60_000L
        )
        val legHeavyBurn = com.example.domain.calculator.CalorieBurnCalculator.calculateWorkoutBurn(
            session = activeSession,
            sets = legSets,
            weightKg = 92.0,
            nowEpochMs = startMs + 45 * 60_000L
        )
        assertEquals(45, leg45MinBurn.durationMinutes)
        assertEquals(10, leg45MinBurn.hardSetsCount)
        assertTrue(leg45MinBurn.totalKcal > arm45MinBurn.totalKcal)
        assertTrue(legHeavyBurn.totalKcal > leg45MinBurn.totalKcal)

        // 3. Daily balance: combines workout + step burn, leaves MacroCalculator food target untouched
        val zone = java.time.ZoneId.systemDefault()
        val today = java.time.LocalDate.of(2026, 6, 15).toEpochDay()
        val noonTodayMs = java.time.LocalDate.of(2026, 6, 15).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val completedSession = com.example.data.local.entity.WorkoutSessionEntity(
            id = 20L,
            splitDayId = 2L,
            splitDayName = "Push",
            startedAtEpochMs = noonTodayMs - 50 * 60_000L,
            completedAtEpochMs = noonTodayMs,
            isActive = 0,
            trainingGoalSnapshot = "HYPERTROPHY"
        )
        val completedSets = armSets.map { it.copy(sessionId = 20L, muscleGroup = "Chest", weightKg = 80.0) }
        val completedBurn = com.example.domain.calculator.CalorieBurnCalculator.calculateWorkoutBurn(
            session = completedSession,
            sets = completedSets,
            weightKg = 76.0,
            nowEpochMs = noonTodayMs
        )

        val foodTargetBefore = MacroCalculator.calculate(27, Sex.MALE, 178.0, 76.0, ActivityLevel.MODERATE, NutritionGoal.MAINTAIN)
        val balance = com.example.domain.calculator.CalorieBurnCalculator.summarizeDailyEnergyBalance(
            epochDay = today,
            consumedKcal = 2100,
            stepsToday = 8_500L,
            weightKg = 76.0,
            heightCm = 178.0,
            sex = Sex.MALE,
            completedSessions = listOf(completedSession),
            historySetsBySession = mapOf(20L to completedSets),
            activeSession = null,
            activeSets = emptyList(),
            nowEpochMs = noonTodayMs,
            zoneId = zone
        )
        val expectedStepBurn = com.example.domain.calculator.CalorieBurnCalculator.calculateStepBurnKcal(8_500L, 76.0, 178.0, Sex.MALE)
        assertEquals(completedBurn.totalKcal, balance.workoutBurnKcal)
        assertEquals(expectedStepBurn, balance.stepBurnKcal)
        assertEquals(completedBurn.totalKcal + expectedStepBurn, balance.totalActiveBurnKcal)
        assertEquals(2100 - balance.totalActiveBurnKcal, balance.netKcal)
        // Food target calculation remains independent of burn
        val foodTargetAfter = MacroCalculator.calculate(27, Sex.MALE, 178.0, 76.0, ActivityLevel.MODERATE, NutritionGoal.MAINTAIN)
        assertEquals(foodTargetBefore.targetKcal, foodTargetAfter.targetKcal)

        // 4. 7-day trend series contains 7 entries with today's burn matching daily balance
        val series = com.example.domain.calculator.CalorieBurnCalculator.buildRecentDailyBurnSeries(
            todayEpochDay = today,
            days = 7,
            recentSteps = listOf(
                com.example.data.local.entity.StepRecordEntity(
                    dateEpochDay = today,
                    stepsToday = 8_500L,
                    lastHardwareCounter = 8_500L,
                    hardwareOffset = 0L,
                    updatedAtEpochMs = noonTodayMs
                ),
                com.example.data.local.entity.StepRecordEntity(
                    dateEpochDay = today - 1L,
                    stepsToday = 6_000L,
                    lastHardwareCounter = 6_000L,
                    hardwareOffset = 0L,
                    updatedAtEpochMs = noonTodayMs - 86_400_000L
                )
            ),
            weightKg = 76.0,
            heightCm = 178.0,
            sex = Sex.MALE,
            completedSessions = listOf(completedSession),
            historySetsBySession = mapOf(20L to completedSets),
            activeSession = null,
            activeSets = emptyList(),
            nowEpochMs = noonTodayMs,
            zoneId = zone
        )
        assertEquals(7, series.size)
        assertEquals(balance.totalActiveBurnKcal, series.last().totalBurnKcal)
        assertTrue(series[5].stepBurnKcal > 0)
    }

    @Test
    fun `meal calculator engine sums ingredients, parses AI JSON, repeats yesterday meals, and imports day with add or replace`() = runTest {
        val repo = NutritionRepository(
            nutritionDao = db.nutritionDao(),
            userProfileDao = db.userProfileDao(),
            offClient = OpenFoodFactsClient()
        )
        repo.ensureDefaultIndianFoodsSeeded()

        val roti = repo.observeCachedFoods("Whole Wheat Roti").first().first()
        val dal = repo.observeCachedFoods("Toor Dal").first().first()
        val eggs = repo.observeCachedFoods("Boiled Whole Eggs").first().first()

        // 1. MealCalculatorEngine multi-ingredient builder & step math
        val ingRoti = com.example.domain.calculator.MealCalculatorEngine.fromFoodCache(roti, servings = 2.0, id = "r1")
        val ingDal = com.example.domain.calculator.MealCalculatorEngine.fromFoodCache(dal, servings = 1.0, id = "d1")
        assertEquals(80.0, ingRoti.grams, 0.01)
        val steppedRotiG = com.example.domain.calculator.MealCalculatorEngine.stepGrams(ingRoti, deltaSteps = 1)
        assertEquals(100.0, steppedRotiG, 0.01)

        val builderSummary = com.example.domain.calculator.MealCalculatorEngine.summarize(listOf(ingRoti, ingDal))
        assertEquals(ingRoti.kcal + ingDal.kcal, builderSummary.totalKcal)
        assertEquals(ingRoti.proteinG + ingDal.proteinG, builderSummary.proteinG, 0.01)
        assertEquals(
            385,
            com.example.domain.calculator.MealCalculatorEngine.computeKcalFromMacros(30.0, 40.0, 11.67)
        )

        // 2. AI JSON estimator parser + calorie fallback when kcal is omitted
        val parsedAi = com.example.ai.FirebaseAiMealEstimatorClient.parseMealEstimateJson(
            """
            {
              "mealName": "Roti Dal Egg Plate",
              "totalKcal": 0,
              "proteinG": 30.0,
              "carbsG": 45.0,
              "fatG": 15.0,
              "notes": "Standard home serving",
              "ingredients": [
                {
                  "name": "Whole Wheat Roti",
                  "grams": 80,
                  "kcal": 208,
                  "proteinG": 7.2,
                  "carbsG": 40.0,
                  "fatG": 2.4
                }
              ]
            }
            """.trimIndent()
        )
        assertEquals("Roti Dal Egg Plate", parsedAi.mealName)
        assertEquals(435, parsedAi.totalKcal) // 30*4 + 45*4 + 15*9 = 435
        assertEquals(1, parsedAi.ingredients.size)
        assertEquals("Whole Wheat Roti", parsedAi.ingredients.first().name)

        // 3. Multi-day tracking & repeat yesterday into today without losing yesterday's history
        val today = java.time.LocalDate.now().toEpochDay()
        val yesterday = today - 1L
        val twoDaysAgo = today - 2L

        repo.logFood(roti, grams = 80.0, mealSlot = MealSlot.LUNCH, epochDay = yesterday)
        repo.logFood(dal, grams = 150.0, mealSlot = MealSlot.LUNCH, epochDay = yesterday)
        repo.logFood(eggs, grams = 150.0, mealSlot = MealSlot.BREAKFAST, epochDay = twoDaysAgo)

        val recentDays = repo.observeRecentLoggedDays(days = 7, todayEpochDay = today).first()
        assertEquals(2, recentDays.size)
        assertEquals(yesterday, recentDays[0].epochDay)
        assertEquals(2, recentDays[0].itemCount)
        assertEquals("Today", com.example.domain.calculator.MealCalculatorEngine.formatDayLabel(today, today))
        assertEquals("Yesterday", com.example.domain.calculator.MealCalculatorEngine.formatDayLabel(yesterday, today))

        val copiedCount = repo.repeatDayLogsToTargetDay(sourceEpochDay = yesterday, targetEpochDay = today)
        assertEquals(2, copiedCount)
        assertEquals(2, repo.observeTodayLogs(today).first().size)
        // Yesterday logs remain intact
        assertEquals(2, repo.observeTodayLogs(yesterday).first().size)

        // Copy single item from twoDaysAgo to today
        val twoDaysAgoLog = repo.observeTodayLogs(twoDaysAgo).first().first()
        repo.copySingleLogToDay(twoDaysAgoLog, targetEpochDay = today)
        assertEquals(3, repo.observeTodayLogs(today).first().size)

        // 4. Optimizer import by day: Replace vs Add (merges unlocked items, keeps locked items untouched)
        repo.importEverydayDietFromDay(twoDaysAgo, append = false)
        val afterReplace = repo.observeEverydayDietItems().first()
        assertEquals(1, afterReplace.size)
        repo.toggleEverydayDietItemLock(afterReplace.first().id)

        val addedCount = repo.importEverydayDietFromDay(yesterday, append = true)
        assertEquals(2, addedCount)
        val afterAppend = repo.observeEverydayDietItems().first()
        assertEquals(3, afterAppend.size)
        // Adding yesterday again sums unlocked Roti & Dal instead of duplicating, while keeping locked Eggs intact
        val rotiBeforeMerge = afterAppend.first { it.foodKey == roti.barcodeOrKey }
        repo.importEverydayDietFromDay(yesterday, append = true)
        val afterSecondMerge = repo.observeEverydayDietItems().first()
        assertEquals(3, afterSecondMerge.size)
        val rotiAfterMerge = afterSecondMerge.first { it.foodKey == roti.barcodeOrKey }
        assertEquals(rotiBeforeMerge.grams + 80.0, rotiAfterMerge.grams, 0.01)

        // 5. Add calculated multi-ingredient meal directly to Everyday Diet
        val calcAdded = repo.addCalculatedMealToEverydayDiet(
            name = "Evening Combo",
            totalKcal = builderSummary.totalKcal.toDouble(),
            totalProteinG = builderSummary.proteinG,
            totalCarbsG = builderSummary.carbsG,
            totalFatG = builderSummary.fatG,
            mealSlot = MealSlot.DINNER,
            ingredients = listOf(ingRoti, ingDal)
        )
        assertEquals(2, calcAdded)
        assertEquals(5, repo.observeEverydayDietItems().first().size)
    }

    @Test
    fun `ai meal planner and workout coach parse JSON cleanly and persist to nutrition and workout repositories`() = runTest {
        // 1. Meal Plan JSON parsing + slot & calorie normalization
        val mealPlan = com.example.ai.FirebaseAiMealPlannerClient.parseMealPlanJson(
            """
            {
              "planTitle": "High-Protein Veg Day",
              "rationale": "Matched to Moderate activity and Lean Cut target.",
              "totalKcal": 0,
              "totalProteinG": 0,
              "totalCarbsG": 0,
              "totalFatG": 0,
              "meals": [
                {
                  "name": "Paneer Besan Chilla",
                  "mealSlot": "BREAKFAST",
                  "servingSummary": "2 chillas + 100g low-fat paneer",
                  "kcal": 0,
                  "proteinG": 34.0,
                  "carbsG": 32.0,
                  "fatG": 14.0,
                  "ingredientsNote": "Besan, low-fat paneer, herbs"
                },
                {
                  "name": "Rajma Chawal & Curd",
                  "mealSlot": "LUNCH",
                  "servingSummary": "1 bowl rajma + 150g rice + 150g curd",
                  "kcal": 620,
                  "proteinG": 24.0,
                  "carbsG": 96.0,
                  "fatG": 12.0
                }
              ]
            }
            """.trimIndent()
        )
        assertEquals("High-Protein Veg Day", mealPlan.planTitle)
        assertEquals(2, mealPlan.meals.size)
        assertEquals(MealSlot.BREAKFAST, mealPlan.meals[0].mealSlot)
        assertEquals(390, mealPlan.meals[0].kcal) // 34*4 + 32*4 + 14*9 = 390
        assertEquals(1010, mealPlan.totalKcal)

        // 2. NutritionRepository AI meal actions (single diet add, full plan log to day, replace everyday diet)
        val nutritionRepo = NutritionRepository(
            nutritionDao = db.nutritionDao(),
            userProfileDao = db.userProfileDao(),
            offClient = OpenFoodFactsClient()
        )
        nutritionRepo.addSuggestedMealToEverydayDiet(mealPlan.meals.first())
        assertEquals(1, nutritionRepo.observeEverydayDietItems().first().size)

        val replacedCount = nutritionRepo.setTailoredMealPlanAsEverydayDiet(mealPlan.meals, replaceExisting = true)
        assertEquals(2, replacedCount)
        assertEquals(2, nutritionRepo.observeEverydayDietItems().first().size)

        val today = java.time.LocalDate.now().toEpochDay()
        val loggedCount = nutritionRepo.logTailoredMealPlanToDay(mealPlan.meals, epochDay = today)
        assertEquals(2, loggedCount)
        assertEquals(2, nutritionRepo.observeTodayLogs(today).first().size)

        // 3. Workout Coach JSON parsing + clamping
        val workoutSuggestion = com.example.ai.FirebaseAiWorkoutCoachClient.parseWorkoutSuggestionJson(
            """
            {
              "workoutTitle": "Upper Hypertrophy Balance",
              "activityAdaptationNote": "Balanced 4 movements calibrated for Moderate activity level.",
              "estimatedDurationMinutes": 50,
              "intensityGuidance": "RPE 8 · leave 2 reps in reserve",
              "focusTag": "Upper Body · Hypertrophy",
              "exercises": [
                {
                  "name": "Barbell Bench Press",
                  "muscleGroup": "Chest",
                  "sets": 4,
                  "repMin": 6,
                  "repMax": 10,
                  "restSeconds": 120,
                  "notes": "2s controlled eccentric"
                },
                {
                  "name": "Kettlebell Gorilla Row",
                  "muscleGroup": "Back",
                  "sets": 3,
                  "repMin": 10,
                  "repMax": 12,
                  "restSeconds": 90,
                  "notes": "Brace torso and alternate pulls"
                }
              ]
            }
            """.trimIndent()
        )
        assertEquals("Upper Hypertrophy Balance", workoutSuggestion.workoutTitle)
        assertEquals(2, workoutSuggestion.exercises.size)

        // 4. WorkoutRepository exercise resolution, split saving, and custom AI session launch
        val workoutRepo = WorkoutRepository(
            exerciseDao = db.exerciseDao(),
            splitDao = db.splitDao(),
            workoutDao = db.workoutDao()
        )
        val resolvedPairs = workoutSuggestion.exercises.map { spec ->
            workoutRepo.resolveOrCreateExercise(spec) to spec
        }
        assertFalse(resolvedPairs[0].first.isCustom == 1) // Matches pre-populated Barbell Bench Press
        assertTrue(resolvedPairs[1].first.isCustom == 1)  // Creates custom exercise for Kettlebell Gorilla Row

        val savedDayId = workoutRepo.saveAiWorkoutAsSplitDay(workoutSuggestion, resolvedPairs)
        val savedDay = db.splitDao().getDayById(savedDayId)
        assertNotNull(savedDay)
        assertEquals("Upper Hypertrophy Balance", savedDay!!.name)
        val savedExercises = db.splitDao().getExercisesForDay(savedDayId)
        assertEquals(2, savedExercises.size)
        assertEquals(4, db.splitDao().getSetsForSplitExercise(savedExercises[0].id).size)

        val sessionId = workoutRepo.startCustomSession(workoutSuggestion.workoutTitle, TrainingGoal.HYPERTROPHY)
        assertTrue(sessionId > 0L)
        val activeSession = workoutRepo.observeActiveSession().first()
        assertNotNull(activeSession)
        assertEquals(-1L, activeSession!!.splitDayId)
    }

    @Test
    fun `ai diet optimizer parses portion adjustments, enforces locked items, and builds accurate smart swaps`() {
        val rotiItem = com.example.data.local.entity.EverydayDietItemEntity(
            id = 101L,
            foodKey = "indian_default_roti",
            foodName = "Whole Wheat Roti (Chapati)",
            mealSlot = MealSlot.LUNCH.name,
            grams = 120.0, // 3 rotis
            kcal = 312,
            proteinG = 10.8,
            carbsG = 60.0,
            fatG = 3.6,
            servingSizeG = 40.0,
            servingLabel = "40g roti",
            isLocked = false
        )
        val chaiItem = com.example.data.local.entity.EverydayDietItemEntity(
            id = 102L,
            foodKey = "morning_chai",
            foodName = "Masala Chai",
            mealSlot = MealSlot.BREAKFAST.name,
            grams = 200.0,
            kcal = 110,
            proteinG = 3.5,
            carbsG = 14.0,
            fatG = 4.0,
            servingSizeG = 200.0,
            servingLabel = "1 cup",
            isLocked = true
        )
        val paneerItem = com.example.data.local.entity.EverydayDietItemEntity(
            id = 103L,
            foodKey = "indian_default_paneer",
            foodName = "Paneer Bhurji",
            mealSlot = MealSlot.DINNER.name,
            grams = 150.0,
            kcal = 405,
            proteinG = 27.0,
            carbsG = 6.0,
            fatG = 30.0,
            servingSizeG = 100.0,
            servingLabel = "100g",
            isLocked = false
        )

        val input = com.example.ai.DietOptimizeAiInput(
            age = 27,
            sex = Sex.MALE,
            heightCm = 178.0,
            weightKg = 76.0,
            activityLevel = ActivityLevel.MODERATE,
            nutritionGoal = NutritionGoal.CUT,
            targets = MacroCalculator.calculate(
                27, Sex.MALE, 178.0, 76.0, ActivityLevel.MODERATE, NutritionGoal.CUT
            ),
            dietaryMode = com.example.domain.calculator.ResolvedDietaryMode.VEG,
            items = listOf(rotiItem, chaiItem, paneerItem),
            focusPrompt = "Keep my morning chai"
        )

        val jsonResponse = """
            {
              "coachSummary": "Reduced roti portion by 1 piece and recommended a lean paneer swap while keeping your locked Masala Chai unchanged.",
              "portionAdjustments": [
                {
                  "itemId": 101,
                  "optimizedGrams": 80.0,
                  "reason": "Trimmed from 3 to 2 rotis (-104 kcal)"
                },
                {
                  "itemId": 102,
                  "optimizedGrams": 100.0,
                  "reason": "Should be ignored because locked"
                },
                {
                  "itemId": 103,
                  "optimizedGrams": 150.0,
                  "reason": "Kept protein anchor steady"
                }
              ],
              "smartSwaps": [
                {
                  "title": "Swap Paneer Bhurji -> Low-Fat Paneer",
                  "rationale": "Cuts excess saturated fat and saves calories while adding lean protein",
                  "replacesItemId": 103,
                  "addedFoodName": "Low-Fat Paneer",
                  "addedServingLabel": "150g",
                  "addedGrams": 150.0,
                  "addedMealSlot": "DINNER",
                  "addedKcal": 262,
                  "addedProteinG": 33.0,
                  "addedCarbsG": 5.0,
                  "addedFatG": 12.0
                },
                {
                  "title": "Illegal locked replacement",
                  "rationale": "Should be filtered out because item 102 is locked",
                  "replacesItemId": 102,
                  "addedFoodName": "Black Coffee",
                  "addedServingLabel": "1 cup",
                  "addedGrams": 200.0,
                  "addedMealSlot": "BREAKFAST",
                  "addedKcal": 5,
                  "addedProteinG": 0.3,
                  "addedCarbsG": 0.5,
                  "addedFatG": 0.0
                }
              ]
            }
        """.trimIndent()

        val plan = com.example.ai.FirebaseAiDietOptimizerClient.parseOptimizationJson(input, jsonResponse)
        assertTrue(plan.isAiGenerated)
        assertTrue(plan.summaryNote.contains("Masala Chai"))
        assertEquals(3, plan.adjustments.size)

        val adjRoti = plan.adjustments.first { it.itemId == 101L }
        assertEquals(80.0, adjRoti.optimizedGrams, 0.01)
        assertEquals(208, adjRoti.optimizedKcal)
        assertEquals("Trimmed from 3 to 2 rotis (-104 kcal)", adjRoti.reason)

        // Locked item MUST ignore AI's 100g suggestion and retain 200g / 110 kcal
        val adjChai = plan.adjustments.first { it.itemId == 102L }
        assertEquals(200.0, adjChai.optimizedGrams, 0.01)
        assertEquals(110, adjChai.optimizedKcal)
        assertFalse(adjChai.isChanged)

        // Locked item swap is filtered out; valid swap computes exact macro delta
        assertEquals(1, plan.smartSwaps.size)
        val swap = plan.smartSwaps.first()
        assertEquals(103L, swap.replacesItemId)
        assertEquals(262 - 405, swap.kcalDelta)
        assertEquals(6.0, swap.proteinDeltaG, 0.01)

        val acceptedTotals = plan.totalsWithAcceptedSwaps(setOf(swap.id))
        assertEquals(208 + 110 + 262, acceptedTotals.kcal)

        val logsToApply = plan.buildLogsToApply(setOf(swap.id), epochDay = 20000L)
        assertEquals(3, logsToApply.size)
        assertTrue(logsToApply.any { it.foodName == "Low-Fat Paneer" })
        assertFalse(logsToApply.any { it.foodName == "Paneer Bhurji" })
    }

    @Test
    fun `active workout stays open before 150 minutes and auto-finishes capped at 150 minutes thereafter`() = runTest {
        val repo = WorkoutRepository(
            exerciseDao = db.exerciseDao(),
            splitDao = db.splitDao(),
            workoutDao = db.workoutDao()
        )
        val startMs = 1_785_000_000_000L
        val sessionId = db.workoutDao().insertSession(
            com.example.data.local.entity.WorkoutSessionEntity(
                splitDayId = 1L,
                splitDayName = "Upper Push",
                startedAtEpochMs = startMs,
                isActive = 1,
                trainingGoalSnapshot = TrainingGoal.HYPERTROPHY.name
            )
        )
        repo.logSet(
            sessionId = sessionId,
            exerciseId = "barbell_bench_press",
            exerciseName = "Barbell Bench Press",
            muscleGroup = "Chest",
            muscleHead = "Mid Chest",
            setNumber = 1,
            weightKg = 80.0,
            reps = 8,
            isWarmup = false,
            isAdHoc = false
        )

        // At 149 minutes, session must remain active
        val beforeLimit = repo.autoFinishExpiredSessionIfNeeded(
            nowEpochMs = startMs + 149L * 60_000L
        )
        assertNull(beforeLimit)
        assertNotNull(repo.getActiveSessionOnce())

        // At 240 minutes (e.g. reopened hours later), session auto-ends strictly at +150 min
        val afterLimit = repo.autoFinishExpiredSessionIfNeeded(
            nowEpochMs = startMs + 240L * 60_000L
        )
        assertNotNull(afterLimit)
        val expectedCapMs = startMs + WorkoutRepository.AUTO_FINISH_WORKOUT_MS
        assertEquals(0, afterLimit!!.session.isActive)
        assertEquals(expectedCapMs, afterLimit.session.completedAtEpochMs)
        assertEquals(1, afterLimit.sets.size)
        assertNull(repo.getActiveSessionOnce())

        val burn = com.example.domain.calculator.CalorieBurnCalculator.calculateWorkoutBurn(
            session = afterLimit.session,
            sets = afterLimit.sets,
            weightKg = 76.0,
            nowEpochMs = expectedCapMs
        )
        assertEquals(150, burn.durationMinutes)

        // Starting a new session when a stale (>150 min) active session exists auto-finishes it and creates the new one
        val staleStartMs = System.currentTimeMillis() - (160L * 60_000L)
        val staleId = db.workoutDao().insertSession(
            com.example.data.local.entity.WorkoutSessionEntity(
                splitDayId = 2L,
                splitDayName = "Stale Pull",
                startedAtEpochMs = staleStartMs,
                isActive = 1,
                trainingGoalSnapshot = TrainingGoal.HYPERTROPHY.name
            )
        )
        val freshId = repo.startCustomSession("Fresh Conditioning", TrainingGoal.HYPERTROPHY)
        assertTrue(freshId != staleId)
        val currentActive = repo.getActiveSessionOnce()
        assertNotNull(currentActive)
        assertEquals(freshId, currentActive!!.id)
        assertEquals("Fresh Conditioning", currentActive.splitDayName)
        val completedList = repo.observeCompletedSessions().first()
        val staleCompleted = completedList.first { it.id == staleId }
        assertEquals(0, staleCompleted.isActive)
        assertEquals(staleStartMs + WorkoutRepository.AUTO_FINISH_WORKOUT_MS, staleCompleted.completedAtEpochMs)
    }
}
