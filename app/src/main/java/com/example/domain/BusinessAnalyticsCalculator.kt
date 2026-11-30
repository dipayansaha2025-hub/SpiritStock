package com.example.domain

import com.example.data.local.AlcoholProductEntity
import com.example.data.local.SaleRecordEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class MonthlyStreamPoint(
    val yearMonthKey: String,
    val label: String,
    val revenue: Double,
    val cost: Double,
    val profit: Double,
    val marginPercent: Double,
    val bottlesSold: Int,
    val retailRevenue: Double,
    val barRevenue: Double
)

data class ProductPerformanceRank(
    val productId: Long,
    val productName: String,
    val category: String,
    val bottlesSold: Int,
    val revenue: Double,
    val profit: Double,
    val marginPercent: Double
)

data class SeasonBreakdown(
    val seasonName: String,
    val monthsRange: String,
    val revenue: Double,
    val profit: Double,
    val bottlesSold: Int,
    val topAlcohol: String,
    val topCategory: String
)

data class BusinessInsightItem(
    val title: String,
    val description: String,
    val isAlert: Boolean = false
)

data class BusinessAnalyticsSummary(
    val totalRevenue: Double = 0.0,
    val totalProfit: Double = 0.0,
    val totalCost: Double = 0.0,
    val overallMarginPercent: Double = 0.0,
    val totalBottlesSold: Int = 0,
    val monthlyStream: List<MonthlyStreamPoint> = emptyList(),
    val bestSelling: List<ProductPerformanceRank> = emptyList(),
    val mostProfitable: List<ProductPerformanceRank> = emptyList(),
    val seasonalAnalysis: List<SeasonBreakdown> = emptyList(),
    val insights: List<BusinessInsightItem> = emptyList()
)

object BusinessAnalyticsCalculator {

    private val keyFormat = SimpleDateFormat("yyyy-MM", Locale.US)
    private val labelFormat = SimpleDateFormat("MMM yy", Locale.US)

