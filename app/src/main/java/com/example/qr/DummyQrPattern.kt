package com.example.qr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.data.TripStage

/**
 * Deterministic on-device non-scannable DUMMY QR generator.
 * Uses a non-standard 17x17 matrix (real QR codes begin at 21x21) and overlays a bold
 * "DUMMY" center stamp so it is clearly visual-only and impossible to scan as a real code.
 */
object DummyQrPattern {
    const val GRID_SIZE = 17

    fun generateMatrix(stage: TripStage): List<BooleanArray> {
        val grid = List(GRID_SIZE) { BooleanArray(GRID_SIZE) { false } }

        // Draw 3 simplified finder-like corner squares (5x5 instead of real QR 7x7)
        drawCornerMarker(grid, startRow = 0, startCol = 0)
        drawCornerMarker(grid, startRow = 0, startCol = GRID_SIZE - 5)
        drawCornerMarker(grid, startRow = GRID_SIZE - 5, startCol = 0)

        // Deterministic pseudo-pattern per stage
        var seed = (stage.stepNumber * 73856093) xor 0x2F6E2B1
        for (row in 0 until GRID_SIZE) {
            for (col in 0 until GRID_SIZE) {
                if (isInCornerArea(row, col) || isInCenterStampArea(row, col)) {
                    continue
                }
                seed = seed * 1664525 + 1013904223
                val bit = ((seed ushr 24) + row * 7 + col * 13 + stage.stepNumber) % 3 != 0
                grid[row][col] = bit
            }
        }
        return grid
    }

    private fun drawCornerMarker(grid: List<BooleanArray>, startRow: Int, startCol: Int) {
        for (r in 0 until 5) {
            for (c in 0 until 5) {
                val isBorder = r == 0 || r == 4 || c == 0 || c == 4
                val isCenter = r == 2 && c == 2
                grid[startRow + r][startCol + c] = isBorder || isCenter
            }
        }
    }

    private fun isInCornerArea(row: Int, col: Int): Boolean {
        val topLeft = row < 6 && col < 6
        val topRight = row < 6 && col >= GRID_SIZE - 6
        val bottomLeft = row >= GRID_SIZE - 6 && col < 6
        return topLeft || topRight || bottomLeft
    }

    fun isInCenterStampArea(row: Int, col: Int): Boolean {
        return row in 6..10 && col in 3..13
    }

    /**
     * Renders a crisp compact Bitmap for Jetpack Glance ImageProvider.
     * Kept compact (default 180x180) to stay well within RemoteViews bitmap memory budgets.
     */
    fun renderBitmap(stage: TripStage, sizePx: Int = 180): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.02f
        }
        val modulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111C2D")
            style = Paint.Style.FILL
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D95D24")
            style = Paint.Style.FILL
        }
        val stampBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#16324F")
            style = Paint.Style.FILL
        }
        val stampTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = sizePx * 0.145f
        }

        val outerRect = RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())
        canvas.drawRoundRect(outerRect, sizePx * 0.08f, sizePx * 0.08f, bgPaint)
        canvas.drawRoundRect(
            RectF(2f, 2f, sizePx - 2f, sizePx - 2f),
            sizePx * 0.07f,
            sizePx * 0.07f,
            borderPaint,
        )

        val padding = sizePx * 0.10f
        val drawableSize = sizePx - padding * 2f
        val cell = drawableSize / GRID_SIZE.toFloat()
        val matrix = generateMatrix(stage)

        for (r in 0 until GRID_SIZE) {
            for (c in 0 until GRID_SIZE) {
                if (matrix[r][c]) {
                    val left = padding + c * cell
                    val top = padding + r * cell
                    val paint = if (r == 2 && c == 2) accentPaint else modulePaint
                    canvas.drawRect(left, top, left + cell - 0.5f, top + cell - 0.5f, paint)
                }
            }
        }

        // Center DUMMY stamp clearly signaling non-scannable sample
        val stampW = sizePx * 0.66f
        val stampH = sizePx * 0.24f
        val stampRect = RectF(
            (sizePx - stampW) / 2f,
            (sizePx - stampH) / 2f,
            (sizePx + stampW) / 2f,
            (sizePx + stampH) / 2f,
        )
        canvas.drawRoundRect(stampRect, sizePx * 0.04f, sizePx * 0.04f, stampBgPaint)
        val textBaseline = stampRect.centerY() - (stampTextPaint.descent() + stampTextPaint.ascent()) / 2f
        canvas.drawText("DUMMY", stampRect.centerX(), textBaseline, stampTextPaint)

        return bitmap
    }
}
