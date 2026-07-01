package com.chesko.mp3play.repository

import android.net.Uri
import android.util.Log
import com.chesko.mp3play.data.YoutubeDataSource
import com.chesko.mp3play.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import java.util.regex.Pattern
import java.io.File
import android.content.Context

class YoutubeRepository(private val dataSource: YoutubeDataSource) {

    suspend fun getAudioFile(context: Context, videoId: String): File? = withContext(Dispatchers.IO) {
        val cacheDir = File(context.cacheDir, "youtube_cache")
        if (!cacheDir.exists()) cacheDir.mkdirs()
        
        val file = File(cacheDir, "$videoId.mp3")
        
        if (file.exists() && file.length() > 0) {
            return@withContext file
        }
        
        val success = dataSource.downloadAudio(videoId, file)
        if (success) file else null
    }

    suspend fun getTrendingMusic(): List<Song> = searchYoutube("trending music indonesia")
    
    suspend fun getRecentHits(): List<Song> = searchYoutube("lagu populer terbaru 2024")

    suspend fun searchYoutube(query: String): List<Song> = withContext(Dispatchers.IO) {
        val songList = mutableListOf<Song>()
        try {
            val encodedQuery = java.net.URLEncoder.encode(query, "UTF-8")
            val searchUrl = "https://www.youtube.com/results?search_query=$encodedQuery"
            val doc = Jsoup.connect(searchUrl)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/119.0.0.0 Safari/537.36")
                .header("Accept-Language", "en-US,en;q=0.9")
                .get()

            val html = doc.html()
            val videoBlockPattern = Pattern.compile("\\{\"videoRenderer\":\\{\"videoId\":\"([^\"]+)\".*?\"title\":\\{(?:\"runs\":\\[\\{\"text\":\"([^\"]+)\"\\}\\]|\"simpleText\":\"([^\"]+)\"\\}).*?\"lengthText\":\\{(?:\"accessibility\":\\{\"accessibilityData\":\\{\"label\":\"[^\"]+\"\\}\\},)?\"simpleText\":\"([^\"]+)\"\\}")
            val matcher = videoBlockPattern.matcher(html)

            val addedIds = mutableSetOf<String>()
            while (matcher.find() && songList.size < 500) {
                val videoId = matcher.group(1) ?: continue
                val title = matcher.group(2) ?: matcher.group(3) ?: "YouTube Video"
                val durationStr = matcher.group(4) ?: "0:00"
                
                if (addedIds.contains(videoId)) continue
                addedIds.add(videoId)

                val durationMs = parseDuration(durationStr)
                val id = videoId.hashCode().toLong()
                val videoUrl = "https://www.youtube.com/watch?v=$videoId"
                val thumbUrl = "https://img.youtube.com/vi/$videoId/hqdefault.jpg"

                songList.add(
                    Song(
                        id = id,
                        title = title.replace("\\u0026", "&"),
                        artist = "YouTube Music",
                        album = "YouTube",
                        data = videoUrl,
                        duration = durationMs,
                        albumId = -1,
                        uri = Uri.parse(videoUrl),
                        albumArtUri = Uri.parse(thumbUrl)
                    )
                )
            }
        } catch (e: Exception) {
            Log.e("YoutubeRepository", "Search error: ${e.message}")
        }
        return@withContext songList
    }

    private fun parseDuration(durationStr: String): Long {
        try {
            val parts = durationStr.split(":")
            var seconds = 0L
            if (parts.size == 2) {
                seconds = parts[0].toLong() * 60 + parts[1].toLong()
            } else if (parts.size == 3) {
                seconds = parts[0].toLong() * 3600 + parts[1].toLong() * 60 + parts[2].toLong()
            }
            return seconds * 1000
        } catch (e: Exception) {
            return 0
        }
    }

    suspend fun getDirectAudioUrl(videoId: String): String? {
        return dataSource.getStreamUrl(videoId)
    }
}
