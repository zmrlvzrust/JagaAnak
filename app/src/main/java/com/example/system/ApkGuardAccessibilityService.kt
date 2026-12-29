package com.example.system

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DetectedInstallEvent(
    val packageName: String,
    val label: String,
    val timestampMs: Long,
)

class ApkGuardAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isBlank() || pkg == packageName) return

        val isInstaller = INSTALLER_PACKAGES.any { pkg.contains(it, ignoreCase = true) }
        if (!isInstaller) return

        val textJoined = buildString {
            event.text.forEach { append(it).append(' ') }
            event.contentDescription?.let { append(it) }
        }.trim()

        val looksLikeInstall = textJoined.contains("install", ignoreCase = true) ||
            textJoined.contains("pasang", ignoreCase = true) ||
            textJoined.contains("aplikasi", ignoreCase = true) ||
            textJoined.contains("app", ignoreCase = true)

        if (looksLikeInstall) {
            val now = System.currentTimeMillis()
            val last = _lastInstallEvent.value
            if (last == null || now - last.timestampMs > 10_000L) {
                _lastInstallEvent.value = DetectedInstallEvent(
                    packageName = pkg,
                    label = textJoined.take(60).ifBlank { "Instalasi APK Baru" },
                    timestampMs = now,
                )
            }
        }
    }

    override fun onInterrupt() = Unit

    companion object {
        private val INSTALLER_PACKAGES = listOf(
            "packageinstaller",
            "com.android.vending",
        )

        private val _lastInstallEvent = MutableStateFlow<DetectedInstallEvent?>(null)
        val lastInstallEvent: StateFlow<DetectedInstallEvent?> = _lastInstallEvent.asStateFlow()

        fun consumeLastEvent() {
            _lastInstallEvent.value = null
        }
    }
}
