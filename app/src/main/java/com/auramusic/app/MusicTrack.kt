package com.auramusic.app

import android.net.Uri
import android.content.ContentUris

data class MusicTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val dateAdded: Long,
    val duration: Long,
    val uri: Uri
) {
    val artworkUri: Uri get() = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)\n    val durationLabel: String get() {
        val total = duration / 1000
        return "%d:%02d".format(total / 60, total % 60)
    }
}
