package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.example.data.model.ChannelSnapshot
import com.example.data.model.DevotionalPlaylist
import com.example.data.model.DevotionalVideo
import com.example.data.model.FavoriteItem
import com.example.data.model.WatchProgress
import com.example.ui.components.PositionFocusedItemInLazyLayout
import com.example.ui.components.TvActionPillButton
import com.example.ui.components.TvFilterChip
import com.example.ui.components.TvPlaylistCard
import com.example.ui.components.TvSectionHeader
import com.example.ui.components.TvShortCard
import com.example.ui.components.TvVideoCard
import com.example.ui.theme.SacredSaffron
import com.example.ui.theme.Sandstone
import com.example.ui.theme.TempleGold
import com.example.ui.theme.TempleObsidian
import com.example.ui.theme.TempleSurface
import com.example.ui.theme.WarmIvory
import com.example.ui.viewmodel.PlaylistDetailState
import com.example.ui.viewmodel.VideoSortFilter

@Composable
fun VideosScreen(
    snapshot: ChannelSnapshot,
    selectedFilter: VideoSortFilter,
    watchHistory: List<WatchProgress>,
    favorites: List<FavoriteItem>,
    isLoadingMore: Boolean,
    onSelectFilter: (VideoSortFilter) -> Unit,
    onPlayVideo: (DevotionalVideo, List<DevotionalVideo>) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val favoriteIds = remember(favorites) { favorites.map { it.videoId }.toSet() }
    val progressMap = remember(watchHistory) { watchHistory.associateBy { it.videoId } }

    val filteredVideos = remember(snapshot, selectedFilter) {
        when (selectedFilter) {
            VideoSortFilter.ALL -> snapshot.latestVideos
            VideoSortFilter.LATEST -> snapshot.latestVideos
            VideoSortFilter.POPULAR -> snapshot.popularVideos.ifEmpty { snapshot.latestVideos }
            VideoSortFilter.AARTI_BHAJAN -> snapshot.latestVideos.filter {
                it.title.contains("aarti", ignoreCase = true) ||
                    it.title.contains("bhajan", ignoreCase = true) ||
                    it.title.contains("chalisa", ignoreCase = true) ||
                    it.title.contains("आरती", ignoreCase = true) ||
                    it.title.contains("भजन", ignoreCase = true)
            }.ifEmpty { snapshot.latestVideos }
            VideoSortFilter.KATHA_MANTRA -> snapshot.latestVideos.filter {
                it.title.contains("mantra", ignoreCase = true) ||
                    it.title.contains("katha", ignoreCase = true) ||
                    it.title.contains("stotra", ignoreCase = true) ||
                    it.title.contains("stotram", ignoreCase = true) ||
                    it.title.contains("मंत्र", ignoreCase = true) ||
                    it.title.contains("कथा", ignoreCase = true)
            }.ifEmpty { snapshot.latestVideos }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 24.dp)
            .testTag("videos_screen")
    ) {
        TvSectionHeader(
            title = "Channel Videos",
            subtitle = "${filteredVideos.size} devotional videos from ${snapshot.channel.handle}"
        )

        Spacer(modifier = Modifier.height(16.dp))

        PositionFocusedItemInLazyLayout(parentFraction = 0.22f) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(VideoSortFilter.entries, key = { it.name }) { filter ->
                    TvFilterChip(
                        label = filter.label,
                        selected = filter == selectedFilter,
                        onClick = { onSelectFilter(filter) },
                        testTag = "video_filter_${filter.name.lowercase()}"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        PositionFocusedItemInLazyLayout(parentFraction = 0.18f) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 256.dp),
                contentPadding = PaddingValues(horizontal = 32.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredVideos, key = { it.videoId }) { video ->
                    TvVideoCard(
                        video = video,
                        onClick = { onPlayVideo(video, filteredVideos) },
                        cardWidth = 280.dp,
                        progressFraction = progressMap[video.videoId]?.progressFraction,
                        isFavorite = video.videoId in favoriteIds
                    )
                }

                if (!snapshot.videosContinuation.isNullOrBlank()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            TvActionPillButton(
                                label = if (isLoadingMore) "Loading More..." else "Load More Videos",
                                icon = Icons.Filled.Refresh,
                                onClick = onLoadMore,
                                isPrimary = false,
                                testTag = "load_more_videos_btn"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShortsScreen(
    snapshot: ChannelSnapshot,
    isLoadingMore: Boolean,
    onPlayShort: (DevotionalVideo, List<DevotionalVideo>) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 24.dp)
            .testTag("shorts_screen")
    ) {
        TvSectionHeader(
            title = "Bhakti Shorts",
            subtitle = "${snapshot.shorts.size} vertical devotional reels • Press Up/Down in player to switch"
        )

        Spacer(modifier = Modifier.height(18.dp))

        if (snapshot.shorts.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No Shorts found on ${snapshot.channel.handle} yet.",
                    style = MaterialTheme.typography.titleLarge,
                    color = Sandstone
                )
            }
        } else {
            PositionFocusedItemInLazyLayout(parentFraction = 0.18f) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    contentPadding = PaddingValues(horizontal = 32.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(snapshot.shorts, key = { it.videoId }) { shortItem ->
                        TvShortCard(
                            shortVideo = shortItem,
                            onClick = { onPlayShort(shortItem, snapshot.shorts) },
                            cardWidth = 164.dp
                        )
                    }

                    if (!snapshot.shortsContinuation.isNullOrBlank()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                TvActionPillButton(
                                    label = if (isLoadingMore) "Loading More..." else "Load More Shorts",
                                    icon = Icons.Filled.Refresh,
                                    onClick = onLoadMore,
                                    isPrimary = false,
                                    testTag = "load_more_shorts_btn"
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
fun PlaylistsScreen(
    snapshot: ChannelSnapshot,
    playlistDetail: PlaylistDetailState?,
    favorites: List<FavoriteItem>,
    watchHistory: List<WatchProgress>,
    onOpenPlaylist: (DevotionalPlaylist) -> Unit,
    onClosePlaylistDetail: () -> Unit,
    onPlayVideo: (DevotionalVideo, List<DevotionalVideo>) -> Unit,
    modifier: Modifier = Modifier
) {
    if (playlistDetail != null) {
        PlaylistDetailView(
            detail = playlistDetail,
            favorites = favorites,
            watchHistory = watchHistory,
            onBack = onClosePlaylistDetail,
            onPlayVideo = onPlayVideo,
            modifier = modifier
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 24.dp)
            .testTag("playlists_screen")
    ) {
        TvSectionHeader(
            title = "Devotional Playlists",
            subtitle = "${snapshot.playlists.size} curated collections on ${snapshot.channel.title}"
        )

        Spacer(modifier = Modifier.height(18.dp))

        if (snapshot.playlists.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No public playlists found on ${snapshot.channel.handle}.",
                    style = MaterialTheme.typography.titleLarge,
                    color = Sandstone
                )
            }
        } else {
            PositionFocusedItemInLazyLayout(parentFraction = 0.18f) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 264.dp),
                    contentPadding = PaddingValues(horizontal = 32.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(snapshot.playlists, key = { it.playlistId }) { playlist ->
                        TvPlaylistCard(
                            playlist = playlist,
                            onClick = { onOpenPlaylist(playlist) },
                            cardWidth = 280.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistDetailView(
    detail: PlaylistDetailState,
    favorites: List<FavoriteItem>,
    watchHistory: List<WatchProgress>,
    onBack: () -> Unit,
    onPlayVideo: (DevotionalVideo, List<DevotionalVideo>) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val favoriteIds = remember(favorites) { favorites.map { it.videoId }.toSet() }
    val progressMap = remember(watchHistory) { watchHistory.associateBy { it.videoId } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("playlist_detail_screen")
    ) {
        // Playlist Header Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .background(TempleSurface)
        ) {
            if (detail.playlist.thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = detail.playlist.thumbnailUrl,
                    contentDescription = detail.playlist.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to TempleObsidian.copy(alpha = 0.96f),
                            0.65f to TempleObsidian.copy(alpha = 0.82f),
                            1f to TempleObsidian.copy(alpha = 0.4f)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(horizontal = 32.dp)
            ) {
                Text(
                    text = "PLAYLIST COLLECTION",
                    style = MaterialTheme.typography.labelSmall,
                    color = TempleGold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = detail.playlist.title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = WarmIvory,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                val countLabel = if (detail.videos.isNotEmpty()) "${detail.videos.size} videos"
                else detail.playlist.videoCountText
                if (countLabel.isNotBlank()) {
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Sandstone
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (detail.videos.isNotEmpty()) {
                        TvActionPillButton(
                            label = "Play All",
                            icon = Icons.Filled.PlayArrow,
                            onClick = { onPlayVideo(detail.videos.first(), detail.videos) },
                            isPrimary = true,
                            testTag = "playlist_play_all_btn"
                        )
                    }
                    TvActionPillButton(
                        label = "Back to Playlists",
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        onClick = onBack,
                        isPrimary = false,
                        testTag = "playlist_back_btn"
                    )
                }
            }
        }

        when {
            detail.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = SacredSaffron)
                }
            }
            detail.error != null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = detail.error,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Sandstone
                    )
                }
            }
            else -> {
                PositionFocusedItemInLazyLayout(parentFraction = 0.18f) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 256.dp),
                        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(detail.videos, key = { it.videoId }) { video ->
                            TvVideoCard(
                                video = video,
                                onClick = { onPlayVideo(video, detail.videos) },
                                cardWidth = 280.dp,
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
