package com.raulalvarado.nakama.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "nakama_prefs")

class ProfileStore(private val context: Context) {
    private object Keys {
        val LAST_PROFILE = stringPreferencesKey("last_profile")
        val QUALITY = stringPreferencesKey("default_quality")
        val PREFER_SUB = booleanPreferencesKey("prefer_sub")
        val PROFILES_CACHE = stringPreferencesKey("profiles_cache")
        val PROFILES_SYNCED_AT = longPreferencesKey("profiles_synced_at")
        val UPDATE_CHECKED_AT = longPreferencesKey("update_checked_at")
        val FRIEND_PROFILES_CACHE = stringPreferencesKey("friend_profiles_cache")
        val FRIEND_LAST_PROFILE = stringPreferencesKey("friend_last_profile")
        val OWNER_MODE = booleanPreferencesKey("owner_mode")
        fun progressSyncedAt(slug: String) = longPreferencesKey("progress_synced_at_$slug")
    }

    val lastProfile: Flow<String?> = context.dataStore.data.map { it[Keys.LAST_PROFILE] }
    val friendLastProfile: Flow<String?> = context.dataStore.data.map { it[Keys.FRIEND_LAST_PROFILE] }
    val defaultQuality: Flow<String> = context.dataStore.data.map { it[Keys.QUALITY] ?: "auto" }
    val preferSub: Flow<Boolean> = context.dataStore.data.map { it[Keys.PREFER_SUB] ?: true }

    val cachedProfiles: Flow<List<ProfileDto>> = context.dataStore.data.map { prefs ->
        decodeProfiles(prefs[Keys.PROFILES_CACHE])
    }

    val friendProfiles: Flow<List<ProfileDto>> = context.dataStore.data.map { prefs ->
        decodeProfiles(prefs[Keys.FRIEND_PROFILES_CACHE])
    }

    suspend fun profilesSyncedAt(): Long =
        context.dataStore.data.first()[Keys.PROFILES_SYNCED_AT] ?: 0L

    suspend fun setProfilesSyncedAt(value: Long) {
        context.dataStore.edit { it[Keys.PROFILES_SYNCED_AT] = value }
    }

    suspend fun progressSyncedAt(slug: String): Long =
        context.dataStore.data.first()[Keys.progressSyncedAt(slug)] ?: 0L

    suspend fun setProgressSyncedAt(slug: String, value: Long) {
        context.dataStore.edit { it[Keys.progressSyncedAt(slug)] = value }
    }


    suspend fun updateCheckedAt(): Long =
        context.dataStore.data.first()[Keys.UPDATE_CHECKED_AT] ?: 0L

    suspend fun setUpdateCheckedAt(value: Long) {
        context.dataStore.edit { it[Keys.UPDATE_CHECKED_AT] = value }
    }

    suspend fun setLastProfile(slug: String?) {
        context.dataStore.edit { prefs ->
            if (slug == null) prefs.remove(Keys.LAST_PROFILE) else prefs[Keys.LAST_PROFILE] = slug
        }
    }

    suspend fun setFriendLastProfile(slug: String?) {
        context.dataStore.edit { prefs ->
            if (slug == null) prefs.remove(Keys.FRIEND_LAST_PROFILE) else prefs[Keys.FRIEND_LAST_PROFILE] = slug
        }
    }

    suspend fun ownerModeNow(): Boolean =
        context.dataStore.data.first()[Keys.OWNER_MODE] ?: false

    suspend fun setOwnerMode(value: Boolean) {
        context.dataStore.edit { it[Keys.OWNER_MODE] = value }
    }

    suspend fun setDefaultQuality(quality: String) {
        context.dataStore.edit { it[Keys.QUALITY] = quality }
    }

    suspend fun setPreferSub(value: Boolean) {
        context.dataStore.edit { it[Keys.PREFER_SUB] = value }
    }

    suspend fun setCachedProfiles(profiles: List<ProfileDto>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PROFILES_CACHE] = ApiClient.json.encodeToString(
                ProfilesResponse.serializer(),
                ProfilesResponse(profiles),
            )
        }
    }

    suspend fun setFriendProfiles(profiles: List<ProfileDto>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FRIEND_PROFILES_CACHE] = ApiClient.json.encodeToString(
                ProfilesResponse.serializer(),
                ProfilesResponse(profiles),
            )
        }
    }

    private fun decodeProfiles(raw: String?): List<ProfileDto> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            ApiClient.json.decodeFromString(ProfilesResponse.serializer(), raw).profiles
        }.getOrDefault(emptyList())
    }
}
