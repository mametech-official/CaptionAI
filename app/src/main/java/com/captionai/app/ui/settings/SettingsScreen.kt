package com.captionai.app.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.captionai.app.data.GeminiClient
import com.captionai.app.data.SUPPORTED_LANGUAGES
import com.captionai.app.data.languageLabel
import com.captionai.app.ui.EditorViewModel
import com.captionai.app.ui.theme.AppBg
import com.captionai.app.ui.theme.CardBg
import com.captionai.app.ui.theme.CardHi
import com.captionai.app.ui.theme.MutedText
import com.captionai.app.ui.theme.Purple

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: EditorViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    val store = vm.settings

    var provider by remember { mutableStateOf(store.provider) }
    var geminiKey by remember { mutableStateOf(store.geminiKey) }
    var geminiModel by remember { mutableStateOf(store.geminiModel) }
    var openaiKey by remember { mutableStateOf(store.apiKey) }
    var visible by remember { mutableStateOf(false) }
    var langMenu by remember { mutableStateOf(false) }

    val transform = if (visible) VisualTransformation.None else PasswordVisualTransformation()
    val eye: @Composable () -> Unit = {
        IconButton(onClick = { visible = !visible }) {
            Icon(
                if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                null, tint = MutedText
            )
        }
    }

    Column(Modifier.fillMaxSize().background(AppBg).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = Color.White)
            }
            Text("Ayarlar", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }

        // Sağlayıcı seçimi
        Column(
            Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardBg).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Altyazı sağlayıcısı", color = Color.White, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("gemini" to "Google Gemini", "openai" to "OpenAI Whisper").forEach { (id, label) ->
                    FilterChip(
                        selected = provider == id,
                        onClick = { provider = id; store.provider = id },
                        label = { Text(label) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CardHi, labelColor = Color.White,
                            selectedContainerColor = Purple, selectedLabelColor = Color.White
                        )
                    )
                }
            }
            Text(
                if (provider == "gemini")
                    "Gemini kelime zamanlarını tahmin eder; kısa videolarda iyi çalışır. Ücretsiz katman için aistudio.google.com'dan anahtar alın."
                else
                    "Whisper kelime zamanlarını kesin verir (word timestamps). API bakiyesi gerekir.",
                color = MutedText, fontSize = 12.sp
            )
        }

        if (provider == "gemini") {
            Column(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(CardBg).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Gemini API anahtarı", color = Color.White, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = geminiKey, onValueChange = { geminiKey = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("AIza… / AQ.…") },
                    visualTransformation = transform, trailingIcon = eye
                )
                OutlinedTextField(
                    value = geminiModel, onValueChange = { geminiModel = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Model") },
                    supportingText = { Text("Varsayılan: ${GeminiClient.DEFAULT_MODEL}") }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            store.geminiKey = geminiKey
                            store.geminiModel = geminiModel.ifBlank { GeminiClient.DEFAULT_MODEL }
                            Toast.makeText(context, "Kaydedildi", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Purple)
                    ) { Text("Kaydet") }
                    OutlinedButton(onClick = {
                        geminiKey = ""
                        store.geminiKey = ""
                    }) { Text("Sil") }
                }
                Text(
                    if (store.geminiKey.isNotBlank()) "Anahtar kayıtlı ✓" else "Anahtar yok",
                    color = if (store.geminiKey.isNotBlank()) Color(0xFF39FF6A) else MutedText, fontSize = 12.sp
                )
            }
        } else {
            Column(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(CardBg).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("OpenAI API anahtarı", color = Color.White, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = openaiKey, onValueChange = { openaiKey = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("sk-…") },
                    visualTransformation = transform, trailingIcon = eye
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            store.apiKey = openaiKey
                            Toast.makeText(context, "Kaydedildi", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Purple)
                    ) { Text("Kaydet") }
                    OutlinedButton(onClick = {
                        openaiKey = ""
                        store.apiKey = ""
                    }) { Text("Sil") }
                }
                Text(
                    if (store.apiKey.isNotBlank()) "Anahtar kayıtlı ✓" else "Anahtar yok",
                    color = if (store.apiKey.isNotBlank()) Color(0xFF39FF6A) else MutedText, fontSize = 12.sp
                )
            }
        }

        Text(
            "Anahtarlar cihazında Android Keystore ile şifrelenerek saklanır; uygulamaya gömülü değildir.",
            color = MutedText, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
        )

        Column(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(CardBg).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Varsayılan altyazı dili", color = Color.White, fontWeight = FontWeight.SemiBold)
            Box {
                TextButton(onClick = { langMenu = true }) {
                    Text(languageLabel(state.language), color = Purple, fontSize = 16.sp)
                    Icon(Icons.Filled.ArrowDropDown, null, tint = Purple)
                }
                DropdownMenu(expanded = langMenu, onDismissRequest = { langMenu = false }) {
                    SUPPORTED_LANGUAGES.forEach { l ->
                        DropdownMenuItem(
                            text = { Text(l.label) },
                            onClick = {
                                vm.setLanguage(l.code ?: "auto")
                                langMenu = false
                            }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
