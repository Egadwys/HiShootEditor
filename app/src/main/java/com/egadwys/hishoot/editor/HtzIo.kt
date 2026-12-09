package com.egadwys.hishoot.editor

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Baca/tulis paket .htz (ZIP biasa) tanpa pustaka tambahan. */
object HtzIo {
    val FILES = listOf("template.json", "frame.png", "glare.png", "shadow.png", "preview.png")

    /** Mengembalikan peta nama-berkas -> isi. Folder di dalam ZIP diabaikan, hanya nama berkas dipakai. */
    fun read(bytes: ByteArray): Map<String, ByteArray> {
        val out = LinkedHashMap<String, ByteArray>()
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                while (true) {
                    val e = zis.nextEntry ?: break
                    if (e.isDirectory) continue
                    val name = e.name.substringAfterLast('/')
                    if (name.isEmpty() || name.contains("..")) continue
                    out[name] = zis.readBytes()
                }
            }
        } catch (e: java.util.zip.ZipException) {
            throw IOException("Bukan file ZIP/.htz yang valid")
        }
        if (out.isEmpty()) throw IOException("Bukan file ZIP/.htz yang valid")
        return out
    }

    fun write(files: List<Pair<String, ByteArray>>): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zos ->
            zos.setLevel(6)
            for ((name, data) in files) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(data)
                zos.closeEntry()
            }
        }
        return bos.toByteArray()
    }
}
