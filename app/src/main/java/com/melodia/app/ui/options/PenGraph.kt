package com.melodia.app.ui.options

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.melodia.app.audio.EQ_MAX_DB
import com.melodia.app.audio.EQ_MIN_DB
import com.melodia.app.audio.EqBand
import com.melodia.app.audio.EqMath
import com.melodia.app.audio.EqSettings
import com.melodia.app.audio.PenKind
import com.melodia.app.audio.PenPoint
import com.melodia.app.ui.components.accentColor
import com.melodia.app.ui.theme.Outfit
import com.melodia.app.ui.theme.ink
import com.melodia.app.ui.theme.inverse
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

private fun handleOffset(p: PenPoint, out: Boolean, w: Float, h: Float): Offset {
    val dx = if (out) p.outDx else p.inDx
    val dy = if (out) p.outDy else p.inDy
    val f = p.freqHz * 2f.pow(dx)
    return Offset(freqToX(f, w), gainToY(p.gainDb + dy, h))
}

private fun yToDbRaw(y: Float, h: Float): Float = EQ_MIN_DB + (1f - y / h) * (EQ_MAX_DB - EQ_MIN_DB)

/**
 * Ecualizador con pluma (como en Illustrator): se toca la gráfica para poner puntos y la línea pasa por ellos.
 * Del punto elegido salen sus manijas; arrastrándolas se curva la línea.
 */
