package com.example.eduprofile

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.eduprofile.data.AppDatabaseHelper
import com.example.eduprofile.data.OfflineSession
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class LoginActivity : AppCompatActivity() {

    private lateinit var mainRoot: View
    private lateinit var btnSelectRoleUser: LinearLayout
    private lateinit var btnSelectRoleAdmin: LinearLayout
    private lateinit var tvRoleUserText: TextView
    private lateinit var tvRoleAdminText: TextView

    private lateinit var tilEmail: TextInputLayout
    private lateinit var etEmail: TextInputEditText
    private lateinit var tilPassword: TextInputLayout
    private lateinit var etPassword: TextInputEditText
    private lateinit var cbRememberMe: MaterialCheckBox
    private lateinit var tvForgotPassword: TextView
    private lateinit var btnLogin: MaterialButton
    private lateinit var btnGuestMode: AppCompatButton
    private lateinit var tvRegister: TextView

    private lateinit var db: AppDatabaseHelper
    private lateinit var session: OfflineSession
    private var selectedRole = "USER" // "USER" or "ADMIN"

    override fun onCreate(savedInstanceState: Bundle?) {
        session = OfflineSession(this)
        AppCompatDelegate.setDefaultNightMode(
            if (session.darkModeEnabled) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_login)

        db = AppDatabaseHelper.getInstance(this)

        setControl()
        setupWindowInsets()
        setEvent()
        selectRole("USER")
    }

    private fun setControl() {
        mainRoot = findViewById(R.id.main)
        btnSelectRoleUser = findViewById(R.id.btnSelectRoleUser)
        btnSelectRoleAdmin = findViewById(R.id.btnSelectRoleAdmin)
        tvRoleUserText = findViewById(R.id.tvRoleUserText)
        tvRoleAdminText = findViewById(R.id.tvRoleAdminText)

        tilEmail = findViewById(R.id.tilEmail)
        etEmail = findViewById(R.id.etEmail)
        tilPassword = findViewById(R.id.tilPassword)
        etPassword = findViewById(R.id.etPassword)
        cbRememberMe = findViewById(R.id.cbRememberMe)
        tvForgotPassword = findViewById(R.id.tvForgotPassword)
        btnLogin = findViewById(R.id.btnLogin)
        btnGuestMode = findViewById(R.id.btnGuestMode)
        tvRegister = findViewById(R.id.tvRegister)
    }

    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(mainRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }

    private fun setEvent() {
        btnSelectRoleUser.setOnClickListener {
            selectRole("USER")
        }

        btnSelectRoleAdmin.setOnClickListener {
            selectRole("ADMIN")
        }

        btnLogin.setOnClickListener {
            handleLogin()
        }

        tvForgotPassword.setOnClickListener {
            showOfflineResetPasswordDialog()
        }

        btnGuestMode.setOnClickListener {
            session.startGuestSession()
            Toast.makeText(this, "Đang vào ứng dụng với Chế độ Khách (Offline SQLite)...", Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
        }

        tvRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun selectRole(role: String) {
        selectedRole = role
        tilEmail.error = null
        tilPassword.error = null

        val colorWhite = ContextCompat.getColor(this, R.color.white)
        val colorDark = ContextCompat.getColor(this, R.color.admin_slate_dark)

        if (role == "USER") {
            btnSelectRoleUser.setBackgroundResource(R.drawable.bg_tab_admin_active)
            tvRoleUserText.setTextColor(colorWhite)

            btnSelectRoleAdmin.setBackgroundResource(R.drawable.bg_btn_menu_white)
            tvRoleAdminText.setTextColor(colorDark)

            val savedEmail = if (session.rememberMe && session.currentRole == "USER") {
                session.currentUserEmail
            } else {
                OfflineSession.DEFAULT_USER_EMAIL
            }
            etEmail.setText(savedEmail)
            etPassword.setText("12345678")
            btnLogin.text = "➔ Đăng nhập Sổ Tay Học Viên (Offline)"
            btnLogin.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.primary_purple))
        } else {
            btnSelectRoleAdmin.setBackgroundResource(R.drawable.bg_tab_admin_active)
            tvRoleAdminText.setTextColor(colorWhite)

            btnSelectRoleUser.setBackgroundResource(R.drawable.bg_btn_menu_white)
            tvRoleUserText.setTextColor(colorDark)

            etEmail.setText("admin@cassavas.edu.vn")
            etPassword.setText("12345678")
            btnLogin.text = "🛡️ Đăng nhập Quản Trị Hệ Thống (Offline)"
            btnLogin.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.admin_orange))
        }
    }

    private fun handleLogin() {
        val email = etEmail.text?.toString()?.trim().orEmpty()
        val password = etPassword.text?.toString()?.trim().orEmpty()

        var isValid = true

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

        val existingUser = db.getUserByEmail(email)
        if (existingUser == null) {
            tilEmail.error = "Không tìm thấy tài khoản trong dữ liệu Offline"
            return
        }

        if (existingUser.isBlocked) {
            Toast.makeText(this, "Tài khoản này đã bị Quản trị viên khóa!", Toast.LENGTH_LONG).show()
            return
        }

        val authedUser = db.authenticateUser(email, password)
        if (authedUser == null) {
            tilPassword.error = "Mật khẩu không chính xác"
            return
        }

        if (selectedRole == "ADMIN" && authedUser.role != "ADMIN") {
            tilEmail.error = "Tài khoản này không có quyền Quản trị viên (Admin)"
            return
        }

        val effectiveRole = if (selectedRole == "ADMIN") "ADMIN" else authedUser.role
        session.saveLoginSession(
            email = authedUser.email,
            fullname = authedUser.fullname,
            role = effectiveRole,
            remember = cbRememberMe.isChecked
        )

        if (effectiveRole == "ADMIN") {
            Toast.makeText(this, "Đăng nhập thành công với quyền Quản trị viên (Offline) 🛡️", Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, AdminCmsActivity::class.java))
            finish()
        } else {
            Toast.makeText(this, getString(R.string.msg_login_success), Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
        }
    }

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
                    Toast.makeText(this, "Nhập email hợp lệ và mật khẩu >= 6 ký tự", Toast.LENGTH_SHORT).show()
                } else if (db.resetPasswordOffline(targetEmail, newPass)) {
                    etEmail.setText(targetEmail)
                    etPassword.setText(newPass)
                    Toast.makeText(this, "Đã cập nhật mật khẩu Offline thành công!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Không tìm thấy email trong dữ liệu Offline", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Hủy", null)
            .show()
    }
}

