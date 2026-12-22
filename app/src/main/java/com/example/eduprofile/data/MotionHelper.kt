package com.example.eduprofile.data

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import com.example.eduprofile.R

/**
 * Tiện ích hoạt ảnh chuyển động mượt mà (Spring Press & Staggered Entrance).
 */
object MotionHelper {

    /**
     * Khóa Intent dùng để truyền hướng chuyển tab (1: tiến, -1: lùi).
     */
    private const val EXTRA_TAB_DIR = "EXTRA_TAB_DIR"
    // Đường cong gia tốc mượt cho hiệu ứng xuất hiện thẻ (Ease Out Expo)
    private val easeOutExpo = PathInterpolator(0.16f, 1f, 0.3f, 1f)
    // Đường cong chuyển động chuẩn mực kiểu Facebook/Instagram
    private val fbSmooth = PathInterpolator(0.2f, 0f, 0f, 1f)

    /**
     * Gắn hiệu ứng nhấn nhẹ nhàng kiểu Facebook/Instagram (không nảy quá đà).
     */
    @SuppressLint("ClickableViewAccessibility")
    fun attachSpringPress(view: View, pressedScale: Float = 0.94f) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate()
                        .scaleX(pressedScale)
                        .scaleY(pressedScale)
                        .setDuration(90L)
                        .setInterpolator(fbSmooth)
                        .start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(150L)
                        .setInterpolator(fbSmooth)
                        .start()
                }
            }
            false
        }
    }

    /**
     * Hiệu ứng xuất hiện lần lượt (staggered entrance) cho các thẻ/khối con trong container.
     */
    fun staggerChildren(container: ViewGroup, baseDelayMs: Long = 35L, stepDelayMs: Long = 55L) {
        val density = container.resources.displayMetrics.density
        val count = container.childCount.coerceAtMost(10)
        for (i in 0 until count) {
            val child = container.getChildAt(i) ?: continue
            if (child.visibility != View.VISIBLE) continue
            child.alpha = 0f
            child.translationY = 22f * density
            ObjectAnimator.ofPropertyValuesHolder(
                child,
                PropertyValuesHolder.ofFloat("alpha", 0f, 1f),
                PropertyValuesHolder.ofFloat("translationY", 22f * density, 0f)
            ).apply {
                duration = 420L
                startDelay = baseDelayMs + i * stepDelayMs
                interpolator = easeOutExpo
                start()
            }
        }
    }

    /**
     * Chuyển đổi mượt mà cho icon tab đang chọn kiểu Facebook/Instagram (không nhảy/lắc).
     */
    fun animateActiveTabIcon(tabView: View) {
        val group = tabView as? ViewGroup ?: return
        val firstChild = group.getChildAt(0) ?: return

        firstChild.scaleX = 0.92f
        firstChild.scaleY = 0.92f
        firstChild.alpha = 0.85f
        ObjectAnimator.ofPropertyValuesHolder(
            firstChild,
            PropertyValuesHolder.ofFloat("scaleX", 0.92f, 1f),
            PropertyValuesHolder.ofFloat("scaleY", 0.92f, 1f),
            PropertyValuesHolder.ofFloat("alpha", 0.85f, 1f)
        ).apply {
            duration = 190L
            interpolator = fbSmooth
            start()
        }
    }

    /**
     * Phản hồi chạm tinh tế khi nhấn lại vào tab đang đứng hiện tại.
     */
    fun playTabTapPulse(tabView: View) {
        val iconTarget = (tabView as? ViewGroup)?.getChildAt(0) ?: tabView
        ObjectAnimator.ofPropertyValuesHolder(
            iconTarget,
            PropertyValuesHolder.ofFloat("scaleX", 1f, 0.92f, 1f),
            PropertyValuesHolder.ofFloat("scaleY", 1f, 0.92f, 1f)
        ).apply {
            duration = 170L
            interpolator = fbSmooth
            start()
        }
    }

    /**
     * Chuyển tab kiểu Facebook/Instagram: thanh điều hướng đứng yên, chỉ phần nội dung lướt nhẹ theo hướng tab.
     */
    fun navigateTab(
        activity: Activity,
        intent: Intent,
        fromIndex: Int,
        toIndex: Int,
        finishCurrent: Boolean = true
    ) {
        intent.putExtra(EXTRA_TAB_DIR, if (toIndex >= fromIndex) 1 else -1)
        activity.startActivity(intent)
        @Suppress("DEPRECATION")
        activity.overridePendingTransition(R.anim.nav_fade_in, R.anim.nav_fade_out)
        if (finishCurrent) {
            activity.finish()
        }
    }

    /**
     * Lướt nhẹ phần nội dung phía trên theo hướng chuyển tab (giữ thanh điều hướng cố định).
     */
    fun applyContentSlideIfNeeded(activity: Activity?, contentView: View?) {
        val act = activity ?: return
        val view = contentView ?: return
        val dir = act.intent?.getIntExtra(EXTRA_TAB_DIR, 0) ?: 0
        if (dir == 0) return
        act.intent?.removeExtra(EXTRA_TAB_DIR)

        val offsetPx = dir * 24f * view.resources.displayMetrics.density
        view.translationX = offsetPx
        view.alpha = 0.88f
        ObjectAnimator.ofPropertyValuesHolder(
            view,
            PropertyValuesHolder.ofFloat("translationX", offsetPx, 0f),
            PropertyValuesHolder.ofFloat("alpha", 0.88f, 1f)
        ).apply {
            duration = 210L
            interpolator = fbSmooth
            start()
        }
    }
}
