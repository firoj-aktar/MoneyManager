package com.moneymanager.app.feature.help

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppSearchField
import com.moneymanager.app.core.designsystem.EmptyStateView
import com.moneymanager.app.core.designsystem.PremiumCard

data class HelpGuideTopic(
    val id: String,
    val title: String,
    val summary: String,
    val icon: ImageVector,
    val accent: Color,
    val howToUse: List<String>,
    val bestCases: List<String>,
    val keywords: String
)

object HelpGuideCatalog {
    val topics: List<HelpGuideTopic> = listOf(
        HelpGuideTopic(
            id = "dashboard",
            title = "Home Dashboard & Balance",
            summary = "Your live money summary across all included bank accounts, wallets, and cash.",
            icon = Icons.Rounded.Dashboard,
            accent = Color(0xFF6D28D9),
            howToUse = listOf(
                "Tap the eye icon next to Total Available Balance to hide or show both the total and the Banks/Cash summary.",
                "Use the 4 purple circles to quickly add Income, Expense, Transfer, or open Check Balance.",
                "Swipe through My Banks & Cash cards to add money, transfer, edit, or hide any bank individually.",
                "Switch time filters (Today, Week, Month, Year, Custom) to update charts and summaries."
            ),
            bestCases = listOf(
                "Quick daily check of how much money you really have.",
                "Comparing this month's income and spending with last month."
            ),
            keywords = "home dashboard total balance eye privacy banks cash chart"
        ),
        HelpGuideTopic(
            id = "global_search",
            title = "Global Search",
            summary = "Search anything across the entire app from one single box in the bottom bar.",
            icon = Icons.Rounded.Search,
            accent = Color(0xFF2563EB),
            howToUse = listOf(
                "Tap Search in the bottom bar and type any word, name, phone number, or bank.",
                "Filter results by Banks, Transactions, Lend & Borrow, Collections, Categories, Budgets, Goals, Alerts, or Help.",
                "Tap any result to jump straight to that item or edit it immediately."
            ),
            bestCases = listOf(
                "Finding a payment to a person or shop from months ago.",
                "Checking which bank account holds a transaction or loan."
            ),
            keywords = "search global find lookup filter transaction bank loan collection category"
        ),
        HelpGuideTopic(
            id = "transactions",
            title = "Income, Expense & Transfer",
            summary = "Fast popup with a built-in calculator, previous entry reuse, and smart filters.",
            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
            accent = Color(0xFF0D9488),
            howToUse = listOf(
                "Tap the center + button from any screen to open the Add popup.",
                "Pick Income, Expense, Transfer, Lend, or Borrow right at the top.",
                "Use +, −, ×, ÷, = inside the keypad to calculate amounts before saving.",
                "Tap a Quick Fill suggestion to reuse a previous entry and edit any field.",
                "In History, tap the eye icon to hide/show all amounts and the filter sliders for 2-step filtering."
            ),
            bestCases = listOf(
                "Splitting grocery bills with the calculator (e.g. 240+180+95=).",
                "Moving money from Bank to Cash (Transfer never inflates income or expense)."
            ),
            keywords = "transaction income expense transfer calculator keypad history filter suggestion refund"
        ),
        HelpGuideTopic(
            id = "accounts",
            title = "Banks, Wallets, Credit Cards & Cash",
            summary = "Manage multiple Indian & global banks, credit cards, wallets, and cash with live balances.",
            icon = Icons.Rounded.AccountBalance,
            accent = Color(0xFF1D4ED8),
            howToUse = listOf(
                "Tap Check Balance and press + to add a Bank/Online account or Cash wallet.",
                "Pick from 70+ banks with logos or check 'custom name manually' for any unlisted bank.",
                "Turn off 'Include in Total' if you want to track a bank separately without adding it to Total Balance.",
                "Turn on Auto Monthly Deposit to add fixed salary/allowance on a chosen day (1–28).",
                "Use the Active switch to deactivate old accounts without losing past history."
            ),
            bestCases = listOf(
                "Keeping an emergency FD or family bank account excluded from daily spendable total.",
                "Tracking both an Axis Bank savings account and an Axis Credit Card clearly."
            ),
            keywords = "bank account cash wallet credit card logo auto deposit exclude total active delete"
        ),
        HelpGuideTopic(
            id = "friends",
            title = "Lent & Borrow (People)",
            summary = "Track money given to or taken from anyone with partial repayments and SMS reminders.",
            icon = Icons.Rounded.Groups,
            accent = Color(0xFFD97706),
            howToUse = listOf(
                "Add Lent or Borrow directly from the center + popup OR from the Lent & Borrow screen.",
                "Pick a contact from your phonebook or type the name manually (phone number is optional).",
                "Record partial payments (25%, 50%, 75%, 100%, or exact amount) as money is repaid.",
                "Enable Auto-SMS reminders with 1x–6x chosen clock times on the due date.",
                "Tap any Lent/Borrow principal row in History or Home to edit it directly in the popup."
            ),
            bestCases = listOf(
                "Lending ₹5,000 to a friend and tracking ₹2,000 paid + ₹3,000 pending.",
                "Sending polite SIM SMS reminders with bold preview before sending."
            ),
            keywords = "lent lend borrow friend people loan contact sms partial repayment settle"
        ),
        HelpGuideTopic(
            id = "collections",
            title = "Group Collections (Mess / School / Tuition)",
            summary = "Collect recurring fees from multiple members with Excel/CSV import and bulk SMS.",
            icon = Icons.Rounded.Restaurant,
            accent = Color(0xFFE11D48),
            howToUse = listOf(
                "Create one or more groups (Mess, School, Tuition, Hostel, Society, Gym, or custom).",
                "Add custom fields dynamically for each group (e.g. Room No, Class, Roll No, Flat No).",
                "Download the demo Excel/CSV template, fill members, and import all members in one tap.",
                "Check the Paid box when someone pays — it updates your chosen bank/cash account automatically.",
                "Send bulk reminder SMS to unpaid members or editable thank-you SMS when paid."
            ),
            bestCases = listOf(
                "Managing monthly mess bills for 15+ members.",
                "Tracking tuition or school fees with student class/roll details."
            ),
            keywords = "group collection mess school tuition hostel excel csv import bulk sms member paid"
        ),
        HelpGuideTopic(
            id = "budgets",
            title = "Monthly Budgets",
            summary = "Control monthly spending with overall and category limits plus automatic alerts.",
            icon = Icons.Rounded.PieChart,
            accent = Color(0xFF7C3AED),
            howToUse = listOf(
                "Open Budgets from the left side menu or Global Search.",
                "Create a budget for the month with a total spending limit and per-category limits.",
                "Color-coded progress bars warn you at 75%, alert at 90%, and highlight exceeded limits at 100%."
            ),
            bestCases = listOf(
                "Keeping Food, Shopping, and Travel spending inside a fixed monthly plan."
            ),
            keywords = "budget monthly limit spending warning 75 90 exceeded category"
        ),
        HelpGuideTopic(
            id = "goals",
            title = "Savings Goals",
            summary = "Track progress toward big purchases or emergency funds without double-counting.",
            icon = Icons.Rounded.Savings,
            accent = Color(0xFF059669),
            howToUse = listOf(
                "Open Savings Goals from the Home grid or left menu.",
                "Create a goal (Emergency Fund, Bike, Vacation, House, etc.) with target amount and date.",
                "Add or remove contributions anytime — your bank balance is never distorted."
            ),
            bestCases = listOf(
                "Watching how close you are to your Emergency Fund target."
            ),
            keywords = "savings goal target contribution emergency fund vacation bike car"
        ),
        HelpGuideTopic(
            id = "recurring",
            title = "Recurring Rules",
            summary = "Schedule repeating bills, rent, salary, or EMIs without accidental duplicates.",
            icon = Icons.Rounded.EventRepeat,
            accent = Color(0xFFEA580C),
            howToUse = listOf(
                "Add a rule with Daily, Weekly, Monthly, Yearly, or Custom interval.",
                "When due, review it on Home and tap Record Now or Skip (never silently duplicated)."
            ),
            bestCases = listOf(
                "Monthly rent, electricity bill, mobile recharge, internet, EMI, or salary."
            ),
            keywords = "recurring rent emi salary bill repeat schedule auto"
        ),
        HelpGuideTopic(
            id = "reminders",
            title = "Alerts & Daily Expense Reminder",
            summary = "Offline phone notifications for upcoming bills, loans, and daily tracking habits.",
            icon = Icons.Rounded.NotificationsActive,
            accent = Color(0xFF0284C7),
            howToUse = listOf(
                "Tap Alerts in the bottom bar to add future reminders with multiple clock times per day.",
                "Check 'Set Notification Reminder' inside the Add Transaction popup for quick bill alerts.",
                "Turn on Daily Expense Reminder in Settings to remind yourself to log expenses every day."
            ),
            bestCases = listOf(
                "Never missing a loan EMI, credit card due date, or friend repayment date."
            ),
            keywords = "alert reminder notification daily clock time emi bill"
        ),
        HelpGuideTopic(
            id = "categories",
            title = "Categories",
            summary = "Customize income and expense categories with icons, colors, and safe deletion.",
            icon = Icons.Rounded.Category,
            accent = Color(0xFF4F46E5),
            howToUse = listOf(
                "Open Manage Categories from Home or the left menu.",
                "Add custom categories with your chosen color and icon, or edit existing ones.",
                "Categories linked to existing transactions cannot be deleted accidentally."
            ),
            bestCases = listOf(
                "Adding a custom 'Pet Care' or 'Side Business' category."
            ),
            keywords = "category custom icon color income expense edit delete"
        ),
        HelpGuideTopic(
            id = "reports",
            title = "Reports & Export (CSV / PDF)",
            summary = "Analyze cash flow across Monthly, Yearly, Category, Account, Payment Method, and Custom reports.",
            icon = Icons.Rounded.Analytics,
            accent = Color(0xFF9333EA),
            howToUse = listOf(
                "Open Reports from Home, History Spend Insights, or the left menu.",
                "Switch report tabs and pick month, year, or custom date range filters.",
                "Export clean CSV or PDF reports directly to your phone offline."
            ),
            bestCases = listOf(
                "Reviewing annual savings or sharing a yearly expense summary as PDF."
            ),
            keywords = "report analytics chart monthly yearly csv pdf export payment method"
        ),
        HelpGuideTopic(
            id = "backup",
            title = "Backup & Restore (Single Lifetime File)",
            summary = "Automatic encrypted backup in Phone Storage/MoneyManagerBackUps/MoneyManager_Backup.mmbak.",
            icon = Icons.Rounded.Backup,
            accent = Color(0xFF16A36A),
            howToUse = listOf(
                "Allow MoneyManagerBackUps access once so the app saves automatically after every change.",
                "Only one file (MoneyManager_Backup.mmbak) is ever kept inside that folder so you are never confused.",
                "After reinstalling, Sign In checks that folder automatically and restores matching accounts silently.",
                "Use Password, Folder, Backup Now, Find Backup, or Browse inside Backup & Storage anytime."
            ),
            bestCases = listOf(
                "Switching to a new phone or reinstalling without losing any financial records."
            ),
            keywords = "backup restore mmbak MoneyManagerBackUps reinstall password single file"
        ),
        HelpGuideTopic(
            id = "security",
            title = "Security, Profile Photo & Privacy",
            summary = "100% offline encryption, isolated accounts, 4-digit PIN, biometric unlock, and profile editing.",
            icon = Icons.Rounded.Security,
            accent = Color(0xFF0F766E),
            howToUse = listOf(
                "Tap your profile avatar in the top-right header anytime to edit your name, phone, or profile photo.",
                "Open Settings to turn on 4-digit Quick PIN, Biometric Unlock, Lock Vault Now, or Theme mode.",
                "Use Forgot Password on the Sign In screen to recover from your backup file without losing data.",
                "No data ever leaves your phone and no internet permission is used."
            ),
            bestCases = listOf(
                "Protecting family/personal finances on a shared phone."
            ),
            keywords = "security privacy pin biometric lock profile photo avatar password forgot offline aes"
        ),
        HelpGuideTopic(
            id = "theme_language",
            title = "Theme, Language & Text Size",
            summary = "Light, Dark, or Auto theme, English/Hindi/Bengali UI, currency, and date preferences.",
            icon = Icons.Rounded.Palette,
            accent = Color(0xFFEC4899),
            howToUse = listOf(
                "Open Settings → Preferences to switch Theme (Light / Dark / System).",
                "Choose English, Hindi, or Bengali; you can type Bengali or Hindi in any field anytime.",
                "Text automatically follows your phone's Display Text Size settings.",
                "Long message/notes fields have a bottom drag bar — drag up or down to resize them."
            ),
            bestCases = listOf(
                "Comfortable night reading in Dark mode or larger text for accessibility."
            ),
            keywords = "theme dark light auto language hindi bengali currency date text size textarea resize"
        )
    )
}

