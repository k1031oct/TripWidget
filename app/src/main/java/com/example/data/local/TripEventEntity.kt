package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class EventKind(val label: String) {
    TRANSIT("移動"),
    TRANSFER("乗り換え"),
    LODGING("宿泊"),
    OTHER("その他");

    companion object {
        fun fromName(value: String?): EventKind =
            entries.firstOrNull { it.name == value } ?: OTHER
    }
}

enum class TransitSubtype(val label: String) {
    FLIGHT("フライト"),
    RAIL("鉄道"),
    BUS("バス"),
    OTHER("その他移動");

    companion object {
        fun fromName(value: String?): TransitSubtype =
            entries.firstOrNull { it.name == value } ?: OTHER
    }
}

enum class ImportEntryType(val label: String) {
    TEXT("テキスト"),
    IMAGE_OCR("画像OCR"),
    PDF_OCR("PDF OCR"),
    QR_CAMERA("QRカメラ"),
    QR_IMAGE("QR画像"),
}

@Entity(tableName = "trip_events")
data class TripEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val kind: String,
    val transitSubtype: String,
    val title: String,
    val carrierOrLine: String,
    val eventDate: String,       // YYYY-MM-DD or ""
    val startTime: String,       // HH:mm or ""
    val endTime: String,         // HH:mm or ""
    val checkInTime: String,     // HH:mm or "" (lodging)
    val checkOutTime: String,    // HH:mm or "" (lodging)
    val origin: String,
    val destination: String,
    val bookingReference: String,
    val seat: String,
    val gate: String,
    val qrPayload: String?,      // Preserved raw QR payload (BCBP or text/URL)
    val qrFormat: String?,       // e.g. "IATA_BCBP", "QR_TEXT"
    val journeyGroupId: String?, // Groups consecutive transit legs + transfers into one journey
    val transferPoint: String,   // Hub/station/airport name for transfer
    val transferWaitMinutes: Int?,
    val sourceType: String,
    val rawExtractedText: String,
    val notes: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
) {
    val eventKind: EventKind get() = EventKind.fromName(kind)
    val transitKind: TransitSubtype get() = TransitSubtype.fromName(transitSubtype)
}
