package com.example.ui.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.example.data.model.DevotionalVideo
import com.example.data.model.PlaybackQualityPreference
import com.example.data.remote.YouTubeFormatters
import com.example.ui.components.TvActionPillButton
import com.example.ui.components.TvVideoCard
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.SacredSaffron
import com.example.ui.theme.Sandstone
import com.example.ui.theme.SindoorTerracotta
import com.example.ui.theme.TempleBorderSubtle
import com.example.ui.theme.TempleGold
import com.example.ui.theme.TempleObsidian
import com.example.ui.theme.TempleSurface
import com.example.ui.theme.TempleSurfaceVariant
import com.example.ui.theme.WarmIvory
import com.example.ui.viewmodel.PlayerSession
import kotlinx.coroutines.delay

@Composable
fun TvPlayerOverlay(
    session: PlayerSession,
    isFavorite: Boolean,
    qualityPreference: PlaybackQualityPreference,
    autoplayNext: Boolean,
    onClose: () -> Unit,
    onPlayNext: () -> Unit,
    onPlayPrevious: () -> Unit,
    onSelectQueueVideo: (DevotionalVideo) -> Unit,
    onToggleFavorite: (DevotionalVideo) -> Unit,
    onCycleQuality: () -> Unit,
    onSaveProgress: (DevotionalVideo, Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentVideo = session.video

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isPlayerReady by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var currentSeconds by remember { mutableIntStateOf(session.startPositionSeconds) }
    var durationSeconds by remember { mutableIntStateOf(currentVideo.durationSeconds) }
    var embedErrorCode by remember { mutableStateOf<Int?>(null) }
    var retryCounter by remember { mutableIntStateOf(0) }

    var showHud by remember { mutableStateOf(true) }
    var showQueue by remember { mutableStateOf(false) }
    var lastInteractionMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var seekIndicatorText by remember { mutableStateOf<String?>(null) }
    var countdownSeconds by remember { mutableStateOf<Int?>(null) }

    val playPauseFocusRequester = remember { FocusRequester() }
    val rootFocusRequester = remember { FocusRequester() }

    val latestVideo by rememberUpdatedState(currentVideo)
    val latestOnSaveProgress by rememberUpdatedState(onSaveProgress)
    val latestOnPlayNext by rememberUpdatedState(onPlayNext)

    // Keep TV screen awake during playback
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            latestOnSaveProgress(latestVideo, currentSeconds, durationSeconds)
        }
    }

    // Reset player states whenever active video changes
    LaunchedEffect(currentVideo.videoId, retryCounter) {
        isPlayerReady = false
        isBuffering = true
        isPlaying = true
        embedErrorCode = null
        countdownSeconds = null
        currentSeconds = session.startPositionSeconds
        durationSeconds = currentVideo.durationSeconds
        showHud = true
        lastInteractionMillis = System.currentTimeMillis()
    }

    // Auto-hide HUD after 4.5s of inactivity while playing
    LaunchedEffect(showHud, isPlaying, showQueue, lastInteractionMillis, embedErrorCode) {
        if (showHud && isPlaying && !showQueue && embedErrorCode == null && countdownSeconds == null) {
            delay(4_500)
            showHud = false
        }
    }

    // Clear quick seek toast
    LaunchedEffect(seekIndicatorText) {
        if (seekIndicatorText != null) {
            delay(1_100)
            seekIndicatorText = null
        }
    }

    // Save progress periodically
    LaunchedEffect(currentVideo.videoId, isPlaying) {
        while (isPlaying) {
            delay(5_000)
            if (currentSeconds > 2) {
                latestOnSaveProgress(currentVideo, currentSeconds, durationSeconds)
            }
        }
    }

    // Autoplay next countdown when video ends
    LaunchedEffect(countdownSeconds) {
        val count = countdownSeconds ?: return@LaunchedEffect
        if (count <= 0) {
            countdownSeconds = null
            latestOnPlayNext()
        } else {
            delay(1_000)
            countdownSeconds = count - 1
        }
    }

    // Focus play/pause when HUD becomes visible
    LaunchedEffect(showHud) {
        if (showHud) {
            runCatching { playPauseFocusRequester.requestFocus() }
        } else {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    BackHandler {
        when {
            countdownSeconds != null -> countdownSeconds = null
            showQueue -> showQueue = false
            showHud && isPlaying -> showHud = false
            else -> {
                onSaveProgress(currentVideo, currentSeconds, durationSeconds)
                onClose()
            }
        }
    }

    fun wakeHud() {
        lastInteractionMillis = System.currentTimeMillis()
        showHud = true
    }

    fun togglePlayPause() {
        val wv = webViewRef ?: return
        if (isPlaying) {
            wv.evaluateJavascript("if(window.ibdPlayer) ibdPlayer.pauseVideo();", null)
        } else {
            wv.evaluateJavascript("if(window.ibdPlayer) ibdPlayer.playVideo();", null)
        }
        wakeHud()
    }

    fun seekRelative(deltaSeconds: Int) {
        val wv = webViewRef ?: return
        val target = (currentSeconds + deltaSeconds).coerceAtLeast(0)
        currentSeconds = target
        wv.evaluateJavascript("if(window.ibdPlayer) ibdPlayer.seekTo($target, true);", null)
        seekIndicatorText = if (deltaSeconds > 0) "+${deltaSeconds}s" else "${deltaSeconds}s"
        lastInteractionMillis = System.currentTimeMillis()
    }

    fun openInYouTubeApp() {
        val videoId = currentVideo.videoId
        val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$videoId"))
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$videoId"))
        runCatching { context.startActivity(appIntent) }
            .onFailure { runCatching { context.startActivity(webIntent) } }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TempleObsidian)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.key) {
                    Key.MediaPlayPause, Key.Spacebar -> {
                        togglePlayPause()
                        true
                    }
                    Key.MediaRewind -> {
                        seekRelative(-10)
                        true
                    }
                    Key.MediaFastForward -> {
                        seekRelative(10)
                        true
                    }
                    Key.MediaNext -> {
                        onPlayNext()
                        true
                    }
                    Key.MediaPrevious -> {
                        onPlayPrevious()
                        true
                    }
                    Key.DirectionCenter, Key.Enter -> {
                        if (!showHud) {
                            wakeHud()
                            true
                        } else {
                            lastInteractionMillis = System.currentTimeMillis()
                            false
                        }
                    }
                    Key.DirectionLeft -> {
                        if (!showHud && !currentVideo.isShort) {
                            seekRelative(-10)
                            true
                        } else {
                            lastInteractionMillis = System.currentTimeMillis()
                            false
                        }
                    }
                    Key.DirectionRight -> {
                        if (!showHud && !currentVideo.isShort) {
                            seekRelative(10)
                            true
                        } else {
                            lastInteractionMillis = System.currentTimeMillis()
                            false
                        }
                    }
                    Key.DirectionUp -> {
                        if (!showHud) {
                            if (currentVideo.isShort) onPlayPrevious() else wakeHud()
                            true
                        } else {
                            lastInteractionMillis = System.currentTimeMillis()
                            false
                        }
                    }
                    Key.DirectionDown -> {
                        if (!showHud) {
                            if (currentVideo.isShort) onPlayNext() else {
                                showQueue = true
                                wakeHud()
                            }
                            true
                        } else {
                            lastInteractionMillis = System.currentTimeMillis()
                            false
                        }
                    }
                    else -> false
                }
            }
            .testTag("tv_player_overlay")
    ) {
        // Ambient blurred sanctuary artwork behind 9:16 Shorts
        if (currentVideo.isShort) {
            AsyncImage(
                model = currentVideo.highResThumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.22f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TempleObsidian.copy(alpha = 0.65f))
            )
        }

        // Centered 9:16 frame for Shorts, or full 16:9 cinema for standard videos
        Box(
            modifier = if (currentVideo.isShort) {
                Modifier
                    .align(Alignment.Center)
                    .fillMaxHeight()
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(18.dp))
            } else {
                Modifier.fillMaxSize()
            }
        ) {
            YouTubeHdWebView(
                videoId = currentVideo.videoId,
                startSeconds = session.startPositionSeconds,
                qualityCode = qualityPreference.ytQualityCode,
                retryCounter = retryCounter,
                onWebViewCreated = { webViewRef = it },
                onReady = {
                    isPlayerReady = true
                    isBuffering = false
                },
                onStateChange = { stateCode ->
                    when (stateCode) {
                        1 -> { // PLAYING
                            isPlaying = true
                            isBuffering = false
                            embedErrorCode = null
                        }
                        2 -> { // PAUSED
                            isPlaying = false
                            isBuffering = false
                            showHud = true
                        }
                        3 -> { // BUFFERING
                            isBuffering = true
                        }
                        0 -> { // ENDED
                            isPlaying = false
                            isBuffering = false
                            latestOnSaveProgress(currentVideo, durationSeconds, durationSeconds)
                            if (currentVideo.isShort) {
                                // Loop or advance Short smoothly
                                if (autoplayNext && session.currentIndex + 1 < session.queue.size) {
                                    onPlayNext()
                                } else {
                                    webViewRef?.evaluateJavascript("if(window.ibdPlayer) ibdPlayer.playVideo();", null)
                                }
                            } else if (autoplayNext && session.currentIndex + 1 < session.queue.size) {
                                countdownSeconds = 5
                            } else {
                                showHud = true
                            }
                        }
                    }
                },
                onTimeUpdate = { current, total ->
                    if (current >= 0) currentSeconds = current
                    if (total > 0) durationSeconds = total
                },
                onError = { code ->
                    isBuffering = false
                    embedErrorCode = code
                    showHud = true
                }
            )
        }

        // Buffering spinner
        if (isBuffering && embedErrorCode == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(TempleObsidian.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = SacredSaffron, strokeWidth = 3.dp)
            }
        }

        // Quick Seek Indicator Toast (-10s / +10s)
        AnimatedVisibility(
            visible = seekIndicatorText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(TempleObsidian.copy(alpha = 0.85f))
                    .padding(horizontal = 24.dp, vertical = 14.dp)
            ) {
                Text(
                    text = seekIndicatorText.orEmpty(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TempleGold
                )
            }
        }

        // Embed Error Recovery Overlay
        if (embedErrorCode != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TempleObsidian.copy(alpha = 0.88f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(540.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(TempleSurface)
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Direct TV Embed Restricted (Code $embedErrorCode)",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TempleGold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Some videos require opening directly in the YouTube TV app. You can launch it immediately or skip to the next bhajan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Sandstone
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvActionPillButton(
                            label = "Open in YouTube",
                            icon = Icons.Filled.OpenInNew,
                            onClick = { openInYouTubeApp() },
                            isPrimary = true,
                            testTag = "player_open_youtube_btn"
                        )
                        TvActionPillButton(
                            label = "Retry",
                            icon = Icons.Filled.Refresh,
                            onClick = { retryCounter++ },
                            isPrimary = false,
                            testTag = "player_retry_btn"
                        )
                        if (session.currentIndex + 1 < session.queue.size) {
                            TvActionPillButton(
                                label = "Next Video",
                                icon = Icons.Filled.SkipNext,
                                onClick = onPlayNext,
                                isPrimary = false,
                                testTag = "player_error_next_btn"
                            )
                        }
                    }
                }
            }
        }

        // Autoplay Next Countdown Overlay
        if (countdownSeconds != null && session.currentIndex + 1 < session.queue.size) {
            val nextVideo = session.queue[session.currentIndex + 1]
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(32.dp)
                    .width(420.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(TempleSurface.copy(alpha = 0.96f))
                    .padding(20.dp)
            ) {
                Column {
                    Text(
                        text = "UP NEXT IN ${countdownSeconds}s",
                        style = MaterialTheme.typography.labelSmall,
                        color = TempleGold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = nextVideo.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmIvory,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvActionPillButton(
                            label = "Play Now",
                            icon = Icons.Filled.PlayArrow,
                            onClick = {
                                countdownSeconds = null
                                onPlayNext()
                            },
                            isPrimary = true,
                            testTag = "autoplay_now_btn"
                        )
                        TvActionPillButton(
                            label = "Cancel",
                            onClick = {
                                countdownSeconds = null
                                showHud = true
                            },
                            isPrimary = false,
                            testTag = "autoplay_cancel_btn"
                        )
                    }
                }
            }
        }

        // Custom D-Pad TV Player HUD
        AnimatedVisibility(
            visible = showHud && embedErrorCode == null && countdownSeconds == null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top & bottom cinema scrims
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(TempleObsidian.copy(alpha = 0.92f), Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, TempleObsidian.copy(alpha = 0.96f))
                            )
                        )
                )

                // Top Bar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        PlayerRoundButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            onClick = {
                                onSaveProgress(currentVideo, currentSeconds, durationSeconds)
                                onClose()
                            },
                            testTag = "player_back_btn"
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "INDIAN BHAKTI DHARA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TempleGold
                                )
                                if (currentVideo.isLive) {
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(SindoorTerracotta)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "LIVE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WarmIvory
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = currentVideo.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = WarmIvory,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvActionPillButton(
                            label = qualityPreference.label.substringBefore(" "),
                            icon = Icons.Filled.Hd,
                            onClick = {
                                onCycleQuality()
                                wakeHud()
                            },
                            isPrimary = false,
                            testTag = "player_quality_btn"
                        )
                        TvActionPillButton(
                            label = if (isFavorite) "Saved" else "Save",
                            icon = if (isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            onClick = {
                                onToggleFavorite(currentVideo)
                                wakeHud()
                            },
                            isPrimary = false,
                            testTag = "player_save_btn"
                        )
                        TvActionPillButton(
                            label = "YouTube",
                            icon = Icons.Filled.OpenInNew,
                            onClick = { openInYouTubeApp() },
                            isPrimary = false,
                            testTag = "player_yt_btn"
                        )
                    }
                }

                // Bottom Controls + Scrub Bar + Optional Queue
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Progress bar
                    if (!currentVideo.isLive) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val fraction = if (durationSeconds > 0) {
                                (currentSeconds.toFloat() / durationSeconds.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = SacredSaffron,
                                trackColor = WarmIvory.copy(alpha = 0.24f)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = YouTubeFormatters.formatDurationSeconds(currentSeconds).ifBlank { "0:00" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WarmIvory
                                )
                                val totalLabel = YouTubeFormatters.formatDurationSeconds(durationSeconds)
                                    .ifBlank { currentVideo.durationText }
                                Text(
                                    text = totalLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Sandstone
                                )
                            }
                        }
                    }

                    // Transport Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            PlayerRoundButton(
                                icon = Icons.Filled.SkipPrevious,
                                contentDescription = "Previous",
                                onClick = {
                                    onPlayPrevious()
                                    wakeHud()
                                },
                                enabled = session.currentIndex > 0,
                                testTag = "player_prev_btn"
                            )
                            if (!currentVideo.isLive) {
                                PlayerRoundButton(
                                    icon = Icons.Filled.Replay10,
                                    contentDescription = "Rewind 10 seconds",
                                    onClick = {
                                        seekRelative(-10)
                                        wakeHud()
                                    },
                                    testTag = "player_rew_btn"
                                )
                            }
                            PlayerRoundButton(
                                icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                onClick = { togglePlayPause() },
                                isPrimary = true,
                                modifier = Modifier.focusRequester(playPauseFocusRequester),
                                testTag = "player_play_pause_btn"
                            )
                            if (!currentVideo.isLive) {
                                PlayerRoundButton(
                                    icon = Icons.Filled.Forward10,
                                    contentDescription = "Forward 10 seconds",
                                    onClick = {
                                        seekRelative(10)
                                        wakeHud()
                                    },
                                    testTag = "player_ff_btn"
                                )
                            }
                            PlayerRoundButton(
                                icon = Icons.Filled.SkipNext,
                                contentDescription = "Next",
                                onClick = {
                                    onPlayNext()
                                    wakeHud()
                                },
                                enabled = session.currentIndex + 1 < session.queue.size,
                                testTag = "player_next_btn"
                            )
                        }

                        if (session.queue.size > 1) {
                            TvActionPillButton(
                                label = if (showQueue) "Hide Queue" else "Up Next (${session.queue.size})",
                                icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                                onClick = {
                                    showQueue = !showQueue
                                    wakeHud()
                                },
                                isPrimary = false,
                                testTag = "player_queue_toggle_btn"
                            )
                        }
                    }

                    // Expandable Up Next Queue Strip
                    AnimatedVisibility(visible = showQueue && session.queue.size > 1) {
                        LazyRow(
                            contentPadding = PaddingValues(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            itemsIndexed(
                                items = session.queue,
                                key = { idx, item -> "q_${idx}_${item.videoId}" }
                            ) { idx, item ->
                                TvVideoCard(
                                    video = item,
                                    onClick = {
                                        onSelectQueueVideo(item)
                                        showQueue = false
                                    },
                                    cardWidth = 210.dp,
                                    progressFraction = if (idx == session.currentIndex) 1f else null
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
private fun PlayerRoundButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false,
    enabled: Boolean = true,
    testTag: String = "player_btn"
) {
    Surface(
        onClick = { if (enabled) onClick() },
        modifier = modifier
            .size(if (isPrimary) 56.dp else 48.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .testTag(testTag),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isPrimary) SacredSaffron else TempleSurfaceVariant.copy(alpha = 0.9f),
            focusedContainerColor = if (isPrimary) TempleGold else SacredSaffron,
            contentColor = if (isPrimary) TempleObsidian else WarmIvory,
            focusedContentColor = TempleObsidian
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, if (isPrimary) Color.Transparent else TempleBorderSubtle),
                shape = CircleShape
            ),
            focusedBorder = Border(
                border = BorderStroke(2.5.dp, WarmIvory),
                shape = CircleShape
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(
                elevationColor = SacredSaffron.copy(alpha = 0.55f),
                elevation = 14.dp
            )
        )
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(if (isPrimary) 30.dp else 24.dp)
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YouTubeHdWebView(
    videoId: String,
    startSeconds: Int,
    qualityCode: String,
    retryCounter: Int,
    onWebViewCreated: (WebView) -> Unit,
    onReady: () -> Unit,
    onStateChange: (Int) -> Unit,
    onTimeUpdate: (Int, Int) -> Unit,
    onError: (Int) -> Unit
) {
    val latestOnReady by rememberUpdatedState(onReady)
    val latestOnStateChange by rememberUpdatedState(onStateChange)
    val latestOnTimeUpdate by rememberUpdatedState(onTimeUpdate)
    val latestOnError by rememberUpdatedState(onError)

    val htmlPayload = remember(videoId, startSeconds, qualityCode, retryCounter) {
        buildYouTubeIFrameHtml(
            videoId = videoId,
            startSeconds = startSeconds,
            qualityCode = qualityCode
        )
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(AndroidColor.BLACK)
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                isFocusable = false
                isFocusableInTouchMode = false

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    cacheMode = WebSettings.LOAD_DEFAULT
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    userAgentString =
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
                }

                webChromeClient = WebChromeClient()
                webViewClient = WebViewClient()

                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onPlayerReady() {
                            post { latestOnReady() }
                        }

                        @JavascriptInterface
                        fun onPlayerState(state: Int) {
                            post { latestOnStateChange(state) }
                        }

                        @JavascriptInterface
                        fun onTimeProgress(currentSec: Int, durationSec: Int) {
                            post { latestOnTimeUpdate(currentSec, durationSec) }
                        }

                        @JavascriptInterface
                        fun onPlayerError(code: Int) {
                            post { latestOnError(code) }
                        }
                    },
                    "IbdBridge"
                )

                onWebViewCreated(this)
                tag = "$videoId:$retryCounter"
                loadDataWithBaseURL(
                    "https://www.youtube.com",
                    htmlPayload,
                    "text/html",
                    "UTF-8",
                    "https://www.youtube.com"
                )
            }
        },
        update = { webView ->
            val key = "$videoId:$retryCounter"
            if (webView.tag != key) {
                webView.tag = key
                webView.loadDataWithBaseURL(
                    "https://www.youtube.com",
                    htmlPayload,
                    "text/html",
                    "UTF-8",
                    "https://www.youtube.com"
                )
            }
        },
        onRelease = { webView ->
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        },
        modifier = Modifier.fillMaxSize()
    )
}

