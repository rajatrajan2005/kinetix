package com.example.steps

import android.Manifest
import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class StepsReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val container = AppContainer.get(appContext)
                val scheduler = container.stepsReminderScheduler

                when (action) {
                    ACTION_STEPS_EVENING_REMINDER -> {
                        val today = LocalDate.now().toEpochDay()
                        val hasActivityPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            ContextCompat.checkSelfPermission(
                                appContext,
                                Manifest.permission.ACTIVITY_RECOGNITION
                            ) == PackageManager.PERMISSION_GRANTED
                        } else {
                            true
                        }
                        if (hasActivityPerm) {
                            val hw = container.stepSensorManager.readSingleHardwareCount(timeoutMs = 1_500L)
                            if (hw != null) {
                                container.stepRepository.recordHardwareCounter(hw, today)
                            }
                        }
                        val stepsToday = container.database.stepDao()
                            .getStepRecordOnce(today)
                            ?.stepsToday
                            ?: 0L
                        val stepGoal = container.userProfileRepository.getProfileOnce().stepGoal
                        scheduler.evaluateAndNotifyIfIncomplete(
                            stepsToday = stepsToday,
                            stepGoal = stepGoal,
                            todayEpochDay = today
                        )
                        scheduler.scheduleNextReminder()
                    }

                    Intent.ACTION_BOOT_COMPLETED,
                    AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                        scheduler.scheduleNextReminder()
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_STEPS_EVENING_REMINDER = "com.example.action.STEPS_EVENING_REMINDER"
    }
}
