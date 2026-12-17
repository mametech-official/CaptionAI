package com.captionai.app.ui.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.captionai.app.export.EXPORT_FPS
import com.captionai.app.export.ExportResolution
import com.captionai.app.export.ExportSettings
import com.captionai.app.ui.theme.CardBg
import com.captionai.app.ui.theme.CardHi
import com.captionai.app.ui.theme.MutedText
import com.captionai.app.ui.theme.Purple

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(srcShortSide: Int, onDismiss: () -> Unit, onConfirm: (ExportSettings) -> Unit) {
    var res by remember { mutableStateOf(ExportResolution.P1080) }
    var fps by remember { mutableIntStateOf(30) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = CardBg
    ) {
        Column(
            Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Dışa aktar", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)

            Text("Çözünürlük", color = MutedText, fontSize = 13.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportResolution.entries.forEach { r ->
                    OptionChip(r.label, res == r) { res = r }
                }
            }

            Text("Kare hızı (fps)", color = MutedText, fontSize = 13.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EXPORT_FPS.forEach { f ->
                    OptionChip("$f", fps == f) { fps = f }
                }
            }

            if (srcShortSide > 0 && res.shortSide > srcShortSide) {
                Text(
                    "Kaynak video ${srcShortSide}p. Daha yüksek çözünürlük kaliteyi artırmaz, yalnızca dosyayı büyütür.",
                    color = Color(0xFFFFC107), fontSize = 12.sp
                )
            }

            Button(
                onClick = { onConfirm(ExportSettings(res, fps)) },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Purple)
            ) { Text("Dışa aktar", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = RoundedCornerShape(12.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = CardHi,
            labelColor = Color.White,
            selectedContainerColor = Purple,
            selectedLabelColor = Color.White
        )
    )
}
