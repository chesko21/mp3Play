package com.chesko.mp3play

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.widget.RemoteViews
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.chesko.mp3play.R
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MusicWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        
        if (action == ACTION_PLAY_PAUSE || action == ACTION_NEXT || action == ACTION_PREV) {
            val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
            controllerFuture.addListener({
                val controller = controllerFuture.get()
                when (action) {
                    ACTION_PLAY_PAUSE -> {
                        if (controller.isPlaying) controller.pause() else controller.play()
                    }
                    ACTION_NEXT -> controller.seekToNext()
                    ACTION_PREV -> controller.seekToPrevious()
                }
                // Widget will be updated via PlaybackService's listener or manual broadcast
            }, MoreExecutors.directExecutor())
        }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.chesko.mp3play.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.chesko.mp3play.ACTION_NEXT"
        const val ACTION_PREV = "com.chesko.mp3play.ACTION_PREV"

        fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, 
                           metadata: MediaMetadata? = null, isPlaying: Boolean = false) {
            val views = RemoteViews(context.packageName, R.layout.music_widget)

            if (metadata != null) {
                views.setTextViewText(R.id.widget_title, metadata.title ?: "Unknown Title")
                views.setTextViewText(R.id.widget_artist, metadata.artist ?: "Unknown Artist")
                
                // Set play/pause icon
                views.setImageViewResource(R.id.widget_play_pause, 
                    if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)

                // Load album art if available
                metadata.artworkUri?.let { uri ->
                    CoroutineScope(Dispatchers.IO).launch {
                        val loader = ImageLoader(context)
                        val request = ImageRequest.Builder(context)
                            .data(uri)
                            .build()
                        
                        val result = loader.execute(request)
                        if (result is SuccessResult) {
                            val bitmap = (result.drawable as? BitmapDrawable)?.bitmap
                            if (bitmap != null) {
                                withContext(Dispatchers.Main) {
                                    views.setImageViewBitmap(R.id.widget_album_art, bitmap)
                                    appWidgetManager.updateAppWidget(appWidgetId, views)
                                }
                            }
                        }
                    }
                }
            } else {
                views.setTextViewText(R.id.widget_title, "No Music Playing")
                views.setTextViewText(R.id.widget_artist, "")
                views.setImageViewResource(R.id.widget_play_pause, android.R.drawable.ic_media_play)
                views.setImageViewResource(R.id.widget_album_art, R.drawable.ic_music_splash)
            }

            // PendingIntents for buttons
            views.setOnClickPendingIntent(R.id.widget_play_pause, getPendingIntent(context, ACTION_PLAY_PAUSE))
            views.setOnClickPendingIntent(R.id.widget_next, getPendingIntent(context, ACTION_NEXT))
            views.setOnClickPendingIntent(R.id.widget_prev, getPendingIntent(context, ACTION_PREV))

            // Open app on click
            val intent = Intent(context, MainActivity::class.java).apply {
                putExtra("NAV_TARGET", "PLAYER")
            }
            val pendingIntent = PendingIntent.getActivity(context, 0, intent, 
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_album_art, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun getPendingIntent(context: Context, action: String): PendingIntent {
            val intent = Intent(context, MusicWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        }
    }
}
