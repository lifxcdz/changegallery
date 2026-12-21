package com.alifdiaz.galeri

import android.net.Uri

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val isVideo: Boolean,
    val mime: String,
    val dateMillis: Long,
    val durationMs: Long,
    val size: Long
)
