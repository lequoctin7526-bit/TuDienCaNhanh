package com.example.eduprofile

import android.content.Intent
import android.os.Bundle
import android.os.Environment
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.eduprofile.data.showAppNotice
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import com.example.eduprofile.data.AppDatabaseHelper
import com.example.eduprofile.data.FloatingBottomNavHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Màn hình Quản trị nội dung CMS Offline ([AdminCmsActivity]).
 *
 * Chức năng chính (đọc/ghi trực tiếp trên SQLite qua [AppDatabaseHelper]):
 * - Hiển thị các chỉ số KPI tổng quan (học viên, tổng từ, từ chờ duyệt, báo lỗi).
 * - Tab 1 (Duyệt từ): phê duyệt hoặc từ chối từ vựng đóng góp, sao lưu từ điển ra CSV.
 * - Tab 2 (Học viên): tìm kiếm học viên, đổi vai trò (role) và khóa/mở khóa tài khoản.
 * - Tab 3 (Bộ từ & Báo lỗi): bật/tắt phát hành gói học tập và xử lý các báo lỗi nội dung.
 */
class AdminCmsActivity : AppCompatActivity() {

    private lateinit var mainRoot: View
    private lateinit var bottomNavContainer: LinearLayout
    private lateinit var scrollContainer: NestedScrollView
    private lateinit var btnAdminExit: FrameLayout

    // KPI Cards
    private lateinit var cardKpiPending: LinearLayout
    private lateinit var cardKpiReports: LinearLayout
    private lateinit var tvKpiTotalStudents: TextView
    private lateinit var tvKpiTotalWords: TextView
    private lateinit var tvKpiPendingCount: TextView
    private lateinit var tvKpiReportsCount: TextView

    // Segmented Tabs
    private lateinit var tabPending: TextView
    private lateinit var tabUsers: TextView
    private lateinit var tabPacksIssues: TextView

    // Tab Contents
    private lateinit var layoutContentPending: LinearLayout
    private lateinit var layoutContentUsers: LinearLayout
    private lateinit var layoutContentPacksIssues: LinearLayout

    // Tab 1: Pending Words
    private lateinit var tvHeaderPendingSection: TextView
    private lateinit var btnImportCsv: LinearLayout
    private lateinit var btnAddStandardWord: LinearLayout
    private lateinit var cardPendingWord1: LinearLayout
    private lateinit var cardPendingWord2: LinearLayout
    private lateinit var cardPendingWord3: LinearLayout
    private lateinit var btnApproveWord1: TextView
    private lateinit var btnRejectWord1: TextView
    private lateinit var btnApproveWord2: TextView
    private lateinit var btnRejectWord2: TextView
    private lateinit var btnApproveWord3: TextView
    private lateinit var btnRejectWord3: TextView

    // Tab 2: Users
    private lateinit var etSearchStudent: EditText
    private lateinit var cardUser1: LinearLayout
    private lateinit var cardUser2: LinearLayout
    private lateinit var cardUser3: LinearLayout
    private lateinit var tvUser1Status: TextView
    private var tvUser3Status: TextView? = null
    private lateinit var btnChangeRoleUser1: TextView
    private lateinit var btnToggleBlockUser1: TextView
    private lateinit var btnChangeRoleUser2: TextView
    private lateinit var btnToggleBlockUser2: TextView
    private lateinit var btnChangeRoleUser3: TextView
    private lateinit var btnToggleBlockUser3: TextView

    // Tab 3: Packs & Issues
    private lateinit var btnTogglePack1: TextView
    private lateinit var btnTogglePack2: TextView
    private lateinit var btnTogglePack3: TextView
    private lateinit var tvHeaderIssuesSection: TextView
    private lateinit var btnResolveIssue1: TextView
    private lateinit var btnResolveIssue2: TextView

    // Bottom Navigation
    private lateinit var navLookup: LinearLayout
    private lateinit var navNotebook: LinearLayout
    private lateinit var navSRS: LinearLayout
    private lateinit var navStats: LinearLayout
    private lateinit var navAdmin: LinearLayout

    private lateinit var db: AppDatabaseHelper
    private var pendingWords: List<AppDatabaseHelper.WordRecord> = emptyList()
    private var managedUsers: List<AppDatabaseHelper.UserRecord> = emptyList()
    private var packs: List<AppDatabaseHelper.StudyPackRecord> = emptyList()
    private var issues: List<AppDatabaseHelper.IssueRecord> = emptyList()