@Composable
fun HelpGuideScreen(
    onOpenGlobalSearch: () -> Unit = {}
) {
    var query by remember { mutableStateOf("") }
    val filteredTopics = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) HelpGuideCatalog.topics
        else HelpGuideCatalog.topics.filter { topic ->
            topic.title.lowercase().contains(q) ||
                topic.summary.lowercase().contains(q) ||
                topic.keywords.lowercase().contains(q) ||
                topic.howToUse.any { it.lowercase().contains(q) } ||
                topic.bestCases.any { it.lowercase().contains(q) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header search banner
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(AppColors.HeaderGradient))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "App Guide & Features",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = "Point-by-point help for every feature, shortcut & use case.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f)
            )
            AppSearchField(
                value = query,
                onValueChange = { query = it },
                placeholderText = "Search any feature (e.g. SMS, Excel, Backup)..."
            )
        }

        if (filteredTopics.isEmpty()) {
            EmptyStateView(
                title = "No Matching Help Topics",
                subtitle = "Try another keyword like 'backup', 'bank', 'SMS', 'calculator', or 'budget'.",
                actionLabel = "Search All Data",
                onAction = onOpenGlobalSearch
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filteredTopics, key = { it.id }) { topic ->
                    HelpTopicCard(topic)
                }
            }
        }
    }
}

@Composable
private fun HelpTopicCard(topic: HelpGuideTopic) {
    PremiumCard(contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(topic.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = topic.icon,
                        contentDescription = null,
                        tint = topic.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = topic.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = topic.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = topic.accent.copy(alpha = 0.06f),
                border = BorderStroke(0.8.dp, topic.accent.copy(alpha = 0.22f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "How to Use",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = topic.accent
                    )
                    topic.howToUse.forEach { step ->
                        Text(
                            text = "• $step",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "When to Use",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                topic.bestCases.forEach { useCase ->
                    Text(
                        text = "✓ $useCase",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(1.dp))
        }
    }
}
