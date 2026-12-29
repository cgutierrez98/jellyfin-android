package com.carlos.jellyfinclient.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.theme.JellyfinColors

/**
 * Sleep timer mode shared between ExoPlayer and libmpv players.
 * [remainingSeconds] > 0 = countdown mode; [stopAtEndOfItem] = stop when current video finishes.
 */
data class SleepTimerOption(
    val label: String,
    val minutes: Int? = null,
    val stopAtEndOfItem: Boolean = false,
)

val sleepTimerOptions = listOf(
    SleepTimerOption("Desactivado"),
    SleepTimerOption("15 minutos", minutes = 15),
    SleepTimerOption("30 minutos", minutes = 30),
    SleepTimerOption("45 minutos", minutes = 45),
    SleepTimerOption("60 minutos", minutes = 60),
    SleepTimerOption("Al terminar el episodio", stopAtEndOfItem = true),
)

@Composable
fun SleepTimerDialog(
    remainingSeconds: Long,
    stopAtEndOfItem: Boolean,
    onSelect: (SleepTimerOption) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(22.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(bottom = 4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bedtime,
                    contentDescription = null,
                    tint = JellyfinColors.PrimaryLight,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = "Temporizador de apagado",
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            sleepTimerOptions.forEach { option ->
                val isSelected = when {
                    option.minutes == null && !option.stopAtEndOfItem -> remainingSeconds <= 0L && !stopAtEndOfItem
                    option.stopAtEndOfItem -> stopAtEndOfItem
                    else -> remainingSeconds > 0L && !stopAtEndOfItem &&
                        ((remainingSeconds + 59) / 60).toInt() in (option.minutes!! - 14)..option.minutes
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusable(
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                onSelect(option)
                                onDismiss()
                            },
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = option.label,
                        color = if (isSelected) JellyfinColors.PrimaryLight else Color.White,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = JellyfinColors.PrimaryLight,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text("Cerrar", color = JellyfinColors.Muted)
            }
        }
    }
}

fun formatSleepBadge(remainingSeconds: Long, stopAtEndOfItem: Boolean): String? = when {
    stopAtEndOfItem -> "Fin cap."
    remainingSeconds > 0L -> "${((remainingSeconds + 59) / 60)}m"
    else -> null
}
