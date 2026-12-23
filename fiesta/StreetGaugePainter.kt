package com.fiestastreetos.fiesta

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** As cores do Painel Street: as neon dele ou as do tema. */
class StreetColors(val rpm: Int, val fuel: Int, val gear: Int, val arcLow: Int, val arcHigh: Int, val red: Int) {
    companion object {
        private const val CYAN = 0xFF19E6F0.toInt()
        private const val PINK = 0xFFFF2E88.toInt()
        private const val YELLOW = 0xFFF7E733.toInt()
        private const val RED = 0xFFFF4538.toInt()
        val NEON = StreetColors(PINK, CYAN, YELLOW, CYAN, PINK, RED)
        fun of(accent: Int) = StreetColors(accent, accent, accent, accent, accent, RED)
    }
}

/** O que mostrar agora; null = sem leitura, vira "—". */
class StreetReading(
    val speed: Float?,
    val rpm: Float?,
    val fuelPercent: Float?,
    /** Nível marcado à mão, não lido do carro. */
    val fuelEstimated: Boolean,
    val gear: Int?,
)

/**
 * O desenho do Painel Street, num quadro de [W] × [H]. Desenho próprio.
 * O brilho são traços largos quase transparentes: o Android 9 não tem
 * desfoque nativo, e assim custa pouco. Nada é criado a cada quadro.
 */
