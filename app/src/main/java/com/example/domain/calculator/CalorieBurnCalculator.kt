package com.example.domain.calculator

import androidx.compose.runtime.Immutable
import com.example.data.local.entity.StepRecordEntity
import com.example.data.local.entity.WorkoutSessionEntity
import com.example.data.local.entity.WorkoutSetEntity
import com.example.domain.model.Sex
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Immutable
data class WorkoutBurnBreakdown(
    val totalKcal: Int = 0,
    val durationMinutes: Int = 0,
    val hardSetsCount: Int = 0,
    val totalSetsCount: Int = 0,
    val volumeKg: Double = 0.0,
    val intensityLabel: String = "Moderate"
)

@Immutable
data class DailyCalorieBurnSummary(
    val workoutBurnKcal: Int = 0,
    val stepBurnKcal: Int = 0,
    val totalActiveBurnKcal: Int = 0,
    val consumedKcal: Int = 0,
    val netKcal: Int = 0
)

@Immutable
data class DailyBurnPoint(
    val epochDay: Long,
    val dateLabel: String,
    val workoutBurnKcal: Int,
    val stepBurnKcal: Int,
    val totalBurnKcal: Int
)

/**
 * Physics- and MET-based deterministic estimator for active calories burned
 * during daily walking steps and resistance workouts.
 */
object CalorieBurnCalculator {

    private val COMPOUND_HEAVY_GROUPS = setOf("legs", "back", "full body", "glutes", "quads", "hamstrings")
    private val COMPOUND_UPPER_GROUPS = setOf("chest", "shoulders")
    private val DATE_FMT = DateTimeFormatter.ofPattern("MM/dd")

    fun strideLengthMeters(heightCm: Double, sex: Sex): Double {
        val safeHeight = heightCm.coerceIn(130.0, 225.0)
        val factor = if (sex == Sex.FEMALE) 0.413 else 0.415
        return (safeHeight * factor) / 100.0
    }

    fun calculateStepDistanceKm(
        steps: Long,
        heightCm: Double,
        sex: Sex
    ): Double {
        if (steps <= 0L) return 0.0
        val strideM = strideLengthMeters(heightCm, sex)
        return (steps * strideM) / 1000.0
    }

    /**
     * Estimates active net walking calories burned (~0.53 kcal / kg / km),
     * calibrated by user bodyweight, height-derived stride length, and sex.
     */
    fun calculateStepBurnKcal(
        steps: Long,
        weightKg: Double,
        heightCm: Double,
        sex: Sex
    ): Int {
        if (steps <= 0L) return 0
        val safeWeight = weightKg.coerceIn(35.0, 250.0)
        val distanceKm = calculateStepDistanceKm(steps, heightCm, sex)
        return (distanceKm * safeWeight * 0.53).roundToInt().coerceAtLeast(1)
    }

    /**
     * Auto-estimates workout calories burned using bodyweight, duration,
     * logged set counts (working vs warmup), muscle group demand, RPE, and tonnage moved.
     */
    fun calculateWorkoutBurn(
        session: WorkoutSessionEntity,
        sets: List<WorkoutSetEntity>,
        weightKg: Double,
        nowEpochMs: Long = System.currentTimeMillis()
    ): WorkoutBurnBreakdown {
        val safeWeight = weightKg.coerceIn(35.0, 250.0)
        val endMs = if (session.isActive == 0 && session.completedAtEpochMs != null) {
            session.completedAtEpochMs
        } else {
            nowEpochMs
        }
        val rawElapsedSec = ((endMs - session.startedAtEpochMs) / 1000L).coerceAtLeast(0L)

        val totalSets = sets.size
        val hardSets = sets.count { !it.isWarmup && it.setType != "WARMUP" }
        val warmupSets = (totalSets - hardSets).coerceAtLeast(0)
        val volumeKg = sets.sumOf { (it.weightKg * it.reps).coerceAtLeast(0.0) }

        // If a completed/historical session has sets logged rapidly in test/backfill, ensure plausible active time
        val effectiveElapsedSec = if (session.isActive == 0 && totalSets > 0) {
            max(rawElapsedSec, totalSets * 75L)
        } else {
            rawElapsedSec
        }
        val activeMinutes = effectiveElapsedSec / 60.0
        val durationMinutes = (effectiveElapsedSec / 60.0).roundToInt().coerceAtLeast(if (totalSets > 0) 1 else 0)

        if (effectiveElapsedSec == 0L && totalSets == 0) {
            return WorkoutBurnBreakdown(
                totalKcal = 0,
                durationMinutes = 0,
                hardSetsCount = 0,
                totalSetsCount = 0,
                volumeKg = 0.0,
                intensityLabel = "Light"
            )
        }

        val compoundHeavyCount = sets.count { it.muscleGroup.lowercase() in COMPOUND_HEAVY_GROUPS }
        val compoundUpperCount = sets.count { it.muscleGroup.lowercase() in COMPOUND_UPPER_GROUPS }
        val compoundShare = if (totalSets > 0) {
            (compoundHeavyCount * 1.0 + compoundUpperCount * 0.65) / totalSets.toDouble()
        } else {
            0.35
        }

        val rpeValues = sets.mapNotNull { it.targetRpe }
        val avgRpe = if (rpeValues.isNotEmpty()) rpeValues.average() else 7.5
        val highEffortBonus = ((avgRpe - 6.5).coerceIn(0.0, 3.5)) * 0.22
        val intensitySetBoost = sets.count { it.setType == "DROP" || it.setType == "FAILURE" } * 0.08
        val setsPerMin = if (activeMinutes >= 1.0) totalSets / activeMinutes else totalSets.toDouble()
        val densityBoost = (setsPerMin * 1.4).coerceIn(0.0, 0.95)

        val met = (3.4 + (compoundShare * 1.35) + densityBoost + highEffortBonus + intensitySetBoost)
            .coerceIn(3.4, 6.8)

        // Net active expenditure above 1.0 resting MET plus mechanical work from working sets & tonnage
        val netDurationKcal = ((met - 1.0) * 3.5 * safeWeight / 200.0) * activeMinutes
        val setWorkKcal = (hardSets * 2.6) + (warmupSets * 1.1) + min(volumeKg * 0.0022, 85.0)
        val totalKcal = (netDurationKcal + setWorkKcal).roundToInt().coerceAtLeast(0)

        val intensityLabel = when {
            met >= 5.6 || hardSets >= 16 -> "High"
            met >= 4.4 || hardSets >= 8 -> "Moderate"
            else -> "Light"
        }

        return WorkoutBurnBreakdown(
            totalKcal = totalKcal,
            durationMinutes = durationMinutes,
            hardSetsCount = hardSets,
            totalSetsCount = totalSets,
            volumeKg = volumeKg,
            intensityLabel = intensityLabel
        )
    }

