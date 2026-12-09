package com.egadwys.hishoot.editor

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import kotlin.math.min

enum class OpenTarget { HTZ, FRAME, SHOT, LAYER_FRAME, LAYER_GLARE, LAYER_SHADOW }
enum class SaveKind { HTZ, JSON }
enum class DetectMode { BBOX, TILT }
enum class MsgKind { NORMAL, OK, WARN, ERR }

data class UiMsg(val text: String, val kind: MsgKind = MsgKind.NORMAL)

/** PNG asli (disimpan apa adanya untuk ekspor) beserta hasil decode untuk ditampilkan. */
class Layer(val bytes: ByteArray, val bitmap: Bitmap)

data class LayerFlags(
    val frame: Boolean = true,
    val glare: Boolean = true,
    val shadow: Boolean = true,
    val shot: Boolean = true,
    val guides: Boolean = true,
)

class StudioViewModel(app: Application) : AndroidViewModel(app) {

    private val resolver get() = getApplication<Application>().contentResolver
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    // ---- pengaturan ----
    var themeMode by mutableStateOf(
        runCatching { ThemeMode.valueOf(prefs.getString("theme", null) ?: "AUTO") }
            .getOrDefault(ThemeMode.AUTO)
    )
        private set

    fun selectTheme(m: ThemeMode) {
        themeMode = m
        prefs.edit().putString("theme", m.name).apply()
    }

    // ---- data template & gambar ----
    var template by mutableStateOf(Template())
        private set
    var frame by mutableStateOf<Layer?>(null)
        private set
    var glare by mutableStateOf<Layer?>(null)
        private set
    var shadow by mutableStateOf<Layer?>(null)
        private set
    var shot by mutableStateOf<Bitmap?>(null)
        private set
    /** Ukuran preview.png dari paket yang dibuka (null bila belum ada; dibuat otomatis saat ekspor). */
    var previewSize by mutableStateOf<Int?>(null)
        private set
    var isSample by mutableStateOf(true)
        private set
    var busy by mutableStateOf(false)
        private set

    // ---- UI ----
    var sel by mutableStateOf(0)
        private set
    var step by mutableStateOf(1)
        private set
    var detectMode by mutableStateOf(DetectMode.BBOX)
    var layers by mutableStateOf(LayerFlags())
        private set
    var jsonDraft by mutableStateOf<String?>(null)
        private set
    var detMsg by mutableStateOf<UiMsg?>(null)
        private set
    var jsonMsg by mutableStateOf(UiMsg("Perubahan di tab lain otomatis memperbarui kotak ini."))
        private set
    var expMsg by mutableStateOf<UiMsg?>(null)
        private set

    val jsonText: String get() = jsonDraft ?: template.toJsonString()

    // ---- viewport kanvas ----
    var canvasSize by mutableStateOf(IntSize.Zero)
    private var viewScale by mutableStateOf<Float?>(null) // null = fit
    private var viewOffset by mutableStateOf<Offset?>(null)

    var pendingOpen: OpenTarget = OpenTarget.HTZ
    private var pendingSave: SaveKind? = null

    init {
        viewModelScope.launch {
            val (fb, fbytes, sh) = withContext(Dispatchers.Default) {
                val f = Sample.frame()
                Triple(f, Compositor.toPng(f), Sample.shot())
            }
            // Jangan menimpa bila pengguna sudah sempat memuat berkas sendiri.
            if (frame == null) {
                frame = Layer(fbytes, fb)
                shot = sh
                template = Template(
                    name = Sample.NAME, width = Sample.W, height = Sample.H, corners = Sample.CORNERS,
                )
            }
        }
    }

    // ================= viewport =================

