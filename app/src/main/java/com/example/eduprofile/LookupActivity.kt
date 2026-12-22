package com.example.eduprofile

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.eduprofile.data.showAppNotice
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.eduprofile.data.AppDatabaseHelper
import com.example.eduprofile.data.FloatingBottomNavHelper
import com.example.eduprofile.data.MotionHelper
import com.example.eduprofile.data.CameraPermissionHelper
import com.example.eduprofile.data.OfflineSession
import java.util.Locale

/**
 * Màn hình Tra cứu từ điển Offline ([LookupActivity]).
 *
 * Chức năng chính:
 * - Tải toàn bộ từ vựng và lịch sử tìm kiếm từ SQLite ([AppDatabaseHelper]).
 * - Hỗ trợ tìm kiếm realtime khi gõ ([TextWatcher]), lọc theo bộ từ điển và từ loại (POS),
 *   sắp xếp kết quả theo mức độ khớp.
 * - Hiển thị banner tóm tắt kết quả tốt nhất, tạo danh sách thẻ từ vựng động,
 *   lưu từ vào Sổ tay/Bookmark trong SQLite, phát âm qua [TextToSpeech] (TTS)
 *   và mở quét Camera (xin quyền `CAMERA`).
 */
class LookupActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var mainRoot: View
    private lateinit var bottomNavContainer: LinearLayout
    private lateinit var wordsContainer: LinearLayout
    private var tvInventoryCount: TextView? = null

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

    // Actions & Static Placeholder Cards
    private lateinit var btnAddNewWord: TextView
    private lateinit var cardWord1: CardView
    private lateinit var cardWord2: CardView
    private lateinit var cardWord3: CardView

    // Bottom Navigation
    private lateinit var navHome: LinearLayout
    private lateinit var navLookup: LinearLayout
    private lateinit var navNotebook: LinearLayout
    private lateinit var navSRS: LinearLayout
    private lateinit var navStats: LinearLayout
    private lateinit var navAccount: LinearLayout

    private lateinit var db: AppDatabaseHelper
    private lateinit var session: OfflineSession
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var selectedPosFilter = "ALL"
    private var allWords: List<AppDatabaseHelper.WordRecord> = emptyList()

    // Launcher xin quyền Camera: lưu trạng thái vào OfflineSession (SharedPreferences) và mở máy quét
    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            session.cameraEnabled = true
            startActivity(Intent(this, CameraScannerActivity::class.java))
        } else {
            session.cameraEnabled = false
            showAppNotice("Bạn chưa cấp quyền Camera. Camera vẫn giữ trạng thái TẮT.", longDuration = true)
        }
    }

    companion object {
        const val EXTRA_QUERY = "EXTRA_QUERY"
    }

    /**
     * Khởi tạo giao diện, SQLite ([AppDatabaseHelper]), [OfflineSession], nhận từ khóa truyền sang (nếu có) và khởi tạo TTS.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_lookup)

        db = AppDatabaseHelper.getInstance(this)
        session = OfflineSession(this)

        setControl()
        setupWindowInsets()
        setEvent()
        selectDictionaryTab(0, showToast = false)
        loadOfflineData()

        val initialQuery = intent.getStringExtra("EXTRA_QUERY").orEmpty().trim()
        if (initialQuery.isNotEmpty()) {
            setSearchQuery(initialQuery)
        }

        tts = TextToSpeech(this, this)
    }

    /**
     * Tải lại kho từ vựng và lịch sử tra cứu từ SQLite khi quay lại màn hình.
     */
    override fun onResume() {
        super.onResume()
        loadOfflineData()
    }

    /**
     * Ánh xạ các view trong layout `activity_lookup`.
     */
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
        tvInventoryCount = (btnAddNewWord.parent as? LinearLayout)?.getChildAt(0) as? TextView
        cardWord1 = findViewById(R.id.cardWord1)
        cardWord2 = findViewById(R.id.cardWord2)
        cardWord3 = findViewById(R.id.cardWord3)
        wordsContainer = cardWord1.parent as LinearLayout

        navHome = findViewById(R.id.navHome)
        navLookup = findViewById(R.id.navLookup)
        navNotebook = findViewById(R.id.navNotebook)
        navSRS = findViewById(R.id.navSRS)
        navStats = findViewById(R.id.navStats)
        navAccount = findViewById(R.id.navAccount)
    }

    /**
     * Cấu hình Edge-to-Edge và căn lề cho thanh điều hướng nổi phía dưới.
     */
    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(mainRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            val scrollView = (v as? ViewGroup)?.getChildAt(0)
            FloatingBottomNavHelper.applyFloatingGlassStyle(
                bottomNavContainer = bottomNavContainer,
                systemBars = systemBars,
                scrollContainer = scrollView
            )
            insets
        }
    }

    /**
     * Gán sự kiện cho các bộ lọc, tìm kiếm realtime, lịch sử tra cứu, quét camera và bottom navigation.
     */
    private fun setEvent() {
        btnBack.setOnClickListener { finish() }

        tabDictAll.setOnClickListener { selectDictionaryTab(0, showToast = true) }
        tabDictEn.setOnClickListener { selectDictionaryTab(1, showToast = true) }
        tabDictJp.setOnClickListener { selectDictionaryTab(2, showToast = true) }

        chipFilterAll.setOnClickListener { selectPosFilter("ALL", chipFilterAll) }
        chipFilterNoun.setOnClickListener { selectPosFilter("Danh từ", chipFilterNoun) }
        chipFilterVerb.setOnClickListener { selectPosFilter("Động từ", chipFilterVerb) }
        chipFilterAdj.setOnClickListener { selectPosFilter("Tính từ", chipFilterAdj) }
        chipFilterIdiom.setOnClickListener { selectPosFilter("Idiom", chipFilterIdiom) }

        // Tìm kiếm realtime: lọc và render lại danh sách ngay khi người dùng thay đổi nội dung ô nhập
        etSearchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderFilteredWords(s?.toString().orEmpty())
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
            showAppNotice("Tìm kiếm bằng giọng nói đang dùng từ điển Offline")
        }

        btnCameraSearch.setOnClickListener {
            CameraPermissionHelper.requestCameraAndOpenScanner(this, session, requestCameraPermission)
        }

        // Bấm vào chip lịch sử gần đây để điền nhanh từ khóa và tra cứu
        val recentChips = listOf(chipRecent1, chipRecent2, chipRecent3, chipRecent4, chipRecent5, chipRecent6)
        recentChips.forEach { chip ->
            chip.setOnClickListener {
                setSearchQuery(chip.text.toString())
            }
        }

        // Xóa toàn bộ lịch sử tìm kiếm trong SQLite và ẩn các chip
        btnClearHistory.setOnClickListener {
            db.clearSearchHistory()
            recentChips.forEach { it.visibility = View.GONE }
            showAppNotice("Đã xóa lịch sử tra cứu Offline")
        }

        btnAddNewWord.setOnClickListener {
            startActivity(Intent(this, AddWordActivity::class.java))
        }

        navHome.setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            MotionHelper.navigateTab(this, intent, 1, 0)
        }

        navLookup.setOnClickListener {
            MotionHelper.playTabTapPulse(it)
            showAppNotice("Đang ở màn hình Tra cứu Offline")
        }

        navNotebook.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, NotebookActivity::class.java), 1, 2)
        }

        navSRS.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, FlashcardActivity::class.java), 1, 3)
        }

        navStats.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, StatsActivity::class.java), 1, 4)
        }

        navAccount.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, ProfileActivity::class.java), 1, 5)
        }
    }

    /**
     * Đọc danh sách từ vựng và 6 từ khóa lịch sử gần nhất từ SQLite ([AppDatabaseHelper]), sau đó hiển thị.
     */
    private fun loadOfflineData() {
        allWords = db.getDictionaryWords()
        tvInventoryCount?.text = "Tất cả từ vựng trong kho (${allWords.size})"

        // Nạp tối đa 6 từ khóa tra cứu gần nhất từ SQLite lên các chip lịch sử
        val history = db.getRecentSearches(6)
        val recentChips = listOf(chipRecent1, chipRecent2, chipRecent3, chipRecent4, chipRecent5, chipRecent6)
        recentChips.forEachIndexed { idx, chip ->
            if (idx < history.size) {
                chip.text = history[idx]
                chip.visibility = View.VISIBLE
            } else {
                chip.visibility = View.GONE
            }
        }

        renderFilteredWords(etSearchBox.text?.toString().orEmpty())
    }

    /**
     * Lọc danh sách từ theo từ loại ([selectedPosFilter]) và từ khóa [rawQuery],
     * sắp xếp ưu tiên từ khớp chính xác/bắt đầu bằng từ khóa, rồi render động lên [wordsContainer].
     */
    private fun renderFilteredWords(rawQuery: String) {
        // Hide static XML mock cards and clear previous dynamic cards
        cardWord1.visibility = View.GONE
        cardWord2.visibility = View.GONE
        cardWord3.visibility = View.GONE

        for (i in wordsContainer.childCount - 1 downTo 0) {
            val child = wordsContainer.getChildAt(i)
            if (child.tag == "dynamic_lookup_card") {
                wordsContainer.removeViewAt(i)
            }
        }

        // Lọc theo từ loại và từ khóa trên nhiều trường (từ, nghĩa, phiên âm, loại từ, chủ đề)
        val q = rawQuery.trim().lowercase(Locale.getDefault())
        val filtered = allWords.filter { item ->
            val matchPos = selectedPosFilter == "ALL" || item.pos.equals(selectedPosFilter, ignoreCase = true)
            val matchQuery = q.isEmpty() ||
                item.word.lowercase(Locale.getDefault()).contains(q) ||
                item.meaning.lowercase(Locale.getDefault()).contains(q) ||
                item.phonetic.lowercase(Locale.getDefault()).contains(q) ||
                item.pos.lowercase(Locale.getDefault()).contains(q) ||
                item.topic.lowercase(Locale.getDefault()).contains(q)
            matchPos && matchQuery
        }.sortedByDescending { item ->
            if (q.isEmpty()) 0
            else if (item.word.equals(q, ignoreCase = true)) 3
            else if (item.word.startsWith(q, ignoreCase = true)) 2
            else 1
        }

        // Trường hợp không có kết quả: hiển thị thông báo và nút thêm từ mới vào từ điển
        if (filtered.isEmpty()) {
            val emptyBox = LinearLayout(this).apply {
                tag = "dynamic_lookup_card"
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                val pad = dp(20)
                setPadding(pad, pad, pad, pad)
            }
            emptyBox.addView(TextView(this).apply {
                text = "Không tìm thấy từ \"$rawQuery\" trong từ điển Offline."
                setTextColor(ContextCompat.getColor(this@LookupActivity, R.color.text_secondary))
                textSize = 13.5f
                gravity = Gravity.CENTER
            })
            if (rawQuery.trim().isNotEmpty()) {
                emptyBox.addView(TextView(this).apply {
                    text = "+ Thêm từ \"${rawQuery.trim()}\" vào từ điển ngay"
                    setBackgroundResource(R.drawable.bg_chip_purple)
                    setTextColor(Color.WHITE)
                    textSize = 13f
                    setTypeface(null, Typeface.BOLD)
                    setPadding(dp(16), dp(10), dp(16), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(12) }
                    setOnClickListener {
                        startActivity(Intent(this@LookupActivity, AddWordActivity::class.java).apply {
                            putExtra(AddWordActivity.EXTRA_PREFILL_WORD, rawQuery.trim())
                        })
                    }
                })
            }
            wordsContainer.addView(emptyBox)
            return
        }

        // Khi đang có từ khóa tìm kiếm, hiển thị thêm banner tóm tắt kết quả khớp nhất ở trên cùng
        if (q.isNotEmpty()) {
            wordsContainer.addView(buildSearchSummaryBanner(filtered.first(), rawQuery.trim(), filtered.size))
        }

        filtered.forEach { item ->
            wordsContainer.addView(buildWordCard(item))
        }
    }

    /**
     * Tạo thẻ banner tóm tắt kết quả tra cứu nhanh cho từ khớp nhất, kèm nút lưu nhanh vào Sổ tay SQLite.
     */
    private fun buildSearchSummaryBanner(
        best: AppDatabaseHelper.WordRecord,
        query: String,
        totalMatches: Int
    ): CardView {
        val card = CardView(this).apply {
            tag = "dynamic_lookup_card"
            radius = dp(18).toFloat()
            cardElevation = dp(4).toFloat()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card_profile_gradient)
            val p = dp(16)
            setPadding(p, p, p, p)
        }

        box.addView(TextView(this).apply {
            text = "KẾT QUẢ TRA CỨU NHANH ($totalMatches từ khớp \"$query\")"
            setTextColor(Color.parseColor("#E9D5FF"))
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
        })

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        }
        header.addView(TextView(this).apply {
            text = best.word
            setTextColor(Color.WHITE)
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
        })
        if (best.phonetic.isNotEmpty()) {
            header.addView(TextView(this).apply {
                text = "  ${best.phonetic}"
                setTextColor(Color.parseColor("#FDE68A"))
                textSize = 14f
            })
        }
        box.addView(header)

        box.addView(TextView(this).apply {
            text = "Thể loại từ: ${best.pos}${if (best.cefr.isNotEmpty()) "  •  Cấp độ ${best.cefr}" else ""}"
            setTextColor(Color.parseColor("#F5F3FF"))
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
        })

        box.addView(TextView(this).apply {
            text = "Ngữ nghĩa: ${best.meaning}"
            setTextColor(Color.WHITE)
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        })

        if (!best.isInNotebook) {
            val btnSave = TextView(this).apply {
                text = "+ Lưu vào Sổ tay cá nhân"
                setBackgroundResource(R.drawable.bg_translucent_pill)
                setTextColor(Color.WHITE)
                textSize = 12.5f
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(14), dp(8), dp(14), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
                // Ghi nhận từ vào Sổ tay cá nhân trong SQLite
                setOnClickListener {
                    db.addWordToNotebook(best.id)
                    showAppNotice("Đã lưu '${best.word}' vào Sổ tay!")
                    loadOfflineData()
                }
            }
            box.addView(btnSave)
        }

        card.addView(box)
        return card
    }

    /**
     * Tạo CardView hiển thị chi tiết một từ vựng (từ, IPA, nút phát âm TTS, bookmark SQLite, từ loại, nghĩa, mẹo nhớ).
     */
    private fun buildWordCard(item: AppDatabaseHelper.WordRecord): CardView {
        val card = CardView(this).apply {
            tag = "dynamic_lookup_card"
            radius = dp(18).toFloat()
            cardElevation = dp(2).toFloat()
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
            }
            setOnClickListener {
                val intent = Intent(this@LookupActivity, WordDetailActivity::class.java).apply {
                    putExtra("EXTRA_WORD", item.word)
                }
                startActivity(intent)
            }
        }

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_stat_card)
            val p = dp(16)
            setPadding(p, p, p, p)
        }

        // Top row: Word + IPA + Audio + Bookmark
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val tvWord = TextView(this).apply {
            text = item.word
            setTextColor(ContextCompat.getColor(this@LookupActivity, R.color.text_primary))
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
        }
        topRow.addView(tvWord)

        if (item.phonetic.isNotEmpty()) {
            val tvIpa = TextView(this).apply {
                text = item.phonetic
                setTextColor(ContextCompat.getColor(this@LookupActivity, R.color.text_secondary))
                textSize = 13f
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(6) }
            }
            topRow.addView(tvIpa)
        }

        topRow.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(1), 1f)
        })

        val btnAudio = FrameLayout(this).apply {
            setBackgroundResource(R.drawable.bg_audio_circle)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
            addView(ImageView(this@LookupActivity).apply {
                setImageResource(R.drawable.ic_speaker_purple)
                layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
            })
            setOnClickListener { speakWord(item.word) }
        }
        topRow.addView(btnAudio)

        var bookmarked = item.isBookmarked
        val btnBookmark = ImageView(this).apply {
            setImageResource(if (bookmarked) R.drawable.ic_bookmark_gold else R.drawable.ic_bookmark)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply {
                marginStart = dp(10)
            }
            // Cập nhật trạng thái bookmark xuống SQLite
            setOnClickListener {
                bookmarked = !bookmarked
                db.updateWordBookmark(item.id, bookmarked)
                setImageResource(if (bookmarked) R.drawable.ic_bookmark_gold else R.drawable.ic_bookmark)
                showAppNotice(if (bookmarked) "Đã lưu '${item.word}'" else "Đã bỏ lưu '${item.word}'")
            }
        }
        topRow.addView(btnBookmark)
        body.addView(topRow)

        // Badges row
        val badgesRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        badgesRow.addView(makeBadge(item.pos))
        if (item.cefr.isNotEmpty()) {
            badgesRow.addView(makeBadge(item.cefr).apply {
                (layoutParams as LinearLayout.LayoutParams).marginStart = dp(6)
            })
        }
        body.addView(badgesRow)

        // Meaning
        val tvMeaning = TextView(this).apply {
            text = item.meaning
            setTextColor(ContextCompat.getColor(this@LookupActivity, R.color.text_secondary))
            textSize = 13.5f
            setLineSpacing(dp(2).toFloat(), 1f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        body.addView(tvMeaning)

        // Optional mnemonic tip
        if (item.mnemonic.isNotEmpty()) {
            val tipRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
            }
            tipRow.addView(ImageView(this).apply {
                setImageResource(R.drawable.ic_pencil)
                layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(6) }
            })
            tipRow.addView(TextView(this).apply {
                text = item.mnemonic
                setTextColor(ContextCompat.getColor(this@LookupActivity, R.color.primary_purple))
                textSize = 12f
            })
            body.addView(tipRow)
        }

        card.addView(body)
        return card
    }

    private fun makeBadge(label: String): TextView = TextView(this).apply {
        text = label
        setBackgroundResource(R.drawable.bg_badge_purple)
        setTextColor(ContextCompat.getColor(this@LookupActivity, R.color.primary_purple))
        textSize = 11f
        setTypeface(null, Typeface.BOLD)
        setPadding(dp(8), dp(3), dp(8), dp(3))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

    /**
     * Cập nhật giao diện tab bộ từ điển đang chọn (Tất cả, Anh-Việt, Nhật-Việt).
     */
    private fun selectDictionaryTab(index: Int, showToast: Boolean) {
        val activeColor = Color.WHITE
        val inactiveColor = ContextCompat.getColor(this, R.color.text_secondary)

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
                1 -> "Đang lọc từ điển Offline: Anh - Việt"
                2 -> "Đang lọc từ điển Offline: Nhật - Việt"
                else -> "Đang hiển thị: Tất cả từ điển Offline"
            }
            showAppNotice(msg)
        }
    }

    /**
     * Chọn bộ lọc từ loại (POS) và render lại danh sách kết quả.
     */
    private fun selectPosFilter(pos: String, activeChip: TextView) {
        selectedPosFilter = pos
        val chips = listOf(chipFilterAll, chipFilterNoun, chipFilterVerb, chipFilterAdj, chipFilterIdiom)
        val inactiveTextColor = ContextCompat.getColor(this, R.color.text_secondary)

        chips.forEach { chip ->
            if (chip == activeChip) {
                chip.setBackgroundResource(R.drawable.bg_chip_purple)
                chip.setTextColor(Color.WHITE)
            } else {
                chip.setBackgroundResource(R.drawable.bg_chip_white)
                chip.setTextColor(inactiveTextColor)
            }
        }
        renderFilteredWords(etSearchBox.text?.toString().orEmpty())
    }

    /**
     * Điền từ khóa vào ô tìm kiếm và kích hoạt lưu lịch sử tra cứu.
     */
    private fun setSearchQuery(word: String) {
        etSearchBox.setText(word)
        etSearchBox.setSelection(word.length)
        performSearch(word)
    }

    /**
     * Lưu từ khóa vào lịch sử tìm kiếm SQLite và tải lại dữ liệu hiển thị.
     */
    private fun performSearch(query: String) {
        val q = query.trim()
        // Khi đang có từ khóa tìm kiếm, hiển thị thêm banner tóm tắt kết quả khớp nhất ở trên cùng
        if (q.isNotEmpty()) {
            db.addSearchHistory(q)
            loadOfflineData()
            showAppNotice("Đã tra cứu Offline: $q")
        }
    }

    /**
     * Phát âm từ vựng qua Android [TextToSpeech] theo giọng US/UK trong [OfflineSession].
     */
    private fun speakWord(word: String) {
        if (isTtsReady && tts != null) {
            tts?.language = if (session.voiceAccent == "UK") Locale.UK else Locale.US
            tts?.speak(word, TextToSpeech.QUEUE_FLUSH, null, "tts_$word")
        }
        showAppNotice("Phát âm Offline: $word")
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    /**
     * Callback khi [TextToSpeech] khởi tạo xong; cấu hình ngôn ngữ theo [OfflineSession.voiceAccent].
     */
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val locale = if (session.voiceAccent == "UK") Locale.UK else Locale.US
            val result = tts?.setLanguage(locale)
            isTtsReady = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    /**
     * Dừng và giải phóng [TextToSpeech] khi Activity bị hủy.
     */
    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

