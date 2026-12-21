package com.alifdiaz.galeri

import java.util.concurrent.ConcurrentHashMap

/**
 * Penyimpanan sementara di memori: daftar yang sedang tampil (untuk penampil)
 * dan hasil deteksi Foto Live (id foto -> true/false).
 */
object Session {
    @Volatile
    var items: List<MediaItem> = emptyList()

    val live = ConcurrentHashMap<Long, Boolean>()
}
