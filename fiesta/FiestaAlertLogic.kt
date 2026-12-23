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
    /** Subindo, antes do alarme: só o cartão amarelo, sem som. */
    val warming: Boolean get() = warm && !active && !warmMuted
    private var warm = false
    private var warmMuted = false
    private var warmSince = NEVER
    private var lastBeepAt = NEVER
    private var lastSpeakAt = NEVER
    private var lastReadingAt = NEVER
    private var hotSince = NEVER

    data class Sound(val beep: Boolean, val speak: Boolean)

    /**
     * Uma passada. O alerta entra ACIMA do limite (110 °C de fábrica) e só
     * sai [CLEAR_MARGIN_C] abaixo dele (sem isso, oscilar entre 110 e 111 desfazia o
     * "Entendido"). Enquanto dura, bipe e voz repetem por TEMPO, não
     * por mudança de leitura: parado em 115 °C continua avisando.
     * Leitura perdida não resolve o alerta na hora: espera [LOST_MS].
     * Uma leitura solta do adaptador não dispara: só depois de
     * [CONFIRM_MS] seguidos acima, que são duas leituras ou mais.
     */
    fun step(tempC: Float?, now: Long): Sound {
        if (tempC == null) {
            hotSince = NEVER
            warmSince = NEVER
            if ((active || warm) && now - lastReadingAt >= LOST_MS) clear()
            return Sound(beep = false, speak = false)
        }
        lastReadingAt = now
        val warnAt = FiestaConfig.COOLANT_WARN_C
        if (tempC < warnAt) warmSince = NEVER else if (warmSince == NEVER) warmSince = now
        if (warmSince != NEVER && now - warmSince >= CONFIRM_MS) warm = true
        else if (tempC < warnAt - CLEAR_MARGIN_C) {
            warm = false
            warmMuted = false
        }
        if (tempC <= FiestaConfig.COOLANT_ALERT_C) hotSince = NEVER
        else if (hotSince == NEVER) hotSince = now
        if (!active && hotSince != NEVER && now - hotSince >= CONFIRM_MS) active = true
        else if (active && tempC < FiestaConfig.COOLANT_ALERT_C - CLEAR_MARGIN_C) cooled()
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
        if (active) muted = true else warmMuted = true
    }

    /** Alerta desligado em Ajustes: esquece tudo. */
    fun clear() {
        cooled()
        hotSince = NEVER
        warm = false
        warmMuted = false
        warmSince = NEVER
    }

    private fun cooled() {
        active = false
        muted = false
        lastBeepAt = NEVER
        lastSpeakAt = NEVER
    }

    companion object {
        const val CLEAR_MARGIN_C = 3
        /** O OBD lê a temperatura a cada 2 s, ou pouco mais nos clones. */
        const val CONFIRM_MS = 5_000L
        const val BEEP_EVERY_MS = 10_000L
        const val SPEAK_EVERY_MS = 30_000L
        const val LOST_MS = 30_000L
        private const val NEVER = -1_000_000L
    }
}

/** Qual limite está valendo. */
enum class SpeedZone(val label: String) { CITY("Cidade"), ROAD("Estrada") }

/**
 * Limite de velocidade próprio: um para cidade, outro para estrada. Só bipe,
 * nunca voz. Dispara com [CONFIRM_MS] seguidos acima e repete a cada
 * [EVERY_MS] até baixar ou "Entendido"; depois disso só volta a avisar quem
 * andou [REARM_MS] pelo menos [REARM_KMH] abaixo do limite, para não ficar
 * tocando em cima dele. A estrada é escolhida no cartão e volta para cidade
 * com [REST_MS] parado.
 */
class SpeedAlarm {
    var zone = SpeedZone.CITY
        private set
    var active = false
        private set
    private var muted = false
    private var overSince = NEVER
    private var calmSince = NEVER
    private var stoppedSince = NEVER
    private var lastBeepAt = NEVER
    private var lastStepAt = NEVER

