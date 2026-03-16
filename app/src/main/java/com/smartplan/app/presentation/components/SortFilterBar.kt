package com.smartplan.app.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.smartplan.app.domain.model.*

@Composable
fun SortFilterBar(
    sortFilter: SortFilter,
    onSortFilterChange: (SortFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSortMenu by remember { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Filter chips
        FilterOption.entries.forEach { filter ->
            FilterChip(
                selected = sortFilter.filterOption == filter,
                onClick = { onSortFilterChange(sortFilter.copy(filterOption = filter)) },
                label = {
                    Text(
                        text = filter.name.lowercase().replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            )
        }

        Spacer(Modifier.weight(1f))

        // Reverse toggle
        IconButton(
            onClick = { onSortFilterChange(sortFilter.copy(reversed = !sortFilter.reversed)) }
        ) {
            Icon(
                imageVector = if (sortFilter.reversed) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                contentDescription = "Reverse sort",
                modifier = Modifier.size(18.dp),
                tint = if (sortFilter.sortOption != SortOption.DEFAULT)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Sort dropdown
        Box {
            TextButton(
                onClick = { showSortMenu = true },
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Sort,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = sortFilter.sortOption.displayName(),
                    style = MaterialTheme.typography.labelMedium
                )
                Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(16.dp))
            }
            DropdownMenu(
                expanded = showSortMenu,
                onDismissRequest = { showSortMenu = false }
            ) {
                SortOption.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.displayName()) },
                        onClick = {
                            onSortFilterChange(sortFilter.copy(sortOption = option))
                            showSortMenu = false
                        },
                        leadingIcon = if (sortFilter.sortOption == option) {
                            { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
            }
        }
    }
}

private fun SortOption.displayName() = when (this) {
    SortOption.DEFAULT -> "Default"
    SortOption.PRIORITY -> "Priority"
    SortOption.DUE_DATE -> "Due Date"
    SortOption.TIME_ALLOCATED -> "Time"
    SortOption.TITLE -> "Title"
}
