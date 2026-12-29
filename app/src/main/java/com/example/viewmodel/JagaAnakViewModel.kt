package com.example.viewmodel

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AlertSeverity
import com.example.data.AlertType
import com.example.data.AppCategory
import com.example.data.AppRule
import com.example.data.ApprovalRequest
import com.example.data.ChildDevice
import com.example.data.DeviceRole
import com.example.data.Family
import com.example.data.FamilyTask
import com.example.data.GeofenceZone
import com.example.data.JagaAnakRepository
import com.example.data.LocalSession
import com.example.data.LocationLog
import com.example.data.MirrorSession
import com.example.data.RequestType
import com.example.data.SafetyAlert
import com.example.data.SecurityUtils
import com.example.data.SessionStore
import com.example.data.UiState
import com.example.data.UsageLog
import com.example.data.extractFirestoreRootError
import com.example.data.friendlyIndonesianError
import com.example.system.DeviceProtectionHelper
import com.example.system.LocationHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class JagaAnakViewModel(
    private val currentUserId: String,
    private val repository: JagaAnakRepository,
    private val sessionStore: SessionStore,
) : ViewModel() {

    private val _selectedDeviceId = MutableStateFlow("")
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private var lastSyncedMemberCount = 0
    private var lastLowBatteryAlerted = false

    val session: StateFlow<LocalSession> = sessionStore.sessionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LocalSession())

    private fun <T> Flow<T>.asUiState(defaultError: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val root = extractFirestoreRootError(error) ?: throw error
                emit(UiState.Error(friendlyIndonesianError(root).ifBlank { defaultError }))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val familiesState: StateFlow<UiState<List<Family>>> =
        if (currentUserId.isBlank()) {
            MutableStateFlow(UiState.Success(emptyList()))
        } else {
            repository.observeMyFamilies().asUiState("Gagal memuat data keluarga.")
        }

    val activeFamily: StateFlow<Family?> = combine(familiesState, session) { fState, sess ->
        val list = (fState as? UiState.Success)?.data ?: emptyList()
        list.firstOrNull { it.id == sess.familyId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val devicesState: StateFlow<UiState<List<ChildDevice>>> = activeFamily
        .flatMapLatest { fam ->
            if (fam == null || currentUserId.isBlank()) flowOf(emptyList())
            else repository.observeDevices(fam.id)
        }
        .asUiState("Gagal memuat daftar perangkat anak.")

    val selectedDevice: StateFlow<ChildDevice?> = combine(devicesState, _selectedDeviceId, session) { dState, selId, sess ->
        val list = (dState as? UiState.Success)?.data ?: emptyList()
        when {
            sess.role == DeviceRole.CHILD && sess.deviceId.isNotBlank() ->
                list.firstOrNull { it.id == sess.deviceId } ?: list.firstOrNull { it.childUid == currentUserId }
            selId.isNotBlank() -> list.firstOrNull { it.id == selId } ?: list.firstOrNull()
            else -> list.firstOrNull()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val requestsState: StateFlow<UiState<List<ApprovalRequest>>> = activeFamily
        .flatMapLatest { fam ->
            if (fam == null || currentUserId.isBlank()) flowOf(emptyList())
            else repository.observeRequests(fam.id)
        }
        .asUiState("Gagal memuat permintaan izin.")

    val appRulesState: StateFlow<UiState<List<AppRule>>> = activeFamily
        .flatMapLatest { fam ->
            if (fam == null || currentUserId.isBlank()) flowOf(emptyList())
            else repository.observeAppRules(fam.id)
        }
        .asUiState("Gagal memuat aturan aplikasi.")

    val geofencesState: StateFlow<UiState<List<GeofenceZone>>> = activeFamily
        .flatMapLatest { fam ->
            if (fam == null || currentUserId.isBlank()) flowOf(emptyList())
            else repository.observeGeofences(fam.id)
        }
        .asUiState("Gagal memuat zona aman.")

    val alertsState: StateFlow<UiState<List<SafetyAlert>>> = activeFamily
        .flatMapLatest { fam ->
            if (fam == null || currentUserId.isBlank()) flowOf(emptyList())
            else repository.observeAlerts(fam.id)
        }
        .asUiState("Gagal memuat riwayat peringatan.")

    val usageLogsState: StateFlow<UiState<List<UsageLog>>> = activeFamily
        .flatMapLatest { fam ->
            if (fam == null || currentUserId.isBlank()) flowOf(emptyList())
            else repository.observeUsageLogs(fam.id)
        }
        .asUiState("Gagal memuat laporan waktu layar.")

    val mirrorSessionState: StateFlow<UiState<MirrorSession?>> = combine(activeFamily, selectedDevice) { fam, dev ->
        fam to dev
    }.flatMapLatest { (fam, dev) ->
        if (fam == null || dev == null || currentUserId.isBlank()) flowOf(null)
        else repository.observeMirrorSession(fam.id, dev.id)
    }.asUiState("Gagal memuat sesi layar.")

    val tasksState: StateFlow<UiState<List<FamilyTask>>> = activeFamily
        .flatMapLatest { fam ->
            if (fam == null || currentUserId.isBlank()) flowOf(emptyList())
            else repository.observeTasks(fam.id)
        }
        .asUiState("Gagal memuat daftar misi.")

    val locationLogsState: StateFlow<UiState<List<LocationLog>>> = activeFamily
        .flatMapLatest { fam ->
            if (fam == null || currentUserId.isBlank()) flowOf(emptyList())
            else repository.observeLocationLogs(fam.id)
        }
        .asUiState("Gagal memuat riwayat lokasi.")

    init {
        viewModelScope.launch {
            activeFamily.collect { fam ->
                if (fam != null && currentUserId in fam.parentUids && fam.memberUids.size != lastSyncedMemberCount) {
                    lastSyncedMemberCount = fam.memberUids.size
                    repository.syncMemberUidsAcrossFamily(fam)
                }
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    fun showMessage(msg: String) {
        _message.value = msg
    }

    fun selectDevice(deviceId: String) {
        _selectedDeviceId.value = deviceId
    }

    // --- Onboarding & Role Management ---

    fun createFamilyAsParent(familyName: String, pin: String) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.createFamilyAndCode(familyName, pin)
            result.onSuccess { fam ->
                sessionStore.saveSession(DeviceRole.PARENT, fam.id)
                _message.value = "Keluarga ${fam.name} siap. Bagikan kode ${fam.pairingCode} ke HP anak."
            }.onFailure { err ->
                _message.value = friendlyIndonesianError(err)
            }
            _busy.value = false
        }
    }

    fun useExistingFamilyAsParent(family: Family) {
        viewModelScope.launch {
            sessionStore.saveSession(DeviceRole.PARENT, family.id)
            _message.value = "Masuk sebagai Orang Tua untuk ${family.name}."
        }
    }

    fun pairDeviceAsChild(code: String, childName: String) {
        viewModelScope.launch {
            _busy.value = true
            val model = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
            val generatedDeviceId = session.value.deviceId.ifBlank {
                "dev_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            }
            val result = repository.joinFamilyAndRegisterDevice(code, childName, model, generatedDeviceId)
            result.onSuccess { (familyId, deviceId) ->
                sessionStore.saveSession(DeviceRole.CHILD, familyId, deviceId, childName.trim())
                _selectedDeviceId.value = deviceId
                _message.value = "Perangkat $childName berhasil terhubung!"
            }.onFailure { err ->
                _message.value = friendlyIndonesianError(err)
            }
            _busy.value = false
        }
    }

    fun switchRoleToSelection() {
        viewModelScope.launch {
            sessionStore.clearSession()
        }
    }

    suspend fun clearLocalSessionBeforeSignOut() {
        sessionStore.clearSession()
    }

    fun verifyParentPin(pin: String): Boolean {
        val fam = activeFamily.value ?: return false
        return SecurityUtils.verifyPin(pin, fam.pinSalt, fam.pinHash)
    }

    fun updateParentPin(newPin: String) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            _busy.value = true
            repository.updateFamilyPin(fam.id, newPin)
                .onSuccess { _message.value = "PIN orang tua berhasil diperbarui." }
                .onFailure { _message.value = friendlyIndonesianError(it) }
            _busy.value = false
        }
    }

    fun regeneratePairingCode() {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            _busy.value = true
            repository.regeneratePairingCode(fam)
                .onSuccess { newCode -> _message.value = "Kode pairing baru: $newCode" }
                .onFailure { _message.value = friendlyIndonesianError(it) }
            _busy.value = false
        }
    }

    // --- Parent Device Controls ---

    fun toggleDeviceLock(device: ChildDevice, reason: String = "Dijeda oleh orang tua") {
        val fam = activeFamily.value ?: return
        val newLocked = !device.locked
        viewModelScope.launch {
            repository.updateDeviceControls(
                fam.id,
                device.id,
                mapOf(
                    "locked" to newLocked,
                    "lockReason" to if (newLocked) reason.take(100) else "",
                )
            ).onSuccess {
                _message.value = if (newLocked) "Perangkat ${device.childName} dijeda." else "Perangkat ${device.childName} dibuka kembali."
            }.onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    fun addBonusMinutes(device: ChildDevice, minutes: Int) {
        val fam = activeFamily.value ?: return
        val newBonus = (device.bonusMinutesToday + minutes).coerceIn(0, 360)
        viewModelScope.launch {
            repository.updateDeviceControls(
                fam.id,
                device.id,
                mapOf(
                    "bonusMinutesToday" to newBonus,
                    "locked" to false,
                    "lockReason" to "",
                )
            ).onSuccess {
                _message.value = "+$minutes menit ditambahkan untuk ${device.childName}."
            }.onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    fun updateDailyLimit(device: ChildDevice, minutes: Int) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            repository.updateDeviceControls(
                fam.id,
                device.id,
                mapOf("dailyLimitMinutes" to minutes.coerceIn(15, 720))
            ).onSuccess {
                _message.value = "Batas harian diubah ke ${SecurityUtils.formatMinutes(minutes)}."
            }.onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    fun updateSchedule(
        device: ChildDevice,
        bedtimeEnabled: Boolean,
        bedtimeStart: String,
        bedtimeEnd: String,
        studyEnabled: Boolean,
        studyStart: String,
        studyEnd: String,
    ) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            repository.updateDeviceControls(
                fam.id,
                device.id,
                mapOf(
                    "bedtimeEnabled" to bedtimeEnabled,
                    "bedtimeStart" to bedtimeStart,
                    "bedtimeEnd" to bedtimeEnd,
                    "studyEnabled" to studyEnabled,
                    "studyStart" to studyStart,
                    "studyEnd" to studyEnd,
                )
            ).onSuccess { _message.value = "Jadwal belajar & tidur disimpan." }
                .onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    fun updateProtectionToggles(
        device: ChildDevice,
        apkApprovalRequired: Boolean,
        safeBrowsingEnabled: Boolean,
    ) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            repository.updateDeviceControls(
                fam.id,
                device.id,
                mapOf(
                    "apkApprovalRequired" to apkApprovalRequired,
                    "safeBrowsingEnabled" to safeBrowsingEnabled,
                )
            ).onSuccess { _message.value = "Pengaturan keamanan diperbarui." }
                .onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    fun updateBlockedKeywords(device: ChildDevice, keywords: List<String>) {
        val fam = activeFamily.value ?: return
        val cleaned = keywords.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().take(20)
        viewModelScope.launch {
            repository.updateDeviceControls(
                fam.id,
                device.id,
                mapOf("blockedKeywords" to cleaned)
            ).onSuccess { _message.value = "Filter kata kunci diperbarui." }
                .onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    fun clearSos(device: ChildDevice) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            repository.updateDeviceControls(fam.id, device.id, mapOf("sosActive" to false))
                .onSuccess { _message.value = "Status darurat SOS ditandai selesai." }
                .onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    fun updateWeekendSchedule(
        device: ChildDevice,
        enabled: Boolean,
        weekendLimitMinutes: Int,
        weekendBedtimeStart: String,
        weekendBedtimeEnd: String,
    ) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            repository.updateDeviceControls(
                fam.id,
                device.id,
                mapOf(
                    "weekendScheduleEnabled" to enabled,
                    "weekendLimitMinutes" to weekendLimitMinutes.coerceIn(15, 720),
                    "weekendBedtimeStart" to weekendBedtimeStart,
                    "weekendBedtimeEnd" to weekendBedtimeEnd,
                )
            ).onSuccess { _message.value = "Jadwal akhir pekan berhasil disimpan." }
                .onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    fun sendParentMessage(device: ChildDevice, messageText: String) {
        val fam = activeFamily.value ?: return
        val clean = messageText.trim().take(200)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.updateDeviceControls(
                fam.id,
                device.id,
                mapOf(
                    "parentMessage" to clean,
                    "parentMessageRead" to false,
                )
            ).onSuccess { _message.value = "Pesan terkirim ke layar ${device.childName}." }
                .onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    fun markParentMessageRead(device: ChildDevice) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            repository.updateDeviceTelemetry(
                fam.id,
                device.id,
                mapOf("parentMessageRead" to true)
            )
        }
    }

    fun triggerRingDevice(device: ChildDevice) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            repository.updateDeviceControls(
                fam.id,
                device.id,
                mapOf("ringRequested" to true)
            ).onSuccess { _message.value = "Mengirim sinyal dering ke HP ${device.childName}." }
                .onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    fun stopRingDevice(device: ChildDevice) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            repository.updateDeviceTelemetry(
                fam.id,
                device.id,
                mapOf("ringRequested" to false)
            )
        }
    }

    // --- Task-to-Earn Missions ---

    fun createTask(device: ChildDevice, title: String, description: String, rewardMinutes: Int) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            _busy.value = true
            repository.createTask(fam, device.id, device.childName, title, description, rewardMinutes)
                .onSuccess { _message.value = "Misi \"$title\" berhasil ditambahkan." }
                .onFailure { _message.value = friendlyIndonesianError(it) }
            _busy.value = false
        }
    }

    fun submitTaskDone(task: FamilyTask) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            repository.submitTaskDone(fam.id, task.id)
                .onSuccess { _message.value = "Misi dikirim! Menunggu dicek orang tua." }
                .onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    fun resolveTask(task: FamilyTask, approved: Boolean) {
        val fam = activeFamily.value ?: return
        val dev = (devicesState.value as? UiState.Success)?.data?.firstOrNull { it.id == task.deviceId }
        viewModelScope.launch {
            repository.resolveTask(fam.id, task, approved, dev)
                .onSuccess {
                    _message.value = if (approved) {
                        "Misi disetujui! +${task.rewardMinutes} menit diberikan."
                    } else {
                        "Misi dikembalikan untuk diulang."
                    }
                }
                .onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    fun deleteTask(taskId: String) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            repository.deleteTask(fam.id, taskId)
                .onSuccess { _message.value = "Misi dihapus." }
                .onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    // --- Mirroring Viewer Control ---

    fun setMirrorViewerActive(active: Boolean) {
        val fam = activeFamily.value ?: return
        val dev = selectedDevice.value ?: return
        viewModelScope.launch {
            repository.setMirrorViewerActive(
                fam.id,
                dev.id,
                viewerActive = active,
                statusMessage = if (active) "Orang tua sedang memantau layar" else "Orang tua menutup tampilan layar"
            )
        }
    }

    // --- Requests ---

    fun submitExtraTimeRequest(minutes: Int, reason: String) {
        val fam = activeFamily.value ?: return
        val dev = selectedDevice.value ?: return
        viewModelScope.launch {
            _busy.value = true
            repository.createRequest(
                family = fam,
                deviceId = dev.id,
                childName = dev.childName,
                type = RequestType.EXTRA_TIME,
                title = "Minta tambahan +$minutes menit",
                requestedMinutes = minutes,
                reason = reason.ifBlank { "Ingin menyelesaikan aktivitas" },
            ).onSuccess {
                _message.value = "Permintaan tambahan waktu terkirim ke orang tua."
            }.onFailure { _message.value = friendlyIndonesianError(it) }
            _busy.value = false
        }
    }

    fun submitApkApprovalRequest(appName: String, packageName: String, reason: String) {
        val fam = activeFamily.value ?: return
        val dev = selectedDevice.value ?: return
        viewModelScope.launch {
            _busy.value = true
            repository.createRequest(
                family = fam,
                deviceId = dev.id,
                childName = dev.childName,
                type = RequestType.APK_INSTALL,
                title = appName.trim(),
                packageName = packageName.trim().ifBlank { "apk.pending.install" },
                requestedMinutes = 0,
                reason = reason.ifBlank { "Mohon izin untuk memasang aplikasi ini." },
            ).onSuccess {
                repository.createAlert(
                    family = fam,
                    deviceId = dev.id,
                    childName = dev.childName,
                    type = AlertType.APK_BLOCKED,
                    severity = AlertSeverity.MEDIUM,
                    title = "Permintaan APK: ${appName.trim().take(40)}",
                    message = "${dev.childName} meminta izin memasang ${appName.trim()}.",
                    latitude = dev.lastLat,
                    longitude = dev.lastLng,
                )
                _message.value = "Pengajuan APK terkirim. Tunggu persetujuan orang tua."
            }.onFailure { _message.value = friendlyIndonesianError(it) }
            _busy.value = false
        }
    }

    fun resolveRequest(request: ApprovalRequest, approved: Boolean, note: String) {
        val fam = activeFamily.value ?: return
        val dev = (devicesState.value as? UiState.Success)?.data?.firstOrNull { it.id == request.deviceId }
        viewModelScope.launch {
            repository.resolveRequest(fam.id, request, approved, note, dev)
                .onSuccess {
                    _message.value = if (approved) "Permintaan disetujui." else "Permintaan ditolak."
                }.onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    // --- App Rules ---

    fun saveAppRule(
        deviceId: String,
        appName: String,
        packageName: String,
        category: AppCategory,
        limitMinutes: Int,
        blocked: Boolean,
        existingRuleId: String? = null,
    ) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            repository.upsertAppRule(fam, deviceId, packageName, appName, category, limitMinutes, blocked, existingRuleId)
                .onSuccess { _message.value = "Aturan aplikasi $appName disimpan." }
                .onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    fun deleteAppRule(ruleId: String) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            repository.deleteAppRule(fam.id, ruleId)
                .onSuccess { _message.value = "Aturan aplikasi dihapus." }
                .onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    // --- Geofences ---

    fun addGeofence(name: String, latitude: Double, longitude: Double, radiusMeters: Int) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            repository.addGeofence(fam, name, latitude, longitude, radiusMeters)
                .onSuccess { _message.value = "Zona aman \"$name\" ditambahkan." }
                .onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    fun toggleGeofence(zone: GeofenceZone) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            repository.toggleGeofence(fam.id, zone.id, !zone.enabled)
                .onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    fun deleteGeofence(zoneId: String) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            repository.deleteGeofence(fam.id, zoneId)
                .onSuccess { _message.value = "Zona aman dihapus." }
                .onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    // --- Alerts & SOS ---

    fun triggerSos(context: Context) {
        val fam = activeFamily.value ?: return
        val dev = selectedDevice.value ?: return
        viewModelScope.launch {
            _busy.value = true
            val loc = LocationHelper.fetchCurrentLocation(context)
            val lat = loc?.latitude ?: dev.lastLat
            val lng = loc?.longitude ?: dev.lastLng
            repository.updateDeviceTelemetry(
                fam.id,
                dev.id,
                mapOf(
                    "sosActive" to true,
                    "lastLat" to lat,
                    "lastLng" to lng,
                    "locationLabel" to "Lokasi darurat SOS (${String.format("%.4f", lat)}, ${String.format("%.4f", lng)})",
                )
            )
            repository.createAlert(
                family = fam,
                deviceId = dev.id,
                childName = dev.childName,
                type = AlertType.SOS,
                severity = AlertSeverity.HIGH,
                title = "DARURAT SOS • ${dev.childName}",
                message = "${dev.childName} menekan tombol darurat SOS! Segera hubungi atau periksa lokasi terakhir.",
                latitude = lat,
                longitude = lng,
            ).onSuccess {
                _message.value = "Sinyal SOS dan lokasi Anda telah dikirim ke orang tua!"
            }.onFailure { _message.value = friendlyIndonesianError(it) }
            _busy.value = false
        }
    }

    fun acknowledgeAlert(alertId: String) {
        val fam = activeFamily.value ?: return
        viewModelScope.launch {
            repository.acknowledgeAlert(fam.id, alertId)
                .onFailure { _message.value = friendlyIndonesianError(it) }
        }
    }

    // --- Real Device Telemetry Sync (Child Mode) ---

    fun syncChildTelemetry(context: Context, mirroringActive: Boolean) {
        val fam = activeFamily.value ?: return
        val dev = selectedDevice.value ?: return
        viewModelScope.launch {
            val status = DeviceProtectionHelper.checkStatus(context)
            val usage = DeviceProtectionHelper.readTodayUsageStats(context)
            val loc = LocationHelper.fetchCurrentLocation(context)
            val lat = loc?.latitude ?: dev.lastLat
            val lng = loc?.longitude ?: dev.lastLng

            val zones = (geofencesState.value as? UiState.Success)?.data?.filter { it.enabled }.orEmpty()
            val insideSafe = if (zones.isEmpty() || loc == null) {
                dev.insideSafeZone
            } else {
                zones.any { SecurityUtils.distanceMeters(lat, lng, it.latitude, it.longitude) <= it.radiusMeters }
            }

            val updates = mutableMapOf<String, Any?>(
                "deviceModel" to "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(80),
                "batteryPercent" to status.batteryPercent,
                "usageStatsReady" to status.usageStatsReady,
                "locationReady" to status.locationReady,
                "accessibilityReady" to status.accessibilityReady,
                "deviceAdminReady" to status.deviceAdminReady,
                "mirrorReady" to mirroringActive,
                "online" to true,
            )
            if (usage != null) {
                updates["usedMinutesToday"] = usage.totalMinutes
                repository.upsertUsageLog(fam, dev.id, SecurityUtils.todayKey(), usage.totalMinutes, usage.topAppsSummary)
            }

            // Low battery alert with hysteresis to prevent notification spam
            if (status.batteryPercent <= 15 && !lastLowBatteryAlerted) {
                lastLowBatteryAlerted = true
                repository.createAlert(
                    family = fam,
                    deviceId = dev.id,
                    childName = dev.childName,
                    type = AlertType.LOW_BATTERY,
                    severity = AlertSeverity.MEDIUM,
                    title = "Baterai HP Anak Lemah (${status.batteryPercent}%)",
                    message = "Baterai perangkat ${dev.childName} tersisa ${status.batteryPercent}%. Ingatkan untuk segera mengisi daya.",
                    latitude = lat,
                    longitude = lng,
                )
            } else if (status.batteryPercent > 20) {
                lastLowBatteryAlerted = false
            }

            // Anti-bypass alert when any previously active protection permission is turned off
            val turnedOff = mutableListOf<String>()
            if (dev.usageStatsReady && !status.usageStatsReady) turnedOff.add("Statistik Penggunaan")
            if (dev.locationReady && !status.locationReady) turnedOff.add("Lokasi GPS")
            if (dev.accessibilityReady && !status.accessibilityReady) turnedOff.add("Aksesibilitas (Blokir APK)")
            if (dev.deviceAdminReady && !status.deviceAdminReady) turnedOff.add("Device Admin (Anti-Uninstall)")
            if (dev.mirrorReady && !mirroringActive) turnedOff.add("Berbagi Layar")
            if (turnedOff.isNotEmpty()) {
                repository.createAlert(
                    family = fam,
                    deviceId = dev.id,
                    childName = dev.childName,
                    type = AlertType.PERMISSION_OFF,
                    severity = AlertSeverity.HIGH,
                    title = "Izin Perlindungan Dimatikan",
                    message = "Izin yang baru dinonaktifkan di HP ${dev.childName}: ${turnedOff.joinToString(", ")}.",
                    latitude = lat,
                    longitude = lng,
                )
            }

            if (loc != null) {
                val matchedZone = zones.firstOrNull {
                    SecurityUtils.distanceMeters(lat, lng, it.latitude, it.longitude) <= it.radiusMeters
                }
                val zoneChanged = zones.isNotEmpty() && insideSafe != dev.insideSafeZone
                val movedMeters = SecurityUtils.distanceMeters(dev.lastLat, dev.lastLng, lat, lng)

                updates["lastLat"] = lat
                updates["lastLng"] = lng
                updates["insideSafeZone"] = insideSafe
                updates["locationLabel"] = if (insideSafe && zones.isNotEmpty()) {
                    "Di dalam zona ${matchedZone?.name ?: "Aman"}"
                } else if (zones.isNotEmpty()) {
                    "Di luar zona aman"
                } else {
                    "${String.format("%.4f", lat)}, ${String.format("%.4f", lng)}"
                }

                // Location history timeline entry on zone enter/exit or movement >= 80m
                if (zoneChanged || movedMeters >= 80.0) {
                    val eventLabel = when {
                        zoneChanged && insideSafe -> "Masuk zona ${matchedZone?.name ?: "Aman"}"
                        zoneChanged && !insideSafe -> "Keluar dari zona aman"
                        matchedZone != null -> "Berada di ${matchedZone.name}"
                        else -> "Perpindahan lokasi terdeteksi"
                    }
                    repository.addLocationLog(
                        family = fam,
                        deviceId = dev.id,
                        childName = dev.childName,
                        eventLabel = eventLabel,
                        zoneName = matchedZone?.name ?: "",
                        insideSafeZone = insideSafe,
                        latitude = lat,
                        longitude = lng,
                    )
                }

                if (!insideSafe && dev.insideSafeZone && zones.isNotEmpty()) {
                    repository.createAlert(
                        family = fam,
                        deviceId = dev.id,
                        childName = dev.childName,
                        type = AlertType.GEOFENCE_EXIT,
                        severity = AlertSeverity.HIGH,
                        title = "Keluar Zona Aman",
                        message = "${dev.childName} terdeteksi berada di luar seluruh zona aman yang diaktifkan.",
                        latitude = lat,
                        longitude = lng,
                    )
                }
            }
            repository.updateDeviceTelemetry(fam.id, dev.id, updates)
        }
    }
}
