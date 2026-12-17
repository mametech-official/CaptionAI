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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.captionai.app.data.SUPPORTED_LANGUAGES
import com.captionai.app.data.languageLabel
import com.captionai.app.ui.EditorViewModel
import com.captionai.app.ui.theme.AppBg
import com.captionai.app.ui.theme.CardBg
import com.captionai.app.ui.theme.MutedText
import com.captionai.app.ui.theme.Purple

@Composable
fun SettingsScreen(vm: EditorViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    var key by remember { mutableStateOf(vm.settings.apiKey) }
    var visible by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(vm.settings.apiKey.isNotBlank()) }
    var langMenu by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(AppBg).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = Color.White)
            }
            Text("Ayarlar", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }

        Column(
            Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardBg).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("OpenAI API anahtarı", color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(
                "Whisper (whisper-1) ile altyazı üretmek için gerekir. Anahtar cihazında " +
                    "Android Keystore ile şifrelenerek saklanır; uygulamaya gömülü değildir.",
                color = MutedText, fontSize = 13.sp
            )
            OutlinedTextField(
                value = key,
                onValueChange = { key = it; saved = false },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("sk-…") },
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(
                            if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            null, tint = MutedText
                        )
                    }
                }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        vm.settings.apiKey = key
                        saved = key.isNotBlank()
                        Toast.makeText(context, "Kaydedildi", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Purple)
                ) { Text("Kaydet") }
                OutlinedButton(onClick = {
                    key = ""
                    vm.settings.apiKey = ""
                    saved = false
                }) { Text("Sil") }
            }
            Text(
                if (saved) "Anahtar kayıtlı ✓" else "Anahtar yok",
                color = if (saved) Color(0xFF39FF6A) else MutedText, fontSize = 12.sp
            )
        }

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
