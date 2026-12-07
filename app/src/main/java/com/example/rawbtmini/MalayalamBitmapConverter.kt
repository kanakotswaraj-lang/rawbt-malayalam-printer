package com.example.rawbtmini

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

object MalayalamBitmapConverter {

    fun textTo58mmBitmap(
        text: String,
        widthPx: Int = 384,
        textSizePx: Float = 26f,
        paddingPx: Int = 12,
        isBold: Boolean = true,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): Bitmap {
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = textSizePx
            typeface = Typeface.create(
                Typeface.SANS_SERIF,
                if (isBold) Typeface.BOLD else Typeface.NORMAL
            )
        }

        val usableWidth = (widthPx - (paddingPx * 2)).coerceAtLeast(1)

        val staticLayout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, textPaint, usableWidth)
                .setAlignment(align)
                .setLineSpacing(4f, 1.15f)
                .setIncludePad(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(text, textPaint, usableWidth, align, 1.15f, 4f, true)
        }

        val totalHeight = (staticLayout.height + (paddingPx * 2)).coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(widthPx, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        canvas.save()
        canvas.translate(paddingPx.toFloat(), paddingPx.toFloat())
        staticLayout.draw(canvas)
        canvas.restore()

        return bitmap
    }
}
