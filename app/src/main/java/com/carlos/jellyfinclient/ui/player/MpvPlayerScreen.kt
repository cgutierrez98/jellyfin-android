package com.carlos.jellyfinclient.ui.player

import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.carlos.jellyfinclient.data.api.UrlUtils
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import dev.jdtech.mpv.MPVLib
import kotlinx.coroutines.delay

@Composable
fun MpvPlayerOverlay(
    url: String,
    title: String,
    subtitle: String?,
    authHeader: String,
    token: String,
    startPositionMs: Long,
    onPositionChanged: (positionMs: Long, durationMs: Long) -> Unit,
    onSwitchToExo: (positionMs: Long) -> Unit,
    onBack: (positionMs: Long) -> Unit,
) {
    val context = LocalContext.current
    var showControls by remember { mutableStateOf(true) }
    var isPaused by remember { mutableStateOf(false) }
    var useHwDec by remember { mutableStateOf(false) } // default SW FFmpeg since user switched to libmpv
    var isBuffering by remember { mutableStateOf(true) }
    var positionSec by remember { mutableDoubleStateOf((startPositionMs / 1000.0).coerceAtLeast(0.0)) }
    var durationSec by remember { mutableDoubleStateOf(0.0) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableStateOf(0f) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val mpv = remember(context) {
        runCatching {
            val instance = MPVLib.create(context.applicationContext)
                ?: error("MPVLib.create devolvió null")
            instance.setOptionString("profile", "fast")
            instance.setOptionString("vo", "gpu")
            instance.setOptionString("gpu-context", "android")
            instance.setOptionString("opengl-es", "yes")
            instance.setOptionString("hwdec", "no")
            instance.setOptionString("hwdec-codecs", "h264,hevc,mpeg4,mpeg2video,vp8,vp9,av1")
            instance.setOptionString("ao", "audiotrack,opensles")
            instance.setOptionString("keep-open", "yes")
            instance.setOptionString("force-window", "yes")
            instance.setOptionString("subs-with-matching-audio", "no")
            instance.setOptionString("ytdl", "no")
            // Do NOT pass Authorization via http-header-fields: mpv splits on ',' and MediaBrowser contains commas.
            // Pass only X-Emby-Token (plus ?api_key= already in the URL).
            if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
                instance.setOptionString("http-header-fields", "X-Emby-Token: $token")
            }
            instance.init()
            instance
        }.onFailure {
            errorMsg = it.localizedMessage ?: "No se pudo inicializar libmpv"
        }.getOrNull()
    }

    var surfaceAttached by remember { mutableStateOf(false) }

    DisposableEffect(mpv) {
        onDispose {
            runCatching { mpv?.command(arrayOf("stop")) }
            runCatching { mpv?.detachSurface() }
            runCatching { mpv?.destroy() }
        }
    }

    LaunchedEffect(mpv, surfaceAttached, url) {
        if (mpv != null && surfaceAttached) {
            runCatching {
                val startSec = (startPositionMs / 1000.0).coerceAtLeast(0.0)
                if (startSec > 1.0) {
                    mpv.setOptionString("start", startSec.toString())
                }
                mpv.setPropertyString("hwdec", if (useHwDec) "mediacodec-copy" else "no")
                mpv.command(arrayOf("loadfile", url, "replace"))
                mpv.setPropertyBoolean("pause", false)
            }.onFailure {
                errorMsg = it.localizedMessage ?: "Error al cargar el vídeo en libmpv"
            }
        }
    }

    LaunchedEffect(mpv, useHwDec) {
        if (mpv != null) {
            runCatching {
                mpv.setPropertyString("hwdec", if (useHwDec) "mediacodec-copy" else "no")
            }
        }
    }

    // Poll playback state from libmpv
    LaunchedEffect(mpv) {
        while (mpv != null) {
            delay(500)
            runCatching {
                val pos = mpv.getPropertyDouble("time-pos")
                val dur = mpv.getPropertyDouble("duration")
                val paused = mpv.getPropertyBoolean("pause") ?: false
                val buffering = mpv.getPropertyBoolean("paused-for-cache") ?: false
                if (!isSeeking && pos != null) positionSec = pos.coerceAtLeast(0.0)
                if (dur != null && dur > 0.0) durationSec = dur
                isPaused = paused
                isBuffering = buffering || (dur == null && errorMsg == null)
                onPositionChanged((positionSec * 1000).toLong(), (durationSec * 1000).toLong())
            }
        }
    }

    LaunchedEffect(showControls, isPaused, isSeeking) {
        if (showControls && !isPaused && !isSeeking) {
            delay(4_500)
            showControls = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { showControls = !showControls },
    ) {
        AndroidView(
            factory = { ctx ->
                SurfaceView(ctx).apply {
                    keepScreenOn = true
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            mpv?.let {
                                runCatching {
                                    it.attachSurface(holder.surface)
                                    it.setPropertyString("vo", "gpu")
                                    it.setPropertyString("force-window", "yes")
                                    surfaceAttached = true
                                }
                            }
                        }

                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                            mpv?.let {
                                runCatching {
                                    it.setPropertyString("android-surface-size", "${width}x$height")
                                }
                            }
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            surfaceAttached = false
                            mpv?.let {
                                runCatching {
                                    it.setPropertyString("vo", "null")
                                    it.detachSurface()
                                }
                            }
                        }
                    })
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (isBuffering && errorMsg == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = JellyfinColors.PrimaryLight,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(34.dp),
                )
            }
        }

        errorMsg?.let { msg ->
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(16.dp))
                    .background(JellyfinColors.Glass)
                    .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(msg, color = JellyfinColors.Error, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .tvFocusable(
                            shape = RoundedCornerShape(10.dp),
                            onClick = { onSwitchToExo((positionSec * 1000).toLong()) },
                        )
                        .clip(RoundedCornerShape(10.dp))
                        .background(JellyfinColors.Primary)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text("Volver a ExoPlayer", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.80f),
                            )
                        )
                    ),
            ) {
                // Top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    IconButton(
                        onClick = { onBack((positionSec * 1000).toLong()) },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(JellyfinColors.Glass),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.OnSurfaceSecondary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "MPV ${if (useHwDec) "HW" else "SW"}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = JellyfinColors.PrimaryLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(JellyfinColors.PrimarySoft)
                                    .border(1.dp, JellyfinColors.Primary.copy(alpha = 0.5f), RoundedCornerShape(50))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    // HW / SW toggle for libmpv
                    Box(
                        modifier = Modifier
                            .tvFocusable(shape = RoundedCornerShape(50), onClick = { useHwDec = !useHwDec })
                            .clip(RoundedCornerShape(50))
                            .background(JellyfinColors.Glass)
                            .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = if (useHwDec) "HW" else "SW",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                    // Switch back to ExoPlayer
                    Box(
                        modifier = Modifier
                            .tvFocusable(
                                shape = RoundedCornerShape(50),
                                onClick = { onSwitchToExo((positionSec * 1000).toLong()) },
                            )
                            .clip(RoundedCornerShape(50))
                            .background(JellyfinColors.Glass)
                            .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = "ExoPlayer",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                }

                // Center controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                ) {
                    IconButton(
                        onClick = { runCatching { mpv?.command(arrayOf("seek", "-10", "relative")) } },
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(JellyfinColors.Glass)
                            .border(1.dp, JellyfinColors.BorderStrong, CircleShape),
                    ) {
                        Icon(Icons.Rounded.Replay10, contentDescription = "-10s", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    IconButton(
                        onClick = {
                            runCatching {
                                val next = !isPaused
                                mpv?.setPropertyBoolean("pause", next)
                                isPaused = next
                            }
                        },
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                    ) {
                        Icon(
                            imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = "Play/Pausa",
                            tint = Color.Black,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                    IconButton(
                        onClick = { runCatching { mpv?.command(arrayOf("seek", "10", "relative")) } },
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(JellyfinColors.Glass)
                            .border(1.dp, JellyfinColors.BorderStrong, CircleShape),
                    ) {
                        Icon(Icons.Rounded.Forward10, contentDescription = "+10s", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }

                // Bottom seekbar
                val currentPosMs = (positionSec * 1000).toLong()
                val totalDurMs = (durationSec * 1000).toLong()
                val progress = if (isSeeking) {
                    seekFraction
                } else if (durationSec > 0.0) {
                    (positionSec / durationSec).toFloat().coerceIn(0f, 1f)
                } else 0f

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = UrlUtils.formatDurationMs(if (isSeeking) (totalDurMs * seekFraction).toLong() else currentPosMs),
                        style = MaterialTheme.typography.labelMedium.copy(color = Color.White),
                    )
                    Slider(
                        value = progress,
                        onValueChange = {
                            isSeeking = true
                            seekFraction = it
                        },
                        onValueChangeFinished = {
                            val targetSec = durationSec * seekFraction
                            runCatching { mpv?.command(arrayOf("seek", targetSec.toString(), "absolute")) }
                            positionSec = targetSec
                            isSeeking = false
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = JellyfinColors.Primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (totalDurMs > 0) "-${UrlUtils.formatDurationMs((totalDurMs - currentPosMs).coerceAtLeast(0L))}" else "--:--",
                        style = MaterialTheme.typography.labelMedium.copy(color = Color.White.copy(alpha = 0.85f)),
                    )
                }
            }
        }
    }
}
