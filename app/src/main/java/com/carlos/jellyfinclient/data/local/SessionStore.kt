package com.carlos.jellyfinclient.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID

object PinHasher {
    private const val SALT_BYTES = 16

    fun hashPin(pin: String): Pair<String, String> {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val saltB64 = Base64.getEncoder().encodeToString(salt)
        val hashB64 = computeHash(pin, salt)
        return hashB64 to saltB64
    }

    fun verifyPin(pin: String, expectedHashB64: String, saltB64: String): Boolean {
        if (pin.isBlank() || expectedHashB64.isBlank() || saltB64.isBlank()) return false
        return runCatching {
            val salt = Base64.getDecoder().decode(saltB64)
            val actual = Base64.getDecoder().decode(computeHash(pin, salt))
            val expected = Base64.getDecoder().decode(expectedHashB64)
            MessageDigest.isEqual(actual, expected)
        }.getOrDefault(false)
    }

    private fun computeHash(pin: String, salt: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        val hash = digest.digest(pin.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(hash)
    }
}

@Serializable
data class SavedAccount(
    val serverUrl: String,
    val accessToken: String,
    val userId: String,
    val userName: String,
    val fallbackServerUrl: String = "",
    val pinHash: String = "",
    val pinSalt: String = "",
    val avatarColorIndex: Int = 0,
) {
    val hasPin: Boolean get() = pinHash.isNotBlank() && pinSalt.isNotBlank()
}

object SavedAccountUpdater {
    /**
     * Replaces every occurrence of [oldUrl] (case-insensitive, ignoring trailing slashes)
     * in [accounts] — in either `serverUrl` or `fallbackServerUrl` — with [newUrl].
     * Preserves list order, PIN hashes/salts, tokens, and avatar colors, deduplicating
     * safely if `(userId, newUrl)` already exists.
     */
    fun replaceServerUrl(
        accounts: List<SavedAccount>,
        oldUrl: String,
        newUrl: String,
    ): List<SavedAccount> {
        val oldNorm = oldUrl.trim().trimEnd('/')
        val newNorm = newUrl.trim().trimEnd('/')
        if (oldNorm.isBlank() || newNorm.isBlank() || oldNorm.equals(newNorm, ignoreCase = true)) {
            return accounts
        }
        val replaced = accounts.map { acc ->
            val matchesPrimary = acc.serverUrl.trim().trimEnd('/').equals(oldNorm, ignoreCase = true)
            val matchesFallback = acc.fallbackServerUrl.trim().trimEnd('/').equals(oldNorm, ignoreCase = true)
            when {
                matchesPrimary && matchesFallback -> acc.copy(serverUrl = newNorm, fallbackServerUrl = "")
                matchesPrimary -> acc.copy(
                    serverUrl = newNorm,
                    fallbackServerUrl = if (acc.fallbackServerUrl.trim().trimEnd('/').equals(newNorm, ignoreCase = true)) "" else acc.fallbackServerUrl,
                )
                matchesFallback -> acc.copy(
                    fallbackServerUrl = if (acc.serverUrl.trim().trimEnd('/').equals(newNorm, ignoreCase = true)) "" else newNorm,
                )
                else -> acc
            }
        }
        val result = mutableListOf<SavedAccount>()
        for (acc in replaced) {
            val dupIdx = result.indexOfFirst {
                it.userId == acc.userId &&
                    it.serverUrl.trim().trimEnd('/').equals(acc.serverUrl.trim().trimEnd('/'), ignoreCase = true)
            }
            if (dupIdx < 0) {
                result.add(acc)
            } else {
                val existing = result[dupIdx]
                result[dupIdx] = existing.copy(
                    accessToken = existing.accessToken.ifBlank { acc.accessToken },
                    fallbackServerUrl = existing.fallbackServerUrl.ifBlank { acc.fallbackServerUrl },
                    pinHash = existing.pinHash.ifBlank { acc.pinHash },
                    pinSalt = existing.pinSalt.ifBlank { acc.pinSalt },
                )
            }
        }
        return result
    }

