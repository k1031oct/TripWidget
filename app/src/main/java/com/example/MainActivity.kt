package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.TripMainScreen
import com.example.ui.TripViewModel
import com.example.ui.theme.TripWidgetTheme
import com.example.widget.TripAppWidget

class MainActivity : ComponentActivity() {
    private val viewModel: TripViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            TripWidgetTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                TripMainScreen(
                    uiState = uiState,
                    onSelectChannel = viewModel::selectImportChannel,
                    onPasteTextChanged = viewModel::updatePasteText,
                    onExtractFromText = viewModel::extractFromPastedText,
                    onImageSelectedForOcr = viewModel::extractFromImageOcr,
                    onPdfSelectedForOcr = viewModel::extractFromPdfOcr,
                    onImageSelectedForQr = viewModel::detectQrFromImage,
                    onCameraQrCaptured = viewModel::handleCameraQrCaptured,
                    onDraftChanged = viewModel::updateDraft,
                    onChosenKindChanged = viewModel::updateChosenKind,
                    onGoToImportStep = viewModel::goToImportStep,
                    onConfirmRegisterImport = viewModel::confirmRegisterImport,
                    onResetImportFlow = viewModel::resetImportFlow,
                    onDeleteEvent = viewModel::deleteEvent,
                    onToggleSampleMode = viewModel::toggleSampleMode,
                    onSelectStage = viewModel::selectStage,
                    onUseTimeSuggestion = viewModel::useTimeBasedSuggestion,
                    onRefreshWidgets = viewModel::forceUpdateWidgets,
                    onPinWidget = viewModel::requestPinWidget,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshWidgetCount()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        if (intent.action == Intent.ACTION_SEND) {
            val mimeType = intent.type.orEmpty()
            when {
                mimeType.startsWith("text/") -> {
                    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                    if (!sharedText.isNullOrBlank()) {
                        viewModel.handleSharedText(sharedText)
                    }
                }
                mimeType.startsWith("image/") -> {
                    extractStreamUri(intent)?.let { uri ->
                        viewModel.extractFromImageOcr(uri)
                    }
                }
                mimeType == "application/pdf" -> {
                    extractStreamUri(intent)?.let { uri ->
                        viewModel.extractFromPdfOcr(uri)
                    }
                }
            }
            return
        }

        val eventId = intent.getLongExtra(TripAppWidget.EXTRA_EVENT_ID, -1L)
        val stageId = intent.getStringExtra(TripAppWidget.EXTRA_STAGE_ID)
        if (eventId > 0L || !stageId.isNullOrBlank()) {
            viewModel.onOpenedFromWidget(stageId = stageId, eventId = eventId.takeIf { it > 0L })
        }
    }

    @Suppress("DEPRECATION")
    private fun extractStreamUri(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }
}
