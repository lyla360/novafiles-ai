package com.novafiles.ai.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novafiles.ai.data.FileCategory
import com.novafiles.ai.data.FileItem
import com.novafiles.ai.data.FileUtils
import com.novafiles.ai.i18n.UiStrings
import com.novafiles.ai.ui.theme.LocalNovaExtras
import com.novafiles.ai.ui.theme.NovaAmber
import com.novafiles.ai.ui.theme.NovaBlue
import com.novafiles.ai.ui.theme.NovaCyan
import com.novafiles.ai.ui.theme.NovaEmerald
import com.novafiles.ai.ui.theme.NovaIndigo
import com.novafiles.ai.ui.theme.NovaPurple
import com.novafiles.ai.ui.theme.NovaRose

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val extras = LocalNovaExtras.current
    val shape = RoundedCornerShape(20.dp)
    if (onClick != null) {
        Surface(
            modifier = modifier,
            onClick = onClick,
            shape = shape,
            color = extras.glassSurface,
            border = BorderStroke(1.dp, extras.cardBorder)
        ) {
            Column(modifier = Modifier.padding(14.dp), content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = extras.glassSurface,
            border = BorderStroke(1.dp, extras.cardBorder)
        ) {
            Column(modifier = Modifier.padding(14.dp), content = content)
        }
    }
}

@Composable
fun CircularMetricGauge(
    progress: Float,
    title: String,
    valueText: String,
    subText: String,
    colors: List<Color>,
    size: Dp = 112.dp,
    strokeWidth: Dp = 10.dp
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(750),
        label = "gauge"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = trackColor,
                startAngle = -215f,
                sweepAngle = 250f,
                useCenter = false,
                style = stroke
            )
            drawArc(
                brush = Brush.sweepGradient(colors),
                startAngle = -215f,
                sweepAngle = 250f * animated,
                useCenter = false,
                style = stroke
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = subText,
                style = MaterialTheme.typography.bodySmall,
                color = colors.first()
            )
        }
    }
}

fun categoryVisual(category: FileCategory, isDirectory: Boolean = false): Pair<ImageVector, Color> {
    if (isDirectory) return Icons.Rounded.Folder to NovaAmber
    return when (category) {
        FileCategory.IMAGES -> Icons.Rounded.Image to NovaCyan
        FileCategory.VIDEOS -> Icons.Rounded.VideoFile to NovaRose
        FileCategory.AUDIO -> Icons.Rounded.AudioFile to NovaPurple
        FileCategory.PDF -> Icons.Rounded.PictureAsPdf to Color(0xFFEF4444)
        FileCategory.DOCUMENTS -> Icons.Rounded.Description to NovaBlue
        FileCategory.ARCHIVES -> Icons.Rounded.FolderZip to NovaAmber
        FileCategory.APKS -> Icons.Rounded.Android to NovaEmerald
        else -> Icons.Rounded.InsertDriveFile to NovaIndigo
    }
}

@Composable
fun CategoryIconBox(category: FileCategory, isDirectory: Boolean = false, size: Dp = 44.dp) {
    val (icon, tint) = categoryVisual(category, isDirectory)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}

@Composable
fun RenameDialog(
    item: FileItem,
    s: UiStrings,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    onRequestAiSuggest: (() -> Unit)? = null
) {
    var text by remember(item.path) { mutableStateOf(item.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.rename) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(s.newName) }
                )
                if (onRequestAiSuggest != null) {
                    TextButton(onClick = {
                        onDismiss()
                        onRequestAiSuggest()
                    }) {
                        Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.aiSmartRenameFull)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) { Text(s.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@Composable
fun ConfirmDeleteDialog(
    count: Int,
    useTrashDefault: Boolean,
    s: UiStrings,
    onDismiss: () -> Unit,
    onConfirm: (permanent: Boolean) -> Unit
) {
    var permanent by remember { mutableStateOf(!useTrashDefault) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${s.delete} ($count)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (permanent) s.deletePermanentDesc else s.deleteTrashDesc)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = permanent, onCheckedChange = { permanent = it })
                    Text(s.deletePermanent, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(permanent) },
                colors = ButtonDefaults.buttonColors(containerColor = NovaRose)
            ) {
                Text(s.delete, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@Composable
fun FileInfoDialog(
    item: FileItem,
    s: UiStrings,
    loadSha256: suspend (String) -> String,
    onDismiss: () -> Unit
) {
    var sha by remember(item.path) { mutableStateOf<String?>(if (item.isDirectory) "—" else null) }
    LaunchedEffect(item.path) {
        if (!item.isDirectory) sha = loadSha256(item.path).ifBlank { "—" }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.details) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoRow(s.nameLabel, item.name)
                InfoRow(s.pathLabel, item.path)
                InfoRow(
                    s.sizeLabel,
                    if (item.isDirectory) "${item.childCount} ${s.itemsCount}" else "\u200E${FileUtils.formatBytes(item.size)}\u200E"
                )
                InfoRow(s.typeLabel, item.mimeType)
                InfoRow(s.modifiedLabel, "\u200E${FileUtils.formatDate(item.lastModified)}\u200E")
                Spacer(Modifier.height(4.dp))
                Text("SHA-256", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(
                    sha ?: s.calculating,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(s.close) }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}
