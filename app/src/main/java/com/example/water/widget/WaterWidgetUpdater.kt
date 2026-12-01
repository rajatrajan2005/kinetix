package com.example.water.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

object WaterWidgetUpdater {

    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val updateScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val updateMutex = Mutex()

    suspend fun pushUpdate(context: Context) {
        val appContext = context.applicationContext
        withContext(NonCancellable + Dispatchers.IO) {
            updateMutex.withLock {
                runCatching {
                    val widget = WaterGlanceWidget()
                    val manager = GlanceAppWidgetManager(appContext)
                    val glanceIds = manager.getGlanceIds(WaterGlanceWidget::class.java)
                    glanceIds.forEach { glanceId ->
                        updateAppWidgetState(appContext, PreferencesGlanceStateDefinition, glanceId) { prefs ->
                            prefs.toMutablePreferences().apply {
                                val nextRev = (this[WaterGlanceWidget.KEY_REVISION] ?: 0L) + 1L
                                this[WaterGlanceWidget.KEY_REVISION] = nextRev
                            }
                        }
                        widget.update(appContext, glanceId)
                    }
                }
            }
        }
    }

    fun pushUpdateAsync(context: Context) {
        val appContext = context.applicationContext
        updateScope.launch {
            pushUpdate(appContext)
        }
    }
}
