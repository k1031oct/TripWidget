package com.example.importer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class QrScanOutcome(
    val rawPayload: String,
    val formatLabel: String,
)

/**
 * On-device ML Kit OCR (Image & PDF via PdfRenderer) and ML Kit Barcode/QR detection.
 * Runs 100% locally with bundled ML Kit models and zero network calls.
 */
object OnDeviceMediaProcessor {

    private const val MAX_PDF_PAGES = 5

    suspend fun extractTextFromImageUri(context: Context, uri: Uri): String =
        withContext(Dispatchers.IO) {
            val image = InputImage.fromFilePath(context, uri)
            recognizeBitmapOrInputImage(image)
        }

    suspend fun extractTextFromPdfUri(context: Context, uri: Uri): String =
        withContext(Dispatchers.IO) {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: throw IllegalStateException("PDFファイルを開けませんでした")

            val pageTexts = mutableListOf<String>()
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val pageCount = renderer.pageCount.coerceAtMost(MAX_PDF_PAGES)
                    for (pageIndex in 0 until pageCount) {
                        renderer.openPage(pageIndex).use { page ->
                            val scale = 2
                            val width = (page.width * scale).coerceIn(720, 2200)
                            val height = (page.height * scale).coerceIn(960, 3000)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            try {
                                val canvas = Canvas(bitmap)
                                canvas.drawColor(Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val text = recognizeBitmapOrInputImage(InputImage.fromBitmap(bitmap, 0))
                                if (text.isNotBlank()) {
                                    pageTexts += text
                                }
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                }
            }
            pageTexts.joinToString("\n")
        }

    suspend fun detectQrFromImageUri(context: Context, uri: Uri): QrScanOutcome? =
        withContext(Dispatchers.IO) {
            val image = InputImage.fromFilePath(context, uri)
            val options = BarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                    Barcode.FORMAT_QR_CODE,
                    Barcode.FORMAT_AZTEC,
                    Barcode.FORMAT_PDF417,
                )
                .build()
            val scanner = BarcodeScanning.getClient(options)
            try {
                val barcodes = scanner.process(image).awaitResult()
                val first = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() } ?: return@withContext null
                val raw = first.rawValue.orEmpty()
                val formatLabel = if (BcbpParser.isLikelyBcbp(raw)) "IATA_BCBP" else "QR_TEXT"
                QrScanOutcome(rawPayload = raw, formatLabel = formatLabel)
            } finally {
                scanner.close()
            }
        }

    private suspend fun recognizeBitmapOrInputImage(image: InputImage): String {
        val recognizer = TextRecognition.getClient(
            JapaneseTextRecognizerOptions.Builder().build(),
        )
        return try {
            recognizer.process(image).awaitResult().text
        } finally {
            recognizer.close()
        }
    }

    private suspend fun <T> Task<T>.awaitResult(): T =
        suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { result ->
                if (continuation.isActive) {
                    continuation.resume(result)
                }
            }
            addOnFailureListener { error ->
                if (continuation.isActive) {
                    continuation.resumeWithException(error)
                }
            }
        }
}
