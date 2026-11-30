package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BarLedgerDao {

    // --- Owner Config ---
    @Query("SELECT * FROM owner_config WHERE id = 1")
    fun observeOwnerConfig(): Flow<OwnerConfigEntity?>

    @Query("SELECT * FROM owner_config WHERE id = 1")
    suspend fun getOwnerConfig(): OwnerConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOwnerConfig(config: OwnerConfigEntity)

    // --- Alcohol Products ---
    @Query("SELECT * FROM alcohol_products ORDER BY name ASC")
    fun observeAllProducts(): Flow<List<AlcoholProductEntity>>

    @Query("SELECT * FROM alcohol_products WHERE id = :id")
    suspend fun getProductById(id: Long): AlcoholProductEntity?

    @Query("SELECT * FROM alcohol_products WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun getProductByNormalizedName(normalizedName: String): AlcoholProductEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProduct(product: AlcoholProductEntity): Long

    @Update
    suspend fun updateProduct(product: AlcoholProductEntity)

    @Query("DELETE FROM alcohol_products WHERE id = :productId")
    suspend fun deleteProductById(productId: Long)

    // --- Wholesaler Intakes ---
    @Query("SELECT * FROM wholesaler_intakes ORDER BY recordedAtMillis DESC")
    fun observeAllIntakes(): Flow<List<WholesalerIntakeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIntake(intake: WholesalerIntakeEntity): Long

    // --- Employees (Bartenders) ---
    @Query("SELECT * FROM employees ORDER BY createdAtMillis DESC")
    fun observeAllEmployees(): Flow<List<EmployeeEntity>>

    @Query("SELECT * FROM employees WHERE normalizedPhone = :normalizedPhone LIMIT 1")
    suspend fun getEmployeeByPhone(normalizedPhone: String): EmployeeEntity?

    @Query("SELECT * FROM employees WHERE id = :id")
    suspend fun getEmployeeById(id: Long): EmployeeEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEmployee(employee: EmployeeEntity): Long

    @Update
    suspend fun updateEmployee(employee: EmployeeEntity)

    @Query("DELETE FROM employees WHERE id = :employeeId")
    suspend fun deleteEmployeeById(employeeId: Long)

    // --- Sales Records ---
    @Query("SELECT * FROM sale_records ORDER BY soldAtMillis DESC")
    fun observeAllSales(): Flow<List<SaleRecordEntity>>

    @Query("SELECT * FROM sale_records WHERE employeeId = :employeeId ORDER BY soldAtMillis DESC")
    fun observeSalesByEmployee(employeeId: Long): Flow<List<SaleRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSale(sale: SaleRecordEntity): Long
}
