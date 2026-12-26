package com.rupnath.nevia

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.sqrt

// emoji से 3D कण बनाना: हर कण = x, y, z, r, g, b
object HologramShapes {
    const val COUNT = 2500
    private const val SIZE = 128

    fun build(emoji: String): FloatArray? {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 90f
            textAlign = Paint.Align.CENTER
        }
        val baseY = SIZE / 2f - (paint.ascent() + paint.descent()) / 2f
        Canvas(bmp).drawText(emoji, SIZE / 2f, baseY, paint)

        val px = IntArray(SIZE * SIZE)
        bmp.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE)
        bmp.recycle()

        // किनारे से दूरी: बीच का हिस्सा उभरा हुआ दिखेगा
        val d = IntArray(SIZE * SIZE) { if ((px[it] ushr 24) > 100) 999 else 0 }
        for (y in 1 until SIZE - 1) for (x in 1 until SIZE - 1) {
            val i = y * SIZE + x
            if (d[i] > 0) d[i] = minOf(d[i], d[i - 1] + 1, d[i - SIZE] + 1)
        }
        for (y in SIZE - 2 downTo 1) for (x in SIZE - 2 downTo 1) {
            val i = y * SIZE + x
            if (d[i] > 0) d[i] = minOf(d[i], d[i + 1] + 1, d[i + SIZE] + 1)
        }

        val solid = d.indices.filter { d[it] > 0 }
        if (solid.isEmpty()) return null
        val maxD = solid.maxOf { d[it] }.toFloat()

        val rnd = java.util.Random(11)
        val out = FloatArray(COUNT * 6)
        for (n in 0 until COUNT) {
            val i = solid[rnd.nextInt(solid.size)]
            val x = (i % SIZE) + rnd.nextFloat()
            val y = (i / SIZE) + rnd.nextFloat()
            val depth = sqrt(d[i] / maxD) * 0.4f
            val side = if (rnd.nextBoolean()) 1f else -1f
            val c = px[i]
            val k = n * 6
            out[k] = (x / SIZE - 0.5f) * 2.6f
            out[k + 1] = (0.5f - y / SIZE) * 2.6f
            out[k + 2] = depth * side
            out[k + 3] = ((c shr 16) and 255) / 255f
            out[k + 4] = ((c shr 8) and 255) / 255f
            out[k + 5] = (c and 255) / 255f
        }
        return out
    }
}
// HologramShapes खत्म
