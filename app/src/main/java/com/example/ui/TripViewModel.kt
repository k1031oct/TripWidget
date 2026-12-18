package com.example.ui

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SampleTripData
import com.example.data.TripRepository
import com.example.data.TripStage
import com.example.data.TripStageContent
import com.example.data.TripStageRepository
import com.example.data.local.EventKind
import com.example.data.local.ImportEntryType
import com.example.data.local.TripEventEntity
import com.example.importer.BcbpParser
import com.example.importer.OnDeviceMediaProcessor
import com.example.importer.TripDraft
import com.example.importer.TripTextExtractor
import com.example.logic.JourneyGroup
import com.example.logic.NextWidgetSelection
import com.example.logic.StageSuggestion
import com.example.logic.StageSuggestionLogic
import com.example.logic.TripScheduleLogic
import com.example.widget.TripAppWidgetReceiver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TripUiState(
    val registeredEvents: List<TripEventEntity> = emptyList(),
    val journeyGroups: List<JourneyGroup> = emptyList(),
    val nextSelection: NextWidgetSelection? = null,
    val showSampleMode: Boolean = false,
    val activeStage: TripStage = TripStage.AIRPORT,
    val sampleContent: TripStageContent = SampleTripData.contentFor(TripStage.AIRPORT),
    val manualOverrideStage: TripStage? = null,
    val suggestion: StageSuggestion = StageSuggestionLogic.suggestForCurrentTime(),
    val placedWidgetCount: Int = 0,
    val statusMessage: String? = null,
    val launchedFromWidget: Boolean = false,
    val importFlow: ImportFlowUiState = ImportFlowUiState(),
)

class TripViewModel(application: Application) : AndroidViewModel(application) {
    private val stageRepository = TripStageRepository(application)
    private val tripRepository = TripRepository(application)

    private val _uiState = MutableStateFlow(
        run {
            val suggestion = StageSuggestionLogic.suggestForCurrentTime()
            TripUiState(
                activeStage = suggestion.stage,
                sampleContent = SampleTripData.contentFor(suggestion.stage),
                suggestion = suggestion,
            )
        },
    )
    val uiState: StateFlow<TripUiState> = _uiState.asStateFlow()

    init {
        observeRegisteredEvents()
        observeSavedSampleSelection()
        refreshWidgetCount()
    }

    private fun observeRegisteredEvents() {
        viewModelScope.launch {
            tripRepository.eventsFlow.collect { events ->
                val selection = TripScheduleLogic.selectNextForWidget(
                    events = events,
                    nowMillis = System.currentTimeMillis(),
                )
                val groups = TripScheduleLogic.groupJourneys(events)
                _uiState.update { current ->
                    current.copy(
                        registeredEvents = events,
                        journeyGroups = groups,
                        nextSelection = selection,
                        showSampleMode = if (events.isEmpty()) true else current.showSampleMode,
                    )
                }
            }
        }
    }

    private fun observeSavedSampleSelection() {
        viewModelScope.launch {
            stageRepository.selectionFlow.collect { record ->
                val suggestion = StageSuggestionLogic.suggestForCurrentTime()
                val resolved = StageSuggestionLogic.resolveActiveStage(
                    manualOverride = record.manualOverrideStage,
                    suggestion = suggestion,
                )
                _uiState.update { current ->
                    current.copy(
                        activeStage = resolved,
                        sampleContent = SampleTripData.contentFor(resolved),
                        manualOverrideStage = record.manualOverrideStage,
                        suggestion = suggestion,
                    )
                }
            }
        }
    }

    // --- Unified 4-step Import Flow actions ---

    fun selectImportChannel(channel: ImportEntryChannel) {
        _uiState.update {
            it.copy(
                importFlow = it.importFlow.copy(
                    entryChannel = channel,
                    errorMessage = null,
                ),
            )
        }
    }

    fun updatePasteText(text: String) {
        _uiState.update {
            it.copy(
                importFlow = it.importFlow.copy(
                    pasteText = text,
                    errorMessage = null,
                ),
            )
        }
    }

