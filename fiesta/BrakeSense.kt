package com.fiestastreetos.fiesta

// Quando acender a luz de freio do desenho, sem Android nem Compose
// (tests/SenseTest.kt). Não há sinal de pedal no OBD: vale a queda da velocidade.

object BrakeLight {
    /** Queda mínima (km/h) dentro da janela pra considerar freada. */
    const val DROP_KMH = 3f
    /** Janela de observação da queda (ms). */
    const val WINDOW_MS = 1500L
    /** Abaixo disso não acende (manobra/parado). */
    const val MIN_SPEED_KMH = 8f
    /** Tempo mínimo aceso depois de acender (ms), anti-piscada. */
    const val HOLD_MS = 900L
    /** Parado: velocidade ate aqui (km/h) acende a lanterna suave. */
    const val STOPPED_KMH = 1f
    /** Brilho parado (suave, continuo) x freando (forte). */
    const val STOPPED_ALPHA = 0.30f
    const val BRAKING_ALPHA = 1.0f
}

/** A luz de freio: acende quando a velocidade cai depressa e apaga quando ela para de cair. */
class BrakeSense {
    private val times = ArrayDeque<Long>()
    private val speeds = ArrayDeque<Float>()
    private var braking = false
    private var since = 0L

    /** Uma leitura (ou a mesma de antes, com o tempo passando). Devolve se a luz está acesa. */
    fun step(speed: Float?, nowMs: Long): Boolean {
        if (speed == null) {
            times.clear()
            speeds.clear()
            braking = false
            return false
        }
        times.addLast(nowMs)
        speeds.addLast(speed)
        while (times.first() < nowMs - BrakeLight.WINDOW_MS) {
            times.removeFirst()
            speeds.removeFirst()
        }
        val drop = speeds.max() - speed
        if (!braking) {
            if (speed >= BrakeLight.MIN_SPEED_KMH && drop >= BrakeLight.DROP_KMH) {
                braking = true
                since = nowMs
            }
        } else if (nowMs - since >= BrakeLight.HOLD_MS && drop < BrakeLight.DROP_KMH / 2) {
            braking = false
        }
        return braking
    }
}

/** A velocidade de giro (graus/s) a partir do rumo do sensor, em janelas de pelo menos [MIN_MS]. */
class TurnSense {
    private var heading = Float.NaN
    private var at = 0L
    var rate = 0f
        private set

    fun step(degrees: Float, nowMs: Long) {
        val passed = nowMs - at
        // O sensor avisa a cada 20 a 60 ms: a janela só fecha quando dá para medir.
        if (!heading.isNaN() && passed < MIN_MS) return
        if (!heading.isNaN() && passed <= MAX_MS) {
            val turned = ((degrees - heading) % 360f + 540f) % 360f - 180f
            rate = turned / (passed / 1000f)
        } else rate = 0f
        heading = degrees
        at = nowMs
    }

    private companion object {
        const val MIN_MS = 100L
        const val MAX_MS = 2_000L
    }
}
