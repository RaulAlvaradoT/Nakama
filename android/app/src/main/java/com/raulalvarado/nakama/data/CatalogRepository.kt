package com.raulalvarado.nakama.data

import android.content.Context
import com.raulalvarado.nakama.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.time.OffsetDateTime
import java.util.concurrent.TimeUnit

class CatalogRepository(
    private val context: Context,
    private val api: NakamaApi = ApiClient.api,
) {
    private val json = ApiClient.json
    private val cacheFile = File(context.filesDir, "catalog.json")
    private val r2Base = BuildConfig.R2_BASE_URL.trimEnd('/')
    private val r2Http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cached: CatalogDto? = null

    fun current(): CatalogDto? = cached

    suspend fun loadLocal(): CatalogDto = withContext(Dispatchers.IO) {
        cached?.let { return@withContext it }

        val fromCache = runCatching {
            if (cacheFile.exists()) json.decodeFromString(CatalogDto.serializer(), cacheFile.readText())
            else null
        }.getOrNull()

        val catalog = fromCache ?: runCatching {
            context.assets.open("catalog.seed.json").bufferedReader().use { reader ->
                json.decodeFromString(CatalogDto.serializer(), reader.readText())
            }
        }.getOrElse { error ->
            throw IllegalStateException("No se pudo leer el catálogo local: ${error.message}", error)
        }

        cached = catalog
        CatalogCache.version = catalog.version
        catalog
    }

    /**
     * Comprueba primero el catálogo estático publicado en R2 para no despertar
     * la API de Railway en cada arranque. La actualización manual usa la API
     * para traer los cambios del editor al instante.
     */
    suspend fun refreshRemote(forceApi: Boolean = false): CatalogDto? = withContext(Dispatchers.IO) {
        val local = cached ?: loadLocal()

        val remoteVersion = if (forceApi) {
            api.catalogVersion()
        } else {
            runCatching { fetchR2Version() }.getOrElse { api.catalogVersion() }
        }
        if (remoteVersion.version == local.version) return@withContext null
        if (isOlderThanLocal(remoteVersion.updatedAt, local)) return@withContext null

        val remote = if (forceApi) {
            api.catalog()
        } else {
            runCatching { fetchR2Catalog(remoteVersion.version) }
                .getOrNull()
                ?.takeIf { it.version == remoteVersion.version }
                ?: api.catalog()
        }

        if (remote.version == local.version) return@withContext null
        if (isOlderThanLocal(remote.generatedAt, local)) return@withContext null

        cacheFile.writeText(json.encodeToString(CatalogDto.serializer(), remote))
        cached = remote
        CatalogCache.version = remote.version
        remote
    }

    private fun fetchR2Version(): VersionResponse {
        // El query evita que el CDN sirva una versión antigua del archivo pequeño.
        val stamp = System.currentTimeMillis() / 60_000
        val request = Request.Builder()
            .url("$r2Base/version.json?t=$stamp")
            .header("Accept", "application/json")
            .build()
        r2Http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("R2 version HTTP ${response.code}")
            }
            val body = unwrapJson(response.body?.string().orEmpty())
            if (body.isBlank()) throw IllegalStateException("R2 version vacío")
            return json.decodeFromString(VersionResponse.serializer(), body)
        }
    }

    private fun fetchR2Catalog(version: String): CatalogDto {
        val request = Request.Builder()
            .url("$r2Base/catalog.json?v=$version")
            .header("Accept", "application/json")
            .build()
        r2Http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("R2 catalog HTTP ${response.code}")
            }
            val body = unwrapJson(response.body?.string().orEmpty())
            if (body.isBlank()) throw IllegalStateException("R2 catalog vacío")
            return json.decodeFromString(CatalogDto.serializer(), body)
        }
    }

    /**
     * Algunos clientes de R2 guardan el cuerpo como una cadena JSON en vez del
     * objeto. Aceptamos ambos formatos sin romper la carga del catálogo.
     */
    private fun unwrapJson(body: String): String {
        val element = runCatching { json.parseToJsonElement(body) }.getOrNull() ?: return body
        return if (element is JsonPrimitive && element.isString) element.content else body
    }

    private fun isOlderThanLocal(remoteUpdatedAt: String?, local: CatalogDto): Boolean {
        val remote = parseIso(remoteUpdatedAt) ?: return false
        val localTime = parseIso(local.generatedAt) ?: return false
        return remote < localTime
    }

    private fun parseIso(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        return runCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrNull()
    }
}
