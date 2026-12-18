package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import com.example.widget.TripAppWidget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.tripStageDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "trip_stage_preferences",
)

data class TripSelectionRecord(
    val manualOverrideStage: TripStage?,
    val lastUpdatedMillis: Long,
)

class TripStageRepository(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val MANUAL_STAGE_ID = stringPreferencesKey("manual_stage_id")
        val LAST_UPDATED_MILLIS = longPreferencesKey("last_updated_millis")
    }

    val selectionFlow: Flow<TripSelectionRecord> = appContext.tripStageDataStore.data.map { prefs ->
        TripSelectionRecord(
            manualOverrideStage = TripStage.fromId(prefs[Keys.MANUAL_STAGE_ID]),
            lastUpdatedMillis = prefs[Keys.LAST_UPDATED_MILLIS] ?: 0L,
        )
    }

    suspend fun readSelectionSnapshot(): TripSelectionRecord = selectionFlow.first()

    suspend fun selectStageManually(stage: TripStage): Int {
        appContext.tripStageDataStore.edit { prefs ->
            prefs[Keys.MANUAL_STAGE_ID] = stage.id
            prefs[Keys.LAST_UPDATED_MILLIS] = System.currentTimeMillis()
        }
        return updateAllWidgets()
    }

    suspend fun clearManualOverride(): Int {
        appContext.tripStageDataStore.edit { prefs ->
            prefs.remove(Keys.MANUAL_STAGE_ID)
            prefs[Keys.LAST_UPDATED_MILLIS] = System.currentTimeMillis()
        }
        return updateAllWidgets()
    }

    suspend fun updateAllWidgets(): Int {
        val manager = GlanceAppWidgetManager(appContext)
        val glanceIds = manager.getGlanceIds(TripAppWidget::class.java)
        TripAppWidget().updateAll(appContext)
        return glanceIds.size
    }

    suspend fun getPlacedWidgetCount(): Int {
        val manager = GlanceAppWidgetManager(appContext)
        return manager.getGlanceIds(TripAppWidget::class.java).size
    }
}
