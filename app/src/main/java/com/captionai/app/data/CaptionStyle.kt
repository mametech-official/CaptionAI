package com.captionai.app.data

enum class CaptionFont(val label: String, val family: String) {
    SANS("Sans", "sans-serif"),
    BLACK("Black", "sans-serif-black"),
    CONDENSED("Condensed", "sans-serif-condensed"),
    SERIF("Serif", "serif"),
    MONO("Mono", "monospace"),
    CURSIVE("Cursive", "cursive")
}

/** anchorY: -1 (alt) ... +1 (üst), video karesine göre. */
enum class CaptionPosition(val label: String, val anchorY: Float) {
    TOP("Üst", 0.62f),
    CENTER("Orta", 0f),
    BOTTOM("Alt", -0.5f)
}

enum class HighlightColor(val label: String, val argb: Int) {
    YELLOW("Sarı", 0xFFFFEB3B.toInt()),
    GREEN("Yeşil", 0xFF39FF6A.toInt())
}

/**
 * Renkler ARGB Int. 0 = yok (şeffaf).
 * sizeSp ve strokeWidth, 360 birim genişlikli referans kareye göre; her çözünürlüğe orantılı ölçeklenir.
 */
data class CaptionStyle(
    val name: String,
    val font: CaptionFont,
    val sizeSp: Float,
    val bold: Boolean,
    val italic: Boolean,
    val uppercase: Boolean,
    val textColor: Int,
    val strokeColor: Int,
    val strokeWidth: Float,
    val shadow: Boolean,
    val glowColor: Int,
    val backgroundColor: Int,
    val position: CaptionPosition
)

object CaptionPresets {
    private fun c(v: Long) = v.toInt()

    val ViralPunch = CaptionStyle(
        name = "Viral Punch", font = CaptionFont.BLACK, sizeSp = 30f,
        bold = true, italic = true, uppercase = true,
        textColor = c(0xFFFFFFFF), strokeColor = c(0xFF000000), strokeWidth = 2.6f,
        shadow = true, glowColor = 0, backgroundColor = 0, position = CaptionPosition.BOTTOM
    )
    val PurplePulse = CaptionStyle(
        name = "Purple Pulse", font = CaptionFont.SANS, sizeSp = 24f,
        bold = true, italic = false, uppercase = false,
        textColor = c(0xFFFFFFFF), strokeColor = 0, strokeWidth = 0f,
        shadow = false, glowColor = 0, backgroundColor = c(0xFF6C47FF), position = CaptionPosition.BOTTOM
    )
    val NeonImpact = CaptionStyle(
        name = "Neon Impact", font = CaptionFont.BLACK, sizeSp = 28f,
        bold = true, italic = false, uppercase = true,
        textColor = c(0xFF00F0FF), strokeColor = 0, strokeWidth = 0f,
        shadow = false, glowColor = c(0xFF00F0FF), backgroundColor = 0, position = CaptionPosition.CENTER
    )
    val ClassicBeige = CaptionStyle(
        name = "Classic Beige", font = CaptionFont.SERIF, sizeSp = 26f,
        bold = true, italic = false, uppercase = false,
        textColor = c(0xFFF5E6C8), strokeColor = c(0xFF2B2118), strokeWidth = 1.2f,
        shadow = true, glowColor = 0, backgroundColor = 0, position = CaptionPosition.BOTTOM
    )
    val Minimal = CaptionStyle(
        name = "Minimal", font = CaptionFont.SANS, sizeSp = 20f,
        bold = false, italic = false, uppercase = false,
        textColor = c(0xFFFFFFFF), strokeColor = 0, strokeWidth = 0f,
        shadow = true, glowColor = 0, backgroundColor = 0, position = CaptionPosition.BOTTOM
    )

    val all = listOf(ViralPunch, PurplePulse, NeonImpact, ClassicBeige, Minimal)
}
