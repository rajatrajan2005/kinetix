package com.example.water.widget

import android.content.Context
import com.example.data.local.entity.UserProfileEntity
import com.example.data.local.entity.WaterScheduleStateEntity
import com.example.di.AppContainer
import com.example.domain.calculator.WaterScheduleCalculator
import com.example.ui.theme.AppleRingColor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

data class WaterWidgetSnapshot(
    val consumedMl: Int,
    val targetMl: Int,
    val ringColor: AppleRingColor,
    val nextReminderEpochMs: Long?,
    val nextReminderAmountMl: Int,
    val updatedLabel: String
) {
    val progress: Float
        get() = if (targetMl > 0) consumedMl.toFloat() / targetMl.toFloat() else 0f

    val percentComplete: Int
        get() = (progress * 100f).roundToInt().coerceAtLeast(0)

    val remainingMl: Int
        get() = (targetMl - consumedMl).coerceAtLeast(0)

    val glassesRemaining: Int
        get() = if (remainingMl <= 0) 0 else (remainingMl + 249) / 250

    fun encouragementMessage(): String {
        val remFormatted = formatInt(remainingMl)
        return when {
            consumedMl <= 0 -> "Time for your first glass · $remFormatted ml left"
            remainingMl == 0 -> "Daily goal hit! Great hydration today"
            percentComplete >= 80 -> "Almost there! Just $remFormatted ml left"
            percentComplete >= 50 -> "Halfway hydrated · Keep sipping steadily"
            else -> {
                val glasses = glassesRemaining
                "Keep sipping · $glasses ${if (glasses == 1) "glass" else "glasses"} to goal"
            }
        }
    }

    fun nextSipLabel(nowEpochMs: Long = System.currentTimeMillis()): String? {
        if (remainingMl <= 0) return null
        val triggerMs = nextReminderEpochMs ?: return null
        if (triggerMs <= nowEpochMs || nextReminderAmountMl <= 0) return null
        val timeText = Instant.ofEpochMilli(triggerMs)
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
            .format(TIME_12H_FORMATTER)
        return "Next ${nextReminderAmountMl} ml at $timeText"
    }

    companion object {
        private val TIME_12H_FORMATTER = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

        fun formatInt(value: Int): String =
            NumberFormat.getIntegerInstance(Locale.getDefault()).format(value)
    }
}

object WaterWidgetDataLoader {

    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

    suspend fun loadSnapshot(
        context: Context,
        epochDay: Long = LocalDate.now().toEpochDay()
    ): WaterWidgetSnapshot {
        val appContext = context.applicationContext
        val container = AppContainer.get(appContext)
        val waterDao = container.database.waterDao()
        val consumedMl = waterDao.getTotalWaterForDayOnce(epochDay).coerceAtLeast(0)
        val scheduleState = waterDao.getScheduleStateOnce(epochDay)
        val profile = container.database.userProfileDao().getProfile()
        return buildSnapshot(
            appContext = appContext,
            consumedRaw = consumedMl,
            scheduleState = scheduleState,
            profile = profile
        )
    }

    fun observeSnapshot(
        context: Context,
        epochDay: Long = LocalDate.now().toEpochDay()
    ): Flow<WaterWidgetSnapshot> {
        val appContext = context.applicationContext
        val container = AppContainer.get(appContext)
        val waterDao = container.database.waterDao()
        val profileDao = container.database.userProfileDao()

        return combine(
            waterDao.observeTotalWaterForDay(epochDay),
            waterDao.observeScheduleState(epochDay),
            profileDao.observeProfile()
        ) { consumedRaw, scheduleState, profile ->
            buildSnapshot(
                appContext = appContext,
                consumedRaw = consumedRaw,
                scheduleState = scheduleState,
                profile = profile
            )
        }.distinctUntilChanged()
    }

    private fun buildSnapshot(
        appContext: Context,
        consumedRaw: Int,
        scheduleState: WaterScheduleStateEntity?,
        profile: UserProfileEntity?
    ): WaterWidgetSnapshot {
        val consumedMl = consumedRaw.coerceAtLeast(0)
        val targetMl = (
            scheduleState?.targetMl ?: WaterScheduleCalculator.dailyTargetMl(
                weightKg = profile?.weightKg ?: 72.0,
                mlPerKg = profile?.waterMlPerKg ?: 33.0
            )
            ).coerceAtLeast(500)

        val uiPrefs = appContext.getSharedPreferences("kinetix_ui_prefs", Context.MODE_PRIVATE)
        val ringColor = runCatching {
            AppleRingColor.valueOf(
                uiPrefs.getString("ring_color_water", AppleRingColor.CYAN.name)
                    ?: AppleRingColor.CYAN.name
            )
        }.getOrDefault(AppleRingColor.CYAN)

        val updatedLabel = Instant.ofEpochMilli(System.currentTimeMillis())
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
            .format(timeFormatter)

        return WaterWidgetSnapshot(
            consumedMl = consumedMl,
            targetMl = targetMl,
            ringColor = ringColor,
            nextReminderEpochMs = scheduleState?.nextReminderAtEpochMs,
            nextReminderAmountMl = scheduleState?.nextReminderAmountMl ?: 0,
            updatedLabel = updatedLabel
        )
    }
}
