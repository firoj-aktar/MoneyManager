package com.moneymanager.app.core.common

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.moneymanager.app.core.domain.CategoryBreakdownItem
import com.moneymanager.app.core.domain.PeriodSummary
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.Transaction
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets

/**
 * Generates real CSV and PDF financial reports directly into a user-chosen SAF OutputStream.
 * Never persists plaintext reports to cache or external storage.
 */
object CsvPdfExporter {

    fun exportTransactionsCsv(
        outputStream: OutputStream,
        transactions: List<Transaction>,
        categories: List<Category>,
        accounts: List<Account>,
        currency: CurrencyCode,
        dateFormat: DateFormatPreference
    ) {
        val catMap = categories.associateBy { it.categoryId }
        val accMap = accounts.associateBy { it.accountId }

        OutputStreamWriter(outputStream, StandardCharsets.UTF_8).use { writer ->
            // UTF-8 BOM for Excel compatibility
            writer.write("\uFEFF")
            writer.write("Date,Type,Category,Account,Destination Account,Payment Method,Amount (${currency.code}),Description,Tags,Notes\n")
            for (tx in transactions) {
                val date = DateTimeUtils.formatDate(tx.transactionDate, dateFormat)
                val catName = tx.categoryId?.let { catMap[it]?.name } ?: if (tx.transactionType.name == "TRANSFER") "Transfer" else "Uncategorized"
                val accName = accMap[tx.accountId]?.accountName ?: "Unknown"
                val destName = tx.destinationAccountId?.let { accMap[it]?.accountName } ?: ""
                val amtStr = MoneyFormatter.minorToEditableString(tx.amountMinorUnits).ifBlank { "0.00" }
                val row = listOf(
                    date,
                    tx.transactionType.label,
                    catName,
                    accName,
                    destName,
                    tx.paymentMethod.label,
                    amtStr,
                    tx.description,
                    tx.tags.joinToString("; "),
                    tx.notes.orEmpty()
                ).joinToString(",") { escapeCsv(it) }
                writer.write(row)
                writer.write("\n")
            }
            writer.flush()
        }
    }

    fun exportSummaryPdf(
        @Suppress("UNUSED_PARAMETER") context: Context,
        outputStream: OutputStream,
        reportTitle: String,
        periodLabel: String,
        summary: PeriodSummary,
        expenseBreakdown: List<CategoryBreakdownItem>,
        transactions: List<Transaction>,
        categories: List<Category>,
        accounts: List<Account>,
        currency: CurrencyCode,
        dateFormat: DateFormatPreference
    ) {
        val catMap = categories.associateBy { it.categoryId }
        val accMap = accounts.associateBy { it.accountId }

        val pdfDocument = PdfDocument()
        val pageWidth = 595 // A4 width in pt
        val pageHeight = 842 // A4 height in pt
        val margin = 40f

        val headerBgPaint = Paint().apply { color = 0xFF142B4A.toInt() }
        val tealPaint = Paint().apply { color = 0xFF16A6A1.toInt() }
        val whiteTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFDCE6F2.toInt()
            textSize = 11f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF142B4A.toInt()
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF172033.toInt()
            textSize = 10f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF788397.toInt()
            textSize = 9f
        }
        val incomePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF16A36A.toInt()
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val expensePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE05252.toInt()
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = 0xFFE2E8F0.toInt()
            strokeWidth = 1f
        }

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = pdfDocument.startPage(pageInfo)
        var canvas = page.canvas
        var y = 0f

        // Header banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 88f, headerBgPaint)
        canvas.drawRect(0f, 84f, pageWidth.toFloat(), 88f, tealPaint)
        canvas.drawText("Money Manager — $reportTitle", margin, 40f, whiteTitlePaint)
        canvas.drawText("Period: $periodLabel  |  Generated: ${DateTimeUtils.formatDate(DateTimeUtils.todayIso(), dateFormat)}", margin, 64f, whiteSubPaint)
        y = 118f

        // Summary box
        canvas.drawText("Financial Summary", margin, y, sectionPaint)
        y += 18f
        canvas.drawText("Total Income:", margin, y, bodyPaint)
        canvas.drawText(MoneyFormatter.format(summary.incomeMinorUnits, currency), margin + 120f, y, incomePaint)
        canvas.drawText("Total Expenses:", margin + 270f, y, bodyPaint)
        canvas.drawText(MoneyFormatter.format(summary.expenseMinorUnits, currency), margin + 380f, y, expensePaint)
        y += 18f
        canvas.drawText("Net Savings:", margin, y, bodyPaint)
        canvas.drawText(MoneyFormatter.format(summary.savingsMinorUnits, currency), margin + 120f, y, bodyPaint)
        canvas.drawText("Savings Rate:", margin + 270f, y, bodyPaint)
        canvas.drawText("${summary.savingsRatePercent.toPlainString()}%", margin + 380f, y, bodyPaint)
        y += 16f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 22f

        // Expense breakdown
        if (expenseBreakdown.isNotEmpty()) {
            canvas.drawText("Expense Breakdown by Category", margin, y, sectionPaint)
            y += 18f
            for (item in expenseBreakdown.take(10)) {
                canvas.drawText(item.categoryName.take(28), margin, y, bodyPaint)
                canvas.drawText("${item.percentage.toPlainString()}%", margin + 260f, y, mutedPaint)
                canvas.drawText(MoneyFormatter.format(item.totalMinorUnits, currency), margin + 360f, y, bodyPaint)
                y += 15f
            }
            y += 10f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 22f
        }

        // Transactions table
        canvas.drawText("Transactions (${transactions.size})", margin, y, sectionPaint)
        y += 18f
        canvas.drawText("Date", margin, y, mutedPaint)
        canvas.drawText("Category / Description", margin + 85f, y, mutedPaint)
        canvas.drawText("Account", margin + 305f, y, mutedPaint)
        canvas.drawText("Amount", margin + 430f, y, mutedPaint)
        y += 12f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 14f

        for (tx in transactions) {
            if (y > pageHeight - 50f) {
                pdfDocument.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = pdfDocument.startPage(pageInfo)
                canvas = page.canvas
                y = 48f
            }
            val dateStr = DateTimeUtils.formatDate(tx.transactionDate, dateFormat)
            val label = tx.description.ifBlank {
                tx.categoryId?.let { catMap[it]?.name } ?: tx.transactionType.label
            }.take(34)
            val accName = (accMap[tx.accountId]?.accountName ?: "—").take(18)
            val amtText = MoneyFormatter.format(tx.amountMinorUnits, currency)
            val amtPaint = when (tx.transactionType.name) {
                "INCOME" -> incomePaint
                "EXPENSE" -> expensePaint
                else -> bodyPaint
            }

            canvas.drawText(dateStr, margin, y, bodyPaint)
            canvas.drawText(label, margin + 85f, y, bodyPaint)
            canvas.drawText(accName, margin + 305f, y, mutedPaint)
            canvas.drawText(amtText, margin + 430f, y, amtPaint)
            y += 15f
        }

        pdfDocument.finishPage(page)
        outputStream.use { pdfDocument.writeTo(it) }
        pdfDocument.close()
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }
}
