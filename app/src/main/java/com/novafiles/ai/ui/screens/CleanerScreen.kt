package com.novafiles.ai.ui.screens

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.FolderDelete
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novafiles.ai.data.BoostResult
import com.novafiles.ai.data.CategoryBreakdown
import com.novafiles.ai.data.CleanerEngine
import com.novafiles.ai.data.DuplicateGroup
import com.novafiles.ai.data.FileItem
import com.novafiles.ai.data.FileUtils
import com.novafiles.ai.data.RamInfo
import com.novafiles.ai.data.StorageInfo
import com.novafiles.ai.ui.components.GlassCard
import com.novafiles.ai.ui.components.categoryVisual
import com.novafiles.ai.ui.theme.NovaAmber
import com.novafiles.ai.ui.theme.NovaCyan
import com.novafiles.ai.ui.theme.NovaEmerald
import com.novafiles.ai.ui.theme.NovaRose
import kotlinx.coroutines.launch

@Composable
fun CleanerScreen(
    isArabic: Boolean,
    cleanerEngine: CleanerEngine,
    storage: StorageInfo,
    ram: RamInfo,
    onBoost: suspend () -> BoostResult,
    onDeleteItems: (List<FileItem>) -> Unit,
    onOpenItem: (FileItem) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var busy by remember { mutableStateOf(false) }
    var junkFiles by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var largeFiles by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var emptyFolders by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var duplicates by remember { mutableStateOf<List<DuplicateGroup>>(emptyList()) }
    var breakdown by remember { mutableStateOf<List<CategoryBreakdown>>(emptyList()) }
    var lastBoost by remember { mutableStateOf<BoostResult?>(null) }

    fun runFullScan() {
        if (busy) return
        busy = true
        scope.launch {
            junkFiles = cleanerEngine.scanJunkFiles()
            largeFiles = cleanerEngine.scanLargeFiles()
            emptyFolders = cleanerEngine.scanEmptyFolders()
            duplicates = cleanerEngine.scanDuplicates()
            breakdown = cleanerEngine.scanCategoryBreakdown()
            busy = false
            onMessage(if (isArabic) "اكتمل الفحص الشامل" else "Full scan completed")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        if (isArabic) "التنظيف وتسريع الذاكرة" else "Cleaner & RAM Boost",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (isArabic) "كشف المكررات SHA-256 والمهملات والمجلدات الفارغة" else "Junk, SHA-256 duplicates, large files & boost",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
                    }
                }) {
                    Icon(Icons.Rounded.Settings, null)
                }
            }
        }

        // RAM Boost Hero Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (isArabic) "حالة الذاكرة العشوائية RAM" else "RAM Status",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "\u200E${FileUtils.formatBytes(ram.usedBytes)} / ${FileUtils.formatBytes(ram.totalBytes)}\u200E (${(ram.usedFraction * 100).toInt()}%)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            if (busy) return@Button
                            busy = true
                            scope.launch {
                                val res = onBoost()
                                lastBoost = res
                                busy = false
                                onMessage(
                                    if (isArabic) "تم تفريغ كاش ${FileUtils.formatBytes(res.clearedCacheBytes)} وتحرير RAM ${FileUtils.formatBytes(res.freedRamBytes)}"
                                    else "Cleared ${FileUtils.formatBytes(res.clearedCacheBytes)} cache • Freed ${FileUtils.formatBytes(res.freedRamBytes)} RAM"
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NovaCyan),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (busy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF042F3B))
                        else Icon(Icons.Rounded.RocketLaunch, null, tint = Color(0xFF042F3B), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "بوست الآن" else "Boost Now", color = Color(0xFF042F3B), fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { ram.usedFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (ram.usedFraction > 0.85f) NovaRose else NovaEmerald
                )
                lastBoost?.let { res ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (isArabic) {
                            "آخر عملية: كاش ${FileUtils.formatBytes(res.clearedCacheBytes)} • RAM ${FileUtils.formatBytes(res.freedRamBytes)} • إشارات تقليص: ${res.killedHintCount}"
                        } else {
                            "Last boost: Cache ${FileUtils.formatBytes(res.clearedCacheBytes)} • RAM ${FileUtils.formatBytes(res.freedRamBytes)} • Trimmed: ${res.killedHintCount}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = NovaEmerald
                    )
                }
            }
        }

        // Scan Button
        item {
            Button(
                onClick = { runFullScan() },
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.CleaningServices, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (busy) (if (isArabic) "جاري الفحص..." else "Scanning...") else (if (isArabic) "بدء الفحص الشامل للتخزين" else "Start Full Storage Scan"))
            }
        }

        // Storage Breakdown
        if (breakdown.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(if (isArabic) "تحليل التخزين حسب النوع" else "Storage Breakdown", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    val totalMeasured = breakdown.sumOf { it.totalBytes }.coerceAtLeast(1L)
                    breakdown.forEach { row ->
                        val (_, tint) = categoryVisual(row.category)
                        val frac = (row.totalBytes.toFloat() / totalMeasured.toFloat()).coerceIn(0f, 1f)
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "${if (isArabic) row.category.labelAr else row.category.labelEn} (${row.count})",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text("\u200E${FileUtils.formatBytes(row.totalBytes)}\u200E", style = MaterialTheme.typography.bodySmall, color = tint)
                            }
                            LinearProgressIndicator(
                                progress = { frac },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = tint
                            )
                        }
                    }
                }
            }
        }

        // Junk Files Section
        item {
            val junkSize = junkFiles.sumOf { it.size }
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CleaningServices, null, tint = NovaAmber)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (isArabic) "الملفات المؤقتة والمهملات (${junkFiles.size})" else "Junk & Temp (${junkFiles.size})", style = MaterialTheme.typography.titleMedium)
                        Text("\u200E${FileUtils.formatBytes(junkSize)}\u200E", style = MaterialTheme.typography.bodySmall, color = NovaAmber)
                    }
                    if (junkFiles.isNotEmpty()) {
                        TextButton(onClick = { onDeleteItems(junkFiles); junkFiles = emptyList() }) {
                            Text(if (isArabic) "حذف الكل" else "Clean", color = NovaRose)
                        }
                    }
                }
            }
        }

        // Empty Folders Section
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.FolderDelete, null, tint = NovaCyan)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (isArabic) "المجلدات الفارغة (${emptyFolders.size})" else "Empty Folders (${emptyFolders.size})",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (emptyFolders.isNotEmpty()) {
                        TextButton(onClick = { onDeleteItems(emptyFolders); emptyFolders = emptyList() }) {
                            Text(if (isArabic) "إزالة الكل" else "Remove", color = NovaRose)
                        }
                    }
                }
            }
        }

        // Duplicate Groups (SHA-256)
        if (duplicates.isNotEmpty()) {
            item {
                val reclaim = duplicates.sumOf { it.reclaimableBytes }
                Text(
                    if (isArabic) "الملفات المكررة (${duplicates.size} مجموعة • يمكن توفير ${FileUtils.formatBytes(reclaim)})"
                    else "Duplicates (${duplicates.size} groups • Save ${FileUtils.formatBytes(reclaim)})",
                    style = MaterialTheme.typography.titleMedium,
                    color = NovaRose
                )
            }
            items(duplicates.take(25), key = { it.sha256 }) { grp ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FileCopy, null, tint = NovaRose)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(grp.files.first().name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${grp.files.size}× • ${FileUtils.formatBytes(grp.sizeEach)} • SHA-256: ${grp.sha256.take(10)}…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = {
                            val extras = grp.files.drop(1) // Keep newest
                            onDeleteItems(extras)
                            duplicates = duplicates.filterNot { it.sha256 == grp.sha256 }
                        }) {
                            Text(if (isArabic) "إبقاء الأحدث" else "Keep newest", color = NovaCyan)
                        }
                    }
                }
            }
        }

        // Large Files
        if (largeFiles.isNotEmpty()) {
            item {
                Text(
                    if (isArabic) "الملفات الكبيرة (+50 MB)" else "Large Files (+50 MB)",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(largeFiles.take(30), key = { it.path }) { file ->
                GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenItem(file) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(NovaAmber.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Storage, null, tint = NovaAmber)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(file.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("\u200E${FileUtils.formatBytes(file.size)}\u200E", style = MaterialTheme.typography.bodySmall, color = NovaAmber)
                        }
                        IconButton(onClick = {
                            onDeleteItems(listOf(file))
                            largeFiles = largeFiles.filterNot { it.path == file.path }
                        }) {
                            Icon(Icons.Rounded.Delete, null, tint = NovaRose)
                        }
                    }
                }
            }
        }
    }
}
