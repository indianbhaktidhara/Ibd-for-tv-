package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

interface YouTubeDataApiService {

    @GET("youtube/v3/channels")
    suspend fun getChannelByHandle(
        @Query("part") part: String = "snippet,contentDetails,statistics,brandingSettings",
        @Query("forHandle") forHandle: String,
        @Query("key") apiKey: String
    ): YtChannelsResponse

    @GET("youtube/v3/playlistItems")
    suspend fun getPlaylistItems(
        @Query("part") part: String = "snippet,contentDetails",
        @Query("playlistId") playlistId: String,
        @Query("maxResults") maxResults: Int = 50,
        @Query("pageToken") pageToken: String? = null,
        @Query("key") apiKey: String
    ): YtPlaylistItemsResponse

    @GET("youtube/v3/videos")
    suspend fun getVideosDetails(
        @Query("part") part: String = "snippet,contentDetails,statistics",
        @Query("id") videoIds: String,
        @Query("key") apiKey: String
    ): YtVideosResponse

    @GET("youtube/v3/playlists")
    suspend fun getChannelPlaylists(
        @Query("part") part: String = "snippet,contentDetails",
        @Query("channelId") channelId: String,
        @Query("maxResults") maxResults: Int = 50,
        @Query("pageToken") pageToken: String? = null,
        @Query("key") apiKey: String
    ): YtPlaylistsResponse

    @GET("youtube/v3/search")
    suspend fun searchChannelVideos(
        @Query("part") part: String = "snippet",
        @Query("channelId") channelId: String,
        @Query("q") query: String,
        @Query("type") type: String = "video",
        @Query("maxResults") maxResults: Int = 25,
        @Query("key") apiKey: String
    ): YtSearchResponse
}

@JsonClass(generateAdapter = true)
data class YtThumbnails(
    val default: YtThumbnail? = null,
    val medium: YtThumbnail? = null,
    val high: YtThumbnail? = null,
    val standard: YtThumbnail? = null,
    val maxres: YtThumbnail? = null
) {
    fun bestUrl(): String =
        maxres?.url ?: standard?.url ?: high?.url ?: medium?.url ?: default?.url ?: ""
}

@JsonClass(generateAdapter = true)
data class YtThumbnail(
    val url: String = "",
    val width: Int? = null,
    val height: Int? = null
)

