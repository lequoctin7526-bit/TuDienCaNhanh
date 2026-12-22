package com.example.eduprofile

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.example.eduprofile.data.showAppNotice
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import com.example.eduprofile.data.AppDatabaseHelper
import com.example.eduprofile.data.CameraPermissionHelper
import com.example.eduprofile.data.OfflineSession
import com.example.eduprofile.reminder.ReminderHelper
import com.google.android.material.materialswitch.MaterialSwitch

/**
 * Màn hình Menu trượt (Drawer Menu) của ứng dụng.
 *
 * Chức năng chính:
 * - Hiển thị hồ sơ tóm tắt, chuỗi ngày học (streak) và tiến độ mục tiêu từ SQLite ([AppDatabaseHelper]).
 * - Điều hướng nhanh tới các chức năng học tập, quản trị CMS và xuất dữ liệu từ vựng ra file CSV.
 * - Quản lý các cài đặt cục bộ lưu trong [OfflineSession] (SharedPreferences):
 *   chế độ Offline, nhắc học hàng ngày (xin quyền `POST_NOTIFICATIONS`),
 *   Camera quét từ (xin quyền `CAMERA`) và Dark Mode ([AppCompatDelegate]).
 */
class MenuActivity : AppCompatActivity() {

    private lateinit var menuRoot: View
    private lateinit var drawerContainer: LinearLayout
    private lateinit var menuScrollView: NestedScrollView
    private lateinit var viewDismissBackdrop: View
    private lateinit var btnMenuClose: FrameLayout

    // Header User Card
    private lateinit var tvMenuUserName: TextView
    private lateinit var tvMenuUserSub: TextView
    private lateinit var tvMenuStreak: TextView
    private lateinit var tvMenuProgressCount: TextView
    private lateinit var pbMenuStreak: ProgressBar

    // Section 1: Không gian học tập
    private lateinit var menuItemLookup: LinearLayout
    private lateinit var menuItemNotebook: LinearLayout
    private lateinit var menuItemSRS: LinearLayout
    private lateinit var menuItemStats: LinearLayout

    // Section 2: Quản lý dữ liệu & Cài đặt
    private lateinit var menuItemExport: LinearLayout
    private lateinit var menuItemImport: LinearLayout
    private lateinit var menuItemOffline: LinearLayout
    private lateinit var switchOffline: MaterialSwitch
    private lateinit var menuItemReminder: LinearLayout
    private lateinit var switchReminder: MaterialSwitch
    private lateinit var menuItemCamera: LinearLayout
    private lateinit var switchCameraMenu: MaterialSwitch
    private lateinit var menuItemDarkMode: LinearLayout
    private lateinit var switchDarkMode: MaterialSwitch
    private lateinit var menuItemAdminCms: LinearLayout
    private lateinit var menuItemLogout: LinearLayout

    // Footer
    private lateinit var tvMenuProjectLink: TextView

    private lateinit var db: AppDatabaseHelper
    private lateinit var session: OfflineSession
    // Cờ tránh kích hoạt listener của Switch khi đang đồng bộ dữ liệu lên UI
    private var isBindingUi = false

