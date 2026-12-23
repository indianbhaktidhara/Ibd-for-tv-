package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.DrawerValue
import androidx.tv.material3.Icon as TvIcon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.NavigationDrawer
import androidx.tv.material3.NavigationDrawerItem
import androidx.tv.material3.NavigationDrawerItemDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.tv.material3.rememberDrawerState
import com.example.data.model.PlaybackQualityPreference
import com.example.ui.components.TvErrorRecoveryState
import com.example.ui.components.TvLoadingCinemaState
import com.example.ui.player.TvPlayerOverlay
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyBhaktiScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShortsScreen
import com.example.ui.screens.VideosScreen
import com.example.ui.theme.IbdBhaktiTvTheme
import com.example.ui.theme.SacredSaffron
import com.example.ui.theme.Sandstone
import com.example.ui.theme.TempleBorderSubtle
import com.example.ui.theme.TempleGold
import com.example.ui.theme.TempleObsidian
import com.example.ui.theme.TempleObsidianElevated
import com.example.ui.theme.TempleSurface
import com.example.ui.theme.TempleSurfaceVariant
import com.example.ui.theme.WarmIvory
import com.example.ui.viewmodel.ChannelFeedState
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.TvNavDestination

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory((application as IbdBhaktiApplication).repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IbdBhaktiTvTheme {
                IbdBhaktiTvApp(viewModel = viewModel)
            }
        }
    }
}

