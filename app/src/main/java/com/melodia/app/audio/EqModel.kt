package com.melodia.app.audio

import androidx.annotation.StringRes
import com.melodia.app.R
import com.melodia.app.Str
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Puntos del ecualizador: de 0 a 7 (se empieza con 5). */
const val EQ_BANDS = 7
const val EQ_MIN_BANDS = 0
const val EQ_MIN_DB = -20f
const val EQ_MAX_DB = 20f
const val PREAMP_MIN_DB = -20f
const val PREAMP_MAX_DB = 20f
/** Volumen extra manual (después de la ganancia general). Puede saturar: lo decide quien usa la app. */
const val BOOST_MAX_DB = 20f
const val Q_MIN = 0.3f
const val Q_MAX = 8f
const val GRAPH_MIN_HZ = 20.0
const val GRAPH_MAX_HZ = 20000.0

/** Frecuencias con que empiezan los 5 puntos. */
val DEFAULT_FREQS = listOf(60f, 250f, 1000f, 4000f, 12000f)

/** Comportamiento de la curva de un punto. */
enum class FilterType(@StringRes val labelRes: Int, val usesGain: Boolean, val defaultQ: Float) {
    PEAK(R.string.ft_peak, true, 1.0f),
    LOW_SHELF(R.string.ft_low_shelf, true, 0.71f),
    HIGH_SHELF(R.string.ft_high_shelf, true, 0.71f),
    LOW_PASS(R.string.ft_low_pass, false, 0.71f),
    HIGH_PASS(R.string.ft_high_pass, false, 0.71f),
    BAND_PASS(R.string.ft_band_pass, false, 1.0f),
    NOTCH(R.string.ft_notch, false, 4.0f);

    /** Nombre en el idioma del dispositivo. */
    val label: String get() = Str.get(labelRes)
}

/**
 * Los nombres de los perfiles se guardan en español (son la "clave"); aquí se traducen
 * al mostrarlos. Los perfiles propios del usuario se muestran tal cual.
 */
fun presetLabel(key: String): String = when (key) {
    "Plano" -> Str.get(R.string.eqp_flat)
    "Graves potentes" -> Str.get(R.string.eqp_bass)
    "Agudos brillantes" -> Str.get(R.string.eqp_treble)
    "Vocal" -> Str.get(R.string.eqp_vocal)
    "Rock" -> Str.get(R.string.eqp_rock)
    "Electrónica" -> Str.get(R.string.eqp_electronic)
    "Acústico" -> Str.get(R.string.eqp_acoustic)
    "Nocturno" -> Str.get(R.string.eqp_night)
    "Personalizado" -> Str.get(R.string.eqp_custom)
    else -> key
}

/**
 * Cómo se combina un punto con la curva que ya forman los anteriores (como las capas de Photoshop).
 * El orden de los puntos importa: cada uno se aplica sobre el resultado de los que van antes.
 */
enum class BlendMode(@StringRes val labelRes: Int) {
    /** Suma su curva (lo de siempre). */
    ADD(R.string.bl_add),
    /** Resta su curva (la aplica invertida). */
    SUBTRACT(R.string.bl_sub),
    /** Amplifica o reduce lo que ya hay en su zona. */
    MULTIPLY(R.string.bl_mul),
    /** En su zona, la curva toma su nivel sin importar lo de debajo. */
    NORMAL(R.string.bl_normal),
    /** En su zona solo puede subir la curva hasta su nivel. */
    MAX(R.string.bl_max),
    /** En su zona solo puede bajar la curva hasta su nivel. */
    MIN(R.string.bl_min);

    val label: String get() = Str.get(labelRes)
}

/** Un punto del ecualizador: tipo de filtro, frecuencia, ganancia en dB y Q, más su mezcla y opacidad. */
data class EqBand(
    val freqHz: Float,
    val gainDb: Float,
    val q: Float,
    val type: FilterType = FilterType.PEAK,
    val blend: BlendMode = BlendMode.ADD,
    /** 0..1: cuánto se aplica este punto. */
    val opacity: Float = 1f
)

