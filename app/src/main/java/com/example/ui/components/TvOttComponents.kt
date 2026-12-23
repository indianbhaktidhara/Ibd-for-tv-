package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.example.data.model.DevotionalPlaylist
import com.example.data.model.DevotionalVideo
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.SacredSaffron
import com.example.ui.theme.Sandstone
import com.example.ui.theme.SindoorTerracotta
import com.example.ui.theme.TempleBorderSubtle
import com.example.ui.theme.TempleGold
import com.example.ui.theme.TempleObsidian
import com.example.ui.theme.TempleSurface
import com.example.ui.theme.TempleSurfaceVariant
import com.example.ui.theme.WarmIvory

/**
 * Official Android TV pivot BringIntoViewSpec so D-pad focused cards
 * glide into the visual sweet spot of LazyRow / LazyColumn without edge clipping.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PositionFocusedItemInLazyLayout(
    parentFraction: Float = 0.22f,
    childFraction: Float = 0f,
    content: @Composable () -> Unit
) {
    val bringIntoViewSpec = remember(parentFraction, childFraction) {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(
                offset: Float,
                size: Float,
                containerSize: Float
            ): Float {
                val initialTarget = parentFraction * containerSize - (childFraction * size)
                val target = if (size <= containerSize && (containerSize - initialTarget) < size) {
                    containerSize - size
                } else {
                    initialTarget
                }
                return offset - target
            }
        }
    }
    CompositionLocalProvider(
        LocalBringIntoViewSpec provides bringIntoViewSpec,
        content = content
    )
}

@Composable
fun TvSectionHeader(
    title: String,
    subtitle: String? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            Brush.verticalGradient(listOf(TempleGold, SacredSaffron))
                        )
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = WarmIvory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Sandstone,
                    modifier = Modifier.padding(start = 16.dp, top = 2.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailingAction != null) {
            Spacer(modifier = Modifier.width(16.dp))
            trailingAction()
        }
    }
}

@Composable
fun TvVideoCard(
    video: DevotionalVideo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 272.dp,
    progressFraction: Float? = null,
    isFavorite: Boolean = false
) {
    var isFocused by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .width(cardWidth)
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Surface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .testTag("video_card_${video.videoId}"),
            shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(14.dp)),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = TempleSurface,
                focusedContainerColor = TempleSurfaceVariant
            ),
            border = ClickableSurfaceDefaults.border(
                border = Border(
                    border = BorderStroke(1.dp, TempleBorderSubtle.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(14.dp)
                ),
                focusedBorder = Border(
                    border = BorderStroke(2.5.dp, TempleGold),
                    shape = RoundedCornerShape(14.dp)
                )
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
            glow = ClickableSurfaceDefaults.glow(
                focusedGlow = Glow(
                    elevationColor = SacredSaffron.copy(alpha = 0.45f),
                    elevation = 14.dp
                )
            )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Subtle bottom gradient for badge legibility
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.55f to Color.Transparent,
                                1f to TempleObsidian.copy(alpha = 0.85f)
                            )
                        )
                )

                // Top-left favorite indicator if saved
                if (isFavorite) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(CircleShape)
                            .background(TempleObsidian.copy(alpha = 0.72f))
                            .padding(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bookmark,
                            contentDescription = "Saved",
                            tint = TempleGold,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                // Bottom-right duration or LIVE badge
                if (video.isLive || video.durationText.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 10.dp, bottom = if (progressFraction != null) 12.dp else 10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (video.isLive) SindoorTerracotta else TempleObsidian.copy(alpha = 0.86f)
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (video.isLive) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(LiveEmerald)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text(
                                text = if (video.isLive) "LIVE" else video.durationText,
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmIvory,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Focus play affordance
                if (isFocused) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(SacredSaffron.copy(alpha = 0.92f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play ${video.title}",
                            tint = TempleObsidian,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                if (progressFraction != null && progressFraction > 0.02f) {
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(4.dp),
                        color = SacredSaffron,
                        trackColor = WarmIvory.copy(alpha = 0.25f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = video.title,
            style = MaterialTheme.typography.titleSmall,
            color = if (isFocused) TempleGold else WarmIvory,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )

        val meta = listOf(video.viewCountText, video.publishedText)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
        if (meta.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = if (isFocused) Sandstone else MutedAsh,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

@Composable
fun TvShortCard(
    shortVideo: DevotionalVideo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 158.dp
) {
    var isFocused by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .width(cardWidth)
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Surface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(9f / 16f)
                .testTag("short_card_${shortVideo.videoId}"),
            shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(16.dp)),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = TempleSurface,
                focusedContainerColor = TempleSurfaceVariant
            ),
            border = ClickableSurfaceDefaults.border(
                border = Border(
                    border = BorderStroke(1.dp, TempleBorderSubtle.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(16.dp)
                ),
                focusedBorder = Border(
                    border = BorderStroke(2.5.dp, TempleGold),
                    shape = RoundedCornerShape(16.dp)
                )
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
            glow = ClickableSurfaceDefaults.glow(
                focusedGlow = Glow(
                    elevationColor = SacredSaffron.copy(alpha = 0.48f),
                    elevation = 16.dp
                )
            )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = shortVideo.thumbnailUrl,
                    contentDescription = shortVideo.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.45f to Color.Transparent,
                                1f to TempleObsidian.copy(alpha = 0.92f)
                            )
                        )
                )

                // SHORTS pill badge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(SindoorTerracotta.copy(alpha = 0.92f))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "SHORT",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmIvory,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = shortVideo.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isFocused) TempleGold else WarmIvory,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (shortVideo.viewCountText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = shortVideo.viewCountText,
                            style = MaterialTheme.typography.bodySmall,
                            color = Sandstone,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TvPlaylistCard(
    playlist: DevotionalPlaylist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 276.dp
) {
    var isFocused by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .width(cardWidth)
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        // Stacked platter accent behind the playlist thumbnail
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 14.dp)
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                    .background(if (isFocused) TempleGold.copy(alpha = 0.65f) else TempleBorderSubtle)
            )
            Surface(
                onClick = onClick,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .testTag("playlist_card_${playlist.playlistId}"),
                shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(14.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = TempleSurface,
                    focusedContainerColor = TempleSurfaceVariant
                ),
                border = ClickableSurfaceDefaults.border(
                    border = Border(
                        border = BorderStroke(1.dp, TempleBorderSubtle),
                        shape = RoundedCornerShape(14.dp)
                    ),
                    focusedBorder = Border(
                        border = BorderStroke(2.5.dp, TempleGold),
                        shape = RoundedCornerShape(14.dp)
                    )
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
                glow = ClickableSurfaceDefaults.glow(
                    focusedGlow = Glow(
                        elevationColor = TempleGold.copy(alpha = 0.42f),
                        elevation = 14.dp
                    )
                )
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = playlist.thumbnailUrl,
                        contentDescription = playlist.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Right-side OTT playlist frosted strip
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(86.dp)
                            .fillMaxSize()
                            .background(TempleObsidian.copy(alpha = 0.78f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                                contentDescription = null,
                                tint = if (isFocused) TempleGold else WarmIvory,
                                modifier = Modifier.size(30.dp)
                            )
                            if (playlist.videoCountText.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = playlist.videoCountText.replace(" videos", "").trim(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = WarmIvory
                                )
                                Text(
                                    text = "VIDEOS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Sandstone
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = playlist.title,
            style = MaterialTheme.typography.titleSmall,
            color = if (isFocused) TempleGold else WarmIvory,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TvActionPillButton(
    label: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = true,
    testTag: String = "action_button"
) {
    var isFocused by remember { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        modifier = modifier
            .height(48.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .testTag(testTag),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(24.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isPrimary) SacredSaffron else TempleSurfaceVariant.copy(alpha = 0.9f),
            focusedContainerColor = if (isPrimary) TempleGold else TempleSurfaceVariant,
            contentColor = if (isPrimary) TempleObsidian else WarmIvory,
            focusedContentColor = if (isPrimary) TempleObsidian else TempleGold
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(
                    width = if (isPrimary) 0.dp else 1.dp,
                    color = if (isPrimary) Color.Transparent else TempleBorderSubtle
                ),
                shape = RoundedCornerShape(24.dp)
            ),
            focusedBorder = Border(
                border = BorderStroke(2.5.dp, WarmIvory),
                shape = RoundedCornerShape(24.dp)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(
                elevationColor = SacredSaffron.copy(alpha = 0.5f),
                elevation = 12.dp
            )
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isPrimary) TempleObsidian else if (isFocused) TempleGold else WarmIvory,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isPrimary) TempleObsidian else if (isFocused) TempleGold else WarmIvory
            )
        }
    }
}

@Composable
fun TvFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "filter_chip"
) {
    var isFocused by remember { mutableStateOf(false) }
    val bgColor by animateColorAsState(
        targetValue = when {
            selected && isFocused -> TempleGold
            selected -> SacredSaffron
            isFocused -> TempleSurfaceVariant
            else -> TempleSurface
        },
        label = "chip_bg"
    )

    Surface(
        onClick = onClick,
        modifier = modifier
            .height(48.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .testTag(testTag),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(24.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = bgColor,
            focusedContainerColor = bgColor
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, if (selected) SacredSaffron else TempleBorderSubtle),
                shape = RoundedCornerShape(24.dp)
            ),
            focusedBorder = Border(
                border = BorderStroke(2.5.dp, TempleGold),
                shape = RoundedCornerShape(24.dp)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) TempleObsidian else if (isFocused) TempleGold else WarmIvory
            )
        }
    }
}

@Composable
fun TvLoadingCinemaState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Hero skeleton
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(TempleSurfaceVariant, TempleSurface, TempleSurfaceVariant)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Connecting to Indian Bhakti Dhara",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TempleGold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Loading devotional videos, shorts & playlists from @indianbhaktidhara...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Sandstone
                )
            }
        }

        // Row skeletons
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            repeat(4) {
                Box(
                    modifier = Modifier
                        .width(260.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(TempleSurfaceVariant.copy(alpha = 0.7f))
                )
            }
        }
    }
}

@Composable
fun TvErrorRecoveryState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(520.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(TempleSurface)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Unable to Reach Channel",
                style = MaterialTheme.typography.headlineMedium,
                color = TempleGold
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = Sandstone
            )
            Spacer(modifier = Modifier.height(24.dp))
            TvActionPillButton(
                label = "Retry Connection",
                icon = Icons.Filled.Refresh,
                onClick = onRetry,
                testTag = "retry_channel_button"
            )
        }
    }
}
