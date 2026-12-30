package com.wrbycker.os.data

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.wrbycker.os.domain.model.BackupSnapshot
import com.wrbycker.os.domain.model.LauncherConfig
import com.wrbycker.os.domain.model.RssCachePayload
import com.wrbycker.os.domain.model.WeatherCachePayload

class JsonBackupCodec {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val configAdapter = moshi.adapter(LauncherConfig::class.java)
    private val snapshotAdapter = moshi.adapter(BackupSnapshot::class.java).indent("  ")
    private val rssAdapter = moshi.adapter(RssCachePayload::class.java)
    private val weatherAdapter = moshi.adapter(WeatherCachePayload::class.java)

    fun encodeConfig(config: LauncherConfig): String = configAdapter.toJson(config)

    fun decodeConfig(json: String): LauncherConfig? = runCatching {
        configAdapter.fromJson(json)?.let { it.copy(aiConfig = it.aiConfig.withoutRetiredDefault()) }
    }.getOrNull()

    fun exportBackupJson(config: LauncherConfig, note: String = "wrbycker OS backup"): String {
        val snapshot = BackupSnapshot(
            schemaVersion = 1,
            exportedAtEpochMs = System.currentTimeMillis(),
            note = note,
            config = config
        )
        return snapshotAdapter.toJson(snapshot)
    }

    fun importBackupJson(json: String): Result<BackupSnapshot> = runCatching {
        val parsed = snapshotAdapter.fromJson(json)
            ?: error("Archivo JSON vacío o con formato inválido.")
        require(parsed.schemaVersion >= 1) { "Versión de esquema no soportada." }
        require(parsed.config.desktopPages.isNotEmpty()) { "El respaldo no contiene páginas válidas." }
        parsed.copy(config = parsed.config.copy(aiConfig = parsed.config.aiConfig.withoutRetiredDefault()))
    }

    fun encodeRssCache(payload: RssCachePayload): String = rssAdapter.toJson(payload)

    fun decodeRssCache(json: String): RssCachePayload? = runCatching {
        rssAdapter.fromJson(json)
    }.getOrNull()

    fun encodeWeatherCache(payload: WeatherCachePayload): String = weatherAdapter.toJson(payload)

    fun decodeWeatherCache(json: String): WeatherCachePayload? = runCatching {
        weatherAdapter.fromJson(json)
    }.getOrNull()
}