/** Forma de ecualizar: puntos paramétricos (campanas) o una línea dibujada con la pluma. */
enum class EqMode { PARAMETRIC, PEN }

/** Tipo de punto de la pluma (como en Illustrator). */
enum class PenKind(@StringRes val labelRes: Int) {
    /** Sin manijas: tramos rectos. */
    CORNER(R.string.pen_corner),
    /** Manijas simétricas: la línea pasa curva y suave. */
    SMOOTH(R.string.pen_smooth),
    /** Manijas independientes a cada lado. */
    FREE(R.string.pen_free);

    val label: String get() = Str.get(labelRes)
}

/**
 * Punto ancla de la pluma. Las manijas se guardan como desplazamiento desde el punto:
 * en octavas (horizontal) y en dB (vertical). La de entrada va hacia la izquierda, la de salida a la derecha.
 */
data class PenPoint(
    val freqHz: Float,
    val gainDb: Float,
    val kind: PenKind = PenKind.SMOOTH,
    val inDx: Float = -PEN_HANDLE_OCT,
    val inDy: Float = 0f,
    val outDx: Float = PEN_HANDLE_OCT,
    val outDy: Float = 0f
)

const val PEN_MAX_POINTS = 24
const val PEN_HANDLE_OCT = 0.6f
/** Filtros con que se imita una curva libre (o una mezcla que no es solo "sumar"). */
const val FIT_FILTERS = 18
/** Máximo de filtros que maneja el procesador de audio. */
const val MAX_FILTERS = 20

data class EqSettings(
    val enabled: Boolean = true,
    val preampDb: Float = 0f,
    val bands: List<EqBand> = defaultBands(),
    val preset: String = "Plano",
    /** Volumen extra en dB (0 a [BOOST_MAX_DB]). */
    val boostDb: Float = 0f,
    /** Limitador suave contra saturación; apagado, el audio se recorta en seco al pasar del máximo. */
    val limiter: Boolean = true,
    /** Paramétrico (puntos) o pluma (línea dibujada). */
    val mode: EqMode = EqMode.PARAMETRIC,
    /** Puntos de la pluma, ordenados por frecuencia. */
    val pen: List<PenPoint> = emptyList()
)

fun defaultBands(gains: List<Float> = List(DEFAULT_FREQS.size) { 0f }): List<EqBand> =
    DEFAULT_FREQS.mapIndexed { i, f -> EqBand(f, gains.getOrElse(i) { 0f }, 1.0f) }

data class EqPreset(val name: String, val gains: List<Float>)

val EQ_PRESETS = listOf(
    EqPreset("Plano", listOf(0f, 0f, 0f, 0f, 0f)),
    EqPreset("Graves potentes", listOf(8f, 4f, 0f, 0f, 0f)),
    EqPreset("Agudos brillantes", listOf(0f, 0f, 0f, 4f, 8f)),
    EqPreset("Vocal", listOf(-3f, -1f, 4f, 3f, 0f)),
    EqPreset("Rock", listOf(5f, -2f, -1f, 4f, 6f)),
    EqPreset("Electrónica", listOf(7f, 1f, -2f, 3f, 6f)),
    EqPreset("Acústico", listOf(3f, 1f, 1f, 3f, 3f)),
    EqPreset("Nocturno", listOf(2f, -1f, -3f, -4f, -5f))
)

/** Matemática de los filtros; la comparten el procesador de audio y la gráfica. */
object EqMath {

