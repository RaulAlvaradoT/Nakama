package com.raulalvarado.nakama.data

import android.content.Context
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManager
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class CastRoute(
    val id: String,
    val name: String,
)

data class CastMediaRequest(
    val url: String,
    val title: String,
    val subtitle: String,
    val positionMs: Long,
    val autoplay: Boolean = true,
    val contentType: String? = null,
)

data class GoogleCastUiState(
    val routes: List<CastRoute> = emptyList(),
    val connecting: Boolean = false,
    val connectedDevice: String? = null,
    val castingTitle: String? = null,
    val error: String? = null,
)

class GoogleCastManager(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val http = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val _state = MutableStateFlow(GoogleCastUiState())
    val state: StateFlow<GoogleCastUiState> = _state.asStateFlow()

    private var sessionManager: SessionManager? = null
    private var mediaRouter: MediaRouter? = null
    private var selector: MediaRouteSelector? = null
    private var callbackRegistered = false
    private var pendingRequest: CastMediaRequest? = null
    private var enabled = false

    private val sessionListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarted(session: CastSession, sessionId: String) {
            val request = pendingRequest
            if (request != null) {
                loadOnSession(session, request)
            } else {
                _state.update {
                    it.copy(
                        connecting = false,
                        connectedDevice = session.castDevice?.friendlyName ?: "Chromecast",
                    )
                }
            }
        }

        override fun onSessionStartFailed(session: CastSession, error: Int) {
            pendingRequest = null
            _state.update {
                it.copy(connecting = false, error = "No se pudo conectar con Chromecast")
            }
        }

        override fun onSessionEnded(session: CastSession, error: Int) {
            pendingRequest = null
            _state.update {
                it.copy(connectedDevice = null, connecting = false, castingTitle = null)
            }
        }

        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
            _state.update {
                it.copy(
                    connecting = false,
                    connectedDevice = session.castDevice?.friendlyName ?: "Chromecast",
                )
            }
        }

        override fun onSessionStarting(session: CastSession) = Unit
        override fun onSessionEnding(session: CastSession) = Unit
        override fun onSessionResuming(session: CastSession, sessionId: String) = Unit
        override fun onSessionResumeFailed(session: CastSession, error: Int) = Unit
        override fun onSessionSuspended(session: CastSession, reason: Int) = Unit
    }

    private val routeCallback = object : MediaRouter.Callback() {
        override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshRoutes()
        override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshRoutes()
        override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshRoutes()
    }

    init {
        runCatching {
            val castContext = CastContext.getSharedInstance(appContext)
            sessionManager = castContext.sessionManager
            mediaRouter = MediaRouter.getInstance(appContext)
            selector = MediaRouteSelector.Builder()
                .addControlCategory(
                    CastMediaControlIntent.categoryForCast(
                        CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID,
                    )
                )
                .build()
            sessionManager?.addSessionManagerListener(sessionListener, CastSession::class.java)
            enabled = true
        }.onFailure {
            _state.update { it.copy(error = "Google Cast no está disponible en este dispositivo") }
        }
    }

    fun startDiscovery() {
        if (!enabled) return
        refreshRoutes()
        if (!callbackRegistered) {
            val routeSelector = selector ?: return
            mediaRouter?.addCallback(
                routeSelector,
                routeCallback,
                MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY,
            )
            callbackRegistered = true
        }
    }

    fun stopDiscovery() {
        if (!callbackRegistered) return
        mediaRouter?.removeCallback(routeCallback)
        callbackRegistered = false
    }

    fun refreshRoutes() {
        val router = mediaRouter ?: return
        val routeSelector = selector ?: return
        val routes = router.routes
            .filter { it.matchesSelector(routeSelector) && !it.isDefault }
            .map { CastRoute(it.id, it.name) }
            .distinctBy { it.id }
        _state.update { it.copy(routes = routes) }
    }

    fun connectAndCast(routeId: String, request: CastMediaRequest) {
        if (!enabled) {
            _state.update { it.copy(error = "Google Cast no está disponible en este dispositivo") }
            return
        }
        _state.update {
            it.copy(connecting = true, error = null, castingTitle = request.title)
        }
        scope.launch {
            val resolved = request.copy(
                contentType = request.contentType ?: resolveContentType(request.url),
            )
            pendingRequest = resolved
            val connectedSession = sessionManager?.currentCastSession?.takeIf { it.isConnected }
            if (connectedSession != null) {
                loadOnSession(connectedSession, resolved)
                return@launch
            }
            val route = mediaRouter?.routes?.firstOrNull { it.id == routeId }
            if (route == null) {
                pendingRequest = null
                _state.update {
                    it.copy(connecting = false, error = "No se encontró el dispositivo")
                }
            } else {
                mediaRouter?.selectRoute(route)
            }
        }
    }

    fun play() {
        remoteClient()?.play()
    }

    fun pause() {
        remoteClient()?.pause()
    }

    @Suppress("DEPRECATION")
    fun seekTo(positionMs: Long) {
        remoteClient()?.seek(positionMs.coerceAtLeast(0))
    }

    fun stopCast() {
        scope.launch {
            runCatching { sessionManager?.endCurrentSession(true) }
            pendingRequest = null
            _state.update {
                it.copy(
                    connectedDevice = null,
                    connecting = false,
                    castingTitle = null,
                    error = null,
                )
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    private fun loadOnSession(session: CastSession, request: CastMediaRequest) {
        val client = session.remoteMediaClient
        if (client == null) {
            _state.update {
                it.copy(connecting = false, error = "No se pudo controlar el receptor")
            }
            return
        }
        val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply {
            putString(MediaMetadata.KEY_TITLE, request.title)
            if (request.subtitle.isNotBlank()) {
                putString(MediaMetadata.KEY_SUBTITLE, request.subtitle)
            }
        }
        val mediaInfo = MediaInfo.Builder(request.url)
            .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
            .setContentType(request.contentType ?: "video/mp4")
            .setMetadata(metadata)
            .build()
        val loadData = MediaLoadRequestData.Builder()
            .setMediaInfo(mediaInfo)
            .setAutoplay(request.autoplay)
            .setCurrentTime(request.positionMs.coerceAtLeast(0))
            .build()
        client.load(loadData)
        pendingRequest = null
        _state.update {
            it.copy(
                connecting = false,
                connectedDevice = session.castDevice?.friendlyName ?: "Chromecast",
                castingTitle = request.title,
                error = null,
            )
        }
    }

    private fun remoteClient(): RemoteMediaClient? =
        sessionManager?.currentCastSession?.remoteMediaClient

    private suspend fun resolveContentType(url: String): String = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(url).head().build()
            http.newCall(request).execute().use { response ->
                val type = response.header("Content-Type")?.substringBefore(';')?.trim()
                if (!type.isNullOrBlank() && type.startsWith("video/")) type else "video/mp4"
            }
        }.getOrDefault("video/mp4")
    }
}
