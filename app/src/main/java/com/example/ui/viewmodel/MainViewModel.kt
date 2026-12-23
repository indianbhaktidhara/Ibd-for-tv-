package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.ChannelSnapshot
import com.example.data.model.DevotionalPlaylist
import com.example.data.model.DevotionalVideo
import com.example.data.model.FavoriteItem
import com.example.data.model.PlaybackQualityPreference
import com.example.data.model.TvUserPreferences
import com.example.data.model.WatchProgress
import com.example.data.repository.ChannelRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TvNavDestination(val label: String) {
    HOME("Home"),
    VIDEOS("Videos"),
    SHORTS("Shorts"),
    PLAYLISTS("Playlists"),
    LIBRARY("My Bhakti"),
    SEARCH("Search"),
    SETTINGS("Settings")
}

enum class VideoSortFilter(val label: String) {
    ALL("All Videos"),
    LATEST("Latest"),
    POPULAR("Most Popular"),
    AARTI_BHAJAN("Aarti & Bhajan"),
    KATHA_MANTRA("Mantra & Katha")
}

sealed interface ChannelFeedState {
    data object Loading : ChannelFeedState
    data class Ready(val snapshot: ChannelSnapshot) : ChannelFeedState
    data class Error(val message: String) : ChannelFeedState
}

