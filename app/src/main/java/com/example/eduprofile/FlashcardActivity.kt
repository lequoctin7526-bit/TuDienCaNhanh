package com.example.eduprofile

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.example.eduprofile.data.showAppNotice
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.cardview.widget.CardView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.eduprofile.data.AppDatabaseHelper
import com.example.eduprofile.data.FloatingBottomNavHelper
import com.example.eduprofile.data.MotionHelper
import com.example.eduprofile.data.OfflineSession
import java.util.Locale

/**
 * Màn hình Ôn tập Flashcard 3D theo thuật toán lặp lại ngắt quãng SM-2 (100% Offline):
 * - Đọc danh sách từ vựng từ SQLite ([AppDatabaseHelper.getNotebookWords]).
 * - Hiển thị thẻ lật 3D hai mặt (mặt trước: từ/phiên âm/loại từ; mặt sau: nghĩa/ví dụ/mẹo nhớ/thông số SM-2).
 * - Tính toán hệ số dễ (Ease Factor), số lần ôn và lưu tiến độ SM-2 + điểm XP vào SQLite khi người dùng đánh giá mức độ nhớ.
 * - Hỗ trợ phát âm bằng `TextToSpeech` theo giọng US/UK lưu trong [OfflineSession].
 */
class FlashcardActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    /** Mô hình dữ liệu một thẻ Flashcard kèm các thông số thuật toán SM-2. */
    data class FlashcardItem(
        val id: Int,
        val word: String,
        val phonetic: String,
        val pos: String,
        val cefr: String,
        val topic: String,
        val meaning: String,
        val exampleEn: String,
        val exampleVi: String,
        val mnemonic: String,
        var easeFactor: Float = 2.5f,
        var intervalDays: Int = 1,
        var repetitions: Int = 0,
        var isBookmarked: Boolean = false
    )

    // Giao diện - Tiêu đề & Thanh tiến độ
    private lateinit var mainRoot: View
    private lateinit var bottomNavContainer: LinearLayout
    private lateinit var btnBack: FrameLayout
    private lateinit var btnShuffle: FrameLayout
    private lateinit var tabModeFlashcard: LinearLayout
    private lateinit var tabModeQuiz: LinearLayout
    private lateinit var tvCardCounter: TextView
    private lateinit var tvQueueRemaining: TextView
    private lateinit var progressBarSession: ProgressBar

    // Giao diện - Khung thẻ 3D
    private lateinit var cardContainer: FrameLayout
    private lateinit var cardFront: CardView
    private lateinit var cardBack: CardView
    private lateinit var cardCompletion: CardView

    // Giao diện mặt trước thẻ
    private lateinit var badgePosFront: TextView
    private lateinit var badgeCefrFront: TextView
    private lateinit var badgeTopicFront: TextView
    private lateinit var btnBookmarkFront: ImageView
    private lateinit var tvWordFront: TextView
    private lateinit var tvPhoneticFront: TextView
    private lateinit var btnSpeakFront: LinearLayout

    // Giao diện mặt sau thẻ
    private lateinit var tvWordBack: TextView
    private lateinit var tvPhoneticBack: TextView
    private lateinit var btnSpeakBack: FrameLayout
    private lateinit var tvMeaningBack: TextView
    private lateinit var tvExampleEnBack: TextView
    private lateinit var tvExampleViBack: TextView
    private lateinit var tvMnemonicBack: TextView
    private lateinit var tvSrsStatsBack: TextView

    // Giao diện các nút đánh giá mức độ nhớ (SM-2)
    private lateinit var ratingPrompt: TextView
    private lateinit var layoutRatingSection: LinearLayout
    private lateinit var btnRatingAgain: LinearLayout
    private lateinit var btnRatingHard: LinearLayout
    private lateinit var btnRatingGood: LinearLayout
    private lateinit var btnRatingEasy: LinearLayout

    // Giao diện màn hình hoàn thành phiên ôn tập
    private lateinit var btnRestartSession: AppCompatButton
    private lateinit var btnBackHome: AppCompatButton

    // Thanh điều hướng dưới cùng
    private lateinit var navHome: LinearLayout
    private lateinit var navLookup: LinearLayout
    private lateinit var navNotebook: LinearLayout
    private lateinit var navSRS: LinearLayout
    private lateinit var navStats: LinearLayout
    private lateinit var navAccount: LinearLayout

    // Dữ liệu & Trạng thái phiên học
    private lateinit var db: AppDatabaseHelper
    private lateinit var session: OfflineSession
    private val flashcardList = ArrayList<FlashcardItem>()
    private var currentIndex = 0
    private var isFlipped = false
    private var isAnimating = false
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    /** Khởi tạo màn hình, nạp dữ liệu từ SQLite, thiết lập animation 3D và TextToSpeech. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_flashcard)

        db = AppDatabaseHelper.getInstance(this)
        session = OfflineSession(this)

        initData()
        setControl()
        setupWindowInsets()
        setEvent()
        setupCameraDistance()

        tts = TextToSpeech(this, this)

        showCard(currentIndex)
    }

    /** Đọc danh sách từ vựng trong sổ tay từ SQLite và chuyển đổi thành danh sách [FlashcardItem]. */
    private fun initData() {
        flashcardList.clear()
        val words = db.getNotebookWords()
        words.forEach { w ->
            flashcardList.add(
                FlashcardItem(
                    id = w.id,
                    word = w.word,
                    phonetic = w.phonetic,
                    pos = w.pos,
                    cefr = w.cefr,
                    topic = w.topic,
                    meaning = w.meaning,
                    exampleEn = if (w.exampleEn.isNotEmpty()) "\"${w.exampleEn}\"" else "\"${w.word}\"",
                    exampleVi = if (w.exampleVi.isNotEmpty()) "→ ${w.exampleVi}" else "→ Từ vựng cá nhân lưu Offline.",
                    mnemonic = w.mnemonic.ifEmpty { "Mẹo nhớ: Chưa có ghi chú." },
                    easeFactor = w.easeFactor,
                    intervalDays = w.intervalDays,
                    repetitions = w.repetitions,
                    isBookmarked = w.isBookmarked
                )
            )
        }
    }

    /** Ánh xạ các View từ layout `activity_flashcard.xml` và đặt giá trị tối đa cho thanh tiến độ. */
    private fun setControl() {
        mainRoot = findViewById(R.id.mainFlashcard)
        bottomNavContainer = findViewById(R.id.bottomNavContainer)
        btnBack = findViewById(R.id.btnBack)
        btnShuffle = findViewById(R.id.btnShuffle)
        tabModeFlashcard = findViewById(R.id.tabModeFlashcard)
        tabModeQuiz = findViewById(R.id.tabModeQuiz)
        tvCardCounter = findViewById(R.id.tvCardCounter)
        tvQueueRemaining = findViewById(R.id.tvQueueRemaining)
        progressBarSession = findViewById(R.id.progressBarSession)

        cardContainer = findViewById(R.id.cardContainer)
        cardFront = findViewById(R.id.cardFront)
        cardBack = findViewById(R.id.cardBack)
        cardCompletion = findViewById(R.id.cardCompletion)

        badgePosFront = findViewById(R.id.badgePosFront)
        badgeCefrFront = findViewById(R.id.badgeCefrFront)
        badgeTopicFront = findViewById(R.id.badgeTopicFront)
        btnBookmarkFront = findViewById(R.id.btnBookmarkFront)
        tvWordFront = findViewById(R.id.tvWordFront)
        tvPhoneticFront = findViewById(R.id.tvPhoneticFront)
        btnSpeakFront = findViewById(R.id.btnSpeakFront)

        tvWordBack = findViewById(R.id.tvWordBack)
        tvPhoneticBack = findViewById(R.id.tvPhoneticBack)
        btnSpeakBack = findViewById(R.id.btnSpeakBack)
        tvMeaningBack = findViewById(R.id.tvMeaningBack)
        tvExampleEnBack = findViewById(R.id.tvExampleEnBack)
        tvExampleViBack = findViewById(R.id.tvExampleViBack)
        tvMnemonicBack = findViewById(R.id.tvMnemonicBack)
        tvSrsStatsBack = findViewById(R.id.tvSrsStatsBack)

        ratingPrompt = findViewById(R.id.ratingPrompt)
        layoutRatingSection = findViewById(R.id.layoutRatingSection)
        btnRatingAgain = findViewById(R.id.btnRatingAgain)
        btnRatingHard = findViewById(R.id.btnRatingHard)
        btnRatingGood = findViewById(R.id.btnRatingGood)
        btnRatingEasy = findViewById(R.id.btnRatingEasy)

        btnRestartSession = findViewById(R.id.btnRestartSession)
        btnBackHome = findViewById(R.id.btnBackHome)

        navHome = findViewById(R.id.navHome)
        navLookup = findViewById(R.id.navLookup)
        navNotebook = findViewById(R.id.navNotebook)
        navSRS = findViewById(R.id.navSRS)
        navStats = findViewById(R.id.navStats)
        navAccount = findViewById(R.id.navAccount)

        progressBarSession.max = maxOf(1, flashcardList.size)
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

    /** Tăng khoảng cách camera trục Z để hiệu ứng xoay 3D (`rotationY`) khi lật thẻ không bị méo. */
    private fun setupCameraDistance() {
        val scale = resources.displayMetrics.density
        cardFront.cameraDistance = 8000f * scale
        cardBack.cameraDistance = 8000f * scale
    }

    /** Gán sự kiện lật thẻ, xáo trộn, phát âm TTS, đánh dấu yêu thích, đánh giá SM-2 và điều hướng. */
    private fun setEvent() {
        btnBack.setOnClickListener { finish() }

        tabModeFlashcard.setOnClickListener {
            showAppNotice("Đang ở chế độ Flashcard 3D (Offline)")
        }

        tabModeQuiz.setOnClickListener {
            startActivity(Intent(this, QuizActivity::class.java))
            finish()
        }

        btnShuffle.setOnClickListener {
            if (isAnimating || flashcardList.isEmpty()) return@setOnClickListener
            flashcardList.shuffle()
            resetToActiveDeck()
            showAppNotice("Đã xáo trộn thứ tự các thẻ Flashcard 3D!")
        }

        cardFront.setOnClickListener { flipCard3D() }
        cardBack.setOnClickListener { flipCard3D() }

        btnSpeakFront.setOnClickListener {
            if (currentIndex in flashcardList.indices) {
                speakWord(flashcardList[currentIndex].word)
            }
        }

        btnSpeakBack.setOnClickListener {
            if (currentIndex in flashcardList.indices) {
                speakWord(flashcardList[currentIndex].word)
            }
        }

        btnBookmarkFront.setOnClickListener {
            if (currentIndex !in flashcardList.indices) return@setOnClickListener
            val item = flashcardList[currentIndex]
            item.isBookmarked = !item.isBookmarked
            db.updateWordBookmark(item.id, item.isBookmarked)
            updateBookmarkIcon(item.isBookmarked)
            val msg = if (item.isBookmarked) "Đã lưu vào SQLite yêu thích" else "Đã bỏ đánh dấu"
            showAppNotice(msg)
        }

        btnRatingAgain.setOnClickListener { handleRating(ratingScore = 1, intervalDays = 1) }
        btnRatingHard.setOnClickListener { handleRating(ratingScore = 3, intervalDays = 2) }
        btnRatingGood.setOnClickListener { handleRating(ratingScore = 4, intervalDays = 4) }
        btnRatingEasy.setOnClickListener { handleRating(ratingScore = 5, intervalDays = 7) }

        btnRestartSession.setOnClickListener {
            resetToActiveDeck()
        }

        btnBackHome.setOnClickListener {
            finish()
        }

        navHome.setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            MotionHelper.navigateTab(this, intent, 3, 0)
        }

        navLookup.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, LookupActivity::class.java), 3, 1)
        }

        navNotebook.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, NotebookActivity::class.java), 3, 2)
        }

        navSRS.setOnClickListener {
            MotionHelper.playTabTapPulse(it)
            showAppNotice("Bạn đang trong phòng Ôn tập SRS (Flashcard 3D)")
        }

        navStats.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, StatsActivity::class.java), 3, 4)
        }

        navAccount.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, ProfileActivity::class.java), 3, 5)
        }
    }

    /** Đặt lại phiên ôn tập về thẻ đầu tiên và ẩn màn hình hoàn thành. */
    private fun resetToActiveDeck() {
        currentIndex = 0
        isFlipped = false
        cardCompletion.visibility = View.GONE
        cardContainer.visibility = View.VISIBLE
        ratingPrompt.visibility = View.VISIBLE
        layoutRatingSection.visibility = View.VISIBLE
        showCard(currentIndex)
    }

    /** Hiển thị thông tin của thẻ tại vị trí [index] và đặt lại trạng thái về mặt trước. */
    private fun showCard(index: Int) {
        if (flashcardList.isEmpty()) {
            showCompletionState()
            return
        }
        if (index < 0 || index >= flashcardList.size) return

        val item = flashcardList[index]

        tvCardCounter.text = "Thẻ ${index + 1} / ${flashcardList.size}"
        val remaining = flashcardList.size - index
        tvQueueRemaining.text = "$remaining từ cần ôn"
        progressBarSession.progress = index + 1

        isFlipped = false
        cardFront.animate().cancel()
        cardBack.animate().cancel()

        cardFront.visibility = View.VISIBLE
        cardFront.alpha = 1f
        cardFront.rotationY = 0f
        cardFront.translationX = 0f

        cardBack.visibility = View.GONE
        cardBack.alpha = 1f
        cardBack.rotationY = 0f
        cardBack.translationX = 0f

        badgePosFront.text = item.pos
        badgeCefrFront.text = item.cefr
        badgeTopicFront.text = item.topic
        tvWordFront.text = item.word
        tvPhoneticFront.text = item.phonetic
        updateBookmarkIcon(item.isBookmarked)

        tvWordBack.text = item.word
        tvPhoneticBack.text = item.phonetic
        tvMeaningBack.text = item.meaning
        tvExampleEnBack.text = item.exampleEn
        tvExampleViBack.text = item.exampleVi
        tvMnemonicBack.text = item.mnemonic
        tvSrsStatsBack.text = "Lần ôn: ${item.repetitions} • Hệ số EF: ${String.format(Locale.US, "%.1f", item.easeFactor)} • Lặp lại: ${item.intervalDays} ngày"
    }

    /** Cập nhật biểu tượng đánh dấu yêu thích (vàng khi đã lưu, mặc định khi chưa lưu). */
    private fun updateBookmarkIcon(isBookmarked: Boolean) {
        if (isBookmarked) {
            btnBookmarkFront.setImageResource(R.drawable.ic_bookmark_gold)
        } else {
            btnBookmarkFront.setImageResource(R.drawable.ic_bookmark)
        }
    }

    /** Thực hiện hiệu ứng animation lật thẻ 3D quanh trục Y (2 pha: 0°→90° ẩn mặt cũ, -90°→0° hiện mặt mới). */
    private fun flipCard3D() {
        if (isAnimating) return
        isAnimating = true

        val halfDuration = 220L

        if (!isFlipped) {
            val animFrontOut = ObjectAnimator.ofFloat(cardFront, "rotationY", 0f, 90f).apply {
                duration = halfDuration
                interpolator = AccelerateInterpolator()
            }

            animFrontOut.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (isFinishing || isDestroyed) return
                    cardFront.visibility = View.GONE
                    cardBack.visibility = View.VISIBLE
                    cardBack.rotationY = -90f

                    val animBackIn = ObjectAnimator.ofFloat(cardBack, "rotationY", -90f, 0f).apply {
                        duration = halfDuration
                        interpolator = DecelerateInterpolator()
                    }
                    animBackIn.addListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            isFlipped = true
                            isAnimating = false
                        }
                    })
                    animBackIn.start()
                }
            })
            animFrontOut.start()
        } else {
            val animBackOut = ObjectAnimator.ofFloat(cardBack, "rotationY", 0f, 90f).apply {
                duration = halfDuration
                interpolator = AccelerateInterpolator()
            }

            animBackOut.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (isFinishing || isDestroyed) return
                    cardBack.visibility = View.GONE
                    cardFront.visibility = View.VISIBLE
                    cardFront.rotationY = -90f

                    val animFrontIn = ObjectAnimator.ofFloat(cardFront, "rotationY", -90f, 0f).apply {
                        duration = halfDuration
                        interpolator = DecelerateInterpolator()
                    }
                    animFrontIn.addListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            isFlipped = false
                            isAnimating = false
                        }
                    })
                    animFrontIn.start()
                }
            })
            animBackOut.start()
        }
    }

    /**
     * Xử lý đánh giá mức độ nhớ của người dùng theo thuật toán SM-2:
     * - Cập nhật `repetitions`, `intervalDays` và tính lại `easeFactor` (tối thiểu 1.3f).
     * - Lưu tiến độ SM-2 và cộng XP (+5 XP, +1 từ đã ôn) vào SQLite.
     * - Chạy animation trượt thẻ hiện tại sang trái và đưa thẻ tiếp theo vào.
     */
    private fun handleRating(ratingScore: Int, intervalDays: Int) {
        if (isAnimating || currentIndex !in flashcardList.indices) return

        val currentItem = flashcardList[currentIndex]
        currentItem.repetitions += 1
        currentItem.intervalDays = intervalDays

        // Tính hệ số dễ (Ease Factor) theo công thức SM-2, giới hạn dưới 1.3f
        val q = ratingScore
        val newEf = currentItem.easeFactor + (0.1f - (5 - q) * (0.08f + (5 - q) * 0.02f))
        currentItem.easeFactor = maxOf(1.3f, newEf)

        val newStatus = when {
            ratingScore >= 4 && currentItem.repetitions >= 3 -> "MASTERED"
            else -> "LEARNING"
        }

        // Lưu tiến độ SM-2 của từ và thống kê người dùng vào SQLite Offline
        db.updateWordSrs(
            wordId = currentItem.id,
            easeFactor = currentItem.easeFactor,
            intervalDays = currentItem.intervalDays,
            repetitions = currentItem.repetitions,
            status = newStatus
        )
        db.addUserProgress(session.currentUserEmail, xpDelta = 5, reviewedDelta = 1)

        val activeCard = if (isFlipped) cardBack else cardFront

        isAnimating = true
        activeCard.animate()
            .setListener(null)
            .translationX(-500f)
            .alpha(0f)
            .setDuration(200L)
            .withEndAction {
                if (isFinishing || isDestroyed) return@withEndAction
                activeCard.translationX = 0f
                activeCard.alpha = 1f

                currentIndex++
                if (currentIndex < flashcardList.size) {
                    showCard(currentIndex)
                    cardFront.translationX = 500f
                    cardFront.alpha = 0f
                    cardFront.animate()
                        .setListener(null)
                        .translationX(0f)
                        .alpha(1f)
                        .setDuration(220L)
                        .withEndAction {
                            isAnimating = false
                        }
                        .start()
                } else {
                    isAnimating = false
                    showCompletionState()
                }
            }
            .start()
    }

    /** Hiển thị trạng thái hoàn thành 100% phiên ôn tập và thông báo đã lưu SQLite. */
    private fun showCompletionState() {
        cardFront.visibility = View.GONE
        cardBack.visibility = View.GONE
        cardCompletion.visibility = View.VISIBLE
        ratingPrompt.visibility = View.GONE
        layoutRatingSection.visibility = View.GONE

        tvCardCounter.text = "Hoàn thành 100%"
        tvQueueRemaining.text = "0 từ còn lại"
        progressBarSession.progress = progressBarSession.max

        showAppNotice("Đã lưu tiến độ SM-2 vào SQLite Offline! 🎉", longDuration = true)
    }

    /** Phát âm từ vựng bằng TextToSpeech theo giọng US hoặc UK trong [OfflineSession]. */
    private fun speakWord(word: String) {
        if (isTtsReady && tts != null) {
            tts?.language = if (session.voiceAccent == "UK") Locale.UK else Locale.US
            tts?.speak(word, TextToSpeech.QUEUE_FLUSH, null, "FlashcardTTS")
        } else {
            showAppNotice("Đang phát âm Offline: $word")
        }
    }

    /** Callback khi engine TextToSpeech khởi tạo xong; thiết lập ngôn ngữ US/UK. */
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val locale = if (session.voiceAccent == "UK") Locale.UK else Locale.US
            val result = tts?.setLanguage(locale)
            isTtsReady = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    /** Hủy các animation đang chạy và giải phóng TextToSpeech khi đóng Activity. */
    override fun onDestroy() {
        cardFront.animate().cancel()
        cardBack.animate().cancel()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

