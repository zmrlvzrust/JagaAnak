package com.example.ui.child

import android.Manifest
import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.MoreTime
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ApprovalRequest
import com.example.data.ChildDevice
import com.example.data.Family
import com.example.data.FamilyTask
import com.example.data.RequestStatus
import com.example.data.SecurityUtils
import com.example.data.TaskStatus
import com.example.data.UiState
import com.example.system.ApkGuardAccessibilityService
import com.example.system.DeviceAlarmHelper
import com.example.system.DeviceProtectionHelper
import com.example.system.ScreenMirrorService
import com.example.ui.components.AboutAppDialog
import com.example.ui.components.LiveDot
import com.example.ui.components.PinVerificationDialog
import com.example.ui.components.QuotaRing
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import kotlinx.coroutines.delay

@Composable
fun ChildHomeScreen(
    family: Family,
    device: ChildDevice?,
    requestsState: UiState<List<ApprovalRequest>>,
    tasksState: UiState<List<FamilyTask>>,
    snackbarHostState: SnackbarHostState,
    onSubmitExtraTime: (minutes: Int, reason: String) -> Unit,
    onSubmitApkRequest: (appName: String, packageName: String, reason: String) -> Unit,
    onSubmitTaskDone: (FamilyTask) -> Unit,
    onMarkMessageRead: (ChildDevice) -> Unit,
    onStopRingDevice: (ChildDevice) -> Unit,
    onTriggerSos: (Context) -> Unit,
    onSyncTelemetry: (Context, Boolean) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onSwitchRole: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val mirroringActive by ScreenMirrorService.mirroringActive.collectAsStateWithLifecycle()
    val detectedInstall by ApkGuardAccessibilityService.lastInstallEvent.collectAsStateWithLifecycle()

    var showExtraTimeDialog by remember { mutableStateOf(false) }
    var showApkDialog by remember { mutableStateOf(false) }
    var showSosConfirm by remember { mutableStateOf(false) }
    var showParentMenuPin by remember { mutableStateOf(false) }
    var showParentMenu by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var protectionStatus by remember { mutableStateOf(DeviceProtectionHelper.checkStatus(context)) }

    // Runtime permissions launchers
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        protectionStatus = DeviceProtectionHelper.checkStatus(context)
        onSyncTelemetry(context, mirroringActive)
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        protectionStatus = DeviceProtectionHelper.checkStatus(context)
    }
    val adminLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        protectionStatus = DeviceProtectionHelper.checkStatus(context)
        onSyncTelemetry(context, mirroringActive)
    }
    val mirrorLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val data = res.data
        if (res.resultCode == Activity.RESULT_OK && data != null && device != null) {
            ScreenMirrorService.start(context, res.resultCode, data, family.id, device.id)
            onSyncTelemetry(context, true)
        }
    }

    // Periodic telemetry sync while active
    LaunchedEffect(device?.id, mirroringActive) {
        if (device != null) {
            while (true) {
                protectionStatus = DeviceProtectionHelper.checkStatus(context)
                onSyncTelemetry(context, mirroringActive)
                delay(45_000L)
            }
        }
    }

    // Find Device alarm handling
    val isRingRequested = device?.ringRequested == true
    LaunchedEffect(isRingRequested) {
        if (isRingRequested) {
            DeviceAlarmHelper.startRinging(context)
        } else {
            DeviceAlarmHelper.stopRinging()
        }
    }
    DisposableEffect(Unit) {
        onDispose { DeviceAlarmHelper.stopRinging() }
    }

    val effectiveBedtime = device?.let { SecurityUtils.effectiveBedtime(it) }
    val isWeekendMode = device?.let { it.weekendScheduleEnabled && SecurityUtils.isWeekend() } == true
    val isBedtimeNow = device != null && effectiveBedtime != null && device.bedtimeEnabled &&
        SecurityUtils.isWithinSchedule(effectiveBedtime.first, effectiveBedtime.second)
    val isStudyNow = device?.let { it.studyEnabled && SecurityUtils.isWithinSchedule(it.studyStart, it.studyEnd) } == true
    val isOverLimit = device?.let { it.usedMinutesToday >= it.totalAllowedMinutes } == true
    val isRestricted = device?.locked == true || isBedtimeNow || isOverLimit
    val restrictionReason = when {
        device?.locked == true -> device.lockReason.ifBlank { "Perangkat sedang dijeda oleh orang tua" }
        isBedtimeNow && effectiveBedtime != null -> "Sekarang Jam Tidur (${effectiveBedtime.first}–${effectiveBedtime.second})"
        isOverLimit -> "Kuota waktu layar hari ini sudah habis"
        isStudyNow -> "Mode Jam Belajar aktif (${device?.studyStart}–${device?.studyEnd})"
        isWeekendMode -> "Jadwal Akhir Pekan aktif"
        else -> ""
    }

    val myRequests = ((requestsState as? UiState.Success)?.data ?: emptyList())
        .filter { device == null || it.deviceId == device.id }
    val myTasks = ((tasksState as? UiState.Success)?.data ?: emptyList())
        .filter { device == null || it.deviceId == device.id }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.background,
                        )
                    )
                )
                .padding(innerPadding),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Header with transparent mirroring indicator + PIN-locked Parent Menu
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = device?.childName ?: "Mode Anak",
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = family.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        IconButton(
                            onClick = { showParentMenuPin = true },
                            modifier = Modifier.testTag("child_parent_menu_button"),
                        ) {
                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = "Menu Orang Tua (PIN)")
                        }
                    }
                }

                // Transparent active mirroring chip
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (mirroringActive) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            LiveDot(
                                active = mirroringActive,
                                label = if (mirroringActive) "Berbagi layar diizinkan & aktif" else "Berbagi layar belum aktif",
                            )
                            TextButton(
                                onClick = {
                                    if (mirroringActive) {
                                        ScreenMirrorService.stop(context)
                                    } else if (device != null) {
                                        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                        mirrorLauncher.launch(mgr.createScreenCaptureIntent())
                                    }
                                },
                                modifier = Modifier.testTag("child_mirror_toggle_button"),
                            ) {
                                Text(if (mirroringActive) "Hentikan" else "Izinkan")
                            }
                        }
                    }
                }

                // Unread quick reminder message from parent
                if (device != null && device.hasUnreadParentMessage) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("child_parent_message_banner"),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Text(
                                        "Pesan dari Orang Tua",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                }
                                Text(
                                    device.parentMessage,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Button(
                                    onClick = { onMarkMessageRead(device) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.onPrimary,
                                        contentColor = MaterialTheme.colorScheme.primary,
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("child_message_read_button"),
                                ) {
                                    Icon(Icons.Rounded.MarkChatRead, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Sudah Dibaca")
                                }
                            }
                        }
                    }
                }

                // Detected APK install banner from AccessibilityService
                if (detectedInstall != null && device?.apkApprovalRequired == true) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "Perlu Persetujuan Orang Tua",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                                Text(
                                    "Terdeteksi upaya instalasi aplikasi: ${detectedInstall!!.label}. Ajukan izin ke orang tua terlebih dahulu.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        onSubmitApkRequest(
                                            detectedInstall!!.label,
                                            detectedInstall!!.packageName,
                                            "Terdeteksi saat membuka penginstal aplikasi",
                                        )
                                        ApkGuardAccessibilityService.consumeLastEvent()
                                    }) {
                                        Text("Ajukan Izin")
                                    }
                                    TextButton(onClick = { ApkGuardAccessibilityService.consumeLastEvent() }) {
                                        Text("Tutup")
                                    }
                                }
                            }
                        }
                    }
                }

                // Big kid-friendly Quota Ring card
                item {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = if (isRestricted) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            QuotaRing(
                                usedMinutes = device?.usedMinutesToday ?: 0,
                                totalMinutes = device?.totalAllowedMinutes ?: 120,
                                locked = isRestricted,
                                size = 156.dp,
                                strokeWidth = 14.dp,
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = when {
                                    isRestricted -> "Waktunya Istirahat Dulu"
                                    isStudyNow -> "Semangat Belajar!"
                                    else -> "Sisa Waktu Layar Hari Ini"
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = if (isRestricted) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                            )
                            if (restrictionReason.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = restrictionReason,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center,
                                    color = if (isRestricted) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else if (device != null) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Terpakai ${SecurityUtils.formatMinutes(device.usedMinutesToday)} dari ${SecurityUtils.formatMinutes(device.totalAllowedMinutes)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Quick actions: Extra time, APK request, Emergency SOS
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = { showExtraTimeDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("child_request_time_button"),
                        ) {
                            Icon(Icons.Rounded.MoreTime, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Minta Waktu")
                        }
                        FilledTonalButton(
                            onClick = { showApkDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("child_request_apk_button"),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Izin APK")
                        }
                    }
                }

                item {
                    Button(
                        onClick = { showSosConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("child_sos_button"),
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("TOMBOL DARURAT SOS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }

                // Task-to-Earn Missions for Child
                if (myTasks.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "Misi Hari Ini",
                            subtitle = "Selesaikan misi untuk tambahan waktu layar",
                        )
                    }
                    items(myTasks.take(6), key = { "task_${it.id}" }) { task ->
                        val (bg, fg) = when (task.parsedStatus) {
                            TaskStatus.OPEN -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                            TaskStatus.SUBMITTED -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                            TaskStatus.APPROVED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                            TaskStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = if (task.parsedStatus == TaskStatus.APPROVED) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(task.title, style = MaterialTheme.typography.titleSmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Star, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(14.dp))
                                        Text(
                                            "+${task.rewardMinutes} menit",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                    if (task.description.isNotBlank()) {
                                        Text(task.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (task.parsedStatus == TaskStatus.OPEN || task.parsedStatus == TaskStatus.REJECTED) {
                                    FilledTonalButton(
                                        onClick = { onSubmitTaskDone(task) },
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Text("Selesai")
                                    }
                                } else {
                                    StatusPill(task.parsedStatus.label, bg, fg)
                                }
                            }
                        }
                    }
                }

                // Device permissions & protection checklist
                item {
                    SectionHeader(
                        title = "Perlindungan & Izin Perangkat",
                        subtitle = "Aktifkan semua izin saat setup di HP anak",
                        trailing = {
                            IconButton(onClick = {
                                protectionStatus = DeviceProtectionHelper.checkStatus(context)
                                onSyncTelemetry(context, mirroringActive)
                            }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Perbarui status izin")
                            }
                        },
                    )
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            PermissionRow(
                                label = "Statistik Penggunaan",
                                subtitle = "Mengukur waktu layar & aplikasi",
                                ready = protectionStatus.usageStatsReady,
                                onEnable = { DeviceProtectionHelper.openUsageAccessSettings(context) },
                            )
                            PermissionRow(
                                label = "Lokasi GPS",
                                subtitle = "Zona aman & darurat SOS",
                                ready = protectionStatus.locationReady,
                                onEnable = {
                                    locationLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                        )
                                    )
                                },
                            )
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                PermissionRow(
                                    label = "Notifikasi Sistem",
                                    subtitle = "Diperlukan untuk layanan aktif",
                                    ready = protectionStatus.notificationReady,
                                    onEnable = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                )
                            }
                            PermissionRow(
                                label = "Aksesibilitas (Blokir APK)",
                                subtitle = "Mendeteksi instalasi aplikasi baru",
                                ready = protectionStatus.accessibilityReady,
                                onEnable = { DeviceProtectionHelper.openAccessibilitySettings(context) },
                            )
                            PermissionRow(
                                label = "Device Admin (Anti-Uninstall)",
                                subtitle = "Mencegah hapus aplikasi tanpa PIN",
                                ready = protectionStatus.deviceAdminReady,
                                onEnable = {
                                    adminLauncher.launch(DeviceProtectionHelper.createDeviceAdminIntent(context))
                                },
                            )
                            PermissionRow(
                                label = "Izin Berbagi Layar",
                                subtitle = "MediaProjection untuk pemantauan orang tua",
                                ready = mirroringActive,
                                onEnable = {
                                    if (device != null) {
                                        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                        mirrorLauncher.launch(mgr.createScreenCaptureIntent())
                                    }
                                },
                            )
                        }
                    }
                }

                // My requests status list
                if (myRequests.isNotEmpty()) {
                    item {
                        SectionHeader(title = "Status Permintaan Saya")
                    }
                    items(myRequests.take(5), key = { it.id }) { req ->
                        val (bg, fg) = when (req.parsedStatus) {
                            RequestStatus.PENDING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                            RequestStatus.APPROVED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                            RequestStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(req.title, style = MaterialTheme.typography.titleSmall)
                                    if (req.parentNote.isNotBlank()) {
                                        Text(req.parentNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                StatusPill(req.parsedStatus.label, bg, fg)
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }

    if (showExtraTimeDialog) {
        ExtraTimeRequestDialog(
            onDismiss = { showExtraTimeDialog = false },
            onSubmit = { mins, reason ->
                onSubmitExtraTime(mins, reason)
                showExtraTimeDialog = false
            },
        )
    }

    if (showApkDialog) {
        ApkRequestDialog(
            onDismiss = { showApkDialog = false },
            onSubmit = { name, pkg, reason ->
                onSubmitApkRequest(name, pkg, reason)
                showApkDialog = false
            },
        )
    }

    if (showSosConfirm) {
        AlertDialog(
            onDismissRequest = { showSosConfirm = false },
            icon = { Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Kirim Sinyal Darurat SOS?") },
            text = { Text("Orang tua akan segera menerima peringatan darurat beserta lokasi GPS terakhir perangkat ini.") },
            confirmButton = {
                Button(
                    onClick = {
                        showSosConfirm = false
                        onTriggerSos(context)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Kirim SOS Sekarang")
                }
            },
            dismissButton = { TextButton(onClick = { showSosConfirm = false }) { Text("Batal") } },
        )
    }

    if (showParentMenuPin) {
        PinVerificationDialog(
            title = "Menu Orang Tua",
            subtitle = "Masukkan PIN orang tua untuk membuka pengaturan atau mengganti mode perangkat.",
            onDismiss = { showParentMenuPin = false },
            onVerify = onVerifyPin,
            onSuccess = {
                showParentMenuPin = false
                showParentMenu = true
            },
        )
    }

    if (showParentMenu) {
        AlertDialog(
            onDismissRequest = { showParentMenu = false },
            icon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Pengaturan Terlindungi PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Keluarga: ${family.name}\nKode Pairing: ${family.pairingCode}", style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(
                        onClick = {
                            showParentMenu = false
                            showAbout = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Tentang Aplikasi")
                    }
                    OutlinedButton(
                        onClick = {
                            showParentMenu = false
                            onSwitchRole()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Kembali ke Pilihan Mode")
                    }
                    TextButton(
                        onClick = {
                            showParentMenu = false
                            ScreenMirrorService.stop(context)
                            onSignOut()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Keluar Akun Google", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showParentMenu = false }) { Text("Tutup") } },
        )
    }

    if (isRingRequested && device != null) {
        AlertDialog(
            onDismissRequest = {},
            icon = {
                Icon(
                    Icons.Rounded.NotificationsActive,
                    contentDescription = "Dering Pencari HP",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(36.dp),
                )
            },
            title = { Text("HP Sedang Dicari Orang Tua", textAlign = TextAlign.Center) },
            text = {
                Text(
                    "Orang tua menekan tombol Bunyikan HP agar perangkat ini mudah ditemukan. Ketuk tombol di bawah untuk menghentikan dering.",
                    textAlign = TextAlign.Center,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        DeviceAlarmHelper.stopRinging()
                        onStopRingDevice(device)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("child_stop_ring_button"),
                ) {
                    Text("Hentikan Dering")
                }
            },
        )
    }

    if (showAbout) {
        AboutAppDialog(onDismiss = { showAbout = false })
    }
}

@Composable
private fun PermissionRow(
    label: String,
    subtitle: String,
    ready: Boolean,
    onEnable: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = if (ready) Icons.Rounded.CheckCircle else Icons.Rounded.ScreenshotMonitor,
                    contentDescription = null,
                    tint = if (ready) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(label, style = MaterialTheme.typography.titleSmall)
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (ready) {
            StatusPill(
                "Aktif",
                MaterialTheme.colorScheme.secondaryContainer,
                MaterialTheme.colorScheme.onSecondaryContainer,
            )
        } else {
            TextButton(onClick = onEnable) { Text("Aktifkan") }
        }
    }
}

@Composable
private fun ExtraTimeRequestDialog(
    onDismiss: () -> Unit,
    onSubmit: (Int, String) -> Unit,
) {
    var minutes by remember { mutableStateOf(15) }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Minta Tambah Waktu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 45).forEach { m ->
                        if (minutes == m) {
                            Button(onClick = { minutes = m }, modifier = Modifier.weight(1f)) { Text("+${m}m") }
                        } else {
                            OutlinedButton(onClick = { minutes = m }, modifier = Modifier.weight(1f)) { Text("+${m}m") }
                        }
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(200) },
                    label = { Text("Alasan singkat") },
                    placeholder = { Text("Mis. Menyelesaikan PR") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(minutes, reason.trim()) }) { Text("Kirim") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun ApkRequestDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String, String) -> Unit,
) {
    var appName by remember { mutableStateOf("") }
    var pkg by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajukan Instal Aplikasi / APK") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = appName,
                    onValueChange = { appName = it.take(80) },
                    label = { Text("Nama Aplikasi") },
                    placeholder = { Text("Mis. Duolingo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = pkg,
                    onValueChange = { pkg = it.take(160) },
                    label = { Text("Paket / Sumber (Opsional)") },
                    placeholder = { Text("com.duolingo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(200) },
                    label = { Text("Alasan meminta aplikasi ini") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(appName.trim(), pkg.trim(), reason.trim()) },
                enabled = appName.trim().isNotEmpty(),
            ) {
                Text("Kirim Izin")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
