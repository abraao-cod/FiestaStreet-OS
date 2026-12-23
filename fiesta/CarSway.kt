package com.fiestastreetos.fiesta

import kotlin.math.ceil
import kotlin.math.pow
import kotlin.random.Random

/**
 * Balanço da carroceria na peça Estrada: molas e amortecedores simples,
 * movidos pela velocidade real. Freando, a frente mergulha; acelerando,
 * a traseira abaixa; andando, o piso treme de leve. Não há sinal de
 * volante, então o carro não inclina em curva.
 *
 * Sem Android nem Compose aqui, para poder testar (tests/CarSwayTest.kt).
 */
class CarSway {
    /** Positivo = frente baixa (freando). Os três são frações pequenas. */
    var pitch = 0f
        private set
    /** Sobe e desce. */
    var heave = 0f
        private set
    /** De um lado para o outro. */
    var roll = 0f
        private set

    private val speed = FloatArray(3)
    private val road = FloatArray(3)
    private val random = Random(3)
    private var smoothKmh = Float.NaN

    fun rest() {
        pitch = 0f
        heave = 0f
        roll = 0f
        speed.fill(0f)
        road.fill(0f)
        smoothKmh = Float.NaN
    }

    fun advance(kmh: Float, seconds: Float) {
        if (seconds <= 0f) return
        if (smoothKmh.isNaN()) smoothKmh = kmh
        // Passo fixo: o balanço é igual a 30 ou a 60 quadros por segundo.
        val steps = ceil(seconds.coerceAtMost(MAX_STEP_S) / TICK_S).toInt()
        val shake = (kmh / 90f).coerceIn(0f, 1f).pow(0.7f)
        repeat(steps) {
            // A diferença para a velocidade suavizada dá a aceleração, sem
            // saltos quando o OBD ou o GPS atualiza devagar.
            val accel = ((kmh - smoothKmh) / 3.6f * FOLLOW).coerceIn(-MAX_ACCEL, MAX_ACCEL)
            smoothKmh += (kmh - smoothKmh) * FOLLOW * TICK_S
            for (i in road.indices) road[i] += (random.nextFloat() * 2f - 1f - road[i]) * ROUGH * TICK_S
            pitch = spring(0, pitch, -accel * DIVE + road[0] * 0.008f * shake, 9f)
            heave = spring(1, heave, road[1] * 0.044f * shake, 11f)
            roll = spring(2, roll, road[2] * 0.044f * shake, 10f)
        }
    }

    private fun spring(i: Int, at: Float, goal: Float, stiffness: Float): Float {
        speed[i] += (stiffness * stiffness * (goal - at) - 2f * DAMPING * stiffness * speed[i]) * TICK_S
        return at + speed[i] * TICK_S
    }

    private companion object {
        const val TICK_S = 1f / 120f
        const val MAX_STEP_S = 0.1f
        const val FOLLOW = 2f
        const val MAX_ACCEL = 7f
        const val DIVE = 0.0052f
        const val DAMPING = 0.28f
        const val ROUGH = 11f
    }
}
