package com.captionai.app.ui.styles

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.captionai.app.data.Caption
import com.captionai.app.data.CaptionFont
import com.captionai.app.data.CaptionPosition
import com.captionai.app.data.CaptionPresets
import com.captionai.app.data.CaptionRenderer
import com.captionai.app.data.CaptionStyle
import com.captionai.app.data.HighlightColor
import com.captionai.app.data.Word
import com.captionai.app.ui.EditorViewModel
import com.captionai.app.ui.theme.AppBg
import com.captionai.app.ui.theme.CardBg
import com.captionai.app.ui.theme.CardHi
import com.captionai.app.ui.theme.MutedText
import com.captionai.app.ui.theme.Purple
import kotlin.math.roundToInt

private val PALETTE: List<Int> = listOf(
    0xFFFFFFFF, 0xFF000000, 0xFFFFEB3B, 0xFF39FF6A, 0xFF00F0FF,
    0xFFFF4081, 0xFF6C47FF, 0xFFFF9800, 0xFFF5E6C8, 0xFFE53935
).map { it.toInt() }

@Composable
fun StylesScreen(vm: EditorViewModel, initialTab: Int, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    val tabs = listOf("Caption Presets", "Caption Decoration", "AI Highlight")

    Column(Modifier.fillMaxSize().background(AppBg)) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = Color.White)
            }
            Text("Styles", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }

        // Canlı önizleme
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(110.dp)
                .clip(RoundedCornerShape(20.dp)).background(Color(0xFF2A2A36)),
            contentAlignment = Alignment.Center
        ) {
            StylePreview(state.style, state.activeHighlight, frameDp = 280f)
        }

        TabRow(
            selectedTabIndex = tab,
            containerColor = Color.Transparent,
            contentColor = Purple,
            modifier = Modifier.padding(top = 8.dp)
        ) {
            tabs.forEachIndexed { i, t ->
                Tab(
                    selected = tab == i,
                    onClick = { tab = i },
                    text = {
                        Text(
                            t, fontSize = 12.sp, maxLines = 1,
                            color = if (tab == i) Color.White else MutedText
                        )
                    }
                )
            }
        }

        when (tab) {
            0 -> PresetsTab(state.style, state.activeHighlight) { vm.setStyle(it) }
            1 -> DecorationTab(state.style) { transform -> vm.updateStyle(transform) }
            else -> HighlightTab(
                enabled = state.highlightEnabled,
                color = state.highlightColor,
                style = state.style,
                onEnabled = { vm.setHighlightEnabled(it) },
                onColor = { vm.setHighlightColor(it) }
            )
        }
    }
}

/** Örnek metni verilen stille çizer. frameDp: referans video kare genişliği. */
@Composable
fun StylePreview(
    style: CaptionStyle,
    highlight: HighlightColor?,
    modifier: Modifier = Modifier,
    frameDp: Float = 260f
) {
    val density = LocalDensity.current
    val px = (frameDp * density.density).roundToInt()
    val bmp = remember(style, highlight, px) {
        val words = listOf("Merhaba", "dünya", "nasılsın").mapIndexed { i, t ->
            Word(t, i * 300L, (i + 1) * 300L)
        }
        CaptionRenderer.render(Caption(0, words), 1, style, highlight, px).asImageBitmap()
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Image(
            bitmap = bmp,
            contentDescription = null,
            modifier = Modifier.size(
                with(density) { bmp.width.toDp() },
                with(density) { bmp.height.toDp() }
            )
        )
    }
}

// ---------------- Sekme 1: Hazır stiller ----------------

@Composable
private fun PresetsTab(current: CaptionStyle, highlight: HighlightColor?, onPick: (CaptionStyle) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(CaptionPresets.all) { preset ->
            val selected = current == preset
            Column(
                Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(CardBg)
                    .border(2.dp, if (selected) Purple else Color.Transparent, RoundedCornerShape(18.dp))
                    .clickable { onPick(preset) }
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF2A2A36)),
                    contentAlignment = Alignment.Center
                ) {
                    StylePreview(preset, highlight, frameDp = 150f)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    preset.name, color = if (selected) Color.White else MutedText,
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center
                )
            }
        }
    }
}

