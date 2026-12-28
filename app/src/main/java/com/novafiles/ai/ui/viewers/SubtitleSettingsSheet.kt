package com.novafiles.ai.ui.viewers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novafiles.ai.data.SubtitleBgStyle
import com.novafiles.ai.data.SubtitleStylePrefs
import com.novafiles.ai.ui.theme.NovaCyan
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubtitleSettingsSheet(
    isRtl: Boolean,
    style: SubtitleStylePrefs,
    syncOffsetMs: Long,
    availableSubtitles: List<File>,
    activeSubtitleFile: File?,
    onStyleChange: (SubtitleStylePrefs) -> Unit,
    onSyncOffsetChange: (Long) -> Unit,
    onSelectSubtitle: (File) -> Unit,
    onPickExternalSubtitle: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = listOf(
        0xFFFFFFFFL to if (isRtl) "أبيض" else "White",
        0xFFFFEB3BL to if (isRtl) "أصفر" else "Yellow",
        0xFF22D3EEL to if (isRtl) "سماوي" else "Cyan",
        0xFF6EE7B7L to if (isRtl) "أخضر" else "Mint"
    )

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ClosedCaption, null, tint = NovaCyan)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isRtl) "تخصيص الترجمة" else "Subtitle Settings",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Switch(
                    checked = style.enabled,
                    onCheckedChange = { onStyleChange(style.copy(enabled = it)) }
                )
            }

            // Linked track picker (same dir + ../SRT/)
            if (availableSubtitles.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    availableSubtitles.forEach { file ->
                        FilterChip(
                            selected = activeSubtitleFile?.absolutePath == file.absolutePath,
                            onClick = { onSelectSubtitle(file) },
                            label = { Text(file.name.takeLast(24), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = { onPickExternalSubtitle() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.FolderOpen, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isRtl) "اختيار ملف .srt يدوياً من الجهاز" else "Pick .srt file manually")
            }

            // Font size
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (isRtl) "حجم الخط" else "Font Size", style = MaterialTheme.typography.bodyMedium)
                Text("${style.sizeSp.toInt()} sp", color = NovaCyan, style = MaterialTheme.typography.bodySmall)
            }
            Slider(
                value = style.sizeSp,
                onValueChange = { onStyleChange(style.copy(sizeSp = it)) },
                valueRange = 12f..34f
            )

            // Vertical position / bottom offset
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (isRtl) "الموضع العمودي (الإزاحة عن الأسفل)" else "Bottom Offset", style = MaterialTheme.typography.bodyMedium)
                Text("${(style.bottomFraction * 100).toInt()}%", color = NovaCyan, style = MaterialTheme.typography.bodySmall)
            }
            Slider(
                value = style.bottomFraction,
                onValueChange = { onStyleChange(style.copy(bottomFraction = it)) },
                valueRange = 0.02f..0.30f
            )

            // Text color swatches + Bold toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    palette.forEach { (hex, _) ->
                        val selected = style.colorHex == hex
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(if (selected) 2.5.dp else 1.dp, if (selected) NovaCyan else Color.Gray, CircleShape)
                                .clickable { onStyleChange(style.copy(colorHex = hex)) }
                        )
                    }
                }
                FilterChip(
                    selected = style.isBold,
                    onClick = { onStyleChange(style.copy(isBold = !style.isBold)) },
                    label = { Text(if (isRtl) "خط عريض B" else "Bold", fontWeight = FontWeight.Bold) }
                )
            }

            // Background / Edge Style
            Text(if (isRtl) "الخلفية وحدود النص" else "Background & Edge", style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SubtitleBgStyle.entries.forEach { bg ->
                    FilterChip(
                        selected = style.bgStyle == bg,
                        onClick = { onStyleChange(style.copy(bgStyle = bg)) },
                        label = { Text(if (isRtl) bg.labelAr else bg.labelEn) }
                    )
                }
            }

            // Time Sync Offset (±0.25s steps)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(if (isRtl) "مزامنة التوقيت" else "Timing Sync", style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onSyncOffsetChange((syncOffsetMs - 250L).coerceAtLeast(-10_000L)) }) {
                        Icon(Icons.Rounded.Remove, null)
                    }
                    Text(
                        String.format(Locale.US, "%+.2fs", syncOffsetMs / 1000.0),
                        color = NovaCyan,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { onSyncOffsetChange((syncOffsetMs + 250L).coerceAtMost(10_000L)) }) {
                        Icon(Icons.Rounded.Add, null)
                    }
                    IconButton(onClick = { onSyncOffsetChange(0L) }) {
                        Icon(Icons.Rounded.RestartAlt, null)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}
