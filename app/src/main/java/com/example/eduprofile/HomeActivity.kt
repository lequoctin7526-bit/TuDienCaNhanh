package com.example.eduprofile

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.speech.tts.TextToSpeech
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
import com.example.eduprofile.data.ProfileMediaHelper
import java.util.Locale

/**
 * Màn hình Trang chủ (Home) của ứng dụng từ điển Offline.
 *
 * Chức năng chính:
 * - Đọc thông tin người dùng, mục tiêu ngày và "Từ của ngày" (Word of the Day) từ SQLite ([AppDatabaseHelper])
 *   kết hợp phiên đăng nhập cục bộ ([OfflineSession] - SharedPreferences).
 * - Hỗ trợ tìm kiếm nhanh, chuyển tab bộ từ điển, mở quét Camera (xin quyền `CAMERA`),
 *   phát âm Offline qua Android [TextToSpeech] (TTS) và điều hướng các tính năng học tập.
 */
class HomeActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var mainRoot: View
    private lateinit var bottomNavContainer: LinearLayout

    private lateinit var btnMenu: FrameLayout
    private lateinit var tvGreeting: TextView
    private lateinit var tvGreetingSub: TextView
    private lateinit var ivUserAvatar: ImageView

    // Dictionary tabs
    private lateinit var tabDictAll: LinearLayout
    private lateinit var ivTabDictAll: ImageView
    private lateinit var tvTabDictAll: TextView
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
    private lateinit var tvWotdWord: TextView
    private lateinit var tvWotdPhonetic: TextView
    private lateinit var tvWotdMeaning: TextView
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

    private lateinit var db: AppDatabaseHelper
    private lateinit var session: OfflineSession
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var wotdWord = "Serendipity"
    private var isWotdBookmarked = true

    // Launcher xin quyền Camera: lưu trạng thái vào OfflineSession (SharedPreferences) và mở CameraScannerActivity nếu được cấp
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

    /**
     * Khởi tạo giao diện, kết nối SQLite ([AppDatabaseHelper]), phiên [OfflineSession] và engine TTS.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_home)

        db = AppDatabaseHelper.getInstance(this)
        session = OfflineSession(this)

        setControl()
        setupWindowInsets()
        setEvent()
        selectDictionaryTab(0, showToast = false)
        refreshOfflineData()

        tts = TextToSpeech(this, this)
    }

    /**
     * Làm mới dữ liệu trang chủ mỗi khi quay lại màn hình (ví dụ sau khi thêm từ, ôn tập hoặc sửa hồ sơ).
     */
    override fun onResume() {
        super.onResume()
        refreshOfflineData()
    }

    /**
     * Ánh xạ các thành phần giao diện từ layout `activity_home`.
     */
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
        tvWotdWord = findViewById(R.id.tvWotdWord)
        tvWotdPhonetic = findViewById(R.id.tvWotdPhonetic)
        tvWotdMeaning = findViewById(R.id.tvWotdMeaning)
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

    /**
     * Cấu hình Edge-to-Edge và căn lề theo system bars cho thanh điều hướng nổi phía dưới.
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
     * Làm mới dữ liệu trang chủ từ SQLite và SharedPreferences ([OfflineSession]):
     * - Hiển thị tên, avatar, tổng số từ trong sổ tay và mục tiêu hàng ngày.
     * - Nạp "Từ của ngày" (Word of the Day) cùng trạng thái bookmark hiện tại.
     */
    private fun refreshOfflineData() {
        // Đọc thông tin người dùng hiện tại từ SQLite (fallback về OfflineSession nếu chưa có)
        val user = db.getUserByEmail(session.currentUserEmail)
        val displayName = user?.fullname ?: session.currentUserName
        val dailyGoal = user?.dailyGoal ?: 20
        val totalWords = db.getNotebookWordCount()
        tvGreeting.text = "Xin chào, $displayName 👋"
        tvGreetingSub.text = "Offline SQLite • $totalWords từ trong kho • Mục tiêu $dailyGoal từ/ngày"
        ProfileMediaHelper.applyAvatar(ivUserAvatar, user?.avatarPath.orEmpty())

        // Nạp "Từ của ngày" từ SQLite và cập nhật giao diện thẻ WOTD
        val wotd = db.getWordOfTheDay()
        if (wotd != null) {
            wotdWord = wotd.word
            isWotdBookmarked = wotd.isBookmarked
            tvWotdWord.text = wotd.word
            tvWotdPhonetic.text = "${wotd.phonetic} • ${wotd.pos}"
            tvWotdMeaning.text = wotd.meaning
            btnBookmarkWotd.setImageResource(
                if (isWotdBookmarked) R.drawable.ic_bookmark_gold else R.drawable.ic_bookmark_white
            )
        }
    }

    /**
     * Gán sự kiện tương tác cho menu, tab từ điển, tìm kiếm, quick actions, TTS, bookmark và bottom navigation.
     */
    private fun setEvent() {
        btnMenu.setOnClickListener {
            startActivity(Intent(this, MenuActivity::class.java))
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.slide_in_left, R.anim.stay)
        }

        ivUserAvatar.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }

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
            showAppNotice("Tính năng nhận diện giọng nói đang dùng bộ từ điển Offline")
        }

        // Yêu cầu quyền Camera trước khi mở màn hình quét từ
        btnCameraSearch.setOnClickListener {
            CameraPermissionHelper.requestCameraAndOpenScanner(this, session, requestCameraPermission)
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

        // Audio pronunciation (Offline Android TTS)
        btnAudioUS.setOnClickListener {
            speakWord(wotdWord, Locale.US)
        }

        btnAudioUK.setOnClickListener {
            speakWord(wotdWord, Locale.UK)
        }

        // Bookmark toggle persisted in SQLite
        // Đảo trạng thái lưu từ của ngày và ghi xuống SQLite
        btnBookmarkWotd.setOnClickListener {
            isWotdBookmarked = !isWotdBookmarked
            db.updateWordBookmarkByName(wotdWord, isWotdBookmarked)
            if (isWotdBookmarked) {
                btnBookmarkWotd.setImageResource(R.drawable.ic_bookmark_gold)
                showAppNotice("Đã lưu '$wotdWord' vào Sổ tay Offline")
            } else {
                btnBookmarkWotd.setImageResource(R.drawable.ic_bookmark_white)
                showAppNotice("Đã bỏ lưu khỏi Sổ tay")
            }
        }

        // Click Word of the day -> Open WordDetailActivity
        cardWotd.setOnClickListener {
            val intent = Intent(this, WordDetailActivity::class.java).apply {
                putExtra("EXTRA_WORD", wotdWord)
            }
            startActivity(intent)
        }

        // Bottom Navigation
        navHome.setOnClickListener {
            MotionHelper.playTabTapPulse(it)
            showAppNotice("Đang ở Trang chủ (Offline SQLite)")
        }

        navLookup.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, LookupActivity::class.java), 0, 1, finishCurrent = false)
        }

        navNotebook.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, NotebookActivity::class.java), 0, 2, finishCurrent = false)
        }

        navSRS.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, FlashcardActivity::class.java), 0, 3, finishCurrent = false)
        }

        navStats.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, StatsActivity::class.java), 0, 4, finishCurrent = false)
        }

        navAccount.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, ProfileActivity::class.java), 0, 5, finishCurrent = false)
        }
    }

    /**
     * Cập nhật trạng thái chọn cho các tab bộ từ điển (Tất cả, Anh-Việt, Nhật-Việt, Hàn-Việt).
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
                1 -> "Từ điển Anh - Việt (Offline)"
                2 -> "Từ điển Nhật - Việt (Offline)"
                3 -> "Từ điển Hàn - Việt (Offline)"
                else -> "Tất cả bộ từ điển Offline"
            }
            showAppNotice("Đã chọn: $label")
        }
    }

    /**
     * Lưu từ khóa vào lịch sử tìm kiếm trong SQLite và chuyển sang [LookupActivity] để hiển thị kết quả.
     */
    private fun performSearch(query: String) {
        val q = query.trim()
        if (q.isNotEmpty()) {
            db.addSearchHistory(q)
            val intent = Intent(this, LookupActivity::class.java).apply {
                putExtra("EXTRA_QUERY", q)
            }
            startActivity(intent)
        } else {
            showAppNotice("Nhập từ khóa để tra cứu Offline")
        }
    }

    /**
     * Phát âm từ vựng bằng Android [TextToSpeech] theo giọng US hoặc UK.
     */
    private fun speakWord(word: String, locale: Locale) {
        if (isTtsReady && tts != null) {
            tts?.language = locale
            tts?.speak(word, TextToSpeech.QUEUE_FLUSH, null, "tts_$word")
        }
        showAppNotice("Phát âm Offline [${locale.country}]: $word")
    }

    /**
     * Callback khi [TextToSpeech] khởi tạo xong; thiết lập giọng mặc định đọc từ [OfflineSession.voiceAccent].
     */
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val defaultLocale = if (session.voiceAccent == "UK") Locale.UK else Locale.US
            val result = tts?.setLanguage(defaultLocale)
            isTtsReady = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    /**
     * Giải phóng tài nguyên [TextToSpeech] khi Activity bị hủy.
     */
    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
