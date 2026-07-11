package com.chesko.mp3play.data

import android.util.Log
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class YoutubeDataSource {

    suspend fun updateBinary(context: android.content.Context): YoutubeDL.UpdateStatus? = withContext(Dispatchers.IO) {
        try {
            return@withContext YoutubeDL.getInstance().updateYoutubeDL(context, YoutubeDL.UpdateChannel.STABLE)
        } catch (e: Exception) {
            Log.e("YoutubeDataSource", "Failed to update binary: ${e.message}")
            null
        }
    }

    suspend fun getStreamUrl(videoId: String): String? = withContext(Dispatchers.IO) {
        try {
            val videoUrl = "https://www.youtube.com/watch?v=$videoId"
            val request = YoutubeDLRequest(videoUrl)
            request.addOption("-f", "bestaudio/best")
            request.addOption("--no-playlist")
            request.addOption("--extractor-args", "youtube:player_client=android,web;player_skip=webpage,configs")
            request.addOption("--force-ipv4")
            request.addOption("--no-check-certificate")
            
            val streamInfo = YoutubeDL.getInstance().getInfo(request)
            Log.d("YoutubeDataSource", "Local extraction success: ${streamInfo.url}")
            return@withContext streamInfo.url
        } catch (e: Exception) {
            Log.e("YoutubeDataSource", "Local extraction failed: ${e.message}")
            null
        }
    }

    suspend fun downloadAudio(videoId: String, destFile: File): Boolean = withContext(Dispatchers.IO) {
        try {
            val videoUrl = "https://www.youtube.com/watch?v=$videoId"
            val request = YoutubeDLRequest(videoUrl)
            
            request.addOption("-f", "bestaudio/best")
            request.addOption("-o", destFile.absolutePath)
            request.addOption("--extract-audio")
            request.addOption("--audio-format", "mp3")
            request.addOption("--audio-quality", "0")
            request.addOption("--no-playlist")
            request.addOption("--embed-thumbnail")
            request.addOption("--add-metadata")
            request.addOption("--no-mtime")
            request.addOption("--extractor-args", "youtube:player_client=android,web;player_skip=webpage,configs")
            request.addOption("--force-ipv4")
            request.addOption("--no-check-certificate")
            request.addOption("--buffer-size", "128K")
            request.addOption("--no-part")
            request.addOption("--concurrent-fragments", "5")

            Log.d("YoutubeDataSource", "Starting YoutubeDL download for: $videoId")
            YoutubeDL.getInstance().execute(request) { _, _, line ->
                if (line.isNotEmpty()) Log.v("YoutubeDL", line)
            }
            
            if (destFile.exists() && destFile.length() > 0) {
                Log.d("YoutubeDataSource", "Download success: ${destFile.absolutePath}")
                true
            } else {
                Log.e("YoutubeDataSource", "Download failed: File not created or empty")
                false
            }
        } catch (e: Exception) {
            Log.e("YoutubeDataSource", "YoutubeDL download exception: ${e.message}")
            false
        }
    }
}
