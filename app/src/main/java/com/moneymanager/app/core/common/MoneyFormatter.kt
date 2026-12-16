package com.moneymanager.app.core.common

import com.moneymanager.app.core.model.CurrencyCode
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Exact monetary formatting and parsing using Long minor units and BigDecimal.
 * Never uses Double or Float for financial values.
 */
object MoneyFormatter {

    const val MINOR_UNITS_PER_MAJOR = 100L
    const val MAX_SAFE_MINOR_UNITS = 999_999_999_999_99L // ~999 billion major units, safe against overflow

    fun format(
        amountMinorUnits: Long,
        currency: CurrencyCode = CurrencyCode.INR,
        showSign: Boolean = false,
        maskBalance: Boolean = false
    ): String {
        if (maskBalance) {
            return "${currency.symbol}••••••"
        }
        val isNegative = amountMinorUnits < 0L
        val absValue = if (amountMinorUnits == Long.MIN_VALUE) {
            BigDecimal.valueOf(amountMinorUnits).abs()
        } else {
            BigDecimal.valueOf(kotlin.math.abs(amountMinorUnits))
        }
        val majorUnits = absValue.divideToIntegralValue(BigDecimal.valueOf(MINOR_UNITS_PER_MAJOR))
        val minorPart = absValue.remainder(BigDecimal.valueOf(MINOR_UNITS_PER_MAJOR)).toInt()
        val groupedMajor = when (currency) {
            CurrencyCode.INR -> formatIndianGrouping(majorUnits.toPlainString())
            else -> formatStandardGrouping(majorUnits.toPlainString())
        }
        val minorStr = minorPart.toString().padStart(2, '0')
        val prefix = when {
            isNegative -> "-"
            showSign && amountMinorUnits > 0L -> "+"
            else -> ""
        }
        return "$prefix${currency.symbol}$groupedMajor.$minorStr"
    }

    fun formatCompact(
        amountMinorUnits: Long,
        currency: CurrencyCode = CurrencyCode.INR
    ): String {
        val isNegative = amountMinorUnits < 0L
        val sign = if (isNegative) "-" else ""
        val absMajor = BigDecimal.valueOf(amountMinorUnits).abs()
            .divide(BigDecimal.valueOf(MINOR_UNITS_PER_MAJOR), 2, RoundingMode.HALF_UP)

        val formatted = if (currency == CurrencyCode.INR) {
            when {
                absMajor >= BigDecimal("10000000") -> "${trimZeros(absMajor.divide(BigDecimal("10000000"), 1, RoundingMode.HALF_UP))}Cr"
                absMajor >= BigDecimal("100000") -> "${trimZeros(absMajor.divide(BigDecimal("100000"), 1, RoundingMode.HALF_UP))}L"
                absMajor >= BigDecimal("1000") -> "${trimZeros(absMajor.divide(BigDecimal("1000"), 1, RoundingMode.HALF_UP))}K"
                else -> trimZeros(absMajor)
            }
        } else {
            when {
                absMajor >= BigDecimal("1000000000") -> "${trimZeros(absMajor.divide(BigDecimal("1000000000"), 1, RoundingMode.HALF_UP))}B"
                absMajor >= BigDecimal("1000000") -> "${trimZeros(absMajor.divide(BigDecimal("1000000"), 1, RoundingMode.HALF_UP))}M"
                absMajor >= BigDecimal("1000") -> "${trimZeros(absMajor.divide(BigDecimal("1000"), 1, RoundingMode.HALF_UP))}K"
                else -> trimZeros(absMajor)
            }
        }
        return "$sign${currency.symbol}$formatted"
    }

    /**
     * Parses a decimal amount string (e.g. "1250.50" or "1,00,000") into Long minor units.
     * Returns null if invalid, has > 2 decimal digits, or exceeds safe bounds.
     */
    fun parseToMinorUnits(rawInput: String): Long? {
        val cleaned = rawInput.trim().replace(",", "").replace(" ", "")
        if (cleaned.isEmpty()) return null
        if (!Regex("^-?(\\d+(\\.\\d{0,2})?|\\.\\d{1,2})$").matches(cleaned)) return null
        return try {
            val bd = BigDecimal(cleaned).movePointRight(2).setScale(0, RoundingMode.UNNECESSARY)
            val result = bd.longValueExact()
            if (kotlin.math.abs(result) > MAX_SAFE_MINOR_UNITS) null else result
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Formats integer major-unit digits using the Indian numbering system:
     * 100000 -> 1,00,000
     * 12345678 -> 1,23,45,678
     */
    internal fun formatIndianGrouping(digits: String): String {
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val groups = mutableListOf<String>()
        var idx = remaining.length
        while (idx > 0) {
            val start = (idx - 2).coerceAtLeast(0)
            groups.add(0, remaining.substring(start, idx))
            idx = start
        }
        return "${groups.joinToString(",")},$lastThree"
    }

    internal fun formatStandardGrouping(digits: String): String {
        if (digits.length <= 3) return digits
        val groups = mutableListOf<String>()
        var idx = digits.length
        while (idx > 0) {
            val start = (idx - 3).coerceAtLeast(0)
            groups.add(0, digits.substring(start, idx))
            idx = start
        }
        return groups.joinToString(",")
    }

    private fun trimZeros(value: BigDecimal): String =
        value.stripTrailingZeros().toPlainString()

    fun minorToEditableString(amountMinorUnits: Long): String {
        if (amountMinorUnits == 0L) return ""
        return BigDecimal.valueOf(amountMinorUnits)
            .divide(BigDecimal.valueOf(MINOR_UNITS_PER_MAJOR), 2, RoundingMode.UNNECESSARY)
            .stripTrailingZeros()
            .toPlainString()
    }
}
