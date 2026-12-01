package com.example.steps.widget

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.example.di.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Zero-argument Glance ActionCallback triggered by tapping the widget refresh button.
 * Reads the latest hardware TYPE_STEP_COUNTER batch (when permitted), persists to Room,
 * and pushes an immediate revision-bumped update to all active Steps widgets.
 */
class RefreshStepsAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val appContext = context.applicationContext
        withContext(NonCancellable + Dispatchers.IO) {
            val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.ACTIVITY_RECOGNITION
                ) == PackageManager.PERMISSION_GRANTED

            var updatedFromSensor = false
            if (granted) {
                val container = AppContainer.get(appContext)
                val hardwareCount = container.stepSensorManager.readSingleHardwareCount(timeoutMs = 1_500L)
                if (hardwareCount != null) {
                    container.stepRepository.recordHardwareCounter(hardwareCount)
                    updatedFromSensor = true
                }
            }
            if (!updatedFromSensor) {
                StepsWidgetUpdater.pushUpdate(appContext)
            }
        }
    }
}
