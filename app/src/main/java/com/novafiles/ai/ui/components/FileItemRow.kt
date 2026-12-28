package com.novafiles.ai.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.novafiles.ai.data.FileCategory
import com.novafiles.ai.data.FileItem
import com.novafiles.ai.data.FileUtils
import com.novafiles.ai.ui.theme.LocalNovaExtras
import com.novafiles.ai.ui.theme.NovaCyan

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileItemRow(
    item: FileItem,
    isArabic: Boolean,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRename: () -> Unit,
    onAiRename: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    onInfo: () -> Unit,
    onOpenExternal: () -> Unit,
    onArchiveAction: () -> Unit
) {
    val extras = LocalNovaExtras.current
    var menuOpen by remember { mutableStateOf(false) }

    val shape = RoundedCornerShape(16.dp)
    val bg = if (isSelected) NovaCyan.copy(alpha = 0.14f) else extras.glassSurface
    val border = if (isSelected) NovaCyan else extras.cardBorder

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FileThumbnail(item = item, size = 46.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            val meta = if (item.isDirectory) {
                "${item.childCount} ${if (isArabic) "عنصر" else "items"} • ${FileUtils.formatDate(item.lastModified)}"
            } else {
                "\u200E${FileUtils.formatBytes(item.size)}\u200E • ${FileUtils.formatDate(item.lastModified)}"
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selectionMode) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (isSelected) NovaCyan else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.size(24.dp)
            )
        } else {
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = null)
                }
                FileActionMenu(
                    expanded = menuOpen,
                    item = item,
                    isArabic = isArabic,
                    onDismiss = { menuOpen = false },
                    onRename = onRename,
                    onAiRename = onAiRename,
                    onDelete = onDelete,
                    onShare = onShare,
                    onInfo = onInfo,
                    onOpenExternal = onOpenExternal,
                    onArchiveAction = onArchiveAction
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileItemGridTile(
    item: FileItem,
    isArabic: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRename: () -> Unit,
    onAiRename: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    onInfo: () -> Unit,
    onOpenExternal: () -> Unit,
    onArchiveAction: () -> Unit
) {
    val extras = LocalNovaExtras.current
    var menuOpen by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    val bg = if (isSelected) NovaCyan.copy(alpha = 0.14f) else extras.glassSurface
    val border = if (isSelected) NovaCyan else extras.cardBorder

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.1f)
                .clip(RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (!item.isDirectory && (item.category == FileCategory.IMAGES || item.category == FileCategory.VIDEOS)) {
                val context = LocalContext.current
                val req = remember(item.path) {
                    ImageRequest.Builder(context)
                        .data(item.file)
                        .crossfade(true)
                        .apply { if (item.category == FileCategory.VIDEOS) videoFrameMillis(1000) }
                        .build()
                }
                AsyncImage(
                    model = req,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (item.category == FileCategory.VIDEOS) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            } else {
                CategoryIconBox(category = item.category, isDirectory = item.isDirectory, size = 56.dp)
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = NovaCyan,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(22.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (item.isDirectory) "${item.childCount}" else "\u200E${FileUtils.formatBytes(item.size)}\u200E",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.MoreVert, null, modifier = Modifier.size(18.dp))
                }
                FileActionMenu(
                    expanded = menuOpen,
                    item = item,
                    isArabic = isArabic,
                    onDismiss = { menuOpen = false },
                    onRename = onRename,
                    onAiRename = onAiRename,
                    onDelete = onDelete,
                    onShare = onShare,
                    onInfo = onInfo,
                    onOpenExternal = onOpenExternal,
                    onArchiveAction = onArchiveAction
                )
            }
        }
    }
}

@Composable
private fun FileThumbnail(item: FileItem, size: androidx.compose.ui.unit.Dp) {
    if (!item.isDirectory && (item.category == FileCategory.IMAGES || item.category == FileCategory.VIDEOS)) {
        val context = LocalContext.current
        val req = remember(item.path) {
            ImageRequest.Builder(context)
                .data(item.file)
                .crossfade(true)
                .apply { if (item.category == FileCategory.VIDEOS) videoFrameMillis(1000) }
                .build()
        }
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = req,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (item.category == FileCategory.VIDEOS) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
        }
    } else {
        CategoryIconBox(category = item.category, isDirectory = item.isDirectory, size = size)
    }
}

@Composable
private fun FileActionMenu(
    expanded: Boolean,
    item: FileItem,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onAiRename: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    onInfo: () -> Unit,
    onOpenExternal: () -> Unit,
    onArchiveAction: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (!item.isDirectory) {
            DropdownMenuItem(
                text = { Text(if (isArabic) "فتح بتطبيق آخر" else "Open with…") },
                leadingIcon = { Icon(Icons.Rounded.OpenInNew, null) },
                onClick = { onDismiss(); onOpenExternal() }
            )
            DropdownMenuItem(
                text = { Text(if (isArabic) "مشاركة" else "Share") },
                leadingIcon = { Icon(Icons.Rounded.Share, null) },
                onClick = { onDismiss(); onShare() }
            )
        }
        DropdownMenuItem(
            text = { Text(if (isArabic) "إعادة التسمية" else "Rename") },
            leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, null) },
            onClick = { onDismiss(); onRename() }
        )
        DropdownMenuItem(
            text = { Text(if (isArabic) "تسمية ذكية AI" else "AI Smart Rename") },
            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, tint = NovaCyan) },
            onClick = { onDismiss(); onAiRename() }
        )
        DropdownMenuItem(
            text = {
                Text(
                    if (item.extension == "zip") {
                        if (isArabic) "فك الضغط هنا" else "Extract ZIP here"
                    } else {
                        if (isArabic) "ضغط إلى ZIP" else "Compress to ZIP"
                    }
                )
            },
            leadingIcon = { Icon(if (item.extension == "zip") Icons.Rounded.Unarchive else Icons.Rounded.FolderZip, null) },
            onClick = { onDismiss(); onArchiveAction() }
        )
        DropdownMenuItem(
            text = { Text(if (isArabic) "التفاصيل + SHA-256" else "Details + SHA-256") },
            leadingIcon = { Icon(Icons.Rounded.Info, null) },
            onClick = { onDismiss(); onInfo() }
        )
        DropdownMenuItem(
            text = { Text(if (isArabic) "حذف" else "Delete", color = Color(0xFFF43F5E)) },
            leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = Color(0xFFF43F5E)) },
            onClick = { onDismiss(); onDelete() }
        )
    }
}