// ---------------- Sekme 2: Dekorasyon ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DecorationTab(style: CaptionStyle, onChange: ((CaptionStyle) -> CaptionStyle) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Section("Font") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CaptionFont.entries.forEach { f ->
                    Chip(f.label, style.font == f) { onChange { it.copy(font = f) } }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Kalın", style.bold) { onChange { it.copy(bold = !it.bold) } }
                Chip("İtalik", style.italic) { onChange { it.copy(italic = !it.italic) } }
                Chip("BÜYÜK HARF", style.uppercase) { onChange { it.copy(uppercase = !it.uppercase) } }
            }
        }

        Section("Boyut · ${style.sizeSp.roundToInt()}") {
            Slider(
                value = style.sizeSp,
                onValueChange = { v -> onChange { it.copy(sizeSp = v) } },
                valueRange = 12f..48f,
                colors = SliderDefaults.colors(thumbColor = Purple, activeTrackColor = Purple)
            )
        }

        Section("Yazı rengi") {
            ColorRow(style.textColor, allowNone = false) { c -> onChange { it.copy(textColor = c) } }
        }

        Section("Kontur") {
            ColorRow(style.strokeColor, allowNone = true) { c -> onChange { it.copy(strokeColor = c) } }
            if (style.strokeColor != 0) {
                Text("Kalınlık · ${"%.1f".format(style.strokeWidth)}", color = MutedText, fontSize = 12.sp)
                Slider(
                    value = style.strokeWidth,
                    onValueChange = { v -> onChange { it.copy(strokeWidth = v) } },
                    valueRange = 0f..6f,
                    colors = SliderDefaults.colors(thumbColor = Purple, activeTrackColor = Purple)
                )
            }
        }

        Section("Gölge") {
            Switch(
                checked = style.shadow,
                onCheckedChange = { v -> onChange { it.copy(shadow = v) } },
                colors = SwitchDefaults.colors(checkedTrackColor = Purple)
            )
        }

        Section("Arka plan kutusu") {
            ColorRow(style.backgroundColor, allowNone = true) { c -> onChange { it.copy(backgroundColor = c) } }
        }

        Section("Parlama (glow)") {
            ColorRow(style.glowColor, allowNone = true) { c -> onChange { it.copy(glowColor = c) } }
        }

        Section("Konum") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CaptionPosition.entries.forEach { p ->
                    Chip(p.label, style.position == p) { onChange { it.copy(position = p) } }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ---------------- Sekme 3: AI Highlight ----------------

@Composable
private fun HighlightTab(
    enabled: Boolean,
    color: HighlightColor,
    style: CaptionStyle,
    onEnabled: (Boolean) -> Unit,
    onColor: (HighlightColor) -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CardBg).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("AI Highlight", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(
                    "Konuşulan kelime, kelime zamanlarına göre senkron renkle vurgulanır.",
                    color = MutedText, fontSize = 12.sp
                )
            }
            Switch(
                checked = enabled, onCheckedChange = onEnabled,
                colors = SwitchDefaults.colors(checkedTrackColor = Purple)
            )
        }

        Text("Vurgu rengi", color = MutedText, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HighlightColor.entries.forEach { h ->
                val selected = color == h
                Row(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(CardBg)
                        .border(2.dp, if (selected) Purple else Color.Transparent, RoundedCornerShape(16.dp))
                        .clickable { onColor(h) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(22.dp).clip(CircleShape).background(Color(h.argb)))
                    Spacer(Modifier.size(10.dp))
                    Text(h.label, color = Color.White)
                }
            }
        }
        if (!enabled) {
            Text("Vurguyu görmek için anahtarı aç.", color = MutedText, fontSize = 12.sp)
        }
        // Stil bilgisini kullanmasa da önizleme üstte canlı güncellenir.
        Spacer(Modifier.height(4.dp))
        Text("Stil: ${style.name}", color = MutedText, fontSize = 12.sp)
    }
}

// ---------------- Ortak parçalar ----------------

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CardBg).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 13.sp) },
        shape = RoundedCornerShape(12.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = CardHi,
            labelColor = Color.White,
            selectedContainerColor = Purple,
            selectedLabelColor = Color.White
        )
    )
}

@Composable
private fun ColorRow(selected: Int, allowNone: Boolean, onPick: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (allowNone) {
            Swatch(color = null, selected = selected == 0, size = 34.dp) { onPick(0) }
        }
        PALETTE.forEach { c ->
            Swatch(color = c, selected = selected == c, size = 34.dp) { onPick(c) }
        }
    }
}

@Composable
private fun Swatch(color: Int?, selected: Boolean, size: Dp, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (color == null) CardHi else Color(color))
            .border(2.dp, if (selected) Purple else Color(0xFF555566), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (color == null) Icon(Icons.Filled.Block, "Yok", tint = MutedText, modifier = Modifier.size(18.dp))
    }
}
