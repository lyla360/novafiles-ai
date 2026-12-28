package com.novafiles.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.novafiles.ai.ai.AiRenameSuggestion
import com.novafiles.ai.data.AppPrefs
import com.novafiles.ai.data.ArchiveManager
import com.novafiles.ai.data.CleanerEngine
import com.novafiles.ai.data.FileCategory
import com.novafiles.ai.data.FileItem
import com.novafiles.ai.data.FileRepository
import com.novafiles.ai.data.FileUtils
import com.novafiles.ai.data.OrganizeBucket
import com.novafiles.ai.data.SecureKeyStore
import com.novafiles.ai.data.SettingsStore
import com.novafiles.ai.data.SmartOrganizer
import com.novafiles.ai.data.SortField
import com.novafiles.ai.data.SortOrder
import com.novafiles.ai.data.TrashEntry
import com.novafiles.ai.data.TrashManager
import com.novafiles.ai.i18n.AppStrings
import com.novafiles.ai.ui.components.AiChatSheet
import com.novafiles.ai.ui.components.AiRenameDialog
import com.novafiles.ai.ui.components.ConfirmDeleteDialog
import com.novafiles.ai.ui.components.FileInfoDialog
import com.novafiles.ai.ui.components.MediaQueues
import com.novafiles.ai.ui.components.RenameDialog
import com.novafiles.ai.ui.components.SmartOrganizeDialog
import com.novafiles.ai.ui.screens.AiSettingsScreen
import com.novafiles.ai.ui.screens.CleanerScreen
import com.novafiles.ai.ui.screens.FilesScreen
import com.novafiles.ai.ui.screens.HomeScreen
import com.novafiles.ai.ui.screens.PermissionScreen
import com.novafiles.ai.ui.screens.SettingsScreen
import com.novafiles.ai.ui.theme.NovaFilesTheme
import com.novafiles.ai.ui.viewers.AudioPlayerSheet
import com.novafiles.ai.ui.viewers.ImageViewerScreen
import com.novafiles.ai.ui.viewers.PdfViewerScreen
import com.novafiles.ai.ui.viewers.TextViewerScreen
import com.novafiles.ai.ui.viewers.VideoPlayerScreen
import kotlinx.coroutines.launch
import java.io.File

private enum class AppTab { HOME, FILES, CLEANER, AI }

private sealed class ActiveViewer {
    data class ImageViewer(val initialIndex: Int) : ActiveViewer()
    data class VideoViewer(val initialIndex: Int) : ActiveViewer()
    data class PdfViewer(val item: FileItem) : ActiveViewer()
    data class TextViewer(val item: FileItem) : ActiveViewer()
}

class MainActivity : ComponentActivity() {

    private var hasPermissionState = mutableStateOf(false)

    private val legacyPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermissionState.value = checkStoragePermission()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hasPermissionState.value = checkStoragePermission()

        val settingsStore = SettingsStore(this)
        val keyStore = SecureKeyStore(this)
        val fileRepo = FileRepository(this)
        val cleanerEngine = CleanerEngine(this)
        val trashManager = TrashManager()

        setContent {
            val prefs by settingsStore.prefs.collectAsState(initial = AppPrefs())
            val hasPerm by hasPermissionState
            val lifecycleOwner = LocalLifecycleOwner.current

            DisposableEffect(lifecycleOwner) {
                val obs = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        hasPermissionState.value = checkStoragePermission()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(obs)
                onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
            }

            NovaFilesTheme(themeMode = prefs.themeMode, isRtl = prefs.isRtl) {
                val permStrings = remember(prefs.language) { AppStrings.forLanguage(prefs.language) }
                if (!hasPerm) {
                    PermissionScreen(
                        s = permStrings,
                        onGrantClick = { requestStoragePermission() }
                    )
                } else {
                    NovaFilesMainScaffold(
                        prefs = prefs,
                        settingsStore = settingsStore,
                        keyStore = keyStore,
                        fileRepo = fileRepo,
                        cleanerEngine = cleanerEngine,
                        trashManager = trashManager,
                        incomingIntent = intent
                    )
                }
            }
        }
    }

    private fun checkStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            }.onFailure {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            legacyPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }
}

