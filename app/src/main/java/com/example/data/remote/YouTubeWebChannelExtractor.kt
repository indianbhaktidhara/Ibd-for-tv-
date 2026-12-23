package com.example.data.remote

import com.example.data.model.ChannelInfo
import com.example.data.model.ChannelSnapshot
import com.example.data.model.DevotionalPlaylist
import com.example.data.model.DevotionalVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader

/**
 * Fetches real live channel videos, shorts, playlists, and channel metadata from
 * https://www.youtube.com/@indianbhaktidhara via public YouTube web payloads,
 * Innertube continuation endpoints, and official YouTube Atom RSS feeds.
 */
class YouTubeWebChannelExtractor(
    private val httpClient: OkHttpClient
) {
    companion object {
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
        private const val CONSENT_COOKIE = "CONSENT=YES+cb.20210328-17-p0.en+FX+678; PREF=hl=en&gl=IN"
    }

    private var cachedApiKey: String? = null
    private var cachedClientVersion: String = "2.20240701.01.00"

    suspend fun fetchFullChannelSnapshot(handle: String = "@indianbhaktidhara"): ChannelSnapshot =
        withContext(Dispatchers.IO) {
            val cleanHandle = if (handle.startsWith("@")) handle else "@$handle"
            val baseUrl = "https://www.youtube.com/$cleanHandle"

            coroutineScope {
                val homeDeferred = async { runCatching { fetchPageHtml(baseUrl) }.getOrNull() }
                val videosDeferred = async { runCatching { fetchPageHtml("$baseUrl/videos") }.getOrNull() }
                val shortsDeferred = async { runCatching { fetchPageHtml("$baseUrl/shorts") }.getOrNull() }
                val playlistsDeferred = async { runCatching { fetchPageHtml("$baseUrl/playlists") }.getOrNull() }
                val streamsDeferred = async { runCatching { fetchPageHtml("$baseUrl/streams") }.getOrNull() }

                val homeHtml = homeDeferred.await()
                val videosHtml = videosDeferred.await()
                val shortsHtml = shortsDeferred.await()
                val playlistsHtml = playlistsDeferred.await()
                val streamsHtml = streamsDeferred.await()

                val homeJson = homeHtml?.let { extractYtInitialData(it) }
                val videosJson = videosHtml?.let { extractYtInitialData(it) }
                val shortsJson = shortsHtml?.let { extractYtInitialData(it) }
                val playlistsJson = playlistsHtml?.let { extractYtInitialData(it) }
                val streamsJson = streamsHtml?.let { extractYtInitialData(it) }

                (homeHtml ?: videosHtml)?.let { extractInnertubeKeys(it) }

                var channelInfo = parseChannelInfo(
                    handle = cleanHandle,
                    html = homeHtml ?: videosHtml ?: "",
                    initialData = homeJson ?: videosJson
                )

                val parsedVideos = mutableListOf<DevotionalVideo>()
                var videosContinuation: String? = null
                if (videosJson != null) {
                    val (list, cont) = parseVideosFromJson(videosJson, forceShort = false)
                    parsedVideos += list
                    videosContinuation = cont
                }

                val parsedShorts = mutableListOf<DevotionalVideo>()
                var shortsContinuation: String? = null
                if (shortsJson != null) {
                    val (list, cont) = parseVideosFromJson(shortsJson, forceShort = true)
                    parsedShorts += list
                    shortsContinuation = cont
                }

                val parsedPlaylists = mutableListOf<DevotionalPlaylist>()
                var playlistsContinuation: String? = null
                if (playlistsJson != null) {
                    val (pls, plCont) = parsePlaylistsWithContinuation(playlistsJson)
                    parsedPlaylists += pls
                    playlistsContinuation = plCont
                }

                val parsedLive = mutableListOf<DevotionalVideo>()
                if (streamsJson != null) {
                    val (list, _) = parseVideosFromJson(streamsJson, forceShort = false)
                    parsedLive += list.map { it.copy(isLive = it.durationText.isBlank()) }
                }

                // Supplement with Home tab items if needed
                if (homeJson != null) {
                    if (parsedVideos.isEmpty()) {
                        val (homeVids, _) = parseVideosFromJson(homeJson, forceShort = false)
                        parsedVideos += homeVids.filter { !it.isShort }
                    }
                    if (parsedShorts.isEmpty()) {
                        val (homeShorts, _) = parseVideosFromJson(homeJson, forceShort = true)
                        parsedShorts += homeShorts.filter { it.isShort }
                    }
                    if (parsedPlaylists.isEmpty()) {
                        parsedPlaylists += parsePlaylistsFromJson(homeJson)
                    }
                }

                // Atom RSS fallback if HTML yielded no videos (and we have channelId)
                if (parsedVideos.isEmpty() && channelInfo.channelId.startsWith("UC")) {
                    val rssVideos = runCatching { fetchRssFeed(channelInfo.channelId) }.getOrDefault(emptyList())
                    parsedVideos += rssVideos.filter { !it.isShort }
                    if (parsedShorts.isEmpty()) {
                        parsedShorts += rssVideos.filter { it.isShort }
                    }
                }

                val dedupVideos = parsedVideos
                    .distinctBy { it.videoId }
                    .mapIndexed { idx, v -> v.copy(orderIndex = idx) }
                val dedupShorts = parsedShorts
                    .distinctBy { it.videoId }
                    .mapIndexed { idx, v -> v.copy(isShort = true, orderIndex = idx) }
                val dedupPlaylists = parsedPlaylists
                    .distinctBy { it.playlistId }
                    .mapIndexed { idx, p -> p.copy(orderIndex = idx) }
                val dedupLive = parsedLive.distinctBy { it.videoId }

                val featured = (dedupLive.filter { it.isLive } + dedupVideos).distinctBy { it.videoId }.take(5)
                val popular = dedupVideos.sortedByDescending { parseNumericViews(it.viewCountText) }.take(30)

                if (channelInfo.videoCountText.isBlank() && dedupVideos.isNotEmpty()) {
                    channelInfo = channelInfo.copy(videoCountText = "${dedupVideos.size}+ videos")
                }

                ChannelSnapshot(
                    channel = channelInfo,
                    featuredVideos = featured,
                    latestVideos = dedupVideos,
                    popularVideos = popular,
                    shorts = dedupShorts,
                    playlists = dedupPlaylists,
                    liveVideos = dedupLive,
                    dataSourceLabel = "YouTube Live Channel ($cleanHandle)",
                    isFromCache = false,
                    lastUpdatedMillis = System.currentTimeMillis(),
                    videosContinuation = videosContinuation,
                    shortsContinuation = shortsContinuation,
                    playlistsContinuation = playlistsContinuation
                )
            }
        }

    suspend fun fetchMoreItems(
        continuationToken: String,
        isShorts: Boolean
    ): Pair<List<DevotionalVideo>, String?> = withContext(Dispatchers.IO) {
        val json = postBrowseContinuation(continuationToken) ?: return@withContext emptyList<DevotionalVideo>() to null
        parseVideosFromJson(json, forceShort = isShorts)
    }

    suspend fun fetchMorePlaylists(
        continuationToken: String
    ): Pair<List<DevotionalPlaylist>, String?> = withContext(Dispatchers.IO) {
        val json = postBrowseContinuation(continuationToken) ?: return@withContext emptyList<DevotionalPlaylist>() to null
        parsePlaylistsWithContinuation(json)
    }

    private fun postBrowseContinuation(continuationToken: String): JSONObject? {
        val apiKey = cachedApiKey ?: return null
        val url = "https://www.youtube.com/youtubei/v1/browse?key=$apiKey"
        val bodyJson = JSONObject().apply {
            put("context", JSONObject().apply {
                put("client", JSONObject().apply {
                    put("clientName", "WEB")
                    put("clientVersion", cachedClientVersion)
                    put("hl", "en")
                    put("gl", "IN")
                })
            })
            put("continuation", continuationToken)
        }
        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .header("User-Agent", DESKTOP_UA)
            .header("Cookie", CONSENT_COOKIE)
            .build()

        val responseText = httpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return null
            resp.body?.string().orEmpty()
        }
        return runCatching { JSONObject(responseText) }.getOrNull()
    }

    suspend fun fetchPlaylistVideos(playlistId: String): List<DevotionalVideo> =
        withContext(Dispatchers.IO) {
            val html = runCatching {
                fetchPageHtml("https://www.youtube.com/playlist?list=$playlistId")
            }.getOrNull() ?: return@withContext emptyList()
            extractInnertubeKeys(html)
            val json = extractYtInitialData(html) ?: return@withContext emptyList()
            val allVideos = mutableListOf<DevotionalVideo>()
            var (pageVideos, cont) = parseVideosFromJson(json, forceShort = false)
            allVideos += pageVideos
            var pages = 1
            while (!cont.isNullOrBlank() && pages < 12) {
                val (more, nextCont) = fetchMoreItems(cont, isShorts = false)
                if (more.isEmpty()) break
                allVideos += more
                cont = if (nextCont == cont) null else nextCont
                pages++
            }
            allVideos.distinctBy { it.videoId }.mapIndexed { index, v ->
                v.copy(playlistId = playlistId, orderIndex = index)
            }
        }

    suspend fun searchChannel(handle: String, query: String): List<DevotionalVideo> =
        withContext(Dispatchers.IO) {
            val cleanHandle = if (handle.startsWith("@")) handle else "@$handle"
            val encoded = java.net.URLEncoder.encode(query.trim(), "UTF-8")
            val html = runCatching {
                fetchPageHtml("https://www.youtube.com/$cleanHandle/search?query=$encoded")
            }.getOrNull() ?: return@withContext emptyList()
            val json = extractYtInitialData(html) ?: return@withContext emptyList()
            val (videos, _) = parseVideosFromJson(json, forceShort = false)
            videos.distinctBy { it.videoId }
        }

    private fun fetchPageHtml(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .header("Accept-Language", "en-US,en;q=0.9,hi;q=0.8")
            .header("Cookie", CONSENT_COOKIE)
            .build()
        return httpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
        }
    }

    private fun extractInnertubeKeys(html: String) {
        val keyMatch = Regex(""""INNERTUBE_API_KEY"\s*:\s*"([^"]+)"""").find(html)
        if (keyMatch != null) {
            cachedApiKey = keyMatch.groupValues[1]
        }
        val verMatch = Regex(""""INNERTUBE_CLIENT_VERSION"\s*:\s*"([^"]+)"""").find(html)
        if (verMatch != null) {
            cachedClientVersion = verMatch.groupValues[1]
        }
    }

    private fun extractYtInitialData(html: String): JSONObject? {
        val markers = listOf("var ytInitialData = ", "window[\"ytInitialData\"] = ")
        for (marker in markers) {
            val startIdx = html.indexOf(marker)
            if (startIdx >= 0) {
                val jsonStart = html.indexOf('{', startIdx + marker.length)
                if (jsonStart >= 0) {
                    val endIdx = findMatchingBrace(html, jsonStart)
                    if (endIdx > jsonStart) {
                        val raw = html.substring(jsonStart, endIdx + 1)
                        return runCatching { JSONObject(raw) }.getOrNull()
                    }
                }
            }
        }
        return null
    }

    private fun findMatchingBrace(text: String, openIndex: Int): Int {
        var depth = 0
        var inString = false
        var escape = false
        for (i in openIndex until text.length) {
            val c = text[i]
            if (escape) {
                escape = false
                continue
            }
            if (c == '\\' && inString) {
                escape = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') depth++
                else if (c == '}') {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return -1
    }

    private fun parseChannelInfo(
        handle: String,
        html: String,
        initialData: JSONObject?
    ): ChannelInfo {
        val channelId = Regex(""""externalId"\s*:\s*"(UC[^"]+)"""").find(html)?.groupValues?.get(1)
            ?: Regex("""https://www\.youtube\.com/channel/(UC[^"/?]+)""").find(html)?.groupValues?.get(1)
            ?: ""

        var title = "Indian Bhakti Dhara"
        var description = ""
        var avatarUrl = ""
        var bannerUrl = ""
        var subscriberText = ""
        var videoCountText = ""

        if (initialData != null) {
            val metadata = initialData.optJSONObject("metadata")?.optJSONObject("channelMetadataRenderer")
            if (metadata != null) {
                title = metadata.optString("title", title).ifBlank { title }
                description = metadata.optString("description", "")
                avatarUrl = metadata.optJSONObject("avatar")
                    ?.optJSONArray("thumbnails")
                    ?.let { bestThumbFromArray(it) }.orEmpty()
            }

            val header = initialData.optJSONObject("header")
            val pageHeader = header?.optJSONObject("pageHeaderRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("pageHeaderViewModel")
            if (pageHeader != null) {
                title = pageHeader.optJSONObject("title")
                    ?.optJSONObject("dynamicTextViewModel")
                    ?.optJSONObject("text")
                    ?.optString("content")
                    ?.ifBlank { title } ?: title

                bannerUrl = pageHeader.optJSONObject("banner")
                    ?.optJSONObject("imageBannerViewModel")
                    ?.optJSONObject("image")
                    ?.optJSONArray("sources")
                    ?.let { bestThumbFromArray(it) }.orEmpty()

                avatarUrl = pageHeader.optJSONObject("image")
                    ?.optJSONObject("decoratedAvatarViewModel")
                    ?.optJSONObject("avatar")
                    ?.optJSONObject("avatarViewModel")
                    ?.optJSONObject("image")
                    ?.optJSONArray("sources")
                    ?.let { bestThumbFromArray(it) }
                    ?.ifBlank { avatarUrl } ?: avatarUrl

                val metaRows = pageHeader.optJSONObject("metadata")
                    ?.optJSONObject("contentMetadataViewModel")
                    ?.optJSONArray("metadataRows")
                if (metaRows != null) {
                    for (i in 0 until metaRows.length()) {
                        val parts = metaRows.optJSONObject(i)?.optJSONArray("metadataParts") ?: continue
                        for (j in 0 until parts.length()) {
                            val txt = parts.optJSONObject(j)?.optJSONObject("text")?.optString("content").orEmpty()
                            if (txt.contains("subscriber", ignoreCase = true)) subscriberText = txt
                            if (txt.contains("video", ignoreCase = true)) videoCountText = txt
                        }
                    }
                }
            }

            val c4Header = header?.optJSONObject("c4TabbedHeaderRenderer")
            if (c4Header != null) {
                title = c4Header.optString("title", title).ifBlank { title }
                if (avatarUrl.isBlank()) {
                    avatarUrl = c4Header.optJSONObject("avatar")?.optJSONArray("thumbnails")
                        ?.let { bestThumbFromArray(it) }.orEmpty()
                }
                if (bannerUrl.isBlank()) {
                    bannerUrl = c4Header.optJSONObject("banner")?.optJSONArray("thumbnails")
                        ?.let { bestThumbFromArray(it) }.orEmpty()
                }
                if (subscriberText.isBlank()) {
                    subscriberText = extractText(c4Header.opt("subscriberCountText"))
                }
                if (videoCountText.isBlank()) {
                    videoCountText = extractText(c4Header.opt("videosCountText"))
                }
            }
        }

        if (title == "Indian Bhakti Dhara") {
            val ogTitle = Regex("""<meta property="og:title" content="([^"]+)"""").find(html)?.groupValues?.get(1)
            if (!ogTitle.isNullOrBlank()) title = ogTitle
        }
        if (avatarUrl.isBlank()) {
            avatarUrl = Regex("""<meta property="og:image" content="([^"]+)"""").find(html)?.groupValues?.get(1).orEmpty()
        }

        return ChannelInfo(
            channelId = channelId,
            handle = handle,
            title = title,
            description = description,
            avatarUrl = normalizeThumbUrl(avatarUrl),
            bannerUrl = normalizeThumbUrl(bannerUrl),
            subscriberCountText = subscriberText,
            videoCountText = videoCountText,
            uploadsPlaylistId = if (channelId.startsWith("UC")) "UU" + channelId.drop(2) else ""
        )
    }

    private fun parseVideosFromJson(
        root: Any?,
        forceShort: Boolean
    ): Pair<List<DevotionalVideo>, String?> {
        val results = mutableListOf<DevotionalVideo>()
        var continuation: String? = null

        fun walk(node: Any?) {
            when (node) {
                is JSONObject -> {
                    when {
                        node.has("videoRenderer") -> {
                            parseClassicVideoRenderer(node.getJSONObject("videoRenderer"), forceShort)?.let { results += it }
                        }
                        node.has("gridVideoRenderer") -> {
                            parseClassicVideoRenderer(node.getJSONObject("gridVideoRenderer"), forceShort)?.let { results += it }
                        }
                        node.has("playlistVideoRenderer") -> {
                            parseClassicVideoRenderer(node.getJSONObject("playlistVideoRenderer"), forceShort)?.let { results += it }
                        }
                        node.has("reelItemRenderer") -> {
                            parseReelRenderer(node.getJSONObject("reelItemRenderer"))?.let { results += it }
                        }
                        node.has("shortsLockupViewModel") -> {
                            parseShortsLockupViewModel(node.getJSONObject("shortsLockupViewModel"))?.let { results += it }
                        }
                        node.has("continuationItemRenderer") -> {
                            val token = node.getJSONObject("continuationItemRenderer")
                                .optJSONObject("continuationEndpoint")
                                ?.optJSONObject("continuationCommand")
                                ?.optString("token")
                            if (!token.isNullOrBlank() && continuation == null) {
                                continuation = token
                            }
                        }
                        else -> {
                            val keys = node.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                walk(node.opt(k))
                            }
                        }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        walk(node.opt(i))
                    }
                }
            }
        }

        walk(root)
        return results to continuation
    }

    private fun parseClassicVideoRenderer(obj: JSONObject, forceShort: Boolean): DevotionalVideo? {
        val videoId = obj.optString("videoId").takeIf { it.isNotBlank() } ?: return null
        val title = extractText(obj.opt("title")).ifBlank { return null }
        val thumb = obj.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
            ?.let { bestThumbFromArray(it) }
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        val durationText = extractText(obj.opt("lengthText"))
            .ifBlank { extractDurationFromOverlays(obj.optJSONArray("thumbnailOverlays")) }
        val durationSec = YouTubeFormatters.parseDurationTextToSeconds(durationText)
        val viewCountText = extractText(obj.opt("shortViewCountText"))
            .ifBlank { extractText(obj.opt("viewCountText")) }
        val publishedText = extractText(obj.opt("publishedTimeText"))
        val description = extractText(obj.opt("descriptionSnippet"))
        val isShort = forceShort || title.contains("#short", ignoreCase = true) ||
            (durationSec in 1..60 && obj.optJSONObject("navigationEndpoint")
                ?.optJSONObject("reelWatchEndpoint") != null)
        val isLive = durationText.equals("LIVE", ignoreCase = true) ||
            viewCountText.contains("watching", ignoreCase = true)

        return DevotionalVideo(
            videoId = videoId,
            title = title,
            description = description,
            thumbnailUrl = normalizeThumbUrl(thumb),
            highResThumbnailUrl = "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg",
            durationText = if (isLive) "LIVE" else durationText,
            durationSeconds = durationSec,
            viewCountText = viewCountText,
            publishedText = publishedText,
            isShort = isShort,
            isLive = isLive
        )
    }

    private fun parseReelRenderer(obj: JSONObject): DevotionalVideo? {
        val videoId = obj.optString("videoId").takeIf { it.isNotBlank() } ?: return null
        val title = extractText(obj.opt("headline")).ifBlank { "Devotional Short" }
        val thumb = obj.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
            ?.let { bestThumbFromArray(it) }
            ?: "https://i.ytimg.com/vi/$videoId/oar2.jpg"
        val views = extractText(obj.opt("viewCountText"))
        return DevotionalVideo(
            videoId = videoId,
            title = title,
            thumbnailUrl = normalizeThumbUrl(thumb),
            highResThumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            durationText = "SHORT",
            durationSeconds = 45,
            viewCountText = views,
            isShort = true
        )
    }

    private fun parseShortsLockupViewModel(obj: JSONObject): DevotionalVideo? {
        val videoId = obj.optJSONObject("onTap")
            ?.optJSONObject("innertubeCommand")
            ?.optJSONObject("reelWatchEndpoint")
            ?.optString("videoId")
            ?.takeIf { it.isNotBlank() }
            ?: obj.optString("entityId").substringAfterLast("-").takeIf { it.length == 11 }
            ?: return null

        val overlayMeta = obj.optJSONObject("overlayMetadata")
        val title = overlayMeta?.optJSONObject("primaryText")?.optString("content")
            ?.takeIf { it.isNotBlank() }
            ?: obj.optString("accessibilityText").substringBefore(",").ifBlank { "Devotional Short" }
        val views = overlayMeta?.optJSONObject("secondaryText")?.optString("content").orEmpty()
        val thumb = obj.optJSONObject("thumbnail")?.optJSONArray("sources")
            ?.let { bestThumbFromArray(it) }
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        return DevotionalVideo(
            videoId = videoId,
            title = title,
            thumbnailUrl = normalizeThumbUrl(thumb),
            highResThumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            durationText = "SHORT",
            durationSeconds = 45,
            viewCountText = views,
            isShort = true
        )
    }

    private fun parsePlaylistsFromJson(root: Any?): List<DevotionalPlaylist> =
        parsePlaylistsWithContinuation(root).first

    private fun parsePlaylistsWithContinuation(root: Any?): Pair<List<DevotionalPlaylist>, String?> {
        val results = mutableListOf<DevotionalPlaylist>()
        var continuation: String? = null

        fun walk(node: Any?) {
            when (node) {
                is JSONObject -> {
                    when {
                        node.has("gridPlaylistRenderer") -> {
                            parseClassicPlaylist(node.getJSONObject("gridPlaylistRenderer"))?.let { results += it }
                        }
                        node.has("playlistRenderer") -> {
                            parseClassicPlaylist(node.getJSONObject("playlistRenderer"))?.let { results += it }
                        }
                        node.has("lockupViewModel") -> {
                            parseLockupPlaylist(node.getJSONObject("lockupViewModel"))?.let { results += it }
                        }
                        node.has("continuationItemRenderer") -> {
                            val token = node.getJSONObject("continuationItemRenderer")
                                .optJSONObject("continuationEndpoint")
                                ?.optJSONObject("continuationCommand")
                                ?.optString("token")
                            if (!token.isNullOrBlank() && continuation == null) {
                                continuation = token
                            }
                        }
                        else -> {
                            val keys = node.keys()
                            while (keys.hasNext()) {
                                walk(node.opt(keys.next()))
                            }
                        }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        walk(node.opt(i))
                    }
                }
            }
        }

        walk(root)
        return results to continuation
    }

    private fun parseClassicPlaylist(obj: JSONObject): DevotionalPlaylist? {
        val playlistId = obj.optString("playlistId").takeIf { it.isNotBlank() } ?: return null
        val title = extractText(obj.opt("title")).ifBlank { return null }
        val thumb = obj.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
            ?.let { bestThumbFromArray(it) }
            ?: obj.optJSONArray("thumbnails")?.optJSONObject(0)?.optJSONArray("thumbnails")
                ?.let { bestThumbFromArray(it) }
            .orEmpty()
        val countText = extractText(obj.opt("videoCountText")).ifBlank {
            obj.optString("videoCount").let { if (it.isNotBlank()) "$it videos" else "" }
        }
        val countInt = Regex("""\d+""").find(countText)?.value?.toIntOrNull() ?: 0
        return DevotionalPlaylist(
            playlistId = playlistId,
            title = title,
            thumbnailUrl = normalizeThumbUrl(thumb),
            videoCountText = countText,
            videoCount = countInt
        )
    }

    private fun parseLockupPlaylist(obj: JSONObject): DevotionalPlaylist? {
        val contentType = obj.optString("contentType")
        if (contentType.isNotBlank() && !contentType.contains("PLAYLIST", ignoreCase = true)) {
            return null
        }
        val playlistId = obj.optString("contentId").takeIf { it.startsWith("PL") || it.startsWith("OL") || it.length >= 16 }
            ?: obj.optJSONObject("rendererContext")
                ?.optJSONObject("commandContext")
                ?.optJSONObject("onTap")
                ?.optJSONObject("innertubeCommand")
                ?.optJSONObject("watchEndpoint")
                ?.optString("playlistId")
                ?.takeIf { it.isNotBlank() }
            ?: return null

        val meta = obj.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
        val title = meta?.optJSONObject("title")?.optString("content")?.takeIf { it.isNotBlank() }
            ?: return null
        val thumb = obj.optJSONObject("contentImage")
            ?.optJSONObject("collectionThumbnailViewModel")
            ?.optJSONObject("primaryThumbnail")
            ?.optJSONObject("thumbnailViewModel")
            ?.optJSONObject("image")
            ?.optJSONArray("sources")
            ?.let { bestThumbFromArray(it) }
            .orEmpty()

        val badgeText = obj.optJSONObject("contentImage")
            ?.optJSONObject("collectionThumbnailViewModel")
            ?.optJSONObject("primaryThumbnail")
            ?.optJSONObject("thumbnailViewModel")
            ?.optJSONArray("overlays")
            ?.let { arr ->
                (0 until arr.length()).firstNotNullOfOrNull { i ->
                    arr.optJSONObject(i)
                        ?.optJSONObject("thumbnailOverlayBadgeViewModel")
                        ?.optJSONArray("thumbnailBadges")
                        ?.optJSONObject(0)
                        ?.optJSONObject("thumbnailBadgeViewModel")
                        ?.optString("text")
                        ?.takeIf { it.isNotBlank() }
                }
            }.orEmpty()

        val countInt = Regex("""\d+""").find(badgeText)?.value?.toIntOrNull() ?: 0
        return DevotionalPlaylist(
            playlistId = playlistId,
            title = title,
            thumbnailUrl = normalizeThumbUrl(thumb),
            videoCountText = badgeText,
            videoCount = countInt
        )
    }

    private fun fetchRssFeed(channelId: String): List<DevotionalVideo> {
        val xml = fetchPageHtml("https://www.youtube.com/feeds/videos.xml?channel_id=$channelId")
        if (xml.isBlank()) return emptyList()

        val videos = mutableListOf<DevotionalVideo>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var inEntry = false
        var currentTag = ""
        var videoId = ""
        var title = ""
        var published = ""
        var thumb = ""
        var views = ""

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name
                    if (currentTag == "entry") {
                        inEntry = true
                        videoId = ""
                        title = ""
                        published = ""
                        thumb = ""
                        views = ""
                    } else if (inEntry && currentTag == "media:thumbnail") {
                        thumb = parser.getAttributeValue(null, "url").orEmpty()
                    } else if (inEntry && currentTag == "media:statistics") {
                        val rawViews = parser.getAttributeValue(null, "views")
                        views = YouTubeFormatters.formatCount(rawViews, "views")
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inEntry) {
                        val text = parser.text?.trim().orEmpty()
                        when (currentTag) {
                            "yt:videoId" -> if (videoId.isBlank()) videoId = text
                            "title" -> if (title.isBlank()) title = text
                            "published" -> if (published.isBlank()) published = text.substringBefore("T")
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "entry" && inEntry && videoId.isNotBlank()) {
                        val isShort = title.contains("#short", ignoreCase = true)
                        videos += DevotionalVideo(
                            videoId = videoId,
                            title = title,
                            thumbnailUrl = thumb.ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
                            highResThumbnailUrl = "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg",
                            publishedText = published,
                            viewCountText = views,
                            isShort = isShort
                        )
                        inEntry = false
                    }
                    currentTag = ""
                }
            }
            event = parser.next()
        }
        return videos
    }

    private fun extractDurationFromOverlays(overlays: JSONArray?): String {
        if (overlays == null) return ""
        for (i in 0 until overlays.length()) {
            val timeStatus = overlays.optJSONObject(i)?.optJSONObject("thumbnailOverlayTimeStatusRenderer")
            if (timeStatus != null) {
                return extractText(timeStatus.opt("text"))
            }
        }
        return ""
    }

    private fun extractText(node: Any?): String {
        if (node == null) return ""
        if (node is String) return node
        if (node !is JSONObject) return ""
        val simple = node.optString("simpleText")
        if (simple.isNotBlank()) return simple
        val runs = node.optJSONArray("runs") ?: return ""
        return buildString {
            for (i in 0 until runs.length()) {
                append(runs.optJSONObject(i)?.optString("text").orEmpty())
            }
        }.trim()
    }

    private fun bestThumbFromArray(arr: JSONArray): String {
        var best = ""
        for (i in 0 until arr.length()) {
            val url = arr.optJSONObject(i)?.optString("url").orEmpty()
            if (url.isNotBlank()) best = url
        }
        return best
    }

    private fun normalizeThumbUrl(url: String): String = when {
        url.startsWith("//") -> "https:$url"
        else -> url
    }

    private fun parseNumericViews(viewText: String): Long {
        val clean = viewText.lowercase().replace(",", "")
        val num = Regex("""[\d.]+""").find(clean)?.value?.toDoubleOrNull() ?: return 0L
        return when {
            clean.contains("b") -> (num * 1_000_000_000).toLong()
            clean.contains("m") -> (num * 1_000_000).toLong()
            clean.contains("k") -> (num * 1_000).toLong()
            else -> num.toLong()
        }
    }
}
