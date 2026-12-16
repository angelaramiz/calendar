package com.fintrack.app.domain

import com.fintrack.app.data.model.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class UberSpendingTest {

    private fun tx(
        date: LocalDate,
        amount: Double,
        description: String = "Compra",
        merchant: String? = null,
        category: String = "Transporte",
        type: String = "EXPENSE"
    ): TransactionEntity = TransactionEntity(
        amount = amount,
        type = type,
        category = category,
        description = description,
        merchant = merchant,
        timestamp = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    )

    @Test
    fun detecta_uber_en_descripcion_comercio_o_categoria() {
        listOf(
            tx(LocalDate.of(2026, 10, 1), 80.0, description = "Cargo BBVA UBER *TRIP"),
            tx(LocalDate.of(2026, 10, 1), 80.0, merchant = "Uber"),
            tx(LocalDate.of(2026, 10, 1), 80.0, description = "UBER EATS pedido"),
            tx(LocalDate.of(2026, 10, 1), 80.0, description = "ubertrip cargo"),
            tx(LocalDate.of(2026, 10, 1), 80.0, category = "Uber")
        ).forEach { assertTrue(UberSpending.isUberCharge(it)) }
    }

    @Test
    fun no_confunde_otras_palabras_ni_ingresos() {
        assertFalse(UberSpending.isUberCharge(tx(LocalDate.of(2026, 10, 1), 80.0, description = "Tuberia del baño")))
        assertFalse(UberSpending.isUberCharge(tx(LocalDate.of(2026, 10, 1), 80.0, description = "Supermercado")))
        assertFalse(UberSpending.isUberCharge(tx(LocalDate.of(2026, 10, 1), 80.0, description = "Uber reembolso", type = "INCOME")))
    }

    @Test
    fun promedios_diario_semanal_y_mensual() {
        val today = LocalDate.of(2026, 10, 15) // jueves
        val txs = listOf(
            // fuera de las ventanas
            tx(LocalDate.of(2026, 7, 31), 999.0, description = "UBER viejo"),
            tx(LocalDate.of(2026, 10, 2), 500.0, description = "Comida", category = "Comida"),
            // dentro del mes / 3 meses
            tx(LocalDate.of(2026, 8, 5), 80.0, description = "UBER *TRIP"),
            tx(LocalDate.of(2026, 9, 20), 40.0, description = "UBER EATS"),
            tx(LocalDate.of(2026, 10, 1), 100.0, description = "Cargo UBER TRIP"),
            tx(LocalDate.of(2026, 10, 14), 50.0, merchant = "Uber"),
            // futuro: no cuenta
            tx(LocalDate.of(2026, 10, 20), 70.0, description = "UBER futuro")
        )
        val r = UberSpending.analyze(txs, today, ZoneOffset.UTC)
        assertEquals(150.0, r.monthTotal, 0.0)
        assertEquals(2, r.monthCount)
        assertEquals(10.0, r.dailyAverage, 0.0) // 150 / 15 días
        assertEquals(50.0, r.weekTotal, 0.0) // lunes 12 a hoy: solo 14 oct
        assertEquals(47.5, r.weeklyAverage, 0.0) // (40+100+50) / 4
        assertEquals(90.0, r.monthlyAverage, 0.0) // (80+40+100+50) / 3
        assertEquals(LocalDate.of(2026, 10, 14), r.lastChargeDate)
    }

    @Test
    fun sin_cargos_uber_todo_en_cero() {
        val today = LocalDate.of(2026, 10, 15)
        val r = UberSpending.analyze(
            listOf(tx(LocalDate.of(2026, 10, 1), 200.0, description = "Comida", category = "Comida")),
            today,
            ZoneOffset.UTC
        )
        assertEquals(0.0, r.monthTotal, 0.0)
        assertEquals(0, r.monthCount)
        assertEquals(0.0, r.dailyAverage, 0.0)
        assertEquals(0.0, r.weekTotal, 0.0)
        assertEquals(0.0, r.weeklyAverage, 0.0)
        assertEquals(0.0, r.monthlyAverage, 0.0)
        assertNull(r.lastChargeDate)
    }

    @Test
    fun aviso_bancario_de_uber_se_parsea_y_detecta_como_transporte() {
        val parsed = NotificationParser.parse(
            "com.bbva.bbvacontigo",
            "BBVA",
            "Cargo de $85.50 en UBER *TRIP con tu tarjeta ****1234"
        )
        assertTrue(parsed is ParseResult.Accepted)
        val p = (parsed as ParseResult.Accepted).tx
        assertEquals("Transporte", p.category)
        val entity = TransactionEntity(
            amount = p.amount,
            type = p.type,
            category = p.category,
            description = p.description,
            merchant = p.merchant
        )
        assertTrue(UberSpending.isUberCharge(entity))
    }
}
