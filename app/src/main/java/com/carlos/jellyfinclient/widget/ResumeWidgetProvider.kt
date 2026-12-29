package com.carlos.jellyfinclient.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.carlos.jellyfinclient.MainActivity
import com.carlos.jellyfinclient.R
import com.carlos.jellyfinclient.data.api.UrlUtils

object ResumeWidgetStore {
    private const val PREFS_NAME = "resume_widget_prefs"
    private const val KEY_ITEM_ID = "item_id"
    private const val KEY_TITLE = "title"
    private const val KEY_SUBTITLE = "subtitle"
    private const val KEY_POS_MS = "pos_ms"

    fun saveLatest(
        context: Context,
        itemId: String,
        title: String,
        subtitle: String,
        positionMs: Long,
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEM_ID, itemId)
            .putString(KEY_TITLE, title)
            .putString(KEY_SUBTITLE, subtitle)
            .putLong(KEY_POS_MS, positionMs.coerceAtLeast(0L))
            .apply()
        ResumeWidgetProvider.refreshAll(context)
    }

    fun readLatest(context: Context): Quadruple {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return Quadruple(
            itemId = prefs.getString(KEY_ITEM_ID, "").orEmpty(),
            title = prefs.getString(KEY_TITLE, "Abrir Jellyfin").orEmpty().ifBlank { "Abrir Jellyfin" },
            subtitle = prefs.getString(KEY_SUBTITLE, "Toca para reanudar").orEmpty().ifBlank { "Toca para reanudar" },
            positionMs = prefs.getLong(KEY_POS_MS, 0L),
        )
    }

    data class Quadruple(
        val itemId: String,
        val title: String,
        val subtitle: String,
        val positionMs: Long,
    )
}

class ResumeWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { appWidgetId ->
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ResumeWidgetProvider::class.java))
            ids.forEach { id -> updateWidget(context, manager, id) }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int,
        ) {
            val latest = ResumeWidgetStore.readLatest(context)
            val views = RemoteViews(context.packageName, R.layout.widget_resume)
            views.setTextViewText(R.id.widget_title, latest.title)
            val subText = if (latest.positionMs > 0L) {
                "${latest.subtitle} • ${UrlUtils.formatDurationMs(latest.positionMs)}"
            } else {
                latest.subtitle
            }
            views.setTextViewText(R.id.widget_subtitle, subText)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (latest.itemId.isNotBlank()) {
                    putExtra(MainActivity.EXTRA_RESUME_ITEM_ID, latest.itemId)
                    putExtra(MainActivity.EXTRA_RESUME_POS_MS, latest.positionMs)
                }
            }
            val pending = PendingIntent.getActivity(
                context,
                appWidgetId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
