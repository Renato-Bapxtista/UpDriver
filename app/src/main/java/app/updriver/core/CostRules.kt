package app.updriver.core

import app.updriver.data.Expense
import java.time.LocalDate

object CostRules {
    // Cada parcela vira um lançamento no mês do vencimento: o balanço de cada mês pesa só a parcela dele.
    fun installments(userId: Long, date: String, category: String, description: String, total: Double, n: Int): List<Expense> {
        val count = n.coerceIn(1, 60)
        if (count == 1) {
            return listOf(Expense(userId = userId, date = date, category = category, description = description, amount = total))
        }
        val first = LocalDate.parse(date)
        val per = Math.round(total / count * 100) / 100.0
        return (0 until count).map { i ->
            val amount = if (i == count - 1) Math.round((total - per * (count - 1)) * 100) / 100.0 else per
            Expense(
                userId = userId,
                date = first.plusMonths(i.toLong()).toString(),
                category = category,
                description = "$description (parcela ${i + 1}/$count)",
                amount = amount
            )
        }
    }
}