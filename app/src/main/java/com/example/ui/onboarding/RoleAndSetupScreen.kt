package com.example.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Family
import com.example.ui.components.AboutAppDialog

private enum class OnboardingStep { CHOOSE_ROLE, SETUP_PARENT, PAIR_CHILD }

@Composable
fun RoleAndSetupScreen(
    existingFamilies: List<Family>,
    userEmail: String,
    busy: Boolean,
    onCreateParentFamily: (name: String, pin: String) -> Unit,
    onOpenExistingFamilyAsParent: (Family) -> Unit,
    onPairChildDevice: (code: String, childName: String) -> Unit,
    onSignOut: () -> Unit,
) {
    var step by remember { mutableStateOf(OnboardingStep.CHOOSE_ROLE) }
    var showAbout by remember { mutableStateOf(false) }

    BackHandler(enabled = step != OnboardingStep.CHOOSE_ROLE) {
        step = OnboardingStep.CHOOSE_ROLE
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        MaterialTheme.colorScheme.background,
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 540.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (step != OnboardingStep.CHOOSE_ROLE) {
                    IconButton(onClick = { step = OnboardingStep.CHOOSE_ROLE }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("JagaAnak", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
                TextButton(onClick = onSignOut) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Keluar")
                }
            }

            Spacer(Modifier.height(10.dp))

            AnimatedContent(targetState = step, label = "onboarding_step") { current ->
                when (current) {
                    OnboardingStep.CHOOSE_ROLE -> ChooseRoleContent(
                        existingFamilies = existingFamilies,
                        userEmail = userEmail,
                        onPickParent = { step = OnboardingStep.SETUP_PARENT },
                        onPickChild = { step = OnboardingStep.PAIR_CHILD },
                        onSelectExistingParent = onOpenExistingFamilyAsParent,
                    )
                    OnboardingStep.SETUP_PARENT -> SetupParentContent(
                        busy = busy,
                        onCreateFamily = onCreateParentFamily,
                    )
                    OnboardingStep.PAIR_CHILD -> PairChildContent(
                        busy = busy,
                        onPair = onPairChildDevice,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            TextButton(
                onClick = { showAbout = true },
                modifier = Modifier.testTag("onboarding_about_button"),
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Tentang Aplikasi")
            }
        }
    }

    if (showAbout) {
        AboutAppDialog(onDismiss = { showAbout = false })
    }
}

@Composable
private fun ChooseRoleContent(
    existingFamilies: List<Family>,
    userEmail: String,
    onPickParent: () -> Unit,
    onPickChild: () -> Unit,
    onSelectExistingParent: (Family) -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_pairing_guide_1798486397512)
    } else null

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            AsyncImage(
                model = R.drawable.img_pairing_guide_1798486397512,
                contentDescription = "Ilustrasi menghubungkan HP orang tua dan anak",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(24.dp)),
            )
        }

        Spacer(Modifier.height(20.dp))
        Text(
            text = "Pilih peran perangkat ini",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Masuk sebagai $userEmail",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(20.dp))

        RoleCard(
            icon = Icons.Rounded.FamilyRestroom,
            title = "Mode Orang Tua",
            description = "Pantau layar yang diizinkan, atur batas waktu, setujui APK, dan cek lokasi anak.",
            onClick = onPickParent,
            testTag = "select_parent_mode_card",
        )
        Spacer(Modifier.height(12.dp))
        RoleCard(
            icon = Icons.Rounded.ChildCare,
            title = "Mode Anak",
            description = "Hubungkan HP ini dengan kode pairing dari HP orang tua. Pengaturan dikunci PIN.",
            onClick = onPickChild,
            testTag = "select_child_mode_card",
        )

        if (existingFamilies.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Text(
                text = "Keluarga yang sudah terhubung",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            existingFamilies.forEach { fam ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(fam.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Kode: ${fam.pairingCode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        OutlinedButton(onClick = { onSelectExistingParent(fam) }) {
                            Text("Buka")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleCard(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(52.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SetupParentContent(
    busy: Boolean,
    onCreateFamily: (String, String) -> Unit,
) {
    var familyName by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var pinConfirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Buat Grup Keluarga", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Setelah dibuat, Anda akan menerima Kode Pairing 6 karakter untuk menghubungkan perangkat anak.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = familyName,
            onValueChange = { familyName = it.take(60); error = null },
            label = { Text("Nama Keluarga") },
            placeholder = { Text("Mis. Keluarga Santoso") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("family_name_input"),
        )
        OutlinedTextField(
            value = pin,
            onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) { pin = it; error = null } },
            label = { Text("Buat PIN Orang Tua (4–6 digit)") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("setup_pin_input"),
        )
        OutlinedTextField(
            value = pinConfirm,
            onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) { pinConfirm = it; error = null } },
            label = { Text("Ulangi PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (error != null) {
            Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(4.dp))
        Button(
            onClick = {
                when {
                    familyName.trim().isEmpty() -> error = "Nama keluarga wajib diisi."
                    pin.length !in 4..6 -> error = "PIN harus 4–6 digit angka."
                    pin != pinConfirm -> error = "Konfirmasi PIN belum cocok."
                    else -> onCreateFamily(familyName.trim(), pin)
                }
            },
            enabled = !busy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("create_family_button"),
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
            else Text("Buat Keluarga & Kode Pairing")
        }
    }
}

@Composable
private fun PairChildContent(
    busy: Boolean,
    onPair: (String, String) -> Unit,
) {
    var code by remember { mutableStateOf("") }
    var childName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(56.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PhonelinkSetup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        Text("Hubungkan Perangkat Anak", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Masukkan Kode Pairing 6 karakter dari dashboard orang tua. Gunakan akun Google yang sama atau akun keluarga.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = code,
            onValueChange = {
                val filtered = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(6)
                code = filtered
                error = null
            },
            label = { Text("Kode Pairing (6 karakter)") },
            placeholder = { Text("JA48K2") },
            textStyle = MaterialTheme.typography.titleLarge.copy(
                fontFamily = com.example.ui.theme.JetBrainsMonoFamily,
                textAlign = TextAlign.Center,
            ),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("pairing_code_input"),
        )
        OutlinedTextField(
            value = childName,
            onValueChange = { childName = it.take(40); error = null },
            label = { Text("Nama Panggilan Anak") },
            placeholder = { Text("Mis. Raka") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("child_name_input"),
        )
        if (error != null) {
            Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = {
                when {
                    code.length != 6 -> error = "Kode pairing harus tepat 6 karakter."
                    childName.trim().isEmpty() -> error = "Nama anak wajib diisi."
                    else -> onPair(code, childName.trim())
                }
            },
            enabled = !busy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("pair_child_button"),
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
            else Text("Hubungkan Sekarang")
        }
    }
}
