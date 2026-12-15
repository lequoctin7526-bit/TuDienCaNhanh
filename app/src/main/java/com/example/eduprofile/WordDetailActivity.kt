package com.example.eduprofile

import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import com.example.eduprofile.data.AppDatabaseHelper
import com.example.eduprofile.data.FloatingBottomNavHelper
import com.example.eduprofile.data.OfflineSession
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Locale

class WordDetailActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var db: AppDatabaseHelper
    private lateinit var session: OfflineSession
    private lateinit var currentWord: AppDatabaseHelper.WordRecord
    private var isBookmarked = false

    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    // Views
    private lateinit var mainRoot: View
    private lateinit var bottomNavContainer: LinearLayout
    private lateinit var scrollContainer: NestedScrollView
    private lateinit var btnBack: LinearLayout
    private lateinit var btnFolderSelect: LinearLayout
    private lateinit var tvFolderName: TextView
    private lateinit var btnFavorite: FrameLayout
    private lateinit var ivFavoriteIcon: ImageView

    private lateinit var badgePos: TextView
    private lateinit var badgeCefr: TextView
    private lateinit var badgeStatus: TextView
    private lateinit var tvWordTitle: TextView
    private lateinit var tvWordIpa: TextView
    private lateinit var btnAudioUs: LinearLayout
    private lateinit var btnAudioUk: LinearLayout

    private lateinit var tabMeaning: TextView
    private lateinit var tabSynAnt: TextView
    private lateinit var tabCollocations: TextView
    private lateinit var tabNotes: TextView

    private lateinit var layoutContentMeaning: LinearLayout
    private lateinit var layoutContentSynAnt: LinearLayout
    private lateinit var layoutContentCollocations: LinearLayout
    private lateinit var layoutContentNotes: LinearLayout

    private lateinit var tvWordMeaning: TextView
    private lateinit var tvHeaderExamples: TextView
    private var example1Container: View? = null
    private var example2Container: View? = null
    private lateinit var tvExample1En: TextView
    private lateinit var tvExample1Vi: TextView
    private lateinit var btnPlayEx1: ImageView
    private lateinit var tvExample2En: TextView
    private lateinit var tvExample2Vi: TextView
    private lateinit var btnPlayEx2: ImageView

    private lateinit var containerSynonyms: LinearLayout
    private lateinit var containerAntonyms: LinearLayout
    private lateinit var containerCollocations: LinearLayout
    private lateinit var tvMnemonicContent: TextView
    private lateinit var tvGrammarNote: TextView

    // Bottom Navigation
    private lateinit var navHome: LinearLayout
    private lateinit var navLookup: LinearLayout
    private lateinit var navNotebook: LinearLayout
    private lateinit var navSRS: LinearLayout
    private lateinit var navStats: LinearLayout
    private lateinit var navAccount: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_word_detail)

        db = AppDatabaseHelper.getInstance(this)
        session = OfflineSession(this)

        setControl()
        setupWindowInsets()
        resolveWordData()
        bindData()
        setEvent()

        tts = TextToSpeech(this, this)
    }

    private fun setControl() {
        mainRoot = findViewById(R.id.mainWordDetail)
        bottomNavContainer = findViewById(R.id.bottomNavContainer)
        scrollContainer = findViewById(R.id.scrollContainer)
        btnBack = findViewById(R.id.btnBack)
        btnFolderSelect = findViewById(R.id.btnFolderSelect)
        tvFolderName = findViewById(R.id.tvFolderName)
        btnFavorite = findViewById(R.id.btnFavorite)
        ivFavoriteIcon = findViewById(R.id.ivFavoriteIcon)

        badgePos = findViewById(R.id.badgePos)
        badgeCefr = findViewById(R.id.badgeCefr)
        badgeStatus = findViewById(R.id.badgeStatus)
        tvWordTitle = findViewById(R.id.tvWordTitle)
        tvWordIpa = findViewById(R.id.tvWordIpa)
        btnAudioUs = findViewById(R.id.btnAudioUs)
        btnAudioUk = findViewById(R.id.btnAudioUk)

        tabMeaning = findViewById(R.id.tabMeaning)
        tabSynAnt = findViewById(R.id.tabSynAnt)
        tabCollocations = findViewById(R.id.tabCollocations)
        tabNotes = findViewById(R.id.tabNotes)

        layoutContentMeaning = findViewById(R.id.layoutContentMeaning)
        layoutContentSynAnt = findViewById(R.id.layoutContentSynAnt)
        layoutContentCollocations = findViewById(R.id.layoutContentCollocations)
        layoutContentNotes = findViewById(R.id.layoutContentNotes)

        tvWordMeaning = findViewById(R.id.tvWordMeaning)
        tvHeaderExamples = findViewById(R.id.tvHeaderExamples)
        tvExample1En = findViewById(R.id.tvExample1En)
        tvExample1Vi = findViewById(R.id.tvExample1Vi)
        btnPlayEx1 = findViewById(R.id.btnPlayEx1)
        tvExample2En = findViewById(R.id.tvExample2En)
        tvExample2Vi = findViewById(R.id.tvExample2Vi)
        btnPlayEx2 = findViewById(R.id.btnPlayEx2)
        example1Container = tvExample1En.parent?.parent as? View
        example2Container = tvExample2En.parent?.parent as? View

        containerSynonyms = findViewById(R.id.containerSynonyms)
        containerAntonyms = findViewById(R.id.containerAntonyms)
        containerCollocations = findViewById(R.id.containerCollocations)
        tvMnemonicContent = findViewById(R.id.tvMnemonicContent)
        tvGrammarNote = findViewById(R.id.tvGrammarNote)

        navHome = findViewById(R.id.navHome)
        navLookup = findViewById(R.id.navLookup)
        navNotebook = findViewById(R.id.navNotebook)
        navSRS = findViewById(R.id.navSRS)
        navStats = findViewById(R.id.navStats)
        navAccount = findViewById(R.id.navAccount)
    }

    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(mainRoot) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            FloatingBottomNavHelper.applyFloatingGlassStyle(
                bottomNavContainer = bottomNavContainer,
                systemBars = systemBars,
                scrollContainer = scrollContainer,
                applyTopInsetToScroll = true
            )
            insets
        }
    }

    private fun resolveWordData() {
        val wordParam = intent.getStringExtra("EXTRA_WORD") ?: intent.getStringExtra("word") ?: "Serendipity"
        currentWord = db.getWordByName(wordParam) ?: db.getWordOfTheDay() ?: db.getDictionaryWords().first()
        isBookmarked = currentWord.isBookmarked
    }

    private fun bindData() {
        tvFolderName.text = currentWord.topic
        badgePos.text = currentWord.pos
        badgeCefr.text = if (currentWord.cefr.startsWith("CEFR")) currentWord.cefr else "CEFR ${currentWord.cefr}"
        badgeStatus.text = when (currentWord.status) {
            "MASTERED" -> "Đã thuộc"
            "NEW" -> "Mới thêm"
            else -> "Đang học"
        }
        tvWordTitle.text = currentWord.word
        tvWordIpa.text = currentWord.phonetic.ifEmpty { "/.../" }
        tvWordMeaning.text = currentWord.meaning

        ivFavoriteIcon.setImageResource(
            if (isBookmarked) R.drawable.ic_bookmark_gold else R.drawable.ic_bookmark
        )

        val exList = ArrayList<Pair<String, String>>()
        if (currentWord.exampleEn.isNotEmpty()) {
            exList.add(currentWord.exampleEn to currentWord.exampleVi)
        }
        if (currentWord.example2En.isNotEmpty()) {
            exList.add(currentWord.example2En to currentWord.example2Vi)
        }

        tvHeaderExamples.text = "VÍ DỤ TRONG NGỮ CẢNH (${exList.size})"
        if (exList.isNotEmpty()) {
            example1Container?.visibility = View.VISIBLE
            tvExample1En.text = exList[0].first
            tvExample1Vi.text = exList[0].second.ifEmpty { "Ví dụ minh họa sử dụng từ '${currentWord.word}'." }
        } else {
            example1Container?.visibility = View.GONE
        }

        if (exList.size > 1) {
            example2Container?.visibility = View.VISIBLE
            tvExample2En.text = exList[1].first
            tvExample2Vi.text = exList[1].second
        } else {
            example2Container?.visibility = View.GONE
        }

        // Synonyms
        containerSynonyms.removeAllViews()
        val synRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val pad = (4 * resources.displayMetrics.density).toInt()
            setPadding(0, pad, 0, pad)
        }
        val syns = currentWord.synonyms.ifEmpty { listOf("Chưa có dữ liệu đồng nghĩa") }
        syns.forEach { syn ->
            val tv = TextView(this).apply {
                text = syn
                setBackgroundResource(R.drawable.bg_chip_synonym)
                setTextColor(ContextCompat.getColor(context, R.color.admin_green_text))
                textSize = 12f
                val ph = (10 * resources.displayMetrics.density).toInt()
                val pv = (5 * resources.displayMetrics.density).toInt()
                setPadding(ph, pv, ph, pv)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, 0, (8 * resources.displayMetrics.density).toInt(), 0)
                }
            }
            synRow.addView(tv)
        }
        containerSynonyms.addView(synRow)

        // Antonyms
        containerAntonyms.removeAllViews()
        val antRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val pad = (4 * resources.displayMetrics.density).toInt()
            setPadding(0, pad, 0, pad)
        }
        val ants = currentWord.antonyms.ifEmpty { listOf("Chưa có dữ liệu trái nghĩa") }
        ants.forEach { ant ->
            val tv = TextView(this).apply {
                text = ant
                setBackgroundResource(R.drawable.bg_chip_antonym)
                setTextColor(ContextCompat.getColor(context, R.color.admin_red_text))
                textSize = 12f
                val ph = (10 * resources.displayMetrics.density).toInt()
                val pv = (5 * resources.displayMetrics.density).toInt()
                setPadding(ph, pv, ph, pv)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, 0, (8 * resources.displayMetrics.density).toInt(), 0)
                }
            }
            antRow.addView(tv)
        }
        containerAntonyms.addView(antRow)

        // Collocations
        containerCollocations.removeAllViews()
        val cols = currentWord.collocations.ifEmpty { listOf("Chưa có cụm từ đi kèm cho từ này.") }
        cols.forEach { col ->
            val tv = TextView(this).apply {
                text = "• $col"
                setTextColor(ContextCompat.getColor(context, R.color.admin_slate_text))
                textSize = 13f
                val pv = (4 * resources.displayMetrics.density).toInt()
                setPadding(0, pv, 0, pv)
            }
            containerCollocations.addView(tv)
        }

        // Mnemonic & Notes
        tvMnemonicContent.text = currentWord.mnemonic.ifEmpty { "Chưa có mẹo ghi nhớ cá nhân." }
        tvGrammarNote.text = currentWord.grammarNote.ifEmpty { "Lưu trữ cục bộ trong SQLite Offline." }
    }

    private fun setEvent() {
        btnBack.setOnClickListener { finish() }

        btnFavorite.setOnClickListener {
            isBookmarked = !isBookmarked
            db.updateWordBookmark(currentWord.id, isBookmarked)
            ivFavoriteIcon.setImageResource(
                if (isBookmarked) R.drawable.ic_bookmark_gold else R.drawable.ic_bookmark
            )
            val msg = if (isBookmarked) "Đã lưu từ vào SQLite yêu thích ⭐" else "Đã bỏ lưu khỏi danh sách yêu thích"
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

        btnFolderSelect.setOnClickListener {
            val folders = arrayOf(
                "Chuyên ngành IT",
                "Giao tiếp hàng ngày",
                "IELTS Academic",
                "Idioms & Phrasal"
            )
            MaterialAlertDialogBuilder(this)
                .setTitle("Chọn sổ tay lưu từ (Offline)")
                .setItems(folders) { _, which ->
                    db.updateWordTopic(currentWord.id, folders[which])
                    tvFolderName.text = folders[which]
                    Toast.makeText(this, "Đã chuyển từ vào: ${folders[which]}", Toast.LENGTH_SHORT).show()
                }
                .show()
        }

        btnAudioUs.setOnClickListener { playWordAudio(Locale.US) }
        btnAudioUk.setOnClickListener { playWordAudio(Locale.UK) }

        btnPlayEx1.setOnClickListener {
            if (currentWord.exampleEn.isNotEmpty()) playText(currentWord.exampleEn)
        }
        btnPlayEx2.setOnClickListener {
            if (currentWord.example2En.isNotEmpty()) playText(currentWord.example2En)
        }

        tabMeaning.setOnClickListener { selectTab(0) }
        tabSynAnt.setOnClickListener { selectTab(1) }
        tabCollocations.setOnClickListener { selectTab(2) }
        tabNotes.setOnClickListener { selectTab(3) }

        navHome.setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
            finish()
        }
        navLookup.setOnClickListener {
            startActivity(Intent(this, LookupActivity::class.java))
            finish()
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

    private fun selectTab(index: Int) {
        val colorActive = ContextCompat.getColor(this, R.color.white)
        val colorInactive = ContextCompat.getColor(this, R.color.admin_slate_sub)

        val bgActive = R.drawable.bg_tab_detail_active
        val bgInactive = R.drawable.bg_tab_detail_inactive

        tabMeaning.setBackgroundResource(if (index == 0) bgActive else bgInactive)
        tabMeaning.setTextColor(if (index == 0) colorActive else colorInactive)

        tabSynAnt.setBackgroundResource(if (index == 1) bgActive else bgInactive)
        tabSynAnt.setTextColor(if (index == 1) colorActive else colorInactive)

        tabCollocations.setBackgroundResource(if (index == 2) bgActive else bgInactive)
        tabCollocations.setTextColor(if (index == 2) colorActive else colorInactive)

        tabNotes.setBackgroundResource(if (index == 3) bgActive else bgInactive)
        tabNotes.setTextColor(if (index == 3) colorActive else colorInactive)

        layoutContentMeaning.visibility = if (index == 0) View.VISIBLE else View.GONE
        layoutContentSynAnt.visibility = if (index == 1) View.VISIBLE else View.GONE
        layoutContentCollocations.visibility = if (index == 2) View.VISIBLE else View.GONE
        layoutContentNotes.visibility = if (index == 3) View.VISIBLE else View.GONE
    }

    private fun playWordAudio(locale: Locale) {
        if (!isTtsReady || tts == null) {
            Toast.makeText(this, "Đang phát âm Offline: ${currentWord.word}", Toast.LENGTH_SHORT).show()
            return
        }
        tts?.language = locale
        tts?.speak(currentWord.word, TextToSpeech.QUEUE_FLUSH, null, "WORD_TTS")
    }

    private fun playText(text: String) {
        if (!isTtsReady || tts == null) {
            Toast.makeText(this, "Đang đọc câu: $text", Toast.LENGTH_SHORT).show()
            return
        }
        tts?.language = if (session.voiceAccent == "UK") Locale.UK else Locale.US
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "EX_TTS")
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val locale = if (session.voiceAccent == "UK") Locale.UK else Locale.US
            val result = tts?.setLanguage(locale)
            isTtsReady = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
