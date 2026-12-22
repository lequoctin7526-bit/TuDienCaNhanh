package com.example.eduprofile

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.example.eduprofile.data.showAppNotice
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.eduprofile.data.AppDatabaseHelper
import com.example.eduprofile.data.OfflineSession
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

/**
 * Màn hình Đăng nhập (100% Offline) — Phần phụ trách của Lê Quốc Tín (`LoginActivity.kt`).
 *
 * 1. Tổng quan & Kiến trúc dữ liệu:
 * - Là một trong 3 màn hình cửa ngõ của Cassavas Lexicon (cùng [RegisterActivity] và [AddWordActivity]).
 * - Kết nối SQLite cục bộ qua singleton [AppDatabaseHelper.getInstance] (`cassavas_offline.db`), bảng `users`.
 * - Lưu phiên đăng nhập hiện tại (email, họ tên, role, cờ ghi nhớ) vào SharedPreferences qua [OfflineSession].
 * - Tuân thủ quy ước nhóm: `onCreate()` -> `setControl()` (ánh xạ View) -> `setupWindowInsets()` -> `setEvent()` (gán sự kiện).
 * - Ứng dụng chạy 100% offline: không có đăng nhập Google, không đồng bộ đám mây; không có nút Khách riêng trên màn hình này
 *   (tài khoản `GUEST` tồn tại trong dữ liệu gốc và lớp [OfflineSession] có `startGuestSession()` phục vụ luồng khác).
 *
 * 2. Chỗ lấy dữ liệu (ĐỌC):
 * - `db.getUserByEmail(email)` (bảng `users`, gọi trong [handleLogin]): kiểm tra tài khoản tồn tại và cờ khóa `isBlocked`.
 * - `db.authenticateUser(email, password)` (bảng `users`, gọi trong [handleLogin]): đối chiếu email + mật khẩu và lấy `role`.
 *
 * 3. Chỗ ghi dữ liệu (GHI):
 * - `session.saveLoginSession(...)` (SharedPreferences qua [OfflineSession], gọi trong [handleLogin]): lưu phiên và cờ `cbRememberMe`.
 * - `db.resetPasswordOffline(targetEmail, newPass)` (bảng `users`, cột `password`, gọi trong [showOfflineResetPasswordDialog]):
 *   cập nhật mật khẩu mới trực tiếp trong SQLite.
 *
 * 4. Dữ liệu gốc (Seed) & Ghi chú kỹ thuật:
 * - SQLite nạp sẵn tài khoản mẫu trong `seedInitialData()` (gọi từ `onCreate`) và migration `onUpgrade()`:
 *   gồm `user` / `123456` (USER), `a` / `a` (USER), `xuanhoa.dev@tdc.edu.vn` (USER), `admin@cassavas.edu.vn` (ADMIN),
 *   `nguyen.le@tdc.edu.vn` (USER) và Khách Offline (`GUEST`) để kiểm tra phân quyền ngay lần đầu mở app.
 * - `authenticateUser` dùng truy vấn tham số hóa (`SELECT * FROM users WHERE LOWER(email) = LOWER(?) AND password = ?`)
 *   nên tránh được SQL injection; tuy nhiên mật khẩu hiện lưu văn bản gốc (hướng cải tiến: băm BCrypt hoặc SHA-256 + salt).
 * - Tài khoản bị khóa (`isBlocked`) bị chặn ở bước kiểm tra tồn tại, trước khi đối chiếu mật khẩu.
 * - Khôi phục mật khẩu offline chỉ cần biết email tài khoản cục bộ (phù hợp đồ án offline nhưng là hạn chế bảo mật cần lưu ý).
 */
class LoginActivity : AppCompatActivity() {

    private lateinit var mainRoot: View

