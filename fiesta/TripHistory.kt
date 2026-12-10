package com.fiestastreetos.fiesta

/**
 * Histórico de viagens, salvo só na multimídia (nada vai para a nuvem).
 *
 * Cada viagem guarda o que o usuário pediu: temperatura máxima, consumo
 * médio, km rodado e duração. O LiteDash já tem um registro de viagens
 * (`feature/obd/TripLog.kt`); este modelo é o resumo que a tela de
 * Histórico do FiestaStreet-OS mostra, alimentado por ele na integração.
 */
data class TripSummary(
    val id: Long,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val distanceKm: Float,
    val maxCoolantTempC: Int?,
    val avgConsumptionKmPerLiter: Float?,
    val fuelUsedLiters: Float?,
) {
    val durationMinutes: Long
        get() = (endedAtEpochMs - startedAtEpochMs) / 60_000
}

object TripHistory {

    /** Temperatura máxima da viagem a partir das amostras de temperatura. */
    fun maxCoolantTemp(samplesCelsius: List<Int>): Int? =
        samplesCelsius.maxOrNull()

    /** Consumo médio da viagem a partir de distância e litros usados. */
    fun avgConsumption(distanceKm: Float, litersUsed: Float?): Float? =
        FuelMath.averageConsumptionKmPerLiter(distanceKm, litersUsed)

    /** Ordena as viagens da mais recente para a mais antiga. */
    fun mostRecentFirst(trips: List<TripSummary>): List<TripSummary> =
        trips.sortedByDescending { it.startedAtEpochMs }
}
