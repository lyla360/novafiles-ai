package com.novafiles.ai.ui.viewers

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.util.TypedValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.novafiles.ai.data.FileItem
import com.novafiles.ai.data.MediaMetaUtils
import com.novafiles.ai.data.SettingsStore
import com.novafiles.ai.data.SubtitleBgStyle
import com.novafiles.ai.data.SubtitleStylePrefs
import com.novafiles.ai.ui.theme.NovaCyan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    queue: List<FileItem>,
    initialIndex: Int,
    settingsStore: SettingsStore,
    initialSubStyle: SubtitleStylePrefs,
    isRtl: Boolean,
    autoResume: Boolean = true,
    onClose: () -> Unit
) {
    if (queue.isEmpty()) {
        onClose()
        return
    }
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var currentIndex by remember { mutableIntStateOf(initialIndex.coerceIn(0, queue.lastIndex)) }
    val currentItem = queue[currentIndex]

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply { playWhenReady = true }
    }

    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(1L) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    var speedMenuOpen by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }

    // Subtitle state (supports same dir + linked ../SRT/ + live styling + timing sync)
    var subStyle by remember(initialSubStyle) { mutableStateOf(initialSubStyle) }
    var subSheetOpen by remember { mutableStateOf(false) }
    var syncOffsetMs by remember(currentItem.path) { mutableLongStateOf(0L) }
    val availableSubtitles = remember(currentItem.path) {
        MediaMetaUtils.findSidecarSubtitles(File(currentItem.path))
    }
    var activeSubFile by remember(currentItem.path) {
        mutableStateOf(MediaMetaUtils.findBestSubtitleForPlayback(File(currentItem.path)))
    }
    var customSubtitleUri by remember(currentItem.path) { mutableStateOf<Uri?>(null) }

    var hudBadge by remember { mutableStateOf<Pair<String, Float?>?>(null) }
    var brightnessLevel by remember {
        mutableFloatStateOf(
            (activity?.window?.attributes?.screenBrightness ?: 0.5f).takeIf { it in 0.05f..1f } ?: 0.5f
        )
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            customSubtitleUri = uri
            activeSubFile = null
        }
    }

    suspend fun resolveSubtitleUri(): Uri? = withContext(Dispatchers.IO) {
        if (!subStyle.enabled) return@withContext null
        val baseUri = customSubtitleUri ?: activeSubFile?.let { Uri.fromFile(it) } ?: return@withContext null
        if (syncOffsetMs == 0L) return@withContext baseUri
        runCatching {
            val rawText = if (customSubtitleUri != null) {
                context.contentResolver.openInputStream(customSubtitleUri!!)?.bufferedReader()?.use { it.readText() }
            } else {
                activeSubFile?.readText(Charsets.UTF_8)
            } ?: return@withContext baseUri
            val shifted = MediaMetaUtils.shiftSrtTimestamps(rawText, syncOffsetMs)
            val tmpFile = File(context.cacheDir, "shifted_active_sub.srt")
            tmpFile.writeText(shifted, Charsets.UTF_8)
            Uri.fromFile(tmpFile)
        }.getOrDefault(baseUri)
    }

    suspend fun loadMedia(resumePos: Long? = null) {
        val file = File(currentItem.path)
        val subUri = resolveSubtitleUri()
        val builder = MediaItem.Builder().setUri(Uri.fromFile(file))
        if (subUri != null) {
            val sub = MediaItem.SubtitleConfiguration.Builder(subUri)
                .setMimeType(MimeTypes.APPLICATION_SUBRIP)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(sub))
        }
        exoPlayer.setMediaItem(builder.build())
        exoPlayer.prepare()
        val seekTarget = resumePos ?: if (autoResume) settingsStore.getVideoPosition(currentItem.path) else 0L
        if (seekTarget > 3_000L) exoPlayer.seekTo(seekTarget)
        exoPlayer.setPlaybackSpeed(speed)
        exoPlayer.play()
    }

    LaunchedEffect(currentItem.path) { loadMedia() }
    LaunchedEffect(customSubtitleUri, activeSubFile, syncOffsetMs, subStyle.enabled) {
        if (exoPlayer.mediaItemCount > 0) {
            loadMedia(exoPlayer.currentPosition)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, isLocked, subSheetOpen) {
        if (controlsVisible && isPlaying && !isLocked && !speedMenuOpen && !subSheetOpen) {
            delay(4000)
            controlsVisible = false
        }
    }

    DisposableEffect(exoPlayer, currentIndex) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    settingsStore.saveVideoPositionSync(currentItem.path, 0L)
                    if (currentIndex < queue.lastIndex) currentIndex++
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    LaunchedEffect(exoPlayer, currentItem.path) {
        var tick = 0
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.takeIf { it > 0L } ?: 1L
            tick++
            if (tick % 10 == 0 && positionMs > 3_000L) {
                settingsStore.saveVideoPositionSync(currentItem.path, positionMs)
            }
            delay(500)
        }
    }

    DisposableEffect(lifecycleOwner, currentItem.path) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                settingsStore.saveVideoPositionSync(currentItem.path, exoPlayer.currentPosition)
                if (activity?.isInPictureInPictureMode != true) exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            settingsStore.saveVideoPositionSync(currentItem.path, exoPlayer.currentPosition)
            lifecycleOwner.lifecycle.removeObserver(observer)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            exoPlayer.release()
        }
    }

    LaunchedEffect(hudBadge) {
        if (hudBadge != null) {
            delay(900)
            hudBadge = null
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        this.resizeMode = resizeMode
                        applySubtitleStyle(this, subStyle)
                    }
                },
                update = { view ->
                    view.resizeMode = resizeMode
                    applySubtitleStyle(view, subStyle)
                },
                modifier = Modifier.fillMaxSize()
            )

            // Gesture layer (left: brightness / -10s | right: volume / +10s)
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .pointerInput(isLocked) {
                            detectTapGestures(
                                onTap = { controlsVisible = !controlsVisible },
                                onDoubleTap = {
                                    if (!isLocked) {
                                        exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                        hudBadge = "-10s" to null
                                    }
                                }
                            )
                        }
                        .pointerInput(isLocked) {
                            if (!isLocked) {
                                detectVerticalDragGestures { _, dragAmount ->
                                    val delta = -dragAmount / 500f
                                    brightnessLevel = (brightnessLevel + delta).coerceIn(0.05f, 1f)
                                    activity?.window?.attributes = activity?.window?.attributes?.apply {
                                        screenBrightness = brightnessLevel
                                    }
                                    hudBadge = "B" to brightnessLevel
                                }
                            }
                        }
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .pointerInput(isLocked) {
                            detectTapGestures(
                                onTap = { controlsVisible = !controlsVisible },
                                onDoubleTap = {
                                    if (!isLocked) {
                                        val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs)
                                        exoPlayer.seekTo(target)
                                        hudBadge = "+10s" to null
                                    }
                                }
                            )
                        }
                        .pointerInput(isLocked) {
                            if (!isLocked) {
                                detectVerticalDragGestures { _, dragAmount ->
                                    val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    val step = if (dragAmount < -18f) 1 else if (dragAmount > 18f) -1 else 0
                                    if (step != 0) {
                                        val nextVol = (currentVol + step).coerceIn(0, maxVolume)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                        hudBadge = "V" to (nextVol.toFloat() / maxVolume.toFloat())
                                    }
                                }
                            }
                        }
                )
            }

            hudBadge?.let { (label, frac) ->
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (label) {
                            "B" -> Icon(Icons.Rounded.Brightness6, null, tint = NovaCyan)
                            "V" -> Icon(Icons.Rounded.VolumeUp, null, tint = NovaCyan)
                        }
                        Text(
                            text = if (frac != null) "${(frac * 100).toInt()}%" else label,
                            color = NovaCyan,
                            style = MaterialTheme.typography.headlineMedium
                        )
                    }
                }
            }

            if (isLocked && controlsVisible) {
                IconButton(
                    onClick = { isLocked = false },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 20.dp)
                        .size(48.dp)
                        .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                ) {
                    Icon(Icons.Rounded.Lock, null, tint = NovaCyan)
                }
            }

            AnimatedVisibility(
                visible = controlsVisible && !isLocked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.8f), Color.Transparent)))
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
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
                            "${currentIndex + 1} / ${queue.size}" +
                                (if (activeSubFile != null || customSubtitleUri != null) " • SRT" else ""),
                            color = Color.White.copy(alpha = 0.78f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    IconButton(onClick = { subSheetOpen = true }) {
                        Icon(
                            Icons.Rounded.ClosedCaption,
                            null,
                            tint = if (subStyle.enabled && (activeSubFile != null || customSubtitleUri != null)) NovaCyan else Color.White
                        )
                    }
                    IconButton(onClick = {
                        resizeMode = when (resizeMode) {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                        hudBadge = when (resizeMode) {
                            AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Fill"
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Zoom"
                            else -> "Fit"
                        } to null
                    }) {
                        Icon(Icons.Rounded.AspectRatio, null, tint = Color.White)
                    }
                    IconButton(onClick = {
                        val isLand = activity?.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        activity?.requestedOrientation = if (isLand) {
                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        }
                    }) {
                        Icon(Icons.Rounded.ScreenRotation, null, tint = Color.White)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        IconButton(onClick = {
                            runCatching {
                                val params = PictureInPictureParams.Builder()
                                    .setAspectRatio(Rational(16, 9))
                                    .build()
                                activity?.enterPictureInPictureMode(params)
                            }
                        }) {
                            Icon(Icons.Rounded.PictureInPictureAlt, null, tint = Color.White)
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = controlsVisible && !isLocked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))))
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatDuration(positionMs), color = Color.White, style = MaterialTheme.typography.bodySmall)
                        Slider(
                            value = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                            onValueChange = { frac ->
                                val newPos = (frac * durationMs).toLong()
                                positionMs = newPos
                                exoPlayer.seekTo(newPos)
                            },
                            colors = SliderDefaults.colors(thumbColor = NovaCyan, activeTrackColor = NovaCyan),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                        )
                        Text(formatDuration(durationMs), color = Color.White, style = MaterialTheme.typography.bodySmall)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { isLocked = true }) {
                            Icon(Icons.Rounded.LockOpen, null, tint = Color.White)
                        }
                        IconButton(
                            onClick = { if (currentIndex > 0) currentIndex-- },
                            enabled = currentIndex > 0
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, null, tint = if (currentIndex > 0) Color.White else Color.Gray, modifier = Modifier.size(30.dp))
                        }
                        IconButton(onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) }) {
                            Icon(Icons.Rounded.Replay10, null, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                        IconButton(
                            onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                            modifier = Modifier
                                .size(54.dp)
                                .background(NovaCyan, RoundedCornerShape(27.dp))
                        ) {
                            Icon(
                                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                null,
                                tint = Color(0xFF042F3B),
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        IconButton(onClick = { exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs)) }) {
                            Icon(Icons.Rounded.Forward10, null, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                        IconButton(
                            onClick = { if (currentIndex < queue.lastIndex) currentIndex++ },
                            enabled = currentIndex < queue.lastIndex
                        ) {
                            Icon(Icons.Rounded.SkipNext, null, tint = if (currentIndex < queue.lastIndex) Color.White else Color.Gray, modifier = Modifier.size(30.dp))
                        }
                        Box {
                            Surface(
                                onClick = { speedMenuOpen = true },
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    "${speed}x",
                                    color = NovaCyan,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                            DropdownMenu(expanded = speedMenuOpen, onDismissRequest = { speedMenuOpen = false }) {
                                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { spd ->
                                    DropdownMenuItem(
                                        text = { Text("${spd}x") },
                                        onClick = {
                                            speed = spd
                                            exoPlayer.setPlaybackSpeed(spd)
                                            speedMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(2.dp))
                    }
                }
            }
        }
    }

    if (subSheetOpen) {
        SubtitleSettingsSheet(
            isRtl = isRtl,
            style = subStyle,
            syncOffsetMs = syncOffsetMs,
            availableSubtitles = availableSubtitles,
            activeSubtitleFile = activeSubFile,
            onStyleChange = { updated ->
                subStyle = updated
                scope.launch { settingsStore.saveSubtitleStyle(updated) }
            },
            onSyncOffsetChange = { syncOffsetMs = it },
            onSelectSubtitle = { chosen ->
                customSubtitleUri = null
                activeSubFile = chosen
            },
            onPickExternalSubtitle = {
                subSheetOpen = false
                subtitlePicker.launch(arrayOf("application/x-subrip", "text/*", "*/*"))
            },
            onDismiss = { subSheetOpen = false }
        )
    }
}

@OptIn(UnstableApi::class)
private fun applySubtitleStyle(view: PlayerView, style: SubtitleStylePrefs) {
    val subView = view.subtitleView ?: return
    subView.setApplyEmbeddedStyles(false)
    subView.setApplyEmbeddedFontSizes(false)
    subView.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, style.sizeSp)
    subView.setBottomPaddingFraction(style.bottomFraction)
    val fg = style.colorHex.toInt()
    val typeface = if (style.isBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    val captionStyle = when (style.bgStyle) {
        SubtitleBgStyle.OUTLINE -> CaptionStyleCompat(
            fg, AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT,
            CaptionStyleCompat.EDGE_TYPE_OUTLINE, AndroidColor.BLACK, typeface
        )
        SubtitleBgStyle.SEMI_DARK -> CaptionStyleCompat(
            fg, AndroidColor.argb(150, 0, 0, 0), AndroidColor.TRANSPARENT,
            CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW, AndroidColor.BLACK, typeface
        )
        SubtitleBgStyle.SOLID_BLACK -> CaptionStyleCompat(
            fg, AndroidColor.BLACK, AndroidColor.TRANSPARENT,
            CaptionStyleCompat.EDGE_TYPE_NONE, AndroidColor.BLACK, typeface
        )
        SubtitleBgStyle.SHADOW -> CaptionStyleCompat(
            fg, AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT,
            CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW, AndroidColor.BLACK, typeface
        )
        SubtitleBgStyle.NONE -> CaptionStyleCompat(
            fg, AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT,
            CaptionStyleCompat.EDGE_TYPE_NONE, AndroidColor.TRANSPARENT, typeface
        )
    }
    subView.setStyle(captionStyle)
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}
