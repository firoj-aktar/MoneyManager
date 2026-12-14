package com.moneymanager.app.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.domain.MonthlyCashFlowRow
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.grouped
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries
import com.patrykandpatrick.vico.core.cartesian.layer.ColumnCartesianLayer

@Composable
fun ChartLegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            modifier = Modifier.size(9.dp),
            shape = CircleShape,
            color = color
        ) {}
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Grouped column chart powered by Vico Charts (vico-compose-m3 2.1.3).
 * Converts Long minor units to major units strictly for visual pixel scaling — never for financial totals.
 */
@Composable
fun IncomeExpenseVicoChart(
    rows: List<MonthlyCashFlowRow>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val modelProducer = remember { CartesianChartModelProducer() }
    val labels = remember(rows) { rows.map { it.monthLabel } }
    val hasData = rows.any { it.incomeMinorUnits > 0L || it.expenseMinorUnits > 0L }

    LaunchedEffect(rows) {
        if (rows.isNotEmpty() && hasData) {
            modelProducer.runTransaction {
                columnSeries {
                    series(rows.map { it.incomeMinorUnits / 100.0 })
                    series(rows.map { it.expenseMinorUnits / 100.0 })
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ChartLegendDot(label = "Income", color = AppColors.Income)
            ChartLegendDot(label = "Expenses", color = AppColors.Expense)
        }
        Spacer(Modifier.height(10.dp))
        if (!hasData) {
            Text(
                text = "Add income or expense transactions to view trends.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val incomeBar = rememberLineComponent(
                fill = fill(AppColors.Income),
                thickness = 10.dp
            )
            val expenseBar = rememberLineComponent(
                fill = fill(AppColors.Expense),
                thickness = 10.dp
            )
            val bottomFormatter = remember(labels) {
                CartesianValueFormatter { _, value, _ ->
                    labels.getOrElse(value.toInt()) { "" }
                }
            }
            val startFormatter = remember(currencySymbol) {
                CartesianValueFormatter { _, value, _ ->
                    val v = value.toLong()
                    when {
                        v >= 100_000L -> "${currencySymbol}${v / 100_000L}L"
                        v >= 1_000L -> "${currencySymbol}${v / 1_000L}K"
                        else -> "${currencySymbol}$v"
                    }
                }
            }
            CartesianChartHost(
                chart = rememberCartesianChart(
                    rememberColumnCartesianLayer(
                        columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                            incomeBar,
                            expenseBar
                        ),
                        mergeMode = { ColumnCartesianLayer.MergeMode.grouped() }
                    ),
                    startAxis = VerticalAxis.rememberStart(valueFormatter = startFormatter),
                    bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = bottomFormatter)
                ),
                modelProducer = modelProducer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            )
        }
    }
}

/**
 * Single-series monthly expense bar chart powered by Vico Charts.
 */
@Composable
fun MonthlyExpenseTrendVicoChart(
    rows: List<MonthlyCashFlowRow>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val modelProducer = remember { CartesianChartModelProducer() }
    val labels = remember(rows) { rows.map { it.monthLabel } }
    val hasData = rows.any { it.expenseMinorUnits > 0L }

    LaunchedEffect(rows) {
        if (rows.isNotEmpty() && hasData) {
            modelProducer.runTransaction {
                columnSeries {
                    series(rows.map { it.expenseMinorUnits / 100.0 })
                }
            }
        }
    }

    if (!hasData) {
        Text(
            text = "No expense trend data yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier
        )
    } else {
        val bar = rememberLineComponent(
            fill = fill(AppColors.DeepNavy),
            thickness = 14.dp
        )
        val bottomFormatter = remember(labels) {
            CartesianValueFormatter { _, value, _ ->
                labels.getOrElse(value.toInt()) { "" }
            }
        }
        val startFormatter = remember(currencySymbol) {
            CartesianValueFormatter { _, value, _ ->
                val v = value.toLong()
                when {
                    v >= 100_000L -> "${currencySymbol}${v / 100_000L}L"
                    v >= 1_000L -> "${currencySymbol}${v / 1_000L}K"
                    else -> "${currencySymbol}$v"
                }
            }
        }
        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberColumnCartesianLayer(
                    columnProvider = ColumnCartesianLayer.ColumnProvider.series(bar)
                ),
                startAxis = VerticalAxis.rememberStart(valueFormatter = startFormatter),
                bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = bottomFormatter)
            ),
            modelProducer = modelProducer,
            modifier = modifier
                .fillMaxWidth()
                .height(190.dp)
        )
    }
}
