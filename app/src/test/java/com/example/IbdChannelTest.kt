package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedPlaylistEntity
import com.example.data.local.CachedVideoEntity
import com.example.data.local.IbdDatabase
import com.example.data.remote.YouTubeFormatters
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IbdChannelTest {

    private lateinit var db: IbdDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, IbdDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `iso8601 duration parses and formats accurately`() {
        assertEquals(45, YouTubeFormatters.parseIsoDurationSeconds("PT45S"))
        assertEquals(754, YouTubeFormatters.parseIsoDurationSeconds("PT12M34S"))
        assertEquals(3920, YouTubeFormatters.parseIsoDurationSeconds("PT1H5M20S"))
        assertEquals("12:34", YouTubeFormatters.formatDurationSeconds(754))
        assertEquals("1:05:20", YouTubeFormatters.formatDurationSeconds(3920))
    }

    @Test
    fun `compact view count formats K and M cleanly`() {
        assertEquals("850 views", YouTubeFormatters.formatCount("850", "views"))
        assertEquals("12.4K views", YouTubeFormatters.formatCount("12400", "views"))
        assertEquals("2.5M views", YouTubeFormatters.formatCount("2500000", "views"))
    }

    @Test
    fun `room cache stores and retrieves channel videos and playlists`() = runTest {
        val dao = db.channelCacheDao()
        dao.upsertChannel(
            CachedChannelEntity(
                handle = "@indianbhaktidhara",
                channelId = "UC_TEST",
                title = "Indian Bhakti Dhara",
                description = "Devotional Channel",
                avatarUrl = "",
                bannerUrl = "",
                subscriberCountText = "100K subscribers",
                videoCountText = "250 videos",
                uploadsPlaylistId = "UU_TEST",
                dataSourceLabel = "YouTube Data API v3",
                lastUpdatedMillis = 123456L
            )
        )
        dao.insertVideos(
            listOf(
                CachedVideoEntity(
                    videoId = "vid_1",
                    title = "Morning Ganesh Aarti",
                    description = "",
                    thumbnailUrl = "https://i.ytimg.com/vi/vid_1/hqdefault.jpg",
                    highResThumbnailUrl = "https://i.ytimg.com/vi/vid_1/maxresdefault.jpg",
                    durationText = "5:20",
                    durationSeconds = 320,
                    viewCountText = "12K views",
                    publishedText = "2026-12-01",
                    isShort = false,
                    isLive = false,
                    categoryBucket = "LATEST",
                    orderIndex = 0
                ),
                CachedVideoEntity(
                    videoId = "short_1",
                    title = "Evening Diya Darshan #shorts",
                    description = "",
                    thumbnailUrl = "https://i.ytimg.com/vi/short_1/hqdefault.jpg",
                    highResThumbnailUrl = "https://i.ytimg.com/vi/short_1/hqdefault.jpg",
                    durationText = "SHORT",
                    durationSeconds = 40,
                    viewCountText = "45K views",
                    publishedText = "2026-12-10",
                    isShort = true,
                    isLive = false,
                    categoryBucket = "SHORT",
                    orderIndex = 1
                )
            )
        )
        dao.insertPlaylists(
            listOf(
                CachedPlaylistEntity(
                    playlistId = "PL_1",
                    title = "Hanuman Chalisa & Aartis",
                    description = "",
                    thumbnailUrl = "https://i.ytimg.com/vi/vid_1/hqdefault.jpg",
                    videoCountText = "18 videos",
                    videoCount = 18,
                    orderIndex = 0
                )
            )
        )

        assertEquals("Indian Bhakti Dhara", dao.getChannel()?.title)
        assertEquals(2, dao.getAllVideos().size)
        assertEquals(1, dao.getAllPlaylists().size)
    }
}
