package com.example.eduprofile

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.eduprofile.data.showAppNotice
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.eduprofile.data.AppDatabaseHelper
import com.example.eduprofile.data.FloatingBottomNavHelper
import com.example.eduprofile.data.MotionHelper
import com.example.eduprofile.data.OfflineSession
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

/**
 * Màn hình Thống kê học tập (Offline):
 * - Đọc dữ liệu chuỗi ngày học (Streak), phân bố trí nhớ SM-2, biểu đồ ôn tập 7 ngày và chi tiết từ vựng từ SQLite ([AppDatabaseHelper]).
 * - Lấy email người dùng hiện tại từ [OfflineSession] (SharedPreferences).
 * - Hỗ trợ lọc danh sách từ vựng theo trạng thái thuộc/chưa thuộc hoặc thêm mới trong tuần.
 */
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
    private lateinit var tvValMon: TextView
    private lateinit var tvValTue: TextView
    private lateinit var tvValWed: TextView
    private lateinit var tvValThu: TextView
    private lateinit var tvValFri: TextView
    private lateinit var tvValSat: TextView
    private lateinit var tvValSun: TextView

    // Weekly Word Summary Card
    private lateinit var boxWeekAdded: LinearLayout
    private lateinit var boxWeekMastered: LinearLayout
    private lateinit var boxWeekNotMastered: LinearLayout
    private lateinit var tvWeekAdded: TextView
    private lateinit var tvWeekMastered: TextView
    private lateinit var tvWeekNotMastered: TextView
    private lateinit var tvWeekSummaryNote: TextView

    // Extra Metrics Card
    private lateinit var tvMetricXp: TextView
    private lateinit var tvMetricMasteryRate: TextView
    private lateinit var tvMetricDueCount: TextView
    private lateinit var tvMetricBookmarked: TextView
    private lateinit var tvMetricSrsAvg: TextView
    private lateinit var tvMetricBreakdown: TextView

    // Per-Word Breakdown Card
    private lateinit var tvWordFilterCount: TextView
    private lateinit var chipWordAll: TextView
    private lateinit var chipWordWeekAdded: TextView
    private lateinit var chipWordMastered: TextView
    private lateinit var chipWordNotMastered: TextView
    private lateinit var listWordStatsContainer: LinearLayout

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
    private var currentWordFilter = "ALL"
    private var weekStartMs = 0L
    private var cachedWords: List<AppDatabaseHelper.WordRecord> = emptyList()

    private val dayNames = listOf("Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7", "Chủ nhật")
    private val weeklyCounts = mutableListOf(
        Pair("Thứ 2", 0),
        Pair("Thứ 3", 0),
        Pair("Thứ 4", 0),
        Pair("Thứ 5", 0),
        Pair("Thứ 6", 0),
        Pair("Thứ 7", 0),
        Pair("Chủ nhật", 0)
    )

    /** Khởi tạo Activity, kết nối SQLite/SharedPreferences, nạp dữ liệu thống kê và chạy animation. */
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

    /** Ánh xạ toàn bộ thành phần giao diện từ layout `activity_stats.xml`. */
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
        tvValMon = findViewById(R.id.tvValMon)
        tvValTue = findViewById(R.id.tvValTue)
        tvValWed = findViewById(R.id.tvValWed)
        tvValThu = findViewById(R.id.tvValThu)
        tvValFri = findViewById(R.id.tvValFri)
        tvValSat = findViewById(R.id.tvValSat)
        tvValSun = findViewById(R.id.tvValSun)

        boxWeekAdded = findViewById(R.id.boxWeekAdded)
        boxWeekMastered = findViewById(R.id.boxWeekMastered)
        boxWeekNotMastered = findViewById(R.id.boxWeekNotMastered)
        tvWeekAdded = findViewById(R.id.tvWeekAdded)
        tvWeekMastered = findViewById(R.id.tvWeekMastered)
        tvWeekNotMastered = findViewById(R.id.tvWeekNotMastered)
        tvWeekSummaryNote = findViewById(R.id.tvWeekSummaryNote)

        tvMetricXp = findViewById(R.id.tvMetricXp)
        tvMetricMasteryRate = findViewById(R.id.tvMetricMasteryRate)
        tvMetricDueCount = findViewById(R.id.tvMetricDueCount)
        tvMetricBookmarked = findViewById(R.id.tvMetricBookmarked)
        tvMetricSrsAvg = findViewById(R.id.tvMetricSrsAvg)
        tvMetricBreakdown = findViewById(R.id.tvMetricBreakdown)

        tvWordFilterCount = findViewById(R.id.tvWordFilterCount)
        chipWordAll = findViewById(R.id.chipWordAll)
        chipWordWeekAdded = findViewById(R.id.chipWordWeekAdded)
        chipWordMastered = findViewById(R.id.chipWordMastered)
        chipWordNotMastered = findViewById(R.id.chipWordNotMastered)
        listWordStatsContainer = findViewById(R.id.listWordStatsContainer)

        navHome = findViewById(R.id.navHome)
        navLookup = findViewById(R.id.navLookup)
        navNotebook = findViewById(R.id.navNotebook)
        navSRS = findViewById(R.id.navSRS)
        navStats = findViewById(R.id.navStats)
        navAccount = findViewById(R.id.navAccount)
    }

    /** Thiết lập khoảng đệm an toàn cho thanh trạng thái và thanh điều hướng nổi. */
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

    /** Làm mới toàn bộ số liệu thống kê mỗi khi quay lại màn hình. */
    override fun onResume() {
        super.onResume()
        bindData()
    }

    /** Tính mốc thời gian 00:00:00 ngày Thứ Hai của tuần hiện tại (theo mili-giây). */
    private fun computeWeekStartMs(): Long {
        val cal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    /**
     * Truy vấn SQLite để cập nhật Streak, biểu đồ 7 ngày, thanh phân bố trí nhớ SM-2,
     * các chỉ số tổng hợp và danh sách từ vựng theo bộ lọc hiện tại.
     */
    private fun bindData() {
        weekStartMs = computeWeekStartMs()
        // Đọc thông tin streak và mục tiêu ngày của người dùng từ SQLite
        val user = db.getUserByEmail(session.currentUserEmail)
        if (user != null) {
            streakDays = user.streakDays
            streakRecord = user.streakRecord
            todayReviewed = user.todayReviewed
            todayTarget = user.dailyGoal
        }

        // Quy đổi DAY_OF_WEEK (CN=1..T7=7) sang chỉ số mảng 0..6 (Thứ 2 = 0 .. Chủ nhật = 6)
        val todayIndex = (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7
        val dailyCounts = db.getWeeklyDailyReviewCounts(weekStartMs)
        dailyCounts[todayIndex] = maxOf(dailyCounts[todayIndex], todayReviewed)
        for (i in 0..6) {
            val label = if (i == todayIndex) "${dayNames[i]} (Hôm nay)" else dayNames[i]
            weeklyCounts[i] = Pair(label, dailyCounts[i])
        }
        updateWeeklyChartBars(dailyCounts, todayIndex)

        // Đọc số lượng từ Mới / Đang nhớ / Đã thuộc để cập nhật thanh phân bố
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
        updateStackedMemoryBar(countNew, countLearning, countMastered)

        val weeklySum = weeklyCounts.sumOf { it.second }
        tvWeeklyTotal.text = "Tổng: $weeklySum từ"

        val weekStats = db.getWeeklyWordStats(weekStartMs)
        tvWeekAdded.text = weekStats.addedInWeek.toString()
        tvWeekMastered.text = weekStats.masteredInWeek.toString()
        tvWeekNotMastered.text = weekStats.notMasteredInWeek.toString()
        tvWeekSummaryNote.text =
            "Tuần này: ${weekStats.masteredInWeek} đã thuộc • ${weekStats.notMasteredInWeek} chưa thuộc • Tổng sổ tay: ${weekStats.totalNotebook} từ"

        val xpFormatted = NumberFormat.getNumberInstance(Locale.US).format(user?.xpTotal ?: 0)
        val masteryRate = if (weekStats.totalNotebook > 0) {
            (weekStats.totalMastered * 100) / weekStats.totalNotebook
        } else 0
        tvMetricXp.text = "$xpFormatted XP"
        tvMetricMasteryRate.text = "$masteryRate%"
        tvMetricDueCount.text = "${weekStats.dueReviewCount} từ"
        tvMetricBookmarked.text = "${weekStats.bookmarkedCount} từ"
        tvMetricSrsAvg.text = String.format(
            Locale.US,
            "Hệ số nhớ TB: %.2f • Chu kỳ lặp TB: %d ngày",
            weekStats.avgEaseFactor,
            weekStats.avgIntervalDays
        )
        val cefrText = weekStats.cefrBreakdown.entries.joinToString(" • ") { "${it.key} (${it.value})" }
        val topPos = weekStats.posBreakdown.entries
            .sortedByDescending { it.value }
            .take(3)
            .joinToString(" • ") { "${it.key}: ${it.value}" }
        tvMetricBreakdown.text = if (topPos.isNotEmpty()) "CEFR: $cefrText\nTừ loại: $topPos" else "CEFR: $cefrText"

        cachedWords = db.getNotebookWords()
        applyWordFilter(currentWordFilter)
    }

    /**
     * Cập nhật chiều cao và màu sắc cho 7 cột biểu đồ ôn tập trong tuần; làm nổi bật cột [todayIndex].
     */
    private fun updateWeeklyChartBars(dailyCounts: IntArray, todayIndex: Int) {
        val bars = listOf(barMon, barTue, barWed, barThu, barFri, barSat, barSun)
        val valTvs = listOf(tvValMon, tvValTue, tvValWed, tvValThu, tvValFri, tvValSat, tvValSun)
        val maxCount = (dailyCounts.maxOrNull() ?: 0).coerceAtLeast(1)
        val d = resources.displayMetrics.density
        val maxHeightPx = (105f * d).toInt()
        val minHeightPx = (6f * d).toInt()

        for (i in 0..6) {
            val count = dailyCounts[i]
            valTvs[i].text = count.toString()
            valTvs[i].setTextColor(ContextCompat.getColor(this, if (i == todayIndex) R.color.primary_purple else R.color.text_secondary))

            val bar = bars[i]
            bar.setBackgroundResource(
                if (i == todayIndex) R.drawable.bg_chart_bar_active else R.drawable.bg_chart_bar_normal
            )
            val targetHeight = if (count == 0) {
                minHeightPx
            } else {
                ((count.toFloat() / maxCount) * maxHeightPx).toInt().coerceAtLeast(minHeightPx)
            }
            (bar.layoutParams as? FrameLayout.LayoutParams)?.let { lp ->
                lp.height = targetHeight
                bar.layoutParams = lp
            }
        }
    }

    /** Cập nhật tỉ lệ trọng số (`weight`) cho 3 đoạn của thanh phân bố trí nhớ SM-2. */
    private fun updateStackedMemoryBar(newCount: Int, learningCount: Int, masteredCount: Int) {
        val total = (newCount + learningCount + masteredCount).coerceAtLeast(1)
        (barSegmentNew.parent as? LinearLayout)?.weightSum = total.toFloat()
        fun setWeight(v: View, weight: Int) {
            (v.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
                lp.weight = weight.toFloat()
                v.layoutParams = lp
            }
        }
        setWeight(barSegmentNew, newCount)
        setWeight(barSegmentLearning, learningCount)
        setWeight(barSegmentMastered, masteredCount)
    }

    /**
     * Áp dụng bộ lọc [filter] cho danh sách từ vựng (`ALL`, `WEEK_ADDED`, `WEEK_MASTERED`,
     * `WEEK_NOT_MASTERED`, `MASTERED`, `NOT_MASTERED`), cập nhật giao diện chip và render lại danh sách.
     */
    private fun applyWordFilter(filter: String) {
        currentWordFilter = filter
        val chips = listOf(
            chipWordAll to "ALL",
            chipWordWeekAdded to "WEEK_ADDED",
            chipWordMastered to "MASTERED",
            chipWordNotMastered to "NOT_MASTERED"
        )
        chips.forEach { (chip, key) ->
            val selected = key == filter
            chip.setBackgroundResource(if (selected) R.drawable.bg_chip_purple else R.drawable.bg_stat_card)
            chip.setTextColor(ContextCompat.getColor(this, if (selected) R.color.white else R.color.text_secondary))
        }

        val filtered = when (filter) {
            "WEEK_ADDED" -> cachedWords.filter { it.createdAt >= weekStartMs }
            "WEEK_MASTERED" -> cachedWords.filter {
                it.status == "MASTERED" && (it.reviewedAt >= weekStartMs || (it.reviewedAt == 0L && it.createdAt >= weekStartMs))
            }
            "WEEK_NOT_MASTERED" -> cachedWords.filter {
                it.status != "MASTERED" && (it.reviewedAt >= weekStartMs || it.createdAt >= weekStartMs)
            }
            "MASTERED" -> cachedWords.filter { it.status == "MASTERED" }
            "NOT_MASTERED" -> cachedWords.filter { it.status != "MASTERED" }
            else -> cachedWords
        }
        tvWordFilterCount.text = "${filtered.size} từ"
        renderWordBreakdownList(filtered)
    }

    /** Tạo động các thẻ hiển thị từng từ vựng kèm trạng thái ghi nhớ và thông số SM-2. */
    private fun renderWordBreakdownList(words: List<AppDatabaseHelper.WordRecord>) {
        listWordStatsContainer.removeAllViews()
        val d = resources.displayMetrics.density

        if (words.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "Không có từ vựng nào khớp bộ lọc này."
                textSize = 13f
                setTextColor(ContextCompat.getColor(this@StatsActivity, R.color.text_secondary))
                setPadding(0, (12 * d).toInt(), 0, (6 * d).toInt())
            }
            listWordStatsContainer.addView(emptyTv)
            return
        }

        words.forEachIndexed { index, w ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_stat_card)
                setPadding((12 * d).toInt(), (10 * d).toInt(), (12 * d).toInt(), (10 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (index > 0) topMargin = (8 * d).toInt()
                }
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    startActivity(
                        Intent(this@StatsActivity, WordDetailActivity::class.java)
                            .putExtra("EXTRA_WORD", w.word)
                    )
                }
            }

            val topRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val wordTv = TextView(this).apply {
                text = if (w.phonetic.isNotBlank()) "${w.word}  ${w.phonetic}" else w.word
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@StatsActivity, R.color.text_primary))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val (statusLabel, statusBg, statusColorRes) = when (w.status) {
                "MASTERED" -> Triple("Đã thuộc", R.drawable.bg_stat_box_mastered, R.color.admin_green_text)
                "LEARNING" -> Triple("Đang nhớ", R.drawable.bg_stat_box_learning, R.color.admin_yellow_text)
                else -> Triple("Chưa thuộc", R.drawable.bg_stat_box_new, R.color.admin_blue_text)
            }

            val badgeTv = TextView(this).apply {
                text = statusLabel
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@StatsActivity, statusColorRes))
                setBackgroundResource(statusBg)
                setPadding((8 * d).toInt(), (3 * d).toInt(), (8 * d).toInt(), (3 * d).toInt())
            }

            topRow.addView(wordTv)
            topRow.addView(badgeTv)

            val meaningTv = TextView(this).apply {
                text = w.meaning
                textSize = 12.5f
                setTextColor(ContextCompat.getColor(this@StatsActivity, R.color.text_secondary))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, (3 * d).toInt(), 0, (4 * d).toInt())
            }

            val weekTag = if (w.createdAt >= weekStartMs) " • Thêm tuần này" else ""
            val metaTv = TextView(this).apply {
                text = String.format(
                    Locale.US,
                    "%s • %s • Lặp %d lần • %d ngày • EF %.2f%s",
                    w.cefr.ifBlank { "B2" },
                    w.pos.ifBlank { "Từ vựng" },
                    w.repetitions,
                    w.intervalDays,
                    w.easeFactor,
                    weekTag
                )
                textSize = 11f
                setTextColor(ContextCompat.getColor(this@StatsActivity, R.color.text_secondary))
            }

            row.addView(topRow)
            row.addView(meaningTv)
            row.addView(metaTv)
            listWordStatsContainer.addView(row)
        }
    }

    /** Gán sự kiện chạm cho các thẻ thống kê, chip lọc từ, cột biểu đồ 7 ngày và Bottom Navigation. */
    private fun setEvent() {
        cardStreak.setOnClickListener {
            showAppNotice("🔥 Bạn đang duy trì chuỗi học tập $streakDays ngày liên tục (Offline SQLite)!")
        }

        boxNewWords.setOnClickListener {
            showAppNotice("📚 Bạn có $countNew từ vựng mới thêm đang chờ học")
        }
        boxLearningWords.setOnClickListener {
            showAppNotice("⚡ Bạn có $countLearning từ vựng đang ghi nhớ trong chu trình SM-2")
        }
        boxMasteredWords.setOnClickListener {
            showAppNotice("⭐ Xuất sắc! Bạn đã thuộc lòng $countMastered từ vựng")
        }

        boxWeekAdded.setOnClickListener { applyWordFilter("WEEK_ADDED") }
        boxWeekMastered.setOnClickListener { applyWordFilter("WEEK_MASTERED") }
        boxWeekNotMastered.setOnClickListener { applyWordFilter("WEEK_NOT_MASTERED") }

        chipWordAll.setOnClickListener { applyWordFilter("ALL") }
        chipWordWeekAdded.setOnClickListener { applyWordFilter("WEEK_ADDED") }
        chipWordMastered.setOnClickListener { applyWordFilter("MASTERED") }
        chipWordNotMastered.setOnClickListener { applyWordFilter("NOT_MASTERED") }

        val cols = listOf(colMon, colTue, colWed, colThu, colFri, colSat, colSun)
        val bars = listOf(barMon, barTue, barWed, barThu, barFri, barSat, barSun)

        cols.forEachIndexed { index, col ->
            col.setOnClickListener {
                if (index !in weeklyCounts.indices) return@setOnClickListener
                val dayData = weeklyCounts[index]
                showAppNotice("📊 ${dayData.first}: Đã ôn ${dayData.second} từ vựng")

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
            val intent = Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            MotionHelper.navigateTab(this, intent, 4, 0)
        }

        navLookup.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, LookupActivity::class.java), 4, 1)
        }

        navNotebook.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, NotebookActivity::class.java), 4, 2)
        }

        navSRS.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, FlashcardActivity::class.java), 4, 3)
        }

        navStats.setOnClickListener {
            MotionHelper.playTabTapPulse(it)
            showAppNotice("Bạn đang ở màn hình Thống kê học tập")
        }

        navAccount.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, ProfileActivity::class.java), 4, 5)
        }
    }

    /** Chạy hiệu ứng đếm số ngày Streak, nhịp thở ngọn lửa và mọc cột biểu đồ 7 ngày. */
    private fun startAnimations() {
        ((scrollContainer as? ViewGroup)?.getChildAt(0) as? ViewGroup)?.let {
            MotionHelper.staggerChildren(it)
        }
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

    /** Hủy các animator đang chạy để tránh rò rỉ bộ nhớ khi thoát Activity. */
    override fun onDestroy() {
        daysAnimator?.cancel()
        flamePulseAnimator?.cancel()
        super.onDestroy()
    }
}

