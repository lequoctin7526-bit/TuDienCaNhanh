package com.example.eduprofile.data

import android.app.Activity
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.graphics.Insets
import com.example.eduprofile.R

/**
 * Áp dụng giao diện thanh điều hướng dưới dạng dock nổi kính mờ (floating glassmorphism)
 * và đảm bảo vùng cuộn phía trên luôn chừa khoảng trống để không bị che khuất nội dung.
 */
object FloatingBottomNavHelper {

    /**
     * Áp dụng kiểu dáng kính mờ (glassmorphism) cho thanh điều hướng dưới [bottomNavContainer],
     * gắn hiệu ứng nhấn cho từng tab và tự động chừa khoảng đệm đáy cho [scrollContainer] theo [systemBars].
     */
    fun applyFloatingGlassStyle(
        bottomNavContainer: View,
        systemBars: Insets,
        scrollContainer: View? = null,
        applyTopInsetToScroll: Boolean = false
    ) {
        val density = bottomNavContainer.resources.displayMetrics.density
        val marginH = (14 * density).toInt()
        val marginBottom = systemBars.bottom + (10 * density).toInt()
        val padH = (6 * density).toInt()
        val padV = (8 * density).toInt()

        // Thiết lập nền kính mờ, độ nổi (elevation) và bóng đổ màu tím nhẹ
        bottomNavContainer.setBackgroundResource(R.drawable.bg_bottom_nav_glass)
        bottomNavContainer.elevation = 16 * density
        bottomNavContainer.translationZ = 4 * density
        bottomNavContainer.clipToOutline = true
        bottomNavContainer.outlineAmbientShadowColor = Color.parseColor("#384F46E5")
        bottomNavContainer.outlineSpotShadowColor = Color.parseColor("#4D4F46E5")
        bottomNavContainer.setPadding(padH, padV, padH, padV)

        // Chỉ chạy hoạt ảnh trượt nội dung và nảy icon tab một lần duy nhất khi gắn style
        if (bottomNavContainer is ViewGroup) {
            val shouldAnimateActive = bottomNavContainer.tag != TAG_NAV_ANIMATED
            if (shouldAnimateActive) {
                bottomNavContainer.tag = TAG_NAV_ANIMATED
                val act = bottomNavContainer.context as? Activity
                val contentToSlide = scrollContainer ?: (bottomNavContainer.parent as? ViewGroup)?.getChildAt(0)
                if (contentToSlide != null && contentToSlide !== bottomNavContainer) {
                    MotionHelper.applyContentSlideIfNeeded(act, contentToSlide)
                }
            }
            for (i in 0 until bottomNavContainer.childCount) {
                val tab = bottomNavContainer.getChildAt(i)
                MotionHelper.attachSpringPress(tab, pressedScale = 0.94f)
                if (shouldAnimateActive && (tab as? ViewGroup)?.getChildAt(0) is FrameLayout) {
                    tab.post { MotionHelper.animateActiveTabIcon(tab) }
                }
            }
        }

        // Cập nhật lề nổi hai bên và khoảng cách an toàn phía trên thanh điều hướng hệ thống
        (bottomNavContainer.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
            if (lp.leftMargin != marginH || lp.rightMargin != marginH || lp.bottomMargin != marginBottom) {
                lp.setMargins(marginH, lp.topMargin, marginH, marginBottom)
                bottomNavContainer.layoutParams = lp
            }
        }

        // Tự động tính padding đáy cho vùng cuộn để nội dung cuối không bị thanh điều hướng che khuất
        if (scrollContainer != null) {
            val topPad = if (applyTopInsetToScroll) systemBars.top else scrollContainer.paddingTop
            val fallbackBottomPad = (104 * density).toInt() + systemBars.bottom
            (scrollContainer as? ViewGroup)?.clipToPadding = false
            scrollContainer.setPadding(
                scrollContainer.paddingLeft,
                topPad,
                scrollContainer.paddingRight,
                maxOf(fallbackBottomPad, scrollContainer.paddingBottom)
            )
            bottomNavContainer.post {
                val barHeight = bottomNavContainer.height
                if (barHeight > 0) {
                    val exactReserved = barHeight + marginBottom + (16 * density).toInt()
                    scrollContainer.setPadding(
                        scrollContainer.paddingLeft,
                        topPad,
                        scrollContainer.paddingRight,
                        exactReserved
                    )
                }
            }
        }
    }

    private const val TAG_NAV_ANIMATED = "FLOATING_NAV_ANIMATED"
}
