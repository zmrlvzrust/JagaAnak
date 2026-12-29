package com.example.ui.parent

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreTime
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ApprovalRequest
import com.example.data.ChildDevice
import com.example.data.Family
import com.example.data.FamilyTask
import com.example.data.RequestStatus
import com.example.data.RequestType
import com.example.data.SafetyAlert
import com.example.data.SecurityUtils
import com.example.data.TaskStatus
import com.example.data.UiState
import com.example.data.UsageLog
import com.example.system.ReportExportHelper
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LiveDot
import com.example.ui.components.LoadingStateCard
import com.example.ui.components.QuotaRing
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.UsageBarChart
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun ParentHomeScreen(
    family: Family,
    devicesState: UiState<List<ChildDevice>>,
    selectedDevice: ChildDevice?,
    requestsState: UiState<List<ApprovalRequest>>,
    usageLogsState: UiState<List<UsageLog>>,
    alertsState: UiState<List<SafetyAlert>>,
    tasksState: UiState<List<FamilyTask>>,
    onToggleLock: (ChildDevice, String) -> Unit,
    onAddBonusMinutes: (ChildDevice, Int) -> Unit,
    onSendParentMessage: (ChildDevice, String) -> Unit,
    onTriggerRingDevice: (ChildDevice) -> Unit,
    onOpenMirrorTab: () -> Unit,
    onOpenRulesTab: () -> Unit,
    onOpenMissionsTab: () -> Unit,
    onResolveRequest: (ApprovalRequest, Boolean, String) -> Unit,
    onClearSos: (ChildDevice) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    var showMessageDialog by remember { mutableStateOf(false) }

    val pendingRequests = ((requestsState as? UiState.Success)?.data ?: emptyList())
        .filter { it.parsedStatus == RequestStatus.PENDING }
    val allLogs = (usageLogsState as? UiState.Success)?.data ?: emptyList()
    val allAlerts = (alertsState as? UiState.Success)?.data ?: emptyList()
    val allTasks = (tasksState as? UiState.Success)?.data ?: emptyList()
    val submittedTasksCount = selectedDevice?.let { dev ->
        allTasks.count { it.deviceId == dev.id && it.parsedStatus == TaskStatus.SUBMITTED }
    } ?: 0
    val deviceLogs = if (selectedDevice != null) {
        allLogs.filter { it.deviceId == selectedDevice.id }
    } else emptyList()
    val todayLog = deviceLogs.firstOrNull { it.dayKey == SecurityUtils.todayKey() } ?: deviceLogs.lastOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when (devicesState) {
            is UiState.Loading -> item { LoadingStateCard("Menyambungkan perangkat anak...") }
            is UiState.Error -> item { ErrorStateCard(devicesState.message) }
            is UiState.Success -> {
                if (selectedDevice == null) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.PhonelinkSetup,
                            title = "Belum ada perangkat anak terhubung",
                            message = "Pasang JagaAnak di HP anak, pilih Mode Anak, lalu masukkan kode pairing ${family.pairingCode} untuk mulai memantau.",
                            actionLabel = "Lihat Kode Pairing",
                            onAction = onOpenSettings,
                        )
                    }
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    "KODE PAIRING KELUARGA",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = family.pairingCode,
                                    style = MaterialTheme.typography.displaySmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Bagikan hanya ke perangkat anak yang Anda izinkan.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                } else {
                    // Active SOS alert banner
                    if (selectedDevice.sosActive) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Warning,
                                        contentDescription = "Darurat SOS",
                                        tint = MaterialTheme.colorScheme.onError,
                                        modifier = Modifier.size(30.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "DARURAT SOS AKTIF!",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onError,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            "${selectedDevice.childName} • ${selectedDevice.locationLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onError.copy(alpha = 0.9f),
                                        )
                                    }
                                    FilledTonalButton(onClick = { onClearSos(selectedDevice) }) {
                                        Text("Selesai")
                                    }
                                }
                            }
                        }
                    }

                    // Hero status card with quota ring & quick controls
                    item {
                        HeroDeviceStatusCard(
                            device = selectedDevice,
                            onToggleLock = { onToggleLock(selectedDevice, "Dijeda dari beranda orang tua") },
                            onAddBonus = { onAddBonusMinutes(selectedDevice, 15) },
                            onOpenMirror = onOpenMirrorTab,
                        )
                    }

                    // Quick parent tools: Ring device, Send Message, Missions shortcut
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onTriggerRingDevice(selectedDevice) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("parent_ring_device_button"),
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Bunyikan", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showMessageDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("parent_send_message_button"),
                            ) {
                                Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Pesan", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onOpenMissionsTab,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("parent_missions_shortcut_button"),
                            ) {
                                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (submittedTasksCount > 0) "Misi ($submittedTasksCount)" else "Misi", maxLines = 1)
                            }
                        }
                    }

                    // Anti-bypass / low battery status banner
                    val missingPerms = buildList {
                        if (!selectedDevice.usageStatsReady) add("Statistik")
                        if (!selectedDevice.locationReady) add("Lokasi")
                        if (!selectedDevice.accessibilityReady) add("Aksesibilitas")
                        if (!selectedDevice.deviceAdminReady) add("Anti-Uninstall")
                    }
                    if (selectedDevice.batteryPercent <= 15 || missingPerms.isNotEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (selectedDevice.batteryPercent <= 15) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = if (selectedDevice.batteryPercent <= 15) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        if (selectedDevice.batteryPercent <= 15) {
                                            Text(
                                                "Baterai lemah (${selectedDevice.batteryPercent}%)",
                                                style = MaterialTheme.typography.titleSmall,
                                            )
                                        }
                                        if (missingPerms.isNotEmpty()) {
                                            Text(
                                                "Izin belum aktif: ${missingPerms.joinToString(", ")}",
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Pending approval requests (APK & Extra time)
                    item {
                        SectionHeader(
                            title = "Menunggu Persetujuan",
                            subtitle = if (pendingRequests.isEmpty()) "Tidak ada antrean saat ini" else "${pendingRequests.size} permintaan aktif",
                            trailing = {
                                TextButton(onClick = onOpenRulesTab) {
                                    Text("Kelola")
                                }
                            },
                        )
                    }

                    if (pendingRequests.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                    )
                                    Text(
                                        "Semua permintaan instal APK dan tambah waktu sudah ditangani.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        items(pendingRequests, key = { it.id }) { req ->
                            PendingRequestCard(
                                request = req,
                                onApprove = { onResolveRequest(req, true, "Disetujui orang tua") },
                                onReject = { onResolveRequest(req, false, "Ditolak orang tua") },
                            )
                        }
                    }

                    // Screen time chart & top apps
                    item {
                        val isWknd = SecurityUtils.isWeekend() && selectedDevice.weekendScheduleEnabled
                        SectionHeader(
                            title = "Laporan Waktu Layar",
                            subtitle = "7 hari terakhir vs batas ${if (isWknd) "akhir pekan " else ""}${SecurityUtils.formatMinutes(selectedDevice.activeDailyLimitMinutes)}",
                        )
                    }

                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                if (deviceLogs.isEmpty()) {
                                    Text(
                                        "Statistik harian akan otomatis terisi setelah izin Statistik Penggunaan aktif di perangkat ${selectedDevice.childName}.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    UsageBarChart(
                                        logs = deviceLogs,
                                        dailyLimitMinutes = selectedDevice.dailyLimitMinutes,
                                    )
                                }
                                if (todayLog != null && todayLog.topAppsSummary.isNotEmpty()) {
                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        "Aplikasi paling sering dipakai (${todayLog.dayKey})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    todayLog.topAppsSummary.take(5).forEach { summary ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .background(
                                                        MaterialTheme.colorScheme.primary,
                                                        RoundedCornerShape(50),
                                                    )
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Text(summary, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            ReportExportHelper.shareWeeklyPdfReport(
                                                context = context,
                                                family = family,
                                                device = selectedDevice,
                                                logs = allLogs,
                                                alerts = allAlerts,
                                                tasks = allTasks,
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("parent_export_pdf_button"),
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Ekspor PDF")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            ReportExportHelper.shareWeeklyTextReport(
                                                context = context,
                                                family = family,
                                                device = selectedDevice,
                                                logs = allLogs,
                                                alerts = allAlerts,
                                                tasks = allTasks,
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("parent_share_text_button"),
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Kirim Teks")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }

    if (showMessageDialog && selectedDevice != null) {
        SendParentMessageDialog(
            childName = selectedDevice.childName,
            onDismiss = { showMessageDialog = false },
            onSend = { msg ->
                onSendParentMessage(selectedDevice, msg)
                showMessageDialog = false
            },
        )
    }
}

@Composable
private fun HeroDeviceStatusCard(
    device: ChildDevice,
    onToggleLock: () -> Unit,
    onAddBonus: () -> Unit,
    onOpenMirror: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            MaterialTheme.colorScheme.surface,
                        )
                    )
                )
                .padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    LiveDot(
                        active = device.online,
                        label = if (device.online) "Terhubung • ${device.deviceModel}" else "Offline",
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = device.childName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Terpakai ${SecurityUtils.formatMinutes(device.usedMinutesToday)} dari ${SecurityUtils.formatMinutes(device.totalAllowedMinutes)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(
                            text = "${device.batteryPercent}%",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            icon = Icons.Rounded.BatteryChargingFull,
                        )
                        StatusPill(
                            text = if (device.insideSafeZone) "Zona Aman" else "Di Luar Zona",
                            containerColor = if (device.insideSafeZone) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                            contentColor = if (device.insideSafeZone) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                            icon = Icons.Rounded.LocationOn,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                QuotaRing(
                    usedMinutes = device.usedMinutesToday,
                    totalMinutes = device.totalAllowedMinutes,
                    locked = device.locked,
                    size = 112.dp,
                )
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onToggleLock,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (device.locked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("parent_pause_toggle_button"),
                ) {
                    Icon(
                        if (device.locked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (device.locked) "Buka" else "Jeda")
                }

                FilledTonalButton(
                    onClick = onAddBonus,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("parent_add_15_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("15 mnt")
                }

                OutlinedButton(
                    onClick = onOpenMirror,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("parent_view_screen_button"),
                ) {
                    Icon(Icons.Rounded.ScreenshotMonitor, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Layar")
                }
            }
        }
    }
}

@Composable
private fun PendingRequestCard(
    request: ApprovalRequest,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    val isApk = request.parsedType == RequestType.APK_INSTALL
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(
                    text = request.parsedType.label,
                    containerColor = if (isApk) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (isApk) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                    icon = if (isApk) Icons.Rounded.Download else Icons.Rounded.MoreTime,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = request.childName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(request.title, style = MaterialTheme.typography.titleMedium)
            if (request.packageName.isNotBlank()) {
                Text(
                    request.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (request.reason.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "\"${request.reason}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onReject,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tolak")
                }
                Button(
                    onClick = onApprove,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Setujui")
                }
            }
        }
    }
}

@Composable
private fun SendParentMessageDialog(
    childName: String,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit,
) {
    var message by remember { mutableStateOf("") }
    val presets = listOf(
        "Waktunya makan malam, taruh HP sebentar ya",
        "Jangan lupa kerjakan PR dulu",
        "Segera bersiap tidur ya",
        "Ayo pulang ke rumah sekarang",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kirim Pesan ke Layar $childName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Pesan akan langsung tampil mencolok di layar HP anak.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = message == preset,
                            onClick = { message = preset },
                            label = { Text(preset.take(22) + if (preset.length > 22) "..." else "") },
                        )
                    }
                }
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it.take(200) },
                    label = { Text("Isi pesan pengingat") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parent_message_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSend(message.trim()) },
                enabled = message.trim().isNotEmpty(),
                modifier = Modifier.testTag("parent_message_send_confirm"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Kirim")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
