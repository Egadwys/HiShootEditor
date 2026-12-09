package com.egadwys.hishoot.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface

/** Contoh bawaan yang digambar lewat kode (bukan aset berhak cipta). */
object Sample {
    const val NAME = "contoh_ponsel"
    const val W = 1080
    const val H = 1600
    val CORNERS = listOf(Pt(96, 96), Pt(984, 96), Pt(984, 1504), Pt(96, 1504))

    fun frame(): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        fun rr(l: Float, t: Float, w: Float, h: Float, r: Float) =
            c.drawRoundRect(RectF(l, t, l + w, t + h), r, r, p)

        p.color = 0xFF8F9AA0.toInt(); rr(40f, 40f, 1000f, 1520f, 110f)
        p.color = 0xFF1A1D20.toInt(); rr(52f, 52f, 976f, 1496f, 100f)
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) // lubang layar transparan
        rr(96f, 96f, 888f, 1408f, 64f)
        p.xfermode = null
        p.color = 0xFF0B0C0D.toInt()
        c.drawCircle(540f, 150f, 17f, p)
        return bmp
    }

    fun shot(): Bitmap {
        val w = 720
        val h = 1520
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            intArrayOf(0xFFFF7A45.toInt(), 0xFF7A2CFF.toInt(), 0xFF0AA5A0.toInt()),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null

        p.style = Paint.Style.STROKE
        p.strokeWidth = 6f
        p.color = 0xB3FFFFFF.toInt()
        c.drawRect(6f, 6f, w - 6f, h - 6f, p)
        return bmp
    }
}
