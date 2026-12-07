package com.example.rawbtmini

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

object MalayalamBitmapConverter {

    private const val WIDTH_58MM_PX = 384
    private const val MARGIN_PX = 10

    fun textTo58mmBitmap(rawText: String): Bitmap {
        val usableWidth = WIDTH_58MM_PX - (MARGIN_PX * 2)
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }

        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val itemPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 21f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val totalPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val layouts = ArrayList<Pair<StaticLayout, Int>>()
        var totalHeight = 16

        lines.forEachIndexed { index, line ->
            val isDash = line.startsWith("---") || line.startsWith("===")
            val isTotalLine = line.startsWith("ആകെ തുക") || line.startsWith("ആകെ സാധനങ്ങൾ")
            val isFirstHeader = index == 0
            val isMetaLine = index in 1..2

            val paintToUse: TextPaint
            val align: Layout.Alignment
            val spaceAfter: Int

            when {
                isFirstHeader -> {
                    paintToUse = headerPaint
                    align = Layout.Alignment.ALIGN_CENTER
                    spaceAfter = 6
                }
                isMetaLine -> {
                    paintToUse = metaPaint
                    align = Layout.Alignment.ALIGN_CENTER
                    spaceAfter = 6
                }
                isDash -> {
                    paintToUse = metaPaint
                    align = Layout.Alignment.ALIGN_CENTER
                    spaceAfter = 10
                }
                isTotalLine -> {
                    paintToUse = totalPaint
                    align = Layout.Alignment.ALIGN_NORMAL
                    spaceAfter = 8
                }
                else -> {
                    paintToUse = itemPaint
                    align = Layout.Alignment.ALIGN_NORMAL
                    spaceAfter = 8
                }
            }

            val displayText = if (isDash) {
                "----------------------------------------"
            } else {
                line
            }

            val staticLayout = StaticLayout.Builder
                .obtain(displayText, 0, displayText.length, paintToUse, usableWidth)
                .setAlignment(align)
                .setLineSpacing(5f, 1.0f)
                .setIncludePad(true)
                .build()

            layouts.add(Pair(staticLayout, spaceAfter))
            totalHeight += staticLayout.height + spaceAfter
        }

        totalHeight += 28

        val bitmap = Bitmap.createBitmap(WIDTH_58MM_PX, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        var currentY = 16f
        for ((layout, spaceAfter) in layouts) {
            canvas.save()
            canvas.translate(MARGIN_PX.toFloat(), currentY)
            layout.draw(canvas)
            canvas.restore()
            currentY += layout.height + spaceAfter
        }

        return bitmap
    }
}