    /** Skala efektif (piksel layar per piksel gambar) dan offset kiri-atas gambar di layar. */
    fun viewport(): Pair<Float, Offset> {
        val cw = canvasSize.width.toFloat()
        val ch = canvasSize.height.toFloat()
        val t = template
        if (t.width <= 0 || t.height <= 0 || cw <= 0f || ch <= 0f) return 1f to Offset.Zero
        val s = viewScale
        val o = viewOffset
        if (s != null && o != null) return s to o
        val fit = min(cw / t.width, ch / t.height)
        return fit to Offset((cw - t.width * fit) / 2f, (ch - t.height * fit) / 2f)
    }

    /** Zoom [zoom] dan geser [pan] dengan titik [centroid] (koordinat layar) tetap di tempatnya. */
    fun transformView(zoom: Float, pan: Offset, centroid: Offset) {
        val (s, o) = viewport()
        val ns = (s * zoom).coerceIn(0.02f, 6f)
        val k = ns / s
        viewScale = ns
        viewOffset = centroid - (centroid - o) * k + pan
    }

    fun zoomBy(factor: Float) {
        val c = Offset(canvasSize.width / 2f, canvasSize.height / 2f)
        transformView(factor, Offset.Zero, c)
    }

    fun zoomFit() {
        viewScale = null
        viewOffset = null
    }

    // ================= sudut =================

    fun select(i: Int) { sel = i }

    fun moveCorner(i: Int, x: Float, y: Float) {
        val t = template
        val nx = Math.round(x).coerceIn(0, t.width)
        val ny = Math.round(y).coerceIn(0, t.height)
        template = t.withCorner(i, Pt(nx, ny))
        cornersEdited()
    }

    fun setCorner(i: Int, x: Int? = null, y: Int? = null) {
        val p = template.corners[i]
        template = template.withCorner(i, Pt(x ?: p.x, y ?: p.y))
        sel = i
        cornersEdited()
    }

    fun nudge(dx: Int, dy: Int) {
        val p = template.corners[sel]
        template = template.withCorner(sel, Pt(p.x + dx * step, p.y + dy * step))
        cornersEdited()
    }

    fun cycleStep() { step = when (step) { 1 -> 5; 5 -> 20; else -> 1 } }

    fun snapRect() {
        val c = template.corners
        val x0 = c.minOf { it.x }; val x1 = c.maxOf { it.x }
        val y0 = c.minOf { it.y }; val y1 = c.maxOf { it.y }
        template = template.copy(corners = listOf(Pt(x0, y0), Pt(x1, y0), Pt(x1, y1), Pt(x0, y1)))
        cornersEdited()
    }

    private fun cornersEdited() {
        detMsg = null // pesan hasil deteksi tidak relevan lagi setelah sudut diubah
    }

    fun validation(): List<String> =
        template.validate(frame?.bitmap?.width, frame?.bitmap?.height)

    // ================= info =================

    fun setName(v: String) { template = template.copy(name = v) }
    fun setAuthor(v: String) { template = template.copy(author = v) }
    fun setSize(w: Int? = null, h: Int? = null) {
        template = template.copy(
            width = w?.takeIf { it > 0 } ?: template.width,
            height = h?.takeIf { it > 0 } ?: template.height,
        )
    }

    fun toggleLayer(key: String) {
        val l = layers
        layers = when (key) {
            "frame" -> l.copy(frame = !l.frame)
            "glare" -> l.copy(glare = !l.glare)
            "shadow" -> l.copy(shadow = !l.shadow)
            "shot" -> l.copy(shot = !l.shot)
            else -> l.copy(guides = !l.guides)
        }
    }

    // ================= deteksi =================