    private lateinit var tilEmail: TextInputLayout
    private lateinit var etEmail: TextInputEditText
    private lateinit var tilPassword: TextInputLayout
    private lateinit var etPassword: TextInputEditText
    private lateinit var cbRememberMe: MaterialCheckBox
    private lateinit var tvForgotPassword: TextView
    private lateinit var btnLogin: MaterialButton
    private lateinit var tvRegister: TextView

    private lateinit var db: AppDatabaseHelper
    private lateinit var session: OfflineSession

    /** Khởi tạo màn hình, áp dụng chế độ Sáng/Tối từ SharedPreferences và kết nối SQLite. */
    override fun onCreate(savedInstanceState: Bundle?) {
        session = OfflineSession(this)
        AppCompatDelegate.setDefaultNightMode(
            if (session.darkModeEnabled) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )

        super.onCreate(savedInstanceState)

        // Kết nối SQLite cục bộ (cassavas_offline.db) làm nguồn xác thực tài khoản
        db = AppDatabaseHelper.getInstance(this)

        // Nếu người dùng đã đăng nhập trước đó (chưa bấm Đăng xuất), tự động vào thẳng màn hình chính
        if (session.isLoggedIn) {
            val savedUser = db.getUserByEmail(session.currentUserEmail)
            if (savedUser != null && !savedUser.isBlocked) {
                val targetActivity = if (savedUser.role == "ADMIN") {
                    AdminCmsActivity::class.java
                } else {
                    HomeActivity::class.java
                }
                startActivity(Intent(this, targetActivity))
                finish()
                return
            } else {
                session.logout()
            }
        }

        enableEdgeToEdge()
        setContentView(R.layout.activity_login)

        setControl()
        setupWindowInsets()
        setEvent()
    }

