package com.moneymanager.app.core.model

/**
 * Offline catalog of Indian Public Sector, Private, Small Finance, Payments,
 * Co-operative, International/Foreign banks used by Indians, UPI wallets, and Cash.
 *
 * 100% offline: no network requests or copyrighted third-party raster assets bundled.
 */
data class IndianBankInfo(
    val code: String,
    val name: String,
    val shortName: String,
    val monogram: String,
    val category: String,
    val primaryColor: Long,
    val accentColor: Long,
    val defaultAccountType: AccountType = AccountType.SAVINGS,
    val aliases: List<String> = emptyList()
)

data class CashLogoOption(
    val iconKey: String,
    val label: String,
    val primaryColor: Long
)

object IndianBankCatalog {

    val cashLogoOptions: List<CashLogoOption> = listOf(
        CashLogoOption("payments", "Cash Notes", 0xFF16A36A),
        CashLogoOption("currency_rupee", "Rupee Coin", 0xFF0F766E),
        CashLogoOption("account_balance_wallet", "Cash Wallet", 0xFF142B4A),
        CashLogoOption("savings", "Money Pot", 0xFF3F7FE8),
        CashLogoOption("paid", "Money Badge", 0xFFE9A23B)
    )

    val bankPurposeTypes: List<AccountType> = listOf(
        AccountType.SALARY,
        AccountType.SAVINGS,
        AccountType.CURRENT,
        AccountType.BUSINESS,
        AccountType.JOINT,
        AccountType.FIXED_DEPOSIT,
        AccountType.RECURRING_DEPOSIT,
        AccountType.NRE_NRO,
        AccountType.CREDIT_CARD,
        AccountType.WALLET,
        AccountType.OTHER
    )

