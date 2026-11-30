package com.example

import com.example.data.local.AlcoholProductEntity
import com.example.data.local.SaleRecordEntity
import com.example.data.session.SessionManager
import com.example.domain.BusinessAnalyticsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class BarLedgerDomainTest {

    @Test
    fun analytics_computesMonthlyStream_bestSellers_mostProfitable_andSeasons() {
        val calSummer = Calendar.getInstance().apply { set(2026, Calendar.APRIL, 15, 18, 0) }
        val calWinter = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 10, 20, 0) }

        val products = listOf(
            AlcoholProductEntity(
                id = 1L,
                name = "Kingfisher Ultra Beer",
                normalizedName = "kingfisher ultra beer",
                category = "Beer",
                bottlesPerCase = 16,
                stockBottles = 10,
                costPerBottle = 150.0,
                retailPricePerBottle = 200.0,
                retailPricePerCase = 3200.0,
                barPricePerBottle = 300.0,
                lowStockThresholdBottles = 16
            ),
            AlcoholProductEntity(
                id = 2L,
                name = "Old Monk Rum",
                normalizedName = "old monk rum",
                category = "Rum",
                bottlesPerCase = 12,
                stockBottles = 40,
                costPerBottle = 300.0,
                retailPricePerBottle = 420.0,
                retailPricePerCase = 5040.0,
                barPricePerBottle = 650.0,
                lowStockThresholdBottles = 12
            )
        )

        val sales = listOf(
            SaleRecordEntity(
                id = 1L,
                productId = 1L,
                productName = "Kingfisher Ultra Beer",
                category = "Beer",
                channel = "RETAIL",
                unitMode = "CASES",
                inputQuantity = 1,
                bottlesPerCase = 16,
                totalBottlesSold = 16,
                unitSellingPrice = 200.0,
                unitCostAtSale = 150.0,
                totalRevenue = 3200.0,
                totalProfit = 800.0,
                soldByRole = "OWNER",
                employeeName = "Owner",
                soldAtMillis = calSummer.timeInMillis
            ),
            SaleRecordEntity(
                id = 2L,
                productId = 2L,
                productName = "Old Monk Rum",
                category = "Rum",
                channel = "BAR",
                unitMode = "BOTTLES",
                inputQuantity = 5,
                bottlesPerCase = 12,
                totalBottlesSold = 5,
                unitSellingPrice = 650.0,
                unitCostAtSale = 300.0,
                totalRevenue = 3250.0,
                totalProfit = 1750.0,
                soldByRole = "EMPLOYEE",
                employeeId = 10L,
                employeeName = "Rohan",
                soldAtMillis = calWinter.timeInMillis
            )
        )

        val summary = BusinessAnalyticsCalculator.compute(sales, products)

        assertEquals(6450.0, summary.totalRevenue, 0.01)
        assertEquals(2550.0, summary.totalProfit, 0.01)
        assertEquals(21, summary.totalBottlesSold)
        assertEquals(2, summary.monthlyStream.size)
        assertEquals("Kingfisher Ultra Beer", summary.bestSelling.first().productName)
        assertEquals("Old Monk Rum", summary.mostProfitable.first().productName)

        val summer = summary.seasonalAnalysis.first { it.seasonName == "Summer" }
        assertEquals("Kingfisher Ultra Beer", summer.topAlcohol)
        val winter = summary.seasonalAnalysis.first { it.seasonName == "Winter" }
        assertEquals("Old Monk Rum", winter.topAlcohol)
        assertTrue(summary.insights.any { it.isAlert && it.title.contains("Restock Alert") })
    }

    @Test
    fun sessionManager_normalizesPhoneAndHashesPinConsistently() {
        assertEquals("9876543210", SessionManager.normalizePhone("+91 98765-43210").takeLast(10))
        val hash1 = SessionManager.hashPin("1234")
        val hash2 = SessionManager.hashPin("1234")
        assertTrue(hash1.isNotBlank() && hash1 != "1234")
        assertEquals(hash1, hash2)
    }
}
