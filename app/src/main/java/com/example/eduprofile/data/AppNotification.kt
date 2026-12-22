package com.example.eduprofile.data

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.app.Activity
import android.app.Application
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.eduprofile.R
import java.lang.ref.WeakReference

/**
 * Hệ thống thông báo nổi kính mờ (Floating Glass Banner) thay thế Toast mặc định:
 * - Tự động nhận diện ngữ cảnh (Thành công / Lỗi / Cảnh báo / Thông tin).
 * - Hiển thị ở phía trên dưới thanh trạng thái, không bao giờ che thanh điều hướng dưới.
 * - Hoạt ảnh lò xo mượt mà, có thanh tiến trình thu gọn, hỗ trợ vuốt lên để đóng nhanh.
 * - Tự động chuyển tiếp sang màn hình kế tiếp nếu Activity hiện tại gọi finish().
 */
object AppNotification {

    /** Phân loại ngữ cảnh hiển thị của thông báo nổi. */
    enum class Type {
        SUCCESS, ERROR, WARNING, INFO
    }

    private const val TAG_BANNER = "APP_GLASS_NOTICE_BANNER"
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentHideRunnable: Runnable? = null
    private var currentBannerRef: WeakReference<View>? = null
    private var lifecycleRegistered = false

    private var pendingMessage: String? = null
    private var pendingDurationMs: Long = 2200L
    private var pendingType: Type? = null
    private var pendingTimestamp: Long = 0L

    /**
     * Hiển thị thông báo nổi kính mờ trên [activity] với nội dung [rawMessage] trong khoảng [durationMs].
     * Nếu [activity] đang đóng/hủy, thông báo sẽ được giữ tạm để tự động hiển thị ở màn hình kế tiếp.
     */
    fun show(
        activity: Activity,
        rawMessage: CharSequence,
        durationMs: Long = 2300L,
        explicitType: Type? = null
    ) {
        val message = rawMessage.toString().trim()
        if (message.isEmpty()) return

        ensureLifecycleRegistered(activity.application)

        if (activity.isFinishing || activity.isDestroyed) {
            pendingMessage = message
            pendingDurationMs = durationMs
            pendingType = explicitType
            pendingTimestamp = System.currentTimeMillis()
            return
        }

        val type = explicitType ?: detectType(message)
        val cleanMessage = stripLeadingEmoji(message)

        pendingMessage = message
        pendingDurationMs = durationMs
        pendingType = type
        pendingTimestamp = System.currentTimeMillis()

        activity.runOnUiThread {
            if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
            presentOnActivity(activity, cleanMessage, durationMs, type)
            // Nếu activity vẫn còn sống sau 120ms, xóa pending để không hiện lặp lại ở màn sau
            mainHandler.postDelayed({
                if (!activity.isFinishing && !activity.isDestroyed) {
                    pendingMessage = null
                }
            }, 120L)
        }
    }

