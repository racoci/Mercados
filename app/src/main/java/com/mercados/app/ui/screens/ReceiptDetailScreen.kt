package com.mercados.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.mercados.app.data.dao.ReceiptWithDetails
import com.mercados.app.data.entity.fiscal.ReceiptItemEntity
import com.mercados.app.data.repository.ReceiptRepository
import com.mercados.app.data.storage.HtmlStorageManager
import com.mercados.app.domain.normalization.PriceNormalizer
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptDetailScreen(
    receiptId: Long,
    repository: ReceiptRepository,
    onBackClick: () -> Unit,
    initialAutoStartEnrichment: Boolean = false
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var receiptDetail by remember { mutableStateOf<ReceiptWithDetails?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var selectedTab by remember { mutableStateOf(if (initialAutoStartEnrichment) 1 else 0) } // 0: Itens & Compra, 1: Dados Fiscais, 2: Abas Oficiais, 3: HTML Salvo
    var autoStartEnrichment by remember { mutableStateOf(initialAutoStartEnrichment) }

    LaunchedEffect(receiptId) {
        coroutineScope.launch {
            receiptDetail = repository.getReceiptDetails(receiptId)
            isLoading = false
        }
    }
    val item = receiptDetail

    LaunchedEffect(item) {
        if (autoStartEnrichment && item != null) {
            val isFullyEnriched = item.items.isNotEmpty() && item.items.any { !it.sourceNcm.isNullOrBlank() || !it.sourceGtin.isNullOrBlank() }
            if (isFullyEnriched) {
                autoStartEnrichment = false
                selectedTab = 0
            }
        }
    }


    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = item?.issuer?.tradeName ?: item?.issuer?.legalName ?: "Detalhes da Nota",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item?.receipt?.number != null) {
                            Text(
                                text = "NFC-e Nº ${item.receipt.number} • Série ${item.receipt.series ?: "1"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (item != null) {
                        IconButton(onClick = {
                            shareReceiptSummary(context, item)
                        }) {
                            Icon(Icons.Default.Share, contentDescription = "Compartilhar Nota")
                        }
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
        } else if (item == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text("Nota fiscal não encontrada.")
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                // Abas Superiores
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Itens & Compra") },
                        icon = { Icon(Icons.Default.ShoppingCart, contentDescription = null) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Dados Fiscais") },
                        icon = { Icon(Icons.Default.FactCheck, contentDescription = null) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Abas Oficiais") },
                        icon = { Icon(Icons.Default.Layers, contentDescription = null) }
                    )
                    Tab(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        text = { Text("HTML Salvo") },
                        icon = { Icon(Icons.Default.Code, contentDescription = null) }
                    )
                }

                // Conteúdo de Cada Aba
                when (selectedTab) {
                    0 -> TabItemsAndPurchase(item = item)
                    1 -> TabFiscalAudit(
                        item = item,
                        context = context,
                        receiptId = receiptId,
                        repository = repository,
                        onReload = {
                            coroutineScope.launch {
                                receiptDetail = repository.getReceiptDetails(receiptId)
                            }
                        },
                        autoStartEnrichment = autoStartEnrichment,
                        onEnrichmentFinished = { autoStartEnrichment = false }
                    )
                    2 -> {
                        val fullTabbedData = remember(item) {
                            com.mercados.app.data.importer.TabbedNfceParser.parseToFullTabs(
                                html = item.rawDocument?.rawContent.orEmpty(),
                                basicParsed = item.toParsedNfce()
                            )
                        }
                        FullTabbedNfceView(
                            data = fullTabbedData,
                            onTriggerTabEnrichment = {
                                selectedTab = 1
                                autoStartEnrichment = true
                            }
                        )
                    }
                    3 -> TabSavedHtmlViewer(item = item, context = context)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// ABA 0: ITENS & COMPRA
// ---------------------------------------------------------------------------
@Composable
private fun TabItemsAndPurchase(item: ReceiptWithDetails) {
    var searchQuery by remember { mutableStateOf("") }

    val filteredItems = remember(searchQuery, item.items) {
        if (searchQuery.isBlank()) {
            item.items
        } else {
            item.items.filter {
                it.sourceName.contains(searchQuery, ignoreCase = true) ||
                (it.sourceCode?.contains(searchQuery, ignoreCase = true) == true)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Resumo Financeiro em Destaque
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Valor Total Pago",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.receipt.totalDocumentMinor?.let { PriceNormalizer.formatMinorToBrl(it) } ?: "R$ --",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Forma de Pagamento",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            val payDesc = item.payments.firstOrNull()?.methodDescription ?: "Não especificado"
                            Text(
                                text = payDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Tributos Aprox.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            val taxFormatted = item.receipt.totalTaxMinor?.let { PriceNormalizer.formatMinorToBrl(it) } ?: "R$ 0,00"
                            Text(
                                text = taxFormatted,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // 2. Informações do Estabelecimento
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = item.issuer?.tradeName ?: item.issuer?.legalName ?: "Estabelecimento",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (!item.issuer?.taxId.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "CNPJ: ${item.issuer?.taxId}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!item.issuer?.legalName.isNullOrBlank() && item.issuer?.legalName != item.issuer?.tradeName) {
                        Text(
                            text = "Razão Social: ${item.issuer?.legalName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Data da Compra: ${item.receipt.issuedAt ?: "N/D"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 3. Cabeçalho de Itens e Campo de Busca
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Produtos Comprados (${item.items.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${filteredItems.size} exibidos",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (item.items.size > 4) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filtrar itens pelo nome...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpar")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        // 4. Lista dos Itens
        items(filteredItems, key = { it.id }) { receiptItem ->
            EnhancedReceiptItemCard(item = receiptItem)
        }
    }
}

@Composable
private fun EnhancedReceiptItemCard(item: ReceiptItemEntity) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Badge com número do item
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${item.itemNumber}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Descrição e detalhes
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.sourceName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Badge de Quantidade & Unidade
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${item.quantity} ${item.commercialUnit ?: "UN"}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    // Preço Unitário
                    Text(
                        text = "x R$ ${item.unitPrice ?: "--"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Código do produto
                    if (!item.sourceCode.isNullOrBlank()) {
                        Text(
                            text = "• Cód: ${item.sourceCode}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
                // Chips de NCM, CFOP, EAN quando enriquecidos
                if (!item.sourceNcm.isNullOrBlank() || !item.sourceGtin.isNullOrBlank() || !item.sourceCfop.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!item.sourceNcm.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = "NCM ${item.sourceNcm}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (!item.sourceGtin.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = "EAN ${item.sourceGtin}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (!item.sourceCfop.isNullOrBlank()) {
                            Text(
                                text = "CFOP ${item.sourceCfop}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Total do Item
            Text(
                text = item.netAmountMinor?.let { PriceNormalizer.formatMinorToBrl(it) } ?: "R$ --",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

// ---------------------------------------------------------------------------
// ABA 1: DADOS FISCAIS & AUDITORIA
// ---------------------------------------------------------------------------
@Composable
private fun TabFiscalAudit(
    item: ReceiptWithDetails,
    context: Context,
    receiptId: Long,
    repository: ReceiptRepository,
    onReload: () -> Unit,
    autoStartEnrichment: Boolean = false,
    onEnrichmentFinished: () -> Unit = {}
) {
    var isAutomating by remember { mutableStateOf(false) }
    var showAutomationModal by remember { mutableStateOf(false) }

    LaunchedEffect(autoStartEnrichment) {
        if (autoStartEnrichment) {
            showAutomationModal = true
        }
    }

    var automationStepTitle by remember { mutableStateOf("1. Conectando à SEFAZ SP...") }
    var automationStepStatus by remember { mutableStateOf("IN_PROGRESS") } // IN_PROGRESS, SUCCESS, FAILED, CAPTCHA
    var automationErrorMessage by remember { mutableStateOf<String?>(null) }
    var automationUserActionHint by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 0. Card de Enriquecimento Automatizado de Abas (aparece apenas se a nota ainda não possuir NCM/GTIN das abas)
        val isFullyEnriched = item.items.isNotEmpty() && item.items.any { !it.sourceNcm.isNullOrBlank() || !it.sourceGtin.isNullOrBlank() }
        if (!isFullyEnriched) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Enriquecimento de Abas (NCM, CFOP, EAN)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Automatiza a consulta em abas da SEFAZ para capturar o Código EAN global, NCM, CFOP e detalhamento tributário de cada produto.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                val targetUrl = item.receipt.sourceUrl
                                    ?: item.importSource?.originalUrl
                                    ?: item.receipt.accessKey?.let { com.mercados.app.data.importer.QrCodeHelper.normalizeUrl(it) }
                                if (targetUrl.isNullOrBlank()) {
                                    Toast.makeText(context, "Chave de acesso não disponível para consulta.", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                showAutomationModal = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isAutomating
                        ) {
                            if (isAutomating) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Consultando Abas na SEFAZ...")
                            } else {
                                Icon(Icons.Default.DownloadForOffline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Obter Dados Completos em Abas")
                            }
                        }
                    }
                }
            }
        }

        // 1. Chave de Acesso Oficial (44 dígitos)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Chave de Acesso (44 dígitos)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (!item.receipt.accessKey.isNullOrBlank()) {
                            FilledTonalButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Chave de Acesso", item.receipt.accessKey))
                                    Toast.makeText(context, "Chave copiada para a área de transferência!", Toast.LENGTH_SHORT).show()
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copiar", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val formattedKey = item.receipt.accessKey?.chunked(4)?.joinToString(" ") ?: "Chave não disponível"
                    Text(
                        text = formattedKey,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // 2. Metadados Oficiais da Nota
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Identificação do Documento Fiscal",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    MetadataRow("Modelo", "65 (Nota Fiscal de Consumidor Eletrônica)")
                    MetadataRow("Número da Nota", item.receipt.number ?: "N/D")
                    MetadataRow("Série", item.receipt.series ?: "1")
                    MetadataRow("Tipo de Emissão", item.receipt.emissionType ?: "EMISSÃO NORMAL")
                    MetadataRow("Protocolo de Autorização", item.receipt.protocol ?: "N/D")
                    MetadataRow("Data/Hora Emissão", item.receipt.issuedAt ?: "N/D")
                    MetadataRow("Ambiente", item.receipt.environment ?: "Produção")
                    MetadataRow("Versão do XML", item.receipt.xmlVersion ?: "4.00")
                }
            }
        }

        // 3. Dados do Consumidor
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Dados do Consumidor",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    val cpf = item.consumer?.taxId ?: "Não informado (Consumidor anônimo)"
                    MetadataRow("CPF", cpf)

                    val name = item.consumer?.name ?: "Consumidor Final"
                    MetadataRow("Nome", name)
                }
            }
        }

        // 4. Tributos Detalhados (Lei 12.741)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Transparência Tributária (Lei 12.741)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    val totalTaxes = item.receipt.totalTaxMinor?.let { PriceNormalizer.formatMinorToBrl(it) } ?: "R$ 0,00"
                    MetadataRow("Total Aproximado de Tributos", totalTaxes)
                }
            }
        }

        // 5. Origem da Coleta & URL do QR Code
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Origem da Leitura & URL do QR Code",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    val url = item.receipt.sourceUrl ?: item.importSource?.originalUrl
                    if (!url.isNullOrBlank()) {
                        Text(
                            text = url,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                context.startActivity(intent)
                            }) {
                                Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Abrir no Navegador")
                            }

                            OutlinedButton(onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("URL NFC-e", url))
                                Toast.makeText(context, "URL copiada!", Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copiar URL")
                            }
                        }
                    } else {
                        Text(
                            text = "URL do QR Code não armazenada para esta nota.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Data/Hora de Importação: ${item.receipt.importedAt}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }

    // Dialog com WebView interativo para a automação de abas
    if (showAutomationModal) {
        val targetUrl = item.receipt.sourceUrl
            ?: item.importSource?.originalUrl
            ?: item.receipt.accessKey?.let { com.mercados.app.data.importer.QrCodeHelper.normalizeUrl(it) }
        if (!targetUrl.isNullOrBlank()) {
            Dialog(onDismissRequest = {
                showAutomationModal = false
                onEnrichmentFinished()
            }) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.92f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            // Cabeçalho do Diálogo
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Automação de Abas da SEFAZ",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Captura de NCM, CFOP, EAN e Tributos",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = {
                                    showAutomationModal = false
                                    onEnrichmentFinished()
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = "Fechar")
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Card de Status do Passo Atual e Diagnóstico de Falha
                            val containerColor = when (automationStepStatus) {
                                "SUCCESS" -> MaterialTheme.colorScheme.primaryContainer
                                "CAPTCHA" -> MaterialTheme.colorScheme.tertiaryContainer
                                "FAILED" -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.secondaryContainer
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = containerColor),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        when (automationStepStatus) {
                                            "SUCCESS" -> Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                            "CAPTCHA" -> Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
                                            "FAILED" -> Icon(Icons.Default.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                                            else -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = automationStepTitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    if (automationErrorMessage != null) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Motivo: $automationErrorMessage",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }

                                    if (automationUserActionHint != null) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "💡 O que você pode fazer: $automationUserActionHint",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }

                                    if (automationStepStatus == "FAILED" || automationStepStatus == "CAPTCHA") {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
                                                    context.startActivity(intent)
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Abrir no Chrome", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // WebView Interativo
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            ) {
                                AndroidView(
                                    factory = { ctx ->
                                        WebView(ctx).apply {
                                            settings.apply {
                                                javaScriptEnabled = true
                                                domStorageEnabled = true
                                                userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
                                                loadWithOverviewMode = true
                                                useWideViewPort = true
                                            }

                                            if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
                                                androidx.webkit.WebSettingsCompat.setRequestedWithHeaderOriginAllowList(
                                                    this.settings,
                                                    emptySet()
                                                )
                                            }

                                            addJavascriptInterface(object {
                                                @android.webkit.JavascriptInterface
                                                fun onStepUpdate(stepName: String, status: String, message: String?, userAction: String?) {
                                                    post {
                                                        automationStepTitle = stepName
                                                        automationStepStatus = status
                                                        automationErrorMessage = message
                                                        automationUserActionHint = userAction
                                                    }
                                                }

                                                @android.webkit.JavascriptInterface
                                                fun onHtmlReady(html: String) {
                                                    post {
                                                        automationStepTitle = "Salvando dados de todas as abas..."
                                                        automationStepStatus = "IN_PROGRESS"
                                                        coroutineScope.launch {
                                                            try {
                                                                repository.enrichReceiptWithHtml(receiptId, html)
                                                                onReload()
                                                                automationStepTitle = "Abas e produtos extraídos com sucesso!"
                                                                automationStepStatus = "SUCCESS"
                                                                showAutomationModal = false
                                                                onEnrichmentFinished()
                                                                Toast.makeText(context, "Nota enriquecida com sucesso com dados completos de todas as abas!", Toast.LENGTH_LONG).show()
                                                            } catch (e: Exception) {
                                                                automationStepTitle = "Erro ao salvar dados: ${e.message}"
                                                                automationStepStatus = "FAILED"
                                                                automationErrorMessage = e.message
                                                                automationUserActionHint = "Tente novamente ou verifique os logs."
                                                            }
                                                        }
                                                    }
                                                }
                                            }, "AndroidAutomation")

                                            webViewClient = object : WebViewClient() {
                                                override fun onPageFinished(view: WebView?, url: String?) {
                                                    super.onPageFinished(view, url)
                                                    val jsScript = """
                                                        (async function() {
                                                            if (window.__extractedDone || window.__tabNavigating) return;

                                                            function sleep(ms) {
                                                                return new Promise(resolve => setTimeout(resolve, ms));
                                                            }

                                                            // 1. Verifica se houve bloqueio WAF da SEFAZ (Request Rejected)
                                                            if (document.body && document.body.innerText && document.body.innerText.includes('The requested URL was rejected')) {
                                                                AndroidAutomation.onStepUpdate(
                                                                    'Passo 2 Bloqueado: Firewall F5 da SEFAZ rejeitou o postback automático',
                                                                    'FAILED',
                                                                    'O firewall de segurança (F5 ASM) identificou a chamada como automação.',
                                                                    'Toque no botão \"Abrir no Chrome\" acima para carregar no navegador do sistema sem bloqueio.'
                                                                );
                                                                return;
                                                            }

                                                            // 2. Verifica se a SEFAZ exigiu desafio humano de CAPTCHA
                                                            const captchaFrame = document.querySelector('iframe[src*=\"captcha\"], iframe[src*=\"recaptcha\"], iframe[src*=\"hcaptcha\"], #divCaptcha, .g-recaptcha');
                                                            if (captchaFrame && captchaFrame.offsetParent !== null) {
                                                                AndroidAutomation.onStepUpdate(
                                                                    'Passo 3: Desafio de CAPTCHA detectado',
                                                                    'CAPTCHA',
                                                                    'A SEFAZ exigiu confirmação humana.',
                                                                    'Por favor, resolva o quebra-cabeça na tela abaixo para prosseguir com a leitura das abas.'
                                                                );
                                                                return;
                                                            }

                                                            // 3. Se estiver na página de consulta resumida com o botão de abas
                                                            const btn = document.getElementById('btnVisualizarAbas');
                                                            if (btn && !window.__clickedAbas) {
                                                                AndroidAutomation.onStepUpdate(
                                                                    'Passo 2: Abrindo consulta completa em abas...',
                                                                    'IN_PROGRESS',
                                                                    null,
                                                                    'Aguarde a transição para a visualização em abas.'
                                                                );
                                                                window.__clickedAbas = true;
                                                                await sleep(1000);
                                                                try {
                                                                    btn.click();
                                                                } catch(e) {
                                                                    console.error(e);
                                                                }
                                                                return;
                                                            }

                                                            // 4. Se as abas já estiverem no DOM, navega ABA POR ABA para garantir que o Ajax da SEFAZ carregue tudo!
                                                            const tabContainer = document.querySelector('#Prod, #Conteudo_pnlNFe_tabProdServ, #Conteudo_pnlNFe, .ajax__tab_container');
                                                            if (tabContainer && !window.__tabNavigating) {
                                                                window.__tabNavigating = true;
                                                                AndroidAutomation.onStepUpdate(
                                                                    'Iniciando navegação sequencial aba por aba da SEFAZ...',
                                                                    'IN_PROGRESS',
                                                                    null,
                                                                    null
                                                                );

                                                                // IDs padrão das abas oficiais do AjaxControlToolkit da SEFAZ SP
                                                                const tabIds = [
                                                                    '__tab_Conteudo_pnlNFe_tabNFe',
                                                                    '__tab_Conteudo_pnlNFe_tabEmitente',
                                                                    '__tab_Conteudo_pnlNFe_tabDestinatario',
                                                                    '__tab_Conteudo_pnlNFe_tabProdServ',
                                                                    '__tab_Conteudo_pnlNFe_tabTotais',
                                                                    '__tab_Conteudo_pnlNFe_tabTransporte',
                                                                    '__tab_Conteudo_pnlNFe_tabCobranca',
                                                                    '__tab_Conteudo_pnlNFe_tabInfAdic'
                                                                ];

                                                                const tabElements = [];
                                                                for (let id of tabIds) {
                                                                    const el = document.getElementById(id);
                                                                    if (el) tabElements.push(el);
                                                                }

                                                                if (tabElements.length === 0) {
                                                                    document.querySelectorAll('.ajax__tab_tab, [id*=\"__tab_Conteudo_pnlNFe_\"]').forEach(e => tabElements.push(e));
                                                                }

                                                                for (let i = 0; i < tabElements.length; i++) {
                                                                    const tab = tabElements[i];
                                                                    const title = tab.innerText.trim() || `Aba ${'$'}{i+1}`;
                                                                    AndroidAutomation.onStepUpdate(
                                                                        `Navegando: Aba ${'$'}{title} (${'$'}{i+1}/${'$'}{tabElements.length})...`,
                                                                        'IN_PROGRESS',
                                                                        null,
                                                                        null
                                                                    );
                                                                    try {
                                                                        tab.click();
                                                                        tab.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true }));
                                                                        if (window.${'$'}find && window.${'$'}find('Conteudo_pnlNFe')) {
                                                                            window.${'$'}find('Conteudo_pnlNFe').set_activeTabIndex(i);
                                                                        }
                                                                    } catch(e) {}
                                                                    await sleep(750);

                                                                    // Na aba de Produtos ou Serviços, expande os detalhes fiscais de todos os itens
                                                                    if (tab.id.includes('tabProdServ') || title.toLowerCase().includes('produto')) {
                                                                        AndroidAutomation.onStepUpdate(
                                                                            'Expandindo detalhes de todos os produtos (NCM, CFOP, EAN)...',
                                                                            'IN_PROGRESS',
                                                                            null,
                                                                            null
                                                                        );
                                                                        const expandables = document.querySelectorAll('#Conteudo_pnlNFe_tabProdServ input[type=\"button\"], #Conteudo_pnlNFe_tabProdServ a, [id*=\"btnDetalhe\"], [id*=\"btnExpandir\"], .prod-item, table.tabela_prod tr');
                                                                        for (let btnExp of expandables) {
                                                                            try {
                                                                                if (btnExp.value && (btnExp.value.includes('Voltar') || btnExp.value.includes('Nova Consulta'))) continue;
                                                                                btnExp.click();
                                                                                btnExp.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true }));
                                                                            } catch(e) {}
                                                                        }
                                                                        await sleep(1000);
                                                                    }

                                                                // Todas as abas navegadas e produtos expandidos
                                                                AndroidAutomation.onStepUpdate(
                                                                    'Todas as abas navegadas e dados coletados com sucesso!',
                                                                    'SUCCESS',
                                                                    null,
                                                                    null
                                                                );
                                                                window.__extractedDone = true;
                                                                await sleep(400);
                                                                AndroidAutomation.onHtmlReady(document.documentElement.outerHTML);
                                                            }
                                                        })();
                                                    """.trimIndent()
                                                    view?.evaluateJavascript(jsScript, null)
                                                }
                                            }

                                            loadUrl(targetUrl)
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }
    }

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.55f)
        )
    }
}

// ---------------------------------------------------------------------------
// ABA 2: HTML SALVO & VISUALIZADOR (WEBVIEW OU RAW)
// ---------------------------------------------------------------------------
@Composable
private fun TabSavedHtmlViewer(item: ReceiptWithDetails, context: Context) {
    var viewMode by remember { mutableStateOf(0) } // 0: WebView Renderizado, 1: Código Fonte Raw

    // Obtém o conteúdo HTML do arquivo em disco ou do banco
    val htmlContent = remember(item) {
        HtmlStorageManager.readHtmlFromFile(item.receipt.savedHtmlPath)
            ?: item.rawDocument?.rawContent
            ?: "<html><body><p>Nenhum conteúdo HTML disponível.</p></body></html>"
    }

    val savedFile = remember(item) {
        item.receipt.savedHtmlPath?.let { File(it) }?.takeIf { it.exists() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Barra de Informações do Arquivo e Alternador
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = savedFile?.name ?: "nfce_salva.html",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        val sizeKb = (htmlContent.toByteArray().size / 1024.0)
                        Text(
                            text = String.format(java.util.Locale("pt", "BR"), "Tamanho: %.1f KB", sizeKb),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("HTML da Nota", htmlContent))
                            Toast.makeText(context, "Código HTML copiado!", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copiar HTML", modifier = Modifier.size(20.dp))
                        }

                        if (savedFile != null) {
                            IconButton(onClick = {
                                shareHtmlFile(context, savedFile)
                            }) {
                                Icon(Icons.Default.Share, contentDescription = "Compartilhar Arquivo", modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }

                if (savedFile != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = savedFile.absolutePath,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Seletor de Modo: Página Renderizada vs. Código-Fonte
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = viewMode == 0,
                        onClick = { viewMode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Página Web")
                    }

                    SegmentedButton(
                        selected = viewMode == 1,
                        onClick = { viewMode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Código-Fonte")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Visualizador
        if (viewMode == 0) {
            // MODO 1: WebView Interativo Renderizado
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webViewClient = WebViewClient()
                            settings.apply {
                                javaScriptEnabled = false // Segurança
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                setSupportZoom(true)
                                builtInZoomControls = true
                                displayZoomControls = false
                            }
                            loadDataWithBaseURL(
                                "https://www.nfce.fazenda.sp.gov.br/",
                                htmlContent,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            // MODO 2: Código-Fonte com Rolagem Horizontal e Vertical
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1E1E1E))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = htmlContent,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD4D4D4),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                )
            }
        }
    }
}

private fun shareReceiptSummary(context: Context, item: ReceiptWithDetails) {
    val storeName = item.issuer?.tradeName ?: item.issuer?.legalName ?: "Estabelecimento"
    val totalStr = item.receipt.totalDocumentMinor?.let { PriceNormalizer.formatMinorToBrl(it) } ?: "R$ --"
    val itemsSummary = item.items.joinToString("\n") { "• ${it.sourceName}: ${it.quantity} ${it.commercialUnit ?: "UN"} x R$ ${it.unitPrice} = ${it.netAmountMinor?.let { cents -> PriceNormalizer.formatMinorToBrl(cents) }}" }

    val shareText = """
        🧾 NFC-e: $storeName
        Total: $totalStr
        Data: ${item.receipt.issuedAt ?: "N/D"}
        Chave: ${item.receipt.accessKey ?: "N/D"}
        
        Itens:
        $itemsSummary
    """.trimIndent()

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "NFC-e $storeName")
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(intent, "Compartilhar Nota Fiscal"))
}

private fun shareHtmlFile(context: Context, file: File) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/html"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartilhar Arquivo HTML"))
    } catch (e: Exception) {
        // Fallback de compartilhamento por texto
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, file.readText())
        }
        context.startActivity(Intent.createChooser(intent, "Compartilhar HTML"))
    }
}
