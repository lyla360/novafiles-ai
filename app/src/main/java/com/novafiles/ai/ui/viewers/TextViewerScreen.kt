package com.novafiles.ai.ui.viewers

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novafiles.ai.data.FileItem
import com.novafiles.ai.ui.theme.NovaCyan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun TextViewerScreen(
    item: FileItem,
    isArabic: Boolean,
    onClose: () -> Unit,
    onAskAi: (title: String, prompt: String) -> Unit,
    onMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var content by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var fontSize by remember { mutableFloatStateOf(14f) }

    LaunchedEffect(item.path) {
        content = withContext(Dispatchers.IO) {
            runCatching {
                val f = File(item.path)
                if (f.length() > 2_000_000L) f.readText().take(200_000) else f.readText()
            }.getOrElse { "Error reading file: ${it.message}" }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, null)
                }
                Text(
                    item.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { fontSize = (fontSize - 1f).coerceAtLeast(10f) }) {
                    Icon(Icons.Rounded.TextDecrease, null)
                }
                IconButton(onClick = { fontSize = (fontSize + 1f).coerceAtMost(26f) }) {
                    Icon(Icons.Rounded.TextIncrease, null)
                }
                IconButton(onClick = {
                    if (editing) {
                        scope.launch(Dispatchers.IO) {
                            runCatching { File(item.path).writeText(content) }
                                .onSuccess { onMessage(if (isArabic) "تم الحفظ" else "Saved") }
                                .onFailure { onMessage(it.message ?: "Save failed") }
                        }
                        editing = false
                    } else {
                        editing = true
                    }
                }) {
                    Icon(if (editing) Icons.Rounded.Save else Icons.Rounded.Edit, null, tint = NovaCyan)
                }
            }
        }

        if (editing) {
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(12.dp),
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = fontSize.sp
                )
            )
        } else {
            Text(
                text = content,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = if (item.extension in setOf("json", "xml", "kt", "java", "py", "js", "sh")) FontFamily.Monospace else FontFamily.Default,
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize * 1.45f).sp
                )
            )
        }

        Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(content))
                    onMessage(if (isArabic) "تم نسخ النص" else "Copied")
                }) {
                    Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isArabic) "نسخ" else "Copy")
                }
                TextButton(onClick = {
                    val prompt = if (isArabic) "لخّص واشرح محتوى الملف (${item.name}):\n\n${content.take(7000)}"
                    else "Summarize and explain (${item.name}):\n\n${content.take(7000)}"
                    onAskAi(item.name, prompt)
                }) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = NovaCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isArabic) "تلخيص AI" else "AI Summary", color = NovaCyan)
                }
            }
        }
    }
}
