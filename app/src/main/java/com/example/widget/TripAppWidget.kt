package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.MainActivity
import com.example.data.SampleTripData
import com.example.data.TripStage
import com.example.data.TripStageContent
import com.example.data.TripStageRepository
import com.example.data.local.TripDatabase
import com.example.logic.EventDisplayPhase
import com.example.logic.NextWidgetSelection
import com.example.logic.StageSuggestionLogic
import com.example.logic.TripScheduleLogic
import com.example.qr.DummyQrPattern
import com.example.qr.QrBitmapRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TripAppWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val nowMillis = System.currentTimeMillis()
        val realEvents = withContext(Dispatchers.IO) {
            TripDatabase.getInstance(context).tripEventDao().getAllOnce()
        }

        if (realEvents.isNotEmpty()) {
            val selection = TripScheduleLogic.selectNextForWidget(
                events = realEvents,
                nowMillis = nowMillis,
            )
            if (selection != null) {
                WidgetUpdateScheduler.scheduleNextBoundary(context, selection.nextBoundaryMillis)
                val qrBitmap = withContext(Dispatchers.Default) {
                    selection.event.qrPayload?.takeIf { it.isNotBlank() }?.let { payload ->
                        QrBitmapRenderer.renderPayloadBitmap(payload, sizePx = 190)
                    }
                }
                provideContent {
                    GlanceTheme {
                        RealTripWidgetContent(
                            selection = selection,
                            qrBitmap = qrBitmap,
                        )
                    }
                }
                return
            }
        }

        // Fallback to existing 5-stage dummy prototype when no real schedule items exist
        val stageRepository = TripStageRepository(context)
        val snapshot = withContext(Dispatchers.IO) {
            stageRepository.readSelectionSnapshot()
        }
        val suggestion = StageSuggestionLogic.suggestForCurrentTime()
        val activeStage = StageSuggestionLogic.resolveActiveStage(
            manualOverride = snapshot.manualOverrideStage,
            suggestion = suggestion,
        )
        val isManualOverride = snapshot.manualOverrideStage != null
        val content = SampleTripData.contentFor(activeStage)
        val qrBitmap = withContext(Dispatchers.Default) {
            DummyQrPattern.renderBitmap(stage = activeStage, sizePx = 180)
        }

        provideContent {
            GlanceTheme {
                SampleTripWidgetContent(
                    stage = activeStage,
                    content = content,
                    isManualOverride = isManualOverride,
                    qrBitmap = qrBitmap,
                )
            }
        }
    }

    companion object {
        const val EXTRA_STAGE_ID = "com.example.widget.EXTRA_STAGE_ID"
        const val EXTRA_EVENT_ID = "com.example.widget.EXTRA_EVENT_ID"
        val STAGE_ID_KEY: ActionParameters.Key<String> = ActionParameters.Key(EXTRA_STAGE_ID)
        val EVENT_ID_KEY: ActionParameters.Key<Long> = ActionParameters.Key(EXTRA_EVENT_ID)
    }
}

@Composable
private fun RealTripWidgetContent(
    selection: NextWidgetSelection,
    qrBitmap: Bitmap?,
) {
    val phaseLabel = when (selection.phase) {
        EventDisplayPhase.APPROACHING -> "まもなく"
        EventDisplayPhase.IN_PROGRESS -> "進行中"
        EventDisplayPhase.UPCOMING -> "次の予定"
        EventDisplayPhase.COMPLETED -> "完了"
    }
    val openAppAction = actionStartActivity<MainActivity>(
        parameters = actionParametersOf(TripAppWidget.EVENT_ID_KEY to selection.event.id),
    )

    WidgetCardShell(
        headerLeft = "${selection.event.eventKind.label} • $phaseLabel",
        headerTag = if (selection.showQrProminent) "QR提示" else "LOCAL",
        headerRight = selection.timeLabel,
        nextHeadline = selection.primaryHeadline,
        subLine = selection.secondaryDetail,
        qrBitmap = qrBitmap,
        qrCaption = if (qrBitmap != null) {
            if (selection.showQrProminent) "搭乗・提示QR" else "保存済QR"
        } else {
            selection.event.eventKind.label
        },
        openAppAction = openAppAction,
        emptyQrLabel = if (selection.event.bookingReference.isNotBlank()) {
            selection.event.bookingReference
        } else {
            selection.event.eventKind.label
        },
    )
}

