package com.novafiles.ai.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novafiles.ai.data.FileUtils
import com.novafiles.ai.data.OrganizeBucket
import com.novafiles.ai.i18n.UiStrings

@Composable
fun SmartOrganizeDialog(
    buckets: List<OrganizeBucket>,
    s: UiStrings,
    onDismiss: () -> Unit,
    onApply: (List<OrganizeBucket>) -> Unit
) {
    val checked = remember(buckets) {
        mutableStateMapOf<String, Boolean>().apply {
            buckets.forEach { put(it.folderName, true) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.AutoFixHigh, null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(s.smartOrganizeTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.smartOrganizeDesc, style = MaterialTheme.typography.bodyMedium)
                if (buckets.isEmpty()) {
                    Text(s.noFilesHere, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(buckets, key = { it.folderName }) { bucket ->
                            val size = bucket.items.sumOf { it.size }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Checkbox(
                                    checked = checked[bucket.folderName] == true,
                                    onCheckedChange = { checked[bucket.folderName] = it }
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
        },
        confirmButton = {
            val chosen = buckets.filter { checked[it.folderName] == true }
            val count = chosen.sumOf { it.items.size }
            Button(onClick = { onApply(chosen) }, enabled = count > 0) {
                Text("${s.applyCount} ($count)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
