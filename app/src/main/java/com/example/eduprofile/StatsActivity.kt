package com.example.eduprofile

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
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
import com.example.eduprofile.data.AppDatabaseHelper
import com.example.eduprofile.data.FloatingBottomNavHelper
import com.example.eduprofile.data.OfflineSession

class StatsActivity : AppCompatActivity() {

    private lateinit var mainRoot: View
    private lateinit var scrollContainer: View
    private lateinit var bottomNavContainer: LinearLayout

    // Header
    private lateinit var tvHeaderTitle: TextView
    private lateinit var tvHeaderSubtitle: TextView

    // Streak Card
    private lateinit var cardStreak: CardView
    private lateinit var tvStreakBadge: TextView
    private lateinit var tvStreakDays: TextView
    private lateinit var tvStreakRecord: TextView
    private lateinit var tvStreakProgressDesc: TextView
    private lateinit var ivFlame: ImageView
    private lateinit var flameContainer: FrameLayout

    // Memory Distribution Card
    private lateinit var cardMemoryDistribution: CardView
    private lateinit var tvMemoryTitle: TextView
    private lateinit var boxNewWords: LinearLayout
    private lateinit var boxLearningWords: LinearLayout
    private lateinit var boxMasteredWords: LinearLayout
    private lateinit var tvCountNew: TextView
    private lateinit var tvCountLearning: TextView
    private lateinit var tvCountMastered: TextView
    private lateinit var barSegmentNew: View
    private lateinit var barSegmentLearning: View
    private lateinit var barSegmentMastered: View

    // Weekly Chart Card
    private lateinit var cardWeeklyReview: CardView
    private lateinit var tvWeeklyTotal: TextView
    private lateinit var colMon: LinearLayout
    private lateinit var colTue: LinearLayout
    private lateinit var colWed: LinearLayout
    private lateinit var colThu: LinearLayout
    private lateinit var colFri: LinearLayout
    private lateinit var colSat: LinearLayout
    private lateinit var colSun: LinearLayout

    private lateinit var barMon: View
    private lateinit var barTue: View
    private lateinit var barWed: View
    private lateinit var barThu: View
    private lateinit var barFri: View
    private lateinit var barSat: View
    private lateinit var barSun: View

    // Bottom Navigation (6 Tabs)
    private lateinit var navHome: LinearLayout
    private lateinit var navLookup: LinearLayout
    private lateinit var navNotebook: LinearLayout
    private lateinit var navSRS: LinearLayout
    private lateinit var navStats: LinearLayout
    private lateinit var navAccount: LinearLayout

    private lateinit var db: AppDatabaseHelper
    private lateinit var session: OfflineSession
    private var daysAnimator: ValueAnimator? = null
    private var flamePulseAnimator: ObjectAnimator? = null

    private var streakDays = 18
    private var streakRecord = 24
    private var todayReviewed = 14
    private var todayTarget = 20

    private var countNew = 0
    private var countLearning = 0
    private var countMastered = 0

    private val weeklyCounts = mutableListOf(
        Pair("Thứ 2", 15),
        Pair("Thứ 3", 22),
        Pair("Thứ 4", 12),
        Pair("Thứ 5", 25),
        Pair("Thứ 6", 18),
        Pair("Thứ 7", 20),
        Pair("Chủ nhật (Hôm nay)", 14)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_stats)

        db = AppDatabaseHelper.getInstance(this)
        session = OfflineSession(this)

