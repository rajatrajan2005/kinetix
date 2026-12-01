package com.example.water.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.example.di.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Interactive Glance ActionCallback triggered by tapping quick-add water buttons (+150 / +250 / +500 ml)
 * directly on the home screen widget.
 */
class LogWaterWidgetAction : ActionCallback {

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val amountMl = (parameters[AMOUNT_ML_KEY] ?: 250).coerceIn(25, 2000)
        val appContext = context.applicationContext
        withContext(NonCancellable + Dispatchers.IO) {
            val container = AppContainer.get(appContext)
            // logWater persists the log, reschedules reminders, and awaits both widget updaters.
            container.waterRepository.logWater(amountMl, source = "widget")
            container.waterAlarmScheduler.dismissAllNotifications()
        }
    }

    companion object {
        val AMOUNT_ML_KEY = ActionParameters.Key<Int>("amount_ml")
    }
}