    /** Coeficientes normalizados [b0, b1, b2, a1, a2] del filtro del punto (RBJ cookbook). */
    fun coefficients(band: EqBand, sampleRate: Double): DoubleArray {
        val f = band.freqHz.toDouble().coerceIn(10.0, sampleRate * 0.45)
        val gainDb = if (band.type.usesGain) band.gainDb.toDouble() else 0.0
        val q = band.q.toDouble().coerceAtLeast(0.05)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * f / sampleRate
        val cosW = cos(w0)
        val sinW = sin(w0)
        val alpha = sinW / (2.0 * q)
        val b0: Double
        val b1: Double
        val b2: Double
        val a0: Double
        val a1: Double
        val a2: Double
        when (band.type) {
            FilterType.PEAK -> {
                b0 = 1.0 + alpha * a; b1 = -2.0 * cosW; b2 = 1.0 - alpha * a
                a0 = 1.0 + alpha / a; a1 = -2.0 * cosW; a2 = 1.0 - alpha / a
            }
            FilterType.LOW_PASS -> {
                b0 = (1.0 - cosW) / 2.0; b1 = 1.0 - cosW; b2 = (1.0 - cosW) / 2.0
                a0 = 1.0 + alpha; a1 = -2.0 * cosW; a2 = 1.0 - alpha
            }
            FilterType.HIGH_PASS -> {
                b0 = (1.0 + cosW) / 2.0; b1 = -(1.0 + cosW); b2 = (1.0 + cosW) / 2.0
                a0 = 1.0 + alpha; a1 = -2.0 * cosW; a2 = 1.0 - alpha
            }
            FilterType.BAND_PASS -> {
                b0 = alpha; b1 = 0.0; b2 = -alpha
                a0 = 1.0 + alpha; a1 = -2.0 * cosW; a2 = 1.0 - alpha
            }
            FilterType.NOTCH -> {
                b0 = 1.0; b1 = -2.0 * cosW; b2 = 1.0
                a0 = 1.0 + alpha; a1 = -2.0 * cosW; a2 = 1.0 - alpha
            }
            FilterType.LOW_SHELF -> {
                val beta = 2.0 * sqrt(a) * alpha
                b0 = a * ((a + 1.0) - (a - 1.0) * cosW + beta)
                b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW)
                b2 = a * ((a + 1.0) - (a - 1.0) * cosW - beta)
                a0 = (a + 1.0) + (a - 1.0) * cosW + beta
                a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW)
                a2 = (a + 1.0) + (a - 1.0) * cosW - beta
            }
            FilterType.HIGH_SHELF -> {
                val beta = 2.0 * sqrt(a) * alpha
                b0 = a * ((a + 1.0) + (a - 1.0) * cosW + beta)
                b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW)
                b2 = a * ((a + 1.0) + (a - 1.0) * cosW - beta)
                a0 = (a + 1.0) - (a - 1.0) * cosW + beta
                a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW)
                a2 = (a + 1.0) - (a - 1.0) * cosW - beta
            }
        }
        return doubleArrayOf(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    /** ¿Este punto cambia el sonido? (una campana o tono a 0 dB que solo suma no hace nada). */
    fun isActive(band: EqBand): Boolean {
        if (band.opacity <= 0.001f) return false
        if (band.blend != BlendMode.ADD && band.blend != BlendMode.SUBTRACT) return true
        return !band.type.usesGain || kotlin.math.abs(band.gainDb) >= 0.05f
    }

    /**
     * ¿Se puede reproducir con los filtros tal cual? (paramétrico, todos sumando al 100 %).
     * Si no, la curva se imita con un juego de filtros ([EqFit]).
     */
    fun isExact(s: EqSettings): Boolean =
        s.mode == EqMode.PARAMETRIC && s.bands.all {
            !isActive(it) || (it.opacity >= 0.999f &&
                (it.blend == BlendMode.ADD || (it.blend == BlendMode.SUBTRACT && it.type.usesGain)))
        }

    /** Filtros para reproducir tal cual un ajuste exacto (restar = la misma curva con la ganancia invertida). */
    fun exactFilters(s: EqSettings): List<EqBand> = s.bands.filter { isActive(it) }.map {
        if (it.blend == BlendMode.SUBTRACT) it.copy(gainDb = -it.gainDb, blend = BlendMode.ADD) else it
    }

    /** Respuesta en frecuencia (dB) de un biquad en la frecuencia dada. */
    fun magnitudeDb(c: DoubleArray, sampleRate: Double, freq: Double): Double {
        val w = 2.0 * PI * freq / sampleRate
        val cw = cos(w)
        val sw = sin(w)
        val c2 = cos(2.0 * w)
        val s2 = sin(2.0 * w)
        val nr = c[0] + c[1] * cw + c[2] * c2
        val ni = -(c[1] * sw + c[2] * s2)
        val dr = 1.0 + c[3] * cw + c[4] * c2
        val di = -(c[3] * sw + c[4] * s2)
        val mag2 = (nr * nr + ni * ni) / (dr * dr + di * di)
        return 10.0 * log10(mag2.coerceAtLeast(1e-12))
    }

    /** Frecuencias espaciadas en escala logarítmica para dibujar la curva. */
    fun logFrequencies(count: Int): DoubleArray {
        val lo = log10(GRAPH_MIN_HZ)
        val hi = log10(GRAPH_MAX_HZ)
        return DoubleArray(count) { 10.0.pow(lo + (hi - lo) * it / (count - 1)) }
    }

    /** Respuesta de un solo punto. */
    fun bandCurve(band: EqBand, freqs: DoubleArray, sampleRate: Double = 48000.0): DoubleArray {
        val c = coefficients(band, sampleRate)
        return DoubleArray(freqs.size) { magnitudeDb(c, sampleRate, freqs[it]) }
    }

    /** Respuesta total del ecualizador (curva de los puntos o de la pluma + ganancia previa). */
    fun totalCurve(settings: EqSettings, freqs: DoubleArray, sampleRate: Double = 48000.0): DoubleArray {
        val out = targetCurve(settings, freqs, sampleRate)
        val pre = settings.preampDb.toDouble()
        for (i in out.indices) out[i] += pre
        return out
    }

    /** Curva que se quiere conseguir, sin la ganancia previa. */
    fun targetCurve(settings: EqSettings, freqs: DoubleArray, sampleRate: Double = 48000.0): DoubleArray =
        if (settings.mode == EqMode.PEN) penCurve(settings.pen, freqs)
        else layeredCurve(settings.bands, freqs, sampleRate)

    /** Suma directa de filtros (cómo suena de verdad una cascada de biquads). */
    fun cascadeCurve(bands: List<EqBand>, freqs: DoubleArray, sampleRate: Double = 48000.0): DoubleArray {
        val out = DoubleArray(freqs.size)
        for (band in bands) {
            val c = coefficients(band, sampleRate)
            for (i in freqs.indices) out[i] += magnitudeDb(c, sampleRate, freqs[i])
        }
        return out
    }

    /** Puntos paramétricos combinados capa por capa según su modo de mezcla y opacidad. */
    fun layeredCurve(bands: List<EqBand>, freqs: DoubleArray, sampleRate: Double = 48000.0): DoubleArray {
        val acc = DoubleArray(freqs.size)
        for (band in bands) {
            if (!isActive(band)) continue
            val op = band.opacity.toDouble().coerceIn(0.0, 1.0)
            val g = bandCurve(band, freqs, sampleRate)
            if (band.blend == BlendMode.ADD || band.blend == BlendMode.SUBTRACT) {
                val sign = if (band.blend == BlendMode.ADD) 1.0 else -1.0
                for (i in acc.indices) acc[i] += sign * op * g[i]
                continue
            }
            // Zona del punto (0..1) y nivel que impone en ella.
            val zone: DoubleArray
            val level: DoubleArray
            if (band.type.usesGain) {
                val ref = bandCurve(band.copy(gainDb = 12f), freqs, sampleRate)
                zone = DoubleArray(freqs.size) { (ref[it] / 12.0).coerceIn(0.0, 1.0) }
                level = DoubleArray(freqs.size) { band.gainDb.toDouble() }
            } else {
                // Pasos y muescas: su zona es donde atenúan, y su nivel es su propia curva.
                zone = DoubleArray(freqs.size) { (1.0 - 10.0.pow(g[it] / 20.0)).coerceIn(0.0, 1.0) }
                level = g
            }
            when (band.blend) {
                BlendMode.MULTIPLY -> {
                    val m = if (band.type.usesGain) 10.0.pow(band.gainDb / 20.0) else 0.0
                    for (i in acc.indices) acc[i] *= 1.0 + op * zone[i] * (m - 1.0)
                }
                BlendMode.NORMAL -> for (i in acc.indices) acc[i] += op * zone[i] * (level[i] - acc[i])
                BlendMode.MAX -> for (i in acc.indices) acc[i] += op * zone[i] * (maxOf(acc[i], level[i]) - acc[i])
                BlendMode.MIN -> for (i in acc.indices) acc[i] += op * zone[i] * (minOf(acc[i], level[i]) - acc[i])
                else -> {}
            }
        }
        for (i in acc.indices) acc[i] = acc[i].coerceIn(-30.0, 30.0)
        return acc
    }

    // ------------------------------------------------------------------ pluma

    private fun log2(f: Double) = kotlin.math.ln(f) / kotlin.math.ln(2.0)

    /**
     * Curva de la pluma: tramos Bézier cúbicos entre puntos ancla, en el plano (octavas, dB).
     * Las manijas se recortan al ancho de su tramo, así la línea nunca se dobla hacia atrás.
     * Antes del primer punto y después del último, la línea sigue plana.
     */
    fun penCurve(points: List<PenPoint>, freqs: DoubleArray): DoubleArray {
        val out = DoubleArray(freqs.size)
        if (points.isEmpty()) return out
        val p = points.sortedBy { it.freqHz }
        val xs = DoubleArray(p.size) { log2(p[it].freqHz.toDouble()) }
        for (i in freqs.indices) {
            val x = log2(freqs[i])
            out[i] = when {
                x <= xs[0] -> p[0].gainDb.toDouble()
                x >= xs.last() -> p.last().gainDb.toDouble()
                else -> {
                    var k = 0
                    while (k < p.size - 2 && x > xs[k + 1]) k++
                    segmentY(p[k], p[k + 1], xs[k], xs[k + 1], x)
                }
            }.coerceIn(EQ_MIN_DB.toDouble(), EQ_MAX_DB.toDouble())
        }
        return out
    }

    /** Puntos de control del tramo entre [a] y [b] (en octavas y dB). */
    fun segmentControls(a: PenPoint, b: PenPoint, ax: Double, bx: Double): DoubleArray {
        val len = (bx - ax).coerceAtLeast(1e-6)
        val (odx, ody) = if (a.kind == PenKind.CORNER) 0.0 to 0.0 else a.outDx.toDouble() to a.outDy.toDouble()
        val (idx, idy) = if (b.kind == PenKind.CORNER) 0.0 to 0.0 else b.inDx.toDouble() to b.inDy.toDouble()
        // Si una manija es más larga que el tramo, se acorta manteniendo su dirección.
        val so = if (odx > len) len / odx else 1.0
        val si = if (-idx > len) len / -idx else 1.0
        return doubleArrayOf(
            ax + odx.coerceAtLeast(0.0) * so, a.gainDb + ody * so,
            bx + idx.coerceAtMost(0.0) * si, b.gainDb + idy * si
        )
    }

    private fun segmentY(a: PenPoint, b: PenPoint, ax: Double, bx: Double, x: Double): Double {
        val c = segmentControls(a, b, ax, bx)
        val y0 = a.gainDb.toDouble(); val y3 = b.gainDb.toDouble()
        var lo = 0.0; var hi = 1.0; var t = 0.5
        repeat(28) {
            t = (lo + hi) / 2
            val u = 1 - t
            val xt = u * u * u * ax + 3 * u * u * t * c[0] + 3 * u * t * t * c[2] + t * t * t * bx
            if (xt < x) lo = t else hi = t
        }
        val u = 1 - t
        return u * u * u * y0 + 3 * u * u * t * c[1] + 3 * u * t * t * c[3] + t * t * t * y3
    }
}