class StreetGaugePainter(private val colors: StreetColors, private val glow: Int, private val backdrop: Float) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }
    private val panel = path(4f, 18f, 18f, 4f, 322f, 4f, 336f, 18f, 336f, 208f, 322f, 222f, 18f, 222f, 4f, 208f)
    private val topEdge = Path().apply { moveTo(4f, 40f); lineTo(4f, 18f); lineTo(18f, 4f); lineTo(118f, 4f); lineTo(126f, 10f); lineTo(186f, 10f) }
    private val footEdge = Path().apply { moveTo(4f, 186f); lineTo(4f, 208f); lineTo(18f, 222f); lineTo(150f, 222f); lineTo(158f, 216f); lineTo(214f, 216f) }
    private val gearBox = path(16f, 124f, 54f, 124f, 62f, 132f, 62f, 178f, 24f, 178f, 16f, 170f)
    private val rpmBar = Array(BARS) { barPiece(it, 43f) }
    private val fuelBar = Array(BARS) { barPiece(it, 85f) }
    private val arc = Array(ARCS) { arcPiece(it) }
    private val arcBox = RectF(CX - 85f, CY - 85f, CX + 85f, CY + 85f)

    /** O que não muda com as leituras: fundo, contornos, rótulos e segmentos apagados. */
    fun still(c: Canvas) {
        if (backdrop > 0f) {
            fill.color = alpha(0xFF08060F.toInt(), backdrop)
            c.drawPath(panel, fill)
            line.strokeWidth = 1f
            line.color = alpha(0xFF8A7BD0.toInt(), 0.10f * backdrop)
            for (x in 24..324 step 20) c.drawLine(x.toFloat(), 5f, x.toFloat(), 221f, line)
            for (y in 20..210 step 20) c.drawLine(5f, y.toFloat(), 335f, y.toFloat(), line)
        }
        edge(c, topEdge, colors.rpm)
        edge(c, footEdge, colors.fuel)
        fill.color = alpha(0xFF150C26.toInt(), backdrop.coerceAtLeast(0.35f))
        c.drawPath(gearBox, fill)
        edge(c, gearBox, colors.gear)
        fill.color = OFF
        for (p in rpmBar) c.drawPath(p, fill)
        for (p in fuelBar) c.drawPath(p, fill)
        for (p in arc) c.drawPath(p, fill)
        label(c, "RPM", 16f, 37f, 12f, MUTED)
        label(c, "COMBUSTÍVEL", 16f, 79f, 12f, MUTED)
        label(c, "MARCHA", 39f, 194f, 11f, MUTED, Paint.Align.CENTER)
        label(c, "km/h", 204f, 194f, 13f, MUTED, Paint.Align.RIGHT)
        for (k in 0..180 step 60) {
            val a = Math.toRadians((START - SWEEP * k / MAX_SPEED).toDouble())
            label(c, k.toString(), CX + (106f * cos(a)).toFloat(), CY + (106f * sin(a)).toFloat() + 4f, 12f, MUTED, Paint.Align.CENTER)
        }
    }

    /** [arcSpeed]: a velocidade do arco, animada. [shake]: tranco da troca, em pontos. [dim]: piscada do giro alto. */
    fun live(c: Canvas, r: StreetReading, arcSpeed: Float, shake: Float, dim: Boolean) {
        val hot = r.rpm != null && r.rpm >= RED_RPM
        bar(c, rpmBar, r.rpm?.let { it / MAX_RPM }, if (dim && hot) 0.35f else 1f) { if (it >= RED_BAR) colors.red else colors.rpm }
        val low = r.fuelPercent != null && r.fuelPercent <= FiestaConfig.FUEL_LOW_PERCENT
        bar(c, fuelBar, r.fuelPercent?.let { it / 100f }, 1f) { if (low) colors.red else colors.fuel }
        label(c, r.rpm?.let { ((it / 50f).roundToInt() * 50).toString() } ?: "—", 226f, 37f, 13f, if (hot) colors.red else WHITE, Paint.Align.RIGHT)
        val fuel = when {
            r.fuelPercent == null -> "—"
            r.fuelEstimated -> "≈${r.fuelPercent.roundToInt()}%"
            else -> "${r.fuelPercent.roundToInt()}%"
        }
        label(c, fuel, 226f, 79f, 13f, if (low) colors.red else WHITE, Paint.Align.RIGHT)
        label(c, r.gear?.toString() ?: "–", 39f, 164f, 36f, colors.gear, Paint.Align.CENTER)

        val number = r.speed?.roundToInt()?.toString() ?: "—"
        if (r.speed != null && glow > 0) {
            digits(c, number, 202f - shake, alpha(colors.arcHigh, 0.85f))
            digits(c, number, 206f + shake, alpha(colors.arcLow, 0.85f))
        }
        text.setShadowLayer(4f, 0f, 1f, SHADOW)
        digits(c, number, 204f + shake / 3f, if (r.speed == null) MUTED else WHITE)
        text.clearShadowLayer()

        if (r.speed == null) return
        val speed = arcSpeed.coerceIn(0f, MAX_SPEED)
        val sweep = SWEEP * speed / MAX_SPEED
        if (sweep > 0.5f) for (layer in 0 until glow) {
            line.strokeWidth = if (layer == 0) 23f else 34f
            line.color = alpha(arcColor(speed), if (layer == 0) 0.20f else 0.11f)
            c.drawArc(arcBox, START, -sweep, false, line)
        }
        for (i in 0 until ARCS) {
            val at = (i + 1) * MAX_SPEED / ARCS
            if (speed < at - 0.01f) break
            fill.color = arcColor(at)
            c.drawPath(arc[i], fill)
        }
        val a = Math.toRadians((START - sweep).toDouble())
        val (x, y) = cos(a).toFloat() to sin(a).toFloat()
        line.strokeWidth = 3f
        line.color = WHITE
        c.drawLine(CX + 73f * x, CY + 73f * y, CX + 98f * x, CY + 98f * y, line)
    }

    /** A linha de varredura em [at] (0 a 1 da altura). */
    fun scan(c: Canvas, at: Float) {
        val y = 20f + 186f * at
        fill.color = alpha(colors.arcLow, 0.07f)
        c.drawRect(5f, y - 14f, 335f, y, fill)
        line.strokeWidth = 1f
        line.color = alpha(colors.arcLow, 0.40f)
        c.drawLine(5f, y, 335f, y, line)
    }

    private fun arcColor(speed: Float) = if (speed > 140f) colors.red else if (speed > 90f) colors.arcHigh else colors.arcLow

    private inline fun bar(c: Canvas, pieces: Array<Path>, level: Float?, strength: Float, color: (Int) -> Int) {
        if (level == null) return
        for (i in 0 until BARS) {
            if (level <= i / BARS.toFloat() + 0.001f) return
            val tone = color(i)
            if (glow > 0) {
                line.strokeWidth = 5f
                line.color = alpha(tone, 0.22f * strength)
                c.drawPath(pieces[i], line)
            }
            fill.color = alpha(tone, strength)
            c.drawPath(pieces[i], fill)
        }
    }

    private fun edge(c: Canvas, p: Path, color: Int) {
        if (glow > 0) {
            line.strokeWidth = 6f
            line.color = alpha(color, 0.16f)
            c.drawPath(p, line)
        }
        line.strokeWidth = 1.6f
        line.color = color
        c.drawPath(p, line)
    }

    private fun digits(c: Canvas, number: String, right: Float, color: Int) {
        text.textAlign = Paint.Align.RIGHT
        text.textSize = 62f
        text.color = color
        c.drawText(number, right, 174f, text)
    }

    private fun label(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, align: Paint.Align = Paint.Align.LEFT) {
        text.textAlign = align
        text.textSize = size
        text.color = color
        // Com o fundo claro atrás, a sombra segura a leitura.
        text.setShadowLayer(3f, 0f, 1f, SHADOW)
        c.drawText(s, x, y, text)
        text.clearShadowLayer()
    }

    companion object {
        const val W = 340f
        const val H = 226f
        const val MAX_SPEED = 180f
        const val MAX_RPM = 7000f
        const val RED_RPM = 5500f
        private const val BARS = 20
        /** Primeiro segmento que passa de 5.500 rpm. */
        private const val RED_BAR = 16
        private const val ARCS = 36
        private const val CX = 214f
        private const val CY = 111f
        private const val START = 80f
        private const val SWEEP = 145f
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val MUTED = 0xFFC9C3DA.toInt()
        private const val SHADOW = 0xE6000000.toInt()
        private const val OFF = 0x8C241C40.toInt()

        private fun alpha(color: Int, a: Float) = (color and 0xFFFFFF) or ((a.coerceIn(0f, 1f) * 255f).roundToInt() shl 24)

        private fun path(vararg p: Float) = Path().apply {
            moveTo(p[0], p[1])
            for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
            close()
        }

        private fun barPiece(i: Int, y: Float): Path {
            val x = 16f + i * 10.5f
            return path(x + 4f, y, x + 11f, y, x + 7f, y + 14f, x, y + 14f)
        }

        private fun arcPiece(i: Int): Path {
            val from = START - SWEEP * i / ARCS
            val to = from - SWEEP / ARCS * 0.72f
            fun x(r: Float, a: Float) = CX + r * cos(Math.toRadians(a.toDouble())).toFloat()
            fun y(r: Float, a: Float) = CY + r * sin(Math.toRadians(a.toDouble())).toFloat()
            return path(x(77f, from), y(77f, from), x(93f, from - 1f), y(93f, from - 1f), x(93f, to - 1f), y(93f, to - 1f), x(77f, to), y(77f, to))
        }
    }
}
