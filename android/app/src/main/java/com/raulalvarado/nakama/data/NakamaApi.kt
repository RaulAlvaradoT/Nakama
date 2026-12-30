package com.raulalvarado.nakama.data

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.raulalvarado.nakama.BuildConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

interface NakamaApi {
    @GET("api/v1/catalog")
    suspend fun catalog(): CatalogDto

    @GET("api/v1/catalog/version")
    suspend fun catalogVersion(): VersionResponse

    @GET("api/v1/profiles")
    suspend fun profiles(): ProfilesResponse

    @POST("api/v1/profiles")
    suspend fun createProfile(@Body body: CreateProfileRequest): ProfileResponse

    @PATCH("api/v1/profiles/{profile}")
    suspend fun updateProfile(
        @Path("profile") profile: String,
        @Body body: UpdateProfileRequest,
    ): ProfileResponse

    @DELETE("api/v1/profiles/{profile}")
    suspend fun deleteProfile(@Path("profile") profile: String): OkResponse

    @PATCH("api/v1/profiles/{profile}/avatar")
    suspend fun updateAvatar(
        @Path("profile") profile: String,
        @Body body: AvatarRequest,
    ): ProfileResponse

    @GET("api/v1/progress/{profile}")
    suspend fun progress(@Path("profile") profile: String): ProgressResponse

    @PUT("api/v1/progress/{profile}")
    suspend fun saveProgress(
        @Path("profile") profile: String,
        @Body body: SaveProgressRequest,
    ): OkResponse

    @DELETE("api/v1/progress/{profile}")
    suspend fun clearProgress(@Path("profile") profile: String): OkResponse

    @GET("api/v1/admin/status")
    suspend fun adminStatus(): AdminStatusResponse

    @POST("api/v1/admin/login")
    suspend fun adminLogin(@Body body: AdminLoginRequest): AdminLoginResponse

    @POST("api/v1/admin/setup")
    suspend fun adminSetup(@Body body: AdminLoginRequest): AdminLoginResponse

    @POST("api/v1/admin/validate-source")
    suspend fun validateSource(
        @Header("Authorization") authorization: String,
        @Body body: ValidateSourceRequest,
    ): ValidateSourceResponse

    @POST("api/v1/admin/episodes/{episodeKey}/sources")
    suspend fun addSource(
        @Header("Authorization") authorization: String,
        @Path("episodeKey") episodeKey: String,
        @Body body: SourceRequest,
    ): SourceResponse

    @PATCH("api/v1/admin/episodes/{episodeKey}")
    suspend fun patchEpisode(
        @Header("Authorization") authorization: String,
        @Path("episodeKey") episodeKey: String,
        @Body body: EpisodePatchRequest,
    ): OkResponse

    @POST("api/v1/admin/episodes")
    suspend fun addEpisode(
        @Header("Authorization") authorization: String,
        @Body body: AddEpisodeRequest,
    ): AddEpisodeResponse

    @DELETE("api/v1/admin/sources/{id}")
    suspend fun deleteSource(
        @Header("Authorization") authorization: String,
        @Path("id") id: Int,
    ): OkResponse

    @POST("api/v1/auth/pair")
    suspend fun pairDevice(@Body body: PairRequest): PairResponse

    @POST("api/v1/admin/publish-catalog")
    suspend fun publishCatalog(
        @Header("Authorization") authorization: String,
    ): PublishCatalogResponse
}

object DeviceSession {
    @Volatile
    var token: String? = null
}

object ApiClient {
    val json: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
        encodeDefaults = false
    }

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val original = chain.request()
            val builder = original.newBuilder()
                .header("Accept", "application/json")
            val token = DeviceSession.token
            if (!token.isNullOrBlank() && original.header("Authorization") == null) {
                builder.header("Authorization", "Bearer $token")
            }
            chain.proceed(builder.build())
        }
        .build()

    val api: NakamaApi = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(http)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(NakamaApi::class.java)
}
