package com.moneymanager.app.core.model

/**
 * Offline catalog of major Indian public sector, private sector, small finance,
 * payments banks, UPI wallets, and Cash — including search aliases and distinctive
 * brand-inspired dual-tone colors for crisp vector monogram emblems.
 *
 * 100% offline: no network requests or copyrighted third-party raster assets bundled.
 */
data class IndianBankInfo(
    val code: String,
    val name: String,
    val shortName: String,
    val monogram: String,
    val category: String, // Public Sector, Private, Small Finance, Payments, Wallet, Cash
    val primaryColor: Long,
    val accentColor: Long,
    val defaultAccountType: AccountType = AccountType.BANK,
    val aliases: List<String> = emptyList()
)

object IndianBankCatalog {

    val all: List<IndianBankInfo> = listOf(
        // Public Sector Banks (12)
        IndianBankInfo("sbi", "State Bank of India", "SBI", "SBI", "Public Sector", 0xFF1A4E8A, 0xFF00A8E8, aliases = listOf("state bank", "sbi")),
        IndianBankInfo("pnb", "Punjab National Bank", "PNB", "PNB", "Public Sector", 0xFFA21C3C, 0xFFF5B400, aliases = listOf("punjab national", "pnb")),
        IndianBankInfo("bob", "Bank of Baroda", "BoB", "BoB", "Public Sector", 0xFFF26522, 0xFF1F3864, aliases = listOf("baroda", "bob")),
        IndianBankInfo("canara", "Canara Bank", "Canara", "CB", "Public Sector", 0xFF0091D5, 0xFFFFCB05, aliases = listOf("canara")),
        IndianBankInfo("union", "Union Bank of India", "Union Bank", "UBI", "Public Sector", 0xFFE31837, 0xFF004F9F, aliases = listOf("union bank", "ubi")),
        IndianBankInfo("boi", "Bank of India", "BOI", "BOI", "Public Sector", 0xFF005AA7, 0xFFF37021, aliases = listOf("bank of india", "boi")),
        IndianBankInfo("indian", "Indian Bank", "Indian Bank", "IB", "Public Sector", 0xFF004B8D, 0xFFF7941D, aliases = listOf("indian bank", "allahabad")),
        IndianBankInfo("central", "Central Bank of India", "Central Bank", "CBI", "Public Sector", 0xFF00529B, 0xFFED1C24, aliases = listOf("central bank", "cbi")),
        IndianBankInfo("iob", "Indian Overseas Bank", "IOB", "IOB", "Public Sector", 0xFF004A8F, 0xFF00A0DF, aliases = listOf("overseas", "iob")),
        IndianBankInfo("uco", "UCO Bank", "UCO", "UCO", "Public Sector", 0xFF006CB5, 0xFFFFD200, aliases = listOf("uco")),
        IndianBankInfo("bom", "Bank of Maharashtra", "BoM", "BoM", "Public Sector", 0xFF0072BC, 0xFF00AEEF, aliases = listOf("maharashtra", "bom", "mahabank")),
        IndianBankInfo("psb", "Punjab & Sind Bank", "P&S Bank", "PSB", "Public Sector", 0xFF006837, 0xFFF9B233, aliases = listOf("punjab sind", "psb")),

        // Private Sector Banks (18)
        IndianBankInfo("hdfc", "HDFC Bank", "HDFC", "HDFC", "Private", 0xFF004C8F, 0xFFED232A, aliases = listOf("hdfc")),
        IndianBankInfo("icici", "ICICI Bank", "ICICI", "ICICI", "Private", 0xFFB02A30, 0xFFF37E20, aliases = listOf("icici")),
        IndianBankInfo("axis", "Axis Bank", "Axis", "AXIS", "Private", 0xFF97144D, 0xFFED1164, aliases = listOf("axis")),
        IndianBankInfo("kotak", "Kotak Mahindra Bank", "Kotak", "KM", "Private", 0xFFED1C24, 0xFF003874, aliases = listOf("kotak", "811")),
        IndianBankInfo("indusind", "IndusInd Bank", "IndusInd", "IIB", "Private", 0xFF98272B, 0xFFD99A26, aliases = listOf("indusind", "indus")),
        IndianBankInfo("yes", "YES Bank", "YES Bank", "YES", "Private", 0xFF0057A8, 0xFFE31837, aliases = listOf("yes bank", "yes")),
        IndianBankInfo("idfc", "IDFC FIRST Bank", "IDFC FIRST", "IDFC", "Private", 0xFF9C1D26, 0xFFC69C6D, aliases = listOf("idfc", "first bank")),
        IndianBankInfo("idbi", "IDBI Bank", "IDBI", "IDBI", "Private", 0xFF007A33, 0xFFF47920, aliases = listOf("idbi")),
        IndianBankInfo("federal", "Federal Bank", "Federal", "FED", "Private", 0xFF004B8D, 0xFFFDB913, aliases = listOf("federal")),
        IndianBankInfo("rbl", "RBL Bank", "RBL", "RBL", "Private", 0xFF1E3A8A, 0xFFDC2626, aliases = listOf("rbl", "ratnakar")),
        IndianBankInfo("bandhan", "Bandhan Bank", "Bandhan", "BB", "Private", 0xFF0B4F9C, 0xFFE41E26, aliases = listOf("bandhan")),
        IndianBankInfo("sib", "South Indian Bank", "SIB", "SIB", "Private", 0xFFB22222, 0xFF1D4ED8, aliases = listOf("south indian", "sib")),
        IndianBankInfo("ktk", "Karnataka Bank", "Karnataka", "KBL", "Private", 0xFF5B21B6, 0xFF16A36A, aliases = listOf("karnataka", "kbl")),
        IndianBankInfo("kvb", "Karur Vysya Bank", "KVB", "KVB", "Private", 0xFF006A4E, 0xFFF7941D, aliases = listOf("karur", "kvb")),
        IndianBankInfo("cub", "City Union Bank", "City Union", "CUB", "Private", 0xFF7C2D12, 0xFF0369A1, aliases = listOf("city union", "cub")),
        IndianBankInfo("tmb", "Tamilnad Mercantile Bank", "TMB", "TMB", "Private", 0xFF1E40AF, 0xFFEA580C, aliases = listOf("tamilnad", "tmb")),
        IndianBankInfo("csb", "CSB Bank", "CSB", "CSB", "Private", 0xFF0F766E, 0xFFF59E0B, aliases = listOf("csb", "catholic syrian")),
        IndianBankInfo("dcb", "DCB Bank", "DCB", "DCB", "Private", 0xFF005A8C, 0xFF00A651, aliases = listOf("dcb")),
        IndianBankInfo("jk", "Jammu & Kashmir Bank", "J&K Bank", "J&K", "Private", 0xFF006B3F, 0xFF0072CE, aliases = listOf("jk bank", "jammu")),
        IndianBankInfo("hsbc", "HSBC India", "HSBC", "HSBC", "Foreign", 0xFFDB0011, 0xFF1F2937, aliases = listOf("hsbc")),
        IndianBankInfo("sc", "Standard Chartered India", "StanChart", "SC", "Foreign", 0xFF0072AA, 0xFF21A12B, aliases = listOf("standard chartered", "sc")),
        IndianBankInfo("citi", "Citibank India", "Citi", "CITI", "Foreign", 0xFF003B70, 0xFFD9261C, aliases = listOf("citi", "citibank")),
        IndianBankInfo("dbs", "DBS Bank India", "DBS", "DBS", "Foreign", 0xFFDC2626, 0xFF111827, aliases = listOf("dbs", "digibank")),

        // Small Finance & Payments Banks (9)
        IndianBankInfo("au", "AU Small Finance Bank", "AU Bank", "AU", "Small Finance", 0xFF5D2D88, 0xFFF37021, aliases = listOf("au bank", "au small")),
        IndianBankInfo("equitas", "Equitas Small Finance Bank", "Equitas", "EQ", "Small Finance", 0xFF004F9E, 0xFF00A651, aliases = listOf("equitas")),
        IndianBankInfo("ujjivan", "Ujjivan Small Finance Bank", "Ujjivan", "UJ", "Small Finance", 0xFF006847, 0xFFF26522, aliases = listOf("ujjivan")),
        IndianBankInfo("jana", "Jana Small Finance Bank", "Jana", "JANA", "Small Finance", 0xFF9E1B32, 0xFFFBB03B, aliases = listOf("jana")),
        IndianBankInfo("utkarsh", "Utkarsh Small Finance Bank", "Utkarsh", "USFB", "Small Finance", 0xFF4C1D95, 0xFFF97316, aliases = listOf("utkarsh")),
        IndianBankInfo("esaf", "ESAF Small Finance Bank", "ESAF", "ESAF", "Small Finance", 0xFF006B63, 0xFFF59E0B, aliases = listOf("esaf")),
        IndianBankInfo("ippb", "India Post Payments Bank", "IPPB", "IPPB", "Payments Bank", 0xFFB91C1C, 0xFFF59E0B, aliases = listOf("india post", "post office", "ippb")),
        IndianBankInfo("airtel", "Airtel Payments Bank", "Airtel PB", "AIR", "Payments Bank", 0xFFE40000, 0xFF1F2937, aliases = listOf("airtel")),
        IndianBankInfo("jio", "Jio Payments Bank", "Jio PB", "JIO", "Payments Bank", 0xFF0A2885, 0xFF00A651, aliases = listOf("jio")),
        IndianBankInfo("paytm_pb", "Paytm Payments Bank", "Paytm", "PYT", "Payments Bank", 0xFF002E6E, 0xFF00BAF2, aliases = listOf("paytm")),
        IndianBankInfo("fino", "Fino Payments Bank", "Fino", "FINO", "Payments Bank", 0xFF1D4ED8, 0xFFF97316, aliases = listOf("fino")),

        // Online Wallets / UPI & Cash
        IndianBankInfo("phonepe", "PhonePe Wallet", "PhonePe", "Pe", "Wallet / UPI", 0xFF5F259F, 0xFF9B51E0, AccountType.WALLET, listOf("phonepe", "upi")),
        IndianBankInfo("gpay", "Google Pay / UPI", "GPay", "GPay", "Wallet / UPI", 0xFF1A73E8, 0xFF34A853, AccountType.WALLET, listOf("gpay", "google pay", "upi")),
        IndianBankInfo("amazonpay", "Amazon Pay", "Amazon Pay", "APay", "Wallet / UPI", 0xFF232F3E, 0xFFFF9900, AccountType.WALLET, listOf("amazon", "apay")),
        IndianBankInfo("mobikwik", "MobiKwik Wallet", "MobiKwik", "MK", "Wallet / UPI", 0xFF00A4E4, 0xFF0F172A, AccountType.WALLET, listOf("mobikwik")),
        IndianBankInfo("cash", "Cash in Hand", "Cash", "₹", "Cash", 0xFF16A36A, 0xFF0D7A4E, AccountType.CASH, listOf("cash", "hand", "wallet cash"))
    )

    fun byCode(code: String?): IndianBankInfo? {
        if (code.isNullOrBlank()) return null
        return all.find { it.code.equals(code, ignoreCase = true) }
    }

    fun search(query: String, onlyCash: Boolean = false): List<IndianBankInfo> {
        val pool = if (onlyCash) {
            all.filter { it.defaultAccountType == AccountType.CASH }
        } else {
            all.filter { it.defaultAccountType != AccountType.CASH }
        }
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return pool
        return pool.filter { bank ->
            bank.name.lowercase().contains(needle) ||
                bank.shortName.lowercase().contains(needle) ||
                bank.code.lowercase().contains(needle) ||
                bank.category.lowercase().contains(needle) ||
                bank.aliases.any { it.contains(needle) }
        }
    }

    fun fallbackMonogram(accountName: String): String {
        val words = accountName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            words.isEmpty() -> "BK"
            words.size == 1 -> words[0].take(3).uppercase()
            else -> words.take(3).joinToString("") { it.first().uppercase() }
        }
    }
}
