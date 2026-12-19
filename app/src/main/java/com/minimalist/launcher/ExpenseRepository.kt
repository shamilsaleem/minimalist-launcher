package com.minimalist.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

data class Expense(
    val id: Long,
    val amountCents: Long,
    val timestamp: Long
)

object ExpenseRepository {

    private const val KEY_EXPENSES = "expenses"

    fun getExpenses(context: Context): List<Expense> = synchronized(this) {
        load(context).sortedByDescending { it.timestamp }
    }

    fun totalCents(context: Context): Long = synchronized(this) {
        load(context).sumOf { it.amountCents }
    }

    fun addExpense(context: Context, amountCents: Long): Expense = synchronized(this) {
        val expenses = load(context)
        var id = System.currentTimeMillis()
        while (expenses.any { it.id == id }) id++
        val expense = Expense(id, amountCents, System.currentTimeMillis())
        expenses.add(expense)
        save(context, expenses)
        expense
    }

    fun updateExpense(context: Context, expense: Expense) = synchronized(this) {
        val expenses = load(context)
        val index = expenses.indexOfFirst { it.id == expense.id }
        if (index >= 0) {
            expenses[index] = expense
            save(context, expenses)
        }
    }

    fun deleteExpense(context: Context, id: Long) = synchronized(this) {
        val expenses = load(context)
        if (expenses.removeAll { it.id == id }) save(context, expenses)
    }

    fun parseAmountToCents(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            val value = BigDecimal(cleaned)
            if (value <= BigDecimal.ZERO) return null
            value.movePointRight(2)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun formatCents(cents: Long): String {
        val format = NumberFormat.getNumberInstance(Locale.getDefault())
        format.minimumFractionDigits = 2
        format.maximumFractionDigits = 2
        return format.format(cents / 100.0)
    }

    fun formatCentsForInput(cents: Long): String =
        BigDecimal.valueOf(cents, 2).stripTrailingZeros().toPlainString()

    private fun load(context: Context): MutableList<Expense> {
        val result = ArrayList<Expense>()
        val raw = Prefs.prefs(context).getString(KEY_EXPENSES, null) ?: return result
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val amount = item.optLong("amount", 0L)
                if (amount <= 0L) continue
                result.add(
                    Expense(
                        id = item.optLong("id", 0L),
                        amountCents = amount,
                        timestamp = item.optLong("timestamp", 0L)
                    )
                )
            }
        } catch (_: Exception) {
            result.clear()
        }
        return result
    }

    private fun save(context: Context, expenses: List<Expense>) {
        val array = JSONArray()
        for (expense in expenses) {
            array.put(
                JSONObject().apply {
                    put("id", expense.id)
                    put("amount", expense.amountCents)
                    put("timestamp", expense.timestamp)
                }
            )
        }
        Prefs.prefs(context).edit().putString(KEY_EXPENSES, array.toString()).apply()
    }
}
