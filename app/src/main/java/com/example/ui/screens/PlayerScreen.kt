package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.local.SubtitleCueEntity
import com.example.data.local.UserPreferences
import com.example.data.local.VideoItemEntity
import com.example.domain.SourceLanguageOption
import com.example.domain.SubtitleColorPreset
import com.example.domain.SubtitleStyleConfig
import com.example.domain.SupportedLanguage
import com.example.domain.VoiceGender
import com.example.engine.DubEngineStatus
import com.example.engine.PipelineProgressState
import com.example.engine.PipelineStage
import com.example.ui.strings.AppCopy
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    video: VideoItemEntity?,
    cues: List<SubtitleCueEntity>,
    preferences: UserPreferences,
    pipelineState: PipelineProgressState,
    dubEngineStatus: DubEngineStatus,
    copy: AppCopy,
    isArabicUi: Boolean,
    onBack: () -> Unit,
    onStartPipeline: (video: VideoItemEntity, posMs: Long, durMs: Long) -> Unit,
    onStopPipeline: () -> Unit,
    onSaveProgress: (videoId: Long, posMs: Long, durMs: Long) -> Unit,
    onSpeakCue: (SubtitleCueEntity, UserPreferences) -> Unit,
    onStopDubbing: () -> Unit,
    onSetSourceLang: (SourceLanguageOption) -> Unit,
    onSetTargetLang: (SupportedLanguage) -> Unit,
    onSwapLanguages: () -> Unit,
    onSetOriginalVolume: (Float) -> Unit,
    onSetDubbingEnabled: (Boolean) -> Unit,
    onSetVoiceGender: (VoiceGender) -> Unit,
    onSetDubbingSpeed: (Float) -> Unit,
    onUpdateSubtitleStyle: (SubtitleStyleConfig) -> Unit,
    onBuildSrt: (List<SubtitleCueEntity>, Boolean) -> String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var isFullscreen by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = isFullscreen) {
        isFullscreen = false
    }

    val srtExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { destUri ->
        if (destUri != null) {
            runCatching {
                val srtText = onBuildSrt(cues, preferences.subtitleStyle.showOriginalText)
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    out.write(srtText.toByteArray(Charsets.UTF_8))
                }
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (isArabicUi) "تم تصدير ملف الترجمة SRT بنجاح" else "Exported SRT subtitles successfully"
                    )
                }
            }.onFailure { err ->
                scope.launch {
                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Export failed")
                }
            }
        }
    }

    if (video == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(copy.appTitle) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Loading video...")
            }
        }
        return
    }

    val exoPlayer = remember(video.id, video.uriString) {
        ExoPlayer.Builder(context).build().apply {
            val mediaItem = MediaItem.fromUri(Uri.parse(video.uriString))
            setMediaItem(mediaItem)
            prepare()
            if (video.lastPositionMs > 0L) {
                seekTo(video.lastPositionMs)
            }
            playWhenReady = true
        }
    }

    var currentPositionMs by remember { mutableLongStateOf(video.lastPositionMs) }
    var knownDurationMs by remember { mutableLongStateOf(video.durationMs) }
    var isPlaying by remember { mutableStateOf(true) }
    var lastSpokenCueId by remember { mutableLongStateOf(-1L) }

    LaunchedEffect(preferences.originalAudioVolume) {
        exoPlayer.volume = preferences.originalAudioVolume.coerceIn(0f, 1f)
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing) {
                    onStopDubbing()
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                    lastSpokenCueId = -1L
                    onStopDubbing()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            onSaveProgress(video.id, exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            onStopDubbing()
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // 60ms real-time playback synchronization loop for subtitles & dubbing
    LaunchedEffect(exoPlayer, cues, preferences.dubbingEnabled, preferences.voiceGender, preferences.dubbingSpeed) {
        while (true) {
            val pos = exoPlayer.currentPosition
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            currentPositionMs = pos
            if (dur > 0L) knownDurationMs = dur

            val activeCue = cues.firstOrNull { pos in it.startMs..it.endMs }
            if (activeCue != null && isPlaying && preferences.dubbingEnabled) {
                if (activeCue.id != lastSpokenCueId) {
                    lastSpokenCueId = activeCue.id
                    onSpeakCue(activeCue, preferences)
                }
            }
            delay(60L)
        }
    }

    val activeCue = remember(currentPositionMs, cues) {
        cues.firstOrNull { currentPositionMs in it.startMs..it.endMs }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (!isFullscreen) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Text(
                            text = video.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                onStopPipeline()
                                onBack()
                            },
                            modifier = Modifier.testTag("player_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showSubtitleSheet = true },
                            modifier = Modifier.testTag("subtitle_style_button")
                        ) {
                            Icon(Icons.Filled.Tune, contentDescription = copy.subtitleStyle)
                        }
                        IconButton(
                            onClick = {
                                val safeName = video.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24)
                                srtExportLauncher.launch("${safeName}_${preferences.targetLanguage.code}.srt")
                            },
                            enabled = cues.isNotEmpty(),
                            modifier = Modifier.testTag("export_srt_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = copy.exportSrt)
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Video Surface + Live Subtitle Overlay
            Box(
                modifier = if (isFullscreen) {
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(Color.Black)
                }
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = true
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) {
                            view.player = exoPlayer
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Fullscreen toggle chip
                IconButton(
                    onClick = { isFullscreen = !isFullscreen },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .testTag("fullscreen_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        contentDescription = "Fullscreen",
                        tint = Color.White
                    )
                }

                // Live Synchronized Subtitle Overlay
                if (activeCue != null) {
                    LiveSubtitleOverlay(
                        cue = activeCue,
                        style = preferences.subtitleStyle,
                        targetLanguage = preferences.targetLanguage,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                bottom = preferences.subtitleStyle.bottomPaddingDp.dp
                            )
                    )
                }
            }

            if (!isFullscreen) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Language & Pipeline Action Card
                        item {
                            TranslationControlCard(
                                video = video,
                                preferences = preferences,
                                pipelineState = pipelineState,
                                copy = copy,
                                onSetSourceLang = onSetSourceLang,
                                onSetTargetLang = onSetTargetLang,
                                onSwapLanguages = onSwapLanguages,
                                onStart = { onStartPipeline(video, currentPositionMs, knownDurationMs) },
                                onStop = onStopPipeline
                            )
                        }

                        // Audio & Dubbing Mixer Card
                        item {
                            AudioDubbingMixerCard(
                                preferences = preferences,
                                dubEngineStatus = dubEngineStatus,
                                copy = copy,
                                isArabicUi = isArabicUi,
                                onSetOriginalVolume = onSetOriginalVolume,
                                onSetDubbingEnabled = onSetDubbingEnabled,
                                onSetVoiceGender = onSetVoiceGender,
                                onSetDubbingSpeed = onSetDubbingSpeed
                            )
                        }

                        // Transcript Header
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = copy.transcriptTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                if (cues.isNotEmpty()) {
                                    Text(
                                        text = "${cues.size} ${copy.cuesUnit}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        if (cues.isEmpty()) {
                            item {
                                Card(
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.ClosedCaption,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = copy.noSubtitlesYet,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(cues, key = { it.id }) { cue ->
                                val isActive = activeCue?.id == cue.id
                                SubtitleCueRow(
                                    cue = cue,
                                    isActive = isActive,
                                    showOriginal = preferences.subtitleStyle.showOriginalText,
                                    onSeekToCue = {
                                        lastSpokenCueId = -1L
                                        exoPlayer.seekTo(cue.startMs)
                                        exoPlayer.play()
                                    }
                                )
                            }
                        }

                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }

    if (showSubtitleSheet) {
        ModalBottomSheet(onDismissRequest = { showSubtitleSheet = false }) {
            SubtitleStyleSheetContent(
                style = preferences.subtitleStyle,
                copy = copy,
                isArabicTarget = preferences.targetLanguage.isRtl,
                onUpdateStyle = onUpdateSubtitleStyle,
                onClose = { showSubtitleSheet = false }
            )
        }
    }
}

@Composable
private fun LiveSubtitleOverlay(
    cue: SubtitleCueEntity,
    style: SubtitleStyleConfig,
    targetLanguage: SupportedLanguage,
    modifier: Modifier = Modifier
) {
    val isRtlTarget = (SupportedLanguage.fromCode(cue.targetLang)?.isRtl) ?: targetLanguage.isRtl
    val isRtlSource = SupportedLanguage.fromCode(cue.detectedLang)?.isRtl ?: false
    val textColor = Color(style.colorPreset.colorArgb)

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.Black.copy(alpha = style.backgroundOpacity.coerceIn(0f, 1f)),
        modifier = modifier.fillMaxWidth(0.92f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (style.showOriginalText && cue.sourceText.isNotBlank() && cue.sourceText != cue.translatedText) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (isRtlSource) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                    Text(
                        text = cue.sourceText,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = (style.fontSizeSp * 0.74f).coerceAtLeast(11f).sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            CompositionLocalProvider(
                LocalLayoutDirection provides if (isRtlTarget) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                Text(
                    text = cue.translatedText,
                    color = textColor,
                    fontSize = style.fontSizeSp.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun TranslationControlCard(
    video: VideoItemEntity,
    preferences: UserPreferences,
    pipelineState: PipelineProgressState,
    copy: AppCopy,
    onSetSourceLang: (SourceLanguageOption) -> Unit,
    onSetTargetLang: (SupportedLanguage) -> Unit,
    onSwapLanguages: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = copy.sourceLanguage,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SourceLanguageOption.entries.forEach { opt ->
                    FilterChip(
                        selected = preferences.sourceLanguage == opt,
                        onClick = { onSetSourceLang(opt) },
                        label = {
                            Text(
                                text = if (preferences.uiArabicRtl) opt.arabicLabel else opt.englishLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag("source_lang_${opt.code}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = copy.targetLanguage,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(
                    onClick = onSwapLanguages,
                    enabled = preferences.sourceLanguage != SourceLanguageOption.AUTO,
                    modifier = Modifier.testTag("swap_languages_button")
                ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = "Swap")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SupportedLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = preferences.targetLanguage == lang,
                        onClick = { onSetTargetLang(lang) },
                        label = { Text(lang.nativeName) },
                        modifier = Modifier.testTag("target_lang_${lang.code}")
                    )
                }
            }

            if (pipelineState.isRunning) {
                Button(
                    onClick = onStop,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("stop_pipeline_button")
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(copy.stopProcessing)
                }
            } else {
                Button(
                    onClick = onStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("start_pipeline_button")
                ) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(copy.translateAndDub)
                }
            }

            AnimatedVisibility(visible = pipelineState.stage != PipelineStage.IDLE) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (pipelineState.isRunning) {
                        LinearProgressIndicator(
                            progress = { pipelineState.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = pipelineState.statusDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (pipelineState.stage == PipelineStage.ERROR) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.weight(1f)
                        )
                        val detected = pipelineState.detectedLanguage?.nativeName
                            ?: video.detectedSourceLang?.uppercase()
                        if (detected != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Text(
                                    text = detected,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioDubbingMixerCard(
    preferences: UserPreferences,
    dubEngineStatus: DubEngineStatus,
    copy: AppCopy,
    isArabicUi: Boolean,
    onSetOriginalVolume: (Float) -> Unit,
    onSetDubbingEnabled: (Boolean) -> Unit,
    onSetVoiceGender: (VoiceGender) -> Unit,
    onSetDubbingSpeed: (Float) -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(copy.audioMixer, style = MaterialTheme.typography.titleMedium)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(copy.enableDubbing, style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = preferences.dubbingEnabled,
                        onCheckedChange = onSetDubbingEnabled,
                        modifier = Modifier.testTag("dubbing_switch")
                    )
                }
            }

            // Original video volume slider + quick presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${copy.originalVolume}: ${(preferences.originalAudioVolume * 100).roundToInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { onSetOriginalVolume(0f) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp)
                    ) { Text(copy.mute, style = MaterialTheme.typography.labelSmall) }
                    OutlinedButton(
                        onClick = { onSetOriginalVolume(0.20f) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp)
                    ) { Text(copy.duck, style = MaterialTheme.typography.labelSmall) }
                    OutlinedButton(
                        onClick = { onSetOriginalVolume(1f) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp)
                    ) { Text(copy.full, style = MaterialTheme.typography.labelSmall) }
                }
            }

            Slider(
                value = preferences.originalAudioVolume,
                onValueChange = onSetOriginalVolume,
                valueRange = 0f..1f,
                modifier = Modifier.testTag("original_volume_slider")
            )

            AnimatedVisibility(visible = preferences.dubbingEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(copy.voiceGender, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VoiceGender.entries.forEach { gender ->
                                FilterChip(
                                    selected = preferences.voiceGender == gender,
                                    onClick = { onSetVoiceGender(gender) },
                                    label = { Text(if (isArabicUi) gender.arabicLabel else gender.englishLabel) },
                                    modifier = Modifier.testTag("voice_gender_${gender.key}")
                                )
                            }
                        }
                    }

                    Text(
                        text = String.format(Locale.US, "${copy.dubbingSpeed}: %.2fx", preferences.dubbingSpeed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = preferences.dubbingSpeed,
                        onValueChange = onSetDubbingSpeed,
                        valueRange = 0.8f..1.4f,
                        modifier = Modifier.testTag("dubbing_speed_slider")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
                            .padding(10.dp)
                    ) {
                        Icon(
                            Icons.Filled.RecordVoiceOver,
                            contentDescription = null,
                            tint = if (dubEngineStatus.isNeuralPiper) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = dubEngineStatus.engineName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (dubEngineStatus.note != null) {
                                Text(
                                    text = dubEngineStatus.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubtitleCueRow(
    cue: SubtitleCueEntity,
    isActive: Boolean,
    showOriginal: Boolean,
    onSeekToCue: () -> Unit
) {
    val isRtlTarget = SupportedLanguage.fromCode(cue.targetLang)?.isRtl == true
    val isRtlSource = SupportedLanguage.fromCode(cue.detectedLang)?.isRtl == true

    Card(
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSeekToCue)
            .testTag("cue_row_${cue.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${formatTimestamp(cue.startMs)} → ${formatTimestamp(cue.endMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = "Seek",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }

            if (showOriginal && cue.sourceText.isNotBlank() && cue.sourceText != cue.translatedText) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (isRtlSource) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                    Text(
                        text = cue.sourceText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            CompositionLocalProvider(
                LocalLayoutDirection provides if (isRtlTarget) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                Text(
                    text = cue.translatedText,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SubtitleStyleSheetContent(
    style: SubtitleStyleConfig,
    copy: AppCopy,
    isArabicTarget: Boolean,
    onUpdateStyle: (SubtitleStyleConfig) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(copy.subtitleStyle, style = MaterialTheme.typography.titleLarge)

        // Live preview box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0A1020))
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = style.backgroundOpacity)
            ) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (isArabicTarget) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                    Text(
                        text = if (isArabicTarget) "معاينة الترجمة العربية الفورية" else "Live Synchronized Subtitle Preview",
                        color = Color(style.colorPreset.colorArgb),
                        fontSize = style.fontSizeSp.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Text("${copy.fontSizeLabel}: ${style.fontSizeSp.roundToInt()} sp", style = MaterialTheme.typography.bodySmall)
        Slider(
            value = style.fontSizeSp,
            onValueChange = { onUpdateStyle(style.copy(fontSizeSp = it)) },
            valueRange = 13f..28f
        )

        Text("${copy.bgOpacityLabel}: ${(style.backgroundOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall)
        Slider(
            value = style.backgroundOpacity,
            onValueChange = { onUpdateStyle(style.copy(backgroundOpacity = it)) },
            valueRange = 0f..0.95f
        )

        Text("${copy.subtitlePositionLabel}: ${style.bottomPaddingDp.roundToInt()} dp", style = MaterialTheme.typography.bodySmall)
        Slider(
            value = style.bottomPaddingDp,
            onValueChange = { onUpdateStyle(style.copy(bottomPaddingDp = it)) },
            valueRange = 8f..64f
        )

        Text(copy.textColorLabel, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SubtitleColorPreset.entries.forEach { preset ->
                FilterChip(
                    selected = style.colorPreset == preset,
                    onClick = { onUpdateStyle(style.copy(colorPreset = preset)) },
                    label = { Text(preset.englishLabel) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(copy.showOriginalLabel, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(
                checked = style.showOriginalText,
                onCheckedChange = { onUpdateStyle(style.copy(showOriginalText = it)) }
            )
        }

        Button(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(copy.applyAndClose)
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

private fun formatTimestamp(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", min, sec)
}
