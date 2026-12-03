package com.mercados.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.mercados.app.data.dao.ReceiptWithDetails
import com.mercados.app.data.entity.fiscal.ReceiptItemEntity
import com.mercados.app.data.repository.ReceiptRepository
import com.mercados.app.data.storage.HtmlStorageManager
import com.mercados.app.domain.normalization.PriceNormalizer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptDetailScreen(
    receiptId: Long,
    repository: ReceiptRepository,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var receiptDetail by remember { mutableStateOf<ReceiptWithDetails?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var showHtmlDialog by remember { mutableStateOf(false) }
    var htmlContentToShow by remember { mutableStateOf<String?>(null) }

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
                    // 2. Identificação Fiscal Completa
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Identificação Fiscal",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(8.dp))

                                if (!item.receipt.accessKey.isNullOrBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Chave de Acesso:",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = item.receipt.accessKey,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(ClipData.newPlainText("Chave de Acesso", item.receipt.accessKey))
                                        }) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Copiar chave", modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                                }

                                if (!item.receipt.protocol.isNullOrBlank()) {
                                    Text(
                                        text = "Protocolo: ${item.receipt.protocol}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Text(
                                    text = "Modelo: ${item.receipt.model ?: "65 (NFC-e)"} | Ambiente: ${item.receipt.environment ?: "Produção"}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (!item.receipt.emissionType.isNullOrBlank()) {
                                    Text(
                                        text = "Tipo de Emissão: ${item.receipt.emissionType}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    // 3. Origem da Coleta & URL do QR Code
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Origem da Leitura & URL",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))

                                val sourceUrl = item.receipt.sourceUrl ?: item.importSource?.originalUrl
                                if (!sourceUrl.isNullOrBlank()) {
                                    Text(
                                        text = sourceUrl,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 3
                                    )
                                } else {
                                    Text(
                                        text = "URL não armazenada para esta nota.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Importado em: ${item.receipt.importedAt}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }

                    // 4. Arquivo HTML Salvo no Armazenamento
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Arquivo HTML Salvo",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))

                                val htmlPath = item.receipt.savedHtmlPath
                                if (!htmlPath.isNullOrBlank()) {
                                    Text(
                                        text = "Arquivo salvo no armazenamento:\n$htmlPath",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Text(
                                        text = "HTML original preservado na base de dados.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        htmlContentToShow = HtmlStorageManager.readHtmlFromFile(item.receipt.savedHtmlPath)
                                            ?: item.rawDocument?.rawContent
                                            ?: "Nenhum conteúdo HTML disponível."
                                        showHtmlDialog = true
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Visualizar HTML Salvo")
                                }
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

    // Modal de Visualização do HTML Salvo
    if (showHtmlDialog) {
        Dialog(onDismissRequest = { showHtmlDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.85f),
                shape = MaterialTheme.shapes.large
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "HTML Original Salvo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = { showHtmlDialog = false }) {
                            Text("Fechar")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small)
                            .padding(8.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = htmlContentToShow ?: "",
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall
                        )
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
