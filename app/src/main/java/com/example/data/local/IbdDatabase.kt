package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.ChannelInfo
import com.example.data.model.DevotionalPlaylist
import com.example.data.model.DevotionalVideo
import com.example.data.model.FavoriteItem
import com.example.data.model.WatchProgress
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_channel")
data class CachedChannelEntity(
    @PrimaryKey val handle: String,
    val channelId: String,
    val title: String,
    val description: String,
    val avatarUrl: String,
    val bannerUrl: String,
    val subscriberCountText: String,
    val videoCountText: String,
    val uploadsPlaylistId: String,
    val dataSourceLabel: String,
    val lastUpdatedMillis: Long
) {
    fun toDomain() = ChannelInfo(
        channelId = channelId,
        handle = handle,
        title = title,
        description = description,
        avatarUrl = avatarUrl,
        bannerUrl = bannerUrl,
        subscriberCountText = subscriberCountText,
        videoCountText = videoCountText,
        uploadsPlaylistId = uploadsPlaylistId
    )
}

@Entity(tableName = "cached_videos")
data class CachedVideoEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val description: String,
    val thumbnailUrl: String,
    val highResThumbnailUrl: String,
    val durationText: String,
    val durationSeconds: Int,
    val viewCountText: String,
    val publishedText: String,
    val isShort: Boolean,
    val isLive: Boolean,
    val categoryBucket: String, // "LATEST", "POPULAR", "SHORT", "LIVE"
    val orderIndex: Int
) {
    fun toDomain() = DevotionalVideo(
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
        orderIndex = orderIndex
    )
}

@Entity(tableName = "cached_playlists")
data class CachedPlaylistEntity(
    @PrimaryKey val playlistId: String,
    val title: String,
    val description: String,
    val thumbnailUrl: String,
    val videoCountText: String,
    val videoCount: Int,
    val orderIndex: Int
) {
    fun toDomain() = DevotionalPlaylist(
        playlistId = playlistId,
        title = title,
        description = description,
        thumbnailUrl = thumbnailUrl,
        videoCountText = videoCountText,
        videoCount = videoCount,
        orderIndex = orderIndex
    )
}

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val thumbnailUrl: String,
    val durationText: String,
    val isShort: Boolean,
    val positionSeconds: Int,
    val durationSeconds: Int,
    val watchedAtMillis: Long
) {
    fun toDomain() = WatchProgress(
        videoId = videoId,
        title = title,
        thumbnailUrl = thumbnailUrl,
        durationText = durationText,
        isShort = isShort,
        positionSeconds = positionSeconds,
        durationSeconds = durationSeconds,
        watchedAtMillis = watchedAtMillis
    )
}

@Entity(tableName = "favorite_videos")
data class FavoriteVideoEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val thumbnailUrl: String,
    val durationText: String,
    val isShort: Boolean,
    val savedAtMillis: Long
) {
    fun toDomain() = FavoriteItem(
        videoId = videoId,
        title = title,
        thumbnailUrl = thumbnailUrl,
        durationText = durationText,
        isShort = isShort,
        savedAtMillis = savedAtMillis
    )
}

@Dao
interface ChannelCacheDao {
    @Query("SELECT * FROM cached_channel LIMIT 1")
    suspend fun getChannel(): CachedChannelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannel(entity: CachedChannelEntity)

    @Query("SELECT * FROM cached_videos ORDER BY orderIndex ASC")
    suspend fun getAllVideos(): List<CachedVideoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideos(videos: List<CachedVideoEntity>)

    @Query("DELETE FROM cached_videos")
    suspend fun clearVideos()

    @Query("SELECT * FROM cached_playlists ORDER BY orderIndex ASC")
    suspend fun getAllPlaylists(): List<CachedPlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylists(playlists: List<CachedPlaylistEntity>)

    @Query("DELETE FROM cached_playlists")
    suspend fun clearPlaylists()
}

@Dao
interface LibraryDao {
    @Query("SELECT * FROM watch_history ORDER BY watchedAtMillis DESC LIMIT 30")
    fun observeHistory(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE videoId = :videoId LIMIT 1")
    suspend fun getWatchProgress(videoId: String): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entity: WatchHistoryEntity)

    @Query("DELETE FROM watch_history")
    suspend fun clearHistory()

    @Query("SELECT * FROM favorite_videos ORDER BY savedAtMillis DESC")
    fun observeFavorites(): Flow<List<FavoriteVideoEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_videos WHERE videoId = :videoId)")
    fun observeIsFavorite(videoId: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(entity: FavoriteVideoEntity)

    @Query("DELETE FROM favorite_videos WHERE videoId = :videoId")
    suspend fun deleteFavorite(videoId: String)

    @Query("DELETE FROM favorite_videos")
    suspend fun clearFavorites()
}

@Database(
    entities = [
        CachedChannelEntity::class,
        CachedVideoEntity::class,
        CachedPlaylistEntity::class,
        WatchHistoryEntity::class,
        FavoriteVideoEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class IbdDatabase : RoomDatabase() {
    abstract fun channelCacheDao(): ChannelCacheDao
    abstract fun libraryDao(): LibraryDao

    companion object {
        @Volatile
        private var INSTANCE: IbdDatabase? = null

        fun getInstance(context: Context): IbdDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    IbdDatabase::class.java,
                    "ibd_bhakti_tv.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
