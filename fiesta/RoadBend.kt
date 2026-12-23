package com.fiestastreetos.fiesta

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.tan

/** Uma manobra da rota: a quantos metros da saída e quanto se gira (graus, + à direita). */
class RoadTurn(val atM: Double, val angle: Float)

/**
 * A forma da pista à frente do carro, pela rota interna do LiteDash.
 *
 * Cada manobra vira uma curva de [ARC_M] metros com o ângulo real dela. A
 * pista é vista do carro: conforme ele avança pela curva, o que falta
 * virar diminui, e ao sair a pista já está reta outra vez. Por isso não há
 * salto quando o LiteDash passa para a manobra seguinte.
 *
 * Janela: a curva começa a aparecer a [WINDOW_M] metros e chega ao ângulo
 * inteiro a [FULL_M]. Mais longe que 150 m a pista ocupa uns 30 pixels de
 * largura na central: a curva não se leria, e a 50 km/h já são 11 s de aviso.
 *
 * Sem Android nem Compose aqui, para poder testar (tests/RoadBendTest.kt).
 */
class RoadBend {
    private var route: Any? = null
    private var turns: List<RoadTurn> = emptyList()

    /** Onde o carro está na rota, avançando com a velocidade entre uma leitura do GPS e outra. */
    private var at = 0.0

    /** Quanto da curva vale agora: some e volta aos poucos quando a rota muda. */
    private var gain = 0f

    private val shift = FloatArray(STEPS + 1)
    private val widen = FloatArray(STEPS + 1) { 1f }
    private var endSlope = 0f

    /** Pista reta: quem desenha segue o caminho de sempre. */
    var straight = true
        private set

    /** Para onde a pista vai lá longe: + à direita. */
    val towards: Float get() = -endSlope

    /** Quanto da linha da rota se vê: 0 sem rota; some e volta junto com a curva. */
    val presence: Float get() = if (route == null) 0f else gain

    /** De 0 (manobra a [WINDOW_M] ou mais) a 1 (a [FULL_M] ou menos, até sair dela). */
    fun closeness(): Float {
        for (t in turns) {
            val away = (t.atM - at).toFloat()
            if (away > -ARC_M / 2f) return smooth((WINDOW_M - away) / (WINDOW_M - FULL_M))
        }
        return 0f
    }

    /**
     * Um passo de [seconds]. [on] = a rota (null = sem rota, fora dela ou já
     * chegou), [list] = as manobras dela em ordem, [doneM] = metros andados.
     */
    fun advance(on: Any?, list: List<RoadTurn>, doneM: Double, kmh: Float, seconds: Float) {
        at += kmh / 3.6 * seconds
        val stale = route != null && (on !== route || abs(doneM - at) > JUMP_M)
        val goal = if (route != null && !stale) 1f else 0f
        // Parado não há quadros para animar: vai direto.
        val step = if (kmh < 1f) 1f else seconds / FADE_S
        gain = if (goal > gain) minOf(goal, gain + step) else maxOf(goal, gain - step)
        if (gain == 0f && (stale || route == null)) {
            route = on
            turns = if (on != null) list else emptyList()
            at = doneM
            if (on != null && kmh < 1f) gain = 1f
        } else if (!stale) {
            at += (doneM - at) * (seconds * CATCH_UP).coerceAtMost(1f)
        }
        shape()
    }

    /** Quantos graus a pista já virou [x] metros à frente, em relação ao carro. */
    fun heading(x: Float): Float {
        var sum = 0f
        for (t in turns) {
            val away = (t.atM - at).toFloat()
            if (away < -ARC_M) continue
            if (away > WINDOW_M) break
            val near = smooth((WINDOW_M - away) / (WINDOW_M - FULL_M))
            sum += t.angle * near * (smooth((x - away) / ARC_M + 0.5f) - smooth(-away / ARC_M + 0.5f))
        }
        return (sum * gain).coerceIn(-MAX_DEG, MAX_DEG)
    }

    private fun shape() {
        straight = true
        var y = 0f
        var last = 0f
        for (i in 0..STEPS) {
            val deg = if (turns.isEmpty() || gain == 0f) 0f else heading(i * STEP_M)
            if (abs(deg) > 0.2f) straight = false
            val rad = Math.toRadians(deg.toDouble())
            // Na cena, a esquerda é positiva.
            val slope = -tan(rad).toFloat()
            if (i > 0) y += (last + slope) / 2f * STEP_M
            shift[i] = y
            // Inclinada, a pista precisa de mais largura para parecer a mesma.
            widen[i] = 1f / cos(rad).toFloat()
            last = slope
        }
        endSlope = last
    }

    /** Onde fica, em metros à esquerda do carro, o ponto [y] da pista [x] metros à frente. */
    fun across(x: Float, y: Float): Float {
        if (straight || x <= 0f) return y
        val p = x / STEP_M
        val i = p.toInt()
        if (i >= STEPS) return shift[STEPS] + endSlope * (x - STEPS * STEP_M) + y * widen[STEPS]
        val f = p - i
        return shift[i] + (shift[i + 1] - shift[i]) * f + y * (widen[i] + (widen[i + 1] - widen[i]) * f)
    }

    private fun smooth(t: Float): Float {
        val v = t.coerceIn(0f, 1f)
        return v * v * (3f - 2f * v)
    }

    companion object {
        const val WINDOW_M = 150f
        const val FULL_M = 60f

        /** A curva começa 28 m antes da esquina. É mais aberta que a real (o LiteDash usa 15 m) para se ler na tela. */
        const val ARC_M = 56f

        /** Além disto a pista já saiu da tela, e a perspectiva deixaria de fazer sentido. */
        const val MAX_DEG = 55f

        private const val STEP_M = 3f
        private const val STEPS = 80
        private const val FADE_S = 0.8f
        private const val CATCH_UP = 1.5f

        /** Diferença maior que isto não é atraso do GPS: é outra posição. */
        private const val JUMP_M = 45.0
    }
}