    fun extractFromPastedText() {
        val raw = _uiState.value.importFlow.pasteText
        if (raw.isBlank()) return
        val draft = TripTextExtractor.extractFromText(raw, ImportEntryType.TEXT)
        advanceToReview(draft)
    }

    fun handleSharedText(text: String) {
        if (text.isBlank()) return
        val draft = TripTextExtractor.extractFromText(text, ImportEntryType.TEXT)
        _uiState.update {
            it.copy(
                importFlow = it.importFlow.copy(
                    entryChannel = ImportEntryChannel.TEXT,
                    pasteText = text,
                    currentStep = ImportStep.REVIEW_EXTRACT,
                    draft = draft,
                    chosenKind = draft.suggestedKind,
                    errorMessage = null,
                ),
                statusMessage = "共有テキストを取り込みました（ステップ2で確認・修正）",
            )
        }
    }

    fun extractFromImageOcr(uri: Uri) {
        viewModelScope.launch {
            setImportProcessing(ImportEntryChannel.IMAGE_PDF)
            runCatching {
                OnDeviceMediaProcessor.extractTextFromImageUri(getApplication(), uri)
            }.onSuccess { text ->
                if (text.isBlank()) {
                    setImportError("画像からテキストを検出できませんでした。別の画像または手入力をお試しください。")
                } else {
                    val draft = TripTextExtractor.extractFromText(text, ImportEntryType.IMAGE_OCR)
                    advanceToReview(draft)
                }
            }.onFailure { err ->
                setImportError("画像OCRでエラーが発生しました: ${err.localizedMessage ?: "解析失敗"}")
            }
        }
    }

    fun extractFromPdfOcr(uri: Uri) {
        viewModelScope.launch {
            setImportProcessing(ImportEntryChannel.IMAGE_PDF)
            runCatching {
                OnDeviceMediaProcessor.extractTextFromPdfUri(getApplication(), uri)
            }.onSuccess { text ->
                if (text.isBlank()) {
                    setImportError("PDFからテキストを検出できませんでした。")
                } else {
                    val draft = TripTextExtractor.extractFromText(text, ImportEntryType.PDF_OCR)
                    advanceToReview(draft)
                }
            }.onFailure { err ->
                setImportError("PDF解析でエラーが発生しました: ${err.localizedMessage ?: "読込失敗"}")
            }
        }
    }

    fun detectQrFromImage(uri: Uri) {
        viewModelScope.launch {
            setImportProcessing(ImportEntryChannel.QR)
            runCatching {
                OnDeviceMediaProcessor.detectQrFromImageUri(getApplication(), uri)
            }.onSuccess { outcome ->
                if (outcome == null) {
                    setImportError("画像内にQRコードを検出できませんでした。")
                } else {
                    handleQrPayload(
                        rawPayload = outcome.rawPayload,
                        formatLabel = outcome.formatLabel,
                        entryType = ImportEntryType.QR_IMAGE,
                    )
                }
            }.onFailure { err ->
                setImportError("画像QR検出でエラーが発生しました: ${err.localizedMessage ?: "読取失敗"}")
            }
        }
    }

    fun handleCameraQrCaptured(rawPayload: String, formatLabel: String) {
        handleQrPayload(
            rawPayload = rawPayload,
            formatLabel = formatLabel,
            entryType = ImportEntryType.QR_CAMERA,
        )
    }

    private fun handleQrPayload(
        rawPayload: String,
        formatLabel: String,
        entryType: ImportEntryType,
    ) {
        val bcbp = BcbpParser.parse(rawPayload)
        val draft = if (bcbp != null) {
            BcbpParser.toTripDraft(bcbp, entryType)
        } else {
            TripTextExtractor.extractFromText(
                rawText = rawPayload,
                entryType = entryType,
                qrPayload = rawPayload,
                qrFormat = formatLabel,
            )
        }
        advanceToReview(draft)
    }

