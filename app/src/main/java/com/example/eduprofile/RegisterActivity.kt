package com.example.eduprofile

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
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
 * Màn hình Đăng ký tài khoản (100% Offline):
 * - Tài khoản mới được kiểm tra trùng và lưu vào SQLite ([AppDatabaseHelper], bảng `users` trong `cassavas_offline.db`).
 * - Sau khi tạo xong, phiên đăng nhập được ghi ngay vào SharedPreferences ([OfflineSession]) rồi vào [HomeActivity].
 * - Thứ tự khởi tạo: onCreate -> setControl() -> setupWindowInsets() -> setEvent().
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

    /** Ánh xạ toàn bộ View từ activity_register.xml. */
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

    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(mainRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }

    /** Gán sự kiện quay lại màn Đăng nhập và nút Hoàn tất Đăng ký. */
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
     * 1. Kiểm tra họ tên, email không rỗng, mật khẩu >= 8 ký tự, xác nhận mật khẩu khớp và checkbox điều khoản.
     * 2. Truy vấn `db.getUserByEmail(email)` để tránh trùng email đã có trong bảng `users`.
     * 3. Lấy trình độ (`cgLevel`) & mục tiêu hàng ngày (`cgDailyGoal`) rồi chèn bản ghi mới bằng `db.registerUser(...)`.
     * 4. Ghi phiên đăng nhập vào `OfflineSession` và mở `HomeActivity` (xóa back stack).
     */
    private fun handleRegister() {
        val fullname = etFullname.text?.toString()?.trim().orEmpty()
        val email = etEmail.text?.toString()?.trim().orEmpty()
        val password = etPassword.text?.toString()?.trim().orEmpty()
        val confirmPassword = etConfirmPassword.text?.toString()?.trim().orEmpty()
        val isTermsAgreed = cbAgreeTerms.isChecked

        var isValid = true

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
            Toast.makeText(this, getString(R.string.err_terms_not_accepted), Toast.LENGTH_SHORT).show()
            isValid = false
        }

        if (!isValid) return

        if (db.getUserByEmail(email) != null) {
            tilEmail.error = "Email này đã được đăng ký trong hệ thống Offline"
            return
        }

        val selectedLevelId = cgLevel.checkedChipId
        val selectedLevel = if (selectedLevelId != View.NO_ID) {
            findViewById<Chip>(selectedLevelId)?.text?.toString().orEmpty()
        } else "Trung cấp (B1 - B2)"

        val selectedGoalId = cgDailyGoal.checkedChipId
        val selectedGoalText = if (selectedGoalId != View.NO_ID) {
            findViewById<Chip>(selectedGoalId)?.text?.toString().orEmpty()
        } else "20 từ / ngày"
        val dailyGoal = selectedGoalText.filter { it.isDigit() }.toIntOrNull() ?: 20

        val created = db.registerUser(
            fullname = fullname,
            email = email,
            password = password,
            level = selectedLevel,
            dailyGoal = dailyGoal
        )
        if (!created) {
            Toast.makeText(this, "Không thể tạo tài khoản cục bộ, vui lòng thử lại!", Toast.LENGTH_SHORT).show()
            return
        }

        session.saveLoginSession(
            email = email,
            fullname = fullname,
            role = "USER",
            remember = true
        )

        Toast.makeText(
            this,
            "${getString(R.string.msg_register_success)}\nTrình độ: $selectedLevel - Mục tiêu: $selectedGoalText",
            Toast.LENGTH_SHORT
        ).show()

        val intent = Intent(this, HomeActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}

