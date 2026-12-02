package com.mercados.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mercados.app.data.dao.MonthlyPriceStats
import com.mercados.app.data.dao.ProductPriceRecord
import com.mercados.app.data.dao.StorePriceComparison
import com.mercados.app.data.entity.catalog.ProductEntity
import com.mercados.app.data.repository.PriceHistoryRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*

@OptIn(ExperimentalCoroutinesApi::class)
class PriceComparisonViewModel(
    private val repository: PriceHistoryRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedProduct = MutableStateFlow<ProductEntity?>(null)
    val selectedProduct: StateFlow<ProductEntity?> = _selectedProduct.asStateFlow()

    val products: StateFlow<List<ProductEntity>> = _searchQuery
        .debounce(300)
        .flatMapLatest { query ->
            if (query.isBlank()) {
                repository.getAllProducts()
            } else {
                repository.searchProducts(query)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val storeComparisons: StateFlow<List<StorePriceComparison>> = _selectedProduct
        .flatMapLatest { product ->
            if (product != null) {
                repository.getStoreComparison(product.id)
            } else {
                flowOf(emptyList())
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val monthlyHistory: StateFlow<List<MonthlyPriceStats>> = _selectedProduct
        .flatMapLatest { product ->
            if (product != null) {
                repository.getMonthlyHistory(product.id)
            } else {
                flowOf(emptyList())
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val recentObservations: StateFlow<List<ProductPriceRecord>> = _selectedProduct
        .flatMapLatest { product ->
            repository.getDetailedPriceRecords(productId = product?.id)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun selectProduct(product: ProductEntity?) {
        _selectedProduct.value = product
    }
}
