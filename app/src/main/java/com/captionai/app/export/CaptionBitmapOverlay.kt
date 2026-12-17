package com.captionai.app.export

import android.graphics.Bitmap
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlaySettings
import com.captionai.app.data.Caption
import com.captionai.app.data.CaptionRenderer
import com.captionai.app.data.CaptionStyle
import com.captionai.app.data.HighlightColor
import com.captionai.app.data.activeAt

/** Her karede o anki altyazıyı bitmap olarak videonun üstüne bindirir. */
@OptIn(UnstableApi::class)
class CaptionBitmapOverlay(
    private val captions: List<Caption>,
    private val style: CaptionStyle,
    private val highlight: HighlightColor?,
    private val frameWidthPx: Int
) : BitmapOverlay() {

    private val empty: Bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
    private var lastKey: Long = Long.MIN_VALUE
    private var lastBitmap: Bitmap = empty

    private val settings: OverlaySettings = OverlaySettings.Builder()
        .setBackgroundFrameAnchor(0f, style.position.anchorY)
        .setOverlayFrameAnchor(0f, 0f)
        .build()

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val ms = presentationTimeUs / 1000
        val active = captions.activeAt(ms)
        val key = if (active == null) -1L
        else active.captionIndex * 1000L + (if (highlight != null) active.wordIndex else 0)
        if (key != lastKey) {
            lastBitmap = if (active == null) empty
            else CaptionRenderer.render(
                captions[active.captionIndex], active.wordIndex, style, highlight, frameWidthPx
            )
            lastKey = key
        }
        return lastBitmap
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings = settings
}
