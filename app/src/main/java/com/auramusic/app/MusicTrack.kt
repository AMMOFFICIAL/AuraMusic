package com.auramusic.app

import android.net.Uri

data class MusicTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val uri: Uri
) {
    val durationLabel: String get() {
        val total = duration / 1000
        return "%d:%02d".format(total / 60, total % 60)
    }
}
