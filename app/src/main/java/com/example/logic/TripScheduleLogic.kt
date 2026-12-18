package com.example.logic

import com.example.data.local.EventKind
import com.example.data.local.TripEventEntity
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

enum class EventDisplayPhase {
    UPCOMING,       // > 90 min before start: carrier/title, time, origin -> destination
    APPROACHING,    // <= 90 min before start: gate, seat, booking ref, QR
    IN_PROGRESS,    // between start and end (or check-in and check-out)
    COMPLETED,      // past end
}

data class TransferLinkInfo(
    val previousLeg: TripEventEntity,
    val transferPoint: String,
    val waitMinutes: Int?,
)

data class JourneyGroup(
    val groupId: String,
    val legs: List<TripEventEntity>,
    val transferPoints: List<String>,
    val totalWaitMinutes: Int,
)

data class NextWidgetSelection(
    val event: TripEventEntity,
    val phase: EventDisplayPhase,
    val primaryHeadline: String,
    val secondaryDetail: String,
    val timeLabel: String,
    val showQrProminent: Boolean,
    val nextBoundaryMillis: Long?,
    val transferSummary: String? = null,
)

object TripScheduleLogic {

    private const val APPROACHING_WINDOW_MILLIS = 90L * 60L * 1000L
    private const val DEFAULT_DURATION_MILLIS = 60L * 60L * 1000L

