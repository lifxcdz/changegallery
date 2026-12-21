package com.alifdiaz.galeri

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

/**
 * Deteksi dan ekstraksi video dari "Motion Photo" (Foto Live versi Android):
 * file JPEG yang di bagian akhirnya menempel video MP4 pendek.
 *
 * Format yang dikenali:
 *  1. Motion Photo resmi (XMP Container: Item:Semantic="MotionPhoto" + Item:Length)
 *  2. Format lama Google (GCamera:MicroVideoOffset)
 *  3. Cadangan: cari header MP4 ("ftyp") di dalam file
 */
object MotionPhoto {

    private const val DIR = "live"
    private const val HEAD_BYTES = 64 * 1024
    private const val MAX_FILE_BYTES = 64L * 1024 * 1024
    private const val XMP_SCAN_BYTES = 512 * 1024

    /** Hanya JPEG/HEIC yang diperiksa (Motion Photo selalu salah satu dari ini). */
    fun supportsMime(mime: String): Boolean {
        val m = mime.lowercase()
        return m == "image/jpeg" || m == "image/jpg" || m == "image/heic" ||
            m == "image/heif" || m == "image/*"
    }

    /** Pemeriksaan cepat: baca 64 KB pertama dan cari penanda XMP Motion Photo. */
    fun looksLive(context: Context, uri: Uri): Boolean {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return false
            input.use { stream ->
                val buf = ByteArray(HEAD_BYTES)
                val n = readFully(stream, buf)
                if (n <= 0) {
                    false
                } else {
                    val head = String(buf, 0, n, Charsets.ISO_8859_1)
                    head.contains("MotionPhoto") || head.contains("MicroVideo")
                }
            }
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Mengeluarkan video dari foto lalu menyimpannya ke cache.
     * Mengembalikan null kalau tidak ditemukan / gagal.
     */
    fun extractVideo(context: Context, uri: Uri, cacheKey: String): File? {
        return try {
            val dir = File(context.cacheDir, DIR)
            if (!dir.exists()) dir.mkdirs()
            val safeKey = cacheKey.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val outFile = File(dir, "$safeKey.mp4")
            if (outFile.exists() && outFile.length() > 0) return outFile

            val bytes = readAll(context, uri) ?: return null
            val start = findVideoStart(bytes)
            if (start <= 0 || start >= bytes.size - 16) return null

            val tmp = File(dir, "$safeKey.tmp")
            tmp.outputStream().use { it.write(bytes, start, bytes.size - start) }
            if (!tmp.renameTo(outFile)) {
                tmp.delete()
                return null
            }
            outFile
        } catch (e: Throwable) {
            null
        }
    }

    /** Hapus cache video lama (lebih dari 24 jam). */
    fun clearOldCache(context: Context) {
        try {
            val dir = File(context.cacheDir, DIR)
            val limit = System.currentTimeMillis() - 24L * 60 * 60 * 1000
            dir.listFiles()?.forEach { if (it.lastModified() < limit) it.delete() }
        } catch (e: Exception) {
            // abaikan
        }
    }

    private fun readAll(context: Context, uri: Uri): ByteArray? {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        return input.use { stream ->
            val out = ByteArrayOutputStream(512 * 1024)
            val buf = ByteArray(64 * 1024)
            var total = 0L
            var tooBig = false
            while (true) {
                val n = stream.read(buf)
                if (n < 0) break
                total += n
                if (total > MAX_FILE_BYTES) {
                    tooBig = true
                    break
                }
                out.write(buf, 0, n)
            }
            if (tooBig) null else out.toByteArray()
        }
    }

    private fun readFully(input: InputStream, buf: ByteArray): Int {
        var total = 0
        while (total < buf.size) {
            val n = input.read(buf, total, buf.size - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    private fun findVideoStart(bytes: ByteArray): Int {
        val size = bytes.size
        val headLen = minOf(size, XMP_SCAN_BYTES)
        val head = String(bytes, 0, headLen, Charsets.ISO_8859_1)

        // 1. Motion Photo resmi
        val semIdx = head.indexOf("Item:Semantic=\"MotionPhoto\"")
        if (semIdx >= 0) {
            val tagStart = head.lastIndexOf('<', semIdx)
            val tagEnd = head.indexOf('>', semIdx)
            if (tagStart >= 0 && tagEnd > tagStart) {
                val tag = head.substring(tagStart, tagEnd)
                val len = Regex("Item:Length=\"(\\d+)\"").find(tag)
                    ?.groupValues?.get(1)?.toLongOrNull()
                if (len != null && len >= 16 && len < size) {
                    val start = (size - len).toInt()
                    if (isMp4At(bytes, start)) return start
                }
            }
        }

        // 2. Format lama Google
        val offset = Regex("GCamera:MicroVideoOffset=\"(\\d+)\"").find(head)
            ?.groupValues?.get(1)?.toLongOrNull()
        if (offset != null && offset >= 16 && offset < size) {
            val start = (size - offset).toInt()
            if (isMp4At(bytes, start)) return start
        }

        // 3. Cadangan: cari header MP4
        val f = 'f'.code.toByte()
        val t = 't'.code.toByte()
        val y = 'y'.code.toByte()
        val p = 'p'.code.toByte()
        var i = 1024
        val last = size - 12
        while (i < last) {
            if (bytes[i] == f && bytes[i + 1] == t && bytes[i + 2] == y && bytes[i + 3] == p) {
                if (isMp4At(bytes, i - 4)) return i - 4
            }
            i++
        }
        return -1
    }

    private fun isMp4At(b: ByteArray, start: Int): Boolean {
        if (start < 0 || start + 12 > b.size) return false
        if (b[start + 4] != 'f'.code.toByte() || b[start + 5] != 't'.code.toByte() ||
            b[start + 6] != 'y'.code.toByte() || b[start + 7] != 'p'.code.toByte()
        ) return false
        val boxSize = ((b[start].toInt() and 0xFF) shl 24) or
            ((b[start + 1].toInt() and 0xFF) shl 16) or
            ((b[start + 2].toInt() and 0xFF) shl 8) or
            (b[start + 3].toInt() and 0xFF)
        if (boxSize < 8 || boxSize > 512) return false
        for (k in 8..11) {
            val c = b[start + k].toInt() and 0xFF
            if (c < 0x20 || c > 0x7E) return false
        }
        return true
    }
}
