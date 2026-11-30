package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.BusinessAnalyticsSummary
import com.example.domain.MonthlyStreamPoint
import com.example.domain.ProductPerformanceRank
import com.example.domain.SeasonBreakdown
import com.example.ui.FormatUtils
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(
    summary: BusinessAnalyticsSummary,
    channelFilter: String?,
    currencySymbol: String,
    onSelectChannelFilter: (String?) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Channel Filter Chips
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = channelFilter == null,
                    onClick = { onSelectChannelFilter(null) },
                    label = { Text("All Channels") },
                    modifier = Modifier.testTag("analytics_filter_all")
                )
                FilterChip(
                    selected = channelFilter == "RETAIL",
                    onClick = { onSelectChannelFilter("RETAIL") },
                    label = { Text("Retail Counter") },
                    modifier = Modifier.testTag("analytics_filter_retail")
                )
                FilterChip(
                    selected = channelFilter == "BAR",
                    onClick = { onSelectChannelFilter("BAR") },
                    label = { Text("Bar Side") },
                    modifier = Modifier.testTag("analytics_filter_bar")
                )
            }
        }

        // Top KPI Grid
        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 640.dp
                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AnalyticsKpiCard("Gross Revenue", FormatUtils.formatMoney(summary.totalRevenue, currencySymbol), "${summary.totalBottlesSold} btls sold", Modifier.weight(1f))
                        AnalyticsKpiCard("Net Profit", FormatUtils.formatMoney(summary.totalProfit, currencySymbol), "${String.format(Locale.US, "%.1f", summary.overallMarginPercent)}% margin", Modifier.weight(1f), highlightProfit = true)
                        AnalyticsKpiCard("Stock Cost (COGS)", FormatUtils.formatMoney(summary.totalCost, currencySymbol), "Wholesaler basis", Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AnalyticsKpiCard("Gross Revenue", FormatUtils.formatMoney(summary.totalRevenue, currencySymbol), "${summary.totalBottlesSold} btls sold", Modifier.weight(1f))
                            AnalyticsKpiCard("Net Profit", FormatUtils.formatMoney(summary.totalProfit, currencySymbol), "${String.format(Locale.US, "%.1f", summary.overallMarginPercent)}% margin", Modifier.weight(1f), highlightProfit = true)
                        }
                    }
                }
            }
        }

        // Monthly Revenue & Profit Stream Chart + Cards
        item {
            MonthlyStreamCard(
                monthlyStream = summary.monthlyStream,
                currencySymbol = currencySymbol
            )
        }

        // Best Selling & Most Profitable
        item {
            RankingCard(
                title = "Best Selling Alcohol",
                icon = { Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                items = summary.bestSelling,
                currencySymbol = currencySymbol,
                byProfit = false
            )
        }

        item {
            RankingCard(
                title = "Most Profitable Alcohol",
                icon = { Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
                items = summary.mostProfitable,
                currencySymbol = currencySymbol,
                byProfit = true
            )
        }

        // Seasonal Analysis
        item {
            SeasonalAnalysisCard(
                seasons = summary.seasonalAnalysis,
                currencySymbol = currencySymbol
            )
        }

        // Business Decision Insights
        if (summary.insights.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Insights, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text("Business Decision Insights", style = MaterialTheme.typography.titleMedium)
                        }
                        summary.insights.forEach { insight ->
                            Surface(
                                color = if (insight.isAlert) {
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.10f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = insight.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (insight.isAlert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = insight.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsKpiCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    highlightProfit: Boolean = false
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (highlightProfit) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MonthlyStreamCard(
    monthlyStream: List<MonthlyStreamPoint>,
    currencySymbol: String
) {
    val revenueColor = MaterialTheme.colorScheme.primary
    val profitColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Monthly Revenue & Profit Stream", style = MaterialTheme.typography.titleMedium)

            if (monthlyStream.isEmpty()) {
                Text(
                    text = "Record retail or bar sales to unlock your month-by-month revenue and profit stream.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // Legend
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(revenueColor))
                        Text("Revenue", style = MaterialTheme.typography.labelSmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(profitColor))
                        Text("Net Profit", style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Responsive Canvas Grouped Bar Chart
                val visibleMonths = monthlyStream.takeLast(6)
                val maxVal = visibleMonths.maxOfOrNull { maxOf(it.revenue, it.profit) }?.coerceAtLeast(1.0) ?: 1.0

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                ) {
                    val count = visibleMonths.size.coerceAtLeast(1)
                    val slotWidth = size.width / count
                    val barWidth = (slotWidth * 0.26f).coerceIn(10f, 36f)
                    val gap = barWidth * 0.35f

                    // Horizontal guide lines
                    for (step in 1..3) {
                        val y = size.height * (step / 4f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.5f
                        )
                    }

                    visibleMonths.forEachIndexed { idx, point ->
                        val centerX = slotWidth * idx + slotWidth / 2f
                        val revHeight = ((point.revenue / maxVal).toFloat() * (size.height - 16f)).coerceAtLeast(4f)
                        val profHeight = ((point.profit.coerceAtLeast(0.0) / maxVal).toFloat() * (size.height - 16f)).coerceAtLeast(4f)

                        drawRoundRect(
                            color = revenueColor,
                            topLeft = Offset(centerX - barWidth - gap / 2f, size.height - revHeight),
                            size = Size(barWidth, revHeight),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = profitColor,
                            topLeft = Offset(centerX + gap / 2f, size.height - profHeight),
                            size = Size(barWidth, profHeight),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    visibleMonths.forEach { point ->
                        Text(
                            text = point.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider()

                // Monthly Ledger Rows
                monthlyStream.reversed().forEach { month ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(month.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "+${FormatUtils.formatMoney(month.profit, currencySymbol)} profit (${String.format(Locale.US, "%.1f", month.marginPercent)}%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Rev: ${FormatUtils.formatMoney(month.revenue, currencySymbol)} · Cost: ${FormatUtils.formatMoney(month.cost, currencySymbol)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${month.bottlesSold} btls",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RankingCard(
    title: String,
    icon: @Composable () -> Unit,
    items: List<ProductPerformanceRank>,
    currencySymbol: String,
    byProfit: Boolean
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                icon()
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            if (items.isEmpty()) {
                Text(
                    text = "No sales data yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val maxMetric = if (byProfit) {
                    items.maxOf { it.profit }.coerceAtLeast(1.0)
                } else {
                    items.maxOf { it.bottlesSold }.coerceAtLeast(1).toDouble()
                }
                items.forEachIndexed { index, item ->
                    val progress = if (byProfit) {
                        (item.profit / maxMetric).toFloat().coerceIn(0.05f, 1f)
                    } else {
                        (item.bottlesSold.toFloat() / maxMetric.toFloat()).coerceIn(0.05f, 1f)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${index + 1}. ${item.productName}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (byProfit) {
                                    "${FormatUtils.formatMoney(item.profit, currencySymbol)} (${String.format(Locale.US, "%.0f", item.marginPercent)}%)"
                                } else {
                                    "${item.bottlesSold} btls · ${FormatUtils.formatMoney(item.revenue, currencySymbol)}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (byProfit) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = if (byProfit) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeasonalAnalysisCard(
    seasons: List<SeasonBreakdown>,
    currencySymbol: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.WbSunny, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Seasonal Demand Analysis", style = MaterialTheme.typography.titleMedium)
            }
            seasons.forEach { season ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${season.seasonName} (${season.monthsRange})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Top: ${season.topAlcohol} · ${season.topCategory}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = FormatUtils.formatMoney(season.revenue, currencySymbol),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${season.bottlesSold} btls",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
