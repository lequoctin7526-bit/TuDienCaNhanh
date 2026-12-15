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
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import com.example.eduprofile.data.AppDatabaseHelper
import com.example.eduprofile.data.FloatingBottomNavHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder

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

    override fun onResume() {
        super.onResume()
        bindOfflineAdminData()
    }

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

    private fun bindOfflineAdminData() {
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

    private fun setEvent() {
        btnAdminExit.setOnClickListener { finish() }

        tabPending.setOnClickListener { switchTab(0) }
        tabUsers.setOnClickListener { switchTab(1) }
        tabPacksIssues.setOnClickListener { switchTab(2) }

        cardKpiPending.setOnClickListener { switchTab(0) }
        cardKpiReports.setOnClickListener {
            switchTab(2)
            scrollContainer.post {
                val targetY = layoutContentPacksIssues.top + tvHeaderIssuesSection.top
                scrollContainer.smoothScrollTo(0, targetY)
            }
        }

        btnImportCsv.setOnClickListener {
            val exportDir = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: filesDir
            val (file, count) = db.exportWordsToCsv(exportDir)
            Toast.makeText(this, "Đã sao lưu $count từ điển Offline ra CSV:\n${file.name}", Toast.LENGTH_LONG).show()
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
            Toast.makeText(this, "Đã đổi quyền ${u.fullname} thành $newRole (SQLite)", Toast.LENGTH_SHORT).show()
        }
        btnToggleBlockUser1.setOnClickListener {
            val u = managedUsers.getOrNull(0) ?: return@setOnClickListener
            val nextBlocked = !u.isBlocked
            db.toggleUserBlocked(u.id, nextBlocked)
            bindOfflineAdminData()
            Toast.makeText(this, if (nextBlocked) "Đã khóa ${u.fullname}" else "Đã mở khóa ${u.fullname}", Toast.LENGTH_SHORT).show()
        }

        btnChangeRoleUser2.setOnClickListener {
            Toast.makeText(this, "Tài khoản Quản trị viên cấp cao nhất", Toast.LENGTH_SHORT).show()
        }
        btnToggleBlockUser2.setOnClickListener {
            Toast.makeText(this, "Không thể khóa tài khoản Root Admin!", Toast.LENGTH_SHORT).show()
        }

        btnChangeRoleUser3.setOnClickListener {
            val u = managedUsers.getOrNull(2) ?: return@setOnClickListener
            val newRole = db.toggleUserRole(u.id)
            bindOfflineAdminData()
            Toast.makeText(this, "Đã đổi quyền ${u.fullname} thành $newRole (SQLite)", Toast.LENGTH_SHORT).show()
        }
        btnToggleBlockUser3.setOnClickListener {
            val u = managedUsers.getOrNull(2) ?: return@setOnClickListener
            val nextBlocked = !u.isBlocked
            db.toggleUserBlocked(u.id, nextBlocked)
            bindOfflineAdminData()
            Toast.makeText(this, if (nextBlocked) "Đã khóa ${u.fullname}" else "Đã mở khóa ${u.fullname}", Toast.LENGTH_SHORT).show()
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
                        Toast.makeText(this, "Đã duyệt \"${word.word}\" vào SQLite thành công! 🎉", Toast.LENGTH_SHORT).show()
                    }
                    .start()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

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
                        Toast.makeText(this, "Đã từ chối từ vựng \"${word.word}\".", Toast.LENGTH_SHORT).show()
                    }
                    .start()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun updatePendingCounters() {
        tvKpiPendingCount.text = "$pendingWordCount từ"
        tabPending.text = "Duyệt từ ($pendingWordCount)"
        tvHeaderPendingSection.text = "ĐÓNG GÓP CHỜ PHÊ DUYỆT ($pendingWordCount)"
    }

    private fun updateIssueCounters() {
        tvKpiReportsCount.text = "$errorReportCount lỗi"
        tvHeaderIssuesSection.text = "BÁO LỖI NỘI DUNG TỪ HỌC VIÊN ($errorReportCount)"
    }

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

    private fun togglePackState(btnToggle: TextView, pack: AppDatabaseHelper.StudyPackRecord) {
        val nextPublished = !pack.isPublished
        db.setStudyPackPublished(pack.id, nextPublished)
        bindOfflineAdminData()
        val msg = if (nextPublished) {
            "Đã phát hành gói \"${pack.title}\" trong SQLite Offline"
        } else {
            "Đã chuyển gói \"${pack.title}\" về bản nháp"
        }
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun resolveIssue(btnResolve: TextView, issue: AppDatabaseHelper.IssueRecord) {
        if (issue.isResolved) {
            Toast.makeText(this, "Báo lỗi này đã được xử lý xong", Toast.LENGTH_SHORT).show()
            return
        }

        MaterialAlertDialogBuilder(this)
            .setTitle("Xử lý báo lỗi từ vựng")
            .setMessage("Cập nhật phiên âm / giải nghĩa cho từ \"${issue.word}\" trong SQLite?")
            .setPositiveButton("Đã chỉnh sửa & Hoàn tất") { _, _ ->
                db.resolveIssueReport(issue.id)
                bindOfflineAdminData()
                Toast.makeText(this, "Đã cập nhật và sửa lỗi từ \"${issue.word}\"! ✓", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Để sau", null)
            .show()
    }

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

