package com.egadwys.hishoot.editor

import org.json.JSONObject

/** Titik sudut dalam piksel gambar, dihitung dari pojok kiri-atas. */
data class Pt(val x: Int, val y: Int)

val CORNER_NAMES = listOf("left_top", "right_top", "right_bottom", "left_bottom")
val CORNER_TAGS = listOf("LT", "RT", "RB", "LB")

private val KNOWN_KEYS = buildSet {
    addAll(listOf("name", "author", "template_width", "template_height", "installed_at"))
    CORNER_NAMES.forEach { add(it + "_x"); add(it + "_y") }
}

/**
 * Isi template.json. Field di luar skema (extra) dipertahankan saat dibuka dan disimpan ulang.
 * Urutan sudut searah jarum jam: LT, RT, RB, LB.
 */
data class Template(
    val name: String = "template_baru",
    val author: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val installedAt: Long = System.currentTimeMillis(),
    val corners: List<Pt> = List(4) { Pt(0, 0) },
    val extra: Map<String, Any> = emptyMap(),
) {
    fun toJsonString(): String {
        val o = JSONObject()
        o.put("name", name)
        o.put("author", author)
        o.put("template_width", width)
        o.put("template_height", height)
        o.put("installed_at", installedAt)
        CORNER_NAMES.forEachIndexed { i, n ->
            o.put(n + "_x", corners[i].x)
            o.put(n + "_y", corners[i].y)
        }
        extra.forEach { (k, v) -> o.put(k, v) }
        // org.json meloloskan "/" menjadi "\/"; valid, tetapi dirapikan agar mudah dibaca.
        return o.toString(2).replace("\\/", "/")
    }

    fun withCorner(i: Int, p: Pt): Template =
        copy(corners = corners.toMutableList().also { it[i] = p })

    /** Peringatan validasi (daftar kosong berarti valid). Ukuran frame boleh null bila belum dimuat. */
    fun validate(frameW: Int?, frameH: Int?): List<String> {
        val w = mutableListOf<String>()
        corners.forEachIndexed { i, p ->
            if (p.x < 0 || p.y < 0 || p.x > width || p.y > height) {
                w += "${CORNER_TAGS[i]} berada di luar kanvas ${width}×${height}"
            }
        }
        val (lt, rt, rb, lb) = corners
        if (lt.x >= rt.x || lb.x >= rb.x || lt.y >= lb.y || rt.y >= rb.y) {
            w += "Urutan sudut janggal: LT harus kiri-atas, RT kanan-atas, RB kanan-bawah, LB kiri-bawah"
        }
        if (frameW != null && frameH != null && (frameW != width || frameH != height)) {
            w += "template_width/height tidak sama dengan ukuran frame.png (${frameW}×${frameH})"
        }
        return w
    }

    companion object {
        /** Melempar IllegalArgumentException / JSONException dengan pesan yang bisa ditampilkan. */
        fun fromJson(text: String): Template {
            val o = JSONObject(text)
            fun num(k: String): Int {
                require(o.has(k)) { "Field \"$k\" tidak ada" }
                val v = o.optDouble(k, Double.NaN)
                require(!v.isNaN() && !v.isInfinite()) { "Field \"$k\" harus angka" }
                return Math.round(v).toInt()
            }

            val corners = CORNER_NAMES.map { n -> Pt(num(n + "_x"), num(n + "_y")) }
            val extra = LinkedHashMap<String, Any>()
            for (k in o.keys()) if (k !in KNOWN_KEYS) extra[k] = o.get(k)

            return Template(
                name = o.optString("name", "template"),
                author = o.optString("author", ""),
                width = num("template_width"),
                height = num("template_height"),
                installedAt = o.optLong("installed_at", 0L).takeIf { it > 0 } ?: System.currentTimeMillis(),
                corners = corners,
                extra = extra,
            )
        }
    }
}
