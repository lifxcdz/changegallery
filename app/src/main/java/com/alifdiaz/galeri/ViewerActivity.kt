package com.alifdiaz.galeri

import android.content.Intent
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.MarginPageTransformer
import androidx.viewpager2.widget.ViewPager2
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class ViewerActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_INDEX = "index"
        private const val STATE_INDEX = "state_index"
    }

    private val io = Executors.newSingleThreadExecutor()
    private val dateFormat = SimpleDateFormat("d MMM yyyy · HH:mm", Locale.forLanguageTag("id-ID"))

    private lateinit var pager: ViewPager2
    private lateinit var topBar: View
    private lateinit var titleView: TextView
    private lateinit var livePill: TextView
    private var adapter: PageAdapter? = null
    private var items: List<MediaItem> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        items = resolveItems()
        if (items.isEmpty()) {
            finish()
            return
        }
        setContentView(R.layout.activity_viewer)

        pager = findViewById(R.id.pager)
        topBar = findViewById(R.id.top_bar)
        titleView = findViewById(R.id.viewer_title)
        livePill = findViewById(R.id.live_pill)

        findViewById<View>(R.id.btn_back).setOnClickListener { finish() }
        livePill.setOnClickListener { currentHolder()?.let { playLive(it) } }

        val pageAdapter = PageAdapter(
            items,
            onTap = { toggleBar() },
            onLongPress = { holder ->
                holder.itemView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                playLive(holder)
            }
        )
        adapter = pageAdapter
        pager.adapter = pageAdapter
        pager.offscreenPageLimit = 1
        pager.setPageTransformer(
            MarginPageTransformer((16 * resources.displayMetrics.density).toInt())
        )

        val requested = savedInstanceState?.getInt(STATE_INDEX) ?: intent.getIntExtra(EXTRA_INDEX, 0)
        val start = requested.coerceIn(0, items.size - 1)
        pager.setCurrentItem(start, false)
        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                pageAdapter.stopAll()
                updateHeader(position)
            }
        })
        updateHeader(start)
    }

    /** Daftar item: satu file dari app lain (ACTION_VIEW) atau daftar dari galeri. */
    private fun resolveItems(): List<MediaItem> {
        val data = intent.data
        if (intent.action == Intent.ACTION_VIEW && data != null) {
            val mime = intent.type ?: contentResolver.getType(data) ?: "image/*"
            return listOf(
                MediaItem(
                    id = -(data.toString().hashCode().toLong()) - 1L,
                    uri = data,
                    isVideo = mime.startsWith("video/"),
                    mime = mime,
                    dateMillis = 0L,
                    durationMs = 0L,
                    size = 0L
                )
            )
        }
        return Session.items
    }

    private fun updateHeader(position: Int) {
        if (position < 0 || position >= items.size) return
        val item = items[position]
        titleView.text = if (item.dateMillis > 0) dateFormat.format(Date(item.dateMillis)) else ""
        refreshPill(position)

        if (!item.isVideo && Session.live[item.id] == null && MotionPhoto.supportsMime(item.mime)) {
            val ctx = applicationContext
            io.execute {
                val result = MotionPhoto.looksLive(ctx, item.uri)
                Session.live[item.id] = result
                runOnUiThread {
                    if (!isDestroyed && pager.currentItem == position) refreshPill(position)
                }
            }
        }
    }

    private fun refreshPill(position: Int) {
        if (position < 0 || position >= items.size) return
        val item = items[position]
        val live = !item.isVideo && Session.live[item.id] == true
        livePill.visibility = if (live) View.VISIBLE else View.INVISIBLE
    }

    private fun currentHolder(): PageHolder? {
        val rv = pager.getChildAt(0) as? RecyclerView ?: return null
        return rv.findViewHolderForAdapterPosition(pager.currentItem) as? PageHolder
    }

    private fun playLive(holder: PageHolder) {
        val item = holder.item ?: return
        if (item.isVideo || holder.loadingLive || holder.playing) return
        if (Session.live[item.id] != true) return

        holder.loadingLive = true
        val ctx = applicationContext
        io.execute {
            val file = MotionPhoto.extractVideo(ctx, item.uri, "${item.id}_${item.size}")
            runOnUiThread {
                holder.loadingLive = false
                if (isDestroyed) return@runOnUiThread
                val stillHere = holder.item?.uri == item.uri &&
                    holder.bindingAdapterPosition == pager.currentItem
                if (!stillHere) return@runOnUiThread
                if (file == null) {
                    Toast.makeText(this, R.string.live_not_found, Toast.LENGTH_SHORT).show()
                } else {
                    holder.startLive(file)
                }
            }
        }
    }

    private fun toggleBar() {
        topBar.visibility = if (topBar.visibility == View.VISIBLE) View.GONE else View.VISIBLE
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::pager.isInitialized) outState.putInt(STATE_INDEX, pager.currentItem)
    }

    override fun onStop() {
        adapter?.stopAll()
        super.onStop()
    }

    override fun onDestroy() {
        adapter?.stopAll()
        io.shutdownNow()
        super.onDestroy()
    }
}
