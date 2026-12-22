package com.example.eduprofile

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.eduprofile.data.showAppNotice
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.eduprofile.data.AppDatabaseHelper
import com.example.eduprofile.data.FloatingBottomNavHelper
import com.example.eduprofile.data.MotionHelper

/**
 * Màn hình Sổ tay từ vựng cá nhân (100% Offline):
 * - Đọc danh sách từ vựng trong sổ tay từ SQLite ([AppDatabaseHelper.getNotebookWords]).
 * - Hỗ trợ lọc theo chủ đề (IT, Giao tiếp, IELTS, Idioms) và trạng thái học (`ALL`, `NEW`, `LEARNING`, `MASTERED`).
 * - Cho phép thêm từ mới qua [AddWordActivity] hoặc mở chi tiết từ qua [WordDetailActivity].
 */
class NotebookActivity : AppCompatActivity() {

    private lateinit var mainRoot: View
    private lateinit var bottomNavContainer: LinearLayout
    private lateinit var btnAddWord: FrameLayout

    // Thẻ chủ đề (Bộ sưu tập)
    private lateinit var topicCardIT: LinearLayout
    private lateinit var topicCardComm: LinearLayout
    private lateinit var topicCardIELTS: LinearLayout
    private lateinit var topicCardIdioms: LinearLayout

    // Chip lọc theo trạng thái học
    private lateinit var chipFilterAll: TextView
    private lateinit var chipFilterNew: TextView
    private lateinit var chipFilterLearning: TextView
    private lateinit var chipFilterMastered: TextView

    // Các thẻ mẫu tĩnh trong XML và container chứa danh sách từ động
    private lateinit var cardVocab1: LinearLayout
    private lateinit var cardVocab2: LinearLayout
    private lateinit var cardVocab3: LinearLayout
    private lateinit var vocabListContainer: LinearLayout

    // Thanh điều hướng dưới cùng
    private lateinit var navHome: LinearLayout
    private lateinit var navLookup: LinearLayout
    private lateinit var navNotebook: LinearLayout
    private lateinit var navSRS: LinearLayout
    private lateinit var navStats: LinearLayout
    private lateinit var navAccount: LinearLayout

    private lateinit var db: AppDatabaseHelper
    private var notebookWords: List<AppDatabaseHelper.WordRecord> = emptyList()
    private var selectedTopic: String? = null
    private var selectedStatus: String = "ALL"

    /** Khởi tạo màn hình, kết nối SQLite và nạp danh sách từ vựng trong sổ tay. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_notebook)

        db = AppDatabaseHelper.getInstance(this)

        setControl()
        setupWindowInsets()
        setEvent()
        loadOfflineWords()
    }

    /** Tải lại danh sách từ từ SQLite mỗi khi quay lại màn hình (đảm bảo đồng bộ sau khi thêm/sửa từ). */
    override fun onResume() {
        super.onResume()
        loadOfflineWords()
    }

    /** Ánh xạ các View từ layout `activity_notebook.xml`. */
    private fun setControl() {
        mainRoot = findViewById(R.id.main)
        bottomNavContainer = findViewById(R.id.bottomNavContainer)
        btnAddWord = findViewById(R.id.btnAddWord)

        topicCardIT = findViewById(R.id.topicCardIT)
        topicCardComm = findViewById(R.id.topicCardComm)
        topicCardIELTS = findViewById(R.id.topicCardIELTS)
        topicCardIdioms = findViewById(R.id.topicCardIdioms)

        chipFilterAll = findViewById(R.id.chipFilterAll)
        chipFilterNew = findViewById(R.id.chipFilterNew)
        chipFilterLearning = findViewById(R.id.chipFilterLearning)
        chipFilterMastered = findViewById(R.id.chipFilterMastered)

        cardVocab1 = findViewById(R.id.cardVocab1)
        cardVocab2 = findViewById(R.id.cardVocab2)
        cardVocab3 = findViewById(R.id.cardVocab3)
        vocabListContainer = cardVocab1.parent as LinearLayout

        navHome = findViewById(R.id.navHome)
        navLookup = findViewById(R.id.navLookup)
        navNotebook = findViewById(R.id.navNotebook)
        navSRS = findViewById(R.id.navSRS)
        navStats = findViewById(R.id.navStats)
        navAccount = findViewById(R.id.navAccount)
    }