/**
 * Imita una curva cualquiera con [FIT_FILTERS] filtros fijos: un tono grave, 16 campanas repartidas por
 * todo el espectro y un tono agudo. Sus ganancias se ajustan por mínimos cuadrados (Gauss-Newton), así
 * una curva suave queda a menos de ~0,5 dB. El cálculo pesado se hace una vez al cambiar la curva,
 * no mientras suena la música: al reproducir cuesta casi lo mismo que el ecualizador normal.
 */
object EqFit {
    private val GRID = EqMath.logFrequencies(160)
    private const val SR = 48000.0
    private val SPECS: List<EqBand> = buildList {
        add(EqBand(35f, 0f, 0.71f, FilterType.LOW_SHELF))
        val lo = kotlin.math.ln(30.0); val hi = kotlin.math.ln(16000.0)
        for (i in 0 until FIT_FILTERS - 2) add(EqBand(kotlin.math.exp(lo + (hi - lo) * i / (FIT_FILTERS - 3)).toFloat(), 0f, 0.9f))
        add(EqBand(16000f, 0f, 0.71f, FilterType.HIGH_SHELF))
    }

    /** Filtros que imitan la curva de [s] (sin la ganancia previa). */
    fun fit(s: EqSettings): List<EqBand> = fitCurve(EqMath.targetCurve(s, GRID, SR))

