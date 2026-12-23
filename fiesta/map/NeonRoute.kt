package com.irvingguerra.litedash.feature.map

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.runtime.Immutable

/** FiestaStreet-OS: a rota do minimapa em neon, como linha ou só com setas. */
@Immutable
data class NeonRoute(
    val color: Int,
    val arrows: Boolean,
    /** O mapa transparente: linha fina, sem pulsos, e a seta no círculo. */
    val glass: Boolean = false,
)

/** A câmera do minimapa neon. A da guia do LiteDash mostra uns 50 m, perto demais para um minimapa. */
internal object NeonCamera {
    private const val STOPPED = 17.1f
    private const val FAST = 16.1f
    private const val FAST_KMH = 100f
    private const val GRAIN = 0.05f

    /** Sem fundo nem anel cabe mais mapa: vê mais longe. */
    private const val GLASS_OUT = 0.6f

    /** O zoom a [kmh]: umas quadras à frente na cidade, mais longe na estrada. Em passos, para não tremer. */
    fun zoom(kmh: Float?, glass: Boolean = false): Float {
        val fast = ((kmh ?: 0f) / FAST_KMH).coerceIn(0f, 1f)
        return Math.round((STOPPED + (FAST - STOPPED) * fast - if (glass) GLASS_OUT else 0f) / GRAIN) * GRAIN
    }
}

/**
 * Desenha a [NeonRoute]: camadas translúcidas somadas (sem desfoque, que o
 * Android 9 não faz pela GPU), miolo quase branco e a luz correndo para a
 * frente. Um por mapa; nada é criado por quadro.
 */
internal class NeonPainter {
    private val strip = NeonStrip()
    private val outline = FloatArray(NeonStrip.MAX * 4)
    private val tip = FloatArray(6)
    private val path = Path()
    private val add = PorterDuffXfermode(PorterDuff.Mode.ADD)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    /**
     * [points] = trechos da rota na tela; [side] = o menor lado do mapa, que
     * dá a medida de tudo; [flow] = avanço da luz (0–1, volta sem salto).
     */
    fun draw(
        canvas: Canvas, points: FloatArray, size: Int, youX: Float, youY: Float, shrink: Float, lean: Float,
        side: Float, look: NeonRoute, flow: Float,
    ) {
        val w = side / 154f
        strip.camera(youX, youY, shrink, lean)
        var from = 0
        var first = true
        while (from + 3 < size) {
            from = strip.load(points, size, from, 1.6f * w)
            if (strip.count >= 2) when {
                look.glass -> thin(canvas, w, look.color)
                look.arrows -> arrows(canvas, w, look.color, flow)
                else -> line(canvas, w, look.color, flow, first)
            }
            first = false
        }
    }

    private fun line(canvas: Canvas, w: Float, color: Int, flow: Float, pulses: Boolean) {
        val end = strip.length
        for (i in GLOW.indices) band(canvas, 0f, end, GLOW[i] * w, color, GLOW_ALPHA[i], true)
        // O tubo cobre em vez de somar: somado, o verde virava ciano.
        band(canvas, 0f, end, 7.2f * w, color, 0.92f, false)
        band(canvas, 0f, end, 3.6f * w, hot(color), 1f, false)
        band(canvas, 0f, end, 1.6f * w, WHITE, 1f, false)
        if (!pulses) return
        // Pulsos em forma de cometa: finos na cauda, sem borda dura.
        val gap = PULSE_GAP * w
        var at = flow * gap
        while (at < end + PULSE_LONG * w && at < 4 * gap) {
            for (i in PULSE.indices) {
                val n = strip.outline(at - PULSE_LONG * w, at, PULSE[i] * w / 2, outline, comet = true)
                paint(canvas, n, if (i == 0) color else hot(color), PULSE_ALPHA[i], i < PULSE.size - 1)
            }
            at += gap
        }
    }