    // Launcher xin quyền thông báo (Android 13+): lưu cài đặt vào OfflineSession và đặt lịch nhắc
    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            session.reminderEnabled = true
            ReminderHelper.scheduleDailyReminder(this, session.reminderHour, session.reminderMinute)
            ReminderHelper.showReminderNotification(this)
            bindOfflineMenuData()
            showAppNotice("Đã bật thông báo nhắc học hàng ngày!")
        } else {
            session.reminderEnabled = false
            bindOfflineMenuData()
            showAppNotice("Bạn chưa cấp quyền thông báo")
        }
    }

    // Launcher xin quyền Camera: cập nhật trạng thái vào OfflineSession (SharedPreferences)
    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            session.cameraEnabled = true
            bindOfflineMenuData()
            showAppNotice("Đã cấp quyền & bật Camera quét từ!")
        } else {
            session.cameraEnabled = false
            bindOfflineMenuData()
            showAppNotice("Quyền Camera bị từ chối. Camera vẫn TẮT.")
        }
    }

    /**
     * Khởi tạo giao diện drawer menu, kết nối SQLite ([AppDatabaseHelper]) và [OfflineSession].
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_menu)

        db = AppDatabaseHelper.getInstance(this)
        session = OfflineSession(this)

        setControl()
        setupWindowInsets()
        bindOfflineMenuData()
        setEvent()
    }

    /**
     * Ánh xạ các view trong layout `activity_menu`.
     */
    private fun setControl() {
        menuRoot = findViewById(R.id.menuRoot)
        drawerContainer = findViewById(R.id.drawerContainer)
        menuScrollView = findViewById(R.id.menuScrollView)
        viewDismissBackdrop = findViewById(R.id.viewDismissBackdrop)
        btnMenuClose = findViewById(R.id.btnMenuClose)

        tvMenuUserName = findViewById(R.id.tvMenuUserName)
        tvMenuUserSub = findViewById(R.id.tvMenuUserSub)
        tvMenuStreak = findViewById(R.id.tvMenuStreak)
        tvMenuProgressCount = findViewById(R.id.tvMenuProgressCount)
        pbMenuStreak = findViewById(R.id.pbMenuStreak)

        menuItemLookup = findViewById(R.id.menuItemLookup)
        menuItemNotebook = findViewById(R.id.menuItemNotebook)
        menuItemSRS = findViewById(R.id.menuItemSRS)
        menuItemStats = findViewById(R.id.menuItemStats)

        menuItemExport = findViewById(R.id.menuItemExport)
        menuItemImport = findViewById(R.id.menuItemImport)
        menuItemOffline = findViewById(R.id.menuItemOffline)
        switchOffline = findViewById(R.id.switchOffline)
        menuItemReminder = findViewById(R.id.menuItemReminder)
        switchReminder = findViewById(R.id.switchReminder)
        menuItemCamera = findViewById(R.id.menuItemCamera)
        switchCameraMenu = findViewById(R.id.switchCameraMenu)
        menuItemDarkMode = findViewById(R.id.menuItemDarkMode)
        switchDarkMode = findViewById(R.id.switchDarkMode)
        menuItemAdminCms = findViewById(R.id.menuItemAdminCms)
        menuItemLogout = findViewById(R.id.menuItemLogout)

        tvMenuProjectLink = findViewById(R.id.tvMenuProjectLink)
    }

    /**
     * Căn lề trên/dưới cho vùng cuộn menu theo kích thước system bars.
     */
    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(menuRoot) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            menuScrollView.setPadding(0, systemBars.top, 0, systemBars.bottom)
            insets
        }
    }

    /**
     * Đọc dữ liệu người dùng từ SQLite và trạng thái cài đặt từ [OfflineSession] (SharedPreferences)
     * để hiển thị lên header và các công tắc (Switch).
     */
    private fun bindOfflineMenuData() {
        isBindingUi = true
        // Đọc thông tin học viên, streak và tiến độ hôm nay từ SQLite
        val user = db.getUserByEmail(session.currentUserEmail)
        tvMenuUserName.text = user?.fullname ?: session.currentUserName
        tvMenuUserSub.text = "${user?.level ?: "Offline"} • SQLite Mode"
        val streak = user?.streakDays ?: 1
        val reviewed = user?.todayReviewed ?: 0
        val goal = user?.dailyGoal ?: 20
        tvMenuStreak.text = "🔥 Chuỗi $streak ngày liên tiếp"
        tvMenuProgressCount.text = "$reviewed/$goal từ"
        pbMenuStreak.max = maxOf(1, goal)
        pbMenuStreak.progress = minOf(reviewed, pbMenuStreak.max)

        // Đồng bộ trạng thái các switch từ SharedPreferences và kiểm tra quyền Camera thực tế
        switchOffline.isChecked = session.offlineModeEnabled
        switchReminder.isChecked = session.reminderEnabled
        val camActive = session.cameraEnabled && CameraPermissionHelper.hasCameraPermission(this)
        if (!camActive) session.cameraEnabled = false
        switchCameraMenu.isChecked = camActive
        switchDarkMode.isChecked = AppCompatDelegate.getDefaultNightMode() == AppCompatDelegate.MODE_NIGHT_YES
        isBindingUi = false
    }

    /**
     * Thiết lập sự kiện click cho các mục điều hướng, xuất CSV, bật/tắt cài đặt, đăng xuất và nút Back.
     */
    private fun setEvent() {
        btnMenuClose.setOnClickListener {
            closeMenuWithAnimation()
        }

        viewDismissBackdrop.setOnClickListener {
            closeMenuWithAnimation()
        }

        menuItemLookup.setOnClickListener {
            closeMenuWithAnimation()
            startActivity(Intent(this, LookupActivity::class.java))
        }

        menuItemNotebook.setOnClickListener {
            closeMenuWithAnimation()
            startActivity(Intent(this, NotebookActivity::class.java))
        }

        menuItemSRS.setOnClickListener {
            closeMenuWithAnimation()
            startActivity(Intent(this, FlashcardActivity::class.java))
        }

        menuItemStats.setOnClickListener {
            closeMenuWithAnimation()
            startActivity(Intent(this, StatsActivity::class.java))
        }

        // Xuất toàn bộ từ vựng trong SQLite ra file CSV tại thư mục Documents của app
        menuItemExport.setOnClickListener {
            val exportDir = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: filesDir
            val (file, count) = db.exportWordsToCsv(exportDir)
            showAppNotice("Đã xuất $count từ ra CSV:\n${file.absolutePath}", longDuration = true)
        }

        menuItemImport.setOnClickListener {
            showAppNotice("Kho Offline SQLite hiện có ${db.getDictionaryWords().size} từ vựng sẵn sàng sử dụng!")
        }

        menuItemOffline.setOnClickListener {
            switchOffline.isChecked = !switchOffline.isChecked
        }

        // Lưu lựa chọn chế độ Offline vào SharedPreferences (OfflineSession)
        switchOffline.setOnCheckedChangeListener { _, isChecked ->
            session.offlineModeEnabled = isChecked
            val msg = if (isChecked) {
                "Đã kích hoạt Từ điển Offline SQLite (không cần mạng)"
            } else {
                "Đã tắt chế độ ưu tiên Offline"
            }
            showAppNotice(msg)
        }

        menuItemReminder.setOnClickListener {
            switchReminder.isChecked = !switchReminder.isChecked
        }

        // Bật/tắt nhắc học: kiểm tra quyền thông báo trước khi đặt lịch qua ReminderHelper
        switchReminder.setOnCheckedChangeListener { _, isChecked ->
            if (isBindingUi) return@setOnCheckedChangeListener
            if (isChecked) {
                if (ReminderHelper.hasNotificationPermission(this)) {
                    session.reminderEnabled = true
                    ReminderHelper.scheduleDailyReminder(this, session.reminderHour, session.reminderMinute)
                    ReminderHelper.showReminderNotification(this)
                    showAppNotice("Đã đặt lịch nhắc ôn tập hàng ngày!")
                } else {
                    isBindingUi = true
                    switchReminder.isChecked = false
                    isBindingUi = false
                    requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                session.reminderEnabled = false
                ReminderHelper.cancelDailyReminder(this)
                showAppNotice("Đã tắt thông báo nhắc ôn tập")
            }
        }

        menuItemCamera.setOnClickListener {
            CameraPermissionHelper.requestCameraAndOpenScanner(this, session, requestCameraPermission)
        }

        // Bật/tắt Camera quét từ: kiểm tra quyền CAMERA và lưu trạng thái vào OfflineSession
        switchCameraMenu.setOnCheckedChangeListener { _, isChecked ->
            if (isBindingUi) return@setOnCheckedChangeListener
            if (isChecked) {
                if (CameraPermissionHelper.hasCameraPermission(this)) {
                    session.cameraEnabled = true
                    showAppNotice("Đã bật Camera quét từ Offline")
                } else {
                    isBindingUi = true
                    switchCameraMenu.isChecked = false
                    isBindingUi = false
                    requestCameraPermission.launch(Manifest.permission.CAMERA)
                }
            } else {
                session.cameraEnabled = false
                showAppNotice("Đã tắt Camera (trạng thái mặc định)")
            }
        }

        menuItemDarkMode.setOnClickListener {
            switchDarkMode.isChecked = !switchDarkMode.isChecked
        }

        // Lưu chế độ Sáng/Tối vào OfflineSession và áp dụng ngay qua AppCompatDelegate
        switchDarkMode.setOnCheckedChangeListener { _, isChecked ->
            session.darkModeEnabled = isChecked
            if (isChecked) {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
                showAppNotice("Đã bật Giao diện Ban đêm (Dark Mode)")
            } else {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
                showAppNotice("Đã bật Giao diện Ban ngày (Light Mode)")
            }
        }

        menuItemAdminCms.setOnClickListener {
            closeMenuWithAnimation()
            startActivity(Intent(this, AdminCmsActivity::class.java))
        }

        // Xóa phiên đăng nhập trong SharedPreferences và quay về màn hình Login
        menuItemLogout.setOnClickListener {
            session.logout()
            showAppNotice("Đã đăng xuất khỏi tài khoản")
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }

        tvMenuProjectLink.setOnClickListener {
            showAppNotice("Cassavas Lexicon - Offline SQLite Edition")
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                closeMenuWithAnimation()
            }
        })
    }

    /**
     * Đóng menu kèm hiệu ứng trượt sang trái.
     */
    private fun closeMenuWithAnimation() {
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(R.anim.stay, R.anim.slide_out_left)
    }
}

