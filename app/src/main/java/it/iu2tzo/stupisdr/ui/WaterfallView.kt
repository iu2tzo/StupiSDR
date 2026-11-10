package it.iu2tzo.stupisdr.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.iu2tzo.stupisdr.SdrEngine
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * Spettro + righello + cascata in un solo Canvas.
 * Gesti: sullo spettro (in alto) il cursore segue il dito; sulla cascata (in basso)
 * trascina = scorri, pizzica = zoom (un tocco sulla cascata non fa nulla). Triangoli gialli sulla scala sopra la
 * cascata = posizione dei bookmark.
 */
@Composable
fun WaterfallView(modifier: Modifier = Modifier) {
    val st by SdrEngine.state.collectAsState()
    val view by SdrEngine.view.collectAsState()
    val tick = SdrEngine.rowTick.collectAsState()
    val wf = SdrEngine.waterfall
    val curSt = rememberUpdatedState(st)
    val curView = rememberUpdatedState(view)
    var w by remember { mutableStateOf(1) }
    val measurer = rememberTextMeasurer()
    val cScale = MaterialTheme.colorScheme.onSurfaceVariant
    val cAccent = MaterialTheme.colorScheme.primary
    val cBand = MaterialTheme.colorScheme.tertiary

    fun xToFreq(x: Float): Double = curView.value.start + x.toDouble() / w * curView.value.span

    Box(modifier.clipToBounds()) {
        // Gesti: in alto (spettro) il cursore segue il dito; in basso (cascata) scorrimento e pizzico.
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().weight(SPEC_FRAC)
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { SdrEngine.tuneSnapped(xToFreq(it.x)) })
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { SdrEngine.tuneSnapped(xToFreq(it.x), final = false) },
                        onDrag = { c, _ -> c.consume(); SdrEngine.tuneSnapped(xToFreq(c.position.x), final = false) },
                        onDragEnd = { SdrEngine.tuneTo(curSt.value.freq) },
                    )
                })
            Box(Modifier.fillMaxWidth().weight(1f - SPEC_FRAC)
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val v = curView.value
                        if (v.span <= 0) return@detectTransformGestures
                        val fx = v.start + centroid.x.toDouble() / w * v.span
                        val newSpan = v.span / zoom
                        val newStart = fx - (centroid.x + pan.x).toDouble() / w * newSpan
                        SdrEngine.setView(newStart, newSpan)
                    }
                })
        }
        Canvas(Modifier.fillMaxSize()) {
            tick.value  // la sola lettura invalida il disegno a ogni riga, senza ricomporre
            w = size.width.toInt().coerceAtLeast(1)
            val s = curSt.value
            val v = curView.value
            val bmp = wf.bitmap
            drawRect(Color(0xFF05070C))
            if (bmp == null || v.span <= 0 || s.sampRate <= 0) return@Canvas

            val specH = size.height * SPEC_FRAC
            val rulerTop = specH                // la scala in frequenza; i triangoli dei bookmark stanno sulla scala stessa
            val rulerH = 22.sp.toPx()
            val wfTop = specH + rulerH
            val wfH = size.height - wfTop

            // ── cascata ──────────────────────────────────────────────────
            synchronized(wf.lock) {
                val img = bmp.asImageBitmap()
                val bw = bmp.width
                val srcX = (((v.start - s.profileMin) / s.sampRate) * bw).toInt().coerceIn(0, bw - 1)
                val srcW = ((v.span / s.sampRate) * bw).toInt().coerceIn(1, bw - srcX)
                val head = wf.head
                val h = wf.height
                val topRows = h - head
                val topPx = wfH * topRows / h
                drawImage(img, IntOffset(srcX, head), IntSize(srcW, topRows),
                    IntOffset(0, wfTop.toInt()), IntSize(size.width.toInt(), topPx.toInt().coerceAtLeast(1)),
                    filterQuality = FilterQuality.Low)
                if (head > 0) {
                    drawImage(img, IntOffset(srcX, 0), IntSize(srcW, head),
                        IntOffset(0, (wfTop + topPx).toInt()),
                        IntSize(size.width.toInt(), (wfH - topPx).toInt().coerceAtLeast(1)),
                        filterQuality = FilterQuality.Low)
                }

                // ── spettro ─────────────────────────────────────────────
                val spec = wf.spectrum
                if (spec.isNotEmpty()) {
                    val (lo, hi) = wf.levelRange()
                    val n = minOf(size.width.toInt(), 480)
                    val path = Path()
                    for (i in 0..n) {
                        val f0 = v.start + v.span * i / n
                        val f1 = v.start + v.span * (i + 1) / n
                        val b0 = (((f0 - s.profileMin) / s.sampRate) * spec.size).toInt().coerceIn(0, spec.size - 1)
                        val b1 = (((f1 - s.profileMin) / s.sampRate) * spec.size).toInt().coerceIn(b0, spec.size - 1)
                        var m = spec[b0]
                        for (b in b0 + 1..b1) if (spec[b] > m) m = spec[b]
                        val x = size.width * i / n
                        val y = specH * (1f - ((m - lo) / (hi - lo)).coerceIn(0f, 1f))
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    val fill = Path().apply { addPath(path); lineTo(size.width, specH); lineTo(0f, specH); close() }
                    drawPath(fill, Brush.verticalGradient(listOf(cAccent.copy(alpha = 0.35f), Color.Transparent), 0f, specH))
                    drawPath(path, cAccent, style = Stroke(width = 1.6.dp.toPx()))
                }
            }

            // ── righello ─────────────────────────────────────────────────
            drawRect(Color(0xFF0B0F18), Offset(0f, specH), androidx.compose.ui.geometry.Size(size.width, rulerH))
            // scala graduata appoggiata alla cascata: tacche piccole ogni step/5, tacche grandi con etichetta ogni step
            val step = niceStep(v.span / 6)
            val minor = step / 5
            val style = TextStyle(color = cScale, fontSize = 10.sp)
            val tickCol = cScale.copy(alpha = 0.9f)
            var m = ceilTo(v.start, minor)
            while (m < v.start + v.span) {
                val x = ((m - v.start) / v.span * size.width).toFloat()
                val isMajor = Math.abs(m / step - Math.rint(m / step)) < 1e-6
                drawLine(tickCol, Offset(x, wfTop), Offset(x, wfTop - (if (isMajor) 9.sp.toPx() else 4.sp.toPx())),
                    if (isMajor) 1.8f else 1f)
                if (isMajor) {
                    val tl = measurer.measure(tickLabel(m, step), style)
                    drawText(tl, topLeft = Offset((x - tl.size.width / 2f).coerceIn(0f, size.width - tl.size.width),
                        rulerTop + 1.sp.toPx()))
                }
                m += minor
            }
            drawLine(tickCol, Offset(0f, wfTop), Offset(size.width, wfTop), 1f)

            // ── bookmark: triangoli gialli sulla scala, un po' più bassi delle tacche grandi (9 sp) ───
            val yellow = Color(0xFFFFD600)
            val triW = 5.dp.toPx()
            val triH = 7.sp.toPx()
            for (b in s.bookmarks) {
                if (b.freq < v.start || b.freq > v.start + v.span) continue
                val bx = ((b.freq - v.start) / v.span * size.width).toFloat()
                drawPath(Path().apply {
                    moveTo(bx - triW, wfTop - triH); lineTo(bx + triW, wfTop - triH); lineTo(bx, wfTop); close()
                }, yellow)
            }

            // ── banda passante e frequenza sintonizzata ──────────────────
            val fx = ((s.freq - v.start) / v.span * size.width).toFloat()
            val x0 = (((s.freq + s.lowCut) - v.start) / v.span * size.width).toFloat()
            val x1 = (((s.freq + s.highCut) - v.start) / v.span * size.width).toFloat()
            drawRect(cBand.copy(alpha = 0.22f), Offset(x0, 0f),
                androidx.compose.ui.geometry.Size((x1 - x0).coerceAtLeast(2f), size.height))
            drawLine(cBand, Offset(fx, 0f), Offset(fx, size.height), 2.dp.toPx())
        }
    }
}

private const val SPEC_FRAC = 0.24f

private fun niceStep(raw: Double): Double {
    val p = 10.0.pow(floor(log10(raw)))
    val m = raw / p
    return p * when { m <= 1 -> 1.0; m <= 2 -> 2.0; m <= 5 -> 5.0; else -> 10.0 }
}

private fun ceilTo(x: Double, step: Double) = kotlin.math.ceil(x / step) * step

private fun tickLabel(f: Double, step: Double): String = when {
    step >= 1e6 -> String.format("%.0f M", f / 1e6)
    step >= 1e3 -> String.format("%.${if (step >= 1e5) 1 else 3}f", f / 1e6)
    else -> String.format("%.4f", f / 1e6)
}
