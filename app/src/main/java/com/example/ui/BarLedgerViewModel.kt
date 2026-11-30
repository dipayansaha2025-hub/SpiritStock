package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AlcoholProductEntity
import com.example.data.local.EmployeeEntity
import com.example.data.local.OwnerConfigEntity
import com.example.data.local.SaleRecordEntity
import com.example.data.local.WholesalerIntakeEntity
import com.example.data.repository.BarLedgerRepository
import com.example.data.repository.SaleChannel
import com.example.data.repository.UnitMode
import com.example.data.session.SessionManager
import com.example.data.session.UserRole
import com.example.data.session.UserSession
import com.example.data.socket.BarSocketService
import com.example.data.socket.SocketHubState
import com.example.domain.BusinessAnalyticsCalculator
import com.example.domain.BusinessAnalyticsSummary
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BarLedgerViewModel(
    private val repository: BarLedgerRepository,
    private val sessionManager: SessionManager,
    private val socketService: BarSocketService
) : ViewModel() {

    val ownerConfig: StateFlow<OwnerConfigEntity?> = repository.ownerConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val session: StateFlow<UserSession> = sessionManager.sessionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSession())

    val products: StateFlow<List<AlcoholProductEntity>> = repository.productsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val intakes: StateFlow<List<WholesalerIntakeEntity>> = repository.intakesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val employees: StateFlow<List<EmployeeEntity>> = repository.employeesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val sales: StateFlow<List<SaleRecordEntity>> = repository.salesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val socketState: StateFlow<SocketHubState> = socketService.state

    private val _analyticsChannelFilter = MutableStateFlow<String?>(null)
    val analyticsChannelFilter: StateFlow<String?> = _analyticsChannelFilter.asStateFlow()

    val analyticsSummary: StateFlow<BusinessAnalyticsSummary> = combine(
        sales,
        products,
        _analyticsChannelFilter
    ) { salesList, productList, channel ->
        BusinessAnalyticsCalculator.compute(salesList, productList, channel)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), BusinessAnalyticsSummary())

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val uiMessages: SharedFlow<String> = _uiMessages.asSharedFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    init {
        viewModelScope.launch {
            session.collect { current ->
                when (current.role) {
                    UserRole.OWNER -> socketService.startHubServer(current.socketPort)
                    UserRole.EMPLOYEE -> socketService.connectClient(current.socketHost, current.socketPort)
                    UserRole.NONE -> Unit
                }
            }
        }
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun setupOwner(
        ownerName: String,
        shopName: String,
        ownerPhone: String,
        pin: String,
        currencySymbol: String
    ) {
        viewModelScope.launch {
            _authError.value = null
            repository.setupOwnerAccount(ownerName, shopName, ownerPhone, pin, currencySymbol)
                .onSuccess { config ->
                    sessionManager.saveOwnerSession(config.ownerName, config.ownerPhone)
                    socketService.startHubServer(session.value.socketPort)
                    _uiMessages.tryEmit("Welcome ${config.ownerName}! ${config.shopName} is ready.")
                }
                .onFailure { e ->
                    _authError.value = e.localizedMessage ?: "Unable to complete setup"
                }
        }
    }

    fun loginAsOwner(pin: String) {
        viewModelScope.launch {
            _authError.value = null
            repository.verifyOwnerPin(pin)
                .onSuccess { config ->
                    sessionManager.saveOwnerSession(config.ownerName, config.ownerPhone)
                    socketService.startHubServer(session.value.socketPort)
                }
                .onFailure { e ->
                    _authError.value = e.localizedMessage ?: "Invalid PIN"
                }
        }
    }

    fun loginAsEmployee(phoneNumber: String, pin: String) {
        viewModelScope.launch {
            _authError.value = null
            repository.verifyEmployeeLogin(phoneNumber, pin)
                .onSuccess { emp ->
                    sessionManager.saveEmployeeSession(emp.id, emp.name, emp.phoneNumber)
                    socketService.connectClient(session.value.socketHost, session.value.socketPort)
                }
                .onFailure { e ->
                    _authError.value = e.localizedMessage ?: "Employee login failed"
                }
        }
    }

    fun logout() {
        viewModelScope.launch {
            socketService.stopHubServer()
            sessionManager.clearSession()
            _authError.value = null
        }
    }

    fun setAnalyticsChannelFilter(channel: String?) {
        _analyticsChannelFilter.value = channel
    }

    fun updateCurrency(symbol: String) {
        viewModelScope.launch {
            repository.updateCurrency(symbol)
                .onSuccess { _uiMessages.tryEmit("Currency updated to $symbol") }
                .onFailure { _uiMessages.tryEmit(it.localizedMessage ?: "Failed to update currency") }
        }
    }

    fun recordWholesalerStockIn(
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
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.recordWholesalerStockIn(
                wholesalerName = wholesalerName,
                alcoholName = alcoholName,
                category = category,
                unitMode = unitMode,
                inputQuantity = inputQuantity,
                bottlesPerCase = bottlesPerCase,
                priceInput = priceInput,
                retailPricePerBottle = retailPricePerBottle,
                barPricePerBottle = barPricePerBottle,
                seasonalTag = seasonalTag,
                invoiceNote = invoiceNote
            ).onSuccess { product ->
                _uiMessages.tryEmit("Stocked ${product.name} (${FormatUtils.formatStockBreakdown(product.stockBottles, product.bottlesPerCase)})")
                onComplete()
            }.onFailure { e ->
                _uiMessages.tryEmit(e.localizedMessage ?: "Could not save wholesaler stock")
            }
        }
    }

    fun updateProductPricing(
        productId: Long,
        name: String,
        category: String,
        bottlesPerCase: Int,
        costPerBottle: Double,
        retailPricePerBottle: Double,
        retailPricePerCase: Double,
        barPricePerBottle: Double,
        lowStockThresholdBottles: Int,
        seasonalTag: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateProductPricingAndMeta(
                productId = productId,
                name = name,
                category = category,
                bottlesPerCase = bottlesPerCase,
                costPerBottle = costPerBottle,
                retailPricePerBottle = retailPricePerBottle,
                retailPricePerCase = retailPricePerCase,
                barPricePerBottle = barPricePerBottle,
                lowStockThresholdBottles = lowStockThresholdBottles,
                seasonalTag = seasonalTag
            ).onSuccess {
                _uiMessages.tryEmit("Updated pricing for $name")
                onComplete()
            }.onFailure { e ->
                _uiMessages.tryEmit(e.localizedMessage ?: "Failed to update product")
            }
        }
    }

    fun recordSale(
        productId: Long,
        channel: SaleChannel,
        unitMode: UnitMode,
        inputQuantity: Int,
        customSellingPricePerBottle: Double? = null,
        onComplete: () -> Unit = {}
    ) {
        val currentSession = session.value
        val roleLabel = if (currentSession.role == UserRole.EMPLOYEE) "EMPLOYEE" else "OWNER"
        val actorName = currentSession.displayName.ifBlank {
            if (currentSession.role == UserRole.OWNER) "Owner" else "Bartender"
        }
        viewModelScope.launch {
            repository.recordSale(
                productId = productId,
                channel = channel,
                unitMode = unitMode,
                inputQuantity = inputQuantity,
                customSellingPricePerBottle = customSellingPricePerBottle,
                soldByRole = roleLabel,
                employeeId = currentSession.employeeId,
                employeeName = actorName
            ).onSuccess { sale ->
                val currency = ownerConfig.value?.currencySymbol ?: "₹"
                _uiMessages.tryEmit(
                    "Sold ${sale.totalBottlesSold} btl(s) of ${sale.productName} · ${FormatUtils.formatMoney(sale.totalRevenue, currency)}"
                )
                onComplete()
            }.onFailure { e ->
                _uiMessages.tryEmit(e.localizedMessage ?: "Failed to record sale")
            }
        }
    }

    fun registerEmployee(
        name: String,
        phoneNumber: String,
        pinCode: String,
        onComplete: () -> Unit = {}
    ) {
        if (session.value.role != UserRole.OWNER) {
            _uiMessages.tryEmit("Only the owner can register employees.")
            return
        }
        viewModelScope.launch {
            repository.registerEmployeeByOwner(name, phoneNumber, pinCode)
                .onSuccess { emp ->
                    _uiMessages.tryEmit("Registered bartender ${emp.name} (${emp.phoneNumber})")
                    onComplete()
                }
                .onFailure { e ->
                    _uiMessages.tryEmit(e.localizedMessage ?: "Could not register bartender")
                }
        }
    }

    fun toggleEmployeeActive(employee: EmployeeEntity, isActive: Boolean) {
        if (session.value.role != UserRole.OWNER) return
        viewModelScope.launch {
            repository.toggleEmployeeActive(employee, isActive)
                .onSuccess {
                    val status = if (isActive) "activated" else "paused"
                    _uiMessages.tryEmit("${employee.name} access $status")
                }
        }
    }

    fun toggleSocketHub() {
        val port = session.value.socketPort
        if (socketState.value.isHubRunning) {
            socketService.stopHubServer()
        } else {
            socketService.startHubServer(port)
        }
    }

    fun updateSocketConnection(host: String, port: Int) {
        viewModelScope.launch {
            sessionManager.saveSocketTarget(host, port)
            if (session.value.role == UserRole.EMPLOYEE) {
                socketService.connectClient(host, port)
            } else {
                socketService.startHubServer(port)
            }
            _uiMessages.tryEmit("Socket endpoint set to $host:$port")
        }
    }

    class Factory(
        private val repository: BarLedgerRepository,
        private val sessionManager: SessionManager,
        private val socketService: BarSocketService
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BarLedgerViewModel(repository, sessionManager, socketService) as T
        }
    }
}