private fun buildYouTubeIFrameHtml(
    videoId: String,
    startSeconds: Int,
    qualityCode: String
): String {
    val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "")
    val safeQuality = when (qualityCode) {
        "hd1080", "hd720", "default" -> qualityCode
        else -> "hd1080"
    }
    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
          <style>
            html, body {
              margin: 0;
              padding: 0;
              width: 100%;
              height: 100%;
              background: #000000;
              overflow: hidden;
            }
            #player {
              position: fixed;
              inset: 0;
              width: 100%;
              height: 100%;
            }
          </style>
        </head>
        <body>
          <div id="player"></div>
          <script src="https://www.youtube.com/iframe_api"></script>
          <script>
            var ibdPlayer;
            var progressTimer;
            function onYouTubeIframeAPIReady() {
              ibdPlayer = new YT.Player('player', {
                width: '100%',
                height: '100%',
                videoId: '$safeId',
                playerVars: {
                  autoplay: 1,
                  controls: 0,
                  disablekb: 1,
                  fs: 0,
                  modestbranding: 1,
                  rel: 0,
                  iv_load_policy: 3,
                  playsinline: 1,
                  start: $startSeconds,
                  vq: '$safeQuality',
                  origin: 'https://www.youtube.com'
                },
                events: {
                  onReady: function(event) {
                    try {
                      if ('$safeQuality' !== 'default') {
                        event.target.setPlaybackQuality('$safeQuality');
                      }
                      event.target.playVideo();
                    } catch (e) {}
                    if (window.IbdBridge) IbdBridge.onPlayerReady();
                    if (progressTimer) clearInterval(progressTimer);
                    progressTimer = setInterval(function() {
                      if (ibdPlayer && typeof ibdPlayer.getCurrentTime === 'function') {
                        var cur = Math.floor(ibdPlayer.getCurrentTime() || 0);
                        var dur = Math.floor(ibdPlayer.getDuration() || 0);
                        if (window.IbdBridge) IbdBridge.onTimeProgress(cur, dur);
                      }
                    }, 1000);
                  },
                  onStateChange: function(event) {
                    if (event.data === 1 && '$safeQuality' !== 'default') {
                      try { event.target.setPlaybackQuality('$safeQuality'); } catch (e) {}
                    }
                    if (window.IbdBridge) IbdBridge.onPlayerState(event.data);
                  },
                  onError: function(event) {
                    if (window.IbdBridge) IbdBridge.onPlayerError(event.data || 150);
                  }
                }
              });
            }
          </script>
        </body>
        </html>
    """.trimIndent()
}
