@file:Suppress("DEPRECATION")
package com.chesko.mp3play

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.os.Bundle
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.chesko.mp3play.repository.SettingsRepository
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var reverb: PresetReverb? = null
    private lateinit var settingsRepository: SettingsRepository

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(applicationContext)
        val player = ExoPlayer.Builder(this).build()
        
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        player.setAudioAttributes(audioAttributes, true)

        player.addListener(
            object : Player.Listener {
                @OptIn(UnstableApi::class)
                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    initAudioEffects(audioSessionId)
                    sendAudioSessionId(audioSessionId)
                }
            }

            override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) {
                updateWidget()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                updateWidget()
            }
        },)

        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra("NAV_TARGET", "PLAYER")
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(pendingIntent)
            .setCallback(CustomMediaSessionCallback())
            .build()
    }

    private fun initAudioEffects(audioSessionId: Int) {
        try {
            Log.d("PlaybackService", "Initializing audio effects for session: $audioSessionId")
            val isEnabled = settingsRepository.getEqualizerEnabled()
            
            equalizer?.release()
            equalizer = Equalizer(0, audioSessionId).apply {
                val range = bandLevelRange
                val minLevel = range[0]
                val maxLevel = range[1]
                val totalRange = maxLevel - minLevel
                
                val bands = settingsRepository.getEqualizerBands()
                val numHardwareBands = numberOfBands.toInt()
                
                bands.forEachIndexed { index, value ->
                    if (index < numHardwareBands) {
                        val level = (minLevel + (value * totalRange)).toInt().toShort().coerceIn(minLevel, maxLevel)
                        setBandLevel(index.toShort(), level)
                    }
                }
                enabled = isEnabled
            }
            
            bassBoost?.release()
            bassBoost = BassBoost(0, audioSessionId).apply {
                val strength = (settingsRepository.getBassBoost() * 1000).toInt().toShort().coerceIn(0, 1000)
                setStrength(strength)
                enabled = isEnabled
            }
            
            virtualizer?.release()
            virtualizer = Virtualizer(0, audioSessionId).apply {
                val strength = (settingsRepository.getVirtualizer() * 1000).toInt().toShort().coerceIn(0, 1000)
                setStrength(strength)
                enabled = isEnabled
            }

            reverb?.release()
            reverb = PresetReverb(0, audioSessionId).apply {
                preset = (settingsRepository.getReverb() * 6).toInt().toShort().coerceIn(0, 6)
                enabled = isEnabled
            }
            Log.d("PlaybackService", "Audio effects initialized successfully for session $audioSessionId. Enabled: $isEnabled")
        } catch (e: Exception) {
            Log.e("PlaybackService", "Failed to initialize audio effects", e)
        }
    }

    private inner class CustomMediaSessionCallback : MediaSession.Callback {
        @OptIn(UnstableApi::class)
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()

            sessionCommands.add(androidx.media3.session.SessionCommand("SET_EQ_ENABLED", Bundle.EMPTY))
            sessionCommands.add(androidx.media3.session.SessionCommand("SET_EQ_BANDS", Bundle.EMPTY))
            sessionCommands.add(androidx.media3.session.SessionCommand("SET_BASS_BOOST", Bundle.EMPTY))
            sessionCommands.add(androidx.media3.session.SessionCommand("SET_VIRTUALIZER", Bundle.EMPTY))
            sessionCommands.add(androidx.media3.session.SessionCommand("SET_REVERB", Bundle.EMPTY))
            
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands.build())
                .build()
        }

        @OptIn(UnstableApi::class)
        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: androidx.media3.session.SessionCommand,
            args: Bundle
        ): ListenableFuture<androidx.media3.session.SessionResult> {
            Log.d("PlaybackService", "Received custom command: ${customCommand.customAction}")
            when (customCommand.customAction) {
                "SET_EQ_ENABLED" -> {
                    val enabled = args.getBoolean("enabled")
                    applyEqualizerEnabled(enabled)
                }
                "SET_EQ_BANDS" -> {
                    val bands = args.getFloatArray("bands")
                    applyEqualizerBands(bands)
                }
                "SET_BASS_BOOST" -> {
                    val strength = args.getFloat("strength")
                    applyBassBoost(strength)
                }
                "SET_VIRTUALIZER" -> {
                    val strength = args.getFloat("strength")
                    applyVirtualizer(strength)
                }
                "SET_REVERB" -> {
                    val strength = args.getFloat("strength")
                    applyReverb(strength)
                }
            }
            return Futures.immediateFuture(androidx.media3.session.SessionResult(androidx.media3.session.SessionResult.RESULT_SUCCESS))
        }
    }

    @OptIn(UnstableApi::class)
    private fun applyEqualizerEnabled(enabled: Boolean) {
        Log.d("PlaybackService", "Setting EQ enabled: $enabled")

        if ((equalizer == null) || (bassBoost == null) || (virtualizer == null) || (reverb == null)) {
            val audioSessionId = (mediaSession?.player as? ExoPlayer)?.audioSessionId ?: C.AUDIO_SESSION_ID_UNSET
            if (audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                initAudioEffects(audioSessionId)
            }
        }

        equalizer?.enabled = enabled
        bassBoost?.enabled = enabled
        virtualizer?.enabled = enabled
        reverb?.enabled = enabled
        
        if (enabled) {
            applyEqualizerBands(settingsRepository.getEqualizerBands().toFloatArray())
            applyBassBoost(settingsRepository.getBassBoost())
            applyVirtualizer(settingsRepository.getVirtualizer())
            applyReverb(settingsRepository.getReverb())
        } else {
            val bandCount = equalizer?.numberOfBands ?: 0
            for (i in 0 until bandCount) {
                equalizer?.setBandLevel(i.toShort(), 0)
            }
            bassBoost?.setStrength(0)
            virtualizer?.setStrength(0)
            reverb?.preset = 0
        }
    }

    private fun applyEqualizerBands(bands: FloatArray?) {
        val eq = equalizer ?: return
        Log.d("PlaybackService", "Applying EQ bands: ${bands?.contentToString()}")
        
        val range = eq.bandLevelRange
        val minLevel = range[0]
        val maxLevel = range[1]
        val totalRange = maxLevel - minLevel
        val numHardwareBands = eq.numberOfBands.toInt()
        
        bands?.forEachIndexed { index, value ->
            if (index < numHardwareBands) {
                val level = (minLevel + (value * totalRange)).toInt().toShort().coerceIn(minLevel, maxLevel)
                eq.setBandLevel(index.toShort(), level)
            }
        }
    }

    private fun applyBassBoost(strength: Float) {
        Log.d("PlaybackService", "Applying Bass Boost: $strength")
        val s = (strength * 1000).toInt().toShort().coerceIn(0, 1000)
        bassBoost?.setStrength(s)
    }

    private fun applyVirtualizer(strength: Float) {
        Log.d("PlaybackService", "Applying Virtualizer: $strength")
        val s = (strength * 1000).toInt().toShort().coerceIn(0, 1000)
        virtualizer?.setStrength(s)
    }

    private fun applyReverb(strength: Float) {
        Log.d("PlaybackService", "Applying Reverb: $strength")
        val preset = (strength * 6).toInt().toShort().coerceIn(0, 6)
        reverb?.preset = preset
    }

    private fun sendAudioSessionId(audioSessionId: Int) {
        mediaSession?.broadcastCustomCommand(
            androidx.media3.session.SessionCommand("AUDIO_SESSION_ID", Bundle().apply {
                putInt("audioSessionId", audioSessionId)
            }),
            Bundle.EMPTY
        )
    }

    private fun updateWidget() {
        val player = mediaSession?.player ?: return
        val context = applicationContext
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val componentName = ComponentName(context, MusicWidgetProvider::class.java)
        val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
        
        for (appWidgetId in appWidgetIds) {
            MusicWidgetProvider.updateAppWidget(
                context, 
                appWidgetManager, 
                appWidgetId, 
                player.mediaMetadata, 
                player.isPlaying
            )
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onDestroy() {
        equalizer?.release()
        bassBoost?.release()
        virtualizer?.release()
        reverb?.release()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player?.playWhenReady == false || player?.mediaItemCount == 0) {
            stopSelf()
        }
    }
}
