package com.fintrack.app.ui.budget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fintrack.app.data.model.TransactionEntity
import com.fintrack.app.domain.UberSpending
import java.time.LocalDate
import java.time.ZoneId

private fun money(value: Double): String =
    "$" + "%,.2f".format(value).replace(',', '_').replace('.', ',').replace('_', '.')

/**
 * Detección y análisis de cargos de Uber: promedio diario del mes, gasto de
 * la semana y promedio semanal (4 semanas), gasto del mes y promedio mensual
 * (3 meses). Solo lectura local sobre las transacciones ya cargadas.
 */
@Composable
fun UberSpendingSection(
    transactions: List<TransactionEntity>,
    modifier: Modifier = Modifier
) {
    val zone = remember { ZoneId.systemDefault() }
    val report = remember(transactions) {
        UberSpending.analyze(transactions, LocalDate.now(zone), zone)
    }
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val lastCharge = report.lastChargeDate
            if (lastCharge == null) {
                Text(
                    "Aún no detecto cargos de Uber. Se detectan cuando la nota, " +
                        "el comercio o la categoría dicen \"Uber\" (ej. UBER *TRIP).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                MetricRow(
                    label = "Promedio diario",
                    value = money(report.dailyAverage),
                    detail = "Este mes: ${money(report.monthTotal)} · ${report.monthCount} " +
                        if (report.monthCount == 1) "cargo" else "cargos"
                )
                MetricRow(
                    label = "Semana actual",
                    value = money(report.weekTotal),
                    detail = "Promedio semanal (últimas 4): ${money(report.weeklyAverage)}"
                )
                MetricRow(
                    label = "Mes actual",
                    value = money(report.monthTotal),
                    detail = "Promedio mensual (últimos 3): ${money(report.monthlyAverage)}"
                )
                Text(
                    "Último cargo de Uber: $lastCharge",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String, detail: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.SemiBold)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            value,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