    private var pendingWordCount = 0
    private var errorReportCount = 0

    /**
     * Khởi tạo giao diện CMS, kết nối SQLite ([AppDatabaseHelper]) và nạp dữ liệu quản trị ban đầu.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_admin_cms)

        db = AppDatabaseHelper.getInstance(this)

        setControl()
        setupWindowInsets()
        bindOfflineAdminData()
        setEvent()
        switchTab(0)
    }

    /**
     * Đồng bộ lại dữ liệu quản trị từ SQLite mỗi khi quay lại màn hình.
     */
    override fun onResume() {
        super.onResume()
        bindOfflineAdminData()
    }

    /**
     * Ánh xạ các view từ layout `activity_admin_cms`.
     */
    private fun setControl() {
        mainRoot = findViewById(R.id.mainAdminCms)
        bottomNavContainer = findViewById(R.id.bottomNavContainer)
        scrollContainer = findViewById(R.id.scrollContainer)
        btnAdminExit = findViewById(R.id.btnAdminExit)

        cardKpiPending = findViewById(R.id.cardKpiPending)
        cardKpiReports = findViewById(R.id.cardKpiReports)
        tvKpiTotalStudents = findViewById(R.id.tvKpiTotalStudents)
        tvKpiTotalWords = findViewById(R.id.tvKpiTotalWords)
        tvKpiPendingCount = findViewById(R.id.tvKpiPendingCount)
        tvKpiReportsCount = findViewById(R.id.tvKpiReportsCount)

        tabPending = findViewById(R.id.tabPending)
        tabUsers = findViewById(R.id.tabUsers)
        tabPacksIssues = findViewById(R.id.tabPacksIssues)

        layoutContentPending = findViewById(R.id.layoutContentPending)
        layoutContentUsers = findViewById(R.id.layoutContentUsers)
        layoutContentPacksIssues = findViewById(R.id.layoutContentPacksIssues)

        tvHeaderPendingSection = findViewById(R.id.tvHeaderPendingSection)
        btnImportCsv = findViewById(R.id.btnImportCsv)
        btnAddStandardWord = findViewById(R.id.btnAddStandardWord)

        cardPendingWord1 = findViewById(R.id.cardPendingWord1)
        cardPendingWord2 = findViewById(R.id.cardPendingWord2)
        cardPendingWord3 = findViewById(R.id.cardPendingWord3)
        btnApproveWord1 = findViewById(R.id.btnApproveWord1)
        btnRejectWord1 = findViewById(R.id.btnRejectWord1)
        btnApproveWord2 = findViewById(R.id.btnApproveWord2)
        btnRejectWord2 = findViewById(R.id.btnRejectWord2)
        btnApproveWord3 = findViewById(R.id.btnApproveWord3)
        btnRejectWord3 = findViewById(R.id.btnRejectWord3)

        etSearchStudent = findViewById(R.id.etSearchStudent)
        cardUser1 = findViewById(R.id.cardUser1)
        cardUser2 = findViewById(R.id.cardUser2)
        cardUser3 = findViewById(R.id.cardUser3)
        tvUser1Status = findViewById(R.id.tvUser1Status)
        tvUser3Status = (cardUser3.getChildAt(0) as? LinearLayout)?.getChildAt(3) as? TextView
        btnChangeRoleUser1 = findViewById(R.id.btnChangeRoleUser1)
        btnToggleBlockUser1 = findViewById(R.id.btnToggleBlockUser1)
        btnChangeRoleUser2 = findViewById(R.id.btnChangeRoleUser2)
        btnToggleBlockUser2 = findViewById(R.id.btnToggleBlockUser2)
        btnChangeRoleUser3 = findViewById(R.id.btnChangeRoleUser3)
        btnToggleBlockUser3 = findViewById(R.id.btnToggleBlockUser3)

        btnTogglePack1 = findViewById(R.id.btnTogglePack1)
        btnTogglePack2 = findViewById(R.id.btnTogglePack2)
        btnTogglePack3 = findViewById(R.id.btnTogglePack3)
        tvHeaderIssuesSection = findViewById(R.id.tvHeaderIssuesSection)
        btnResolveIssue1 = findViewById(R.id.btnResolveIssue1)
        btnResolveIssue2 = findViewById(R.id.btnResolveIssue2)

        navLookup = findViewById(R.id.navLookup)
        navNotebook = findViewById(R.id.navNotebook)
        navSRS = findViewById(R.id.navSRS)
        navStats = findViewById(R.id.navStats)
        navAdmin = findViewById(R.id.navAdmin)
    }

