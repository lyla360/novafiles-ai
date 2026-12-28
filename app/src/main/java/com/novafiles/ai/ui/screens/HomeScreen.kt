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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.novafiles.ai.ui.components.CategoryIconBox
import com.novafiles.ai.ui.components.CircularMetricGauge
import com.novafiles.ai.ui.components.GlassCard
import com.novafiles.ai.ui.components.categoryVisual
import com.novafiles.ai.ui.theme.NovaAmber
import com.novafiles.ai.ui.theme.NovaCyan
import com.novafiles.ai.ui.theme.NovaEmerald
import com.novafiles.ai.ui.theme.NovaIndigo
import com.novafiles.ai.ui.theme.NovaPurple
import com.novafiles.ai.ui.theme.NovaRose
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    isArabic: Boolean,
    storage: StorageInfo,
    ram: RamInfo,
    recentFiles: List<FileItem>,
    trashCount: Int,
    onBoost: suspend () -> BoostResult,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenCleaner: () -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onOpenAiChat: () -> Unit,
    onMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var boosting by remember { mutableStateOf(false) }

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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "NovaFiles AI",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isArabic) "مدير وقارئ الملفات الذكي الشامل" else "All-in-One Smart File & Reader Suite",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onOpenAiChat,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NovaIndigo)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = NovaCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isArabic) "اسأل AI" else "Ask AI", color = Color.White)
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
                        title = if (isArabic) "التخزين" else "Storage",
                        valueText = "${(storage.usedFraction * 100).toInt()}%",
                        subText = "\u200E${FileUtils.formatBytes(storage.freeBytes)}\u200E ${if (isArabic) "متاح" else "free"}",
                        colors = listOf(NovaCyan, NovaIndigo, NovaPurple)
                    )
                    CircularMetricGauge(
                        progress = ram.usedFraction,
                        title = "RAM",
                        valueText = "${(ram.usedFraction * 100).toInt()}%",
                        subText = "\u200E${FileUtils.formatBytes(ram.availableBytes)}\u200E ${if (isArabic) "متاح" else "free"}",
                        colors = listOf(NovaEmerald, NovaCyan, NovaAmber)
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
                                val msg = if (isArabic) {
                                    "تم التسريع! كاش محرّر: ${FileUtils.formatBytes(res.clearedCacheBytes)} • RAM متاحة: +${FileUtils.formatBytes(res.freedRamBytes)}"
                                } else {
                                    "Boosted! Cache: ${FileUtils.formatBytes(res.clearedCacheBytes)} • RAM freed: ${FileUtils.formatBytes(res.freedRamBytes)}"
                                }
                                onMessage(msg)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NovaCyan)
                    ) {
                        if (boosting) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF042F3B))
                        } else {
                            Icon(Icons.Rounded.RocketLaunch, null, tint = Color(0xFF042F3B), modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isArabic) "بوست الذاكرة" else "Boost RAM",
                            color = Color(0xFF042F3B),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        onClick = onOpenCleaner,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Icon(Icons.Rounded.Memory, null, modifier = Modifier.size(18.dp), tint = NovaEmerald)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "تنظيف شامل" else "Deep Clean")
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
                                .background(Brush.linearGradient(listOf(NovaCyan.copy(alpha = 0.25f), NovaIndigo.copy(alpha = 0.2f)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Download, null, tint = NovaCyan)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(if (isArabic) "التنزيلات" else "Downloads", style = MaterialTheme.typography.titleMedium)
                            Text("Download/", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            Text(if (isArabic) "سلة المهملات" else "Trash", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "$trashCount ${if (isArabic) "ملف" else "items"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Categories Grid (2 rows of 4/3 cards)
        item {
            Text(
                text = if (isArabic) "الأقسام السريعة" else "Quick Categories",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                quickCategories.chunked(4).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { cat ->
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
                                        text = if (isArabic) cat.labelAr else cat.labelEn,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        repeat(4 - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Recent Files
        item {
            Text(
                text = if (isArabic) "أحدث الملفات" else "Recent Files",
                style = MaterialTheme.typography.titleLarge
            )
        }
        if (recentFiles.isEmpty()) {
            item {
                Text(
                    if (isArabic) "لا توجد ملفات حديثة بعد." else "No recent files found.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(recentFiles.take(12), key = { it.path }) { item ->
                GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenFile(item) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CategoryIconBox(item.category, item.isDirectory, size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "\u200E${FileUtils.formatBytes(item.size)}\u200E • ${FileUtils.formatDate(item.lastModified)}",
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
