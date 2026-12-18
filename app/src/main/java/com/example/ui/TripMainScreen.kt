package com.example.ui

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FlightLand
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TripDetailField
import com.example.data.TripStage
import com.example.data.TripStageContent
import com.example.data.local.EventKind
import com.example.data.local.TripEventEntity
import com.example.importer.TripDraft
import com.example.logic.EventDisplayPhase
import com.example.logic.NextWidgetSelection
import com.example.qr.DummyQrCanvas
import com.example.qr.RealQrDisplay
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun TripMainScreen(
    uiState: TripUiState,
    onSelectChannel: (ImportEntryChannel) -> Unit,
    onPasteTextChanged: (String) -> Unit,
    onExtractFromText: () -> Unit,
    onImageSelectedForOcr: (Uri) -> Unit,
    onPdfSelectedForOcr: (Uri) -> Unit,
    onImageSelectedForQr: (Uri) -> Unit,
    onCameraQrCaptured: (String, String) -> Unit,
    onDraftChanged: (TripDraft) -> Unit,
    onChosenKindChanged: (EventKind) -> Unit,
    onGoToImportStep: (ImportStep) -> Unit,
    onConfirmRegisterImport: () -> Unit,
    onResetImportFlow: () -> Unit,
    onDeleteEvent: (Long) -> Unit,
    onToggleSampleMode: (Boolean) -> Unit,
    onSelectStage: (TripStage) -> Unit,
    onUseTimeSuggestion: () -> Unit,
    onRefreshWidgets: () -> Unit,
    onPinWidget: () -> Unit,
) {
    val hasRealData = uiState.registeredEvents.isNotEmpty()
    val showingRealData = hasRealData && !uiState.showSampleMode

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TopHeaderBanner(
                    showingRealData = showingRealData,
                    hasRealData = hasRealData,
                    isManualSample = uiState.manualOverrideStage != null,
                    onToggleSampleMode = onToggleSampleMode,
                )

                // 1. Real prioritized widget preview / detail hero OR sample fallback
                if (showingRealData && uiState.nextSelection != null) {
                    RealNextEventHeroCard(selection = uiState.nextSelection)
                } else {
                    StageSwitcherSection(
                        activeStage = uiState.activeStage,
                        isManualOverride = uiState.manualOverrideStage != null,
                        suggestionReason = uiState.suggestion.reason,
                        onSelectStage = onSelectStage,
                    )

                    AnimatedContent(
                        targetState = uiState.sampleContent,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "stage_content_transition",
                    ) { content ->
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            NextNeededHeroCard(
                                content = content,
                                isManualOverride = uiState.manualOverrideStage != null,
                            )
                            StageDetailsCard(content = content)
                            LargeDummyQrCard(content = content)
                        }
                    }
                }

                // 2. Unified 4-step import flow (single open step, fixed viewpoint)
                UnifiedImportFlowCard(
                    flowState = uiState.importFlow,
                    existingLegs = uiState.registeredEvents,
                    onSelectChannel = onSelectChannel,
                    onPasteTextChanged = onPasteTextChanged,
                    onExtractFromText = onExtractFromText,
                    onImageSelectedForOcr = onImageSelectedForOcr,
                    onPdfSelectedForOcr = onPdfSelectedForOcr,
                    onImageSelectedForQr = onImageSelectedForQr,
                    onCameraQrCaptured = onCameraQrCaptured,
                    onDraftChanged = onDraftChanged,
                    onChosenKindChanged = onChosenKindChanged,
                    onGoToStep = onGoToImportStep,
                    onConfirmRegister = onConfirmRegisterImport,
                    onResetFlow = onResetImportFlow,
                )

                // 3. Registered local itinerary list (with transfer grouping & lodging times)
                if (hasRealData) {
                    RegisteredItineraryCard(
                        events = uiState.registeredEvents,
                        activeEventId = uiState.nextSelection?.event?.id,
                        onDeleteEvent = onDeleteEvent,
                    )
                }

                // 4. Home screen Glance widget controls
                WidgetControlCard(
                    placedWidgetCount = uiState.placedWidgetCount,
                    statusMessage = uiState.statusMessage,
                    launchedFromWidget = uiState.launchedFromWidget,
                    showTimeSuggestionButton = !showingRealData,
                    onUseTimeSuggestion = onUseTimeSuggestion,
                    onRefreshWidgets = onRefreshWidgets,
                    onPinWidget = onPinWidget,
                )

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun TopHeaderBanner(
    showingRealData: Boolean,
    hasRealData: Boolean,
    isManualSample: Boolean,
    onToggleSampleMode: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = when {
                    showingRealData -> "端末内DBの実データを優先表示中（オフライン）"
                    isManualSample -> "サンプル手動確認中（実データ登録で自動切替）"
                    else -> "サンプル行程表示中（下から予定を取り込み可能）"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            Surface(
                color = if (showingRealData) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer
                },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (showingRealData) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                    },
                ),
                modifier = Modifier.testTag("dummy_sample_badge"),
            ) {
                Text(
                    text = if (showingRealData) {
                        stringResource(R.string.badge_local_real)
                    } else {
                        stringResource(R.string.badge_dummy_sample)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (showingRealData) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    },
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }

            if (hasRealData) {
                TextButton(
                    onClick = { onToggleSampleMode(showingRealData) },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = if (showingRealData) "サンプル切替" else "実データへ戻る",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun RealNextEventHeroCard(selection: NextWidgetSelection) {
    val ev = selection.event
    val phaseText = when (selection.phase) {
        EventDisplayPhase.APPROACHING -> "出発・手続き接近中（90分以内）"
        EventDisplayPhase.IN_PROGRESS -> "現在進行中の予定"
        EventDisplayPhase.UPCOMING -> "次に予定されている行動"
        EventDisplayPhase.COMPLETED -> "直近の登録済み予定（完了）"
    }

    val headerBrush = Brush.horizontalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary,
        ),
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("real_next_event_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBrush)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = when (ev.eventKind) {
                            EventKind.LODGING -> Icons.Filled.Hotel
                            EventKind.TRANSFER -> Icons.Filled.SwapHoriz
                            EventKind.TRANSIT -> Icons.Filled.FlightTakeoff
                            EventKind.OTHER -> Icons.Filled.Schedule
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${ev.eventKind.label}  •  $phaseText",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = selection.timeLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Column(modifier = Modifier.padding(16.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PriorityHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.section_next_needed),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = selection.primaryHeadline,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                if (selection.secondaryDetail.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = selection.secondaryDetail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                val detailLines = buildList {
                    if (ev.eventDate.isNotBlank()) add(TripDetailField("日付", ev.eventDate, true))
                    if (ev.startTime.isNotBlank() || ev.endTime.isNotBlank()) {
                        add(
                            TripDetailField(
                                "時刻",
                                listOf(ev.startTime, ev.endTime).filter { it.isNotBlank() }.joinToString(" → "),
                                true,
                            ),
                        )
                    }
                    if (ev.checkInTime.isNotBlank() || ev.checkOutTime.isNotBlank()) {
                        add(
                            TripDetailField(
                                "チェックイン / アウト",
                                "IN ${ev.checkInTime.ifBlank { "-" }} / OUT ${ev.checkOutTime.ifBlank { "-" }}",
                                true,
                            ),
                        )
                    }
                    if (ev.origin.isNotBlank() || ev.destination.isNotBlank()) {
                        add(
                            TripDetailField(
                                "区間",
                                listOf(ev.origin, ev.destination).filter { it.isNotBlank() }.joinToString(" → "),
                            ),
                        )
                    }
                    if (ev.bookingReference.isNotBlank()) add(TripDetailField("予約・確認番号", ev.bookingReference, true))
                    if (ev.gate.isNotBlank()) add(TripDetailField("搭乗口", ev.gate, true))
                    if (ev.seat.isNotBlank()) add(TripDetailField("座席", ev.seat, true))
                    if (!selection.transferSummary.isNullOrBlank()) {
                        add(TripDetailField("乗り換え案内", selection.transferSummary))
                    }
                }

                if (detailLines.isNotEmpty()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    detailLines.forEachIndexed { idx, field ->
                        DetailRow(field = field)
                        if (idx < detailLines.lastIndex) {
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }

                if (!ev.qrPayload.isNullOrBlank()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    RealQrDisplay(
                        qrPayload = ev.qrPayload,
                        qrFormat = ev.qrFormat,
                    )
                }
            }
        }
    }
}

@Composable
private fun RegisteredItineraryCard(
    events: List<TripEventEntity>,
    activeEventId: Long?,
    onDeleteEvent: (Long) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("registered_itinerary_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "端末内DBの登録済み予定（${events.size}件）",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "OFFLINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            events.forEachIndexed { index, ev ->
                val isCurrentNext = ev.id == activeEventId
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isCurrentNext) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isCurrentNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = ev.eventKind.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (isCurrentNext) {
                                    Text(
                                        text = "• ウィジェット表示中",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                if (!ev.qrPayload.isNullOrBlank()) {
                                    Text(
                                        text = "• QR保持",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }

                            Text(
                                text = ev.title.ifBlank { ev.carrierOrLine }.ifBlank { ev.eventKind.label },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )

                            val metaLine = buildList {
                                if (ev.eventDate.isNotBlank()) add(ev.eventDate)
                                if (ev.eventKind == EventKind.LODGING) {
                                    if (ev.checkInTime.isNotBlank()) add("IN ${ev.checkInTime}")
                                    if (ev.checkOutTime.isNotBlank()) add("OUT ${ev.checkOutTime}")
                                } else {
                                    val span = listOf(ev.startTime, ev.endTime).filter { it.isNotBlank() }.joinToString("→")
                                    if (span.isNotBlank()) add(span)
                                }
                                if (ev.origin.isNotBlank() || ev.destination.isNotBlank()) {
                                    add("${ev.origin}→${ev.destination}")
                                }
                            }.joinToString(" / ")

                            if (metaLine.isNotBlank()) {
                                Text(
                                    text = metaLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            if (ev.transferPoint.isNotBlank() || ev.transferWaitMinutes != null) {
                                val wait = ev.transferWaitMinutes?.let { "待ち ${it}分" }.orEmpty()
                                Text(
                                    text = "乗り換え行程: ${ev.transferPoint} $wait".trim(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                        }

                        IconButton(onClick = { onDeleteEvent(ev.id) }) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "予定を削除",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (index < events.lastIndex && events[index + 1].journeyGroupId != null &&
                    events[index + 1].journeyGroupId == ev.journeyGroupId
                ) {
                    Text(
                        text = "↓ 同一行程グループ（乗り換え連結）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StageSwitcherSection(
    activeStage: TripStage,
    isManualOverride: Boolean,
    suggestionReason: String,
    onSelectStage: (TripStage) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.section_stage_switcher),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isManualOverride) "MANUAL" else "AUTO",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stage_switcher_row"),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TripStage.entries.forEach { stage ->
                    val selected = stage == activeStage
                    val containerColor = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                    val contentColor = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Button(
                        onClick = { onSelectStage(stage) },
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("stage_button_${stage.id}"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = containerColor,
                            contentColor = contentColor,
                        ),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = if (selected) 2.dp else 0.dp,
                        ),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${stage.stepNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                color = contentColor.copy(alpha = if (selected) 0.85f else 0.7f),
                            )
                            Text(
                                text = stage.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Clip,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = suggestionReason,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun NextNeededHeroCard(
    content: TripStageContent,
    isManualOverride: Boolean,
) {
    val headerBrush = Brush.horizontalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary,
        ),
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("next_needed_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBrush)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = stageIcon(content.stage),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "STAGE ${content.stage.stepNumber}/5  ${content.stage.label}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = content.keyTimeLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Column(modifier = Modifier.padding(16.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PriorityHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.section_next_needed),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = content.nextNeededTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = content.nextNeededSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = content.widgetSubLine,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = if (isManualOverride) "DUMMY • 手動" else "DUMMY • 自動",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun StageDetailsCard(content: TripStageContent) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stage_details_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.section_stage_details),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(10.dp))

            content.details.forEachIndexed { index, field ->
                DetailRow(field = field)
                if (index < content.details.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 9.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
            }

            if (content.packingChecklist.isNotEmpty()) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                Text(
                    text = "持ち物チェックリスト（DUMMY）",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                content.packingChecklist.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = item,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(field: TripDetailField) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = field.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = field.value,
            style = if (field.isMonospace) {
                MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Medium,
                )
            } else {
                MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
            },
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun LargeDummyQrCard(content: TripStageContent) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("large_dummy_qr_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.QrCode2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.section_dummy_qr),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = "SAMPLE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            DummyQrCanvas(
                stage = content.stage,
                qrPurpose = content.qrPurpose,
                qrSampleCode = content.qrSampleCode,
            )
        }
    }
}

@Composable
private fun WidgetControlCard(
    placedWidgetCount: Int,
    statusMessage: String?,
    launchedFromWidget: Boolean,
    showTimeSuggestionButton: Boolean,
    onUseTimeSuggestion: () -> Unit,
    onRefreshWidgets: () -> Unit,
    onPinWidget: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("widget_control_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Widgets,
                        contentDescription = stringResource(R.string.cd_widget_sync_icon),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.section_widget_status),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Surface(
                    color = if (placedWidgetCount > 0) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = "配置数: $placedWidgetCount",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (placedWidgetCount > 0) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (showTimeSuggestionButton) {
                    OutlinedButton(
                        onClick = onUseTimeSuggestion,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("auto_suggestion_button"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.button_use_time_suggestion),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onRefreshWidgets,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("refresh_widget_button"),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.button_refresh_widget),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Button(
                    onClick = onPinWidget,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pin_widget_button"),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.AddToHomeScreen,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.button_pin_widget),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (statusMessage != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = if (launchedFromWidget) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (launchedFromWidget) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

private fun stageIcon(stage: TripStage): ImageVector = when (stage) {
    TripStage.PRE_TRIP -> Icons.Filled.Luggage
    TripStage.AIRPORT -> Icons.Filled.FlightTakeoff
    TripStage.POST_ARRIVAL -> Icons.Filled.Hotel
    TripStage.PRE_MEETING -> Icons.Filled.Groups
    TripStage.RETURN_TRIP -> Icons.Filled.FlightLand
}
