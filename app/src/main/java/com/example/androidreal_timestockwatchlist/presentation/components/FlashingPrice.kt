package com.example.androidreal_timestockwatchlist.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.example.androidreal_timestockwatchlist.domain.model.PriceDirection
import com.example.androidreal_timestockwatchlist.ui.theme.Negative
import com.example.androidreal_timestockwatchlist.ui.theme.PriceTextStyle
import com.example.androidreal_timestockwatchlist.ui.theme.Positive
import com.example.androidreal_timestockwatchlist.ui.theme.TextPrimary

/**
 * Price with a direction arrow. The green/red background flash was removed on request;
 * [tick] is kept in the signature so callers stay unchanged.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun FlashingPrice(
    symbol: String,
    text: String,
    direction: PriceDirection,
    tick: Long,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = PriceTextStyle,
    dimmed: Boolean = false,
) {
    Row(
        modifier = modifier
            .testTag("price_$symbol")
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End,
    ) {
        DirectionArrow(symbol, direction)
        Text(
            text = text,
            style = textStyle,
            color = if (dimmed) TextPrimary.copy(alpha = 0.6f) else TextPrimary,
        )
    }
}

/** Fixed-size slot so the price text does not shift when the first arrow appears. */
@Composable
private fun DirectionArrow(symbol: String, direction: PriceDirection) {
    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
        when (direction) {
            PriceDirection.UP -> ArrowIcon(Icons.Filled.ArrowDropUp, Positive, "Price up", "arrow_up_$symbol")
            PriceDirection.DOWN -> ArrowIcon(Icons.Filled.ArrowDropDown, Negative, "Price down", "arrow_down_$symbol")
            PriceDirection.NONE -> Unit
        }
    }
}

@Composable
private fun ArrowIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    description: String,
    tag: String,
) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier
            .size(18.dp)
            .testTag(tag)
            .semantics { contentDescription = description },
    )
}
