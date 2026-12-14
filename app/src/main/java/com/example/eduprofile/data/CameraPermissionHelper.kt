package com.example.eduprofile.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.result.ActivityResultLauncher
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import com.example.eduprofile.CameraScannerActivity

object CameraPermissionHelper {

    fun hasCameraPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun requestCameraAndOpenScanner(
        context: Context,
        session: OfflineSession,
        permissionLauncher: ActivityResultLauncher<String>
    ) {
        if (session.cameraEnabled && hasCameraPermission(context)) {
            context.startActivity(Intent(context, CameraScannerActivity::class.java))
            return
        }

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
