package com.example.domain

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object CurrencyFormat {
    fun formatCents(cents: Long, locale: Locale = Locale.getDefault()): String {
        val formatter = NumberFormat.getCurrencyInstance(locale)
        val hasFraction = abs(cents % 100L) != 0L
        formatter.minimumFractionDigits = if (hasFraction) 2 else 0
        formatter.maximumFractionDigits = 2
        return formatter.format(cents / 100.0)
    }

    fun formatCentsExact(cents: Long, locale: Locale = Locale.getDefault()): String {
        val formatter = NumberFormat.getCurrencyInstance(locale)
        formatter.minimumFractionDigits = 2
        formatter.maximumFractionDigits = 2
        return formatter.format(cents / 100.0)
    }

    fun centsToInputString(cents: Long): String {
        if (cents <= 0L) return ""
        return if (cents % 100L == 0L) {
            (cents / 100L).toString()
        } else {
            String.format(Locale.US, "%.2f", cents / 100.0)
        }
    }

    fun parseToCents(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "").replace("$", "").replace(" ", "")
        if (cleaned.isEmpty()) return null
        val parsed = cleaned.toDoubleOrNull() ?: return null
        if (parsed.isNaN() || parsed.isInfinite() || parsed < 0.0) return null
        return (parsed * 100.0).roundToLong()
    }

    fun formatCentsCompact(cents: Long, locale: Locale = Locale.getDefault()): String {
        val symbol = runCatching {
            NumberFormat.getCurrencyInstance(locale).currency?.symbol
        }.getOrNull().orEmpty().ifBlank { "$" }
        val dollars = cents / 100.0
        val absDollars = abs(dollars)
        val sign = if (cents < 0L) "-" else ""
        return when {
            absDollars >= 1_000_000.0 -> {
                val m = absDollars / 1_000_000.0
                val formatted = if (m >= 10.0 || m % 1.0 < 0.05) {
                    String.format(locale, "%.0f", m)
                } else {
                    String.format(locale, "%.1f", m)
                }
                "$sign$symbol${formatted}M"
            }
            absDollars >= 1_000.0 -> {
                val k = absDollars / 1_000.0
                val formatted = if (k >= 10.0 || k % 1.0 < 0.05) {
                    String.format(locale, "%.0f", k)
                } else {
                    String.format(locale, "%.1f", k)
                }
                "$sign$symbol${formatted}k"
            }
            else -> "$sign$symbol${absDollars.roundToLong()}"
        }
    }
}
