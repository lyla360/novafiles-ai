package com.novafiles.ai.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novafiles.ai.data.BoostResult
import com.novafiles.ai.data.FileCategory
import com.novafiles.ai.data.FileItem
import com.novafiles.ai.data.FileUtils
import com.novafiles.ai.data.RamInfo
import com.novafiles.ai.data.StorageInfo
import com.novafiles.ai.i18n.UiStrings
import com.novafiles.ai.ui.components.CircularMetricGauge
import com.novafiles.ai.ui.components.FileThumbnail
import com.novafiles.ai.ui.components.GlassCard
import com.novafiles.ai.ui.components.categoryVisual
import com.novafiles.ai.ui.theme.NovaAmber
import com.novafiles.ai.ui.theme.NovaEmerald
import com.novafiles.ai.ui.theme.NovaIndigo
import com.novafiles.ai.ui.theme.NovaPurple
import com.novafiles.ai.ui.theme.NovaRose
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    s: UiStrings,
    storage: StorageInfo,
    ram: RamInfo,
    recentFiles: List<FileItem>,
    trashCount: Int,
    favoriteCount: Int,
    onBoost: suspend () -> BoostResult,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenCleaner: () -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onOpenAiChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var boosting by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    val quickCategories = listOf(
        FileCategory.IMAGES,
        FileCategory.VIDEOS,
        FileCategory.AUDIO,
        FileCategory.PDF,
        FileCategory.DOCUMENTS,
        FileCategory.ARCHIVES,
        FileCategory.APKS
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NovaFiles AI",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = s.appSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = s.settingsTitle)
                }
                Button(
                    onClick = onOpenAiChat,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NovaIndigo)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.askAi, color = Color.White)
                }
            }
        }

        // Storage & RAM Gauges Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularMetricGauge(
                        progress = storage.usedFraction,
                        title = s.storage,
                        valueText = "${(storage.usedFraction * 100).toInt()}%",
                        subText = "\u200E${FileUtils.formatBytes(storage.freeBytes)}\u200E ${s.free}",
                        colors = listOf(primary, NovaIndigo, NovaPurple)
                    )
                    CircularMetricGauge(
                        progress = ram.usedFraction,
                        title = "RAM",
                        valueText = "${(ram.usedFraction * 100).toInt()}%",
                        subText = "\u200E${FileUtils.formatBytes(ram.availableBytes)}\u200E ${s.free}",
                        colors = listOf(NovaEmerald, primary, NovaAmber)
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (boosting) return@Button
                            boosting = true
                            scope.launch {
                                val res = onBoost()
                                boosting = false
                                onMessage(
                                    "RAM +\u200E${FileUtils.formatBytes(res.freedRamBytes)}\u200E • Cache \u200E${FileUtils.formatBytes(res.clearedCacheBytes)}\u200E"
                                )
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primary,
                            contentColor = onPrimary
                        )
                    ) {
                        if (boosting) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = onPrimary)
                        } else {
                            Icon(Icons.Rounded.RocketLaunch, null, tint = onPrimary, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(s.boostRam, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    // Fixed readable contrast on dark/OLED/light themes
                    OutlinedButton(
                        onClick = onOpenCleaner,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(Icons.Rounded.Memory, null, modifier = Modifier.size(18.dp), tint = NovaEmerald)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            s.deepClean,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Quick Actions (Downloads & Trash)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassCard(modifier = Modifier.weight(1f), onClick = onOpenDownloads) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.linearGradient(listOf(primary.copy(alpha = 0.25f), NovaIndigo.copy(alpha = 0.2f)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Download, null, tint = primary)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(s.downloads, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text("\u200EDownload/\u200E", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                GlassCard(modifier = Modifier.weight(1f), onClick = onOpenTrash) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NovaRose.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, null, tint = NovaRose)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(s.trash, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text(
                                "$trashCount ${s.itemsCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Balanced 4×2 Categories Grid (7 categories + Favorites)
        item {
            Text(text = s.quickCategories, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickCategories.take(4).forEach { cat ->
                        val (icon, tint) = categoryVisual(cat)
                        GlassCard(
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenCategory(cat) }
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(icon, null, tint = tint, modifier = Modifier.size(26.dp))
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (s.isRtl) cat.labelAr else cat.labelEn,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickCategories.drop(4).forEach { cat ->
                        val (icon, tint) = categoryVisual(cat)
                        GlassCard(
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenCategory(cat) }
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(icon, null, tint = tint, modifier = Modifier.size(26.dp))
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (s.isRtl) cat.labelAr else cat.labelEn,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    // 8th balanced tile: Favorites
                    GlassCard(
                        modifier = Modifier.weight(1f),
                        onClick = onOpenFavorites
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Rounded.Star, null, tint = NovaAmber, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (favoriteCount > 0) "${s.favorites} ($favoriteCount)" else s.favorites,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Recent Files with REAL Thumbnails
        item {
            Text(text = s.recentFiles, style = MaterialTheme.typography.titleLarge)
        }
        if (recentFiles.isEmpty()) {
            item {
                Text(s.noRecentFiles, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(recentFiles.take(12), key = { it.path }) { item ->
                GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenFile(item) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FileThumbnail(item = item, size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "\u200E${FileUtils.formatBytes(item.size)}\u200E • \u200E${FileUtils.formatDate(item.lastModified)}\u200E",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
