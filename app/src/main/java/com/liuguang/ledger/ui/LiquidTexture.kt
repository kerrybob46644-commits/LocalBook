package com.liuguang.ledger.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Generates the "liquid glass" backdrop as a bitmap and blurs it with our
 * own separable Gaussian blur. This is pure CPU bitmap math, so it renders
 * identically on every device and does not depend on any GPU/backdrop-blur
 * API (which is what Haze/RenderEffect rely on and what kept failing).
 */
object LiquidTexture {

    fun generate(widthPx: Int, heightPx: Int, dark: Boolean, blurRadius: Int = 9): Bitmap {
        // Work at 1/6 resolution, then upscale: cheap blur + extra softness.
        val w = max(12, widthPx / 6)
        val h = max(12, heightPx / 6)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rnd = Random(0x5EED)

        val base = if (dark) 0xFF202020.toInt() else 0xFFF3F3F3.toInt()
        val palette = if (dark) intArrayOf(
            0xFF3B6FE0.toInt(),
            0xFF7B4DE0.toInt(),
            0xFFC23B7E.toInt(),
            0xFF1B8A72.toInt(),
            0xFF2E5FD8.toInt()
        ) else intArrayOf(
            0xFF6FA5FF.toInt(),
            0xFF9C8CFF.toInt(),
            0xFFFF9FCB.toInt(),
            0xFF5FD6B0.toInt(),
            0xFF7FB2FF.toInt()
        )

        canvas.drawColor(base)
        val paint = Paint().apply { isAntiAlias = false }
        val minSide = min(w, h)
        repeat(26) {
            val color = palette[rnd.nextInt(palette.size)]
            val alpha = 70 + rnd.nextInt(160)
            paint.color = (color and 0x00FFFFFF) or (alpha shl 24)
            val radius = minSide * (0.10f + rnd.nextFloat() * 0.42f)
            canvas.drawCircle(
                rnd.nextFloat() * w,
                rnd.nextFloat() * h,
                radius,
                paint
            )
        }
        return gaussianBlur(bitmap, blurRadius)
    }

