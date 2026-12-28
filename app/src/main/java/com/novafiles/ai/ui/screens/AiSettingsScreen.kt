package com.novafiles.ai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.novafiles.ai.ai.AiClient
import com.novafiles.ai.ai.AiModelOption
import com.novafiles.ai.ai.AiProvider
import com.novafiles.ai.data.AppPrefs
import com.novafiles.ai.data.ThemeMode
import com.novafiles.ai.ui.components.GlassCard
import com.novafiles.ai.ui.theme.NovaCyan
import com.novafiles.ai.ui.theme.NovaEmerald
import kotlinx.coroutines.launch

@Composable
fun AiSettingsScreen(
    prefs: AppPrefs,
    getApiKey: (AiProvider) -> String,
    onSaveApiKey: (AiProvider, String) -> Unit,
    onSaveAiConfig: (AiProvider, String, String) -> Unit,
    onToggleFreeOnly: (Boolean) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleArabic: (Boolean) -> Unit,
    onToggleHidden: (Boolean) -> Unit,
    onToggleTrash: (Boolean) -> Unit,
    onOpenAiChat: () -> Unit,
    onMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val client = remember { AiClient() }
    val isArabic = prefs.isArabic

    var selectedProvider by remember(prefs.aiProvider) { mutableStateOf(prefs.aiProvider) }
    var modelInput by remember(prefs.aiModel, selectedProvider) { mutableStateOf(if (selectedProvider == prefs.aiProvider) prefs.aiModel else selectedProvider.defaultModel) }
    var baseUrlInput by remember(prefs.aiBaseUrl, selectedProvider) { mutableStateOf(if (selectedProvider == prefs.aiProvider) prefs.aiBaseUrl else selectedProvider.defaultBaseUrl) }
    var keyInput by remember(selectedProvider) { mutableStateOf(getApiKey(selectedProvider)) }
    var showKey by remember { mutableStateOf(false) }

    var fetchingModels by remember { mutableStateOf(false) }
    var fetchedModels by remember { mutableStateOf<List<AiModelOption>>(emptyList()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                if (isArabic) "الذكاء الاصطناعي والإعدادات" else "AI Hub & Settings",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (isArabic) "محرك مجاني هجين: سحابي + ML Kit OCR أوفلاين" else "Free Hybrid AI: Cloud + Offline ML Kit OCR",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Quick Launch AI Chat
        item {
            Button(
                onClick = onOpenAiChat,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isArabic) "فتح المساعد الذكي المجاني" else "Open Free AI Assistant")
            }
        }

        // AI Provider Configuration Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(if (isArabic) "مزوّد الذكاء الاصطناعي المجاني" else "Free AI Provider", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AiProvider.entries) { p ->
                        FilterChip(
                            selected = selectedProvider == p,
                            onClick = {
                                selectedProvider = p
                                modelInput = p.defaultModel
                                baseUrlInput = p.defaultBaseUrl
                                keyInput = getApiKey(p)
                                fetchedModels = emptyList()
                            },
                            label = { Text(p.displayName) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CloudDone, null, tint = NovaEmerald, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${selectedProvider.badgeAr} • ${if (selectedProvider.requiresKey) (if (isArabic) "يتطلب مفتاح مجاني" else "Free API key required") else (if (isArabic) "يعمل مباشرة بلا مفتاح" else "Works without key")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NovaEmerald
                    )
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = baseUrlInput,
                    onValueChange = { baseUrlInput = it },
                    label = { Text("Base URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = modelInput,
                    onValueChange = { modelInput = it },
                    label = { Text(if (isArabic) "النموذج (Model)" else "Model") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = { Text(if (selectedProvider.requiresKey) "API Key (AES-256 Keystore)" else "API Key (Optional)") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Key, null) },
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        if (isArabic) "عرض النماذج المجانية فقط (:free)" else "Show free models only (:free)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(checked = prefs.aiFreeModelsOnly, onCheckedChange = onToggleFreeOnly)
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (fetchingModels) return@OutlinedButton
                            fetchingModels = true
                            scope.launch {
                                val res = client.listAvailableModels(selectedProvider, baseUrlInput, keyInput, prefs.aiFreeModelsOnly)
                                fetchingModels = false
                                res.onSuccess {
                                    fetchedModels = it
                                    onMessage(if (isArabic) "تم جلب ${it.size} نموذج" else "Loaded ${it.size} models")
                                }.onFailure {
                                    onMessage(it.message ?: "Failed to fetch models")
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        if (fetchingModels) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "جلب النماذج" else "Fetch Models")
                    }
                    Button(
                        onClick = {
                            onSaveApiKey(selectedProvider, keyInput)
                            onSaveAiConfig(selectedProvider, modelInput, baseUrlInput)
                            onMessage(if (isArabic) "تم حفظ إعدادات الذكاء الاصطناعي" else "AI settings saved")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isArabic) "حفظ وتفعيل" else "Save & Use")
                    }
                }

                if (fetchedModels.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(fetchedModels.take(30)) { opt ->
                            FilterChip(
                                selected = modelInput == opt.id,
                                onClick = { modelInput = opt.id },
                                label = { Text(opt.id.take(28)) }
                            )
                        }
                    }
                }
            }
        }

        // Theme & App Settings Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(if (isArabic) "المظهر وإعدادات التطبيق" else "Appearance & App", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { onSelectTheme(mode) },
                            label = { Text(if (isArabic) mode.labelAr else mode.labelEn) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                ToggleRow(
                    title = if (isArabic) "اللغة العربية (RTL)" else "Arabic Language (RTL)",
                    checked = prefs.isArabic,
                    onCheckedChange = onToggleArabic
                )
                ToggleRow(
                    title = if (isArabic) "إظهار الملفات المخفية" else "Show hidden files",
                    checked = prefs.showHidden,
                    onCheckedChange = onToggleHidden
                )
                ToggleRow(
                    title = if (isArabic) "استخدام سلة المهملات عند الحذف" else "Move deleted files to Trash",
                    checked = prefs.useTrash,
                    onCheckedChange = onToggleTrash
                )
            }
        }

        // Info Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("NovaFiles AI v1.0.0", style = MaterialTheme.typography.titleMedium, color = NovaCyan)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (isArabic) {
                        "• محرك صور متطور + ML Kit OCR أوفلاين\n• مشغل فيديو Media3 ExoPlayer + PiP + ترجمة SRT + حفظ موضع التشغيل\n• قارئ PDF مدمج + وضع ليلي + OCR + تلخيص AI\n• منظّف شامل + كاشف مكررات SHA-256 + بوست RAM\n• سلة مهملات ذكية + ضغط وفك ZIP آمن"
                    } else {
                        "• Image viewer + Offline ML Kit OCR\n• Media3 Video player + PiP + SRT subtitles + resume\n• Native PDF reader + Night mode + OCR + AI summary\n• Full cleaner + SHA-256 duplicate finder + RAM boost\n• Smart Trash + safe ZIP compress/extract"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
