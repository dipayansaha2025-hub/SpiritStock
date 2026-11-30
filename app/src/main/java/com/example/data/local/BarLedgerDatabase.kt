package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AlcoholProductEntity::class,
        WholesalerIntakeEntity::class,
        EmployeeEntity::class,
        SaleRecordEntity::class,
        OwnerConfigEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class BarLedgerDatabase : RoomDatabase() {
    abstract fun barLedgerDao(): BarLedgerDao

    companion object {
        @Volatile
        private var INSTANCE: BarLedgerDatabase? = null

        fun getInstance(context: Context): BarLedgerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BarLedgerDatabase::class.java,
                    "bar_ledger.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
