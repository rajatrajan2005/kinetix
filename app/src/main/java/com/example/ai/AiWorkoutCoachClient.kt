package com.example.ai

import android.util.Log
import androidx.compose.runtime.Immutable
import com.example.domain.model.ActivityLevel
import com.example.domain.model.Sex
import com.example.domain.model.SportDiscipline
import com.example.domain.model.TrainingGoal
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.roundToInt

private const val TAG = "AiWorkoutCoach"

enum class WorkoutFocusOption(val label: String) {
    AUTO("Auto for Me"),
    FULL_BODY("Full Body"),
    UPPER("Upper Body"),
    LOWER("Lower Body"),
    CONDITIONING("Conditioning")
}

@Immutable
data class SuggestedWorkoutExercise(
    val name: String,
    val muscleGroup: String,
    val sets: Int,
    val repMin: Int,
    val repMax: Int,
    val restSeconds: Int,
    val notes: String
)

@Immutable
data class TailoredWorkoutSuggestion(
    val workoutTitle: String,
    val activityAdaptationNote: String,
    val estimatedDurationMinutes: Int,
    val intensityGuidance: String,
    val focusTag: String,
    val exercises: List<SuggestedWorkoutExercise>
)

@Immutable
data class WorkoutProfileInput(
    val age: Int,
    val sex: Sex,
    val weightKg: Double,
    val heightCm: Double,
    val activityLevel: ActivityLevel,
    val trainingGoal: TrainingGoal,
    val sportDiscipline: SportDiscipline,
    val weeklyVolumeSummary: String,
    val focusOption: WorkoutFocusOption = WorkoutFocusOption.AUTO
)

interface WorkoutCoach {
    suspend fun suggestWorkout(input: WorkoutProfileInput): Result<TailoredWorkoutSuggestion>
}

class FirebaseAiWorkoutCoachClient : WorkoutCoach {

    private val exerciseSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Standard gym or bodyweight exercise name (e.g. 'Barbell Back Squat', 'Incline Dumbbell Press', 'Pull-Up')"),
            "muscleGroup" to Schema.string(description = "Primary muscle group such as Chest, Back, Shoulders, Quads, Hamstrings, Glutes, Biceps, Triceps, Abs, or Calves"),
            "sets" to Schema.integer(description = "Working sets count (2 to 5)"),
            "repMin" to Schema.integer(description = "Minimum target reps per set"),
            "repMax" to Schema.integer(description = "Maximum target reps per set"),
            "restSeconds" to Schema.integer(description = "Rest seconds between sets (45 to 240)"),
            "notes" to Schema.string(description = "Concise execution or RPE coaching cue")
        ),
        optionalProperties = listOf("notes")
    )

    private val workoutSchema = Schema.obj(
        properties = mapOf(
            "workoutTitle" to Schema.string(description = "Concise session name e.g. 'Upper Strength & Posture'"),
            "activityAdaptationNote" to Schema.string(description = "1-2 sentences explaining how volume/intensity was tailored to user's activity level and recent training volume"),
            "estimatedDurationMinutes" to Schema.integer(description = "Realistic workout duration in minutes"),
            "intensityGuidance" to Schema.string(description = "RPE / effort guidance e.g. 'RPE 7-8 · leave 2 reps in reserve'"),
            "focusTag" to Schema.string(description = "Short tag e.g. 'Hypertrophy · Moderate Activity'"),
            "exercises" to Schema.array(
                items = exerciseSchema,
                description = "4 to 6 structured exercises ordered from primary compounds to accessories"
            )
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = workoutSchema
                temperature = 0.35f
            }
        )
    }

    override suspend fun suggestWorkout(input: WorkoutProfileInput): Result<TailoredWorkoutSuggestion> {
        val focusInstruction = when (input.focusOption) {
            WorkoutFocusOption.AUTO -> "Choose the highest-value session focus balancing under-trained muscle groups and recovery from recent volume."
            else -> "Target focus: ${input.focusOption.label}."
        }
        val sportContext = if (input.sportDiscipline == SportDiscipline.NONE) {
            "Gym strength & physique only"
        } else {
            "Supplemental conditioning for ${input.sportDiscipline.label} (${input.sportDiscipline.subtitle})"
        }

        val prompt = """
            Design a tailored single workout session calibrated to this user's profile and current activity level:
            - Profile: ${input.age} yrs, ${input.sex.label}, ${input.weightKg.roundToInt()} kg, ${input.heightCm.roundToInt()} cm
            - Activity Level: ${input.activityLevel.label} (${input.activityLevel.subtitle})
            - Training Goal: ${input.trainingGoal.label} (${input.trainingGoal.subtitle})
            - Sport Context: $sportContext
            - Recent 7-Day Volume: ${input.weeklyVolumeSummary.ifBlank { "No recent sessions logged in the last 7 days" }}
            - Session Request: $focusInstruction

            Calibration rules:
            - Sedentary / Light activity: prioritize accessible compound movements, moderate total working sets (12-16 total sets), and controlled intensity (RPE 6.5-7.5).
            - Moderate activity: balanced 4-5 exercises (15-20 total sets) at RPE 7.5-8.5.
            - Very Active / Athlete: higher performance density, sport-transfer compounds, or targeted weak-point volume (18-24 sets) while avoiding excessive fatigue on already overworked muscles.
            Use clear, widely recognized exercise names.
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) {
                model.generateContent(prompt)
            }
            val jsonText = response.text?.trim()
            if (jsonText.isNullOrBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty workout suggestion."))
            }
            val parsed = parseWorkoutSuggestionJson(jsonText)
            if (parsed.exercises.isEmpty()) {
                return Result.failure(IllegalStateException("AI returned a workout without exercises. Please try again."))
            }
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Workout suggestion timed out", e)
            Result.failure(Exception("Workout suggestion timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI workout suggestion failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Failed to generate workout suggestion."))
        }
    }

    companion object {
        fun parseWorkoutSuggestionJson(jsonString: String): TailoredWorkoutSuggestion {
            val root = JSONObject(jsonString)
            val exArr = root.optJSONArray("exercises")
            val parsedExercises = if (exArr != null) {
                (0 until exArr.length()).map { idx ->
                    val obj = exArr.getJSONObject(idx)
                    val repMin = obj.optInt("repMin", 8).coerceIn(1, 30)
                    val repMax = obj.optInt("repMax", 12).coerceIn(repMin, 40)
                    SuggestedWorkoutExercise(
                        name = obj.optString("name", "Compound Exercise").ifBlank { "Compound Exercise" },
                        muscleGroup = obj.optString("muscleGroup", "Chest").ifBlank { "Chest" },
                        sets = obj.optInt("sets", 3).coerceIn(1, 8),
                        repMin = repMin,
                        repMax = repMax,
                        restSeconds = obj.optInt("restSeconds", 90).coerceIn(30, 300),
                        notes = obj.optString("notes", "")
                    )
                }
            } else {
                emptyList()
            }

            return TailoredWorkoutSuggestion(
                workoutTitle = root.optString("workoutTitle", "AI Tailored Workout").ifBlank { "AI Tailored Workout" },
                activityAdaptationNote = root.optString(
                    "activityAdaptationNote",
                    "Calibrated volume and rest periods to match your current activity level."
                ),
                estimatedDurationMinutes = root.optInt("estimatedDurationMinutes", 45).coerceIn(15, 120),
                intensityGuidance = root.optString("intensityGuidance", "RPE 7–8").ifBlank { "RPE 7–8" },
                focusTag = root.optString("focusTag", "Tailored Session").ifBlank { "Tailored Session" },
                exercises = parsedExercises
            )
        }
    }
}
