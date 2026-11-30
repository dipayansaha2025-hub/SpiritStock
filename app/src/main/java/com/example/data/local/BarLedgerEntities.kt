package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "alcohol_products",
    indices = [Index(value = ["normalizedName"], unique = true)]
)
data class AlcoholProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val normalizedName: String,
    val category: String,
    val bottlesPerCase: Int = 12,
    val stockBottles: Int = 0,
    val costPerBottle: Double = 0.0,
    val retailPricePerBottle: Double = 0.0,
    val retailPricePerCase: Double = 0.0,
    val barPricePerBottle: Double = 0.0,
    val lowStockThresholdBottles: Int = 12,
    val seasonalTag: String = "ALL_SEASON",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "wholesaler_intakes")
data class WholesalerIntakeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val wholesalerName: String,
    val productId: Long,
    val productName: String,
    val category: String,
    val unitMode: String,
    val inputQuantity: Int,
    val bottlesPerCase: Int,
    val totalBottlesAdded: Int,
    val casePrice: Double,
    val unitCostPerBottle: Double,
    val totalCost: Double,
    val invoiceNote: String = "",
    val recordedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "employees",
    indices = [Index(value = ["normalizedPhone"], unique = true)]
)
data class EmployeeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phoneNumber: String,
    val normalizedPhone: String,
    val pinCodeHash: String = "",
    val isActive: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "sale_records")
data class SaleRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val productName: String,
    val category: String,
    val channel: String,
    val unitMode: String,
    val inputQuantity: Int,
    val bottlesPerCase: Int,
    val totalBottlesSold: Int,
    val unitSellingPrice: Double,
    val unitCostAtSale: Double,
    val totalRevenue: Double,
    val totalProfit: Double,
    val soldByRole: String,
    val employeeId: Long? = null,
    val employeeName: String,
    val soldAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "owner_config")
data class OwnerConfigEntity(
    @PrimaryKey val id: Int = 1,
    val ownerName: String,
    val shopName: String,
    val ownerPhone: String,
    val ownerPinHash: String,
    val currencySymbol: String = "₹",
    val createdAtMillis: Long = System.currentTimeMillis()
)