    fun detect() {
        val f = frame
        if (f == null) {
            detMsg = UiMsg("Muat frame.png dulu", MsgKind.ERR)
            return
        }
        val g = glare?.bitmap
        viewModelScope.launch {
            busy = true
            detMsg = UiMsg("Mendeteksi sudut layar…")
            try {
                val r = withContext(Dispatchers.Default) { CornerDetector.detect(f.bitmap, g) }
                val tilt = detectMode == DetectMode.TILT && r.tilt != null
                template = template.copy(corners = if (tilt) r.tilt!! else r.boxCorners())
                detMsg = UiMsg(
                    "Terdeteksi dari ${r.source}: ${r.x0},${r.y0} sampai ${r.x1},${r.y1}" +
                        (if (tilt) " (mode miring)" else "") + ". Sesuaikan jika perlu.",
                    MsgKind.OK,
                )
            } catch (e: Throwable) {
                detMsg = UiMsg(e.message ?: "Deteksi gagal", MsgKind.ERR)
            } finally {
                busy = false
            }
        }
    }

    // ================= JSON =================

    fun onJsonEdit(text: String) {
        jsonDraft = text
        jsonMsg = UiMsg("Ada perubahan belum diterapkan.", MsgKind.WARN)
    }

    fun applyJson() {
        try {
            template = Template.fromJson(jsonText)
            jsonDraft = null
            jsonMsg = UiMsg("JSON diterapkan.", MsgKind.OK)
        } catch (e: Exception) {
            jsonMsg = UiMsg("JSON tidak valid: ${e.message}", MsgKind.ERR)
        }
    }

    fun formatJson() {
        try {
            jsonDraft = JSONObject(jsonText).toString(2).replace("\\/", "/")
        } catch (e: Exception) {
            jsonMsg = UiMsg("JSON tidak valid: ${e.message}", MsgKind.ERR)
        }
    }

    fun jsonCopied() { jsonMsg = UiMsg("Disalin.", MsgKind.OK) }

    // ================= buka berkas =================

    private fun readBytes(uri: Uri): ByteArray =
        resolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IOException("Berkas tidak bisa dibaca")

    private fun decode(bytes: ByteArray): Bitmap =
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: throw IOException("Gambar tidak bisa dibaca")

    private fun displayName(uri: Uri): String? =
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()

    fun onPicked(uri: Uri) {
        val target = pendingOpen
        viewModelScope.launch {
            busy = true
            try {
                when (target) {
                    OpenTarget.HTZ -> openHtz(uri)
                    OpenTarget.FRAME -> openFrame(uri)
                    OpenTarget.SHOT -> {
                        shot = withContext(Dispatchers.IO) { decode(readBytes(uri)) }
                    }
                    OpenTarget.LAYER_FRAME, OpenTarget.LAYER_GLARE, OpenTarget.LAYER_SHADOW -> {
                        val layer = withContext(Dispatchers.IO) { readBytes(uri).let { Layer(it, decode(it)) } }
                        when (target) {
                            OpenTarget.LAYER_FRAME -> frame = layer
                            OpenTarget.LAYER_GLARE -> glare = layer
                            else -> shadow = layer
                        }
                    }
                }
            } catch (e: Throwable) {
                val m = UiMsg(e.message ?: e.toString(), MsgKind.ERR)
                if (target == OpenTarget.HTZ || target == OpenTarget.FRAME || target == OpenTarget.SHOT) detMsg = m
                else expMsg = m
            } finally {
                busy = false
            }
        }
    }

    private suspend fun openHtz(uri: Uri) {
        val name = displayName(uri) ?: "paket.htz"
        class Loaded(val t: Template, val f: Layer?, val g: Layer?, val s: Layer?, val prev: Int?, val names: String)

        val l = withContext(Dispatchers.IO) {
            val z = HtzIo.read(readBytes(uri))
            val tj = z["template.json"] ?: throw IOException("template.json tidak ada di dalam paket")
            val t = Template.fromJson(String(tj, Charsets.UTF_8))
            fun layer(n: String): Layer? = z[n]?.let { Layer(it, decode(it)) }
            Loaded(t, layer("frame.png"), layer("glare.png"), layer("shadow.png"), z["preview.png"]?.size,
                z.keys.joinToString(", "))
        }
        template = l.t
        frame = l.f
        glare = l.g
        shadow = l.s
        previewSize = l.prev
        isSample = false
        sel = 0
        jsonDraft = null
        zoomFit()
        detMsg = UiMsg("Dimuat: $name (${l.names})", MsgKind.OK)
    }

