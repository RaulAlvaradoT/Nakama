package com.raulalvarado.nakama.ui

import android.os.SystemClock
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.raulalvarado.nakama.data.ProfileDto
import com.raulalvarado.nakama.data.coverFor
import com.raulalvarado.nakama.data.findEpisode
import com.raulalvarado.nakama.data.findSaga

private sealed interface ProfileEditorTarget {
    data object New : ProfileEditorTarget
    data class Edit(val profile: ProfileDto) : ProfileEditorTarget
}

private class NavigationGate {
    private var lastActionAt = 0L

    fun mark() {
        lastActionAt = SystemClock.elapsedRealtime()
    }

    fun allow(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - lastActionAt < 500L) return false
        lastActionAt = now
        return true
    }
}

@Composable
fun NakamaRoot(
    isTv: Boolean,
    viewModel: NakamaViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var editorTarget by remember { mutableStateOf<ProfileEditorTarget?>(null) }
    var coverViewer by remember { mutableStateOf<CoverViewerTarget?>(null) }
    var ownerUnlockOpen by remember { mutableStateOf(false) }
    val navGate = remember { NavigationGate() }

    LaunchedEffect(state.ownerMode) {
        if (state.ownerMode) ownerUnlockOpen = false else coverViewer = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NakamaBg),
    ) {
            if (ownerUnlockOpen) {
                OwnerUnlockScreen(
                    isTv = isTv,
                    unlocking = state.ownerUnlocking,
                    error = state.ownerError,
                    onBack = {
                        if (!state.ownerUnlocking) {
                            ownerUnlockOpen = false
                            viewModel.clearOwnerError()
                        }
                    },
                    onSubmit = viewModel::unlockOwnerMode,
                )
                return@Box
            }
            if (state.selectedProfile == null) {
                if (state.profilesLoading) {
                    LoadingScreen("Abriendo tu perfil…")
                    return@Box
                }
                when (val target = editorTarget) {
                    is ProfileEditorTarget.Edit -> {
                        val profile = state.profiles.firstOrNull { it.slug == target.profile.slug } ?: target.profile
                        ProfileEditorScreen(
                            profile = profile,
                            isTv = isTv,
                            saving = state.profileSaving,
                            error = state.profileError,
                            onBack = {
                                if (!state.profileSaving) {
                                    navGate.mark()
                                    editorTarget = null
                                    viewModel.clearProfileError()
                                }
                            },
                            onSave = { name, avatar ->
                                viewModel.updateProfile(profile, name, avatar) {
                                    navGate.mark()
                                    editorTarget = null
                                }
                            },
                            onDelete = {
                                viewModel.deleteProfile(profile) {
                                    navGate.mark()
                                    editorTarget = null
                                }
                            },
                        )
                    }

                    ProfileEditorTarget.New -> {
                        ProfileEditorScreen(
                            profile = null,
                            isTv = isTv,
                            saving = state.profileSaving,
                            error = state.profileError,
                            onBack = {
                                if (!state.profileSaving) {
                                    navGate.mark()
                                    editorTarget = null
                                    viewModel.clearProfileError()
                                }
                            },
                            onSave = { name, avatar ->
                                viewModel.createProfile(name, avatar) {
                                    navGate.mark()
                                    editorTarget = null
                                }
                            },
                        )
                    }

                    null -> {
                        ProfileScreen(
                            profiles = state.profiles,
                            lastProfileSlug = state.lastProfileSlug,
                            isTv = isTv,
                            onSelect = { profile ->
                                if (navGate.allow()) viewModel.selectProfile(profile)
                            },
                            onEditProfile = { profile ->
                                viewModel.clearProfileError()
                                editorTarget = ProfileEditorTarget.Edit(profile)
                            },
                            onCreateProfile = {
                                viewModel.clearProfileError()
                                editorTarget = ProfileEditorTarget.New
                            },
                            onOwnerAccess = {
                                viewModel.clearOwnerError()
                                ownerUnlockOpen = true
                            },
                        )
                    }
                }
                return@Box
            }

            val catalog = state.catalog
            if (catalog == null) {
                if (state.loading) LoadingScreen()
                else CatalogUnavailable(state.error, viewModel::reloadCatalog, isTv)
                return@Box
            }

            val navController = rememberNavController()

            fun go(route: String, options: NavOptionsBuilder.() -> Unit = {}) {
                if (navGate.allow()) navController.navigate(route, options)
            }

            fun goBack() {
                if (navGate.allow()) navController.popBackStack()
            }

            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route

            LaunchedEffect(state.castRequest?.id) {
                val cast = state.castRequest ?: return@LaunchedEffect
                val key = cast.request.episodeKey
                if (catalog.findEpisode(key) == null) return@LaunchedEffect
                val currentKey = navController.currentBackStackEntry?.arguments?.getString("key")
                if (currentKey != key) {
                    navController.navigate("player/$key")
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
                        val code = event.nativeKeyEvent.keyCode
                        if (code != AndroidKeyEvent.KEYCODE_MENU && code != AndroidKeyEvent.KEYCODE_SETTINGS) {
                            return@onPreviewKeyEvent false
                        }
                        if (currentRoute == "settings" || currentRoute?.startsWith("player") == true) {
                            return@onPreviewKeyEvent false
                        }
                        if (navGate.allow()) navController.navigate("settings")
                        true
                    },
            ) {
                NavHost(navController = navController, startDestination = "home") {
                composable("home") {
                    HomeScreen(
                        state = state,
                        isTv = isTv,
                        continueItem = viewModel.continueWatching(),
                        onSaga = { slug -> go("saga/$slug") },
                        onArc = { slug -> go("arc/$slug") },
                        onPlay = { key -> go("player/$key") },
                        onProfile = {
                            navGate.mark()
                            viewModel.clearProfile()
                        },
                        onSettings = { go("settings") },
                        onClearError = viewModel::clearError,
                        onShowCover = { coverViewer = it },
                    )
                }

                composable("saga/{slug}") { entry ->
                    val slug = entry.arguments?.getString("slug") ?: return@composable
                    val saga = catalog.findSaga(slug) ?: return@composable
                    SagaScreen(
                        saga = saga,
                        isTv = isTv,
                        onBack = { goBack() },
                        onArc = { arcSlug -> go("arc/$arcSlug") },
                        onShowCover = { coverViewer = it },
                    )
                }

                composable("arc/{slug}") { entry ->
                    val slug = entry.arguments?.getString("slug") ?: return@composable
                    val saga = catalog.sagas.firstOrNull { saga -> saga.arcs.any { it.slug == slug } } ?: return@composable
                    val arc = saga.arcs.firstOrNull { it.slug == slug } ?: return@composable
                    ArcScreen(
                        saga = saga,
                        arc = arc,
                        progress = state.progress,
                        isTv = isTv,
                        onBack = { goBack() },
                        onPlay = { key -> go("player/$key") },
                    )
                }

                composable("player/{key}") { entry ->
                    val key = entry.arguments?.getString("key") ?: return@composable
                    val ref = catalog.findEpisode(key) ?: return@composable
                    val currentProgress = state.progress[key]
                    PlayerScreen(
                        episode = ref.episode,
                        arcTitle = ref.arc.title,
                        coverUrl = ref.arc.coverFor(large = true, saga = ref.saga),
                        isTv = isTv,
                        initialProgressMs = currentProgress?.positionMs ?: 0,
                        watched = currentProgress?.watched == true,
                        onBack = { goBack() },
                        onNext = { nextKey ->
                            go("player/$nextKey") {
                                popUpTo("player/{key}") { inclusive = true }
                            }
                        },
                        onProgress = { position, duration, watched ->
                            viewModel.saveProgress(ref.episode, position, duration, watched)
                        },
                        onFlush = viewModel::flushProgress,
                        nextEpisode = { viewModel.nextEpisode(key) },
                        castStart = state.castRequest?.takeIf { it.request.episodeKey == key },
                    )
                }

                composable("search") {
                    SearchScreen(
                        catalog = catalog,
                        progress = state.progress,
                        isTv = isTv,
                        onBack = { goBack() },
                        onSaga = { slug -> go("saga/$slug") },
                        onArc = { slug -> go("arc/$slug") },
                        onPlay = { key -> go("player/$key") },
                    )
                }

                composable("settings") {
                    SettingsScreen(
                        state = state,
                        isTv = isTv,
                        onBack = { goBack() },
                        onSwitchProfile = {
                            navGate.mark()
                            viewModel.clearProfile()
                        },
                        onRefresh = viewModel::refresh,
                        onAdmin = { go("admin") },
                        onSearch = { go("search") },
                        onClearProgress = viewModel::clearProgress,
                        onSync = viewModel::syncNow,
                        onCheckServer = viewModel::checkServer,
                        onCheckUpdate = viewModel::checkForUpdates,
                        onInstallUpdate = viewModel::installUpdate,
                        onOwnerAccess = {
                            viewModel.clearOwnerError()
                            ownerUnlockOpen = true
                        },
                        onLockOwner = viewModel::lockOwnerMode,
                    )
                }

                composable("admin") {
                    AdminScreen(
                        catalog = catalog,
                        isTv = isTv,
                        onBack = { goBack() },
                        onCatalogChanged = viewModel::refresh,
                    )
                }
                }
            }
            coverViewer?.let { target ->
                FullscreenCover(
                    target = target,
                    isTv = isTv,
                    onDismiss = { coverViewer = null },
                )
            }
        }
}
