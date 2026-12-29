package com.example.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object SecurityUtils {
    private val random = SecureRandom()
    private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun generateSalt(length: Int = 16): String {
        val bytes = ByteArray(length)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }.take(32)
    }

    fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hashBytes = digest.digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return hashBytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, salt: String, expectedHash: String): Boolean {
        if (pin.length !in 4..6 || salt.isBlank() || expectedHash.length != 64) return false
        return MessageDigest.isEqual(
            hashPin(pin, salt).toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8)
        )
    }

    fun generatePairingCode(): String {
        return buildString(6) {
            repeat(6) {
                append(CODE_CHARS[random.nextInt(CODE_CHARS.length)])
            }
        }
    }

    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    fun isWithinSchedule(startHHMM: String, endHHMM: String, now: Calendar = Calendar.getInstance()): Boolean {
        val start = parseMinutesOfDay(startHHMM) ?: return false
        val end = parseMinutesOfDay(endHHMM) ?: return false
        val current = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        return if (start <= end) {
            current in start until end
        } else {
            // Overnight range (e.g., 21:00 -> 06:30)
            current >= start || current < end
        }
    }

    private fun parseMinutesOfDay(hhmm: String): Int? {
        val parts = hhmm.split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun isWeekend(now: Calendar = Calendar.getInstance()): Boolean {
        val dow = now.get(Calendar.DAY_OF_WEEK)
        return dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
    }

    fun effectiveDailyLimit(device: ChildDevice, now: Calendar = Calendar.getInstance()): Int {
        return if (device.weekendScheduleEnabled && isWeekend(now)) {
            device.weekendLimitMinutes.coerceIn(15, 720)
        } else {
            device.dailyLimitMinutes.coerceIn(15, 720)
        }
    }

    fun effectiveBedtime(device: ChildDevice, now: Calendar = Calendar.getInstance()): Pair<String, String> {
        return if (device.weekendScheduleEnabled && isWeekend(now)) {
            device.weekendBedtimeStart to device.weekendBedtimeEnd
        } else {
            device.bedtimeStart to device.bedtimeEnd
        }
    }

    fun formatTimeHHMM(date: Date?): String {
        if (date == null) return "--:--"
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
    }

    fun formatDayTime(date: Date?): String {
        if (date == null) return ""
        return SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(date)
    }

    fun todayKey(date: Date = Date()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

    fun formatMinutes(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "${h}j ${m}m"
            h > 0 -> "${h} jam"
            else -> "$m mnt"
        }
    }

    fun sanitizeId(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100).ifBlank { "id_default" }
    }
}
