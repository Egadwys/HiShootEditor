package com.egadwys.hishoot.editor

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import kotlin.math.hypot

/**
 * Kanvas pratinjau + penanganan gestur:
 *  - sentuh dekat titik sudut lalu seret: memindahkan sudut;
 *  - sentuh di tempat lain: geser (1 jari) atau cubit untuk zoom (2 jari).
 */
@Composable
fun EditorCanvas(vm: StudioViewModel, modifier: Modifier = Modifier) {
    val handle = StudioColors.handle()
    val checkA = StudioColors.checkA()
    val checkB = StudioColors.checkB()

    val labelFill = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = android.graphics.Color.WHITE
        }
    }
    val labelStroke = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            style = Paint.Style.STROKE
            color = android.graphics.Color.argb(190, 0, 0, 0)
        }
    }

    Canvas(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { vm.canvasSize = it }
            .pointerInput(Unit) {
                val hitRadius = 44.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val (s0, o0) = vm.viewport()
                    val start = (down.position - o0) / s0

                    var best = -1
                    var bestDist = Float.MAX_VALUE
                    vm.template.corners.forEachIndexed { i, p ->
                        val d = hypot(p.x - start.x, p.y - start.y) * s0
                        if (d < bestDist) { bestDist = d; best = i }
                    }

                    if (best >= 0 && bestDist <= hitRadius) {
                        // --- seret titik sudut ---
                        vm.select(best)
                        down.consume()
                        do {
                            val ev = awaitPointerEvent(PointerEventPass.Main)
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (ch.pressed) {
                                val (s, o) = vm.viewport()
                                val ip = (ch.position - o) / s
                                vm.moveCorner(best, ip.x, ip.y)
                                ch.consume()
                            }
                        } while (ev.changes.any { it.pressed })
                    } else {
                        // --- geser / cubit-zoom ---
                        do {
                            val ev = awaitPointerEvent(PointerEventPass.Main)
                            val zoom = ev.calculateZoom()
                            val pan = ev.calculatePan()
                            if (zoom != 1f || pan != Offset.Zero) {
                                vm.transformView(zoom, pan, ev.calculateCentroid())
                                ev.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (ev.changes.any { it.pressed })
                    }
                }
            },
    ) {
        // papan catur transparansi
        drawRect(checkB)
        val cell = 20.dp.toPx()
        var yy = 0f
        var row = 0
        while (yy < size.height) {
            var xx = 0f
            var col = 0
            while (xx < size.width) {
                if ((row + col) % 2 == 0) drawRect(checkA, Offset(xx, yy), Size(cell, cell))
                xx += cell; col++
            }
            yy += cell; row++
        }

        val tpl = vm.template
        if (tpl.width <= 0 || tpl.height <= 0) return@Canvas
        val (s, o) = vm.viewport()
        val L = vm.layers

        drawIntoCanvas { c ->
            val nc = c.nativeCanvas
            nc.save()
            nc.translate(o.x, o.y)
            nc.scale(s, s)
            Compositor.drawScene(
                nc, tpl.corners,
                shadow = if (L.shadow) vm.shadow?.bitmap else null,
                shot = if (L.shot) vm.shot else null,
                frame = if (L.frame) vm.frame?.bitmap else null,
                glare = if (L.glare) vm.glare?.bitmap else null,
            )
            nc.restore()
        }

        if (L.guides) {
            val pts = tpl.corners.map { Offset(o.x + it.x * s, o.y + it.y * s) }
            val path = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 1..3) lineTo(pts[i].x, pts[i].y)
                close()
            }
            drawPath(
                path, handle,
                style = Stroke(
                    width = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
                ),
            )
            labelFill.textSize = 12.dp.toPx()
            labelStroke.textSize = 12.dp.toPx()
            labelStroke.strokeWidth = 3.dp.toPx()
            drawIntoCanvas { c ->
                pts.forEachIndexed { i, p ->
                    val selected = i == vm.sel
                    drawCircle(
                        if (selected) handle else handle.copy(alpha = 0.35f),
                        radius = (if (selected) 13 else 10).dp.toPx(), center = p,
                    )
                    drawCircle(Color.White, radius = (if (selected) 13 else 10).dp.toPx(), center = p,
                        style = Stroke(2.dp.toPx()))
                    val tx = p.x + (if (i == 1 || i == 2) -34 else 16).dp.toPx()
                    val ty = p.y + (if (i < 2) 26 else -14).dp.toPx()
                    c.nativeCanvas.drawText(CORNER_TAGS[i], tx, ty, labelStroke)
                    c.nativeCanvas.drawText(CORNER_TAGS[i], tx, ty, labelFill)
                }
            }
        }
    }
}

/** Lup 4x di sekitar sudut terpilih (menampilkan screenshot + frame). */
@Composable
fun Loupe(vm: StudioViewModel, modifier: Modifier = Modifier) {
    val handle = StudioColors.handle()
    Canvas(
        modifier = modifier
            .size(132.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        val tpl = vm.template
        if (tpl.width <= 0) return@Canvas
        val p = tpl.corners[vm.sel]
        val zoom = size.width / 66f // 66 piksel gambar selebar lup
        clipRect {
            drawIntoCanvas { c ->
                val nc = c.nativeCanvas
                nc.save()
                nc.translate(size.width / 2f, size.height / 2f)
                nc.scale(zoom, zoom)
                nc.translate(-p.x.toFloat(), -p.y.toFloat())
                Compositor.drawScene(
                    nc, tpl.corners,
                    shadow = null,
                    shot = if (vm.layers.shot) vm.shot else null,
                    frame = vm.frame?.bitmap,
                    glare = null,
                )
                nc.restore()
            }
        }
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = 11.dp.toPx()
        val sw = 1.5.dp.toPx()
        drawLine(handle, Offset(cx, cy - r), Offset(cx, cy + r), strokeWidth = sw)
        drawLine(handle, Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = sw)
    }
}
