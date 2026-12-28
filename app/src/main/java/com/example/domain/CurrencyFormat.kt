package com.example.domain

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

@Immutable
data class CurrencyConfig(
    val code: String,
    val symbol: String,
    val displayName: String,
    val spaceAfterSymbol: Boolean = false,
    val isCustom: Boolean = false,
) {
    val prefix: String
        get() = if (spaceAfterSymbol && symbol.isNotEmpty()) "$symbol " else symbol

    companion object {
        val USD = CurrencyConfig("USD", "$", "US Dollar", spaceAfterSymbol = false)
        val LKR = CurrencyConfig("LKR", "Rs.", "Sri Lankan Rupee", spaceAfterSymbol = true)
        val EUR = CurrencyConfig("EUR", "€", "Euro", spaceAfterSymbol = false)
        val GBP = CurrencyConfig("GBP", "£", "British Pound", spaceAfterSymbol = false)
        val INR = CurrencyConfig("INR", "₹", "Indian Rupee", spaceAfterSymbol = false)
        val AUD = CurrencyConfig("AUD", "A$", "Australian Dollar", spaceAfterSymbol = false)
        val CAD = CurrencyConfig("CAD", "C$", "Canadian Dollar", spaceAfterSymbol = false)
        val AED = CurrencyConfig("AED", "AED", "UAE Dirham", spaceAfterSymbol = true)
        val SGD = CurrencyConfig("SGD", "S$", "Singapore Dollar", spaceAfterSymbol = false)
        val JPY = CurrencyConfig("JPY", "¥", "Japanese Yen", spaceAfterSymbol = false)

        val BUILT_IN: List<CurrencyConfig> = listOf(
            USD,
            LKR,
            EUR,
            GBP,
            INR,
            AUD,
            CAD,
            AED,
            SGD,
            JPY,
        )

        fun fromStored(
            code: String?,
            symbol: String?,
            spaceAfterSymbol: Boolean?,
            isCustom: Boolean,
        ): CurrencyConfig {
            val cleanCode = code?.trim()?.uppercase(Locale.US).orEmpty()
            if (!isCustom) {
                BUILT_IN.firstOrNull { it.code == cleanCode }?.let { return it }
            }
            val cleanSymbol = symbol?.trim().orEmpty()
            if (cleanSymbol.isNotEmpty()) {
                val resolvedCode = cleanCode.ifEmpty { cleanSymbol.uppercase(Locale.US).take(6) }
                return CurrencyConfig(
                    code = resolvedCode.take(6),
                    symbol = cleanSymbol.take(8),
                    displayName = "Custom ($resolvedCode)",
                    spaceAfterSymbol = spaceAfterSymbol ?: (cleanSymbol.length > 1 && cleanSymbol.all { it.isLetter() || it == '.' }),
                    isCustom = true,
                )
            }
            return USD
        }

        fun custom(
            code: String,
            symbol: String,
            spaceAfterSymbol: Boolean,
        ): CurrencyConfig {
            val cleanSymbol = symbol.trim().take(8).ifEmpty { "$" }
            val cleanCode = code.trim().uppercase(Locale.US).take(6).ifEmpty {
                cleanSymbol.uppercase(Locale.US).take(6)
            }
            return CurrencyConfig(
                code = cleanCode,
                symbol = cleanSymbol,
                displayName = "Custom ($cleanCode)",
                spaceAfterSymbol = spaceAfterSymbol,
                isCustom = true,
            )
        }
    }
}

object CurrencyFormat {
    /**
     * Reactive active currency observed across Compose UI and domain formatters.
     * Kept in sync with DataStore preferences from MainActivity.
     */
    var activeCurrency: CurrencyConfig by mutableStateOf(CurrencyConfig.USD)

    fun formatCents(
        cents: Long,
        locale: Locale = Locale.getDefault(),
        currency: CurrencyConfig = activeCurrency,
    ): String {
        val numberFormat = NumberFormat.getNumberInstance(locale).apply {
            val hasFraction = abs(cents % 100L) != 0L
            minimumFractionDigits = if (hasFraction) 2 else 0
            maximumFractionDigits = 2
            isGroupingUsed = true
        }
        val sign = if (cents < 0L) "-" else ""
        val formattedNumber = numberFormat.format(abs(cents) / 100.0)
        return "$sign${currency.prefix}$formattedNumber"
    }

    fun formatCentsExact(
        cents: Long,
        locale: Locale = Locale.getDefault(),
        currency: CurrencyConfig = activeCurrency,
    ): String {
        val numberFormat = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
            isGroupingUsed = true
        }
        val sign = if (cents < 0L) "-" else ""
        val formattedNumber = numberFormat.format(abs(cents) / 100.0)
        return "$sign${currency.prefix}$formattedNumber"
    }

    fun centsToInputString(cents: Long): String {
        if (cents <= 0L) return ""
        return if (cents % 100L == 0L) {
            (cents / 100L).toString()
        } else {
            String.format(Locale.US, "%.2f", cents / 100.0)
        }
    }

    fun parseToCents(raw: String, currency: CurrencyConfig = activeCurrency): Long? {
        var cleaned = raw.trim()
        if (currency.symbol.isNotEmpty()) {
            cleaned = cleaned.replace(currency.symbol, "", ignoreCase = true)
        }
        if (currency.code.isNotEmpty()) {
            cleaned = cleaned.replace(currency.code, "", ignoreCase = true)
        }
        cleaned = cleaned
            .replace("Rs.", "", ignoreCase = true)
            .replace(",", "")
            .replace("$", "")
            .replace("€", "")
            .replace("£", "")
            .replace("₹", "")
            .replace("¥", "")
            .replace(" ", "")
        if (cleaned.isEmpty()) return null
        val parsed = cleaned.toDoubleOrNull() ?: return null
        if (parsed.isNaN() || parsed.isInfinite() || parsed < 0.0) return null
        return (parsed * 100.0).roundToLong()
    }

    fun formatCentsCompact(
        cents: Long,
        locale: Locale = Locale.getDefault(),
        currency: CurrencyConfig = activeCurrency,
    ): String {
        val prefix = currency.prefix
        val units = cents / 100.0
        val absUnits = abs(units)
        val sign = if (cents < 0L) "-" else ""
        return when {
            absUnits >= 1_000_000.0 -> {
                val m = absUnits / 1_000_000.0
                val formatted = if (m >= 10.0 || m % 1.0 < 0.05) {
                    String.format(locale, "%.0f", m)
                } else {
                    String.format(locale, "%.1f", m)
                }
                "$sign$prefix${formatted}M"
            }
            absUnits >= 1_000.0 -> {
                val k = absUnits / 1_000.0
                val formatted = if (k >= 10.0 || k % 1.0 < 0.05) {
                    String.format(locale, "%.0f", k)
                } else {
                    String.format(locale, "%.1f", k)
                }
                "$sign$prefix${formatted}k"
            }
            else -> "$sign$prefix${absUnits.roundToLong()}"
        }
    }
}
