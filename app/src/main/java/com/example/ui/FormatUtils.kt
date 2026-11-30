package com.example.ui

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {
    private val currencyFormat = DecimalFormat("#,##0.00")
    private val wholeCurrencyFormat = DecimalFormat("#,##0")
    private val dateTimeFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
    private val dateOnlyFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)

    fun formatMoney(amount: Double, symbol: String): String {
        val formatted = if (amount % 1.0 == 0.0 && amount >= 100.0) {
            wholeCurrencyFormat.format(amount)
        } else {
            currencyFormat.format(amount)
        }
        return "$symbol$formatted"
    }

    fun formatStockBreakdown(totalBottles: Int, bottlesPerCase: Int): String {
        val safePerCase = bottlesPerCase.coerceAtLeast(1)
        val cases = totalBottles / safePerCase
        val loose = totalBottles % safePerCase
        return when {
            totalBottles <= 0 -> "Out of stock (0 btls)"
            cases > 0 && loose > 0 -> "$cases Case${if (cases == 1) "" else "s"} + $loose Btl${if (loose == 1) "" else "s"} ($totalBottles)"
            cases > 0 -> "$cases Case${if (cases == 1) "" else "s"} ($totalBottles btls)"
            else -> "$loose Bottle${if (loose == 1) "" else "s"}"
        }
    }

    fun formatDateTime(millis: Long): String = dateTimeFormat.format(Date(millis))

    fun formatDate(millis: Long): String = dateOnlyFormat.format(Date(millis))
}
