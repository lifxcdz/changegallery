package com.alifdiaz.galeri

import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class MainActivity : AppCompatActivity() {

    companion object {
        private const val STATE_ASKED = "state_asked"
    }

    private enum class Filter { ALL, LIVE, VIDEO }

    private lateinit var recycler: RecyclerView
    private lateinit var adapter: MediaAdapter
    private lateinit var emptyView: TextView
    private lateinit var permissionView: View
    private lateinit var titleView: TextView
    private lateinit var cancelButton: TextView
    private lateinit var doneButton: TextView
    private lateinit var tabAll: TextView
    private lateinit var tabLive: TextView
    private lateinit var tabVideo: TextView

    private val main = Handler(Looper.getMainLooper())
    private val loader = Executors.newSingleThreadExecutor()
    private val scanner = Executors.newSingleThreadExecutor()
    private val loadGen = AtomicInteger(0)
    private val scanGen = AtomicInteger(0)

    @Volatile
    private var destroyed = false
    private var scanning = false
    private var loadedOnce = false

    private var allItems: List<MediaItem> = emptyList()
    private var filter = Filter.ALL
    private var askedOnce = false
    private var deniedOnce = false

    private var pickMode = false
    private var allowMultiple = false
    private var allowImages = true
    private var allowVideos = true
    private val selected = LinkedHashSet<Uri>()

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (hasAccess()) {
                deniedOnce = false
                refresh()
            } else {
                deniedOnce = true
                updateState()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        askedOnce = savedInstanceState?.getBoolean(STATE_ASKED, false) ?: false

        parsePickIntent()
        bindViews()
        setupList()
        setupTabs()
        setupPickUi()

        val ctx = applicationContext
        loader.execute { MotionPhoto.clearOldCache(ctx) }

        styleTabs()
        updateState()
    }

    override fun onResume() {
        super.onResume()
        if (hasAccess()) {
            refresh()
        } else {
            updateState()
            if (!askedOnce) {
                askedOnce = true
                permissionLauncher.launch(requiredPermissions())
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_ASKED, askedOnce)
    }

    override fun onDestroy() {
        destroyed = true
        loader.shutdownNow()
        scanner.shutdownNow()
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    // ---------------------------------------------------------------- setup

    private fun parsePickIntent() {
        val action = intent.action
        pickMode = action == Intent.ACTION_GET_CONTENT ||
            action == Intent.ACTION_PICK ||
            action == Intent.ACTION_OPEN_DOCUMENT
        if (!pickMode) return

        allowMultiple = intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)

        val types = ArrayList<String>()
        intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)?.let { types.addAll(it) }
        val explicit = intent.type
        if (types.isEmpty() && explicit != null) types.add(explicit)
        if (types.isEmpty()) {
            val dataStr = intent.data?.toString() ?: ""
            if (dataStr.contains("/images/")) types.add("image/*")
            else if (dataStr.contains("/video/")) types.add("video/*")
        }

        if (types.isNotEmpty()) {
            val wild = types.any { it == "*/*" || it == "*" }
            allowImages = wild || types.any { it.startsWith("image/") || it.endsWith("/image") }
            allowVideos = wild || types.any { it.startsWith("video/") || it.endsWith("/video") }
            if (!allowImages && !allowVideos) {
                allowImages = true
                allowVideos = true
            }
        }
    }

    private fun bindViews() {
        recycler = findViewById(R.id.recycler)
        emptyView = findViewById(R.id.empty_view)
        permissionView = findViewById(R.id.permission_view)
        titleView = findViewById(R.id.main_title)
        cancelButton = findViewById(R.id.btn_cancel)
        doneButton = findViewById(R.id.btn_done)
        tabAll = findViewById(R.id.tab_all)
        tabLive = findViewById(R.id.tab_live)
        tabVideo = findViewById(R.id.tab_video)

        findViewById<View>(R.id.btn_permission).setOnClickListener {
            val blocked = deniedOnce &&
                requiredPermissions().none { shouldShowRequestPermissionRationale(it) }
            if (blocked) {
                openAppSettings()
            } else {
                askedOnce = true
                permissionLauncher.launch(requiredPermissions())
            }
        }
    }

    private fun setupList() {
        val dm = resources.displayMetrics
        val span = (dm.widthPixels / dm.density / 110f).toInt().coerceAtLeast(3)
        adapter = MediaAdapter(
            thumbPx = dm.widthPixels / span,
            isSelected = { selected.contains(it.uri) },
            showSelection = { pickMode && allowMultiple },
            onClick = { item, position -> onItemClick(item, position) }
        )
        recycler.layoutManager = GridLayoutManager(this, span)
        recycler.adapter = adapter
        recycler.itemAnimator = null
    }

    private fun setupTabs() {
        tabAll.setOnClickListener { setFilter(Filter.ALL) }
        tabLive.setOnClickListener { setFilter(Filter.LIVE) }
        tabVideo.setOnClickListener { setFilter(Filter.VIDEO) }
    }

    private fun setupPickUi() {
        titleView.setText(
            when {
                !pickMode -> R.string.title_gallery
                allowImages && allowVideos -> R.string.title_pick_media
                allowVideos -> R.string.title_pick_video
                else -> R.string.title_pick_photo
            }
        )
        cancelButton.visibility = if (pickMode) View.VISIBLE else View.GONE
        cancelButton.setOnClickListener {
            setResult(RESULT_CANCELED)
            finish()
        }
        tabLive.visibility = if (allowImages) View.VISIBLE else View.GONE
        tabVideo.visibility = if (allowVideos) View.VISIBLE else View.GONE
        doneButton.setOnClickListener { finishPick(selected.toList()) }
    }

    // ------------------------------------------------------------ permission

    private fun requiredPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO
        )
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    private fun hasAccess(): Boolean = requiredPermissions().any {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

    private fun openAppSettings() {
        val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        startActivity(i)
    }

    // ----------------------------------------------------------------- data

    private fun refresh() {
        val gen = loadGen.incrementAndGet()
        val ctx = applicationContext
        val images = allowImages
        val videos = allowVideos
        loader.execute {
            val list = MediaRepository.load(ctx, images, videos)
            main.post {
                if (destroyed || gen != loadGen.get()) return@post
                allItems = list
                loadedOnce = true
                applyFilter()
                startLiveScan(list)
            }
        }
    }

    private fun applyFilter() {
        val list = when (filter) {
            Filter.ALL -> allItems
            Filter.LIVE -> allItems.filter { !it.isVideo && Session.live[it.id] == true }
            Filter.VIDEO -> allItems.filter { it.isVideo }
        }
        adapter.submit(list)
        updateState()
    }

    private fun setFilter(f: Filter) {
        if (filter == f) return
        filter = f
        styleTabs()
        applyFilter()
        recycler.scrollToPosition(0)
    }

    /** Pindai di latar belakang foto mana saja yang berupa Foto Live. */
    private fun startLiveScan(list: List<MediaItem>) {
        val gen = scanGen.incrementAndGet()
        val pending = list.filter {
            !it.isVideo && MotionPhoto.supportsMime(it.mime) && !Session.live.containsKey(it.id)
        }
        if (pending.isEmpty()) {
            scanning = false
            onScanProgress(gen, true)
            return
        }
        scanning = true
        val ctx = applicationContext
        scanner.execute {
            var count = 0
            for (item in pending) {
                if (destroyed || scanGen.get() != gen) return@execute
                Session.live[item.id] = MotionPhoto.looksLive(ctx, item.uri)
                count++
                if (count % 80 == 0) main.post { onScanProgress(gen, false) }
            }
            main.post { onScanProgress(gen, true) }
        }
    }

    private fun onScanProgress(gen: Int, finished: Boolean) {
        if (destroyed || gen != scanGen.get()) return
        if (finished) scanning = false
        adapter.notifyItemRangeChanged(0, adapter.itemCount, MediaAdapter.PAYLOAD_STATE)
        if (filter == Filter.LIVE) applyFilter() else updateState()
    }

    // ------------------------------------------------------------------- UI

    private fun styleTabs() {
        val tabs = listOf(tabAll to Filter.ALL, tabLive to Filter.LIVE, tabVideo to Filter.VIDEO)
        for ((view, f) in tabs) {
            val isSel = f == filter
            view.setBackgroundResource(if (isSel) R.drawable.bg_segment_selected else 0)
            view.setTypeface(null, if (isSel) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        }
    }

    private fun updateState() {
        val access = hasAccess()
        permissionView.visibility = if (access) View.GONE else View.VISIBLE
        recycler.visibility = if (access) View.VISIBLE else View.GONE

        val showEmpty = access && loadedOnce && adapter.itemCount == 0
        emptyView.visibility = if (showEmpty) View.VISIBLE else View.GONE
        emptyView.setText(
            when {
                filter == Filter.LIVE && scanning -> R.string.scanning_live
                filter == Filter.LIVE -> R.string.empty_live
                filter == Filter.VIDEO -> R.string.empty_video
                else -> R.string.empty_all
            }
        )
        updateDone()
    }

    private fun updateDone() {
        val show = pickMode && allowMultiple && selected.isNotEmpty()
        doneButton.visibility = if (show) View.VISIBLE else View.GONE
        if (show) doneButton.text = getString(R.string.done_format, selected.size)
    }

    // ---------------------------------------------------------------- click

    private fun onItemClick(item: MediaItem, position: Int) {
        if (pickMode) {
            if (allowMultiple) {
                if (!selected.remove(item.uri)) selected.add(item.uri)
                adapter.notifyItemChanged(position, MediaAdapter.PAYLOAD_STATE)
                updateDone()
            } else {
                finishPick(listOf(item.uri))
            }
        } else {
            Session.items = adapter.items
            startActivity(
                Intent(this, ViewerActivity::class.java)
                    .putExtra(ViewerActivity.EXTRA_INDEX, position)
            )
        }
    }

    private fun finishPick(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val clip = ClipData.newUri(contentResolver, "media", uris[0])
        for (i in 1 until uris.size) clip.addItem(ClipData.Item(uris[i]))
        val result = Intent()
        result.clipData = clip
        result.data = uris[0]
        result.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        setResult(RESULT_OK, result)
        finish()
    }
}
