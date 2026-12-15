package com.minimalist.launcher

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * A two-page circular pager. Swiping in either direction moves to the other
 * page with the content following the finger. Once a horizontal drag starts
 * the pager takes over the gesture, so releasing it never clicks an item below.
 */
class SwipePager @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    var currentPage = 0
        private set

    var onPageSettled: ((Int) -> Unit)? = null

    var onSwipeDownOnHome: (() -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val flingThreshold = ViewConfiguration.get(context).scaledMinimumFlingVelocity * 3
    private val swipeDownThreshold = 48f * resources.displayMetrics.density

    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var verticalGesture = false
    private var dragDirection = 0
    private var targetPage = -1
    private var animator: ValueAnimator? = null
    private var velocityTracker: VelocityTracker? = null

    init {
        clipChildren = true
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (!dragging && animator == null) resetPositions()
    }

    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
        // Let horizontal page swipes win over vertical list scrolling.
    }

    private fun contentWidth(): Float =
        (width - paddingLeft - paddingRight).coerceAtLeast(1).toFloat()

    private fun resetPositions() {
        val w = contentWidth()
        for (i in 0 until childCount) {
            getChildAt(i).translationX = when {
                i == currentPage -> 0f
                currentPage == 0 -> w
                else -> -w
            }
        }
    }

    private fun startVelocityTracker(ev: MotionEvent) {
        endVelocityTracker()
        velocityTracker = VelocityTracker.obtain().also { it.addMovement(ev) }
    }

    private fun endVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = null
    }

    private fun finishAnimatorNow() {
        animator?.end()
    }

    override fun onDetachedFromWindow() {
        animator?.removeAllListeners()
        animator?.cancel()
        animator = null
        dragging = false
        verticalGesture = false
        targetPage = -1
        dragDirection = 0
        endVelocityTracker()
        super.onDetachedFromWindow()
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                finishAnimatorNow()
                downX = ev.x
                downY = ev.y
                dragging = false
                verticalGesture = false
                startVelocityTracker(ev)
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(ev)
                if (!dragging && !verticalGesture) {
                    val dx = ev.x - downX
                    val dy = ev.y - downY
                    if (currentPage == 0 && dy > swipeDownThreshold && dy > abs(dx) * 1.4f) {
                        verticalGesture = true
                        onSwipeDownOnHome?.invoke()
                        return true
                    }
                    if (abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.25f) {
                        startDrag(ev.x)
                        return true
                    }
                }
                return dragging || verticalGesture
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                verticalGesture = false
                endVelocityTracker()
                return dragging
            }
        }
        return false
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                finishAnimatorNow()
                downX = ev.x
                downY = ev.y
                dragging = false
                verticalGesture = false
                startVelocityTracker(ev)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(ev)
                if (!dragging && !verticalGesture) {
                    val dx = ev.x - downX
                    val dy = ev.y - downY
                    if (currentPage == 0 && dy > swipeDownThreshold && dy > abs(dx) * 1.4f) {
                        verticalGesture = true
                        onSwipeDownOnHome?.invoke()
                        return true
                    }
                    if (abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.25f) startDrag(ev.x)
                }
                if (dragging) updateDrag(ev.x)
                return true
            }
            MotionEvent.ACTION_UP -> {
                velocityTracker?.addMovement(ev)
                verticalGesture = false
                if (dragging) {
                    velocityTracker?.computeCurrentVelocity(1000)
                    val vx = velocityTracker?.xVelocity ?: 0f
                    val dx = ev.x - downX
                    val passed = abs(dx) > contentWidth() * 0.18f
                    val forwardFling = if (dragDirection < 0) {
                        vx < -flingThreshold
                    } else {
                        vx > flingThreshold
                    }
                    val backwardFling = if (dragDirection < 0) {
                        vx > flingThreshold
                    } else {
                        vx < -flingThreshold
                    }
                    settle(commit = (passed || forwardFling) && !backwardFling)
                } else {
                    dragDirection = 0
                }
                endVelocityTracker()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                verticalGesture = false
                if (dragging) settle(commit = false)
                endVelocityTracker()
                return true
            }
        }
        return dragging
    }

    private fun startDrag(x: Float) {
        if (width == 0 || childCount < 2) return
        dragging = true
        targetPage = 1 - currentPage
        dragDirection = if (x - downX < 0f) -1 else 1
        updateDrag(x)
    }

    private fun updateDrag(x: Float) {
        if (targetPage !in 0 until childCount) return
        val w = contentWidth()
        val raw = x - downX
        val dx = if (dragDirection < 0) raw.coerceIn(-w, 0f) else raw.coerceIn(0f, w)
        val current = getChildAt(currentPage) ?: return
        val target = getChildAt(targetPage) ?: return
        current.translationX = dx
        target.translationX = if (dragDirection < 0) w + dx else dx - w
    }

    private fun settle(commit: Boolean) {
        if (!dragging) return
        dragging = false
        val w = contentWidth()
        val target = targetPage
        val current = getChildAt(currentPage)
        val targetView = if (target in 0 until childCount) getChildAt(target) else null
        if (w <= 0f || current == null || targetView == null) {
            targetPage = -1
            dragDirection = 0
            resetPositions()
            return
        }
        val curStart = current.translationX
        val tgtStart = targetView.translationX
        val direction = dragDirection
        val curEnd = if (commit) (if (direction < 0) -w else w) else 0f
        val tgtEnd = if (commit) 0f else (if (direction < 0) w else -w)
        val fraction = (abs(curStart) / w).coerceIn(0f, 1f)
        val remaining = if (commit) 1f - fraction else fraction
        val duration = (220f * remaining).toLong().coerceIn(90L, 220L)

        val anim = ValueAnimator.ofFloat(0f, 1f)
        anim.duration = duration
        anim.interpolator = DecelerateInterpolator()
        anim.addUpdateListener {
            val f = it.animatedValue as Float
            current.translationX = curStart + (curEnd - curStart) * f
            targetView.translationX = tgtStart + (tgtEnd - tgtStart) * f
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                animator = null
                targetPage = -1
                dragDirection = 0
                if (commit) {
                    currentPage = target
                    resetPositions()
                    onPageSettled?.invoke(currentPage)
                } else {
                    resetPositions()
                }
            }
        })
        animator = anim
        anim.start()
    }

    fun showPage(page: Int, animate: Boolean, enterFromLeft: Boolean = true) {
        if (page !in 0 until childCount) return
        finishAnimatorNow()
        if (page == currentPage) {
            dragging = false
            resetPositions()
            return
        }
        val from = currentPage
        val widthF = contentWidth()
        val fromView = getChildAt(from)
        val toView = getChildAt(page)
        if (!animate || widthF <= 0f || fromView == null || toView == null) {
            currentPage = page
            dragging = false
            resetPositions()
            onPageSettled?.invoke(page)
            return
        }
        dragging = false
        val anim = ValueAnimator.ofFloat(0f, 1f)
        anim.duration = 220L
        anim.interpolator = DecelerateInterpolator()
        anim.addUpdateListener {
            val f = it.animatedValue as Float
            fromView.translationX = (if (enterFromLeft) 1f else -1f) * widthF * f
            toView.translationX = (if (enterFromLeft) -1f else 1f) * widthF * (1f - f)
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                animator = null
                currentPage = page
                resetPositions()
                onPageSettled?.invoke(page)
            }
        })
        animator = anim
        anim.start()
    }
}
