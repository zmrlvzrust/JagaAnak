package com.example.ui.parent

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AlertSeverity
import com.example.data.ChildDevice
import com.example.data.GeofenceZone
import com.example.data.LocationLog
import com.example.data.SafetyAlert
import com.example.data.SecurityUtils
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ParentLocationScreen(
    selectedDevice: ChildDevice?,
    geofencesState: UiState<List<GeofenceZone>>,
    alertsState: UiState<List<SafetyAlert>>,
    locationLogsState: UiState<List<LocationLog>>,
    onTriggerRingDevice: (ChildDevice) -> Unit,
    onAddGeofence: (name: String, lat: Double, lng: Double, radiusMeters: Int) -> Unit,
    onToggleGeofence: (GeofenceZone) -> Unit,
    onDeleteGeofence: (String) -> Unit,
    onAcknowledgeAlert: (String) -> Unit,
    onClearSos: (ChildDevice) -> Unit,
) {
    var showAddZone by remember { mutableStateOf(false) }

    val zones = (geofencesState as? UiState.Success)?.data ?: emptyList()
    val alerts = (alertsState as? UiState.Success)?.data ?: emptyList()
    val locationLogs = ((locationLogsState as? UiState.Success)?.data ?: emptyList())
        .filter { selectedDevice == null || it.deviceId == selectedDevice.id }
        .take(15)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (selectedDevice == null) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.LocationOn,
                    title = "Belum ada lokasi perangkat anak",
                    message = "Setelah HP anak terhubung dan mengizinkan lokasi GPS, posisi serta zona aman akan tampil di sini.",
                )
            }
        } else {
            // Stylized Family Safe-Zone Radar Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(selectedDevice.childName, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    selectedDevice.locationLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusPill(
                                text = when {
                                    selectedDevice.sosActive -> "SOS AKTIF"
                                    selectedDevice.insideSafeZone -> "Zona Aman"
                                    else -> "Di Luar Zona"
                                },
                                containerColor = when {
                                    selectedDevice.sosActive || !selectedDevice.insideSafeZone -> MaterialTheme.colorScheme.errorContainer
                                    else -> MaterialTheme.colorScheme.secondaryContainer
                                },
                                contentColor = when {
                                    selectedDevice.sosActive || !selectedDevice.insideSafeZone -> MaterialTheme.colorScheme.onErrorContainer
                                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                icon = if (selectedDevice.sosActive) Icons.Rounded.Warning else Icons.Rounded.MyLocation,
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        FamilyLocationRadar(
                            device = selectedDevice,
                            zones = zones.filter { it.enabled },
                        )

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "GPS: ${String.format(Locale.US, "%.5f", selectedDevice.lastLat)}, ${String.format(Locale.US, "%.5f", selectedDevice.lastLng)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (selectedDevice.sosActive) {
                                FilledTonalButton(onClick = { onClearSos(selectedDevice) }) {
                                    Text("Tandai SOS Selesai")
                                }
                            } else {
                                FilledTonalButton(onClick = { onTriggerRingDevice(selectedDevice) }) {
                                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Bunyikan HP")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Geofence zones
        item {
            SectionHeader(
                title = "Zona Aman (Geofencing)",
                subtitle = "${zones.size} zona terdaftar",
                trailing = {
                    Button(onClick = { showAddZone = true }, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tambah")
                    }
                },
            )
        }

        if (zones.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.AddLocationAlt,
                    title = "Belum ada zona aman",
                    message = "Tambahkan zona Rumah atau Sekolah agar Anda mendapat peringatan bila anak keluar dari radius aman.",
                    actionLabel = "Tambah Zona Aman",
                    onAction = { showAddZone = true },
                )
            }
        } else {
            items(zones, key = { it.id }) { zone ->
                val distMeters = selectedDevice?.let {
                    SecurityUtils.distanceMeters(it.lastLat, it.lastLng, zone.latitude, zone.longitude).toInt()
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
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(zone.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Radius ${zone.radiusMeters} m" + (if (distMeters != null) " • Jarak ${distMeters} m" else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = zone.enabled, onCheckedChange = { onToggleGeofence(zone) })
                        IconButton(onClick = { onDeleteGeofence(zone.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus zona ${zone.name}")
                        }
                    }
                }
            }
        }

        // Location History Timeline
        item {
            SectionHeader(
                title = "Riwayat Perjalanan & Zona",
                subtitle = if (locationLogs.isEmpty()) "Otomatis tercatat saat anak berpindah" else "${locationLogs.size} catatan terbaru",
            )
        }

        if (locationLogs.isEmpty()) {
            item {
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
                        Icon(Icons.Rounded.Timeline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            "Jejak masuk/keluar zona aman dan perpindahan lokasi >80 m akan muncul berurutan di sini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        locationLogs.forEachIndexed { idx, log ->
                            val dotColor = if (log.insideSafeZone) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                            val timeLabel = SecurityUtils.formatDayTime(log.createdAt?.toDate()).ifBlank { "Baru saja" }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .background(dotColor, RoundedCornerShape(50))
                                    )
                                    if (idx < locationLogs.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .width(2.dp)
                                                .height(28.dp)
                                                .background(MaterialTheme.colorScheme.outlineVariant)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(log.eventLabel, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${timeLabel} • ${String.format(Locale.US, "%.4f", log.latitude)}, ${String.format(Locale.US, "%.4f", log.longitude)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Safety Alerts & SOS Log
        item {
            SectionHeader(
                title = "Riwayat Peringatan & SOS",
                subtitle = "${alerts.count { !it.acknowledged }} belum dibaca",
            )
        }

        if (alerts.isEmpty()) {
            item {
                Text(
                    "Belum ada peringatan SOS, keluar zona aman, atau upaya instal APK.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(alerts, key = { it.id }) { alert ->
                val isHigh = alert.parsedSeverity == AlertSeverity.HIGH
                val timeText = alert.createdAt?.toDate()?.let {
                    SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(it)
                } ?: ""
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (!alert.acknowledged && isHigh) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            if (isHigh) Icons.Rounded.Warning else Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (isHigh) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(alert.title, style = MaterialTheme.typography.titleSmall)
                            Text(alert.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (timeText.isNotBlank()) {
                                Text(timeText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (!alert.acknowledged) {
                            IconButton(onClick = { onAcknowledgeAlert(alert.id) }) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Tandai dibaca", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showAddZone) {
        AddGeofenceDialog(
            defaultLat = selectedDevice?.lastLat ?: -6.2088,
            defaultLng = selectedDevice?.lastLng ?: 106.8456,
            onDismiss = { showAddZone = false },
            onSave = { name, lat, lng, radius ->
                onAddGeofence(name, lat, lng, radius)
                showAddZone = false
            },
        )
    }
}

@Composable
private fun FamilyLocationRadar(
    device: ChildDevice,
    zones: List<GeofenceZone>,
) {
    val bgColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    val ringColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
    val zoneFill = MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
    val zoneStroke = MaterialTheme.colorScheme.secondary
    val pinColor = if (device.sosActive || !device.insideSafeZone) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .background(bgColor, RoundedCornerShape(18.dp)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = minOf(size.width, size.height) * 0.44f

            // Radar rings
            listOf(0.35f, 0.68f, 1f).forEach { factor ->
                drawCircle(color = ringColor, radius = maxR * factor, center = center, style = Stroke(width = 2f))
            }

            // Active safe zones plotted around center
            zones.forEachIndexed { idx, z ->
                val dist = SecurityUtils.distanceMeters(device.lastLat, device.lastLng, z.latitude, z.longitude)
                val angle = (idx * 1.45) + 0.5
                val offsetR = (dist / 1200.0).coerceIn(0.0, 0.72).toFloat() * maxR
                val zCenter = Offset(
                    center.x + cos(angle).toFloat() * offsetR,
                    center.y + sin(angle).toFloat() * offsetR,
                )
                val zr = (z.radiusMeters / 900f).coerceIn(0.24f, 0.6f) * maxR
                drawCircle(color = zoneFill, radius = zr, center = zCenter)
                drawCircle(color = zoneStroke, radius = zr, center = zCenter, style = Stroke(width = 3f))
            }

            // Child pin at center
            drawCircle(color = pinColor.copy(alpha = 0.22f), radius = 24f, center = center)
            drawCircle(color = Color.White, radius = 13f, center = center)
            drawCircle(color = pinColor, radius = 9f, center = center)
        }
    }
}

@Composable
private fun AddGeofenceDialog(
    defaultLat: Double,
    defaultLng: Double,
    onDismiss: () -> Unit,
    onSave: (String, Double, Double, Int) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var latText by remember { mutableStateOf(String.format(Locale.US, "%.5f", defaultLat)) }
    var lngText by remember { mutableStateOf(String.format(Locale.US, "%.5f", defaultLng)) }
    var radiusText by remember { mutableStateOf("250") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Zona Aman") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Nama Zona") },
                    placeholder = { Text("Rumah / Sekolah") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it },
                        label = { Text("Latitude") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = lngText,
                        onValueChange = { lngText = it },
                        label = { Text("Longitude") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = radiusText,
                    onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 4) radiusText = it },
                    label = { Text("Radius Aman (meter, 50–5000)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val lat = latText.toDoubleOrNull() ?: defaultLat
                    val lng = lngText.toDoubleOrNull() ?: defaultLng
                    val r = (radiusText.toIntOrNull() ?: 250).coerceIn(50, 5000)
                    onSave(name.trim(), lat, lng, r)
                },
                enabled = name.trim().isNotEmpty(),
            ) {
                Text("Simpan Zona")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