    /** Devolve true quando é hora do bipe. */
    fun step(speedKmh: Float?, cityKmh: Int, roadKmh: Int, enabled: Boolean, now: Long): Boolean {
        // Multimídia que dormiu com o carro desligado: outra saída, começa na cidade.
        if (lastStepAt != NEVER && now - lastStepAt >= REST_MS) choose(SpeedZone.CITY)
        lastStepAt = now
        if (speedKmh != null && speedKmh < STOPPED_KMH) {
            if (stoppedSince == NEVER) stoppedSince = now
            if (zone == SpeedZone.ROAD && now - stoppedSince >= REST_MS) choose(SpeedZone.CITY)
        } else {
            stoppedSince = NEVER
        }
        if (!enabled || speedKmh == null) {
            active = false
            overSince = NEVER
            return false
        }
        val limit = if (zone == SpeedZone.ROAD) roadKmh else cityKmh
        if (speedKmh <= limit) overSince = NEVER else if (overSince == NEVER) overSince = now
        if (speedKmh > limit - REARM_KMH) calmSince = NEVER else if (calmSince == NEVER) calmSince = now
        if (calmSince != NEVER && now - calmSince >= REARM_MS) muted = false
        if (overSince != NEVER && now - overSince >= CONFIRM_MS) active = !muted
        else if (speedKmh <= limit - 2) active = false
        if (!active || overSince == NEVER || now - lastBeepAt < EVERY_MS) return false
        lastBeepAt = now
        return true
    }

    fun mute() {
        muted = true
        active = false
    }

    /** Trocar de limite vale na hora e começa a contar de novo. */
    fun choose(to: SpeedZone) {
        zone = to
        active = false
        muted = false
        overSince = NEVER
        calmSince = NEVER
        lastBeepAt = NEVER
    }

    companion object {
        const val CONFIRM_MS = 3_000L
        const val EVERY_MS = 30_000L
        const val REARM_MS = 10_000L
        const val REARM_KMH = 5
        const val REST_MS = 5 * 60_000L
        private const val STOPPED_KMH = 3f
        private const val NEVER = -1_000_000L
    }
}

/** Quando avisar do farol apagado (Ajustes → Fiesta). */
enum class HeadlightWarning(val label: String) {
    OFF("Desligado"),
    NIGHT("Só à noite"),
    ALWAYS("Dia e noite"),
}

/**
 * "Ligue o farol": no máximo [MAX_SOUNDS] sons por vez; "Entendido" cala
 * até o farol acender ou o carro ficar [REST_MS] parado (outra saída, outro
 * aviso). Só vale depois de [CONFIRM_MS] seguidos andando com ele apagado:
 * um pulo do GPS parado não dispara.
 */
class HeadlightAlarm {
    var active = false
        private set
    private var muted = false
    private var sounds = 0
    private var lastAt = NEVER
    private var darkSince = NEVER
    private var stoppedSince = NEVER

    /** Devolve true quando é hora de tocar. */
    fun step(lightsOn: Boolean?, speedKmh: Float?, night: Boolean, mode: HeadlightWarning, now: Long): Boolean {
        val moving = (speedKmh ?: 0f) > 5f
        if (moving) stoppedSince = NEVER else if (stoppedSince == NEVER) stoppedSince = now
        if (lightsOn == true || (stoppedSince != NEVER && now - stoppedSince >= REST_MS)) {
            muted = false
            sounds = 0
            lastAt = NEVER
        }
        if (!moving || lightsOn != false) darkSince = NEVER else if (darkSince == NEVER) darkSince = now
        val confirmed = darkSince != NEVER && now - darkSince >= CONFIRM_MS
        val due = mode == HeadlightWarning.ALWAYS || (mode == HeadlightWarning.NIGHT && night)
        active = due && !muted && confirmed
        if (!active || sounds >= MAX_SOUNDS || now - lastAt < EVERY_MS) return false
        sounds++
        lastAt = now
        return true
    }

    fun mute() {
        muted = true
        active = false
    }

    /** Começou ou parou a simulação: o que ela contou não vale para o carro, nem o contrário. */
    fun clear() {
        active = false
        muted = false
        sounds = 0
        lastAt = NEVER
        darkSince = NEVER
        stoppedSince = NEVER
    }

    companion object {
        const val EVERY_MS = 30_000L
        const val MAX_SOUNDS = 3
        const val CONFIRM_MS = 5_000L
        const val REST_MS = 5 * 60_000L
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
    (realSpeedKmh ?: 0f) > 5f || (realCoolantC ?: 0f) >= FiestaConfig.SIMULATION_STOP_C