    fun sessionEpochDay(
        session: WorkoutSessionEntity,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val ts = session.completedAtEpochMs ?: session.startedAtEpochMs
        return Instant.ofEpochMilli(ts).atZone(zoneId).toLocalDate().toEpochDay()
    }

    fun summarizeDailyEnergyBalance(
        epochDay: Long,
        consumedKcal: Int,
        stepsToday: Long,
        weightKg: Double,
        heightCm: Double,
        sex: Sex,
        completedSessions: List<WorkoutSessionEntity>,
        historySetsBySession: Map<Long, List<WorkoutSetEntity>>,
        activeSession: WorkoutSessionEntity?,
        activeSets: List<WorkoutSetEntity>,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): DailyCalorieBurnSummary {
        val stepBurn = calculateStepBurnKcal(stepsToday, weightKg, heightCm, sex)

        val completedTodayBurn = completedSessions
            .filter { sessionEpochDay(it, zoneId) == epochDay }
            .sumOf { session ->
                calculateWorkoutBurn(
                    session = session,
                    sets = historySetsBySession[session.id].orEmpty(),
                    weightKg = weightKg,
                    nowEpochMs = nowEpochMs
                ).totalKcal
            }

        val activeTodayBurn = if (activeSession != null && sessionEpochDay(activeSession, zoneId) == epochDay) {
            calculateWorkoutBurn(
                session = activeSession,
                sets = activeSets,
                weightKg = weightKg,
                nowEpochMs = nowEpochMs
            ).totalKcal
        } else {
            0
        }

        val workoutBurn = completedTodayBurn + activeTodayBurn
        val totalBurn = workoutBurn + stepBurn
        return DailyCalorieBurnSummary(
            workoutBurnKcal = workoutBurn,
            stepBurnKcal = stepBurn,
            totalActiveBurnKcal = totalBurn,
            consumedKcal = consumedKcal,
            netKcal = consumedKcal - totalBurn
        )
    }

    fun buildRecentDailyBurnSeries(
        todayEpochDay: Long,
        days: Int = 7,
        recentSteps: List<StepRecordEntity>,
        weightKg: Double,
        heightCm: Double,
        sex: Sex,
        completedSessions: List<WorkoutSessionEntity>,
        historySetsBySession: Map<Long, List<WorkoutSetEntity>>,
        activeSession: WorkoutSessionEntity?,
        activeSets: List<WorkoutSetEntity>,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<DailyBurnPoint> {
        val stepByDay = recentSteps.associateBy { it.dateEpochDay }
        val completedByDay = completedSessions.groupBy { sessionEpochDay(it, zoneId) }
        val activeDay = activeSession?.let { sessionEpochDay(it, zoneId) }

        val startDay = todayEpochDay - (days - 1)
        return (startDay..todayEpochDay).map { day ->
            val steps = stepByDay[day]?.stepsToday ?: 0L
            val stepBurn = calculateStepBurnKcal(steps, weightKg, heightCm, sex)
            val completedWorkoutBurn = completedByDay[day].orEmpty().sumOf { session ->
                calculateWorkoutBurn(
                    session = session,
                    sets = historySetsBySession[session.id].orEmpty(),
                    weightKg = weightKg,
                    nowEpochMs = nowEpochMs
                ).totalKcal
            }
            val liveWorkoutBurn = if (activeSession != null && activeDay == day) {
                calculateWorkoutBurn(
                    session = activeSession,
                    sets = activeSets,
                    weightKg = weightKg,
                    nowEpochMs = nowEpochMs
                ).totalKcal
            } else {
                0
            }
            val workoutBurn = completedWorkoutBurn + liveWorkoutBurn
            val label = LocalDate.ofEpochDay(day).format(DATE_FMT)
            DailyBurnPoint(
                epochDay = day,
                dateLabel = label,
                workoutBurnKcal = workoutBurn,
                stepBurnKcal = stepBurn,
                totalBurnKcal = workoutBurn + stepBurn
            )
        }
    }
}
