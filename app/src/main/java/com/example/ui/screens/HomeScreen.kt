package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ChannelSnapshot
import com.example.data.model.DevotionalPlaylist
import com.example.data.model.DevotionalVideo
import com.example.data.model.FavoriteItem
import com.example.data.model.WatchProgress
import com.example.ui.components.PositionFocusedItemInLazyLayout
import com.example.ui.components.TvActionPillButton
import com.example.ui.components.TvPlaylistCard
import com.example.ui.components.TvSectionHeader
import com.example.ui.components.TvShortCard
import com.example.ui.components.TvVideoCard
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.SacredSaffron
import com.example.ui.theme.Sandstone
import com.example.ui.theme.TempleBorderSubtle
import com.example.ui.theme.TempleGold
import com.example.ui.theme.TempleObsidian
import com.example.ui.theme.TempleSurface
import com.example.ui.theme.TempleSurfaceVariant
import com.example.ui.theme.WarmIvory
import com.example.ui.viewmodel.TvNavDestination
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    snapshot: ChannelSnapshot,
    watchHistory: List<WatchProgress>,
    favorites: List<FavoriteItem>,
    isRefreshing: Boolean,
    ambientSanctuaryBackdrop: Boolean,
    onPlayVideo: (DevotionalVideo, List<DevotionalVideo>) -> Unit,
    onOpenPlaylist: (DevotionalPlaylist) -> Unit,
    onToggleFavorite: (DevotionalVideo) -> Unit,
    onNavigateTo: (TvNavDestination) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val favoriteIds = remember(favorites) { favorites.map { it.videoId }.toSet() }
    val progressMap = remember(watchHistory) { watchHistory.associateBy { it.videoId } }

    PositionFocusedItemInLazyLayout(parentFraction = 0.16f) {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .testTag("home_screen_list"),
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            item(key = "hero_showcase") {
                HeroOttShowcase(
                    snapshot = snapshot,
                    favoriteIds = favoriteIds,
                    isRefreshing = isRefreshing,
                    ambientSanctuaryBackdrop = ambientSanctuaryBackdrop,
                    onPlayVideo = { video ->
                        onPlayVideo(video, snapshot.latestVideos.ifEmpty { snapshot.featuredVideos })
                    },
                    onToggleFavorite = onToggleFavorite,
                    onRefresh = onRefresh
                )
            }

            if (watchHistory.isNotEmpty()) {
                item(key = "continue_watching") {
                    val resumeVideos = watchHistory.map { wp ->
                        snapshot.latestVideos.find { it.videoId == wp.videoId } ?: DevotionalVideo(
                            videoId = wp.videoId,
                            title = wp.title,
                            thumbnailUrl = wp.thumbnailUrl,
                            durationText = wp.durationText,
                            durationSeconds = wp.durationSeconds,
                            isShort = wp.isShort
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        TvSectionHeader(
                            title = "Continue Watching",
                            subtitle = "Pick up your prayer or bhajan right where you paused"
                        )
                        PositionFocusedItemInLazyLayout(parentFraction = 0.22f) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 32.dp),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                items(resumeVideos, key = { "cw_${it.videoId}" }) { video ->
                                    val progress = progressMap[video.videoId]?.progressFraction
                                    TvVideoCard(
                                        video = video,
                                        onClick = { onPlayVideo(video, resumeVideos) },
                                        progressFraction = progress,
                                        isFavorite = video.videoId in favoriteIds
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (snapshot.liveVideos.isNotEmpty()) {
                item(key = "live_darshan") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        TvSectionHeader(
                            title = "Live & Special Streams",
                            subtitle = "Sacred live broadcasts from ${snapshot.channel.title}"
                        )
                        PositionFocusedItemInLazyLayout(parentFraction = 0.22f) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 32.dp),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                items(snapshot.liveVideos, key = { "live_${it.videoId}" }) { video ->
                                    TvVideoCard(
                                        video = video,
                                        onClick = { onPlayVideo(video, snapshot.liveVideos) },
                                        isFavorite = video.videoId in favoriteIds
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (snapshot.latestVideos.isNotEmpty()) {
                item(key = "latest_videos") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        TvSectionHeader(
                            title = "Latest Devotional Releases",
                            subtitle = "Fresh Aartis, Bhajans & Kathas from ${snapshot.channel.handle}",
                            trailingAction = {
                                TvActionPillButton(
                                    label = "All Videos",
                                    onClick = { onNavigateTo(TvNavDestination.VIDEOS) },
                                    isPrimary = false,
                                    testTag = "home_all_videos_btn"
                                )
                            }
                        )
                        PositionFocusedItemInLazyLayout(parentFraction = 0.22f) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 32.dp),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                items(
                                    items = snapshot.latestVideos.take(16),
                                    key = { "latest_${it.videoId}" }
                                ) { video ->
                                    TvVideoCard(
                                        video = video,
                                        onClick = { onPlayVideo(video, snapshot.latestVideos) },
                                        progressFraction = progressMap[video.videoId]?.progressFraction,
                                        isFavorite = video.videoId in favoriteIds
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (snapshot.shorts.isNotEmpty()) {
                item(key = "devotional_shorts") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        TvSectionHeader(
                            title = "Bhakti Shorts",
                            subtitle = "Quick daily darshan, shlokas & temple moments",
                            trailingAction = {
                                TvActionPillButton(
                                    label = "All Shorts",
                                    onClick = { onNavigateTo(TvNavDestination.SHORTS) },
                                    isPrimary = false,
                                    testTag = "home_all_shorts_btn"
                                )
                            }
                        )
                        PositionFocusedItemInLazyLayout(parentFraction = 0.22f) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 32.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(
                                    items = snapshot.shorts.take(18),
                                    key = { "short_${it.videoId}" }
                                ) { shortItem ->
                                    TvShortCard(
                                        shortVideo = shortItem,
                                        onClick = { onPlayVideo(shortItem, snapshot.shorts) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (snapshot.playlists.isNotEmpty()) {
                item(key = "devotional_playlists") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        TvSectionHeader(
                            title = "Curated Playlists",
                            subtitle = "Continuous collections for morning & evening pooja",
                            trailingAction = {
                                TvActionPillButton(
                                    label = "All Playlists",
                                    onClick = { onNavigateTo(TvNavDestination.PLAYLISTS) },
                                    isPrimary = false,
                                    testTag = "home_all_playlists_btn"
                                )
                            }
                        )
                        PositionFocusedItemInLazyLayout(parentFraction = 0.22f) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 32.dp),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                items(
                                    items = snapshot.playlists,
                                    key = { "pl_${it.playlistId}" }
                                ) { playlist ->
                                    TvPlaylistCard(
                                        playlist = playlist,
                                        onClick = { onOpenPlaylist(playlist) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (snapshot.popularVideos.isNotEmpty()) {
                item(key = "popular_bhajans") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        TvSectionHeader(
                            title = "Most Viewed Devotional Classics",
                            subtitle = "Beloved chants & aartis across the community"
                        )
                        PositionFocusedItemInLazyLayout(parentFraction = 0.22f) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 32.dp),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                items(
                                    items = snapshot.popularVideos.take(15),
                                    key = { "pop_${it.videoId}" }
                                ) { video ->
                                    TvVideoCard(
                                        video = video,
                                        onClick = { onPlayVideo(video, snapshot.popularVideos) },
                                        progressFraction = progressMap[video.videoId]?.progressFraction,
                                        isFavorite = video.videoId in favoriteIds
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroOttShowcase(
    snapshot: ChannelSnapshot,
    favoriteIds: Set<String>,
    isRefreshing: Boolean,
    ambientSanctuaryBackdrop: Boolean,
    onPlayVideo: (DevotionalVideo) -> Unit,
    onToggleFavorite: (DevotionalVideo) -> Unit,
    onRefresh: () -> Unit
) {
    val featured = snapshot.featuredVideos.ifEmpty { snapshot.latestVideos.take(5) }
    var activeIndex by remember(featured.size) { mutableIntStateOf(0) }
    var heroHasFocus by remember { mutableStateOf(false) }

    LaunchedEffect(featured.size, heroHasFocus) {
        if (featured.size > 1 && !heroHasFocus) {
            while (true) {
                delay(9_000)
                activeIndex = (activeIndex + 1) % featured.size
            }
        }
    }

    val currentHero = featured.getOrNull(activeIndex)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(360.dp)
            .onFocusChanged { heroHasFocus = it.hasFocus }
    ) {
        if (ambientSanctuaryBackdrop) {
            Image(
                painter = painterResource(id = R.drawable.img_bhakti_sanctuary_1798045430705),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (currentHero != null) {
            Crossfade(
                targetState = currentHero.highResThumbnailUrl,
                animationSpec = tween(700),
                label = "hero_backdrop_fade"
            ) { imageUrl ->
                AsyncImage(
                    model = imageUrl,
                    contentDescription = currentHero.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Cinematic double-scrim (left-to-right + bottom-to-top) for 10-foot text contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to TempleObsidian.copy(alpha = 0.96f),
                        0.48f to TempleObsidian.copy(alpha = 0.78f),
                        1.0f to TempleObsidian.copy(alpha = 0.18f)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to TempleObsidian.copy(alpha = 0.35f),
                        0.65f to Color.Transparent,
                        1.0f to TempleObsidian
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 32.dp, vertical = 24.dp)
                .fillMaxWidth(0.72f)
        ) {
            // Channel identity pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(TempleSurface.copy(alpha = 0.88f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                if (snapshot.channel.avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = snapshot.channel.avatarUrl,
                        contentDescription = snapshot.channel.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(LiveEmerald)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = "${snapshot.channel.title.uppercase()}  •  ${snapshot.channel.handle}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TempleGold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = currentHero?.title ?: "Sacred Devotional Streaming",
                style = MaterialTheme.typography.displayMedium,
                color = WarmIvory,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            val metaLine = listOfNotNull(
                currentHero?.durationText?.takeIf { it.isNotBlank() },
                currentHero?.viewCountText?.takeIf { it.isNotBlank() },
                currentHero?.publishedText?.takeIf { it.isNotBlank() },
                snapshot.channel.subscriberCountText.takeIf { it.isNotBlank() }
            ).joinToString("  •  ")

            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Sandstone,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (currentHero != null) {
                    TvActionPillButton(
                        label = if (currentHero.isLive) "Watch Live" else "Watch Now",
                        icon = Icons.Filled.PlayArrow,
                        onClick = { onPlayVideo(currentHero) },
                        isPrimary = true,
                        testTag = "hero_watch_button"
                    )

                    val isFav = currentHero.videoId in favoriteIds
                    TvActionPillButton(
                        label = if (isFav) "Saved" else "Save",
                        icon = if (isFav) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        onClick = { onToggleFavorite(currentHero) },
                        isPrimary = false,
                        testTag = "hero_save_button"
                    )
                }

                TvActionPillButton(
                    label = if (isRefreshing) "Syncing..." else "Refresh",
                    icon = Icons.Filled.Refresh,
                    onClick = onRefresh,
                    isPrimary = false,
                    testTag = "hero_refresh_button"
                )
            }
        }

        // Bottom-right hero carousel steppers & dots
        if (featured.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 32.dp, bottom = 26.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeroStepperButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Previous featured video",
                    onClick = {
                        activeIndex = if (activeIndex - 1 < 0) featured.lastIndex else activeIndex - 1
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    featured.forEachIndexed { index, _ ->
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (index == activeIndex) 22.dp else 6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    if (index == activeIndex) SacredSaffron
                                    else WarmIvory.copy(alpha = 0.35f)
                                )
                        )
                    }
                }
                HeroStepperButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Next featured video",
                    onClick = {
                        activeIndex = (activeIndex + 1) % featured.size
                    }
                )
            }
        }
    }
}

@Composable
private fun HeroStepperButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(48.dp),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = TempleSurface.copy(alpha = 0.78f),
            focusedContainerColor = SacredSaffron,
            contentColor = WarmIvory,
            focusedContentColor = TempleObsidian
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(border = BorderStroke(1.dp, TempleBorderSubtle), shape = CircleShape),
            focusedBorder = Border(border = BorderStroke(2.dp, WarmIvory), shape = CircleShape)
        )
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
