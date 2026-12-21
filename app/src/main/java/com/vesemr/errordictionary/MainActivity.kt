package com.vesemr.errordictionary

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.vesemr.errordictionary.audio.AudioSource
import com.vesemr.errordictionary.audio.ErrorAudioPlayer
import com.vesemr.errordictionary.audio.PlaybackState
import com.vesemr.errordictionary.data.local.SearchHistoryEntity
import com.vesemr.errordictionary.data.migration.LegacyDataMigrator
import com.vesemr.errordictionary.ui.ErrorUiState
import com.vesemr.errordictionary.ui.ErrorViewModel
import com.vesemr.errordictionary.ui.NavTab
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val viewModel: ErrorViewModel by lazy {
        ViewModelProvider(this)[ErrorViewModel::class.java]
    }

    private lateinit var adapter: ErrorAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var etSearch: EditText
    private lateinit var btnClearSearch: ImageButton
    private lateinit var btnThemeToggle: MaterialButton
    private lateinit var recentSearchContainer: LinearLayout
    private lateinit var chipGroupRecentSearches: ChipGroup
    private lateinit var categoryScrollView: View
    private lateinit var chipGroupCategories: ChipGroup
    private lateinit var tvResultCount: TextView
    private lateinit var btnClearHistory: TextView
    private lateinit var emptyStateContainer: LinearLayout
    private lateinit var tvEmptyTitle: TextView
    private lateinit var tvEmptySubtitle: TextView
    private lateinit var bottomNavigation: BottomNavigationView

    private var activeSheetDialog: BottomSheetDialog? = null
    private var activeSpeakButton: MaterialButton? = null
    private var textToSpeech: TextToSpeech? = null
    @Volatile
    private var isTtsReady = false
    private var isProgrammaticSearchUpdate = false

    override fun onCreate(savedInstanceState: Bundle?) {
        applySavedThemeMode()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()
        setupInsets()
        setupThemeToggle()
        setupRecyclerView()
        setupSearchInput()
        setupCategoryChips()
        setupBottomNavigation()
        initTextToSpeech()
        observeUiState()
    }

    private fun bindViews() {
        recyclerView = findViewById(R.id.recyclerViewErrors)
        etSearch = findViewById(R.id.etSearch)
        btnClearSearch = findViewById(R.id.btnClearSearch)
        btnThemeToggle = findViewById(R.id.btnThemeToggle)
        recentSearchContainer = findViewById(R.id.recentSearchContainer)
        chipGroupRecentSearches = findViewById(R.id.chipGroupRecentSearches)
        categoryScrollView = findViewById(R.id.categoryScrollView)
        chipGroupCategories = findViewById(R.id.chipGroupCategories)
        tvResultCount = findViewById(R.id.tvResultCount)
        btnClearHistory = findViewById(R.id.btnClearHistory)
        emptyStateContainer = findViewById(R.id.emptyStateContainer)
        tvEmptyTitle = findViewById(R.id.tvEmptyTitle)
        tvEmptySubtitle = findViewById(R.id.tvEmptySubtitle)
        bottomNavigation = findViewById(R.id.bottomNavigation)

        findViewById<TextView>(R.id.btnClearSearchHistory).setOnClickListener {
            viewModel.clearAllSearchHistory()
        }

        btnClearHistory.setOnClickListener {
            viewModel.clearRecentlyViewed()
            Toast.makeText(this, R.string.toast_history_cleared, Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupInsets() {
        val header = findViewById<View>(R.id.headerContainer)
        val initialTop = header.paddingTop
        val initialBottom = bottomNavigation.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { _, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            header.setPadding(
                header.paddingLeft,
                initialTop + sysBars.top,
                header.paddingRight,
                header.paddingBottom
            )
            bottomNavigation.setPadding(
                bottomNavigation.paddingLeft,
                bottomNavigation.paddingTop,
                bottomNavigation.paddingRight,
                initialBottom + sysBars.bottom
            )
            insets
        }
    }

    private fun applySavedThemeMode() {
        val prefs = getSharedPreferences(LegacyDataMigrator.PREF_NAME, Context.MODE_PRIVATE)
        val savedMode = prefs.getInt(KEY_NIGHT_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        AppCompatDelegate.setDefaultNightMode(savedMode)
    }

    private fun isNightModeActive(): Boolean {
        val currentNightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return currentNightMode == Configuration.UI_MODE_NIGHT_YES
    }

    private fun setupThemeToggle() {
        updateThemeToggleIcon()
        btnThemeToggle.setOnClickListener {
            val nextMode = if (isNightModeActive()) {
                AppCompatDelegate.MODE_NIGHT_NO
            } else {
                AppCompatDelegate.MODE_NIGHT_YES
            }
            getSharedPreferences(LegacyDataMigrator.PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_NIGHT_MODE, nextMode)
                .apply()
            AppCompatDelegate.setDefaultNightMode(nextMode)
        }
    }

    private fun updateThemeToggleIcon() {
        if (isNightModeActive()) {
            btnThemeToggle.setIconResource(R.drawable.ic_light_mode)
        } else {
            btnThemeToggle.setIconResource(R.drawable.ic_dark_mode)
        }
    }

    private fun setupRecyclerView() {
        adapter = ErrorAdapter(
            onItemClick = { item ->
                viewModel.onErrorOpened(item.code)
                showErrorDetailBottomSheet(item)
            },
            onFavoriteClick = { item ->
                viewModel.toggleFavorite(item.code) { isFav ->
                    val msgRes = if (isFav) R.string.toast_fav_added else R.string.toast_fav_removed
                    Toast.makeText(this, msgRes, Toast.LENGTH_SHORT).show()
                }
            }
        )
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter
    }

    private fun setupSearchInput() {
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val query = s?.toString().orEmpty()
                btnClearSearch.visibility = if (query.isNotEmpty()) View.VISIBLE else View.GONE
                if (!isProgrammaticSearchUpdate) {
                    viewModel.onSearchQueryChanged(query)
                }
            }
        })

        etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                viewModel.commitSearchQuery()
                hideKeyboard()
                true
            } else {
                false
            }
        }

        btnClearSearch.setOnClickListener {
            etSearch.setText("")
            viewModel.onSearchQueryChanged("")
        }
    }

    private fun setupCategoryChips() {
        val chipCategoryMap = mapOf(
            R.id.chipAll to "ALL",
            R.id.chipRuntime to "Runtime",
            R.id.chipWeb to "Web / HTTP",
            R.id.chipDb to "Database / SQL",
            R.id.chipNetwork to "Network",
            R.id.chipSyntax to "Syntax & Build",
            R.id.chipAndroidGit to "Android & Git",
            R.id.chipOsDocker to "OS & Docker"
        )

        chipGroupCategories.setOnCheckedStateChangeListener { _, checkedIds ->
            val selectedId = checkedIds.firstOrNull() ?: R.id.chipAll
            val category = chipCategoryMap[selectedId] ?: "ALL"
            viewModel.selectCategory(category)
        }
    }

    private fun setupBottomNavigation() {
        bottomNavigation.setOnItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.nav_dictionary -> {
                    viewModel.selectTab(NavTab.DICTIONARY)
                    true
                }
                R.id.nav_favorites -> {
                    viewModel.selectTab(NavTab.FAVORITES)
                    true
                }
                R.id.nav_history -> {
                    viewModel.selectTab(NavTab.HISTORY)
                    true
                }
                else -> false
            }
        }
    }

    private fun observeUiState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    renderUiState(state)
                }
            }
        }
    }

    private fun renderUiState(state: ErrorUiState) {
        // Restore search text across configuration changes without triggering loop
        if (etSearch.text?.toString().orEmpty() != state.searchQuery) {
            isProgrammaticSearchUpdate = true
            etSearch.setText(state.searchQuery)
            etSearch.setSelection(state.searchQuery.length)
            isProgrammaticSearchUpdate = false
        }

        // Sync bottom navigation selection
        val targetNavId = when (state.activeTab) {
            NavTab.DICTIONARY -> R.id.nav_dictionary
            NavTab.FAVORITES -> R.id.nav_favorites
            NavTab.HISTORY -> R.id.nav_history
        }
        if (bottomNavigation.selectedItemId != targetNavId) {
            bottomNavigation.selectedItemId = targetNavId
        }

        // Category chips only visible in main Dictionary tab
        categoryScrollView.visibility =
            if (state.activeTab == NavTab.DICTIONARY) View.VISIBLE else View.GONE

        // Recent search chips visible when query is empty and history exists
        val showRecentSearches = state.searchQuery.isBlank() && state.recentSearches.isNotEmpty()
        recentSearchContainer.visibility = if (showRecentSearches) View.VISIBLE else View.GONE
        if (showRecentSearches) {
            renderRecentSearchChips(state.recentSearches)
        }

        // History clear button visible only in History tab when items exist
        btnClearHistory.visibility =
            if (state.activeTab == NavTab.HISTORY && state.items.isNotEmpty()) View.VISIBLE else View.GONE

        // Update RecyclerView via DiffUtil ListAdapter
        adapter.submitList(state.items)
        tvResultCount.text = getString(R.string.result_count_format, state.items.size)

        // Empty states
        if (!state.isLoading && state.items.isEmpty()) {
            recyclerView.visibility = View.GONE
            emptyStateContainer.visibility = View.VISIBLE
            when {
                state.searchQuery.isNotBlank() -> {
                    tvEmptyTitle.setText(R.string.empty_search_title)
                    tvEmptySubtitle.setText(R.string.empty_search_subtitle)
                }
                state.activeTab == NavTab.FAVORITES -> {
                    tvEmptyTitle.setText(R.string.empty_favorites_title)
                    tvEmptySubtitle.setText(R.string.empty_favorites_subtitle)
                }
                state.activeTab == NavTab.HISTORY -> {
                    tvEmptyTitle.setText(R.string.empty_history_title)
                    tvEmptySubtitle.setText(R.string.empty_history_subtitle)
                }
                else -> {
                    tvEmptyTitle.setText(R.string.empty_search_title)
                    tvEmptySubtitle.setText(R.string.empty_search_subtitle)
                }
            }
        } else {
            emptyStateContainer.visibility = View.GONE
            recyclerView.visibility = View.VISIBLE
        }
    }

    private fun renderRecentSearchChips(history: List<SearchHistoryEntity>) {
        chipGroupRecentSearches.removeAllViews()
        for (entry in history) {
            val chip = Chip(this).apply {
                text = entry.query
                isCloseIconVisible = true
                setChipIconResource(R.drawable.ic_history)
                setOnClickListener {
                    viewModel.onSearchQueryChanged(entry.query)
                }
                setOnCloseIconClickListener {
                    viewModel.deleteSearchHistoryItem(entry.query)
                }
            }
            chipGroupRecentSearches.addView(chip)
        }
    }

    private fun showErrorDetailBottomSheet(item: ErrorItem) {
        activeSheetDialog?.dismiss()

        val dialog = BottomSheetDialog(this)
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_error_detail, null)
        dialog.setContentView(view)

        val tvCode = view.findViewById<TextView>(R.id.tvDetailCode)
        val tvCategory = view.findViewById<TextView>(R.id.tvDetailCategory)
        val tvEnDef = view.findViewById<TextView>(R.id.tvDetailEnDefinition)
        val btnSpeakEn = view.findViewById<MaterialButton>(R.id.btnSpeakEn)
        val tvTrCause = view.findViewById<TextView>(R.id.tvDetailTrCause)
        val tvTrSolution = view.findViewById<TextView>(R.id.tvDetailTrSolution)
        val codeContainer = view.findViewById<View>(R.id.codeExampleContainer)
        val tvSnippet = view.findViewById<TextView>(R.id.tvDetailCodeSnippet)
        val btnCopySnippet = view.findViewById<TextView>(R.id.btnCopySnippet)
        val btnToggleFav = view.findViewById<MaterialButton>(R.id.btnToggleFavorite)
        val btnCopy = view.findViewById<MaterialButton>(R.id.btnCopyCode)
        val btnShare = view.findViewById<MaterialButton>(R.id.btnShareError)

        tvCode.text = item.code
        tvCategory.text = item.category
        tvEnDef.text = item.enDefinition
        tvTrCause.text = item.trRootCause
        tvTrSolution.text = item.trSolution

        if (item.codeExample.isBlank()) {
            codeContainer.visibility = View.GONE
        } else {
            codeContainer.visibility = View.VISIBLE
            tvSnippet.text = item.codeExample
        }

        var currentFavState = item.isFavorite
        updateDetailFavoriteButton(btnToggleFav, currentFavState)

        btnSpeakEn.setOnClickListener {
            val enDef = item.enDefinition.trim()
            if (enDef.isBlank()) {
                Toast.makeText(this, R.string.toast_tts_unavailable, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            activeSpeakButton = btnSpeakEn
            speakEnglishText(enDef)
        }

        btnCopySnippet.setOnClickListener {
            copyToClipboard("Code Example", item.codeExample, R.string.toast_code_copied)
        }

        btnToggleFav.setOnClickListener {
            viewModel.toggleFavorite(item.code) { isNowFav ->
                currentFavState = isNowFav
                updateDetailFavoriteButton(btnToggleFav, currentFavState)
                val msgRes = if (isNowFav) R.string.toast_fav_added else R.string.toast_fav_removed
                Toast.makeText(this, msgRes, Toast.LENGTH_SHORT).show()
            }
        }

        btnCopy.setOnClickListener {
            val fullText = buildString {
                append("${item.code} (${item.category})\n\n")
                append("EN: ${item.enDefinition}\n\n")
                append("Kök Neden: ${item.trRootCause}\n\n")
                append("Çözüm:\n${item.trSolution}")
            }
            copyToClipboard("Error Log", fullText, R.string.toast_copied)
        }

        btnShare.setOnClickListener {
            val shareText = buildString {
                append("Hata: ${item.code} (${item.category})\n\n")
                append("EN Definition: ${item.enDefinition}\n\n")
                append("Kök Neden: ${item.trRootCause}\n\n")
                append("Çözüm:\n${item.trSolution}")
                if (item.codeExample.isNotBlank()) {
                    append("\n\nKod Örneği:\n${item.codeExample}")
                }
            }
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, item.code)
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            startActivity(Intent.createChooser(shareIntent, getString(R.string.share_chooser_title)))
        }

        dialog.setOnShowListener {
            val bottomSheet = dialog.findViewById<FrameLayout>(
                com.google.android.material.R.id.design_bottom_sheet
            )
            bottomSheet?.let {
                BottomSheetBehavior.from(it).apply {
                    state = BottomSheetBehavior.STATE_EXPANDED
                    skipCollapsed = true
                }
            }
        }

        val tvBadge = view.findViewById<TextView>(R.id.tvAudioBadge)
        val seekBar = view.findViewById<SeekBar>(R.id.seekAudio)
        val tvTime = view.findViewById<TextView>(R.id.tvAudioTime)
        val btnPlayPause = view.findViewById<MaterialButton>(R.id.btnPlayPause)
        val btnStop = view.findViewById<MaterialButton>(R.id.btnStopAudio)
        val btnSpeed = view.findViewById<MaterialButton>(R.id.btnSpeed)

        var isUserSeeking = false
        var currentDurationMs = 0
        var speedIndex = 1
        val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)

        var audioPlayer: ErrorAudioPlayer? = null
        audioPlayer = ErrorAudioPlayer(this) { state ->
            val player = audioPlayer ?: return@ErrorAudioPlayer
            when (state) {
                PlaybackState.Idle -> {
                    btnPlayPause.text = "Dinle"
                    btnPlayPause.setIconResource(android.R.drawable.ic_media_play)
                    btnStop.isEnabled = false
                    if (!isUserSeeking && player.hasRecording(item.code)) {
                        seekBar.progress = 0
                        tvTime.text = "0:00 / ${formatTime(currentDurationMs)}"
                    }
                }
                is PlaybackState.Loading -> {
                    btnPlayPause.text = "Yükleniyor..."
                    btnStop.isEnabled = true
                    tvBadge.text = state.source.label
                }
                is PlaybackState.Playing -> {
                    tvBadge.text = state.source.label
                    btnStop.isEnabled = true
                    if (state.source == AudioSource.RECORDING) {
                        currentDurationMs = state.durationMs
                        btnPlayPause.text = "Duraklat"
                        btnPlayPause.setIconResource(android.R.drawable.ic_media_pause)
                        if (!isUserSeeking && state.durationMs > 0) {
                            seekBar.max = state.durationMs
                            seekBar.progress = state.positionMs
                        }
                        tvTime.text = "${formatTime(state.positionMs)} / ${formatTime(state.durationMs)}"
                    } else {
                        btnPlayPause.text = "Durdur"
                        btnPlayPause.setIconResource(android.R.drawable.ic_media_pause)
                    }
                }
                is PlaybackState.Paused -> {
                    currentDurationMs = state.durationMs
                    btnPlayPause.text = "Devam Et"
                    btnPlayPause.setIconResource(android.R.drawable.ic_media_play)
                    btnStop.isEnabled = true
                    tvTime.text = "${formatTime(state.positionMs)} / ${formatTime(state.durationMs)}"
                }
                is PlaybackState.Error -> {
                    btnPlayPause.text = "Dinle"
                    btnPlayPause.setIconResource(android.R.drawable.ic_media_play)
                    btnStop.isEnabled = false
                    Toast.makeText(this, state.message, Toast.LENGTH_SHORT).show()
                }
            }
        }

        val hasCustomRecording = audioPlayer.hasRecording(item.code)
        tvBadge.text = if (hasCustomRecording) AudioSource.RECORDING.label else AudioSource.TTS.label

        seekBar.visibility = if (hasCustomRecording) View.VISIBLE else View.GONE
        tvTime.visibility = if (hasCustomRecording) View.VISIBLE else View.GONE

        btnPlayPause.setOnClickListener {
            val enDef = item.enDefinition.trim()
            if (!audioPlayer.hasRecording(item.code) && enDef.isBlank()) {
                Toast.makeText(this, R.string.toast_tts_unavailable, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            audioPlayer.playOrToggle(item.code, enDef, Locale.US)
        }

        btnStop.setOnClickListener { audioPlayer.stop() }

        btnSpeed.setOnClickListener {
            speedIndex = (speedIndex + 1) % speeds.size
            val nextSpeed = speeds[speedIndex]
            btnSpeed.text = "${nextSpeed}x"
            audioPlayer.setSpeed(nextSpeed)
        }

        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser && hasCustomRecording) {
                    tvTime.text = "${formatTime(progress)} / ${formatTime(currentDurationMs)}"
                }
            }
            override fun onStartTrackingTouch(bar: SeekBar?) {
                isUserSeeking = true
            }
            override fun onStopTrackingTouch(bar: SeekBar?) {
                isUserSeeking = false
                if (hasCustomRecording) {
                    bar?.let { audioPlayer.seekTo(it.progress) }
                }
            }
        })

        dialog.setOnDismissListener {
            stopTts()
            audioPlayer.release()
            activeSpeakButton = null
        }

        activeSheetDialog = dialog
        dialog.show()
    }

    private fun updateDetailFavoriteButton(button: MaterialButton, isFavorite: Boolean) {
        if (isFavorite) {
            button.setText(R.string.btn_favorite_active)
            button.setIconResource(R.drawable.ic_star_filled)
        } else {
            button.setText(R.string.btn_favorite_add)
            button.setIconResource(R.drawable.ic_star_outline)
        }
    }

    private fun copyToClipboard(label: String, text: String, toastResId: Int) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(this, toastResId, Toast.LENGTH_SHORT).show()
    }

    private fun formatTime(ms: Int): String {
        val totalSeconds = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(Locale.ROOT, totalSeconds / 60, totalSeconds % 60)
    }

    private fun initTextToSpeech() {
        textToSpeech = TextToSpeech(applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = textToSpeech?.setLanguage(Locale.US)
                isTtsReady = (result != TextToSpeech.LANG_MISSING_DATA &&
                        result != TextToSpeech.LANG_NOT_SUPPORTED)

                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        runOnUiThread { activeSpeakButton?.setText(R.string.btn_speaking) }
                    }

                    override fun onDone(utteranceId: String?) {
                        runOnUiThread { activeSpeakButton?.setText(R.string.btn_speak_en) }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        runOnUiThread { activeSpeakButton?.setText(R.string.btn_speak_en) }
                    }
                })
            }
        }
    }

    private fun speakEnglishText(text: String) {
        if (!isTtsReady || textToSpeech == null) {
            Toast.makeText(this, R.string.toast_tts_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        textToSpeech?.stop()
        textToSpeech?.setLanguage(Locale.US)
        textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, TTS_UTTERANCE_ID)
    }

    private fun stopTts() {
        try {
            textToSpeech?.stop()
        } catch (_: Exception) {
        }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(etSearch.windowToken, 0)
    }

    override fun onDestroy() {
        activeSheetDialog?.dismiss()
        try {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    companion object {
        private const val KEY_NIGHT_MODE = "app_night_mode"
        private const val TTS_UTTERANCE_ID = "ERROR_TTS_ID"
    }
}
