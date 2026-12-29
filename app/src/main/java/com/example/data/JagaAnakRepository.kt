package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class JagaAnakRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Silakan masuk dengan akun Google terlebih dahulu.")
    }

    private fun <T> Flow<T>.logAndRethrow(uid: String, operation: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, operation, path)
            }
            throw error
        }

    // --- Families & Pairing ---

    fun observeMyFamilies(): Flow<List<Family>> = flow {
        val uid = requireUserId()
        val path = "families"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects(Family::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    suspend fun createFamilyAndCode(familyName: String, pin: String): Result<Family> {
        val cleanName = familyName.trim().take(60)
        var path = "families"
        return try {
            require(cleanName.isNotEmpty()) { "Nama keluarga wajib diisi." }
            require(pin.length in 4..6 && pin.all { it.isDigit() }) { "PIN harus 4–6 digit angka." }
            val uid = requireUserId()
            val familyRef = db.collection("families").document()
            path = familyRef.path
            val salt = SecurityUtils.generateSalt()
            val pinHash = SecurityUtils.hashPin(pin, salt)
            val code = SecurityUtils.generatePairingCode()
            val now = FieldValue.serverTimestamp()

            val familyPayload = mapOf(
                "name" to cleanName,
                "ownerUid" to uid,
                "parentUids" to listOf(uid),
                "memberUids" to listOf(uid),
                "pairingCode" to code,
                "pairingEnabled" to true,
                "pinHash" to pinHash,
                "pinSalt" to salt,
                "createdAt" to now,
                "updatedAt" to now,
            )

            val codePayload = mapOf(
                "familyId" to familyRef.id,
                "ownerUid" to uid,
                "familyName" to cleanName,
                "active" to true,
                "createdAt" to now,
            )

            val batch = db.batch()
            batch.set(familyRef, familyPayload)
            batch.set(db.collection("pairingCodes").document(code), codePayload)
            batch.commit().await()

            Result.success(
                Family(
                    id = familyRef.id,
                    name = cleanName,
                    ownerUid = uid,
                    parentUids = listOf(uid),
                    memberUids = listOf(uid),
                    pairingCode = code,
                    pairingEnabled = true,
                    pinHash = pinHash,
                    pinSalt = salt,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun regeneratePairingCode(family: Family): Result<String> {
        var path = "families/${family.id}"
        return try {
            val uid = requireUserId()
            val newCode = SecurityUtils.generatePairingCode()
            val batch = db.batch()
            if (family.pairingCode.isNotBlank()) {
                batch.update(db.collection("pairingCodes").document(family.pairingCode), mapOf("active" to false))
            }
            batch.set(
                db.collection("pairingCodes").document(newCode),
                mapOf(
                    "familyId" to family.id,
                    "ownerUid" to uid,
                    "familyName" to family.name,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                db.collection("families").document(family.id),
                mapOf(
                    "pairingCode" to newCode,
                    "pairingEnabled" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFamilyPin(familyId: String, newPin: String): Result<Unit> {
        val path = "families/$familyId"
        return try {
            requireUserId()
            require(newPin.length in 4..6 && newPin.all { it.isDigit() }) { "PIN harus 4–6 digit angka." }
            val salt = SecurityUtils.generateSalt()
            val hash = SecurityUtils.hashPin(newPin, salt)
            db.document(path).update(
                mapOf(
                    "pinSalt" to salt,
                    "pinHash" to hash,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun lookupPairingCode(rawCode: String): Result<PairingCode> {
        val code = rawCode.trim().uppercase()
        val path = "pairingCodes/$code"
        return try {
            requireUserId()
            require(code.length == 6 && code.matches(Regex("^[A-Z0-9]{6}$"))) {
                "Kode pairing harus 6 karakter huruf/angka."
            }
            val snap = db.document(path).get().await()
            val pairing = snap.toObject(PairingCode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalArgumentException("Kode pairing tidak ditemukan."))
            if (!pairing.active) {
                return Result.failure(IllegalStateException("Kode pairing sudah tidak aktif. Minta kode baru dari orang tua."))
            }
            Result.success(pairing)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun joinFamilyAndRegisterDevice(
        pairingCode: String,
        childName: String,
        deviceModel: String,
        deviceId: String,
    ): Result<Pair<String, String>> {
        val cleanName = childName.trim().take(40)
        val cleanModel = deviceModel.trim().take(80).ifBlank { "Perangkat Android" }
        val safeDeviceId = SecurityUtils.sanitizeId(deviceId)
        var path = "pairingCodes/${pairingCode.trim().uppercase()}"
        return try {
            require(cleanName.isNotEmpty()) { "Nama anak wajib diisi." }
            val uid = requireUserId()
            val pairing = lookupPairingCode(pairingCode).getOrThrow()
            val famRef = db.collection("families").document(pairing.familyId)
            path = famRef.path

            // First ensure this UID is a member (arrayUnion works even before read access is granted
            // for cross-account pairing when pairingEnabled == true).
            val existingFamily = try {
                val snap = famRef.get().await()
                snap.toObject(Family::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } catch (_: Exception) {
                null
            }

            val family = if (existingFamily != null && uid in existingFamily.memberUids) {
                existingFamily
            } else {
                famRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                val snap = famRef.get().await()
                snap.toObject(Family::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Data keluarga tidak ditemukan.")
            }

            val members = (family.memberUids + uid).distinct()
            val parents = family.parentUids.ifEmpty { listOf(family.ownerUid) }
            val now = FieldValue.serverTimestamp()
            val deviceRef = famRef.collection("devices").document(safeDeviceId)
            val mirrorRef = famRef.collection("mirror").document(safeDeviceId)
            path = deviceRef.path

            val devicePayload = mapOf(
                "familyId" to family.id,
                "ownerUid" to family.ownerUid,
                "childUid" to uid,
                "parentUids" to parents,
                "memberUids" to members,
                "childName" to cleanName,
                "deviceModel" to cleanModel,
                "dailyLimitMinutes" to 120,
                "weekendLimitMinutes" to 180,
                "weekendScheduleEnabled" to true,
                "weekendBedtimeStart" to "22:00",
                "weekendBedtimeEnd" to "07:30",
                "bonusMinutesToday" to 0,
                "usedMinutesToday" to 0,
                "locked" to false,
                "lockReason" to "",
                "bedtimeStart" to "21:00",
                "bedtimeEnd" to "06:30",
                "bedtimeEnabled" to true,
                "studyStart" to "15:00",
                "studyEnd" to "17:00",
                "studyEnabled" to true,
                "apkApprovalRequired" to true,
                "safeBrowsingEnabled" to true,
                "blockedKeywords" to listOf("judi", "dewasa"),
                "parentMessage" to "",
                "parentMessageRead" to true,
                "ringRequested" to false,
                "batteryPercent" to 100,
                "lastLat" to -6.2088,
                "lastLng" to 106.8456,
                "locationLabel" to "Menunggu pembaruan GPS",
                "insideSafeZone" to true,
                "sosActive" to false,
                "usageStatsReady" to false,
                "locationReady" to false,
                "accessibilityReady" to false,
                "deviceAdminReady" to false,
                "mirrorReady" to false,
                "online" to true,
                "lastSeenAt" to now,
                "createdAt" to now,
                "updatedAt" to now,
            )

            val mirrorPayload = mapOf(
                "familyId" to family.id,
                "deviceId" to safeDeviceId,
                "childName" to cleanName,
                "permissionGranted" to false,
                "streaming" to false,
                "viewerActive" to false,
                "frameBase64" to "",
                "frameWidth" to 0,
                "frameHeight" to 0,
                "frameSeq" to 0,
                "statusMessage" to "Menunggu izin berbagi layar di HP anak",
                "ownerUid" to family.ownerUid,
                "childUid" to uid,
                "memberUids" to members,
                "createdAt" to now,
                "updatedAt" to now,
            )

            val deviceExists = try { deviceRef.get().await().exists() } catch (_: Exception) { false }
            val mirrorExists = try { mirrorRef.get().await().exists() } catch (_: Exception) { false }

            val batch = db.batch()
            if (deviceExists) {
                batch.update(
                    deviceRef,
                    mapOf(
                        "deviceModel" to cleanModel,
                        "online" to true,
                        "lastSeenAt" to now,
                        "updatedAt" to now,
                    )
                )
            } else {
                batch.set(deviceRef, devicePayload)
            }
            if (mirrorExists) {
                batch.update(
                    mirrorRef,
                    mapOf(
                        "permissionGranted" to false,
                        "streaming" to false,
                        "statusMessage" to "Menunggu izin berbagi layar di HP anak",
                        "updatedAt" to now,
                    )
                )
            } else {
                batch.set(mirrorRef, mirrorPayload)
            }
            batch.commit().await()

            Result.success(family.id to safeDeviceId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncMemberUidsAcrossFamily(family: Family): Result<Unit> {
        val path = "families/${family.id}"
        return try {
            val uid = requireUserId()
            if (uid !in family.parentUids) return Result.success(Unit)
            val subCollections = listOf("devices", "requests", "tasks", "locationLogs", "appRules", "geofences", "alerts", "usageLogs", "mirror")
            val famRef = db.collection("families").document(family.id)
            val batch = db.batch()
            var ops = 0
            for (sub in subCollections) {
                val snap = famRef.collection(sub).whereArrayContains("memberUids", uid).get().await()
                for (doc in snap.documents) {
                    val existingMembers = (doc.get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    if (!existingMembers.containsAll(family.memberUids) && ops < 400) {
                        batch.update(
                            doc.reference,
                            mapOf(
                                "memberUids" to family.memberUids,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                        ops++
                    }
                }
            }
            if (ops > 0) batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Devices ---

    fun observeDevices(familyId: String): Flow<List<ChildDevice>> = flow {
        val uid = requireUserId()
        val path = "families/$familyId/devices"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects(ChildDevice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    suspend fun updateDeviceControls(familyId: String, deviceId: String, updates: Map<String, Any?>): Result<Unit> {
        val path = "families/$familyId/devices/$deviceId"
        return try {
            requireUserId()
            val cleaned = updates.filterValues { it != null }.toMutableMap()
            cleaned["updatedAt"] = FieldValue.serverTimestamp()
            db.document(path).update(cleaned).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDeviceTelemetry(familyId: String, deviceId: String, updates: Map<String, Any?>): Result<Unit> {
        val path = "families/$familyId/devices/$deviceId"
        return try {
            requireUserId()
            val cleaned = updates.filterValues { it != null }.toMutableMap()
            cleaned["lastSeenAt"] = FieldValue.serverTimestamp()
            cleaned["updatedAt"] = FieldValue.serverTimestamp()
            db.document(path).update(cleaned).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Approval Requests (APK & Extra Time) ---

    fun observeRequests(familyId: String): Flow<List<ApprovalRequest>> = flow {
        val uid = requireUserId()
        val path = "families/$familyId/requests"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ApprovalRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    suspend fun createRequest(
        family: Family,
        deviceId: String,
        childName: String,
        type: RequestType,
        title: String,
        packageName: String = "",
        requestedMinutes: Int = 0,
        reason: String = "",
    ): Result<Unit> {
        var path = "families/${family.id}/requests"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Judul permintaan wajib diisi." }
            val ref = db.collection(path).document()
            path = ref.path
            val now = FieldValue.serverTimestamp()
            ref.set(
                mapOf(
                    "familyId" to family.id,
                    "deviceId" to deviceId,
                    "childName" to childName.trim().take(40).ifBlank { "Anak" },
                    "type" to type.name,
                    "status" to RequestStatus.PENDING.name,
                    "title" to cleanTitle,
                    "packageName" to packageName.trim().take(160),
                    "requestedMinutes" to requestedMinutes.coerceIn(0, 180),
                    "reason" to reason.trim().take(240),
                    "parentNote" to "",
                    "ownerUid" to family.ownerUid,
                    "memberUids" to (family.memberUids + uid).distinct(),
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveRequest(
        familyId: String,
        request: ApprovalRequest,
        approved: Boolean,
        parentNote: String,
        currentDevice: ChildDevice? = null,
    ): Result<Unit> {
        val reqPath = "families/$familyId/requests/${request.id}"
        return try {
            requireUserId()
            val newStatus = if (approved) RequestStatus.APPROVED.name else RequestStatus.REJECTED.name
            val batch = db.batch()
            batch.update(
                db.document(reqPath),
                mapOf(
                    "status" to newStatus,
                    "parentNote" to parentNote.trim().take(240),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            // If approving EXTRA_TIME, automatically add bonusMinutesToday on child device
            if (approved && request.parsedType == RequestType.EXTRA_TIME && request.requestedMinutes > 0 && currentDevice != null) {
                val newBonus = (currentDevice.bonusMinutesToday + request.requestedMinutes).coerceAtMost(360)
                batch.update(
                    db.document("families/$familyId/devices/${currentDevice.id}"),
                    mapOf(
                        "bonusMinutesToday" to newBonus,
                        "locked" to false,
                        "lockReason" to "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqPath)
            Result.failure(e)
        }
    }

    // --- App Rules ---

    fun observeAppRules(familyId: String): Flow<List<AppRule>> = flow {
        val uid = requireUserId()
        val path = "families/$familyId/appRules"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.usedMinutes }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    suspend fun upsertAppRule(
        family: Family,
        deviceId: String,
        packageName: String,
        appName: String,
        category: AppCategory,
        limitMinutes: Int,
        blocked: Boolean,
        existingRuleId: String? = null,
    ): Result<Unit> {
        val safeId = existingRuleId?.takeIf { it.isNotBlank() }
            ?: SecurityUtils.sanitizeId("${deviceId}_$packageName")
        val path = "families/${family.id}/appRules/$safeId"
        return try {
            val uid = requireUserId()
            val ref = db.document(path)
            if (existingRuleId != null) {
                ref.update(
                    mapOf(
                        "appName" to appName.trim().take(60),
                        "category" to category.name,
                        "limitMinutes" to limitMinutes.coerceIn(0, 720),
                        "blocked" to blocked,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val now = FieldValue.serverTimestamp()
                ref.set(
                    mapOf(
                        "familyId" to family.id,
                        "deviceId" to deviceId,
                        "packageName" to packageName.trim().take(160),
                        "appName" to appName.trim().take(60),
                        "category" to category.name,
                        "limitMinutes" to limitMinutes.coerceIn(0, 720),
                        "usedMinutes" to 0,
                        "blocked" to blocked,
                        "ownerUid" to family.ownerUid,
                        "memberUids" to (family.memberUids + uid).distinct(),
                        "createdAt" to now,
                        "updatedAt" to now,
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAppRule(familyId: String, ruleId: String): Result<Unit> {
        val path = "families/$familyId/appRules/$ruleId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Geofences ---

    fun observeGeofences(familyId: String): Flow<List<GeofenceZone>> = flow {
        val uid = requireUserId()
        val path = "families/$familyId/geofences"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects(GeofenceZone::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    suspend fun addGeofence(
        family: Family,
        name: String,
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
    ): Result<Unit> {
        var path = "families/${family.id}/geofences"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Nama zona aman wajib diisi." }
            val ref = db.collection(path).document()
            path = ref.path
            val now = FieldValue.serverTimestamp()
            ref.set(
                mapOf(
                    "familyId" to family.id,
                    "name" to cleanName,
                    "latitude" to latitude.coerceIn(-90.0, 90.0),
                    "longitude" to longitude.coerceIn(-180.0, 180.0),
                    "radiusMeters" to radiusMeters.coerceIn(50, 5000),
                    "enabled" to true,
                    "ownerUid" to family.ownerUid,
                    "memberUids" to (family.memberUids + uid).distinct(),
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleGeofence(familyId: String, geofenceId: String, enabled: Boolean): Result<Unit> {
        val path = "families/$familyId/geofences/$geofenceId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf("enabled" to enabled, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteGeofence(familyId: String, geofenceId: String): Result<Unit> {
        val path = "families/$familyId/geofences/$geofenceId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Safety Alerts & SOS ---

    fun observeAlerts(familyId: String): Flow<List<SafetyAlert>> = flow {
        val uid = requireUserId()
        val path = "families/$familyId/alerts"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SafetyAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    suspend fun createAlert(
        family: Family,
        deviceId: String,
        childName: String,
        type: AlertType,
        severity: AlertSeverity,
        title: String,
        message: String,
        latitude: Double = 0.0,
        longitude: Double = 0.0,
    ): Result<Unit> {
        var path = "families/${family.id}/alerts"
        return try {
            val uid = requireUserId()
            val ref = db.collection(path).document()
            path = ref.path
            val now = FieldValue.serverTimestamp()
            ref.set(
                mapOf(
                    "familyId" to family.id,
                    "deviceId" to deviceId,
                    "childName" to childName.trim().take(40).ifBlank { "Anak" },
                    "type" to type.name,
                    "severity" to severity.name,
                    "title" to title.trim().take(80),
                    "message" to message.trim().take(300),
                    "acknowledged" to false,
                    "latitude" to latitude.coerceIn(-90.0, 90.0),
                    "longitude" to longitude.coerceIn(-180.0, 180.0),
                    "ownerUid" to family.ownerUid,
                    "memberUids" to (family.memberUids + uid).distinct(),
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeAlert(familyId: String, alertId: String): Result<Unit> {
        val path = "families/$familyId/alerts/$alertId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf("acknowledged" to true, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Usage Logs ---

    fun observeUsageLogs(familyId: String): Flow<List<UsageLog>> = flow {
        val uid = requireUserId()
        val path = "families/$familyId/usageLogs"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UsageLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.dayKey }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    suspend fun upsertUsageLog(
        family: Family,
        deviceId: String,
        dayKey: String,
        totalMinutes: Int,
        topAppsSummary: List<String>,
    ): Result<Unit> {
        val docId = SecurityUtils.sanitizeId("${deviceId}_$dayKey")
        val path = "families/${family.id}/usageLogs/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.document(path)
            val exists = ref.get().await().exists()
            if (exists) {
                ref.update(
                    mapOf(
                        "totalMinutes" to totalMinutes.coerceIn(0, 1440),
                        "topAppsSummary" to topAppsSummary.take(15),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val now = FieldValue.serverTimestamp()
                ref.set(
                    mapOf(
                        "familyId" to family.id,
                        "deviceId" to deviceId,
                        "dayKey" to dayKey,
                        "totalMinutes" to totalMinutes.coerceIn(0, 1440),
                        "topAppsSummary" to topAppsSummary.take(15),
                        "ownerUid" to family.ownerUid,
                        "memberUids" to (family.memberUids + uid).distinct(),
                        "createdAt" to now,
                        "updatedAt" to now,
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Authorized Screen Mirroring ---

    fun observeMirrorSession(familyId: String, deviceId: String): Flow<MirrorSession?> = flow {
        val uid = requireUserId()
        val path = "families/$familyId/mirror/$deviceId"
        emitAll(
            db.document(path)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(MirrorSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logAndRethrow(uid, OperationType.GET, path)
        )
    }

    suspend fun setMirrorViewerActive(
        familyId: String,
        deviceId: String,
        viewerActive: Boolean,
        statusMessage: String,
    ): Result<Unit> {
        val path = "families/$familyId/mirror/$deviceId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "viewerActive" to viewerActive,
                    "statusMessage" to statusMessage.take(160),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setMirrorPermissionState(
        familyId: String,
        deviceId: String,
        permissionGranted: Boolean,
        streaming: Boolean,
        statusMessage: String,
    ): Result<Unit> {
        val path = "families/$familyId/mirror/$deviceId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "permissionGranted" to permissionGranted,
                    "streaming" to streaming,
                    "statusMessage" to statusMessage.take(160),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun publishMirrorFrame(
        familyId: String,
        deviceId: String,
        frameBase64: String,
        width: Int,
        height: Int,
        seq: Int,
        statusMessage: String = "Layar langsung aktif",
    ): Result<Unit> {
        val path = "families/$familyId/mirror/$deviceId"
        return try {
            requireUserId()
            if (frameBase64.length > 650_000) {
                return Result.failure(IllegalArgumentException("Ukuran frame melebihi batas."))
            }
            db.document(path).update(
                mapOf(
                    "permissionGranted" to true,
                    "streaming" to true,
                    "frameBase64" to frameBase64,
                    "frameWidth" to width.coerceIn(0, 1920),
                    "frameHeight" to height.coerceIn(0, 1920),
                    "frameSeq" to seq.coerceAtLeast(0),
                    "statusMessage" to statusMessage.take(160),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Task-to-Earn Missions ---

    fun observeTasks(familyId: String): Flow<List<FamilyTask>> = flow {
        val uid = requireUserId()
        val path = "families/$familyId/tasks"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FamilyTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    suspend fun createTask(
        family: Family,
        deviceId: String,
        childName: String,
        title: String,
        description: String,
        rewardMinutes: Int,
    ): Result<Unit> {
        var path = "families/${family.id}/tasks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Judul misi wajib diisi." }
            val ref = db.collection(path).document()
            path = ref.path
            val now = FieldValue.serverTimestamp()
            ref.set(
                mapOf(
                    "familyId" to family.id,
                    "deviceId" to deviceId,
                    "childName" to childName.trim().take(40).ifBlank { "Anak" },
                    "title" to cleanTitle,
                    "description" to description.trim().take(240),
                    "rewardMinutes" to rewardMinutes.coerceIn(5, 180),
                    "status" to TaskStatus.OPEN.name,
                    "ownerUid" to family.ownerUid,
                    "memberUids" to (family.memberUids + uid).distinct(),
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitTaskDone(familyId: String, taskId: String): Result<Unit> {
        val path = "families/$familyId/tasks/$taskId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "status" to TaskStatus.SUBMITTED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveTask(
        familyId: String,
        task: FamilyTask,
        approved: Boolean,
        device: ChildDevice?,
    ): Result<Unit> {
        val taskPath = "families/$familyId/tasks/${task.id}"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                db.document(taskPath),
                mapOf(
                    "status" to if (approved) TaskStatus.APPROVED.name else TaskStatus.REJECTED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (approved && device != null) {
                val newBonus = (device.bonusMinutesToday + task.rewardMinutes).coerceAtMost(360)
                batch.update(
                    db.document("families/$familyId/devices/${device.id}"),
                    mapOf(
                        "bonusMinutesToday" to newBonus,
                        "locked" to false,
                        "lockReason" to "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, taskPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(familyId: String, taskId: String): Result<Unit> {
        val path = "families/$familyId/tasks/$taskId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Location History Timeline ---

    fun observeLocationLogs(familyId: String): Flow<List<LocationLog>> = flow {
        val uid = requireUserId()
        val path = "families/$familyId/locationLogs"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LocationLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    suspend fun addLocationLog(
        family: Family,
        deviceId: String,
        childName: String,
        eventLabel: String,
        zoneName: String,
        insideSafeZone: Boolean,
        latitude: Double,
        longitude: Double,
    ): Result<Unit> {
        var path = "families/${family.id}/locationLogs"
        return try {
            val uid = requireUserId()
            val ref = db.collection(path).document()
            path = ref.path
            val now = FieldValue.serverTimestamp()
            ref.set(
                mapOf(
                    "familyId" to family.id,
                    "deviceId" to deviceId,
                    "childName" to childName.trim().take(40).ifBlank { "Anak" },
                    "eventLabel" to eventLabel.trim().take(80).ifBlank { "Pembaruan lokasi" },
                    "zoneName" to zoneName.trim().take(60),
                    "insideSafeZone" to insideSafeZone,
                    "latitude" to latitude.coerceIn(-90.0, 90.0),
                    "longitude" to longitude.coerceIn(-180.0, 180.0),
                    "ownerUid" to family.ownerUid,
                    "memberUids" to (family.memberUids + uid).distinct(),
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
