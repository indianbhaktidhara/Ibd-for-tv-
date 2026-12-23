package com.example

import android.app.Application
import com.example.data.local.IbdDatabase
import com.example.data.local.TvPreferencesStore
import com.example.data.remote.YouTubeDataApiService
import com.example.data.remote.YouTubeWebChannelExtractor
import com.example.data.repository.ChannelRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Cache
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

class IbdBhaktiApplication : Application() {

    val database: IbdDatabase by lazy { IbdDatabase.getInstance(this) }

    val preferencesStore: TvPreferencesStore by lazy { TvPreferencesStore(this) }

    val okHttpClient: OkHttpClient by lazy {
        val cacheDir = File(cacheDir, "http_cache")
        OkHttpClient.Builder()
            .cache(Cache(cacheDir, 20L * 1024 * 1024))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val youTubeDataApiService: YouTubeDataApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://www.googleapis.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(YouTubeDataApiService::class.java)
    }

    private val webExtractor: YouTubeWebChannelExtractor by lazy {
        YouTubeWebChannelExtractor(okHttpClient)
    }

    val repository: ChannelRepository by lazy {
        ChannelRepository(
            apiService = youTubeDataApiService,
            webExtractor = webExtractor,
            cacheDao = database.channelCacheDao(),
            libraryDao = database.libraryDao(),
            preferencesStore = preferencesStore
        )
    }
}
