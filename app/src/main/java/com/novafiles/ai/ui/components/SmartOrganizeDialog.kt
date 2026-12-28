package com.novafiles.ai.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novafiles.ai.data.AppPrefs
import com.novafiles.ai.data.FileUtils
import com.novafiles.ai.data.OrganizeBucket
import com.novafiles.ai.data.SmartAction
import com.novafiles.ai.data.SmartLibraryPlan
import com.novafiles.ai.data.SmartOrganizer
import com.novafiles.ai.i18n.UiStrings
import com.novafiles.ai.ui.theme.NovaCyan
import com.novafiles.ai.ui.theme.NovaEmerald
import com.novafiles.ai.ui.theme.NovaRose
import java.io.File

@Composable
fun SmartOrganizeDialog(
    rootDirPath: String,
    quickBuckets: List<OrganizeBucket>,
    prefs: AppPrefs,
    apiKey: String,
    s: UiStrings,
    onDismiss: () -> Unit,
    onApplyQuick: (List<OrganizeBucket>) -> Unit,
    onApplySmart: (SmartLibraryPlan, Boolean, List<SmartAction.MoveAndRename>) -> Unit
) {
    // 0 = Deep AI Library Organizer (Videos + SRT duration matching + Dedup + Empty folders), 1 = Quick By Type
    var mode by remember { mutableIntStateOf(0) }
    var useAi by remember { mutableStateOf(true) }
    var useLinkedFolders by remember { mutableStateOf(true) }
    var scanning by remember { mutableStateOf(false) }
    var smartPlan by remember { mutableStateOf<SmartLibraryPlan?>(null) }
    var includeDups by remember { mutableStateOf(true) }

    val quickChecked = remember(quickBuckets) {
        mutableStateMapOf<String, Boolean>().apply {
            quickBuckets.forEach { put(it.folderName, true) }
        }
    }
    val smartChecked = remember(smartPlan) {
        mutableStateMapOf<String, Boolean>().apply {
            smartPlan?.moves?.forEach { put(it.srcPath, true) }
        }
    }

    LaunchedEffect(mode, useAi, useLinkedFolders) {
        if (mode == 0) {
            scanning = true
            smartPlan = SmartOrganizer.buildSmartLibraryPlan(rootDirPath, useAi, useLinkedFolders, prefs, apiKey)
            scanning = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(if (mode == 0) Icons.Rounded.AutoAwesome else Icons.Rounded.AutoFixHigh, null, tint = NovaCyan) },
        title = { Text(s.smartOrganizeTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        label = { Text(if (s.isRtl) "مكتبة ذكية + SRT" else "AI + SRT") }
                    )
                    FilterChip(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        label = { Text(if (s.isRtl) "فرز سريع بالنوع" else "By Type") }
                    )
                }

                if (mode == 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (s.isRtl) "فصل مرتبط: مجلد Videos/ + مجلد SRT/" else "Linked Videos/ + SRT/ folders",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = useLinkedFolders, onCheckedChange = { useLinkedFolders = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (s.isRtl) "استخدام AI لتحسين الأسماء والمجلدات" else "Use AI for clean names",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = useAi, onCheckedChange = { useAi = it })
                    }

                    when {
                        scanning -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.height(64.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            Text(
                                if (s.isRtl) "جاري فحص المكررات ومطابقة مدد MP4 وSRT…" else "Scanning duplicates & matching MP4↔SRT durations…",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        smartPlan != null -> {
                            val plan = smartPlan!!
                            if (plan.duplicates.isNotEmpty()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = includeDups, onCheckedChange = { includeDups = it })
                                    Icon(Icons.Rounded.DeleteSweep, null, tint = NovaRose, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (s.isRtl) "حذف ${plan.duplicates.size} نسخة مكرّرة مطابقة (توفير \u200E${FileUtils.formatBytes(plan.reclaimableBytes)}\u200E)"
                                        else "Remove ${plan.duplicates.size} exact duplicates (save ${FileUtils.formatBytes(plan.reclaimableBytes)})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NovaRose,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            if (plan.emptyFolderCount > 0) {
                                Text(
                                    if (s.isRtl) "• سيتم حذف ${plan.emptyFolderCount} مجلد فارغ"
                                    else "• Will remove ${plan.emptyFolderCount} empty folder(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NovaEmerald
                                )
                            }
                            if (plan.moves.isEmpty() && plan.duplicates.isEmpty() && plan.emptyFolderCount == 0) {
                                Text(
                                    if (s.isRtl) "هذا المجلد منظّم بالفعل ولا توجد مكررات أو ترجمات منفصلة."
                                    else "This folder is already clean with no duplicates or unmatched subtitles.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NovaEmerald
                                )
                            } else if (plan.moves.isNotEmpty()) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 260.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    items(plan.moves, key = { it.srcPath }) { mv ->
                                        val relTarget = runCatching {
                                            File(mv.targetDir).relativeTo(File(plan.rootDir)).path.ifBlank { "." }
                                        }.getOrDefault(File(mv.targetDir).name)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Checkbox(
                                                checked = smartChecked[mv.srcPath] == true,
                                                onCheckedChange = { smartChecked[mv.srcPath] = it }
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    File(mv.srcPath).name,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "→ $relTarget/${mv.newName}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = NovaCyan,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (mv.pairedSubtitles.isNotEmpty()) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Rounded.Subtitles, null, tint = NovaEmerald, modifier = Modifier.size(12.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(
                                                            "+${mv.pairedSubtitles.size} SRT",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = NovaEmerald
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        if (s.isRtl) "فرز آمن بالنوع (مع إبقاء ملفات .srt ملاصقة للفيديو داخل Videos/):"
                        else "Safe sort by type (.srt subtitles stay paired inside Videos/):",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (quickBuckets.isEmpty()) {
                        Text(s.noFilesHere, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(quickBuckets, key = { it.folderName }) { bucket ->
                                val size = bucket.items.sumOf { it.size }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Checkbox(
                                        checked = quickChecked[bucket.folderName] == true,
                                        onCheckedChange = { quickChecked[bucket.folderName] = it }
                                    )
                                    CategoryIconBox(bucket.category, size = 32.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${bucket.folderName}/", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "\u200E${bucket.items.size} • ${FileUtils.formatBytes(size)}\u200E",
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
        },
        confirmButton = {
            if (mode == 0) {
                val plan = smartPlan
                val chosen = plan?.moves?.filter { smartChecked[it.srcPath] == true }.orEmpty()
                val dupCnt = if (includeDups) (plan?.duplicates?.size ?: 0) else 0
                val enabled = !scanning && plan != null && (chosen.isNotEmpty() || dupCnt > 0 || plan.emptyFolderCount > 0)
                Button(
                    onClick = { if (plan != null) onApplySmart(plan, includeDups, chosen) },
                    enabled = enabled
                ) {
                    Text("${s.applyCount} (${chosen.size + dupCnt})")
                }
            } else {
                val chosen = quickBuckets.filter { quickChecked[it.folderName] == true }
                val count = chosen.sumOf { it.items.size }
                Button(onClick = { onApplyQuick(chosen) }, enabled = count > 0) {
                    Text("${s.applyCount} ($count)")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
