package com.example.workout

import android.content.Context
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.repository.WorkoutRepository
import com.example.di.AppContainer
import com.example.steps.widget.StepsWidgetUpdater
import java.util.concurrent.TimeUnit

class AutoFinishWorkoutWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = AppContainer.get(applicationContext)
        val autoFinished = container.workoutRepository.autoFinishExpiredSessionIfNeeded()
        if (autoFinished != null) {
            StepsWidgetUpdater.pushUpdate(applicationContext)
        }
        return Result.success()
    }

    companion object {
        const val UNIQUE_WORK_NAME = "kinetix_auto_finish_workout"

        fun scheduleForSession(
            context: Context,
            startedAtEpochMs: Long,
            nowEpochMs: Long = System.currentTimeMillis()
        ) {
            runCatching {
                val wm = obtainWorkManager(context)
                val deadlineMs = startedAtEpochMs + WorkoutRepository.AUTO_FINISH_WORKOUT_MS
                val delayMs = (deadlineMs - nowEpochMs).coerceAtLeast(0L)
                val request = OneTimeWorkRequestBuilder<AutoFinishWorkoutWorker>()
                    .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                    .build()
                wm.enqueueUniqueWork(
                    UNIQUE_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
            }
        }

        fun cancel(context: Context) {
            runCatching {
                val wm = obtainWorkManager(context)
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
            }
        }

        private fun obtainWorkManager(context: Context): WorkManager {
            if (!WorkManager.isInitialized()) {
                val app = context.applicationContext
                val config = (app as? Configuration.Provider)?.workManagerConfiguration
                    ?: Configuration.Builder().build()
                WorkManager.initialize(app, config)
            }
            return WorkManager.getInstance(context)
        }
    }
}
