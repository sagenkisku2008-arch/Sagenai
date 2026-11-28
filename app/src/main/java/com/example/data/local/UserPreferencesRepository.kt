package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.VideoDuration
import com.example.data.model.VideoResolution
import com.example.data.model.VideoStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sagen_user_settings"
)

data class UserSettings(
    val backendBaseUrl: String = DEFAULT_BACKEND_URL,
    val defaultStyle: VideoStyle = VideoStyle.CINEMATIC,
    val defaultDuration: VideoDuration = VideoDuration.SEC_10,
    val defaultResolution: VideoResolution = VideoResolution.P720,
    val autoDownloadCompleted: Boolean = true
) {
    companion object {
        const val DEFAULT_BACKEND_URL = "http://10.0.2.2:8000"
    }
}

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val BACKEND_BASE_URL = stringPreferencesKey("backend_base_url")
        val DEFAULT_STYLE = stringPreferencesKey("default_style")
        val DEFAULT_DURATION = intPreferencesKey("default_duration_seconds")
        val DEFAULT_RESOLUTION = stringPreferencesKey("default_resolution")
        val AUTO_DOWNLOAD = booleanPreferencesKey("auto_download_completed")
    }

    val userSettingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        UserSettings(
            backendBaseUrl = prefs[Keys.BACKEND_BASE_URL]?.ifBlank { UserSettings.DEFAULT_BACKEND_URL }
                ?: UserSettings.DEFAULT_BACKEND_URL,
            defaultStyle = VideoStyle.fromApiValue(prefs[Keys.DEFAULT_STYLE] ?: VideoStyle.CINEMATIC.apiValue),
            defaultDuration = VideoDuration.fromSeconds(prefs[Keys.DEFAULT_DURATION] ?: VideoDuration.SEC_10.seconds),
            defaultResolution = VideoResolution.fromApiValue(
                prefs[Keys.DEFAULT_RESOLUTION] ?: VideoResolution.P720.apiValue
            ),
            autoDownloadCompleted = prefs[Keys.AUTO_DOWNLOAD] ?: true
        )
    }

    suspend fun updateBackendBaseUrl(url: String) {
        val sanitized = url.trim().trimEnd('/')
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.BACKEND_BASE_URL] = sanitized
        }
    }

    suspend fun updateDefaultStyle(style: VideoStyle) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_STYLE] = style.apiValue
        }
    }

    suspend fun updateDefaultDuration(duration: VideoDuration) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_DURATION] = duration.seconds
        }
    }

    suspend fun updateDefaultResolution(resolution: VideoResolution) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_RESOLUTION] = resolution.apiValue
        }
    }

    suspend fun updateAutoDownload(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.AUTO_DOWNLOAD] = enabled
        }
    }
}
