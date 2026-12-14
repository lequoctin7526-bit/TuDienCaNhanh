package com.example.eduprofile

import android.animation.ObjectAnimator
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.CycleInterpolator
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.eduprofile.data.AppDatabaseHelper
import com.example.eduprofile.data.OfflineSession
import java.util.Locale

class QuizActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    data class QuizQuestion(
        val id: Int,
        val word: String,
        val phonetic: String,
        val correctAnswerIndex: Int,
        val options: List<String>
    )

    // Header Views
    private lateinit var mainRoot: View
    private lateinit var bottomNavContainer: LinearLayout
    private lateinit var tvHeaderTitle: TextView
    private lateinit var tvHeaderSubtitle: TextView
    private lateinit var tabModeFlashcard: LinearLayout
    private lateinit var tabModeQuiz: LinearLayout
    private lateinit var progressBarSession: ProgressBar

    // Quiz Container & Target Word
    private lateinit var cardQuizContainer: CardView
    private lateinit var tvQuizBadgeScore: TextView
    private lateinit var tvQuestionWord: TextView
    private lateinit var tvQuestionPhonetic: TextView

    // 4 Option Cards
    private lateinit var layoutOption1: LinearLayout
    private lateinit var layoutOption2: LinearLayout
    private lateinit var layoutOption3: LinearLayout
    private lateinit var layoutOption4: LinearLayout

    private lateinit var tvOption1: TextView
    private lateinit var tvOption2: TextView
    private lateinit var tvOption3: TextView
    private lateinit var tvOption4: TextView

    // Completion Views
    private lateinit var cardCompletion: CardView
    private lateinit var tvFinalXP: TextView
    private lateinit var tvFinalAccuracy: TextView
    private lateinit var btnRestartQuiz: AppCompatButton
    private lateinit var btnBackHome: AppCompatButton

    // Bottom Navigation
    private lateinit var navHome: LinearLayout
    private lateinit var navLookup: LinearLayout
    private lateinit var navNotebook: LinearLayout
    private lateinit var navSRS: LinearLayout
    private lateinit var navStats: LinearLayout
    private lateinit var navAccount: LinearLayout

    // State & Data
    private lateinit var db: AppDatabaseHelper
    private lateinit var session: OfflineSession
    private val questionList = ArrayList<QuizQuestion>()
    private var currentIndex = 0
    private var scoreXP = 0
    private var correctCount = 0
    private var isAnswerSelected = false
    private val handler = Handler(Looper.getMainLooper())

    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_quiz)

        db = AppDatabaseHelper.getInstance(this)
        session = OfflineSession(this)

        setControl()
        setupWindowInsets()
        initData()
        setEvent()

        tts = TextToSpeech(this, this)

        loadQuestion(currentIndex)
    }

    private fun setControl() {
        mainRoot = findViewById(R.id.mainQuiz)
        bottomNavContainer = findViewById(R.id.bottomNavContainer)

        tvHeaderTitle = findViewById(R.id.tvHeaderTitle)
        tvHeaderSubtitle = findViewById(R.id.tvHeaderSubtitle)
        tabModeFlashcard = findViewById(R.id.tabModeFlashcard)
        tabModeQuiz = findViewById(R.id.tabModeQuiz)
        progressBarSession = findViewById(R.id.progressBarSession)

        cardQuizContainer = findViewById(R.id.cardQuizContainer)
        tvQuizBadgeScore = findViewById(R.id.tvQuizBadgeScore)
        tvQuestionWord = findViewById(R.id.tvQuestionWord)
        tvQuestionPhonetic = findViewById(R.id.tvQuestionPhonetic)

        layoutOption1 = findViewById(R.id.layoutOption1)
        layoutOption2 = findViewById(R.id.layoutOption2)
        layoutOption3 = findViewById(R.id.layoutOption3)
        layoutOption4 = findViewById(R.id.layoutOption4)

        tvOption1 = findViewById(R.id.tvOption1)
        tvOption2 = findViewById(R.id.tvOption2)
        tvOption3 = findViewById(R.id.tvOption3)
        tvOption4 = findViewById(R.id.tvOption4)

        cardCompletion = findViewById(R.id.cardCompletion)
        tvFinalXP = findViewById(R.id.tvFinalXP)
        tvFinalAccuracy = findViewById(R.id.tvFinalAccuracy)
        btnRestartQuiz = findViewById(R.id.btnRestartQuiz)
        btnBackHome = findViewById(R.id.btnBackHome)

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

    private fun initData() {
        questionList.clear()
        val allWords = db.getNotebookWords()
        if (allWords.size >= 4) {
            val selected = allWords.take(8)
            selected.forEach { target ->
                val distractors = allWords
                    .filter { it.id != target.id }
                    .shuffled()
                    .take(3)
                    .map { it.meaning }
                val options = (distractors + target.meaning).shuffled()
                val correctIdx = options.indexOf(target.meaning)
                questionList.add(
                    QuizQuestion(
                        id = target.id,
                        word = target.word,
                        phonetic = target.phonetic,
                        correctAnswerIndex = correctIdx,
                        options = options
                    )
                )
            }
        }
        progressBarSession.max = maxOf(1, questionList.size)
    }

    private fun setEvent() {
        tabModeFlashcard.setOnClickListener {
            startActivity(Intent(this, FlashcardActivity::class.java))
            finish()
        }

        tabModeQuiz.setOnClickListener {
            Toast.makeText(this, "Đang trong chế độ Quiz Nhanh (Offline)", Toast.LENGTH_SHORT).show()
        }

        tvQuestionWord.setOnClickListener { speakCurrentWord() }
        tvQuestionPhonetic.setOnClickListener { speakCurrentWord() }

        layoutOption1.setOnClickListener { onOptionSelected(0) }
        layoutOption2.setOnClickListener { onOptionSelected(1) }
        layoutOption3.setOnClickListener { onOptionSelected(2) }
        layoutOption4.setOnClickListener { onOptionSelected(3) }

        btnRestartQuiz.setOnClickListener { restartQuiz() }

        btnBackHome.setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
            finish()
        }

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
            Toast.makeText(this, "Bạn đang trong phòng Ôn tập SRS (Quiz Nhanh)", Toast.LENGTH_SHORT).show()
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

    private fun loadQuestion(index: Int) {
        if (index < 0 || index >= questionList.size) {
            showCompletionScreen()
            return
        }

        isAnswerSelected = false
        resetOptionStyles()

        val q = questionList[index]

        tvHeaderSubtitle.text = "Thuật toán lặp lại ngắt quãng SM-2 • Thẻ ${index + 1}/${questionList.size}"
        val oldProgress = progressBarSession.progress
        val targetProgress = index + 1
        ObjectAnimator.ofInt(progressBarSession, "progress", oldProgress, targetProgress).apply {
            duration = 300
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }

        tvQuestionWord.text = q.word
        tvQuestionPhonetic.text = q.phonetic

        tvOption1.text = q.options[0]
        tvOption2.text = q.options[1]
        tvOption3.text = q.options[2]
        tvOption4.text = q.options[3]

        val optionLayouts = listOf(layoutOption1, layoutOption2, layoutOption3, layoutOption4)
        optionLayouts.forEachIndexed { i, layout ->
            layout.animate().cancel()
            layout.alpha = 0f
            layout.translationY = 24f
            layout.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(260)
                .setStartDelay((i * 40).toLong())
                .start()
        }

        speakCurrentWord()
    }

    private fun onOptionSelected(selectedIndex: Int) {
        if (isAnswerSelected || currentIndex !in questionList.indices) return
        isAnswerSelected = true

        val q = questionList[currentIndex]
        val isCorrect = (selectedIndex == q.correctAnswerIndex)
        val optionLayouts = listOf(layoutOption1, layoutOption2, layoutOption3, layoutOption4)
        val optionTexts = listOf(tvOption1, tvOption2, tvOption3, tvOption4)

        if (isCorrect) {
            optionLayouts[selectedIndex].setBackgroundResource(R.drawable.bg_option_item_correct)
            optionTexts[selectedIndex].setTextColor(ContextCompat.getColor(this, android.R.color.holo_green_dark))

            val pulseX = ObjectAnimator.ofFloat(optionLayouts[selectedIndex], "scaleX", 1f, 1.025f, 1f)
            val pulseY = ObjectAnimator.ofFloat(optionLayouts[selectedIndex], "scaleY", 1f, 1.025f, 1f)
            pulseX.duration = 280
            pulseY.duration = 280
            pulseX.start()
            pulseY.start()

            scoreXP += 10
            correctCount++
            db.addUserProgress(session.currentUserEmail, xpDelta = 10, reviewedDelta = 1)
            updateScoreDisplay(animated = true)

            Toast.makeText(this, "Chính xác! +10 XP 🎉", Toast.LENGTH_SHORT).show()

            handler.postDelayed({
                if (!isFinishing && !isDestroyed) {
                    currentIndex++
                    loadQuestion(currentIndex)
                }
            }, 1200)
        } else {
            optionLayouts[selectedIndex].setBackgroundResource(R.drawable.bg_option_item_wrong)
            optionTexts[selectedIndex].setTextColor(ContextCompat.getColor(this, android.R.color.holo_red_dark))

            val shake = ObjectAnimator.ofFloat(optionLayouts[selectedIndex], "translationX", 0f, 20f, -20f, 15f, -15f, 8f, 0f)
            shake.duration = 450
            shake.interpolator = CycleInterpolator(1f)
            shake.start()

            val correctIdx = q.correctAnswerIndex
            optionLayouts[correctIdx].setBackgroundResource(R.drawable.bg_option_item_correct)
            optionTexts[correctIdx].setTextColor(ContextCompat.getColor(this, android.R.color.holo_green_dark))

            db.addUserProgress(session.currentUserEmail, xpDelta = 0, reviewedDelta = 1)

            Toast.makeText(this, "Chưa chính xác! Hãy ghi nhớ đáp án đúng nhé", Toast.LENGTH_SHORT).show()

            handler.postDelayed({
                if (!isFinishing && !isDestroyed) {
                    currentIndex++
                    loadQuestion(currentIndex)
                }
            }, 1800)
        }
    }

    private fun resetOptionStyles() {
        val optionLayouts = listOf(layoutOption1, layoutOption2, layoutOption3, layoutOption4)
        val optionTexts = listOf(tvOption1, tvOption2, tvOption3, tvOption4)
        val defaultTextColor = ContextCompat.getColor(this, R.color.text_primary)

        for (i in 0..3) {
            optionLayouts[i].setBackgroundResource(R.drawable.bg_option_item_default)
            optionTexts[i].setTextColor(defaultTextColor)
            optionLayouts[i].scaleX = 1f
            optionLayouts[i].scaleY = 1f
            optionLayouts[i].translationX = 0f
        }
    }

    private fun updateScoreDisplay(animated: Boolean) {
        tvQuizBadgeScore.text = "TRẮC NGHIỆM QUIZ • ĐIỂM: $scoreXP"
        if (animated) {
            val scaleX = ObjectAnimator.ofFloat(tvQuizBadgeScore, "scaleX", 1f, 1.25f, 1f)
            val scaleY = ObjectAnimator.ofFloat(tvQuizBadgeScore, "scaleY", 1f, 1.25f, 1f)
            scaleX.duration = 300
            scaleY.duration = 300
            scaleX.start()
            scaleY.start()
        }
    }

    private fun showCompletionScreen() {
        cardQuizContainer.visibility = View.GONE
        cardCompletion.animate().cancel()
        cardCompletion.visibility = View.VISIBLE
        cardCompletion.alpha = 0f
        cardCompletion.scaleX = 0.9f
        cardCompletion.scaleY = 0.9f

        cardCompletion.animate()
            .setListener(null)
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(400)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .start()

        tvFinalXP.text = "+$scoreXP XP"
        val total = questionList.size
        val percent = if (total > 0) (correctCount * 100) / total else 0
        tvFinalAccuracy.text = "$correctCount/$total ($percent%)"
        tvHeaderSubtitle.text = "Đã hoàn thành toàn bộ ${questionList.size} câu hỏi (Lưu SQLite)"
    }

    private fun restartQuiz() {
        handler.removeCallbacksAndMessages(null)
        currentIndex = 0
        scoreXP = 0
        correctCount = 0
        initData()
        updateScoreDisplay(animated = false)

        cardCompletion.animate()
            .setListener(null)
            .alpha(0f)
            .scaleX(0.9f)
            .scaleY(0.9f)
            .setDuration(250)
            .withEndAction {
                if (isFinishing || isDestroyed) return@withEndAction
                cardCompletion.visibility = View.GONE
                cardQuizContainer.visibility = View.VISIBLE
                loadQuestion(currentIndex)
            }
            .start()
    }

    private fun speakCurrentWord() {
        if (!isTtsReady || currentIndex !in questionList.indices) return
        val word = questionList[currentIndex].word
        tts?.language = if (session.voiceAccent == "UK") Locale.UK else Locale.US
        tts?.speak(word, TextToSpeech.QUEUE_FLUSH, null, "QuizWord_${System.currentTimeMillis()}")
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val locale = if (session.voiceAccent == "UK") Locale.UK else Locale.US
            val result = tts?.setLanguage(locale)
            if (result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED) {
                isTtsReady = true
            }
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        cardCompletion.animate().cancel()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
