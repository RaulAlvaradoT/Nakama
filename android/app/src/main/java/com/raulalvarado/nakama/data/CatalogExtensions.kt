package com.raulalvarado.nakama.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.raulalvarado.nakama.BuildConfig
import com.raulalvarado.nakama.R

data class EpisodeRef(
    val saga: SagaDto,
    val arc: ArcDto,
    val episode: EpisodeDto,
)

fun CatalogDto.flatEpisodes(): List<EpisodeRef> = buildList {
    for (saga in sagas) {
        for (arc in saga.arcs) {
            for (episode in arc.episodes) {
                add(EpisodeRef(saga, arc, episode))
            }
        }
    }
}

fun CatalogDto.findSaga(slug: String): SagaDto? = sagas.firstOrNull { it.slug == slug }

fun CatalogDto.findArc(slug: String): ArcDto? =
    sagas.asSequence().flatMap { it.arcs.asSequence() }.firstOrNull { it.slug == slug }

fun CatalogDto.findEpisode(episodeKey: String): EpisodeRef? {
    for (saga in sagas) {
        for (arc in saga.arcs) {
            val episode = arc.episodes.firstOrNull { it.episodeKey == episodeKey }
            if (episode != null) return EpisodeRef(saga, arc, episode)
        }
    }
    return null
}

fun CatalogDto.nextAvailableEpisode(episodeKey: String): EpisodeRef? {
    val all = flatEpisodes()
    val index = all.indexOfFirst { it.episode.episodeKey == episodeKey }
    if (index < 0) return null
    for (i in index + 1 until all.size) {
        if (all[i].episode.available || all[i].episode.sources.isNotEmpty()) return all[i]
    }
    return null
}

fun CatalogDto.previousEpisode(episodeKey: String): EpisodeRef? {
    val all = flatEpisodes()
    val index = all.indexOfFirst { it.episode.episodeKey == episodeKey }
    if (index <= 0) return null
    return all[index - 1]
}

fun EpisodeDto.hasPlayableSource(): Boolean = available || sources.isNotEmpty()

fun EpisodeDto.bestSource(): SourceDto? =
    sources.sortedWith(
        compareBy<SourceDto> { if (it.version == "sub") 0 else 1 }
            .thenBy { when (it.quality) { "1080p" -> 0; "720p" -> 1; "480p" -> 2; else -> 3 } }
    ).firstOrNull()

fun SourceDto.displayLabel(): String = buildString {
    if (versionLabel.isNotBlank()) append(versionLabel)
    if (quality.isNotBlank()) {
        if (isNotEmpty()) append(" · ")
        append(quality)
    }
}

/**
 * Versión del catálogo cargado. Se añade a las URLs de R2 para que un cambio de
 * portada invalide la caché inmutable del CDN y la caché de disco de Coil.
 */
object CatalogCache {
    @Volatile
    var version: String = "0"

    /**
     * true = modo dueño (portadas personales en R2).
     * false = modo amigos (portadas públicas de sagas incluidas en la app).
     * Al ser estado de Compose, cambiar el modo recompone las pantallas afectadas.
     */
    var showCovers: Boolean by mutableStateOf(false)
}

private fun publicSagaCover(slug: String, large: Boolean): String? {
    val res = when (slug) {
        "east-blue" -> if (large) R.drawable.public_saga_east_blue_large else R.drawable.public_saga_east_blue
        "arabasta" -> if (large) R.drawable.public_saga_arabasta_large else R.drawable.public_saga_arabasta
        "skypiea" -> if (large) R.drawable.public_saga_skypiea_large else R.drawable.public_saga_skypiea
        "water-seven" -> if (large) R.drawable.public_saga_water_seven_large else R.drawable.public_saga_water_seven
        "thriller-bark" -> if (large) R.drawable.public_saga_thriller_bark_large else R.drawable.public_saga_thriller_bark
        "summit-war" -> if (large) R.drawable.public_saga_summit_war_large else R.drawable.public_saga_summit_war
        "fishman-island" -> if (large) R.drawable.public_saga_fishman_island_large else R.drawable.public_saga_fishman_island
        "dressrosa" -> if (large) R.drawable.public_saga_dressrosa_large else R.drawable.public_saga_dressrosa
        "four-emperors" -> if (large) R.drawable.public_saga_four_emperors_large else R.drawable.public_saga_four_emperors
        "final-saga" -> if (large) R.drawable.public_saga_final_saga_large else R.drawable.public_saga_final_saga
        "especiales" -> if (large) R.drawable.public_saga_especiales_large else R.drawable.public_saga_especiales
        else -> return null
    }
    return "android.resource://${BuildConfig.APPLICATION_ID}/$res"
}

private fun String.withCatalogVersion(): String {
    if (!startsWith(BuildConfig.R2_BASE_URL.trimEnd('/'))) return this
    val version = CatalogCache.version
    if (version.isBlank() || version == "0") return this
    return if (contains('?')) "$this&v=$version" else "$this?v=$version"
}

fun ArcDto.coverFor(large: Boolean = false, saga: SagaDto? = null): String? {
    if (!CatalogCache.showCovers) return saga?.coverFor(large)
    val base = BuildConfig.R2_BASE_URL.trimEnd('/')
    val key = coverKey
    val url = if (key != null) {
        if (large) "$base/Portadas/1920/$key.webp" else (coverUrl ?: "$base/Portadas/$key.webp")
    } else {
        if (large) coverLargeUrl ?: coverUrl else coverUrl
    }
    return url?.withCatalogVersion() ?: saga?.coverFor(large)
}

fun SagaDto.coverFor(large: Boolean = false): String? {
    if (!CatalogCache.showCovers) return publicSagaCover(slug, large)
    val base = BuildConfig.R2_BASE_URL.trimEnd('/')
    val key = coverKey
    val url = if (key != null) {
        if (large) "$base/Portadas/1920/$key.webp" else (coverUrl ?: "$base/Portadas/$key.webp")
    } else {
        if (large) coverLargeUrl ?: coverUrl else coverUrl
    }
    return url?.withCatalogVersion() ?: publicSagaCover(slug, large)
}

fun ArcDto.statusLabel(): String = when (status) {
    "wip" -> "En producción"
    "redoing" -> "En revisión"
    else -> "Disponible"
}

fun Int.arcCountLabel(): String = if (this == 1) "1 arco" else "$this arcos"

fun Int.episodeCountLabel(): String = if (this == 1) "1 episodio" else "$this episodios"

fun Int.toDurationLabel(): String {
    if (this <= 0) return "--:--"
    val hours = this / 3600
    val minutes = (this % 3600) / 60
    val seconds = this % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

fun Long.toClockLabel(): String {
    val totalSeconds = (this / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