    /** Thiết lập khoảng đệm thanh hệ thống và kiểu thanh điều hướng nổi. */
    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(mainRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            FloatingBottomNavHelper.applyFloatingGlassStyle(
                bottomNavContainer = bottomNavContainer,
                systemBars = systemBars
            )
            insets
        }
    }

    /** Gán sự kiện thêm từ mới, lọc theo chủ đề/trạng thái và chuyển tab điều hướng. */
    private fun setEvent() {
        btnAddWord.setOnClickListener {
            startActivity(Intent(this, AddWordActivity::class.java))
        }

        topicCardIT.setOnClickListener { toggleTopic("IT", topicCardIT) }
        topicCardComm.setOnClickListener { toggleTopic("COMM", topicCardComm) }
        topicCardIELTS.setOnClickListener { toggleTopic("IELTS", topicCardIELTS) }
        topicCardIdioms.setOnClickListener { toggleTopic("IDIOMS", topicCardIdioms) }

        chipFilterAll.setOnClickListener {
            selectedStatus = "ALL"
            selectStatusFilter(chipFilterAll)
            renderFilteredWords()
        }

        chipFilterNew.setOnClickListener {
            selectedStatus = "NEW"
            selectStatusFilter(chipFilterNew)
            renderFilteredWords()
        }

        chipFilterLearning.setOnClickListener {
            selectedStatus = "LEARNING"
            selectStatusFilter(chipFilterLearning)
            renderFilteredWords()
        }

        chipFilterMastered.setOnClickListener {
            selectedStatus = "MASTERED"
            selectStatusFilter(chipFilterMastered)
            renderFilteredWords()
        }

        navHome.setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            MotionHelper.navigateTab(this, intent, 2, 0)
        }

        navLookup.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, LookupActivity::class.java), 2, 1)
        }

        navNotebook.setOnClickListener {
            MotionHelper.playTabTapPulse(it)
            showAppNotice("Đang ở Sổ tay Offline")
        }

        navSRS.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, FlashcardActivity::class.java), 2, 3)
        }

        navStats.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, StatsActivity::class.java), 2, 4)
        }

        navAccount.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, ProfileActivity::class.java), 2, 5)
        }
    }

    /** Đọc danh sách từ sổ tay từ SQLite, cập nhật số lượng trên các chip/thẻ chủ đề và vẽ lại danh sách. */
    private fun loadOfflineWords() {
        notebookWords = db.getNotebookWords()

        val countNew = notebookWords.count { it.status == "NEW" }
        val countLearning = notebookWords.count { it.status == "LEARNING" }
        val countMastered = notebookWords.count { it.status == "MASTERED" }

        chipFilterAll.text = "Tất cả (${notebookWords.size})"
        chipFilterNew.text = "Mới ($countNew)"
        chipFilterLearning.text = "Đang học ($countLearning)"
        chipFilterMastered.text = "Thuộc lòng ($countMastered)"

        updateTopicCardBadge(topicCardIT, notebookWords.count { matchTopicKey(it.topic, "IT") })
        updateTopicCardBadge(topicCardComm, notebookWords.count { matchTopicKey(it.topic, "COMM") })
        updateTopicCardBadge(topicCardIELTS, notebookWords.count { matchTopicKey(it.topic, "IELTS") })
        updateTopicCardBadge(topicCardIdioms, notebookWords.count { matchTopicKey(it.topic, "IDIOMS") })

        renderFilteredWords()
    }

    /** Cập nhật nhãn đếm số từ hiển thị trên từng thẻ chủ đề. */
    private fun updateTopicCardBadge(card: LinearLayout, count: Int) {
        val headerRow = card.getChildAt(0) as? LinearLayout
        val badgeTv = headerRow?.getChildAt(2) as? TextView
        badgeTv?.text = "$count từ"
    }

    /** Bật/tắt bộ lọc theo chủ đề khi người dùng chạm vào thẻ bộ sưu tập. */
    private fun toggleTopic(topicKey: String, clickedCard: LinearLayout) {
        val topicCards = listOf(topicCardIT, topicCardComm, topicCardIELTS, topicCardIdioms)
        if (selectedTopic == topicKey) {
            selectedTopic = null
            topicCards.forEach { it.setBackgroundResource(R.drawable.bg_topic_card) }
            showAppNotice("Hiển thị tất cả chủ đề")
        } else {
            selectedTopic = topicKey
            topicCards.forEach {
                it.setBackgroundResource(
                    if (it == clickedCard) R.drawable.bg_topic_card_selected else R.drawable.bg_topic_card
                )
            }
            val label = when (topicKey) {
                "IT" -> "Chuyên ngành IT"
                "COMM" -> "Giao tiếp hàng ngày"
                "IELTS" -> "IELTS Reading & Academic"
                else -> "Idioms & Phrasal Verbs"
            }
            showAppNotice("Bộ sưu tập: $label")
        }
        renderFilteredWords()
    }

    /** Kiểm tra tên chủ đề trong SQLite có khớp với mã nhóm chủ đề đang chọn hay không. */
    private fun matchTopicKey(topic: String, key: String): Boolean {
        val t = topic.lowercase()
        return when (key) {
            "IT" -> t.contains("it") || t.contains("công nghệ")
            "COMM" -> t.contains("giao tiếp") || t.contains("comm")
            "IELTS" -> t.contains("ielts") || t.contains("academic")
            "IDIOMS" -> t.contains("idiom") || t.contains("phrasal")
            else -> true
        }
    }

    /** Lọc danh sách từ theo chủ đề và trạng thái hiện tại, sau đó tạo các thẻ hiển thị động. */
    private fun renderFilteredWords() {
        cardVocab1.visibility = View.GONE
        cardVocab2.visibility = View.GONE
        cardVocab3.visibility = View.GONE

        // Xóa các thẻ từ động đã thêm ở lần render trước
        for (i in vocabListContainer.childCount - 1 downTo 0) {
            val child = vocabListContainer.getChildAt(i)
            if (child.tag == "dynamic_notebook_card") {
                vocabListContainer.removeViewAt(i)
            }
        }

        val filtered = notebookWords.filter { item ->
            val topicOk = selectedTopic == null || matchTopicKey(item.topic, selectedTopic!!)
            val statusOk = selectedStatus == "ALL" || item.status.equals(selectedStatus, ignoreCase = true)
            topicOk && statusOk
        }

        if (filtered.isEmpty()) {
            vocabListContainer.addView(TextView(this).apply {
                tag = "dynamic_notebook_card"
                text = "Chưa có từ vựng nào trong bộ lọc này.\nHãy bấm \"+ Thêm từ mới\" để lưu vào SQLite Offline!"
                setTextColor(ContextCompat.getColor(this@NotebookActivity, R.color.text_secondary))
                textSize = 13f
                gravity = Gravity.CENTER
                val pad = dp(24)
                setPadding(pad, pad, pad, pad)
            })
            return
        }

        filtered.forEach { item ->
            vocabListContainer.addView(buildNotebookCard(item))
        }
    }

    /** Tạo giao diện thẻ từ vựng động (từ, loại từ, trạng thái, nghĩa, chủ đề, chu kỳ lặp lại SRS). */
    private fun buildNotebookCard(item: AppDatabaseHelper.WordRecord): LinearLayout {
        val card = LinearLayout(this).apply {
            tag = "dynamic_notebook_card"
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_vocab_card)
            isClickable = true
            isFocusable = true
            val p = dp(16)
            setPadding(p, p, p, p)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
            }
            setOnClickListener {
                val intent = Intent(this@NotebookActivity, WordDetailActivity::class.java).apply {
                    putExtra("EXTRA_WORD", item.word)
                }
                startActivity(intent)
            }
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        headerRow.addView(TextView(this).apply {
            text = item.word
            setTextColor(ContextCompat.getColor(this@NotebookActivity, R.color.text_primary))
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
        })

        headerRow.addView(TextView(this).apply {
            text = item.pos
            setBackgroundResource(R.drawable.bg_menu_badge_ocr)
            setTextColor(ContextCompat.getColor(this@NotebookActivity, R.color.primary_purple))
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(8), dp(2), dp(8), dp(2))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(8) }
        })

        headerRow.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(1), 1f)
        })

        val (statusLabel, statusBg, statusColorRes) = when (item.status) {
            "MASTERED" -> Triple("Đã thuộc", R.drawable.bg_badge_mastered, R.color.admin_green_text)
            "NEW" -> Triple("Mới thêm", R.drawable.bg_badge_purple, R.color.primary_purple)
            else -> Triple("Đang học", R.drawable.bg_badge_learning, R.color.admin_yellow_text)
        }

        headerRow.addView(TextView(this).apply {
            text = statusLabel
            setBackgroundResource(statusBg)
            setTextColor(ContextCompat.getColor(this@NotebookActivity, statusColorRes))
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(8), dp(3), dp(8), dp(3))
        })
        card.addView(headerRow)

        card.addView(TextView(this).apply {
            text = item.meaning
            setTextColor(ContextCompat.getColor(this@NotebookActivity, R.color.text_secondary))
            textSize = 13f
            setLineSpacing(dp(2).toFloat(), 1f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        })

        val footerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        footerRow.addView(TextView(this).apply {
            text = item.topic
            setTextColor(ContextCompat.getColor(this@NotebookActivity, R.color.text_secondary))
            textSize = 11f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        footerRow.addView(TextView(this).apply {
            text = "Lặp lại SRS: ${item.intervalDays} ngày"
            setTextColor(ContextCompat.getColor(this@NotebookActivity, R.color.text_secondary))
            textSize = 11f
        })
        card.addView(footerRow)

        return card
    }

    /** Đổi trạng thái giao diện (màu nền/chữ) cho chip lọc trạng thái đang được chọn. */
    private fun selectStatusFilter(activeChip: TextView) {
        val chips = listOf(chipFilterAll, chipFilterNew, chipFilterLearning, chipFilterMastered)
        for (chip in chips) {
            if (chip == activeChip) {
                chip.setBackgroundResource(R.drawable.bg_chip_purple)
                chip.setTextColor(ContextCompat.getColor(this, R.color.white))
            } else {
                chip.setBackgroundResource(R.drawable.bg_chip_white)
                chip.setTextColor(ContextCompat.getColor(this, R.color.text_primary))
            }
        }
    }

    /** Quy đổi đơn vị dp sang pixel theo mật độ màn hình. */
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
