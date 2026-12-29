package com.example.ui.parent

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ChildDevice
import com.example.data.FamilyTask
import com.example.data.TaskStatus
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill

@Composable
fun ParentTasksScreen(
    selectedDevice: ChildDevice?,
    tasksState: UiState<List<FamilyTask>>,
    onCreateTask: (ChildDevice, title: String, description: String, rewardMinutes: Int) -> Unit,
    onResolveTask: (FamilyTask, approved: Boolean) -> Unit,
    onDeleteTask: (String) -> Unit,
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    if (selectedDevice == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
        ) {
            EmptyStateCard(
                icon = Icons.Rounded.EmojiEvents,
                title = "Pilih atau hubungkan perangkat anak",
                message = "Buat misi harian agar anak bisa mendapatkan hadiah tambahan waktu layar setelah menyelesaikan tugas.",
            )
        }
        return
    }

    val allTasks = (tasksState as? UiState.Success)?.data ?: emptyList()
    val deviceTasks = allTasks.filter { it.deviceId == selectedDevice.id }
    val submittedTasks = deviceTasks.filter { it.parsedStatus == TaskStatus.SUBMITTED }
    val otherTasks = deviceTasks.filter { it.parsedStatus != TaskStatus.SUBMITTED }
    val approvedCount = deviceTasks.count { it.parsedStatus == TaskStatus.APPROVED }
    val totalRewarded = deviceTasks
        .filter { it.parsedStatus == TaskStatus.APPROVED }
        .sumOf { it.rewardMinutes }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Summary Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Misi & Hadiah Waktu",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Untuk ${selectedDevice.childName} • $approvedCount selesai (+$totalRewarded mnt)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                        Icon(
                            Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parent_create_task_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Buat Misi Baru")
                    }
                }
            }
        }

        when (tasksState) {
            is UiState.Loading -> item { LoadingStateCard("Memuat daftar misi...") }
            is UiState.Error -> item { ErrorStateCard(tasksState.message) }
            is UiState.Success -> {
                if (deviceTasks.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.TaskAlt,
                            title = "Belum ada misi untuk ${selectedDevice.childName}",
                            message = "Contoh misi: Bereskan kamar (+15 mnt), Baca buku 20 menit (+20 mnt), atau Selesaikan PR (+30 mnt).",
                            actionLabel = "Buat Misi Pertama",
                            onAction = { showCreateDialog = true },
                        )
                    }
                } else {
                    if (submittedTasks.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Menunggu Dicek Orang Tua",
                                subtitle = "${submittedTasks.size} misi diklaim selesai",
                            )
                        }
                        items(submittedTasks, key = { it.id }) { task ->
                            TaskItemCard(
                                task = task,
                                onApprove = { onResolveTask(task, true) },
                                onReject = { onResolveTask(task, false) },
                                onDelete = { onDeleteTask(task.id) },
                            )
                        }
                    }

                    if (otherTasks.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Daftar Misi",
                                subtitle = "${otherTasks.size} misi aktif & selesai",
                            )
                        }
                        items(otherTasks, key = { it.id }) { task ->
                            TaskItemCard(
                                task = task,
                                onApprove = { onResolveTask(task, true) },
                                onReject = { onResolveTask(task, false) },
                                onDelete = { onDeleteTask(task.id) },
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showCreateDialog) {
        CreateTaskDialog(
            childName = selectedDevice.childName,
            onDismiss = { showCreateDialog = false },
            onCreate = { title, desc, reward ->
                onCreateTask(selectedDevice, title, desc, reward)
                showCreateDialog = false
            },
        )
    }
}

@Composable
private fun TaskItemCard(
    task: FamilyTask,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onDelete: () -> Unit,
) {
    val (pillBg, pillFg) = when (task.parsedStatus) {
        TaskStatus.OPEN -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        TaskStatus.SUBMITTED -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        TaskStatus.APPROVED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        TaskStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusPill(
                        text = task.parsedStatus.label,
                        containerColor = pillBg,
                        contentColor = pillFg,
                    )
                    StatusPill(
                        text = "+${task.rewardMinutes} mnt",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        icon = Icons.Rounded.Star,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "Hapus misi ${task.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(task.title, style = MaterialTheme.typography.titleMedium)
            if (task.description.isNotBlank()) {
                Text(
                    task.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (task.parsedStatus == TaskStatus.SUBMITTED || task.parsedStatus == TaskStatus.OPEN) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (task.parsedStatus == TaskStatus.SUBMITTED) {
                        OutlinedButton(
                            onClick = onReject,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ulang")
                        }
                    }
                    Button(
                        onClick = onApprove,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (task.parsedStatus == TaskStatus.SUBMITTED) "Setujui +${task.rewardMinutes}m" else "Selesaikan +${task.rewardMinutes}m")
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateTaskDialog(
    childName: String,
    onDismiss: () -> Unit,
    onCreate: (title: String, desc: String, rewardMinutes: Int) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var reward by remember { mutableIntStateOf(15) }
    val presets = listOf(
        "Bereskan tempat tidur",
        "Selesaikan PR sekolah",
        "Baca buku 20 menit",
        "Bantu cuci piring",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat Misi untuk $childName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Pilih cepat atau tulis sendiri:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = title == preset,
                            onClick = { title = preset },
                            label = { Text(preset) },
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Judul Misi") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_title_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(240) },
                    label = { Text("Keterangan (Opsional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Hadiah tambahan waktu: +$reward menit",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(10, 15, 30, 45, 60).forEach { mins ->
                        FilterChip(
                            selected = reward == mins,
                            onClick = { reward = mins },
                            label = { Text("+${mins}m") },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title.trim(), description.trim(), reward) },
                enabled = title.trim().isNotEmpty(),
                modifier = Modifier.testTag("task_save_button"),
            ) {
                Text("Simpan Misi")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
