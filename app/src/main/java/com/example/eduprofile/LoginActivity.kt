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
 * Màn hình Đăng nhập (100% Offline):
 * - Dữ liệu tài khoản được đọc/xác thực từ SQLite nội bộ ([AppDatabaseHelper], bảng `users` trong `cassavas_offline.db`).
 * - Trạng thái phiên đăng nhập và "Ghi nhớ đăng nhập" được lưu vào SharedPreferences ([OfflineSession]).
 * - Thứ tự khởi tạo: onCreate -> setControl() (ánh xạ View) -> setupWindowInsets() -> setEvent() (gán sự kiện).
 * - Không điền sẵn tài khoản/mật khẩu; quyền USER hay ADMIN được xác định tự động theo cột `role` trong SQLite.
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
        enableEdgeToEdge()
        setContentView(R.layout.activity_login)

        // Kết nối SQLite cục bộ (cassavas_offline.db) làm nguồn xác thực tài khoản
        db = AppDatabaseHelper.getInstance(this)

        setControl()
        setupWindowInsets()
        setEvent()
    }

    /** Ánh xạ toàn bộ View từ activity_login.xml (không gán logic xử lý tại đây). */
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

    /** Gán sự kiện click cho các nút Đăng nhập, Quên mật khẩu và Đăng ký. */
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
     * 1. Kiểm tra rỗng ô email và mật khẩu.
     * 2. Truy vấn bảng `users` qua `db.getUserByEmail(email)` để kiểm tra tồn tại & cờ khóa (`isBlocked`).
     * 3. Đối chiếu email + mật khẩu trong SQLite qua `db.authenticateUser(email, password)`.
     * 4. Tự động phân quyền theo cột `role` trong SQLite, lưu phiên vào `OfflineSession` rồi mở `AdminCmsActivity` hoặc `HomeActivity`.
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

        // Kiểm tra tài khoản tồn tại và trạng thái bị khóa trong SQLite
        val existingUser = db.getUserByEmail(email)
        if (existingUser == null) {
            tilEmail.error = "Không tìm thấy tài khoản trong dữ liệu Offline"
            return
        }

        if (existingUser.isBlocked) {
            showAppNotice("Tài khoản này đã bị Quản trị viên khóa!", longDuration = true)
            return
        }

        // Xác thực mật khẩu và lưu phiên đăng nhập vào SharedPreferences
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

        // Điều hướng theo quyền ADMIN hoặc USER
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
     * Hộp thoại Quên mật khẩu Offline: cập nhật trực tiếp cột `password`
     * trong bảng `users` (SQLite) qua `db.resetPasswordOffline(targetEmail, newPass)`.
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

