package com.carlos.jellyfinclient.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Switches the launcher icon dynamically to match the selected [AppSkin]
 * using manifest activity-aliases pointing at MainActivity.
 */
object AppIconManager {
    private val aliasMap = mapOf(
        AppSkin.NETFLIX to ".MainActivityCrimson",
        AppSkin.DISNEY to ".MainActivityDisney",
        AppSkin.PRIME to ".MainActivityPrime",
        AppSkin.APPLE_TV to ".MainActivityAppleTv",
    )

    fun applyIconForSkin(context: Context, skin: AppSkin) {
        val pm = context.packageManager
        val pkg = context.packageName
        val targetAlias = aliasMap[skin] ?: return

        aliasMap.values.forEach { alias ->
            val component = ComponentName(pkg, "$pkg$alias")
            val desiredState = if (alias == targetAlias) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            if (pm.getComponentEnabledSetting(component) != desiredState) {
                runCatching {
                    pm.setComponentEnabledSetting(component, desiredState, PackageManager.DONT_KILL_APP)
                }
            }
        }
    }
}
