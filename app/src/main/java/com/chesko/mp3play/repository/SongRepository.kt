package com.chesko.mp3play.repository

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.chesko.mp3play.model.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class SongRepository(private val context: Context, private val settingsRepository: SettingsRepository) {
    fun getSongs(): Flow<List<Song>> = flow {
        emit(fetchSongs())
    }

    fun fetchSongs(): List<Song> {
        val songList = mutableListOf<Song>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        
        val folderMode = settingsRepository.getMusicFolderMode()
        val appSpecificPath = context.getExternalFilesDir(null)?.absolutePath ?: ""
        
        var selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 " +
                "AND ${MediaStore.Audio.Media.DATA} NOT LIKE '%WhatsApp%' " +
                "AND ${MediaStore.Audio.Media.DURATION} >= 30000"
        
        if (folderMode == "Download Only") {
            selection += " AND (${MediaStore.Audio.Media.DATA} LIKE '%/Download/%' OR ${MediaStore.Audio.Media.DATA} LIKE '$appSpecificPath%')"
        } else if (folderMode.startsWith("Folder: ")) {
            var selectedPath = folderMode.substringAfter("Folder: ")

            if (selectedPath.contains(":")) {
                val split = selectedPath.split(":")
                val volumeId = split[0]
                val relativePath = if (split.size > 1) split[1] else ""
                
                selectedPath = if (volumeId == "primary") {
                    "/storage/emulated/0/$relativePath"
                } else {
                    "/storage/$volumeId/$relativePath"
                }
            }
            selectedPath = selectedPath.replace("//", "/")
            if (selectedPath.endsWith("/")) {
                selectedPath = selectedPath.substring(0, selectedPath.length - 1)
            }
            
            selection += " AND (${MediaStore.Audio.Media.DATA} LIKE '$selectedPath/%' OR ${MediaStore.Audio.Media.DATA} = '$selectedPath')"
        }

        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID
        )

        context.contentResolver.query(
            collection,
            projection,
            selection,
            null,
            sortOrder
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val dataColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val title = cursor.getString(titleColumn)
                val artist = cursor.getString(artistColumn)
                val album = cursor.getString(albumColumn)
                val data = cursor.getString(dataColumn)
                val duration = cursor.getLong(durationColumn)
                val albumId = cursor.getLong(albumIdColumn)
                val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                
                val albumArtUri = if (albumId > 0) {
                    ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    )
                } else {
                    uri // Use song URI as fallback for artwork extraction
                }

                songList.add(Song(id, title, artist, album, data, duration, albumId, uri, albumArtUri))
            }
        }
        return songList
    }
}
