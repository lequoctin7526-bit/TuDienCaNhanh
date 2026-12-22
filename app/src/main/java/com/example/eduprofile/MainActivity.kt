package com.example.eduprofile

import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Màn hình mặc định cơ bản (template Edge-to-Edge), chỉ thiết lập bố cục và khoảng đệm thanh hệ thống.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var mainRoot: View

    /** Khởi tạo giao diện `activity_main.xml` với chế độ Edge-to-Edge. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        setControl()
        setupWindowInsets()
        setEvent()
    }

    /** Ánh xạ View gốc từ layout `activity_main.xml`. */
    private fun setControl() {
        mainRoot = findViewById(R.id.main)
    }

    /** Thiết lập khoảng đệm theo kích thước thanh trạng thái và thanh điều hướng hệ thống. */
    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(mainRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }

    /** Thiết lập sự kiện tương tác (hiện chưa có thành phần tương tác trong `activity_main`). */
    private fun setEvent() {
        // Không có thành phần tương tác nào trong activity_main
    }
}