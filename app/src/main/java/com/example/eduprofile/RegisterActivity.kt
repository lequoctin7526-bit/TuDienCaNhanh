package com.example.eduprofile

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import com.example.eduprofile.data.showAppNotice
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.eduprofile.data.AppDatabaseHelper
import com.example.eduprofile.data.OfflineSession
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

/**
 * Màn hình Đăng ký tài khoản (100% Offline) — Phần phụ trách của Lê Quốc Tín (`RegisterActivity.kt`).
 *
 * 1. Tổng quan & Kiến trúc dữ liệu:
 * - Thuộc bộ 3 màn hình cửa ngõ của Lê Quốc Tín (cùng [LoginActivity] và [AddWordActivity]).
 * - Kết nối SQLite cục bộ qua [AppDatabaseHelper.getInstance] (`cassavas_offline.db`, bảng `users`)
 *   và SharedPreferences qua [OfflineSession].
 * - Tuân thủ quy ước nhóm: `onCreate()` -> `setControl()` -> `setupWindowInsets()` -> `setEvent()`.
 *
 * 2. Chỗ lấy dữ liệu (ĐỌC):
 * - `db.getUserByEmail(email)` (bảng `users`, gọi trong [handleRegister]): kiểm tra email đã tồn tại hay chưa
 *   để chống trùng trước khi tạo tài khoản mới.
 *
 * 3. Chỗ ghi dữ liệu (GHI):
 * - `db.registerUser(fullname, email, password, level, dailyGoal)` (bảng `users`, gọi trong [handleRegister]):
 *   tạo bản ghi tài khoản mới với `role = "USER"`, `is_blocked = 0` và các chỉ số học tập khởi tạo (streak, XP, số từ).
 * - `session.saveLoginSession(..., remember = true)` (SharedPreferences qua [OfflineSession]):
 *   đăng nhập ngay sau khi tạo tài khoản để vào thẳng [HomeActivity].
 *
 * 4. Ghi chú kỹ thuật:
 * - Kiểm tra trùng email dựa vào truy vấn `getUserByEmail` kết hợp ràng buộc `UNIQUE` của cột `email` trong bảng `users`.
 * - Mật khẩu hiện lưu trực tiếp vào cột `password`, chưa băm — cùng hạn chế như [LoginActivity] và là điểm cải tiến (BCrypt/SHA-256 + salt).
 * - Trình độ mặc định `"Trung cấp (B1 - B2)"` và mục tiêu mặc định `20 từ / ngày` nếu người dùng không đổi chip chọn.
 */
class RegisterActivity : AppCompatActivity() {

    private lateinit var mainRoot: View
    private lateinit var llBack: View
    private lateinit var tvNavLogin: TextView

    private lateinit var tilFullname: TextInputLayout
    private lateinit var etFullname: TextInputEditText

    private lateinit var tilEmail: TextInputLayout
    private lateinit var etEmail: TextInputEditText

    private lateinit var tilPassword: TextInputLayout
    private lateinit var etPassword: TextInputEditText

    private lateinit var tilConfirmPassword: TextInputLayout
    private lateinit var etConfirmPassword: TextInputEditText

    private lateinit var cgLevel: ChipGroup
    private lateinit var cgDailyGoal: ChipGroup
    private lateinit var cbAgreeTerms: MaterialCheckBox
    private lateinit var btnRegister: MaterialButton

    private lateinit var db: AppDatabaseHelper
    private lateinit var session: OfflineSession

    /** Khởi tạo màn hình, kết nối SQLite và SharedPreferences. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_register)

        // Kết nối SQLite (bảng `users`) và SharedPreferences (lưu phiên đăng nhập)
        db = AppDatabaseHelper.getInstance(this)
        session = OfflineSession(this)

        setControl()
        setupWindowInsets()
        setEvent()
    }

    /** Ánh xạ toàn bộ View từ `activity_register.xml` (chỉ gắn View, không đặt logic xử lý). */
    private fun setControl() {
        mainRoot = findViewById(R.id.main)
        llBack = findViewById(R.id.llBack)
        tvNavLogin = findViewById(R.id.tvNavLogin)
        tilFullname = findViewById(R.id.tilFullname)
        etFullname = findViewById(R.id.etFullname)
        tilEmail = findViewById(R.id.tilEmail)
        etEmail = findViewById(R.id.etEmail)
        tilPassword = findViewById(R.id.tilPassword)
        etPassword = findViewById(R.id.etPassword)
        tilConfirmPassword = findViewById(R.id.tilConfirmPassword)
        etConfirmPassword = findViewById(R.id.etConfirmPassword)
        cgLevel = findViewById(R.id.cgLevel)
        cgDailyGoal = findViewById(R.id.cgDailyGoal)
        cbAgreeTerms = findViewById(R.id.cbAgreeTerms)
        btnRegister = findViewById(R.id.btnRegister)
    }

