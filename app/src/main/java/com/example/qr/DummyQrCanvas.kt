package com.example.qr

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TripStage

@Composable
fun DummyQrCanvas(
    stage: TripStage,
    qrPurpose: String,
    qrSampleCode: String,
    modifier: Modifier = Modifier,
) {
    val matrix = remember(stage) { DummyQrPattern.generateMatrix(stage) }
    val moduleColor = MaterialTheme.colorScheme.onSurface
    val accentColor = MaterialTheme.colorScheme.tertiary
    val stampContainer = MaterialTheme.colorScheme.primary
    val stampText = MaterialTheme.colorScheme.onPrimary
    val qrDescription = stringResource(R.string.cd_dummy_qr)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dummy_qr_container"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 228.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White)
                .border(
                    width = 1.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(18.dp),
                )
                .padding(16.dp)
                .semantics { contentDescription = "$qrDescription ($qrSampleCode)" },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val gridSize = DummyQrPattern.GRID_SIZE
                val cellWidth = size.width / gridSize.toFloat()
                val cellHeight = size.height / gridSize.toFloat()
                val gap = (cellWidth * 0.08f).coerceAtLeast(1f)

                for (r in 0 until gridSize) {
                    for (c in 0 until gridSize) {
                        if (matrix[r][c]) {
                            val color = if (r == 2 && c == 2) accentColor else moduleColor
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(c * cellWidth, r * cellHeight),
                                size = Size(cellWidth - gap, cellHeight - gap),
                                cornerRadius = CornerRadius(cellWidth * 0.14f, cellWidth * 0.14f),
                            )
                        }
                    }
                }
            }

            Surface(
                color = stampContainer,
                shape = RoundedCornerShape(8.dp),
                shadowElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.label_dummy_qr),
                        style = MaterialTheme.typography.labelLarge,
                        color = stampText,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "非読取・SAMPLE",
                        style = MaterialTheme.typography.labelSmall,
                        color = stampText.copy(alpha = 0.85f),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = qrSampleCode,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = qrPurpose,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = stringResource(R.string.label_dummy_qr_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
