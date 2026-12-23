package com.irvingguerra.litedash.feature.map

import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * FiestaStreet-OS: a rota como uma fita deitada no mapa inclinado, para a
 * linha neon do minimapa. Recebe a rota já na tela, leva de volta ao chão,
 * suaviza as quinas e devolve contornos em perspectiva (o que está longe
 * fica fino). Sem Android e sem criar nada por quadro: tem teste em
 * tests/NeonStripTest.kt.
 */
internal class NeonStrip {
    // Pontos no chão, em px do mapa: u para a direita, v para a frente do carro.
    private val u = FloatArray(MAX)
    private val v = FloatArray(MAX)
    private val spare = FloatArray(MAX)

    var count = 0
        private set

    /** Distância entre dois pontos no chão (px do mapa). */
    var step = 1f
        private set
    val length: Float get() = (count - 1).coerceAtLeast(0) * step

    private var youX = 0f
    private var youY = 0f

    /** Quanto diminui por px de distância e quanto o chão está deitado (1 = visto de cima). */
    private var shrink = 0f
    private var lean = 1f

    fun camera(youX: Float, youY: Float, shrink: Float, lean: Float) {
        this.youX = youX; this.youY = youY; this.shrink = shrink; this.lean = lean
    }

    /**
     * Pega em [points] (x0, y0, x1, y1 por trecho, [size] números) os trechos
     * emendados a partir de [from]; devolve onde começa o próximo pedaço.
     */
    fun load(points: FloatArray, size: Int, from: Int, step: Float): Int {
        this.step = step
        count = 0
        var i = from
        var lastX = Float.NaN
        var lastY = Float.NaN
        var left = 0f
        var gone = false
        while (i + 3 < size) {
            if (i > from && (points[i] != lastX || points[i + 1] != lastY)) break
            lastX = points[i + 2]
            lastY = points[i + 3]
            val q0 = near(points[i + 1])
            val q1 = near(lastY)
            i += 4
            // Acima do horizonte não há chão: dali em diante, nada deste pedaço.
            if (gone || q0 < FARTHEST || q1 < FARTHEST) {
                gone = true
                continue
            }
            val u0 = (points[i - 4] - youX) / q0
            val v0 = (youY - points[i - 3]) / (lean * q0)
            val u1 = (lastX - youX) / q1
            val v1 = (youY - lastY) / (lean * q1)
            if (count == 0) add(u0, v0)
            val d = hypot(u1 - u0, v1 - v0)
            if (d <= 0f) continue
            var at = step - left
            while (at <= d) {
                add(u0 + (u1 - u0) * at / d, v0 + (v1 - v0) * at / d)
                at += step
            }
            left = d - (at - step)
        }
        repeat(SMOOTH) { soften(u); soften(v) }
        return i
    }

    /** Quanto se vê do tamanho real na altura [y] da tela (1 = onde o carro está). */
    private fun near(y: Float) = 1f - (youY - y) * shrink / lean

    private fun add(x: Float, y: Float) {
        if (count == MAX) return
        u[count] = x
        v[count] = y
        count++
    }

    private fun soften(a: FloatArray) {
        for (i in 1 until count - 1) spare[i] = (a[i - 1] + 2 * a[i] + a[i + 1]) / 4
        for (i in 1 until count - 1) a[i] = spare[i]
    }

    /** O ponto do chão na tela, em [out]; devolve o tamanho com que se vê ali. */
    private fun project(x: Float, y: Float, out: FloatArray, at: Int): Float {
        val q = 1f / (1f + y * shrink).coerceAtLeast(0.25f)
        out[at] = youX + x * q
        out[at + 1] = youY - y * lean * q
        return q
    }

