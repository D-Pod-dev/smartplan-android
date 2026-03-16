package com.smartplan.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartplan.app.domain.model.Priority
import com.smartplan.app.presentation.theme.*

@Composable
fun PriorityBadge(priority: Priority, modifier: Modifier = Modifier) {
    val (bg, fg, label) = when (priority) {
        Priority.HIGH -> Triple(PriorityHighContainer, PriorityHigh, "High")
        Priority.MEDIUM -> Triple(PriorityMediumContainer, PriorityMedium, "Medium")
        Priority.LOW -> Triple(PriorityLowContainer, PriorityLow, "Low")
        Priority.NONE -> Triple(PriorityNoneContainer, PriorityNone, "None")
    }
    if (priority == Priority.NONE) return  // Don't show badge for None

    Surface(
        shape = RoundedCornerShape(4.dp),
        color = bg,
        modifier = modifier
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun PriorityDot(priority: Priority, modifier: Modifier = Modifier) {
    val color = when (priority) {
        Priority.HIGH -> PriorityHigh
        Priority.MEDIUM -> PriorityMedium
        Priority.LOW -> PriorityLow
        Priority.NONE -> Color.Transparent
    }
    Box(
        modifier = modifier
            .size(8.dp)
            .background(color, shape = RoundedCornerShape(50))
    )
}

@Composable
fun TagChip(tag: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = modifier
    ) {
        Text(
            text = tag,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
