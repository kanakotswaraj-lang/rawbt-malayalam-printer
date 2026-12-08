package com.smilekart.pos.malayalam

import android.graphics.Bitmap
import android.graphics.Color
import java.io.ByteArrayOutputStream

object EscPosGsV0Encoder {

    fun encode(bitmap: Bitmap, threshold: Int = 190): ByteArray {
        val width = bitmap.width
        val height = bitmap.height
        val bytesPerRow = (width + 7) / 8
        val imageBytes = ByteArray(bytesPerRow * height)

        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        for (y in 0 until height) {
            val rowOffset = y * bytesPerRow
            for (x in 0 until width) {
                val pixel = pixels[y * width + x]
                if (Color.alpha(pixel) < 128) continue

                val luminance = 0.299 * Color.red(pixel) +
                    0.587 * Color.green(pixel) +
                    0.114 * Color.blue(pixel)

                if (luminance < threshold) {
                    val byteIndex = rowOffset + (x / 8)
                    val bitPosition = 7 - (x % 8)
                    imageBytes[byteIndex] =
                        (imageBytes[byteIndex].toInt() or (1 shl bitPosition)).toByte()
                }
            }
        }

        val xL = (bytesPerRow and 0xFF).toByte()
        val xH = ((bytesPerRow shr 8) and 0xFF).toByte()
        val yL = (height and 0xFF).toByte()
        val yH = ((height shr 8) and 0xFF).toByte()

        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x1B, 0x40))
        out.write(byteArrayOf(0x1D, 0x76, 0x30, 0x00, xL, xH, yL, yH))
        out.write(imageBytes)
        out.write(byteArrayOf(0x0A, 0x0A, 0x0A))
        return out.toByteArray()
    }
}
