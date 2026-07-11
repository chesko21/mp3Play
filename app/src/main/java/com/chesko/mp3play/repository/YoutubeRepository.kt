package com.chesko.mp3play.repository

import androidx.core.net.toUri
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

    suspend fun getTrendingMusic(region: String = "Global"): List<Song> = searchYoutube("trending music $region")
    
    suspend fun getRecentHits(region: String = "Global"): List<Song> = searchYoutube("top hits 2024 $region")

    suspend fun getNewReleases(region: String = "Global"): List<Song> = searchYoutube("new releases music $region")

    suspend fun getTopCharts(region: String = "Global"): List<Song> = searchYoutube("top charts $region")

    suspend fun getIndoHits(region: String = "Global"): List<Song> = searchYoutube("top 50 music $region")

    suspend fun getChillHits(): List<Song> = searchYoutube("late night chill music")

    suspend fun getDeepFocus(): List<Song> = searchYoutube("deep focus studying music instrumental")

    suspend fun getPowerMix(): List<Song> = searchYoutube("power mix energy music workout")

    suspend fun searchYoutube(query: String): List<Song> = withContext(Dispatchers.IO) {
        val songList = mutableListOf<Song>()
        try {
            val encodedQuery = java.net.URLEncoder.encode(query, "UTF-8")
            val searchUrl = "https://www.youtube.com/results?search_query=$encodedQuery"

            val html = Jsoup.connect(searchUrl)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/121.0.0.0 Safari/537.36")
                .header("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7")
                .timeout(10000)
                .execute()
                .body()

            val addedIds = mutableSetOf<String>()

            val dataPattern = Pattern.compile("var ytInitialData = (\\{.*?\\});")
            val dataMatcher = dataPattern.matcher(html)
            
            if (dataMatcher.find()) {
                val jsonData = dataMatcher.group(1) ?: ""

                val channelPattern = Pattern.compile("\"channelRenderer\":\\{\"channelId\":\"([^\"]+)\".*?\"title\":\\{\"simpleText\":\"([^\"]+)\"\\}.*?\"thumbnail\":\\{\"thumbnails\":\\[\\{\"url\":\"([^\"]+)\"")
                val channelMatcher = channelPattern.matcher(jsonData)
                while (channelMatcher.find() && songList.size < 5) {
                    val channelId = channelMatcher.group(1) ?: continue
                    if (addedIds.contains(channelId)) continue
                    
                    val title = channelMatcher.group(2) ?: "Artist"
                    val thumbUrl = channelMatcher.group(3)?.startsWith("//")?.let { "https:$it" } ?: channelMatcher.group(3)
                    addedIds.add(channelId)

                    songList.add(
                        Song(
                            id = channelId.hashCode().toLong(),
                            title = title.replace("\\u0026", "&").trim(),
                            artist = "Artis",
                            album = "YouTube",
                            data = "https://www.youtube.com/channel/$channelId",
                            duration = 0,
                            albumId = -2L,
                            uri = "https://www.youtube.com/channel/$channelId".toUri(),
                            albumArtUri = thumbUrl?.toUri()
                        )
                    )
                }

                val videoPattern = Pattern.compile("\"videoId\":\"([^\"]+)\".*?\"title\":\\{\"runs\":\\[\\{\"text\":\"([^\"]+)\"\\}].*?\"longBylineText\":\\{\"runs\":\\[\\{\"text\":\"([^\"]+)\"")
                val videoMatcher = videoPattern.matcher(jsonData)
                
                while (videoMatcher.find() && songList.size < 60) {
                    val videoId = videoMatcher.group(1) ?: continue
                    if (addedIds.contains(videoId)) continue
                    
                    val title = videoMatcher.group(2) ?: "YouTube Video"
                    val artist = videoMatcher.group(3) ?: "YouTube"
                    addedIds.add(videoId)

                    val videoUrl = "https://www.youtube.com/watch?v=$videoId"
                    val thumbUrl = "https://img.youtube.com/vi/$videoId/hqdefault.jpg"

                    songList.add(
                        Song(
                            id = videoId.hashCode().toLong(),
                            title = title.replace("\\u0026", "&").trim(),
                            artist = artist.replace("\\u0026", "&").trim(),
                            album = "YouTube",
                            data = videoUrl,
                            duration = 0,
                            albumId = -1,
                            uri = videoUrl.toUri(),
                            albumArtUri = thumbUrl.toUri()
                        )
                    )
                }
            }

            if (songList.isEmpty()) {
                val pattern = Pattern.compile("\"videoId\":\"([^\"]+)\".*?\"title\":\\{\"runs\":\\[\\{\"text\":\"([^\"]+)\"")
                val matcher = pattern.matcher(html)
                while (matcher.find() && songList.size < 60) {
                    val videoId = matcher.group(1) ?: continue
                    if (addedIds.contains(videoId)) continue
                    val title = matcher.group(2) ?: "YouTube Video"
                    addedIds.add(videoId)
                    val videoUrl = "https://www.youtube.com/watch?v=$videoId"
                    val thumbUrl = "https://img.youtube.com/vi/$videoId/hqdefault.jpg"
                    songList.add(Song(videoId.hashCode().toLong(), title.replace("\\u0026", "&").trim(), "YouTube", "YouTube", videoUrl, 0, -1, videoUrl.toUri(), thumbUrl.toUri()))
                }
            }
        } catch (e: Exception) {
            Log.e("YoutubeRepository", "Search error for $query: ${e.message}")
        }
        return@withContext songList
    }

    suspend fun getDirectAudioUrl(videoId: String): String? {
        return dataSource.getStreamUrl(videoId)
    }
}
