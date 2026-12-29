package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class DeviceRole(val raw: String) {
    PARENT("PARENT"),
    CHILD("CHILD"),
    NONE("");

    companion object {
        fun fromRaw(raw: String): DeviceRole = entries.firstOrNull { it.raw == raw } ?: NONE
    }
}

enum class RequestType(val label: String) {
    APK_INSTALL("Izin Instal APK"),
    EXTRA_TIME("Tambah Waktu");

    companion object {
        fun fromRaw(raw: String): RequestType = entries.firstOrNull { it.name == raw } ?: EXTRA_TIME
    }
}

enum class RequestStatus(val label: String) {
    PENDING("Menunggu"),
    APPROVED("Disetujui"),
    REJECTED("Ditolak");

    companion object {
        fun fromRaw(raw: String): RequestStatus = entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class AppCategory(val label: String) {
    GAME("Game"),
    SOCIAL("Sosial"),
    VIDEO("Video"),
    EDUCATION("Edukasi"),
    OTHER("Lainnya");

    companion object {
        fun fromRaw(raw: String): AppCategory = entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class AlertType(val label: String) {
    SOS("Darurat SOS"),
    GEOFENCE_EXIT("Keluar Zona Aman"),
    APK_BLOCKED("Upaya Instal APK"),
    TIME_LIMIT("Batas Waktu"),
    LOW_BATTERY("Baterai Lemah"),
    PERMISSION_OFF("Izin Dimatikan"),
    INFO("Informasi");

    companion object {
        fun fromRaw(raw: String): AlertType = entries.firstOrNull { it.name == raw } ?: INFO
    }
}

enum class TaskStatus(val label: String) {
    OPEN("Tersedia"),
    SUBMITTED("Menunggu Cek"),
    APPROVED("Disetujui"),
    REJECTED("Perlu Ulang");

    companion object {
        fun fromRaw(raw: String): TaskStatus = entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class AlertSeverity(val label: String) {
    HIGH("Tinggi"),
    MEDIUM("Sedang"),
    LOW("Rendah");

    companion object {
        fun fromRaw(raw: String): AlertSeverity = entries.firstOrNull { it.name == raw } ?: LOW
    }
}

@Keep
@IgnoreExtraProperties
data class Family(
    @DocumentId val id: String = "",
    val name: String = "",
    val ownerUid: String = "",
    val parentUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val pairingCode: String = "",
    val pairingEnabled: Boolean = true,
    val pinHash: String = "",
    val pinSalt: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PairingCode(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val ownerUid: String = "",
    val familyName: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChildDevice(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val ownerUid: String = "",
    val childUid: String = "",
    val parentUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val childName: String = "",
    val deviceModel: String = "",
    val dailyLimitMinutes: Int = 120,
    val weekendLimitMinutes: Int = 180,
    val weekendScheduleEnabled: Boolean = true,
    val weekendBedtimeStart: String = "22:00",
    val weekendBedtimeEnd: String = "07:30",
    val bonusMinutesToday: Int = 0,
    val usedMinutesToday: Int = 0,
    val locked: Boolean = false,
    val lockReason: String = "",
    val bedtimeStart: String = "21:00",
    val bedtimeEnd: String = "06:30",
    val bedtimeEnabled: Boolean = true,
    val studyStart: String = "15:00",
    val studyEnd: String = "17:00",
    val studyEnabled: Boolean = true,
    val apkApprovalRequired: Boolean = true,
    val safeBrowsingEnabled: Boolean = true,
    val blockedKeywords: List<String> = emptyList(),
    val parentMessage: String = "",
    val parentMessageRead: Boolean = true,
    val ringRequested: Boolean = false,
    val batteryPercent: Int = 100,
    val lastLat: Double = -6.2088,
    val lastLng: Double = 106.8456,
    val locationLabel: String = "Menunggu lokasi GPS",
    val insideSafeZone: Boolean = true,
    val sosActive: Boolean = false,
    val usageStatsReady: Boolean = false,
    val locationReady: Boolean = false,
    val accessibilityReady: Boolean = false,
    val deviceAdminReady: Boolean = false,
    val mirrorReady: Boolean = false,
    val online: Boolean = true,
    val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val activeDailyLimitMinutes: Int get() = SecurityUtils.effectiveDailyLimit(this)
    val totalAllowedMinutes: Int get() = (activeDailyLimitMinutes + bonusMinutesToday).coerceAtLeast(15)
    val remainingMinutes: Int get() = (totalAllowedMinutes - usedMinutesToday).coerceAtLeast(0)
    val usageFraction: Float get() = (usedMinutesToday.toFloat() / totalAllowedMinutes.toFloat()).coerceIn(0f, 1f)
    val hasUnreadParentMessage: Boolean get() = parentMessage.isNotBlank() && !parentMessageRead
}

@Keep
@IgnoreExtraProperties
data class ApprovalRequest(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val deviceId: String = "",
    val childName: String = "",
    val type: String = RequestType.APK_INSTALL.name,
    val status: String = RequestStatus.PENDING.name,
    val title: String = "",
    val packageName: String = "",
    val requestedMinutes: Int = 0,
    val reason: String = "",
    val parentNote: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedType: RequestType get() = RequestType.fromRaw(type)
    val parsedStatus: RequestStatus get() = RequestStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AppRule(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val deviceId: String = "",
    val packageName: String = "",
    val appName: String = "",
    val category: String = AppCategory.OTHER.name,
    val limitMinutes: Int = 60,
    val usedMinutes: Int = 0,
    val blocked: Boolean = false,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedCategory: AppCategory get() = AppCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class GeofenceZone(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val name: String = "",
    val latitude: Double = -6.2088,
    val longitude: Double = 106.8456,
    val radiusMeters: Int = 250,
    val enabled: Boolean = true,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SafetyAlert(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val deviceId: String = "",
    val childName: String = "",
    val type: String = AlertType.INFO.name,
    val severity: String = AlertSeverity.LOW.name,
    val title: String = "",
    val message: String = "",
    val acknowledged: Boolean = false,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedType: AlertType get() = AlertType.fromRaw(type)
    val parsedSeverity: AlertSeverity get() = AlertSeverity.fromRaw(severity)
}

@Keep
@IgnoreExtraProperties
data class UsageLog(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val deviceId: String = "",
    val dayKey: String = "",
    val totalMinutes: Int = 0,
    val topAppsSummary: List<String> = emptyList(),
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MirrorSession(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val deviceId: String = "",
    val childName: String = "",
    val permissionGranted: Boolean = false,
    val streaming: Boolean = false,
    val viewerActive: Boolean = false,
    val frameBase64: String = "",
    val frameWidth: Int = 0,
    val frameHeight: Int = 0,
    val frameSeq: Int = 0,
    val statusMessage: String = "Menunggu izin mirroring di perangkat anak",
    val ownerUid: String = "",
    val childUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FamilyTask(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val deviceId: String = "",
    val childName: String = "",
    val title: String = "",
    val description: String = "",
    val rewardMinutes: Int = 15,
    val status: String = TaskStatus.OPEN.name,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: TaskStatus get() = TaskStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class LocationLog(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val deviceId: String = "",
    val childName: String = "",
    val eventLabel: String = "",
    val zoneName: String = "",
    val insideSafeZone: Boolean = true,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
