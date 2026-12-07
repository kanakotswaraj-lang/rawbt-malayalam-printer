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

        val itemLeftPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 21f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val itemRightPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 21f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }

        val totalLeftPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val totalRightPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }

        sealed class DrawRow(val heightPx: Int) {
            class SingleLayout(val layout: StaticLayout, h: Int) : DrawRow(h)
            class LeftRightRow(
                val leftLayout: StaticLayout,
                val rightText: String,
                val rightPaint: Paint,
                val rowHeight: Int
            ) : DrawRow(rowHeight)
        }

        val rows = ArrayList<DrawRow>()
        var totalHeight = 16

        lines.forEachIndexed { index, line ->
            val isDash = line.startsWith("---") || line.startsWith("===")
            val isFirstHeader = index == 0
            val isMetaLine = index in 1..2

            val splitIndex = line.lastIndexOf(" = ")
            if (!isFirstHeader && !isMetaLine && !isDash && splitIndex != -1) {
                val leftPart = line.substring(0, splitIndex).trim()
                val rightPart = line.substring(splitIndex + 3).trim()

                val isTotal = leftPart.startsWith("ആകെ തുക") || leftPart.startsWith("ആകെ സാധനങ്ങൾ")
                val lPaint = if (isTotal) totalLeftPaint else itemLeftPaint
                val rPaint = if (isTotal) totalRightPaint else itemRightPaint

                val priceReserveWidth = if (isTotal) 125 else 95
                val leftMaxWidth = (usableWidth - priceReserveWidth).coerceAtLeast(140)

                val leftLayout = StaticLayout.Builder
                    .obtain(leftPart, 0, leftPart.length, lPaint, leftMaxWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(5f, 1.0f)
                    .setIncludePad(true)
                    .build()

                val rightHeight = (rPaint.fontSpacing + 6f).toInt()
                val rowH = maxOf(leftLayout.height, rightHeight) + 8

                rows.add(DrawRow.LeftRightRow(leftLayout, rightPart, rPaint, rowH))
                totalHeight += rowH
            } else {
                val (paintToUse, align, spaceAfter, textToDraw) = when {
                    isFirstHeader -> Quad(headerPaint, Layout.Alignment.ALIGN_CENTER, 6, line)
                    isMetaLine -> Quad(metaPaint, Layout.Alignment.ALIGN_CENTER, 6, line)
                    isDash -> Quad(metaPaint, Layout.Alignment.ALIGN_CENTER, 10, "----------------------------------------")
                    else -> Quad(itemLeftPaint, Layout.Alignment.ALIGN_NORMAL, 8, line)
                }

                val layout = StaticLayout.Builder
                    .obtain(textToDraw, 0, textToDraw.length, paintToUse, usableWidth)
                    .setAlignment(align)
                    .setLineSpacing(5f, 1.0f)
                    .setIncludePad(true)
                    .build()

                val h = layout.height + spaceAfter
                rows.add(DrawRow.SingleLayout(layout, h))
                totalHeight += h
            }
        }

        totalHeight += 28

        val bitmap = Bitmap.createBitmap(WIDTH_58MM_PX, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        var currentY = 16f
        val rightEdgeX = (WIDTH_58MM_PX - MARGIN_PX).toFloat()

        for (row in rows) {
            when (row) {
                is DrawRow.SingleLayout -> {
                    canvas.save()
                    canvas.translate(MARGIN_PX.toFloat(), currentY)
                    row.layout.draw(canvas)
                    canvas.restore()
                }
                is DrawRow.LeftRightRow -> {
                    canvas.save()
                    canvas.translate(MARGIN_PX.toFloat(), currentY)
                    row.leftLayout.draw(canvas)
                    canvas.restore()

                    val baselineY = currentY + (row.rightPaint.fontSpacing * 0.82f)
                    canvas.drawText(row.rightText, rightEdgeX, baselineY, row.rightPaint)
                }
            }
            currentY += row.heightPx
        }

        return bitmap
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
