package com.minimalist.launcher

import android.app.Activity
import android.app.Dialog
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class ExpensesActivity : Activity() {

    private lateinit var container: LinearLayout
    private lateinit var totalView: TextView
    private val dialogs = ArrayList<Dialog>()
    private var appliedUiFontId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_expenses)

        container = findViewById(R.id.expenseContainer)
        totalView = findViewById(R.id.totalExpense)
        findViewById<View>(R.id.backButton).setOnClickListener { finish() }
        buildRows()
        applyFont()
    }

    override fun onResume() {
        super.onResume()
        buildRows()
        applyFont()
    }

    override fun onDestroy() {
        for (dialog in dialogs.toList()) {
            dialog.setOnDismissListener(null)
            if (dialog.isShowing) dialog.dismiss()
        }
        dialogs.clear()
        super.onDestroy()
    }

    private fun applyFont() {
        val uiFontId = Prefs.uiFontId(this)
        if (uiFontId == appliedUiFontId) return
        appliedUiFontId = uiFontId
        UiUtil.applyTypeface(
            findViewById(android.R.id.content),
            UiUtil.loadTypeface(this, uiFontId)
        )
    }

    private fun buildRows() {
        container.removeAllViews()
        val expenses = ExpenseRepository.getExpenses(this)
        totalView.text = ExpenseRepository.formatCents(expenses.sumOf { it.amountCents })

        addSectionTitle(getString(R.string.monthly_expenses))
        if (expenses.isEmpty()) {
            addEmptyRow()
        } else {
            val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
            val calendar = Calendar.getInstance()
            val monthly = LinkedHashMap<String, Long>()
            for (expense in expenses) {
                calendar.timeInMillis = expense.timestamp
                val key = monthFormat.format(calendar.time)
                monthly[key] = (monthly[key] ?: 0L) + expense.amountCents
            }
            for ((month, amount) in monthly) {
                addRow(month, ExpenseRepository.formatCents(amount), null)
            }

            addSectionTitle(getString(R.string.expense_entries))
            val dateFormat = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault())
            for (expense in expenses) {
                addRow(
                    ExpenseRepository.formatCents(expense.amountCents),
                    dateFormat.format(Date(expense.timestamp)),
                    expense
                )
            }
        }
    }

    private fun addSectionTitle(title: String) {
        val view = TextView(this).apply {
            text = title
            setTextColor(0xB3FFFFFF.toInt())
            textSize = 13f
            setPadding(
                UiUtil.dp(this@ExpensesActivity, 24),
                UiUtil.dp(this@ExpensesActivity, 16),
                UiUtil.dp(this@ExpensesActivity, 24),
                UiUtil.dp(this@ExpensesActivity, 8)
            )
        }
        container.addView(view)
    }

    private fun addEmptyRow() {
        val view = TextView(this).apply {
            text = getString(R.string.no_expenses)
            setTextColor(0x99FFFFFF.toInt())
            textSize = 15f
            setPadding(
                UiUtil.dp(this@ExpensesActivity, 24),
                UiUtil.dp(this@ExpensesActivity, 10),
                UiUtil.dp(this@ExpensesActivity, 24),
                UiUtil.dp(this@ExpensesActivity, 10)
            )
        }
        container.addView(view)
    }

    private fun addRow(title: String, value: String, expense: Expense?) {
        val row = layoutInflater.inflate(R.layout.row_setting, container, false)
        row.findViewById<TextView>(R.id.settingTitle).text = title
        row.findViewById<TextView>(R.id.settingValue).text = value
        if (expense != null) {
            row.setOnClickListener { showEditDialog(expense) }
        }
        container.addView(row)
    }

    private fun showEditDialog(expense: Expense) {
        val dateFormat = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault())
        val dialog = ThemedDialogs.showInput(
            activity = this,
            title = getString(R.string.edit_expense),
            subtitle = dateFormat.format(Date(expense.timestamp)),
            hint = getString(R.string.expense_amount_hint),
            initialValue = ExpenseRepository.formatCentsForInput(expense.amountCents),
            positiveLabel = getString(R.string.save),
            negativeLabel = getString(R.string.cancel),
            neutralLabel = getString(R.string.delete),
            onSave = { value ->
                val cents = ExpenseRepository.parseAmountToCents(value)
                if (cents == null) {
                    Toast.makeText(this, R.string.expense_invalid, Toast.LENGTH_SHORT).show()
                } else {
                    ExpenseRepository.updateExpense(this, expense.copy(amountCents = cents))
                    buildRows()
                    applyFont()
                }
            },
            onNeutral = {
                ExpenseRepository.deleteExpense(this, expense.id)
                buildRows()
                applyFont()
            }
        )
        dialogs.add(dialog)
        dialog.setOnDismissListener { dialogs.remove(dialog) }
    }
}
