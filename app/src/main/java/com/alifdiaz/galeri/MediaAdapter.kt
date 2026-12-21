package com.alifdiaz.galeri

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide

class MediaAdapter(
    private val thumbPx: Int,
    private val isSelected: (MediaItem) -> Boolean,
    private val showSelection: () -> Boolean,
    private val onClick: (MediaItem, Int) -> Unit
) : RecyclerView.Adapter<MediaAdapter.VH>() {

    companion object {
        /** Payload: hanya perbarui badge/centang, tanpa memuat ulang gambar. */
        const val PAYLOAD_STATE = "state"

        fun formatDuration(ms: Long): String {
            val totalSec = ms / 1000
            val h = totalSec / 3600
            val m = (totalSec % 3600) / 60
            val s = totalSec % 60
            return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
            else String.format("%d:%02d", m, s)
        }
    }

    var items: List<MediaItem> = emptyList()
        private set

    fun submit(list: List<MediaItem>) {
        items = list
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_media, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bindFull(items[position])
    }

    override fun onBindViewHolder(holder: VH, position: Int, payloads: MutableList<Any>) {
        if (payloads.isEmpty()) {
            super.onBindViewHolder(holder, position, payloads)
        } else {
            holder.bindState(items[position])
        }
    }

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        private val thumb: ImageView = view.findViewById(R.id.thumb)
        private val dim: View = view.findViewById(R.id.dim)
        private val badgeLive: TextView = view.findViewById(R.id.badge_live)
        private val badgeDuration: TextView = view.findViewById(R.id.badge_duration)
        private val check: TextView = view.findViewById(R.id.check)

        init {
            view.setOnClickListener {
                val pos = bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION && pos < items.size) {
                    onClick(items[pos], pos)
                }
            }
        }

        fun bindFull(item: MediaItem) {
            Glide.with(thumb)
                .asBitmap()
                .load(item.uri)
                .override(thumbPx)
                .centerCrop()
                .into(thumb)
            bindState(item)
        }

        fun bindState(item: MediaItem) {
            val live = !item.isVideo && Session.live[item.id] == true
            badgeLive.visibility = if (live) View.VISIBLE else View.GONE

            if (item.isVideo && item.durationMs > 0) {
                badgeDuration.text = formatDuration(item.durationMs)
                badgeDuration.visibility = View.VISIBLE
            } else {
                badgeDuration.visibility = View.GONE
            }

            if (showSelection()) {
                val sel = isSelected(item)
                check.visibility = View.VISIBLE
                check.setBackgroundResource(if (sel) R.drawable.bg_check_on else R.drawable.bg_check_off)
                check.text = if (sel) "✓" else ""
                dim.visibility = if (sel) View.VISIBLE else View.GONE
            } else {
                check.visibility = View.GONE
                dim.visibility = View.GONE
            }
        }
    }
}
