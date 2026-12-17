package com.captionai.app.data

data class Word(val text: String, val startMs: Long, val endMs: Long)

data class Caption(val id: Int, val words: List<Word>) {
    val startMs: Long get() = words.first().startMs
    val endMs: Long get() = words.last().endMs
    val text: String get() = words.joinToString(" ") { it.text }
}

data class ActiveCaption(val captionIndex: Int, val wordIndex: Int)

/** Verilen zamanda ekranda olması gereken altyazıyı ve konuşulan kelimeyi döndürür. */
fun List<Caption>.activeAt(positionMs: Long, tailMs: Long = 350L): ActiveCaption? {
    val ci = indexOfLast { it.startMs <= positionMs }
    if (ci < 0) return null
    val caption = this[ci]
    if (positionMs > caption.endMs + tailMs) return null
    val wi = caption.words.indexOfLast { it.startMs <= positionMs }.coerceAtLeast(0)
    return ActiveCaption(ci, wi)
}

/** code = null -> otomatik algıla. Ayarlarda "auto" olarak saklanır. */
data class Language(val code: String?, val label: String)

val SUPPORTED_LANGUAGES = listOf(
    Language(null, "Otomatik algıla"),
    Language("tr", "Türkçe"),
    Language("en", "English"),
    Language("de", "Deutsch"),
    Language("es", "Español"),
    Language("fr", "Français"),
    Language("it", "Italiano"),
    Language("pt", "Português"),
    Language("ru", "Русский"),
    Language("uk", "Українська"),
    Language("pl", "Polski"),
    Language("nl", "Nederlands"),
    Language("ar", "العربية"),
    Language("hi", "हिन्दी"),
    Language("ja", "日本語"),
    Language("ko", "한국어")
)

fun languageLabel(code: String): String =
    SUPPORTED_LANGUAGES.firstOrNull { (it.code ?: "auto") == code }?.label ?: code

/** Kelime listesini ekranda okunabilir kısa altyazı bloklarına böler. */
fun buildCaptions(
    words: List<Word>,
    maxWords: Int = 3,
    maxChars: Int = 20,
    gapMs: Long = 600L
): List<Caption> {
    val result = mutableListOf<Caption>()
    var current = mutableListOf<Word>()

    fun flush() {
        if (current.isNotEmpty()) {
            result += Caption(result.size, current.toList())
            current = mutableListOf()
        }
    }

    for (w in words) {
        if (current.isNotEmpty()) {
            val gap = w.startMs - current.last().endMs
            val chars = current.sumOf { it.text.length + 1 } + w.text.length
            if (current.size >= maxWords || chars > maxChars || gap > gapMs) flush()
        }
        current += w
        val t = w.text.trimEnd()
        if (t.endsWith(".") || t.endsWith("?") || t.endsWith("!") || t.endsWith("…")) flush()
    }
    flush()
    return result
}
