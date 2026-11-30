package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalBar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AlcoholProductEntity
import com.example.data.local.EmployeeEntity
import com.example.data.local.OwnerConfigEntity
import com.example.data.local.SaleRecordEntity
import com.example.data.local.WholesalerIntakeEntity
import com.example.data.repository.SaleChannel
import com.example.data.repository.UnitMode
import com.example.data.session.UserSession
import com.example.data.socket.SocketHubState
import com.example.domain.BusinessAnalyticsSummary

enum class OwnerRoute(
    val routeId: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    INVENTORY("owner_inventory", "Inventory", Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    STOCK_IN("owner_stock_in", "Stock In", Icons.Filled.AddBox, Icons.Outlined.AddBox),
    ANALYTICS("owner_analytics", "Analytics", Icons.Filled.Analytics, Icons.Outlined.Analytics),
    BAR_STAFF("owner_bar_staff", "Bar & Staff", Icons.Filled.LocalBar, Icons.Outlined.LocalBar)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerShellScreen(
    ownerConfig: OwnerConfigEntity,
    session: UserSession,
    products: List<AlcoholProductEntity>,
    intakes: List<WholesalerIntakeEntity>,
    employees: List<EmployeeEntity>,
    sales: List<SaleRecordEntity>,
    socketState: SocketHubState,
    analyticsSummary: BusinessAnalyticsSummary,
    analyticsChannelFilter: String?,
    snackbarHostState: SnackbarHostState,
    onSelectAnalyticsChannel: (String?) -> Unit,
    onSellProduct: (AlcoholProductEntity) -> Unit,
    onEditProduct: (AlcoholProductEntity) -> Unit,
    onSubmitStockIn: (
        wholesalerName: String,
        alcoholName: String,
        category: String,
        unitMode: UnitMode,
        inputQuantity: Int,
        bottlesPerCase: Int,
        priceInput: Double,
        retailPricePerBottle: Double?,
        barPricePerBottle: Double?,
        seasonalTag: String,
        invoiceNote: String,
        onComplete: () -> Unit
    ) -> Unit,
    onRegisterEmployee: (name: String, phone: String, pin: String, onComplete: () -> Unit) -> Unit,
    onToggleEmployeeActive: (EmployeeEntity, Boolean) -> Unit,
    onToggleSocketHub: () -> Unit,
    onUpdateCurrency: (String) -> Unit,
    onUpdateSocketPort: (Int) -> Unit,
    onSignOut: () -> Unit
) {
    var currentRoute by rememberSaveable { mutableStateOf(OwnerRoute.INVENTORY) }
    var showSettings by remember { mutableStateOf(false) }

    if (currentRoute != OwnerRoute.INVENTORY) {
        BackHandler { currentRoute = OwnerRoute.INVENTORY }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 680.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.statusBars,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = ownerConfig.shopName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (socketState.isHubRunning) MaterialTheme.colorScheme.tertiary
                                            else MaterialTheme.colorScheme.error
                                        )
                                )
                                Text(
                                    text = if (socketState.isHubRunning) {
                                        "Socket Live · Port ${socketState.port}"
                                    } else {
                                        "Socket Standby"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.extraSmall,
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Text(
                                text = "Owner",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        IconButton(
                            onClick = { showSettings = true },
                            modifier = Modifier.testTag("owner_settings_button")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = "Settings")
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("owner_logout_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out")
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        OwnerRoute.entries.forEach { dest ->
                            val selected = currentRoute == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentRoute = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${dest.routeId}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        OwnerRoute.entries.forEach { dest ->
                            val selected = currentRoute == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentRoute = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_${dest.routeId}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentRoute) {
                        OwnerRoute.INVENTORY -> OwnerInventoryScreen(
                            products = products,
                            currencySymbol = ownerConfig.currencySymbol,
                            onSellProduct = onSellProduct,
                            onEditProduct = onEditProduct,
                            onNavigateToStockIn = { currentRoute = OwnerRoute.STOCK_IN }
                        )
                        OwnerRoute.STOCK_IN -> WholesalerIntakeScreen(
                            products = products,
                            intakes = intakes,
                            currencySymbol = ownerConfig.currencySymbol,
                            onSubmitStockIn = onSubmitStockIn
                        )
                        OwnerRoute.ANALYTICS -> AnalyticsScreen(
                            summary = analyticsSummary,
                            channelFilter = analyticsChannelFilter,
                            currencySymbol = ownerConfig.currencySymbol,
                            onSelectChannelFilter = onSelectAnalyticsChannel
                        )
                        OwnerRoute.BAR_STAFF -> BarStaffScreen(
                            employees = employees,
                            sales = sales,
                            socketState = socketState,
                            currencySymbol = ownerConfig.currencySymbol,
                            onRegisterEmployee = onRegisterEmployee,
                            onToggleEmployeeActive = onToggleEmployeeActive,
                            onToggleSocketHub = onToggleSocketHub
                        )
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            currentCurrency = ownerConfig.currencySymbol,
            currentPort = session.socketPort,
            onDismiss = { showSettings = false },
            onUpdateCurrency = onUpdateCurrency,
            onUpdateSocketPort = onUpdateSocketPort
        )
    }
}