    private suspend fun openFrame(uri: Uri) {
        val name = displayName(uri)
        val layer = withContext(Dispatchers.IO) { readBytes(uri).let { Layer(it, decode(it)) } }
        val bw = layer.bitmap.width
        val bh = layer.bitmap.height
        var t = template.copy(width = bw, height = bh)
        if (isSample) {
            t = t.copy(corners = listOf(Pt(0, 0), Pt(bw, 0), Pt(bw, bh), Pt(0, bh)))
            if (t.name.isBlank() || t.name == Sample.NAME) {
                t = t.copy(name = (name ?: "template").substringBeforeLast('.'))
            }
            glare = null
            shadow = null
            isSample = false
        }
        frame = layer
        template = t
        zoomFit()
        detect()
    }

    // ================= simpan =================

    private fun safeName(): String =
        template.name.replace(Regex("[^\\p{L}\\p{N} ._-]"), "").trim().ifEmpty { "template" }

    /** Mengembalikan nama berkas default untuk dialog simpan, atau null bila belum bisa disimpan. */
    fun prepareSave(kind: SaveKind): String? {
        if (kind == SaveKind.HTZ && frame == null) {
            expMsg = UiMsg("frame.png belum dimuat", MsgKind.ERR)
            return null
        }
        pendingSave = kind
        return if (kind == SaveKind.HTZ) "${safeName()}.htz" else "template.json"
    }

    fun onSaveResult(uri: Uri?) {
        val kind = pendingSave
        pendingSave = null
        if (uri == null || kind == null) {
            expMsg = UiMsg("Penyimpanan dibatalkan.", MsgKind.WARN)
            return
        }
        viewModelScope.launch {
            busy = true
            try {
                val warnings = validation().filter { !it.startsWith("template_width") }
                val data: ByteArray
                if (kind == SaveKind.HTZ) {
                    val t = template.copy(installedAt = System.currentTimeMillis())
                    template = t
                    val f = frame ?: throw IOException("frame.png belum dimuat")
                    val gl = glare
                    val sh = shadow
                    val sot = shot
                    data = withContext(Dispatchers.Default) {
                        val empty by lazy { Compositor.emptyPng(t.width, t.height) }
                        val prev = Compositor.makePreview(t, f.bitmap, gl?.bitmap, sh?.bitmap, sot)
                        val prevBytes = try { Compositor.toPng(prev) } finally { prev.recycle() }
                        HtzIo.write(
                            listOf(
                                "template.json" to t.toJsonString().toByteArray(Charsets.UTF_8),
                                "frame.png" to f.bytes,
                                "glare.png" to (gl?.bytes ?: empty),
                                "shadow.png" to (sh?.bytes ?: empty),
                                "preview.png" to prevBytes,
                            )
                        )
                    }
                } else {
                    data = template.toJsonString().toByteArray(Charsets.UTF_8)
                }
                withContext(Dispatchers.IO) {
                    resolver.openOutputStream(uri, "wt")?.use { it.write(data) }
                        ?: throw IOException("Tujuan tidak bisa ditulis")
                }
                val what = if (kind == SaveKind.HTZ) "Paket .htz tersimpan" else "template.json tersimpan"
                expMsg = if (kind == SaveKind.HTZ && warnings.isNotEmpty())
                    UiMsg("$what. Peringatan: ${warnings.first()}", MsgKind.WARN)
                else UiMsg("$what.", MsgKind.OK)
            } catch (e: Throwable) {
                expMsg = UiMsg("Gagal menyimpan: ${e.message ?: e}", MsgKind.ERR)
            } finally {
                busy = false
            }
        }
    }
}