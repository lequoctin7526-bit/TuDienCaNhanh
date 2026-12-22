package com.example.eduprofile

import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.eduprofile.data.showAppNotice
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.eduprofile.data.AppDatabaseHelper
import com.example.eduprofile.data.OfflineSession
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.util.Locale

/**
 * Màn hình Thêm từ vựng mới (100% Offline) — Phần phụ trách của Lê Quốc Tín (`AddWordActivity.kt`).
 *
 * 1. Tổng quan & Kiến trúc dữ liệu:
 * - Thuộc bộ 3 màn hình cửa ngõ của Lê Quốc Tín (cùng [LoginActivity] và [RegisterActivity]).
 * - Kết nối SQLite cục bộ qua [AppDatabaseHelper.getInstance] (`cassavas_offline.db`, bảng `words` & `users`)
 *   và SharedPreferences qua [OfflineSession].
 * - Tuân thủ quy ước nhóm: `onCreate()` -> `setControl()` -> `setupWindowInsets()` -> `setEvent()`.
 *
 * 2. Chỗ lấy dữ liệu (ĐỌC):
 * - `intent.getStringExtra(EXTRA_PREFILL_WORD)`: nhận sẵn từ đang tra cứu nếu đi từ `LookupActivity` sang.
 * - `db.getWordByName(word)` (bảng `words`, gọi trong [validateAndSave]): kiểm tra từ đã có trong kho hay chưa để chống trùng.
 * - `session.currentUserEmail` và `session.voiceAccent` (SharedPreferences qua [OfflineSession]): lấy email người đóng góp
 *   và giọng đọc US/UK cho `TextToSpeech` phát âm thử từ đang nhập.
 *
 * 3. Chỗ ghi dữ liệu (GHI):
 * - `db.addWord(...)` (bảng `words` & cộng `word_count` ở bảng `users`, gọi trong [validateAndSave]): lưu từ vựng mới
 *   cùng phiên âm, loại từ, cấp độ CEFR, chủ đề, nghĩa, ví dụ, mẹo nhớ, từ đồng nghĩa, trái nghĩa và collocations.
 *
 * 4. Dữ liệu gốc (Seed) & Ghi chú kỹ thuật:
 * - Kho từ vựng seed sẵn (14 từ chi tiết + 16 từ mở rộng trong `seedInitialData`) là dữ liệu nền để `getWordByName`
 *   kiểm tra trùng lặp; đồng thời dữ liệu gốc có 3 từ trạng thái `PENDING` phục vụ hàng chờ duyệt ở `AdminCmsActivity`.
 * - `addWord()` khởi tạo thông số ôn tập SM-2 gồm `status = "NEW"`, `ease_factor = 2.5f`, `interval_days = 1`, `repetitions = 0`,
 *   đồng thời đặt `is_bookmarked = 1` và `is_in_notebook = 1` để từ xuất hiện ngay trong Sổ tay cá nhân.
 * - Thực tế code hiện tại truyền cứng `contributedToSystem = false`, nên `approval_status` là `"APPROVED"` và từ vào thẳng
 *   sổ tay của người thêm mà không qua hàng chờ `PENDING` của Admin; cơ chế `PENDING` đã có sẵn ở lớp dữ liệu/Admin CMS để bật lại khi cần.
 */
class AddWordActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var mainRoot: View
    private lateinit var btnBack: FrameLayout
    private lateinit var tvTitle: TextView
    private lateinit var tvSubtitle: TextView
    private lateinit var btnSaveTop: TextView
    private lateinit var btnSubmitWord: AppCompatButton
    private lateinit var btnDeleteWord: AppCompatButton

    // Ô nhập liệu từ vựng, phiên âm và các trường mở rộng
    private lateinit var tilWord: TextInputLayout
    private lateinit var etWord: TextInputEditText
    private lateinit var btnSpeakWord: FrameLayout
    private lateinit var tilPhonetic: TextInputLayout
    private lateinit var etPhonetic: TextInputEditText

    // Chip chọn loại từ (Danh từ, Động từ, Tính từ, ...)
    private lateinit var chipPosNoun: TextView
    private lateinit var chipPosVerb: TextView
    private lateinit var chipPosAdj: TextView
    private lateinit var chipPosAdv: TextView
    private lateinit var chipPosIdiom: TextView

    // Chip chọn cấp độ CEFR (A, B, C)
    private lateinit var chipLevelA: TextView
    private lateinit var chipLevelB: TextView
    private lateinit var chipLevelC: TextView

    // Ngữ nghĩa, ví dụ, mẹo ghi nhớ và từ liên quan
    private lateinit var tilMeaning: TextInputLayout
    private lateinit var etMeaning: TextInputEditText
    private lateinit var tilExample: TextInputLayout
    private lateinit var etExample: TextInputEditText
    private lateinit var tilMnemonic: TextInputLayout
    private lateinit var etMnemonic: TextInputEditText
    private lateinit var tilSynonyms: TextInputLayout
    private lateinit var etSynonyms: TextInputEditText
    private lateinit var tilAntonyms: TextInputLayout
    private lateinit var etAntonyms: TextInputEditText
    private lateinit var tilCollocations: TextInputLayout
    private lateinit var etCollocations: TextInputEditText

    // Thẻ chọn chủ đề lưu từ
    private lateinit var cardTopicIT: LinearLayout
    private lateinit var cardTopicComm: LinearLayout
    private lateinit var cardTopicIELTS: LinearLayout
    private lateinit var cardTopicIdioms: LinearLayout

    private lateinit var db: AppDatabaseHelper
    private lateinit var session: OfflineSession

    private var selectedPos = "Danh từ"
    private var selectedLevel = "C1 - C2"
    private var selectedTopic = "IELTS Academic"
    private var editingWord: AppDatabaseHelper.WordRecord? = null

    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    /** Khởi tạo màn hình, kết nối SQLite/SharedPreferences và khởi tạo TextToSpeech. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_add_word)

        // Kết nối SQLite (bảng `words` & `users`) và đọc cài đặt giọng đọc US/UK từ OfflineSession
        db = AppDatabaseHelper.getInstance(this)
        session = OfflineSession(this)

        setControl()
        setupWindowInsets()
        setEvent()

        tts = TextToSpeech(this, this)
    }

    /** Ánh xạ toàn bộ View từ `activity_add_word.xml` và nhận sẵn từ cần thêm qua `EXTRA_PREFILL_WORD` (nếu có). */
    private fun setControl() {
        mainRoot = findViewById(R.id.main)
        btnBack = findViewById(R.id.btnBack)
        tvTitle = findViewById(R.id.tvTitle)
        tvSubtitle = findViewById(R.id.tvSubtitle)
        btnSaveTop = findViewById(R.id.btnSaveTop)
        btnSubmitWord = findViewById(R.id.btnSubmitWord)
        btnDeleteWord = findViewById(R.id.btnDeleteWord)

        tilWord = findViewById(R.id.tilWord)
        etWord = findViewById(R.id.etWord)
        btnSpeakWord = findViewById(R.id.btnSpeakWord)
        tilPhonetic = findViewById(R.id.tilPhonetic)
        etPhonetic = findViewById(R.id.etPhonetic)

        chipPosNoun = findViewById(R.id.chipPosNoun)
        chipPosVerb = findViewById(R.id.chipPosVerb)
        chipPosAdj = findViewById(R.id.chipPosAdj)
        chipPosAdv = findViewById(R.id.chipPosAdv)
        chipPosIdiom = findViewById(R.id.chipPosIdiom)

        chipLevelA = findViewById(R.id.chipLevelA)
        chipLevelB = findViewById(R.id.chipLevelB)
        chipLevelC = findViewById(R.id.chipLevelC)

        tilMeaning = findViewById(R.id.tilMeaning)
        etMeaning = findViewById(R.id.etMeaning)
        tilExample = findViewById(R.id.tilExample)
        etExample = findViewById(R.id.etExample)
        tilMnemonic = findViewById(R.id.tilMnemonic)
        etMnemonic = findViewById(R.id.etMnemonic)
        tilSynonyms = findViewById(R.id.tilSynonyms)
        etSynonyms = findViewById(R.id.etSynonyms)
        tilAntonyms = findViewById(R.id.tilAntonyms)
        etAntonyms = findViewById(R.id.etAntonyms)
        tilCollocations = findViewById(R.id.tilCollocations)
        etCollocations = findViewById(R.id.etCollocations)

        cardTopicIT = findViewById(R.id.cardTopicIT)
        cardTopicComm = findViewById(R.id.cardTopicComm)
        cardTopicIELTS = findViewById(R.id.cardTopicIELTS)
        cardTopicIdioms = findViewById(R.id.cardTopicIdioms)

        val prefillWord = intent.getStringExtra(EXTRA_PREFILL_WORD).orEmpty().trim()
        if (prefillWord.isNotEmpty()) {
            etWord.setText(prefillWord)
        }

        val editWordName = intent.getStringExtra(EXTRA_EDIT_WORD_NAME).orEmpty().trim()
        if (editWordName.isNotEmpty()) {
            editingWord = db.getWordByName(editWordName)
        }
    }

    companion object {
        const val EXTRA_PREFILL_WORD = "EXTRA_PREFILL_WORD"
        const val EXTRA_EDIT_WORD_NAME = "EXTRA_EDIT_WORD_NAME"
        const val EXTRA_DELETED = "EXTRA_DELETED"
    }

    /** Thiết lập khoảng đệm cho thanh trạng thái và thanh điều hướng hệ thống. */
    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(mainRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }

    /**
     * Gán sự kiện cho các thành phần tương tác:
     * - `btnBack`: đóng màn hình, quay về màn hình trước.
     * - `btnSpeakWord`: phát âm thử từ đang nhập bằng `TextToSpeech` offline (giọng US/UK đọc từ `session.voiceAccent`).
     * - `posChips`: chọn loại từ (`Danh từ`, `Động từ`, `Tính từ`, `Trạng từ`, `Idiom`).
     * - `levelChips`: chọn cấp độ CEFR (`A`, `B`, `C`).
     * - `topics`: chọn chủ đề lưu từ (`Chuyên ngành IT`, `Giao tiếp hàng ngày`, `IELTS Academic`, `Idioms & Phrasal`).
     * - `btnSaveTop` và `btnSubmitWord`: cùng gọi [validateAndSave] để kiểm tra và lưu vào SQLite.
     */
    private fun setEvent() {
        btnBack.setOnClickListener {
            finish()
        }

        btnSpeakWord.setOnClickListener {
            val text = etWord.text?.toString()?.trim()
            if (!text.isNullOrEmpty()) {
                if (isTtsReady && tts != null) {
                    tts?.language = if (session.voiceAccent == "UK") Locale.UK else Locale.US
                    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "AddWordTTS")
                } else {
                    showAppNotice("Phát âm Offline: $text")
                }
            } else {
                showAppNotice("Nhập từ vựng tiếng Anh để nghe phát âm")
            }
        }

        // Chọn loại từ (Part of speech)
        val posChips = listOf(chipPosNoun, chipPosVerb, chipPosAdj, chipPosAdv, chipPosIdiom)
        posChips.forEach { chip ->
            chip.setOnClickListener {
                selectedPos = chip.text.toString()
                posChips.forEach { c ->
                    if (c == chip) {
                        c.setBackgroundResource(R.drawable.bg_chip_purple)
                        c.setTextColor(ContextCompat.getColor(this, R.color.white))
                    } else {
                        c.setBackgroundResource(R.drawable.bg_chip_white)
                        c.setTextColor(ContextCompat.getColor(this, R.color.text_primary))
                    }
                }
            }
        }

        // Chọn cấp độ CEFR
        val levelChips = listOf(chipLevelA, chipLevelB, chipLevelC)
        levelChips.forEach { chip ->
            chip.setOnClickListener {
                selectedLevel = chip.text.toString()
                levelChips.forEach { c ->
                    if (c == chip) {
                        c.setBackgroundResource(R.drawable.bg_chip_purple)
                        c.setTextColor(ContextCompat.getColor(this, R.color.white))
                    } else {
                        c.setBackgroundResource(R.drawable.bg_chip_white)
                        c.setTextColor(ContextCompat.getColor(this, R.color.text_primary))
                    }
                }
            }
        }

        // Chọn chủ đề lưu vào sổ tay
        val topics = mapOf(
            cardTopicIT to "Chuyên ngành IT",
            cardTopicComm to "Giao tiếp hàng ngày",
            cardTopicIELTS to "IELTS Academic",
            cardTopicIdioms to "Idioms & Phrasal"
        )

        topics.forEach { (card, name) ->
            card.setOnClickListener {
                selectedTopic = name
                topics.forEach { (c, _) ->
                    if (c == card) {
                        c.setBackgroundResource(R.drawable.bg_topic_card_selected)
                        val tv = c.getChildAt(1) as? TextView
                        tv?.setTextColor(ContextCompat.getColor(this, R.color.primary_purple))
                    } else {
                        c.setBackgroundResource(R.drawable.bg_topic_card)
                        val tv = c.getChildAt(1) as? TextView
                        tv?.setTextColor(ContextCompat.getColor(this, R.color.text_primary))
                    }
                }
            }
        }

        btnSaveTop.setOnClickListener {
            validateAndSave()
        }

        btnSubmitWord.setOnClickListener {
            validateAndSave()
        }

        btnDeleteWord.setOnClickListener {
            confirmAndDeleteWord()
        }

        // Nếu mở ở chế độ Chỉnh sửa từ vựng, điền sẵn toàn bộ dữ liệu hiện tại
        editingWord?.let { w ->
            tvTitle.text = "Chỉnh sửa từ vựng"
            tvSubtitle.text = "Cập nhật hoặc xóa từ vựng khỏi Sổ tay Offline"
            btnSubmitWord.text = "Lưu thay đổi"
            btnDeleteWord.visibility = View.VISIBLE

            etWord.setText(w.word)
            etPhonetic.setText(w.phonetic)
            etMeaning.setText(w.meaning)
            etExample.setText(w.exampleEn)
            etMnemonic.setText(w.mnemonic)
            etSynonyms.setText(w.synonyms.joinToString(", "))
            etAntonyms.setText(w.antonyms.joinToString(", "))
            etCollocations.setText(w.collocations.joinToString(", "))

            val matchingPos = posChips.firstOrNull { it.text.toString().equals(w.pos, ignoreCase = true) }
            matchingPos?.performClick()

            val matchingLevel = levelChips.firstOrNull { it.text.toString().startsWith(w.cefr, ignoreCase = true) }
            matchingLevel?.performClick()

            val matchingTopic = topics.entries.firstOrNull { it.value.equals(w.topic, ignoreCase = true) }?.key
            matchingTopic?.performClick()
        }
    }

    /** Hiển thị hộp thoại xác nhận và xóa từ vựng đang chỉnh sửa khỏi SQLite. */
    private fun confirmAndDeleteWord() {
        val w = editingWord ?: return
        MaterialAlertDialogBuilder(this)
            .setTitle("Xóa từ vựng")
            .setMessage("Bạn có chắc chắn muốn xóa từ \"${w.word}\" khỏi Sổ tay Offline?")
            .setPositiveButton("Xóa") { _, _ ->
                if (db.deleteWord(w.id)) {
                    setResult(RESULT_OK, Intent().putExtra(EXTRA_DELETED, true))
                    showAppNotice("Đã xóa từ \"${w.word}\" khỏi Sổ tay Offline")
                    finish()
                } else {
                    showAppNotice("Không thể xóa từ vựng này!")
                }
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    /**
     * Kiểm tra dữ liệu và lưu từ vựng mới vào SQLite:
     * 1. Kiểm tra bắt buộc nhập Từ tiếng Anh (`etWord`) và Ngữ nghĩa (`etMeaning`); các trường khác là tùy chọn.
     * 2. Chuẩn hóa danh sách collocations theo định dạng phân tách bởi dấu `|` trước khi lưu.
     * 3. ĐỌC bảng `words` qua `db.getWordByName(word)` để chống trùng từ đã có trong kho dữ liệu Offline.
     * 4. GHI bản ghi mới qua `db.addWord(...)` (SM-2 khởi tạo: `NEW`, `ease_factor=2.5f`, `interval_days=1`, `repetitions=0`,
     *    `is_bookmarked=1`, `is_in_notebook=1`; `contributedToSystem=false` -> `approval_status="APPROVED"`),
     *    đồng thời tăng `word_count` cho `session.currentUserEmail` trong bảng `users`.
     * 5. Đóng gói dữ liệu vào `Intent` trả về `RESULT_OK` để màn hình trước (`HomeActivity`/`NotebookActivity`/`LookupActivity`) cập nhật ngay.
     */
    private fun validateAndSave() {
        val word = etWord.text?.toString()?.trim().orEmpty()
        val meaning = etMeaning.text?.toString()?.trim().orEmpty()
        val phonetic = etPhonetic.text?.toString()?.trim().orEmpty()
        val example = etExample.text?.toString()?.trim().orEmpty()
        val mnemonic = etMnemonic.text?.toString()?.trim().orEmpty()
        val synonyms = etSynonyms.text?.toString()?.trim().orEmpty()
        val antonyms = etAntonyms.text?.toString()?.trim().orEmpty()
        // Chuẩn hóa danh sách collocations phân tách bằng dấu '|' để lưu gọn trong SQLite
        val collocations = etCollocations.text?.toString()
            ?.split("|", ",", "\n")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.joinToString("|")
            .orEmpty()

        tilWord.error = null
        tilMeaning.error = null

        if (word.isEmpty()) {
            tilWord.error = getString(R.string.err_word_empty)
            etWord.requestFocus()
            showAppNotice(R.string.err_word_empty)
            return
        }

        if (meaning.isEmpty()) {
            tilMeaning.error = getString(R.string.err_meaning_empty)
            etMeaning.requestFocus()
            showAppNotice(R.string.err_meaning_empty)
            return
        }

        val cefrShort = selectedLevel.substringBefore(" ").ifEmpty { selectedLevel }
        val currentEditing = editingWord

        if (currentEditing != null) {
            val updated = db.updateWord(
                wordId = currentEditing.id,
                word = word,
                phonetic = phonetic,
                pos = selectedPos,
                cefr = cefrShort,
                topic = selectedTopic,
                meaning = meaning,
                exampleEn = example,
                mnemonic = mnemonic,
                synonyms = synonyms,
                antonyms = antonyms,
                collocations = collocations
            )
            if (!updated) {
                val dupMsg = getString(R.string.err_word_duplicate, word)
                tilWord.error = dupMsg
                etWord.requestFocus()
                showAppNotice(dupMsg)
                return
            }

            val resultIntent = Intent().apply {
                putExtra("WORD", word)
                putExtra("MEANING", meaning)
                putExtra("PHONETIC", phonetic)
                putExtra("POS", selectedPos)
                putExtra("LEVEL", selectedLevel)
                putExtra("TOPIC", selectedTopic)
                putExtra("EXAMPLE", example)
                putExtra("MNEMONIC", mnemonic)
            }
            setResult(RESULT_OK, resultIntent)
            showAppNotice("Đã cập nhật từ \"$word\" trong Sổ tay Offline!", longDuration = true)
            finish()
            return
        }

        // ĐỌC bảng `words` qua getWordByName: kiểm tra trùng lặp từ vựng trong kho SQLite trước khi thêm mới
        val existingWord = db.getWordByName(word)
        if (existingWord != null) {
            val dupMsg = getString(R.string.err_word_duplicate, existingWord.word)
            tilWord.error = dupMsg
            etWord.requestFocus()
            showAppNotice(dupMsg)
            return
        }

        // GHI từ mới vào bảng `words` (trạng thái SM-2 khởi tạo, is_in_notebook=1, is_bookmarked=1) & cộng word_count ở bảng `users`.
        // Lưu ý: contributedToSystem hiện truyền cứng false -> approval_status="APPROVED" (vào thẳng sổ tay, không qua hàng chờ PENDING của Admin).

        val rowId = db.addWord(
            word = word,
            phonetic = phonetic,
            pos = selectedPos,
            cefr = cefrShort,
            topic = selectedTopic,
            meaning = meaning,
            exampleEn = example,
            mnemonic = mnemonic,
            contributedToSystem = false,
            contributorEmail = session.currentUserEmail,
            synonyms = synonyms,
            antonyms = antonyms,
            collocations = collocations
        )

        if (rowId == -1L) {
            showAppNotice("Không thể lưu từ vựng vào SQLite!")
            return
        }

        val resultIntent = Intent().apply {
            putExtra("WORD", word)
            putExtra("MEANING", meaning)
            putExtra("PHONETIC", phonetic)
            putExtra("POS", selectedPos)
            putExtra("LEVEL", selectedLevel)
            putExtra("TOPIC", selectedTopic)
            putExtra("EXAMPLE", example)
            putExtra("MNEMONIC", mnemonic)
            putExtra("CONTRIBUTED", false)
        }

        setResult(RESULT_OK, resultIntent)
        val successMsg = "Đã lưu từ \"$word\" ($selectedPos) vào Sổ tay \"$selectedTopic\" (Offline)!"
        showAppNotice(successMsg, longDuration = true)

        finish()
    }

    /** Callback khi engine TextToSpeech khởi tạo xong; thiết lập giọng US hoặc UK từ [OfflineSession]. */
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val locale = if (session.voiceAccent == "UK") Locale.UK else Locale.US
            val result = tts?.setLanguage(locale)
            isTtsReady = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    /** Dừng và giải phóng tài nguyên TextToSpeech khi hủy Activity. */
    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

