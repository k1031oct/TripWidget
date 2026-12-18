package com.example.importer

import com.example.data.local.EventKind
import com.example.data.local.ImportEntryType
import com.example.data.local.TransitSubtype
import java.util.Locale

/**
 * Rule-based offline text extractor for Japanese & English travel emails, OCR text, and QR text.
 * Strictly extracts ONLY fields explicitly present in the source text and leaves missing fields blank.
 */
object TripTextExtractor {

    private val fullDateIsoRegex = Regex("""(\d{4})[-/年.](\d{1,2})[-/月.](\d{1,2})日?""")
    private val monthDayJaRegex = Regex("""(?<!\d)(\d{1,2})月(\d{1,2})日""")
    private val flightCodeRegex = Regex("""\b([A-Z]{2}|[A-Z]\d|\d[A-Z]|ANA|JAL|SM)[- ]?(\d{2,4})\b""")
    private val trainNameRegex = Regex("""((?:のぞみ|ひかり|こだま|はやぶさ|こまち|かがやき|つばさ|やまびこ|あずさ|ひたち|サンダーバード|しらさぎ|特急[^\s、,]+|急行[^\s、,]+|快速[^\s、,]+)\s*\d*号?)""")
    private val busNameRegex = Regex("""(高速バス[^\n、,]*|リムジンバス[^\n、,]*|[^\s]*バス\s*\d*便?)""")
    private val hotelNameRegex = Regex("""(?:宿泊先|ホテル名?|施設名|Hotel)\s*[:：]\s*([^\n\r]{2,40})""", RegexOption.IGNORE_CASE)
    private val standaloneHotelLineRegex = Regex("""([^\n\r]*(?:ホテル|旅館|イン|Hotel|Inn|Resort)[^\n\r]{0,25})""", RegexOption.IGNORE_CASE)

    private val routeArrowRegex = Regex("""([^\s→\-ー〜\n():：]+(?:\([^)\n]+\))?)\s*(?:→|->|⇒|ー>|〜|から)\s*([^\s→\-ー〜\n():：]+(?:\([^)\n]+\))?)""")
    private val labeledOriginRegex = Regex("""(?:出発地|乗車駅|出発駅|出発空港|From|DEP)\s*[:：]\s*([^\n\r]+)""", RegexOption.IGNORE_CASE)
    private val labeledDestRegex = Regex("""(?:到着地|降車駅|到着駅|到着空港|To|ARR)\s*[:：]\s*([^\n\r]+)""", RegexOption.IGNORE_CASE)

    private val timeRangeRegex = Regex("""\b([01]?\d|2[0-3]):([0-5]\d)\s*(?:→|->|〜|~|-|ー)\s*([01]?\d|2[0-3]):([0-5]\d)\b""")
    private val depTimeRegex = Regex("""(?:出発(?:時刻)?|発|DEP(?:ARTURE)?)\s*[:：]?\s*([01]?\d|2[0-3]):([0-5]\d)|([01]?\d|2[0-3]):([0-5]\d)\s*発""", RegexOption.IGNORE_CASE)
    private val arrTimeRegex = Regex("""(?:到着(?:時刻)?|着|ARR(?:IVAL)?)\s*[:：]?\s*([01]?\d|2[0-3]):([0-5]\d)|([01]?\d|2[0-3]):([0-5]\d)\s*着""", RegexOption.IGNORE_CASE)
    private val checkInRegex = Regex("""(?:チェックイン|Check-?in|C/I|IN)\s*[:：]?\s*([01]?\d|2[0-3]):([0-5]\d)""", RegexOption.IGNORE_CASE)
    private val checkOutRegex = Regex("""(?:チェックアウト|Check-?out|C/O|OUT)\s*[:：]?\s*([01]?\d|2[0-3]):([0-5]\d)""", RegexOption.IGNORE_CASE)
    private val genericTimeRegex = Regex("""\b([01]?\d|2[0-3]):([0-5]\d)\b""")

