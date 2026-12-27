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
}