    val all: List<IndianBankInfo> = listOf(
        // Public Sector Banks (12)
        IndianBankInfo("sbi", "State Bank of India", "SBI", "SBI", "Public Sector", 0xFF1A4E8A, 0xFF00A8E8, aliases = listOf("state bank", "sbi")),
        IndianBankInfo("pnb", "Punjab National Bank", "PNB", "PNB", "Public Sector", 0xFFA21C3C, 0xFFF5B400, aliases = listOf("punjab national", "pnb")),
        IndianBankInfo("bob", "Bank of Baroda", "BoB", "BoB", "Public Sector", 0xFFF26522, 0xFF1F3864, aliases = listOf("baroda", "bob")),
        IndianBankInfo("canara", "Canara Bank", "Canara", "CB", "Public Sector", 0xFF0091D5, 0xFFFFCB05, aliases = listOf("canara", "syndicate")),
        IndianBankInfo("union", "Union Bank of India", "Union Bank", "UBI", "Public Sector", 0xFFE31837, 0xFF004F9F, aliases = listOf("union bank", "ubi", "andhra", "corporation")),
        IndianBankInfo("boi", "Bank of India", "BOI", "BOI", "Public Sector", 0xFF005AA7, 0xFFF37021, aliases = listOf("bank of india", "boi")),
        IndianBankInfo("indian", "Indian Bank", "Indian Bank", "IB", "Public Sector", 0xFF004B8D, 0xFFF7941D, aliases = listOf("indian bank", "allahabad")),
        IndianBankInfo("central", "Central Bank of India", "Central Bank", "CBI", "Public Sector", 0xFF00529B, 0xFFED1C24, aliases = listOf("central bank", "cbi")),
        IndianBankInfo("iob", "Indian Overseas Bank", "IOB", "IOB", "Public Sector", 0xFF004A8F, 0xFF00A0DF, aliases = listOf("overseas", "iob")),
        IndianBankInfo("uco", "UCO Bank", "UCO", "UCO", "Public Sector", 0xFF006CB5, 0xFFFFD200, aliases = listOf("uco")),
        IndianBankInfo("bom", "Bank of Maharashtra", "BoM", "BoM", "Public Sector", 0xFF0072BC, 0xFF00AEEF, aliases = listOf("maharashtra", "bom", "mahabank")),
        IndianBankInfo("psb", "Punjab & Sind Bank", "P&S Bank", "PSB", "Public Sector", 0xFF006837, 0xFFF9B233, aliases = listOf("punjab sind", "psb")),

        // Private Sector Banks (20)
        IndianBankInfo("hdfc", "HDFC Bank", "HDFC", "HDFC", "Private", 0xFF004C8F, 0xFFED232A, aliases = listOf("hdfc")),
        IndianBankInfo("icici", "ICICI Bank", "ICICI", "ICICI", "Private", 0xFFB02A30, 0xFFF37E20, aliases = listOf("icici")),
        IndianBankInfo("axis", "Axis Bank", "Axis", "AXIS", "Private", 0xFF97144D, 0xFFED1164, aliases = listOf("axis")),
        IndianBankInfo("kotak", "Kotak Mahindra Bank", "Kotak", "KM", "Private", 0xFFED1C24, 0xFF003874, aliases = listOf("kotak", "811")),
        IndianBankInfo("indusind", "IndusInd Bank", "IndusInd", "IIB", "Private", 0xFF98272B, 0xFFD99A26, aliases = listOf("indusind", "indus")),
        IndianBankInfo("yes", "YES Bank", "YES Bank", "YES", "Private", 0xFF0057A8, 0xFFE31837, aliases = listOf("yes bank", "yes")),
        IndianBankInfo("idfc", "IDFC FIRST Bank", "IDFC FIRST", "IDFC", "Private", 0xFF9C1D26, 0xFFC69C6D, aliases = listOf("idfc", "first bank")),
        IndianBankInfo("idbi", "IDBI Bank", "IDBI", "IDBI", "Private", 0xFF007A33, 0xFFF47920, aliases = listOf("idbi")),
        IndianBankInfo("federal", "Federal Bank", "Federal", "FED", "Private", 0xFF004B8D, 0xFFFDB913, aliases = listOf("federal", "fi", "jupiter")),
        IndianBankInfo("rbl", "RBL Bank", "RBL", "RBL", "Private", 0xFF1E3A8A, 0xFFDC2626, aliases = listOf("rbl", "ratnakar")),
        IndianBankInfo("bandhan", "Bandhan Bank", "Bandhan", "BB", "Private", 0xFF0B4F9C, 0xFFE41E26, aliases = listOf("bandhan")),
        IndianBankInfo("sib", "South Indian Bank", "SIB", "SIB", "Private", 0xFFB22222, 0xFF1D4ED8, aliases = listOf("south indian", "sib")),
        IndianBankInfo("ktk", "Karnataka Bank", "Karnataka", "KBL", "Private", 0xFF5B21B6, 0xFF16A36A, aliases = listOf("karnataka", "kbl")),
        IndianBankInfo("kvb", "Karur Vysya Bank", "KVB", "KVB", "Private", 0xFF006A4E, 0xFFF7941D, aliases = listOf("karur", "kvb")),
        IndianBankInfo("cub", "City Union Bank", "City Union", "CUB", "Private", 0xFF7C2D12, 0xFF0369A1, aliases = listOf("city union", "cub")),
        IndianBankInfo("tmb", "Tamilnad Mercantile Bank", "TMB", "TMB", "Private", 0xFF1E40AF, 0xFFEA580C, aliases = listOf("tamilnad", "tmb")),
        IndianBankInfo("csb", "CSB Bank", "CSB", "CSB", "Private", 0xFF0F766E, 0xFFF59E0B, aliases = listOf("csb", "catholic syrian")),
        IndianBankInfo("dcb", "DCB Bank", "DCB", "DCB", "Private", 0xFF005A8C, 0xFF00A651, aliases = listOf("dcb", "niyo")),
        IndianBankInfo("jk", "Jammu & Kashmir Bank", "J&K Bank", "J&K", "Private", 0xFF006B3F, 0xFF0072CE, aliases = listOf("jk bank", "jammu")),
        IndianBankInfo("dhanlaxmi", "Dhanlaxmi Bank", "Dhanlaxmi", "DLB", "Private", 0xFF581C87, 0xFF14B8A6, aliases = listOf("dhanlaxmi", "dlb")),

        // Small Finance & Payments Banks (15)
        IndianBankInfo("au", "AU Small Finance Bank", "AU Bank", "AU", "Small Finance", 0xFF5D2D88, 0xFFF37021, aliases = listOf("au bank", "au small")),
        IndianBankInfo("equitas", "Equitas Small Finance Bank", "Equitas", "EQ", "Small Finance", 0xFF004F9E, 0xFF00A651, aliases = listOf("equitas", "niyo")),
        IndianBankInfo("ujjivan", "Ujjivan Small Finance Bank", "Ujjivan", "UJ", "Small Finance", 0xFF006847, 0xFFF26522, aliases = listOf("ujjivan")),
        IndianBankInfo("jana", "Jana Small Finance Bank", "Jana", "JANA", "Small Finance", 0xFF9E1B32, 0xFFFBB03B, aliases = listOf("jana")),
        IndianBankInfo("utkarsh", "Utkarsh Small Finance Bank", "Utkarsh", "USFB", "Small Finance", 0xFF4C1D95, 0xFFF97316, aliases = listOf("utkarsh")),
        IndianBankInfo("esaf", "ESAF Small Finance Bank", "ESAF", "ESAF", "Small Finance", 0xFF006B63, 0xFFF59E0B, aliases = listOf("esaf")),
        IndianBankInfo("suryoday", "Suryoday Small Finance Bank", "Suryoday", "SSFB", "Small Finance", 0xFFD97706, 0xFF1E3A8A, aliases = listOf("suryoday")),
        IndianBankInfo("capital_sfb", "Capital Small Finance Bank", "Capital SFB", "CSFB", "Small Finance", 0xFF0E7490, 0xFFF59E0B, aliases = listOf("capital small")),
        IndianBankInfo("unity_sfb", "Unity Small Finance Bank", "Unity SFB", "USFB", "Small Finance", 0xFF1D4ED8, 0xFF10B981, aliases = listOf("unity")),
        IndianBankInfo("shivalik_sfb", "Shivalik Small Finance Bank", "Shivalik", "SHV", "Small Finance", 0xFF0F766E, 0xFFEA580C, aliases = listOf("shivalik")),
        IndianBankInfo("nesfb", "Slice / North East SFB", "Slice", "SL", "Small Finance", 0xFF6D28D9, 0xFFEC4899, aliases = listOf("slice", "north east", "nesfb")),
        IndianBankInfo("ippb", "India Post Payments Bank", "IPPB", "IPPB", "Payments Bank", 0xFFB91C1C, 0xFFF59E0B, aliases = listOf("india post", "post office", "ippb")),
        IndianBankInfo("airtel", "Airtel Payments Bank", "Airtel PB", "AIR", "Payments Bank", 0xFFE40000, 0xFF1F2937, aliases = listOf("airtel")),
        IndianBankInfo("jio", "Jio Payments Bank", "Jio PB", "JIO", "Payments Bank", 0xFF0A2885, 0xFF00A651, aliases = listOf("jio")),
        IndianBankInfo("paytm_pb", "Paytm Payments Bank", "Paytm", "PYT", "Payments Bank", 0xFF002E6E, 0xFF00BAF2, aliases = listOf("paytm")),
        IndianBankInfo("fino", "Fino Payments Bank", "Fino", "FINO", "Payments Bank", 0xFF1D4ED8, 0xFFF97316, aliases = listOf("fino")),
        IndianBankInfo("nsdl_pb", "NSDL Payments Bank", "NSDL PB", "NSDL", "Payments Bank", 0xFF334155, 0xFF0EA5E9, aliases = listOf("nsdl")),

        // Major Co-operative & Regional Banks (5)
        IndianBankInfo("saraswat", "Saraswat Co-op Bank", "Saraswat", "SCB", "Co-operative", 0xFF1E3A8A, 0xFFF59E0B, aliases = listOf("saraswat")),
        IndianBankInfo("cosmos", "Cosmos Co-op Bank", "Cosmos", "CCB", "Co-operative", 0xFF0E7490, 0xFF22C55E, aliases = listOf("cosmos")),
        IndianBankInfo("svc", "SVC Co-op Bank", "SVC", "SVC", "Co-operative", 0xFF9F1239, 0xFF3B82F6, aliases = listOf("svc", "shamrao")),
        IndianBankInfo("tjsb", "TJSB Sahakari Bank", "TJSB", "TJSB", "Co-operative", 0xFF14532D, 0xFFF97316, aliases = listOf("tjsb")),
        IndianBankInfo("abhyudaya", "Abhyudaya Co-op Bank", "Abhyudaya", "ACB", "Co-operative", 0xFF004C8F, 0xFF16A36A, aliases = listOf("abhyudaya")),

        // International / Foreign Banks Used by Indians & NRIs (12)
        IndianBankInfo("hsbc", "HSBC Bank", "HSBC", "HSBC", "International", 0xFFDB0011, 0xFF1F2937, aliases = listOf("hsbc")),
        IndianBankInfo("sc", "Standard Chartered Bank", "StanChart", "SC", "International", 0xFF0072AA, 0xFF21A12B, aliases = listOf("standard chartered", "sc")),
        IndianBankInfo("citi", "Citibank", "Citi", "CITI", "International", 0xFF003B70, 0xFFD9261C, aliases = listOf("citi", "citibank")),
        IndianBankInfo("dbs", "DBS Bank / digibank", "DBS", "DBS", "International", 0xFFDC2626, 0xFF111827, aliases = listOf("dbs", "digibank")),
        IndianBankInfo("deutsche", "Deutsche Bank", "Deutsche", "DB", "International", 0xFF0018A8, 0xFF60A5FA, aliases = listOf("deutsche")),
        IndianBankInfo("barclays", "Barclays Bank", "Barclays", "BAR", "International", 0xFF00AEEF, 0xFF00395D, aliases = listOf("barclays")),
        IndianBankInfo("jpmorgan", "JPMorgan Chase Bank", "Chase", "JPM", "International", 0xFF0F2C59, 0xFF38BDF8, aliases = listOf("jpmorgan", "chase")),
        IndianBankInfo("bofa", "Bank of America", "BofA", "BoA", "International", 0xFF012169, 0xFFE31837, aliases = listOf("bank of america", "bofa")),
        IndianBankInfo("enbd", "Emirates NBD", "ENBD", "ENBD", "International", 0xFF003366, 0xFFE31837, aliases = listOf("emirates", "enbd", "dubai")),
        IndianBankInfo("adcb", "ADCB Bank", "ADCB", "ADCB", "International", 0xFF991B1B, 0xFFF59E0B, aliases = listOf("adcb", "abu dhabi")),
        IndianBankInfo("fab", "First Abu Dhabi Bank", "FAB", "FAB", "International", 0xFF00205B, 0xFFDA291C, aliases = listOf("fab", "first abu dhabi")),
        IndianBankInfo("doha", "Doha Bank", "Doha Bank", "DOHA", "International", 0xFF1E3A8A, 0xFF0EA5E9, aliases = listOf("doha", "qatar")),

        // Neo-Banks, UPI & Digital Wallets (8)
        IndianBankInfo("fi", "Fi Money", "Fi", "Fi", "Digital / UPI", 0xFF0F766E, 0xFF2DD4BF, AccountType.WALLET, listOf("fi money", "epiFi")),
        IndianBankInfo("jupiter", "Jupiter Money", "Jupiter", "JUP", "Digital / UPI", 0xFFEA580C, 0xFFFB923C, AccountType.WALLET, listOf("jupiter")),
        IndianBankInfo("niyo", "Niyo Global", "Niyo", "NIYO", "Digital / UPI", 0xFF2563EB, 0xFF38BDF8, AccountType.WALLET, listOf("niyo")),
        IndianBankInfo("phonepe", "PhonePe Wallet", "PhonePe", "Pe", "Wallet / UPI", 0xFF5F259F, 0xFF9B51E0, AccountType.WALLET, listOf("phonepe", "upi")),
        IndianBankInfo("gpay", "Google Pay / UPI", "GPay", "GPay", "Wallet / UPI", 0xFF1A73E8, 0xFF34A853, AccountType.WALLET, listOf("gpay", "google pay", "upi")),
        IndianBankInfo("amazonpay", "Amazon Pay", "Amazon Pay", "APay", "Wallet / UPI", 0xFF232F3E, 0xFFFF9900, AccountType.WALLET, listOf("amazon", "apay")),
        IndianBankInfo("mobikwik", "MobiKwik Wallet", "MobiKwik", "MK", "Wallet / UPI", 0xFF00A4E4, 0xFF0F172A, AccountType.WALLET, listOf("mobikwik")),
        IndianBankInfo("freecharge", "Freecharge Wallet", "Freecharge", "FC", "Wallet / UPI", 0xFFEA580C, 0xFFF59E0B, AccountType.WALLET, listOf("freecharge")),
        IndianBankInfo("bajajpay", "Bajaj Pay", "Bajaj Pay", "BP", "Wallet / UPI", 0xFF005AA7, 0xFF38BDF8, AccountType.WALLET, listOf("bajaj", "finserv")),
        IndianBankInfo("cred", "CRED Money", "CRED", "CRED", "Wallet / UPI", 0xFF111827, 0xFF14B8A6, AccountType.WALLET, listOf("cred")),

        // Cash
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
