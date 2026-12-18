package com.captionai.app.ui.editor

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.captionai.app.data.CaptionRenderer
import com.captionai.app.data.SUPPORTED_LANGUAGES
import com.captionai.app.data.activeAt
import com.captionai.app.export.ExportSettings
import com.captionai.app.ui.EditorState
import com.captionai.app.ui.EditorViewModel
import com.captionai.app.ui.TranscribeState
import com.captionai.app.ui.theme.AppBg
import com.captionai.app.ui.theme.CardBg
import com.captionai.app.ui.theme.CardHi
import com.captionai.app.ui.theme.MutedText
import com.captionai.app.ui.theme.Purple
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.roundToInt

private enum class PanelMode(val label: String) { TIMELINE("Timeline"), CAPTIONS("Captions") }

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

private fun fmt(ms: Long): String {
    val s = max(ms, 0L) / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

private fun displayName(context: Context, uri: Uri): String {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: "Müzik"
    } catch (e: Exception) {
        "Müzik"
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun EditorScreen(
    vm: EditorViewModel,
    onBack: () -> Unit,
    onOpenStyles: (tab: Int) -> Unit,
    onOpenSettings: () -> Unit,
    onExportStarted: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val player = remember { ExoPlayer.Builder(context).build() }
    val musicPlayer = remember {
        ExoPlayer.Builder(context).build().apply { repeatMode = Player.REPEAT_MODE_ALL }
    }
    DisposableEffect(Unit) {
        onDispose {
            player.release()
            musicPlayer.release()
        }
    }

    var positionMs by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(PanelMode.TIMELINE) }
    var menuOpen by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var showMusic by remember { mutableStateOf(false) }
    var showScale by remember { mutableStateOf(false) }
    var showLang by remember { mutableStateOf(false) }
    var editingWord by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var editingCaption by remember { mutableStateOf<Int?>(null) }
    var pendingExport by remember { mutableStateOf<ExportSettings?>(null) }

    // ---- Oynatıcı yardımcıları ----
    fun syncMusic() {
        val md = musicPlayer.duration
        val pos = player.currentPosition
        musicPlayer.seekTo(if (md > 0 && md != C.TIME_UNSET) pos % md else pos)
    }

    fun seek(ms: Long) {
        val t = max(ms, 0L)
        player.seekTo(t)
        positionMs = t
        if (player.isPlaying && state.musicUri != null) syncMusic()
    }

    fun togglePlay() {
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
            player.play()
        }
    }

    LaunchedEffect(state.videoUri) {
        val uri = state.videoUri
        if (uri != null) {
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            player.playWhenReady = false
            positionMs = 0
        }
    }
    LaunchedEffect(player) {
        while (true) {
            positionMs = player.currentPosition
            isPlaying = player.isPlaying
            delay(30)
        }
    }
    LaunchedEffect(state.musicUri) {
        musicPlayer.stop()
        musicPlayer.clearMediaItems()
        state.musicUri?.let {
            musicPlayer.setMediaItem(MediaItem.fromUri(it))
            musicPlayer.prepare()
        }
    }
    LaunchedEffect(state.musicVolume) { musicPlayer.volume = state.musicVolume.coerceIn(0f, 1f) }
    LaunchedEffect(isPlaying, state.musicUri) {
        if (state.musicUri != null && isPlaying) {
            syncMusic()
            musicPlayer.play()
        } else {
            musicPlayer.pause()
        }
    }

    // ---- Tam ekran ----
    val view = LocalView.current
    DisposableEffect(fullscreen) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (fullscreen) controller?.hide(WindowInsetsCompat.Type.systemBars())
        else controller?.show(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    BackHandler(fullscreen) { fullscreen = false }

    // ---- Seçiciler ----
    val musicPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            vm.setMusic(uri, displayName(context, uri))
        }
    }
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val p = pendingExport
        pendingExport = null
        if (granted && p != null) {
            vm.startExport(p)
            onExportStarted()
        } else {
            Toast.makeText(context, "Galeri'ye kaydetmek için depolama izni gerekli.", Toast.LENGTH_LONG).show()
        }
    }

    fun requestExport(settings: ExportSettings) {
        val needsPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            pendingExport = settings
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            vm.startExport(settings)
            onExportStarted()
        }
    }

    val duration = if (state.durationMs > 0) state.durationMs
    else max(if (player.duration == C.TIME_UNSET) 0L else player.duration, 0L)

    Box(Modifier.fillMaxSize().background(AppBg)) {
        when {
            state.videoWidth == 0 -> {
                CircularProgressIndicator(Modifier.align(Alignment.Center), color = Purple)
            }

            fullscreen -> {
                Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                    VideoPreview(player, state, positionMs, Modifier.fillMaxSize(), round = false)
                    Row(
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayButton(isPlaying) { togglePlay() }
                        FilledIconButton(
                            onClick = { fullscreen = false },
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0x66000000))
                        ) { Icon(Icons.Filled.FullscreenExit, "Küçült", tint = Color.White) }
                    }
                }
            }

            else -> {
                Column(Modifier.fillMaxSize()) {
                    // Üst çubuk
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = Color.White)
                        }
                        Box {
                            Row(
                                Modifier.clip(RoundedCornerShape(12.dp)).clickable { menuOpen = true }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(mode.label, color = Color.White, fontWeight = FontWeight.SemiBold)
                                Icon(Icons.Filled.ArrowDropDown, null, tint = Color.White)
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                PanelMode.entries.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text(m.label) },
                                        onClick = { mode = m; menuOpen = false }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            state.resolutionLabel, color = MutedText, fontSize = 12.sp,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(CardHi)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                        Spacer(Modifier.size(10.dp))
                        Button(
                            onClick = { showExport = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Purple),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 6.dp)
                        ) { Text("Save", fontWeight = FontWeight.SemiBold) }
                    }

                    // Önizleme
                    Box(
                        Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        VideoPreview(player, state, positionMs, Modifier, round = true)
                    }

                    // Oynatma kontrolleri
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { vm.undo() }, enabled = state.canUndo) {
                            Icon(
                                Icons.AutoMirrored.Filled.Undo, "Geri al",
                                tint = if (state.canUndo) Color.White else Color(0xFF555566)
                            )
                        }
                        IconButton(onClick = { vm.redo() }, enabled = state.canRedo) {
                            Icon(
                                Icons.AutoMirrored.Filled.Redo, "Yinele",
                                tint = if (state.canRedo) Color.White else Color(0xFF555566)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        PlayButton(isPlaying) { togglePlay() }
                        Spacer(Modifier.weight(1f))
                        Text("${fmt(positionMs)} / ${fmt(duration)}", color = MutedText, fontSize = 12.sp)
                        IconButton(onClick = { fullscreen = true }) {
                            Icon(Icons.Filled.Fullscreen, "Tam ekran", tint = Color.White)
                        }
                    }

                    // Stil kısayolları
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StyleChip("Decoration") { onOpenStyles(1) }
                        StyleChip(if (state.highlightEnabled) "AI Highlight · Açık" else "AI Highlight") { onOpenStyles(2) }
                    }

                    // Zaman çizelgesi / altyazı listesi
                    Box(
                        Modifier.fillMaxWidth().height(150.dp).padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        if (mode == PanelMode.TIMELINE) {
                            TimelinePanel(
                                captions = state.captions,
                                durationMs = duration,
                                positionMs = positionMs,
                                musicName = state.musicName,
                                onSeek = { seek(it) },
                                onWordClick = { ci, wi -> editingWord = ci to wi },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            CaptionList(state, positionMs, onSeek = { seek(it) }, onEdit = { editingCaption = it })
                        }
                    }

                    // Alt araç çubuğu
                    Row(
                        Modifier.fillMaxWidth().background(CardBg).padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        ToolItem(Icons.Filled.Dashboard, "Template", Modifier.weight(1f)) { onOpenStyles(0) }
                        ToolItem(Icons.Filled.MusicNote, "Music", Modifier.weight(1f)) { showMusic = true }
                        ToolItem(Icons.Filled.FormatSize, "Scale", Modifier.weight(1f)) { showScale = true }
                        ToolItem(Icons.Filled.Visibility, "Preview", Modifier.weight(1f)) {
                            seek(0)
                            player.play()
                        }
                        ToolItem(Icons.Filled.AutoAwesome, "Post Prep AI", Modifier.weight(1f)) { showLang = true }
                    }
                }
            }
        }

        // Altyazı üretimi ilerleme ekranı
        (state.transcribe as? TranscribeState.Running)?.let {
            TranscribeProgress(stage = it.stage, progress = it.progress, onCancel = { vm.cancelTranscription() })
        }
    }

    // ---- Diyaloglar ve paneller ----

    (state.transcribe as? TranscribeState.Error)?.let { err ->
        AlertDialog(
            onDismissRequest = { vm.dismissError() },
            containerColor = CardBg,
            title = { Text("Altyazı oluşturulamadı", color = Color.White) },
            text = { Text(err.message, color = MutedText) },
            confirmButton = { TextButton(onClick = { vm.dismissError() }) { Text("Tamam") } },
            dismissButton = {
                TextButton(onClick = { vm.dismissError(); onOpenSettings() }) { Text("Ayarlar") }
            }
        )
    }

    if (showLang) {
        LanguageDialog(
            selected = state.language,
            hasKey = vm.settings.activeKey().isNotBlank(),
            onDismiss = { showLang = false },
            onOpenSettings = { showLang = false; onOpenSettings() },
            onStart = { code ->
                showLang = false
                vm.setLanguage(code)
                vm.startTranscription()
            }
        )
    }

    editingWord?.let { (ci, wi) ->
        val word = state.captions.getOrNull(ci)?.words?.getOrNull(wi)
        if (word == null) {
            editingWord = null
        } else {
            var text by remember(ci, wi) { mutableStateOf(word.text) }
            AlertDialog(
                onDismissRequest = { editingWord = null },
                containerColor = CardBg,
                title = { Text("Kelimeyi düzenle", color = Color.White) },
                text = {
                    OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true)
                },
                confirmButton = {
                    TextButton(onClick = { vm.editWord(ci, wi, text); editingWord = null }) { Text("Kaydet") }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = { vm.deleteWord(ci, wi); editingWord = null }) {
                            Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.size(4.dp))
                            Text("Sil", color = MaterialTheme.colorScheme.error)
                        }
                        TextButton(onClick = { editingWord = null }) { Text("İptal") }
                    }
                }
            )
        }
    }

    editingCaption?.let { ci ->
        val cap = state.captions.getOrNull(ci)
        if (cap == null) {
            editingCaption = null
        } else {
            var text by remember(ci) { mutableStateOf(cap.text) }
            AlertDialog(
                onDismissRequest = { editingCaption = null },
                containerColor = CardBg,
                title = { Text("Altyazıyı düzenle", color = Color.White) },
                text = { OutlinedTextField(value = text, onValueChange = { text = it }) },
                confirmButton = {
                    TextButton(onClick = { vm.replaceCaptionText(ci, text); editingCaption = null }) { Text("Kaydet") }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = { vm.replaceCaptionText(ci, ""); editingCaption = null }) {
                            Text("Sil", color = MaterialTheme.colorScheme.error)
                        }
                        TextButton(onClick = { editingCaption = null }) { Text("İptal") }
                    }
                }
            )
        }
    }

    if (showExport) {
        ExportSheet(
            srcShortSide = state.shortSide,
            onDismiss = { showExport = false },
            onConfirm = { settings ->
                showExport = false
                requestExport(settings)
            }
        )
    }

    if (showMusic) {
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showMusic = false }, sheetState = sheet, containerColor = CardBg) {
            Column(
                Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Müzik", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                if (state.musicName != null) {
                    Text("♪ ${state.musicName}", color = Color.White, fontSize = 14.sp)
                    Text("Ses seviyesi: %${(state.musicVolume * 100).roundToInt()}", color = MutedText, fontSize = 13.sp)
                    Slider(
                        value = state.musicVolume,
                        onValueChange = { vm.setMusicVolume(it) },
                        colors = SliderDefaults.colors(thumbColor = Purple, activeTrackColor = Purple)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { musicPicker.launch(arrayOf("audio/*")) }) { Text("Değiştir") }
                        OutlinedButton(onClick = { vm.clearMusic() }) { Text("Kaldır") }
                    }
                } else {
                    Text("Telefondan bir ses dosyası seç. Video süresince döngüyle çalınır.", color = MutedText, fontSize = 13.sp)
                    Button(
                        onClick = { musicPicker.launch(arrayOf("audio/*")) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Purple)
                    ) { Text("Ses dosyası seç") }
                }
            }
        }
    }

    if (showScale) {
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showScale = false }, sheetState = sheet, containerColor = CardBg) {
            Column(
                Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Altyazı boyutu", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("${state.style.sizeSp.roundToInt()}", color = MutedText, fontSize = 13.sp)
                Slider(
                    value = state.style.sizeSp,
                    onValueChange = { v -> vm.updateStyle { it.copy(sizeSp = v) } },
                    valueRange = 12f..48f,
                    colors = SliderDefaults.colors(thumbColor = Purple, activeTrackColor = Purple)
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoPreview(
    exo: ExoPlayer,
    state: EditorState,
    positionMs: Long,
    modifier: Modifier,
    round: Boolean
) {
    val aspect = if (state.videoHeight > 0) state.videoWidth.toFloat() / state.videoHeight else 9f / 16f
    val shaped = if (round) modifier.aspectRatio(aspect).clip(RoundedCornerShape(16.dp)) else modifier
    Box(shaped.background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    this.player = exo
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        CaptionOverlay(state, positionMs)
    }
}

/** Videonun üstünde, dışa aktarmadakiyle aynı çiziciyle canlı altyazı. */
@Composable
private fun CaptionOverlay(state: EditorState, positionMs: Long) {
    val active = remember(state.captions, positionMs) { state.captions.activeAt(positionMs) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wPx = constraints.maxWidth
        val hPx = constraints.maxHeight
        if (active != null && wPx > 0) {
            val highlight = state.activeHighlight
            val wordKey = if (highlight != null) active.wordIndex else 0
            val bmp = remember(state.captions, state.style, highlight, active.captionIndex, wordKey, wPx) {
                CaptionRenderer.render(
                    state.captions[active.captionIndex], active.wordIndex, state.style, highlight, wPx
                ).asImageBitmap()
            }
            val density = LocalDensity.current
            Image(
                bitmap = bmp,
                contentDescription = null,
                modifier = Modifier
                    .size(with(density) { bmp.width.toDp() }, with(density) { bmp.height.toDp() })
                    .offset {
                        IntOffset(
                            (wPx - bmp.width) / 2,
                            (hPx * (1f - state.style.position.anchorY) / 2f - bmp.height / 2f).roundToInt()
                        )
                    }
            )
        }
    }
}

@Composable
private fun PlayButton(isPlaying: Boolean, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(52.dp),
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Purple)
    ) {
        Icon(
            if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = if (isPlaying) "Durdur" else "Oynat",
            tint = Color.White, modifier = Modifier.size(30.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StyleChip(label: String, onClick: () -> Unit) {
    FilterChip(
        selected = false,
        onClick = onClick,
        label = { Text(label, fontSize = 12.sp) },
        shape = RoundedCornerShape(12.dp),
        colors = FilterChipDefaults.filterChipColors(containerColor = CardHi, labelColor = Color.White)
    )
}

@Composable
private fun ToolItem(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, color = MutedText, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun CaptionList(
    state: EditorState,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    onEdit: (Int) -> Unit
) {
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(CardBg)) {
        if (state.captions.isEmpty()) {
            Text(
                "Henüz altyazı yok · Post Prep AI ile oluştur",
                color = MutedText, fontSize = 12.sp, modifier = Modifier.align(Alignment.Center)
            )
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp)) {
                itemsIndexed(state.captions) { i, c ->
                    val active = positionMs >= c.startMs && positionMs <= c.endMs
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .background(if (active) Purple.copy(alpha = 0.35f) else Color.Transparent)
                            .clickable { onSeek(c.startMs) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(fmt(c.startMs), color = MutedText, fontSize = 11.sp, modifier = Modifier.size(width = 36.dp, height = 16.dp))
                        Text(c.text, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onEdit(i) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Edit, "Düzenle", tint = MutedText, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageDialog(
    selected: String,
    hasKey: Boolean,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onStart: (String) -> Unit
) {
    var choice by remember { mutableStateOf(selected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        title = { Text("Otomatik altyazı", color = Color.White) },
        text = {
            Column {
                Text("Konuşma dili", color = MutedText, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                LazyColumn(Modifier.height(260.dp)) {
                    itemsIndexed(SUPPORTED_LANGUAGES) { _, l ->
                        val code = l.code ?: "auto"
                        Row(
                            Modifier.fillMaxWidth().clickable { choice = code },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = choice == code, onClick = { choice = code })
                            Text(l.label, color = Color.White)
                        }
                    }
                }
                if (!hasKey) {
                    Spacer(Modifier.height(8.dp))
                    Text("Seçili sağlayıcının API anahtarı girilmemiş.", color = Color(0xFFFFC107), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            if (hasKey) TextButton(onClick = { onStart(choice) }) { Text("Başlat") }
            else TextButton(onClick = onOpenSettings) { Text("Ayarlar'a git") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("İptal") } }
    )
}
