package com.moneymanager.app.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class TransactionType(val label: String) {
    INCOME("Income"),
    EXPENSE("Expense"),
    TRANSFER("Transfer")
}

@Serializable
enum class AccountType(val label: String) {
    CASH("Cash"),
    BANK("Bank Account"),
    SALARY("Salary"),
    SAVINGS("Savings"),
    CURRENT("Current"),
    BUSINESS("Business"),
    JOINT("Joint Account"),
    FIXED_DEPOSIT("Fixed Deposit"),
    RECURRING_DEPOSIT("Recurring Deposit"),
    NRE_NRO("NRE / NRO"),
    CREDIT_CARD("Credit Card"),
    WALLET("Wallet / UPI"),
    OTHER("Other")
}

@Serializable
enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    UPI("UPI"),
    DEBIT_CARD("Debit Card"),
    CREDIT_CARD("Credit Card"),
    BANK_TRANSFER("Bank Transfer"),
    OTHER("Other")
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light"),
    DARK("Dark")
}

@Serializable
enum class AppLanguage(val code: String, val nativeLabel: String, val englishLabel: String) {
    ENGLISH("en", "English", "English"),
    HINDI("hi", "हिन्दी", "Hindi"),
    BENGALI("bn", "বাংলা", "Bengali");

    val displayLabel: String
        get() = if (this == ENGLISH) nativeLabel else "$nativeLabel ($englishLabel)"
}

@Serializable
enum class CurrencyCode(val code: String, val symbol: String, val label: String) {
    INR("INR", "₹", "Indian Rupee (₹)"),
    USD("USD", "$", "US Dollar ($)"),
    EUR("EUR", "€", "Euro (€)"),
    GBP("GBP", "£", "British Pound (£)"),
    AED("AED", "د.إ", "UAE Dirham (د.إ)")
}

@Serializable
enum class DateFormatPreference(val pattern: String, val sampleLabel: String) {
    DD_MMM_YYYY("dd MMM yyyy", "14 Dec 2026"),
    DD_MM_YYYY("dd/MM/yyyy", "14/12/2026"),
    MM_DD_YYYY("MM/dd/yyyy", "12/14/2026"),
    YYYY_MM_DD("yyyy-MM-dd", "2026-12-14")
}

@Serializable
enum class AutoLockTimeout(val seconds: Int, val label: String) {
    IMMEDIATE(0, "Immediately"),
    THIRTY_SECONDS(30, "30 seconds"),
    ONE_MINUTE(60, "1 minute"),
    FIVE_MINUTES(300, "5 minutes"),
    FIFTEEN_MINUTES(900, "15 minutes"),
    NEVER(-1, "Never")
}

@Serializable
enum class RecurrenceType(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly"),
    CUSTOM_DAYS("Custom Interval (Days)")
}

@Serializable
enum class TimeFilter {
    TODAY,
    THIS_WEEK,
    THIS_MONTH,
    THIS_YEAR,
    CUSTOM
}

@Serializable
enum class TransactionSort(val label: String) {
    NEWEST("Newest First"),
    OLDEST("Oldest First"),
    HIGHEST_AMOUNT("Highest Amount"),
    LOWEST_AMOUNT("Lowest Amount")
}

@Serializable
enum class BudgetAlertLevel {
    NORMAL,
    WARNING_75,
    ALERT_90,
    EXCEEDED
}

@Serializable
enum class FriendLoanType(val label: String, val shortLabel: String) {
    LENT("Lent (You Gave)", "Lent"),
    BORROWED("Borrowed (You Took)", "Borrowed")
}

@Serializable
enum class FriendLoanStatus(val label: String) {
    ACTIVE("Active"),
    PARTIAL("Partial"),
    SETTLED("Settled")
}

@Serializable
enum class SmsDeliveryStatus(val label: String) {
    NOT_SENT("Not Sent"),
    SCHEDULED("Scheduled"),
    SENT("Sent"),
    FAILED("Failed"),
    PERMISSION_REQUIRED("Permission Needed")
}
