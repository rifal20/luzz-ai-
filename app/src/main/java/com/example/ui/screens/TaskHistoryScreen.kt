package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AgentTaskRecord
import com.example.data.UiState
import com.example.ui.components.GlassCard
import com.example.ui.components.LuzzScreenHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.LuzzViewModel

@Composable
fun TaskHistoryScreen(
    viewModel: LuzzViewModel,
    onBack: () -> Unit
) {
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    var taskInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianVoid, MidnightBg, ObsidianVoid)))
    ) {
        LuzzScreenHeader(
            title = "Agen Otonom & Riwayat",
            subtitle = "Perencanaan multi-langkah & eksekusi aman",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(borderColor = ElectricCyan.copy(alpha = 0.45f)) {
                    Text(
                        text = "Jalankan Tugas Multi-Langkah",
                        style = MaterialTheme.typography.titleSmall,
                        color = ElectricCyan
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = taskInput,
                        onValueChange = { taskInput = it },
                        placeholder = { Text("Contoh: Buka YouTube, cari lagu sedih", color = TextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = GlassStroke,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("agent_task_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                val cmd = taskInput.trim()
                                if (cmd.isNotBlank()) {
                                    taskInput = ""
                                    viewModel.runAutonomousTask(cmd)
                                }
                            },
                            enabled = taskInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
                                contentColor = ObsidianVoid
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("run_agent_task_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Jalankan")
                        }
                        OutlinedButton(
                            onClick = { viewModel.cancelOngoingAi() },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("cancel_agent_task_button")
                        ) {
                            Icon(Icons.Filled.StopCircle, contentDescription = null, tint = CoralAlert, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Batal", color = CoralAlert)
                        }
                    }
                }
            }

            when (val state = tasksState) {
                UiState.Loading -> item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ElectricCyan)
                    }
                }
                is UiState.Error -> item {
                    GlassCard(borderColor = CoralAlert) {
                        Text(state.message, color = CoralAlert)
                    }
                }
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        item {
                            GlassCard {
                                Text(
                                    text = "Belum ada riwayat tugas agen. Setiap perintah multi-langkah akan dicatat di sini beserta status berhasil/gagalnya.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    } else {
                        items(state.data, key = { it.id.ifBlank { it.hashCode().toString() } }) { task ->
                            TaskRecordCard(
                                task = task,
                                onDelete = { if (task.id.isNotBlank()) viewModel.deleteTask(task.id) }
                            )
                        }
                    }
                }
                UiState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun TaskRecordCard(
    task: AgentTaskRecord,
    onDelete: () -> Unit
) {
    val statusColor = when (task.status) {
        "COMPLETED" -> EmeraldOnline
        "FAILED", "CANCELLED" -> CoralAlert
        else -> ElectricCyan
    }
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(task.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(task.prompt, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
            StatusBadge(label = task.status, dotColor = statusColor)
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus tugas", tint = TextMuted)
            }
        }
        if (task.steps.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            task.steps.forEach { step ->
                Text(
                    text = step,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
        if (task.summary.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Hasil: ${task.summary}",
                style = MaterialTheme.typography.bodySmall,
                color = ElectricCyan
            )
        }
    }
}