    /**
     * O contorno da fita entre as distâncias [a] e [b], com [half] px de cada
     * lado, em pares x, y dentro de [out]; devolve quantos números usou
     * (0 = nada a desenhar). Com [comet], afina nas pontas, com a cabeça em b.
     */
    fun outline(a: Float, b: Float, half: Float, out: FloatArray, comet: Boolean = false): Int {
        val first = (a / step).toInt().coerceAtLeast(0)
        val last = ceil(b / step).toInt().coerceAtMost(count - 1)
        val n = last - first + 1
        if (n < 2 || out.size < n * 4) return 0
        for (k in 0 until n) {
            val i = first + k
            val before = (i - 1).coerceAtLeast(0)
            val after = (i + 1).coerceAtMost(count - 1)
            val du = u[after] - u[before]
            val dv = v[after] - v[before]
            val d = hypot(du, dv).coerceAtLeast(1e-3f)
            val wide = half * if (comet) lens((i * step - a) / (b - a)) else cap(minOf(i, count - 1 - i) * step, half)
            val nu = dv / d * wide
            val nv = -du / d * wide
            project(u[i] - nu, v[i] - nv, out, k * 2)
            project(u[i] + nu, v[i] + nv, out, (2 * n - 1 - k) * 2)
        }
        return n * 4
    }

    /** O começo e o fim da rota são redondos: a luz não termina em linha reta. */
    private fun cap(d: Float, half: Float): Float {
        if (d >= half) return 1f
        val m = 1f - d / half
        return sqrt(1f - m * m)
    }

    /** 0 nas pontas, 1 a três quartos do caminho. */
    private fun lens(t: Float): Float {
        val s = if (t < HEAD) t / HEAD else (1f - t) / (1f - HEAD)
        return s.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
    }

    /**
     * Uma seta em V na distância [at], com [z] px de meia largura: três pontos
     * em [out] (6 números). Devolve com que tamanho se vê ali; 0 = fora.
     */
    fun arrow(at: Float, z: Float, out: FloatArray): Float {
        val i = (at / step).toInt()
        if (i < 0 || i >= count - 1) return 0f
        val f = at / step - i
        val x = u[i] + (u[i + 1] - u[i]) * f
        val y = v[i] + (v[i + 1] - v[i]) * f
        val a = (i - 2).coerceAtLeast(0)
        val b = (i + 3).coerceAtMost(count - 1)
        val d = hypot(u[b] - u[a], v[b] - v[a]).coerceAtLeast(1e-3f)
        val du = (u[b] - u[a]) / d
        val dv = (v[b] - v[a]) / d
        // Pontas atrás e dos lados; o bico na frente.
        project(x - dv * -z - du * z * LEAN_BACK, y + du * -z - dv * z * LEAN_BACK, out, 0)
        val q = project(x + du * z * LEAN_BACK, y + dv * z * LEAN_BACK, out, 2)
        project(x - dv * z - du * z * LEAN_BACK, y + du * z - dv * z * LEAN_BACK, out, 4)
        return q
    }

    /** O quanto a rota vira perto da distância [at]: 0 reta, 1 curva de 45° ou mais. */
    fun turn(at: Float, reach: Float): Float {
        val i = (at / step).toInt().coerceIn(0, (count - 1).coerceAtLeast(0))
        val r = (reach / step).toInt().coerceAtLeast(2)
        val a = (i - r).coerceAtLeast(0)
        val b = (i + r).coerceAtMost(count - 1)
        if (a >= i || b <= i) return 0f
        val x0 = u[i] - u[a]
        val y0 = v[i] - v[a]
        val x1 = u[b] - u[i]
        val y1 = v[b] - v[i]
        val cos = (x0 * x1 + y0 * y1) / (hypot(x0, y0) * hypot(x1, y1)).coerceAtLeast(1e-3f)
        return ((1f - cos) / 0.29f).coerceIn(0f, 1f)
    }

    companion object {
        const val MAX = 420
        private const val SMOOTH = 6
        private const val FARTHEST = 0.12f
        private const val LEAN_BACK = 0.6f
        private const val HEAD = 0.75f
    }
}
