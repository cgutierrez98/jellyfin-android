package com.carlos.jellyfinclient.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.carlos.jellyfinclient.BuildConfig
import com.carlos.jellyfinclient.data.api.CleartextGuardInterceptor
import com.carlos.jellyfinclient.data.api.ConnectionSecurity
import com.carlos.jellyfinclient.data.update.AppUpdater
import com.carlos.jellyfinclient.data.update.GithubReleaseDto
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object WhatsNewStore {
    private const val PREFS_NAME = "cstream_whats_new"
    private const val KEY_LAST_VERSION_CODE = "last_seen_version_code"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .connectionSpecs(ConnectionSecurity.tlsOnlyConnectionSpecs)
        .followSslRedirects(false)
        .addInterceptor(CleartextGuardInterceptor())
        .build()

    fun shouldShow(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val last = prefs.getInt(KEY_LAST_VERSION_CODE, -1)
        return last < BuildConfig.VERSION_CODE
    }

    fun markSeen(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_LAST_VERSION_CODE, BuildConfig.VERSION_CODE)
            .apply()
    }

    /**
     * Fetches the real GitHub Release notes for the currently installed version so the
     * "Qué hay nuevo" modal never gets stuck showing old hardcoded highlights.
     */
    suspend fun fetchNotesForCurrentVersion(): List<String>? = withContext(Dispatchers.IO) {
        runCatching {
            val tag = "v${BuildConfig.VERSION_NAME}"
            val url = "https://api.github.com/repos/${AppUpdater.REPO_OWNER}/${AppUpdater.REPO_NAME}/releases/tags/$tag"
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string().orEmpty()
                val release = json.decodeFromString<GithubReleaseDto>(body)
                release.body
                    .lines()
                    .map { it.trim() }
                    .filter { it.isNotBlank() && !it.startsWith("**Full Changelog**") }
                    .map { line ->
                        line.removePrefix("- ")
                            .removePrefix("* ")
                            .removePrefix("### ")
                            .removePrefix("## ")
                            .replace("**", "")
                            .trim()
                    }
                    .filter { it.isNotBlank() }
                    .take(10)
                    .takeIf { it.isNotEmpty() }
            }
        }.getOrNull()
    }
}

private val fallbackHighlights = listOf(
    "Seguridad de red reforzada: TLS 1.2/1.3, CAs del sistema y bloqueo de HTTP público (v2.3.0).",
    "Descargas en segundo plano y con pantalla bloqueada mediante Foreground Service (v2.2.1).",
    "Dispositivos conectados en Cuenta, reintentar por Tailscale y Google Cast nativo (v2.2.0).",
    "Reescaneo automático de IP local UDP si cambia el servidor (v2.1.1).",
)

@Composable
fun WhatsNewDialog(
    onDismiss: () -> Unit,
) {
    var notes by remember { mutableStateOf<List<String>?>(null) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        notes = WhatsNewStore.fetchNotesForCurrentVersion()
        loading = false
    }

    val linesToShow = notes ?: fallbackHighlights

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(22.dp))
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = JellyfinColors.PrimaryLight,
                    modifier = Modifier.size(24.dp),
                )
                Column {
                    Text(
                        text = "¿Qué hay nuevo?",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    )
                    Text(
                        text = "CStream v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.PrimaryLight),
                    )
                }
            }

            if (loading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(
                        color = JellyfinColors.Primary,
                        modifier = Modifier.size(26.dp),
                        strokeWidth = 2.5.dp,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    linesToShow.forEach { line ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text("•", color = JellyfinColors.PrimaryLight, fontWeight = FontWeight.Bold)
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = JellyfinColors.OnSurfaceSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                ),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = JellyfinColors.Primary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("¡Genial!", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}