    fun fitCurve(target: DoubleArray): List<EqBand> {
        val n = SPECS.size
        val m = GRID.size
        val g = DoubleArray(n)
        val curves = Array(n) { DoubleArray(m) }
        val jac = Array(n) { DoubleArray(m) }
        fun curve(i: Int, gain: Double) = EqMath.bandCurve(SPECS[i].copy(gainDb = gain.toFloat()), GRID, SR)
        repeat(6) {
            for (i in 0 until n) {
                curves[i] = curve(i, g[i])
                val up = curve(i, g[i] + 0.5); val dn = curve(i, g[i] - 0.5)
                for (k in 0 until m) jac[i][k] = up[k] - dn[k]
            }
            val err = DoubleArray(m) { k -> target[k] - (0 until n).sumOf { curves[it][k] } }
            // Ecuaciones normales (JᵀJ + λI) d = Jᵀe
            val a = Array(n) { r -> DoubleArray(n) { c -> var acc = 0.0; for (k in 0 until m) acc += jac[r][k] * jac[c][k]; acc } }
            for (r in 0 until n) a[r][r] += 1e-3
            val b = DoubleArray(n) { r -> var acc = 0.0; for (k in 0 until m) acc += jac[r][k] * err[k]; acc }
            val d = solve(a, b) ?: return@repeat
            for (i in 0 until n) g[i] = (g[i] + d[i]).coerceIn(-30.0, 30.0)
        }
        return SPECS.mapIndexedNotNull { i, b -> if (kotlin.math.abs(g[i]) < 0.02) null else b.copy(gainDb = g[i].toFloat()) }
    }

    /** Eliminación gaussiana con pivote parcial (sistema pequeño, n = 18). */
    private fun solve(a: Array<DoubleArray>, b: DoubleArray): DoubleArray? {
        val n = b.size
        for (col in 0 until n) {
            var piv = col
            for (r in col + 1 until n) if (kotlin.math.abs(a[r][col]) > kotlin.math.abs(a[piv][col])) piv = r
            if (kotlin.math.abs(a[piv][col]) < 1e-12) return null
            if (piv != col) { val t = a[piv]; a[piv] = a[col]; a[col] = t; val tb = b[piv]; b[piv] = b[col]; b[col] = tb }
            for (r in col + 1 until n) {
                val f = a[r][col] / a[col][col]
                if (f == 0.0) continue
                for (c in col until n) a[r][c] -= f * a[col][c]
                b[r] -= f * b[col]
            }
        }
        val x = DoubleArray(n)
        for (r in n - 1 downTo 0) {
            var acc = b[r]
            for (c in r + 1 until n) acc -= a[r][c] * x[c]
            x[r] = acc / a[r][r]
        }
        return x
    }
}
