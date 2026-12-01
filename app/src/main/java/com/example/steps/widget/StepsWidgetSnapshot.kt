package com.example.steps.widget

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.local.entity.StepRecordEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.di.AppContainer
import com.example.ui.theme.AppleRingColor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

data class DailyStepBar(
    val epochDay: Long,
    val dayLetter: String,
    val steps: Long,
    val isToday: Boolean
)

data class StepsWidgetSnapshot(
    val stepsToday: Long,
    val stepGoal: Int,
    val ringColor: AppleRingColor,
    val hasActivityPermission: Boolean,
    val isSensorAvailable: Boolean,
    val recentDays: List<DailyStepBar> = emptyList(),
    val updatedLabel: String
) {
    val progress: Float
        get() = if (stepGoal > 0) stepsToday.toFloat() / stepGoal.toFloat() else 0f

    val percentComplete: Int
        get() = (progress * 100f).roundToInt().coerceAtLeast(0)

    val remainingSteps: Long
        get() = (stepGoal.toLong() - stepsToday).coerceAtLeast(0L)

    val distanceKm: Double
        get() = stepsToday * 0.00076

    val activeKcal: Int
        get() = (stepsToday * 0.04).roundToInt()
}

object StepsWidgetDataLoader {

    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

    suspend fun loadSnapshot(
        context: Context,
        epochDay: Long = LocalDate.now().toEpochDay()
    ): StepsWidgetSnapshot {
        val appContext = context.applicationContext
        val container = AppContainer.get(appContext)
        val stepRecord = container.database.stepDao().getStepRecordOnce(epochDay)
        val profile = container.database.userProfileDao().getProfile()
        return buildSnapshot(
            appContext = appContext,
            container = container,
            stepRecord = stepRecord,
            profile = profile
        )
    }

    fun observeSnapshot(
        context: Context,
        epochDay: Long = LocalDate.now().toEpochDay()
    ): Flow<StepsWidgetSnapshot> {
        val appContext = context.applicationContext
        val container = AppContainer.get(appContext)
        val stepDao = container.database.stepDao()
        val profileDao = container.database.userProfileDao()

        return combine(
            stepDao.observeStepRecord(epochDay),
            profileDao.observeProfile()
        ) { stepRecord, profile ->
            buildSnapshot(
                appContext = appContext,
                container = container,
                stepRecord = stepRecord,
                profile = profile
            )
        }.distinctUntilChanged()
    }

    private fun buildSnapshot(
        appContext: Context,
        container: AppContainer,
        stepRecord: StepRecordEntity?,
        profile: UserProfileEntity?
    ): StepsWidgetSnapshot {
        val stepGoal = (profile?.stepGoal ?: 9000).coerceAtLeast(500)

        val uiPrefs = appContext.getSharedPreferences("kinetix_ui_prefs", Context.MODE_PRIVATE)
        val ringColor = runCatching {
            AppleRingColor.valueOf(
                uiPrefs.getString("ring_color_steps", AppleRingColor.EMERALD.name)
                    ?: AppleRingColor.EMERALD.name
            )
        }.getOrDefault(AppleRingColor.EMERALD)

        val hasActivityPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED

        val updatedMs = stepRecord?.updatedAtEpochMs ?: 0L
        val updatedLabel = if (updatedMs > 0L) {
            Instant.ofEpochMilli(updatedMs)
                .atZone(ZoneId.systemDefault())
                .toLocalTime()
                .format(timeFormatter)
        } else {
            "Ready"
        }

        return StepsWidgetSnapshot(
            stepsToday = stepRecord?.stepsToday ?: 0L,
            stepGoal = stepGoal,
            ringColor = ringColor,
            hasActivityPermission = hasActivityPermission,
            isSensorAvailable = container.stepSensorManager.isSensorAvailable(),
            recentDays = emptyList(),
            updatedLabel = updatedLabel
        )
    }
}
