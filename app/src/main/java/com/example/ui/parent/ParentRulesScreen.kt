package com.example.ui.parent

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AppCategory
import com.example.data.AppRule
import com.example.data.ApprovalRequest
import com.example.data.ChildDevice
import com.example.data.RequestStatus
import com.example.data.SecurityUtils
import com.example.data.UiState
import com.example.ui.components.AppCategoryBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentRulesScreen(
    selectedDevice: ChildDevice?,
    requestsState: UiState<List<ApprovalRequest>>,
    appRulesState: UiState<List<AppRule>>,
    onUpdateDailyLimit: (ChildDevice, Int) -> Unit,
    onUpdateSchedule: (ChildDevice, Boolean, String, String, Boolean, String, String) -> Unit,
    onUpdateWeekendSchedule: (ChildDevice, Boolean, Int, String, String) -> Unit,
    onUpdateProtections: (ChildDevice, Boolean, Boolean) -> Unit,
    onUpdateKeywords: (ChildDevice, List<String>) -> Unit,
    onResolveRequest: (ApprovalRequest, Boolean, String) -> Unit,
    onSaveAppRule: (String, String, String, AppCategory, Int, Boolean, String?) -> Unit,
    onDeleteAppRule: (String) -> Unit,
) {
    if (selectedDevice == null) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateCard(
                icon = Icons.Rounded.Timer,
                title = "Pilih atau hubungkan perangkat anak",
                message = "Aturan batas waktu, jadwal tidur, filter kata kunci, dan persetujuan APK akan muncul setelah HP anak terhubung.",
            )
        }
        return
    }

    var sliderMinutes by remember(selectedDevice.id, selectedDevice.dailyLimitMinutes) {
        mutableFloatStateOf(selectedDevice.dailyLimitMinutes.toFloat())
    }
    var bedtimeEnabled by remember(selectedDevice.id, selectedDevice.bedtimeEnabled) { mutableStateOf(selectedDevice.bedtimeEnabled) }
    var bedtimeStart by remember(selectedDevice.id, selectedDevice.bedtimeStart) { mutableStateOf(selectedDevice.bedtimeStart) }
    var bedtimeEnd by remember(selectedDevice.id, selectedDevice.bedtimeEnd) { mutableStateOf(selectedDevice.bedtimeEnd) }
    var studyEnabled by remember(selectedDevice.id, selectedDevice.studyEnabled) { mutableStateOf(selectedDevice.studyEnabled) }
    var studyStart by remember(selectedDevice.id, selectedDevice.studyStart) { mutableStateOf(selectedDevice.studyStart) }
    var studyEnd by remember(selectedDevice.id, selectedDevice.studyEnd) { mutableStateOf(selectedDevice.studyEnd) }
    var weekendEnabled by remember(selectedDevice.id, selectedDevice.weekendScheduleEnabled) { mutableStateOf(selectedDevice.weekendScheduleEnabled) }
    var weekendSliderMinutes by remember(selectedDevice.id, selectedDevice.weekendLimitMinutes) { mutableFloatStateOf(selectedDevice.weekendLimitMinutes.toFloat()) }
    var weekendBedStart by remember(selectedDevice.id, selectedDevice.weekendBedtimeStart) { mutableStateOf(selectedDevice.weekendBedtimeStart) }
    var weekendBedEnd by remember(selectedDevice.id, selectedDevice.weekendBedtimeEnd) { mutableStateOf(selectedDevice.weekendBedtimeEnd) }
    var newKeyword by remember { mutableStateOf("") }
    var showAddRuleDialog by remember { mutableStateOf(false) }

    val requests = ((requestsState as? UiState.Success)?.data ?: emptyList())
        .filter { it.deviceId == selectedDevice.id }
    val appRules = ((appRulesState as? UiState.Success)?.data ?: emptyList())
        .filter { it.deviceId == selectedDevice.id }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Daily Screen Time Limit
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Batas Waktu Harian", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            SecurityUtils.formatMinutes(sliderMinutes.roundToInt()),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = sliderMinutes,
                        onValueChange = { sliderMinutes = it },
                        valueRange = 15f..360f,
                        steps = 22,
                        onValueChangeFinished = {
                            onUpdateDailyLimit(selectedDevice, (sliderMinutes.roundToInt() / 15) * 15)
                        },
                    )
                    Text(
                        "Bonus hari ini: +${selectedDevice.bonusMinutesToday} menit",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Bedtime & Study Schedules
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Jadwal Jam Tidur", style = MaterialTheme.typography.titleMedium)
                        }
                        Switch(checked = bedtimeEnabled, onCheckedChange = { bedtimeEnabled = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = bedtimeStart,
                            onValueChange = { bedtimeStart = it.take(5) },
                            label = { Text("Mulai (HH:MM)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = bedtimeEnd,
                            onValueChange = { bedtimeEnd = it.take(5) },
                            label = { Text("Selesai (HH:MM)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(8.dp))
                            Text("Mode Jam Belajar", style = MaterialTheme.typography.titleMedium)
                        }
                        Switch(checked = studyEnabled, onCheckedChange = { studyEnabled = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = studyStart,
                            onValueChange = { studyStart = it.take(5) },
                            label = { Text("Mulai (HH:MM)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = studyEnd,
                            onValueChange = { studyEnd = it.take(5) },
                            label = { Text("Selesai (HH:MM)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Button(
                        onClick = {
                            onUpdateSchedule(
                                selectedDevice,
                                bedtimeEnabled, bedtimeStart, bedtimeEnd,
                                studyEnabled, studyStart, studyEnd,
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Simpan Jadwal")
                    }
                }
            }
        }

        // Weekend Schedule Card (Sabtu-Minggu)
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Weekend, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Jadwal Akhir Pekan", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Berlaku otomatis hari Sabtu & Minggu",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(checked = weekendEnabled, onCheckedChange = { weekendEnabled = it })
                    }
                    if (weekendEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Batas Akhir Pekan", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                SecurityUtils.formatMinutes(weekendSliderMinutes.roundToInt()),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        Slider(
                            value = weekendSliderMinutes,
                            onValueChange = { weekendSliderMinutes = it },
                            valueRange = 15f..480f,
                            steps = 30,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = weekendBedStart,
                                onValueChange = { weekendBedStart = it.take(5) },
                                label = { Text("Tidur Mulai") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = weekendBedEnd,
                                onValueChange = { weekendBedEnd = it.take(5) },
                                label = { Text("Bangun") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Button(
                        onClick = {
                            val snapped = ((weekendSliderMinutes.roundToInt() / 15) * 15).coerceIn(15, 720)
                            onUpdateWeekendSchedule(
                                selectedDevice,
                                weekendEnabled,
                                snapped,
                                weekendBedStart,
                                weekendBedEnd,
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Simpan Jadwal Akhir Pekan")
                    }
                }
            }
        }

        // APK Approval & Safe Browsing Filter
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Keamanan APK & Filter Konten", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Wajib Persetujuan Instal APK", style = MaterialTheme.typography.bodyLarge)
                            Text("Cegah anak mengunduh/memasang APK tanpa izin orang tua.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = selectedDevice.apkApprovalRequired,
                            onCheckedChange = {
                                onUpdateProtections(selectedDevice, it, selectedDevice.safeBrowsingEnabled)
                            },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Filter Konten Aman", style = MaterialTheme.typography.bodyLarge)
                            Text("Blokir kata kunci/situs yang masuk daftar di bawah.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = selectedDevice.safeBrowsingEnabled,
                            onCheckedChange = {
                                onUpdateProtections(selectedDevice, selectedDevice.apkApprovalRequired, it)
                            },
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        selectedDevice.blockedKeywords.forEach { kw ->
                            InputChip(
                                selected = false,
                                onClick = {
                                    onUpdateKeywords(selectedDevice, selectedDevice.blockedKeywords - kw)
                                },
                                label = { Text(kw) },
                                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Hapus $kw", modifier = Modifier.size(16.dp)) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newKeyword,
                            onValueChange = { newKeyword = it.take(30) },
                            label = { Text("Tambah kata kunci / domain") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                if (newKeyword.trim().isNotEmpty()) {
                                    onUpdateKeywords(selectedDevice, selectedDevice.blockedKeywords + newKeyword.trim())
                                    newKeyword = ""
                                }
                            },
                            enabled = newKeyword.trim().isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Tambah kata kunci")
                        }
                    }
                }
            }
        }

        // Per-App Rules
        item {
            SectionHeader(
                title = "Batas per Aplikasi",
                subtitle = "${appRules.size} aplikasi diatur",
                trailing = {
                    Button(
                        onClick = { showAddRuleDialog = true },
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Atur")
                    }
                },
            )
        }

        if (appRules.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Apps,
                    title = "Belum ada aturan per aplikasi",
                    message = "Tambahkan batas waktu atau blokir aplikasi seperti game, media sosial, dan video.",
                    actionLabel = "Tambah Aturan Aplikasi",
                    onAction = { showAddRuleDialog = true },
                )
            }
        } else {
            items(appRules, key = { it.id }) { rule ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(rule.appName, style = MaterialTheme.typography.titleMedium)
                                AppCategoryBadge(rule.parsedCategory)
                            }
                            Text(
                                rule.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (rule.blocked) "Diblokir permanen" else "Batas ${SecurityUtils.formatMinutes(rule.limitMinutes)} / hari",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (rule.blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = {
                                onSaveAppRule(
                                    rule.deviceId, rule.appName, rule.packageName,
                                    rule.parsedCategory, rule.limitMinutes, !rule.blocked, rule.id,
                                )
                            }
                        ) {
                            Icon(
                                Icons.Rounded.Block,
                                contentDescription = if (rule.blocked) "Buka blokir" else "Blokir aplikasi",
                                tint = if (rule.blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onDeleteAppRule(rule.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus aturan")
                        }
                    }
                }
            }
        }

        // Request History (APK & Extra Time)
        item {
            SectionHeader(
                title = "Riwayat Permintaan APK & Waktu",
                subtitle = "${requests.size} total pengajuan",
            )
        }

        if (requests.isEmpty()) {
            item {
                Text(
                    "Belum ada permintaan instal APK atau tambah waktu dari ${selectedDevice.childName}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(requests, key = { it.id }) { req ->
                val (bg, fg) = when (req.parsedStatus) {
                    RequestStatus.PENDING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                    RequestStatus.APPROVED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                    RequestStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(req.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            StatusPill(req.parsedStatus.label, bg, fg)
                        }
                        if (req.packageName.isNotBlank()) {
                            Text(req.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (req.reason.isNotBlank()) {
                            Text(req.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (req.parsedStatus == RequestStatus.PENDING) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onResolveRequest(req, false, "Belum diizinkan saat ini") },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Tolak")
                                }
                                Button(
                                    onClick = { onResolveRequest(req, true, "Diizinkan orang tua") },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Setujui")
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showAddRuleDialog) {
        AddAppRuleDialog(
            onDismiss = { showAddRuleDialog = false },
            onSave = { appName, pkg, category, limit, blocked ->
                onSaveAppRule(selectedDevice.id, appName, pkg, category, limit, blocked, null)
                showAddRuleDialog = false
            },
        )
    }
}

@Composable
private fun AddAppRuleDialog(
    onDismiss: () -> Unit,
    onSave: (appName: String, pkg: String, category: AppCategory, limitMinutes: Int, blocked: Boolean) -> Unit,
) {
    var appName by remember { mutableStateOf("") }
    var pkg by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(AppCategory.GAME) }
    var limitText by remember { mutableStateOf("45") }
    var blocked by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Aturan Aplikasi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = appName,
                    onValueChange = { appName = it.take(60) },
                    label = { Text("Nama Aplikasi") },
                    placeholder = { Text("Mis. YouTube / Roblox") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = pkg,
                    onValueChange = { pkg = it.take(160) },
                    label = { Text("Nama Paket (Opsional)") },
                    placeholder = { Text("com.google.android.youtube") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Blokir penuh aplikasi ini")
                    Switch(checked = blocked, onCheckedChange = { blocked = it })
                }
                if (!blocked) {
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 3) limitText = it },
                        label = { Text("Batas harian (menit)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safePkg = pkg.trim().ifBlank { "app.${appName.trim().lowercase().replace(Regex("[^a-z0-9]"), "")}" }
                    onSave(appName.trim(), safePkg, category, limitText.toIntOrNull() ?: 45, blocked)
                },
                enabled = appName.trim().isNotEmpty(),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
