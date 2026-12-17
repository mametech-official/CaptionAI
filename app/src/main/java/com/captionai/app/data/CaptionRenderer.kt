package com.captionai.app.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.ceil

/** Aynı çizici hem önizlemede hem dışa aktarmada kullanılır. */
object CaptionRenderer {

    fun render(
        caption: Caption,
        activeWord: Int,
        style: CaptionStyle,
        highlight: HighlightColor?,
        frameWidthPx: Int
    ): Bitmap {
        val scale = frameWidthPx / 360f
        val textSize = style.sizeSp * scale

        val face = when {
            style.bold && style.italic -> Typeface.BOLD_ITALIC
            style.bold -> Typeface.BOLD
            style.italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val typeface = Typeface.create(Typeface.create(style.font.family, Typeface.NORMAL), face)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            this.typeface = typeface
            this.style = Paint.Style.FILL
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            this.typeface = typeface
            this.style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeMiter = 2f
        }

        val words = caption.words.map { if (style.uppercase) it.text.uppercase() else it.text }
        val widths = words.map { fill.measureText(it) }
        val space = fill.measureText(" ")
        val maxLineWidth = frameWidthPx * 0.86f

        val lines = mutableListOf(mutableListOf<Int>())
        var lineW = 0f
        for (i in words.indices) {
            val current = lines.last()
            val add = if (current.isEmpty()) widths[i] else space + widths[i]
            if (current.isNotEmpty() && lineW + add > maxLineWidth) {
                lines += mutableListOf(i)
                lineW = widths[i]
            } else {
                current += i
                lineW += add
            }
        }
        val lineWidths = lines.map { l -> l.sumOf { widths[it].toDouble() }.toFloat() + space * (l.size - 1) }

        val fm = fill.fontMetrics
        val lineH = fm.descent - fm.ascent
        val strokePx = style.strokeWidth * scale
        val glowR = if (style.glowColor != 0) textSize * 0.35f else 0f
        val pad = if (style.backgroundColor != 0) textSize * 0.3f else 0f
        val margin = ceil(strokePx + glowR + textSize * 0.12f + 2f)

        val contentW = lineWidths.max()
        val contentH = lineH * lines.size
        val bmpW = ceil(contentW + 2 * pad + 2 * margin).toInt().coerceAtLeast(1)
        val bmpH = ceil(contentH + 2 * pad + 2 * margin).toInt().coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (style.backgroundColor != 0) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.backgroundColor }
            val r = textSize * 0.35f
            canvas.drawRoundRect(RectF(margin, margin, bmpW - margin, bmpH - margin), r, r, bgPaint)
        }

        var y = margin + pad - fm.ascent
        for ((li, line) in lines.withIndex()) {
            var x = (bmpW - lineWidths[li]) / 2f
            for (wi in line) {
                val color = if (highlight != null && wi == activeWord) highlight.argb else style.textColor
                drawWord(canvas, words[wi], x, y, color, style, fill, stroke, strokePx, glowR, textSize)
                x += widths[wi] + space
            }
            y += lineH
        }
        return bitmap
    }

    private fun drawWord(
        canvas: Canvas, text: String, x: Float, y: Float, color: Int,
        style: CaptionStyle, fill: Paint, stroke: Paint,
        strokePx: Float, glowR: Float, textSize: Float
    ) {
        if (glowR > 0f) {
            fill.color = color
            fill.setShadowLayer(glowR, 0f, 0f, style.glowColor)
            canvas.drawText(text, x, y, fill)
            canvas.drawText(text, x, y, fill)
        } else if (style.shadow) {
            fill.color = color
            fill.setShadowLayer(textSize * 0.08f, textSize * 0.04f, textSize * 0.06f, 0xCC000000.toInt())
            canvas.drawText(text, x, y, fill)
        }
        fill.clearShadowLayer()

        if (strokePx > 0f && style.strokeColor != 0) {
            stroke.color = style.strokeColor
            stroke.strokeWidth = strokePx * 2f
            canvas.drawText(text, x, y, stroke)
        }

        fill.color = color
        canvas.drawText(text, x, y, fill)
    }
}
