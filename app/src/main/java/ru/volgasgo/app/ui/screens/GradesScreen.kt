package ru.volgasgo.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.volgasgo.app.model.MainUiState
import ru.volgasgo.app.ui.components.EmptyStateCard
import ru.volgasgo.app.ui.components.MarkChip
import ru.volgasgo.app.ui.components.SectionLabel
import ru.volgasgo.app.ui.components.ZyfeCard
import ru.volgasgo.app.ui.components.averageColor
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GradesScreen(
    state: MainUiState,
    onSelectTerm: (String) -> Unit,
) {
    val activeTerm = state.selectedTerm

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.termPeriods.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.termPeriods, key = { it.id }) { term ->
                        val selected = term.id == state.selectedTermId
                        FilterChip(
                            selected = selected,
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
                    icon = Icons.Outlined.Grade,
                    title = "Оценок за период нет",
                    subtitle = "Выберите другой триместр или нажмите обновить в правом верхнем углу.",
                )
            }
        } else if (state.termSummaries.isNotEmpty()) {
            item {
                val periodText = activeTerm?.let { "${it.title} (${it.startIso} — ${it.endIso})" } ?: "Период"
                SectionLabel(periodText)
            }
            items(state.termSummaries, key = { it.subject }) { summary ->
                val avgColor = averageColor(summary.average)
                ZyfeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = summary.subject,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${summary.marks.size} оц.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = if (summary.average > 0.0) {
                                    String.format(Locale.US, "%.2f", summary.average)
                                } else {
                                    "—"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = avgColor,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            summary.marks.forEach { mark ->
                                MarkChip(value = mark.value, weight = mark.weight)
                            }
                        }
                    }
                }
            }
        }
    }
}
