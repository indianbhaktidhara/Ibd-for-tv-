package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.example.data.model.ChannelSnapshot
import com.example.data.model.DevotionalVideo
import com.example.data.model.FavoriteItem
import com.example.data.model.PlaybackQualityPreference
import com.example.data.model.TvUserPreferences
import com.example.data.model.WatchProgress
import com.example.ui.components.PositionFocusedItemInLazyLayout
import com.example.ui.components.TvActionPillButton
import com.example.ui.components.TvFilterChip
import com.example.ui.components.TvSectionHeader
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

@Composable
fun MyBhaktiScreen(
    snapshot: ChannelSnapshot?,
    favorites: List<FavoriteItem>,
    watchHistory: List<WatchProgress>,
    onPlayVideo: (DevotionalVideo, List<DevotionalVideo>) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val favoriteVideos = remember(favorites, snapshot) {
        favorites.map { fav ->
            snapshot?.latestVideos?.find { it.videoId == fav.videoId }
                ?: snapshot?.shorts?.find { it.videoId == fav.videoId }
                ?: DevotionalVideo(
                    videoId = fav.videoId,
                    title = fav.title,
                    thumbnailUrl = fav.thumbnailUrl,
                    durationText = fav.durationText,
                    isShort = fav.isShort
                )
        }
    }

    val historyVideos = remember(watchHistory, snapshot) {
        watchHistory.map { wp ->
            snapshot?.latestVideos?.find { it.videoId == wp.videoId }
                ?: snapshot?.shorts?.find { it.videoId == wp.videoId }
                ?: DevotionalVideo(
                    videoId = wp.videoId,
                    title = wp.title,
                    thumbnailUrl = wp.thumbnailUrl,
                    durationText = wp.durationText,
                    durationSeconds = wp.durationSeconds,
                    isShort = wp.isShort
                )
        }
    }
    val progressMap = remember(watchHistory) { watchHistory.associateBy { it.videoId } }

    PositionFocusedItemInLazyLayout(parentFraction = 0.18f) {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(top = 24.dp)
                .testTag("library_screen"),
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            item(key = "saved_section") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    TvSectionHeader(
                        title = "Saved Bhajans & Aartis",
                        subtitle = "${favoriteVideos.size} saved to your TV sanctuary"
                    )
                    if (favoriteVideos.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 32.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(TempleSurface)
                                .padding(24.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.BookmarkBorder,
                                    contentDescription = null,
                                    tint = TempleGold,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(
                                        text = "No Saved Bhajans Yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = WarmIvory
                                    )
                                    Text(
                                        text = "Press Save on the Hero banner or inside the video player to bookmark your daily prayers.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Sandstone
                                    )
                                }
                            }
                        }
                    } else {
                        PositionFocusedItemInLazyLayout(parentFraction = 0.22f) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 32.dp),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                items(favoriteVideos, key = { "fav_${it.videoId}" }) { video ->
                                    TvVideoCard(
                                        video = video,
                                        onClick = { onPlayVideo(video, favoriteVideos) },
                                        progressFraction = progressMap[video.videoId]?.progressFraction,
                                        isFavorite = true
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "history_section") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    TvSectionHeader(
                        title = "Watch History",
                        subtitle = "${historyVideos.size} recently streamed on this TV",
                        trailingAction = if (historyVideos.isNotEmpty()) {
                            {
                                TvActionPillButton(
                                    label = "Clear History",
                                    icon = Icons.Filled.DeleteOutline,
                                    onClick = onClearHistory,
                                    isPrimary = false,
                                    testTag = "clear_history_btn"
                                )
                            }
                        } else null
                    )

                    if (historyVideos.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 32.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(TempleSurface)
                                .padding(24.dp)
                        ) {
                            Text(
                                text = "Videos you stream on IBD Bhakti TV will appear here for easy one-click resume.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Sandstone
                            )
                        }
                    } else {
                        PositionFocusedItemInLazyLayout(parentFraction = 0.22f) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 32.dp),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                items(historyVideos, key = { "hist_${it.videoId}" }) { video ->
                                    TvVideoCard(
                                        video = video,
                                        onClick = { onPlayVideo(video, historyVideos) },
                                        progressFraction = progressMap[video.videoId]?.progressFraction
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

private val QuickDevotionalTopics = listOf(
    "Aarti",
    "Hanuman",
    "Shiv",
    "Krishna",
    "Bhajan",
    "Mantra",
    "Ganesh",
    "Ganga",
    "Mata",
    "Sundarkand"
)

@Composable
fun SearchScreen(
    query: String,
    results: List<DevotionalVideo>,
    isSearching: Boolean,
    favorites: List<FavoriteItem>,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: (String) -> Unit,
    onPlayVideo: (DevotionalVideo, List<DevotionalVideo>) -> Unit,
    modifier: Modifier = Modifier
) {
    val favoriteIds = remember(favorites) { favorites.map { it.videoId }.toSet() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 24.dp)
            .testTag("search_screen")
    ) {
        TvSectionHeader(
            title = "Search @indianbhaktidhara",
            subtitle = "Select a devotional topic with your TV remote or type a title"
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        text = "Search Aarti, Chalisa, Bhajan, Mantra...",
                        color = Sandstone.copy(alpha = 0.7f)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = TempleGold
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchSubmit(query) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TempleGold,
                    unfocusedBorderColor = TempleBorderSubtle,
                    focusedTextColor = WarmIvory,
                    unfocusedTextColor = WarmIvory,
                    focusedContainerColor = TempleSurface,
                    unfocusedContainerColor = TempleSurface
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("search_input_field")
            )

            TvActionPillButton(
                label = "Search",
                icon = Icons.Filled.Search,
                onClick = { onSearchSubmit(query) },
                isPrimary = true,
                testTag = "search_submit_btn"
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        PositionFocusedItemInLazyLayout(parentFraction = 0.22f) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(QuickDevotionalTopics, key = { it }) { topic ->
                    TvFilterChip(
                        label = topic,
                        selected = query.equals(topic, ignoreCase = true),
                        onClick = { onSearchSubmit(topic) },
                        testTag = "search_topic_$topic"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        when {
            isSearching -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = SacredSaffron)
                }
            }
            query.isBlank() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Pick any devotional topic chip above to explore matching videos",
                        style = MaterialTheme.typography.titleMedium,
                        color = Sandstone
                    )
                }
            }
            results.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No videos matched \"$query\" on @indianbhaktidhara",
                        style = MaterialTheme.typography.titleMedium,
                        color = Sandstone
                    )
                }
            }
            else -> {
                PositionFocusedItemInLazyLayout(parentFraction = 0.18f) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 256.dp),
                        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(results, key = { it.videoId }) { video ->
                            TvVideoCard(
                                video = video,
                                onClick = { onPlayVideo(video, results) },
                                cardWidth = 280.dp,
                                isFavorite = video.videoId in favoriteIds
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    snapshot: ChannelSnapshot?,
    preferences: TvUserPreferences,
    isApiKeyConfigured: Boolean,
    onSelectQuality: (PlaybackQualityPreference) -> Unit,
    onToggleAutoplay: (Boolean) -> Unit,
    onToggleAmbientBackdrop: (Boolean) -> Unit,
    onRefreshChannel: () -> Unit,
    onClearCacheAndRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    PositionFocusedItemInLazyLayout(parentFraction = 0.2f) {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(top = 24.dp)
                .testTag("settings_screen"),
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item(key = "channel_card") {
                TvSectionHeader(
                    title = "Channel & TV Settings",
                    subtitle = "Configured for Android TV & Mi TV AXSO0 remote navigation",
                    modifier = Modifier.padding(horizontal = 0.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(TempleSurface)
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!snapshot?.channel?.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = snapshot?.channel?.avatarUrl,
                            contentDescription = snapshot?.channel?.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = snapshot?.channel?.title ?: "Indian Bhakti Dhara",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TempleGold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val infoParts = listOfNotNull(
                            snapshot?.channel?.handle ?: "@indianbhaktidhara",
                            snapshot?.channel?.subscriberCountText?.takeIf { it.isNotBlank() },
                            snapshot?.latestVideos?.let { "${it.size} videos" },
                            snapshot?.shorts?.let { "${it.size} shorts" },
                            snapshot?.playlists?.let { "${it.size} playlists" }
                        ).joinToString("  •  ")
                        Text(
                            text = infoParts,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Sandstone
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(LiveEmerald)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = snapshot?.dataSourceLabel ?: if (isApiKeyConfigured) {
                                    "YouTube Data API v3 Ready"
                                } else {
                                    "Live YouTube Channel Feed Active"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmIvory
                            )
                        }
                    }
                    TvActionPillButton(
                        label = "Sync Now",
                        icon = Icons.Filled.Refresh,
                        onClick = onRefreshChannel,
                        isPrimary = true,
                        testTag = "settings_sync_btn"
                    )
                }
            }

            item(key = "quality_section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(TempleSurface)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Streaming Video Quality",
                        style = MaterialTheme.typography.titleLarge,
                        color = WarmIvory
                    )
                    Text(
                        text = "Select preferred HD resolution for playback on your TV",
                        style = MaterialTheme.typography.bodySmall,
                        color = Sandstone
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PlaybackQualityPreference.entries.forEach { option ->
                            TvFilterChip(
                                label = option.label,
                                selected = preferences.qualityPreference == option,
                                onClick = { onSelectQuality(option) },
                                testTag = "quality_${option.name.lowercase()}"
                            )
                        }
                    }
                }
            }

            item(key = "toggles_section") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvSettingToggleRow(
                        title = "Autoplay Next Bhajan / Video",
                        subtitle = "Automatically play the next video in the queue after a 5-second countdown",
                        checked = preferences.autoplayNext,
                        onClick = { onToggleAutoplay(!preferences.autoplayNext) },
                        testTag = "toggle_autoplay"
                    )
                    TvSettingToggleRow(
                        title = "Sacred Sanctuary Hero Backdrop",
                        subtitle = "Blend atmospheric temple twilight lighting behind hero transitions",
                        checked = preferences.ambientSanctuaryBackdrop,
                        onClick = { onToggleAmbientBackdrop(!preferences.ambientSanctuaryBackdrop) },
                        testTag = "toggle_ambient"
                    )
                }
            }

            item(key = "cache_actions") {
                Row(
                    modifier = Modifier.padding(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TvActionPillButton(
                        label = "Rebuild Local Cache",
                        icon = Icons.Filled.Refresh,
                        onClick = onClearCacheAndRefresh,
                        isPrimary = false,
                        testTag = "settings_rebuild_cache_btn"
                    )
                }
            }
        }
    }
}

@Composable
private fun TvSettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(16.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = TempleSurface,
            focusedContainerColor = TempleSurfaceVariant
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(border = BorderStroke(1.dp, TempleBorderSubtle), shape = RoundedCornerShape(16.dp)),
            focusedBorder = Border(border = BorderStroke(2.5.dp, TempleGold), shape = RoundedCornerShape(16.dp))
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmIvory
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Sandstone
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (checked) SacredSaffron else TempleObsidian)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Icon(
                    imageVector = if (checked) Icons.Filled.CheckCircle else Icons.Filled.Bookmark,
                    contentDescription = null,
                    tint = if (checked) TempleObsidian else Sandstone,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (checked) "ON" else "OFF",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (checked) TempleObsidian else Sandstone
                )
            }
        }
    }
}
