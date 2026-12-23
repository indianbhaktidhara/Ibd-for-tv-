package com.example.data.model

data class ChannelInfo(
    val channelId: String = "",
    val handle: String = "@indianbhaktidhara",
    val title: String = "Indian Bhakti Dhara",
    val description: String = "Sacred Aartis, Soulful Bhajans, Mantras & Devotional Shorts",
    val avatarUrl: String = "",
    val bannerUrl: String = "",
    val subscriberCountText: String = "",
    val videoCountText: String = "",
    val uploadsPlaylistId: String = ""
)

data class DevotionalVideo(
    val videoId: String,
    val title: String,
    val description: String = "",
    val thumbnailUrl: String,
    val highResThumbnailUrl: String = thumbnailUrl,
    val durationText: String = "",
    val durationSeconds: Int = 0,
    val viewCountText: String = "",
    val publishedText: String = "",
    val isShort: Boolean = false,
    val isLive: Boolean = false,
    val playlistId: String = "",
    val orderIndex: Int = 0
)

data class DevotionalPlaylist(
    val playlistId: String,
    val title: String,
    val description: String = "",
    val thumbnailUrl: String,
    val videoCountText: String = "",
    val videoCount: Int = 0,
    val orderIndex: Int = 0
)

data class WatchProgress(
    val videoId: String,
    val title: String,
    val thumbnailUrl: String,
    val durationText: String,
    val isShort: Boolean,
    val positionSeconds: Int,
    val durationSeconds: Int,
    val watchedAtMillis: Long
) {
    val progressFraction: Float
        get() = if (durationSeconds > 0) {
            (positionSeconds.toFloat() / durationSeconds.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

data class FavoriteItem(
    val videoId: String,
    val title: String,
    val thumbnailUrl: String,
    val durationText: String,
    val isShort: Boolean,
    val savedAtMillis: Long
)

data class ChannelSnapshot(
    val channel: ChannelInfo = ChannelInfo(),
    val featuredVideos: List<DevotionalVideo> = emptyList(),
    val latestVideos: List<DevotionalVideo> = emptyList(),
    val popularVideos: List<DevotionalVideo> = emptyList(),
    val shorts: List<DevotionalVideo> = emptyList(),
    val playlists: List<DevotionalPlaylist> = emptyList(),
    val liveVideos: List<DevotionalVideo> = emptyList(),
    val dataSourceLabel: String = "",
    val isFromCache: Boolean = false,
    val lastUpdatedMillis: Long = 0L,
    val videosContinuation: String? = null,
    val shortsContinuation: String? = null,
    val playlistsContinuation: String? = null
)

enum class PlaybackQualityPreference(val label: String, val ytQualityCode: String) {
    AUTO("Auto (Best Available)", "default"),
    HD_1080("1080p Full HD", "hd1080"),
    HD_720("720p HD", "hd720")
}

data class TvUserPreferences(
    val qualityPreference: PlaybackQualityPreference = PlaybackQualityPreference.HD_1080,
    val autoplayNext: Boolean = true,
    val ambientSanctuaryBackdrop: Boolean = true
)
