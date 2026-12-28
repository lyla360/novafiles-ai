package com.novafiles.ai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.novafiles.ai.ai.AiClient
import com.novafiles.ai.ai.AiModelOption
import com.novafiles.ai.ai.AiProvider
import com.novafiles.ai.data.AppPrefs
import com.novafiles.ai.data.ThemeMode
import com.novafiles.ai.i18n.AppLanguage
import com.novafiles.ai.i18n.UiStrings
import com.novafiles.ai.ui.components.GlassCard
import com.novafiles.ai.ui.theme.NovaEmerald
import kotlinx.coroutines.launch

@Composable
fun AiSettingsScreen(
    prefs: AppPrefs,
    s: UiStrings,
    getApiKey: (AiProvider) -> String,
    onSaveApiKey: (AiProvider, String) -> Unit,
    onSaveAiConfig: (AiProvider, String, String) -> Unit,
    onToggleFreeOnly: (Boolean) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleHidden: (Boolean) -> Unit,
    onToggleTrash: (Boolean) -> Unit,
    onOpenAiChat: () -> Unit,
    onMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val client = remember { AiClient() }

    var selectedProvider by remember(prefs.aiProvider) { mutableStateOf(prefs.aiProvider) }
    var modelInput by remember(prefs.aiModel, selectedProvider) {
        mutableStateOf(if (selectedProvider == prefs.aiProvider) prefs.aiModel else selectedProvider.defaultModel)
    }
    var baseUrlInput by remember(prefs.aiBaseUrl, selectedProvider) {
        mutableStateOf(if (selectedProvider == prefs.aiProvider) prefs.aiBaseUrl else selectedProvider.defaultBaseUrl)
    }
    var keyInput by remember(selectedProvider) { mutableStateOf(getApiKey(selectedProvider)) }
    var showKey by remember { mutableStateOf(false) }

    var fetchingModels by remember { mutableStateOf(false) }
    var fetchedModels by remember { mutableStateOf<List<AiModelOption>>(emptyList()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(s.aiHubTitle, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(s.aiHubSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Launch AI Assistant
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
                Text(s.openAiAssistant)
            }
        }

        // AI Provider Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(s.aiProviderTitle, style = MaterialTheme.typography.titleMedium)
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
                        "${selectedProvider.badgeAr} • ${if (selectedProvider.requiresKey) "API Key" else "No Key"}",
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
                    label = { Text("Model") },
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
                    Text(s.freeModelsOnly, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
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
                                    onMessage("Loaded ${it.size} models")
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
                        Text(s.fetchModels, maxLines = 1)
                    }
                    Button(
                        onClick = {
                            onSaveApiKey(selectedProvider, keyInput)
                            onSaveAiConfig(selectedProvider, modelInput, baseUrlInput)
                            onMessage("AI Saved: ${selectedProvider.displayName}")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.saveAndUse, maxLines = 1)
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

        // 7 Themes + 7 Languages Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(s.appearanceTitle, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ThemeMode.entries) { mode ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { onSelectTheme(mode) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(mode.swatchHex))
                                )
                            },
                            label = { Text(if (s.isRtl) mode.labelAr else mode.labelEn) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Language, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.languageLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AppLanguage.entries) { lang ->
                        FilterChip(
                            selected = prefs.language == lang,
                            onClick = { onSelectLanguage(lang) },
                            label = { Text(lang.nativeName) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                ToggleRow(s.showHidden, prefs.showHidden, onToggleHidden)
                ToggleRow(s.useTrash, prefs.useTrash, onToggleTrash)
            }
        }

        // About Card (now fully visible with extra bottom padding!)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("NovaFiles AI v1.1.0", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "• 7 Themes (+ Material You) & 7 Languages (AR/EN/FR/ES/DE/TR)\n" +
                        "• Smart Folder Organizer + Favorites\n" +
                        "• Media3 Pro Video Player (Swipe Volume/Brightness, Lock, SRT picker, PiP)\n" +
                        "• Image Viewer + PDF Reader + Offline ML Kit OCR + Free Hybrid AI\n" +
                        "• Cleaner Pro: Junk, SHA-256 Duplicates, APKs, WhatsApp/Telegram, Screenshots",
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
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
