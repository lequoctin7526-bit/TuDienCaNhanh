package com.example.eduprofile.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.widget.ImageView
import com.example.eduprofile.R
import java.io.File
import java.io.FileOutputStream

/**
 * Tiện ích xử lý ảnh đại diện (avatar) và ảnh bìa (cover) hoàn toàn offline:
 * - Sao chép, thu nhỏ kích thước ảnh chọn từ thư viện vào bộ nhớ trong của ứng dụng.
 * - Áp dụng ảnh cục bộ hoặc màu gradient cài sẵn (preset) lên ImageView.
 */
object ProfileMediaHelper {

    const val PRESET_PURPLE = "preset:purple"
    const val PRESET_SUNSET = "preset:sunset"
    const val PRESET_OCEAN = "preset:ocean"
    const val PRESET_FOREST = "preset:forest"

    /**
     * Đọc ảnh từ [uri], tính toán tỷ lệ thu nhỏ phù hợp với [maxDimensionPx] để tránh tràn bộ nhớ,
     * sau đó nén thành file JPEG trong thư mục `filesDir/profile_media` và trả về đường dẫn tuyệt đối.
     */
    fun copyPickedImageToOfflineStorage(
        context: Context,
        uri: Uri,
        email: String,
        kind: String,
        maxDimensionPx: Int
    ): String? {
        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            // Đọc trước kích thước gốc (không giải mã pixel) để tính hệ số thu nhỏ inSampleSize
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)

            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDimensionPx || bounds.outHeight / sampleSize > maxDimensionPx) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null

            // Tạo tên file an toàn theo hash của email và lưu vào bộ nhớ trong
            val safeKey = email.lowercase().hashCode().toString().replace("-", "n")
            val mediaDir = File(context.filesDir, "profile_media").apply { mkdirs() }
            val destFile = File(mediaDir, "${kind}_${safeKey}.jpg")
            FileOutputStream(destFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            bitmap.recycle()
            destFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Xóa file ảnh cục bộ cũ tại [path] (bỏ qua nếu là mã màu gradient `preset:`).
     */
    fun deleteMediaFile(path: String) {
        if (path.isNotBlank() && !path.startsWith("preset:")) {
            try {
                File(path).takeIf { it.exists() }?.delete()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Hiển thị ảnh đại diện lên [imageView] từ file cục bộ, preset gradient hoặc icon mặc định.
     */
    fun applyAvatar(imageView: ImageView, avatarPath: String) {
        // Ưu tiên nạp ảnh từ file cục bộ nếu đường dẫn hợp lệ và file tồn tại
        if (avatarPath.isNotBlank() && !avatarPath.startsWith("preset:")) {
            val file = File(avatarPath)
            if (file.exists()) {
                val bmp = BitmapFactory.decodeFile(file.absolutePath)
                if (bmp != null) {
                    imageView.background = null
                    imageView.setImageBitmap(bmp)
                    imageView.imageTintList = null
                    imageView.setPadding(0, 0, 0, 0)
                    imageView.scaleType = ImageView.ScaleType.CENTER_CROP
                    return
                }
            }
        }
        // Fallback sang nền gradient preset hoặc nền mặc định kèm icon người dùng
        val gradient = presetDrawable(avatarPath, isOval = true)
        if (gradient != null) {
            imageView.setImageResource(R.drawable.ic_person)
            imageView.imageTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            imageView.background = gradient
            val pad = (imageView.resources.displayMetrics.density * 14).toInt()
            imageView.setPadding(pad, pad, pad, pad)
            imageView.scaleType = ImageView.ScaleType.CENTER_INSIDE
        } else {
            imageView.setImageResource(R.drawable.ic_person)
            imageView.imageTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            imageView.setBackgroundResource(R.drawable.bg_avatar_profile)
            val pad = (imageView.resources.displayMetrics.density * 12).toInt()
            imageView.setPadding(pad, pad, pad, pad)
            imageView.scaleType = ImageView.ScaleType.CENTER_INSIDE
        }
    }

    /**
     * Hiển thị ảnh bìa lên [imageView] từ file cục bộ, preset gradient hoặc nền mặc định.
     */
    fun applyCover(imageView: ImageView, coverPath: String) {
        if (coverPath.isNotBlank() && !coverPath.startsWith("preset:")) {
            val file = File(coverPath)
            if (file.exists()) {
                val bmp = BitmapFactory.decodeFile(file.absolutePath)
                if (bmp != null) {
                    imageView.setImageBitmap(bmp)
                    imageView.background = null
                    imageView.scaleType = ImageView.ScaleType.CENTER_CROP
                    return
                }
            }
        }
        imageView.setImageDrawable(null)
        val gradient = presetDrawable(coverPath, isOval = false)
        if (gradient != null) {
            imageView.background = gradient
        } else {
            imageView.setBackgroundResource(R.drawable.bg_card_profile_gradient)
        }
    }

    /**
     * Tạo [GradientDrawable] tương ứng với mã [tag] cài sẵn (hình tròn cho avatar, chữ nhật cho cover).
     */
    private fun presetDrawable(tag: String, isOval: Boolean): GradientDrawable? {
        val colors = when (tag) {
            PRESET_PURPLE -> intArrayOf(Color.parseColor("#8B5CF6"), Color.parseColor("#EC4899"))
            PRESET_SUNSET -> intArrayOf(Color.parseColor("#F97316"), Color.parseColor("#DB2777"))
            PRESET_OCEAN -> intArrayOf(Color.parseColor("#0EA5E9"), Color.parseColor("#4F46E5"))
            PRESET_FOREST -> intArrayOf(Color.parseColor("#10B981"), Color.parseColor("#0F766E"))
            else -> return null
        }
        return GradientDrawable(GradientDrawable.Orientation.TL_BR, colors).apply {
            shape = if (isOval) GradientDrawable.OVAL else GradientDrawable.RECTANGLE
        }
    }
}
