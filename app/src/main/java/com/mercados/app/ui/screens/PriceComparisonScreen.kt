package com.mercados.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mercados.app.data.dao.MonthlyPriceStats
import com.mercados.app.data.dao.StorePriceComparison
import com.mercados.app.data.entity.catalog.ProductEntity
import com.mercados.app.domain.normalization.PriceNormalizer
import com.mercados.app.ui.viewmodel.PriceComparisonViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriceComparisonScreen(viewModel: PriceComparisonViewModel) {
    val searchQuery by viewModel.searchQuery.collectAsState()
    val products by viewModel.products.collectAsState()
    val selectedProduct by viewModel.selectedProduct.collectAsState()
    val storeComparisons by viewModel.storeComparisons.collectAsState()
    val monthlyHistory by viewModel.monthlyHistory.collectAsState()
    val recentObservations by viewModel.recentObservations.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Comparador de Preços") }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            // Campo de busca de produto
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.onSearchQueryChange(it) },
                label = { Text("Buscar produto (ex: morango, cravo, camomila)") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Limpar")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Se nenhum produto foi selecionado, lista os produtos encontrados
            if (selectedProduct == null) {
                if (products.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (searchQuery.isBlank()) "Importe notas fiscais para visualizar e comparar produtos."
                            else "Nenhum produto encontrado com o termo digitado.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = "Produtos encontrados (${products.size}) - Toque para comparar:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(products, key = { it.id }) { prod ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.selectProduct(prod) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = prod.canonicalName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (!prod.gtin.isNullOrBlank()) {
                                            Text(
                                                text = "EAN: ${prod.gtin}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Default.TrendingDown,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Produto selecionado: Exibir Análise Histórica e Comparativa
                val prod = selectedProduct!!

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = prod.canonicalName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Comparativo entre estabelecimentos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    TextButton(onClick = { viewModel.selectProduct(null) }) {
                        Text("Mudar Produto")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // 1. Menor Preço Observado por Estabelecimento
                    item {
                        Text(
                            text = "Menor Preço por Estabelecimento (Unidade-Base)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (storeComparisons.isEmpty()) {
                        item {
                            Text(
                                text = "Nenhuma observação de preço normalizada encontrada para este produto.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    } else {
                        items(storeComparisons, key = { it.storeId }) { comp ->
                            StoreComparisonCard(comp = comp)
                        }
                    }

                    // 2. Histórico Mensal
                    if (monthlyHistory.isNotEmpty()) {
                        item {
                            Text(
                                text = "Evolução Mensal de Preços",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        items(monthlyHistory, key = { it.month }) { monthStat ->
                            MonthlyHistoryCard(stat = monthStat)
                        }
                    }

                    // 3. Observações Cronológicas
                    if (recentObservations.isNotEmpty()) {
                        item {
                            Text(
                                text = "Todas as Compras Registradas",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        items(recentObservations, key = { it.observationId }) { record ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(text = record.storeName, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = PriceNormalizer.formatMinorToBrl(record.totalPriceMinor),
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Comprado: ${record.quantity} ${record.unitCode ?: "UN"}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = "Data: ${record.observedAt}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    if (record.pricePerBaseUnitMicros != null) {
                                        val baseUnit = record.baseUnitCode ?: "unidade-base"
                                        Text(
                                            text = "Normalizado: ${PriceNormalizer.formatMicrosToBrl(record.pricePerBaseUnitMicros)} / $baseUnit",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StoreComparisonCard(comp: StorePriceComparison) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = comp.storeName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "A partir de",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = PriceNormalizer.formatMicrosToBrl(comp.lowestPriceMicros),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Média: ${PriceNormalizer.formatMicrosToBrl(comp.averagePriceMicros)}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "${comp.observations} observações",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun MonthlyHistoryCard(stat: MonthlyPriceStats) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(text = "Mês ${stat.month}", fontWeight = FontWeight.Bold)
                Text(
                    text = "${stat.sampleCount} notas coletadas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Média: ${PriceNormalizer.formatMicrosToBrl(stat.averagePriceMicros.toLong())}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Min: ${PriceNormalizer.formatMicrosToBrl(stat.minimumPriceMicros)} | Max: ${PriceNormalizer.formatMicrosToBrl(stat.maximumPriceMicros)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}
