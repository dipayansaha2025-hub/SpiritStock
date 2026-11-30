package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.AlcoholProductEntity
import com.example.data.local.BarLedgerDatabase
import com.example.data.repository.BarLedgerRepository
import com.example.data.repository.SaleChannel
import com.example.data.session.SessionManager
import com.example.data.session.UserRole
import com.example.data.socket.BarSocketService
import com.example.ui.BarLedgerViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BartenderPosScreen
import com.example.ui.screens.EditProductSheet
import com.example.ui.screens.OwnerShellScreen
import com.example.ui.screens.RecordSaleSheet
import com.example.ui.theme.BarLedgerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BarLedgerTheme {
                BarLedgerRoot()
            }
        }
    }
}

@Composable
fun BarLedgerRoot() {
    val context = LocalContext.current.applicationContext
    val viewModel: BarLedgerViewModel = viewModel(
        factory = remember {
            val db = BarLedgerDatabase.getInstance(context)
            val socketService = BarSocketService()
            val repo = BarLedgerRepository(db, socketService)
            val sessionManager = SessionManager(context)
            BarLedgerViewModel.Factory(repo, sessionManager, socketService)
        }
    )

    val ownerConfig by viewModel.ownerConfig.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val intakes by viewModel.intakes.collectAsStateWithLifecycle()
    val employees by viewModel.employees.collectAsStateWithLifecycle()
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val socketState by viewModel.socketState.collectAsStateWithLifecycle()
    val analyticsSummary by viewModel.analyticsSummary.collectAsStateWithLifecycle()
    val analyticsChannelFilter by viewModel.analyticsChannelFilter.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var productForSale by remember { mutableStateOf<AlcoholProductEntity?>(null) }
    var productForEdit by remember { mutableStateOf<AlcoholProductEntity?>(null) }

    val activeCurrency = ownerConfig?.currencySymbol ?: "₹"

    when {
        ownerConfig == null || session.role == UserRole.NONE -> {
            AuthScreen(
                ownerConfig = ownerConfig,
                authError = authError,
                onClearError = viewModel::clearAuthError,
                onSetupOwner = viewModel::setupOwner,
                onOwnerLogin = viewModel::loginAsOwner,
                onEmployeeLogin = viewModel::loginAsEmployee
            )
        }

        session.role == UserRole.OWNER -> {
            val config = ownerConfig!!
            OwnerShellScreen(
                ownerConfig = config,
                session = session,
                products = products,
                intakes = intakes,
                employees = employees,
                sales = sales,
                socketState = socketState,
                analyticsSummary = analyticsSummary,
                analyticsChannelFilter = analyticsChannelFilter,
                snackbarHostState = snackbarHostState,
                onSelectAnalyticsChannel = viewModel::setAnalyticsChannelFilter,
                onSellProduct = { productForSale = it },
                onEditProduct = { productForEdit = it },
                onSubmitStockIn = viewModel::recordWholesalerStockIn,
                onRegisterEmployee = viewModel::registerEmployee,
                onToggleEmployeeActive = viewModel::toggleEmployeeActive,
                onToggleSocketHub = viewModel::toggleSocketHub,
                onUpdateCurrency = viewModel::updateCurrency,
                onUpdateSocketPort = { port ->
                    viewModel.updateSocketConnection(session.socketHost, port)
                },
                onSignOut = viewModel::logout
            )
        }

        session.role == UserRole.EMPLOYEE -> {
            BartenderPosScreen(
                shopName = ownerConfig?.shopName ?: "BarLedger",
                session = session,
                products = products,
                allSales = sales,
                socketState = socketState,
                currencySymbol = activeCurrency,
                snackbarHostState = snackbarHostState,
                onSellProduct = { productForSale = it },
                onSignOut = viewModel::logout
            )
        }
    }

    productForSale?.let { target ->
        val isOwner = session.role == UserRole.OWNER
        RecordSaleSheet(
            product = target,
            currencySymbol = activeCurrency,
            isOwner = isOwner,
            defaultChannel = if (isOwner) SaleChannel.RETAIL else SaleChannel.BAR,
            onDismiss = { productForSale = null },
            onConfirmSale = { channel, unitMode, qty, customPrice ->
                viewModel.recordSale(
                    productId = target.id,
                    channel = channel,
                    unitMode = unitMode,
                    inputQuantity = qty,
                    customSellingPricePerBottle = customPrice,
                    onComplete = { productForSale = null }
                )
            }
        )
    }

    productForEdit?.let { target ->
        if (session.role == UserRole.OWNER) {
            EditProductSheet(
                product = target,
                currencySymbol = activeCurrency,
                onDismiss = { productForEdit = null },
                onSave = { name, cat, bpc, cost, rBtl, rCase, bBtl, thresh, season ->
                    viewModel.updateProductPricing(
                        productId = target.id,
                        name = name,
                        category = cat,
                        bottlesPerCase = bpc,
                        costPerBottle = cost,
                        retailPricePerBottle = rBtl,
                        retailPricePerCase = rCase,
                        barPricePerBottle = bBtl,
                        lowStockThresholdBottles = thresh,
                        seasonalTag = season,
                        onComplete = { productForEdit = null }
                    )
                }
            )
        }
    }
}
