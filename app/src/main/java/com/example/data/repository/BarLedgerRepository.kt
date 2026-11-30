package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AlcoholProductEntity
import com.example.data.local.BarLedgerDatabase
import com.example.data.local.EmployeeEntity
import com.example.data.local.OwnerConfigEntity
import com.example.data.local.SaleRecordEntity
import com.example.data.local.WholesalerIntakeEntity
import com.example.data.session.SessionManager
import com.example.data.socket.BarSocketEvent
import com.example.data.socket.BarSocketService
import com.example.data.socket.SocketEventType
import kotlinx.coroutines.flow.Flow

enum class UnitMode {
    CASES,
    BOTTLES
}

enum class SaleChannel {
    RETAIL,
    BAR
}

object AlcoholCategories {
    val ALL = listOf("Beer", "Whisky", "Vodka", "Rum", "Gin", "Wine", "Tequila", "Brandy", "Other")

    fun defaultBottlesPerCase(category: String): Int {
        return when (category) {
            "Beer" -> 16
            "Wine" -> 12
            "Whisky", "Vodka", "Rum", "Gin", "Tequila", "Brandy" -> 12
            else -> 12
        }
    }
}

class BarLedgerRepository(
    private val database: BarLedgerDatabase,
    private val socketService: BarSocketService
) {
    private val dao = database.barLedgerDao()

    val ownerConfigFlow: Flow<OwnerConfigEntity?> = dao.observeOwnerConfig()
    val productsFlow: Flow<List<AlcoholProductEntity>> = dao.observeAllProducts()
    val intakesFlow: Flow<List<WholesalerIntakeEntity>> = dao.observeAllIntakes()
    val employeesFlow: Flow<List<EmployeeEntity>> = dao.observeAllEmployees()
    val salesFlow: Flow<List<SaleRecordEntity>> = dao.observeAllSales()

    fun observeSalesForEmployee(employeeId: Long): Flow<List<SaleRecordEntity>> =
        dao.observeSalesByEmployee(employeeId)

    suspend fun setupOwnerAccount(
        ownerName: String,
        shopName: String,
        ownerPhone: String,
        pin: String,
        currencySymbol: String
    ): Result<OwnerConfigEntity> {
        return try {
            require(ownerName.trim().length >= 2) { "Enter owner name" }
            require(shopName.trim().length >= 2) { "Enter shop or bar name" }
            require(pin.trim().length >= 4) { "PIN must be at least 4 digits" }

            val config = OwnerConfigEntity(
                id = 1,
                ownerName = ownerName.trim(),
                shopName = shopName.trim(),
                ownerPhone = ownerPhone.trim(),
                ownerPinHash = SessionManager.hashPin(pin),
                currencySymbol = currencySymbol.ifBlank { "₹" }
            )
            dao.upsertOwnerConfig(config)
            Result.success(config)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun verifyOwnerPin(pin: String): Result<OwnerConfigEntity> {
        return try {
            val config = dao.getOwnerConfig()
                ?: return Result.failure(IllegalStateException("Owner account not configured yet."))
            val hashed = SessionManager.hashPin(pin)
            if (hashed != config.ownerPinHash) {
                return Result.failure(IllegalArgumentException("Incorrect owner PIN."))
            }
            Result.success(config)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateCurrency(currencySymbol: String): Result<Unit> {
        return try {
            val current = dao.getOwnerConfig() ?: return Result.failure(IllegalStateException("Owner not set up"))
            dao.upsertOwnerConfig(current.copy(currencySymbol = currencySymbol))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Records wholesaler stock-in. Automatically creates a new alcohol product in the catalog
     * if the entered alcohol name does not exist yet!
     */
    suspend fun recordWholesalerStockIn(
        wholesalerName: String,
        alcoholName: String,
        category: String,
        unitMode: UnitMode,
        inputQuantity: Int,
        bottlesPerCase: Int,
        priceInput: Double, // Case price when CASES, or bottle price when BOTTLES
        retailPricePerBottle: Double?,
        barPricePerBottle: Double?,
        seasonalTag: String,
        invoiceNote: String,
        recordedAtMillis: Long = System.currentTimeMillis()
    ): Result<AlcoholProductEntity> {
        return try {
            val cleanWholesaler = wholesalerName.trim()
            val cleanAlcohol = alcoholName.trim()
            require(cleanWholesaler.isNotEmpty()) { "Wholesaler name is required" }
            require(cleanAlcohol.isNotEmpty()) { "Alcohol name is required" }
            require(inputQuantity > 0) { "Quantity must be greater than zero" }
            require(bottlesPerCase > 0) { "Bottles per case must be at least 1" }
            require(priceInput > 0.0) { "Price must be greater than zero" }

            val totalBottlesAdded = if (unitMode == UnitMode.CASES) {
                inputQuantity * bottlesPerCase
            } else {
                inputQuantity
            }
            val unitCostPerBottle = if (unitMode == UnitMode.CASES) {
                priceInput / bottlesPerCase.toDouble()
            } else {
                priceInput
            }
            val casePrice = if (unitMode == UnitMode.CASES) {
                priceInput
            } else {
                priceInput * bottlesPerCase.toDouble()
            }
            val totalCost = unitCostPerBottle * totalBottlesAdded

            val normalized = normalizeName(cleanAlcohol)
            val updatedProduct = database.withTransaction {
                val existing = dao.getProductByNormalizedName(normalized)
                val product: AlcoholProductEntity
                val productId: Long

                if (existing == null) {
                    val defaultRetail = retailPricePerBottle?.takeIf { it > 0.0 }
                        ?: (unitCostPerBottle * 1.25)
                    val defaultBar = barPricePerBottle?.takeIf { it > 0.0 }
                        ?: (defaultRetail * 1.35)
                    val newEntity = AlcoholProductEntity(
                        name = cleanAlcohol,
                        normalizedName = normalized,
                        category = category.ifBlank { "Other" },
                        bottlesPerCase = bottlesPerCase,
                        stockBottles = totalBottlesAdded,
                        costPerBottle = unitCostPerBottle,
                        retailPricePerBottle = defaultRetail,
                        retailPricePerCase = defaultRetail * bottlesPerCase,
                        barPricePerBottle = defaultBar,
                        lowStockThresholdBottles = bottlesPerCase,
                        seasonalTag = seasonalTag.ifBlank { "ALL_SEASON" },
                        updatedAtMillis = recordedAtMillis
                    )
                    productId = dao.insertProduct(newEntity)
                    product = newEntity.copy(id = productId)
                } else {
                    val nextRetail = retailPricePerBottle?.takeIf { it > 0.0 }
                        ?: existing.retailPricePerBottle
                    val nextBar = barPricePerBottle?.takeIf { it > 0.0 }
                        ?: existing.barPricePerBottle
                    val updated = existing.copy(
                        category = if (category.isNotBlank()) category else existing.category,
                        bottlesPerCase = bottlesPerCase,
                        stockBottles = existing.stockBottles + totalBottlesAdded,
                        costPerBottle = unitCostPerBottle,
                        retailPricePerBottle = nextRetail,
                        retailPricePerCase = nextRetail * bottlesPerCase,
                        barPricePerBottle = nextBar,
                        seasonalTag = if (seasonalTag.isNotBlank()) seasonalTag else existing.seasonalTag,
                        updatedAtMillis = recordedAtMillis
                    )
                    dao.updateProduct(updated)
                    productId = updated.id
                    product = updated
                }

                val intake = WholesalerIntakeEntity(
                    wholesalerName = cleanWholesaler,
                    productId = productId,
                    productName = product.name,
                    category = product.category,
                    unitMode = unitMode.name,
                    inputQuantity = inputQuantity,
                    bottlesPerCase = bottlesPerCase,
                    totalBottlesAdded = totalBottlesAdded,
                    casePrice = casePrice,
                    unitCostPerBottle = unitCostPerBottle,
                    totalCost = totalCost,
                    invoiceNote = invoiceNote.trim(),
                    recordedAtMillis = recordedAtMillis
                )
                dao.insertIntake(intake)
                product
            }

            val unitSummary = if (unitMode == UnitMode.CASES) {
                "$inputQuantity case(s) ($totalBottlesAdded btls)"
            } else {
                "$totalBottlesAdded bottle(s)"
            }
            socketService.emitEvent(
                BarSocketEvent(
                    type = SocketEventType.STOCK_ADDED,
                    title = "Stock Added: ${updatedProduct.name}",
                    detail = "$unitSummary from $cleanWholesaler",
                    actor = "Owner"
                )
            )
            Result.success(updatedProduct)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateProductPricingAndMeta(
        productId: Long,
        name: String,
        category: String,
        bottlesPerCase: Int,
        costPerBottle: Double,
        retailPricePerBottle: Double,
        retailPricePerCase: Double,
        barPricePerBottle: Double,
        lowStockThresholdBottles: Int,
        seasonalTag: String
    ): Result<Unit> {
        return try {
            val cleanName = name.trim()
            require(cleanName.isNotEmpty()) { "Product name cannot be empty" }
            require(bottlesPerCase > 0) { "Bottles per case must be at least 1" }
            require(retailPricePerBottle >= 0.0 && barPricePerBottle >= 0.0) { "Prices cannot be negative" }

            val existing = dao.getProductById(productId)
                ?: return Result.failure(IllegalArgumentException("Product not found"))

            val updated = existing.copy(
                name = cleanName,
                normalizedName = normalizeName(cleanName),
                category = category,
                bottlesPerCase = bottlesPerCase,
                costPerBottle = costPerBottle,
                retailPricePerBottle = retailPricePerBottle,
                retailPricePerCase = if (retailPricePerCase > 0.0) retailPricePerCase else retailPricePerBottle * bottlesPerCase,
                barPricePerBottle = barPricePerBottle,
                lowStockThresholdBottles = lowStockThresholdBottles.coerceAtLeast(1),
                seasonalTag = seasonalTag,
                updatedAtMillis = System.currentTimeMillis()
            )
            dao.updateProduct(updated)
            socketService.emitEvent(
                BarSocketEvent(
                    type = SocketEventType.PRODUCT_UPDATED,
                    title = "Price Updated: ${updated.name}",
                    detail = "Retail ${updated.retailPricePerBottle} / Bar ${updated.barPricePerBottle}",
                    actor = "Owner"
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordSale(
        productId: Long,
        channel: SaleChannel,
        unitMode: UnitMode,
        inputQuantity: Int,
        customSellingPricePerBottle: Double? = null,
        soldByRole: String,
        employeeId: Long? = null,
        employeeName: String = "Owner",
        soldAtMillis: Long = System.currentTimeMillis()
    ): Result<SaleRecordEntity> {
        return try {
            require(inputQuantity > 0) { "Sale quantity must be at least 1" }

            val sale = database.withTransaction {
                val product = dao.getProductById(productId)
                    ?: throw IllegalArgumentException("Alcohol not found in inventory")

                val bottlesSold = if (unitMode == UnitMode.CASES) {
                    inputQuantity * product.bottlesPerCase
                } else {
                    inputQuantity
                }

                if (bottlesSold > product.stockBottles) {
                    throw IllegalStateException(
                        "Insufficient stock for ${product.name}: ${product.stockBottles} bottles available, requested $bottlesSold."
                    )
                }

                val effectiveUnitPrice = customSellingPricePerBottle?.takeIf { it > 0.0 }
                    ?: when (channel) {
                        SaleChannel.BAR -> product.barPricePerBottle
                        SaleChannel.RETAIL -> {
                            if (unitMode == UnitMode.CASES && product.retailPricePerCase > 0.0) {
                                product.retailPricePerCase / product.bottlesPerCase.toDouble()
                            } else {
                                product.retailPricePerBottle
                            }
                        }
                    }

                val revenue = effectiveUnitPrice * bottlesSold
                val totalCost = product.costPerBottle * bottlesSold
                val profit = revenue - totalCost

                val updatedProduct = product.copy(
                    stockBottles = product.stockBottles - bottlesSold,
                    updatedAtMillis = soldAtMillis
                )
                dao.updateProduct(updatedProduct)

                val record = SaleRecordEntity(
                    productId = product.id,
                    productName = product.name,
                    category = product.category,
                    channel = channel.name,
                    unitMode = unitMode.name,
                    inputQuantity = inputQuantity,
                    bottlesPerCase = product.bottlesPerCase,
                    totalBottlesSold = bottlesSold,
                    unitSellingPrice = effectiveUnitPrice,
                    unitCostAtSale = product.costPerBottle,
                    totalRevenue = revenue,
                    totalProfit = profit,
                    soldByRole = soldByRole,
                    employeeId = employeeId,
                    employeeName = employeeName,
                    soldAtMillis = soldAtMillis
                )
                val saleId = dao.insertSale(record)
                record.copy(id = saleId)
            }

            val qtyText = if (unitMode == UnitMode.CASES) {
                "$inputQuantity case(s) (${sale.totalBottlesSold} btls)"
            } else {
                "${sale.totalBottlesSold} bottle(s)"
            }
            socketService.emitEvent(
                BarSocketEvent(
                    type = SocketEventType.SALE_RECORDED,
                    title = "${channel.name.lowercase().replaceFirstChar { it.uppercase() }} Sale: ${sale.productName}",
                    detail = "$qtyText sold by $employeeName",
                    actor = employeeName
                )
            )
            Result.success(sale)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Owner-only: Registers a bartender employee with name and phone number.
     */
    suspend fun registerEmployeeByOwner(
        name: String,
        phoneNumber: String,
        pinCode: String = ""
    ): Result<EmployeeEntity> {
        return try {
            val cleanName = name.trim()
            val normalizedPhone = SessionManager.normalizePhone(phoneNumber)
            require(cleanName.length >= 2) { "Enter bartender's full name" }
            require(normalizedPhone.length >= 7) { "Enter a valid phone number (at least 7 digits)" }

            val existing = dao.getEmployeeByPhone(normalizedPhone)
            if (existing != null) {
                return Result.failure(IllegalArgumentException("An employee with this phone number is already registered."))
            }

            val employee = EmployeeEntity(
                name = cleanName,
                phoneNumber = phoneNumber.trim(),
                normalizedPhone = normalizedPhone,
                pinCodeHash = if (pinCode.isNotBlank()) SessionManager.hashPin(pinCode) else "",
                isActive = true
            )
            val id = dao.insertEmployee(employee)
            val saved = employee.copy(id = id)

            socketService.emitEvent(
                BarSocketEvent(
                    type = SocketEventType.EMPLOYEE_ADDED,
                    title = "Bartender Registered: $cleanName",
                    detail = "Phone ${saved.phoneNumber} authorized for bar sales",
                    actor = "Owner"
                )
            )
            Result.success(saved)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleEmployeeActive(employee: EmployeeEntity, isActive: Boolean): Result<Unit> {
        return try {
            dao.updateEmployee(employee.copy(isActive = isActive))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun verifyEmployeeLogin(phoneNumber: String, pinCode: String = ""): Result<EmployeeEntity> {
        return try {
            val normalized = SessionManager.normalizePhone(phoneNumber)
            require(normalized.length >= 7) { "Enter your registered phone number" }
            val employee = dao.getEmployeeByPhone(normalized)
                ?: return Result.failure(
                    IllegalStateException("Phone number not registered. Ask the shop owner to register your name and number first.")
                )
            if (!employee.isActive) {
                return Result.failure(IllegalStateException("Your bartender access is currently paused by the owner."))
            }
            if (employee.pinCodeHash.isNotBlank() && SessionManager.hashPin(pinCode) != employee.pinCodeHash) {
                return Result.failure(IllegalArgumentException("Incorrect employee PIN."))
            }
            Result.success(employee)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun normalizeName(raw: String): String {
        return raw.trim().lowercase().replace(Regex("\\s+"), " ")
    }
}