@JsonClass(generateAdapter = true)
data class YtChannelsResponse(
    val items: List<YtChannelItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YtChannelItem(
    val id: String = "",
    val snippet: YtChannelSnippet? = null,
    val contentDetails: YtChannelContentDetails? = null,
    val statistics: YtChannelStatistics? = null,
    val brandingSettings: YtBrandingSettings? = null
)

@JsonClass(generateAdapter = true)
data class YtChannelSnippet(
    val title: String = "",
    val description: String = "",
    val customUrl: String? = null,
    val thumbnails: YtThumbnails? = null
)

@JsonClass(generateAdapter = true)
data class YtChannelContentDetails(
    val relatedPlaylists: YtRelatedPlaylists? = null
)

@JsonClass(generateAdapter = true)
data class YtRelatedPlaylists(
    val uploads: String? = null
)

@JsonClass(generateAdapter = true)
data class YtChannelStatistics(
    val subscriberCount: String? = null,
    val videoCount: String? = null,
    val viewCount: String? = null
)

@JsonClass(generateAdapter = true)
data class YtBrandingSettings(
    val image: YtBrandingImage? = null
)

@JsonClass(generateAdapter = true)
data class YtBrandingImage(
    val bannerExternalUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class YtPlaylistItemsResponse(
    val nextPageToken: String? = null,
    val items: List<YtPlaylistItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YtPlaylistItem(
    val snippet: YtPlaylistItemSnippet? = null,
    val contentDetails: YtPlaylistItemContentDetails? = null
)

@JsonClass(generateAdapter = true)
data class YtPlaylistItemSnippet(
    val title: String = "",
    val description: String = "",
    val publishedAt: String? = null,
    val thumbnails: YtThumbnails? = null,
    val resourceId: YtResourceId? = null
)

@JsonClass(generateAdapter = true)
data class YtResourceId(
    val videoId: String? = null
)

@JsonClass(generateAdapter = true)
data class YtPlaylistItemContentDetails(
    val videoId: String? = null
)

@JsonClass(generateAdapter = true)
data class YtVideosResponse(
    val items: List<YtVideoItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YtVideoItem(
    val id: String = "",
    val snippet: YtVideoSnippet? = null,
    val contentDetails: YtVideoContentDetails? = null,
    val statistics: YtVideoStatistics? = null
)

@JsonClass(generateAdapter = true)
data class YtVideoSnippet(
    val title: String = "",
    val description: String = "",
    val publishedAt: String? = null,
    val thumbnails: YtThumbnails? = null,
    val liveBroadcastContent: String? = null
)

@JsonClass(generateAdapter = true)
data class YtVideoContentDetails(
    val duration: String? = null
)

@JsonClass(generateAdapter = true)
data class YtVideoStatistics(
    val viewCount: String? = null,
    val likeCount: String? = null
)

@JsonClass(generateAdapter = true)
data class YtPlaylistsResponse(
    val nextPageToken: String? = null,
    val items: List<YtPlaylistObj> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YtPlaylistObj(
    val id: String = "",
    val snippet: YtPlaylistSnippet? = null,
    val contentDetails: YtPlaylistContentDetails? = null
)

@JsonClass(generateAdapter = true)
data class YtPlaylistSnippet(
    val title: String = "",
    val description: String = "",
    val thumbnails: YtThumbnails? = null
)

@JsonClass(generateAdapter = true)
data class YtPlaylistContentDetails(
    val itemCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class YtSearchResponse(
    val items: List<YtSearchItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YtSearchItem(
    val id: YtSearchId? = null,
    val snippet: YtSearchSnippet? = null
)

@JsonClass(generateAdapter = true)
data class YtSearchId(
    @Json(name = "videoId") val videoId: String? = null
)

@JsonClass(generateAdapter = true)
data class YtSearchSnippet(
    val title: String = "",
    val description: String = "",
    val publishedAt: String? = null,
    val thumbnails: YtThumbnails? = null,
    val liveBroadcastContent: String? = null
)

object YouTubeFormatters {
    fun parseIsoDurationSeconds(iso: String?): Int {
        if (iso.isNullOrBlank()) return 0
        val regex = Regex("""PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?""")
        val match = regex.find(iso) ?: return 0
        val h = match.groupValues[1].toIntOrNull() ?: 0
        val m = match.groupValues[2].toIntOrNull() ?: 0
        val s = match.groupValues[3].toIntOrNull() ?: 0
        return h * 3600 + m * 60 + s
    }

    fun formatDurationSeconds(totalSeconds: Int): String {
        if (totalSeconds <= 0) return ""
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    fun parseDurationTextToSeconds(text: String): Int {
        if (text.isBlank()) return 0
        val parts = text.trim().split(":").mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            2 -> parts[0] * 60 + parts[1]
            1 -> parts[0]
            else -> 0
        }
    }

    fun formatCount(raw: String?, suffix: String = ""): String {
        val count = raw?.toLongOrNull() ?: return raw.orEmpty()
        val formatted = when {
            count >= 1_000_000_000 -> "%.1fB".format(count / 1_000_000_000.0).replace(".0", "")
            count >= 1_000_000 -> "%.1fM".format(count / 1_000_000.0).replace(".0", "")
            count >= 1_000 -> "%.1fK".format(count / 1_000.0).replace(".0", "")
            else -> count.toString()
        }
        return if (suffix.isNotEmpty()) "$formatted $suffix" else formatted
    }

    fun formatPublishedDate(iso: String?): String {
        if (iso.isNullOrBlank()) return ""
        return iso.substringBefore("T")
    }
}
