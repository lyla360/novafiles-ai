package com.novafiles.ai.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.novafiles.ai.ai.AiClient
import com.novafiles.ai.ai.AiParser
import com.novafiles.ai.ai.AiPrompts
import com.novafiles.ai.ai.AiRenameSuggestion
import com.novafiles.ai.data.AppPrefs
import com.novafiles.ai.data.FileItem
import com.novafiles.ai.data.FileUtils
import com.novafiles.ai.ui.theme.NovaCyan

@Composable
fun AiRenameDialog(
    items: List<FileItem>,
    prefs: AppPrefs,
    apiKey: String,
    onDismiss: () -> Unit,
    onApply: (List<AiRenameSuggestion>) -> Unit
) {
    val client = remember { AiClient() }
    var loading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var suggestions by remember { mutableStateOf<List<AiRenameSuggestion>>(emptyList()) }
    val selected = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(items) {
        loading = true
        errorMsg = null
        val msgs = AiPrompts.renameBatchMessages(items.take(20), prefs.isArabic)
        val res = client.chat(
            provider = prefs.aiProvider,
            model = prefs.aiModel,
            baseUrl = prefs.aiBaseUrl,
            apiKey = apiKey,
            messages = msgs
        )
        res.onSuccess { raw ->
            val map = AiParser.parseRenameJson(raw)
            val built = items.mapNotNull { item ->
                val pair = map[item.name] ?: return@mapNotNull null
                val finalName = if (item.isDirectory) {
                    FileUtils.sanitizeFileName(pair.first, item.name)
                } else {
                    FileUtils.ensureExtension(pair.first, item.extension)
                }
                if (finalName == item.name) null
                else AiRenameSuggestion(item.path, item.name, finalName, pair.second)
            }
            suggestions = built
            built.forEach { selected[it.originalPath] = true }
            if (built.isEmpty()) {
                errorMsg = if (prefs.isArabic) "الأسماء الحالية منظمة بالفعل أو لم يتمكن النموذج من اقتراح بديل." else "No better names suggested."
            }
        }.onFailure { err ->
            errorMsg = err.message ?: "AI request failed"
        }
        loading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.AutoAwesome, null, tint = NovaCyan) },
        title = { Text(if (prefs.isArabic) "إعادة تسمية ذكية AI" else "AI Smart Rename") },
        text = {
            when {
                loading -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text(if (prefs.isArabic) "جاري تحليل الملفات واقتراح أسماء..." else "Analyzing filenames…")
                }
                errorMsg != null -> Text(errorMsg!!, color = MaterialTheme.colorScheme.error)
                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(suggestions) { sug ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = selected[sug.originalPath] == true,
                                onCheckedChange = { selected[sug.originalPath] = it }
                            )
                            Spacer(Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    sug.originalName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "→ ${sug.suggestedName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NovaCyan
                                )
                                if (sug.reason.isNotBlank()) {
                                    Text(sug.reason, style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(Modifier.height(2.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!loading && suggestions.isNotEmpty()) {
                val chosen = suggestions.filter { selected[it.originalPath] == true }
                Button(onClick = { onApply(chosen) }, enabled = chosen.isNotEmpty()) {
                    Text(if (isArabic(prefs)) "تطبيق (${chosen.size})" else "Apply (${chosen.size})")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (prefs.isArabic) "إغلاق" else "Close")
            }
        }
    )
}

private fun isArabic(prefs: AppPrefs): Boolean = prefs.isArabic