    /**
     * Separable Gaussian blur with a true Gaussian kernel. Runs in
     * O(n * radius) on a tiny bitmap, so cost is negligible.
     */
    fun gaussianBlur(src: Bitmap, radius: Int): Bitmap {
        // Some devices return a HARDWARE bitmap when a graphics layer is
        // captured. Those cannot be read with getPixels, so copy to software
        // first. This keeps the live backdrop working on every Android device.
        val source = if (src.config == Bitmap.Config.HARDWARE) {
            src.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            src
        }
        val w = source.width
        val h = source.height
        val n = w * h
        val pixels = IntArray(n)
        val tmp = IntArray(n)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val sigma = radius / 2.0
        val weights = FloatArray(radius * 2 + 1)
        var sum = 0.0
        for (i in -radius..radius) {
            val v = exp(-(i * i) / (2.0 * sigma * sigma)).toFloat()
            weights[i + radius] = v
            sum += v
        }
        for (i in weights.indices) weights[i] = (weights[i] / sum).toFloat()

        // Horizontal pass.
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var r = 0f; var g = 0f; var b = 0f; var a = 0f
                for (i in -radius..radius) {
                    val xx = (x + i).coerceIn(0, w - 1)
                    val c = pixels[row + xx]
                    val wt = weights[i + radius]
                    r += (c shr 16 and 0xFF) * wt
                    g += (c shr 8 and 0xFF) * wt
                    b += (c and 0xFF) * wt
                    a += (c ushr 24 and 0xFF) * wt
                }
                tmp[row + x] = a.toInt() shl 24 or (r.toInt() shl 16) or (g.toInt() shl 8) or b.toInt()
            }
        }

        // Vertical pass.
        for (y in 0 until h) {
            for (x in 0 until w) {
                var r = 0f; var g = 0f; var b = 0f; var a = 0f
                for (i in -radius..radius) {
                    val yy = (y + i).coerceIn(0, h - 1)
                    val c = tmp[yy * w + x]
                    val wt = weights[i + radius]
                    r += (c shr 16 and 0xFF) * wt
                    g += (c shr 8 and 0xFF) * wt
                    b += (c and 0xFF) * wt
                    a += (c ushr 24 and 0xFF) * wt
                }
                pixels[y * w + x] =
                    a.toInt() shl 24 or (r.toInt() shl 16) or (g.toInt() shl 8) or b.toInt()
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * Fast three-pass separable box blur, written in place into [src].
     * Three box passes approximate a Gaussian well enough for a frosted
     * backdrop, but each pass costs O(n) regardless of radius, unlike the
     * O(n * radius) [gaussianBlur]. [pixels] and [tmp] are caller-owned
     * scratch buffers so a per-frame blur allocates no arrays at all.
     */
    fun boxBlur(src: Bitmap, radius: Int, pixels: IntArray, tmp: IntArray): Bitmap {
        val source = if (src.config == Bitmap.Config.HARDWARE) {
            src.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            src
        }
        val w = source.width
        val h = source.height
        val n = w * h
        require(pixels.size >= n && tmp.size >= n) {
            "boxBlur scratch buffers are too small"
        }
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val window = radius * 2 + 1

        fun pack(a: Int, r: Int, g: Int, b: Int): Int =
            (a shl 24) or (r shl 16) or (g shl 8) or b

        repeat(3) {
            // Horizontal pass.
            for (y in 0 until h) {
                val row = y * w
                var sr = 0
                var sg = 0
                var sb = 0
                var sa = 0
                for (i in -radius..radius) {
                    val c = pixels[row + i.coerceIn(0, w - 1)]
                    sr += (c shr 16) and 0xFF
                    sg += (c shr 8) and 0xFF
                    sb += c and 0xFF
                    sa += (c ushr 24) and 0xFF
                }
                tmp[row] = pack(sa / window, sr / window, sg / window, sb / window)
                for (x in 1 until w) {
                    val add = pixels[row + (x + radius).coerceIn(0, w - 1)]
                    val sub = pixels[row + (x - radius - 1).coerceIn(0, w - 1)]
                    sr += ((add shr 16) and 0xFF) - ((sub shr 16) and 0xFF)
                    sg += ((add shr 8) and 0xFF) - ((sub shr 8) and 0xFF)
                    sb += (add and 0xFF) - (sub and 0xFF)
                    sa += ((add ushr 24) and 0xFF) - ((sub ushr 24) and 0xFF)
                    tmp[row + x] = pack(sa / window, sr / window, sg / window, sb / window)
                }
            }

            // Vertical pass.
            for (x in 0 until w) {
                var sr = 0
                var sg = 0
                var sb = 0
                var sa = 0
                for (i in -radius..radius) {
                    val c = tmp[i.coerceIn(0, h - 1) * w + x]
                    sr += (c shr 16) and 0xFF
                    sg += (c shr 8) and 0xFF
                    sb += c and 0xFF
                    sa += (c ushr 24) and 0xFF
                }
                pixels[x] = pack(sa / window, sr / window, sg / window, sb / window)
                for (y in 1 until h) {
                    val add = tmp[(y + radius).coerceIn(0, h - 1) * w + x]
                    val sub = tmp[(y - radius - 1).coerceIn(0, h - 1) * w + x]
                    sr += ((add shr 16) and 0xFF) - ((sub shr 16) and 0xFF)
                    sg += ((add shr 8) and 0xFF) - ((sub shr 8) and 0xFF)
                    sb += (add and 0xFF) - (sub and 0xFF)
                    sa += ((add ushr 24) and 0xFF) - ((sub ushr 24) and 0xFF)
                    pixels[y * w + x] = pack(sa / window, sr / window, sg / window, sb / window)
                }
            }
        }

        source.setPixels(pixels, 0, w, 0, 0, w, h)
        return source
    }
}
