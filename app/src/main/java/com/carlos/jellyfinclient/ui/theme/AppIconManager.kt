package com.carlos.jellyfinclient.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Switches the launcher icon dynamically to match the selected [AppSkin]
 * using manifest activity-aliases pointing at MainActivity.
 *
 * IMPORTANT: Never disables the active launcher alias while the app is in the foreground,
 * because Android 12–16 terminates the process even with DONT_KILL_APP (looks like a crash).
 * Instead, [scheduleIconForSkin] stores the desired icon and [applyPendingIconIfNeeded]
 * applies it safely when MainActivity moves to background (onStop).
 */
object AppIconManager {
    private const val PREFS_NAME = "cstream_icon_prefs"
    private const val KEY_PENDING_SKIN = "pending_icon_skin"

    private val aliasMap = mapOf(
        AppSkin.NETFLIX to ".MainActivityCrimson",
        AppSkin.DISNEY to ".MainActivityDisney",
        AppSkin.PRIME to ".MainActivityPrime",
        AppSkin.APPLE_TV to ".MainActivityAppleTv",
    )

    fun scheduleIconForSkin(context: Context, skin: AppSkin) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_SKIN, skin.id)
            .apply()
    }

    /** Backwards-compatible helper: defers the swap safely instead of killing the running Activity. */
    fun applyIconForSkin(context: Context, skin: AppSkin) {
        scheduleIconForSkin(context, skin)
    }

    fun applyPendingIconIfNeeded(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pendingSkinId = prefs.getString(KEY_PENDING_SKIN, null) ?: return
        val skin = AppSkin.fromId(pendingSkinId)
        val targetAlias = aliasMap[skin] ?: return

        val pm = context.packageManager
        val pkg = context.packageName

        // Clear flag first so we don't retry repeatedly if the OS rejects the call
        prefs.edit().remove(KEY_PENDING_SKIN).apply()

        // 1. Enable the target alias FIRST so there is never zero enabled launcher entries
        val targetComponent = ComponentName(pkg, "$pkg$targetAlias")
        val targetCurrent = runCatching { pm.getComponentEnabledSetting(targetComponent) }.getOrNull()
        if (targetCurrent != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
            runCatching {
                pm.setComponentEnabledSetting(
                    targetComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }

        // 2. Disable the other aliases AFTER enabling the target
        aliasMap.values
            .filter { it != targetAlias }
            .forEach { alias ->
                val component = ComponentName(pkg, "$pkg$alias")
                val current = runCatching { pm.getComponentEnabledSetting(component) }.getOrNull()
                if (current != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                    runCatching {
                        pm.setComponentEnabledSetting(
                            component,
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP,
                        )
                    }
                }
            }
    }
}