    private fun advanceToReview(draft: TripDraft) {
        _uiState.update {
            it.copy(
                importFlow = it.importFlow.copy(
                    currentStep = ImportStep.REVIEW_EXTRACT,
                    isProcessing = false,
                    errorMessage = null,
                    draft = draft,
                    chosenKind = draft.suggestedKind,
                ),
            )
        }
    }

    private fun setImportProcessing(channel: ImportEntryChannel) {
        _uiState.update {
            it.copy(
                importFlow = it.importFlow.copy(
                    currentStep = ImportStep.CHOOSE_ENTRY,
                    entryChannel = channel,
                    isProcessing = true,
                    errorMessage = null,
                ),
            )
        }
    }

    private fun setImportError(message: String) {
        _uiState.update {
            it.copy(
                importFlow = it.importFlow.copy(
                    isProcessing = false,
                    errorMessage = message,
                ),
            )
        }
    }

    fun updateDraft(draft: TripDraft) {
        _uiState.update {
            it.copy(importFlow = it.importFlow.copy(draft = draft))
        }
    }

    fun updateChosenKind(kind: EventKind) {
        _uiState.update { current ->
            var nextDraft = current.importFlow.draft
            if (kind == EventKind.TRANSFER && nextDraft.linkedLegId == null) {
                val candidate = current.registeredEvents.lastOrNull {
                    it.eventKind == EventKind.TRANSIT || it.eventKind == EventKind.TRANSFER
                }
                if (candidate != null) {
                    val computed = TripScheduleLogic.computeTransferLink(
                        previousLeg = candidate,
                        nextDate = nextDraft.eventDate,
                        nextStartTime = nextDraft.startTime,
                        nextOrigin = nextDraft.origin,
                    )
                    nextDraft = nextDraft.copy(
                        linkedLegId = candidate.id,
                        transferPoint = nextDraft.transferPoint.ifBlank { computed.transferPoint },
                        transferWaitMinutesText = nextDraft.transferWaitMinutesText.ifBlank {
                            computed.waitMinutes?.toString().orEmpty()
                        },
                    )
                }
            }
            current.copy(
                importFlow = current.importFlow.copy(
                    chosenKind = kind,
                    draft = nextDraft,
                ),
            )
        }
    }

    fun goToImportStep(step: ImportStep) {
        _uiState.update {
            it.copy(
                importFlow = it.importFlow.copy(
                    currentStep = step,
                    errorMessage = null,
                ),
            )
        }
    }

    fun confirmRegisterImport() {
        val snapshot = _uiState.value.importFlow
        viewModelScope.launch {
            tripRepository.saveImportedEvent(
                draft = snapshot.draft,
                chosenKind = snapshot.chosenKind,
            )
            val count = stageRepository.getPlacedWidgetCount()
            val label = snapshot.draft.title.ifBlank { snapshot.draft.carrierOrLine }.ifBlank { snapshot.chosenKind.label }
            _uiState.update {
                it.copy(
                    showSampleMode = false,
                    placedWidgetCount = count,
                    importFlow = ImportFlowUiState(),
                    statusMessage = "「$label」を端末内DBに登録し、ウィジェット(${count}件)と次回境界更新を同期しました",
                )
            }
        }
    }

    fun resetImportFlow() {
        _uiState.update {
            it.copy(importFlow = ImportFlowUiState())
        }
    }

    fun deleteEvent(eventId: Long) {
        viewModelScope.launch {
            tripRepository.deleteEvent(eventId)
            val count = stageRepository.getPlacedWidgetCount()
            _uiState.update {
                it.copy(
                    placedWidgetCount = count,
                    statusMessage = "予定を削除し、ウィジェットを更新しました",
                )
            }
        }
    }

    fun toggleSampleMode(showSample: Boolean) {
        _uiState.update { it.copy(showSampleMode = showSample) }
    }

    // --- Existing sample stage controls ---

