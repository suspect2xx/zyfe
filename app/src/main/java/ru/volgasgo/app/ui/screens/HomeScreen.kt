package ru.volgasgo.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.volgasgo.app.model.MainUiState
import ru.volgasgo.app.model.SessionState
import ru.volgasgo.app.ui.components.CompactMetricTile
import ru.volgasgo.app.ui.components.SectionLabel
import ru.volgasgo.app.ui.components.SessionStatusStrip
import ru.volgasgo.app.ui.components.ZyfeCard
import ru.volgasgo.app.ui.components.averageColor
import java.util.Locale

@Composable
fun HomeScreen(
    state: MainUiState,
    onOpenLogin: () -> Unit,
    onRefresh: () -> Unit,
    onToggleKeepAlive: (Boolean) -> Unit,
    onNavigateDiary: () -> Unit,
    onNavigateGrades: () -> Unit,
    onNavigateAnnouncements: () -> Unit,
) {
    val avg = state.overallAverage
    val avgFormatted = if (avg > 0.0) String.format(Locale.US, "%.2f", avg) else "—"
    val progressFraction = (avg / 5.0).toFloat().coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SessionStatusStrip(
                sessionState = state.sessionState,
                studentName = state.studentName,
                schoolName = state.schoolName,
                lastSyncMillis = state.lastSyncMillis,
                onClick = {
                    if (state.sessionState == SessionState.ACTIVE) onRefresh() else onOpenLogin()
                },
            )
        }

        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onNavigateGrades),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "СРЕДНИЙ БАЛЛ",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = avgFormatted,
                                style = MaterialTheme.typography.displaySmall,
                                color = averageColor(avg),
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${state.totalMarksCount} оц.",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${state.weekStartIso} — ${state.weekEndIso}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CompactMetricTile(
                    label = "ДЗ",
                    value = state.homeworkCount.toString(),
                    onClick = onNavigateDiary,
                    modifier = Modifier.weight(1f),
                )
                CompactMetricTile(
                    label = "Уроков",
                    value = state.totalLessonsCount.toString(),
                    onClick = onNavigateDiary,
                    modifier = Modifier.weight(1f),
                )
                CompactMetricTile(
                    label = "Лента",
                    value = state.announcements.size.toString(),
                    onClick = onNavigateAnnouncements,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            SectionLabel("Сессия")
            ZyfeCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Keep-Alive",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Пинг раз в ${state.keepAliveMinutes} мин • сессия не отваливается",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.keepAliveEnabled,
                            onCheckedChange = onToggleKeepAlive,
                        )
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenLogin)
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Обновить вход через Госуслуги",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "→",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
        }
    }
}
