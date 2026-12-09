package com.egadwys.hishoot.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import java.io.ByteArrayOutputStream

/**
 * Menyusun lapisan template. Screenshot dipetakan ke empat sudut dengan transformasi perspektif
 * native (Matrix.setPolyToPoly), jadi tidak perlu mesh segitiga seperti versi web.
 * Urutan lapisan: shadow, screenshot, frame, glare.
 */
object Compositor {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }

    private fun shotMatrix(shot: Bitmap, c: List<Pt>): Matrix? {
        val w = shot.width.toFloat()
        val h = shot.height.toFloat()
        val src = floatArrayOf(0f, 0f, w, 0f, w, h, 0f, h)
        val dst = floatArrayOf(
            c[0].x.toFloat(), c[0].y.toFloat(),
            c[1].x.toFloat(), c[1].y.toFloat(),
            c[2].x.toFloat(), c[2].y.toFloat(),
            c[3].x.toFloat(), c[3].y.toFloat(),
        )
        val m = Matrix()
        return if (m.setPolyToPoly(src, 0, dst, 0, 4)) m else null // false bila sudut menyatu/segaris
    }

    fun drawShot(canvas: Canvas, shot: Bitmap, corners: List<Pt>) {
        shotMatrix(shot, corners)?.let { canvas.drawBitmap(shot, it, paint) }
    }

    /** Lapisan yang null dilewati (dipakai juga untuk menyembunyikan lapisan lewat toggle). */
    fun drawScene(
        canvas: Canvas,
        corners: List<Pt>,
        shadow: Bitmap?,
        shot: Bitmap?,
        frame: Bitmap?,
        glare: Bitmap?,
    ) {
        shadow?.let { canvas.drawBitmap(it, 0f, 0f, paint) }
        shot?.let { drawShot(canvas, it, corners) }
        frame?.let { canvas.drawBitmap(it, 0f, 0f, paint) }
        glare?.let { canvas.drawBitmap(it, 0f, 0f, paint) }
    }

    /** preview.png: komposit penuh. Tanpa screenshot, layar diisi gradasi uji. */
    fun makePreview(
        t: Template,
        frame: Bitmap,
        glare: Bitmap?,
        shadow: Bitmap?,
        shot: Bitmap?,
    ): Bitmap {
        val bmp = Bitmap.createBitmap(t.width, t.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        shadow?.let { c.drawBitmap(it, 0f, 0f, paint) }
        if (shot != null) {
            drawShot(c, shot, t.corners)
        } else {
            val p = t.corners
            val g = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    p[0].x.toFloat(), p[0].y.toFloat(), p[2].x.toFloat(), p[2].y.toFloat(),
                    intArrayOf(0xFFC0392B.toInt(), 0xFF2C3E50.toInt(), 0xFF16A085.toInt()),
                    floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
                )
            }
            val path = Path().apply {
                moveTo(p[0].x.toFloat(), p[0].y.toFloat())
                for (i in 1..3) lineTo(p[i].x.toFloat(), p[i].y.toFloat())
                close()
            }
            c.drawPath(path, g)
        }
        c.drawBitmap(frame, 0f, 0f, paint)
        glare?.let { c.drawBitmap(it, 0f, 0f, paint) }
        return bmp
    }

    fun toPng(bmp: Bitmap): ByteArray {
        val bos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
        return bos.toByteArray()
    }

    fun emptyPng(w: Int, h: Int): ByteArray {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        return try { toPng(b) } finally { b.recycle() }
    }
}
