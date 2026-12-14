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
import android.widget.Toast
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
    private var isBindingUi = false

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            session.reminderEnabled = true
            ReminderHelper.scheduleDailyReminder(this, session.reminderHour, session.reminderMinute)
            ReminderHelper.showReminderNotification(this)
            bindOfflineMenuData()
            Toast.makeText(this, "Đã bật thông báo nhắc học hàng ngày!", Toast.LENGTH_SHORT).show()
        } else {
            session.reminderEnabled = false
            bindOfflineMenuData()
            Toast.makeText(this, "Bạn chưa cấp quyền thông báo", Toast.LENGTH_SHORT).show()
        }
    }

    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            session.cameraEnabled = true
            bindOfflineMenuData()
            Toast.makeText(this, "Đã cấp quyền & bật Camera quét từ!", Toast.LENGTH_SHORT).show()
        } else {
            session.cameraEnabled = false
            bindOfflineMenuData()
            Toast.makeText(this, "Quyền Camera bị từ chối. Camera vẫn TẮT.", Toast.LENGTH_SHORT).show()
        }
    }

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

    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(menuRoot) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            menuScrollView.setPadding(0, systemBars.top, 0, systemBars.bottom)
            insets
        }
    }

    private fun bindOfflineMenuData() {
        isBindingUi = true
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

        switchOffline.isChecked = session.offlineModeEnabled
        switchReminder.isChecked = session.reminderEnabled
        val camActive = session.cameraEnabled && CameraPermissionHelper.hasCameraPermission(this)
        if (!camActive) session.cameraEnabled = false
        switchCameraMenu.isChecked = camActive
        switchDarkMode.isChecked = AppCompatDelegate.getDefaultNightMode() == AppCompatDelegate.MODE_NIGHT_YES
        isBindingUi = false
    }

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

        menuItemExport.setOnClickListener {
            val exportDir = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: filesDir
            val (file, count) = db.exportWordsToCsv(exportDir)
            Toast.makeText(this, "Đã xuất $count từ ra CSV:\n${file.absolutePath}", Toast.LENGTH_LONG).show()
        }

        menuItemImport.setOnClickListener {
            Toast.makeText(
                this,
                "Kho Offline SQLite hiện có ${db.getDictionaryWords().size} từ vựng sẵn sàng sử dụng!",
                Toast.LENGTH_SHORT
            ).show()
        }

        menuItemOffline.setOnClickListener {
            switchOffline.isChecked = !switchOffline.isChecked
        }

        switchOffline.setOnCheckedChangeListener { _, isChecked ->
            session.offlineModeEnabled = isChecked
            val msg = if (isChecked) {
                "Đã kích hoạt Từ điển Offline SQLite (không cần mạng)"
            } else {
                "Đã tắt chế độ ưu tiên Offline"
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

        menuItemReminder.setOnClickListener {
            switchReminder.isChecked = !switchReminder.isChecked
        }

        switchReminder.setOnCheckedChangeListener { _, isChecked ->
            if (isBindingUi) return@setOnCheckedChangeListener
            if (isChecked) {
                if (ReminderHelper.hasNotificationPermission(this)) {
                    session.reminderEnabled = true
                    ReminderHelper.scheduleDailyReminder(this, session.reminderHour, session.reminderMinute)
                    ReminderHelper.showReminderNotification(this)
                    Toast.makeText(this, "Đã đặt lịch nhắc ôn tập hàng ngày!", Toast.LENGTH_SHORT).show()
                } else {
                    isBindingUi = true
                    switchReminder.isChecked = false
                    isBindingUi = false
                    requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                session.reminderEnabled = false
                ReminderHelper.cancelDailyReminder(this)
                Toast.makeText(this, "Đã tắt thông báo nhắc ôn tập", Toast.LENGTH_SHORT).show()
            }
        }

        menuItemCamera.setOnClickListener {
            CameraPermissionHelper.requestCameraAndOpenScanner(this, session, requestCameraPermission)
        }

        switchCameraMenu.setOnCheckedChangeListener { _, isChecked ->
            if (isBindingUi) return@setOnCheckedChangeListener
            if (isChecked) {
                if (CameraPermissionHelper.hasCameraPermission(this)) {
                    session.cameraEnabled = true
                    Toast.makeText(this, "Đã bật Camera quét từ Offline", Toast.LENGTH_SHORT).show()
                } else {
                    isBindingUi = true
                    switchCameraMenu.isChecked = false
                    isBindingUi = false
                    requestCameraPermission.launch(Manifest.permission.CAMERA)
                }
            } else {
                session.cameraEnabled = false
                Toast.makeText(this, "Đã tắt Camera (trạng thái mặc định)", Toast.LENGTH_SHORT).show()
            }
        }

        menuItemDarkMode.setOnClickListener {
            switchDarkMode.isChecked = !switchDarkMode.isChecked
        }

        switchDarkMode.setOnCheckedChangeListener { _, isChecked ->
            session.darkModeEnabled = isChecked
            if (isChecked) {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
                Toast.makeText(this, "Đã bật Giao diện Ban đêm (Dark Mode)", Toast.LENGTH_SHORT).show()
            } else {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
                Toast.makeText(this, "Đã bật Giao diện Ban ngày (Light Mode)", Toast.LENGTH_SHORT).show()
            }
        }

        menuItemAdminCms.setOnClickListener {
            closeMenuWithAnimation()
            startActivity(Intent(this, AdminCmsActivity::class.java))
        }

        menuItemLogout.setOnClickListener {
            session.logout()
            Toast.makeText(this, "Đã đăng xuất khỏi tài khoản", Toast.LENGTH_SHORT).show()
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }

        tvMenuProjectLink.setOnClickListener {
            Toast.makeText(this, "Cassavas Lexicon - Offline SQLite Edition", Toast.LENGTH_SHORT).show()
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                closeMenuWithAnimation()
            }
        })
    }

    private fun closeMenuWithAnimation() {
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(R.anim.stay, R.anim.slide_out_left)
    }
}

