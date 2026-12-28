package com.novafiles.ai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.novafiles.ai.ai.AiChatMessage
import com.novafiles.ai.ai.AiClient
import com.novafiles.ai.ai.AiPrompts
import com.novafiles.ai.data.AppPrefs
import com.novafiles.ai.ui.theme.NovaCyan
import com.novafiles.ai.ui.theme.NovaIndigo
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatSheet(
    prefs: AppPrefs,
    apiKey: String,
    initialPrompt: String? = null,
    contextTitle: String? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val client = remember { AiClient() }
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    val messages = remember {
        mutableStateListOf(
            AiChatMessage(
                role = "assistant",
                content = if (prefs.isArabic) {
                    "مرحباً! أنا مساعد NovaFiles AI المجاني (${prefs.aiProvider.displayName}). اسألني عن ملفاتك، لخّص مستنداً، أو اطلب نصائح لتنظيف المساحة."
                } else {
                    "Hi! I'm your free NovaFiles AI assistant (${prefs.aiProvider.displayName}). Ask about files, summarize docs, or get cleanup advice."
                }
            )
        )
    }
    var input by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || loading) return
        input = ""
        messages.add(AiChatMessage("user", clean))
        loading = true
        scope.launch {
            val payload = buildList {
                add(AiChatMessage("system", AiPrompts.assistantSystemPrompt(prefs.isArabic)))
                addAll(messages.takeLast(12))
            }
            val result = client.chat(
                provider = prefs.aiProvider,
                model = prefs.aiModel,
                baseUrl = prefs.aiBaseUrl,
                apiKey = apiKey,
                messages = payload
            )
            result.onSuccess { reply ->
                messages.add(AiChatMessage("assistant", reply))
            }.onFailure { err ->
                messages.add(
                    AiChatMessage(
                        "assistant",
                        (if (prefs.isArabic) "تعذر الاتصال بالذكاء الاصطناعي: " else "AI error: ") +
                            (err.message ?: "Unknown error")
                    )
                )
            }
            loading = false
            runCatching { listState.animateScrollToItem(messages.lastIndex) }
        }
    }

    LaunchedEffect(initialPrompt) {
        if (!initialPrompt.isNullOrBlank()) {
            send(initialPrompt)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .padding(horizontal = 16.dp)
                .imePadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(NovaIndigo.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = NovaCyan, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (prefs.isArabic) "المساعد الذكي المجاني" else "Free AI Assistant",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = contextTitle ?: "${prefs.aiProvider.displayName} • ${prefs.aiModel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, null)
                }
            }

            Spacer(Modifier.height(8.dp))

            val quickPrompts = if (prefs.isArabic) {
                listOf("كيف أوفر مساحة التخزين؟", "اقترح هيكلة مجلدات مرتبة", "كيف أنظم صور الهاتف؟")
            } else {
                listOf("How to free storage?", "Suggest clean folder layout", "Organize phone photos")
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quickPrompts) { chip ->
                    AssistChip(onClick = { send(chip) }, label = { Text(chip) })
                }
            }

            Spacer(Modifier.height(8.dp))

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages) { msg ->
                    val isUser = msg.role == "user"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = if (isUser) 18.dp else 4.dp,
                                bottomEnd = if (isUser) 4.dp else 18.dp
                            ),
                            color = if (isUser) NovaIndigo else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(0.86f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = msg.content,
                                    color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                if (!isUser) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        IconButton(
                                            onClick = { clipboard.setText(AnnotatedString(msg.content)) },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.ContentCopy,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (loading) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (prefs.isArabic) "جاري التفكير..." else "Thinking...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(if (prefs.isArabic) "اكتب رسالتك هنا..." else "Ask anything...") },
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 3
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = { send(input) },
                    enabled = input.isNotBlank() && !loading,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(NovaCyan)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, null, tint = Color(0xFF042F3B))
                }
            }
        }
    }
}
