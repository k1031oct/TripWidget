package com.example.importer

import com.example.data.local.EventKind
import com.example.data.local.TransitSubtype
import java.util.Calendar
import java.util.Locale

data class BcbpLeg(
    val bookingReference: String,
    val origin: String,
    val destination: String,
    val carrier: String,
    val flightNumber: String,
    val julianDay: Int,
    val eventDate: String,
    val compartmentCode: String,
    val seat: String,
    val sequenceNumber: String,
)

data class BcbpParseResult(
    val legCount: Int,
    val passengerLabel: String,
    val legs: List<BcbpLeg>,
    val rawPayload: String,
)

/**
 * Offline parser for IATA Resolution 792 Bar Coded Boarding Pass (BCBP) payloads.
 * Strictly extracts only fields encoded in the BCBP payload and never guesses missing times/gates.
 */
object BcbpParser {

    fun isLikelyBcbp(raw: String): Boolean {
        val normalized = raw.trimEnd('\r', '\n')
        if (normalized.length < 58) return false
        if (normalized[0] != 'M') return false
        val legs = normalized[1].digitToIntOrNull() ?: return false
        return legs in 1..9
    }

    fun parse(
        rawPayload: String,
        referenceYear: Int = Calendar.getInstance().get(Calendar.YEAR),
    ): BcbpParseResult? {
        val raw = rawPayload.trimEnd('\r', '\n')
        if (!isLikelyBcbp(raw)) return null

        val legCount = raw[1].digitToIntOrNull() ?: return null
        val passengerLabel = raw.substring(2, 22).trim()
        val legs = mutableListOf<BcbpLeg>()

        var cursor = 23
        for (index in 0 until legCount) {
            // Each mandatory leg block after format+count+name+eticket is 37 chars:
            // PNR(7) + Origin(3) + Dest(3) + Carrier(3) + Flight(5) + Julian(3) + Comp(1) + Seat(4) + Seq(5) + Status(1) + VarSize(2) = 37
            if (cursor + 37 > raw.length) break

            val pnr = raw.substring(cursor, cursor + 7).trim()
            val origin = raw.substring(cursor + 7, cursor + 10).trim()
            val dest = raw.substring(cursor + 10, cursor + 13).trim()
            val carrier = raw.substring(cursor + 13, cursor + 16).trim()
            val flightNumRaw = raw.substring(cursor + 16, cursor + 21).trim()
            val julianStr = raw.substring(cursor + 21, cursor + 24).trim()
            val compartment = raw.substring(cursor + 24, cursor + 25).trim()
            val seatRaw = raw.substring(cursor + 25, cursor + 29).trim()
            val seqRaw = raw.substring(cursor + 29, cursor + 34).trim()
            // status at cursor + 34
            val varSizeHex = raw.substring(cursor + 35, cursor + 37)
            val varSize = varSizeHex.toIntOrNull(16) ?: 0

            val julianDay = julianStr.toIntOrNull() ?: 0
            val formattedDate = julianDayToDate(julianDay, referenceYear)
            val normalizedSeat = normalizeSeat(seatRaw)
            val normalizedFlight = normalizeFlightCode(carrier, flightNumRaw)

            legs += BcbpLeg(
                bookingReference = pnr,
                origin = origin,
                destination = dest,
                carrier = carrier,
                flightNumber = normalizedFlight,
                julianDay = julianDay,
                eventDate = formattedDate,
                compartmentCode = compartment,
                seat = normalizedSeat,
                sequenceNumber = seqRaw,
            )

            cursor += 37 + varSize.coerceAtLeast(0)
            // Skip optional repeated E-ticket flag if present on subsequent legs
            if (index + 1 < legCount && cursor < raw.length && raw[cursor] == 'E') {
                cursor += 1
            }
        }

        if (legs.isEmpty()) return null

        return BcbpParseResult(
            legCount = legCount,
            passengerLabel = passengerLabel,
            legs = legs,
            rawPayload = rawPayload,
        )
    }

    fun toTripDraft(
        result: BcbpParseResult,
        entryType: com.example.data.local.ImportEntryType,
    ): TripDraft {
        val primary = result.legs.first()
        val extracted = linkedSetOf<String>()

        if (primary.flightNumber.isNotBlank()) {
            extracted += "carrierOrLine"
            extracted += "title"
        }
        if (primary.eventDate.isNotBlank()) extracted += "eventDate"
        if (primary.origin.isNotBlank()) extracted += "origin"
        if (primary.destination.isNotBlank()) extracted += "destination"
        if (primary.bookingReference.isNotBlank()) extracted += "bookingReference"
        if (primary.seat.isNotBlank()) extracted += "seat"

        val title = listOf(primary.flightNumber, listOf(primary.origin, primary.destination).filter { it.isNotBlank() }.joinToString("→"))
            .filter { it.isNotBlank() }
            .joinToString(" ")

        val notesParts = buildList {
            add("IATA BCBP 搭乗券QR (${result.legCount}区間)")
            if (primary.sequenceNumber.isNotBlank()) add("SEQ: ${primary.sequenceNumber}")
            if (primary.compartmentCode.isNotBlank()) add("CLASS: ${primary.compartmentCode}")
            if (result.legs.size > 1) {
                val followUp = result.legs.drop(1).joinToString(" / ") {
                    "${it.flightNumber} ${it.origin}→${it.destination} (${it.seat})"
                }
                add("後続区間: $followUp")
            }
        }

        return TripDraft(
            entryType = entryType,
            suggestedKind = EventKind.TRANSIT,
            transitSubtype = TransitSubtype.FLIGHT,
            title = title,
            carrierOrLine = primary.flightNumber,
            eventDate = primary.eventDate,
            startTime = "", // Never guess departure time if not encoded in BCBP
            endTime = "",
            checkInTime = "",
            checkOutTime = "",
            origin = primary.origin,
            destination = primary.destination,
            bookingReference = primary.bookingReference,
            seat = primary.seat,
            gate = "", // Standard mandatory BCBP does not carry gate
            qrPayload = result.rawPayload,
            qrFormat = "IATA_BCBP",
            rawExtractedText = result.rawPayload,
            notes = notesParts.joinToString(" / "),
            extractedFields = extracted,
        )
    }

    private fun normalizeFlightCode(carrier: String, flightNumber: String): String {
        val cleanNum = flightNumber.trimStart('0').ifBlank { flightNumber }
        return if (carrier.isNotBlank() && cleanNum.isNotBlank()) {
            "$carrier$cleanNum"
        } else {
            (carrier + cleanNum).trim()
        }
    }

    private fun normalizeSeat(rawSeat: String): String {
        if (rawSeat.isBlank() || rawSeat == "0000" || rawSeat == "INF") return ""
        val trimmed = rawSeat.trim()
        return trimmed.trimStart('0').ifBlank { trimmed }
    }

    fun julianDayToDate(julianDay: Int, year: Int): String {
        if (julianDay !in 1..366) return ""
        val cal = Calendar.getInstance(Locale.US).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.DAY_OF_YEAR, julianDay)
        }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
    }
}