    /**
     * Cấu hình Edge-to-Edge và căn lề system bars cho thanh điều hướng nổi và vùng cuộn.
     */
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

    /**
     * Đọc toàn bộ dữ liệu quản trị từ SQLite (từ chờ duyệt, người dùng, bộ từ, báo lỗi)
     * và cập nhật lên các thẻ KPI, danh sách chờ duyệt, trạng thái người dùng/bộ từ/báo lỗi.
     */
    private fun bindOfflineAdminData() {
        // Truy vấn các danh sách dữ liệu quản trị từ SQLite
        pendingWords = db.getPendingWords()
        managedUsers = db.getAllManagedUsers()
        packs = db.getStudyPacks()
        issues = db.getIssueReports()

        pendingWordCount = pendingWords.size
        errorReportCount = issues.count { !it.isResolved }

        tvKpiTotalStudents.text = managedUsers.size.toString()
        tvKpiTotalWords.text = db.getDictionaryWords().size.toString()
        tabUsers.text = "Học viên (${managedUsers.size})"
        updatePendingCounters()
        updateIssueCounters()

        // Bind up to 3 pending word cards from SQLite
        val pendingCards = listOf(cardPendingWord1, cardPendingWord2, cardPendingWord3)
        pendingCards.forEachIndexed { idx, card ->
            if (idx < pendingWords.size) {
                val w = pendingWords[idx]
                card.visibility = View.VISIBLE
                card.alpha = 1f
                val topRow = card.getChildAt(0) as? LinearLayout
                (topRow?.getChildAt(0) as? TextView)?.text = w.word
                (topRow?.getChildAt(1) as? TextView)?.text = w.phonetic
                (topRow?.getChildAt(3) as? TextView)?.text = "${w.pos} • ${w.cefr}"
                (card.getChildAt(1) as? TextView)?.text = "Đóng góp bởi: ${w.contributorEmail.ifEmpty { "Học viên Offline" }}"
                (card.getChildAt(2) as? TextView)?.text = w.meaning
            } else {
                card.visibility = View.GONE
            }
        }

        // Bind user status UI from SQLite
        if (managedUsers.isNotEmpty()) {
            applyUserBlockUI(managedUsers[0].isBlocked, tvUser1Status, btnToggleBlockUser1)
        }
        if (managedUsers.size >= 3) {
            applyUserBlockUI(managedUsers[2].isBlocked, tvUser3Status, btnToggleBlockUser3)
        }

        // Bind packs UI from SQLite
        val packButtons = listOf(btnTogglePack1, btnTogglePack2, btnTogglePack3)
        packButtons.forEachIndexed { idx, btn ->
            if (idx < packs.size) {
                applyPackUI(btn, packs[idx].isPublished)
            }
        }

        // Bind issue resolution UI from SQLite
        val issueButtons = listOf(btnResolveIssue1, btnResolveIssue2)
        issueButtons.forEachIndexed { idx, btn ->
            if (idx < issues.size && issues[idx].isResolved) {
                btn.text = getString(R.string.admin_status_resolved)
                btn.setTextColor(ContextCompat.getColor(this, R.color.admin_green_btn))
            }
        }
    }