private data class NavEntry(
    val destination: TvNavDestination,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val PrimaryNavEntries = listOf(
    NavEntry(TvNavDestination.HOME, Icons.Filled.Home, Icons.Outlined.Home),
    NavEntry(TvNavDestination.VIDEOS, Icons.Filled.PlayCircle, Icons.Outlined.PlayCircle),
    NavEntry(TvNavDestination.SHORTS, Icons.Filled.Bolt, Icons.Outlined.Bolt),
    NavEntry(
        TvNavDestination.PLAYLISTS,
        Icons.AutoMirrored.Filled.PlaylistPlay,
        Icons.AutoMirrored.Filled.PlaylistPlay
    ),
    NavEntry(TvNavDestination.LIBRARY, Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder),
    NavEntry(TvNavDestination.SEARCH, Icons.Filled.Search, Icons.Outlined.Search),
    NavEntry(TvNavDestination.SETTINGS, Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun IbdBhaktiTvApp(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val preferences by viewModel.userPreferences.collectAsStateWithLifecycle()

    // Back press on non-Home destinations returns smoothly to Home
    if (uiState.activeDestination != TvNavDestination.HOME &&
        uiState.playlistDetail == null &&
        uiState.activePlayerSession == null
    ) {
        BackHandler {
            viewModel.selectDestination(TvNavDestination.HOME)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(TempleObsidianElevated, TempleObsidian)
                )
            )
    ) {
        val isWideOrTvLayout = maxWidth >= 600.dp

        if (isWideOrTvLayout) {
            // Android TV Leanback NavigationDrawer Rail (collapses to 72dp, expands on D-pad focus)
            val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

            NavigationDrawer(
                drawerState = drawerState,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                drawerContent = {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .background(TempleObsidianElevated.copy(alpha = 0.96f))
                            .padding(horizontal = 12.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Brand Crest
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_ibd_icon_1798045408184),
                                contentDescription = "IBD Bhakti TV Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            if (drawerState.currentValue == DrawerValue.Open) {
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "IBD Bhakti TV",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TempleGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "@indianbhaktidhara",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Sandstone
                                    )
                                }
                            }
                        }

                        // Primary TV Navigation Items
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PrimaryNavEntries.dropLast(1).forEach { entry ->
                                val selected = uiState.activeDestination == entry.destination
                                NavigationDrawerItem(
                                    selected = selected,
                                    onClick = {
                                        viewModel.selectDestination(entry.destination)
                                        drawerState.setValue(DrawerValue.Closed)
                                    },
                                    leadingContent = {
                                        TvIcon(
                                            imageVector = if (selected) entry.selectedIcon else entry.unselectedIcon,
                                            contentDescription = entry.destination.label,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    },
                                    colors = NavigationDrawerItemDefaults.colors(
                                        containerColor = TempleObsidianElevated,
                                        contentColor = Sandstone,
                                        focusedContainerColor = SacredSaffron,
                                        focusedContentColor = TempleObsidian,
                                        selectedContainerColor = TempleSurfaceVariant,
                                        selectedContentColor = TempleGold,
                                        focusedSelectedContainerColor = TempleGold,
                                        focusedSelectedContentColor = TempleObsidian
                                    ),
                                    modifier = Modifier.testTag("nav_item_${entry.destination.name.lowercase()}")
                                ) {
                                    Text(
                                        text = entry.destination.label,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }

                        // Bottom Settings Item
                        val settingsEntry = PrimaryNavEntries.last()
                        val settingsSelected = uiState.activeDestination == TvNavDestination.SETTINGS
                        NavigationDrawerItem(
                            selected = settingsSelected,
                            onClick = {
                                viewModel.selectDestination(TvNavDestination.SETTINGS)
                                drawerState.setValue(DrawerValue.Closed)
                            },
                            leadingContent = {
                                TvIcon(
                                    imageVector = if (settingsSelected) settingsEntry.selectedIcon else settingsEntry.unselectedIcon,
                                    contentDescription = settingsEntry.destination.label,
                                    modifier = Modifier.size(22.dp)
                                )
                            },
                            colors = NavigationDrawerItemDefaults.colors(
                                containerColor = TempleObsidianElevated,
                                contentColor = Sandstone,
                                focusedContainerColor = SacredSaffron,
                                focusedContentColor = TempleObsidian,
                                selectedContainerColor = TempleSurfaceVariant,
                                selectedContentColor = TempleGold,
                                focusedSelectedContainerColor = TempleGold,
                                focusedSelectedContentColor = TempleObsidian
                            ),
                            modifier = Modifier.testTag("nav_item_settings")
                        ) {
                            Text(
                                text = settingsEntry.destination.label,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            ) {
                MainContentPane(
                    uiState = uiState,
                    watchHistory = watchHistory,
                    favorites = favorites,
                    preferences = preferences,
                    viewModel = viewModel
                )
            }
        } else {
            // Compact portrait fallback for phone previews
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    MainContentPane(
                        uiState = uiState,
                        watchHistory = watchHistory,
                        favorites = favorites,
                        preferences = preferences,
                        viewModel = viewModel
                    )
                }
                NavigationBar(
                    containerColor = TempleObsidianElevated,
                    modifier = Modifier.navigationBarsPadding()
                ) {
                    PrimaryNavEntries.take(5).forEach { entry ->
                        val selected = uiState.activeDestination == entry.destination
                        NavigationBarItem(
                            selected = selected,
                            onClick = { viewModel.selectDestination(entry.destination) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) entry.selectedIcon else entry.unselectedIcon,
                                    contentDescription = entry.destination.label
                                )
                            },
                            label = {
                                Text(
                                    text = entry.destination.label,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = TempleObsidian,
                                selectedTextColor = TempleGold,
                                indicatorColor = SacredSaffron,
                                unselectedIconColor = Sandstone,
                                unselectedTextColor = Sandstone
                            )
                        )
                    }
                }
            }
        }

        // Transient status toast banner
        AnimatedVisibility(
            visible = uiState.statusBannerMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(24.dp)
        ) {
            Surface(
                onClick = { viewModel.dismissBanner() },
                shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(14.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = TempleSurfaceVariant,
                    focusedContainerColor = TempleSurface
                ),
                border = ClickableSurfaceDefaults.border(
                    border = Border(
                        border = BorderStroke(1.dp, TempleBorderSubtle),
                        shape = RoundedCornerShape(14.dp)
                    )
                )
            ) {
                Text(
                    text = uiState.statusBannerMessage.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = TempleGold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }

        // Fullscreen HD Video & Shorts Player Overlay
        val playerSession = uiState.activePlayerSession
        if (playerSession != null) {
            val isFav = favorites.any { it.videoId == playerSession.video.videoId }
            TvPlayerOverlay(
                session = playerSession,
                isFavorite = isFav,
                qualityPreference = preferences.qualityPreference,
                autoplayNext = preferences.autoplayNext,
                onClose = viewModel::closePlayer,
                onPlayNext = viewModel::playNextInQueue,
                onPlayPrevious = viewModel::playPreviousInQueue,
                onSelectQueueVideo = { v -> viewModel.playVideo(v, playerSession.queue) },
                onToggleFavorite = viewModel::toggleFavorite,
                onCycleQuality = {
                    val entries = PlaybackQualityPreference.entries
                    val next = entries[(entries.indexOf(preferences.qualityPreference) + 1) % entries.size]
                    viewModel.setQualityPreference(next)
                },
                onSaveProgress = viewModel::recordPlaybackProgress
            )
        }
    }
}

@Composable
private fun MainContentPane(
    uiState: com.example.ui.viewmodel.MainUiState,
    watchHistory: List<com.example.data.model.WatchProgress>,
    favorites: List<com.example.data.model.FavoriteItem>,
    preferences: com.example.data.model.TvUserPreferences,
    viewModel: MainViewModel
) {
    val snapshot = (uiState.feedState as? ChannelFeedState.Ready)?.snapshot

    Crossfade(
        targetState = uiState.activeDestination,
        label = "tv_destination_crossfade",
        modifier = Modifier.fillMaxSize()
    ) { destination ->
        when (destination) {
            TvNavDestination.HOME -> when (val feed = uiState.feedState) {
                is ChannelFeedState.Loading -> TvLoadingCinemaState()
                is ChannelFeedState.Error -> TvErrorRecoveryState(
                    message = feed.message,
                    onRetry = { viewModel.refreshChannel() }
                )
                is ChannelFeedState.Ready -> HomeScreen(
                    snapshot = feed.snapshot,
                    watchHistory = watchHistory,
                    favorites = favorites,
                    isRefreshing = uiState.isRefreshing,
                    ambientSanctuaryBackdrop = preferences.ambientSanctuaryBackdrop,
                    onPlayVideo = viewModel::playVideo,
                    onOpenPlaylist = viewModel::openPlaylist,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onNavigateTo = viewModel::selectDestination,
                    onRefresh = { viewModel.refreshChannel() }
                )
            }

            TvNavDestination.VIDEOS -> when (val feed = uiState.feedState) {
                is ChannelFeedState.Loading -> TvLoadingCinemaState()
                is ChannelFeedState.Error -> TvErrorRecoveryState(
                    message = feed.message,
                    onRetry = { viewModel.refreshChannel() }
                )
                is ChannelFeedState.Ready -> VideosScreen(
                    snapshot = feed.snapshot,
                    selectedFilter = uiState.selectedVideoFilter,
                    watchHistory = watchHistory,
                    favorites = favorites,
                    isLoadingMore = uiState.isLoadingMoreVideos,
                    onSelectFilter = viewModel::selectVideoFilter,
                    onPlayVideo = viewModel::playVideo,
                    onLoadMore = viewModel::loadMoreVideos
                )
            }

            TvNavDestination.SHORTS -> when (val feed = uiState.feedState) {
                is ChannelFeedState.Loading -> TvLoadingCinemaState()
                is ChannelFeedState.Error -> TvErrorRecoveryState(
                    message = feed.message,
                    onRetry = { viewModel.refreshChannel() }
                )
                is ChannelFeedState.Ready -> ShortsScreen(
                    snapshot = feed.snapshot,
                    isLoadingMore = uiState.isLoadingMoreShorts,
                    onPlayShort = viewModel::playVideo,
                    onLoadMore = viewModel::loadMoreShorts
                )
            }

            TvNavDestination.PLAYLISTS -> when (val feed = uiState.feedState) {
                is ChannelFeedState.Loading -> TvLoadingCinemaState()
                is ChannelFeedState.Error -> TvErrorRecoveryState(
                    message = feed.message,
                    onRetry = { viewModel.refreshChannel() }
                )
                is ChannelFeedState.Ready -> PlaylistsScreen(
                    snapshot = feed.snapshot,
                    playlistDetail = uiState.playlistDetail,
                    favorites = favorites,
                    watchHistory = watchHistory,
                    onOpenPlaylist = viewModel::openPlaylist,
                    onClosePlaylistDetail = viewModel::closePlaylistDetail,
                    onPlayVideo = viewModel::playVideo
                )
            }

            TvNavDestination.LIBRARY -> MyBhaktiScreen(
                snapshot = snapshot,
                favorites = favorites,
                watchHistory = watchHistory,
                onPlayVideo = viewModel::playVideo,
                onClearHistory = viewModel::clearHistory
            )

            TvNavDestination.SEARCH -> SearchScreen(
                query = uiState.searchQuery,
                results = uiState.searchResults,
                isSearching = uiState.isSearching,
                favorites = favorites,
                onQueryChange = viewModel::updateSearchQuery,
                onSearchSubmit = viewModel::executeSearch,
                onPlayVideo = viewModel::playVideo
            )

            TvNavDestination.SETTINGS -> SettingsScreen(
                snapshot = snapshot,
                preferences = preferences,
                isApiKeyConfigured = uiState.isApiKeyConfigured,
                onSelectQuality = viewModel::setQualityPreference,
                onToggleAutoplay = viewModel::setAutoplayNext,
                onToggleAmbientBackdrop = viewModel::setAmbientBackdrop,
                onRefreshChannel = { viewModel.refreshChannel() },
                onClearCacheAndRefresh = viewModel::clearCacheAndRefresh
            )
        }
    }
}
