package com.fiestastreetos.fiesta

/**
 * Regras dos alertas, sem Android nem Compose, pra dar pra testar
 * (tests/AlertLogicTest.kt). Quem toca e desenha é o FiestaAlertMonitor.
 */
class CoolantAlarm {
    var active = false
        private set
    var muted = false
        private set
    private var lastBeepAt = NEVER
    private var lastSpeakAt = NEVER
    private var lastReadingAt = NEVER

    data class Sound(val beep: Boolean, val speak: Boolean)

    /**
     * Uma passada. O alerta entra ACIMA de 110 °C e só sai abaixo de
     * [CLEAR_BELOW_C] (sem isso, oscilar entre 110 e 111 desfazia o
     * "Entendido"). Enquanto dura, bipe e voz repetem por TEMPO, não
     * por mudança de leitura: parado em 115 °C continua avisando.
     * Leitura perdida não resolve o alerta na hora: espera [LOST_MS].
     */
    fun step(tempC: Float?, now: Long): Sound {
        if (tempC == null) {
            if (active && now - lastReadingAt >= LOST_MS) clear()
            return Sound(beep = false, speak = false)
        }
        lastReadingAt = now
        if (!active && tempC > FiestaConfig.COOLANT_ALERT_C) active = true
        else if (active && tempC < CLEAR_BELOW_C) clear()
        if (!active || muted) return Sound(beep = false, speak = false)
        val beep = now - lastBeepAt >= BEEP_EVERY_MS
        if (beep) lastBeepAt = now
        return Sound(beep, speak = now - lastSpeakAt >= SPEAK_EVERY_MS)
    }

    /** Só conta como falado quando a voz falou mesmo (o TTS demora a ligar). */
    fun spoken(now: Long) {
        lastSpeakAt = now
    }

    /** "Entendido": cala este superaquecimento; o próximo avisa de novo. */
    fun mute() {
        if (active) muted = true
    }

    private fun clear() {
        active = false
        muted = false
        lastBeepAt = NEVER
        lastSpeakAt = NEVER
    }

    companion object {
        const val CLEAR_BELOW_C = 107f
        const val BEEP_EVERY_MS = 10_000L
        const val SPEAK_EVERY_MS = 30_000L
        const val LOST_MS = 30_000L
        private const val NEVER = -1_000_000L
    }
}

/** Quando avisar do farol apagado (Ajustes → Fiesta). */
enum class HeadlightWarning(val label: String) {
    OFF("Desligado"),
    NIGHT("Só à noite"),
    ALWAYS("Sempre"),
}

/** "Ligue o farol": no máximo [MAX_SOUNDS] sons por vez; "Entendido" cala até o farol acender. */
class HeadlightAlarm {
    var active = false
        private set
    private var muted = false
    private var sounds = 0
    private var lastAt = NEVER

    /** Devolve true quando é hora de tocar. */
    fun step(lightsOn: Boolean?, speedKmh: Float?, night: Boolean, mode: HeadlightWarning, now: Long): Boolean {
        if (lightsOn == true) {
            muted = false
            sounds = 0
            lastAt = NEVER
        }
        val due = mode == HeadlightWarning.ALWAYS || (mode == HeadlightWarning.NIGHT && night)
        active = due && !muted && lightsOn == false && (speedKmh ?: 0f) > 5f
        if (!active || sounds >= MAX_SOUNDS || now - lastAt < EVERY_MS) return false
        sounds++
        lastAt = now
        return true
    }

    fun mute() {
        muted = true
        active = false
    }

    companion object {
        const val EVERY_MS = 30_000L
        const val MAX_SOUNDS = 3
        private const val NEVER = -1_000_000L
    }
}

/**
 * Km e litros da sessão. Só soma um trecho quando sabe a velocidade E o
 * gasto: somar km do GPS antes do OBD responder deixava a média alta.
 */
class FuelSession {
    var km = 0f
        private set
    var liters = 0f
        private set
    private var lastAt = -1L

    /** Devolve os litros somados nesta passada. */
    fun add(speedKmh: Float?, litersPerHour: Float?, now: Long): Float {
        val dtMs = if (lastAt < 0) 0L else now - lastAt
        lastAt = now
        if (speedKmh == null || litersPerHour == null || litersPerHour < 0f || dtMs !in 1..MAX_GAP_MS) return 0f
        val h = dtMs / 3_600_000f
        km += speedKmh * h
        val used = litersPerHour * h
        liters += used
        return used
    }

    /** km/l, ou null enquanto não há trecho suficiente. */
    val average: Float?
        get() = if (km > 0.2f) FuelMath.averageConsumptionKmPerLiter(km, liters) else null

    companion object {
        private const val MAX_GAP_MS = 10_000L

        /**
         * Gasto em L/h: o do carro (PID 5E); se ele não der, pelo ar que
         * entra (MAF), com a mesma conta do consumo instantâneo do LiteDash.
         */
        fun litersPerHour(fuelRate: Float?, mafGramsPerSecond: Float?): Float? =
            fuelRate ?: mafGramsPerSecond?.takeIf { it >= 0f }?.let { it * 3600f / (14.7f * 737f) }
    }
}

/** A simulação não pode rodar com o carro andando nem com o motor quente de verdade. */
fun simulationMustStop(realSpeedKmh: Float?, realCoolantC: Float?): Boolean =
    (realSpeedKmh ?: 0f) > 5f || (realCoolantC ?: 0f) >= FiestaConfig.COOLANT_WARN_C
