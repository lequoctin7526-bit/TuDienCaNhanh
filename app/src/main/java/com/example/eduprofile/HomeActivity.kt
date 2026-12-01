package com.example.eduprofile

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.speech.tts.TextToSpeech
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

class HomeActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var mainRoot: View
    private lateinit var bottomNavContainer: LinearLayout

    private lateinit var btnMenu: FrameLayout
    private lateinit var tvGreeting: TextView
    private lateinit var tvGreetingSub: TextView
    private lateinit var ivUserAvatar: ImageView

    // Dictionary tabs
    private lateinit var tabDictAll: LinearLayout
    private lateinit var tvTabDictAll: TextView
    private lateinit var ivTabDictAll: ImageView
    private lateinit var tabDictEnVi: TextView
    private lateinit var tabDictJp: TextView
    private lateinit var tabDictKr: TextView

    // Search bar
    private lateinit var etSearchBox: EditText
    private lateinit var btnVoiceSearch: FrameLayout
    private lateinit var btnCameraSearch: FrameLayout

    // Quick Actions
    private lateinit var qaLookup: LinearLayout
    private lateinit var qaSRS: LinearLayout
    private lateinit var qaQuiz: LinearLayout
    private lateinit var qaNotebook: LinearLayout
    private lateinit var qaAddWord: LinearLayout
    private lateinit var cardSrsQueue: CardView

    // Word of the Day
    private lateinit var cardWotd: CardView
    private lateinit var btnAudioUS: LinearLayout
    private lateinit var btnAudioUK: LinearLayout
    private lateinit var btnBookmarkWotd: ImageView

    // Bottom Navigation (6 tabs)
    private lateinit var navHome: LinearLayout
    private lateinit var navLookup: LinearLayout
    private lateinit var navNotebook: LinearLayout
    private lateinit var navSRS: LinearLayout
    private lateinit var navStats: LinearLayout
    private lateinit var navAccount: LinearLayout

    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var isWotdBookmarked = true
    private var selectedDictIndex = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_home)

        setControl()
        setupWindowInsets()
        setEvent()
        selectDictionaryTab(0, showToast = false)

        tts = TextToSpeech(this, this)
    }

    private fun setControl() {
        mainRoot = findViewById(R.id.main)
        bottomNavContainer = findViewById(R.id.bottomNavContainer)

        btnMenu = findViewById(R.id.btnMenu)
        tvGreeting = findViewById(R.id.tvGreeting)
        tvGreetingSub = findViewById(R.id.tvGreetingSub)
        ivUserAvatar = findViewById(R.id.ivUserAvatar)

        tabDictAll = findViewById(R.id.tabDictAll)
        ivTabDictAll = tabDictAll.getChildAt(0) as ImageView
        tvTabDictAll = tabDictAll.getChildAt(1) as TextView
        tabDictEnVi = findViewById(R.id.tabDictEnVi)
        tabDictJp = findViewById(R.id.tabDictJp)
        tabDictKr = findViewById(R.id.tabDictKr)

        etSearchBox = findViewById(R.id.etSearchBox)
        btnVoiceSearch = findViewById(R.id.btnVoiceSearch)
        btnCameraSearch = findViewById(R.id.btnCameraSearch)

        qaLookup = findViewById(R.id.qaLookup)
        qaSRS = findViewById(R.id.qaSRS)
        qaQuiz = findViewById(R.id.qaQuiz)
        qaNotebook = findViewById(R.id.qaNotebook)
        qaAddWord = findViewById(R.id.qaAddWord)
        cardSrsQueue = findViewById(R.id.cardSrsQueue)

        cardWotd = findViewById(R.id.cardWotd)
        btnAudioUS = findViewById(R.id.btnAudioUS)
        btnAudioUK = findViewById(R.id.btnAudioUK)
        btnBookmarkWotd = findViewById(R.id.btnBookmarkWotd)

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
        btnMenu.setOnClickListener {
            startActivity(Intent(this, MenuActivity::class.java))
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.slide_in_left, R.anim.stay)
        }

        ivUserAvatar.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }

        // Dictionary selector tabs
        tabDictAll.setOnClickListener { selectDictionaryTab(0, showToast = true) }
        tabDictEnVi.setOnClickListener { selectDictionaryTab(1, showToast = true) }
        tabDictJp.setOnClickListener { selectDictionaryTab(2, showToast = true) }
        tabDictKr.setOnClickListener { selectDictionaryTab(3, showToast = true) }

        etSearchBox.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                performSearch(etSearchBox.text.toString())
                true
            } else false
        }

        btnVoiceSearch.setOnClickListener {
            Toast.makeText(this, "Tính năng tìm kiếm bằng giọng nói AI", Toast.LENGTH_SHORT).show()
        }

        btnCameraSearch.setOnClickListener {
            Toast.makeText(this, "Tính năng quét văn bản OCR qua Camera", Toast.LENGTH_SHORT).show()
        }

        // Quick Actions
        qaLookup.setOnClickListener {
            startActivity(Intent(this, LookupActivity::class.java))
        }

        qaSRS.setOnClickListener {
            startActivity(Intent(this, FlashcardActivity::class.java))
        }

        cardSrsQueue.setOnClickListener {
            startActivity(Intent(this, FlashcardActivity::class.java))
        }

        qaQuiz.setOnClickListener {
            startActivity(Intent(this, QuizActivity::class.java))
        }

        qaNotebook.setOnClickListener {
            startActivity(Intent(this, NotebookActivity::class.java))
        }

        qaAddWord.setOnClickListener {
            startActivity(Intent(this, AddWordActivity::class.java))
        }

        // Audio pronunciation
        btnAudioUS.setOnClickListener {
            speakWord("Serendipity", Locale.US)
        }

        btnAudioUK.setOnClickListener {
            speakWord("Serendipity", Locale.UK)
        }

        // Bookmark toggle
        btnBookmarkWotd.setOnClickListener {
            isWotdBookmarked = !isWotdBookmarked
            if (isWotdBookmarked) {
                btnBookmarkWotd.setImageResource(R.drawable.ic_bookmark_gold)
                Toast.makeText(this, "Đã lưu 'Serendipity' vào Sổ tay", Toast.LENGTH_SHORT).show()
            } else {
                btnBookmarkWotd.setImageResource(R.drawable.ic_bookmark_white)
                Toast.makeText(this, "Đã bỏ lưu khỏi Sổ tay", Toast.LENGTH_SHORT).show()
            }
        }

        // Click Word of the day -> Open WordDetailActivity
        cardWotd.setOnClickListener {
            val intent = Intent(this, WordDetailActivity::class.java).apply {
                putExtra("EXTRA_WORD", "Serendipity")
            }
            startActivity(intent)
        }

        // Bottom Navigation
        navHome.setOnClickListener {
            Toast.makeText(this, "Đang ở Trang chủ", Toast.LENGTH_SHORT).show()
        }

        navLookup.setOnClickListener {
            startActivity(Intent(this, LookupActivity::class.java))
        }

        navNotebook.setOnClickListener {
            startActivity(Intent(this, NotebookActivity::class.java))
        }

        navSRS.setOnClickListener {
            startActivity(Intent(this, FlashcardActivity::class.java))
        }

        navStats.setOnClickListener {
            startActivity(Intent(this, StatsActivity::class.java))
        }

        navAccount.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }
    }

    private fun selectDictionaryTab(index: Int, showToast: Boolean) {
        selectedDictIndex = index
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

        val textTabs = listOf(tabDictEnVi, tabDictJp, tabDictKr)
        textTabs.forEachIndexed { idx, tv ->
            if (idx + 1 == index) {
                tv.setBackgroundResource(R.drawable.bg_dict_active)
                tv.setTextColor(activeColor)
            } else {
                tv.background = null
                tv.setTextColor(inactiveColor)
            }
        }

        if (showToast) {
            val label = when (index) {
                1 -> "Từ điển Anh - Việt"
                2 -> "Từ điển Nhật - Việt"
                3 -> "Từ điển Hàn - Việt"
                else -> "Tất cả bộ từ điển"
            }
            Toast.makeText(this, "Đã chọn: $label", Toast.LENGTH_SHORT).show()
        }
    }

    private fun performSearch(query: String) {
        val q = query.trim()
        if (q.isNotEmpty()) {
            val intent = Intent(this, LookupActivity::class.java).apply {
                putExtra("EXTRA_QUERY", q)
            }
            startActivity(intent)
        } else {
            Toast.makeText(this, "Nhập từ khóa để tra cứu từ điển", Toast.LENGTH_SHORT).show()
        }
    }

    private fun speakWord(word: String, locale: Locale) {
        if (isTtsReady && tts != null) {
            tts?.language = locale
            tts?.speak(word, TextToSpeech.QUEUE_FLUSH, null, "tts_$word")
        }
        Toast.makeText(this, "Phát âm [${locale.country}]: $word", Toast.LENGTH_SHORT).show()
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
