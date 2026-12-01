package com.example.eduprofile

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.util.Locale

class LookupActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var mainRoot: View
    private lateinit var bottomNavContainer: LinearLayout

    private lateinit var btnBack: FrameLayout
    private lateinit var etSearchBox: EditText
    private lateinit var btnVoiceSearch: FrameLayout
    private lateinit var btnCameraSearch: FrameLayout

    // Dictionary tabs
    private lateinit var tabDictAll: LinearLayout
    private lateinit var ivTabDictAll: ImageView
    private lateinit var tvTabDictAll: TextView
    private lateinit var tabDictEn: TextView
    private lateinit var tabDictJp: TextView

    // Filter chips
    private lateinit var chipFilterAll: TextView
    private lateinit var chipFilterNoun: TextView
    private lateinit var chipFilterVerb: TextView
    private lateinit var chipFilterAdj: TextView
    private lateinit var chipFilterIdiom: TextView

    // Recent search chips
    private lateinit var btnClearHistory: TextView
    private lateinit var chipRecent1: TextView
    private lateinit var chipRecent2: TextView
    private lateinit var chipRecent3: TextView
    private lateinit var chipRecent4: TextView
    private lateinit var chipRecent5: TextView
    private lateinit var chipRecent6: TextView

    // Actions & Cards
    private lateinit var btnAddNewWord: TextView
    private lateinit var cardWord1: CardView
    private lateinit var cardWord2: CardView
    private lateinit var cardWord3: CardView
    private lateinit var btnAudioWord1: FrameLayout
    private lateinit var btnAudioWord2: FrameLayout
    private lateinit var btnAudioWord3: FrameLayout
    private lateinit var btnBookmarkWord1: ImageView
    private lateinit var btnBookmarkWord2: ImageView
    private lateinit var btnBookmarkWord3: ImageView

    // Bottom Navigation
    private lateinit var navHome: LinearLayout
    private lateinit var navLookup: LinearLayout
    private lateinit var navNotebook: LinearLayout
    private lateinit var navSRS: LinearLayout
    private lateinit var navStats: LinearLayout
    private lateinit var navAccount: LinearLayout

    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var isWord1Bookmarked = true
    private var isWord2Bookmarked = true
    private var isWord3Bookmarked = true
    private var selectedPosFilter = "ALL"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_lookup)

        setControl()
        setupWindowInsets()
        setEvent()
        selectDictionaryTab(0, showToast = false)

        val initialQuery = intent.getStringExtra("EXTRA_QUERY").orEmpty().trim()
        if (initialQuery.isNotEmpty()) {
            setSearchQuery(initialQuery)
        }

        tts = TextToSpeech(this, this)
    }

    private fun setControl() {
        mainRoot = findViewById(R.id.main)
        bottomNavContainer = findViewById(R.id.bottomNavContainer)

        btnBack = findViewById(R.id.btnBack)
        etSearchBox = findViewById(R.id.etSearchBox)
        btnVoiceSearch = findViewById(R.id.btnVoiceSearch)
        btnCameraSearch = findViewById(R.id.btnCameraSearch)

        tabDictAll = findViewById(R.id.tabDictAll)
        ivTabDictAll = tabDictAll.getChildAt(0) as ImageView
        tvTabDictAll = tabDictAll.getChildAt(1) as TextView
        tabDictEn = findViewById(R.id.tabDictEn)
        tabDictJp = findViewById(R.id.tabDictJp)

        chipFilterAll = findViewById(R.id.chipFilterAll)
        chipFilterNoun = findViewById(R.id.chipFilterNoun)
        chipFilterVerb = findViewById(R.id.chipFilterVerb)
        chipFilterAdj = findViewById(R.id.chipFilterAdj)
        chipFilterIdiom = findViewById(R.id.chipFilterIdiom)

        btnClearHistory = findViewById(R.id.btnClearHistory)
        chipRecent1 = findViewById(R.id.chipRecent1)
        chipRecent2 = findViewById(R.id.chipRecent2)
        chipRecent3 = findViewById(R.id.chipRecent3)
        chipRecent4 = findViewById(R.id.chipRecent4)
        chipRecent5 = findViewById(R.id.chipRecent5)
        chipRecent6 = findViewById(R.id.chipRecent6)

        btnAddNewWord = findViewById(R.id.btnAddNewWord)
        cardWord1 = findViewById(R.id.cardWord1)
        cardWord2 = findViewById(R.id.cardWord2)
        cardWord3 = findViewById(R.id.cardWord3)
        btnAudioWord1 = findViewById(R.id.btnAudioWord1)
        btnAudioWord2 = findViewById(R.id.btnAudioWord2)
        btnAudioWord3 = findViewById(R.id.btnAudioWord3)
        btnBookmarkWord1 = findViewById(R.id.btnBookmarkWord1)
        btnBookmarkWord2 = findViewById(R.id.btnBookmarkWord2)
        btnBookmarkWord3 = findViewById(R.id.btnBookmarkWord3)

        navHome = findViewById(R.id.navHome)
        navLookup = findViewById(R.id.navLookup)
        navNotebook = findViewById(R.id.navNotebook)
        navSRS = findViewById(R.id.navSRS)
        navStats = findViewById(R.id.navStats)
        navAccount = findViewById(R.id.navAccount)
    }

    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(mainRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            val padTop = (8 * resources.displayMetrics.density).toInt()
            val padHoriz = (4 * resources.displayMetrics.density).toInt()
            bottomNavContainer.setPadding(padHoriz, padTop, padHoriz, systemBars.bottom + padTop)
            insets
        }
    }

    private fun setEvent() {
        btnBack.setOnClickListener {
            finish()
        }

        // Dictionary tabs
        tabDictAll.setOnClickListener { selectDictionaryTab(0, showToast = true) }
        tabDictEn.setOnClickListener { selectDictionaryTab(1, showToast = true) }
        tabDictJp.setOnClickListener { selectDictionaryTab(2, showToast = true) }

        // Filter chips
        chipFilterAll.setOnClickListener { selectPosFilter("ALL", chipFilterAll) }
        chipFilterNoun.setOnClickListener { selectPosFilter("NOUN", chipFilterNoun) }
        chipFilterVerb.setOnClickListener { selectPosFilter("VERB", chipFilterVerb) }
        chipFilterAdj.setOnClickListener { selectPosFilter("ADJ", chipFilterAdj) }
        chipFilterIdiom.setOnClickListener { selectPosFilter("IDIOM", chipFilterIdiom) }

        etSearchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                applyFilters(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        etSearchBox.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                performSearch(etSearchBox.text.toString())
                true
            } else false
        }

        btnVoiceSearch.setOnClickListener {
            Toast.makeText(this, "Tìm kiếm bằng giọng nói AI", Toast.LENGTH_SHORT).show()
        }

        btnCameraSearch.setOnClickListener {
            Toast.makeText(this, "Quét văn bản OCR qua Camera", Toast.LENGTH_SHORT).show()
        }

        // Recent search chips click
        val recentChips = listOf(chipRecent1, chipRecent2, chipRecent3, chipRecent4, chipRecent5, chipRecent6)
        recentChips.forEach { chip ->
            chip.setOnClickListener {
                setSearchQuery(chip.text.toString())
            }
        }

        btnClearHistory.setOnClickListener {
            recentChips.forEach { it.visibility = View.GONE }
            Toast.makeText(this, "Đã xóa lịch sử tra cứu gần đây", Toast.LENGTH_SHORT).show()
        }

        btnAddNewWord.setOnClickListener {
            startActivity(Intent(this, AddWordActivity::class.java))
        }

        // Open Word Details
        cardWord1.setOnClickListener { openWordDetail("Serendipity") }
        cardWord2.setOnClickListener { openWordDetail("Resilient") }
        cardWord3.setOnClickListener { openWordDetail("Idempotent") }

        // Audio pronunciation
        btnAudioWord1.setOnClickListener { speakWord("Serendipity") }
        btnAudioWord2.setOnClickListener { speakWord("Resilient") }
        btnAudioWord3.setOnClickListener { speakWord("Idempotent") }

        // Bookmark buttons
        btnBookmarkWord1.setOnClickListener {
            isWord1Bookmarked = !isWord1Bookmarked
            btnBookmarkWord1.setImageResource(if (isWord1Bookmarked) R.drawable.ic_bookmark_gold else R.drawable.ic_bookmark)
            Toast.makeText(this, if (isWord1Bookmarked) "Đã lưu 'Serendipity'" else "Đã bỏ lưu 'Serendipity'", Toast.LENGTH_SHORT).show()
        }

        btnBookmarkWord2.setOnClickListener {
            isWord2Bookmarked = !isWord2Bookmarked
            btnBookmarkWord2.setImageResource(if (isWord2Bookmarked) R.drawable.ic_bookmark_gold else R.drawable.ic_bookmark)
            Toast.makeText(this, if (isWord2Bookmarked) "Đã lưu 'Resilient'" else "Đã bỏ lưu 'Resilient'", Toast.LENGTH_SHORT).show()
        }

        btnBookmarkWord3.setOnClickListener {
            isWord3Bookmarked = !isWord3Bookmarked
            btnBookmarkWord3.setImageResource(if (isWord3Bookmarked) R.drawable.ic_bookmark_gold else R.drawable.ic_bookmark)
            Toast.makeText(this, if (isWord3Bookmarked) "Đã lưu 'Idempotent'" else "Đã bỏ lưu 'Idempotent'", Toast.LENGTH_SHORT).show()
        }

        // Bottom Navigation
        navHome.setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
            finish()
        }

        navLookup.setOnClickListener {
            Toast.makeText(this, "Đang ở màn hình Tra cứu", Toast.LENGTH_SHORT).show()
        }

        navNotebook.setOnClickListener {
            startActivity(Intent(this, NotebookActivity::class.java))
            finish()
        }

        navSRS.setOnClickListener {
            startActivity(Intent(this, FlashcardActivity::class.java))
            finish()
        }

        navStats.setOnClickListener {
            startActivity(Intent(this, StatsActivity::class.java))
            finish()
        }

        navAccount.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
            finish()
        }
    }

    private fun openWordDetail(word: String) {
        val intent = Intent(this, WordDetailActivity::class.java).apply {
            putExtra("EXTRA_WORD", word)
        }
        startActivity(intent)
    }

    private fun selectDictionaryTab(index: Int, showToast: Boolean) {
        val activeColor = Color.WHITE
        val inactiveColor = Color.parseColor("#64748B")

        if (index == 0) {
            tabDictAll.setBackgroundResource(R.drawable.bg_dict_active)
            tvTabDictAll.setTextColor(activeColor)
            ivTabDictAll.setColorFilter(activeColor)
        } else {
            tabDictAll.background = null
            tvTabDictAll.setTextColor(inactiveColor)
            ivTabDictAll.setColorFilter(inactiveColor)
        }

        val tabs = listOf(tabDictEn, tabDictJp)
        tabs.forEachIndexed { idx, tv ->
            if (idx + 1 == index) {
                tv.setBackgroundResource(R.drawable.bg_dict_active)
                tv.setTextColor(activeColor)
            } else {
                tv.background = null
                tv.setTextColor(inactiveColor)
            }
        }

        if (showToast) {
            val msg = when (index) {
                1 -> "Đang lọc từ điển: Anh - Việt"
                2 -> "Đang lọc từ điển: Nhật - Việt"
                else -> "Đang hiển thị: Tất cả từ điển"
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun selectPosFilter(pos: String, activeChip: TextView) {
        selectedPosFilter = pos
        val chips = listOf(chipFilterAll, chipFilterNoun, chipFilterVerb, chipFilterAdj, chipFilterIdiom)
        val inactiveTextColor = Color.parseColor("#64748B")

        chips.forEach { chip ->
            if (chip == activeChip) {
                chip.setBackgroundResource(R.drawable.bg_chip_purple)
                chip.setTextColor(Color.WHITE)
            } else {
                chip.setBackgroundResource(R.drawable.bg_chip_white)
                chip.setTextColor(inactiveTextColor)
            }
        }
        applyFilters(etSearchBox.text?.toString().orEmpty())
    }

    private fun applyFilters(rawQuery: String) {
        val q = rawQuery.trim().lowercase(Locale.getDefault())

        val posWord1 = selectedPosFilter == "ALL" || selectedPosFilter == "NOUN"
        val posWord2 = selectedPosFilter == "ALL" || selectedPosFilter == "ADJ"
        val posWord3 = selectedPosFilter == "ALL" || selectedPosFilter == "ADJ"

        val queryWord1 = q.isEmpty() || "serendipity tình cờ may mắn".contains(q)
        val queryWord2 = q.isEmpty() || "resilient resilience kiên cường phục hồi".contains(q)
        val queryWord3 = q.isEmpty() || "idempotent lũy đẳng toán tin".contains(q)

        cardWord1.visibility = if (posWord1 && queryWord1) View.VISIBLE else View.GONE
        cardWord2.visibility = if (posWord2 && queryWord2) View.VISIBLE else View.GONE
        cardWord3.visibility = if (posWord3 && queryWord3) View.VISIBLE else View.GONE
    }

    private fun setSearchQuery(word: String) {
        etSearchBox.setText(word)
        etSearchBox.setSelection(word.length)
        performSearch(word)
    }

    private fun performSearch(query: String) {
        val q = query.trim()
        applyFilters(q)
        if (q.isNotEmpty()) {
            Toast.makeText(this, "Đang tra cứu từ vựng: $q", Toast.LENGTH_SHORT).show()
        }
    }

    private fun speakWord(word: String) {
        if (isTtsReady && tts != null) {
            tts?.language = Locale.US
            tts?.speak(word, TextToSpeech.QUEUE_FLUSH, null, "tts_$word")
        }
        Toast.makeText(this, "Phát âm: $word", Toast.LENGTH_SHORT).show()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale.US)
            isTtsReady = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

