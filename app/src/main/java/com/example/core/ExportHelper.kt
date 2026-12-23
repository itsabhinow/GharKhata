package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.Account
import com.example.data.FamilyMember
import com.example.data.GoalCategory
import com.example.data.Loan
import com.example.data.RecurringBill
import com.example.data.SavingsGoal
import com.example.data.Transaction
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportHelper {

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun exportCsv(context: Context, transactions: List<Transaction>, forExcel: Boolean = false) {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val name = if (forExcel) "GharKhata_Excel_$stamp.csv" else "GharKhata_Report_$stamp.csv"
        val file = File(exportsDir(context), name)
        val sb = StringBuilder()
        // UTF-8 BOM makes Excel display Hindi & ₹ properly
        if (forExcel) sb.append('\uFEFF')
        sb.appendLine("Date,Title,Type,Category,Subcategory,Amount (INR),Account,To Account,Family Member,Payment Method,Party,Notes")
        transactions.sortedByDescending { it.txDateMillis }.forEach { tx ->
            sb.appendLine(
                listOf(
                    Formatters.dateMedium(tx.txDateMillis),
                    tx.title,
                    tx.type,
                    tx.categoryName,
                    tx.subcategory,
                    tx.amount.toString(),
                    tx.accountName,
                    tx.toAccountName,
                    tx.memberName,
                    tx.paymentMethod,
                    tx.partyName,
                    tx.notes,
                ).joinToString(",") { csvEscape(it) }
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        shareFile(context, file, "text/csv", if (forExcel) "Share Excel Sheet" else "Share CSV Report")
    }

    fun exportPdfReport(
        context: Context,
        periodLabel: String,
        income: Double,
        expense: Double,
        savings: Double,
        netWorth: Double,
        transactions: List<Transaction>,
    ) {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val file = File(exportsDir(context), "GharKhata_Summary_$stamp.pdf")
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val headerPaint = Paint().apply { color = Color.parseColor("#0A1E3D"); style = Paint.Style.FILL }
        canvas.drawRect(0f, 0f, 595f, 96f, headerPaint)

        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 24f
            isFakeBoldText = true
            isAntiAlias = true
        }
        canvas.drawText("GharKhata Family Financial Report", 32f, 48f, titlePaint)
        val subPaint = Paint().apply { color = Color.parseColor("#A7F3D0"); textSize = 12f; isAntiAlias = true }
        canvas.drawText("$periodLabel  •  Generated ${Formatters.dateMedium(System.currentTimeMillis())}", 32f, 72f, subPaint)

        val labelPaint = Paint().apply { color = Color.parseColor("#475569"); textSize = 11f; isAntiAlias = true }
        val valuePaint = Paint().apply { color = Color.parseColor("#0A1E3D"); textSize = 16f; isFakeBoldText = true; isAntiAlias = true }
        val greenPaint = Paint().apply { color = Color.parseColor("#047857"); textSize = 16f; isFakeBoldText = true; isAntiAlias = true }
        val redPaint = Paint().apply { color = Color.parseColor("#DC2626"); textSize = 16f; isFakeBoldText = true; isAntiAlias = true }

        val boxPaint = Paint().apply { color = Color.parseColor("#F4F6FA"); style = Paint.Style.FILL }
        canvas.drawRoundRect(32f, 116f, 563f, 188f, 12f, 12f, boxPaint)
        canvas.drawText("Total Income", 48f, 140f, labelPaint)
        canvas.drawText(Formatters.inr(income), 48f, 165f, greenPaint)
        canvas.drawText("Total Expenses", 180f, 140f, labelPaint)
        canvas.drawText(Formatters.inr(expense), 180f, 165f, redPaint)
        canvas.drawText("Net Savings", 320f, 140f, labelPaint)
        canvas.drawText(Formatters.inr(savings), 320f, 165f, valuePaint)
        canvas.drawText("Net Worth", 450f, 140f, labelPaint)
        canvas.drawText(Formatters.inr(netWorth), 450f, 165f, valuePaint)

        val rowTitlePaint = Paint().apply { color = Color.parseColor("#0E1B2E"); textSize = 11f; isFakeBoldText = true; isAntiAlias = true }
        val rowTextPaint = Paint().apply { color = Color.parseColor("#334155"); textSize = 10f; isAntiAlias = true }
        val linePaint = Paint().apply { color = Color.parseColor("#E2E8F0"); strokeWidth = 1f }

        var y = 224f
        canvas.drawText("Date", 32f, y, rowTitlePaint)
        canvas.drawText("Title", 104f, y, rowTitlePaint)
        canvas.drawText("Category", 268f, y, rowTitlePaint)
        canvas.drawText("Member", 390f, y, rowTitlePaint)
        canvas.drawText("Amount", 495f, y, rowTitlePaint)
        y += 8f
        canvas.drawLine(32f, y, 563f, y, linePaint)
        y += 18f

        transactions.sortedByDescending { it.txDateMillis }.take(28).forEach { tx ->
            if (y > 800f) return@forEach
            canvas.drawText(Formatters.dateShort(tx.txDateMillis), 32f, y, rowTextPaint)
            canvas.drawText(tx.title.take(24), 104f, y, rowTextPaint)
            canvas.drawText(tx.categoryName.take(18), 268f, y, rowTextPaint)
            canvas.drawText(tx.memberName.take(14), 390f, y, rowTextPaint)
            val amtPaint = Paint(rowTextPaint).apply {
                isFakeBoldText = true
                color = when (tx.type) {
                    "INCOME" -> Color.parseColor("#047857")
                    "EXPENSE" -> Color.parseColor("#DC2626")
                    else -> Color.parseColor("#1E40AF")
                }
            }
            val prefix = when (tx.type) {
                "INCOME" -> "+"
                "EXPENSE" -> "-"
                else -> "⇄ "
            }
            canvas.drawText("$prefix${Formatters.inr(tx.amount)}", 485f, y, amtPaint)
            y += 20f
        }

        doc.finishPage(page)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        shareFile(context, file, "application/pdf", "Share PDF Report")
    }

    fun exportJsonBackup(
        context: Context,
        accounts: List<Account>,
        members: List<FamilyMember>,
        transactions: List<Transaction>,
        loans: List<Loan>,
        bills: List<RecurringBill>,
        goals: List<SavingsGoal>,
    ) {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val file = File(exportsDir(context), "GharKhata_Backup_$stamp.json")
        val root = JSONObject().apply {
            put("app", "GharKhata")
            put("exportedAt", System.currentTimeMillis())
            put("accounts", JSONArray(accounts.map { JSONObject().put("name", it.name).put("type", it.accountType).put("openingBalance", it.openingBalance) }))
            put("members", JSONArray(members.map { JSONObject().put("name", it.name).put("relationship", it.relationship).put("role", it.role).put("monthlyIncome", it.monthlyIncome) }))
            put("transactions", JSONArray(transactions.map {
                JSONObject().put("title", it.title).put("amount", it.amount).put("type", it.type)
                    .put("category", it.categoryName).put("account", it.accountName).put("member", it.memberName)
                    .put("dateMillis", it.txDateMillis).put("notes", it.notes)
            }))
            put("loans", JSONArray(loans.map {
                JSONObject().put("partyName", it.partyName).put("direction", it.direction)
                    .put("principal", it.principalAmount).put("paid", it.paidAmount).put("status", it.status)
            }))
            put("bills", JSONArray(bills.map {
                JSONObject().put("title", it.title).put("amount", it.amount).put("frequency", it.frequency).put("paid", it.paidCurrentCycle)
            }))
            put("goals", JSONArray(goals.map {
                JSONObject().put("title", it.title).put("target", it.targetAmount).put("saved", it.savedAmount).put("category", safeEnum(it.category, GoalCategory.GENERAL).name)
            }))
        }
        file.writeText(root.toString(2), Charsets.UTF_8)
        shareFile(context, file, "application/json", "Save JSON Backup")
    }

    private inline fun <reified T : Enum<T>> safeEnum(raw: String, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == raw } ?: fallback
}
