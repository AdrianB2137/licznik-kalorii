package pl.adrianboron.licznikkalorii.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalDate
import kotlin.math.roundToInt
import pl.adrianboron.licznikkalorii.domain.DailyTotal
import pl.adrianboron.licznikkalorii.domain.StatsRange
import pl.adrianboron.licznikkalorii.domain.StatsSummary
import pl.adrianboron.licznikkalorii.ui.stats.StatsFormat
import pl.adrianboron.licznikkalorii.ui.stats.StatsUiState
import pl.adrianboron.licznikkalorii.ui.stats.StatsViewModel
import pl.adrianboron.licznikkalorii.ui.theme.LicznikKaloriiTheme

/** 8. Statystyki: kalorie z ostatnich dni i średnie. */
@Composable
fun StatsScreen(viewModel: StatsViewModel = viewModel(factory = StatsViewModel.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    StatsContent(state = state, onRangeChange = viewModel::selectRange)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatsContent(state: StatsUiState, onRangeChange: (StatsRange) -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text("Statystyki") }) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            RangeSelector(selected = state.range, onSelect = onRangeChange)
            val summary = state.summary
            when {
                summary == null -> Box(Modifier.fillMaxWidth().height(240.dp), Alignment.Center) {
                    CircularProgressIndicator()
                }
                summary.isEmpty -> EmptyStats(summary.range)
                else -> {
                    ChartCard(summary)
                    AverageCard(summary)
                    DaysCard(summary)
                }
            }
        }
    }
}

@Composable
private fun RangeSelector(selected: StatsRange, onSelect: (StatsRange) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        StatsRange.entries.forEachIndexed { index, range ->
            SegmentedButton(
                selected = range == selected,
                onClick = { onSelect(range) },
                shape = SegmentedButtonDefaults.itemShape(index, StatsRange.entries.size),
            ) {
                Text(range.label)
            }
        }
    }
}

@Composable
private fun EmptyStats(range: StatsRange) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 64.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            Icons.Outlined.BarChart,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Brak wpisów z ostatnich ${range.label}", style = MaterialTheme.typography.titleMedium)
        Text(
            "Dodawaj jedzenie w Dzienniku, a tutaj zobaczysz wykres kalorii i średnie.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ChartCard(summary: StatsSummary) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Kalorie dziennie", style = MaterialTheme.typography.titleMedium)
            KcalChart(summary)
            Legend(summary)
        }
    }
}

@Composable
private fun KcalChart(summary: StatsSummary) {
    val barColor = MaterialTheme.colorScheme.primary
    val overColor = MaterialTheme.colorScheme.error
    val goalColor = MaterialTheme.colorScheme.onSurfaceVariant
    val trackColor = MaterialTheme.colorScheme.outline
    val goal = summary.goalKcal
    val maxKcal = summary.days.mapNotNull { it.kcal }.maxOrNull() ?: 0.0
    // Zostawiamy trochę miejsca nad najwyższym słupkiem i nad linią celu.
    val top = maxOf(maxKcal, goal?.toDouble() ?: 0.0) * 1.15
    val description = StatsFormat.chartDescription(summary)

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .semantics { contentDescription = description },
        ) {
            val count = summary.days.size
            val slot = size.width / count
            val barWidth = slot * if (count <= 7) 0.55f else 0.7f
            val radius = CornerRadius(barWidth / 4, barWidth / 4)
            summary.days.forEachIndexed { index, day ->
                val left = index * slot + (slot - barWidth) / 2
                val kcal = day.kcal
                if (kcal == null) {
                    // Dzień bez wpisów: niski szary znacznik, żeby było widać, że go nie pominęliśmy.
                    val h = 3.dp.toPx()
                    drawRoundRect(trackColor, Offset(left, size.height - h), Size(barWidth, h), radius)
                } else {
                    val h = (kcal / top * size.height).toFloat().coerceAtLeast(2.dp.toPx())
                    val over = goal != null && kcal > goal * (1 + StatsSummary.GOAL_TOLERANCE)
                    drawRoundRect(
                        color = if (over) overColor else barColor,
                        topLeft = Offset(left, size.height - h),
                        size = Size(barWidth, h),
                        cornerRadius = radius,
                    )
                }
            }
            if (goal != null) {
                val y = (size.height - goal / top * size.height).toFloat()
                drawLine(
                    color = goalColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
                )
            }
        }
        AxisLabels(summary)
    }
}

/** Podpisy osi X wyśrodkowane pod słupkami; skrajne nie wychodzą poza wykres. */
@Composable
private fun AxisLabels(summary: StatsSummary) {
    val labels = summary.days.mapIndexedNotNull { index, day ->
        StatsFormat.axisLabel(summary.range, index, day.date)?.let { index to it }
    }
    Layout(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        content = {
            labels.forEach { (_, text) ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val slot = width.toFloat() / summary.days.size
        val placeables = measurables.map { it.measure(Constraints()) }
        layout(width, placeables.maxOfOrNull { it.height } ?: 0) {
            placeables.forEachIndexed { i, placeable ->
                val center = slot * (labels[i].first + 0.5f)
                val x = (center - placeable.width / 2f).roundToInt().coerceIn(0, maxOf(0, width - placeable.width))
                placeable.placeRelative(x, 0)
            }
        }
    }
}

@Composable
private fun Legend(summary: StatsSummary) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendItem(MaterialTheme.colorScheme.primary, "Zjedzone")
        if (summary.goalKcal != null) {
            LegendItem(MaterialTheme.colorScheme.error, "Powyżej celu")
            Text(
                "- - Cel ${summary.goalKcal} kcal",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun AverageCard(summary: StatsSummary) {
    val average = summary.average ?: return
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Średnio dziennie", style = MaterialTheme.typography.titleMedium)
            Text(StatsFormat.kcal(average.kcal), style = MaterialTheme.typography.headlineMedium)
            summary.goalKcal?.let {
                Text(
                    "Cel: $it kcal",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                MacroAverage("Białko", average.protein, Modifier.weight(1f))
                MacroAverage("Tłuszcz", average.fat, Modifier.weight(1f))
                MacroAverage("Węglowodany", average.carbs, Modifier.weight(1f))
            }
            Text(
                "Liczone tylko z dni z wpisami.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun MacroAverage(label: String, grams: Double, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("${grams.toInt()} g", style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun DaysCard(summary: StatsSummary) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(Modifier.padding(16.dp)) {
            DaysValue("Dni z wpisami", StatsFormat.loggedDays(summary), Modifier.weight(1f))
            StatsFormat.daysInGoal(summary)?.let {
                DaysValue("Dni w normie (±10%)", it, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DaysValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(value, style = MaterialTheme.typography.titleLarge)
    }
}

@Preview(showBackground = true)
@Composable
private fun StatsPreview() {
    val today = LocalDate.of(2026, 12, 16)
    val kcal = listOf(1850.0, 2300.0, 1990.0, 0.0, 2050.0, 2600.0, 1700.0)
    val totals = kcal.mapIndexedNotNull { i, k ->
        if (k == 0.0) null else DailyTotal(today.minusDays(6L - i), k, k * 0.05, k * 0.035, k * 0.12)
    }
    LicznikKaloriiTheme {
        StatsContent(
            state = StatsUiState(StatsRange.WEEK, StatsSummary.of(StatsRange.WEEK, today, totals, 2000)),
            onRangeChange = {},
        )
    }
}
