package com.alifdiaz.galeri

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore

object MediaRepository {

    fun load(context: Context, images: Boolean, videos: Boolean): List<MediaItem> {
        val result = ArrayList<MediaItem>()
        if (images) {
            try {
                queryImages(context, result)
            } catch (e: Exception) {
                // izin tidak ada / provider error: lewati bagian ini saja
            }
        }
        if (videos) {
            try {
                queryVideos(context, result)
            } catch (e: Exception) {
                // sama seperti di atas
            }
        }
        result.sortByDescending { it.dateMillis }
        return result
    }

    private fun queryImages(context: Context, out: MutableList<MediaItem>) {
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.SIZE
        )
        context.contentResolver.query(
            collection, projection, null, null,
            MediaStore.Images.Media.DATE_ADDED + " DESC"
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val mimeCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
            val takenCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val addedCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val sizeCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val taken = c.getLong(takenCol)
                val added = c.getLong(addedCol)
                out.add(
                    MediaItem(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        isVideo = false,
                        mime = c.getString(mimeCol) ?: "image/*",
                        dateMillis = if (taken > 0) taken else added * 1000L,
                        durationMs = 0L,
                        size = c.getLong(sizeCol)
                    )
                )
            }
        }
    }

    private fun queryVideos(context: Context, out: MutableList<MediaItem>) {
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DATE_TAKEN,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DURATION
        )
        context.contentResolver.query(
            collection, projection, null, null,
            MediaStore.Video.Media.DATE_ADDED + " DESC"
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val mimeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
            val takenCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_TAKEN)
            val addedCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            val sizeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val durCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val taken = c.getLong(takenCol)
                val added = c.getLong(addedCol)
                out.add(
                    MediaItem(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        isVideo = true,
                        mime = c.getString(mimeCol) ?: "video/*",
                        dateMillis = if (taken > 0) taken else added * 1000L,
                        durationMs = c.getLong(durCol),
                        size = c.getLong(sizeCol)
                    )
                )
            }
        }
    }
}
