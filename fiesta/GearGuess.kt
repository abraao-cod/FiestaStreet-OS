package com.fiestastreetos.fiesta

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

// Marcha provável da peça Painel Street, sem Android nem Compose
// (tests/GearGuessTest.kt). O carro não informa a marcha: ela sai das
// velocidades de troca do Abraão e, quando o adaptador dá o giro, da relação
// giro ÷ velocidade, que é quase fixa em cada marcha.

/** Velocidades médias (km/h) em que se troca da 1ª para a 2ª, até da 4ª para a 5ª. */
object ShiftPoints {
    /** Ponto de partida, para ajustar em Ajustes → Fiesta → Painel Street. */
    val DEFAULT = listOf(20, 40, 60, 80)
    const val MIN = 10
    const val MAX = 160
    /** Menos que isso entre duas trocas e a marcha ficaria piscando. */
    const val GAP = 5

    fun valid(points: List<Int>): Boolean =
        points.size == 4 && points.all { it in MIN..MAX } && points.zipWithNext().all { (a, b) -> b - a >= GAP }

    /** Muda uma troca; as vizinhas se afastam para continuar em ordem. */
    fun change(points: List<Int>, index: Int, value: Int): List<Int> {
        val out = points.toMutableList()
        out[index] = value.coerceIn(MIN + GAP * index, MAX - GAP * (out.lastIndex - index))
        for (i in index + 1..out.lastIndex) out[i] = maxOf(out[i], out[i - 1] + GAP)
        for (i in index - 1 downTo 0) out[i] = minOf(out[i], out[i + 1] - GAP)
        return out
    }

    fun encode(points: List<Int>): String = points.joinToString(",")

    fun decode(text: String?): List<Int> =
        text?.split(',')?.mapNotNull { it.toIntOrNull() }?.takeIf(::valid) ?: DEFAULT
}

/**
 * Aprende sozinho a relação giro ÷ velocidade de cada marcha: conta em que
 * relações o carro anda e, quando aparecem cinco grupos bem separados, eles
 * são as cinco marchas. Só com velocidade e giro do OBD.
 */
class RatioLearner(saved: String? = null) {
    private val counts = IntArray(SLOTS)
    private var last = 0f
    private var steady = 0

    /** rpm por km/h da 1ª à 5ª; null = ainda não andou o bastante em todas. */
    var ratios: List<Float>? = null
        private set

    init {
        saved?.split(',')?.forEach { pair ->
            val (slot, count) = pair.split(':').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 } ?: return@forEach
            if (slot in counts.indices && count in 1..FULL) counts[slot] = count
        }
        ratios = find()
    }

    fun encode(): String = counts.withIndex().filter { it.value > 0 }.joinToString(",") { "${it.index}:${it.value}" }

    /** Uma leitura a cada meio segundo. true = contou. */
    fun add(speed: Float?, rpm: Float?): Boolean {
        if (speed == null || rpm == null || speed < MIN_SPEED || rpm < MIN_RPM) {
            steady = 0
            last = 0f
            return false
        }
        val ratio = rpm / speed
        steady = if (last > 0f && abs(ln(ratio / last)) < STEADY) steady + 1 else 0
        last = ratio
        // Trocando de marcha ou com a embreagem no meio, a relação muda: não conta.
        if (steady < 2) return false
        val slot = slotOf(ratio)
        if (slot !in counts.indices) return false
        counts[slot]++
        if (counts[slot] >= FULL) for (i in counts.indices) counts[i] /= 2
        ratios = find()
        return true
    }

    private fun find(): List<Float>? {
        val left = counts.copyOf()
        val found = ArrayList<Float>()
        while (true) {
            fun near(i: Int) = left[i] + (left.getOrNull(i - 1) ?: 0) + (left.getOrNull(i + 1) ?: 0)
            val top = left.indices.maxByOrNull(::near) ?: break
            if (near(top) < ENOUGH) break
            if (found.size == 5) return null
            var sum = 0f
            var weight = 0f
            for (i in top - 2..top + 2) {
                val n = left.getOrNull(i) ?: continue
                sum += n * i
                weight += n
            }
            found += exp((sum / weight) * STEP + LOW)
            for (i in top - APART..top + APART) if (i in left.indices) left[i] = 0
        }
        if (found.size != 5) return null
        found.sortDescending()
        // Faixas de um câmbio de cinco marchas; fora delas é leitura ruim.
        val sane = found[0] in 80f..200f && found[4] in 20f..45f && found.zipWithNext().all { (a, b) -> a / b in 1.12f..2.4f }
        return found.takeIf { sane }
    }

    private companion object {
        const val SLOTS = 100
        const val STEP = 0.03f
        /** ln(13): a menor relação guardada. */
        const val LOW = 2.565f
        const val APART = 3
        const val STEADY = 0.05f
        const val MIN_SPEED = 12f
        const val MIN_RPM = 1300f
        /** 15 segundos em cada marcha. */
        const val ENOUGH = 30
        const val FULL = 4000
        fun slotOf(ratio: Float) = ((ln(ratio) - LOW) / STEP).roundToInt()
    }
}

/** A marcha mais provável agora. null = parado, sem leitura ou desengatado. */
class GearGuess {
    private var gear = 0
    private var candidate = 0
    private var matchedAt = 0L

    fun step(speed: Float?, rpm: Float?, points: List<Int>, ratios: List<Float>?, nowMs: Long): Int? {
        if (speed == null || speed < STOPPED) {
            gear = 0
            candidate = 0
            return null
        }
        // Muito devagar a leitura inteira do OBD erra demais para comparar.
        if (ratios == null || rpm == null || speed < SLOW) {
            matchedAt = nowMs
            candidate = 0
            return bySpeed(speed, points)
        }
        val ratio = rpm / speed
        val index = if (rpm <= 0f) -1 else ratios.indices.minBy { abs(ln(ratio / ratios[it])) }
        if (index >= 0 && abs(ln(ratio / ratios[index])) < CLOSE) {
            // Duas leituras iguais: passando pela troca, o giro cruza outras relações.
            if (candidate == index + 1) {
                gear = candidate
                matchedAt = nowMs
            }
            candidate = index + 1
        } else {
            candidate = 0
        }
        if (nowMs - matchedAt > HOLD_MS) gear = 0
        return gear.takeIf { it > 0 }
    }

    private fun bySpeed(speed: Float, points: List<Int>): Int {
        if (gear == 0) gear = 1
        while (gear <= points.size && speed >= points[gear - 1]) gear++
        while (gear > 1 && speed < points[gear - 2] - BACK) gear--
        return gear
    }

    private companion object {
        const val STOPPED = 3f
        const val SLOW = 10f
        const val CLOSE = 0.10f
        const val HOLD_MS = 1500L
        /** Só reduz 4 km/h abaixo da troca. */
        const val BACK = 4f
    }
}
