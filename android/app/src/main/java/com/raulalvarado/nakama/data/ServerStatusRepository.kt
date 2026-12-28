package com.raulalvarado.nakama.data

import android.os.SystemClock
import com.raulalvarado.nakama.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class ServerCheck(
    val online: Boolean,
    val latencyMs: Long,
    val coldStart: Boolean,
    val message: String? = null,
)

/**
 * Comprueba Railway a demanda. No se ejecuta en segundo plano para no despertar
 * el servicio y no romper el ahorro de costos.
 */
class ServerStatusRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    private val healthUrl = BuildConfig.API_BASE_URL.trimEnd('/') + "/health"

    suspend fun check(): ServerCheck = withContext(Dispatchers.IO) {
        val started = SystemClock.elapsedRealtime()
        val first = probe()
        if (first.ok) {
            val elapsed = SystemClock.elapsedRealtime() - started
            return@withContext ServerCheck(
                online = true,
                latencyMs = elapsed,
                coldStart = elapsed >= 3_000,
            )
        }

        // Railway puede devolver 502 en la primera petición mientras despierta.
        if (first.status == 502 || first.status == 503) {
            delay(2_000)
            val second = probe()
            val elapsed = SystemClock.elapsedRealtime() - started
            return@withContext ServerCheck(
                online = second.ok,
                latencyMs = elapsed,
                coldStart = second.ok,
                message = if (second.ok) null else second.error,
            )
        }

        ServerCheck(
            online = false,
            latencyMs = SystemClock.elapsedRealtime() - started,
            coldStart = false,
            message = first.error,
        )
    }

    private fun probe(): ProbeResult = runCatching {
        val request = Request.Builder()
            .url(healthUrl)
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            val health = runCatching {
                ApiClient.json.decodeFromString(HealthResponse.serializer(), body)
            }.getOrNull()
            val ok = response.isSuccessful && health?.ok == true
            ProbeResult(
                ok = ok,
                status = response.code,
                error = when {
                    ok -> null
                    health?.error != null -> health.error
                    body.isNotBlank() -> body.take(120)
                    else -> "HTTP ${response.code}"
                },
            )
        }
    }.getOrElse { error ->
        ProbeResult(
            ok = false,
            status = 0,
            error = error.message ?: "Sin conexión",
        )
    }

    private data class ProbeResult(
        val ok: Boolean,
        val status: Int,
        val error: String?,
    )
}
