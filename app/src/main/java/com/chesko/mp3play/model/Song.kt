package com.chesko.mp3play.model

import android.net.Uri

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val data: String,
    val duration: Long,
    val albumId: Long,
    val uri: Uri,
    val albumArtUri: Uri?,
    val isFavorite: Boolean = false
)
