package com.fiestastreetos.fiesta

/**
 * Alerta de troca de óleo por km E por data — o que vencer primeiro.
 *
 * A última troca é desconhecida; a próxima troca (que o usuário vai fazer
 * em breve) é cadastrada como ponto de partida (km do hodômetro + data) e
 * a contagem começa dela.
 */
data class OilChangeBaseline(
    val odometerKmAtChange: Int,
    val changeDateEpochMs: Long,
)

data class OilStatus(
    val kmRemaining: Int,
    val daysRemaining: Long,
    val dueByKm: Boolean,
    val dueByDate: Boolean,
    val warnSoon: Boolean,
) {
    val due: Boolean get() = dueByKm || dueByDate
}

object OilReminder {

    private const val MILLIS_PER_DAY = 86_400_000L

    fun status(
        baseline: OilChangeBaseline,
        currentOdometerKm: Int,
        nowEpochMs: Long,
    ): OilStatus {
        val kmDriven = (currentOdometerKm - baseline.odometerKmAtChange).coerceAtLeast(0)
        val kmRemaining = (FiestaConfig.OIL_CHANGE_KM - kmDriven).coerceAtLeast(0)
        val daysElapsed = (nowEpochMs - baseline.changeDateEpochMs) / MILLIS_PER_DAY
        val daysRemaining = (FiestaConfig.OIL_CHANGE_DAYS - daysElapsed).coerceAtLeast(0)
        val dueByKm = kmRemaining <= 0
        val dueByDate = daysRemaining <= 0
        val warnSoon = kmRemaining <= FiestaConfig.OIL_WARN_KM || daysRemaining <= 30
        return OilStatus(kmRemaining, daysRemaining, dueByKm, dueByDate, warnSoon)
    }

    fun message(status: OilStatus): String = when {
        status.dueByKm && status.dueByDate ->
            "Troca de óleo vencida por km e por data. Agenda essa troca!"
        status.dueByKm -> "Troca de óleo vencida por km. Agenda essa troca!"
        status.dueByDate -> "Troca de óleo vencida por data. Agenda essa troca!"
        status.warnSoon ->
            "Troca de óleo chegando: faltam ${status.kmRemaining} km ou " +
                "${status.daysRemaining} dias, o que vencer primeiro."
        else ->
            "Óleo ok: faltam ${status.kmRemaining} km ou ${status.daysRemaining} dias."
    }
}