@Composable
fun PenGraph(
    settings: EqSettings,
    selected: Int,
    onSelect: (Int) -> Unit,
    onAdd: (freqHz: Float, gainDb: Float) -> Unit,
    onMove: (index: Int, freqHz: Float, gainDb: Float) -> Unit,
    onHandle: (index: Int, out: Boolean, dxOct: Float, dyDb: Float) -> Unit,
    modifier: Modifier = Modifier,
    scrollX: () -> Int = { 0 },
    power: () -> Float = { 1f },
    fitted: List<EqBand>? = null
) {
    val accent = accentColor
    val inkC = ink
    val inverseC = inverse
    val measurer = rememberTextMeasurer()
    val labelStyle = remember(inkC) { TextStyle(fontFamily = Outfit, fontSize = 10.sp, color = inkC.copy(alpha = 0.45f)) }
    val current by rememberUpdatedState(settings)
    val sel by rememberUpdatedState(selected)
    val selectCb by rememberUpdatedState(onSelect)
    val addCb by rememberUpdatedState(onAdd)
    val moveCb by rememberUpdatedState(onMove)
    val handleCb by rememberUpdatedState(onHandle)

    val curve = remember(settings.pen) { EqMath.penCurve(settings.pen, FREQS) }
    val real = remember(fitted, settings.preampDb) {
        fitted?.let { f -> EqMath.cascadeCurve(f, FREQS).also { c -> for (i in c.indices) c[i] += settings.preampDb } }
    }

    Canvas(
        modifier
            .pointerInput(Unit) {
                detectTapGestures { o ->
                    val w = size.width.toFloat(); val h = size.height.toFloat()
                    val i = nearestPoint(current.pen, o, w, h, 30.dp.toPx())
                    if (i >= 0) selectCb(i) else addCb(xToFreq(o.x, w), yToGain(o.y, h))
                }
            }
            .pointerInput(Unit) {
                // Arrastra una manija del punto elegido, o un punto. Si no hay nada cerca, la gráfica se desliza.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat(); val h = size.height.toFloat()
                    val pen = current.pen
                    val s = sel
                    var handle: Boolean? = null
                    val sp = pen.getOrNull(s)
                    if (sp != null && sp.kind != PenKind.CORNER) {
                        val r = 26.dp.toPx()
                        if ((handleOffset(sp, true, w, h) - down.position).getDistance() < r) handle = true
                        else if ((handleOffset(sp, false, w, h) - down.position).getDistance() < r) handle = false
                    }
                    val i = if (handle != null) s else nearestPoint(pen, down.position, w, h, 30.dp.toPx())
                    if (i < 0) return@awaitEachGesture
                    if (handle == null) selectCb(i)
                    drag(down.id) { change ->
                        change.consume()
                        val x = change.position.x.coerceIn(0f, w)
                        val y = change.position.y
                        val p = current.pen.getOrNull(i) ?: return@drag
                        if (handle != null) {
                            val dx = (ln(xToFreq(x, w) / p.freqHz) / ln(2f))
                            val dy = yToDbRaw(y, h) - p.gainDb
                            handleCb(i, handle, dx, dy)
                        } else {
                            moveCb(i, xToFreq(x, w), yToGain(y.coerceIn(0f, h), h))
                        }
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height

        // Cuadrícula (igual que la paramétrica)
        for (db in listOf(-20f, -10f, 0f, 10f, 20f)) {
            val y = gainToY(db, h)
            drawLine(
                inkC.copy(alpha = if (db == 0f) 0.28f else 0.08f), Offset(0f, y), Offset(w, y),
                strokeWidth = if (db == 0f) 1.5.dp.toPx() else 1.dp.toPx()
            )
            drawText(
                textMeasurer = measurer, text = if (db > 0f) "+${db.toInt()}" else "${db.toInt()}", style = labelStyle,
                topLeft = Offset(scrollX() + 6.dp.toPx(), (y + 2.dp.toPx()).coerceAtMost(h - 14.dp.toPx()))
            )
        }
        for (f in listOf(50f, 100f, 200f, 500f, 1000f, 2000f, 5000f, 10000f)) {
            val x = freqToX(f, w)
            val major = f == 100f || f == 1000f || f == 10000f
            drawLine(inkC.copy(alpha = if (major) 0.12f else 0.05f), Offset(x, 0f), Offset(x, h), strokeWidth = 1.dp.toPx())
            val label = when (f) {
                50f -> "50"; 100f -> "100 Hz"; 200f -> "200"; 500f -> "500"
                1000f -> "1 kHz"; 2000f -> "2k"; 5000f -> "5k"; else -> "10 kHz"
            }
            drawText(textMeasurer = measurer, text = label, style = labelStyle, topLeft = Offset(x + 4.dp.toPx(), h - 16.dp.toPx()))
        }

        // Línea dibujada
        val pre = settings.preampDb
        val line = Path()
        for (k in FREQS.indices) {
            val x = k / (FREQS.size - 1f) * w
            val y = gainToY(((curve[k].toFloat() + pre) * power()).coerceIn(EQ_MIN_DB, EQ_MAX_DB), h)
            if (k == 0) line.moveTo(x, y) else line.lineTo(x, y)
        }
        val zeroY = gainToY(0f, h)
        val fill = Path().apply { addPath(line); lineTo(w, zeroY); lineTo(0f, zeroY); close() }
        drawPath(fill, Brush.verticalGradient(listOf(accent.copy(alpha = 0.45f), accent.copy(alpha = 0.03f)), startY = 0f, endY = h))
        drawPath(line, accent, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawRealCurve(real, power(), inkC)

        // Manijas del punto elegido
        val sp = settings.pen.getOrNull(selected)
        if (sp != null && sp.kind != PenKind.CORNER) {
            val c = Offset(freqToX(sp.freqHz, w), gainToY(sp.gainDb, h))
            for (out in listOf(false, true)) {
                val hp = handleOffset(sp, out, w, h)
                drawLine(inkC.copy(alpha = 0.6f), c, hp, strokeWidth = 1.5.dp.toPx())
                drawCircle(inverseC, 6.dp.toPx(), hp)
                drawCircle(accent, 6.dp.toPx(), hp, style = Stroke(2.dp.toPx()))
            }
        }

        // Puntos ancla: cuadrado = esquina, círculo = suave, rombo = libre
        settings.pen.forEachIndexed { i, p ->
            val c = Offset(freqToX(p.freqHz, w), gainToY(p.gainDb, h))
            val isSel = i == selected
            val r = if (isSel) 8.dp.toPx() else 6.dp.toPx()
            if (isSel) drawCircle(accent.copy(alpha = 0.28f), 20.dp.toPx(), c)
            val fillC = if (isSel) inkC else accent
            when (p.kind) {
                PenKind.CORNER -> drawRect(fillC, topLeft = Offset(c.x - r, c.y - r), size = androidx.compose.ui.geometry.Size(2 * r, 2 * r))
                PenKind.SMOOTH -> drawCircle(fillC, r, c)
                PenKind.FREE -> drawPath(
                    Path().apply { moveTo(c.x, c.y - r * 1.25f); lineTo(c.x + r * 1.25f, c.y); lineTo(c.x, c.y + r * 1.25f); lineTo(c.x - r * 1.25f, c.y); close() },
                    fillC
                )
            }
            drawCircle(inverseC, if (isSel) 3.dp.toPx() else 2.dp.toPx(), c)
        }
    }
}

private fun nearestPoint(pen: List<PenPoint>, o: Offset, w: Float, h: Float, maxDist: Float): Int {
    var best = -1
    var bestD = maxDist
    for (i in pen.indices) {
        val dx = freqToX(pen[i].freqHz, w) - o.x
        val dy = gainToY(pen[i].gainDb, h) - o.y
        val d = sqrt(dx * dx + dy * dy)
        if (d < bestD) { bestD = d; best = i }
    }
    return best
}
