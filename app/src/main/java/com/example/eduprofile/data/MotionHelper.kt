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

    private val easeOutExpo = PathInterpolator(0.16f, 1f, 0.3f, 1f)

    /**
     * Gắn hiệu ứng nhấn đàn hồi (spring scale) cho nút/tab điều hướng mà không nuốt sự kiện onClick.
     */
    @SuppressLint("ClickableViewAccessibility")
    fun attachSpringPress(view: View, pressedScale: Float = 0.92f) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate()
                        .scaleX(pressedScale)
                        .scaleY(pressedScale)
                        .setDuration(110L)
                        .setInterpolator(easeOutExpo)
                        .start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(240L)
                        .setInterpolator(OvershootInterpolator(1.6f))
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
     * Hoạt ảnh nảy & xoay nhẹ cho icon của tab đang được chọn khi chuyển trang.
     */
    fun animateActiveTabIcon(tabView: View) {
        val density = tabView.resources.displayMetrics.density
        val group = tabView as? ViewGroup ?: return
        val firstChild = group.getChildAt(0) ?: return

        firstChild.scaleX = 0.72f
        firstChild.scaleY = 0.72f
        firstChild.translationY = 5f * density
        ObjectAnimator.ofPropertyValuesHolder(
            firstChild,
            PropertyValuesHolder.ofFloat("scaleX", 0.72f, 1.12f, 1f),
            PropertyValuesHolder.ofFloat("scaleY", 0.72f, 1.12f, 1f),
            PropertyValuesHolder.ofFloat("translationY", 5f * density, -2f * density, 0f)
        ).apply {
            duration = 420L
            interpolator = OvershootInterpolator(1.4f)
            start()
        }

        val iconView = when (firstChild) {
            is ImageView -> firstChild
            is FrameLayout -> (0 until firstChild.childCount)
                .map { firstChild.getChildAt(it) }
                .firstOrNull { it is ImageView }
            else -> null
        }
        iconView?.let { icon ->
            ObjectAnimator.ofPropertyValuesHolder(
                icon,
                PropertyValuesHolder.ofFloat("rotation", -10f, 6f, 0f),
                PropertyValuesHolder.ofFloat("scaleX", 0.82f, 1.14f, 1f),
                PropertyValuesHolder.ofFloat("scaleY", 0.82f, 1.14f, 1f)
            ).apply {
                duration = 460L
                startDelay = 40L
                interpolator = easeOutExpo
                start()
            }
        }
    }

    /**
     * Hiệu ứng nảy nhẹ tức thì khi nhấn vào tab đang đứng hiện tại.
     */
    fun playTabTapPulse(tabView: View) {
        val iconTarget = (tabView as? ViewGroup)?.getChildAt(0) ?: tabView
        ObjectAnimator.ofPropertyValuesHolder(
            iconTarget,
            PropertyValuesHolder.ofFloat("scaleX", 1f, 1.18f, 1f),
            PropertyValuesHolder.ofFloat("scaleY", 1f, 1.18f, 1f),
            PropertyValuesHolder.ofFloat("rotation", 0f, -8f, 5f, 0f)
        ).apply {
            duration = 340L
            interpolator = OvershootInterpolator(1.5f)
            start()
        }
    }

    /**
     * Chuyển tab mượt mà theo hướng trái/phải kèm hiệu ứng thu phóng & mờ dần.
     */
    fun navigateTab(
        activity: Activity,
        intent: Intent,
        fromIndex: Int,
        toIndex: Int,
        finishCurrent: Boolean = true
    ) {
        activity.startActivity(intent)
        val (enterAnim, exitAnim) = if (toIndex >= fromIndex) {
            R.anim.nav_slide_in_right to R.anim.nav_slide_out_left
        } else {
            R.anim.nav_slide_in_left to R.anim.nav_slide_out_right
        }
        @Suppress("DEPRECATION")
        activity.overridePendingTransition(enterAnim, exitAnim)
        if (finishCurrent) {
            activity.finish()
        }
    }
}
