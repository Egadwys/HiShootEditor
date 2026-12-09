package com.egadwys.hishoot.editor

import android.graphics.Bitmap

class Detection(
    val source: String,
    val x0: Int, val y0: Int, val x1: Int, val y1: Int,
    /** Empat titik ekstrem diagonal (LT, RT, RB, LB) untuk mode miring; null bila tidak tersedia. */
    val tilt: List<Pt>?,
) {
    fun boxCorners(): List<Pt> = listOf(Pt(x0, y0), Pt(x1, y0), Pt(x1, y1), Pt(x0, y1))
}

/** Mencari lubang layar transparan yang tertutup bezel pada frame.png. */
object CornerDetector {
    private const val ALPHA_HOLE = 16
    private const val ALPHA_GLARE = 8

    fun detect(frame: Bitmap, glare: Bitmap?): Detection {
        val w = frame.width
        val h = frame.height
        val n = w * h
        val px = IntArray(n)
        frame.getPixels(px, 0, w, 0, 0, w, h)

        val seen = BooleanArray(n)
        val stack = IntArray(n)
        var best: Detection? = null
        var bestArea = 0

        for (s in 0 until n) {
            if (seen[s] || (px[s] ushr 24) > ALPHA_HOLE) continue

            var sp = 0
            stack[sp++] = s
            seen[s] = true
            var area = 0
            var border = false
            var x0 = w; var y0 = h; var x1 = 0; var y1 = 0
            // ekstrem diagonal: min(x+y)=LT, max(x-y)=RT, max(x+y)=RB, min(x-y)=LB
            val ext = intArrayOf(Int.MAX_VALUE, Int.MIN_VALUE, Int.MIN_VALUE, Int.MAX_VALUE)
            val tp = Array(4) { Pt(0, 0) }

            while (sp > 0) {
                val p = stack[--sp]
                val x = p % w
                val y = p / w
                area++
                if (x == 0 || y == 0 || x == w - 1 || y == h - 1) border = true
                if (x < x0) x0 = x
                if (x > x1) x1 = x
                if (y < y0) y0 = y
                if (y > y1) y1 = y
                val a = x + y
                val d = x - y
                if (a < ext[0]) { ext[0] = a; tp[0] = Pt(x, y) }
                if (d > ext[1]) { ext[1] = d; tp[1] = Pt(x, y) }
                if (a > ext[2]) { ext[2] = a; tp[2] = Pt(x, y) }
                if (d < ext[3]) { ext[3] = d; tp[3] = Pt(x, y) }

                if (x > 0) { val q = p - 1; if (!seen[q] && (px[q] ushr 24) <= ALPHA_HOLE) { seen[q] = true; stack[sp++] = q } }
                if (x < w - 1) { val q = p + 1; if (!seen[q] && (px[q] ushr 24) <= ALPHA_HOLE) { seen[q] = true; stack[sp++] = q } }
                if (y > 0) { val q = p - w; if (!seen[q] && (px[q] ushr 24) <= ALPHA_HOLE) { seen[q] = true; stack[sp++] = q } }
                if (y < h - 1) { val q = p + w; if (!seen[q] && (px[q] ushr 24) <= ALPHA_HOLE) { seen[q] = true; stack[sp++] = q } }
            }

            if (!border && area > bestArea) {
                bestArea = area
                best = Detection("lubang transparan di frame", x0, y0, x1 + 1, y1 + 1, tp.toList())
            }
        }

        if (best != null && bestArea > w.toLong() * h * 0.02) return best

        // Cadangan: batas alpha glare.png
        if (glare != null) {
            val g = if (glare.width == w && glare.height == h) glare
                    else Bitmap.createScaledBitmap(glare, w, h, true)
            val gp = IntArray(n)
            g.getPixels(gp, 0, w, 0, 0, w, h)
            var gx0 = w; var gy0 = h; var gx1 = 0; var gy1 = 0
            for (i in 0 until n) {
                if ((gp[i] ushr 24) > ALPHA_GLARE) {
                    val x = i % w
                    val y = i / w
                    if (x < gx0) gx0 = x
                    if (x > gx1) gx1 = x
                    if (y < gy0) gy0 = y
                    if (y > gy1) gy1 = y
                }
            }
            if (gx1 > gx0) return Detection("batas alpha glare.png", gx0, gy0, gx1 + 1, gy1 + 1, null)
        }

        throw IllegalStateException(
            "Lubang layar tidak ditemukan. Pastikan area layar di frame.png transparan dan tertutup bezel."
        )
    }
}