    /** A linha fina do mapa transparente: brilho curto, cor e um fio claro. */
    private fun thin(canvas: Canvas, w: Float, color: Int) {
        val end = strip.length
        for (i in THIN.indices) band(canvas, 0f, end, THIN[i] * w, color, THIN_ALPHA[i], false)
        band(canvas, 0f, end, 0.65f * w, WHITE, 0.75f, false)
    }

    private fun arrows(canvas: Canvas, w: Float, color: Int, flow: Float) {
        val end = strip.length
        band(canvas, 0f, end, 22f * w, color, 0.05f, true)
        band(canvas, 0f, end, 12f * w, color, 0.07f, true)
        val gap = ARROW_GAP * w
        var at = (flow * ARROWS_PER_CYCLE % 1f) * gap
        while (at < end) {
            if (at > 9 * w) {
                val z = (6f + 2.6f * strip.turn(at, 12 * w)) * w
                val q = strip.arrow(at, z, tip)
                if (q > 0f) {
                    path.rewind()
                    path.moveTo(tip[0], tip[1])
                    path.lineTo(tip[2], tip[3])
                    path.lineTo(tip[4], tip[5])
                    for (i in ARROW.indices) {
                        stroke.xfermode = if (i < ARROW.size - 2) add else null
                        stroke.color = tint(if (i == ARROW.size - 1) hot(color) else color, ARROW_ALPHA[i])
                        stroke.strokeWidth = ARROW[i] * w * q
                        canvas.drawPath(path, stroke)
                    }
                }
            }
            at += gap
        }
    }

    private fun band(canvas: Canvas, a: Float, b: Float, width: Float, color: Int, alpha: Float, plus: Boolean) {
        paint(canvas, strip.outline(a.coerceAtLeast(0f), b, width / 2, outline), color, alpha, plus)
    }

    private fun paint(canvas: Canvas, n: Int, color: Int, alpha: Float, plus: Boolean) {
        if (n == 0) return
        path.rewind()
        path.moveTo(outline[0], outline[1])
        var i = 2
        while (i < n) {
            path.lineTo(outline[i], outline[i + 1])
            i += 2
        }
        path.close()
        fill.xfermode = if (plus) add else null
        fill.color = tint(color, alpha)
        canvas.drawPath(path, fill)
    }

    private fun tint(color: Int, alpha: Float) = ((alpha * 255).toInt() shl 24) or (color and 0xFFFFFF)

    /** A cor quase branca do miolo do tubo. */
    private fun hot(color: Int): Int {
        fun c(shift: Int) = (((color shr shift and 0xFF) * 0.22f + 255 * 0.78f).toInt()) shl shift
        return (0xFF shl 24) or c(16) or c(8) or c(0)
    }

    private companion object {
        const val WHITE = 0xFFFFFFFF.toInt()

        /** Larguras do brilho, de fora para dentro, e quanto cada uma soma. */
        val GLOW = floatArrayOf(46f, 38f, 31f, 25f, 20f, 16f, 13f, 10.5f)
        val GLOW_ALPHA = floatArrayOf(0.022f, 0.026f, 0.032f, 0.04f, 0.052f, 0.07f, 0.09f, 0.13f)
        val THIN = floatArrayOf(7f, 4.8f, 3.2f, 1.9f)
        val THIN_ALPHA = floatArrayOf(0.08f, 0.13f, 0.22f, 1f)
        val ARROW = floatArrayOf(12f, 8.5f, 5.8f, 3.4f, 1.5f)
        val ARROW_ALPHA = floatArrayOf(0.07f, 0.12f, 0.22f, 0.95f, 1f)
        const val PULSE_GAP = 95f
        const val PULSE_LONG = 58f
        val PULSE = floatArrayOf(12.5f, 9f, 5.6f)
        val PULSE_ALPHA = floatArrayOf(0.20f, 0.30f, 0.95f)
        const val ARROW_GAP = 19f
        const val ARROWS_PER_CYCLE = 2f
    }
}