    fun compute(
        sales: List<SaleRecordEntity>,
        products: List<AlcoholProductEntity>,
        channelFilter: String? = null // null = all, "RETAIL", "BAR"
    ): BusinessAnalyticsSummary {
        val filteredSales = if (channelFilter == null) {
            sales
        } else {
            sales.filter { it.channel == channelFilter }
        }

        val totalRevenue = filteredSales.sumOf { it.totalRevenue }
        val totalProfit = filteredSales.sumOf { it.totalProfit }
        val totalCost = (totalRevenue - totalProfit).coerceAtLeast(0.0)
        val overallMargin = if (totalRevenue > 0.0) (totalProfit / totalRevenue) * 100.0 else 0.0
        val totalBottles = filteredSales.sumOf { it.totalBottlesSold }

        // Monthly Stream
        val groupedByMonth = filteredSales.groupBy { keyFormat.format(Date(it.soldAtMillis)) }
        val monthlyStream = groupedByMonth.entries
            .sortedBy { it.key }
            .map { (key, monthSales) ->
                val rev = monthSales.sumOf { it.totalRevenue }
                val prof = monthSales.sumOf { it.totalProfit }
                val cost = (rev - prof).coerceAtLeast(0.0)
                val margin = if (rev > 0.0) (prof / rev) * 100.0 else 0.0
                val retailRev = monthSales.filter { it.channel == "RETAIL" }.sumOf { it.totalRevenue }
                val barRev = monthSales.filter { it.channel == "BAR" }.sumOf { it.totalRevenue }
                val sampleDate = Date(monthSales.first().soldAtMillis)
                MonthlyStreamPoint(
                    yearMonthKey = key,
                    label = labelFormat.format(sampleDate),
                    revenue = rev,
                    cost = cost,
                    profit = prof,
                    marginPercent = margin,
                    bottlesSold = monthSales.sumOf { it.totalBottlesSold },
                    retailRevenue = retailRev,
                    barRevenue = barRev
                )
            }

        // Product rankings
        val productRanks = filteredSales.groupBy { it.productId }.map { (productId, list) ->
            val rev = list.sumOf { it.totalRevenue }
            val prof = list.sumOf { it.totalProfit }
            val margin = if (rev > 0.0) (prof / rev) * 100.0 else 0.0
            ProductPerformanceRank(
                productId = productId,
                productName = list.first().productName,
                category = list.first().category,
                bottlesSold = list.sumOf { it.totalBottlesSold },
                revenue = rev,
                profit = prof,
                marginPercent = margin
            )
        }
        val bestSelling = productRanks.sortedByDescending { it.bottlesSold }.take(8)
        val mostProfitable = productRanks.sortedByDescending { it.profit }.take(8)

        // Seasonal Analysis (based on actual sale month + product seasonal metadata)
        val seasonDefs = listOf(
            "Summer" to "Mar – Jun",
            "Monsoon" to "Jul – Sep",
            "Festive" to "Oct – Nov",
            "Winter" to "Dec – Feb"
        )
        val salesBySeason = filteredSales.groupBy { seasonForTimestamp(it.soldAtMillis) }
        val seasonalAnalysis = seasonDefs.map { (seasonName, range) ->
            val seasonSales = salesBySeason[seasonName].orEmpty()
            val topDrink = seasonSales.groupBy { it.productName }
                .maxByOrNull { (_, list) -> list.sumOf { it.totalBottlesSold } }
                ?.key ?: "No sales yet"
            val topCat = seasonSales.groupBy { it.category }
                .maxByOrNull { (_, list) -> list.sumOf { it.totalBottlesSold } }
                ?.key ?: "—"
            SeasonBreakdown(
                seasonName = seasonName,
                monthsRange = range,
                revenue = seasonSales.sumOf { it.totalRevenue },
                profit = seasonSales.sumOf { it.totalProfit },
                bottlesSold = seasonSales.sumOf { it.totalBottlesSold },
                topAlcohol = topDrink,
                topCategory = topCat
            )
        }

        // Actionable Business Insights
        val insights = buildList {
            val lowStock = products.filter { it.stockBottles <= it.lowStockThresholdBottles }
            if (lowStock.isNotEmpty()) {
                val names = lowStock.take(3).joinToString(", ") { it.name }
                add(
                    BusinessInsightItem(
                        title = "Restock Alert (${lowStock.size} items)",
                        description = "$names are at or below your reorder threshold. Order fresh cases from wholesalers soon.",
                        isAlert = true
                    )
                )
            }

            val topSeller = bestSelling.firstOrNull()
            if (topSeller != null) {
                add(
                    BusinessInsightItem(
                        title = "Volume Leader: ${topSeller.productName}",
                        description = "${topSeller.bottlesSold} bottles sold (${String.format(Locale.US, "%.1f", topSeller.marginPercent)}% margin). Keep extra buffer cases on hand."
                    )
                )
            }

            val topMarginProduct = products
                .filter { it.retailPricePerBottle > 0.0 && it.costPerBottle > 0.0 }
                .maxByOrNull { ((it.barPricePerBottle.coerceAtLeast(it.retailPricePerBottle)) - it.costPerBottle) / it.costPerBottle }
            if (topMarginProduct != null) {
                val marginPct = ((topMarginProduct.retailPricePerBottle - topMarginProduct.costPerBottle) / topMarginProduct.retailPricePerBottle) * 100.0
                add(
                    BusinessInsightItem(
                        title = "Highest Margin SKU: ${topMarginProduct.name}",
                        description = "Delivers ~${String.format(Locale.US, "%.0f", marginPct)}% retail margin and strong bar upside. Feature prominently on bar menus."
                    )
                )
            }

            val peakSeason = seasonalAnalysis.maxByOrNull { it.revenue }
            if (peakSeason != null && peakSeason.bottlesSold > 0) {
                add(
                    BusinessInsightItem(
                        title = "Peak Season: ${peakSeason.seasonName} (${peakSeason.monthsRange})",
                        description = "${peakSeason.topAlcohol} leads demand in ${peakSeason.seasonName} under ${peakSeason.topCategory}."
                    )
                )
            }

            val soldProductIds = filteredSales.map { it.productId }.toSet()
            val slowMovers = products.filter { it.stockBottles > 0 && it.id !in soldProductIds }
            if (slowMovers.isNotEmpty() && filteredSales.isNotEmpty()) {
                add(
                    BusinessInsightItem(
                        title = "Slow-Moving Inventory (${slowMovers.size} SKUs)",
                        description = "${slowMovers.take(2).joinToString(", ") { it.name }} have stock on shelf with zero sales in this view. Consider bundle or happy-hour pricing."
                    )
                )
            }
        }

        return BusinessAnalyticsSummary(
            totalRevenue = totalRevenue,
            totalProfit = totalProfit,
            totalCost = totalCost,
            overallMarginPercent = overallMargin,
            totalBottlesSold = totalBottles,
            monthlyStream = monthlyStream,
            bestSelling = bestSelling,
            mostProfitable = mostProfitable,
            seasonalAnalysis = seasonalAnalysis,
            insights = insights
        )
    }

    fun seasonForTimestamp(timestampMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        return when (cal.get(Calendar.MONTH)) {
            Calendar.MARCH, Calendar.APRIL, Calendar.MAY, Calendar.JUNE -> "Summer"
            Calendar.JULY, Calendar.AUGUST, Calendar.SEPTEMBER -> "Monsoon"
            Calendar.OCTOBER, Calendar.NOVEMBER -> "Festive"
            else -> "Winter"
        }
    }
}
