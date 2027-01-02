package com.carlos.jellyfinclient.data.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

@Serializable
data class GithubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("body") val body: String = "",
    @SerialName("assets") val assets: List<GithubAssetDto> = emptyList(),
)

@Serializable
data class GithubAssetDto(
    @SerialName("name") val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    @SerialName("digest") val digest: String? = null,
)

data class AvailableUpdate(
    val versionName: String,
    val title: String,
    val notes: String,
    val downloadUrl: String,
    val expectedSha256: String? = null,
)

object AppUpdateState {
    val availableUpdate = kotlinx.coroutines.flow.MutableStateFlow<AvailableUpdate?>(null)
}

object AppUpdater {
    const val REPO_OWNER = "cgutierrez98"
    const val REPO_NAME = "jellyfin-android"
    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .connectionSpecs(com.carlos.jellyfinclient.data.api.ConnectionSecurity.tlsOnlyConnectionSpecs)
        .followSslRedirects(false)
        .addInterceptor(com.carlos.jellyfinclient.data.api.CleartextGuardInterceptor())
        .build()

    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remoteParts = parseVersionParts(remoteTag)
        val currentParts = parseVersionParts(currentVersion)
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    /**
     * Extracts an expected SHA-256 hex digest (64 chars) from the GitHub asset `digest`
     * field (`sha256:...`) or, as a fallback, from the release notes body.
     */
    fun extractExpectedSha256(assetDigest: String?, releaseBody: String, assetName: String): String? {
        val fromDigest = assetDigest?.trim()
            ?.removePrefix("sha256:")
            ?.removePrefix("SHA256:")
            ?.lowercase()
        if (fromDigest != null && fromDigest.matches(Regex("^[0-9a-f]{64}$"))) {
            return fromDigest
        }
        if (releaseBody.isBlank()) return null
        val escapedName = Regex.escape(assetName)
        val lineMatch = Regex("(?i)$escapedName[^\\n\\r]{0,120}([0-9a-f]{64})").find(releaseBody)
            ?: Regex("(?i)sha-?256[^0-9a-f]{0,20}([0-9a-f]{64})").find(releaseBody)
        return lineMatch?.groupValues?.getOrNull(1)?.lowercase()
    }

    private fun parseVersionParts(version: String): List<Int> {
        return version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .split('.')
            .mapNotNull { it.toIntOrNull() }
    }

    suspend fun checkLatestRelease(currentVersion: String): Result<AvailableUpdate?> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(LATEST_RELEASE_URL)
                .header("Accept", "application/vnd.github+json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("No se pudo comprobar actualizaciones (HTTP ${response.code})")
                }
                val body = response.body?.string().orEmpty()
                val release = json.decodeFromString<GithubReleaseDto>(body)
                if (!isNewerVersion(release.tagName, currentVersion)) {
                    return@runCatching null
                }
                val apkAsset = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                    ?: error("La release ${release.tagName} no contiene ningún APK")
                val expectedPrefix = "https://github.com/$REPO_OWNER/$REPO_NAME/releases/download/"
                require(apkAsset.browserDownloadUrl.startsWith(expectedPrefix)) {
                    "URL de descarga no válida: ${apkAsset.browserDownloadUrl}"
                }
                AvailableUpdate(
                    versionName = release.tagName.removePrefix("v").removePrefix("V"),
                    title = release.name.ifBlank { release.tagName },
                    notes = release.body,
                    downloadUrl = apkAsset.browserDownloadUrl,
                    expectedSha256 = extractExpectedSha256(apkAsset.digest, release.body, apkAsset.name),
                )
            }
        }
    }

    suspend fun downloadAndInstall(
        context: Context,
        update: AvailableUpdate,
        onProgress: (Int) -> Unit,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val apkFile = File(updatesDir, "app-release.apk")
            if (apkFile.exists()) apkFile.delete()

            val request = Request.Builder()
                .url(update.downloadUrl)
                .build()
            val sha256Digest = MessageDigest.getInstance("SHA-256")
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Error descargando APK (HTTP ${response.code})")
                }
                val body = response.body ?: error("Respuesta vacía del servidor")
                val total = body.contentLength()
                var downloaded = 0L
                body.byteStream().use { input ->
                    apkFile.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var read: Int
                        var lastPct = -1
                        while (input.read(buffer).also { read = it } != -1) {
                            sha256Digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (total > 0L) {
                                val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    withContext(Dispatchers.Main) { onProgress(pct) }
                                }
                            }
                        }
                    }
                }
            }

            val expectedHash = update.expectedSha256?.lowercase()
            if (!expectedHash.isNullOrBlank()) {
                val actualHash = sha256Digest.digest().joinToString("") { "%02x".format(it) }
                if (actualHash != expectedHash) {
                    apkFile.delete()
                    error("Verificación SHA-256 fallida: el APK descargado no coincide con el hash oficial.")
                }
            }

            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    apkFile,
                )
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(installIntent)
            }
        }
    }
}
