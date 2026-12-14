package com.example.eduprofile

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.TextureView
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.eduprofile.data.OfflineSession

class CameraScannerActivity : AppCompatActivity() {

    private lateinit var session: OfflineSession
    private lateinit var textureCameraPreview: TextureView
    private lateinit var btnBackCamera: ImageView
    private lateinit var tvCameraStatus: TextView
    private lateinit var btnToggleCameraPower: TextView
    private lateinit var tvReticleHint: TextView
    private lateinit var etScannedWord: EditText
    private lateinit var btnLookupScannedWord: TextView
    private lateinit var chipScan1: TextView
    private lateinit var chipScan2: TextView
    private lateinit var chipScan3: TextView
    private lateinit var chipScan4: TextView
    private lateinit var chipScan5: TextView

    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            session.cameraEnabled = true
            updateCameraStatusUi()
            if (textureCameraPreview.isAvailable) {
                openCameraPreview()
            }
        } else {
            session.cameraEnabled = false
            updateCameraStatusUi()
            Toast.makeText(
                this,
                "Bạn chưa cấp quyền Camera. Camera vẫn giữ trạng thái TẮT.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_camera_scanner)

        session = OfflineSession(this)
        setControl()
        setEvent()
        ensureCameraReady()
    }

    private fun setControl() {
        textureCameraPreview = findViewById(R.id.textureCameraPreview)
        btnBackCamera = findViewById(R.id.btnBackCamera)
        tvCameraStatus = findViewById(R.id.tvCameraStatus)
        btnToggleCameraPower = findViewById(R.id.btnToggleCameraPower)
        tvReticleHint = findViewById(R.id.tvReticleHint)
        etScannedWord = findViewById(R.id.etScannedWord)
        btnLookupScannedWord = findViewById(R.id.btnLookupScannedWord)
        chipScan1 = findViewById(R.id.chipScan1)
        chipScan2 = findViewById(R.id.chipScan2)
        chipScan3 = findViewById(R.id.chipScan3)
        chipScan4 = findViewById(R.id.chipScan4)
        chipScan5 = findViewById(R.id.chipScan5)
        updateCameraStatusUi()
    }

    private fun setEvent() {
        btnBackCamera.setOnClickListener { finish() }

        btnToggleCameraPower.setOnClickListener {
            if (session.cameraEnabled) {
                session.cameraEnabled = false
                closeCamera()
                updateCameraStatusUi()
                Toast.makeText(this, "Đã tắt Camera", Toast.LENGTH_SHORT).show()
            } else {
                ensureCameraReady(forcePrompt = true)
            }
        }

        textureCameraPreview.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                if (session.cameraEnabled && hasCameraPermission()) {
                    openCameraPreview()
                }
            }

            override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit
            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                closeCamera()
                return true
            }

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
        }

        listOf(chipScan1, chipScan2, chipScan3, chipScan4, chipScan5).forEach { chip ->
            chip.setOnClickListener {
                val word = chip.text.toString()
                etScannedWord.setText(word)
                openLookupWithWord(word)
            }
        }

        btnLookupScannedWord.setOnClickListener {
            openLookupWithWord(etScannedWord.text.toString())
        }

        etScannedWord.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                openLookupWithWord(etScannedWord.text.toString())
                true
            } else {
                false
            }
        }
    }

    private fun ensureCameraReady(forcePrompt: Boolean = false) {
        if (!session.cameraEnabled && !forcePrompt) {
            updateCameraStatusUi()
            return
        }
        if (hasCameraPermission()) {
            session.cameraEnabled = true
            updateCameraStatusUi()
            if (textureCameraPreview.isAvailable) {
                openCameraPreview()
            }
        } else {
            requestCameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun updateCameraStatusUi() {
        val active = session.cameraEnabled && hasCameraPermission()
        if (active) {
            tvCameraStatus.text = "Camera đang BẬT (Đã cấp quyền)"
            btnToggleCameraPower.text = "Tắt Camera"
            btnToggleCameraPower.backgroundTintList =
                android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#EF4444"))
            tvReticleHint.text = "Camera đang hoạt động offline. Chạm từ gợi ý hoặc nhập từ để tra nghĩa."
        } else {
            tvCameraStatus.text = "Camera đang TẮT (Mặc định)"
            btnToggleCameraPower.text = "Bật Camera"
            btnToggleCameraPower.backgroundTintList =
                android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#10B981"))
            tvReticleHint.text = "Camera mặc định đang tắt để bảo vệ quyền riêng tư. Nhấn 'Bật Camera' để cấp quyền."
        }
    }

    private fun openCameraPreview() {
        if (cameraDevice != null) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        try {
            val manager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: manager.cameraIdList.firstOrNull()

            if (cameraId == null) {
                tvCameraStatus.text = "Thiết bị không có phần cứng Camera (vẫn dùng tra nhanh bên dưới)"
                return
            }

            manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    cameraDevice = camera
                    startPreviewSession(camera)
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    cameraDevice = null
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    cameraDevice = null
                    tvCameraStatus.text = "Không thể mở preview Camera (vẫn hỗ trợ tra từ offline)"
                }
            }, mainHandler)
        } catch (_: SecurityException) {
            session.cameraEnabled = false
            updateCameraStatusUi()
        } catch (_: Exception) {
            tvCameraStatus.text = "Camera không khả dụng trên giả lập (vẫn dùng tra nhanh bên dưới)"
        }
    }

    @Suppress("DEPRECATION")
    private fun startPreviewSession(camera: CameraDevice) {
        val surfaceTexture = textureCameraPreview.surfaceTexture ?: return
        val previewSurface = Surface(surfaceTexture)
        try {
            val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                addTarget(previewSurface)
            }
            camera.createCaptureSession(
                listOf(previewSurface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cameraDevice == null) return
                        captureSession = session
                        try {
                            session.setRepeatingRequest(builder.build(), null, mainHandler)
                        } catch (_: Exception) {
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) = Unit
                },
                mainHandler
            )
        } catch (_: Exception) {
        }
    }

    private fun closeCamera() {
        try {
            captureSession?.close()
            captureSession = null
            cameraDevice?.close()
            cameraDevice = null
        } catch (_: Exception) {
        }
    }

    private fun openLookupWithWord(rawWord: String) {
        val query = rawWord.trim()
        if (query.isEmpty()) {
            Toast.makeText(this, "Vui lòng chọn hoặc nhập từ để tra cứu", Toast.LENGTH_SHORT).show()
            return
        }
        startActivity(
            Intent(this, LookupActivity::class.java).apply {
                putExtra(LookupActivity.EXTRA_QUERY, query)
            }
        )
        finish()
    }

    override fun onPause() {
        super.onPause()
        closeCamera()
    }

    override fun onResume() {
        super.onResume()
        if (session.cameraEnabled && hasCameraPermission() && textureCameraPreview.isAvailable) {
            openCameraPreview()
        }
        updateCameraStatusUi()
    }
}