        setControl()
        setupWindowInsets()
        bindData()
        setEvent()
        startAnimations()
    }

    private fun setControl() {
        mainRoot = findViewById(R.id.mainStats)
        scrollContainer = findViewById(R.id.scrollContainer)
        bottomNavContainer = findViewById(R.id.bottomNavContainer)

        tvHeaderTitle = findViewById(R.id.tvHeaderTitle)
        tvHeaderSubtitle = findViewById(R.id.tvHeaderSubtitle)

        cardStreak = findViewById(R.id.cardStreak)
        tvStreakBadge = findViewById(R.id.tvStreakBadge)
        tvStreakDays = findViewById(R.id.tvStreakDays)
        tvStreakRecord = findViewById(R.id.tvStreakRecord)
        tvStreakProgressDesc = findViewById(R.id.tvStreakProgressDesc)
        ivFlame = findViewById(R.id.ivFlame)
        flameContainer = findViewById(R.id.flameContainer)

        cardMemoryDistribution = findViewById(R.id.cardMemoryDistribution)
        tvMemoryTitle = findViewById(R.id.tvMemoryTitle)
        boxNewWords = findViewById(R.id.boxNewWords)
        boxLearningWords = findViewById(R.id.boxLearningWords)
        boxMasteredWords = findViewById(R.id.boxMasteredWords)
        tvCountNew = findViewById(R.id.tvCountNew)
        tvCountLearning = findViewById(R.id.tvCountLearning)
        tvCountMastered = findViewById(R.id.tvCountMastered)
        barSegmentNew = findViewById(R.id.barSegmentNew)
        barSegmentLearning = findViewById(R.id.barSegmentLearning)
        barSegmentMastered = findViewById(R.id.barSegmentMastered)

        cardWeeklyReview = findViewById(R.id.cardWeeklyReview)
        tvWeeklyTotal = findViewById(R.id.tvWeeklyTotal)

        colMon = findViewById(R.id.colMon)
        colTue = findViewById(R.id.colTue)
        colWed = findViewById(R.id.colWed)
        colThu = findViewById(R.id.colThu)
        colFri = findViewById(R.id.colFri)
        colSat = findViewById(R.id.colSat)
        colSun = findViewById(R.id.colSun)

        barMon = findViewById(R.id.barMon)
        barTue = findViewById(R.id.barTue)
        barWed = findViewById(R.id.barWed)
        barThu = findViewById(R.id.barThu)
        barFri = findViewById(R.id.barFri)
        barSat = findViewById(R.id.barSat)
        barSun = findViewById(R.id.barSun)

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

    private fun bindData() {
        val user = db.getUserByEmail(session.currentUserEmail)
        if (user != null) {
            streakDays = user.streakDays
            streakRecord = user.streakRecord
            todayReviewed = user.todayReviewed
            todayTarget = user.dailyGoal
            weeklyCounts[6] = Pair("Chủ nhật (Hôm nay)", todayReviewed)
        }

        val (n, l, m) = db.getMemoryCounts()
        countNew = n
        countLearning = l
        countMastered = m

        tvStreakDays.text = "$streakDays Ngày"
        tvStreakRecord.text = getString(R.string.streak_record_format, streakRecord)
        tvStreakProgressDesc.text = getString(R.string.streak_today_progress_format, todayReviewed, todayTarget)

        val totalWords = countNew + countLearning + countMastered
        tvMemoryTitle.text = getString(R.string.label_memory_distribution_format, totalWords)
        tvCountNew.text = countNew.toString()
        tvCountLearning.text = countLearning.toString()
        tvCountMastered.text = countMastered.toString()

        val weeklySum = weeklyCounts.sumOf { it.second }
        tvWeeklyTotal.text = "Tổng: $weeklySum từ"
    }

    private fun setEvent() {
        cardStreak.setOnClickListener {
            Toast.makeText(
                this,
                "🔥 Bạn đang duy trì chuỗi học tập $streakDays ngày liên tục (Offline SQLite)!",
                Toast.LENGTH_SHORT
            ).show()
        }

        boxNewWords.setOnClickListener {
            Toast.makeText(this, "📚 Bạn có $countNew từ vựng mới thêm đang chờ học", Toast.LENGTH_SHORT).show()
        }
        boxLearningWords.setOnClickListener {
            Toast.makeText(this, "⚡ Bạn có $countLearning từ vựng đang ghi nhớ trong chu trình SM-2", Toast.LENGTH_SHORT).show()
        }
        boxMasteredWords.setOnClickListener {
            Toast.makeText(this, "⭐ Xuất sắc! Bạn đã thuộc lòng $countMastered từ vựng", Toast.LENGTH_SHORT).show()
        }

        val cols = listOf(colMon, colTue, colWed, colThu, colFri, colSat, colSun)
        val bars = listOf(barMon, barTue, barWed, barThu, barFri, barSat, barSun)

        cols.forEachIndexed { index, col ->
            col.setOnClickListener {
                if (index !in weeklyCounts.indices) return@setOnClickListener
                val dayData = weeklyCounts[index]
                Toast.makeText(
                    this,
                    "📊 ${dayData.first}: Đã ôn ${dayData.second} từ vựng",
                    Toast.LENGTH_SHORT
                ).show()

                ObjectAnimator.ofPropertyValuesHolder(
                    bars[index],
                    PropertyValuesHolder.ofFloat("scaleY", 1f, 1.15f, 1f),
                    PropertyValuesHolder.ofFloat("scaleX", 1f, 1.15f, 1f)
                ).apply {
                    duration = 300
                    interpolator = OvershootInterpolator()
                    start()
                }
            }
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
            startActivity(Intent(this, FlashcardActivity::class.java))
            finish()
        }

        navStats.setOnClickListener {
            Toast.makeText(this, "Bạn đang ở màn hình Thống kê học tập", Toast.LENGTH_SHORT).show()
        }

        navAccount.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
            finish()
        }
    }

    private fun startAnimations() {
        daysAnimator = ValueAnimator.ofInt(0, streakDays).apply {
            duration = 800
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                tvStreakDays.text = "${anim.animatedValue} Ngày"
            }
            start()
        }

        flamePulseAnimator = ObjectAnimator.ofPropertyValuesHolder(
            flameContainer,
            PropertyValuesHolder.ofFloat("scaleX", 1f, 1.12f, 1f),
            PropertyValuesHolder.ofFloat("scaleY", 1f, 1.12f, 1f)
        ).apply {
            duration = 1200
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            start()
        }

        val bars = listOf(barMon, barTue, barWed, barThu, barFri, barSat, barSun)
        bars.forEachIndexed { i, bar ->
            bar.pivotY = 105f * resources.displayMetrics.density
            ObjectAnimator.ofFloat(bar, "scaleY", 0f, 1f).apply {
                duration = 600 + (i * 70L)
                interpolator = OvershootInterpolator(1.2f)
                start()
            }
        }
    }

    override fun onDestroy() {
        daysAnimator?.cancel()
        flamePulseAnimator?.cancel()
        super.onDestroy()
    }
}

