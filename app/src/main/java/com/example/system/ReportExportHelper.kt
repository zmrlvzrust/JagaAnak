package com.example.system

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.ChildDevice
import com.example.data.Family
import com.example.data.FamilyTask
import com.example.data.SafetyAlert
import com.example.data.SecurityUtils
import com.example.data.TaskStatus
import com.example.data.UsageLog
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExportHelper {

    fun buildWeeklySummaryText(
        family: Family,
        device: ChildDevice,
        logs: List<UsageLog>,
        alerts: List<SafetyAlert>,
        tasks: List<FamilyTask>,
    ): String {
        val recentLogs = logs.filter { it.deviceId == device.id }.takeLast(7)
        val totalWeekMinutes = recentLogs.sumOf { it.totalMinutes }
        val avgMinutes = if (recentLogs.isEmpty()) 0 else totalWeekMinutes / recentLogs.size
        val approvedTasks = tasks.count { it.deviceId == device.id && it.parsedStatus == TaskStatus.APPROVED }
        val recentAlerts = alerts.filter { it.deviceId == device.id }.take(5)
        val dateStr = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")).format(Date())

        return buildString {
            appendLine("LAPORAN MINGGUAN JAGAANAK")
            appendLine("Keluarga: ${family.name}")
            appendLine("Perangkat: ${device.childName} (${device.deviceModel})")
            appendLine("Dibuat: $dateStr")
            appendLine("--------------------------------")
            appendLine("Total 7 Hari: ${SecurityUtils.formatMinutes(totalWeekMinutes)}")
            appendLine("Rata-rata Harian: ${SecurityUtils.formatMinutes(avgMinutes)}")
            appendLine("Batas Sekolah: ${SecurityUtils.formatMinutes(device.dailyLimitMinutes)} | Akhir Pekan: ${SecurityUtils.formatMinutes(device.weekendLimitMinutes)}")
            appendLine("Baterai Terakhir: ${device.batteryPercent}% | Zona Aman: ${if (device.insideSafeZone) "Ya" else "Tidak"}")
            appendLine("Misi Selesai & Disetujui: $approvedTasks")
            appendLine()
            appendLine("Rincian Waktu Layar:")
            if (recentLogs.isEmpty()) {
                appendLine("- Belum ada catatan harian")
            } else {
                recentLogs.forEach { log ->
                    appendLine("- ${log.dayKey}: ${SecurityUtils.formatMinutes(log.totalMinutes)}")
                }
            }
            appendLine()
            appendLine("Peringatan Terbaru:")
            if (recentAlerts.isEmpty()) {
                appendLine("- Tidak ada peringatan tercatat")
            } else {
                recentAlerts.forEach { alert ->
                    appendLine("- [${alert.parsedSeverity.label}] ${alert.title}")
                }
            }
        }
    }

    fun shareWeeklyTextReport(
        context: Context,
        family: Family,
        device: ChildDevice,
        logs: List<UsageLog>,
        alerts: List<SafetyAlert>,
        tasks: List<FamilyTask>,
    ) {
        val summary = buildWeeklySummaryText(family, device, logs, alerts, tasks)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Laporan Mingguan JagaAnak - ${device.childName}")
            putExtra(Intent.EXTRA_TEXT, summary)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan Laporan Teks"))
    }

    fun shareWeeklyPdfReport(
        context: Context,
        family: Family,
        device: ChildDevice,
        logs: List<UsageLog>,
        alerts: List<SafetyAlert>,
        tasks: List<FamilyTask>,
    ): Result<File> {
        return try {
            val recentLogs = logs.filter { it.deviceId == device.id }.takeLast(7)
            val totalWeekMinutes = recentLogs.sumOf { it.totalMinutes }
            val avgMinutes = if (recentLogs.isEmpty()) 0 else totalWeekMinutes / recentLogs.size
            val approvedTasks = tasks.count { it.deviceId == device.id && it.parsedStatus == TaskStatus.APPROVED }
            val recentAlerts = alerts.filter { it.deviceId == device.id }.take(6)
            val dateStr = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())

            val pdf = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0C676A")
                style = Paint.Style.FILL
            }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 22f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D9F2F0")
                textSize = 12f
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0C676A")
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1D2A2C")
                textSize = 11.5f
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#546B6E")
                textSize = 10f
            }
            val barBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E3ECEC")
            }
            val barFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0E8A8E")
            }
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CFDCDC")
                strokeWidth = 1f
            }

            // Header Banner
            canvas.drawRect(0f, 0f, 595f, 108f, headerPaint)
            canvas.drawText("Laporan Mingguan JagaAnak", 36f, 46f, titlePaint)
            canvas.drawText("${family.name}  •  ${device.childName} (${device.deviceModel})", 36f, 70f, subHeaderPaint)
            canvas.drawText("Dibuat pada: $dateStr", 36f, 90f, subHeaderPaint)

            var y = 142f
            canvas.drawText("Ringkasan Utama", 36f, y, sectionPaint)
            y += 22f
            canvas.drawText("Total Waktu Layar (7 hari): ${SecurityUtils.formatMinutes(totalWeekMinutes)}", 36f, y, bodyPaint)
            canvas.drawText("Rata-rata Harian: ${SecurityUtils.formatMinutes(avgMinutes)}", 320f, y, bodyPaint)
            y += 20f
            canvas.drawText("Batas Hari Sekolah: ${SecurityUtils.formatMinutes(device.dailyLimitMinutes)}", 36f, y, bodyPaint)
            canvas.drawText("Batas Akhir Pekan: ${SecurityUtils.formatMinutes(device.weekendLimitMinutes)}", 320f, y, bodyPaint)
            y += 20f
            canvas.drawText("Misi Disetujui: $approvedTasks tugas", 36f, y, bodyPaint)
            canvas.drawText("Baterai: ${device.batteryPercent}%  •  Zona Aman: ${if (device.insideSafeZone) "Ya" else "Tidak"}", 320f, y, bodyPaint)

            y += 20f
            canvas.drawLine(36f, y, 559f, y, dividerPaint)
            y += 28f

            // Usage Bars
            canvas.drawText("Rincian Waktu Layar Harian", 36f, y, sectionPaint)
            y += 22f
            if (recentLogs.isEmpty()) {
                canvas.drawText("Belum ada catatan waktu layar dalam 7 hari terakhir.", 36f, y, mutedPaint)
                y += 20f
            } else {
                val maxMin = maxOf(device.dailyLimitMinutes, recentLogs.maxOf { it.totalMinutes }, 60)
                recentLogs.forEach { log ->
                    canvas.drawText(log.dayKey, 36f, y + 11f, bodyPaint)
                    val barLeft = 140f
                    val barWidth = 310f
                    canvas.drawRoundRect(barLeft, y, barLeft + barWidth, y + 14f, 6f, 6f, barBgPaint)
                    val frac = (log.totalMinutes.toFloat() / maxMin.toFloat()).coerceIn(0f, 1f)
                    canvas.drawRoundRect(barLeft, y, barLeft + barWidth * frac, y + 14f, 6f, 6f, barFillPaint)
                    canvas.drawText(SecurityUtils.formatMinutes(log.totalMinutes), 464f, y + 11f, bodyPaint)
                    y += 26f
                }
            }

            y += 12f
            canvas.drawLine(36f, y, 559f, y, dividerPaint)
            y += 28f

            // Alerts Section
            canvas.drawText("Riwayat Peringatan Keamanan Terbaru", 36f, y, sectionPaint)
            y += 22f
            if (recentAlerts.isEmpty()) {
                canvas.drawText("Tidak ada peringatan keamanan yang tercatat.", 36f, y, mutedPaint)
                y += 20f
            } else {
                recentAlerts.forEach { alert ->
                    val timeStr = SecurityUtils.formatDayTime(alert.createdAt?.toDate())
                    canvas.drawText("• [${alert.parsedSeverity.label}] ${alert.title} ($timeStr)", 36f, y, bodyPaint)
                    y += 16f
                    canvas.drawText(alert.message.take(92), 48f, y, mutedPaint)
                    y += 22f
                }
            }

            y = maxOf(y + 16f, 795f)
            canvas.drawLine(36f, y, 559f, y, dividerPaint)
            canvas.drawText("Dokumen ini dibuat otomatis di perangkat oleh aplikasi JagaAnak.", 36f, y + 18f, mutedPaint)

            pdf.finishPage(page)

            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safeName = device.childName.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "_").ifBlank { "anak" }
            val file = File(reportsDir, "laporan_jagaanak_${safeName}_${SecurityUtils.todayKey()}.pdf")
            FileOutputStream(file).use { out -> pdf.writeTo(out) }
            pdf.close()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Laporan Mingguan JagaAnak - ${device.childName}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Bagikan Laporan PDF"))
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
