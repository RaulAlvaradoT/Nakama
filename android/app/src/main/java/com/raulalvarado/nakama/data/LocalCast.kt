package com.raulalvarado.nakama.data

import android.content.Context
import android.content.res.Configuration
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

data class CastDeviceInfo(
    val id: String,
    val name: String,
    val host: String,
    val port: Int,
)

@Serializable
private data class CastDiscoveryRequest(val type: String)

@Serializable
private data class CastDiscoveryResponse(
    val type: String = "nakama-tv",
    val id: String,
    val name: String,
    val port: Int,
)

@Serializable
data class LocalCastStartRequest(
    val episodeKey: String,
    val sourceIndex: Int = 0,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val title: String = "",
    val arcTitle: String = "",
    val senderName: String = "Móvil",
)

@Serializable
data class LocalCastControlRequest(
    val action: String,
    val positionMs: Long = 0,
)

@Serializable
data class LocalCastPlaybackState(
    val active: Boolean = false,
    val episodeKey: String = "",
    val title: String = "",
    val arcTitle: String = "",
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val isPlaying: Boolean = false,
    val sourceIndex: Int = 0,
    val senderName: String = "",
)

@Serializable
private data class LocalCastAck(
    val ok: Boolean = true,
    val error: String? = null,
)

data class CastStartEvent(
    val id: Long,
    val request: LocalCastStartRequest,
)

data class LocalCastControl(
    val action: String,
    val positionMs: Long,
)

fun Context.isTelevisionDevice(): Boolean {
    val uiMode = getSystemService(Context.UI_MODE_SERVICE) as? android.app.UiModeManager
    return packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK) ||
        uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
}

object LocalCastServer {
    const val DISCOVERY_PORT = 47_778
    const val HTTP_PORT = 47_777

    private val json = ApiClient.json
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val nextEventId = AtomicLong(0)

    private val _requests = MutableSharedFlow<CastStartEvent>(extraBufferCapacity = 8)
    val requests = _requests.asSharedFlow()

    private val _controls = MutableSharedFlow<LocalCastControl>(extraBufferCapacity = 16)
    val controls = _controls.asSharedFlow()

    private val _state = MutableStateFlow(LocalCastPlaybackState())
    val state: StateFlow<LocalCastPlaybackState> = _state.asStateFlow()

    @Volatile
    private var started = false
    private var deviceId = ""
    private var deviceName = "Nakama TV"
    private var multicastLock: WifiManager.MulticastLock? = null

    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        deviceId = android.provider.Settings.Secure.getString(
            app.contentResolver,
            android.provider.Settings.Secure.ANDROID_ID,
        ) ?: java.util.UUID.randomUUID().toString()
        deviceName = Build.MODEL.takeIf { it.isNotBlank() }?.let { model ->
            if (model.startsWith("AFT", ignoreCase = true)) "Fire TV" else model
        } ?: "Nakama TV"

        val wifi = app.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        multicastLock = wifi?.createMulticastLock("nakama-cast")?.apply {
            setReferenceCounted(false)
            runCatching { acquire() }
        }

