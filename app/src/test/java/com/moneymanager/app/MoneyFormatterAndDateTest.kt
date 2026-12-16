package com.moneymanager.app

import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class MoneyFormatterAndDateTest {

    @Test
    fun `formats INR with Indian numbering system`() {
        assertEquals("₹0.00", MoneyFormatter.format(0L, CurrencyCode.INR))
        assertEquals("₹999.50", MoneyFormatter.format(99_950L, CurrencyCode.INR))
        assertEquals("₹1,00,000.00", MoneyFormatter.format(10_000_000L, CurrencyCode.INR))
        assertEquals("₹12,34,56,789.05", MoneyFormatter.format(12_345_678_905L, CurrencyCode.INR))
        assertEquals("-₹1,00,000.00", MoneyFormatter.format(-10_000_000L, CurrencyCode.INR))
        assertEquals("+₹500.25", MoneyFormatter.format(50_025L, CurrencyCode.INR, showSign = true))
        assertEquals("₹••••••", MoneyFormatter.format(10_000_000L, CurrencyCode.INR, maskBalance = true))
    }

    @Test
    fun `formats USD with standard three-digit grouping`() {
        assertEquals("$1,000,000.00", MoneyFormatter.format(100_000_000L, CurrencyCode.USD))
    }

    @Test
    fun `formats compact INR values using K L Cr`() {
        assertEquals("₹5K", MoneyFormatter.formatCompact(500_000L, CurrencyCode.INR))
        assertEquals("₹2.5L", MoneyFormatter.formatCompact(25_000_000L, CurrencyCode.INR))
        assertEquals("₹1.2Cr", MoneyFormatter.formatCompact(1_200_000_000L, CurrencyCode.INR))
    }

    @Test
    fun `parses valid decimal inputs into exact minor units and rejects invalid ones`() {
        assertEquals(10_000_000L, MoneyFormatter.parseToMinorUnits("1,00,000.00"))
        assertEquals(12_550L, MoneyFormatter.parseToMinorUnits("125.5"))
        assertEquals(100L, MoneyFormatter.parseToMinorUnits("1"))
        assertEquals(50L, MoneyFormatter.parseToMinorUnits(".50"))
        assertEquals(-25L, MoneyFormatter.parseToMinorUnits("-.25"))
        assertNull(MoneyFormatter.parseToMinorUnits(""))
        assertNull(MoneyFormatter.parseToMinorUnits("."))
        assertNull(MoneyFormatter.parseToMinorUnits("12.345"))
        assertNull(MoneyFormatter.parseToMinorUnits("abc"))
    }

    @Test
    fun `formats dates in DD MMM YYYY and 12-hour time`() {
        assertEquals("14 Dec 2026", DateTimeUtils.formatDate("2026-12-14", DateFormatPreference.DD_MMM_YYYY))
        assertEquals("02:35 PM", DateTimeUtils.formatTime12Hour("2026-12-14T14:35:00Z", ZoneOffset.UTC))
        assertEquals("2026-12", DateTimeUtils.monthShardKey("2026-12-14"))
        assertTrue(DateTimeUtils.isValidTransactionDate("2026-12-14"))
        assertFalse(DateTimeUtils.isValidTransactionDate("1990-01-01"))
        assertFalse(DateTimeUtils.isValidTransactionDate("invalid-date"))
    }
}
