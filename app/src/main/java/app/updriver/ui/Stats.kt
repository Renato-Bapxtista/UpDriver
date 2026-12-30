package app.updriver.ui
import app.updriver.data.Expense
import app.updriver.data.Shift
import app.updriver.ui.components.Slice
import app.updriver.ui.theme.CATEGORIES
import app.updriver.ui.theme.catColor
import java.time.LocalDate

object Stats {
    fun ended(shifts: List<Shift>): List<Shift> = shifts.filter { !it.isActive }

    fun today(shifts: List<Shift>): List<Shift> =
        ended(shifts).filter { it.date == LocalDate.now().toString() }

    fun lastDays(shifts: List<Shift>, days: Int): List<Shift> {
        val from = LocalDate.now().minusDays((days - 1).toLong()).toString()
        return ended(shifts).filter { it.date >= from }
    }

    fun monthExpenses(expenses: List<Expense>, offset: Int): List<Expense> {
        val key = Fmt.monthKey(offset)
        return expenses.filter { it.date.startsWith(key) }
    }

    // todayLabel vem da tela (strings.xml): Stats não tem Context.
    fun series(todayLabel: String, shifts: List<Shift>, days: Int, selector: (Shift) -> Double): Pair<List<Double>, List<String>> {
        val today = LocalDate.now()
        val values = ArrayList<Double>()
        val labels = ArrayList<String>()
        for (i in days - 1 downTo 0) {
            val d = today.minusDays(i.toLong())
            values.add(ended(shifts).filter { it.date == d.toString() }.sumOf(selector))
            labels.add(if (i == 0) todayLabel else d.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM")))
        }
        return values to labels
    }

    fun slices(expenses: List<Expense>): List<Slice> =
        CATEGORIES.mapNotNull { c ->
            val total = expenses.filter { it.category == c }.sumOf { it.amount }
            if (total > 0) Slice(c, total, catColor(c)) else null
        }.sortedByDescending { it.value }
}