@Composable
private fun NovaFilesMainScaffold(
    prefs: AppPrefs,
    settingsStore: SettingsStore,
    keyStore: SecureKeyStore,
    fileRepo: FileRepository,
    cleanerEngine: CleanerEngine,
    trashManager: TrashManager,
    incomingIntent: Intent?
) {
    val s = remember(prefs.language) { AppStrings.forLanguage(prefs.language) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val rootPath = remember { fileRepo.rootDir.absolutePath }

    var activeTab by remember { mutableStateOf(AppTab.HOME) }
    var settingsOpen by remember { mutableStateOf(false) }
    var currentDir by remember { mutableStateOf(rootPath) }
    var activeCategory by remember { mutableStateOf<FileCategory?>(null) }
    var inTrashMode by remember { mutableStateOf(false) }
    var inFavoritesMode by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var sortField by remember { mutableStateOf(SortField.NAME) }
    var sortOrder by remember { mutableStateOf(SortOrder.ASC) }

    var storageInfo by remember { mutableStateOf(cleanerEngine.getStorageInfo()) }
    var ramInfo by remember { mutableStateOf(cleanerEngine.getRamInfo()) }
    var recentFiles by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var dirItems by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var trashEntries by remember { mutableStateOf<List<TrashEntry>>(emptyList()) }

    var clipboardPaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var clipboardIsMove by remember { mutableStateOf(false) }

    var activeViewer by remember { mutableStateOf<ActiveViewer?>(null) }
    var audioSheetIndex by remember { mutableIntStateOf(-1) }
    var aiChatOpen by remember { mutableStateOf(false) }
    var aiInitialPrompt by remember { mutableStateOf<String?>(null) }
    var aiContextTitle by remember { mutableStateOf<String?>(null) }

    var renameTarget by remember { mutableStateOf<FileItem?>(null) }
    var aiRenameTargets by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var organizePlan by remember { mutableStateOf<List<OrganizeBucket>?>(null) }
    var deleteTargets by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var infoTarget by remember { mutableStateOf<FileItem?>(null) }
    var busyMessage by remember { mutableStateOf<String?>(null) }

    fun showMessage(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    fun runExclusive(initialLabel: String, block: suspend (update: (String) -> Unit) -> Unit) {
        if (busyMessage != null) return // Single-flight lock prevents duplicate re-runs!
        busyMessage = initialLabel
        scope.launch {
            try {
                block { msg -> busyMessage = msg }
            } finally {
                busyMessage = null
            }
        }
    }

    suspend fun refreshDashboard() {
        storageInfo = cleanerEngine.getStorageInfo()
        ramInfo = cleanerEngine.getRamInfo()
        recentFiles = fileRepo.listRecent(24)
        trashEntries = trashManager.listTrash()
    }

    suspend fun refreshFiles() {
        dirItems = when {
            inFavoritesMode -> prefs.favoritePaths
                .map { File(it) }
                .filter { it.exists() }
                .map { FileUtils.fromFile(it) }
                .let { FileUtils.sortFiles(it, sortField, sortOrder) }
            searchQuery.isNotBlank() -> fileRepo.searchFiles(searchQuery, rootPath, prefs.showHidden)
            activeCategory != null -> fileRepo.listByCategory(activeCategory!!, prefs.showHidden)
            else -> fileRepo.listDirectory(currentDir, prefs.showHidden, sortField, sortOrder)
        }
    }

    fun openFileItem(item: FileItem) {
        if (item.isDirectory) {
            activeCategory = null
            inTrashMode = false
            inFavoritesMode = false
            searchQuery = ""
            currentDir = item.path
            activeTab = AppTab.FILES
            return
        }
        when {
            item.category == FileCategory.IMAGES -> {
                val list = fileRepo.getSiblingMedia(item.path, FileCategory.IMAGES)
                MediaQueues.pendingImages = list
                val idx = list.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
                activeViewer = ActiveViewer.ImageViewer(idx)
            }
            item.category == FileCategory.VIDEOS -> {
                val list = fileRepo.getSiblingMedia(item.path, FileCategory.VIDEOS)
                MediaQueues.pendingVideos = list
                val idx = list.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
                activeViewer = ActiveViewer.VideoViewer(idx)
            }
            item.category == FileCategory.AUDIO -> {
                val list = fileRepo.getSiblingMedia(item.path, FileCategory.AUDIO)
                MediaQueues.pendingAudios = list
                audioSheetIndex = list.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
            }
            item.category == FileCategory.PDF -> activeViewer = ActiveViewer.PdfViewer(item)
            FileUtils.isEditableText(item.extension) -> activeViewer = ActiveViewer.TextViewer(item)
            item.extension == "zip" -> scope.launch {
                val dest = File(item.file.parentFile, item.name.removeSuffix(".zip"))
                ArchiveManager.extract(item.path, dest.absolutePath)
                    .onSuccess { showMessage("Extracted → ${dest.name}"); refreshFiles() }
                    .onFailure { showMessage(it.message ?: "Extract failed") }
            }
            else -> fileRepo.openExternal(item.path)
        }
    }

    LaunchedEffect(Unit) {
        refreshDashboard()
        refreshFiles()
        if (incomingIntent?.action == Intent.ACTION_VIEW) {
            val uri = incomingIntent.data
            val path = uri?.path
            if (uri?.scheme == "file" && !path.isNullOrBlank()) {
                val f = File(path)
                if (f.exists()) openFileItem(FileUtils.fromFile(f))
            }
        }
    }

    LaunchedEffect(currentDir, activeCategory, inFavoritesMode, prefs.favoritePaths, searchQuery, sortField, sortOrder, prefs.showHidden) {
        refreshFiles()
    }

    LaunchedEffect(inTrashMode) {
        if (inTrashMode) trashEntries = trashManager.listTrash()
    }

    BackHandler(enabled = activeViewer != null || settingsOpen || (activeTab == AppTab.FILES && (inTrashMode || inFavoritesMode || activeCategory != null || currentDir != rootPath))) {
        when {
            activeViewer != null -> activeViewer = null
            settingsOpen -> settingsOpen = false
            inTrashMode -> inTrashMode = false
            inFavoritesMode -> inFavoritesMode = false
            activeCategory != null -> activeCategory = null
            currentDir != rootPath -> File(currentDir).parent?.let { currentDir = it }
        }
    }

    when (val viewer = activeViewer) {
        is ActiveViewer.ImageViewer -> ImageViewerScreen(
            items = MediaQueues.pendingImages,
            initialIndex = viewer.initialIndex,
            s = s,
            onClose = { activeViewer = null },
            onShare = { fileRepo.shareFile(it.path) },
            onDelete = { deleteTargets = listOf(it); activeViewer = null },
            onAskAi = { title, prompt ->
                activeViewer = null; aiContextTitle = title; aiInitialPrompt = prompt; aiChatOpen = true
            }
        )
        is ActiveViewer.VideoViewer -> VideoPlayerScreen(
            queue = MediaQueues.pendingVideos,
            initialIndex = viewer.initialIndex,
            settingsStore = settingsStore,
            initialSubStyle = prefs.subStyle,
            isRtl = prefs.isRtl,
            autoResume = prefs.videoAutoResume,
            onClose = { activeViewer = null }
        )
        is ActiveViewer.PdfViewer -> PdfViewerScreen(
            item = viewer.item,
            s = s,
            defaultNightMode = prefs.pdfNightModeDefault,
            onClose = { activeViewer = null },
            onShare = { fileRepo.shareFile(it.path) },
            onAskAi = { title, prompt ->
                activeViewer = null; aiContextTitle = title; aiInitialPrompt = prompt; aiChatOpen = true
            }
        )
        is ActiveViewer.TextViewer -> TextViewerScreen(
            item = viewer.item,
            s = s,
            initialFontSizeSp = prefs.textFontSizeSp,
            onClose = { activeViewer = null },
            onAskAi = { title, prompt ->
                activeViewer = null; aiContextTitle = title; aiInitialPrompt = prompt; aiChatOpen = true
            },
            onMessage = ::showMessage
        )
        null -> Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!settingsOpen) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = activeTab == AppTab.HOME,
                            onClick = { activeTab = AppTab.HOME; scope.launch { refreshDashboard() } },
                            icon = { Icon(Icons.Rounded.Home, null) },
                            label = { Text(s.navHome) }
                        )
                        NavigationBarItem(
                            selected = activeTab == AppTab.FILES,
                            onClick = { activeTab = AppTab.FILES; scope.launch { refreshFiles() } },
                            icon = { Icon(Icons.Rounded.Folder, null) },
                            label = { Text(s.navFiles) }
                        )
                        NavigationBarItem(
                            selected = activeTab == AppTab.CLEANER,
                            onClick = {
                                activeTab = AppTab.CLEANER
                                storageInfo = cleanerEngine.getStorageInfo()
                                ramInfo = cleanerEngine.getRamInfo()
                            },
                            icon = { Icon(Icons.Rounded.CleaningServices, null) },
                            label = { Text(s.navBoost) }
                        )
                        NavigationBarItem(
                            selected = activeTab == AppTab.AI,
                            onClick = { activeTab = AppTab.AI },
                            icon = { Icon(Icons.Rounded.AutoAwesome, null) },
                            label = { Text(s.navAi) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val context = androidx.compose.ui.platform.LocalContext.current
                if (settingsOpen) {
                    SettingsScreen(
                        prefs = prefs,
                        s = s,
                        trashCount = trashEntries.size,
                        onBack = { settingsOpen = false },
                        onSelectLanguage = { scope.launch { settingsStore.setLanguage(it) } },
                        onSelectTheme = { scope.launch { settingsStore.setTheme(it) } },
                        onToggleGridDefault = { scope.launch { settingsStore.setGridMode(it) } },
                        onToggleHidden = { scope.launch { settingsStore.setShowHidden(it) } },
                        onToggleTrash = { scope.launch { settingsStore.setUseTrash(it) } },
                        onEmptyTrash = {
                            scope.launch {
                                trashManager.emptyTrash().onSuccess { freed ->
                                    trashEntries = emptyList()
                                    refreshDashboard()
                                    showMessage("${s.emptyTrash}: ${FileUtils.formatBytes(freed)}")
                                }
                            }
                        },
                        onClearCache = {
                            var freed = 0L
                            listOfNotNull(context.cacheDir, context.externalCacheDir).forEach { dir ->
                                dir.walkBottomUp().forEach { f ->
                                    if (f != dir && f.isFile) {
                                        val len = f.length()
                                        if (f.delete()) freed += len
                                    }
                                }
                            }
                            freed
                        },
                        onToggleVideoResume = { scope.launch { settingsStore.setVideoAutoResume(it) } },
                        onTogglePdfNight = { scope.launch { settingsStore.setPdfNightModeDefault(it) } },
                        onChangeTextFontSize = { scope.launch { settingsStore.setTextFontSize(it) } },
                        onOpenAiHub = { settingsOpen = false; activeTab = AppTab.AI },
                        onMessage = ::showMessage
                    )
                } else when (activeTab) {
                    AppTab.HOME -> HomeScreen(
                        s = s,
                        storage = storageInfo,
                        ram = ramInfo,
                        recentFiles = recentFiles,
                        trashCount = trashEntries.size,
                        favoriteCount = prefs.favoritePaths.size,
                        onBoost = {
                            val res = cleanerEngine.boostMemory()
                            ramInfo = cleanerEngine.getRamInfo()
                            storageInfo = cleanerEngine.getStorageInfo()
                            res
                        },
                        onOpenCategory = { cat ->
                            activeCategory = cat; inTrashMode = false; inFavoritesMode = false; searchQuery = ""; activeTab = AppTab.FILES
                        },
                        onOpenFavorites = {
                            inFavoritesMode = true; activeCategory = null; inTrashMode = false; searchQuery = ""; activeTab = AppTab.FILES
                        },
                        onOpenDownloads = {
                            activeCategory = null; inTrashMode = false; inFavoritesMode = false; searchQuery = ""
                            val dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                            currentDir = if (dl.exists()) dl.absolutePath else rootPath
                            activeTab = AppTab.FILES
                        },
                        onOpenTrash = {
                            inTrashMode = true; inFavoritesMode = false; activeCategory = null; activeTab = AppTab.FILES
                        },
                        onOpenCleaner = { activeTab = AppTab.CLEANER },
                        onOpenFile = ::openFileItem,
                        onOpenAiChat = { aiContextTitle = null; aiInitialPrompt = null; aiChatOpen = true },
                        onOpenSettings = { settingsOpen = true },
                        onMessage = ::showMessage
                    )

                    AppTab.FILES -> FilesScreen(
                        s = s,
                        rootPath = rootPath,
                        currentDir = currentDir,
                        items = dirItems,
                        trashEntries = trashEntries,
                        favoritePaths = prefs.favoritePaths,
                        activeCategory = activeCategory,
                        inTrashMode = inTrashMode,
                        inFavoritesMode = inFavoritesMode,
                        searchQuery = searchQuery,
                        gridMode = prefs.gridMode,
                        sortField = sortField,
                        sortOrder = sortOrder,
                        clipboardPaths = clipboardPaths,
                        clipboardIsMove = clipboardIsMove,
                        onNavigateDir = { currentDir = it; activeCategory = null; inFavoritesMode = false; searchQuery = "" },
                        onClearCategory = { activeCategory = null },
                        onExitTrash = { inTrashMode = false },
                        onExitFavorites = { inFavoritesMode = false },
                        onSearchChange = { searchQuery = it },
                        onToggleGrid = { scope.launch { settingsStore.setGridMode(!prefs.gridMode) } },
                        onChangeSort = { f, o -> sortField = f; sortOrder = o },
                        onOpenItem = ::openFileItem,
                        onToggleFavorite = { item ->
                            scope.launch {
                                settingsStore.toggleFavorite(item.path)
                                showMessage(if (item.path in prefs.favoritePaths) s.removeFavorite else s.addFavorite)
                            }
                        },
                        onRenameRequest = { renameTarget = it },
                        onAiRenameRequest = { targets -> if (targets.isNotEmpty()) aiRenameTargets = targets },
                        onSmartOrganizeRequest = { organizePlan = SmartOrganizer.buildPlan(dirItems) },
                        onDeleteRequest = { targets -> deleteTargets = targets },
                        onShare = { fileRepo.shareFile(it.path) },
                        onInfo = { infoTarget = it },
                        onOpenExternal = { fileRepo.openExternal(it.path) },
                        onArchiveAction = { item ->
                            scope.launch {
                                if (item.extension == "zip") {
                                    val dest = File(item.file.parentFile, item.name.removeSuffix(".zip"))
                                    ArchiveManager.extract(item.path, dest.absolutePath)
                                        .onSuccess { showMessage("Extracted") }
                                        .onFailure { showMessage(it.message ?: "Error") }
                                } else {
                                    val out = File(item.file.parentFile, "${item.file.nameWithoutExtension}.zip")
                                    ArchiveManager.compress(listOf(item.path), out.absolutePath)
                                        .onSuccess { showMessage("ZIP: ${out.name}") }
                                        .onFailure { showMessage(it.message ?: "Error") }
                                }
                                refreshFiles()
                            }
                        },
                        onBatchZip = { list ->
                            scope.launch {
                                val out = File(currentDir, "archive_${System.currentTimeMillis() % 10000}.zip")
                                ArchiveManager.compress(list.map { it.path }, out.absolutePath)
                                    .onSuccess { showMessage("Created ${out.name}"); refreshFiles() }
                                    .onFailure { showMessage(it.message ?: "ZIP failed") }
                            }
                        },
                        onCreateFolder = { name ->
                            scope.launch {
                                fileRepo.createFolder(currentDir, name)
                                    .onSuccess { refreshFiles() }
                                    .onFailure { showMessage(it.message ?: "Error") }
                            }
                        },
                        onCreateNote = { name ->
                            scope.launch {
                                fileRepo.createTextFile(currentDir, name)
                                    .onSuccess { file ->
                                        refreshFiles()
                                        activeViewer = ActiveViewer.TextViewer(FileUtils.fromFile(file))
                                    }
                                    .onFailure { showMessage(it.message ?: "Error") }
                            }
                        },
                        onCopyOrMoveSelection = { list, isMove ->
                            clipboardPaths = list.map { it.path }
                            clipboardIsMove = isMove
                            showMessage("${list.size} → ${s.pasteHere}")
                        },
                        onPasteHere = {
                            if (clipboardPaths.isNotEmpty()) {
                                val toProcess = clipboardPaths.toList()
                                val isMove = clipboardIsMove
                                val dest = currentDir
                                clipboardPaths = emptyList()
                                runExclusive(if (isMove) "Moving ${toProcess.size}…" else "Copying ${toProcess.size}…") { update ->
                                    var ok = 0
                                    var fail = 0
                                    toProcess.forEachIndexed { idx, p ->
                                        update("[${idx + 1}/${toProcess.size}] ${File(p).name}")
                                        val res = if (isMove) fileRepo.moveTo(p, dest) else fileRepo.copyTo(p, dest)
                                        if (res.isSuccess) ok++ else fail++
                                    }
                                    refreshFiles()
                                    refreshDashboard()
                                    showMessage(if (fail > 0) "Done: $ok ok, $fail failed" else "Done ($ok)")
                                }
                            }
                        },
                        onCancelClipboard = { clipboardPaths = emptyList() },
                        onRestoreTrash = { entry ->
                            scope.launch {
                                trashManager.restore(entry)
                                    .onSuccess { trashEntries = trashManager.listTrash(); refreshFiles(); showMessage("Restored") }
                                    .onFailure { showMessage(it.message ?: "Restore failed") }
                            }
                        },
                        onDeleteTrashForever = { entry ->
                            scope.launch {
                                trashManager.deleteForever(entry)
                                trashEntries = trashManager.listTrash()
                                refreshDashboard()
                            }
                        },
                        onEmptyTrash = {
                            scope.launch {
                                trashManager.emptyTrash().onSuccess { freed ->
                                    trashEntries = emptyList()
                                    refreshDashboard()
                                    showMessage("Trash emptied (${FileUtils.formatBytes(freed)})")
                                }
                            }
                        }
                    )

                    AppTab.CLEANER -> CleanerScreen(
                        s = s,
                        cleanerEngine = cleanerEngine,
                        ram = ramInfo,
                        onBoost = {
                            val res = cleanerEngine.boostMemory()
                            ramInfo = cleanerEngine.getRamInfo()
                            storageInfo = cleanerEngine.getStorageInfo()
                            res
                        },
                        onDeleteItems = { list ->
                            scope.launch {
                                list.forEach { fileRepo.deletePermanent(it.path) }
                                refreshDashboard()
                                refreshFiles()
                                showMessage("Removed ${list.size}")
                            }
                        },
                        onOpenItem = ::openFileItem,
                        onOpenSettings = { settingsOpen = true },
                        onMessage = ::showMessage
                    )

                    AppTab.AI -> AiSettingsScreen(
                        prefs = prefs,
                        s = s,
                        getApiKey = { keyStore.getKey(it) },
                        onSaveApiKey = { p, k -> keyStore.saveKey(p, k) },
                        onSaveAiConfig = { p, m, u -> scope.launch { settingsStore.setAiConfig(p, m, u) } },
                        onToggleFreeOnly = { scope.launch { settingsStore.setAiFreeOnly(it) } },
                        onOpenAiChat = { aiContextTitle = null; aiInitialPrompt = null; aiChatOpen = true },
                        onOpenSettings = { settingsOpen = true },
                        onMessage = ::showMessage
                    )
                }
            }
        }
    }

    if (audioSheetIndex >= 0) {
        AudioPlayerSheet(queue = MediaQueues.pendingAudios, initialIndex = audioSheetIndex, onDismiss = { audioSheetIndex = -1 })
    }

    if (aiChatOpen) {
        AiChatSheet(
            prefs = prefs,
            s = s,
            apiKey = keyStore.getKey(prefs.aiProvider),
            initialPrompt = aiInitialPrompt,
            contextTitle = aiContextTitle,
            onDismiss = { aiChatOpen = false; aiInitialPrompt = null; aiContextTitle = null }
        )
    }

    organizePlan?.let { buckets ->
        SmartOrganizeDialog(
            rootDirPath = currentDir,
            quickBuckets = buckets,
            prefs = prefs,
            apiKey = keyStore.getKey(prefs.aiProvider),
            s = s,
            onDismiss = { organizePlan = null },
            onApplyQuick = { chosen ->
                organizePlan = null
                runExclusive(s.aiOrganize) { update ->
                    val moved = SmartOrganizer.applyPlan(currentDir, chosen, fileRepo) { msg -> update(msg) }
                    refreshFiles()
                    refreshDashboard()
                    showMessage("${s.applyCount}: $moved ${s.itemsCount}")
                }
            },
            onApplySmart = { plan, includeDups, chosenMoves ->
                organizePlan = null
                runExclusive(s.aiOrganize) { update ->
                    val res = SmartOrganizer.executeSmartLibraryPlan(plan, includeDups, chosenMoves, fileRepo) { msg -> update(msg) }
                    refreshFiles()
                    refreshDashboard()
                    showMessage(
                        "Moved ${res.movedCount} • SRT ${res.pairedSrtCount} • Dedup ${res.dedupCount} (${FileUtils.formatBytes(res.freedBytes)}) • Empty ${res.emptyDirsRemoved}"
                    )
                }
            }
        )
    }

    busyMessage?.let { statusText ->
        AlertDialog(
            onDismissRequest = { /* Lock interaction until atomic file operation completes */ },
            title = { Text(if (s.isRtl) "جاري التنفيذ بأمان…" else "Working safely…") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                    Text(statusText)
                }
            },
            confirmButton = {}
        )
    }

    renameTarget?.let { target ->
        RenameDialog(
            item = target,
            s = s,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget = null
                scope.launch {
                    fileRepo.rename(target.path, newName)
                        .onSuccess { refreshFiles(); refreshDashboard(); showMessage(s.saved) }
                        .onFailure { showMessage(it.message ?: "Rename failed") }
                }
            },
            onRequestAiSuggest = { aiRenameTargets = listOf(target) }
        )
    }

    if (aiRenameTargets.isNotEmpty()) {
        AiRenameDialog(
            items = aiRenameTargets,
            prefs = prefs,
            s = s,
            apiKey = keyStore.getKey(prefs.aiProvider),
            onDismiss = { aiRenameTargets = emptyList() },
            onApply = { chosen: List<AiRenameSuggestion> ->
                aiRenameTargets = emptyList()
                scope.launch {
                    var okCount = 0
                    chosen.forEach { sug ->
                        if (fileRepo.rename(sug.originalPath, sug.suggestedName).isSuccess) okCount++
                    }
                    refreshFiles()
                    refreshDashboard()
                    showMessage("${s.aiRename}: $okCount")
                }
            }
        )
    }

    if (deleteTargets.isNotEmpty()) {
        val list = deleteTargets
        ConfirmDeleteDialog(
            count = list.size,
            useTrashDefault = prefs.useTrash,
            s = s,
            onDismiss = { deleteTargets = emptyList() },
            onConfirm = { permanent ->
                deleteTargets = emptyList()
                scope.launch {
                    list.forEach { item ->
                        if (permanent) fileRepo.deletePermanent(item.path)
                        else trashManager.moveToTrash(item.path)
                    }
                    refreshFiles()
                    refreshDashboard()
                    showMessage("${s.delete}: ${list.size}")
                }
            }
        )
    }

    infoTarget?.let { target ->
        FileInfoDialog(
            item = target,
            s = s,
            loadSha256 = { fileRepo.sha256Of(it) },
            onDismiss = { infoTarget = null }
        )
    }
}
