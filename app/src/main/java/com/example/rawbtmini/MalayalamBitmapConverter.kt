package com.smilekart.pos.malayalam

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

private sealed class ReceiptRow(val rowHeightPx: Int) {
    class Single(val layout: StaticLayout, heightPx: Int) : ReceiptRow(heightPx)
    class LeftRight(
        val leftLayout: StaticLayout,
        val rightText: String,
        val rightPaint: Paint,
        heightPx: Int
    ) : ReceiptRow(heightPx)
}

object MalayalamBitmapConverter {

    private const val WIDTH_58MM_PX = 384
    private const val MARGIN_PX = 6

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

        val rows = ArrayList<ReceiptRow>()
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

                val priceReserveWidth = if (isTotal) 85 else 75
                val leftMaxWidth = (usableWidth - priceReserveWidth).coerceAtLeast(160)

                val leftLayout = StaticLayout.Builder
                    .obtain(leftPart, 0, leftPart.length, lPaint, leftMaxWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(4f, 1.0f)
                    .setIncludePad(true)
                    .build()

                val rightHeight = (rPaint.fontSpacing + 6f).toInt()
                val rowH = maxOf(leftLayout.height, rightHeight) + 8

                rows.add(ReceiptRow.LeftRight(leftLayout, rightPart, rPaint, rowH))
                totalHeight += rowH
            } else {
                val paintToUse: TextPaint
                val align: Layout.Alignment
                val spaceAfter: Int
                val textToDraw: String

                when {
                    isFirstHeader -> {
                        paintToUse = headerPaint
                        align = Layout.Alignment.ALIGN_CENTER
                        spaceAfter = 6
                        textToDraw = line
                    }
                    isMetaLine -> {
                        paintToUse = metaPaint
                        align = Layout.Alignment.ALIGN_CENTER
                        spaceAfter = 6
                        textToDraw = line
                    }
                    isDash -> {
                        paintToUse = metaPaint
                        align = Layout.Alignment.ALIGN_CENTER
                        spaceAfter = 10
                        textToDraw = "----------------------------------------"
                    }
                    else -> {
                        paintToUse = itemLeftPaint
                        align = Layout.Alignment.ALIGN_NORMAL
                        spaceAfter = 8
                        textToDraw = line
                    }
                }

                val layout = StaticLayout.Builder
                    .obtain(textToDraw, 0, textToDraw.length, paintToUse, usableWidth)
                    .setAlignment(align)
                    .setLineSpacing(5f, 1.0f)
                    .setIncludePad(true)
                    .build()

                val h = layout.height + spaceAfter
                rows.add(ReceiptRow.Single(layout, h))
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
                is ReceiptRow.Single -> {
                    canvas.save()
                    canvas.translate(MARGIN_PX.toFloat(), currentY)
                    row.layout.draw(canvas)
                    canvas.restore()
                }
                is ReceiptRow.LeftRight -> {
                    canvas.save()
                    canvas.translate(MARGIN_PX.toFloat(), currentY)
                    row.leftLayout.draw(canvas)
                    canvas.restore()

                    val baselineY = currentY + (row.rightPaint.fontSpacing * 0.82f)
                    canvas.drawText(row.rightText, rightEdgeX, baselineY, row.rightPaint)
                }
            }
            currentY += row.rowHeightPx
        }

        return bitmap
    }
}
