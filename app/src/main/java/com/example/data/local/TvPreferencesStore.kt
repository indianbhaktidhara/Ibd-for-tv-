package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.PlaybackQualityPreference
import com.example.data.model.TvUserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tvDataStore by preferencesDataStore(name = "ibd_tv_prefs")

class TvPreferencesStore(private val context: Context) {

    private object Keys {
        val QUALITY = stringPreferencesKey("playback_quality")
        val AUTOPLAY_NEXT = booleanPreferencesKey("autoplay_next")
        val AMBIENT_BACKDROP = booleanPreferencesKey("ambient_sanctuary_backdrop")
    }

    val preferencesFlow: Flow<TvUserPreferences> = context.tvDataStore.data.map { prefs ->
        val qualityName = prefs[Keys.QUALITY] ?: PlaybackQualityPreference.HD_1080.name
        val quality = runCatching { PlaybackQualityPreference.valueOf(qualityName) }
            .getOrDefault(PlaybackQualityPreference.HD_1080)
        TvUserPreferences(
            qualityPreference = quality,
            autoplayNext = prefs[Keys.AUTOPLAY_NEXT] ?: true,
            ambientSanctuaryBackdrop = prefs[Keys.AMBIENT_BACKDROP] ?: true
        )
    }

    suspend fun setQuality(quality: PlaybackQualityPreference) {
        context.tvDataStore.edit { it[Keys.QUALITY] = quality.name }
    }

    suspend fun setAutoplayNext(enabled: Boolean) {
        context.tvDataStore.edit { it[Keys.AUTOPLAY_NEXT] = enabled }
    }

    suspend fun setAmbientBackdrop(enabled: Boolean) {
        context.tvDataStore.edit { it[Keys.AMBIENT_BACKDROP] = enabled }
    }
}
