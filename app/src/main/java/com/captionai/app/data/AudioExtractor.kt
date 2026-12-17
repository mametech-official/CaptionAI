package com.captionai.app.data

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object AudioExtractor {

    /** Videodan yalnızca sesi AAC (.m4a) olarak çıkarır. Transformer ana thread'de çalışır. */
    @OptIn(UnstableApi::class)
    suspend fun extract(
        context: Context,
        video: Uri,
        output: File,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.Main) {
        output.parentFile?.mkdirs()
        if (output.exists()) output.delete()

        var transformer: Transformer? = null

        coroutineScope {
            val poller = launch {
                val holder = ProgressHolder()
                while (isActive) {
                    val t = transformer
                    if (t != null &&
                        t.getProgress(holder) != Transformer.PROGRESS_STATE_NOT_STARTED
                    ) {
                        onProgress(holder.progress / 100f)
                    }
                    delay(250)
                }
            }
            try {
                suspendCancellableCoroutine<Unit> { cont ->
                    val t = Transformer.Builder(context)
                        .setAudioMimeType(MimeTypes.AUDIO_AAC)
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                if (cont.isActive) cont.resume(Unit)
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException
                            ) {
                                if (cont.isActive) cont.resumeWithException(
                                    Exception("Ses çıkarılamadı: videoda ses kanalı olmayabilir. (${exportException.errorCodeName})")
                                )
                            }
                        })
                        .build()
                    transformer = t
                    cont.invokeOnCancellation {
                        Handler(Looper.getMainLooper()).post { t.cancel() }
                    }
                    val item = EditedMediaItem.Builder(MediaItem.fromUri(video))
                        .setRemoveVideo(true)
                        .build()
                    t.start(item, output.absolutePath)
                }
            } finally {
                poller.cancel()
            }
        }
        onProgress(1f)
        output
    }
}
