package com.example.system

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import com.example.data.SecurityUtils
import java.util.Calendar

data class UsageSnapshot(
    val totalMinutes: Int,
    val topAppsSummary: List<String>,
)

data class ProtectionStatus(
    val usageStatsReady: Boolean,
    val locationReady: Boolean,
    val notificationReady: Boolean,
    val accessibilityReady: Boolean,
    val deviceAdminReady: Boolean,
    val batteryPercent: Int,
)

object DeviceProtectionHelper {

    fun checkStatus(context: Context): ProtectionStatus = ProtectionStatus(
        usageStatsReady = hasUsageStatsPermission(context),
        locationReady = hasLocationPermission(context),
        notificationReady = hasNotificationPermission(context),
        accessibilityReady = isAccessibilityEnabled(context),
        deviceAdminReady = isDeviceAdminActive(context),
        batteryPercent = getBatteryPercent(context),
    )

    fun hasUsageStatsPermission(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }
    }

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isAccessibilityEnabled(context: Context): Boolean {
        return try {
            val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return false
            val services = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            val expectedName = "${context.packageName}/${ApkGuardAccessibilityService::class.java.name}"
            services.any {
                val id = it.resolveInfo?.serviceInfo?.let { si -> "${si.packageName}/${si.name}" }
                id == expectedName || it.id.contains(context.packageName)
            }
        } catch (_: Exception) {
            false
        }
    }

    fun isDeviceAdminActive(context: Context): Boolean {
        return try {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager ?: return false
            val admin = ComponentName(context, JagaAnakDeviceAdminReceiver::class.java)
            dpm.isAdminActive(admin)
        } catch (_: Exception) {
            false
        }
    }

    fun getBatteryPercent(context: Context): Int {
        return try {
            val bm = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = bm?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = bm?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100
        } catch (_: Exception) {
            100
        }
    }

    fun readTodayUsageStats(context: Context): UsageSnapshot? {
        if (!hasUsageStatsPermission(context)) return null
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val now = System.currentTimeMillis()
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, cal.timeInMillis, now)
                ?: return UsageSnapshot(0, emptyList())

            val pm = context.packageManager
            val merged = mutableMapOf<String, Long>()
            for (s in stats) {
                if (s.totalTimeInForeground >= 30_000L && s.packageName != context.packageName) {
                    merged[s.packageName] = (merged[s.packageName] ?: 0L) + s.totalTimeInForeground
                }
            }
            val totalMinutes = (merged.values.sum() / 60_000L).toInt().coerceIn(0, 1440)
            val topApps = merged.entries
                .sortedByDescending { it.value }
                .take(8)
                .map { (pkg, ms) ->
                    val label = try {
                        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                    } catch (_: Exception) {
                        pkg.substringAfterLast('.')
                    }
                    val mins = (ms / 60_000L).toInt().coerceAtLeast(1)
                    "$label · ${SecurityUtils.formatMinutes(mins)}"
                }
            UsageSnapshot(totalMinutes = totalMinutes, topAppsSummary = topApps)
        } catch (_: Exception) {
            null
        }
    }

    fun openUsageAccessSettings(context: Context) {
        try {
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun openAccessibilitySettings(context: Context) {
        try {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun createDeviceAdminIntent(context: Context): Intent {
        val admin = ComponentName(context, JagaAnakDeviceAdminReceiver::class.java)
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Aktifkan perlindungan agar JagaAnak tidak dihapus tanpa PIN orang tua."
            )
        }
    }

    fun lockDeviceNowIfAdmin(context: Context): Boolean {
        return try {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager ?: return false
            val admin = ComponentName(context, JagaAnakDeviceAdminReceiver::class.java)
            if (dpm.isAdminActive(admin)) {
                dpm.lockNow()
                true
            } else false
        } catch (_: Exception) {
            false
        }
    }
}
