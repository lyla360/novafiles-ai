package com.novafiles.ai.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.novafiles.ai.BuildConfig
import com.novafiles.ai.data.AppPrefs
import com.novafiles.ai.data.FileUtils
import com.novafiles.ai.data.ThemeMode
import com.novafiles.ai.i18n.AppLanguage
import com.novafiles.ai.i18n.UiStrings
import com.novafiles.ai.ui.components.GlassCard
import com.novafiles.ai.ui.theme.NovaCyan
import com.novafiles.ai.ui.theme.NovaEmerald
import com.novafiles.ai.ui.theme.NovaIndigo
import com.novafiles.ai.ui.theme.NovaRose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    prefs: AppPrefs,
    s: UiStrings,
    trashCount: Int,
    onBack: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleGridDefault: (Boolean) -> Unit,
    onToggleHidden: (Boolean) -> Unit,
    onToggleTrash: (Boolean) -> Unit,
    onEmptyTrash: () -> Unit,
    onClearCache: () -> Long,
    onToggleVideoResume: (Boolean) -> Unit,
    onTogglePdfNight: (Boolean) -> Unit,
    onChangeTextFontSize: (Float) -> Unit,
    onOpenAiHub: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val primary = MaterialTheme.colorScheme.primary
    var checkingUpdate by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Sticky Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
            }
            Text(
                text = s.settingsTitle,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = primary
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(top = 6.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. LANGUAGE — RIGHT AT THE TOP, ALL 7 VISIBLE (NO HIDDEN HORIZONTAL SCROLL!)
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.Language, s.languageLabel, primary)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = prefs.language == lang
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onSelectLanguage(lang)
                                    onMessage(lang.nativeName)
                                },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                label = { Text(lang.nativeName) }
                            )
                        }
                    }
                }
            }

            // 2. THEMES & DISPLAY (7 Color Swatch Cards + Default View Mode)
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.Palette, s.appearanceTitle, NovaIndigo)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = prefs.themeMode == mode
                            val swatch = Color(mode.swatchHex)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) swatch.copy(alpha = 0.22f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                    )
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) swatch else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onSelectTheme(mode) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = if (s.isRtl) mode.labelAr else mode.labelEn,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        s.defaultViewLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !prefs.gridMode,
                            onClick = { onToggleGridDefault(false) },
                            label = { Text(s.viewList) }
                        )
                        FilterChip(
                            selected = prefs.gridMode,
                            onClick = { onToggleGridDefault(true) },
                            label = { Text(s.viewGrid) }
                        )
                    }
                }
            }

            // 3. FREE AI CENTER SHORTCUT
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenAiHub) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NovaIndigo.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = NovaCyan)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.aiHubTitle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${prefs.aiProvider.displayName} • ${prefs.aiModel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                    }
                }
            }

            // 4. FILES & STORAGE CONTROLS
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.Storage, s.filesAndStorageTitle, NovaEmerald)
                    Spacer(Modifier.height(6.dp))
                    SettingsSwitchRow(s.showHidden, prefs.showHidden, onToggleHidden)
                    SettingsSwitchRow(s.useTrash, prefs.useTrash, onToggleTrash)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val freed = onClearCache()
                                onMessage("${s.clearCacheBtn}: \u200E${FileUtils.formatBytes(freed)}\u200E")
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.CleaningServices, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.clearCacheBtn, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onEmptyTrash,
                            enabled = trashCount > 0,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, null, tint = if (trashCount > 0) NovaRose else Color.Gray, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("${s.emptyTrash} ($trashCount)", maxLines = 1)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Storage, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.systemStorageBtn)
                    }
                }
            }

            // 5. READERS & VIDEO PLAYER DEFAULTS
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.MenuBook, s.readersTitle, NovaCyan)
                    Spacer(Modifier.height(6.dp))
                    SettingsSwitchRow(s.videoAutoResume, prefs.videoAutoResume, onToggleVideoResume)
                    SettingsSwitchRow(s.pdfNightDefault, prefs.pdfNightModeDefault, onTogglePdfNight)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(s.textFontSize, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${prefs.textFontSizeSp.toInt()} sp",
                            style = MaterialTheme.typography.bodySmall,
                            color = primary
                        )
                    }
                    Slider(
                        value = prefs.textFontSizeSp,
                        onValueChange = onChangeTextFontSize,
                        valueRange = 10f..24f
                    )
                }
            }

            // 6. ABOUT & UPDATES
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.Info, s.aboutTitle, primary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "NovaFiles AI v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, null, tint = NovaEmerald, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Release Keystore (4096-bit RSA) • Seamless Updates",
                            style = MaterialTheme.typography.bodySmall,
                            color = NovaEmerald
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (checkingUpdate) return@Button
                                checkingUpdate = true
                                scope.launch {
                                    val result = checkLatestReleaseTag()
                                    checkingUpdate = false
                                    result.onSuccess { tag ->
                                        if (tag.isNotBlank() && tag.removePrefix("v") != BuildConfig.VERSION_NAME) {
                                            onMessage("${s.updateAvailable} $tag")
                                        } else {
                                            onMessage("${s.upToDate} (v${BuildConfig.VERSION_NAME})")
                                        }
                                    }.onFailure {
                                        onMessage("${s.upToDate} (v${BuildConfig.VERSION_NAME})")
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (checkingUpdate) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Icon(Icons.Rounded.SystemUpdate, null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(s.checkUpdates, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/lyla360/novafiles-ai"))
                                    )
                                }
                            },
                            modifier = Modifier.weight(0.75f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("GitHub")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SettingsSwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private suspend fun checkLatestReleaseTag(): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val conn = (URL("https://api.github.com/repos/lyla360/novafiles-ai/releases/latest").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        if (conn.responseCode !in 200..299) return@runCatching ""
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val json = Json { ignoreUnknownKeys = true }
        json.parseToJsonElement(body).jsonObject["tag_name"]?.jsonPrimitive?.content.orEmpty()
    }
}
