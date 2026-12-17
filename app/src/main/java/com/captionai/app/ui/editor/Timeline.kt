package com.captionai.app.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.captionai.app.data.Caption
import com.captionai.app.ui.theme.CardBg
import com.captionai.app.ui.theme.CardHi
import com.captionai.app.ui.theme.MutedText
import com.captionai.app.ui.theme.Purple
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

private const val DP_PER_MS = 0.09f // 90 dp / saniye

/**
 * Kelime kutucuklu zaman çizelgesi. Oynatma çizgisi ortada sabittir;
 * çizelgeyi sürükleyince video o ana atlar, oynatırken çizelge çizgiye doğru akar.
 */
@Composable
fun TimelinePanel(
    captions: List<Caption>,
    durationMs: Long,
    positionMs: Long,
    musicName: String?,
    onSeek: (Long) -> Unit,
    onWordClick: (captionIndex: Int, wordIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier.clip(RoundedCornerShape(16.dp)).background(CardBg)) {
        val density = LocalDensity.current
        val halfW = maxWidth / 2
        val pxPerMs = with(density) { DP_PER_MS.dp.toPx() }
        val scroll = rememberScrollState()
        val dur = max(durationMs, 1L)
        val seek by rememberUpdatedState(onSeek)

        // Oynatma sırasında çizelgeyi pozisyona taşı (kullanıcı kaydırmıyorsa)
        LaunchedEffect(positionMs) {
            if (!scroll.isScrollInProgress) {
                val target = (positionMs * pxPerMs).roundToInt()
                val delta = target - scroll.value
                if (delta != 0) scroll.dispatchRawDelta(delta.toFloat())
            }
        }
        // Kullanıcı sürüklerse videoyu o ana al
        LaunchedEffect(scroll, pxPerMs) {
            snapshotFlow { scroll.value }.collect { v ->
                if (scroll.isScrollInProgress) {
                    seek((v / pxPerMs).toLong().coerceIn(0L, dur))
                }
            }
        }

        Box(Modifier.fillMaxSize().horizontalScroll(scroll)) {
            Box(Modifier.width(halfW * 2 + (dur * DP_PER_MS).dp).fillMaxHeight()) {
                // Cetvel
                val totalSec = ceil(dur / 1000f).toInt()
                val step = if (totalSec > 120) 5 else 1
                var s = 0
                while (s <= totalSec) {
                    Text(
                        "${s}s", color = MutedText, fontSize = 9.sp,
                        modifier = Modifier.offset(x = halfW + (s * 1000 * DP_PER_MS).dp - 8.dp, y = 4.dp)
                    )
                    s += step
                }

                // Video şeridi
                Box(
                    Modifier
                        .offset(x = halfW, y = 24.dp)
                        .width((dur * DP_PER_MS).dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(CardHi)
                ) {
                    Text("Video", color = MutedText, fontSize = 10.sp, modifier = Modifier.padding(start = 8.dp).align(Alignment.CenterStart))
                }

                // Kelime kutucukları
                captions.forEachIndexed { ci, caption ->
                    caption.words.forEachIndexed { wi, w ->
                        val active = positionMs >= w.startMs && positionMs < w.endMs
                        val widthDp = max((w.endMs - w.startMs) * DP_PER_MS - 2f, 32f)
                        Box(
                            Modifier
                                .offset(x = halfW + (w.startMs * DP_PER_MS).dp, y = 54.dp)
                                .width(widthDp.dp)
                                .height(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) Purple else Color(0xFF34344A))
                                .clickable { onWordClick(ci, wi) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                w.text, color = Color.White, fontSize = 11.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 3.dp)
                            )
                        }
                    }
                }

                // Müzik şeridi
                if (musicName != null) {
                    Box(
                        Modifier
                            .offset(x = halfW, y = 96.dp)
                            .width((dur * DP_PER_MS).dp)
                            .height(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF1F6E4A))
                    ) {
                        Text(
                            "♪ $musicName", color = Color.White, fontSize = 10.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp).align(Alignment.CenterStart)
                        )
                    }
                }
            }
        }

        // Sabit oynatma çizgisi
        Box(
            Modifier.align(Alignment.Center).fillMaxHeight().width(2.dp).background(Color.White)
        )
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = 2.dp).size(8.dp)
                .clip(CircleShape).background(Color.White)
        )

        if (captions.isEmpty()) {
            Text(
                "Henüz altyazı yok · Post Prep AI ile oluştur",
                color = MutedText, fontSize = 12.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)
            )
        }
    }
}
