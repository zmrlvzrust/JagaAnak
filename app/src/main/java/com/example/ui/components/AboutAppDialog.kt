package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFamily

private data class AboutFeature(
    val icon: ImageVector,
    val title: String,
    val description: String,
)

private val appFeatures = listOf(
    AboutFeature(
        Icons.Rounded.ScreenshotMonitor,
        "Pemantauan Layar Berizin",
        "Orang tua dapat melihat tampilan layar perangkat anak secara langsung setelah izin berbagi layar diaktifkan secara transparan di HP anak.",
    ),
    AboutFeature(
        Icons.Rounded.Timer,
        "Batas Waktu Harian & Bonus Cepat",
        "Atur kuota layar harian anak, pantau pemakaian dengan ring kuota, jeda perangkat seketika, atau berikan bonus waktu +15 menit.",
    ),
    AboutFeature(
        Icons.Rounded.Bedtime,
        "Jadwal Belajar, Tidur & Akhir Pekan",
        "Aktifkan jam belajar dan jam tidur otomatis serta atur batas waktu berbeda untuk hari sekolah (Senin–Jumat) dan akhir pekan (Sabtu–Minggu).",
    ),
    AboutFeature(
        Icons.Rounded.Download,
        "Persetujuan Instal APK",
        "Mendeteksi upaya pemasangan aplikasi/APK baru di perangkat anak sehingga harus mendapat persetujuan orang tua terlebih dahulu.",
    ),
    AboutFeature(
        Icons.Rounded.EmojiEvents,
        "Misi & Hadiah Waktu (Task-to-Earn)",
        "Orang tua dapat membuat misi harian (seperti merapikan kamar atau mengerjakan PR) yang otomatis memberi hadiah menit tambahan saat disetujui.",
    ),
    AboutFeature(
        Icons.Rounded.Block,
        "Batas & Blokir per Aplikasi",
        "Atur batas durasi harian atau blokir penuh aplikasi tertentu berdasarkan kategori seperti Game, Sosial, Video, dan Edukasi.",
    ),
    AboutFeature(
        Icons.Rounded.FilterAlt,
        "Filter Konten & Kata Kunci Aman",
        "Kelola daftar kata kunci atau domain yang diblokir untuk membantu melindungi anak dari konten yang tidak sesuai usia.",
    ),
    AboutFeature(
        Icons.Rounded.LocationOn,
        "GPS, Zona Aman & Riwayat Perjalanan",
        "Pantau lokasi terakhir anak, buat zona aman (Rumah/Sekolah) dengan peringatan otomatis saat keluar zona, serta lihat linimasa perpindahan lokasi.",
    ),
    AboutFeature(
        Icons.Rounded.Warning,
        "Tombol Darurat SOS",
        "Memungkinkan anak mengirim sinyal darurat instan beserta titik GPS terakhir langsung ke dashboard orang tua.",
    ),
    AboutFeature(
        Icons.Rounded.ChatBubbleOutline,
        "Pesan Pengingat Cepat",
        "Kirim pesan pengingat singkat dari HP orang tua yang langsung tampil mencolok di layar anak dengan tombol konfirmasi \"Sudah Dibaca\".",
    ),
    AboutFeature(
        Icons.Rounded.NotificationsActive,
        "Dering Pencari HP (Find Device)",
        "Bunyikan alarm dan getaran pada perangkat anak dari jarak jauh agar ponsel mudah ditemukan saat terselip.",
    ),
    AboutFeature(
        Icons.Rounded.BatteryAlert,
        "Peringatan Baterai & Anti-Bypass Izin",
        "Mengirim peringatan otomatis ketika baterai anak tersisa 15% atau jika ada izin perlindungan yang tiba-tiba dimatikan.",
    ),
    AboutFeature(
        Icons.Rounded.Lock,
        "Anti-Uninstall & PIN Orang Tua",
        "Dilengkapi Device Admin dan PIN terenkripsi agar anak tidak dapat mengubah pengaturan atau menghapus aplikasi tanpa izin orang tua.",
    ),
    AboutFeature(
        Icons.Rounded.PictureAsPdf,
        "Laporan 7 Hari & Ekspor PDF / Teks",
        "Menampilkan grafik pemakaian layar 7 hari terakhir beserta fitur berbagi ringkasan mingguan dalam format dokumen PDF atau teks.",
    ),
)

@Composable
fun AboutAppDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Shield,
                            contentDescription = "Logo JagaAnak",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column {
                    Text("Tentang JagaAnak", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Versi 1.0",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Author & Social Media Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                    )
                                )
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Column {
                                Text(
                                    "Author",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                                Text(
                                    "Ariel",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f)
                        )

                        SocialLinkRow(
                            icon = Icons.Rounded.CameraAlt,
                            platform = "Instagram",
                            handle = "@zmrlvz_",
                            onClick = { openOrCopySocial(context, "https://instagram.com/zmrlvz_", "@zmrlvz_") },
                        )
                        SocialLinkRow(
                            icon = Icons.Rounded.MusicNote,
                            platform = "TikTok",
                            handle = "@ariel.gh",
                            onClick = { openOrCopySocial(context, "https://www.tiktok.com/@ariel.gh", "@ariel.gh") },
                        )
                    }
                }

                // Short Description
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Tentang Aplikasi",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        "JagaAnak adalah aplikasi pendamping orang tua (parental control) untuk memantau dan membimbing kebiasaan digital anak secara aman, transparan, dan real-time. Satu aplikasi memiliki Mode Orang Tua dan Mode Anak yang saling terhubung melalui kode pairing keluarga serta dilindungi PIN.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                HorizontalDivider()

                // Feature Breakdown
                Text(
                    "Fitur & Penjelasan (${appFeatures.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    appFeatures.forEach { feat ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(32.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        feat.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    feat.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    feat.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("about_dialog_close_button"),
            ) {
                Text("Tutup")
            }
        },
    )
}

@Composable
private fun SocialLinkRow(
    icon: ImageVector,
    platform: String,
    handle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                icon,
                contentDescription = platform,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                platform,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                handle,
                style = MaterialTheme.typography.labelLarge,
                fontFamily = JetBrainsMonoFamily,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Icon(
            Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = "Buka $platform",
            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
            modifier = Modifier.size(16.dp),
        )
    }
}

private fun openOrCopySocial(context: Context, url: String, handle: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    } catch (_: Exception) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Akun Author JagaAnak", handle))
        Toast.makeText(context, "Username $handle disalin", Toast.LENGTH_SHORT).show()
    }
}