    fun parseDateTimeMillis(
        dateStr: String,
        timeStr: String,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long? {
        val dateMatch = Regex("""^(\d{4})-(\d{2})-(\d{2})$""").matchEntire(dateStr.trim()) ?: return null
        val year = dateMatch.groupValues[1].toIntOrNull() ?: return null
        val month = dateMatch.groupValues[2].toIntOrNull() ?: return null
        val day = dateMatch.groupValues[3].toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31) return null

        val timeMatch = Regex("""^(\d{1,2}):(\d{2})$""").matchEntire(timeStr.trim())
        val hour = timeMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val minute = timeMatch?.groupValues?.get(2)?.toIntOrNull() ?: 0
        if (hour !in 0..23 || minute !in 0..59) return null

        val cal = Calendar.getInstance(timeZone, Locale.US).apply {
            clear()
            set(year, month - 1, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun computeTransferLink(
        previousLeg: TripEventEntity,
        nextDate: String,
        nextStartTime: String,
        nextOrigin: String,
        explicitTransferPoint: String = "",
        timeZone: TimeZone = TimeZone.getDefault(),
    ): TransferLinkInfo {
        val hub = when {
            explicitTransferPoint.isNotBlank() -> explicitTransferPoint.trim()
            previousLeg.destination.isNotBlank() -> previousLeg.destination.trim()
            nextOrigin.isNotBlank() -> nextOrigin.trim()
            else -> ""
        }

        val prevEndMillis = if (previousLeg.eventDate.isNotBlank() && previousLeg.endTime.isNotBlank()) {
            parseDateTimeMillis(previousLeg.eventDate, previousLeg.endTime, timeZone)
        } else {
            null
        }
        val nextStartMillis = if (nextDate.isNotBlank() && nextStartTime.isNotBlank()) {
            parseDateTimeMillis(nextDate, nextStartTime, timeZone)
        } else {
            null
        }

        val waitMin = if (prevEndMillis != null && nextStartMillis != null && nextStartMillis >= prevEndMillis) {
            ((nextStartMillis - prevEndMillis) / 60_000L).toInt()
        } else {
            null
        }

        return TransferLinkInfo(
            previousLeg = previousLeg,
            transferPoint = hub,
            waitMinutes = waitMin,
        )
    }

    fun groupJourneys(events: List<TripEventEntity>): List<JourneyGroup> {
        val grouped = events
            .filter { !it.journeyGroupId.isNullOrBlank() }
            .groupBy { it.journeyGroupId!! }

        return grouped.map { (groupId, legs) ->
            val sorted = legs.sortedWith(compareBy({ it.eventDate }, { it.startTime }, { it.id }))
            val hubs = sorted.mapNotNull { it.transferPoint.takeIf(String::isNotBlank) }.distinct()
            val totalWait = sorted.sumOf { it.transferWaitMinutes ?: 0 }
            JourneyGroup(
                groupId = groupId,
                legs = sorted,
                transferPoints = hubs,
                totalWaitMinutes = totalWait,
            )
        }
    }

    fun selectNextForWidget(
        events: List<TripEventEntity>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): NextWidgetSelection? {
        if (events.isEmpty()) return null

        data class TimedEvent(
            val event: TripEventEntity,
            val startMillis: Long?,
            val endMillis: Long?,
        )

        val timed = events.map { ev ->
            val startStr = when (ev.eventKind) {
                EventKind.LODGING -> ev.checkInTime.ifBlank { ev.startTime }
                else -> ev.startTime
            }
            val endStr = when (ev.eventKind) {
                EventKind.LODGING -> ev.checkOutTime.ifBlank { ev.endTime }
                else -> ev.endTime
            }

            val startMs = if (ev.eventDate.isNotBlank()) {
                if (startStr.isNotBlank()) {
                    parseDateTimeMillis(ev.eventDate, startStr, timeZone)
                } else {
                    parseDateTimeMillis(ev.eventDate, "00:00", timeZone)
                }
            } else {
                null
            }

            val endMs = if (ev.eventDate.isNotBlank() && startMs != null) {
                if (endStr.isNotBlank()) {
                    val rawEnd = parseDateTimeMillis(ev.eventDate, endStr, timeZone)
                    when {
                        rawEnd == null -> startMs + DEFAULT_DURATION_MILLIS
                        ev.eventKind == EventKind.LODGING && rawEnd <= startMs ->
                            rawEnd + 24L * 60L * 60L * 1000L // Check-out on following day
                        rawEnd > startMs -> rawEnd
                        else -> startMs + DEFAULT_DURATION_MILLIS
                    }
                } else if (startStr.isBlank()) {
                    // Date-only item stays active through the end of that day
                    startMs + 24L * 60L * 60L * 1000L - 1L
                } else {
                    startMs + DEFAULT_DURATION_MILLIS
                }
            } else {
                null
            }

            TimedEvent(ev, startMs, endMs)
        }

        val datedSorted = timed
            .filter { it.startMillis != null && it.endMillis != null }
            .sortedBy { it.startMillis }

        val activeOrUpcoming = datedSorted.firstOrNull { it.endMillis!! > nowMillis }
        val chosen = activeOrUpcoming
            ?: timed.firstOrNull { it.startMillis == null }
            ?: datedSorted.lastOrNull()
            ?: timed.first()

        val ev = chosen.event
        val startMs = chosen.startMillis
        val endMs = chosen.endMillis

        val phase = when {
            startMs == null || endMs == null -> EventDisplayPhase.UPCOMING
            nowMillis >= endMs -> EventDisplayPhase.COMPLETED
            nowMillis >= startMs -> EventDisplayPhase.IN_PROGRESS
            (startMs - nowMillis) <= APPROACHING_WINDOW_MILLIS -> EventDisplayPhase.APPROACHING
            else -> EventDisplayPhase.UPCOMING
        }

        val nextBoundaryMillis = when {
            startMs == null || endMs == null -> null
            phase == EventDisplayPhase.UPCOMING -> {
                val approachAt = startMs - APPROACHING_WINDOW_MILLIS
                if (approachAt > nowMillis) approachAt else startMs
            }
            phase == EventDisplayPhase.APPROACHING -> startMs
            phase == EventDisplayPhase.IN_PROGRESS -> endMs
            else -> null
        }

        val transferSummary = if (ev.transferPoint.isNotBlank() || ev.transferWaitMinutes != null) {
            val hubText = ev.transferPoint.ifBlank { "乗換" }
            val waitText = ev.transferWaitMinutes?.let { "待ち ${it}分" }.orEmpty()
            listOf(hubText, waitText).filter { it.isNotBlank() }.joinToString(" / ")
        } else {
            null
        }

        val showQrProminent = !ev.qrPayload.isNullOrBlank() &&
            (phase == EventDisplayPhase.APPROACHING || phase == EventDisplayPhase.IN_PROGRESS || startMs == null)

        val timeLabel = formatTimeBadge(ev, phase)
        val (headline, secondary) = formatLines(ev, phase, transferSummary)

        return NextWidgetSelection(
            event = ev,
            phase = phase,
            primaryHeadline = headline,
            secondaryDetail = secondary,
            timeLabel = timeLabel,
            showQrProminent = showQrProminent,
            nextBoundaryMillis = nextBoundaryMillis,
            transferSummary = transferSummary,
        )
    }

    private fun formatTimeBadge(ev: TripEventEntity, phase: EventDisplayPhase): String {
        return when (ev.eventKind) {
            EventKind.LODGING -> {
                if (phase == EventDisplayPhase.IN_PROGRESS && ev.checkOutTime.isNotBlank()) {
                    "OUT ${ev.checkOutTime}"
                } else if (ev.checkInTime.isNotBlank()) {
                    "IN ${ev.checkInTime}"
                } else if (ev.eventDate.isNotBlank()) {
                    ev.eventDate.takeLast(5)
                } else {
                    "宿泊"
                }
            }
            else -> {
                val timePart = when {
                    phase == EventDisplayPhase.IN_PROGRESS && ev.endTime.isNotBlank() -> "${ev.endTime}着"
                    ev.startTime.isNotBlank() -> ev.startTime
                    else -> ""
                }
                val dateShort = if (ev.eventDate.length >= 10) ev.eventDate.substring(5) else ev.eventDate
                listOf(dateShort, timePart).filter { it.isNotBlank() }.joinToString(" ")
                    .ifBlank { ev.eventKind.label }
            }
        }
    }

    private fun formatLines(
        ev: TripEventEntity,
        phase: EventDisplayPhase,
        transferSummary: String?,
    ): Pair<String, String> {
        val mainName = ev.carrierOrLine.ifBlank { ev.title }.ifBlank { ev.eventKind.label }
        val route = listOf(ev.origin, ev.destination).filter { it.isNotBlank() }.joinToString(" → ")

        if (ev.eventKind == EventKind.LODGING) {
            val headline = if (phase == EventDisplayPhase.IN_PROGRESS && ev.checkOutTime.isNotBlank()) {
                "$mainName (C/O ${ev.checkOutTime})"
            } else {
                mainName
            }
            val sub = buildList {
                if (ev.checkInTime.isNotBlank()) add("IN ${ev.checkInTime}")
                if (ev.checkOutTime.isNotBlank()) add("OUT ${ev.checkOutTime}")
                if (ev.bookingReference.isNotBlank()) add("予約 ${ev.bookingReference}")
            }.joinToString(" / ").ifBlank { ev.notes.take(40) }
            return headline to sub
        }

        val headline = if (phase == EventDisplayPhase.APPROACHING || phase == EventDisplayPhase.IN_PROGRESS) {
            val urgentParts = buildList {
                add(mainName)
                if (ev.gate.isNotBlank()) add("GATE ${ev.gate}")
                if (ev.seat.isNotBlank()) add("座席 ${ev.seat}")
            }
            urgentParts.joinToString(" • ")
        } else {
            if (route.isNotBlank()) "$mainName ($route)" else mainName
        }

        val secondaryParts = buildList {
            if (transferSummary != null) add("乗換: $transferSummary")
            if (route.isNotBlank() && (phase == EventDisplayPhase.APPROACHING || phase == EventDisplayPhase.IN_PROGRESS)) {
                add(route)
            }
            if (ev.bookingReference.isNotBlank()) add("予約 ${ev.bookingReference}")
            if (phase == EventDisplayPhase.UPCOMING) {
                if (ev.gate.isNotBlank()) add("搭乗口 ${ev.gate}")
                if (ev.seat.isNotBlank()) add("座席 ${ev.seat}")
            }
        }
        val secondary = secondaryParts.joinToString(" / ")
            .ifBlank { ev.notes.take(42) }
            .ifBlank { "${max(1, ev.eventDate.length)}件の予定" }

        return headline to secondary
    }
}
