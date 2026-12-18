package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Train
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.EventKind
import com.example.data.local.TransitSubtype
import com.example.data.local.TripEventEntity
import com.example.importer.TripDraft
import com.example.logic.TripScheduleLogic

enum class ImportStep(val number: Int, val label: String) {
    CHOOSE_ENTRY(1, "入口を選ぶ"),
    REVIEW_EXTRACT(2, "抽出結果確認"),
    SELECT_STATE(3, "状態を決める"),
    REGISTER(4, "登録する"),
}

enum class ImportEntryChannel(val label: String) {
    TEXT("テキスト"),
    IMAGE_PDF("画像・PDF"),
    QR("QR"),
}

data class ImportFlowUiState(
    val currentStep: ImportStep = ImportStep.CHOOSE_ENTRY,
    val entryChannel: ImportEntryChannel = ImportEntryChannel.TEXT,
    val pasteText: String = "",
    val isProcessing: Boolean = false,
    val errorMessage: String? = null,
    val draft: TripDraft = TripDraft(),
    val chosenKind: EventKind = EventKind.TRANSIT,
)

@Composable
fun UnifiedImportFlowCard(
    flowState: ImportFlowUiState,
    existingLegs: List<TripEventEntity>,
    onSelectChannel: (ImportEntryChannel) -> Unit,
    onPasteTextChanged: (String) -> Unit,
    onExtractFromText: () -> Unit,
    onImageSelectedForOcr: (Uri) -> Unit,
    onPdfSelectedForOcr: (Uri) -> Unit,
    onImageSelectedForQr: (Uri) -> Unit,
    onCameraQrCaptured: (rawPayload: String, formatLabel: String) -> Unit,
    onDraftChanged: (TripDraft) -> Unit,
    onChosenKindChanged: (EventKind) -> Unit,
    onGoToStep: (ImportStep) -> Unit,
    onConfirmRegister: () -> Unit,
    onResetFlow: () -> Unit,
) {
    var showCameraScanner by remember { mutableStateOf(false) }

    val ocrImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onImageSelectedForOcr(uri)
    }

    val qrImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onImageSelectedForQr(uri)
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onPdfSelectedForPdfSafe(uri, onPdfSelectedForOcr)
    }

    if (showCameraScanner) {
        QrCameraScannerDialog(
            onQrScanned = { raw, format ->
                showCameraScanner = false
                onCameraQrCaptured(raw, format)
            },
            onDismiss = { showCameraScanner = false },
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("unified_import_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.import_section_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "STEP ${flowState.currentStep.number}/4",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Fixed 4-step indicator: only the active step opens below
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ImportStep.entries.forEach { step ->
                    val isActive = step == flowState.currentStep
                    val isDone = step.number < flowState.currentStep.number
                    StepAccordionRow(
                        step = step,
                        isActive = isActive,
                        isDone = isDone,
                        canJump = isDone && !flowState.isProcessing,
                        onHeaderClick = { if (isDone) onGoToStep(step) },
                    ) {
                        when (step) {
                            ImportStep.CHOOSE_ENTRY -> Step1EntryBody(
                                flowState = flowState,
                                onSelectChannel = onSelectChannel,
                                onPasteTextChanged = onPasteTextChanged,
                                onExtractFromText = onExtractFromText,
                                onPickImageForOcr = {
                                    ocrImagePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                onPickPdfForOcr = {
                                    pdfPicker.launch(arrayOf("application/pdf"))
                                },
                                onOpenCameraQr = { showCameraScanner = true },
                                onPickImageForQr = {
                                    qrImagePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                            )
                            ImportStep.REVIEW_EXTRACT -> Step2ReviewBody(
                                draft = flowState.draft,
                                onDraftChanged = onDraftChanged,
                                onBack = { onGoToStep(ImportStep.CHOOSE_ENTRY) },
                                onNext = { onGoToStep(ImportStep.SELECT_STATE) },
                            )
                            ImportStep.SELECT_STATE -> Step3StateBody(
                                draft = flowState.draft,
                                chosenKind = flowState.chosenKind,
                                existingLegs = existingLegs,
                                onDraftChanged = onDraftChanged,
                                onChosenKindChanged = onChosenKindChanged,
                                onBack = { onGoToStep(ImportStep.REVIEW_EXTRACT) },
                                onNext = { onGoToStep(ImportStep.REGISTER) },
                            )
                            ImportStep.REGISTER -> Step4RegisterBody(
                                draft = flowState.draft,
                                chosenKind = flowState.chosenKind,
                                existingLegs = existingLegs,
                                onBack = { onGoToStep(ImportStep.SELECT_STATE) },
                                onConfirmRegister = onConfirmRegister,
                                onResetFlow = onResetFlow,
                            )
                        }
                    }
                }
            }

            if (!flowState.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = flowState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        }
    }
}

private inline fun onPdfSelectedForPdfSafe(uri: Uri, onPdfSelectedForOcr: (Uri) -> Unit) {
    onPdfSelectedForOcr(uri)
}

@Composable
private fun StepAccordionRow(
    step: ImportStep,
    isActive: Boolean,
    isDone: Boolean,
    canJump: Boolean,
    onHeaderClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val bgColor = when {
        isActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        isDone -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (canJump) {
                            Modifier.clickable(onClick = onHeaderClick)
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isDone) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ) {
                            Text(
                                text = "${step.number}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = step.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isActive || isDone) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    )
                }

                Text(
                    text = when {
                        isActive -> "開"
                        isDone -> "戻る"
                        else -> "待機"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (isActive) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(modifier = Modifier.padding(12.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun Step1EntryBody(
    flowState: ImportFlowUiState,
    onSelectChannel: (ImportEntryChannel) -> Unit,
    onPasteTextChanged: (String) -> Unit,
    onExtractFromText: () -> Unit,
    onPickImageForOcr: () -> Unit,
    onPickPdfForOcr: () -> Unit,
    onOpenCameraQr: () -> Unit,
    onPickImageForQr: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ImportEntryChannel.entries.forEach { channel ->
            val selected = channel == flowState.entryChannel
            Button(
                onClick = { onSelectChannel(channel) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("import_channel_${channel.name.lowercase()}"),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    text = channel.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    if (flowState.isProcessing) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "端末内で解析中（外部送信なし）...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        when (flowState.entryChannel) {
            ImportEntryChannel.TEXT -> {
                OutlinedTextField(
                    value = flowState.pasteText,
                    onValueChange = onPasteTextChanged,
                    label = { Text("予約メール・案内テキストを貼り付け（共有受信にも対応）") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_text_input"),
                    minLines = 3,
                    maxLines = 6,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onExtractFromText,
                    enabled = flowState.pasteText.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("extract_text_button"),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("テキストから抽出して次へ")
                }
            }

            ImportEntryChannel.IMAGE_PDF -> {
                Text(
                    text = "乗り換え案内・予約メールのスクリーンショットやPDFを端末内OCR（ML Kit）でテキスト化し、同じ抽出フローへ進みます。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onPickImageForOcr,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_image_ocr_button"),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("画像を選択", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onPickPdfForOcr,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_pdf_ocr_button"),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("PDFを選択", maxLines = 1)
                    }
                }
            }

            ImportEntryChannel.QR -> {
                Text(
                    text = "航空券のIATA BCBP（予約番号・便名・空港・日付・座席）を優先解析し、その他のQRはテキスト/URLとして取り込みます。元QRも保持します。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onOpenCameraQr,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_camera_qr_button"),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("カメラ読取", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onPickImageForQr,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_image_qr_button"),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("画像から検出", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun Step2ReviewBody(
    draft: TripDraft,
    onDraftChanged: (TripDraft) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(6.dp),
        ) {
            Text(
                text = "入口: ${draft.entryType.label}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        if (draft.qrPayload != null) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(6.dp),
            ) {
                Text(
                    text = if (draft.qrFormat == "IATA_BCBP") "IATA BCBP + 元QR保持" else "QRペイロード保持",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Text(
        text = "抽出できた項目のみ入力されています。未抽出の項目は空欄のままですので必要に応じて修正してください。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(8.dp))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DraftField("タイトル", draft.title, "title" in draft.extractedFields) {
            onDraftChanged(draft.copy(title = it))
        }
        DraftField("便名・列車名・施設名", draft.carrierOrLine, "carrierOrLine" in draft.extractedFields) {
            onDraftChanged(draft.copy(carrierOrLine = it))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DraftField(
                label = "日付 (YYYY-MM-DD)",
                value = draft.eventDate,
                extracted = "eventDate" in draft.extractedFields,
                modifier = Modifier.weight(1f),
            ) { onDraftChanged(draft.copy(eventDate = it)) }
            DraftField(
                label = "予約・確認番号",
                value = draft.bookingReference,
                extracted = "bookingReference" in draft.extractedFields,
                modifier = Modifier.weight(1f),
            ) { onDraftChanged(draft.copy(bookingReference = it)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DraftField(
                label = "出発・開始時刻 (HH:mm)",
                value = draft.startTime,
                extracted = "startTime" in draft.extractedFields,
                modifier = Modifier.weight(1f),
            ) { onDraftChanged(draft.copy(startTime = it)) }
            DraftField(
                label = "到着・終了時刻 (HH:mm)",
                value = draft.endTime,
                extracted = "endTime" in draft.extractedFields,
                modifier = Modifier.weight(1f),
            ) { onDraftChanged(draft.copy(endTime = it)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DraftField(
                label = "出発地",
                value = draft.origin,
                extracted = "origin" in draft.extractedFields,
                modifier = Modifier.weight(1f),
            ) { onDraftChanged(draft.copy(origin = it)) }
            DraftField(
                label = "到着地",
                value = draft.destination,
                extracted = "destination" in draft.extractedFields,
                modifier = Modifier.weight(1f),
            ) { onDraftChanged(draft.copy(destination = it)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DraftField(
                label = "座席",
                value = draft.seat,
                extracted = "seat" in draft.extractedFields,
                modifier = Modifier.weight(1f),
            ) { onDraftChanged(draft.copy(seat = it)) }
            DraftField(
                label = "搭乗口",
                value = draft.gate,
                extracted = "gate" in draft.extractedFields,
                modifier = Modifier.weight(1f),
            ) { onDraftChanged(draft.copy(gate = it)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DraftField(
                label = "チェックイン時刻",
                value = draft.checkInTime,
                extracted = "checkInTime" in draft.extractedFields,
                modifier = Modifier.weight(1f),
            ) { onDraftChanged(draft.copy(checkInTime = it)) }
            DraftField(
                label = "チェックアウト時刻",
                value = draft.checkOutTime,
                extracted = "checkOutTime" in draft.extractedFields,
                modifier = Modifier.weight(1f),
            ) { onDraftChanged(draft.copy(checkOutTime = it)) }
        }
        DraftField("メモ / QRテキスト", draft.notes, false) {
            onDraftChanged(draft.copy(notes = it))
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = onBack,
            modifier = Modifier
                .weight(1f)
                .height(48.dp),
            shape = RoundedCornerShape(10.dp),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("戻る")
        }
        Button(
            onClick = onNext,
            modifier = Modifier
                .weight(1.5f)
                .height(48.dp)
                .testTag("step2_next_button"),
            shape = RoundedCornerShape(10.dp),
        ) {
            Text("状態を決める")
            Spacer(modifier = Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun DraftField(
    label: String,
    value: String,
    extracted: Boolean,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = {
            Text(
                text = if (extracted) "$label [抽出]" else label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun Step3StateBody(
    draft: TripDraft,
    chosenKind: EventKind,
    existingLegs: List<TripEventEntity>,
    onDraftChanged: (TripDraft) -> Unit,
    onChosenKindChanged: (EventKind) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val movementCandidates = remember(existingLegs) {
        existingLegs.filter { it.eventKind == EventKind.TRANSIT || it.eventKind == EventKind.TRANSFER }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        EventKind.entries.forEach { kind ->
            val selected = kind == chosenKind
            Button(
                onClick = { onChosenKindChanged(kind) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("kind_button_${kind.name.lowercase()}"),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    text = kind.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    when (chosenKind) {
        EventKind.TRANSIT -> {
            Text(
                text = "移動手段",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TransitSubtype.entries.forEach { subtype ->
                    val selected = subtype == draft.transitSubtype
                    OutlinedButton(
                        onClick = { onDraftChanged(draft.copy(transitSubtype = subtype)) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        ),
                    ) {
                        Icon(
                            imageVector = when (subtype) {
                                TransitSubtype.FLIGHT -> Icons.Filled.Flight
                                TransitSubtype.RAIL -> Icons.Filled.Train
                                TransitSubtype.BUS -> Icons.Filled.DirectionsBus
                                TransitSubtype.OTHER -> Icons.Filled.SwapHoriz
                            },
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(subtype.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
        }

        EventKind.TRANSFER -> {
            Text(
                text = "乗り換え設定：前の移動と1つの行程にまとめ、乗り換え地点・待ち時間を保持します。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (movementCandidates.isNotEmpty()) {
                Text(
                    text = "接続元の移動を選択（任意）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    movementCandidates.forEach { leg ->
                        val isLinked = draft.linkedLegId == leg.id
                        val computed = remember(leg, draft.eventDate, draft.startTime, draft.origin) {
                            TripScheduleLogic.computeTransferLink(
                                previousLeg = leg,
                                nextDate = draft.eventDate,
                                nextStartTime = draft.startTime,
                                nextOrigin = draft.origin,
                                explicitTransferPoint = draft.transferPoint,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onDraftChanged(
                                    draft.copy(
                                        linkedLegId = if (isLinked) null else leg.id,
                                        transferPoint = if (isLinked) draft.transferPoint else computed.transferPoint,
                                        transferWaitMinutesText = if (isLinked) {
                                            draft.transferWaitMinutesText
                                        } else {
                                            computed.waitMinutes?.toString().orEmpty()
                                        },
                                    ),
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isLinked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${leg.carrierOrLine.ifBlank { leg.title }} (${leg.origin}→${leg.destination} ${leg.endTime})",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isLinked) {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft.transferPoint,
                    onValueChange = { onDraftChanged(draft.copy(transferPoint = it)) },
                    label = { Text("乗り換え地点") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = draft.transferWaitMinutesText,
                    onValueChange = { onDraftChanged(draft.copy(transferWaitMinutesText = it.filter(Char::isDigit))) },
                    label = { Text("待ち時間 (分)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        EventKind.LODGING -> {
            Text(
                text = "宿泊：チェックイン／チェックアウトを時刻として保持します（未抽出時は空欄）。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft.checkInTime,
                    onValueChange = { onDraftChanged(draft.copy(checkInTime = it)) },
                    label = { Text("チェックイン (HH:mm)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = draft.checkOutTime,
                    onValueChange = { onDraftChanged(draft.copy(checkOutTime = it)) },
                    label = { Text("チェックアウト (HH:mm)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        EventKind.OTHER -> {
            Text(
                text = "その他（会議・イベント・自由メモなど）として端末内DBに登録します。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = onBack,
            modifier = Modifier
                .weight(1f)
                .height(48.dp),
            shape = RoundedCornerShape(10.dp),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("戻る")
        }
        Button(
            onClick = onNext,
            modifier = Modifier
                .weight(1.5f)
                .height(48.dp)
                .testTag("step3_next_button"),
            shape = RoundedCornerShape(10.dp),
        ) {
            Text("登録確認へ")
            Spacer(modifier = Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun Step4RegisterBody(
    draft: TripDraft,
    chosenKind: EventKind,
    existingLegs: List<TripEventEntity>,
    onBack: () -> Unit,
    onConfirmRegister: () -> Unit,
    onResetFlow: () -> Unit,
) {
    val summaryTitle = draft.title.ifBlank { draft.carrierOrLine }.ifBlank { chosenKind.label }
    val linkedLeg = existingLegs.firstOrNull { it.id == draft.linkedLegId }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "状態: ${chosenKind.label}" + if (chosenKind == EventKind.TRANSIT) "（${draft.transitSubtype.label}）" else "",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = summaryTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (draft.eventDate.isNotBlank() || draft.startTime.isNotBlank() || draft.endTime.isNotBlank()) {
                Text(
                    text = "日時: ${draft.eventDate} ${draft.startTime}${if (draft.endTime.isNotBlank()) " → ${draft.endTime}" else ""}".trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (draft.origin.isNotBlank() || draft.destination.isNotBlank()) {
                Text(
                    text = "区間: ${draft.origin} → ${draft.destination}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (chosenKind == EventKind.TRANSFER && (draft.transferPoint.isNotBlank() || draft.transferWaitMinutesText.isNotBlank() || linkedLeg != null)) {
                Text(
                    text = "乗り換え: ${draft.transferPoint.ifBlank { "地点未指定" }} / 待ち ${draft.transferWaitMinutesText.ifBlank { "-" }}分",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            if (chosenKind == EventKind.LODGING && (draft.checkInTime.isNotBlank() || draft.checkOutTime.isNotBlank())) {
                Text(
                    text = "チェックイン ${draft.checkInTime.ifBlank { "-" }} / チェックアウト ${draft.checkOutTime.ifBlank { "-" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            if (draft.bookingReference.isNotBlank() || draft.seat.isNotBlank() || draft.gate.isNotBlank()) {
                val meta = listOfNotNull(
                    draft.bookingReference.takeIf { it.isNotBlank() }?.let { "予約:$it" },
                    draft.gate.takeIf { it.isNotBlank() }?.let { "搭乗口:$it" },
                    draft.seat.takeIf { it.isNotBlank() }?.let { "座席:$it" },
                ).joinToString(" / ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!draft.qrPayload.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.QrCode2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "元QRコードを端末内DBへ保持（ウィジェット再表示対象）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = onBack,
            modifier = Modifier
                .weight(1f)
                .height(48.dp),
            shape = RoundedCornerShape(10.dp),
        ) {
            Text("戻る")
        }
        Button(
            onClick = onConfirmRegister,
            modifier = Modifier
                .weight(1.8f)
                .height(48.dp)
                .testTag("confirm_register_button"),
            shape = RoundedCornerShape(10.dp),
        ) {
            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("端末内DBへ登録")
        }
    }

    Spacer(modifier = Modifier.height(4.dp))

    OutlinedButton(
        onClick = onResetFlow,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(10.dp),
    ) {
        Text("下書きをリセット")
    }
}