    private val bookingRefRegex = Regex("""(?:予約番号|確認番号|照会番号|予約コード|PNR|Confirmation|Booking\s*(?:Ref|Reference|No\.?))\s*[:：# ]*\s*([A-Z0-9-]{4,18})""", RegexOption.IGNORE_CASE)
    private val seatRegex = Regex("""(?:座席(?:番号)?|シート|Seat)\s*[:： ]*\s*([0-9]{1,2}[A-Z](?![A-Z0-9])|[0-9]{1,2}号車\s*[0-9]{1,2}[A-Z]|[A-Z0-9-]{2,10})""", RegexOption.IGNORE_CASE)
    private val gateRegex = Regex("""(?:搭乗口|ゲート|Gate)\s*[:： ]*\s*([A-Z0-9-]{1,8})""", RegexOption.IGNORE_CASE)
    private val labeledTitleRegex = Regex("""(?:タイトル|件名|便名|列車名|施設名)\s*[:：]\s*([^\n\r]+)""")

    fun extractFromText(
        rawText: String,
        entryType: ImportEntryType = ImportEntryType.TEXT,
        qrPayload: String? = null,
        qrFormat: String? = null,
    ): TripDraft {
        val cleaned = rawText.replace("\r\n", "\n").trim()
        if (cleaned.isEmpty() && qrPayload == null) {
            return TripDraft(entryType = entryType)
        }

        // If QR payload is IATA BCBP, delegate directly to BcbpParser first
        if (qrPayload != null && BcbpParser.isLikelyBcbp(qrPayload)) {
            BcbpParser.parse(qrPayload)?.let { parsed ->
                return BcbpParser.toTripDraft(parsed, entryType)
            }
        }

        val extracted = linkedSetOf<String>()

        // Detect kind & transit subtype strictly from cues in text
        val hasLodgingCue = Regex("""チェックイン|チェックアウト|check-?in|check-?out|ホテル|旅館|宿泊|泊""", RegexOption.IGNORE_CASE).containsMatchIn(cleaned)
        val hasExplicitCheckInOut = Regex("""チェックイン|チェックアウト|check-?in|check-?out""", RegexOption.IGNORE_CASE).containsMatchIn(cleaned)
        val hasFlightCue = Regex("""便名|航空|フライト|搭乗口|ゲート|保安検査|空港|flight|boarding|gate|\b(?:NH|JL|ANA|JAL|SM)\s?-?\d{2,4}\b""", RegexOption.IGNORE_CASE).containsMatchIn(cleaned)
        val hasRailCue = Regex("""新幹線|列車|号車|指定席|乗車駅|降車駅|出発駅|到着駅|のぞみ|ひかり|こだま|はやぶさ|JR|特急""").containsMatchIn(cleaned)
        val hasBusCue = Regex("""高速バス|リムジンバス|バス停|バスターミナル""").containsMatchIn(cleaned)

        val (suggestedKind, transitSubtype) = when {
            (hasLodgingCue && !hasFlightCue && !hasRailCue) || (hasExplicitCheckInOut && !hasFlightCue) ->
                EventKind.LODGING to TransitSubtype.OTHER
            hasFlightCue -> EventKind.TRANSIT to TransitSubtype.FLIGHT
            hasRailCue -> EventKind.TRANSIT to TransitSubtype.RAIL
            hasBusCue -> EventKind.TRANSIT to TransitSubtype.BUS
            else -> EventKind.OTHER to TransitSubtype.OTHER
        }

        // Date
        val eventDate = fullDateIsoRegex.find(cleaned)?.let { m ->
            val y = m.groupValues[1].toIntOrNull()
            val mo = m.groupValues[2].toIntOrNull()
            val d = m.groupValues[3].toIntOrNull()
            if (y != null && mo in 1..12 && d in 1..31) {
                String.format(Locale.US, "%04d-%02d-%02d", y, mo, d)
            } else {
                ""
            }
        } ?: monthDayJaRegex.find(cleaned)?.let { m ->
            "${m.groupValues[1]}月${m.groupValues[2]}日"
        } ?: ""
        if (eventDate.isNotBlank()) extracted += "eventDate"

        // Check-in / Check-out
        val checkInTime = checkInRegex.find(cleaned)?.let { formatHm(it.groupValues[1], it.groupValues[2]) } ?: ""
        val checkOutTime = checkOutRegex.find(cleaned)?.let { formatHm(it.groupValues[1], it.groupValues[2]) } ?: ""
        if (checkInTime.isNotBlank()) extracted += "checkInTime"
        if (checkOutTime.isNotBlank()) extracted += "checkOutTime"

        // Start / End time
        var startTime = ""
        var endTime = ""
        val rangeMatch = timeRangeRegex.find(cleaned)
        if (rangeMatch != null) {
            startTime = formatHm(rangeMatch.groupValues[1], rangeMatch.groupValues[2])
            endTime = formatHm(rangeMatch.groupValues[3], rangeMatch.groupValues[4])
        } else {
            depTimeRegex.find(cleaned)?.let { m ->
                val h = m.groupValues[1].ifBlank { m.groupValues[3] }
                val min = m.groupValues[2].ifBlank { m.groupValues[4] }
                startTime = formatHm(h, min)
            }
            arrTimeRegex.find(cleaned)?.let { m ->
                val h = m.groupValues[1].ifBlank { m.groupValues[3] }
                val min = m.groupValues[2].ifBlank { m.groupValues[4] }
                endTime = formatHm(h, min)
            }
            if (startTime.isBlank() && suggestedKind != EventKind.LODGING) {
                genericTimeRegex.find(cleaned)?.let { m ->
                    startTime = formatHm(m.groupValues[1], m.groupValues[2])
                }
            }
        }
        if (startTime.isNotBlank()) extracted += "startTime"
        if (endTime.isNotBlank()) extracted += "endTime"

        // Origin & Destination
        var origin = labeledOriginRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        var destination = labeledDestRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        if (origin.isBlank() && destination.isBlank()) {
            routeArrowRegex.find(cleaned)?.let { m ->
                val candOrig = m.groupValues[1].trim()
                val candDest = m.groupValues[2].trim()
                // Exclude time ranges accidentally matched as route
                if (!candOrig.matches(Regex("""\d{1,2}:\d{2}""")) && !candDest.matches(Regex("""\d{1,2}:\d{2}"""))) {
                    origin = candOrig
                    destination = candDest
                }
            }
        }
        if (origin.isNotBlank()) extracted += "origin"
        if (destination.isNotBlank()) extracted += "destination"

        // Carrier / Flight / Train / Facility
        val carrierOrLine = when (suggestedKind) {
            EventKind.LODGING -> {
                hotelNameRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim()
                    ?: standaloneHotelLineRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim()
                    ?: ""
            }
            EventKind.TRANSIT -> when (transitSubtype) {
                TransitSubtype.FLIGHT -> flightCodeRegex.find(cleaned)?.let { m ->
                    "${m.groupValues[1]}${m.groupValues[2]}"
                } ?: labeledTitleRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                TransitSubtype.RAIL -> trainNameRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim()
                    ?: labeledTitleRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                TransitSubtype.BUS -> busNameRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim()
                    ?: labeledTitleRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                TransitSubtype.OTHER -> labeledTitleRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            }
            else -> labeledTitleRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        }
        if (carrierOrLine.isNotBlank()) extracted += "carrierOrLine"

        // Title: use explicit title/carrier or concise route only from extracted strings
        val title = when {
            carrierOrLine.isNotBlank() && origin.isNotBlank() && destination.isNotBlank() ->
                "$carrierOrLine ($origin→$destination)"
            carrierOrLine.isNotBlank() -> carrierOrLine
            origin.isNotBlank() && destination.isNotBlank() -> "$origin → $destination"
            cleaned.startsWith("http://", ignoreCase = true) || cleaned.startsWith("https://", ignoreCase = true) ->
                cleaned.take(48)
            else -> ""
        }
        if (title.isNotBlank()) extracted += "title"

        val bookingReference = bookingRefRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        if (bookingReference.isNotBlank()) extracted += "bookingReference"

        val seat = seatRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        if (seat.isNotBlank()) extracted += "seat"

        val gate = gateRegex.find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        if (gate.isNotBlank()) extracted += "gate"

        val notes = if (qrPayload != null && title.isBlank()) cleaned else ""

        return TripDraft(
            entryType = entryType,
            suggestedKind = suggestedKind,
            transitSubtype = transitSubtype,
            title = title,
            carrierOrLine = carrierOrLine,
            eventDate = eventDate,
            startTime = startTime,
            endTime = endTime,
            checkInTime = checkInTime,
            checkOutTime = checkOutTime,
            origin = origin,
            destination = destination,
            bookingReference = bookingReference,
            seat = seat,
            gate = gate,
            qrPayload = qrPayload,
            qrFormat = qrFormat,
            rawExtractedText = cleaned,
            notes = notes,
            extractedFields = extracted,
        )
    }

    private fun formatHm(hourStr: String, minStr: String): String {
        val h = hourStr.toIntOrNull() ?: return ""
        val m = minStr.toIntOrNull() ?: return ""
        if (h !in 0..23 || m !in 0..59) return ""
        return String.format(Locale.US, "%02d:%02d", h, m)
    }
}
