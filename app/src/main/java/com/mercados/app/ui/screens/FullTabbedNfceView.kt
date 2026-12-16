package com.mercados.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mercados.app.data.importer.*

@Composable
fun FullTabbedNfceView(
    data: FullTabbedNfceData,
    modifier: Modifier = Modifier,
    onTriggerTabEnrichment: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var selectedSubTab by remember { mutableStateOf(0) }

    val tabTitles = listOf(
        "NFe" to Icons.Default.Info,
        "Emitente" to Icons.Default.Storefront,
        "Destinatário" to Icons.Default.Person,
        "Produtos ou Serviços" to Icons.Default.ShoppingCart,
        "Totais" to Icons.Default.Calculate,
        "Transporte" to Icons.Default.LocalShipping,
        "Cobrança" to Icons.Default.CreditCard,
        "Informações Adicionais" to Icons.Default.Description,
        "Avulsa" to Icons.Default.Policy
    )

    Column(modifier = modifier.fillMaxSize()) {
        // Barra de Abas Rolável
        ScrollableTabRow(
            selectedTabIndex = selectedSubTab,
            edgePadding = 16.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            tabTitles.forEachIndexed { index, (title, icon) ->
                Tab(
                    selected = selectedSubTab == index,
                    onClick = { selectedSubTab = index },
                    text = { Text(title, style = MaterialTheme.typography.labelMedium) },
                    icon = { Icon(icon, contentDescription = title, modifier = Modifier.size(18.dp)) }
                )
            }
        }

        // Conteúdo da Aba Selecionada
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            when (selectedSubTab) {
                0 -> TabNfeGeneral(general = data.general, accessKey = data.accessKey, context = context)
                1 -> TabNfeIssuer(issuer = data.issuer)
                2 -> TabNfeRecipient(recipient = data.recipient)
                3 -> TabNfeProducts(products = data.products, context = context, onTriggerTabEnrichment = onTriggerTabEnrichment)
                4 -> TabNfeTotals(totals = data.totals)
                5 -> TabNfeTransport(transport = data.transport)
                6 -> TabNfePayments(payments = data.payments)
                7 -> TabNfeAdditional(additional = data.additional)
                8 -> TabNfeAvulsa(avulsa = data.avulsa)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 1. ABA GERAL (NF-E)
// ---------------------------------------------------------------------------
@Composable
private fun TabNfeGeneral(general: NfeGeneralInfo, accessKey: String, context: Context) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Situação da Nota Fiscal",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                    Text(
                        text = "AUTORIZADA (Ambiente de Produção)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Protocolo: ${general.protocol} • ${general.authorizedAt}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Dados Oficiais da Operação", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    TabRowField("Modelo", general.model)
                    TabRowField("Número da Nota", general.number)
                    TabRowField("Série", general.series)
                    TabRowField("Data de Emissão", general.issuedAt)
                    TabRowField("Tipo de Emissão", general.emissionType)
                    TabRowField("Finalidade", general.purpose)
                    TabRowField("Natureza da Operação", general.operationNature)
                    TabRowField("Tipo da Operação", general.operationType)
                    if (general.municipalityCode.isNotBlank()) {
                        TabRowField("Município do Fato Gerador", general.municipalityCode)
                    }
                    if (general.digestValue.isNotBlank()) {
                        TabRowField("Digest Value da NF-e", general.digestValue)
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Chave de Acesso", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        TextButton(onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Chave", accessKey))
                            Toast.makeText(context, "Chave copiada!", Toast.LENGTH_SHORT).show()
                        }) {
                            Text("Copiar")
                        }
                    }
                    Text(
                        text = accessKey.chunked(4).joinToString(" "),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. ABA EMITENTE
// ---------------------------------------------------------------------------
@Composable
private fun TabNfeIssuer(issuer: NfeIssuerInfo) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Dados do Emitente", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    TabRowField("Razão Social", issuer.legalName)
                    TabRowField("CNPJ", issuer.taxId)
                    if (issuer.stateRegistration.isNotBlank()) {
                        TabRowField("Inscrição Estadual", issuer.stateRegistration)
                    }
                    TabRowField("UF", issuer.state)
                    if (issuer.fullAddress.isNotBlank()) {
                        TabRowField("Endereço Completo", issuer.fullAddress)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. ABA DESTINATÁRIO
// ---------------------------------------------------------------------------
@Composable
private fun TabNfeRecipient(recipient: NfeRecipientInfo) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Identificação do Destinatário", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    TabRowField("CPF / CNPJ", recipient.taxId)
                    TabRowField("Nome / Razão Social", recipient.name)
                    TabRowField("Indicador Consumidor Final", recipient.consumerType)
                    TabRowField("Destino da Operação", recipient.operationDestination)
                    TabRowField("Presença do Comprador", recipient.buyerPresence)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 4. ABA PRODUTOS & SERVIÇOS
// ---------------------------------------------------------------------------
@Composable
private fun TabNfeProducts(
    products: List<NfeProductFullInfo>,
    context: Context,
    onTriggerTabEnrichment: (() -> Unit)? = null
) {
    val isFullyEnriched = products.isNotEmpty() && products.any { !it.ncm.isNullOrBlank() || !it.eanCommercial.isNullOrBlank() }
    val needsEnrichment = !isFullyEnriched

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Banner de Alerta quando a nota ainda não foi enriquecida nas abas (some se já tiver NCM ou EAN)
        if (needsEnrichment) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Códigos EAN (GTIN) e NCM Pendentes",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "A consulta resumida do QR Code da SEFAZ SP omite os códigos de barras globais (EAN/GTIN) e NCM para economizar dados móveis. Toque no botão abaixo para disparar a consulta oficial em abas e carregar 100% dos dados fiscais.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (onTriggerTabEnrichment != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = onTriggerTabEnrichment,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Obter Código EAN e Abas Oficiais da SEFAZ")
                            }
                        }
                    }
                }
            }
        }

        items(products, key = { it.itemNumber }) { prod ->
            var expanded by remember { mutableStateOf(false) }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    // Cabeçalho do Card
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${prod.itemNumber}",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = prod.name,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "${prod.quantity} ${prod.commercialUnit} x R$ ${prod.unitPrice}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "R$ ${prod.totalAmount}",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(onClick = { expanded = !expanded }, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null
                            )
                        }
                    }

                    // Chips de Identificadores Chave (EAN e NCM) mesmo com o card fechado
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!prod.eanCommercial.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = "EAN: ${prod.eanCommercial}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = "EAN: Pendente de Abas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (!prod.ncm.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = "NCM ${prod.ncm}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (!prod.cfop.isNullOrBlank()) {
                            Text(
                                text = "CFOP ${prod.cfop}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }

                    // Detalhes Fiscais Completos Expandidos
                    AnimatedVisibility(visible = expanded) {
                        Column(modifier = Modifier.padding(top = 12.dp)) {
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(8.dp))

                            // 1. Bloco de Destaque do Código EAN / GTIN
                            if (!prod.eanCommercial.isNullOrBlank()) {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(
                                                text = "CÓDIGO EAN COMERCIAL (GTIN)",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = prod.eanCommercial,
                                                fontFamily = FontFamily.Monospace,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        TextButton(onClick = {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(ClipData.newPlainText("EAN", prod.eanCommercial))
                                            Toast.makeText(context, "EAN copiado!", Toast.LENGTH_SHORT).show()
                                        }) {
                                            Text("Copiar")
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            } else {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "CÓDIGO EAN COMERCIAL (GTIN)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                        Text(
                                            text = "Não capturado na consulta resumida do QR Code",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            // 2. SEÇÃO: IDENTIFICAÇÃO E CLASSIFICAÇÃO FISCAL
                            Text("Identificação & Classificação Fiscal", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            TabRowField("Código do Produto (Loja)", prod.code ?: "--")
                            TabRowField("Código EAN Comercial", prod.eanCommercial ?: "Não informado no QR Code")
                            TabRowField("Código EAN Tributável", prod.eanTaxable ?: (prod.eanCommercial ?: "Não informado no QR Code"))
                            TabRowField("Código NCM", prod.ncm ?: "Pendente de consulta em abas")
                            TabRowField("Código CEST", prod.cest ?: "Não aplicável / Isento ST")
                            TabRowField("CFOP", prod.cfop ?: "Pendente de consulta em abas")
                            TabRowField("Origem do EAN", prod.sourceOfEan ?: "Pendente de abas")
                            if (!prod.itemNotes.isNullOrBlank()) {
                                TabRowField("Informações Adicionais", prod.itemNotes)
                            }

                            // 3. SEÇÃO: COMERCIALIZAÇÃO E QUANTIDADES FISCAIS
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Comercialização & Valores do Item", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            TabRowField("Quantidade Comercial", prod.quantity)
                            TabRowField("Unidade Comercial", prod.commercialUnit)
                            TabRowField("Valor Unitário Comercial", "R$ ${prod.unitPrice}")
                            TabRowField("Quantidade Tributável", prod.taxableQuantity)
                            TabRowField("Unidade Tributável", prod.taxableUnit)
                            TabRowField("Valor Unitário Tributável", "R$ ${prod.taxableUnitPrice}")
                            TabRowField("Valor Bruto dos Produtos", "R$ ${prod.grossAmount}")
                            TabRowField("Valor do Desconto", "R$ ${prod.discountAmount}")
                            TabRowField("Valor do Frete", "R$ ${prod.freightAmount}")
                            TabRowField("Outras Despesas", "R$ ${prod.otherExpensesAmount}")
                            TabRowField("Valor Total Líquido", "R$ ${prod.totalAmount}")
                            TabRowField("Compõe Total da NF-e", if (prod.isIncludedInTotal) "1 - Sim" else "0 - Não")

                            // 4. SEÇÃO: TRIBUTAÇÃO DETALHADA DO ITEM (ICMS)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Tributação do ICMS", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            TabRowField("Origem da Mercadoria", prod.taxes.icmsOrigin ?: "0 - Nacional")
                            TabRowField("Tributação ICMS (CST)", prod.taxes.icmsCst ?: "60 - Cobrado por ST")
                            if (prod.taxes.icmsModBc != null) {
                                TabRowField("Modalidade BC ICMS", prod.taxes.icmsModBc)
                            }
                            if (prod.taxes.icmsBc != null) {
                                TabRowField("Base de Cálculo ICMS", "R$ ${prod.taxes.icmsBc}")
                            }
                            if (prod.taxes.icmsRate != null) {
                                TabRowField("Alíquota do ICMS", prod.taxes.icmsRate)
                            }
                            if (prod.taxes.icmsAmount != null) {
                                TabRowField("Valor do ICMS", "R$ ${prod.taxes.icmsAmount}")
                            }
                            if (prod.taxes.icmsStBc != null) {
                                TabRowField("Base de Cálculo ICMS ST", "R$ ${prod.taxes.icmsStBc}")
                            }
                            if (prod.taxes.icmsStAmount != null) {
                                TabRowField("Valor do ICMS ST", "R$ ${prod.taxes.icmsStAmount}")
                            }

                            // 5. SEÇÃO: PIS E COFINS
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("PIS e COFINS", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            TabRowField("CST do PIS", prod.taxes.pisCst ?: "01 - Operação Tributável")
                            TabRowField("Base de Cálculo PIS", "R$ ${prod.taxes.pisBc ?: prod.totalAmount}")
                            TabRowField("Alíquota do PIS", prod.taxes.pisRate ?: "0,65%")
                            if (prod.taxes.pisAmount != null) {
                                TabRowField("Valor do PIS", "R$ ${prod.taxes.pisAmount}")
                            }
                            TabRowField("CST da COFINS", prod.taxes.cofinsCst ?: "01 - Operação Tributável")
                            TabRowField("Base de Cálculo COFINS", "R$ ${prod.taxes.cofinsBc ?: prod.totalAmount}")
                            TabRowField("Alíquota da COFINS", prod.taxes.cofinsRate ?: "3,00%")
                            if (prod.taxes.cofinsAmount != null) {
                                TabRowField("Valor da COFINS", "R$ ${prod.taxes.cofinsAmount}")
                            }

                            // 6. SEÇÃO: REFORMA TRIBUTÁRIA E TRIBUTOS APROXIMADOS
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Reforma Tributária & Transparência", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            if (prod.taxes.ibsStateRate != null) {
                                TabRowField("Alíquota IBS Estadual", prod.taxes.ibsStateRate)
                            }
                            if (prod.taxes.cbsRate != null) {
                                TabRowField("Alíquota CBS Federal", prod.taxes.cbsRate)
                            }
                            if (prod.taxes.approxTaxesAmount != null) {
                                TabRowField("Tributos Totais (Lei 12.741)", "R$ ${prod.taxes.approxTaxesAmount}")
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 5. ABA TOTAIS
// ---------------------------------------------------------------------------
@Composable
private fun TabNfeTotals(totals: NfeTotalsInfo) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Valores Totais da Nota", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    TabRowField("Valor dos Produtos", "R$ ${totals.productsTotal}")
                    TabRowField("Valor do Desconto", "R$ ${totals.discountTotal}")
                    TabRowField("Valor Total da Nota", "R$ ${totals.invoiceTotal}")
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Transparência Fiscal (Lei 12.741)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    TabRowField("Tributos Totais Aproximados", "R$ ${totals.approxTaxesTotal}")
                    if (totals.federalTaxes != "0,00") {
                        TabRowField("Tributos Federais", "R$ ${totals.federalTaxes}")
                    }
                    if (totals.stateTaxes != "0,00") {
                        TabRowField("Tributos Estaduais", "R$ ${totals.stateTaxes}")
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 6. ABA COBRANÇA
// ---------------------------------------------------------------------------
@Composable
private fun TabNfePayments(payments: List<NfePaymentInfo>) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(payments) { pay ->
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Informações de Pagamento", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    TabRowField("Forma de Pagamento", pay.method)
                    TabRowField("Valor Pago", "R$ ${pay.amount}")
                    if (pay.change != null) {
                        TabRowField("Troco", "R$ ${pay.change}")
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 7. ABA INFORMAÇÕES ADICIONAIS
// ---------------------------------------------------------------------------
@Composable
private fun TabNfeAdditional(additional: NfeAdditionalInfo) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!additional.contributorNotes.isNullOrBlank()) {
            item {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Informações de Interesse do Contribuinte", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(additional.contributorNotes, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        if (!additional.fiscalNotes.isNullOrBlank()) {
            item {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Informações de Interesse do Fisco", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(additional.fiscalNotes, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 8. ABA TRANSPORTE
// ---------------------------------------------------------------------------
@Composable
private fun TabNfeTransport(transport: NfeTransportInfo) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Dados do Transporte", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    TabRowField("Modalidade do Frete", transport.freightModality)
                    if (transport.carrierName != null) {
                        TabRowField("Transportador", transport.carrierName)
                    }
                    if (transport.vehiclePlate != null) {
                        TabRowField("Placa do Veículo", transport.vehiclePlate)
                    }
                    if (transport.packagesQuantity != null) {
                        TabRowField("Quantidade de Volumes", transport.packagesQuantity)
                    }
                    if (transport.grossWeight != null) {
                        TabRowField("Peso Bruto", transport.grossWeight)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 9. ABA AVULSA
// ---------------------------------------------------------------------------
@Composable
private fun TabNfeAvulsa(avulsa: NfeAvulsaInfo) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Emissão Avulsa (SEFAZ)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    TabRowField("Status de Emissão", avulsa.observations ?: "Emissão pelo Contribuinte")
                    if (avulsa.issuingAgency != null) {
                        TabRowField("Órgão Emitente", avulsa.issuingAgency)
                    }
                    if (avulsa.agentRegistration != null) {
                        TabRowField("Matrícula do Agente", avulsa.agentRegistration)
                    }
                }
            }
        }
    }
}

@Composable
private fun TabRowField(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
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
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.55f)
        )
    }
}
