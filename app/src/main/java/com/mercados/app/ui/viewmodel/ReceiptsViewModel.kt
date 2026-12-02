package com.mercados.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mercados.app.data.dao.ReceiptWithDetails
import com.mercados.app.data.repository.ReceiptRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ReceiptsViewModel(
    private val repository: ReceiptRepository
) : ViewModel() {

    val receipts: StateFlow<List<ReceiptWithDetails>> = repository.getAllReceiptsWithDetails()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun deleteReceipt(id: Long) {
        viewModelScope.launch {
            repository.deleteReceipt(id)
        }
    }
}
