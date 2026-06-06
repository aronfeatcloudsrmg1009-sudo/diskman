package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.R
import com.example.receiver.MediaControlReceiver

class SmallMediaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        var currentTitle = "DiskMan"
        var currentArtist = "Retro Player"
        var isPlaying = false

        fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_small_media)
            views.setTextViewText(R.id.widget_title, currentTitle)
            views.setTextViewText(R.id.widget_artist, currentArtist)
            
            val playRes = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
            views.setImageViewResource(R.id.widget_btn_play, playRes)

            views.setOnClickPendingIntent(R.id.widget_btn_prev, getPendingIntent(context, MediaControlReceiver.ACTION_PREV))
            views.setOnClickPendingIntent(R.id.widget_btn_play, getPendingIntent(context, MediaControlReceiver.ACTION_PLAY_PAUSE))
            views.setOnClickPendingIntent(R.id.widget_btn_next, getPendingIntent(context, MediaControlReceiver.ACTION_NEXT))

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun getPendingIntent(context: Context, action: String): PendingIntent {
            val intent = Intent(context, MediaControlReceiver::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(context, action.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
    }
}