data class PlaylistDetailState(
    val playlist: DevotionalPlaylist,
    val videos: List<DevotionalVideo> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

data class PlayerSession(
    val video: DevotionalVideo,
    val queue: List<DevotionalVideo>,
    val currentIndex: Int,
    val startPositionSeconds: Int = 0
)

data class MainUiState(
    val activeDestination: TvNavDestination = TvNavDestination.HOME,
    val feedState: ChannelFeedState = ChannelFeedState.Loading,
    val isRefreshing: Boolean = false,
    val isLoadingMoreVideos: Boolean = false,
    val isLoadingMoreShorts: Boolean = false,
    val selectedVideoFilter: VideoSortFilter = VideoSortFilter.ALL,
    val playlistDetail: PlaylistDetailState? = null,
    val searchQuery: String = "",
    val searchResults: List<DevotionalVideo> = emptyList(),
    val isSearching: Boolean = false,
    val activePlayerSession: PlayerSession? = null,
    val statusBannerMessage: String? = null,
    val isApiKeyConfigured: Boolean = false
)

class MainViewModel(
    private val repository: ChannelRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MainUiState(isApiKeyConfigured = repository.isApiKeyConfigured())
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val watchHistory: StateFlow<List<WatchProgress>> = repository.watchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favorites: StateFlow<List<FavoriteItem>> = repository.favoritesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val userPreferences: StateFlow<TvUserPreferences> = repository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TvUserPreferences())

    private var searchJob: Job? = null

    init {
        loadInitialChannelData()
    }

    private fun loadInitialChannelData() {
        viewModelScope.launch {
            val cached = repository.loadCachedSnapshot()
            if (cached != null) {
                _uiState.update { it.copy(feedState = ChannelFeedState.Ready(cached)) }
            }
            if (cached == null || !repository.isCacheFresh()) {
                refreshChannel(showBannerOnFailure = cached != null)
            }
        }
    }

    private var fullSyncJob: Job? = null

    fun refreshChannel(showBannerOnFailure: Boolean = true) {
        fullSyncJob?.cancel()
        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isRefreshing = true,
                    statusBannerMessage = null,
                    feedState = if (state.feedState is ChannelFeedState.Error) ChannelFeedState.Loading else state.feedState
                )
            }
            val result = repository.refreshChannel()
            result.onSuccess { fresh ->
                _uiState.update {
                    it.copy(
                        feedState = ChannelFeedState.Ready(fresh),
                        isRefreshing = false,
                        statusBannerMessage = null
                    )
                }
                if (!fresh.videosContinuation.isNullOrBlank() ||
                    !fresh.shortsContinuation.isNullOrBlank() ||
                    !fresh.playlistsContinuation.isNullOrBlank()
                ) {
                    fullSyncJob = viewModelScope.launch {
                        repository.syncRemainingChannelPages(fresh) { updatedSnapshot ->
                            _uiState.update { current ->
                                if (current.feedState is ChannelFeedState.Ready) {
                                    current.copy(feedState = ChannelFeedState.Ready(updatedSnapshot))
                                } else current
                            }
                        }
                    }
                }
            }.onFailure { err ->
                _uiState.update { current ->
                    val hasReady = current.feedState is ChannelFeedState.Ready
                    current.copy(
                        isRefreshing = false,
                        feedState = if (hasReady) current.feedState else ChannelFeedState.Error(
                            err.localizedMessage ?: "Unable to connect to @indianbhaktidhara"
                        ),
                        statusBannerMessage = if (hasReady && showBannerOnFailure) {
                            "Showing cached channel library • Offline or rate-limited"
                        } else null
                    )
                }
            }
        }
    }

    fun selectDestination(destination: TvNavDestination) {
        _uiState.update {
            it.copy(
                activeDestination = destination,
                playlistDetail = if (destination != TvNavDestination.PLAYLISTS) null else it.playlistDetail
            )
        }
    }

    fun selectVideoFilter(filter: VideoSortFilter) {
        _uiState.update { it.copy(selectedVideoFilter = filter) }
    }

    fun loadMoreVideos() {
        val ready = _uiState.value.feedState as? ChannelFeedState.Ready ?: return
        if (_uiState.value.isLoadingMoreVideos || ready.snapshot.videosContinuation.isNullOrBlank()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreVideos = true) }
            val (more, nextToken) = repository.loadMoreVideos(ready.snapshot, isShorts = false)
            _uiState.update { state ->
                val cur = (state.feedState as? ChannelFeedState.Ready)?.snapshot ?: return@update state
                val merged = (cur.latestVideos + more).distinctBy { it.videoId }
                state.copy(
                    isLoadingMoreVideos = false,
                    feedState = ChannelFeedState.Ready(
                        cur.copy(
                            latestVideos = merged,
                            videosContinuation = nextToken
                        )
                    )
                )
            }
        }
    }

    fun loadMoreShorts() {
        val ready = _uiState.value.feedState as? ChannelFeedState.Ready ?: return
        if (_uiState.value.isLoadingMoreShorts || ready.snapshot.shortsContinuation.isNullOrBlank()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreShorts = true) }
            val (more, nextToken) = repository.loadMoreVideos(ready.snapshot, isShorts = true)
            _uiState.update { state ->
                val cur = (state.feedState as? ChannelFeedState.Ready)?.snapshot ?: return@update state
                val merged = (cur.shorts + more).distinctBy { it.videoId }
                state.copy(
                    isLoadingMoreShorts = false,
                    feedState = ChannelFeedState.Ready(
                        cur.copy(
                            shorts = merged,
                            shortsContinuation = nextToken
                        )
                    )
                )
            }
        }
    }

    fun openPlaylist(playlist: DevotionalPlaylist) {
        _uiState.update {
            it.copy(
                activeDestination = TvNavDestination.PLAYLISTS,
                playlistDetail = PlaylistDetailState(playlist = playlist, isLoading = true)
            )
        }
        viewModelScope.launch {
            val result = repository.loadPlaylistVideos(playlist.playlistId)
            result.onSuccess { videos ->
                _uiState.update { state ->
                    state.copy(
                        playlistDetail = PlaylistDetailState(
                            playlist = playlist,
                            videos = videos,
                            isLoading = false
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        playlistDetail = PlaylistDetailState(
                            playlist = playlist,
                            isLoading = false,
                            error = err.localizedMessage ?: "Failed to load playlist videos"
                        )
                    )
                }
            }
        }
    }

    fun closePlaylistDetail() {
        _uiState.update { it.copy(playlistDetail = null) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            kotlinx.coroutines.delay(350)
            executeSearch(query)
        }
    }

    fun executeSearch(query: String = _uiState.value.searchQuery) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        val snapshot = (_uiState.value.feedState as? ChannelFeedState.Ready)?.snapshot ?: ChannelSnapshot()
        viewModelScope.launch {
            _uiState.update { it.copy(searchQuery = trimmed, isSearching = true) }
            val results = repository.searchChannel(trimmed, snapshot.channel.channelId, snapshot)
            _uiState.update { it.copy(searchResults = results, isSearching = false) }
        }
    }

    fun playVideo(video: DevotionalVideo, queue: List<DevotionalVideo>) {
        val normalizedQueue = queue.ifEmpty { listOf(video) }
        val index = normalizedQueue.indexOfFirst { it.videoId == video.videoId }.coerceAtLeast(0)
        viewModelScope.launch {
            val savedPos = if (video.isShort || video.isLive) 0
            else repository.getSavedPositionSeconds(video.videoId)
            _uiState.update {
                it.copy(
                    activePlayerSession = PlayerSession(
                        video = video,
                        queue = normalizedQueue,
                        currentIndex = index,
                        startPositionSeconds = savedPos
                    )
                )
            }
        }
    }

    fun playNextInQueue() {
        val session = _uiState.value.activePlayerSession ?: return
        val nextIndex = session.currentIndex + 1
        if (nextIndex < session.queue.size) {
            val nextVideo = session.queue[nextIndex]
            _uiState.update {
                it.copy(
                    activePlayerSession = session.copy(
                        video = nextVideo,
                        currentIndex = nextIndex,
                        startPositionSeconds = 0
                    )
                )
            }
        }
    }

    fun playPreviousInQueue() {
        val session = _uiState.value.activePlayerSession ?: return
        val prevIndex = session.currentIndex - 1
        if (prevIndex >= 0) {
            val prevVideo = session.queue[prevIndex]
            _uiState.update {
                it.copy(
                    activePlayerSession = session.copy(
                        video = prevVideo,
                        currentIndex = prevIndex,
                        startPositionSeconds = 0
                    )
                )
            }
        }
    }

    fun closePlayer() {
        _uiState.update { it.copy(activePlayerSession = null) }
    }

    fun recordPlaybackProgress(video: DevotionalVideo, positionSec: Int, durationSec: Int) {
        viewModelScope.launch {
            repository.recordWatchProgress(video, positionSec, durationSec)
        }
    }

    fun toggleFavorite(video: DevotionalVideo) {
        val isFav = favorites.value.any { it.videoId == video.videoId }
        viewModelScope.launch {
            repository.toggleFavorite(video, currentlyFavorite = isFav)
        }
    }

    fun setQualityPreference(quality: PlaybackQualityPreference) {
        viewModelScope.launch { repository.setPreferredQuality(quality) }
    }

    fun setAutoplayNext(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoplayNext(enabled) }
    }

    fun setAmbientBackdrop(enabled: Boolean) {
        viewModelScope.launch { repository.setAmbientBackdrop(enabled) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearWatchHistory()
            _uiState.update { it.copy(statusBannerMessage = "Watch history cleared") }
        }
    }

    fun clearCacheAndRefresh() {
        viewModelScope.launch {
            repository.clearCache()
            refreshChannel(showBannerOnFailure = true)
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    class Factory(private val repository: ChannelRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
