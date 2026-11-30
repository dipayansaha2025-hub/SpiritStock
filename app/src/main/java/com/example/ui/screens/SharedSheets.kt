package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AlcoholProductEntity
import com.example.data.repository.AlcoholCategories
import com.example.data.repository.SaleChannel
import com.example.data.repository.UnitMode
import com.example.ui.FormatUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecordSaleSheet(
    product: AlcoholProductEntity,
    currencySymbol: String,
    isOwner: Boolean,
    defaultChannel: SaleChannel,
    onDismiss: () -> Unit,
    onConfirmSale: (
        channel: SaleChannel,
        unitMode: UnitMode,
        quantity: Int,
        customPricePerBottle: Double?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var channel by remember { mutableStateOf(defaultChannel) }
    var unitMode by remember { mutableStateOf(UnitMode.BOTTLES) }
    var quantityText by remember { mutableStateOf("1") }
    var customPriceText by remember { mutableStateOf("") }

    val qty = quantityText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val bottlesSold = if (unitMode == UnitMode.CASES) qty * product.bottlesPerCase else qty
    val defaultUnitPrice = when (channel) {
        SaleChannel.BAR -> product.barPricePerBottle
        SaleChannel.RETAIL -> {
            if (unitMode == UnitMode.CASES && product.retailPricePerCase > 0.0) {
                product.retailPricePerCase / product.bottlesPerCase.toDouble()
            } else {
                product.retailPricePerBottle
            }
        }
    }
    val effectiveUnitPrice = customPriceText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: defaultUnitPrice
    val totalRevenue = effectiveUnitPrice * bottlesSold
    val estimatedProfit = totalRevenue - (product.costPerBottle * bottlesSold)
    val hasEnoughStock = bottlesSold in 1..product.stockBottles

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Record Sale · ${product.name}",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "In stock: ${FormatUtils.formatStockBreakdown(product.stockBottles, product.bottlesPerCase)} · ${product.bottlesPerCase} btls/case",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isOwner) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = channel == SaleChannel.RETAIL,
                        onClick = { channel = SaleChannel.RETAIL },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("sale_channel_retail")
                    ) {
                        Text("Retail Counter")
                    }
                    SegmentedButton(
                        selected = channel == SaleChannel.BAR,
                        onClick = { channel = SaleChannel.BAR },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("sale_channel_bar")
                    ) {
                        Text("Bar Service")
                    }
                }
            }

            // Cases vs Bottles selector
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = unitMode == UnitMode.BOTTLES,
                    onClick = { unitMode = UnitMode.BOTTLES },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("sale_unit_bottles")
                ) {
                    Text("Bottles")
                }
                SegmentedButton(
                    selected = unitMode == UnitMode.CASES,
                    onClick = { unitMode = UnitMode.CASES },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("sale_unit_cases")
                ) {
                    Text("Cases (${product.bottlesPerCase} btls)")
                }
            }

            // Quantity stepper + direct input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FilledTonalIconButton(
                    onClick = {
                        val next = (qty - 1).coerceAtLeast(1)
                        quantityText = next.toString()
                    },
                    modifier = Modifier.size(48.dp).testTag("sale_qty_minus")
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Decrease quantity")
                }

                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { raw ->
                        if (raw.all { it.isDigit() } && raw.length <= 4) {
                            quantityText = raw
                        }
                    },
                    label = { Text(if (unitMode == UnitMode.CASES) "Cases Sold" else "Bottles Sold") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sale_qty_input")
                )

                FilledTonalIconButton(
                    onClick = {
                        val next = qty + 1
                        quantityText = next.toString()
                    },
                    modifier = Modifier.size(48.dp).testTag("sale_qty_plus")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Increase quantity")
                }
            }

            // Quick quantity chips
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val presets = if (unitMode == UnitMode.CASES) listOf(1, 2, 3, 5) else listOf(1, 2, 4, 6, 12)
                presets.forEach { preset ->
                    FilterChip(
                        selected = qty == preset,
                        onClick = { quantityText = preset.toString() },
                        label = {
                            Text(
                                if (unitMode == UnitMode.CASES) "$preset Case${if (preset > 1) "s" else ""}"
                                else "$preset Btl${if (preset > 1) "s" else ""}"
                            )
                        }
                    )
                }
            }

            if (isOwner) {
                OutlinedTextField(
                    value = customPriceText,
                    onValueChange = { customPriceText = it },
                    label = { Text("Override Price / Bottle (Default: ${FormatUtils.formatMoney(defaultUnitPrice, currencySymbol)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Live Calculation Summary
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
                        Text("Bottles Deducted", style = MaterialTheme.typography.bodyMedium)
                        Text("$bottlesSold bottles", fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total Sale Amount", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = FormatUtils.formatMoney(totalRevenue, currencySymbol),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (isOwner) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Estimated Profit", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = FormatUtils.formatMoney(estimatedProfit, currencySymbol),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (estimatedProfit >= 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            if (bottlesSold > product.stockBottles) {
                Text(
                    text = "Only ${product.stockBottles} bottles available in stock.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Button(
                onClick = {
                    onConfirmSale(
                        if (isOwner) channel else SaleChannel.BAR,
                        unitMode,
                        qty,
                        if (isOwner) customPriceText.toDoubleOrNull() else null
                    )
                },
                enabled = hasEnoughStock,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_sale_button")
            ) {
                Text("Confirm & Deduct Stock", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditProductSheet(
    product: AlcoholProductEntity,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        category: String,
        bottlesPerCase: Int,
        costPerBottle: Double,
        retailPricePerBottle: Double,
        retailPricePerCase: Double,
        barPricePerBottle: Double,
        lowStockThreshold: Int,
        seasonalTag: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(product.name) }
    var category by remember { mutableStateOf(product.category) }
    var bottlesPerCaseText by remember { mutableStateOf(product.bottlesPerCase.toString()) }
    var costPerBottleText by remember { mutableStateOf(String.format("%.2f", product.costPerBottle)) }
    var retailBottleText by remember { mutableStateOf(String.format("%.2f", product.retailPricePerBottle)) }
    var retailCaseText by remember { mutableStateOf(String.format("%.2f", product.retailPricePerCase)) }
    var barBottleText by remember { mutableStateOf(String.format("%.2f", product.barPricePerBottle)) }
    var thresholdText by remember { mutableStateOf(product.lowStockThresholdBottles.toString()) }
    var seasonalTag by remember { mutableStateOf(product.seasonalTag) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Edit Pricing & Case Config",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Alcohol Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Category", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AlcoholCategories.ALL.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = bottlesPerCaseText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) bottlesPerCaseText = it },
                    label = { Text("Bottles / Case") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) thresholdText = it },
                    label = { Text("Low Stock (btls)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider()

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = costPerBottleText,
                    onValueChange = { costPerBottleText = it },
                    label = { Text("Cost / Btl ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = retailBottleText,
                    onValueChange = { retailBottleText = it },
                    label = { Text("Retail / Btl ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = retailCaseText,
                    onValueChange = { retailCaseText = it },
                    label = { Text("Retail / Case ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = barBottleText,
                    onValueChange = { barBottleText = it },
                    label = { Text("Bar / Btl ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Peak Season Tag", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL_SEASON", "SUMMER", "MONSOON", "FESTIVE", "WINTER").forEach { tag ->
                    FilterChip(
                        selected = seasonalTag == tag,
                        onClick = { seasonalTag = tag },
                        label = { Text(tag.replace("_", " ")) }
                    )
                }
            }

            Button(
                onClick = {
                    val bpc = bottlesPerCaseText.toIntOrNull()?.coerceAtLeast(1) ?: product.bottlesPerCase
                    val cost = costPerBottleText.toDoubleOrNull() ?: product.costPerBottle
                    val rBtl = retailBottleText.toDoubleOrNull() ?: product.retailPricePerBottle
                    val rCase = retailCaseText.toDoubleOrNull() ?: (rBtl * bpc)
                    val bBtl = barBottleText.toDoubleOrNull() ?: product.barPricePerBottle
                    val thresh = thresholdText.toIntOrNull()?.coerceAtLeast(1) ?: product.lowStockThresholdBottles
                    onSave(name, category, bpc, cost, rBtl, rCase, bBtl, thresh, seasonalTag)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_product_edit_button")
            ) {
                Text("Save Product Changes")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(
    currentCurrency: String,
    currentPort: Int,
    onDismiss: () -> Unit,
    onUpdateCurrency: (String) -> Unit,
    onUpdateSocketPort: (Int) -> Unit
) {
    var selectedCurrency by remember { mutableStateOf(currentCurrency) }
    var portText by remember { mutableStateOf(currentPort.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Store & Socket Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Currency Symbol", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("₹", "$", "€", "£").forEach { sym ->
                        FilterChip(
                            selected = selectedCurrency == sym,
                            onClick = { selectedCurrency = sym },
                            label = { Text(sym) }
                        )
                    }
                }
                OutlinedTextField(
                    value = portText,
                    onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 5) portText = it },
                    label = { Text("TCP Socket Hub Port") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedCurrency != currentCurrency) onUpdateCurrency(selectedCurrency)
                    val parsedPort = portText.toIntOrNull()?.coerceIn(1024, 65535) ?: currentPort
                    if (parsedPort != currentPort) onUpdateSocketPort(parsedPort)
                    onDismiss()
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
