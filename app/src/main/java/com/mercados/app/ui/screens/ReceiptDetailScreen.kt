package com.mercados.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mercados.app.data.dao.ReceiptWithDetails
import com.mercados.app.data.entity.fiscal.ReceiptItemEntity
import com.mercados.app.data.repository.ReceiptRepository
import com.mercados.app.domain.normalization.PriceNormalizer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptDetailScreen(
    receiptId: Long,
    repository: ReceiptRepository,
    onBackClick: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var receiptDetail by remember { mutableStateOf<ReceiptWithDetails?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(receiptId) {
        coroutineScope.launch {
            receiptDetail = repository.getReceiptDetails(receiptId)
            isLoading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detalhes da Nota") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        }
    ) { paddingValues ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            val item = receiptDetail
            if (item == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Nota fiscal não encontrada.")
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Cabeçalho Emitente
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = item.issuer?.legalName ?: "Estabelecimento",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (!item.issuer?.taxId.isNullOrBlank()) {
                                    Text(
                                        text = "CNPJ: ${item.issuer?.taxId}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Emissão: ${item.receipt.issuedAt ?: "N/D"}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (!item.receipt.number.isNullOrBlank()) {
                                    Text(
                                        text = "Número: ${item.receipt.number} | Série: ${item.receipt.series ?: "1"}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    // 2. Chave de Acesso
                    if (!item.receipt.accessKey.isNullOrBlank()) {
                        item {
                            Column {
                                Text(
                                    text = "Chave de Acesso:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = item.receipt.accessKey,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // 3. Totais e Pagamento
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Valor Total:",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = item.receipt.totalDocumentMinor?.let { PriceNormalizer.formatMinorToBrl(it) } ?: "R$ --",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                if (item.receipt.totalTaxMinor != null && item.receipt.totalTaxMinor > 0) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Tributos (Lei 12.741):",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = PriceNormalizer.formatMinorToBrl(item.receipt.totalTaxMinor),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }

                                item.payments.forEach { pay ->
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = pay.methodDescription ?: "Pagamento",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = pay.amountMinor?.let { PriceNormalizer.formatMinorToBrl(it) } ?: "",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4. Lista de Itens da Nota
                    item {
                        Text(
                            text = "Itens da Nota (${item.items.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    items(item.items, key = { it.id }) { receiptItem ->
                        ReceiptItemRow(item = receiptItem)
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
fun ReceiptItemRow(item: ReceiptItemEntity) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = item.sourceName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = item.netAmountMinor?.let { PriceNormalizer.formatMinorToBrl(it) } ?: "R$ --",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val codeStr = item.sourceCode?.let { "Cód: $it | " } ?: ""
            Text(
                text = "${codeStr}Qtde: ${item.quantity} ${item.commercialUnit ?: "UN"} x R$ ${item.unitPrice ?: "--"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
