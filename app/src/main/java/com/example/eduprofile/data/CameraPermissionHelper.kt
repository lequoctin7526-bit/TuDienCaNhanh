package com.example.eduprofile.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.result.ActivityResultLauncher
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import com.example.eduprofile.CameraScannerActivity

/**
 * Tiện ích kiểm tra và xin quyền truy cập Camera phục vụ tính năng quét từ vựng offline.
 * Mặc định Camera luôn tắt để đảm bảo quyền riêng tư và chỉ bật khi người dùng xác nhận.
 */
object CameraPermissionHelper {

    /**
     * Kiểm tra ứng dụng đã được cấp quyền [Manifest.permission.CAMERA] hay chưa.
     */
    fun hasCameraPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Kiểm tra trạng thái bật Camera trong phiên và quyền hệ thống;
     * nếu đã bật và có quyền thì mở ngay [CameraScannerActivity], ngược lại hiển thị hộp thoại xác nhận.
     */
    fun requestCameraAndOpenScanner(
        context: Context,
        session: OfflineSession,
        permissionLauncher: ActivityResultLauncher<String>
    ) {
        // Mở thẳng màn hình quét nếu người dùng đã bật Camera và hệ thống đã cấp quyền
        if (session.cameraEnabled && hasCameraPermission(context)) {
            context.startActivity(Intent(context, CameraScannerActivity::class.java))
            return
        }

        // Hiển thị dialog giải thích quyền riêng tư trước khi yêu cầu quyền hệ thống
        AlertDialog.Builder(context)
            .setTitle("Camera đang TẮT")
            .setMessage("Camera mặc định đang tắt để bảo vệ quyền riêng tư. Bạn có muốn bật Camera và cấp quyền truy cập để quét từ vựng offline không?")
            .setPositiveButton("Bật & Cấp quyền") { _, _ ->
                if (hasCameraPermission(context)) {
                    session.cameraEnabled = true
                    context.startActivity(Intent(context, CameraScannerActivity::class.java))
                } else {
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                }
            }
            .setNegativeButton("Giữ tắt", null)
            .show()
    }
}
