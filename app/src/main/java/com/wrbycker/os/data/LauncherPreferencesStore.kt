package com.wrbycker.os.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.wrbycker.os.domain.model.LauncherConfig
import com.wrbycker.os.domain.model.RssCachePayload
import com.wrbycker.os.domain.model.WeatherCachePayload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

interface RssCacheStore {
    suspend fun saveRssCache(payload: RssCachePayload)
    suspend fun loadRssCache(): RssCachePayload?
}

interface WeatherCacheStore {
    suspend fun saveWeatherCache(payload: WeatherCachePayload)
    suspend fun loadWeatherCache(): WeatherCachePayload?
}

private val Context.wrbyckerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "wrbycker_os_prefs"
)

class LauncherPreferencesStore(
    private val context: Context,
    private val codec: JsonBackupCodec = JsonBackupCodec()
) : RssCacheStore, WeatherCacheStore {
    private val configKey = stringPreferencesKey("launcher_config_json")
    private val preThemeBackupKey = stringPreferencesKey("pre_theme_backup_json")
    private val rssCacheKey = stringPreferencesKey("pulse_rss_cache_json")
    private val weatherCacheKey = stringPreferencesKey("open_meteo_weather_cache_json")

    val configFlow: Flow<LauncherConfig> = context.wrbyckerDataStore.data.map { prefs ->
        val raw = prefs[configKey]
        if (raw.isNullOrBlank()) LauncherConfig() else codec.decodeConfig(raw) ?: LauncherConfig()
    }

    val hasPreThemeBackupFlow: Flow<Boolean> = context.wrbyckerDataStore.data.map { prefs ->
        !prefs[preThemeBackupKey].isNullOrBlank()
    }

    suspend fun saveConfig(config: LauncherConfig) {
        val encoded = codec.encodeConfig(config)
        context.wrbyckerDataStore.edit { prefs ->
            prefs[configKey] = encoded
        }
    }

    suspend fun savePreThemeBackup(currentConfig: LauncherConfig) {
        val backupJson = codec.exportBackupJson(currentConfig, note = "Respaldo automático pre-tema")
        context.wrbyckerDataStore.edit { prefs ->
            prefs[preThemeBackupKey] = backupJson
        }
    }

    suspend fun restorePreThemeBackup(): LauncherConfig? {
        val raw = context.wrbyckerDataStore.data.first()[preThemeBackupKey] ?: return null
        val restored = codec.importBackupJson(raw).getOrNull()?.config ?: return null
        saveConfig(restored)
        return restored
    }

    override suspend fun saveRssCache(payload: RssCachePayload) {
        val encoded = codec.encodeRssCache(payload)
        context.wrbyckerDataStore.edit { prefs ->
            prefs[rssCacheKey] = encoded
        }
    }

    override suspend fun loadRssCache(): RssCachePayload? {
        val raw = context.wrbyckerDataStore.data.first()[rssCacheKey] ?: return null
        return codec.decodeRssCache(raw)
    }

    override suspend fun saveWeatherCache(payload: WeatherCachePayload) {
        val encoded = codec.encodeWeatherCache(payload)
        context.wrbyckerDataStore.edit { prefs ->
            prefs[weatherCacheKey] = encoded
        }
    }

    override suspend fun loadWeatherCache(): WeatherCachePayload? {
        val raw = context.wrbyckerDataStore.data.first()[weatherCacheKey] ?: return null
        return codec.decodeWeatherCache(raw)
    }

    fun exportJson(config: LauncherConfig): String = codec.exportBackupJson(config)

    fun parseImportJson(json: String) = codec.importBackupJson(json)
}
