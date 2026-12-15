package com.mercados.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.mercados.app.MercadosApplication
import com.mercados.app.ui.screens.*
import com.mercados.app.ui.viewmodel.BackupViewModel
import com.mercados.app.ui.viewmodel.PriceComparisonViewModel
import com.mercados.app.ui.viewmodel.ReceiptsViewModel
import com.mercados.app.ui.viewmodel.ScanImportViewModel

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Receipts : Screen("receipts", "Notas", Icons.Default.Receipt)
    object ScanImport : Screen("scan", "Escanear", Icons.Default.QrCodeScanner)
    object PriceComparison : Screen("compare", "Preços", Icons.Default.CompareArrows)
    object Backup : Screen("backup", "Backup", Icons.Default.Archive)
}

@Composable
fun AppNavigation(
    app: MercadosApplication,
    navController: NavHostController = rememberNavController()
) {
    val receiptsViewModel = androidx.lifecycle.viewmodel.compose.viewModel {
        ReceiptsViewModel(app.receiptRepository)
    }
    val scanImportViewModel = androidx.lifecycle.viewmodel.compose.viewModel {
        ScanImportViewModel(app.receiptRepository, app.batchPhotoProcessor)
    }
    val priceComparisonViewModel = androidx.lifecycle.viewmodel.compose.viewModel {
        PriceComparisonViewModel(app.priceHistoryRepository)
    }
    val backupViewModel = androidx.lifecycle.viewmodel.compose.viewModel {
        BackupViewModel(app.backupRepository)
    }

    val items = listOf(
        Screen.Receipts,
        Screen.ScanImport,
        Screen.PriceComparison,
        Screen.Backup
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            // Esconde bottom bar se estiver em telas filhas (como detalhes da nota)
            if (currentRoute in items.map { it.route }) {
                NavigationBar {
                    items.forEach { screen ->
                        NavigationBarItem(
                            icon = { Icon(screen.icon, contentDescription = screen.title) },
                            label = { Text(screen.title) },
                            selected = currentRoute == screen.route,
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Receipts.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Receipts.route) {
                ReceiptsScreen(
                    viewModel = receiptsViewModel,
                    onReceiptClick = { receiptId ->
                        navController.navigate("receipt_detail/$receiptId")
                    }
                )
            }

            composable(Screen.ScanImport.route) {
                ScanImportScreen(
                    viewModel = scanImportViewModel,
                    onReceiptImported = { receiptId, autoEnrich ->
                        navController.navigate("receipt_detail/$receiptId?autoEnrich=$autoEnrich")
                    }
                )
            }

            composable(Screen.PriceComparison.route) {
                PriceComparisonScreen(
                    viewModel = priceComparisonViewModel
                )
            }

            composable(Screen.Backup.route) {
                BackupScreen(
                    viewModel = backupViewModel
                )
            }

            composable(
                route = "receipt_detail/{receiptId}?autoEnrich={autoEnrich}",
                arguments = listOf(
                    navArgument("receiptId") { type = NavType.LongType },
                    navArgument("autoEnrich") { type = NavType.BoolType; defaultValue = false }
                )
            ) { backStackEntry ->
                val receiptId = backStackEntry.arguments?.getLong("receiptId") ?: 0L
                val autoEnrich = backStackEntry.arguments?.getBoolean("autoEnrich") ?: false
                ReceiptDetailScreen(
                    receiptId = receiptId,
                    repository = app.receiptRepository,
                    onBackClick = { navController.popBackStack() },
                    initialAutoStartEnrichment = autoEnrich
                )
            }
        }
    }
}