    /**
     * Gán sự kiện cho các tab quản trị, nút duyệt/từ chối từ, quản lý người dùng, bộ từ, báo lỗi và bottom navigation.
     */
    private fun setEvent() {
        btnAdminExit.setOnClickListener { finish() }

        tabPending.setOnClickListener { switchTab(0) }
        tabUsers.setOnClickListener { switchTab(1) }
        tabPacksIssues.setOnClickListener { switchTab(2) }

        cardKpiPending.setOnClickListener { switchTab(0) }
        // Cuộn thẳng xuống mục báo lỗi nội dung khi bấm vào KPI Báo lỗi
        cardKpiReports.setOnClickListener {
            switchTab(2)
            scrollContainer.post {
                val targetY = layoutContentPacksIssues.top + tvHeaderIssuesSection.top
                scrollContainer.smoothScrollTo(0, targetY)
            }
        }

        // Sao lưu toàn bộ kho từ vựng SQLite ra file CSV
        btnImportCsv.setOnClickListener {
            val exportDir = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: filesDir
            val (file, count) = db.exportWordsToCsv(exportDir)
            showAppNotice("Đã sao lưu $count từ điển Offline ra CSV:\n${file.name}", longDuration = true)
        }

        btnAddStandardWord.setOnClickListener {
            startActivity(Intent(this, AddWordActivity::class.java))
        }

        btnApproveWord1.setOnClickListener {
            pendingWords.getOrNull(0)?.let { approveWord(cardPendingWord1, it) }
        }
        btnRejectWord1.setOnClickListener {
            pendingWords.getOrNull(0)?.let { rejectWord(cardPendingWord1, it) }
        }
        btnApproveWord2.setOnClickListener {
            pendingWords.getOrNull(1)?.let { approveWord(cardPendingWord2, it) }
        }
        btnRejectWord2.setOnClickListener {
            pendingWords.getOrNull(1)?.let { rejectWord(cardPendingWord2, it) }
        }
        btnApproveWord3.setOnClickListener {
            pendingWords.getOrNull(2)?.let { approveWord(cardPendingWord3, it) }
        }
        btnRejectWord3.setOnClickListener {
            pendingWords.getOrNull(2)?.let { rejectWord(cardPendingWord3, it) }
        }

        // Tìm kiếm realtime danh sách học viên theo tên hoặc email
        etSearchStudent.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterUsers(s?.toString()?.trim()?.lowercase().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        btnChangeRoleUser1.setOnClickListener {
            val u = managedUsers.getOrNull(0) ?: return@setOnClickListener
            val newRole = db.toggleUserRole(u.id)
            bindOfflineAdminData()
            showAppNotice("Đã đổi quyền ${u.fullname} thành $newRole (SQLite)")
        }
        btnToggleBlockUser1.setOnClickListener {
            val u = managedUsers.getOrNull(0) ?: return@setOnClickListener
            val nextBlocked = !u.isBlocked
            db.toggleUserBlocked(u.id, nextBlocked)
            bindOfflineAdminData()
            showAppNotice(if (nextBlocked) "Đã khóa ${u.fullname}" else "Đã mở khóa ${u.fullname}")
        }

        btnChangeRoleUser2.setOnClickListener {
            showAppNotice("Tài khoản Quản trị viên cấp cao nhất")
        }
        btnToggleBlockUser2.setOnClickListener {
            showAppNotice("Không thể khóa tài khoản Root Admin!")
        }

        btnChangeRoleUser3.setOnClickListener {
            val u = managedUsers.getOrNull(2) ?: return@setOnClickListener
            val newRole = db.toggleUserRole(u.id)
            bindOfflineAdminData()
            showAppNotice("Đã đổi quyền ${u.fullname} thành $newRole (SQLite)")
        }
        btnToggleBlockUser3.setOnClickListener {
            val u = managedUsers.getOrNull(2) ?: return@setOnClickListener
            val nextBlocked = !u.isBlocked
            db.toggleUserBlocked(u.id, nextBlocked)
            bindOfflineAdminData()
            showAppNotice(if (nextBlocked) "Đã khóa ${u.fullname}" else "Đã mở khóa ${u.fullname}")
        }

        btnTogglePack1.setOnClickListener { packs.getOrNull(0)?.let { togglePackState(btnTogglePack1, it) } }
        btnTogglePack2.setOnClickListener { packs.getOrNull(1)?.let { togglePackState(btnTogglePack2, it) } }
        btnTogglePack3.setOnClickListener { packs.getOrNull(2)?.let { togglePackState(btnTogglePack3, it) } }

        btnResolveIssue1.setOnClickListener { issues.getOrNull(0)?.let { resolveIssue(btnResolveIssue1, it) } }
        btnResolveIssue2.setOnClickListener { issues.getOrNull(1)?.let { resolveIssue(btnResolveIssue2, it) } }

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
        navAdmin.setOnClickListener {
            scrollContainer.smoothScrollTo(0, 0)
        }
    }

    /**
     * Chuyển đổi hiển thị giữa 3 tab quản trị: Duyệt từ (0), Học viên (1), Bộ từ & Báo lỗi (2).
     */
    private fun switchTab(tabIndex: Int) {
        val colorActiveText = ContextCompat.getColor(this, R.color.white)
        val colorInactiveText = ContextCompat.getColor(this, R.color.admin_slate_sub)

        val bgActive = R.drawable.bg_tab_admin_active
        val bgInactive = R.drawable.bg_tab_admin_inactive

        when (tabIndex) {
            0 -> {
                tabPending.setBackgroundResource(bgActive)
                tabPending.setTextColor(colorActiveText)
                tabUsers.setBackgroundResource(bgInactive)
                tabUsers.setTextColor(colorInactiveText)
                tabPacksIssues.setBackgroundResource(bgInactive)
                tabPacksIssues.setTextColor(colorInactiveText)

                layoutContentPending.visibility = View.VISIBLE
                layoutContentUsers.visibility = View.GONE
                layoutContentPacksIssues.visibility = View.GONE
            }
            1 -> {
                tabPending.setBackgroundResource(bgInactive)
                tabPending.setTextColor(colorInactiveText)
                tabUsers.setBackgroundResource(bgActive)
                tabUsers.setTextColor(colorActiveText)
                tabPacksIssues.setBackgroundResource(bgInactive)
                tabPacksIssues.setTextColor(colorInactiveText)

                layoutContentPending.visibility = View.GONE
                layoutContentUsers.visibility = View.VISIBLE
                layoutContentPacksIssues.visibility = View.GONE
            }
            2 -> {
                tabPending.setBackgroundResource(bgInactive)
                tabPending.setTextColor(colorInactiveText)
                tabUsers.setBackgroundResource(bgInactive)
                tabUsers.setTextColor(colorInactiveText)
                tabPacksIssues.setBackgroundResource(bgActive)
                tabPacksIssues.setTextColor(colorActiveText)

                layoutContentPending.visibility = View.GONE
                layoutContentUsers.visibility = View.GONE
                layoutContentPacksIssues.visibility = View.VISIBLE
            }
        }
    }

    /**
     * Hiển thị hộp thoại xác nhận và phê duyệt từ đóng góp vào kho từ điển chuẩn trong SQLite (`APPROVED`).
     */
    private fun approveWord(card: LinearLayout, word: AppDatabaseHelper.WordRecord) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Phê duyệt từ vựng (Offline)")
            .setMessage("Bạn có chắc chắn muốn duyệt từ \"${word.word}\" vào từ điển SQLite chuẩn?")
            .setPositiveButton("Xác nhận duyệt") { _, _ ->
                db.setWordApprovalStatus(word.id, "APPROVED")
                card.animate()
                    .alpha(0f)
                    .setDuration(250)
                    .withEndAction {
                        if (isFinishing || isDestroyed) return@withEndAction
                        bindOfflineAdminData()
                        showAppNotice("Đã duyệt \"${word.word}\" vào SQLite thành công! 🎉")
                    }
                    .start()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    /**
     * Hiển thị hộp thoại xác nhận và từ chối từ đóng góp trong SQLite (`REJECTED`).
     */
    private fun rejectWord(card: LinearLayout, word: AppDatabaseHelper.WordRecord) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Từ chối đóng góp")
            .setMessage("Từ chối từ \"${word.word}\" từ người đóng góp?")
            .setPositiveButton("Từ chối") { _, _ ->
                db.setWordApprovalStatus(word.id, "REJECTED")
                card.animate()
                    .alpha(0f)
                    .setDuration(250)
                    .withEndAction {
                        if (isFinishing || isDestroyed) return@withEndAction
                        bindOfflineAdminData()
                        showAppNotice("Đã từ chối từ vựng \"${word.word}\".")
                    }
                    .start()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    /**
     * Cập nhật bộ đếm số từ đang chờ duyệt trên KPI, tab và tiêu đề mục.
     */
    private fun updatePendingCounters() {
        tvKpiPendingCount.text = "$pendingWordCount từ"
        tabPending.text = "Duyệt từ ($pendingWordCount)"
        tvHeaderPendingSection.text = "ĐÓNG GÓP CHỜ PHÊ DUYỆT ($pendingWordCount)"
    }

    /**
     * Cập nhật bộ đếm số báo lỗi chưa xử lý trên KPI và tiêu đề mục.
     */
    private fun updateIssueCounters() {
        tvKpiReportsCount.text = "$errorReportCount lỗi"
        tvHeaderIssuesSection.text = "BÁO LỖI NỘI DUNG TỪ HỌC VIÊN ($errorReportCount)"
    }

    /**
     * Cập nhật nhãn trạng thái (Hoạt động / Đã khóa) và nút thao tác cho từng thẻ người dùng.
     */
    private fun applyUserBlockUI(isBlocked: Boolean, tvStatus: TextView?, btnToggle: TextView) {
        if (isBlocked) {
            tvStatus?.text = getString(R.string.admin_status_blocked)
            tvStatus?.setBackgroundResource(R.drawable.bg_badge_admin_status_red)
            tvStatus?.setTextColor(ContextCompat.getColor(this, R.color.admin_red_text))
            btnToggle.text = getString(R.string.admin_btn_unblock_user)
        } else {
            tvStatus?.text = getString(R.string.admin_status_active)
            tvStatus?.setBackgroundResource(R.drawable.bg_badge_admin_status_green)
            tvStatus?.setTextColor(ContextCompat.getColor(this, R.color.admin_green_text))
            btnToggle.text = getString(R.string.admin_btn_block_user)
        }
    }

    /**
     * Cập nhật giao diện nút trạng thái phát hành / bản nháp cho từng bộ từ vựng.
     */
    private fun applyPackUI(btnToggle: TextView, isPublished: Boolean) {
        if (isPublished) {
            btnToggle.text = getString(R.string.admin_status_published)
            btnToggle.setBackgroundResource(R.drawable.bg_badge_admin_status_green)
            btnToggle.setTextColor(ContextCompat.getColor(this, R.color.admin_green_text))
        } else {
            btnToggle.text = getString(R.string.admin_status_draft)
            btnToggle.setBackgroundResource(R.drawable.bg_tab_admin_inactive)
            btnToggle.setTextColor(ContextCompat.getColor(this, R.color.admin_slate_sub))
        }
    }

    /**
     * Đảo trạng thái phát hành của gói từ vựng trong SQLite và làm mới giao diện quản trị.
     */
    private fun togglePackState(btnToggle: TextView, pack: AppDatabaseHelper.StudyPackRecord) {
        val nextPublished = !pack.isPublished
        db.setStudyPackPublished(pack.id, nextPublished)
        bindOfflineAdminData()
        val msg = if (nextPublished) {
            "Đã phát hành gói \"${pack.title}\" trong SQLite Offline"
        } else {
            "Đã chuyển gói \"${pack.title}\" về bản nháp"
        }
        showAppNotice(msg)
    }

    /**
     * Mở hộp thoại xác nhận xử lý báo lỗi từ vựng và cập nhật trạng thái đã giải quyết trong SQLite.
     */
    private fun resolveIssue(btnResolve: TextView, issue: AppDatabaseHelper.IssueRecord) {
        if (issue.isResolved) {
            showAppNotice("Báo lỗi này đã được xử lý xong")
            return
        }

        MaterialAlertDialogBuilder(this)
            .setTitle("Xử lý báo lỗi từ vựng")
            .setMessage("Cập nhật phiên âm / giải nghĩa cho từ \"${issue.word}\" trong SQLite?")
            .setPositiveButton("Đã chỉnh sửa & Hoàn tất") { _, _ ->
                db.resolveIssueReport(issue.id)
                bindOfflineAdminData()
                showAppNotice("Đã cập nhật và sửa lỗi từ \"${issue.word}\"! ✓")
            }
            .setNegativeButton("Để sau", null)
            .show()
    }

    /**
     * Lọc hiển thị các thẻ người dùng theo từ khóa tên hoặc email.
     */
    private fun filterUsers(query: String) {
        if (query.isEmpty()) {
            cardUser1.visibility = View.VISIBLE
            cardUser2.visibility = View.VISIBLE
            cardUser3.visibility = View.VISIBLE
            return
        }

        val match1 = "văn nguyễn xuân hòa".contains(query) || "xuanhoa.dev@tdc.edu.vn".contains(query)
        val match2 = "quản trị hệ thống".contains(query) || "admin@cassavas.edu.vn".contains(query)
        val match3 = "lê hoàng nguyên".contains(query) || "nguyen.le@tdc.edu.vn".contains(query)

        cardUser1.visibility = if (match1) View.VISIBLE else View.GONE
        cardUser2.visibility = if (match2) View.VISIBLE else View.GONE
        cardUser3.visibility = if (match3) View.VISIBLE else View.GONE
    }
}

