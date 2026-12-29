package com.example.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Base64
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.JagaAnakRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

class ScreenMirrorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var repository: JagaAnakRepository? = null

    private var activeFamilyId: String = ""
    private var activeDeviceId: String = ""
    private var frameSeq = 0
    private var lastUploadAt = 0L

    @Volatile
    private var viewerIsActive = false

    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        repository = JagaAnakRepository(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopMirroring()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
                @Suppress("DEPRECATION")
                val dataIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                activeFamilyId = intent.getStringExtra(EXTRA_FAMILY_ID).orEmpty()
                activeDeviceId = intent.getStringExtra(EXTRA_DEVICE_ID).orEmpty()

                if (resultCode != 0 && dataIntent != null && activeFamilyId.isNotBlank() && activeDeviceId.isNotBlank()) {
                    startForegroundCompat()
                    beginCapture(resultCode, dataIntent)
                } else {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat() {
        val stopIntent = Intent(this, ScreenMirrorService::class.java).apply { action = ACTION_STOP }
        val stopPi = PendingIntent.getService(
            this, 102, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openIntent = Intent(this, MainActivity::class.java)
        val openPi = PendingIntent.getActivity(
            this, 101, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("JagaAnak • Berbagi Layar Aktif")
            .setContentText("Orang tua memiliki izin untuk memantau layar perangkat ini.")
            .setContentIntent(openPi)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Hentikan", stopPi)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun beginCapture(resultCode: Int, dataIntent: Intent) {
        try {
            val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = mgr.getMediaProjection(resultCode, dataIntent) ?: run {
                stopSelf()
                return
            }
            mediaProjection = projection
            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    stopMirroring()
                    stopSelf()
                }
            }, handler)

            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay?.getRealMetrics(metrics)
            val srcW = metrics.widthPixels.coerceAtLeast(360)
            val srcH = metrics.heightPixels.coerceAtLeast(640)
            val density = metrics.densityDpi.coerceAtLeast(160)

            // Low-bandwidth crisp preview size so Base64 stays well under Firestore 1MB limit
            val targetWidth = 360
            val targetHeight = ((srcH.toFloat() / srcW.toFloat()) * targetWidth).toInt().coerceIn(480, 820)

            imageReader = ImageReader.newInstance(targetWidth, targetHeight, PixelFormat.RGBA_8888, 2)
            virtualDisplay = projection.createVirtualDisplay(
                "JagaAnakMirror",
                targetWidth,
                targetHeight,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader?.surface,
                null,
                handler
            )

            _mirroringActive.value = true

            // Observe viewerActive so frames upload ONLY while parent is viewing the Layar tab
            serviceScope.launch {
                repository?.setMirrorPermissionState(
                    activeFamilyId,
                    activeDeviceId,
                    permissionGranted = true,
                    streaming = true,
                    statusMessage = "Siap — layar diizinkan untuk dipantau orang tua"
                )
                repository?.observeMirrorSession(activeFamilyId, activeDeviceId)?.collect { session ->
                    viewerIsActive = session?.viewerActive == true
                }
            }

            imageReader?.setOnImageAvailableListener({ reader ->
                val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    val now = System.currentTimeMillis()
                    if (!viewerIsActive || now - lastUploadAt < UPLOAD_INTERVAL_MS) return@setOnImageAvailableListener
                    lastUploadAt = now

                    val plane = image.planes[0]
                    val buffer = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * image.width

                    val rawBmp = Bitmap.createBitmap(
                        image.width + rowPadding / pixelStride,
                        image.height,
                        Bitmap.Config.ARGB_8888
                    )
                    rawBmp.copyPixelsFromBuffer(buffer)
                    val cropped = Bitmap.createBitmap(rawBmp, 0, 0, image.width, image.height)
                    rawBmp.recycle()

                    val out = ByteArrayOutputStream()
                    cropped.compress(Bitmap.CompressFormat.JPEG, 42, out)
                    cropped.recycle()
                    val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)

                    if (b64.length <= 620_000) {
                        val seq = ++frameSeq
                        val w = image.width
                        val h = image.height
                        serviceScope.launch {
                            repository?.publishMirrorFrame(
                                familyId = activeFamilyId,
                                deviceId = activeDeviceId,
                                frameBase64 = b64,
                                width = w,
                                height = h,
                                seq = seq,
                                statusMessage = "Layar langsung aktif"
                            )
                        }
                    }
                } catch (e: Exception) {
                    Log.w("ScreenMirrorService", "Frame capture failed: ${e.message}")
                } finally {
                    image.close()
                }
            }, handler)
        } catch (e: Exception) {
            Log.e("ScreenMirrorService", "Failed to start capture", e)
            stopSelf()
        }
    }

    private fun stopMirroring() {
        _mirroringActive.value = false
        try {
            virtualDisplay?.release()
            virtualDisplay = null
            imageReader?.close()
            imageReader = null
            mediaProjection?.stop()
            mediaProjection = null
        } catch (_: Exception) {
        }
        if (activeFamilyId.isNotBlank() && activeDeviceId.isNotBlank()) {
            serviceScope.launch {
                repository?.setMirrorPermissionState(
                    activeFamilyId,
                    activeDeviceId,
                    permissionGranted = false,
                    streaming = false,
                    statusMessage = "Sesi berbagi layar dihentikan di HP anak"
                )
            }
        }
    }

    override fun onDestroy() {
        stopMirroring()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.mirror_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.mirror_channel_desc)
            }
            nm?.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "jagaanak_mirror_channel"
        private const val NOTIF_ID = 7001
        private const val UPLOAD_INTERVAL_MS = 2200L

        const val ACTION_START = "com.example.action.START_MIRROR"
        const val ACTION_STOP = "com.example.action.STOP_MIRROR"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_FAMILY_ID = "extra_family_id"
        const val EXTRA_DEVICE_ID = "extra_device_id"

        private val _mirroringActive = MutableStateFlow(false)
        val mirroringActive: StateFlow<Boolean> = _mirroringActive.asStateFlow()

        fun start(context: Context, resultCode: Int, data: Intent, familyId: String, deviceId: String) {
            val intent = Intent(context, ScreenMirrorService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
                putExtra(EXTRA_FAMILY_ID, familyId)
                putExtra(EXTRA_DEVICE_ID, deviceId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ScreenMirrorService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }
    }
}
