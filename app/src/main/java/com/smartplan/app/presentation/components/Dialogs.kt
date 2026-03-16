package com.smartplan.app.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.smartplan.app.domain.model.Task

@Composable
fun ObjectiveCompletionDialog(
    task: Task,
    maxAmount: Double?,
    onCompleteFullly: () -> Unit,
    onCompletePartially: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    var customAmount by remember { mutableStateOf("") }
    var useCustom by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Complete Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "This task has an objective: ${task.objective.amount} ${task.objective.unit}",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (task.objective.notes.isNotBlank()) {
                    Text(
                        task.objective.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider()

                // Option A: fully complete
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RadioButton(
                        selected = !useCustom,
                        onClick = { useCustom = false; error = "" }
                    )
                    Text(
                        "Mark as fully completed",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Option B: partial amount
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RadioButton(
                        selected = useCustom,
                        onClick = { useCustom = true }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Enter amount completed",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (useCustom) {
                            Spacer(Modifier.height(4.dp))
                            OutlinedTextField(
                                value = customAmount,
                                onValueChange = {
                                    customAmount = it.filter { c -> c.isDigit() || c == '.' }
                                    error = ""
                                },
                                label = { Text(task.objective.unit.ifBlank { "Amount" }) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                isError = error.isNotBlank(),
                                supportingText = if (error.isNotBlank()) {
                                    { Text(error, color = MaterialTheme.colorScheme.error) }
                                } else {
                                    if (maxAmount != null) {
                                        { Text("Max: $maxAmount ${task.objective.unit}") }
                                    } else null
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (useCustom) {
                        val amount = customAmount.toDoubleOrNull()
                        if (amount == null || amount <= 0) {
                            error = "Enter a valid amount"
                            return@Button
                        }
                        if (maxAmount != null && amount > maxAmount) {
                            error = "Cannot exceed $maxAmount"
                            return@Button
                        }
                        onCompletePartially(amount)
                    } else {
                        onCompleteFullly()
                    }
                }
            ) { Text("Confirm") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun DeleteConfirmDialog(
    itemName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Task") },
        text = { Text("Delete \"$itemName\"? This cannot be undone.") },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) { Text("Delete") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
