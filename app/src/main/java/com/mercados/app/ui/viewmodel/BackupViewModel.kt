package com.mercados.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mercados.app.data.backup.BackupStats
import com.mercados.app.data.repository.BackupRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream

sealed interface BackupUiState {
    object Idle : BackupUiState
    data class Loading(val message: String) : BackupUiState
    data class Success(val message: String, val stats: BackupStats) : BackupUiState
    data class Error(val message: String) : BackupUiState
}

class BackupViewModel(
    private val repository: BackupRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<BackupUiState>(BackupUiState.Idle)
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    fun exportToStream(outputStream: OutputStream) {
        viewModelScope.launch {
            _uiState.value = BackupUiState.Loading("Exportando dados do SQLite para ZIP/CSVs...")
            try {
                val stats = repository.exportZipBackup(outputStream)
                _uiState.value = BackupUiState.Success(
                    message = "Exportação concluída com sucesso!",
                    stats = stats
                )
            } catch (e: Exception) {
                _uiState.value = BackupUiState.Error(e.message ?: "Erro ao exportar backup.")
            } finally {
                try {
                    outputStream.close()
                } catch (ignored: Exception) {}
            }
        }
    }

    fun importFromStream(inputStream: InputStream) {
        viewModelScope.launch {
            _uiState.value = BackupUiState.Loading("Importando e restaurando tabelas do ZIP...")
            try {
                val stats = repository.importZipBackup(inputStream)
                _uiState.value = BackupUiState.Success(
                    message = "Importação e dump SQLite restaurado com sucesso!",
                    stats = stats
                )
            } catch (e: Exception) {
                _uiState.value = BackupUiState.Error(e.message ?: "Erro ao importar backup.")
            } finally {
                try {
                    inputStream.close()
                } catch (ignored: Exception) {}
            }
        }
    }

    fun resetState() {
        _uiState.value = BackupUiState.Idle
    }
}
