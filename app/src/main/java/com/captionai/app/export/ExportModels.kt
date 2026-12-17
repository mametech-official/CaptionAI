package com.captionai.app.export

import android.net.Uri
import com.captionai.app.data.Caption
import com.captionai.app.data.CaptionStyle
import com.captionai.app.data.HighlightColor
import kotlinx.coroutines.flow.MutableStateFlow

enum class ExportResolution(val label: String, val shortSide: Int, val baseBitrate: Int) {
    P480("480p", 480, 2_500_000),
    P720("720p", 720, 5_000_000),
    P1080("1080p", 1080, 10_000_000),
    K2("2K", 1440, 16_000_000),
    K4("4K", 2160, 35_000_000)
}

val EXPORT_FPS = listOf(24, 25, 30, 50, 60)

data class ExportSettings(
    val resolution: ExportResolution = ExportResolution.P1080,
    val fps: Int = 30
)

data class ExportRequest(
    val videoUri: Uri,
    val srcWidth: Int,
    val srcHeight: Int,
    val captions: List<Caption>,
    val style: CaptionStyle,
    val highlight: HighlightColor?,
    val musicUri: Uri?,
    val musicVolume: Float,
    val settings: ExportSettings
)

sealed interface ExportStatus {
    data object Idle : ExportStatus
    data class Running(val progress: Float) : ExportStatus
    data class Done(val uri: Uri) : ExportStatus
    data class Failed(val message: String) : ExportStatus
}

/** Activity ile ön plan servisi arasında durum/istek köprüsü (aynı süreç). */
object ExportBus {
    val status = MutableStateFlow<ExportStatus>(ExportStatus.Idle)

    @Volatile
    var pending: ExportRequest? = null

    @Volatile
    var cancelRequested: Boolean = false

    fun requestCancel() {
        cancelRequested = true
    }
}
