package com.example.ui.parent

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.ChildDevice
import com.example.data.MirrorSession
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LiveDot
import com.example.ui.components.LoadingStateCard
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ParentMirrorScreen(
    selectedDevice: ChildDevice?,
    mirrorSessionState: UiState<MirrorSession?>,
    onViewerChanged: (Boolean) -> Unit,
    onToggleLock: (ChildDevice, String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var expandedView by remember { mutableStateOf(false) }

    // Tell the child's authorized MediaProjection service that parent is quietly viewing
    DisposableEffect(selectedDevice?.id) {
        if (selectedDevice != null) {
            onViewerChanged(true)
        }
        onDispose {
            if (selectedDevice != null) {
                onViewerChanged(false)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (selectedDevice == null) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.PhonelinkSetup,
                    title = "Belum ada perangkat untuk dipantau",
                    message = "Hubungkan perangkat anak terlebih dahulu agar sesi mirroring layar yang sudah diizinkan muncul di sini.",
                    actionLabel = "Lihat Kode Pairing",
                    onAction = onOpenSettings,
                )
            }
            return@LazyColumn
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Layar ${selectedDevice.childName}",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = "Pemantauan langsung tanpa mengganggu layar anak",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { expandedView = !expandedView }) {
                    Icon(
                        if (expandedView) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = "Ubah ukuran tampilan",
                    )
                }
            }
        }

        when (mirrorSessionState) {
            is UiState.Loading -> item { LoadingStateCard("Menunggu sinyal layar...") }
            is UiState.Error -> item { ErrorStateCard(mirrorSessionState.message) }
            is UiState.Success -> {
                val session = mirrorSessionState.data
                item {
                    val bitmap = remember(session?.frameBase64, session?.frameSeq) {
                        val b64 = session?.frameBase64.orEmpty()
                        if (b64.isBlank()) null
                        else try {
                            val bytes = Base64.decode(b64, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        } catch (_: Exception) {
                            null
                        }
                    }
                    val lastTimeText = remember(session?.updatedAt) {
                        session?.updatedAt?.toDate()?.let {
                            SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(it)
                        } ?: "-"
                    }

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xFF0E1717),
                        tonalElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LiveDot(
                                    active = session?.streaming == true && session.permissionGranted,
                                    label = when {
                                        session?.streaming == true && session.permissionGranted -> "Live • Frame #${session.frameSeq}"
                                        session?.permissionGranted == true -> "Menunggu frame..."
                                        else -> "Belum aktif"
                                    },
                                )
                                Text(
                                    text = "Update: $lastTimeText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFA6BFBD),
                                )
                            }

                            Spacer(Modifier.height(10.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(if (expandedView) 1f else 0.72f)
                                    .aspectRatio(9f / 16f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xFF162424)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (bitmap != null && session?.permissionGranted == true) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = "Tampilan layar ${selectedDevice.childName}",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ScreenshotMonitor,
                                            contentDescription = null,
                                            tint = Color(0xFF6DD5D3),
                                            modifier = Modifier.size(44.dp),
                                        )
                                        Text(
                                            text = session?.statusMessage ?: "Sesi berbagi layar belum dimulai di perangkat anak.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color(0xFFE6F1F0),
                                            textAlign = TextAlign.Center,
                                        )
                                        Text(
                                            text = "Buka JagaAnak di HP ${selectedDevice.childName} → tekan \"Aktifkan Izin Berbagi Layar\".",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFA6BFBD),
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            Button(
                                onClick = { onToggleLock(selectedDevice, "Dijeda saat pemantauan layar") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selectedDevice.locked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    if (selectedDevice.locked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(if (selectedDevice.locked) "Buka Kunci HP Anak" else "Jeda HP Anak Sekarang")
                            }
                        }
                    }
                }
            }
        }

        // Honest Android MediaProjection transparency notice
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Catatan Keamanan Sistem Android",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "Android mewajibkan izin MediaProjection dan notifikasi aktif di HP anak saat berbagi layar berjalan. Setelah diizinkan, Anda dapat memantau layar dari tab ini kapan saja tanpa mengirim popup tambahan ke anak.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
        }
    }
}
