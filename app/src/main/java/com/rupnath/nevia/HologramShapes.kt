package com.rupnath.nevia

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.abs
import kotlin.math.sqrt

// emoji से घना होलोग्राम: हर कण = x, y, z, r, g, b
object HologramShapes {
    const val COUNT = 7000
    private const val SIZE = 128

    // गोल चीज़ें: ये असली 3D गोले बनती हैं
    fun isRound(emoji: String) = listOf("🌍", "🌎", "🌏", "🌐", "🌕", "⚽", "🏀").any { it == emoji }

    fun build(emoji: String): FloatArray? {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 96f
            textAlign = Paint.Align.CENTER
        }
        val baseY = SIZE / 2f - (paint.ascent() + paint.descent()) / 2f
        Canvas(bmp).drawText(emoji, SIZE / 2f, baseY, paint)

        val px = IntArray(SIZE * SIZE)
        bmp.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE)
        bmp.recycle()

        fun alpha(i: Int) = px[i] ushr 24
        fun light(i: Int): Float {
            val c = px[i]
            return (0.3f * ((c shr 16) and 255) + 0.6f * ((c shr 8) and 255) +
                0.1f * (c and 255)) / 255f
        }

        // किनारे से दूरी: बीच का हिस्सा थोड़ा उभरा हुआ
        // सबसे बाहरी किनारे के pixel छोड़ते हैं, ताकि पड़ोसी जाँचते समय crash न हो
        val inner = 1 until SIZE - 1
        val d = IntArray(SIZE * SIZE) {
            if (it % SIZE in inner && it / SIZE in inner && alpha(it) > 100) 999 else 0
        }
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

        if (isRound(emoji)) {
            // आकार का बीच और त्रिज्या
            val xs = solid.map { it % SIZE }
            val ys = solid.map { it / SIZE }
            val cx = (xs.minOf { it } + xs.maxOf { it }) / 2f
            val cy = (ys.minOf { it } + ys.maxOf { it }) / 2f
            val rad = (xs.maxOf { it } - xs.minOf { it }) / 2f
            val out = FloatArray(COUNT * 6)
            for (n in 0 until COUNT) {
                // गोले की सतह पर हर तरफ़ बराबर कण
                val sy = 1f - 2f * (n + 0.5f) / COUNT
                val ring = sqrt(1f - sy * sy)
                val a = n * 2.39996f
                val sx = ring * kotlin.math.cos(a)
                val sz = ring * kotlin.math.sin(a)
                // पीछे वाले हिस्से पर भी वही नक्शा
                val u = if (sz >= 0f) sx else -sx
                val ix = (cx + u * rad * 0.96f).toInt().coerceIn(1, SIZE - 2)
                val iy = (cy - sy * rad * 0.96f).toInt().coerceIn(1, SIZE - 2)
                val i = iy * SIZE + ix
                val edge = abs(light(i) - light(i + 1)) > 0.10f ||
                    abs(light(i) - light(i + SIZE)) > 0.10f
                val shade = 0.30f + 0.70f * light(i)
                val side = (sx + 1f) / 2f
                val k = n * 6
                val world = rad / SIZE * 2.6f
                out[k] = sx * world
                out[k + 1] = sy * world
                out[k + 2] = sz * world
                out[k + 3] = if (edge) 0.75f else (0.15f + 0.70f * side) * shade
                out[k + 4] = if (edge) 0.85f else (0.60f - 0.30f * side) * shade
                out[k + 5] = if (edge) 1f else shade
            }
            return out
        }

        val rnd = java.util.Random(11)
        val out = FloatArray(COUNT * 6)
        for (n in 0 until COUNT) {
            // पूरे आकार में बराबर फैलाव, ताकि कहीं छेद न रहे
            val at = (n.toLong() * solid.size / COUNT).toInt()
            val i = solid[at]
            val x = i % SIZE
            val y = i / SIZE
            // बाहरी किनारा और अंदर की रेखाएँ चमकदार: इसी से चीज़ पहचान में आती है
            val edge = d[i] <= 2 ||
                abs(light(i) - light(i + 1)) > 0.10f ||
                abs(light(i) - light(i + SIZE)) > 0.10f

            // theme का रंग: बाएँ नीला, दाएँ गुलाबी-बैंगनी
            val side = x.toFloat() / SIZE
            val shade = 0.30f + 0.70f * light(i)
            var r = (0.15f + 0.70f * side) * shade
            var g = (0.60f - 0.30f * side) * shade
            var b = shade
            if (edge) {
                r = r * 0.25f + 0.65f
                g = g * 0.25f + 0.72f
                b = 1f
            }
            // हर पाँचवाँ कण पीछे की तरफ़, हल्का: मोटाई दिखती है
            val back = n % 5 == 0
            val depth = sqrt(d[i] / maxD) * 0.18f
            val dim = if (back) 0.5f else 1f
            val k = n * 6
            out[k] = ((x + rnd.nextFloat()) / SIZE - 0.5f) * 2.6f
            out[k + 1] = (0.5f - (y + rnd.nextFloat()) / SIZE) * 2.6f
            out[k + 2] = if (back) -depth else depth
            out[k + 3] = r * dim
            out[k + 4] = g * dim
            out[k + 5] = b * dim
        }
        return out
    }
}
// HologramShapes खत्म
