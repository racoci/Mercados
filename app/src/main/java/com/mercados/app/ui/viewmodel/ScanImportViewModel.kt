package com.mercados.app.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mercados.app.data.importer.BatchPhotoProcessor
import com.mercados.app.data.importer.BatchProgress
import com.mercados.app.data.repository.ReceiptRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ImportUiState {
    object Idle : ImportUiState
    data class Loading(val message: String) : ImportUiState
    data class Success(val receiptId: Long, val message: String, val autoEnrich: Boolean = false) : ImportUiState
    data class BatchRunning(val progress: BatchProgress) : ImportUiState
    data class BatchComplete(val successCount: Int, val failureCount: Int) : ImportUiState
    data class Error(val message: String) : ImportUiState
}

class ScanImportViewModel(
    private val repository: ReceiptRepository,
    private val batchPhotoProcessor: BatchPhotoProcessor
) : ViewModel() {

    private val _uiState = MutableStateFlow<ImportUiState>(ImportUiState.Idle)
    val uiState: StateFlow<ImportUiState> = _uiState.asStateFlow()

    fun importFromUrl(url: String) {
        if (url.isBlank()) {
            _uiState.value = ImportUiState.Error("A URL ou chave do QR Code não pode ser vazia.")
            return
        }

        viewModelScope.launch {
            _uiState.value = ImportUiState.Loading("Consultando nota fiscal na SEFAZ...")
            try {
                val receiptId = repository.importFromUrlOrKey(url.trim())
                _uiState.value = ImportUiState.Success(receiptId, "Nota fiscal importada e processada com sucesso!", autoEnrich = true)
            } catch (e: Exception) {
                _uiState.value = ImportUiState.Error(e.message ?: "Erro ao consultar ou processar nota fiscal.")
            }
        }
    }

    fun importFromRawText(text: String) {
        if (text.isBlank()) {
            _uiState.value = ImportUiState.Error("O texto da nota não pode ser vazio.")
            return
        }

        viewModelScope.launch {
            _uiState.value = ImportUiState.Loading("Processando dados da nota...")
            try {
                val receiptId = repository.importFromRawText(text.trim())
                _uiState.value = ImportUiState.Success(receiptId, "Dados fiscais e observações analíticas extraídas com sucesso!")
            } catch (e: Exception) {
                _uiState.value = ImportUiState.Error(e.message ?: "Erro ao parsear dados fiscais.")
            }
        }
    }

    fun importFromPhotoUris(uris: List<Uri>) {
        if (uris.isEmpty()) return

        viewModelScope.launch {
            batchPhotoProcessor.processBatch(uris).collect { progress ->
                if (progress.isFinished) {
                    _uiState.value = ImportUiState.BatchComplete(progress.successCount, progress.failureCount)
                } else {
                    _uiState.value = ImportUiState.BatchRunning(progress)
                }
            }
        }
    }

    fun resetState() {
        _uiState.value = ImportUiState.Idle
    }
}