    /** Ánh xạ toàn bộ View từ `activity_login.xml` (chỉ gắn ID View, không đặt logic xử lý tại đây). */
    private fun setControl() {
        mainRoot = findViewById(R.id.main)

        tilEmail = findViewById(R.id.tilEmail)
        etEmail = findViewById(R.id.etEmail)
        tilPassword = findViewById(R.id.tilPassword)
        etPassword = findViewById(R.id.etPassword)
        cbRememberMe = findViewById(R.id.cbRememberMe)
        tvForgotPassword = findViewById(R.id.tvForgotPassword)
        btnLogin = findViewById(R.id.btnLogin)
        tvRegister = findViewById(R.id.tvRegister)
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
     * Gán sự kiện click cho các thành phần tương tác:
     * - `btnLogin`: gọi [handleLogin] để xác thực từ SQLite.
     * - `tvForgotPassword`: mở hộp thoại [showOfflineResetPasswordDialog] đổi mật khẩu offline.
     * - `tvRegister`: chuyển sang màn hình Đăng ký ([RegisterActivity]).
     */
    private fun setEvent() {
        btnLogin.setOnClickListener {
            handleLogin()
        }

        tvForgotPassword.setOnClickListener {
            showOfflineResetPasswordDialog()
        }

        tvRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    /**
     * Xử lý đăng nhập Offline từ SQLite:
     * 1. Kiểm tra rỗng ô email/tên đăng nhập (`etEmail`) và mật khẩu (`etPassword`), báo lỗi ngay dưới ô nhập.
     * 2. ĐỌC bảng `users` qua `db.getUserByEmail(email)`: kiểm tra tài khoản tồn tại và chặn nếu `isBlocked == true`.
     * 3. ĐỌC bảng `users` qua `db.authenticateUser(email, password)`: đối chiếu mật khẩu cục bộ bằng truy vấn tham số hóa.
     * 4. GHI phiên vào SharedPreferences (`session.saveLoginSession`) kèm cờ `cbRememberMe.isChecked`.
     * 5. Tự động phân quyền theo cột `role`: `ADMIN` -> mở [AdminCmsActivity], `USER` -> mở [HomeActivity] rồi `finish()`.
     */
    private fun handleLogin() {
        val email = etEmail.text?.toString()?.trim().orEmpty()
        val password = etPassword.text?.toString()?.trim().orEmpty()

        var isValid = true

        // Kiểm tra dữ liệu đầu vào rỗng
        if (email.isEmpty()) {
            tilEmail.error = getString(R.string.err_empty_email)
            isValid = false
        } else {
            tilEmail.error = null
        }

        if (password.isEmpty()) {
            tilPassword.error = getString(R.string.err_empty_password)
            isValid = false
        } else {
            tilPassword.error = null
        }

        if (!isValid) return

        // ĐỌC bảng `users` qua getUserByEmail: kiểm tra tài khoản có tồn tại và bị khóa (isBlocked) hay không trước khi so khớp mật khẩu
        val existingUser = db.getUserByEmail(email)
        if (existingUser == null) {
            tilEmail.error = "Không tìm thấy tài khoản trong dữ liệu Offline"
            return
        }

        if (existingUser.isBlocked) {
            showAppNotice("Tài khoản này đã bị Quản trị viên khóa!", longDuration = true)
            return
        }

        // ĐỌC bảng `users` qua authenticateUser (truy vấn tham số hóa): đối chiếu email + mật khẩu và lấy role
        val authedUser = db.authenticateUser(email, password)
        if (authedUser == null) {
            tilPassword.error = "Mật khẩu không chính xác"
            return
        }

        val effectiveRole = authedUser.role
        session.saveLoginSession(
            email = authedUser.email,
            fullname = authedUser.fullname,
            role = effectiveRole,
            remember = cbRememberMe.isChecked
        )

        // GHI trạng thái phiên (email, họ tên, role, ghi nhớ đăng nhập) vào SharedPreferences qua OfflineSession
        if (effectiveRole == "ADMIN") {
            showAppNotice("Đăng nhập thành công với quyền Quản trị viên (Offline) 🛡️")
            startActivity(Intent(this, AdminCmsActivity::class.java))
            finish()
        } else {
            showAppNotice(getString(R.string.msg_login_success))
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
        }
    }

    /**
     * Hộp thoại Quên mật khẩu Offline:
     * - Cho phép nhập email tài khoản cục bộ (tự điền sẵn từ ô `etEmail`) và mật khẩu mới tối thiểu 6 ký tự.
     * - GHI trực tiếp vào cột `password` của bảng `users` (SQLite) qua `db.resetPasswordOffline(targetEmail, newPass)`.
     * - Ghi chú kỹ thuật: luồng offline không xác minh email/OTP, phù hợp phạm vi offline nhưng cần bổ sung xác thực nếu mở rộng online.
     */
    private fun showOfflineResetPasswordDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (20 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad / 2, pad, 0)
        }
        val etResetEmail = EditText(this).apply {
            hint = "Email tài khoản cục bộ"
            setText(etEmail.text?.toString()?.trim().orEmpty())
            inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        }
        val etNewPass = EditText(this).apply {
            hint = "Mật khẩu mới (tối thiểu 6 ký tự)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        layout.addView(etResetEmail)
        layout.addView(etNewPass)

        MaterialAlertDialogBuilder(this)
            .setTitle("Khôi phục mật khẩu Offline")
            .setMessage("Đặt lại mật khẩu trực tiếp trong SQLite trên thiết bị.")
            .setView(layout)
            .setPositiveButton("Đặt lại") { _, _ ->
                val targetEmail = etResetEmail.text.toString().trim()
                val newPass = etNewPass.text.toString().trim()
                if (targetEmail.isEmpty() || newPass.length < 6) {
                    showAppNotice("Nhập email hợp lệ và mật khẩu >= 6 ký tự")
                } else if (db.resetPasswordOffline(targetEmail, newPass)) {
                    etEmail.setText(targetEmail)
                    etPassword.setText(newPass)
                    showAppNotice("Đã cập nhật mật khẩu Offline thành công!")
                } else {
                    showAppNotice("Không tìm thấy email trong dữ liệu Offline")
                }
            }
            .setNegativeButton("Hủy", null)
            .show()
    }
}