    /** Returns true if [account] already refers to [userId] on [serverUrl] (primary or fallback). */
    fun matchesSession(account: SavedAccount, userId: String, serverUrl: String): Boolean {
        if (account.userId != userId) return false
        val norm = serverUrl.trim().trimEnd('/')
        return account.serverUrl.trim().trimEnd('/').equals(norm, ignoreCase = true) ||
            (account.fallbackServerUrl.isNotBlank() &&
                account.fallbackServerUrl.trim().trimEnd('/').equals(norm, ignoreCase = true))
    }
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "jellyfin_session")

data class JellyfinSession(
    val serverUrl: String,
    val accessToken: String,
    val userId: String,
    val userName: String,
    val deviceId: String,
    val fallbackServerUrl: String = "",
    val preferredAudioLang: String = "",
    val preferredSubtitleLang: String = "",
    val preferHls: Boolean = false,
    val subtitleScale: Float = 1.0f,
    val subtitleBackground: Boolean = true,
    val allowMeteredDownloads: Boolean = false,
    val preferMpv: Boolean = false,
    val autoDeleteWatchedDownloads: Boolean = false,
    val smartDownloads: Boolean = false,
    val newEpisodeAlerts: Boolean = false,
    val normalizeAudio: Boolean = false,
    val playerBrightness: Float = -1f,
    val autoSkipIntroCredits: Boolean = false,
    val serverId: String = "",
)

class SessionStore(private val context: Context) {
    private object Keys {
        val SERVER_URL = stringPreferencesKey("server_url")
        val FALLBACK_SERVER_URL = stringPreferencesKey("fallback_server_url")
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val USER_ID = stringPreferencesKey("user_id")
        val USER_NAME = stringPreferencesKey("user_name")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val PREFERRED_AUDIO_LANG = stringPreferencesKey("preferred_audio_lang")
        val PREFERRED_SUBTITLE_LANG = stringPreferencesKey("preferred_subtitle_lang")
        val PREFER_HLS = booleanPreferencesKey("prefer_hls")
        val SUBTITLE_SCALE = floatPreferencesKey("subtitle_scale")
        val SUBTITLE_BACKGROUND = booleanPreferencesKey("subtitle_background")
        val ALLOW_METERED_DOWNLOADS = booleanPreferencesKey("allow_metered_downloads")
        val PREFER_MPV = booleanPreferencesKey("prefer_mpv")
        val AUTO_DELETE_WATCHED_DOWNLOADS = booleanPreferencesKey("auto_delete_watched_downloads")
        val SMART_DOWNLOADS = booleanPreferencesKey("smart_downloads")
        val NEW_EPISODE_ALERTS = booleanPreferencesKey("new_episode_alerts")
        val NORMALIZE_AUDIO = booleanPreferencesKey("normalize_audio")
        val PLAYER_BRIGHTNESS = floatPreferencesKey("player_brightness")
        val AUTO_SKIP_INTRO_CREDITS = booleanPreferencesKey("auto_skip_intro_credits")
        val SERVER_ID = stringPreferencesKey("server_id")
        val SAVED_ACCOUNTS_JSON = stringPreferencesKey("saved_accounts_json")
        val APP_SKIN = stringPreferencesKey("app_skin")
    }

