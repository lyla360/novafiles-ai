package com.novafiles.ai.ui.viewers

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import coil.compose.AsyncImage
import com.novafiles.ai.ai.OcrEngine
import com.novafiles.ai.data.FileItem
import com.novafiles.ai.data.FileUtils
import com.novafiles.ai.ui.theme.NovaCyan
import kotlinx.coroutines.launch

@Composable
fun ImageViewerScreen(
    items: List<FileItem>,
    initialIndex: Int,
    isArabic: Boolean,
    onClose: () -> Unit,
    onShare: (FileItem) -> Unit,
    onDelete: (FileItem) -> Unit,
    onAskAi: (title: String, prompt: String) -> Unit
) {
    if (items.isEmpty()) {
        onClose()
        return
    }
    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, items.lastIndex),
        pageCount = { items.size }
    )
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var chromeVisible by remember { mutableStateOf(true) }
    var rotation by remember { mutableFloatStateOf(0f) }
    var showInfo by remember { mutableStateOf(false) }
    var ocrLoading by remember { mutableStateOf(false) }
    var ocrResult by remember { mutableStateOf<String?>(null) }

    val currentItem = items.getOrNull(pagerState.currentPage) ?: items.first()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val item = items[page]
            var scale by remember(item.path) { mutableFloatStateOf(1f) }
            var offset by remember(item.path) { mutableStateOf(Offset.Zero) }
            val transformState = rememberTransformableState { zoomChange, panChange, _ ->
                val newScale = (scale * zoomChange).coerceIn(1f, 5f)
                scale = newScale
                offset = if (newScale > 1f) offset + panChange else Offset.Zero
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(item.path) {
                        detectTapGestures(
                            onTap = { chromeVisible = !chromeVisible },
                            onDoubleTap = {
                                if (scale > 1.2f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.6f
                                }
                            }
                        )
                    }
                    .then(
                        if (scale > 1f) Modifier.transformable(state = transformState)
                        else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = item.file,
                    contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                            rotationZ = rotation
                        }
                )
            }
        }

        // Top Bar
        AnimatedVisibility(
            visible = chromeVisible,
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        currentItem.name,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${pagerState.currentPage + 1} / ${items.size} • \u200E${FileUtils.formatBytes(currentItem.size)}\u200E",
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(onClick = { showInfo = true }) {
                    Icon(Icons.Rounded.Info, null, tint = Color.White)
                }
            }
        }

        // Bottom Controls
        AnimatedVisibility(
            visible = chromeVisible,
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ActionPill(
                        icon = {
                            if (ocrLoading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = NovaCyan)
                            else Icon(Icons.Rounded.DocumentScanner, null, tint = NovaCyan)
                        },
                        label = "OCR",
                        onClick = {
                            if (ocrLoading) return@ActionPill
                            ocrLoading = true
                            scope.launch {
                                val bmp = BitmapFactory.decodeFile(currentItem.path)
                                val res = if (bmp != null) OcrEngine.recognizeBitmap(bmp)
                                else OcrEngine.recognizeUri(context, android.net.Uri.fromFile(currentItem.file))
                                ocrResult = res.getOrElse { it.message ?: "OCR failed" }
                                    .ifBlank { if (isArabic) "لم يتم العثور على نص واضح في الصورة." else "No readable text found." }
                                ocrLoading = false
                            }
                        }
                    )
                    ActionPill(
                        icon = { Icon(Icons.AutoMirrored.Rounded.RotateRight, null, tint = Color.White) },
                        label = if (isArabic) "تدوير" else "Rotate",
                        onClick = { rotation = (rotation + 90f) % 360f }
                    )
                    ActionPill(
                        icon = { Icon(Icons.Rounded.Share, null, tint = Color.White) },
                        label = if (isArabic) "مشاركة" else "Share",
                        onClick = { onShare(currentItem) }
                    )
                    ActionPill(
                        icon = { Icon(Icons.Rounded.Delete, null, tint = Color(0xFFF43F5E)) },
                        label = if (isArabic) "حذف" else "Delete",
                        onClick = { onDelete(currentItem) }
                    )
                }
            }
        }
    }

    if (ocrResult != null) {
        val text = ocrResult!!
        AlertDialog(
            onDismissRequest = { ocrResult = null },
            title = { Text(if (isArabic) "النص المستخرج (OCR أوفلاين)" else "Extracted Text (OCR)") },
            text = {
                Text(
                    text = text,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val prompt = if (isArabic) "اشرح وترجم النص التالي المستخرج من صورة:\n\n$text"
                    else "Explain and summarize this text extracted from an image:\n\n$text"
                    ocrResult = null
                    onAskAi(currentItem.name, prompt)
                }) {
                    Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp), tint = NovaCyan)
                    Spacer(Modifier.width(4.dp))
                    Text(if (isArabic) "اسأل AI" else "Ask AI")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { clipboard.setText(AnnotatedString(text)) }) {
                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "نسخ" else "Copy")
                    }
                    TextButton(onClick = { ocrResult = null }) {
                        Text(if (isArabic) "إغلاق" else "Close")
                    }
                }
            }
        )
    }

    if (showInfo) {
        val exif = remember(currentItem.path) {
            runCatching { ExifInterface(currentItem.path) }.getOrNull()
        }
        val opts = remember(currentItem.path) {
            BitmapFactory.Options().apply {
                inJustDecodeBounds = true
                BitmapFactory.decodeFile(currentItem.path, this)
            }
        }
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text(if (isArabic) "معلومات الصورة" else "Image Info") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("${if (isArabic) "الأبعاد" else "Dimensions"}: ${opts.outWidth} × ${opts.outHeight}")
                    Text("${if (isArabic) "الحجم" else "Size"}: ${FileUtils.formatBytes(currentItem.size)}")
                    Text("${if (isArabic) "التاريخ" else "Date"}: ${FileUtils.formatDate(currentItem.lastModified)}")
                    exif?.getAttribute(ExifInterface.TAG_MAKE)?.let { Text("Camera: $it ${exif.getAttribute(ExifInterface.TAG_MODEL).orEmpty()}") }
                    exif?.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { Text("Aperture: f/$it") }
                    Text("${if (isArabic) "المسار" else "Path"}: ${currentItem.path}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfo = false }) {
                    Text(if (isArabic) "إغلاق" else "Close")
                }
            }
        )
    }
}

@Composable
private fun ActionPill(icon: @Composable () -> Unit, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick) { icon() }
        Text(label, color = Color.White, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(2.dp))
    }
}