    /** Thiết lập khoảng đệm an toàn cho thanh trạng thái và thanh điều hướng hệ thống. */
    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(mainRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }

    /**
     * Gán sự kiện tương tác:
     * - `llBack` và `tvNavLogin`: đóng màn Đăng ký, quay về [LoginActivity].
     * - `btnRegister`: gọi [handleRegister] để kiểm tra dữ liệu và tạo tài khoản vào SQLite.
     */
    private fun setEvent() {
        llBack.setOnClickListener {
            finish()
        }

        tvNavLogin.setOnClickListener {
            finish()
        }

        btnRegister.setOnClickListener {
            handleRegister()
        }
    }

    /**
     * Xử lý đăng ký tài khoản vào SQLite:
     * 1. Kiểm tra họ tên, email không rỗng, mật khẩu >= 8 ký tự, xác nhận mật khẩu phải khớp và bắt buộc tick `cbAgreeTerms`.
     * 2. ĐỌC bảng `users` qua `db.getUserByEmail(email)` để chống trùng email đã đăng ký trong dữ liệu Offline.
     * 3. Lấy trình độ từ chip `cgLevel` (mặc định `"Trung cấp (B1 - B2)"`) và mục tiêu ngày từ `cgDailyGoal` (mặc định `20`).
     * 4. GHI bản ghi tài khoản mới vào bảng `users` qua `db.registerUser(...)` (`role = "USER"`, `is_blocked = 0`).
     * 5. GHI phiên đăng nhập vào SharedPreferences (`session.saveLoginSession(..., remember = true)`).
     * 6. Chuyển thẳng sang [HomeActivity] với cờ `FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_CLEAR_TASK` để xóa back stack.
     */
    private fun handleRegister() {
        val fullname = etFullname.text?.toString()?.trim().orEmpty()
        val email = etEmail.text?.toString()?.trim().orEmpty()
        val password = etPassword.text?.toString()?.trim().orEmpty()
        val confirmPassword = etConfirmPassword.text?.toString()?.trim().orEmpty()
        val isTermsAgreed = cbAgreeTerms.isChecked

        var isValid = true

        // Kiểm tra hợp lệ họ tên, email, mật khẩu, xác nhận mật khẩu và điều khoản
        if (fullname.isEmpty()) {
            tilFullname.error = getString(R.string.err_empty_fullname)
            isValid = false
        } else {
            tilFullname.error = null
        }

        if (email.isEmpty()) {
            tilEmail.error = getString(R.string.err_empty_email)
            isValid = false
        } else {
            tilEmail.error = null
        }

        if (password.length < 8) {
            tilPassword.error = getString(R.string.err_password_short)
            isValid = false
        } else {
            tilPassword.error = null
        }

        if (confirmPassword != password) {
            tilConfirmPassword.error = getString(R.string.err_password_not_match)
            isValid = false
        } else {
            tilConfirmPassword.error = null
        }

        if (!isTermsAgreed) {
            showAppNotice(getString(R.string.err_terms_not_accepted))
            isValid = false
        }

        if (!isValid) return

        // ĐỌC bảng `users` qua getUserByEmail: chống trùng email trước khi chèn bản ghi mới (kết hợp UNIQUE trên cột email)
        if (db.getUserByEmail(email) != null) {
            tilEmail.error = "Email này đã được đăng ký trong hệ thống Offline"
            return
        }

        // Đọc trình độ (mặc định "Trung cấp (B1 - B2)") và mục tiêu số từ mỗi ngày (mặc định 20 từ / ngày) từ các Chip đã chọn
        val selectedLevelId = cgLevel.checkedChipId
        val selectedLevel = if (selectedLevelId != View.NO_ID) {
            findViewById<Chip>(selectedLevelId)?.text?.toString().orEmpty()
        } else "Trung cấp (B1 - B2)"

        val selectedGoalId = cgDailyGoal.checkedChipId
        val selectedGoalText = if (selectedGoalId != View.NO_ID) {
            findViewById<Chip>(selectedGoalId)?.text?.toString().orEmpty()
        } else "20 từ / ngày"
        val dailyGoal = selectedGoalText.filter { it.isDigit() }.toIntOrNull() ?: 20

        // GHI tài khoản mới vào bảng `users` (SQLite, role USER, is_blocked = 0) rồi GHI phiên đăng nhập ngay với remember = true
        val created = db.registerUser(
            fullname = fullname,
            email = email,
            password = password,
            level = selectedLevel,
            dailyGoal = dailyGoal
        )
        if (!created) {
            showAppNotice("Không thể tạo tài khoản cục bộ, vui lòng thử lại!")
            return
        }

        session.saveLoginSession(
            email = email,
            fullname = fullname,
            role = "USER",
            remember = true
        )

        showAppNotice("${getString(R.string.msg_register_success)}\nTrình độ: $selectedLevel - Mục tiêu: $selectedGoalText")

        val intent = Intent(this, HomeActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}

