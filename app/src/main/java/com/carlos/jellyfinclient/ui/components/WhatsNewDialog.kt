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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.carlos.jellyfinclient.BuildConfig
import com.carlos.jellyfinclient.ui.theme.JellyfinColors

object WhatsNewStore {
    private const val PREFS_NAME = "cstream_whats_new"
    private const val KEY_LAST_VERSION_CODE = "last_seen_version_code"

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
}

private val currentHighlights = listOf(
    "Novedades tras actualizar: esta tarjeta te resume cada nueva versión.",
    "Reordenar perfiles: mueve arriba o abajo tus perfiles en Gestionar perfiles.",
    "Continuar desde otro dispositivo: si algo está sonando en Fire TV o móvil, tráelo aquí con un toque.",
    "Subtítulos online, doble atrás, badge offline, buffer adaptativo y normalizador de audio (v2.0.0).",
)

@Composable
fun WhatsNewDialog(
    onDismiss: () -> Unit,
) {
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

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                currentHighlights.forEach { line ->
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
