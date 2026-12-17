package com.captionai.app.ui.editor

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.captionai.app.export.ExportBus
import com.captionai.app.export.ExportStatus
import com.captionai.app.ui.theme.AppBg
import com.captionai.app.ui.theme.MutedText
import com.captionai.app.ui.theme.Purple

/** Altyazı üretimi sırasında editörün üstünü kaplayan ilerleme ekranı. */
@Composable
fun TranscribeProgress(stage: String, progress: Float?, onCancel: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(AppBg.copy(alpha = 0.97f)).clickable(enabled = true) { },
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (progress != null) {
                CircularProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.size(96.dp), color = Purple, strokeWidth = 8.dp
                )
            } else {
                CircularProgressIndicator(modifier = Modifier.size(96.dp), color = Purple, strokeWidth = 8.dp)
            }
            Text("Altyazılar oluşturuluyor", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(stage, color = MutedText, fontSize = 14.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onCancel) { Text("İptal") }
        }
    }
}

/** "Merging Captions" ekranı: dışa aktarma ilerlemesi, bitince paylaşım. */
@Composable
fun ExportProgressScreen(onBack: () -> Unit) {
    val status by ExportBus.status.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Box(Modifier.fillMaxSize().background(AppBg), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(32.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (val s = status) {
                is ExportStatus.Running -> {
                    CircularProgressIndicator(
                        progress = { s.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.size(120.dp), color = Purple, strokeWidth = 10.dp
                    )
                    Text("%${(s.progress * 100).toInt()}", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text("Merging Captions", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "İşlem arka planda sürer. Uygulamadan çıkabilirsin.",
                        color = MutedText, fontSize = 13.sp, textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { ExportBus.requestCancel() }) { Text("İptal et") }
                }

                is ExportStatus.Done -> {
                    Icon(Icons.Filled.CheckCircle, null, tint = Color(0xFF39FF6A), modifier = Modifier.size(96.dp))
                    Text("Galeri'ye kaydedildi", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Movies/CaptionAI klasöründe", color = MutedText, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { share(context, s.uri) },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Purple)
                    ) {
                        Icon(Icons.Filled.Share, null)
                        Spacer(Modifier.size(8.dp))
                        Text("Paylaş")
                    }
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) { Text("Editöre dön") }
                }

                is ExportStatus.Failed -> {
                    Icon(Icons.Filled.ErrorOutline, null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(80.dp))
                    Text("Dışa aktarma başarısız", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(s.message, color = MutedText, fontSize = 13.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onBack) { Text("Geri") }
                }

                ExportStatus.Idle -> {
                    Text("Aktif dışa aktarma yok.", color = MutedText)
                    OutlinedButton(onClick = onBack) { Text("Geri") }
                }
            }
        }
    }
}

private fun share(context: android.content.Context, uri: Uri) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Paylaş"))
}
