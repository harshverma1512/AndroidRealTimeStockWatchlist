package com.example.androidreal_timestockwatchlist.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.androidreal_timestockwatchlist.domain.model.DataMode
import com.example.androidreal_timestockwatchlist.presentation.model.MarketIndexUi
import com.example.androidreal_timestockwatchlist.presentation.model.MarketStatusUi
import com.example.androidreal_timestockwatchlist.presentation.model.StatusKind
import com.example.androidreal_timestockwatchlist.ui.theme.Accent
import com.example.androidreal_timestockwatchlist.ui.theme.Border
import com.example.androidreal_timestockwatchlist.ui.theme.Negative
import com.example.androidreal_timestockwatchlist.ui.theme.Positive
import com.example.androidreal_timestockwatchlist.ui.theme.SurfaceVariant
import com.example.androidreal_timestockwatchlist.ui.theme.TextSecondary
import com.example.androidreal_timestockwatchlist.ui.theme.Warning

fun StatusKind.color(): Color = when (this) {
    StatusKind.Good -> Positive
    StatusKind.Warning -> Warning
    StatusKind.Error -> Negative
    StatusKind.Neutral -> TextSecondary
}

/** Compact LIVE/DEMO + dot indicator for the top app bar. */
@Composable
fun ConnectionIndicator(status: MarketStatusUi, modifier: Modifier = Modifier) {
    val color = status.kind.color()
    Row(
        modifier = modifier
            .testTag("connection_indicator")
            .border(BorderStroke(1.dp, color.copy(alpha = 0.5f)), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(status.badge, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

/**
 * Full connection status text plus an optional LIVE/DEMO switch. Never switches mode by itself:
 * only the user's tap calls [onModeSelected].
 */
@Composable
fun ConnectionStatusBar(
    status: MarketStatusUi,
    modifier: Modifier = Modifier,
    onModeSelected: ((DataMode) -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(SurfaceVariant, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(status.kind.color(), CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(
            text = status.label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).testTag("connection_status"),
        )
        if (onModeSelected != null) {
            ModeSwitch(status.mode, onModeSelected)
        }
    }
}

@Composable
private fun ModeSwitch(selected: DataMode, onSelected: (DataMode) -> Unit) {
    Row(
        Modifier
            .border(BorderStroke(1.dp, Border), RoundedCornerShape(8.dp))
            .padding(2.dp),
    ) {
        DataMode.entries.forEach { mode ->
            val isSelected = mode == selected
            Text(
                text = mode.name,
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else TextSecondary,
                modifier = Modifier
                    .testTag("mode_${mode.name}")
                    .background(if (isSelected) Accent else Color.Transparent, RoundedCornerShape(6.dp))
                    .clickable(enabled = !isSelected) { onSelected(mode) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
fun MarketOverviewCard(index: MarketIndexUi, modifier: Modifier = Modifier) {
    val trend = if (index.isPositive) Positive else Negative
    Card(
        modifier = modifier.fillMaxWidth().testTag("market_overview"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, Border),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(index.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    "SAMPLE DATA",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier
                        .border(BorderStroke(1.dp, Border), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Spacer(Modifier.size(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(index.valueText, style = MaterialTheme.typography.headlineMedium)
                Icon(
                    imageVector = if (index.isPositive) Icons.Filled.ArrowDropUp else Icons.Filled.ArrowDropDown,
                    contentDescription = if (index.isPositive) "Market up" else "Market down",
                    tint = trend,
                )
            }
            Text(
                "${index.changeText}  (${index.percentText})",
                style = MaterialTheme.typography.bodyMedium,
                color = trend,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
