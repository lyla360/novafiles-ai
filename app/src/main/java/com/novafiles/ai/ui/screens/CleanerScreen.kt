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
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.FolderDelete
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Screenshot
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.novafiles.ai.data.BoostResult
import com.novafiles.ai.data.CategoryBreakdown
import com.novafiles.ai.data.CleanerEngine
import com.novafiles.ai.data.DuplicateGroup
import com.novafiles.ai.data.FileItem
import com.novafiles.ai.data.FileUtils
import com.novafiles.ai.data.RamInfo
import com.novafiles.ai.i18n.UiStrings
import com.novafiles.ai.ui.components.GlassCard
import com.novafiles.ai.ui.components.categoryVisual
import com.novafiles.ai.ui.theme.NovaAmber
import com.novafiles.ai.ui.theme.NovaCyan
import com.novafiles.ai.ui.theme.NovaEmerald
import com.novafiles.ai.ui.theme.NovaPurple
import com.novafiles.ai.ui.theme.NovaRose
import kotlinx.coroutines.launch

@Composable
fun CleanerScreen(
    s: UiStrings,
    cleanerEngine: CleanerEngine,
    ram: RamInfo,
    onBoost: suspend () -> BoostResult,
    onDeleteItems: (List<FileItem>) -> Unit,
    onOpenItem: (FileItem) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    var busy by remember { mutableStateOf(false) }
    var junkFiles by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var largeFiles by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var emptyFolders by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var apkFiles by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var messengerFiles by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var oldScreenshots by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var duplicates by remember { mutableStateOf<List<DuplicateGroup>>(emptyList()) }
    var breakdown by remember { mutableStateOf<List<CategoryBreakdown>>(emptyList()) }
    var lastBoost by remember { mutableStateOf<BoostResult?>(null) }

    fun runFullScan() {
        if (busy) return
        busy = true
        scope.launch {
            junkFiles = cleanerEngine.scanJunkFiles()
            emptyFolders = cleanerEngine.scanEmptyFolders()
            apkFiles = cleanerEngine.scanApks()
            messengerFiles = cleanerEngine.scanMessengerMedia()
            oldScreenshots = cleanerEngine.scanOldScreenshots()
            largeFiles = cleanerEngine.scanLargeFiles()
            duplicates = cleanerEngine.scanDuplicates()
            breakdown = cleanerEngine.scanCategoryBreakdown()
            busy = false
            onMessage(s.scanComplete)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(s.cleanerTitle, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(s.cleanerSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) }
                }) { Icon(Icons.Rounded.Settings, null) }
            }
        }

        // RAM Boost Hero Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.ramStatus, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "\u200E${FileUtils.formatBytes(ram.usedBytes)} / ${FileUtils.formatBytes(ram.totalBytes)} (${(ram.usedFraction * 100).toInt()}%)\u200E",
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
                                onMessage("RAM +\u200E${FileUtils.formatBytes(res.freedRamBytes)}\u200E • Cache \u200E${FileUtils.formatBytes(res.clearedCacheBytes)}\u200E")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = onPrimary),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (busy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = onPrimary)
                        else Icon(Icons.Rounded.RocketLaunch, null, tint = onPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.boostNow, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(10.dp))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    LinearProgressIndicator(
                        progress = { ram.usedFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (ram.usedFraction > 0.85f) NovaRose else NovaEmerald
                    )
                }
                lastBoost?.let { res ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "\u200ECache: ${FileUtils.formatBytes(res.clearedCacheBytes)} • RAM: +${FileUtils.formatBytes(res.freedRamBytes)} • Trim: ${res.killedHintCount}\u200E",
                        style = MaterialTheme.typography.bodySmall,
                        color = NovaEmerald
                    )
                }
            }
        }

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
                Text(if (busy) s.scanning else s.startFullScan)
            }
        }

        if (breakdown.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(s.storageBreakdown, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    val totalMeasured = breakdown.sumOf { it.totalBytes }.coerceAtLeast(1L)
                    breakdown.forEach { row ->
                        val (_, tint) = categoryVisual(row.category)
                        val frac = (row.totalBytes.toFloat() / totalMeasured.toFloat()).coerceIn(0f, 1f)
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "${if (s.isRtl) row.category.labelAr else row.category.labelEn} (${row.count})",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text("\u200E${FileUtils.formatBytes(row.totalBytes)}\u200E", style = MaterialTheme.typography.bodySmall, color = tint)
                            }
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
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
        }

        // Smart Cleanup Cards
        item {
            CleanerBucketCard(
                icon = Icons.Rounded.CleaningServices,
                tint = NovaAmber,
                title = "${s.junkTemp} (${junkFiles.size})",
                sizeBytes = junkFiles.sumOf { it.size },
                actionLabel = s.cleanAll,
                hasItems = junkFiles.isNotEmpty(),
                onClean = { onDeleteItems(junkFiles); junkFiles = emptyList() }
            )
        }
        item {
            CleanerBucketCard(
                icon = Icons.Rounded.FolderDelete,
                tint = NovaCyan,
                title = "${s.emptyFolders} (${emptyFolders.size})",
                sizeBytes = 0L,
                showSize = false,
                actionLabel = s.removeAll,
                hasItems = emptyFolders.isNotEmpty(),
                onClean = { onDeleteItems(emptyFolders); emptyFolders = emptyList() }
            )
        }
        item {
            CleanerBucketCard(
                icon = Icons.Rounded.Android,
                tint = NovaEmerald,
                title = "${s.apkInstallers} (${apkFiles.size})",
                sizeBytes = apkFiles.sumOf { it.size },
                actionLabel = s.cleanAll,
                hasItems = apkFiles.isNotEmpty(),
                onClean = { onDeleteItems(apkFiles); apkFiles = emptyList() }
            )
        }
        item {
            CleanerBucketCard(
                icon = Icons.Rounded.ChatBubbleOutline,
                tint = NovaPurple,
                title = "${s.messengerMedia} (${messengerFiles.size})",
                sizeBytes = messengerFiles.sumOf { it.size },
                actionLabel = s.cleanAll,
                hasItems = messengerFiles.isNotEmpty(),
                onClean = { onDeleteItems(messengerFiles); messengerFiles = emptyList() }
            )
        }
        item {
            CleanerBucketCard(
                icon = Icons.Rounded.Screenshot,
                tint = NovaRose,
                title = "${s.oldScreenshots} (${oldScreenshots.size})",
                sizeBytes = oldScreenshots.sumOf { it.size },
                actionLabel = s.cleanAll,
                hasItems = oldScreenshots.isNotEmpty(),
                onClean = { onDeleteItems(oldScreenshots); oldScreenshots = emptyList() }
            )
        }

        if (duplicates.isNotEmpty()) {
            item {
                val reclaim = duplicates.sumOf { it.reclaimableBytes }
                Text(
                    "${s.duplicates} (${duplicates.size} • \u200E${FileUtils.formatBytes(reclaim)}\u200E)",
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
                                "\u200E${grp.files.size}× • ${FileUtils.formatBytes(grp.sizeEach)} • ${grp.sha256.take(10)}…\u200E",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = {
                            onDeleteItems(grp.files.drop(1))
                            duplicates = duplicates.filterNot { it.sha256 == grp.sha256 }
                        }) { Text(s.keepNewest, color = primary) }
                    }
                }
            }
        }

        if (largeFiles.isNotEmpty()) {
            item { Text(s.largeFiles, style = MaterialTheme.typography.titleMedium) }
            items(largeFiles.take(30), key = { it.path }) { file ->
                GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenItem(file) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(NovaAmber.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Rounded.Storage, null, tint = NovaAmber) }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(file.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("\u200E${FileUtils.formatBytes(file.size)}\u200E", style = MaterialTheme.typography.bodySmall, color = NovaAmber)
                        }
                        IconButton(onClick = {
                            onDeleteItems(listOf(file))
                            largeFiles = largeFiles.filterNot { it.path == file.path }
                        }) { Icon(Icons.Rounded.Delete, null, tint = NovaRose) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanerBucketCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    sizeBytes: Long,
    showSize: Boolean = true,
    actionLabel: String,
    hasItems: Boolean,
    onClean: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (showSize) {
                    Text("\u200E${FileUtils.formatBytes(sizeBytes)}\u200E", style = MaterialTheme.typography.bodySmall, color = tint)
                }
            }
            if (hasItems) {
                TextButton(onClick = onClean) { Text(actionLabel, color = NovaRose) }
            }
        }
    }
}
