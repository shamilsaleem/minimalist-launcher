package com.minimalist.launcher

import android.content.Context
import android.util.AttributeSet
import android.widget.ListView

/**
 * A ListView that can be told a maximum height in XML. The search overlay uses
 * these so the suggestion and result lists never grow past the available space.
 */
class MaxHeightListView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.listViewStyle
) : ListView(context, attrs, defStyleAttr) {

    private var maxHeight = 0

    init {
        val a = context.obtainStyledAttributes(attrs, intArrayOf(android.R.attr.maxHeight))
        maxHeight = a.getDimensionPixelSize(0, 0)
        a.recycle()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val mode = MeasureSpec.getMode(heightMeasureSpec)
        val size = MeasureSpec.getSize(heightMeasureSpec)
        if (maxHeight > 0 && (mode == MeasureSpec.UNSPECIFIED || size > maxHeight)) {
            val bounded = MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST)
            super.onMeasure(widthMeasureSpec, bounded)
        } else {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
    }
}
