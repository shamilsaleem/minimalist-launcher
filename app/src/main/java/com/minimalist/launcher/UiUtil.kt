package com.minimalist.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import java.util.Locale
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.max

object UiUtil {

    fun newSingleThreadPool(keepAliveSeconds: Long = 30L): ThreadPoolExecutor =
        ThreadPoolExecutor(1, 1, keepAliveSeconds, TimeUnit.SECONDS, LinkedBlockingQueue()).apply {
            allowCoreThreadTimeOut(true)
        }

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    fun loadTypeface(context: Context, id: String): Typeface = when (id) {
        "inter" -> context.resources.getFont(R.font.inter)
        "outfit" -> context.resources.getFont(R.font.outfit)
        else -> Typeface.SANS_SERIF
    }

    /** Applies the interface font to every TextView in a view tree. */
    fun applyTypeface(root: View, typeface: Typeface) {
        if (root is TextView) root.typeface = typeface
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) applyTypeface(root.getChildAt(i), typeface)
        }
    }

    /**
     * Crops an app icon to a circle. Callers cache the result per app and size.
     */
    fun circularIcon(source: Drawable?, sizePx: Int): Bitmap {
        val size = max(sizePx, 1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val circle = Path().apply {
            addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW)
        }
        canvas.clipPath(circle)
        if (source != null) {
            val oldBounds = Rect(source.bounds)
            source.setBounds(0, 0, size, size)
            source.draw(canvas)
            source.bounds = oldBounds
        } else {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = Color.rgb(48, 48, 48)
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        }
        return bitmap
    }

    fun letterAvatar(letter: String, color: Int, sizePx: Int, typeface: Typeface): Bitmap {
        val size = max(sizePx, 1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = color
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = size * 0.5f
        paint.typeface = typeface
        val text = letter.trim().take(1).uppercase(Locale.getDefault()).ifEmpty { "?" }
        val baseline = size / 2f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(text, size / 2f, baseline, paint)
        return bitmap
    }
}
