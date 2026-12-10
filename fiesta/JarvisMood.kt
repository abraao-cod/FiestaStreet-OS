package com.fiestastreetos.fiesta

/**
 * Humor/reação do Jarvis a partir dos dados do carro.
 *
 * O rosto do Jarvis é pequeno na tela inicial e grande na tela dedicada.
 * As reações são as definidas no plano: o Jarvis reage como se fosse o
 * próprio carro falando. A prioridade é: crítico > alerta > atenção >
 * combustível baixo > motor frio > normal.
 */
enum class JarvisMood {
    HAPPY,      // tudo normal
    SLEEPY,     // motor frio / carro desligado há pouco
    WORRIED,    // temperatura em atenção ou combustível baixo
    ANGRY,      // temperatura em alerta/crítico — precisa de ação
    SURPRISED,  // falha nova (DTC) apareceu
    THINKING,   // sem dados do OBD ainda (conectando / sem sinal)
    SPEAKING,   // falando um alerta (transitório, volta ao humor de base)
}

data class CarSnapshot(
    val coolantTempC: Int? = null,
    val fuelLevelPercent: Int? = null,
    val rpm: Int? = null,
    val speedKmh: Int? = null,
    val hasNewFault: Boolean = false,
    val obdConnected: Boolean = false,
    val engineRunning: Boolean = false,
)

object JarvisMoodResolver {

    fun resolve(snapshot: CarSnapshot): JarvisMood {
        if (!snapshot.obdConnected) return JarvisMood.THINKING
        if (snapshot.hasNewFault) return JarvisMood.SURPRISED
        val temp = snapshot.coolantTempC
        if (temp != null && temp >= FiestaConfig.COOLANT_ALERT_C) return JarvisMood.ANGRY
        if (temp != null && temp >= FiestaConfig.COOLANT_WARN_C) return JarvisMood.WORRIED
        val fuel = snapshot.fuelLevelPercent
        if (fuel != null && fuel <= FiestaConfig.FUEL_LOW_PERCENT) return JarvisMood.WORRIED
        if (!snapshot.engineRunning) return JarvisMood.SLEEPY
        if (temp != null && temp < 70) return JarvisMood.SLEEPY // motor ainda frio
        return JarvisMood.HAPPY
    }

    /** Frase curta em pt-BR para cada humor (falada pelo TTS e mostrada na tela). */
    fun phrase(mood: JarvisMood, snapshot: CarSnapshot): String = when (mood) {
        JarvisMood.HAPPY -> "Tudo certo por aqui, patrão. Bora rodar."
        JarvisMood.SLEEPY -> "Motor ainda frio. Vou esquentando com calma."
        JarvisMood.WORRIED -> when {
            snapshot.coolantTempC != null &&
                snapshot.coolantTempC >= FiestaConfig.COOLANT_WARN_C ->
                "Atenção, a temperatura está subindo: ${snapshot.coolantTempC} graus."
            snapshot.fuelLevelPercent != null &&
                snapshot.fuelLevelPercent <= FiestaConfig.FUEL_LOW_PERCENT ->
                "O tanque está baixo, só ${snapshot.fuelLevelPercent} por cento. Bora abastecer?"
            else -> "Tem alguma coisa me preocupando. Dá uma olhada no painel."
        }
        JarvisMood.ANGRY -> "Alerta! Temperatura em ${snapshot.coolantTempC ?: "?"} graus, " +
            "acima de ${FiestaConfig.COOLANT_ALERT_C}. Encosta e deixa esfriar!"
        JarvisMood.SURPRISED -> "Opa, apareceu uma falha nova no diagnóstico. Confere lá."
        JarvisMood.THINKING -> "Conectando no carro... cadê o ELM327?"
        JarvisMood.SPEAKING -> "Falando com você, patrão."
    }
}
