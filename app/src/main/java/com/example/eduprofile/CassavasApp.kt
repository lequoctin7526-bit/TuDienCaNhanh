package com.example.eduprofile

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.example.eduprofile.data.OfflineSession

/**
 * Lớp Application khởi tạo cấu hình toàn cục khi tiến trình ứng dụng bắt đầu:
 * - Mặc định luôn dùng giao diện Sáng (`MODE_NIGHT_NO`), bất kể giao diện hệ thống của thiết bị.
 * - Chỉ chuyển sang giao diện Tối (`MODE_NIGHT_YES`) khi người dùng đã bật công tắc Dark Mode trong [OfflineSession].
 */
class CassavasApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val session = OfflineSession(this)
        AppCompatDelegate.setDefaultNightMode(
            if (session.darkModeEnabled) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )
    }
}
