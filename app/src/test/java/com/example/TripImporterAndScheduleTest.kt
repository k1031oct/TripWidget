package com.example

import com.example.data.local.EventKind
import com.example.data.local.ImportEntryType
import com.example.data.local.TransitSubtype
import com.example.data.local.TripEventEntity
import com.example.importer.BcbpParser
import com.example.importer.TripTextExtractor
import com.example.logic.EventDisplayPhase
import com.example.logic.TripScheduleLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class TripImporterAndScheduleTest {

    @Test
    fun bcbpFictionalSampleParsesStructuredFieldsAndPreservesPayload() {
        // Fictional IATA BCBP string (20-char passenger field, non-real carrier SM, fictional PNR ZZZ999, day 355 of 2026 = 2026-12-21)
        val fictionalBcbp = "M1SAMPLE/TARO         EZZZ999 HNDCTSSM 0012 355Y014A0042 100"

        val parsed = BcbpParser.parse(fictionalBcbp, referenceYear = 2026)
        assertNotNull(parsed)
        val result = parsed!!
        assertEquals(1, result.legCount)
        assertEquals("ZZZ999", result.legs.first().bookingReference)
        assertEquals("HND", result.legs.first().origin)
        assertEquals("CTS", result.legs.first().destination)
        assertEquals("SM12", result.legs.first().flightNumber)
        assertEquals("2026-12-21", result.legs.first().eventDate)
        assertEquals("14A", result.legs.first().seat)

        val draft = BcbpParser.toTripDraft(result, ImportEntryType.QR_CAMERA)
        assertEquals(EventKind.TRANSIT, draft.suggestedKind)
        assertEquals(TransitSubtype.FLIGHT, draft.transitSubtype)
        assertEquals(fictionalBcbp, draft.qrPayload)
        assertEquals("IATA_BCBP", draft.qrFormat)
        // Missing fields in BCBP must remain blank (never guessed)
        assertEquals("", draft.startTime)
        assertEquals("", draft.endTime)
        assertEquals("", draft.gate)
    }

    @Test
    fun nonBcbpQrTextPassesContentToDraftWithoutGuessing() {
        val qrText = "https://sample-checkin.example.invalid/pass/DUMMY-001"
        val draft = TripTextExtractor.extractFromText(
            rawText = qrText,
            entryType = ImportEntryType.QR_IMAGE,
            qrPayload = qrText,
            qrFormat = "QR_TEXT",
        )
        assertEquals(qrText, draft.qrPayload)
        assertEquals("QR_TEXT", draft.qrFormat)
        assertEquals("", draft.eventDate)
        assertEquals("", draft.startTime)
        assertEquals("", draft.seat)
    }

    @Test
    fun fictionalFlightAnnouncementTextExtractsOnlyPresentFields() {
        val fictionalText = """
            【架空サンプル便のご案内】
            日付: 2026年12月20日
            便名: SM-105
            羽田(HND) → 新千歳(CTS)
            09:30 → 11:05
            予約番号: SMX774
            搭乗口: 12B
        """.trimIndent()
        // Notice: seat is intentionally absent in text -> must stay empty!

        val draft = TripTextExtractor.extractFromText(fictionalText, ImportEntryType.TEXT)
        assertEquals(EventKind.TRANSIT, draft.suggestedKind)
        assertEquals(TransitSubtype.FLIGHT, draft.transitSubtype)
        assertEquals("2026-12-20", draft.eventDate)
        assertEquals("SM105", draft.carrierOrLine)
        assertEquals("羽田(HND)", draft.origin)
        assertEquals("新千歳(CTS)", draft.destination)
        assertEquals("09:30", draft.startTime)
        assertEquals("11:05", draft.endTime)
        assertEquals("SMX774", draft.bookingReference)
        assertEquals("12B", draft.gate)
        assertEquals("", draft.seat)
        assertEquals("", draft.checkInTime)
        assertEquals("", draft.checkOutTime)
    }

    @Test
    fun fictionalLodgingTextExtractsCheckInAndCheckOutTimes() {
        val fictionalHotelText = """
            宿泊予約確認（サンプル）
            ホテル: サンプル駅前グランドホテル
            日付: 2026/12/20
            チェックイン 15:00
            チェックアウト 10:00
            確認番号: HTL-8891
        """.trimIndent()

        val draft = TripTextExtractor.extractFromText(fictionalHotelText, ImportEntryType.TEXT)
        assertEquals(EventKind.LODGING, draft.suggestedKind)
        assertEquals("サンプル駅前グランドホテル", draft.carrierOrLine)
        assertEquals("2026-12-20", draft.eventDate)
        assertEquals("15:00", draft.checkInTime)
        assertEquals("10:00", draft.checkOutTime)
        assertEquals("HTL-8891", draft.bookingReference)
        assertEquals("", draft.seat)
        assertEquals("", draft.gate)
    }

    @Test
    fun transferGroupingComputesHubWaitTimeAndGroupsConsecutiveMovements() {
        val tz = TimeZone.getTimeZone("Asia/Tokyo")
        val leg1 = TripEventEntity(
            id = 1L,
            kind = EventKind.TRANSIT.name,
            transitSubtype = TransitSubtype.FLIGHT.name,
            title = "SM105 (HND→CTS)",
            carrierOrLine = "SM105",
            eventDate = "2026-12-20",
            startTime = "09:30",
            endTime = "11:05",
            checkInTime = "",
            checkOutTime = "",
            origin = "HND",
            destination = "CTS",
            bookingReference = "SMX774",
            seat = "14A",
            gate = "12B",
            qrPayload = null,
            qrFormat = null,
            journeyGroupId = "journey_sample_1",
            transferPoint = "",
            transferWaitMinutes = null,
            sourceType = ImportEntryType.TEXT.name,
            rawExtractedText = "",
            notes = "",
        )

        val linkInfo = TripScheduleLogic.computeTransferLink(
            previousLeg = leg1,
            nextDate = "2026-12-20",
            nextStartTime = "11:40",
            nextOrigin = "新千歳空港駅",
            timeZone = tz,
        )
        assertEquals("CTS", linkInfo.transferPoint)
        assertEquals(35, linkInfo.waitMinutes)

        val leg2 = TripEventEntity(
            id = 2L,
            kind = EventKind.TRANSFER.name,
            transitSubtype = TransitSubtype.RAIL.name,
            title = "快速エアポート99号",
            carrierOrLine = "快速エアポート99号",
            eventDate = "2026-12-20",
            startTime = "11:40",
            endTime = "12:18",
            checkInTime = "",
            checkOutTime = "",
            origin = "新千歳空港駅",
            destination = "札幌",
            bookingReference = "",
            seat = "3号車 4B",
            gate = "",
            qrPayload = null,
            qrFormat = null,
            journeyGroupId = "journey_sample_1",
            transferPoint = linkInfo.transferPoint,
            transferWaitMinutes = linkInfo.waitMinutes,
            sourceType = ImportEntryType.TEXT.name,
            rawExtractedText = "",
            notes = "",
        )

        val groups = TripScheduleLogic.groupJourneys(listOf(leg1, leg2))
        assertEquals(1, groups.size)
        assertEquals(2, groups.first().legs.size)
        assertEquals(listOf("CTS"), groups.first().transferPoints)
        assertEquals(35, groups.first().totalWaitMinutes)
    }

    @Test
    fun widgetNextSelectionTransitionsAcrossTimeBoundaries() {
        val tz = TimeZone.getTimeZone("Asia/Tokyo")
        val flightLeg = TripEventEntity(
            id = 10L,
            kind = EventKind.TRANSIT.name,
            transitSubtype = TransitSubtype.FLIGHT.name,
            title = "SM105",
            carrierOrLine = "SM105",
            eventDate = "2026-12-20",
            startTime = "09:30",
            endTime = "11:05",
            checkInTime = "",
            checkOutTime = "",
            origin = "HND",
            destination = "CTS",
            bookingReference = "SMX774",
            seat = "14A",
            gate = "12B",
            qrPayload = "M1SAMPLE/TARO         EZZZ999 HNDCTSSM 0105 354Y014A0042 100",
            qrFormat = "IATA_BCBP",
            journeyGroupId = "j1",
            transferPoint = "",
            transferWaitMinutes = null,
            sourceType = ImportEntryType.QR_CAMERA.name,
            rawExtractedText = "",
            notes = "",
        )
        val railTransfer = TripEventEntity(
            id = 11L,
            kind = EventKind.TRANSFER.name,
            transitSubtype = TransitSubtype.RAIL.name,
            title = "サンプル特急1号",
            carrierOrLine = "サンプル特急1号",
            eventDate = "2026-12-20",
            startTime = "11:40",
            endTime = "12:18",
            checkInTime = "",
            checkOutTime = "",
            origin = "CTS",
            destination = "札幌",
            bookingReference = "",
            seat = "",
            gate = "",
            qrPayload = null,
            qrFormat = null,
            journeyGroupId = "j1",
            transferPoint = "CTS",
            transferWaitMinutes = 35,
            sourceType = ImportEntryType.TEXT.name,
            rawExtractedText = "",
            notes = "",
        )
        val hotel = TripEventEntity(
            id = 12L,
            kind = EventKind.LODGING.name,
            transitSubtype = TransitSubtype.OTHER.name,
            title = "サンプル駅前ホテル",
            carrierOrLine = "サンプル駅前ホテル",
            eventDate = "2026-12-20",
            startTime = "",
            endTime = "",
            checkInTime = "15:00",
            checkOutTime = "10:00",
            origin = "",
            destination = "",
            bookingReference = "HTL-8891",
            seat = "",
            gate = "",
            qrPayload = null,
            qrFormat = null,
            journeyGroupId = null,
            transferPoint = "",
            transferWaitMinutes = null,
            sourceType = ImportEntryType.TEXT.name,
            rawExtractedText = "",
            notes = "",
        )
        val events = listOf(flightLeg, railTransfer, hotel)

        // 1) Far before flight (07:00): UPCOMING, next boundary is 08:00 (90 min before 09:30)
        val at0700 = TripScheduleLogic.parseDateTimeMillis("2026-12-20", "07:00", tz)!!
        val sel0700 = TripScheduleLogic.selectNextForWidget(events, at0700, tz)!!
        assertEquals(10L, sel0700.event.id)
        assertEquals(EventDisplayPhase.UPCOMING, sel0700.phase)
        assertFalse(sel0700.showQrProminent)
        assertEquals(TripScheduleLogic.parseDateTimeMillis("2026-12-20", "08:00", tz), sel0700.nextBoundaryMillis)

        // 2) Approaching flight (08:30): APPROACHING -> gate, seat, QR shown prominently
        val at0830 = TripScheduleLogic.parseDateTimeMillis("2026-12-20", "08:30", tz)!!
        val sel0830 = TripScheduleLogic.selectNextForWidget(events, at0830, tz)!!
        assertEquals(10L, sel0830.event.id)
        assertEquals(EventDisplayPhase.APPROACHING, sel0830.phase)
        assertTrue(sel0830.showQrProminent)
        assertTrue(sel0830.primaryHeadline.contains("12B"))
        assertTrue(sel0830.primaryHeadline.contains("14A"))
        assertEquals(TripScheduleLogic.parseDateTimeMillis("2026-12-20", "09:30", tz), sel0830.nextBoundaryMillis)

        // 3) Transfer window after flight lands (11:15): selects railTransfer with transfer hub & wait
        val at1115 = TripScheduleLogic.parseDateTimeMillis("2026-12-20", "11:15", tz)!!
        val sel1115 = TripScheduleLogic.selectNextForWidget(events, at1115, tz)!!
        assertEquals(11L, sel1115.event.id)
        assertEquals(EventDisplayPhase.APPROACHING, sel1115.phase)
        assertEquals("CTS / 待ち 35分", sel1115.transferSummary)

        // 4) After rail arrives (13:00): selects hotel check-in
        val at1300 = TripScheduleLogic.parseDateTimeMillis("2026-12-20", "13:00", tz)!!
        val sel1300 = TripScheduleLogic.selectNextForWidget(events, at1300, tz)!!
        assertEquals(12L, sel1300.event.id)
        assertEquals(EventDisplayPhase.UPCOMING, sel1300.phase)
        assertEquals("IN 15:00", sel1300.timeLabel)

        // 5) After hotel check-in (16:00): IN_PROGRESS -> check-out time badge
        val at1600 = TripScheduleLogic.parseDateTimeMillis("2026-12-20", "16:00", tz)!!
        val sel1600 = TripScheduleLogic.selectNextForWidget(events, at1600, tz)!!
        assertEquals(12L, sel1600.event.id)
        assertEquals(EventDisplayPhase.IN_PROGRESS, sel1600.phase)
        assertEquals("OUT 10:00", sel1600.timeLabel)

        // 6) Past check-out next day (11:00): COMPLETED
        val nextDay1100 = TripScheduleLogic.parseDateTimeMillis("2026-12-21", "11:00", tz)!!
        val selDone = TripScheduleLogic.selectNextForWidget(events, nextDay1100, tz)!!
        assertEquals(EventDisplayPhase.COMPLETED, selDone.phase)
        assertNull(selDone.nextBoundaryMillis)
    }
}
