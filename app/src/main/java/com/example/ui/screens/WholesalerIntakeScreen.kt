package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AlcoholProductEntity
import com.example.data.local.WholesalerIntakeEntity
import com.example.data.repository.AlcoholCategories
import com.example.data.repository.UnitMode
import com.example.ui.FormatUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WholesalerIntakeScreen(
    products: List<AlcoholProductEntity>,
    intakes: List<WholesalerIntakeEntity>,
    currencySymbol: String,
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
    ) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("New Stock-In") },
                modifier = Modifier.testTag("stock_in_tab_form")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Wholesaler History (${intakes.size})") },
                modifier = Modifier.testTag("stock_in_tab_history")
            )
        }

        if (selectedTab == 0) {
            StockInForm(
                products = products,
                intakes = intakes,
                currencySymbol = currencySymbol,
                onSubmitStockIn = onSubmitStockIn
            )
        } else {
            WholesalerHistoryList(
                intakes = intakes,
                currencySymbol = currencySymbol
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StockInForm(
    products: List<AlcoholProductEntity>,
    intakes: List<WholesalerIntakeEntity>,
    currencySymbol: String,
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
    ) -> Unit
) {
    var wholesalerName by rememberSaveable { mutableStateOf("") }
    var alcoholName by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("Beer") }
    var unitMode by rememberSaveable { mutableStateOf(UnitMode.CASES) }
    var quantityText by rememberSaveable { mutableStateOf("1") }
    var bottlesPerCaseText by rememberSaveable { mutableStateOf("16") }
    var priceInputText by rememberSaveable { mutableStateOf("") }
    var retailPriceText by rememberSaveable { mutableStateOf("") }
    var barPriceText by rememberSaveable { mutableStateOf("") }
    var seasonalTag by rememberSaveable { mutableStateOf("ALL_SEASON") }
    var invoiceNote by rememberSaveable { mutableStateOf("") }

    val previousWholesalers = remember(intakes) {
        intakes.map { it.wholesalerName }.distinct().take(6)
    }

    val matchedProduct = remember(alcoholName, products) {
        val q = alcoholName.trim().lowercase()
        if (q.isEmpty()) null else products.firstOrNull { it.normalizedName == q }
    }

    val suggestions = remember(alcoholName, products) {
        val q = alcoholName.trim()
        if (q.isEmpty() || matchedProduct != null) emptyList()
        else products.filter { it.name.contains(q, ignoreCase = true) }.take(5)
    }

    val isNewAlcohol = alcoholName.trim().isNotEmpty() && matchedProduct == null

    val qty = quantityText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val bottlesPerCase = bottlesPerCaseText.toIntOrNull()?.coerceAtLeast(1) ?: 1
    val priceInput = priceInputText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val totalBottlesAdded = if (unitMode == UnitMode.CASES) qty * bottlesPerCase else qty
    val calculatedCostPerBottle = if (unitMode == UnitMode.CASES) {
        if (bottlesPerCase > 0) priceInput / bottlesPerCase.toDouble() else 0.0
    } else {
        priceInput
    }
    val totalInvoiceCost = calculatedCostPerBottle * totalBottlesAdded

    Column(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = MaterialTheme.shapes.large
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Wholesaler & Product", style = MaterialTheme.typography.titleMedium)
                }

                OutlinedTextField(
                    value = wholesalerName,
                    onValueChange = { wholesalerName = it },
                    label = { Text("Wholesaler Name") },
                    placeholder = { Text("e.g., Metro Beverage Distributors") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wholesaler_name_input")
                )

                if (previousWholesalers.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        previousWholesalers.forEach { supplier ->
                            SuggestionChip(
                                onClick = { wholesalerName = supplier },
                                label = { Text(supplier) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = alcoholName,
                    onValueChange = { next ->
                        alcoholName = next
                        val exact = products.firstOrNull { it.normalizedName == next.trim().lowercase() }
                        if (exact != null) {
                            selectedCategory = exact.category
                            bottlesPerCaseText = exact.bottlesPerCase.toString()
                            seasonalTag = exact.seasonalTag
                        }
                    },
                    label = { Text("Alcohol Name (Auto-registers if new)") },
                    placeholder = { Text("e.g., Kingfisher Ultra Beer") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("alcohol_name_input")
                )

                if (suggestions.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        suggestions.forEach { item ->
                            SuggestionChip(
                                onClick = {
                                    alcoholName = item.name
                                    selectedCategory = item.category
                                    bottlesPerCaseText = item.bottlesPerCase.toString()
                                    seasonalTag = item.seasonalTag
                                },
                                label = { Text("${item.name} (${item.bottlesPerCase}/case)") }
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = isNewAlcohol) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "New alcohol detected — \"$alcoholName\" will be automatically added to your system.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                if (matchedProduct != null) {
                    Text(
                        text = "Existing SKU · Current stock: ${FormatUtils.formatStockBreakdown(matchedProduct.stockBottles, matchedProduct.bottlesPerCase)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }

                Text("Category", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlcoholCategories.ALL.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                if (matchedProduct == null) {
                                    bottlesPerCaseText = AlcoholCategories.defaultBottlesPerCase(cat).toString()
                                }
                            },
                            label = { Text(cat) }
                        )
                    }
                }
            }
        }

        // Cases vs Bottles Auto-Divider Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = MaterialTheme.shapes.large
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Inventory, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Text("Intake Unit & Price Divider", style = MaterialTheme.typography.titleMedium)
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = unitMode == UnitMode.CASES,
                        onClick = { unitMode = UnitMode.CASES },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("intake_mode_cases")
                    ) {
                        Text("By Cases")
                    }
                    SegmentedButton(
                        selected = unitMode == UnitMode.BOTTLES,
                        onClick = { unitMode = UnitMode.BOTTLES },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("intake_mode_bottles")
                    ) {
                        Text("By Bottles")
                    }
                }

                if (unitMode == UnitMode.CASES) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = quantityText,
                            onValueChange = { if (it.all { c -> c.isDigit() }) quantityText = it },
                            label = { Text("No. of Cases") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("intake_cases_qty")
                        )
                        OutlinedTextField(
                            value = bottlesPerCaseText,
                            onValueChange = { if (it.all { c -> c.isDigit() }) bottlesPerCaseText = it },
                            label = { Text("Bottles / Case") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("intake_bottles_per_case")
                        )
                    }
                    OutlinedTextField(
                        value = priceInputText,
                        onValueChange = { priceInputText = it },
                        label = { Text("Price of Entire Case ($currencySymbol)") },
                        placeholder = { Text("e.g., 2400") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("intake_case_price")
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = quantityText,
                            onValueChange = { if (it.all { c -> c.isDigit() }) quantityText = it },
                            label = { Text("No. of Bottles") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("intake_bottles_qty")
                        )
                        OutlinedTextField(
                            value = priceInputText,
                            onValueChange = { priceInputText = it },
                            label = { Text("Price / Bottle ($currencySymbol)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("intake_bottle_price")
                        )
                    }
                }

                // Live Auto-Division Summary
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Total Bottles Added", style = MaterialTheme.typography.bodyMedium)
                            Text("$totalBottlesAdded bottles", fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Auto-Calculated Cost / Bottle", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = FormatUtils.formatMoney(calculatedCostPerBottle, currencySymbol),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Total Wholesaler Cost", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = FormatUtils.formatMoney(totalInvoiceCost, currencySymbol),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Selling Price & Season Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = MaterialTheme.shapes.large
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Enlist Selling Prices (Optional — defaults to +25% retail / +35% bar)",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = retailPriceText,
                        onValueChange = { retailPriceText = it },
                        label = { Text("Retail / Btl ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("intake_retail_price")
                    )
                    OutlinedTextField(
                        value = barPriceText,
                        onValueChange = { barPriceText = it },
                        label = { Text("Bar / Btl ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("intake_bar_price")
                    )
                }

                Text("Seasonal Demand Tag", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL_SEASON", "SUMMER", "MONSOON", "FESTIVE", "WINTER").forEach { tag ->
                        FilterChip(
                            selected = seasonalTag == tag,
                            onClick = { seasonalTag = tag },
                            label = { Text(tag.replace("_", " ")) }
                        )
                    }
                }

                OutlinedTextField(
                    value = invoiceNote,
                    onValueChange = { invoiceNote = it },
                    label = { Text("Invoice / Batch Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        val canSubmit = wholesalerName.isNotBlank() &&
            alcoholName.isNotBlank() &&
            qty > 0 &&
            bottlesPerCase > 0 &&
            priceInput > 0.0

        Button(
            onClick = {
                onSubmitStockIn(
                    wholesalerName,
                    alcoholName,
                    selectedCategory,
                    unitMode,
                    qty,
                    bottlesPerCase,
                    priceInput,
                    retailPriceText.toDoubleOrNull(),
                    barPriceText.toDoubleOrNull(),
                    seasonalTag,
                    invoiceNote
                ) {
                    alcoholName = ""
                    quantityText = "1"
                    priceInputText = ""
                    retailPriceText = ""
                    barPriceText = ""
                    invoiceNote = ""
                }
            },
            enabled = canSubmit,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("submit_stock_in_button")
        ) {
            Text("Save Wholesaler Stock-In", style = MaterialTheme.typography.labelLarge)
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun WholesalerHistoryList(
    intakes: List<WholesalerIntakeEntity>,
    currencySymbol: String
) {
    if (intakes.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("No Wholesaler Deliveries Yet", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Every delivery logged with wholesaler name, cases, and bottles appears here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(intakes, key = { it.id }) { intake ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = intake.productName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = FormatUtils.formatMoney(intake.totalCost, currencySymbol),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Wholesaler: ${intake.wholesalerName} · ${intake.category}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val unitLabel = if (intake.unitMode == "CASES") {
                        "${intake.inputQuantity} case(s) × ${intake.bottlesPerCase} btls = ${intake.totalBottlesAdded} btls"
                    } else {
                        "${intake.totalBottlesAdded} bottle(s)"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "$unitLabel @ ${FormatUtils.formatMoney(intake.unitCostPerBottle, currencySymbol)}/btl",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = FormatUtils.formatDateTime(intake.recordedAtMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
