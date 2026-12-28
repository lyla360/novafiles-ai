package com.novafiles.ai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.novafiles.ai.data.FileCategory
import com.novafiles.ai.data.FileItem
import com.novafiles.ai.data.FileUtils
import com.novafiles.ai.data.SortField
import com.novafiles.ai.data.SortOrder
import com.novafiles.ai.data.TrashEntry
import com.novafiles.ai.ui.components.FileItemGridTile
import com.novafiles.ai.ui.components.FileItemRow
import com.novafiles.ai.ui.components.GlassCard
import com.novafiles.ai.ui.theme.NovaCyan
import com.novafiles.ai.ui.theme.NovaRose
import java.io.File

@Composable
fun FilesScreen(
    isArabic: Boolean,
    rootPath: String,
    currentDir: String,
    items: List<FileItem>,
    trashEntries: List<TrashEntry>,
    activeCategory: FileCategory?,
    inTrashMode: Boolean,
    searchQuery: String,
    gridMode: Boolean,
    sortField: SortField,
    sortOrder: SortOrder,
    clipboardPaths: List<String>,
    clipboardIsMove: Boolean,
    onNavigateDir: (String) -> Unit,
    onClearCategory: () -> Unit,
    onExitTrash: () -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleGrid: () -> Unit,
    onChangeSort: (SortField, SortOrder) -> Unit,
    onOpenItem: (FileItem) -> Unit,
    onRenameRequest: (FileItem) -> Unit,
    onAiRenameRequest: (List<FileItem>) -> Unit,
    onDeleteRequest: (List<FileItem>) -> Unit,
    onShare: (FileItem) -> Unit,
    onInfo: (FileItem) -> Unit,
    onOpenExternal: (FileItem) -> Unit,
    onArchiveAction: (FileItem) -> Unit,
    onBatchZip: (List<FileItem>) -> Unit,
    onCreateFolder: (String) -> Unit,
    onCreateNote: (String) -> Unit,
    onCopyOrMoveSelection: (List<FileItem>, Boolean) -> Unit,
    onPasteHere: () -> Unit,
    onCancelClipboard: () -> Unit,
    onRestoreTrash: (TrashEntry) -> Unit,
    onDeleteTrashForever: (TrashEntry) -> Unit,
    onEmptyTrash: () -> Unit
) {
    val selectedPaths = remember { mutableStateListOf<String>() }
    var sortMenu by remember { mutableStateOf(false) }
    var searchVisible by remember { mutableStateOf(false) }
    var newFolderDialog by remember { mutableStateOf(false) }
    var newNoteDialog by remember { mutableStateOf(false) }
    var nameInput by remember { mutableStateOf("") }

    val selectionMode = selectedPaths.isNotEmpty()
    val selectedItems = items.filter { it.path in selectedPaths }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        // Top Header / Selection Bar
        if (selectionMode) {
            Surface(
                color = NovaCyan.copy(alpha = 0.14f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { selectedPaths.clear() }) {
                        Icon(Icons.Rounded.Close, null)
                    }
                    Text("${selectedPaths.size}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onAiRenameRequest(selectedItems); selectedPaths.clear() }) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = NovaCyan)
                    }
                    IconButton(onClick = { onCopyOrMoveSelection(selectedItems, false); selectedPaths.clear() }) {
                        Icon(Icons.Rounded.ContentCopy, null)
                    }
                    IconButton(onClick = { onCopyOrMoveSelection(selectedItems, true); selectedPaths.clear() }) {
                        Icon(Icons.Rounded.ContentCut, null)
                    }
                    IconButton(onClick = { onBatchZip(selectedItems); selectedPaths.clear() }) {
                        Icon(Icons.Rounded.FolderZip, null)
                    }
                    IconButton(onClick = { onDeleteRequest(selectedItems); selectedPaths.clear() }) {
                        Icon(Icons.Rounded.Delete, null, tint = NovaRose)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val canGoUp = !inTrashMode && activeCategory == null && currentDir != rootPath
                if (canGoUp || inTrashMode || activeCategory != null) {
                    IconButton(onClick = {
                        when {
                            inTrashMode -> onExitTrash()
                            activeCategory != null -> onClearCategory()
                            else -> File(currentDir).parent?.let { onNavigateDir(it) }
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, null)
                    }
                }
                Text(
                    text = when {
                        inTrashMode -> if (isArabic) "سلة المهملات" else "Trash"
                        activeCategory != null -> if (isArabic) activeCategory.labelAr else activeCategory.labelEn
                        currentDir == rootPath -> if (isArabic) "الذاكرة الداخلية" else "Internal Storage"
                        else -> File(currentDir).name
                    },
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                if (inTrashMode) {
                    if (trashEntries.isNotEmpty()) {
                        TextButton(onClick = onEmptyTrash) {
                            Text(if (isArabic) "إفراغ الكل" else "Empty", color = NovaRose)
                        }
                    }
                } else {
                    IconButton(onClick = { searchVisible = !searchVisible }) {
                        Icon(Icons.Rounded.Search, null)
                    }
                    IconButton(onClick = { nameInput = ""; newFolderDialog = true }) {
                        Icon(Icons.Rounded.CreateNewFolder, null)
                    }
                    IconButton(onClick = { nameInput = "note.txt"; newNoteDialog = true }) {
                        Icon(Icons.Rounded.NoteAdd, null)
                    }
                    Box {
                        IconButton(onClick = { sortMenu = true }) {
                            Icon(Icons.Rounded.Sort, null)
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            SortField.entries.forEach { field ->
                                DropdownMenuItem(
                                    text = { Text(if (isArabic) field.labelAr else field.labelEn) },
                                    onClick = {
                                        val nextOrder = if (sortField == field && sortOrder == SortOrder.ASC) SortOrder.DESC else SortOrder.ASC
                                        onChangeSort(field, nextOrder)
                                        sortMenu = false
                                    }
                                )
                            }
                        }
                    }
                    IconButton(onClick = onToggleGrid) {
                        Icon(if (gridMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView, null)
                    }
                }
            }
        }

        // Clipboard Paste Banner
        if (clipboardPaths.isNotEmpty() && !inTrashMode) {
            Spacer(Modifier.height(6.dp))
            Surface(
                color = NovaCyan.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.ContentPaste, null, tint = NovaCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isArabic) {
                            "${clipboardPaths.size} عنصر جاهز لـ${if (clipboardIsMove) "النقل" else "النسخ"}"
                        } else {
                            "${clipboardPaths.size} item(s) ready to ${if (clipboardIsMove) "move" else "copy"}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onCancelClipboard) { Text(if (isArabic) "إلغاء" else "Cancel") }
                    Button(onClick = onPasteHere) { Text(if (isArabic) "لصق هنا" else "Paste") }
                }
            }
        }

        // Search box
        if (searchVisible && !inTrashMode) {
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                singleLine = true,
                placeholder = { Text(if (isArabic) "ابحث في كل الملفات..." else "Search files...") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, null)
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Breadcrumb chips
        if (!inTrashMode && activeCategory == null && searchQuery.isBlank()) {
            Spacer(Modifier.height(4.dp))
            val rel = currentDir.removePrefix(rootPath).trim('/')
            val parts = if (rel.isEmpty()) emptyList() else rel.split('/')
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = parts.isEmpty(),
                        onClick = { onNavigateDir(rootPath) },
                        label = { Text(if (isArabic) "الرئيسية" else "Root") }
                    )
                }
                parts.forEachIndexed { idx, segment ->
                    val targetPath = rootPath + "/" + parts.take(idx + 1).joinToString("/")
                    item {
                        FilterChip(
                            selected = idx == parts.lastIndex,
                            onClick = { onNavigateDir(targetPath) },
                            label = { Text(segment) }
                        )
                    }
                }
                if (items.isNotEmpty()) {
                    item {
                        AssistChip(
                            onClick = { onAiRenameRequest(items.filter { !it.isDirectory }.take(15)) },
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp), tint = NovaCyan) },
                            label = { Text(if (isArabic) "تسمية AI للمجلد" else "AI Rename") }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Trash View
        if (inTrashMode) {
            if (trashEntries.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (isArabic) "سلة المهملات فارغة." else "Trash is empty.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 100.dp)
                ) {
                    items(trashEntries, key = { it.id }) { entry ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${FileUtils.formatBytes(entry.size)} • ${FileUtils.formatDate(entry.deletedAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onRestoreTrash(entry) }) {
                                    Icon(Icons.Rounded.RestoreFromTrash, null, tint = NovaCyan)
                                }
                                IconButton(onClick = { onDeleteTrashForever(entry) }) {
                                    Icon(Icons.Rounded.DeleteForever, null, tint = NovaRose)
                                }
                            }
                        }
                    }
                }
            }
        } else if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (isArabic) "لا توجد ملفات هنا." else "No files here.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (gridMode) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 100.dp)
            ) {
                items(items, key = { it.path }) { item ->
                    val isSel = item.path in selectedPaths
                    FileItemGridTile(
                        item = item,
                        isArabic = isArabic,
                        isSelected = isSel,
                        onClick = {
                            if (selectionMode) {
                                if (isSel) selectedPaths.remove(item.path) else selectedPaths.add(item.path)
                            } else onOpenItem(item)
                        },
                        onLongClick = { if (!isSel) selectedPaths.add(item.path) },
                        onRename = { onRenameRequest(item) },
                        onAiRename = { onAiRenameRequest(listOf(item)) },
                        onDelete = { onDeleteRequest(listOf(item)) },
                        onShare = { onShare(item) },
                        onInfo = { onInfo(item) },
                        onOpenExternal = { onOpenExternal(item) },
                        onArchiveAction = { onArchiveAction(item) }
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 100.dp)
            ) {
                items(items, key = { it.path }) { item ->
                    val isSel = item.path in selectedPaths
                    FileItemRow(
                        item = item,
                        isArabic = isArabic,
                        isSelected = isSel,
                        selectionMode = selectionMode,
                        onClick = {
                            if (selectionMode) {
                                if (isSel) selectedPaths.remove(item.path) else selectedPaths.add(item.path)
                            } else onOpenItem(item)
                        },
                        onLongClick = { if (!isSel) selectedPaths.add(item.path) },
                        onRename = { onRenameRequest(item) },
                        onAiRename = { onAiRenameRequest(listOf(item)) },
                        onDelete = { onDeleteRequest(listOf(item)) },
                        onShare = { onShare(item) },
                        onInfo = { onInfo(item) },
                        onOpenExternal = { onOpenExternal(item) },
                        onArchiveAction = { onArchiveAction(item) }
                    )
                }
            }
        }
    }

    if (newFolderDialog) {
        AlertDialog(
            onDismissRequest = { newFolderDialog = false },
            title = { Text(if (isArabic) "مجلد جديد" else "New Folder") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    placeholder = { Text(if (isArabic) "اسم المجلد" else "Folder name") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (nameInput.isNotBlank()) onCreateFolder(nameInput)
                    newFolderDialog = false
                }) { Text(if (isArabic) "إنشاء" else "Create") }
            },
            dismissButton = {
                TextButton(onClick = { newFolderDialog = false }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }

    if (newNoteDialog) {
        AlertDialog(
            onDismissRequest = { newNoteDialog = false },
            title = { Text(if (isArabic) "ملف نصي جديد" else "New Text File") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    placeholder = { Text("note.txt") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (nameInput.isNotBlank()) onCreateNote(nameInput)
                    newNoteDialog = false
                }) { Text(if (isArabic) "إنشاء" else "Create") }
            },
            dismissButton = {
                TextButton(onClick = { newNoteDialog = false }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }
}