        scope.launch {
            runCatching { serveHttp() }
                .onFailure { Log.w("LocalCast", "HTTP server: ${it.message}") }
        }
        scope.launch {
            runCatching { serveDiscovery() }
                .onFailure { Log.w("LocalCast", "UDP server: ${it.message}") }
        }
    }

    fun updatePlayback(
        episodeKey: String,
        title: String,
        arcTitle: String,
        positionMs: Long,
        durationMs: Long,
        isPlaying: Boolean,
        sourceIndex: Int,
    ) {
        _state.update { current ->
            if (!current.active) return@update current
            current.copy(
                episodeKey = episodeKey,
                title = title,
                arcTitle = arcTitle,
                positionMs = positionMs.coerceAtLeast(0),
                durationMs = durationMs.coerceAtLeast(0),
                isPlaying = isPlaying,
                sourceIndex = sourceIndex,
            )
        }
    }

    fun updateEpisode(episodeKey: String) {
        _state.update { current ->
            if (!current.active) current
            else current.copy(episodeKey = episodeKey, positionMs = 0, durationMs = 0, isPlaying = true)
        }
    }

    fun stopSession() {
        _state.value = LocalCastPlaybackState()
    }

    private suspend fun serveHttp() {
        ServerSocket().use { server ->
            server.reuseAddress = true
            server.bind(InetSocketAddress(HTTP_PORT))
            while (true) {
                val socket = server.accept()
                scope.launch {
                    runCatching { handleHttp(socket) }
                        .onFailure { Log.w("LocalCast", "HTTP request: ${it.message}") }
                }
            }
        }
    }

    private fun handleHttp(socket: Socket) {
        socket.use { client ->
            client.soTimeout = 5_000
            val input = BufferedInputStream(client.getInputStream())
            val requestLine = readAsciiLine(input) ?: return
            val parts = requestLine.split(' ')
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val path = parts[1].substringBefore('?')

            var contentLength = 0
            while (true) {
                val line = readAsciiLine(input) ?: break
                if (line.isEmpty()) break
                if (line.startsWith("Content-Length:", ignoreCase = true)) {
                    contentLength = line.substringAfter(':').trim().toIntOrNull() ?: 0
                }
            }

            val body = if (contentLength > 0) {
                val bytes = ByteArray(contentLength)
                var read = 0
                while (read < contentLength) {
                    val count = input.read(bytes, read, contentLength - read)
                    if (count < 0) break
                    read += count
                }
                bytes.copyOf(read).toString(Charsets.UTF_8)
            } else {
                ""
            }

            val (status, responseBody) = route(method, path, body)
            val responseBytes = responseBody.toByteArray(Charsets.UTF_8)
            val reason = if (status == 200) "OK" else "Error"
            val headers = buildString {
                append("HTTP/1.1 $status $reason\r\n")
                append("Content-Type: application/json; charset=utf-8\r\n")
                append("Content-Length: ${responseBytes.size}\r\n")
                append("Connection: close\r\n\r\n")
            }
            client.getOutputStream().apply {
                write(headers.toByteArray(Charsets.US_ASCII))
                write(responseBytes)
                flush()
            }
        }
    }

    private fun route(method: String, path: String, body: String): Pair<Int, String> {
        return when {
            method == "GET" && path == "/cast/state" -> {
                200 to json.encodeToString(LocalCastPlaybackState.serializer(), _state.value)
            }

            method == "POST" && path == "/cast/start" -> {
                val request = runCatching {
                    json.decodeFromString(LocalCastStartRequest.serializer(), body)
                }.getOrNull()
                if (request == null) {
                    400 to json.encodeToString(
                        LocalCastAck.serializer(),
                        LocalCastAck(ok = false, error = "Solicitud inválida"),
                    )
                } else {
                    val id = nextEventId.incrementAndGet()
                    _state.value = LocalCastPlaybackState(
                        active = true,
                        episodeKey = request.episodeKey,
                        title = request.title,
                        arcTitle = request.arcTitle,
                        positionMs = request.positionMs.coerceAtLeast(0),
                        durationMs = request.durationMs.coerceAtLeast(0),
                        isPlaying = true,
                        sourceIndex = request.sourceIndex.coerceAtLeast(0),
                        senderName = request.senderName,
                    )
                    _requests.tryEmit(CastStartEvent(id, request))
                    200 to json.encodeToString(LocalCastAck.serializer(), LocalCastAck(ok = true))
                }
            }

            method == "POST" && path == "/cast/control" -> {
                val request = runCatching {
                    json.decodeFromString(LocalCastControlRequest.serializer(), body)
                }.getOrNull()
                if (request == null) {
                    400 to json.encodeToString(
                        LocalCastAck.serializer(),
                        LocalCastAck(ok = false, error = "Solicitud inválida"),
                    )
                } else {
                    when (request.action) {
                        "play" -> _state.update { it.copy(isPlaying = true) }
                        "pause" -> _state.update { it.copy(isPlaying = false) }
                        "seek" -> _state.update { it.copy(positionMs = request.positionMs.coerceAtLeast(0)) }
                        "stop" -> _state.value = LocalCastPlaybackState()
                    }
                    _controls.tryEmit(LocalCastControl(request.action, request.positionMs))
                    200 to json.encodeToString(LocalCastAck.serializer(), LocalCastAck(ok = true))
                }
            }

            else -> 404 to json.encodeToString(
                LocalCastAck.serializer(),
                LocalCastAck(ok = false, error = "No encontrado"),
            )
        }
    }

    private fun serveDiscovery() {
        DatagramSocket(null).use { socket ->
            socket.reuseAddress = true
            socket.bind(InetSocketAddress(DISCOVERY_PORT))
            val buffer = ByteArray(1024)
            while (true) {
                val packet = DatagramPacket(buffer, buffer.size)
                socket.receive(packet)
                val text = String(packet.data, packet.offset, packet.length, Charsets.UTF_8)
                if (!text.contains("nakama.discover")) continue
                val response = json.encodeToString(
                    CastDiscoveryResponse.serializer(),
                    CastDiscoveryResponse(id = deviceId, name = deviceName, port = HTTP_PORT),
                ).toByteArray(Charsets.UTF_8)
                socket.send(DatagramPacket(response, response.size, packet.address, packet.port))
            }
        }
    }

    private fun readAsciiLine(input: BufferedInputStream): String? {
        val buffer = ByteArrayOutputStream()
        while (true) {
            val byte = input.read()
            if (byte < 0) {
                return if (buffer.size() == 0) null else buffer.toString(Charsets.ISO_8859_1.name())
            }
            if (byte == '\n'.code) break
            if (byte != '\r'.code) buffer.write(byte)
        }
        return buffer.toString(Charsets.ISO_8859_1.name())
    }
}

