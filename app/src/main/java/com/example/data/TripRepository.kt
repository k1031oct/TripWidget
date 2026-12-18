package com.example.data

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import com.example.data.local.EventKind
import com.example.data.local.TripDatabase
import com.example.data.local.TripEventEntity
import com.example.importer.TripDraft
import com.example.logic.TripScheduleLogic
import com.example.widget.TripAppWidget
import com.example.widget.WidgetUpdateScheduler
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class TripRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dao = TripDatabase.getInstance(appContext).tripEventDao()

    val eventsFlow: Flow<List<TripEventEntity>> = dao.observeAll()

    suspend fun getAllEventsOnce(): List<TripEventEntity> = dao.getAllOnce()

    suspend fun saveImportedEvent(
        draft: TripDraft,
        chosenKind: EventKind,
    ): Long {
        var journeyGroupId: String? = null
        var transferPoint = draft.transferPoint.trim()
        var waitMinutes = draft.transferWaitMinutesText.toIntOrNull()

        if (chosenKind == EventKind.TRANSFER && draft.linkedLegId != null) {
            val prevLeg = dao.getById(draft.linkedLegId)
            if (prevLeg != null) {
                val groupId = prevLeg.journeyGroupId ?: "journey_${UUID.randomUUID().toString().take(8)}"
                if (prevLeg.journeyGroupId == null) {
                    dao.update(prevLeg.copy(journeyGroupId = groupId))
                }
                journeyGroupId = groupId

                val computed = TripScheduleLogic.computeTransferLink(
                    previousLeg = prevLeg,
                    nextDate = draft.eventDate,
                    nextStartTime = draft.startTime,
                    nextOrigin = draft.origin,
                    explicitTransferPoint = transferPoint,
                )
                transferPoint = computed.transferPoint
                if (waitMinutes == null) {
                    waitMinutes = computed.waitMinutes
                }
            }
        }

        val entity = TripEventEntity(
            kind = chosenKind.name,
            transitSubtype = draft.transitSubtype.name,
            title = draft.title.trim(),
            carrierOrLine = draft.carrierOrLine.trim(),
            eventDate = draft.eventDate.trim(),
            startTime = draft.startTime.trim(),
            endTime = draft.endTime.trim(),
            checkInTime = draft.checkInTime.trim(),
            checkOutTime = draft.checkOutTime.trim(),
            origin = draft.origin.trim(),
            destination = draft.destination.trim(),
            bookingReference = draft.bookingReference.trim(),
            seat = draft.seat.trim(),
            gate = draft.gate.trim(),
            qrPayload = draft.qrPayload,
            qrFormat = draft.qrFormat,
            journeyGroupId = journeyGroupId,
            transferPoint = transferPoint,
            transferWaitMinutes = waitMinutes,
            sourceType = draft.entryType.name,
            rawExtractedText = draft.rawExtractedText,
            notes = draft.notes.trim(),
        )

        val insertedId = dao.insert(entity)
        syncWidgetsAndBoundary()
        return insertedId
    }

    suspend fun deleteEvent(id: Long) {
        dao.deleteById(id)
        syncWidgetsAndBoundary()
    }

    suspend fun clearAllEvents() {
        dao.deleteAll()
        syncWidgetsAndBoundary()
    }

    suspend fun syncWidgetsAndBoundary(): Int {
        val events = dao.getAllOnce()
        val next = TripScheduleLogic.selectNextForWidget(
            events = events,
            nowMillis = System.currentTimeMillis(),
        )
        WidgetUpdateScheduler.scheduleNextBoundary(appContext, next?.nextBoundaryMillis)

        val manager = GlanceAppWidgetManager(appContext)
        val glanceIds = manager.getGlanceIds(TripAppWidget::class.java)
        TripAppWidget().updateAll(appContext)
        return glanceIds.size
    }
}
