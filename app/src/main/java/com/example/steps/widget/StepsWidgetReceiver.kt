package com.example.steps.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.steps.StepSyncWorker

class StepsWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = StepsGlanceWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        // Schedule a lightweight one-time WorkManager hardware sync when first widget is placed.
        // Never call startForegroundService from BroadcastReceiver / AppWidgetProvider callbacks.
        runCatching {
            val request = OneTimeWorkRequestBuilder<StepSyncWorker>().build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                "kinetix_step_widget_init_sync",
                ExistingWorkPolicy.KEEP,
                request
            )
        }
    }
}