    /**
     * Đăng ký callback vòng đời Activity một lần duy nhất để chuyển tiếp thông báo pending sang màn hình mới.
     */
    private fun ensureLifecycleRegistered(application: Application) {
        if (lifecycleRegistered) return
        lifecycleRegistered = true
        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                val msg = pendingMessage ?: return
                if (System.currentTimeMillis() - pendingTimestamp > 1600L) {
                    pendingMessage = null
                    return
                }
                val dur = pendingDurationMs
                val type = pendingType ?: detectType(msg)
                pendingMessage = null
                mainHandler.postDelayed({
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        presentOnActivity(activity, stripLeadingEmoji(msg), dur, type)
                    }
                }, 140L)
            }

            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }

    /**
     * Dựng view banner kính mờ, gắn trực tiếp vào `android.R.id.content` dưới thanh trạng thái và chạy hoạt ảnh.
     */
    private fun presentOnActivity(
        activity: Activity,
        message: String,
        durationMs: Long,
        type: Type
    ) {
        val contentRoot = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val density = activity.resources.displayMetrics.density
        val isNight = (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        // Xóa banner cũ nếu đang hiện
        currentHideRunnable?.let { mainHandler.removeCallbacks(it) }
        currentBannerRef?.get()?.let { oldView ->
            (oldView.parent as? ViewGroup)?.removeView(oldView)
        }
        contentRoot.findViewWithTag<View>(TAG_BANNER)?.let { contentRoot.removeView(it) }

        // Lấy chiều cao thanh trạng thái (status bar) để đặt banner không bị đè lên hệ thống
        val topInset = ViewCompat.getRootWindowInsets(contentRoot)
            ?.getInsets(WindowInsetsCompat.Type.statusBars())?.top
            ?: (32 * density).toInt()

        // Chọn biểu tượng và bảng màu nhấn theo loại thông báo và chế độ Sáng/Tối
        val (badgeGlyph, accentHex, tintBgHex) = when (type) {
            Type.SUCCESS -> Triple("✓", "#10B981", if (isNight) "#2610B981" else "#1F10B981")
            Type.ERROR -> Triple("!", "#EF4444", if (isNight) "#26EF4444" else "#1FEF4444")
            Type.WARNING -> Triple("▲", "#F59E0B", if (isNight) "#26F59E0B" else "#1FF59E0B")
            Type.INFO -> Triple("✦", "#6339E9", if (isNight) "#336339E9" else "#1F6339E9")
        }

        val bannerWrapper = LinearLayout(activity).apply {
            tag = TAG_BANNER
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_app_notice_glass)
            elevation = 18 * density
            translationZ = 6 * density
            clipToOutline = true
            outlineAmbientShadowColor = Color.parseColor("#404F46E5")
            outlineSpotShadowColor = Color.parseColor("#554F46E5")
        }

        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(
                (14 * density).toInt(),
                (11 * density).toInt(),
                (16 * density).toInt(),
                (9 * density).toInt()
            )
        }

        val badgeView = TextView(activity).apply {
            text = badgeGlyph
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(accentHex))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(tintBgHex))
                setStroke((1 * density).toInt(), Color.parseColor(accentHex))
            }
            layoutParams = LinearLayout.LayoutParams((28 * density).toInt(), (28 * density).toInt()).apply {
                marginEnd = (11 * density).toInt()
            }
        }

        val messageTv = TextView(activity).apply {
            text = message
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(if (isNight) "#F8FAFC" else "#1E1B4B"))
            maxLines = 3
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        row.addView(badgeView)
        row.addView(messageTv)

        val progressBar = View(activity).apply {
            setBackgroundColor(Color.parseColor(accentHex))
            alpha = 0.72f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (2.5f * density).toInt().coerceAtLeast(2)
            ).apply {
                marginStart = (18 * density).toInt()
                marginEnd = (18 * density).toInt()
                bottomMargin = (3 * density).toInt()
            }
            pivotX = 0f
        }

        bannerWrapper.addView(row)
        bannerWrapper.addView(progressBar)

        val lp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            marginStart = (16 * density).toInt()
            marginEnd = (16 * density).toInt()
            topMargin = topInset + (10 * density).toInt()
        }

        contentRoot.addView(bannerWrapper, lp)
        currentBannerRef = WeakReference(bannerWrapper)

        // Hoạt ảnh vào: trượt từ trên xuống với Overshoot + phóng nhẹ + hiện dần
        bannerWrapper.translationY = -90 * density
        bannerWrapper.scaleX = 0.90f
        bannerWrapper.scaleY = 0.90f
        bannerWrapper.alpha = 0f

        ObjectAnimator.ofPropertyValuesHolder(
            bannerWrapper,
            PropertyValuesHolder.ofFloat("translationY", -90 * density, 0f),
            PropertyValuesHolder.ofFloat("scaleX", 0.90f, 1f),
            PropertyValuesHolder.ofFloat("scaleY", 0.90f, 1f),
            PropertyValuesHolder.ofFloat("alpha", 0f, 1f)
        ).apply {
            duration = 380L
            interpolator = OvershootInterpolator(1.1f)
            start()
        }

        // Nhấn nảy icon badge
        badgeView.scaleX = 0.5f
        badgeView.scaleY = 0.5f
        ObjectAnimator.ofPropertyValuesHolder(
            badgeView,
            PropertyValuesHolder.ofFloat("scaleX", 0.5f, 1.15f, 1f),
            PropertyValuesHolder.ofFloat("scaleY", 0.5f, 1.15f, 1f)
        ).apply {
            duration = 440L
            startDelay = 80L
            interpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
            start()
        }

        // Thanh tiến trình thu gọn mượt theo thời gian hiển thị
        ValueAnimator.ofFloat(1f, 0f).apply {
            duration = durationMs
            addUpdateListener { anim ->
                progressBar.scaleX = anim.animatedValue as Float
            }
            start()
        }

        // Vuốt lên để đóng nhanh
        var startY = 0f
        bannerWrapper.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = event.rawY - startY
                    if (dy < 0f) {
                        v.translationY = dy
                        v.alpha = (1f + dy / (120f * density)).coerceIn(0.2f, 1f)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dy = event.rawY - startY
                    if (dy < -28 * density) {
                        dismissBanner(v, density)
                    } else {
                        ObjectAnimator.ofPropertyValuesHolder(
                            v,
                            PropertyValuesHolder.ofFloat("translationY", v.translationY, 0f),
                            PropertyValuesHolder.ofFloat("alpha", v.alpha, 1f)
                        ).apply {
                            duration = 200L
                            interpolator = OvershootInterpolator()
                            start()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        val hideRunnable = Runnable { dismissBanner(bannerWrapper, density) }
        currentHideRunnable = hideRunnable
        mainHandler.postDelayed(hideRunnable, durationMs)
    }

    /**
     * Chạy hoạt ảnh thu gọn và gỡ [banner] khỏi ViewGroup cha.
     */
    private fun dismissBanner(banner: View, density: Float) {
        if (banner.parent == null) return
        currentHideRunnable?.let { mainHandler.removeCallbacks(it) }
        ObjectAnimator.ofPropertyValuesHolder(
            banner,
            PropertyValuesHolder.ofFloat("translationY", banner.translationY, -80 * density),
            PropertyValuesHolder.ofFloat("scaleX", banner.scaleX, 0.94f),
            PropertyValuesHolder.ofFloat("scaleY", banner.scaleY, 0.94f),
            PropertyValuesHolder.ofFloat("alpha", banner.alpha, 0f)
        ).apply {
            duration = 260L
            interpolator = AccelerateInterpolator(1.3f)
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    (banner.parent as? ViewGroup)?.removeView(banner)
                }
            })
            start()
        }
    }

    /**
     * Tự động suy luận loại thông báo (SUCCESS / ERROR / WARNING / INFO) dựa trên emoji hoặc từ khóa trong [message].
     */
    private fun detectType(message: String): Type {
        val lower = message.lowercase()
        return when {
            message.contains("❌") ||
                lower.contains("lỗi") ||
                lower.contains("không đúng") ||
                lower.contains("không thể") ||
                lower.contains("không khớp") ||
                lower.contains("không được") ||
                lower.contains("từ chối") ||
                lower.contains("chưa đủ") ||
                lower.contains("sai") ||
                lower.contains("thất bại") -> Type.ERROR

            message.contains("⚠️") ||
                lower.contains("vui lòng") ||
                lower.contains("cần ") ||
                lower.contains("chưa ") ||
                lower.contains("lưu ý") -> Type.WARNING

            message.contains("✅") ||
                message.contains("⭐") ||
                message.contains("🎉") ||
                message.contains("🔒") ||
                lower.contains("thành công") ||
                lower.contains("đã lưu") ||
                lower.contains("đã cập nhật") ||
                lower.contains("xuất sắc") ||
                lower.contains("an toàn") ||
                lower.contains("đã thêm") ||
                lower.contains("đã xóa") ||
                lower.contains("đã duyệt") -> Type.SUCCESS

            else -> Type.INFO
        }
    }

    /**
     * Loại bỏ các emoji dẫn đầu quen thuộc để văn bản hiển thị gọn gàng hơn bên cạnh badge.
     */
    private fun stripLeadingEmoji(message: String): String {
        val prefixes = listOf("✅", "❌", "⚠️", "🔒", "🔥", "📚", "⚡", "⭐", "📊", "🎉", "💾", "🔔", "📷")
        var result = message.trim()
        for (p in prefixes) {
            if (result.startsWith(p)) {
                result = result.removePrefix(p).trim()
                break
            }
        }
        return result
    }
}

/**
 * Hàm mở rộng giúp mọi [Activity] gọi hiển thị thông báo nổi kính mờ nhanh chóng bằng chuỗi [message].
 */
fun Activity.showAppNotice(message: CharSequence, longDuration: Boolean = false) {
    AppNotification.show(
        activity = this,
        rawMessage = message,
        durationMs = if (longDuration) 3400L else 2300L
    )
}

/**
 * Hàm mở rộng giúp mọi [Activity] gọi hiển thị thông báo nổi kính mờ từ mã tài nguyên chuỗi [resId].
 */
fun Activity.showAppNotice(resId: Int, longDuration: Boolean = false) {
    showAppNotice(getString(resId), longDuration)
}
