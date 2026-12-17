package com.captionai.app.export

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.google.common.collect.ImmutableList
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Altyazılı videoyu arka planda (ön plan servisi) üretir. */
@OptIn(UnstableApi::class)
class ExportService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var transformer: Transformer? = null
    private var outFile: File? = null
    private var running = false

    private val poll = object : Runnable {
        override fun run() {
            val t = transformer ?: return
            if (ExportBus.cancelRequested) {
                cancelExport()
                return
            }
            val holder = ProgressHolder()
            if (t.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                val p = holder.progress / 100f
                ExportBus.status.value = ExportStatus.Running(p * 0.97f)
                notify(buildNotification((p * 97).toInt(), "Altyazılar videoya işleniyor"))
            }
            handler.postDelayed(this, 300)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        startForegroundCompat(buildNotification(0, "Hazırlanıyor"))

        if (running) return START_NOT_STICKY
        val req = ExportBus.pending
        if (req == null) {
            ExportBus.status.value = ExportStatus.Failed("Dışa aktarma isteği bulunamadı.")
            finish()
            return START_NOT_STICKY
        }
        running = true
        ExportBus.cancelRequested = false
        try {
            begin(req)
        } catch (e: Throwable) {
            fail("Dışa aktarma başlatılamadı: ${e.message}")
        }
        return START_NOT_STICKY
    }

    private fun begin(req: ExportRequest) {
        val file = File(cacheDir, "export/captioned_${System.currentTimeMillis()}.mp4")
        file.parentFile?.mkdirs()
        outFile = file

        val srcW = if (req.srcWidth > 0) req.srcWidth else 1080
        val srcH = if (req.srcHeight > 0) req.srcHeight else 1920
        val ratio = req.settings.resolution.shortSide.toFloat() / min(srcW, srcH)
        val tw = even(srcW * ratio)
        val th = even(srcH * ratio)

        val videoEffects = mutableListOf<Effect>()
        videoEffects += FrameDropEffect.createDefaultFrameDropEffect(req.settings.fps.toFloat())
        videoEffects += Presentation.createForWidthAndHeight(tw, th, Presentation.LAYOUT_SCALE_TO_FIT)
        if (req.captions.isNotEmpty()) {
            val overlay = CaptionBitmapOverlay(req.captions, req.style, req.highlight, tw)
            videoEffects += OverlayEffect(ImmutableList.of<TextureOverlay>(overlay))
        }

        val video = EditedMediaItem.Builder(MediaItem.fromUri(req.videoUri))
            .setEffects(Effects(emptyList<AudioProcessor>(), videoEffects))
            .build()

        val sequences = mutableListOf(EditedMediaItemSequence(listOf(video)))
        val music = req.musicUri
        if (music != null) {
            val musicItem = EditedMediaItem.Builder(MediaItem.fromUri(music))
                .setRemoveVideo(true)
                .setEffects(
                    Effects(
                        listOf<AudioProcessor>(VolumeAudioProcessor(req.musicVolume.coerceIn(0f, 1f))),
                        emptyList<Effect>()
                    )
                )
                .build()
            sequences += EditedMediaItemSequence(listOf(musicItem), true)
        }
        val composition = Composition.Builder(sequences).build()

        var bitrate = req.settings.resolution.baseBitrate
        if (req.settings.fps > 30) bitrate = (bitrate * 1.5f).toInt()

        val encoderFactory = DefaultEncoderFactory.Builder(this)
            .setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder().setBitrate(bitrate).build()
            )
            .setEnableFallback(true)
            .build()

        val t = Transformer.Builder(this)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setEncoderFactory(encoderFactory)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    onTransformDone(file)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    file.delete()
                    fail("Dışa aktarma hatası: ${exportException.errorCodeName}\n${exportException.message ?: ""}")
                }
            })
            .build()
        transformer = t
        t.start(composition, file.absolutePath)
        handler.postDelayed(poll, 300)
    }

    private fun onTransformDone(file: File) {
        handler.removeCallbacks(poll)
        transformer = null
        ExportBus.status.value = ExportStatus.Running(0.98f)
        Thread {
            try {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val uri = MediaSaver.saveVideo(applicationContext, file, "CaptionAI_$stamp.mp4")
                file.delete()
                ExportBus.status.value = ExportStatus.Done(uri)
                handler.post { notifyDone() }
            } catch (e: Exception) {
                ExportBus.status.value = ExportStatus.Failed("Galeriye kaydedilemedi: ${e.message}")
            } finally {
                handler.post { finish() }
            }
        }.start()
    }

    private fun cancelExport() {
        handler.removeCallbacks(poll)
        transformer?.cancel()
        transformer = null
        outFile?.delete()
        ExportBus.cancelRequested = false
        ExportBus.status.value = ExportStatus.Failed("Dışa aktarma iptal edildi.")
        finish()
    }

    private fun fail(message: String) {
        handler.removeCallbacks(poll)
        transformer = null
        ExportBus.status.value = ExportStatus.Failed(message)
        finish()
    }

    private fun finish() {
        running = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(poll)
        transformer?.cancel()
        transformer = null
        super.onDestroy()
    }

    private fun even(v: Float): Int = max(2, (v.roundToInt() / 2) * 2)

    // ---- Bildirim ----

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL, "Dışa aktarma", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    private fun contentIntent(): PendingIntent? {
        val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        return PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE)
    }

    private fun buildNotification(percent: Int, text: String): Notification =
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("CaptionAI")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent, false)
            .setContentIntent(contentIntent())
            .build()

    private fun notify(n: Notification) {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, n)
    }

    private fun notifyDone() {
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setContentTitle("CaptionAI")
            .setContentText("Video Galeri'ye kaydedildi")
            .setAutoCancel(true)
            .setContentIntent(contentIntent())
            .build()
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID + 1, n)
    }

    private fun startForegroundCompat(n: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    companion object {
        private const val CHANNEL = "export"
        private const val NOTIF_ID = 42

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, ExportService::class.java))
        }
    }
}
