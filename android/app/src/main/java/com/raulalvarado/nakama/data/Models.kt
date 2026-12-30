package com.raulalvarado.nakama.data

import kotlinx.serialization.Serializable

@Serializable
data class CatalogDto(
    val version: String = "0",
    val generatedAt: String? = null,
    val sagas: List<SagaDto> = emptyList(),
)

@Serializable
data class SagaDto(
    val slug: String,
    val title: String,
    val description: String = "",
    val coverKey: String? = null,
    val coverUrl: String? = null,
    val coverLargeUrl: String? = null,
    val order: Int = 0,
    val arcCount: Int = 0,
    val episodeCount: Int = 0,
    val arcs: List<ArcDto> = emptyList(),
)

@Serializable
data class ArcDto(
    val slug: String,
    val title: String,
    val siteTitle: String? = null,
    val originalTitle: String? = null,
    val description: String = "",
    val coverKey: String? = null,
    val coverUrl: String? = null,
    val coverLargeUrl: String? = null,
    val status: String = "available",
    val mangaChapters: String? = null,
    val animeEpisodes: String? = null,
    val resolution: String? = null,
    val order: Int = 0,
    val episodeCount: Int = 0,
    val sourceCount: Int = 0,
    val episodes: List<EpisodeDto> = emptyList(),
)

@Serializable
data class EpisodeDto(
    val episodeKey: String,
    val number: Int,
    val title: String,
    val description: String = "",
    val durationSeconds: Int = 0,
    val available: Boolean = false,
    val sources: List<SourceDto> = emptyList(),
)

@Serializable
data class SourceDto(
    val id: Int = 0,
    val provider: String = "pixeldrain",
    val fileId: String? = null,
    val quality: String = "",
    val version: String = "sub",
    val versionLabel: String = "Sub ES",
    val audioLang: String? = null,
    val subtitleLang: String? = null,
    val url: String = "",
    val priority: Int = 0,
)

@Serializable
data class ProfilesResponse(val profiles: List<ProfileDto> = emptyList())

@Serializable
data class AvatarRequest(val avatarKey: String)

@Serializable
data class CreateProfileRequest(
    val displayName: String,
    val avatarKey: String = "initial",
    val color: String? = null,
)

@Serializable
data class UpdateProfileRequest(
    val displayName: String? = null,
    val avatarKey: String? = null,
    val color: String? = null,
)

@Serializable
data class ProfileResponse(val profile: ProfileDto? = null)

@Serializable
data class ProfileDto(
    val slug: String,
    val displayName: String,
    val avatarKey: String = "initial",
    val color: String = "#E11D2E",
)

@Serializable
data class VersionResponse(
    val version: String = "0",
    val updatedAt: String? = null,
)

@Serializable
data class HealthResponse(
    val ok: Boolean = false,
    val service: String = "",
    val time: String? = null,
    val error: String? = null,
)

@Serializable
data class PairRequest(
    val code: String,
    val label: String = "Android",
)

@Serializable
data class PairResponse(
    val token: String? = null,
    val deviceId: Int? = null,
)

@Serializable
data class PublishCatalogResponse(
    val ok: Boolean? = null,
    val version: String = "",
    val updatedAt: String? = null,
    val bytes: Long? = null,
)

@Serializable
data class ProgressResponse(
    val profile: String = "",
    val items: List<ProgressItem> = emptyList(),
)

@Serializable
data class ProgressItem(
    val episodeKey: String,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val watched: Boolean = false,
    val updatedAt: String? = null,
)

@Serializable
data class SaveProgressRequest(val items: List<ProgressItem>)

@Serializable
data class OkResponse(val ok: Boolean? = null, val saved: Int? = null)

@Serializable
data class AdminLoginRequest(val pin: String)

@Serializable
data class AdminLoginResponse(val ok: Boolean? = null, val token: String? = null)

@Serializable
data class AdminStatusResponse(val configured: Boolean = false)

@Serializable
data class ValidateSourceRequest(
    val provider: String = "pixeldrain",
    val fileId: String? = null,
    val url: String? = null,
)

@Serializable
data class ValidateSourceResponse(
    val ok: Boolean = false,
    val status: Int? = null,
    val contentType: String? = null,
    val contentLength: String? = null,
    val finalUrl: String? = null,
    val error: String? = null,
)

@Serializable
data class SourceRequest(
    val provider: String = "pixeldrain",
    val fileId: String? = null,
    val url: String? = null,
    val quality: String = "1080p",
    val version: String = "sub",
    val audioLang: String? = null,
    val subtitleLang: String? = null,
    val versionLabel: String? = null,
)

@Serializable
data class SourceResponse(val ok: Boolean? = null, val source: SourceDto? = null)

@Serializable
data class AddEpisodeRequest(
    val arcSlug: String,
    val number: Int,
    val title: String? = null,
    val durationSeconds: Int? = null,
)

@Serializable
data class EpisodeSummary(
    val id: Int = 0,
    val episodeKey: String = "",
    val number: Int = 0,
    val title: String = "",
    val durationSeconds: Int = 0,
    val available: Boolean = false,
)

@Serializable
data class AddEpisodeResponse(val ok: Boolean? = null, val episode: EpisodeSummary? = null)

@Serializable
data class EpisodePatchRequest(
    val title: String? = null,
    val description: String? = null,
    val durationSeconds: Int? = null,
    val available: Boolean? = null,
)
