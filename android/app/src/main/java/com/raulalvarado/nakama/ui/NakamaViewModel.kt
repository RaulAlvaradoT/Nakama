package com.raulalvarado.nakama.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.raulalvarado.nakama.BuildConfig
import com.raulalvarado.nakama.NakamaApplication
import com.raulalvarado.nakama.data.AdminLoginRequest
import com.raulalvarado.nakama.data.CatalogCache
import com.raulalvarado.nakama.data.CastStartEvent
import com.raulalvarado.nakama.data.CatalogDto
import com.raulalvarado.nakama.data.CreateProfileRequest
import com.raulalvarado.nakama.data.EpisodeDto
import com.raulalvarado.nakama.data.EpisodeRef
import com.raulalvarado.nakama.data.LocalCastServer
import com.raulalvarado.nakama.data.ProfileDto
import com.raulalvarado.nakama.data.ProgressEntity
import com.raulalvarado.nakama.data.UpdateInfo
import com.raulalvarado.nakama.data.UpdateProfileRequest
import com.raulalvarado.nakama.data.findEpisode
import com.raulalvarado.nakama.data.nextAvailableEpisode
import com.raulalvarado.nakama.data.previousEpisode
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.util.UUID

data class ServerStatusUi(
    val checking: Boolean = false,
    val online: Boolean? = null,
    val latencyMs: Long? = null,
    val coldStart: Boolean = false,
    val message: String? = null,
    val checkedAt: Long? = null,
)

data class UiState(
    val ownerMode: Boolean = false,
    val ownerUnlocking: Boolean = false,
    val ownerError: String? = null,
    val loading: Boolean = true,
    val catalog: CatalogDto? = null,
    val profiles: List<ProfileDto> = emptyList(),
    val profilesLoading: Boolean = true,
    val selectedProfile: ProfileDto? = null,
    val lastProfileSlug: String? = null,
    val progress: Map<String, ProgressEntity> = emptyMap(),
    val error: String? = null,
    val profileSaving: Boolean = false,
    val profileError: String? = null,
    val catalogRefreshing: Boolean = false,
    val catalogRefreshMessage: String? = null,
    val progressClearing: Boolean = false,
    val syncing: Boolean = false,
    val syncMessage: String? = null,
    val server: ServerStatusUi = ServerStatusUi(),
    val updateChecking: Boolean = false,
    val updateInfo: UpdateInfo? = null,
    val updateDownloading: Boolean = false,
    val updateProgress: Float = 0f,
    val updateMessage: String? = null,
    val updateError: Boolean = false,
    val castRequest: CastStartEvent? = null,
)

class NakamaViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as NakamaApplication).container
    private val catalogRepository = container.catalogRepository
    private val progressRepository = container.progressRepository
    private val profileStore = container.profileStore
    private val coverPreloader = container.coverPreloader
    private val serverStatusRepository = container.serverStatusRepository
    private val updateRepository = container.updateRepository

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var progressJob: Job? = null
    private var syncJob: Job? = null
    private var lastProfileJob: Job? = null
    private var autoOpenDone = false

    init {
        loadCatalog()
        autoCheckUpdates()
        viewModelScope.launch {
            LocalCastServer.requests.collect { event ->
                if (_state.value.selectedProfile == null && _state.value.profiles.isNotEmpty()) {
                    selectProfile(_state.value.profiles.first())
                }
                _state.update { it.copy(castRequest = event) }
            }
        }
        viewModelScope.launch {
            val owner = runCatching { profileStore.ownerModeNow() }.getOrDefault(false)
            CatalogCache.showCovers = owner
            _state.update { it.copy(ownerMode = owner, profilesLoading = true) }
            observeLastProfile(owner)
            if (owner) {
                _state.value.catalog?.let { coverPreloader.preload(it) }
                loadProfiles()
            } else {
                loadFriendProfiles()
            }
        }
    }

    private fun observeLastProfile(owner: Boolean) {
        lastProfileJob?.cancel()
        lastProfileJob = viewModelScope.launch {
            val flow = if (owner) profileStore.lastProfile else profileStore.friendLastProfile
            flow.collect { slug ->
                _state.update { it.copy(lastProfileSlug = slug) }
                tryOpenLastProfile()
            }
        }
    }

    private fun tryOpenLastProfile() {
        if (autoOpenDone) return
        val current = _state.value
        if (current.selectedProfile != null) {
            autoOpenDone = true
            return
        }
        val last = current.lastProfileSlug ?: return
        val profiles = current.profiles
        if (profiles.isEmpty()) return

        autoOpenDone = true
        val profile = profiles.firstOrNull { it.slug == last }
        if (profile != null) {
            selectProfile(profile)
        } else {
            _state.update { it.copy(lastProfileSlug = null) }
            viewModelScope.launch {
                if (_state.value.ownerMode) profileStore.setLastProfile(null) else profileStore.setFriendLastProfile(null)
            }
        }
    }

    private fun loadCatalog() {
        viewModelScope.launch {
            runCatching { catalogRepository.loadLocal() }
                .onSuccess { local ->
                    _state.update { it.copy(catalog = local, loading = false) }
                    coverPreloader.preload(local)
                    runCatching { catalogRepository.refreshRemote(forceApi = false) }
                        .onSuccess { remote ->
                            if (remote != null) {
                                _state.update { it.copy(catalog = remote) }
                                coverPreloader.preload(remote)
                            }
                        }
                        .onFailure { error ->
                            _state.update { it.copy(error = "Sin conexión: usando catálogo guardado (${error.message})") }
                        }
                }
                .onFailure { error ->
                    Log.e("Nakama", "No se pudo cargar el catálogo local", error)
                    _state.update { it.copy(loading = false, error = error.message ?: "No se pudo cargar el catálogo") }
                }
        }
    }

    fun reloadCatalog() {
        _state.update { it.copy(loading = true, error = null) }
        loadCatalog()
    }

    private fun loadFriendProfiles() {
        viewModelScope.launch {
            _state.update { it.copy(profilesLoading = true) }
            val profiles = runCatching { profileStore.friendProfiles.first() }.getOrDefault(emptyList())
            val last = runCatching { profileStore.friendLastProfile.first() }.getOrNull()
            _state.update {
                it.copy(
                    profiles = profiles,
                    lastProfileSlug = last,
                    profilesLoading = false,
                )
            }
            tryOpenLastProfile()
        }
    }

    private fun loadProfiles(force: Boolean = false) {
        if (!_state.value.ownerMode) {
            loadFriendProfiles()
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(profilesLoading = true) }

            val cached = runCatching { profileStore.cachedProfiles.first() }.getOrDefault(emptyList())
            if (cached.isNotEmpty()) {
                _state.update { it.copy(profiles = cached) }
            }
            val last = runCatching { profileStore.lastProfile.first() }.getOrNull()
            _state.update { it.copy(lastProfileSlug = last) }
            tryOpenLastProfile()

            val syncedAt = runCatching { profileStore.profilesSyncedAt() }.getOrDefault(0L)
            val cacheIsFresh = cached.isNotEmpty() &&
                System.currentTimeMillis() - syncedAt < PROFILE_REFRESH_INTERVAL_MS
            if (!force && cacheIsFresh) {
                _state.update { it.copy(profilesLoading = false) }
                return@launch
            }

            val remote = runCatching {
                com.raulalvarado.nakama.data.ApiClient.api.profiles().profiles
            }.getOrNull()

            if (remote == null) {
                _state.update { it.copy(profilesLoading = false) }
                return@launch
            }

            profileStore.setCachedProfiles(remote)
            runCatching { profileStore.setProfilesSyncedAt(System.currentTimeMillis()) }
            _state.update { current ->
                val selected = current.selectedProfile?.let { active ->
                    remote.firstOrNull { it.slug == active.slug }
                }
                current.copy(
                    profiles = remote,
                    selectedProfile = selected,
                    profilesLoading = false,
                )
            }

            if (last != null && remote.none { it.slug == last }) {
                profileStore.setLastProfile(null)
            }
            tryOpenLastProfile()
        }
    }

    fun refresh() {
        if (_state.value.catalogRefreshing) return
        viewModelScope.launch {
            _state.update { it.copy(catalogRefreshing = true, catalogRefreshMessage = null) }
            runCatching { catalogRepository.refreshRemote(forceApi = true) }
                .onSuccess { remote ->
                    if (remote != null) coverPreloader.preload(remote)
                    _state.update {
                        it.copy(
                            catalog = remote ?: it.catalog,
                            catalogRefreshing = false,
                            catalogRefreshMessage = if (remote != null) {
                                "Catálogo actualizado"
                            } else {
                                "El catálogo ya está al día"
                            },
                            error = null,
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            catalogRefreshing = false,
                            catalogRefreshMessage = "No se pudo actualizar: ${error.message}",
                        )
                    }
                }
            loadProfiles(force = true)
        }
    }

    fun selectProfile(profile: ProfileDto) {
        autoOpenDone = true
        val ownerMode = _state.value.ownerMode
        progressJob?.cancel()
        syncJob?.cancel()
        _state.update {
            it.copy(
                selectedProfile = profile,
                progress = emptyMap(),
                error = null,
                syncMessage = null,
            )
        }
        viewModelScope.launch {
            if (ownerMode) profileStore.setLastProfile(profile.slug) else profileStore.setFriendLastProfile(profile.slug)
        }

        // El progreso local se muestra de inmediato; la sincronización remota
        // solo existe en modo dueño para no exponer datos de los amigos.
        progressJob = viewModelScope.launch {
            progressRepository.observe(profile.slug).collect { list ->
                _state.update { it.copy(progress = list.associateBy { item -> item.episodeKey }) }
            }
        }
        if (ownerMode) {
            syncJob = viewModelScope.launch {
                val now = System.currentTimeMillis()
                val lastSync = runCatching { profileStore.progressSyncedAt(profile.slug) }.getOrDefault(0L)
                if (now - lastSync > PROGRESS_REFRESH_INTERVAL_MS) {
                    if (progressRepository.sync(profile.slug)) {
                        profileStore.setProgressSyncedAt(profile.slug, now)
                    }
                } else {
                    runCatching { progressRepository.push(profile.slug) }
                }
            }
        }
    }

    fun clearProfile() {
        autoOpenDone = true
        progressJob?.cancel()
        progressJob = null
        syncJob?.cancel()
        syncJob = null
        _state.update { it.copy(selectedProfile = null, progress = emptyMap(), syncMessage = null) }
    }

    fun clearProgress() {
        val profile = _state.value.selectedProfile ?: return
        if (_state.value.progressClearing) return
        val ownerMode = _state.value.ownerMode
        viewModelScope.launch {
            _state.update { it.copy(progressClearing = true, error = null) }
            runCatching {
                if (ownerMode) progressRepository.clear(profile.slug) else progressRepository.clearLocal(profile.slug)
            }
                .onSuccess {
                    if (ownerMode) {
                        runCatching { profileStore.setProgressSyncedAt(profile.slug, System.currentTimeMillis()) }
                    }
                    _state.update {
                        it.copy(
                            progress = emptyMap(),
                            progressClearing = false,
                            error = null,
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            progressClearing = false,
                            error = "No se pudo limpiar el progreso: ${error.message}",
                        )
                    }
                }
        }
    }

    fun createProfile(
        displayName: String,
        avatarKey: String,
        onCreated: (ProfileDto) -> Unit = {},
    ) {
        val name = displayName.trim()
        if (name.isBlank()) {
            _state.update { it.copy(profileError = "Escribe un nombre para el perfil") }
            return
        }
        if (!_state.value.ownerMode) {
            createLocalProfile(name, avatarKey, onCreated)
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(profileSaving = true, profileError = null) }
            runCatching {
                com.raulalvarado.nakama.data.ApiClient.api.createProfile(
                    CreateProfileRequest(displayName = name, avatarKey = avatarKey),
                )
            }.onSuccess { response ->
                val profile = response.profile
                if (profile == null) {
                    _state.update { it.copy(profileSaving = false, profileError = "La API no devolvió el perfil creado") }
                    return@onSuccess
                }
                _state.update { current ->
                    current.copy(
                        profiles = current.profiles + profile,
                        profileSaving = false,
                        profileError = null,
                    )
                }
                profileStore.setCachedProfiles(_state.value.profiles)
                onCreated(profile)
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        profileSaving = false,
                        profileError = "No se pudo crear el perfil: ${error.message}",
                    )
                }
            }
        }
    }

    private fun createLocalProfile(
        name: String,
        avatarKey: String,
        onCreated: (ProfileDto) -> Unit,
    ) {
        viewModelScope.launch {
            _state.update { it.copy(profileSaving = true, profileError = null) }
            val current = _state.value.profiles
            val profile = ProfileDto(
                slug = "local-" + UUID.randomUUID().toString().take(8),
                displayName = name,
                avatarKey = avatarKey,
                color = LOCAL_PROFILE_COLORS[current.size % LOCAL_PROFILE_COLORS.size],
            )
            val updated = current + profile
            _state.update {
                it.copy(
                    profiles = updated,
                    profileSaving = false,
                    profileError = null,
                )
            }
            profileStore.setFriendProfiles(updated)
            onCreated(profile)
        }
    }

    fun updateProfile(
        profile: ProfileDto,
        displayName: String,
        avatarKey: String,
        onUpdated: (ProfileDto) -> Unit = {},
    ) {
        val name = displayName.trim()
        if (name.isBlank()) {
            _state.update { it.copy(profileError = "Escribe un nombre para el perfil") }
            return
        }
        if (!_state.value.ownerMode) {
            viewModelScope.launch {
                _state.update { it.copy(profileSaving = true, profileError = null) }
                val updated = profile.copy(displayName = name, avatarKey = avatarKey)
                val profiles = _state.value.profiles.map { if (it.slug == updated.slug) updated else it }
                _state.update { current ->
                    current.copy(
                        profiles = profiles,
                        selectedProfile = if (current.selectedProfile?.slug == updated.slug) updated else current.selectedProfile,
                        profileSaving = false,
                        profileError = null,
                    )
                }
                profileStore.setFriendProfiles(profiles)
                onUpdated(updated)
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(profileSaving = true, profileError = null) }
            runCatching {
                com.raulalvarado.nakama.data.ApiClient.api.updateProfile(
                    profile.slug,
                    UpdateProfileRequest(displayName = name, avatarKey = avatarKey),
                )
            }.onSuccess { response ->
                val updated = response.profile ?: profile.copy(displayName = name, avatarKey = avatarKey)
                _state.update { current ->
                    current.copy(
                        profiles = current.profiles.map { if (it.slug == updated.slug) updated else it },
                        selectedProfile = if (current.selectedProfile?.slug == updated.slug) updated else current.selectedProfile,
                        profileSaving = false,
                        profileError = null,
                    )
                }
                profileStore.setCachedProfiles(_state.value.profiles)
                onUpdated(updated)
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        profileSaving = false,
                        profileError = "No se pudo guardar el perfil: ${error.message}",
                    )
                }
            }
        }
    }

    fun deleteProfile(profile: ProfileDto, onDeleted: () -> Unit = {}) {
        if (!_state.value.ownerMode) {
            viewModelScope.launch {
                _state.update { it.copy(profileSaving = true, profileError = null) }
                val remaining = _state.value.profiles.filterNot { it.slug == profile.slug }
                _state.update { current ->
                    current.copy(
                        profiles = remaining,
                        selectedProfile = current.selectedProfile?.takeIf { it.slug != profile.slug },
                        profileSaving = false,
                        profileError = null,
                    )
                }
                profileStore.setFriendProfiles(remaining)
                progressRepository.clearLocal(profile.slug)
                if (_state.value.lastProfileSlug == profile.slug) {
                    _state.update { it.copy(lastProfileSlug = null) }
                    profileStore.setFriendLastProfile(null)
                }
                onDeleted()
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(profileSaving = true, profileError = null) }
            runCatching {
                com.raulalvarado.nakama.data.ApiClient.api.deleteProfile(profile.slug)
            }.onSuccess {
                _state.update { current ->
                    current.copy(
                        profiles = current.profiles.filterNot { it.slug == profile.slug },
                        selectedProfile = current.selectedProfile?.takeIf { it.slug != profile.slug },
                        profileSaving = false,
                        profileError = null,
                    )
                }
                profileStore.setCachedProfiles(_state.value.profiles)
                if (_state.value.lastProfileSlug == profile.slug) {
                    profileStore.setLastProfile(null)
                }
                onDeleted()
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        profileSaving = false,
                        profileError = "No se pudo eliminar el perfil: ${error.message}",
                    )
                }
            }
        }
    }

    fun clearProfileError() {
        _state.update { it.copy(profileError = null) }
    }

    fun continueWatching(): EpisodeRef? {
        val catalog = _state.value.catalog ?: return null
        val candidates = _state.value.progress.values
            .filter { !it.watched && it.positionMs > 5_000 && it.durationMs > 0 }
            .sortedByDescending { it.updatedAt }
        for (candidate in candidates) {
            catalog.findEpisode(candidate.episodeKey)?.let { return it }
        }
        return null
    }

    fun episodeProgress(episodeKey: String): ProgressEntity? = _state.value.progress[episodeKey]

    fun saveProgress(episode: EpisodeDto, positionMs: Long, durationMs: Long, watched: Boolean = false) {
        val profile = _state.value.selectedProfile ?: return
        viewModelScope.launch {
            progressRepository.save(profile.slug, episode.episodeKey, positionMs, durationMs, watched)
        }
    }

    fun toggleWatched(episodeKey: String, watched: Boolean) {
        val profile = _state.value.selectedProfile ?: return
        val ownerMode = _state.value.ownerMode
        viewModelScope.launch {
            progressRepository.toggleWatched(profile.slug, episodeKey, watched)
            if (ownerMode) progressRepository.push(profile.slug)
        }
    }

    fun flushProgress() {
        if (!_state.value.ownerMode) return
        val profile = _state.value.selectedProfile ?: return
        viewModelScope.launch { runCatching { progressRepository.push(profile.slug) } }
    }

    fun nextEpisode(episodeKey: String): EpisodeRef? =
        _state.value.catalog?.nextAvailableEpisode(episodeKey)

    fun previousEpisode(episodeKey: String): EpisodeRef? =
        _state.value.catalog?.previousEpisode(episodeKey)

    fun findEpisode(episodeKey: String): EpisodeRef? = _state.value.catalog?.findEpisode(episodeKey)

    fun arcEpisodes(arcSlug: String): List<EpisodeDto> =
        _state.value.catalog?.sagas
            ?.asSequence()
            ?.flatMap { it.arcs.asSequence() }
            ?.firstOrNull { it.slug == arcSlug }
            ?.episodes
            ?: emptyList()

    fun checkServer() {
        if (_state.value.server.checking) return
        viewModelScope.launch {
            _state.update { it.copy(server = it.server.copy(checking = true, message = null)) }
            val result = serverStatusRepository.check()
            _state.update {
                it.copy(
                    server = ServerStatusUi(
                        checking = false,
                        online = result.online,
                        latencyMs = result.latencyMs,
                        coldStart = result.coldStart,
                        message = result.message,
                        checkedAt = System.currentTimeMillis(),
                    )
                )
            }
        }
    }

    fun syncNow() {
        if (!_state.value.ownerMode) {
            _state.update { it.copy(syncMessage = "Modo amigos: el progreso se guarda solo en este dispositivo.") }
            return
        }
        val profile = _state.value.selectedProfile ?: return
        if (_state.value.syncing) return
        viewModelScope.launch {
            _state.update { it.copy(syncing = true, syncMessage = null) }
            val now = System.currentTimeMillis()

            val remote = runCatching {
                com.raulalvarado.nakama.data.ApiClient.api.profiles().profiles
            }.getOrNull()
            if (remote != null) {
                profileStore.setCachedProfiles(remote)
                runCatching { profileStore.setProfilesSyncedAt(now) }
                _state.update { current ->
                    val selected = current.selectedProfile?.let { active ->
                        remote.firstOrNull { it.slug == active.slug }
                    }
                    current.copy(profiles = remote, selectedProfile = selected)
                }
            }

            val slug = _state.value.selectedProfile?.slug ?: profile.slug
            val progressOk = runCatching { progressRepository.sync(slug) }.getOrDefault(false)
            if (progressOk) {
                runCatching { profileStore.setProgressSyncedAt(slug, now) }
            }
            val ok = remote != null && progressOk
            _state.update {
                it.copy(
                    syncing = false,
                    syncMessage = if (ok) {
                        "Sincronizado"
                    } else {
                        "No se pudo sincronizar. Revisa la conexión."
                    },
                )
            }
        }
    }

    private fun autoCheckUpdates() {
        viewModelScope.launch {
            val last = runCatching { profileStore.updateCheckedAt() }.getOrDefault(0L)
            if (System.currentTimeMillis() - last < UPDATE_CHECK_INTERVAL_MS) return@launch
            runCatching { updateRepository.checkLatest() }
                .onSuccess { info ->
                    runCatching { profileStore.setUpdateCheckedAt(System.currentTimeMillis()) }
                    if (info != null) {
                        _state.update {
                            it.copy(
                                updateInfo = info,
                                updateMessage = "Nueva versión ${info.versionName} disponible.",
                            )
                        }
                    }
                }
        }
    }

    fun checkForUpdates() {
        if (_state.value.updateChecking || _state.value.updateDownloading) return
        viewModelScope.launch {
            _state.update { it.copy(updateChecking = true, updateMessage = null, updateError = false) }
            runCatching { updateRepository.checkLatest() }
                .onSuccess { info ->
                    runCatching { profileStore.setUpdateCheckedAt(System.currentTimeMillis()) }
                    _state.update {
                        it.copy(
                            updateChecking = false,
                            updateInfo = info,
                            updateMessage = if (info != null) {
                                "Nueva versión ${info.versionName} disponible."
                            } else {
                                "Ya tienes la última versión (${BuildConfig.VERSION_NAME})."
                            },
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            updateChecking = false,
                            updateInfo = null,
                            updateMessage = "No se pudo comprobar: ${error.message}",
                            updateError = true,
                        )
                    }
                }
        }
    }

    fun installUpdate() {
        val info = _state.value.updateInfo ?: return
        if (_state.value.updateDownloading) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    updateDownloading = true,
                    updateProgress = 0f,
                    updateMessage = "Descargando ${info.versionName}…",
                    updateError = false,
                )
            }
            runCatching {
                updateRepository.downloadApk(info) { progress ->
                    _state.update { it.copy(updateProgress = progress) }
                }
            }.onSuccess { file ->
                _state.update {
                    it.copy(
                        updateDownloading = false,
                        updateProgress = 1f,
                        updateMessage = "Abriendo instalador…",
                    )
                }
                runCatching { updateRepository.installApk(file) }
                    .onSuccess {
                        _state.update {
                            it.copy(
                                updateMessage = "Confirma la instalación en el instalador de Android.",
                                updateError = false,
                            )
                        }
                    }
                    .onFailure { error ->
                        _state.update {
                            it.copy(
                                updateMessage = error.message ?: "No se pudo abrir el instalador",
                                updateError = true,
                            )
                        }
                    }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        updateDownloading = false,
                        updateMessage = "No se pudo descargar: ${error.message}",
                        updateError = true,
                    )
                }
            }
        }
    }

    fun unlockOwnerMode(code: String) {
        if (_state.value.ownerUnlocking) return
        if (code.length !in 4..8) {
            _state.update { it.copy(ownerError = "El PIN debe tener entre 4 y 8 dígitos") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(ownerUnlocking = true, ownerError = null) }
            runCatching {
                com.raulalvarado.nakama.data.ApiClient.api.adminLogin(AdminLoginRequest(code))
            }.onSuccess { response ->
                if (response.token.isNullOrBlank()) {
                    _state.update {
                        it.copy(ownerUnlocking = false, ownerError = "El servidor no devolvió un token")
                    }
                    return@onSuccess
                }
                profileStore.setOwnerMode(true)
                CatalogCache.showCovers = true
                autoOpenDone = false
                progressJob?.cancel()
                progressJob = null
                syncJob?.cancel()
                syncJob = null
                _state.update {
                    it.copy(
                        ownerMode = true,
                        ownerUnlocking = false,
                        ownerError = null,
                        profiles = emptyList(),
                        selectedProfile = null,
                        lastProfileSlug = null,
                        progress = emptyMap(),
                        profilesLoading = true,
                        syncMessage = null,
                    )
                }
                observeLastProfile(true)
                loadProfiles(force = true)
                _state.value.catalog?.let { coverPreloader.preload(it) }
            }.onFailure { error ->
                val message = when (error) {
                    is HttpException -> when (error.code()) {
                        401 -> "PIN incorrecto"
                        429 -> "Demasiados intentos. Espera unos minutos."
                        else -> "Error del servidor (${error.code()})"
                    }
                    else -> "No se pudo conectar con el servidor"
                }
                _state.update { it.copy(ownerUnlocking = false, ownerError = message) }
            }
        }
    }

    fun lockOwnerMode() {
        viewModelScope.launch {
            profileStore.setOwnerMode(false)
            CatalogCache.showCovers = false
            autoOpenDone = false
            progressJob?.cancel()
            progressJob = null
            syncJob?.cancel()
            syncJob = null
            _state.update {
                it.copy(
                    ownerMode = false,
                    ownerUnlocking = false,
                    ownerError = null,
                    profiles = emptyList(),
                    selectedProfile = null,
                    lastProfileSlug = null,
                    progress = emptyMap(),
                    profilesLoading = true,
                    syncMessage = null,
                )
            }
            observeLastProfile(false)
            loadFriendProfiles()
        }
    }

    fun clearOwnerError() {
        _state.update { it.copy(ownerError = null) }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    companion object {
        private const val PROFILE_REFRESH_INTERVAL_MS = 24L * 60 * 60 * 1000
        private const val PROGRESS_REFRESH_INTERVAL_MS = 24L * 60 * 60 * 1000
        private const val UPDATE_CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000
        private val LOCAL_PROFILE_COLORS = listOf(
            "#E11D2E", "#38BDF8", "#F6C453", "#34D399", "#A78BFA", "#FB7185",
        )
    }
}
