package com.example.data.repository

import com.example.BuildConfig
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedPlaylistEntity
import com.example.data.local.CachedVideoEntity
import com.example.data.local.ChannelCacheDao
import com.example.data.local.FavoriteVideoEntity
import com.example.data.local.LibraryDao
import com.example.data.local.TvPreferencesStore
import com.example.data.local.WatchHistoryEntity
import com.example.data.model.ChannelInfo
import com.example.data.model.ChannelSnapshot
import com.example.data.model.DevotionalPlaylist
import com.example.data.model.DevotionalVideo
import com.example.data.model.FavoriteItem
import com.example.data.model.PlaybackQualityPreference
import com.example.data.model.TvUserPreferences
import com.example.data.model.WatchProgress
import com.example.data.remote.YouTubeDataApiService
import com.example.data.remote.YouTubeFormatters
import com.example.data.remote.YouTubeWebChannelExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class ChannelRepository(
    private val apiService: YouTubeDataApiService,
    private val webExtractor: YouTubeWebChannelExtractor,
    private val cacheDao: ChannelCacheDao,
    private val libraryDao: LibraryDao,
    private val preferencesStore: TvPreferencesStore
) {
    companion object {
        const val CHANNEL_HANDLE = "@indianbhaktidhara"
        private const val CACHE_TTL_MS = 15 * 60 * 1000L // 15 minutes stale-while-revalidate
    }

    val watchHistoryFlow: Flow<List<WatchProgress>> =
        libraryDao.observeHistory().map { list -> list.map { it.toDomain() } }

    val favoritesFlow: Flow<List<FavoriteItem>> =
        libraryDao.observeFavorites().map { list -> list.map { it.toDomain() } }

    val preferencesFlow: Flow<TvUserPreferences> = preferencesStore.preferencesFlow

    fun observeIsFavorite(videoId: String): Flow<Boolean> =
        libraryDao.observeIsFavorite(videoId)

    private fun activeApiKey(): String? {
        val raw = BuildConfig.YOUTUBE_API_KEY.trim()
        return raw.takeIf { it.isNotEmpty() && it != "MY_YOUTUBE_API_KEY" }
    }

    fun isApiKeyConfigured(): Boolean = activeApiKey() != null

    suspend fun loadCachedSnapshot(): ChannelSnapshot? = withContext(Dispatchers.IO) {
        val channelEntity = cacheDao.getChannel() ?: return@withContext null
        val videos = cacheDao.getAllVideos()
        val playlists = cacheDao.getAllPlaylists()
        if (videos.isEmpty() && playlists.isEmpty()) return@withContext null

        val latest = videos.filter { it.categoryBucket == "LATEST" || (!it.isShort && !it.isLive) }
            .map { it.toDomain() }
        val popular = videos.filter { it.categoryBucket == "POPULAR" }
            .map { it.toDomain() }
            .ifEmpty { latest.take(15) }
        val shorts = videos.filter { it.isShort || it.categoryBucket == "SHORT" }
            .map { it.toDomain() }
        val live = videos.filter { it.isLive || it.categoryBucket == "LIVE" }
            .map { it.toDomain() }
        val domainPlaylists = playlists.map { it.toDomain() }

        ChannelSnapshot(
            channel = channelEntity.toDomain(),
            featuredVideos = (live + latest).distinctBy { it.videoId }.take(5),
            latestVideos = latest,
            popularVideos = popular,
            shorts = shorts,
            playlists = domainPlaylists,
            liveVideos = live,
            dataSourceLabel = "${channelEntity.dataSourceLabel} • Cached",
            isFromCache = true,
            lastUpdatedMillis = channelEntity.lastUpdatedMillis
        )
    }

    suspend fun isCacheFresh(): Boolean = withContext(Dispatchers.IO) {
        val cached = cacheDao.getChannel() ?: return@withContext false
        (System.currentTimeMillis() - cached.lastUpdatedMillis) < CACHE_TTL_MS
    }

    /**
     * Dynamically fetches all videos, shorts, and playlists for @indianbhaktidhara.
     * Uses YouTube Data API v3 when YOUTUBE_API_KEY is configured, and seamlessly falls back
     * to live YouTube channel web & Innertube extraction when no API key is present or quota fails.
     */
    suspend fun refreshChannel(forceWebFallback: Boolean = false): Result<ChannelSnapshot> =
        withContext(Dispatchers.IO) {
            runCatching {
                val apiKey = if (forceWebFallback) null else activeApiKey()
                val snapshot = if (apiKey != null) {
                    runCatching { fetchViaDataApiV3(apiKey) }
                        .getOrElse { webExtractor.fetchFullChannelSnapshot(CHANNEL_HANDLE) }
                } else {
                    webExtractor.fetchFullChannelSnapshot(CHANNEL_HANDLE)
                }

                if (snapshot.latestVideos.isEmpty() && snapshot.shorts.isEmpty() && snapshot.playlists.isEmpty()) {
                    throw IllegalStateException("No videos returned from $CHANNEL_HANDLE. Check network connection.")
                }

                persistSnapshotToCache(snapshot)
                snapshot
            }
        }

    private suspend fun fetchViaDataApiV3(apiKey: String): ChannelSnapshot = coroutineScope {
        val channelResp = apiService.getChannelByHandle(
            forHandle = CHANNEL_HANDLE,
            apiKey = apiKey
        )
        val item = channelResp.items.firstOrNull()
            ?: throw IllegalStateException("Channel $CHANNEL_HANDLE not found via Data API v3")

        val channelId = item.id
        val uploadsId = item.contentDetails?.relatedPlaylists?.uploads
            ?: if (channelId.startsWith("UC")) "UU" + channelId.drop(2) else ""
        val shortsPlaylistId = if (channelId.startsWith("UC")) "UUSH" + channelId.drop(2) else ""

        val channelInfo = ChannelInfo(
            channelId = channelId,
            handle = item.snippet?.customUrl ?: CHANNEL_HANDLE,
            title = item.snippet?.title?.ifBlank { "Indian Bhakti Dhara" } ?: "Indian Bhakti Dhara",
            description = item.snippet?.description.orEmpty(),
            avatarUrl = item.snippet?.thumbnails?.bestUrl().orEmpty(),
            bannerUrl = item.brandingSettings?.image?.bannerExternalUrl.orEmpty(),
            subscriberCountText = YouTubeFormatters.formatCount(
                item.statistics?.subscriberCount,
                "subscribers"
            ),
            videoCountText = YouTubeFormatters.formatCount(
                item.statistics?.videoCount,
                "videos"
            ),
            uploadsPlaylistId = uploadsId
        )

        val uploadsDeferred = async {
            if (uploadsId.isBlank()) emptyList<String>() to null
            else {
                val resp = apiService.getPlaylistItems(
                    playlistId = uploadsId,
                    maxResults = 50,
                    apiKey = apiKey
                )
                val ids = resp.items.mapNotNull {
                    it.contentDetails?.videoId ?: it.snippet?.resourceId?.videoId
                }
                ids to resp.nextPageToken
            }
        }

        val shortsDeferred = async {
            if (shortsPlaylistId.isBlank()) emptyList<String>() to null
            else runCatching {
                val resp = apiService.getPlaylistItems(
                    playlistId = shortsPlaylistId,
                    maxResults = 50,
                    apiKey = apiKey
                )
                val ids = resp.items.mapNotNull {
                    it.contentDetails?.videoId ?: it.snippet?.resourceId?.videoId
                }
                ids to resp.nextPageToken
            }.getOrDefault(emptyList<String>() to null)
        }

        val playlistsDeferred = async {
            runCatching {
                val resp = apiService.getChannelPlaylists(
                    channelId = channelId,
                    maxResults = 50,
                    apiKey = apiKey
                )
                val items = resp.items.mapIndexed { index, pl ->
                    val count = pl.contentDetails?.itemCount ?: 0
                    DevotionalPlaylist(
                        playlistId = pl.id,
                        title = pl.snippet?.title.orEmpty(),
                        description = pl.snippet?.description.orEmpty(),
                        thumbnailUrl = pl.snippet?.thumbnails?.bestUrl().orEmpty(),
                        videoCountText = if (count > 0) "$count videos" else "",
                        videoCount = count,
                        orderIndex = index
                    )
                }
                items to resp.nextPageToken
            }.getOrDefault(emptyList<DevotionalPlaylist>() to null)
        }

        val (uploadIds, nextPageToken) = uploadsDeferred.await()
        val (shortIdsList, shortsNextToken) = shortsDeferred.await()
        val knownShortIds = shortIdsList.toSet()
        val (playlists, playlistsNextToken) = playlistsDeferred.await()

        val allIds = (uploadIds + shortIdsList).distinct()
        val detailedVideos = fetchVideoDetailsBatched(allIds, knownShortIds, apiKey)

        val shorts = detailedVideos.filter { it.isShort }.mapIndexed { i, v -> v.copy(orderIndex = i) }
        val standardVideos = detailedVideos.filter { !it.isShort }.mapIndexed { i, v -> v.copy(orderIndex = i) }
        val liveVideos = standardVideos.filter { it.isLive }
        val popular = standardVideos.sortedByDescending {
            Regex("""[\d.]+""").find(it.viewCountText)?.value?.toDoubleOrNull() ?: 0.0
        }.take(30)

        ChannelSnapshot(
            channel = channelInfo,
            featuredVideos = (liveVideos + standardVideos).distinctBy { it.videoId }.take(5),
            latestVideos = standardVideos,
            popularVideos = popular,
            shorts = shorts,
            playlists = playlists,
            liveVideos = liveVideos,
            dataSourceLabel = "YouTube Data API v3 ($CHANNEL_HANDLE)",
            isFromCache = false,
            lastUpdatedMillis = System.currentTimeMillis(),
            videosContinuation = nextPageToken,
            shortsContinuation = shortsNextToken,
            playlistsContinuation = playlistsNextToken
        )
    }

    private suspend fun fetchVideoDetailsBatched(
        ids: List<String>,
        knownShortIds: Set<String>,
        apiKey: String
    ): List<DevotionalVideo> {
        if (ids.isEmpty()) return emptyList()
        val result = mutableListOf<DevotionalVideo>()
        ids.chunked(50).forEach { batch ->
            val resp = apiService.getVideosDetails(
                videoIds = batch.joinToString(","),
                apiKey = apiKey
            )
            resp.items.forEachIndexed { idx, v ->
                val durationSec = YouTubeFormatters.parseIsoDurationSeconds(v.contentDetails?.duration)
                val title = v.snippet?.title.orEmpty()
                val isLive = v.snippet?.liveBroadcastContent == "live"
                val isShort = v.id in knownShortIds ||
                    title.contains("#short", ignoreCase = true) ||
                    (!isLive && durationSec in 1..60)
                val views = YouTubeFormatters.formatCount(v.statistics?.viewCount, "views")
                val published = YouTubeFormatters.formatPublishedDate(v.snippet?.publishedAt)
                val thumb = v.snippet?.thumbnails?.bestUrl()
                    ?.ifBlank { "https://i.ytimg.com/vi/${v.id}/hqdefault.jpg" }
                    ?: "https://i.ytimg.com/vi/${v.id}/hqdefault.jpg"

                result += DevotionalVideo(
                    videoId = v.id,
                    title = title,
                    description = v.snippet?.description.orEmpty(),
                    thumbnailUrl = thumb,
                    highResThumbnailUrl = v.snippet?.thumbnails?.maxres?.url
                        ?: "https://i.ytimg.com/vi/${v.id}/maxresdefault.jpg",
                    durationText = when {
                        isLive -> "LIVE"
                        isShort -> "SHORT"
                        else -> YouTubeFormatters.formatDurationSeconds(durationSec)
                    },
                    durationSeconds = durationSec,
                    viewCountText = views,
                    publishedText = published,
                    isShort = isShort,
                    isLive = isLive,
                    orderIndex = idx
                )
            }
        }
        return result
    }

    suspend fun loadMoreVideos(
        current: ChannelSnapshot,
        isShorts: Boolean
    ): Pair<List<DevotionalVideo>, String?> = withContext(Dispatchers.IO) {
        val token = if (isShorts) current.shortsContinuation else current.videosContinuation
        if (token.isNullOrBlank()) return@withContext emptyList<DevotionalVideo>() to null

        val apiKey = activeApiKey()
        val useApiV3 = apiKey != null && !current.dataSourceLabel.contains("Live Channel")
        if (useApiV3 && apiKey != null) {
            val targetPlaylistId = if (isShorts) {
                current.channel.channelId.takeIf { it.startsWith("UC") }?.let { "UUSH" + it.drop(2) }.orEmpty()
            } else {
                current.channel.uploadsPlaylistId
            }
            if (targetPlaylistId.isNotBlank()) {
                return@withContext runCatching {
                    val resp = apiService.getPlaylistItems(
                        playlistId = targetPlaylistId,
                        maxResults = 50,
                        pageToken = token,
                        apiKey = apiKey
                    )
                    val ids = resp.items.mapNotNull {
                        it.contentDetails?.videoId ?: it.snippet?.resourceId?.videoId
                    }
                    val items = fetchVideoDetailsBatched(
                        ids = ids,
                        knownShortIds = if (isShorts) ids.toSet() else emptySet(),
                        apiKey = apiKey
                    ).let { list ->
                        if (isShorts) list.map { it.copy(isShort = true) } else list.filter { !it.isShort }
                    }
                    items to resp.nextPageToken
                }.getOrElse {
                    webExtractor.fetchMoreItems(token, isShorts)
                }
            }
        }
        webExtractor.fetchMoreItems(token, isShorts)
    }

    suspend fun loadMorePlaylists(current: ChannelSnapshot): Pair<List<DevotionalPlaylist>, String?> =
        withContext(Dispatchers.IO) {
            val token = current.playlistsContinuation
            if (token.isNullOrBlank()) return@withContext emptyList<DevotionalPlaylist>() to null

            val apiKey = activeApiKey()
            val useApiV3 = apiKey != null && !current.dataSourceLabel.contains("Live Channel")
            if (useApiV3 && apiKey != null && current.channel.channelId.isNotBlank()) {
                return@withContext runCatching {
                    val resp = apiService.getChannelPlaylists(
                        channelId = current.channel.channelId,
                        maxResults = 50,
                        pageToken = token,
                        apiKey = apiKey
                    )
                    val items = resp.items.mapIndexed { index, pl ->
                        val count = pl.contentDetails?.itemCount ?: 0
                        DevotionalPlaylist(
                            playlistId = pl.id,
                            title = pl.snippet?.title.orEmpty(),
                            description = pl.snippet?.description.orEmpty(),
                            thumbnailUrl = pl.snippet?.thumbnails?.bestUrl().orEmpty(),
                            videoCountText = if (count > 0) "$count videos" else "",
                            videoCount = count,
                            orderIndex = current.playlists.size + index
                        )
                    }
                    items to resp.nextPageToken
                }.getOrElse {
                    webExtractor.fetchMorePlaylists(token)
                }
            }
            webExtractor.fetchMorePlaylists(token)
        }

    /**
     * Automatically paginates remaining Videos, Shorts, and Playlists pages in the background
     * so the full @indianbhaktidhara channel catalog is available without manual pagination.
     */
    suspend fun syncRemainingChannelPages(
        initial: ChannelSnapshot,
        maxPagesPerTab: Int = 20,
        onProgress: suspend (ChannelSnapshot) -> Unit
    ): ChannelSnapshot = withContext(Dispatchers.IO) {
        var current = initial

        // 1. Paginate all remaining Videos
        var videoPages = 0
        while (!current.videosContinuation.isNullOrBlank() && videoPages < maxPagesPerTab) {
            val prevToken = current.videosContinuation
            val (more, nextToken) = runCatching { loadMoreVideos(current, isShorts = false) }
                .getOrDefault(emptyList<DevotionalVideo>() to null)
            if (more.isEmpty() && nextToken == prevToken) break
            val mergedVideos = (current.latestVideos + more)
                .distinctBy { it.videoId }
                .mapIndexed { idx, v -> v.copy(orderIndex = idx) }
            val mergedPopular = mergedVideos
                .sortedByDescending { Regex("""[\d.]+""").find(it.viewCountText)?.value?.toDoubleOrNull() ?: 0.0 }
                .take(30)
            current = current.copy(
                latestVideos = mergedVideos,
                popularVideos = mergedPopular,
                videosContinuation = if (nextToken == prevToken) null else nextToken
            )
            onProgress(current)
            videoPages++
        }

        // 2. Paginate all remaining Shorts
        var shortPages = 0
        while (!current.shortsContinuation.isNullOrBlank() && shortPages < maxPagesPerTab) {
            val prevToken = current.shortsContinuation
            val (more, nextToken) = runCatching { loadMoreVideos(current, isShorts = true) }
                .getOrDefault(emptyList<DevotionalVideo>() to null)
            if (more.isEmpty() && nextToken == prevToken) break
            val mergedShorts = (current.shorts + more)
                .distinctBy { it.videoId }
                .mapIndexed { idx, v -> v.copy(isShort = true, orderIndex = idx) }
            current = current.copy(
                shorts = mergedShorts,
                shortsContinuation = if (nextToken == prevToken) null else nextToken
            )
            onProgress(current)
            shortPages++
        }

        // 3. Paginate all remaining Playlists
        var playlistPages = 0
        while (!current.playlistsContinuation.isNullOrBlank() && playlistPages < maxPagesPerTab) {
            val prevToken = current.playlistsContinuation
            val (more, nextToken) = runCatching { loadMorePlaylists(current) }
                .getOrDefault(emptyList<DevotionalPlaylist>() to null)
            if (more.isEmpty() && nextToken == prevToken) break
            val mergedPlaylists = (current.playlists + more)
                .distinctBy { it.playlistId }
                .mapIndexed { idx, p -> p.copy(orderIndex = idx) }
            current = current.copy(
                playlists = mergedPlaylists,
                playlistsContinuation = if (nextToken == prevToken) null else nextToken
            )
            onProgress(current)
            playlistPages++
        }

        persistSnapshotToCache(current)
        current
    }

    suspend fun loadPlaylistVideos(playlistId: String): Result<List<DevotionalVideo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val apiKey = activeApiKey()
                if (apiKey != null) {
                    runCatching {
                        val allIds = mutableListOf<String>()
                        var nextToken: String? = null
                        var pages = 0
                        do {
                            val resp = apiService.getPlaylistItems(
                                playlistId = playlistId,
                                maxResults = 50,
                                pageToken = nextToken,
                                apiKey = apiKey
                            )
                            allIds += resp.items.mapNotNull {
                                it.contentDetails?.videoId ?: it.snippet?.resourceId?.videoId
                            }
                            nextToken = resp.nextPageToken
                            pages++
                        } while (!nextToken.isNullOrBlank() && pages < 10)

                        fetchVideoDetailsBatched(allIds.distinct(), emptySet(), apiKey)
                            .mapIndexed { idx, v -> v.copy(playlistId = playlistId, orderIndex = idx) }
                    }.getOrElse {
                        webExtractor.fetchPlaylistVideos(playlistId)
                    }
                } else {
                    webExtractor.fetchPlaylistVideos(playlistId)
                }
            }
        }

    suspend fun searchChannel(
        query: String,
        channelId: String,
        cachedSnapshot: ChannelSnapshot
    ): List<DevotionalVideo> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()

        val localMatches = (cachedSnapshot.latestVideos + cachedSnapshot.shorts)
            .distinctBy { it.videoId }
            .filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.description.contains(trimmed, ignoreCase = true)
            }

        val apiKey = activeApiKey()
        val remoteMatches = if (apiKey != null && channelId.isNotBlank()) {
            runCatching {
                val resp = apiService.searchChannelVideos(
                    channelId = channelId,
                    query = trimmed,
                    apiKey = apiKey
                )
                val ids = resp.items.mapNotNull { it.id?.videoId }
                fetchVideoDetailsBatched(ids, emptySet(), apiKey)
            }.getOrElse {
                runCatching { webExtractor.searchChannel(CHANNEL_HANDLE, trimmed) }.getOrDefault(emptyList())
            }
        } else {
            runCatching { webExtractor.searchChannel(CHANNEL_HANDLE, trimmed) }.getOrDefault(emptyList())
        }

        (remoteMatches + localMatches).distinctBy { it.videoId }
    }

    private suspend fun persistSnapshotToCache(snapshot: ChannelSnapshot) {
        cacheDao.upsertChannel(
            CachedChannelEntity(
                handle = snapshot.channel.handle,
                channelId = snapshot.channel.channelId,
                title = snapshot.channel.title,
                description = snapshot.channel.description,
                avatarUrl = snapshot.channel.avatarUrl,
                bannerUrl = snapshot.channel.bannerUrl,
                subscriberCountText = snapshot.channel.subscriberCountText,
                videoCountText = snapshot.channel.videoCountText,
                uploadsPlaylistId = snapshot.channel.uploadsPlaylistId,
                dataSourceLabel = snapshot.dataSourceLabel,
                lastUpdatedMillis = snapshot.lastUpdatedMillis
            )
        )

        val videoEntities = mutableListOf<CachedVideoEntity>()
        snapshot.latestVideos.forEachIndexed { idx, v ->
            videoEntities += v.toEntity(bucket = "LATEST", index = idx)
        }
        snapshot.shorts.forEachIndexed { idx, v ->
            videoEntities += v.toEntity(bucket = "SHORT", index = 10_000 + idx)
        }
        snapshot.liveVideos.forEachIndexed { idx, v ->
            videoEntities += v.toEntity(bucket = "LIVE", index = 20_000 + idx)
        }
        val dedupEntities = videoEntities.distinctBy { it.videoId }
        if (dedupEntities.isNotEmpty()) {
            cacheDao.clearVideos()
            cacheDao.insertVideos(dedupEntities)
        }

        if (snapshot.playlists.isNotEmpty()) {
            cacheDao.clearPlaylists()
            cacheDao.insertPlaylists(
                snapshot.playlists.mapIndexed { idx, p ->
                    CachedPlaylistEntity(
                        playlistId = p.playlistId,
                        title = p.title,
                        description = p.description,
                        thumbnailUrl = p.thumbnailUrl,
                        videoCountText = p.videoCountText,
                        videoCount = p.videoCount,
                        orderIndex = idx
                    )
                }
            )
        }
    }

    private fun DevotionalVideo.toEntity(bucket: String, index: Int) = CachedVideoEntity(
        videoId = videoId,
        title = title,
        description = description,
        thumbnailUrl = thumbnailUrl,
        highResThumbnailUrl = highResThumbnailUrl,
        durationText = durationText,
        durationSeconds = durationSeconds,
        viewCountText = viewCountText,
        publishedText = publishedText,
        isShort = isShort,
        isLive = isLive,
        categoryBucket = bucket,
        orderIndex = index
    )

    suspend fun getSavedPositionSeconds(videoId: String): Int =
        withContext(Dispatchers.IO) {
            libraryDao.getWatchProgress(videoId)?.positionSeconds ?: 0
        }

    suspend fun recordWatchProgress(
        video: DevotionalVideo,
        positionSeconds: Int,
        durationSeconds: Int
    ) = withContext(Dispatchers.IO) {
        libraryDao.upsertHistory(
            WatchHistoryEntity(
                videoId = video.videoId,
                title = video.title,
                thumbnailUrl = video.thumbnailUrl,
                durationText = video.durationText,
                isShort = video.isShort,
                positionSeconds = positionSeconds,
                durationSeconds = if (durationSeconds > 0) durationSeconds else video.durationSeconds,
                watchedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleFavorite(video: DevotionalVideo, currentlyFavorite: Boolean) =
        withContext(Dispatchers.IO) {
            if (currentlyFavorite) {
                libraryDao.deleteFavorite(video.videoId)
            } else {
                libraryDao.insertFavorite(
                    FavoriteVideoEntity(
                        videoId = video.videoId,
                        title = video.title,
                        thumbnailUrl = video.thumbnailUrl,
                        durationText = video.durationText,
                        isShort = video.isShort,
                        savedAtMillis = System.currentTimeMillis()
                    )
                )
            }
        }

    suspend fun clearWatchHistory() = withContext(Dispatchers.IO) {
        libraryDao.clearHistory()
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        cacheDao.clearVideos()
        cacheDao.clearPlaylists()
    }

    suspend fun setPreferredQuality(quality: PlaybackQualityPreference) =
        preferencesStore.setQuality(quality)

    suspend fun setAutoplayNext(enabled: Boolean) =
        preferencesStore.setAutoplayNext(enabled)

    suspend fun setAmbientBackdrop(enabled: Boolean) =
        preferencesStore.setAmbientBackdrop(enabled)
}
