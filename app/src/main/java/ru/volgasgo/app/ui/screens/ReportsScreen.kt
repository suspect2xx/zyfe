package ru.volgasgo.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.volgasgo.app.model.MainUiState
import ru.volgasgo.app.model.SubjectGradeSummary
import ru.volgasgo.app.ui.components.EmptyStateCard
import ru.volgasgo.app.ui.components.SectionLabel
import ru.volgasgo.app.ui.components.ZyfeCard
import ru.volgasgo.app.ui.components.averageColor
import ru.volgasgo.app.ui.theme.ZyfeAmber
import ru.volgasgo.app.ui.theme.ZyfeCoral
import ru.volgasgo.app.ui.theme.ZyfeLime
import ru.volgasgo.app.ui.theme.ZyfeSky
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun ReportsScreen(
    state: MainUiState,
    onSelectTerm: (String) -> Unit,
) {
    val stats = remember(state.termSummaries) {
        var c5 = 0
        var c4 = 0
        var c3 = 0
        var c2 = 0
        for (summary in state.termSummaries) {
            for (m in summary.marks) {
                when (m.value.trim()) {
                    "5" -> c5++
                    "4" -> c4++
                    "3" -> c3++
                    "2", "1" -> c2++
                }
            }
        }
        val total = c5 + c4 + c3 + c2
        val qual = if (total > 0) ((c5 + c4) * 100.0 / total).roundToInt() else 0
        val pass = if (total > 0) ((c5 + c4 + c3) * 100.0 / total).roundToInt() else 0
        arrayOf(c5, c4, c3, c2, total, qual, pass)
    }
    val count5 = stats[0]
    val count4 = stats[1]
    val count3 = stats[2]
    val count2 = stats[3]
    val totalNumeric = stats[4]
    val qualityPct = stats[5]
    val passPct = stats[6]
    val overallAvg = remember(state.termSummaries) { state.overallAverage }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.termPeriods.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.termPeriods, key = { it.id }) { term ->
                        FilterChip(
                            selected = term.id == state.selectedTermId,
                            onClick = { onSelectTerm(term.id) },
                            label = { Text(term.shortTitle) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    }
                }
            }
        }

        if (state.isTermLoading) {
            item {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        if (state.termSummaries.isEmpty() && !state.isTermLoading) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Assessment,
                    title = "Нет данных для отчёта",
                    subtitle = "После загрузки оценок за триместр здесь появятся сводка, распределение и прогноз итогов.",
                )
            }
        } else if (state.termSummaries.isNotEmpty()) {
            item {
                SectionLabel("Успеваемость • ${state.selectedTerm?.title ?: "Период"}")
                ZyfeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Column {
                                Text(
                                    text = "СРЕДНИЙ БАЛЛ",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = if (overallAvg > 0.0) String.format(Locale.US, "%.2f", overallAvg) else "—",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = averageColor(overallAvg),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                ReportStatCol(label = "Качество", value = "$qualityPct%", color = ZyfeLime)
                                ReportStatCol(label = "Успев.", value = "$passPct%", color = ZyfeSky)
                                ReportStatCol(label = "Всего", value = "$totalNumeric", color = MaterialTheme.colorScheme.onSurface)
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DistributionRow("5", count5, totalNumeric, ZyfeLime)
                            DistributionRow("4", count4, totalNumeric, ZyfeSky)
                            DistributionRow("3", count3, totalNumeric, ZyfeAmber)
                            DistributionRow("2", count2, totalNumeric, ZyfeCoral)
                        }
                    }
                }
            }

            item {
                SectionLabel("Итоги и прогноз по предметам")
                ZyfeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        state.termSummaries.forEachIndexed { idx, summary ->
                            SubjectReportRow(summary)
                            if (idx < state.termSummaries.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportStatCol(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = color,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DistributionRow(label: String, count: Int, total: Int, color: Color) {
    val fraction = if (total > 0) count.toFloat() / total.toFloat() else 0f
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.width(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(26.dp),
        )
    }
}

@Composable
private fun SubjectReportRow(summary: SubjectGradeSummary) {
    val predicted = summary.average.roundToInt().coerceIn(2, 5)
    val avgColor = averageColor(summary.average)
    val hint = neededFivesHint(summary)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = summary.subject,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = if (hint != null) "${summary.marks.size} оц. • $hint" else "${summary.marks.size} оц.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = if (summary.average > 0.0) String.format(Locale.US, "%.2f", summary.average) else "—",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = avgColor,
            )
            Text(
                text = "итог ≈ $predicted",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun neededFivesHint(summary: SubjectGradeSummary): String? {
    val target = when {
        summary.average >= 4.5 -> return "идёт на 5"
        summary.average >= 3.5 -> 4.5
        summary.average >= 2.5 -> 3.5
        summary.average > 0.0 -> 2.5
        else -> return null
    }
    var sum = 0.0
    var weightSum = 0.0
    for (m in summary.marks) {
        val v = m.value.toDoubleOrNull() ?: continue
        val w = m.weight.coerceAtLeast(0.1)
        sum += v * w
        weightSum += w
    }
    if (weightSum <= 0.0 || 5.0 <= target) return null
    val needed = ceil((target * weightSum - sum) / (5.0 - target)).toInt()
    if (needed <= 0) return null
    val targetLabel = (target + 0.5).toInt()
    return "до $targetLabel: +$needed×5"
}