    val appSkinFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.APP_SKIN] ?: "netflix"
    }

    private val accountsJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val savedAccountsFlow: Flow<List<SavedAccount>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.SAVED_ACCOUNTS_JSON]?.let { SecureCrypto.decrypt(it) }.orEmpty()
        if (raw.isBlank()) emptyList()
        else runCatching { accountsJson.decodeFromString<List<SavedAccount>>(raw) }.getOrDefault(emptyList())
    }

    val sessionFlow: Flow<JellyfinSession?> = context.dataStore.data.map { prefs ->
        val serverUrl = prefs[Keys.SERVER_URL]
        val token = prefs[Keys.ACCESS_TOKEN]?.let { SecureCrypto.decrypt(it) }
        val userId = prefs[Keys.USER_ID]
        val deviceId = prefs[Keys.DEVICE_ID]
        if (serverUrl.isNullOrBlank() || token.isNullOrBlank() || userId.isNullOrBlank() || deviceId.isNullOrBlank()) {
            null
        } else {
            JellyfinSession(
                serverUrl = serverUrl,
                accessToken = token,
                userId = userId,
                userName = prefs[Keys.USER_NAME].orEmpty(),
                deviceId = deviceId,
                fallbackServerUrl = prefs[Keys.FALLBACK_SERVER_URL].orEmpty(),
                preferredAudioLang = prefs[Keys.PREFERRED_AUDIO_LANG].orEmpty(),
                preferredSubtitleLang = prefs[Keys.PREFERRED_SUBTITLE_LANG].orEmpty(),
                preferHls = prefs[Keys.PREFER_HLS] ?: false,
                subtitleScale = prefs[Keys.SUBTITLE_SCALE] ?: 1.0f,
                subtitleBackground = prefs[Keys.SUBTITLE_BACKGROUND] ?: true,
                allowMeteredDownloads = prefs[Keys.ALLOW_METERED_DOWNLOADS] ?: false,
                preferMpv = prefs[Keys.PREFER_MPV] ?: false,
                autoDeleteWatchedDownloads = prefs[Keys.AUTO_DELETE_WATCHED_DOWNLOADS] ?: false,
                smartDownloads = prefs[Keys.SMART_DOWNLOADS] ?: false,
                newEpisodeAlerts = prefs[Keys.NEW_EPISODE_ALERTS] ?: false,
                normalizeAudio = prefs[Keys.NORMALIZE_AUDIO] ?: false,
                playerBrightness = prefs[Keys.PLAYER_BRIGHTNESS] ?: -1f,
                autoSkipIntroCredits = prefs[Keys.AUTO_SKIP_INTRO_CREDITS] ?: false,
                serverId = prefs[Keys.SERVER_ID].orEmpty(),
            )
        }
    }

    suspend fun getOrCreateDeviceId(): String {
        val current = context.dataStore.data.first()[Keys.DEVICE_ID]
        if (!current.isNullOrBlank()) return current
        val created = "android-${UUID.randomUUID()}"
        context.dataStore.edit { it[Keys.DEVICE_ID] = created }
        return created
    }

    suspend fun saveSession(session: JellyfinSession) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SERVER_URL] = session.serverUrl
            prefs[Keys.ACCESS_TOKEN] = SecureCrypto.encrypt(session.accessToken)
            prefs[Keys.USER_ID] = session.userId
            prefs[Keys.USER_NAME] = session.userName
            prefs[Keys.DEVICE_ID] = session.deviceId
            if (session.fallbackServerUrl.isNotBlank()) {
                prefs[Keys.FALLBACK_SERVER_URL] = session.fallbackServerUrl
            }
            if (session.serverId.isNotBlank()) {
                prefs[Keys.SERVER_ID] = session.serverId
            }
            val currentList = prefs[Keys.SAVED_ACCOUNTS_JSON]?.let {
                runCatching { accountsJson.decodeFromString<List<SavedAccount>>(SecureCrypto.decrypt(it)) }.getOrDefault(emptyList())
            }.orEmpty()
            val existing = currentList.firstOrNull {
                it.userId == session.userId && it.serverUrl.equals(session.serverUrl, ignoreCase = true)
            }
            val entry = SavedAccount(
                serverUrl = session.serverUrl,
                accessToken = session.accessToken,
                userId = session.userId,
                userName = session.userName,
                fallbackServerUrl = session.fallbackServerUrl.ifBlank { existing?.fallbackServerUrl.orEmpty() },
                pinHash = existing?.pinHash.orEmpty(),
                pinSalt = existing?.pinSalt.orEmpty(),
                avatarColorIndex = existing?.avatarColorIndex ?: currentList.size,
            )
            val updated = if (existing != null) {
                currentList.map {
                    if (it.userId == entry.userId && it.serverUrl.equals(entry.serverUrl, ignoreCase = true)) entry else it
                }
            } else {
                currentList + entry
            }
            prefs[Keys.SAVED_ACCOUNTS_JSON] = SecureCrypto.encrypt(accountsJson.encodeToString(updated))
        }
    }

    suspend fun ensureActiveSessionSaved() {
        context.dataStore.edit { prefs ->
            val serverUrl = prefs[Keys.SERVER_URL]
            val token = prefs[Keys.ACCESS_TOKEN]?.let { SecureCrypto.decrypt(it) }
            val userId = prefs[Keys.USER_ID]
            val userName = prefs[Keys.USER_NAME].orEmpty()
            val fallback = prefs[Keys.FALLBACK_SERVER_URL].orEmpty()
            if (serverUrl.isNullOrBlank() || token.isNullOrBlank() || userId.isNullOrBlank()) return@edit

            val currentList = prefs[Keys.SAVED_ACCOUNTS_JSON]?.let {
                runCatching { accountsJson.decodeFromString<List<SavedAccount>>(SecureCrypto.decrypt(it)) }.getOrDefault(emptyList())
            }.orEmpty()
            val exists = currentList.any {
                SavedAccountUpdater.matchesSession(it, userId, serverUrl)
            }
            if (!exists) {
                val updated = currentList + SavedAccount(
                    serverUrl = serverUrl,
                    accessToken = token,
                    userId = userId,
                    userName = userName,
                    fallbackServerUrl = fallback,
                    avatarColorIndex = currentList.size,
                )
                prefs[Keys.SAVED_ACCOUNTS_JSON] = SecureCrypto.encrypt(accountsJson.encodeToString(updated))
            }
        }
    }

    suspend fun setAccountAvatarColor(userId: String, serverUrl: String, colorIndex: Int) {
        context.dataStore.edit { prefs ->
            val currentList = prefs[Keys.SAVED_ACCOUNTS_JSON]?.let {
                runCatching { accountsJson.decodeFromString<List<SavedAccount>>(SecureCrypto.decrypt(it)) }.getOrDefault(emptyList())
            }.orEmpty()
            val updated = currentList.map { acc ->
                if (acc.userId == userId && acc.serverUrl.equals(serverUrl, ignoreCase = true)) {
                    acc.copy(avatarColorIndex = colorIndex)
                } else {
                    acc
                }
            }
            prefs[Keys.SAVED_ACCOUNTS_JSON] = SecureCrypto.encrypt(accountsJson.encodeToString(updated))
        }
    }

    suspend fun saveSmartDownloads(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SMART_DOWNLOADS] = enabled
        }
    }

    suspend fun saveNewEpisodeAlerts(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NEW_EPISODE_ALERTS] = enabled
        }
    }

    suspend fun saveNormalizeAudio(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NORMALIZE_AUDIO] = enabled
        }
    }

    suspend fun savePlayerBrightness(brightness: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PLAYER_BRIGHTNESS] = if (brightness < 0f) -1f else brightness.coerceIn(0.05f, 1f)
        }
    }

    suspend fun saveAutoSkipIntroCredits(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_SKIP_INTRO_CREDITS] = enabled
        }
    }

    suspend fun saveServerId(serverId: String) {
        if (serverId.isBlank()) return
        context.dataStore.edit { prefs ->
            prefs[Keys.SERVER_ID] = serverId.trim()
        }
    }

    suspend fun setAccountPin(userId: String, serverUrl: String, pin: String?) {
        context.dataStore.edit { prefs ->
            val currentList = prefs[Keys.SAVED_ACCOUNTS_JSON]?.let {
                runCatching { accountsJson.decodeFromString<List<SavedAccount>>(SecureCrypto.decrypt(it)) }.getOrDefault(emptyList())
            }.orEmpty()
            val (newHash, newSalt) = if (pin.isNullOrBlank()) "" to "" else PinHasher.hashPin(pin)
            val updated = currentList.map { acc ->
                if (acc.userId == userId && acc.serverUrl.equals(serverUrl, ignoreCase = true)) {
                    acc.copy(pinHash = newHash, pinSalt = newSalt)
                } else {
                    acc
                }
            }
            prefs[Keys.SAVED_ACCOUNTS_JSON] = SecureCrypto.encrypt(accountsJson.encodeToString(updated))
        }
    }

    suspend fun removeSavedAccount(account: SavedAccount) {
        context.dataStore.edit { prefs ->
            val currentList = prefs[Keys.SAVED_ACCOUNTS_JSON]?.let {
                runCatching { accountsJson.decodeFromString<List<SavedAccount>>(SecureCrypto.decrypt(it)) }.getOrDefault(emptyList())
            }.orEmpty()
            val updated = currentList.filterNot {
                it.userId == account.userId && it.serverUrl.equals(account.serverUrl, ignoreCase = true)
            }
            prefs[Keys.SAVED_ACCOUNTS_JSON] = SecureCrypto.encrypt(accountsJson.encodeToString(updated))
        }
    }

    suspend fun moveSavedAccount(account: SavedAccount, delta: Int) {
        if (delta == 0) return
        context.dataStore.edit { prefs ->
            val currentList = prefs[Keys.SAVED_ACCOUNTS_JSON]?.let {
                runCatching { accountsJson.decodeFromString<List<SavedAccount>>(SecureCrypto.decrypt(it)) }.getOrDefault(emptyList())
            }.orEmpty().toMutableList()
            val idx = currentList.indexOfFirst {
                it.userId == account.userId && it.serverUrl.equals(account.serverUrl, ignoreCase = true)
            }
            val targetIdx = (idx + delta).coerceIn(0, (currentList.size - 1).coerceAtLeast(0))
            if (idx >= 0 && idx != targetIdx) {
                val moved = currentList.removeAt(idx)
                currentList.add(targetIdx, moved)
                prefs[Keys.SAVED_ACCOUNTS_JSON] = SecureCrypto.encrypt(accountsJson.encodeToString(currentList))
            }
        }
    }

    suspend fun updateServerUrl(
        newServerUrl: String,
        fallbackUrl: String? = null,
        replaceUrl: String? = null,
    ) {
        context.dataStore.edit { prefs ->
            val oldUrl = replaceUrl ?: prefs[Keys.SERVER_URL]
            prefs[Keys.SERVER_URL] = newServerUrl
            if (fallbackUrl != null) {
                prefs[Keys.FALLBACK_SERVER_URL] = fallbackUrl
            }
            if (!replaceUrl.isNullOrBlank() && !oldUrl.isNullOrBlank()) {
                val raw = prefs[Keys.SAVED_ACCOUNTS_JSON]?.let { SecureCrypto.decrypt(it) }.orEmpty()
                if (raw.isNotBlank()) {
                    val currentList = runCatching { accountsJson.decodeFromString<List<SavedAccount>>(raw) }.getOrDefault(emptyList())
                    val updated = SavedAccountUpdater.replaceServerUrl(currentList, oldUrl, newServerUrl)
                    if (updated != currentList) {
                        prefs[Keys.SAVED_ACCOUNTS_JSON] = SecureCrypto.encrypt(accountsJson.encodeToString(updated))
                    }
                }
            }
        }
    }

    suspend fun replaceSavedAccountServerUrl(oldUrl: String, newUrl: String) {
        if (oldUrl.isBlank() || newUrl.isBlank()) return
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.SAVED_ACCOUNTS_JSON]?.let { SecureCrypto.decrypt(it) }.orEmpty()
            if (raw.isBlank()) return@edit
            val currentList = runCatching { accountsJson.decodeFromString<List<SavedAccount>>(raw) }.getOrDefault(emptyList())
            val updated = SavedAccountUpdater.replaceServerUrl(currentList, oldUrl, newUrl)
            if (updated != currentList) {
                prefs[Keys.SAVED_ACCOUNTS_JSON] = SecureCrypto.encrypt(accountsJson.encodeToString(updated))
            }
        }
    }

    suspend fun saveFallbackServerUrl(fallbackUrl: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FALLBACK_SERVER_URL] = fallbackUrl
        }
    }

    suspend fun savePreferredAudioLang(lang: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PREFERRED_AUDIO_LANG] = lang.trim().lowercase()
        }
    }

    suspend fun savePreferredSubtitleLang(lang: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PREFERRED_SUBTITLE_LANG] = lang.trim().lowercase()
        }
    }

    suspend fun savePreferHls(preferHls: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PREFER_HLS] = preferHls
        }
    }

    suspend fun saveSubtitleStyle(scale: Float, background: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SUBTITLE_SCALE] = scale.coerceIn(0.8f, 1.6f)
            prefs[Keys.SUBTITLE_BACKGROUND] = background
        }
    }

    suspend fun saveAllowMeteredDownloads(allow: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ALLOW_METERED_DOWNLOADS] = allow
        }
    }

    suspend fun savePreferMpv(preferMpv: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PREFER_MPV] = preferMpv
        }
    }

    suspend fun saveAutoDeleteWatchedDownloads(autoDelete: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_DELETE_WATCHED_DOWNLOADS] = autoDelete
        }
    }

    suspend fun saveAppSkin(skinId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_SKIN] = skinId
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            val deviceId = prefs[Keys.DEVICE_ID]
            val savedAccounts = prefs[Keys.SAVED_ACCOUNTS_JSON]
            val appSkin = prefs[Keys.APP_SKIN]
            prefs.clear()
            if (!deviceId.isNullOrBlank()) {
                prefs[Keys.DEVICE_ID] = deviceId
            }
            if (!savedAccounts.isNullOrBlank()) {
                prefs[Keys.SAVED_ACCOUNTS_JSON] = savedAccounts
            }
            if (!appSkin.isNullOrBlank()) {
                prefs[Keys.APP_SKIN] = appSkin
            }
        }
    }
}
