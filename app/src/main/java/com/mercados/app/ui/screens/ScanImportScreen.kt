package com.mercados.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.mercados.app.ui.components.CameraQrScanner
import com.mercados.app.ui.viewmodel.ImportUiState
import com.mercados.app.ui.viewmodel.ScanImportViewModel

private const val EXAMPLE_URL = "https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=35261248124369000132650010000750811937839314|3|1"

private const val EXAMPLE_TEXT = """DOCUMENTO AUXILIAR DA NOTA FISCAL DE CONSUMIDOR ELETRÔNICA

VITALLE EMPORIO NATURAL LTDA
CNPJ: 48.124.369/0001-32
Rua do Vaticano , 30 , ANEXO MERCADO , Jardim Sao Domingos , Americana , SP
CAMOMILA NACIONAL (Código: 137 )
Qtde.:0,074   UN: KG   Vl. Unit.:   99    Vl. Total
7,33
ALFAZEMA FLOR (Código: 555 )
Qtde.:0,096   UN: KG   Vl. Unit.:   299    Vl. Total
28,70
MACA PERUANA (Código: 252 )
Qtde.:0,116   UN: KG   Vl. Unit.:   129    Vl. Total
14,96
SOPA LOW CARB (Código: CFOP5102 )
Qtde.:1   UN: UN   Vl. Unit.:   19,9    Vl. Total
19,90
CRAVO EM GRAO (Código: 157 )
Qtde.:0,075   UN: KG   Vl. Unit.:   149    Vl. Total
11,17
DRAGEADO AMENDOA (Código: 125 )
Qtde.:0,06   UN: KG   Vl. Unit.:   299    Vl. Total
17,94
LOURO EM FOLHAS (Código: 185 )
Qtde.:1   UN: UN   Vl. Unit.:   6    Vl. Total
6,00
MORANGO LIOFI ZERO (Código: 309 )
Qtde.:0,074   UN: KG   Vl. Unit.:   599    Vl. Total
44,33
MORANGO LIOFI ZERO (Código: 309 )
Qtde.:0,056   UN: KG   Vl. Unit.:   599    Vl. Total
33,54
Qtd. total de itens:9
Valor a pagar R$:183,87
Forma de pagamento:Valor pago R$:
Cartão de Crédito183,87
TrocoNaN
Informação dos Tributos Totais Incidentes (Lei Federal 12.741/2012) R$
60,36
Informações gerais da Nota
EMISSÃO NORMAL

Número: 75081 Série: 1 Emissão: 02/12/2026 19:49:58 - Via Consumidor

Protocolo de Autorização: 13526008333429232 02/12/2026 19:49:52

Ambiente de Produção - Versão XML: 4.00 - Versão XSLT: 2.05
Chave de acesso
Consulte pela Chave de Acesso em https://www.nfce.fazenda.sp.gov.br/consulta

Chave de acesso:
3526 1248 1243 6900 0132 6500 1000 0750 8119 3783 9314
Consumidor
CPF: 540.551.048-39
Nome: Consumidor Final
Informações de interesse do contribuinte
Total aproximado de tributos: R$ 60,36 (32,83%) Federais R$ 27,27 (14,83%) Estaduais R$ 33,10 (18,00%) . Fonte IBPT.
Data/Hora: 02/12/2026 20:34"""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanImportScreen(
    viewModel: ScanImportViewModel,
    onReceiptImported: (Long, Boolean) -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var inputUrl by remember { mutableStateOf("") }
    var inputText by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(0) } // 0: Câmera e Fotos, 1: Texto/HTML
    var isCameraOpen by remember { mutableStateOf(false) }

    // Launcher de permissão de câmera
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            isCameraOpen = true
        }
    }

    fun startCameraScan() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            isCameraOpen = true
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Launcher compatível com Android antigo e novo (SAF - GetMultipleContents)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.importFromPhotoUris(uris)
        }
    }

    // Se a câmera estiver aberta, exibe o scanner em tela cheia
    if (isCameraOpen) {
        CameraQrScanner(
            onQrCodeScanned = { qrText ->
                isCameraOpen = false
                viewModel.importFromUrl(qrText)
            },
            onClose = {
                isCameraOpen = false
            }
        )
        return
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Escanear e Importar Notas") }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Estado de Feedback
            when (val state = uiState) {
                is ImportUiState.Loading -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(text = state.message, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
                is ImportUiState.BatchRunning -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Processando fotos em lote: ${state.progress.current} de ${state.progress.total}",
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { if (state.progress.total > 0) state.progress.current.toFloat() / state.progress.total else 0f },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Sucessos: ${state.progress.successCount} | Falhas: ${state.progress.failureCount}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
                is ImportUiState.BatchComplete -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Lote de fotos finalizado!",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Total de notas importadas com sucesso: ${state.successCount}")
                            if (state.failureCount > 0) {
                                Text("Fotos sem QR Code legível ou com falha: ${state.failureCount}", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
                is ImportUiState.Success -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = state.message,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = {
                                onReceiptImported(state.receiptId, state.autoEnrich)
                                viewModel.resetState()
                            }) {
                                Text("Ver Detalhes da Nota")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
                is ImportUiState.Error -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = state.message,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
                is ImportUiState.Idle -> {}
            }

            // Seleção de método de entrada
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Fotos & QR Code") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Texto / HTML") }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (selectedTab == 0) {
                // Seção 1: Escaneamento ao vivo pela câmera
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Ler QR Code com a Câmera",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Abra a câmera e aponte para o QR Code da nota fiscal eletrônica para ler e extrair os dados em tempo real.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { startCameraScan() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Abrir Câmera")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Seção 2: Extração em lote de fotos anteriores
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Extrair Notas de Fotos Anteriores",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Selecione uma ou mais fotos de cupons/notas fiscais da galeria com o QR Code visível. O app extrairá os dados automaticamente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { photoPickerLauncher.launch("image/*") },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Selecionar Fotos da Galeria")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Seção 2: URL ou chave da NFC-e
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "URL do QR Code da NFC-e Paulista",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Cole a URL extraída do QR Code ou a chave de acesso de 44 dígitos:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = inputUrl,
                            onValueChange = { inputUrl = it },
                            label = { Text("URL ou Chave") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = false,
                            maxLines = 3
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.importFromUrl(inputUrl) },
                                modifier = Modifier.weight(1f),
                                enabled = inputUrl.isNotBlank()
                            ) {
                                Text("Importar")
                            }

                            OutlinedButton(
                                onClick = { inputUrl = EXAMPLE_URL },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Usar Exemplo")
                            }
                        }
                    }
                }
            } else {
                // Seção 3: Importação direta por Texto/HTML
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Importar Texto ou HTML da Nota",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Cole o texto copiado da consulta pública da SEFAZ SP ou código HTML:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            label = { Text("Conteúdo da Nota Fiscal") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            maxLines = 15
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.importFromRawText(inputText) },
                                modifier = Modifier.weight(1f),
                                enabled = inputText.isNotBlank()
                            ) {
                                Text("Processar Texto")
                            }

                            OutlinedButton(
                                onClick = { inputText = EXAMPLE_TEXT },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Colar Exemplo")
                            }
                        }
                    }
                }
            }
        }
    }
}