    fun selectStage(stage: TripStage) {
        viewModelScope.launch {
            val updatedWidgets = stageRepository.selectStageManually(stage)
            val syncText = if (updatedWidgets > 0) {
                "サンプル「${stage.label}」を保存し、ウィジェット ${updatedWidgets} 件を更新しました"
            } else {
                "サンプル「${stage.label}」を保存しました"
            }
            _uiState.update {
                it.copy(
                    placedWidgetCount = updatedWidgets,
                    statusMessage = syncText,
                    launchedFromWidget = false,
                )
            }
        }
    }

    fun useTimeBasedSuggestion() {
        viewModelScope.launch {
            val suggestion = StageSuggestionLogic.suggestForCurrentTime()
            val updatedWidgets = stageRepository.clearManualOverride()
            _uiState.update {
                it.copy(
                    suggestion = suggestion,
                    placedWidgetCount = updatedWidgets,
                    statusMessage = "時刻提案「${suggestion.stage.label}」に戻しました",
                    launchedFromWidget = false,
                )
            }
        }
    }

    fun forceUpdateWidgets() {
        viewModelScope.launch {
            val count = tripRepository.syncWidgetsAndBoundary()
            val msg = if (count > 0) {
                "配置中のホーム画面ウィジェット ${count} 件を再描画しました"
            } else {
                "現在ホーム画面にウィジェットは未配置です（長押しまたは「ホームに追加」から配置）"
            }
            _uiState.update {
                it.copy(
                    placedWidgetCount = count,
                    statusMessage = msg,
                )
            }
        }
    }

    fun refreshWidgetCount() {
        viewModelScope.launch {
            val count = stageRepository.getPlacedWidgetCount()
            val suggestion = StageSuggestionLogic.suggestForCurrentTime()
            val events = tripRepository.getAllEventsOnce()
            val nextSelection = TripScheduleLogic.selectNextForWidget(
                events = events,
                nowMillis = System.currentTimeMillis(),
            )
            _uiState.update { current ->
                val resolved = StageSuggestionLogic.resolveActiveStage(
                    manualOverride = current.manualOverrideStage,
                    suggestion = suggestion,
                )
                current.copy(
                    registeredEvents = events,
                    journeyGroups = TripScheduleLogic.groupJourneys(events),
                    nextSelection = nextSelection,
                    activeStage = resolved,
                    sampleContent = SampleTripData.contentFor(resolved),
                    suggestion = suggestion,
                    placedWidgetCount = count,
                )
            }
        }
    }

    fun onOpenedFromWidget(stageId: String?, eventId: Long?) {
        viewModelScope.launch {
            val count = stageRepository.getPlacedWidgetCount()
            if (eventId != null && eventId > 0L) {
                _uiState.update {
                    it.copy(
                        showSampleMode = false,
                        placedWidgetCount = count,
                        launchedFromWidget = true,
                        statusMessage = "ホーム画面ウィジェットから次の予定を開きました",
                    )
                }
            } else {
                val stageFromWidget = TripStage.fromId(stageId) ?: return@launch
                _uiState.update {
                    it.copy(
                        activeStage = stageFromWidget,
                        sampleContent = SampleTripData.contentFor(stageFromWidget),
                        placedWidgetCount = count,
                        launchedFromWidget = true,
                        statusMessage = "ホーム画面ウィジェットから「${stageFromWidget.label}」を開きました",
                    )
                }
            }
        }
    }

    fun requestPinWidget() {
        val context = getApplication<Application>()
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, TripAppWidgetReceiver::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appWidgetManager.isRequestPinAppWidgetSupported) {
            val requested = appWidgetManager.requestPinAppWidget(provider, null, null)
            val msg = if (requested) {
                "ホーム画面へのウィジェット追加ダイアログを要求しました"
            } else {
                "このランチャーでは自動追加できません。ホーム画面長押し → ウィジェットから追加してください"
            }
            _uiState.update { it.copy(statusMessage = msg) }
        } else {
            _uiState.update {
                it.copy(statusMessage = "ホーム画面を長押し → ウィジェット一覧から「TripWidget Prototype」を追加してください")
            }
        }
    }
}
