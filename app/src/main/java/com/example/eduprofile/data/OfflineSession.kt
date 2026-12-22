package com.example.eduprofile.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Quản lý phiên đăng nhập và tùy chọn cài đặt cục bộ (100% Offline qua SharedPreferences).
 */
class OfflineSession(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var currentRole: String
        get() = prefs.getString(KEY_CURRENT_ROLE, "USER") ?: "USER"
        set(value) = prefs.edit().putString(KEY_CURRENT_ROLE, value).apply()

    var currentUserEmail: String
        get() = prefs.getString(KEY_USER_EMAIL, DEFAULT_USER_EMAIL) ?: DEFAULT_USER_EMAIL
        set(value) = prefs.edit().putString(KEY_USER_EMAIL, value).apply()

    var currentUserName: String
        get() = prefs.getString(KEY_USER_NAME, DEFAULT_USER_NAME) ?: DEFAULT_USER_NAME
        set(value) = prefs.edit().putString(KEY_USER_NAME, value).apply()

    var rememberMe: Boolean
        get() = prefs.getBoolean(KEY_REMEMBER_ME, true)
        set(value) = prefs.edit().putBoolean(KEY_REMEMBER_ME, value).apply()

    var isLoggedIn: Boolean
        get() = prefs.getBoolean(KEY_IS_LOGGED_IN, false)
        set(value) = prefs.edit().putBoolean(KEY_IS_LOGGED_IN, value).apply()

    var voiceAccent: String
        get() = prefs.getString(KEY_VOICE_ACCENT, "US") ?: "US"
        set(value) = prefs.edit().putString(KEY_VOICE_ACCENT, value).apply()

    var offlineModeEnabled: Boolean
        get() = prefs.getBoolean(KEY_OFFLINE_MODE, true)
        set(value) = prefs.edit().putBoolean(KEY_OFFLINE_MODE, value).apply()

    var reminderEnabled: Boolean
        get() = prefs.getBoolean(KEY_REMINDER_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_REMINDER_ENABLED, value).apply()

    var reminderHour: Int
        get() = prefs.getInt(KEY_REMINDER_HOUR, 20)
        set(value) = prefs.edit().putInt(KEY_REMINDER_HOUR, value).apply()

    var reminderMinute: Int
        get() = prefs.getInt(KEY_REMINDER_MINUTE, 30)
        set(value) = prefs.edit().putInt(KEY_REMINDER_MINUTE, value).apply()

    // Camera mặc định là TẮT (false); chỉ bật khi người dùng bật và cấp quyền CAMERA
    var cameraEnabled: Boolean
        get() = prefs.getBoolean(KEY_CAMERA_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_CAMERA_ENABLED, value).apply()

    var darkModeEnabled: Boolean
        get() = prefs.getBoolean(KEY_DARK_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_DARK_MODE, value).apply()

    /**
     * Lưu thông tin phiên đăng nhập vào SharedPreferences khi người dùng đăng nhập thành công.
     */
    fun saveLoginSession(email: String, fullname: String, role: String, remember: Boolean) {
        prefs.edit()
            .putString(KEY_USER_EMAIL, email)
            .putString(KEY_USER_NAME, fullname)
            .putString(KEY_CURRENT_ROLE, role)
            .putBoolean(KEY_REMEMBER_ME, remember)
            .putBoolean(KEY_IS_LOGGED_IN, true)
            .apply()
    }

    /**
     * Khởi tạo phiên dùng thử ở chế độ Khách Offline (vai trò GUEST).
     */
    fun startGuestSession() {
        prefs.edit()
            .putString(KEY_USER_EMAIL, GUEST_EMAIL)
            .putString(KEY_USER_NAME, "Khách Offline")
            .putString(KEY_CURRENT_ROLE, "GUEST")
            .putBoolean(KEY_IS_LOGGED_IN, true)
            .apply()
    }

    /**
     * Đăng xuất khỏi phiên hiện tại (giữ lại email/tùy chọn nếu người dùng đã chọn ghi nhớ).
     */
    fun logout() {
        prefs.edit()
            .putBoolean(KEY_IS_LOGGED_IN, false)
            .apply()
    }

    /**
     * Lấy mốc thời gian (ms) lần cuối tài khoản [email] đổi tên hiển thị.
     */
    fun getLastNameEditTime(email: String): Long =
        prefs.getLong(lastNameEditKey(email), 0L)

    /**
     * Lưu mốc thời gian (ms) lần cuối tài khoản [email] đổi tên hiển thị để giới hạn tần suất đổi tên.
     */
    fun setLastNameEditTime(email: String, timeMillis: Long) {
        prefs.edit().putLong(lastNameEditKey(email), timeMillis).apply()
    }

    /** Tạo khóa SharedPreferences duy nhất theo email (chuẩn hóa chữ thường). */
    private fun lastNameEditKey(email: String): String =
        "$KEY_LAST_NAME_EDIT_PREFIX${email.trim().lowercase()}"

    companion object {
        // Tên file SharedPreferences và các khóa cấu hình phiên/cài đặt
        private const val PREFS_NAME = "app_prefs"
        private const val KEY_CURRENT_ROLE = "CURRENT_ROLE"
        private const val KEY_USER_EMAIL = "USER_EMAIL"
        private const val KEY_USER_NAME = "USER_NAME"
        private const val KEY_REMEMBER_ME = "REMEMBER_ME"
        private const val KEY_IS_LOGGED_IN = "IS_LOGGED_IN"
        private const val KEY_VOICE_ACCENT = "VOICE_ACCENT"
        private const val KEY_OFFLINE_MODE = "OFFLINE_MODE"
        private const val KEY_REMINDER_ENABLED = "REMINDER_ENABLED"
        private const val KEY_REMINDER_HOUR = "REMINDER_HOUR"
        private const val KEY_REMINDER_MINUTE = "REMINDER_MINUTE"
        private const val KEY_CAMERA_ENABLED = "CAMERA_ENABLED"
        private const val KEY_DARK_MODE = "DARK_MODE"
        private const val KEY_LAST_NAME_EDIT_PREFIX = "LAST_NAME_EDIT_"

        const val DEFAULT_USER_EMAIL = "xuanhoa.dev@tdc.edu.vn"
        const val DEFAULT_USER_NAME = "Văn Nguyễn Xuân Hòa"
        const val GUEST_EMAIL = "guest@offline.local"
    }
}
