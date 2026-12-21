package com.alifdiaz.galeri

import android.media.MediaPlayer
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import java.io.File

class PageHolder(view: View) : RecyclerView.ViewHolder(view) {
    val image: ImageView = view.findViewById(R.id.page_image)
    val video: VideoView = view.findViewById(R.id.page_video)
    val play: ImageView = view.findViewById(R.id.page_play)

    var item: MediaItem? = null
    var loadingLive = false
    var playing = false
    private var controller: MediaController? = null

    /** Kembalikan halaman ke keadaan awal (foto diam). */
    fun reset() {
        playing = false
        loadingLive = false
        try {
            controller?.hide()
        } catch (e: Exception) {
            // abaikan
        }
        controller = null
        try {
            video.setMediaController(null)
            video.stopPlayback()
        } catch (e: Exception) {
            // abaikan
        }
        video.visibility = View.GONE
        image.visibility = View.VISIBLE
        play.visibility = if (item?.isVideo == true) View.VISIBLE else View.GONE
    }

    /** Putar video Foto Live dari file hasil ekstraksi. */
    fun startLive(file: File) {
        if (playing) return
        playing = true
        prepareVideoCallbacks()
        video.visibility = View.VISIBLE
        video.setVideoPath(file.absolutePath)
        video.start()
    }

    /** Putar video biasa (dengan kontrol). */
    fun startVideo() {
        val current = item ?: return
        if (playing) return
        playing = true
        play.visibility = View.GONE
        prepareVideoCallbacks()
        val mc = MediaController(video.context)
        mc.setAnchorView(video)
        controller = mc
        video.setMediaController(mc)
        video.visibility = View.VISIBLE
        video.setVideoURI(current.uri)
        video.start()
    }

    private fun prepareVideoCallbacks() {
        video.setOnCompletionListener { reset() }
        video.setOnErrorListener { _, _, _ ->
            Toast.makeText(video.context, R.string.video_error, Toast.LENGTH_SHORT).show()
            reset()
            true
        }
        video.setOnInfoListener { _, what, _ ->
            if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START && playing) {
                image.visibility = View.INVISIBLE
            }
            true
        }
        // cadangan kalau penanda "mulai tampil" tidak dikirim oleh perangkat
        image.postDelayed({
            if (playing) image.visibility = View.INVISIBLE
        }, 700)
    }
}

class PageAdapter(
    private val items: List<MediaItem>,
    private val onTap: () -> Unit,
    private val onLongPress: (PageHolder) -> Unit
) : RecyclerView.Adapter<PageHolder>() {

    private val bound = LinkedHashSet<PageHolder>()

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_page, parent, false)
        return PageHolder(view)
    }

    override fun onBindViewHolder(holder: PageHolder, position: Int) {
        val item = items[position]
        holder.item = item
        holder.reset()
        bound.add(holder)

        Glide.with(holder.image)
            .load(item.uri)
            .fitCenter()
            .into(holder.image)

        holder.itemView.setOnClickListener { onTap() }
        holder.itemView.setOnLongClickListener {
            if (!item.isVideo) {
                onLongPress(holder)
                true
            } else {
                false
            }
        }
        holder.play.setOnClickListener { holder.startVideo() }
    }

    override fun onViewRecycled(holder: PageHolder) {
        holder.reset()
        holder.item = null
        bound.remove(holder)
    }

    override fun onViewDetachedFromWindow(holder: PageHolder) {
        holder.reset()
    }

    fun stopAll() {
        bound.toList().forEach { it.reset() }
    }
}
