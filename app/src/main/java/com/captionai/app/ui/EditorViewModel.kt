package com.captionai.app.ui

import android.app.Application
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.captionai.app.data.AudioExtractor
import com.captionai.app.data.Caption
import com.captionai.app.data.CaptionPresets
import com.captionai.app.data.CaptionStyle
import com.captionai.app.data.GeminiClient
import com.captionai.app.data.HighlightColor
import com.captionai.app.data.SettingsStore
import com.captionai.app.data.WhisperClient
import com.captionai.app.data.Word
import com.captionai.app.data.buildCaptions
import com.captionai.app.export.ExportBus
import com.captionai.app.export.ExportRequest
import com.captionai.app.export.ExportService
import com.captionai.app.export.ExportSettings
import com.captionai.app.export.ExportStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface TranscribeState {
    data object Idle : TranscribeState
    data class Running(val stage: String, val progress: Float?) : TranscribeState
    data class Error(val message: String) : TranscribeState
}

data class EditorState(
    val videoUri: Uri? = null,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val durationMs: Long = 0,
    val captions: List<Caption> = emptyList(),
    val style: CaptionStyle = CaptionPresets.ViralPunch,
    val highlightEnabled: Boolean = false,
    val highlightColor: HighlightColor = HighlightColor.YELLOW,
    val musicUri: Uri? = null,
    val musicName: String? = null,
    val musicVolume: Float = 0.35f,
    val language: String = "tr",
    val transcribe: TranscribeState = TranscribeState.Idle,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false
) {
    val activeHighlight: HighlightColor? get() = if (highlightEnabled) highlightColor else null
    val shortSide: Int get() = if (videoWidth > 0 && videoHeight > 0) minOf(videoWidth, videoHeight) else 0
    val resolutionLabel: String get() = if (shortSide > 0) "${shortSide}p" else "—"
}

class EditorViewModel(app: Application) : AndroidViewModel(app) {

    val settings: SettingsStore by lazy { SettingsStore(app) }
    private val whisper = WhisperClient()
    private val gemini = GeminiClient()

    private val _state = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = _state.asStateFlow()

    private var transcribeJob: Job? = null

    init {
        viewModelScope.launch {
            val lang = withContext(Dispatchers.IO) { settings.languageCode }
            _state.update { it.copy(language = lang) }
        }
    }

    // ---------- Geri al / yinele ----------

    private data class Snapshot(
        val captions: List<Caption>,
        val style: CaptionStyle,
        val highlightEnabled: Boolean,
        val highlightColor: HighlightColor
    )

    private val undoStack = ArrayDeque<Snapshot>()
    private val redoStack = ArrayDeque<Snapshot>()
    private var lastKey: String? = null
    private var lastTime = 0L

    private fun snap(s: EditorState) =
        Snapshot(s.captions, s.style, s.highlightEnabled, s.highlightColor)

    /** key verilirse aynı key ile 1.2 sn içindeki ardışık değişiklikler tek geri alma adımı olur. */
    private fun commit(key: String? = null, change: (EditorState) -> EditorState) {
        val now = System.currentTimeMillis()
        val cur = _state.value
        val coalesce = key != null && key == lastKey && now - lastTime < 1200
        if (!coalesce) {
            undoStack.addLast(snap(cur))
            if (undoStack.size > 60) undoStack.removeFirst()
            redoStack.clear()
        }
        lastKey = key
        lastTime = now
        _state.value = change(cur).copy(
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty()
        )
    }

