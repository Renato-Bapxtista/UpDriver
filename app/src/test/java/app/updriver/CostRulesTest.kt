package app.updriver

import app.updriver.core.CostRules
import org.junit.Assert.assertEquals
import org.junit.Test

class CostRulesTest {
    @Test
    fun installmentsSpreadMonthlyWithRemainderOnLast() {
        val list = CostRules.installments(1, "2026-12-10", "manutencao", "Retífica", 1000.0, 3)
        assertEquals(3, list.size)
        assertEquals(listOf("2026-12-10", "2027-01-10", "2027-02-10"), list.map { it.date })
        assertEquals(listOf(333.33, 333.33, 333.34), list.map { it.amount })
        assertEquals(1000.0, list.sumOf { it.amount }, 1e-9)
        assertEquals("Retífica (parcela 1/3)", list[0].description)
        assertEquals("Retífica (parcela 3/3)", list[2].description)
    }

    @Test
    fun installmentsSingleKeepsPlainDescription() {
        val list = CostRules.installments(1, "2026-12-10", "outros", "Lavagem", 30.0, 1)
        assertEquals(1, list.size)
        assertEquals("Lavagem", list[0].description)
        assertEquals(30.0, list[0].amount, 1e-9)
    }

    @Test
    fun installmentsClampMonthEnd() {
        val list = CostRules.installments(1, "2026-01-31", "manutencao", "Pneus", 400.0, 2)
        assertEquals(listOf("2026-01-31", "2026-02-28"), list.map { it.date })
    }

    @Test
    fun installmentsExactDivision() {
        val list = CostRules.installments(1, "2026-12-10", "manutencao", "Revisão", 600.0, 6)
        assertEquals(6, list.size)
        assertEquals(List(6) { 100.0 }, list.map { it.amount })
    }
}