package com.carlos.jellyfinclient

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import com.carlos.jellyfinclient.ui.navigation.JellyfinNavHost
import com.carlos.jellyfinclient.ui.theme.AppSkin
import com.carlos.jellyfinclient.ui.theme.JellyfinTheme
import com.carlos.jellyfinclient.ui.tv.TvNavHost
import com.carlos.jellyfinclient.ui.tv.isTvDevice
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

object PipState {
    const val ACTION_PIP_CONTROL = "com.carlos.jellyfinclient.PIP_CONTROL"
    const val EXTRA_CONTROL_TYPE = "control_type"
    const val CONTROL_REWIND = "rewind"
    const val CONTROL_TOGGLE = "toggle"
    const val CONTROL_FORWARD = "forward"

    @Volatile
    var isVideoActive: Boolean = false

    @Volatile
    var isPlaying: Boolean = false

    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode

    private val _commands = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val commands: SharedFlow<String> = _commands

    fun setInPipMode(inPip: Boolean) {
        _isInPipMode.value = inPip
    }

    fun emitCommand(command: String) {
        _commands.tryEmit(command)
    }

    private val _pendingResumeTarget = MutableStateFlow<Pair<String, Long>?>(null)
    val pendingResumeTarget: StateFlow<Pair<String, Long>?> = _pendingResumeTarget

    fun setPendingResumeTarget(itemId: String, posMs: Long) {
        _pendingResumeTarget.value = itemId to posMs
    }

    fun clearPendingResumeTarget() {
        _pendingResumeTarget.value = null
    }

    fun buildParams(context: Context, isPlaying: Boolean, autoEnter: Boolean = isPlaying): PictureInPictureParams {
        fun action(requestCode: Int, control: String, iconRes: Int, title: String): RemoteAction {
            val intent = Intent(ACTION_PIP_CONTROL).apply {
                setPackage(context.packageName)
                putExtra(EXTRA_CONTROL_TYPE, control)
            }
            val pending = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val icon = Icon.createWithResource(context, iconRes)
            return RemoteAction(icon, title, title, pending)
        }

        val actions = listOf(
            action(1, CONTROL_REWIND, android.R.drawable.ic_media_rew, "-10s"),
            action(
                2,
                CONTROL_TOGGLE,
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "Pausar" else "Reproducir",
            ),
            action(3, CONTROL_FORWARD, android.R.drawable.ic_media_ff, "+10s"),
        )

        return PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .setActions(actions)
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setAutoEnterEnabled(autoEnter)
                }
            }
            .build()
    }
}

class MainActivity : FragmentActivity() {
    companion object {
        const val EXTRA_RESUME_ITEM_ID = "extra_resume_item_id"
        const val EXTRA_RESUME_POS_MS = "extra_resume_pos_ms"
    }

    private var isTv: Boolean = false

    private val pipReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val control = intent?.getStringExtra(PipState.EXTRA_CONTROL_TYPE) ?: return
            PipState.emitCommand(control)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as JellyfinApp
        isTv = isTvDevice()
        handleResumeIntent(intent)

        ContextCompat.registerReceiver(
            this,
            pipReceiver,
            IntentFilter(PipState.ACTION_PIP_CONTROL),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        setContent {
            val skinId by app.container.repository.appSkinFlow.collectAsState(initial = AppSkin.NETFLIX.id)
            JellyfinTheme(skin = AppSkin.fromId(skinId)) {
                if (isTv) {
                    TvNavHost(container = app.container)
                } else {
                    JellyfinNavHost(container = app.container)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleResumeIntent(intent)
    }

    private fun handleResumeIntent(intent: Intent?) {
        val itemId = intent?.getStringExtra(EXTRA_RESUME_ITEM_ID).orEmpty()
        if (itemId.isNotBlank()) {
            val posMs = intent?.getLongExtra(EXTRA_RESUME_POS_MS, 0L) ?: 0L
            PipState.setPendingResumeTarget(itemId, posMs)
            intent?.removeExtra(EXTRA_RESUME_ITEM_ID)
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            com.carlos.jellyfinclient.ui.theme.AppIconManager.applyPendingIconIfNeeded(this)
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(pipReceiver) }
        super.onDestroy()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!isTv && PipState.isVideoActive && !isInPictureInPictureMode) {
            runCatching {
                enterPictureInPictureMode(PipState.buildParams(this, PipState.isPlaying, autoEnter = PipState.isPlaying))
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        PipState.setInPipMode(isInPictureInPictureMode)
    }
}
