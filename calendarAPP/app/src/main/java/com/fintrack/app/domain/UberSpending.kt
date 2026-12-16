package com.fintrack.app.domain

import com.fintrack.app.data.model.TransactionEntity
import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class UberSpendingReport(
    /** Gasto de Uber en el mes en curso (hasta hoy). */
    val monthTotal: Double,
    val monthCount: Int,
    /** Gasto del mes / días transcurridos del mes. */
    val dailyAverage: Double,
    /** Gasto de Uber de la semana actual (lunes..hoy). */
    val weekTotal: Double,
    /** Promedio semanal de las últimas 4 semanas (28 días). */
    val weeklyAverage: Double,
    /** Promedio mensual de los últimos 3 meses calendario. */
    val monthlyAverage: Double,
    val lastChargeDate: LocalDate?
)

/**
 * Detección y análisis financiero de cargos de Uber (100% local, sin red):
 * identifica gastos de la categoría "Uber" o cuyo comercio/descripción
 * mencionan Uber (incluye "UBER *TRIP", "UBER EATS", "ubertrip") y resume
 * el gasto con promedio diario, semanal y mensual. Ingresos y fechas
 * futuras no cuentan.
 */
object UberSpending {

    private val uberRegex = Regex("""\buber(?:\b|trip|eats|bv)""")

    private fun String.normalized(): String =
        Normalizer.normalize(this.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")

    fun isUberCharge(tx: TransactionEntity): Boolean {
        if (tx.kind != TxKind.EXPENSE) return false
        if (tx.amount <= 0.0) return false
        val hay = "${tx.category} ${tx.merchant.orEmpty()} ${tx.description}".normalized()
        return uberRegex.containsMatchIn(hay)
    }

    fun analyze(
        transactions: List<TransactionEntity>,
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): UberSpendingReport {
        val currentMonth = YearMonth.from(today)
        val monthStart = currentMonth.atDay(1)
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val start28 = today.minusDays(27)
        val start3Months = currentMonth.minusMonths(2).atDay(1)

        var monthTotal = 0.0
        var monthCount = 0
        var weekTotal = 0.0
        var last28 = 0.0
        var last3Months = 0.0
        var lastCharge: LocalDate? = null

        transactions.forEach { tx ->
            if (!isUberCharge(tx)) return@forEach
            val date = tx.timestamp.toLocalDateIn(zone)
            if (date.isAfter(today)) return@forEach

            if (lastCharge == null || date.isAfter(lastCharge)) lastCharge = date
            if (!date.isBefore(monthStart)) {
                monthTotal += tx.amount
                monthCount += 1
            }
            if (!date.isBefore(weekStart)) weekTotal += tx.amount
            if (!date.isBefore(start28)) last28 += tx.amount
            if (!date.isBefore(start3Months)) last3Months += tx.amount
        }

        return UberSpendingReport(
            monthTotal = monthTotal,
            monthCount = monthCount,
            dailyAverage = monthTotal / today.dayOfMonth,
            weekTotal = weekTotal,
            weeklyAverage = last28 / 4.0,
            monthlyAverage = last3Months / 3.0,
            lastChargeDate = lastCharge
        )
    }
}
