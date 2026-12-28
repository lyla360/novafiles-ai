package com.novafiles.ai.ui.viewers

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.novafiles.ai.ai.OcrEngine
import com.novafiles.ai.data.FileItem
import com.novafiles.ai.ui.theme.NovaCyan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun PdfViewerScreen(
    item: FileItem,
    isArabic: Boolean,
    onClose: () -> Unit,
    onShare: (FileItem) -> Unit,
    onAskAi: (title: String, prompt: String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var renderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var pfd by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var pageIndex by remember { mutableIntStateOf(0) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var nightMode by remember { mutableStateOf(false) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var ocrLoading by remember { mutableStateOf(false) }
    var extractedText by remember { mutableStateOf<String?>(null) }

    // Open PDF safely
    LaunchedEffect(item.path) {
        withContext(Dispatchers.IO) {
            runCatching {
                val fd = ParcelFileDescriptor.open(File(item.path), ParcelFileDescriptor.MODE_READ_ONLY)
                val r = PdfRenderer(fd)
                pfd = fd
                renderer = r
                pageCount = r.pageCount
                pageIndex = 0
            }.onFailure { err ->
                errorText = err.message ?: "Could not open PDF"
                loading = false
            }
        }
    }

    // Render active page
    LaunchedEffect(renderer, pageIndex) {
        val r = renderer ?: return@LaunchedEffect
        if (pageCount == 0) return@LaunchedEffect
        loading = true
        scale = 1f
        offset = Offset.Zero
        val bmp = withContext(Dispatchers.IO) {
            runCatching {
                r.openPage(pageIndex).use { page ->
                    val targetW = (page.width * 2.2f).toInt().coerceIn(800, 2200)
                    val targetH = (page.height * (targetW.toFloat() / page.width)).toInt()
                    val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(AndroidColor.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }.getOrNull()
        }
        pageBitmap = bmp
        loading = false
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }

    val invertFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val next = (scale * zoomChange).coerceIn(1f, 4f)
        scale = next
        offset = if (next > 1f) offset + panChange else Offset.Zero
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (nightMode) Color(0xFF0A0A0F) else Color(0xFF121826))
    ) {
        // Top Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.55f))
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.name,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (pageCount > 0) "${if (isArabic) "صفحة" else "Page"} ${pageIndex + 1} / $pageCount" else "PDF",
                    color = NovaCyan,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            IconButton(onClick = { nightMode = !nightMode }) {
                Icon(
                    if (nightMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    null,
                    tint = Color.White
                )
            }
            IconButton(onClick = { onShare(item) }) {
                Icon(Icons.Rounded.Share, null, tint = Color.White)
            }
        }

        // PDF Page Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .transformable(state = transformState),
            contentAlignment = Alignment.Center
        ) {
            when {
                errorText != null -> Text(errorText!!, color = Color(0xFFF43F5E), modifier = Modifier.padding(24.dp))
                loading && pageBitmap == null -> CircularProgressIndicator(color = NovaCyan)
                pageBitmap != null -> {
                    val bmp = pageBitmap!!
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "PDF page ${pageIndex + 1}",
                        colorFilter = if (nightMode) invertFilter else null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                            .aspectRatio(bmp.width.toFloat() / bmp.height.toFloat())
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                    )
                }
            }
        }

        // Bottom Controls (Navigation + OCR + AI Summarize)
        Surface(
            color = Color.Black.copy(alpha = 0.72f),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                if (pageCount > 1) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, tint = Color.White)
                            }
                            Slider(
                                value = pageIndex.toFloat(),
                                onValueChange = { pageIndex = it.toInt().coerceIn(0, pageCount - 1) },
                                valueRange = 0f..(pageCount - 1).toFloat(),
                                colors = SliderDefaults.colors(thumbColor = NovaCyan, activeTrackColor = NovaCyan),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { if (pageIndex < pageCount - 1) pageIndex++ }, enabled = pageIndex < pageCount - 1) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White)
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextButton(
                        onClick = {
                            val bmp = pageBitmap ?: return@TextButton
                            if (ocrLoading) return@TextButton
                            ocrLoading = true
                            scope.launch {
                                val res = OcrEngine.recognizeBitmap(bmp)
                                extractedText = res.getOrElse { it.message ?: "OCR failed" }
                                    .ifBlank { if (isArabic) "لم يتم اكتشاف نص لاتيني واضح في هذه الصفحة." else "No readable text found on this page." }
                                ocrLoading = false
                            }
                        }
                    ) {
                        if (ocrLoading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = NovaCyan)
                        else Icon(Icons.Rounded.DocumentScanner, null, tint = NovaCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "استخراج النص OCR" else "Extract OCR", color = Color.White)
                    }
                    TextButton(
                        onClick = {
                            val bmp = pageBitmap ?: return@TextButton
                            if (ocrLoading) return@TextButton
                            ocrLoading = true
                            scope.launch {
                                val text = OcrEngine.recognizeBitmap(bmp).getOrDefault("")
                                ocrLoading = false
                                val prompt = if (text.isNotBlank()) {
                                    if (isArabic) "لخّص الصفحة رقم ${pageIndex + 1} من ملف PDF (${item.name}) بالعربية:\n\n$text"
                                    else "Summarize page ${pageIndex + 1} of PDF (${item.name}):\n\n$text"
                                } else {
                                    if (isArabic) "أعطني مساعدة حول قراءة وفهم ملف PDF باسم ${item.name}."
                                    else "Help me understand and study the PDF file named ${item.name}."
                                }
                                onAskAi("${item.name} • p.${pageIndex + 1}", prompt)
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = NovaCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "تلخيص ذكي AI" else "AI Summary", color = NovaCyan)
                    }
                }
            }
        }
    }

    if (extractedText != null) {
        val text = extractedText!!
        AlertDialog(
            onDismissRequest = { extractedText = null },
            title = { Text(if (isArabic) "نص الصفحة ${pageIndex + 1}" else "Page ${pageIndex + 1} Text") },
            text = {
                Text(text, modifier = Modifier.verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodyMedium)
            },
            confirmButton = {
                TextButton(onClick = {
                    val prompt = if (isArabic) "لخّص وترجم هذا النص:\n\n$text" else "Summarize this text:\n\n$text"
                    extractedText = null
                    onAskAi(item.name, prompt)
                }) {
                    Text(if (isArabic) "تلخيص بالذكاء الاصطناعي" else "Summarize AI")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { clipboard.setText(AnnotatedString(text)) }) {
                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "نسخ" else "Copy")
                    }
                    TextButton(onClick = { extractedText = null }) {
                        Text(if (isArabic) "إغلاق" else "Close")
                    }
                }
            }
        )
    }
}
