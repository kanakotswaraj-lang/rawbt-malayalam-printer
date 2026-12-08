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
            isFakeBoldText = true
        }

        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isFakeBoldText = true
        }

        val itemLeftPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 21f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isFakeBoldText = true
        }

        val itemRightPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 21f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isFakeBoldText = true
            textAlign = Paint.Align.RIGHT
        }

        val totalLeftPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isFakeBoldText = true
        }

        val totalRightPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isFakeBoldText = true
            textAlign = Paint.Align.RIGHT
        }

        val rows = ArrayList<ReceiptRow>()
        var totalHeight = 16

        lines.forEachIndexed { index, line ->
            val isDash = line.startsWith("---") || line.startsWith("===")
            val isFirstHeader = index == 0
            val isMetaLine = index in 1..2
            val isFooterThankYou = line.contains("നന്ദി") || line.contains("Thank", ignoreCase = true)

            val eqIndex = line.lastIndexOf(" = ")
            val isTotalColonLine = (line.startsWith("ആകെ തുക") || line.startsWith("Total", ignoreCase = true)) && line.contains(":")
            val colonIndex = if (isTotalColonLine) line.indexOf(":") else -1

            if (!isFirstHeader && !isMetaLine && !isDash && !isFooterThankYou && (eqIndex != -1 || colonIndex != -1)) {
                val leftPart: String
                val rightPart: String

                if (eqIndex != -1) {
                    leftPart = line.substring(0, eqIndex).trim()
                    rightPart = line.substring(eqIndex + 3).trim()
                } else {
                    leftPart = line.substring(0, colonIndex + 1).trim()
                    rightPart = line.substring(colonIndex + 1).trim()
                }

                val isTotal = leftPart.startsWith("ആകെ തുക") ||
                    leftPart.startsWith("ആകെ സാധനങ്ങൾ") ||
                    leftPart.startsWith("Total", ignoreCase = true)

                val lPaint = if (isTotal) totalLeftPaint else itemLeftPaint
                val rPaint = if (isTotal) totalRightPaint else itemRightPaint

                val priceReserveWidth = if (isTotal) 115 else 75
                val leftMaxWidth = (usableWidth - priceReserveWidth).coerceAtLeast(140)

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
                    isFooterThankYou -> {
                        paintToUse = itemLeftPaint
                        align = Layout.Alignment.ALIGN_CENTER
                        spaceAfter = 10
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
