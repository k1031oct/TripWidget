package com.example.importer

import com.example.data.local.EventKind
import com.example.data.local.ImportEntryType
import com.example.data.local.TransitSubtype

data class TripDraft(
    val entryType: ImportEntryType = ImportEntryType.TEXT,
    val suggestedKind: EventKind = EventKind.TRANSIT,
    val transitSubtype: TransitSubtype = TransitSubtype.FLIGHT,
    val title: String = "",
    val carrierOrLine: String = "",
    val eventDate: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val checkInTime: String = "",
    val checkOutTime: String = "",
    val origin: String = "",
    val destination: String = "",
    val bookingReference: String = "",
    val seat: String = "",
    val gate: String = "",
    val qrPayload: String? = null,
    val qrFormat: String? = null,
    val transferPoint: String = "",
    val transferWaitMinutesText: String = "",
    val linkedLegId: Long? = null,
    val rawExtractedText: String = "",
    val notes: String = "",
    val extractedFields: Set<String> = emptySet(),
)