@Composable
private fun SampleTripWidgetContent(
    stage: TripStage,
    content: TripStageContent,
    isManualOverride: Boolean,
    qrBitmap: Bitmap,
) {
    val openAppAction = actionStartActivity<MainActivity>(
        parameters = actionParametersOf(TripAppWidget.STAGE_ID_KEY to stage.id),
    )

    WidgetCardShell(
        headerLeft = "${stage.stepNumber}/5 ${stage.label}",
        headerTag = if (isManualOverride) "DUMMY • 手動" else "DUMMY • 自動",
        headerRight = content.keyTimeLabel,
        nextHeadline = content.nextNeededTitle,
        subLine = content.widgetSubLine,
        qrBitmap = qrBitmap,
        qrCaption = "DUMMY QR",
        openAppAction = openAppAction,
        emptyQrLabel = "DUMMY",
    )
}

@Composable
private fun WidgetCardShell(
    headerLeft: String,
    headerTag: String,
    headerRight: String,
    nextHeadline: String,
    subLine: String,
    qrBitmap: Bitmap?,
    qrCaption: String,
    openAppAction: Action,
    emptyQrLabel: String,
) {
    val surfaceBg = ColorProvider(day = Color(0xFFF7F9FC), night = Color(0xFF132030))
    val headerBg = ColorProvider(day = Color(0xFF16324F), night = Color(0xFF0C1A2B))
    val nextBoxBg = ColorProvider(day = Color(0xFFFFF3EB), night = Color(0xFF2D1F18))
    val accentColor = ColorProvider(day = Color(0xFFD95D24), night = Color(0xFFFF9B6A))
    val onSurfacePrimary = ColorProvider(day = Color(0xFF111C2D), night = Color(0xFFF0F4FA))
    val onSurfaceMuted = ColorProvider(day = Color(0xFF4B5E75), night = Color(0xFFA7B8CC))
    val badgeText = ColorProvider(day = Color.White, night = Color.White)
    val tagBg = ColorProvider(day = Color(0xFF2A4A6B), night = Color(0xFF1F3854))

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(surfaceBg)
            .cornerRadius(20.dp)
            .clickable(openAppAction),
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(headerBg)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = headerLeft,
                style = TextStyle(
                    color = badgeText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Box(
                modifier = GlanceModifier
                    .background(tagBg)
                    .cornerRadius(6.dp)
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text(
                    text = headerTag,
                    style = TextStyle(
                        color = badgeText,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = headerRight,
                style = TextStyle(
                    color = ColorProvider(day = Color(0xFFFFD494), night = Color(0xFFFFD494)),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }

        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = GlanceModifier
                        .background(nextBoxBg)
                        .cornerRadius(8.dp)
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .fillMaxWidth(),
                ) {
                    Column {
                        Text(
                            text = "次に必要な情報",
                            style = TextStyle(
                                color = accentColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = nextHeadline,
                            maxLines = 2,
                            style = TextStyle(
                                color = onSurfacePrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(5.dp))

                Text(
                    text = subLine,
                    maxLines = 1,
                    style = TextStyle(
                        color = onSurfaceMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }

            Spacer(modifier = GlanceModifier.width(10.dp))

            if (qrBitmap != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        provider = ImageProvider(qrBitmap),
                        contentDescription = qrCaption,
                        contentScale = ContentScale.Fit,
                        modifier = GlanceModifier
                            .size(64.dp)
                            .cornerRadius(8.dp),
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = qrCaption,
                        style = TextStyle(
                            color = onSurfaceMuted,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            } else {
                Box(
                    modifier = GlanceModifier
                        .size(64.dp)
                        .background(nextBoxBg)
                        .cornerRadius(10.dp)
                        .padding(6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = emptyQrLabel,
                        maxLines = 2,
                        style = TextStyle(
                            color = accentColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }
    }
}
