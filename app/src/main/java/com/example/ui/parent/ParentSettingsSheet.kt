package com.example.ui.parent

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.ChildDevice
import com.example.data.Family
import com.example.ui.components.AboutAppDialog
import com.example.ui.components.PinVerificationDialog
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun ParentSettingsDialog(
    family: Family,
    devices: List<ChildDevice>,
    onDismiss: () -> Unit,
    onRegenerateCode: () -> Unit,
    onUpdatePin: (String) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onSwitchRole: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    var showChangePin by remember { mutableStateOf(false) }
    var showPinForSwitch by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var newPin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pengaturan Keluarga") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "Kode Pairing Perangkat Anak",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = family.pairingCode,
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Row {
                                IconButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Kode JagaAnak", family.pairingCode))
                                    Toast.makeText(context, "Kode disalin", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Salin kode")
                                }
                                IconButton(onClick = onRegenerateCode) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Buat kode baru")
                                }
                            }
                        }
                        Text(
                            "${devices.size} perangkat anak terhubung",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }

                if (showChangePin) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) newPin = it },
                        label = { Text("PIN Orang Tua Baru (4–6 digit)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            onUpdatePin(newPin)
                            newPin = ""
                            showChangePin = false
                        },
                        enabled = newPin.length in 4..6,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Simpan PIN Baru")
                    }
                } else {
                    OutlinedButton(
                        onClick = { showChangePin = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Ubah PIN Orang Tua")
                    }
                }

                HorizontalDivider()

                OutlinedButton(
                    onClick = { showAbout = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Tentang Aplikasi")
                }

                OutlinedButton(
                    onClick = { showPinForSwitch = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Ganti Mode Perangkat")
                }

                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Keluar Akun Google", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        },
    )

    if (showPinForSwitch) {
        PinVerificationDialog(
            title = "Verifikasi PIN",
            subtitle = "Masukkan PIN orang tua untuk mengganti mode perangkat ini.",
            onDismiss = { showPinForSwitch = false },
            onVerify = onVerifyPin,
            onSuccess = {
                showPinForSwitch = false
                onSwitchRole()
            },
        )
    }

    if (showAbout) {
        AboutAppDialog(onDismiss = { showAbout = false })
    }
}
