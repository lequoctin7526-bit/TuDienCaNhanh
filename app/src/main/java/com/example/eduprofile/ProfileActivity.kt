package com.example.eduprofile

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.eduprofile.data.showAppNotice
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.eduprofile.data.AppDatabaseHelper
import com.example.eduprofile.data.CameraPermissionHelper
import com.example.eduprofile.data.FloatingBottomNavHelper
import com.example.eduprofile.data.MotionHelper
import com.example.eduprofile.data.OfflineSession
import com.example.eduprofile.data.ProfileMediaHelper
import com.example.eduprofile.reminder.ReminderHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.switchmaterial.SwitchMaterial
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

/**
 * Màn hình Tài khoản & Cài đặt (Offline):
 * - Đọc và cập nhật thông tin hồ sơ, ảnh đại diện/ảnh nền ([ProfileMediaHelper]), mật khẩu trong SQLite ([AppDatabaseHelper]).
 * - Lưu các tùy chọn phiên, giọng đọc TTS (US/UK), nhắc nhở ôn tập và trạng thái Camera vào SharedPreferences ([OfflineSession]).
 * - Quản lý quyền Runtime (`POST_NOTIFICATIONS`, `CAMERA`), phát âm thử qua [TextToSpeech] và xuất từ điển ra file `.CSV`/`.JSON`.
 */
class ProfileActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    // Containers
    private lateinit var mainRoot: View
    private lateinit var scrollContainer: View
    private lateinit var bottomNavContainer: LinearLayout

    // Header
    private lateinit var tvProfileTitle: TextView
    private lateinit var tvProfileSubtitle: TextView
    private lateinit var btnTopMenu: FrameLayout

    // Profile Card
    private lateinit var cardProfile: CardView
    private lateinit var ivCoverPhoto: ImageView
    private lateinit var btnEditCover: LinearLayout
    private lateinit var ivAvatar: ImageView
    private lateinit var btnEditAvatar: FrameLayout
    private lateinit var btnEditProfile: TextView
    private lateinit var tvUserName: TextView
    private lateinit var tvUserEmail: TextView
    private lateinit var tvUserRole: TextView

    // TTS & Learning Settings
    private lateinit var cardSettingsTTS: CardView
    private lateinit var pillVoiceUS: LinearLayout
    private lateinit var pillVoiceUK: LinearLayout
    private lateinit var tvVoiceUS: TextView
    private lateinit var tvVoiceUK: TextView
    private lateinit var layoutReminderTime: LinearLayout
    private lateinit var tvAlarmSub: TextView
    private lateinit var switchAlarmSM2: SwitchMaterial
    private lateinit var layoutCameraRow: LinearLayout
    private lateinit var tvCameraSub: TextView
    private lateinit var switchCameraAccess: SwitchMaterial
    private lateinit var btnExportFile: LinearLayout

    // Security & Session
    private lateinit var cardSecurity: CardView
    private lateinit var layoutChangePassword: LinearLayout
    private lateinit var btnLogout: LinearLayout

    // Bottom Navigation (6 Tabs)
    private lateinit var navHome: LinearLayout
    private lateinit var navLookup: LinearLayout
    private lateinit var navNotebook: LinearLayout
    private lateinit var navSRS: LinearLayout
    private lateinit var navStats: LinearLayout
    private lateinit var navAccount: LinearLayout

    // State
    private lateinit var db: AppDatabaseHelper
    private lateinit var session: OfflineSession
    private var isVoiceUS = true
    private var isBindingUi = false
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private val handler = Handler(Looper.getMainLooper())

    private val pickAvatarLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            handlePickedMedia(uri, "avatar", 512)
        }
    }

    private val pickCoverLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            handlePickedMedia(uri, "cover", 1280)
        }
    }

    /**
     * Sao chép và nén ảnh đã chọn vào bộ nhớ nội bộ ở luồng nền, sau đó cập nhật đường dẫn vào SQLite.
     */
    private fun handlePickedMedia(uri: android.net.Uri, kind: String, maxDimensionPx: Int) {
        val email = session.currentUserEmail
        Thread {
            val savedPath = ProfileMediaHelper.copyPickedImageToOfflineStorage(
                this, uri, email, kind, maxDimensionPx
            )
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (savedPath != null) {
                    if (kind == "avatar") {
                        saveProfileMedia(newAvatarPath = savedPath)
                        showAppNotice("Đã cập nhật ảnh đại diện Offline!")
                    } else {
                        saveProfileMedia(newCoverPath = savedPath)
                        showAppNotice("Đã cập nhật ảnh nền hồ sơ Offline!")
                    }
                } else {
                    showAppNotice(
                        if (kind == "avatar") "Không thể đọc ảnh đã chọn"
                        else "Không thể đọc ảnh nền đã chọn"
                    )
                }
            }
        }.start()
    }

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            session.reminderEnabled = true
            ReminderHelper.scheduleDailyReminder(this, session.reminderHour, session.reminderMinute)
            ReminderHelper.showReminderNotification(this)
            bindOfflineProfile()
            showAppNotice("Đã cấp quyền thông báo & đặt nhắc nhở lúc ${formatTime(session.reminderHour, session.reminderMinute)}")
        } else {
            session.reminderEnabled = false
            bindOfflineProfile()
            showAppNotice("Chưa cấp quyền thông báo trên thiết bị")
        }
    }

    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            session.cameraEnabled = true
            bindOfflineProfile()
            showAppNotice("Đã cấp quyền & bật Camera quét từ!")
        } else {
            session.cameraEnabled = false
            bindOfflineProfile()
            showAppNotice("Quyền Camera bị từ chối. Camera vẫn TẮT.")
        }
    }

    /** Khởi tạo Activity, nạp dữ liệu hồ sơ Offline, gán sự kiện và khởi tạo TextToSpeech. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_profile)

        db = AppDatabaseHelper.getInstance(this)
        session = OfflineSession(this)

        setControl()
        setupWindowInsets()
        bindOfflineProfile()
        setEvent()
        ((scrollContainer as? ViewGroup)?.getChildAt(0) as? ViewGroup)?.let {
            MotionHelper.staggerChildren(it)
        }

        tts = TextToSpeech(this, this)
    }

    /** Ánh xạ toàn bộ View từ layout `activity_profile.xml`. */
    private fun setControl() {
        mainRoot = findViewById(R.id.mainProfile)
        scrollContainer = findViewById(R.id.scrollContainer)
        bottomNavContainer = findViewById(R.id.bottomNavContainer)

        tvProfileTitle = findViewById(R.id.tvProfileTitle)
        tvProfileSubtitle = findViewById(R.id.tvProfileSubtitle)
        btnTopMenu = findViewById(R.id.btnTopMenu)

        cardProfile = findViewById(R.id.cardProfile)
        ivCoverPhoto = findViewById(R.id.ivCoverPhoto)
        btnEditCover = findViewById(R.id.btnEditCover)
        ivAvatar = findViewById(R.id.ivAvatar)
        btnEditAvatar = findViewById(R.id.btnEditAvatar)
        btnEditProfile = findViewById(R.id.btnEditProfile)
        tvUserName = findViewById(R.id.tvUserName)
        tvUserEmail = findViewById(R.id.tvUserEmail)
        tvUserRole = findViewById(R.id.tvUserRole)

        cardSettingsTTS = findViewById(R.id.cardSettingsTTS)
        pillVoiceUS = findViewById(R.id.pillVoiceUS)
        pillVoiceUK = findViewById(R.id.pillVoiceUK)
        tvVoiceUS = findViewById(R.id.tvVoiceUS)
        tvVoiceUK = findViewById(R.id.tvVoiceUK)
        layoutReminderTime = findViewById(R.id.layoutReminderTime)
        tvAlarmSub = findViewById(R.id.tvAlarmSub)
        switchAlarmSM2 = findViewById(R.id.switchAlarmSM2)
        layoutCameraRow = findViewById(R.id.layoutCameraRow)
        tvCameraSub = findViewById(R.id.tvCameraSub)
        switchCameraAccess = findViewById(R.id.switchCameraAccess)
        btnExportFile = findViewById(R.id.btnExportFile)

        cardSecurity = findViewById(R.id.cardSecurity)
        layoutChangePassword = findViewById(R.id.layoutChangePassword)
        btnLogout = findViewById(R.id.btnLogout)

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

    /** Đồng bộ lại thông tin hồ sơ và trạng thái quyền mỗi khi quay lại màn hình. */
    override fun onResume() {
        super.onResume()
        bindOfflineProfile()
    }

    /**
     * Đọc thông tin người dùng từ SQLite và các cài đặt từ [OfflineSession] (SharedPreferences) để hiển thị lên UI.
     */
    private fun bindOfflineProfile() {
        isBindingUi = true
        val user = db.getUserByEmail(session.currentUserEmail)
        tvUserName.text = user?.fullname ?: session.currentUserName
        tvUserEmail.text = user?.email ?: session.currentUserEmail
        val roleLabel = when (session.currentRole) {
            "ADMIN" -> "Quản trị viên • Offline SQLite"
            "GUEST" -> "Chế độ Khách • Offline SQLite"
            else -> "${user?.level ?: "Học viên"} • Offline SQLite"
        }
        tvUserRole.text = roleLabel

        ProfileMediaHelper.applyAvatar(ivAvatar, user?.avatarPath.orEmpty())
        ProfileMediaHelper.applyCover(ivCoverPhoto, user?.coverPath.orEmpty())

        isVoiceUS = session.voiceAccent != "UK"
        updateVoicePillsUI(isVoiceUS)

        val timeText = formatTime(session.reminderHour, session.reminderMinute)
        tvAlarmSub.text = if (session.reminderEnabled) {
            "Đang bật lúc $timeText • Chạm để đổi giờ hoặc gửi thử"
        } else {
            "Đang tắt • Bật công tắc để nhận nhắc nhở lúc $timeText"
        }
        switchAlarmSM2.isChecked = session.reminderEnabled

        val camActive = session.cameraEnabled && CameraPermissionHelper.hasCameraPermission(this)
        if (!camActive) session.cameraEnabled = false
        switchCameraAccess.isChecked = camActive
        tvCameraSub.text = if (camActive) {
            "Đang bật (Đã cấp quyền) • Chạm để mở quét từ"
        } else {
            "Mặc định đang tắt • Yêu cầu cấp quyền khi bật"
        }
        isBindingUi = false
    }

    /**
     * Gán sự kiện cho các nút sửa hồ sơ/ảnh, chuyển giọng đọc TTS, công tắc nhắc nhở/Camera (kèm xin quyền),
     * xuất CSV/JSON, đổi mật khẩu, đăng xuất và Bottom Navigation.
     */
    private fun setEvent() {
        btnTopMenu.setOnClickListener {
            startActivity(Intent(this, MenuActivity::class.java))
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.slide_in_left, R.anim.stay)
        }

        ivAvatar.setOnClickListener { showMediaActionDialog(isCover = false) }
        btnEditAvatar.setOnClickListener { showMediaActionDialog(isCover = false) }
        btnEditCover.setOnClickListener { showMediaActionDialog(isCover = true) }
        ivCoverPhoto.setOnClickListener { showMediaActionDialog(isCover = true) }
        btnEditProfile.setOnClickListener { showEditProfileDialog() }

        tvUserRole.setOnClickListener {
            if (session.currentRole == "ADMIN") {
                startActivity(Intent(this, AdminCmsActivity::class.java))
            } else {
                showAppNotice("Đăng nhập tài khoản Admin để mở Admin CMS")
            }
        }

        pillVoiceUS.setOnClickListener {
            if (!isVoiceUS) setVoiceAccent(isUS = true)
        }

        pillVoiceUK.setOnClickListener {
            if (isVoiceUS) setVoiceAccent(isUS = false)
        }

        layoutReminderTime.setOnClickListener {
            showReminderOptionsDialog()
        }

        switchAlarmSM2.setOnCheckedChangeListener { _, isChecked ->
            if (isBindingUi) return@setOnCheckedChangeListener
            if (isChecked) {
                if (ReminderHelper.hasNotificationPermission(this)) {
                    session.reminderEnabled = true
                    ReminderHelper.scheduleDailyReminder(this, session.reminderHour, session.reminderMinute)
                    ReminderHelper.showReminderNotification(this)
                    bindOfflineProfile()
                    showAppNotice("⏰ Đã bật nhắc nhở lúc ${formatTime(session.reminderHour, session.reminderMinute)} & gửi thử thông báo!")
                } else {
                    requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                session.reminderEnabled = false
                ReminderHelper.cancelDailyReminder(this)
                bindOfflineProfile()
                showAppNotice("Đã tắt thông báo nhắc ôn tập")
            }
        }

        layoutCameraRow.setOnClickListener {
            CameraPermissionHelper.requestCameraAndOpenScanner(this, session, requestCameraPermission)
        }

        switchCameraAccess.setOnCheckedChangeListener { _, isChecked ->
            if (isBindingUi) return@setOnCheckedChangeListener
            if (isChecked) {
                if (CameraPermissionHelper.hasCameraPermission(this)) {
                    session.cameraEnabled = true
                    bindOfflineProfile()
                    showAppNotice("Đã bật quyền Camera quét từ Offline")
                } else {
                    isBindingUi = true
                    switchCameraAccess.isChecked = false
                    isBindingUi = false
                    requestCameraPermission.launch(Manifest.permission.CAMERA)
                }
            } else {
                session.cameraEnabled = false
                bindOfflineProfile()
                showAppNotice("Đã tắt Camera (trạng thái mặc định)")
            }
        }

        btnExportFile.setOnClickListener {
            showExportDialog()
        }

        layoutChangePassword.setOnClickListener {
            showChangePasswordDialog()
        }

        btnLogout.setOnClickListener {
            showLogoutConfirmDialog()
        }

        navHome.setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            MotionHelper.navigateTab(this, intent, 5, 0)
        }

        navLookup.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, LookupActivity::class.java), 5, 1)
        }

        navNotebook.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, NotebookActivity::class.java), 5, 2)
        }

        navSRS.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, FlashcardActivity::class.java), 5, 3)
        }

        navStats.setOnClickListener {
            MotionHelper.navigateTab(this, Intent(this, StatsActivity::class.java), 5, 4)
        }

        navAccount.setOnClickListener {
            MotionHelper.playTabTapPulse(it)
            showAppNotice("Bạn đang ở màn hình Tài khoản & Cài đặt")
        }
    }

    /** Cập nhật màu sắc và nền cho hai nút chọn giọng đọc Mỹ (US) và Anh (UK). */
    private fun updateVoicePillsUI(isUS: Boolean) {
        if (isUS) {
            pillVoiceUS.setBackgroundResource(R.drawable.bg_pill_voice_active)
            tvVoiceUS.setTextColor(ContextCompat.getColor(this, android.R.color.white))
            pillVoiceUK.setBackgroundResource(R.drawable.bg_pill_voice_inactive)
            tvVoiceUK.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        } else {
            pillVoiceUK.setBackgroundResource(R.drawable.bg_pill_voice_active)
            tvVoiceUK.setTextColor(ContextCompat.getColor(this, android.R.color.white))
            pillVoiceUS.setBackgroundResource(R.drawable.bg_pill_voice_inactive)
            tvVoiceUS.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        }
    }

    /** Lưu lựa chọn giọng đọc (`US`/`UK`) vào [OfflineSession] và phát câu mẫu qua TTS. */
    private fun setVoiceAccent(isUS: Boolean) {
        isVoiceUS = isUS
        session.voiceAccent = if (isUS) "US" else "UK"
        updateVoicePillsUI(isUS)

        if (isTtsReady) {
            tts?.language = if (isUS) Locale.US else Locale.UK
            val phrase = if (isUS) "Default voice set to American English" else "Default voice set to British English"
            tts?.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, "TTS_VOICE")
        }
        showAppNotice(if (isUS) "Đã chọn giọng đọc chuẩn Mỹ (US)" else "Đã chọn giọng đọc chuẩn Anh (UK)")
    }

    /** Lưu tên hiển thị hoặc đường dẫn ảnh đại diện/ảnh nền mới vào SQLite và SharedPreferences. */
    private fun saveProfileMedia(
        newName: String? = null,
        newAvatarPath: String? = null,
        newCoverPath: String? = null
    ) {
        val user = db.getUserByEmail(session.currentUserEmail) ?: return
        val finalName = newName?.trim()?.takeIf { it.isNotEmpty() } ?: user.fullname
        val finalAvatar = newAvatarPath ?: user.avatarPath
        val finalCover = newCoverPath ?: user.coverPath
        db.updateUserProfile(user.email, finalName, finalAvatar, finalCover)
        session.currentUserName = finalName
        bindOfflineProfile()
    }

    /** Hiển thị hộp thoại chọn ảnh từ thư viện hoặc khôi phục ảnh mặc định cho avatar/ảnh nền. */
    private fun showMediaActionDialog(isCover: Boolean) {
        val title = if (isCover) "Chỉnh sửa ảnh nền hồ sơ" else "Chỉnh sửa ảnh đại diện"
        val items = arrayOf(
            "Chọn ảnh từ thư viện thiết bị",
            "Xóa để đưa về mặc định hệ thống"
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> {
                        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        if (isCover) pickCoverLauncher.launch(request) else pickAvatarLauncher.launch(request)
                    }
                    1 -> resetMediaToDefault(isCover)
                }
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    /** Xóa file ảnh cục bộ hiện tại và đặt lại đường dẫn ảnh rỗng trong SQLite. */
    private fun resetMediaToDefault(isCover: Boolean) {
        val user = db.getUserByEmail(session.currentUserEmail)
        if (isCover) {
            user?.coverPath?.let { ProfileMediaHelper.deleteMediaFile(it) }
            saveProfileMedia(newCoverPath = "")
        } else {
            user?.avatarPath?.let { ProfileMediaHelper.deleteMediaFile(it) }
            saveProfileMedia(newAvatarPath = "")
        }
        showAppNotice("Đã xóa và đưa về mặc định hệ thống!")
    }

    /**
     * Hiển thị hộp thoại chỉnh sửa tên và ảnh hồ sơ; kiểm tra giới hạn 7 ngày giữa các lần đổi tên qua [OfflineSession].
     */
    private fun showEditProfileDialog() {
        val user = db.getUserByEmail(session.currentUserEmail)
        val currentName = user?.fullname ?: session.currentUserName
        val lastEditedAt = session.getLastNameEditTime(session.currentUserEmail)
        val elapsedMs = System.currentTimeMillis() - lastEditedAt
        val remainingMs = NAME_EDIT_COOLDOWN_MS - elapsedMs
        val canEditName = lastEditedAt == 0L || remainingMs <= 0L

        val pad = (18 * resources.displayMetrics.density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, 0)
        }
        val etName = EditText(this).apply {
            hint = "Tên hiển thị"
            setText(currentName)
            isEnabled = canEditName
        }
        val tvNameHint = TextView(this).apply {
            textSize = 12f
            setPadding(0, (6 * resources.displayMetrics.density).toInt(), 0, (10 * resources.displayMetrics.density).toInt())
            if (canEditName) {
                setTextColor(ContextCompat.getColor(this@ProfileActivity, R.color.text_secondary))
                text = "Lưu ý: Sau khi đổi tên, bạn cần đợi 7 ngày mới có thể chỉnh sửa lại."
            } else {
                setTextColor(ContextCompat.getColor(this@ProfileActivity, R.color.admin_red_text))
                val remainingDays = ceil(remainingMs / (24.0 * 60.0 * 60.0 * 1000.0)).toInt().coerceAtLeast(1)
                val unlockDate = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                    .format(Date(lastEditedAt + NAME_EDIT_COOLDOWN_MS))
                text = "Tên chỉ được chỉnh sửa sau 7 ngày kể từ lần sửa trước (còn $remainingDays ngày, mở lại vào $unlockDate)."
            }
        }
        val btnPickAvatar = Button(this).apply {
            text = "Đổi Ảnh đại diện (Avatar)"
            setOnClickListener { showMediaActionDialog(isCover = false) }
        }
        val btnPickCover = Button(this).apply {
            text = "Đổi Ảnh nền hồ sơ"
            setOnClickListener { showMediaActionDialog(isCover = true) }
        }
        container.addView(etName)
        container.addView(tvNameHint)
        container.addView(btnPickAvatar)
        container.addView(btnPickCover)

        MaterialAlertDialogBuilder(this)
            .setTitle("Chỉnh sửa hồ sơ cá nhân")
            .setView(container)
            .setPositiveButton("Lưu tên & hồ sơ") { _, _ ->
                if (!canEditName) {
                    showAppNotice("Tên chưa đủ 7 ngày để chỉnh sửa lại!")
                    return@setPositiveButton
                }
                val newName = etName.text.toString().trim()
                when {
                    newName.isEmpty() -> {
                        showAppNotice("Tên hiển thị không được để trống!")
                    }
                    newName != currentName -> {
                        saveProfileMedia(newName = newName)
                        session.setLastNameEditTime(session.currentUserEmail, System.currentTimeMillis())
                        showAppNotice("Đã cập nhật tên thành công!")
                    }
                }
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    /** Hiển thị hộp thoại chọn giờ nhắc ôn tập hàng ngày hoặc gửi thông báo thử (có kiểm tra quyền `POST_NOTIFICATIONS`). */
    private fun showReminderOptionsDialog() {
        val options = arrayOf(
            "Chọn giờ nhắc hàng ngày (${formatTime(session.reminderHour, session.reminderMinute)})",
            "Gửi thông báo nhắc nhở thử ngay"
        )
        MaterialAlertDialogBuilder(this)
            .setTitle("Thông báo nhắc nhở ôn tập")
            .setItems(options) { _, which ->
                if (which == 0) {
                    TimePickerDialog(
                        this,
                        { _, hour, minute ->
                            session.reminderHour = hour
                            session.reminderMinute = minute
                            if (ReminderHelper.hasNotificationPermission(this)) {
                                session.reminderEnabled = true
                                ReminderHelper.scheduleDailyReminder(this, hour, minute)
                                bindOfflineProfile()
                                showAppNotice("Đã hẹn nhắc học mỗi ngày lúc ${formatTime(hour, minute)}")
                            } else {
                                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        session.reminderHour,
                        session.reminderMinute,
                        true
                    ).show()
                } else {
                    if (ReminderHelper.hasNotificationPermission(this)) {
                        ReminderHelper.showReminderNotification(this)
                        showAppNotice("Đã gửi thông báo nhắc nhở lên thanh trạng thái!")
                    } else {
                        requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    /** Định dạng giờ và phút thành chuỗi `HH:mm`. */
    private fun formatTime(hour: Int, minute: Int): String =
        String.format(Locale.getDefault(), "%02d:%02d", hour, minute)

    /** Hiển thị hộp thoại xuất toàn bộ từ điển ra file `.CSV` hoặc dữ liệu SM-2 ra `.JSON` từ SQLite. */
    private fun showExportDialog() {
        val options = arrayOf("Xuất toàn bộ từ điển (.CSV)", "Xuất dữ liệu ôn tập SM-2 (.JSON)")
        val exportDir = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: filesDir
        MaterialAlertDialogBuilder(this)
            .setTitle("Sao lưu & Xuất từ điển Offline")
            .setItems(options) { _, which ->
                val (file, count) = if (which == 0) {
                    db.exportWordsToCsv(exportDir)
                } else {
                    db.exportWordsToJson(exportDir)
                }
                showAppNotice("📁 Đã xuất $count từ ra file:\n${file.absolutePath}", longDuration = true)
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    /**
     * Hiển thị hộp thoại đổi mật khẩu: kiểm tra mật khẩu cũ, độ dài tối thiểu 6 ký tự và cập nhật trong SQLite.
     */
    private fun showChangePasswordDialog() {
        if (session.currentRole == "GUEST") {
            showAppNotice("Chế độ Khách không có mật khẩu. Vui lòng đăng ký tài khoản!")
            return
        }

        val builder = MaterialAlertDialogBuilder(this)
        builder.setTitle("Đổi mật khẩu tài khoản Offline")

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (20 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
        }

        val etOldPass = EditText(this).apply {
            hint = "Mật khẩu hiện tại"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val etNewPass = EditText(this).apply {
            hint = "Mật khẩu mới (tối thiểu 6 ký tự)"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val etConfirmPass = EditText(this).apply {
            hint = "Xác nhận mật khẩu mới"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        layout.addView(etOldPass)
        layout.addView(etNewPass)
        layout.addView(etConfirmPass)

        builder.setView(layout)
        builder.setPositiveButton("Cập nhật") { _, _ ->
            val oldP = etOldPass.text.toString().trim()
            val newP = etNewPass.text.toString().trim()
            val confirmP = etConfirmPass.text.toString().trim()
            if (oldP.isEmpty()) {
                showAppNotice("Vui lòng nhập mật khẩu hiện tại")
            } else if (newP.length < 6) {
                showAppNotice("Mật khẩu mới phải có tối thiểu 6 ký tự")
            } else if (newP != confirmP) {
                showAppNotice("Mật khẩu xác nhận không khớp")
            } else if (db.updateUserPassword(session.currentUserEmail, oldP, newP)) {
                showAppNotice("🔒 Đã cập nhật mật khẩu trong SQLite thành công!")
            } else {
                showAppNotice("Mật khẩu hiện tại không đúng!")
            }
        }
        builder.setNegativeButton("Hủy", null)
        builder.show()
    }

    /** Hiển thị hộp thoại xác nhận đăng xuất, xóa phiên trong [OfflineSession] và quay về [LoginActivity]. */
    private fun showLogoutConfirmDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Đăng xuất")
            .setMessage("Bạn có chắc chắn muốn đăng xuất khỏi tài khoản trên thiết bị này?")
            .setPositiveButton("Đăng xuất") { _, _ ->
                session.logout()
                showAppNotice("Đã đăng xuất thành công!")
                val intent = Intent(this, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    /** Callback khi khởi tạo TextToSpeech hoàn tất; thiết lập ngôn ngữ theo cấu hình US/UK. */
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val locale = if (session.voiceAccent == "UK") Locale.UK else Locale.US
            val result = tts?.setLanguage(locale)
            isTtsReady = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    /** Hủy các callback đang chờ và giải phóng tài nguyên TextToSpeech khi đóng Activity. */
    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val NAME_EDIT_COOLDOWN_MS = 7L * 24L * 60L * 60L * 1000L
    }
}