    private fun restore(cur: EditorState, s: Snapshot) = cur.copy(
        captions = s.captions,
        style = s.style,
        highlightEnabled = s.highlightEnabled,
        highlightColor = s.highlightColor,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty()
    )

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        val cur = _state.value
        redoStack.addLast(snap(cur))
        lastKey = null
        _state.value = restore(cur, prev)
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        val cur = _state.value
        undoStack.addLast(snap(cur))
        lastKey = null
        _state.value = restore(cur, next)
    }

    // ---------- Video ----------

    private data class Meta(val w: Int, val h: Int, val durationMs: Long)

    fun setVideo(uri: Uri) {
        transcribeJob?.cancel()
        undoStack.clear()
        redoStack.clear()
        lastKey = null
        _state.update {
            it.copy(
                videoUri = uri, videoWidth = 0, videoHeight = 0, durationMs = 0,
                captions = emptyList(), musicUri = null, musicName = null,
                transcribe = TranscribeState.Idle, canUndo = false, canRedo = false
            )
        }
        viewModelScope.launch {
            val meta = withContext(Dispatchers.IO) { readMeta(uri) }
            _state.update {
                if (it.videoUri == uri) it.copy(
                    videoWidth = meta.w, videoHeight = meta.h, durationMs = meta.durationMs
                ) else it
            }
        }
    }

    private fun readMeta(uri: Uri): Meta {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(getApplication<Application>(), uri)
            var w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
            var h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
            val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            if (rot == 90 || rot == 270) {
                val t = w; w = h; h = t
            }
            Meta(w, h, d)
        } catch (e: Exception) {
            Meta(1080, 1920, 0L)
        } finally {
            try { r.release() } catch (_: Exception) {}
        }
    }

    // ---------- Otomatik altyazı ----------

    fun setLanguage(code: String) {
        settings.languageCode = code
        _state.update { it.copy(language = code) }
    }

    fun startTranscription() {
        val s = _state.value
        val uri = s.videoUri ?: return
        transcribeJob?.cancel()
        transcribeJob = viewModelScope.launch {
            try {
                val useGemini = settings.provider == "gemini"
                val key = settings.activeKey()
                if (key.isBlank()) {
                    throw IllegalStateException(
                        "API anahtarı girilmemiş. Ayarlar'dan " + (if (useGemini) "Gemini" else "OpenAI") + " anahtarınızı ekleyin."
                    )
                }
                _state.update { it.copy(transcribe = TranscribeState.Running("Videodan ses çıkarılıyor…", 0f)) }
                val out = File(getApplication<Application>().cacheDir, "audio/extracted.m4a")
                AudioExtractor.extract(getApplication(), uri, out) { p ->
                    _state.update {
                        if (it.transcribe is TranscribeState.Running)
                            it.copy(transcribe = TranscribeState.Running("Videodan ses çıkarılıyor…", p * 0.4f))
                        else it
                    }
                }
                _state.update {
                    it.copy(
                        transcribe = TranscribeState.Running(
                            (if (useGemini) "Gemini" else "Whisper") + " konuşmayı yazıya döküyor…", null
                        )
                    )
                }
                val lang = if (s.language == "auto") null else s.language
                val words = if (useGemini)
                    gemini.transcribe(key, settings.geminiModel, out, lang, s.durationMs)
                else
                    whisper.transcribe(key, out, lang)
                val caps = buildCaptions(words)
                commit("captions") { it.copy(captions = caps, transcribe = TranscribeState.Idle) }
                out.delete()
            } catch (e: CancellationException) {
                _state.update { it.copy(transcribe = TranscribeState.Idle) }
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(transcribe = TranscribeState.Error(e.message ?: "Bilinmeyen hata"))
                }
            }
        }
    }

    fun cancelTranscription() {
        transcribeJob?.cancel()
        _state.update { it.copy(transcribe = TranscribeState.Idle) }
    }

    fun dismissError() {
        _state.update { it.copy(transcribe = TranscribeState.Idle) }
    }

    // ---------- Altyazı düzenleme ----------

    private fun reindex(list: List<Caption>) = list.mapIndexed { i, c -> c.copy(id = i) }

    fun editWord(captionIndex: Int, wordIndex: Int, text: String) {
        val t = text.trim()
        if (t.isEmpty()) {
            deleteWord(captionIndex, wordIndex)
            return
        }
        commit { s ->
            s.copy(captions = s.captions.mapIndexed { i, c ->
                if (i != captionIndex) c
                else c.copy(words = c.words.mapIndexed { j, w -> if (j == wordIndex) w.copy(text = t) else w })
            })
        }
    }

    fun deleteWord(captionIndex: Int, wordIndex: Int) {
        commit { s ->
            val list = s.captions.mapIndexedNotNull { i, c ->
                if (i != captionIndex) c
                else {
                    val nw = c.words.filterIndexed { j, _ -> j != wordIndex }
                    if (nw.isEmpty()) null else c.copy(words = nw)
                }
            }
            s.copy(captions = reindex(list))
        }
    }

    fun replaceCaptionText(captionIndex: Int, text: String) {
        val parts = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        commit { s ->
            val list = s.captions.mapIndexedNotNull { i, c ->
                if (i != captionIndex) c
                else if (parts.isEmpty()) null
                else {
                    val newWords = if (parts.size == c.words.size) {
                        c.words.mapIndexed { k, w -> w.copy(text = parts[k]) }
                    } else {
                        val start = c.startMs
                        val end = c.endMs
                        val step = (end - start).coerceAtLeast(parts.size * 50L) / parts.size
                        parts.mapIndexed { k, p -> Word(p, start + k * step, start + (k + 1) * step) }
                    }
                    c.copy(words = newWords)
                }
            }
            s.copy(captions = reindex(list))
        }
    }

    // ---------- Stil ----------

    fun setStyle(style: CaptionStyle) = commit { it.copy(style = style) }

    fun updateStyle(transform: (CaptionStyle) -> CaptionStyle) =
        commit("style") { it.copy(style = transform(it.style)) }

    fun setHighlightEnabled(enabled: Boolean) = commit { it.copy(highlightEnabled = enabled) }

    fun setHighlightColor(color: HighlightColor) = commit { it.copy(highlightColor = color) }

    // ---------- Müzik ----------

    fun setMusic(uri: Uri, name: String) {
        _state.update { it.copy(musicUri = uri, musicName = name) }
    }

    fun clearMusic() {
        _state.update { it.copy(musicUri = null, musicName = null) }
    }

    fun setMusicVolume(v: Float) {
        _state.update { it.copy(musicVolume = v.coerceIn(0f, 1f)) }
    }

    // ---------- Dışa aktarma ----------

    fun startExport(exportSettings: ExportSettings) {
        val s = _state.value
        val uri = s.videoUri ?: return
        if (ExportBus.status.value is ExportStatus.Running) return
        ExportBus.pending = ExportRequest(
            videoUri = uri,
            srcWidth = s.videoWidth,
            srcHeight = s.videoHeight,
            captions = s.captions,
            style = s.style,
            highlight = s.activeHighlight,
            musicUri = s.musicUri,
            musicVolume = s.musicVolume,
            settings = exportSettings
        )
        ExportBus.cancelRequested = false
        ExportBus.status.value = ExportStatus.Running(0f)
        ExportService.start(getApplication())
    }
}