object LocalCastClient {
    private val json = ApiClient.json
    private val http = OkHttpClient.Builder()
        .connectTimeout(1, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.SECONDS)
        .writeTimeout(2, TimeUnit.SECONDS)
        .build()

    suspend fun discover(timeoutMs: Long = 2_000): List<CastDeviceInfo> = withContext(Dispatchers.IO) {
        val socket = DatagramSocket().apply {
            broadcast = true
            soTimeout = timeoutMs.toInt()
        }
        try {
            val payload = json.encodeToString(
                CastDiscoveryRequest.serializer(),
                CastDiscoveryRequest("nakama.discover"),
            ).toByteArray(Charsets.UTF_8)
            val targets = broadcastAddresses()
            targets.forEach { address ->
                runCatching {
                    socket.send(DatagramPacket(payload, payload.size, InetAddress.getByName(address), LocalCastServer.DISCOVERY_PORT))
                }
            }

            val found = linkedMapOf<String, CastDeviceInfo>()
            val deadline = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < deadline) {
                val remaining = (deadline - System.currentTimeMillis()).coerceAtLeast(50)
                socket.soTimeout = remaining.toInt()
                val buffer = ByteArray(1024)
                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    socket.receive(packet)
                } catch (_: SocketTimeoutException) {
                    break
                }
                val text = String(packet.data, packet.offset, packet.length, Charsets.UTF_8)
                val response = runCatching {
                    json.decodeFromString(CastDiscoveryResponse.serializer(), text)
                }.getOrNull() ?: continue
                if (response.type != "nakama-tv") continue
                val host = packet.address.hostAddress ?: continue
                found[response.id] = CastDeviceInfo(
                    id = response.id,
                    name = response.name,
                    host = host,
                    port = response.port,
                )
            }
            found.values.toList()
        } finally {
            socket.close()
        }
    }

    private fun broadcastAddresses(): Set<String> {
        val addresses = linkedSetOf("255.255.255.255")
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val networkInterface = interfaces.nextElement()
                if (!networkInterface.isUp || networkInterface.isLoopback) continue
                for (interfaceAddress in networkInterface.interfaceAddresses) {
                    interfaceAddress.broadcast?.hostAddress?.let(addresses::add)
                }
            }
        }
        return addresses
    }

    suspend fun start(device: CastDeviceInfo, request: LocalCastStartRequest): Boolean {
        val body = json.encodeToString(LocalCastStartRequest.serializer(), request)
        return post(device, "/cast/start", body)
    }

    suspend fun control(device: CastDeviceInfo, action: String, positionMs: Long = 0): Boolean {
        val body = json.encodeToString(
            LocalCastControlRequest.serializer(),
            LocalCastControlRequest(action, positionMs),
        )
        return post(device, "/cast/control", body)
    }

    suspend fun playbackState(device: CastDeviceInfo): LocalCastPlaybackState? =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url("http://${device.host}:${device.port}/cast/state")
                    .get()
                    .build()
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val body = response.body?.string().orEmpty()
                    json.decodeFromString(LocalCastPlaybackState.serializer(), body)
                }
            }.getOrNull()
        }

    private suspend fun post(device: CastDeviceInfo, path: String, body: String): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url("http://${device.host}:${device.port}$path")
                    .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                http.newCall(request).execute().use { it.isSuccessful }
            }.getOrDefault(false)
        }
}
