package ru.volgasgo.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.volgasgo.app.model.SessionState
import ru.volgasgo.app.ui.theme.ZyfeAmber
import ru.volgasgo.app.ui.theme.ZyfeCoral
import ru.volgasgo.app.ui.theme.ZyfeLime
import ru.volgasgo.app.ui.theme.ZyfeSky
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SessionStatusStrip(
    sessionState: SessionState,
    studentName: String,
    schoolName: String,
    lastSyncMillis: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dotColor = when (sessionState) {
        SessionState.ACTIVE -> ZyfeLime
        SessionState.OFFLINE_CACHED -> ZyfeAmber
        SessionState.EXPIRED -> ZyfeCoral
        SessionState.NOT_LOGGED_IN -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = when (sessionState) {
        SessionState.ACTIVE -> "online"
        SessionState.OFFLINE_CACHED -> "cache"
        SessionState.EXPIRED -> "expired"
        SessionState.NOT_LOGGED_IN -> "offline"
    }
    val syncText = androidx.compose.runtime.remember(lastSyncMillis) {
        if (lastSyncMillis > 0L) {
            SimpleDateFormat("HH:mm", Locale("ru")).format(Date(lastSyncMillis))
        } else {
            "--:--"
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = studentName.ifBlank { "Аккаунт СГО" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = schoolName.ifBlank { "sgo.volganet.ru" },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = dotColor,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = syncText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 2.dp, vertical = 4.dp),
    )
}

@Composable
fun ZyfeCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.let { if (onClick != null) it.clickable(onClick = onClick) else it },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        content = content,
    )
}

@Composable
fun CompactMetricTile(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ZyfeCard(modifier = modifier, onClick = onClick) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

fun averageColor(avg: Double): Color = when {
    avg >= 4.5 -> ZyfeLime
    avg >= 3.5 -> ZyfeSky
    avg >= 2.5 -> ZyfeAmber
    avg > 0.0 -> ZyfeCoral
    else -> Color(0xFF8E95A2)
}

@Composable
fun MarkChip(
    value: String,
    weight: Double = 1.0,
    modifier: Modifier = Modifier,
) {
    val fgColor = when (value.trim()) {
        "5" -> ZyfeLime
        "4" -> ZyfeSky
        "3" -> ZyfeAmber
        "2", "1" -> ZyfeCoral
        else -> MaterialTheme.colorScheme.onSurface
    }
    val bgColor = fgColor.copy(alpha = 0.12f)
    val borderColor = fgColor.copy(alpha = 0.35f)
    val weightText = if (weight > 1.05) {
        if (weight % 1.0 == 0.0) "×${weight.toInt()}" else String.format(Locale.US, "×%.1f", weight)
    } else {
        null
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = fgColor,
            )
            if (weightText != null) {
                Spacer(Modifier.width(3.dp))
                Text(
                    text = weightText,
                    style = MaterialTheme.typography.labelMedium,
                    color = fgColor.copy(alpha = 0.8f),
                )
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    ZyfeCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
