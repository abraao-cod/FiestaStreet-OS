package com.fiestastreetos.fiesta

import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.VehicleBus
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.coroutines.coroutineContext

/**
 * Gravador de viagens do FiestaStreet-OS.
 *
 * Amostra os dados do barramento do carro ([VehicleBus]) enquanto o motor
 * está ligado e salva um resumo ao fim da viagem (temperatura máxima,
 * consumo médio, km e duração). Tudo local, nada vai para a nuvem.
 *
 * Uma viagem começa quando há rotação ou velocidade e termina quando o carro
 * fica parado (sem rotação e sem velocidade) por [IDLE_TO_END_MS].
 */
class FiestaTripRecorder(
    private val bus: VehicleBus,
    private val prefs: FiestaPrefs,
) {
    private var active = false
    private var startedAt = 0L
    private var distanceKm = 0f
    private var fuelUsedLiters = 0f
    private var maxTempC: Int? = null
    private var idleSince = 0L
    private var lastSampleAt = 0L

    /**
     * Loop de amostragem. Rode dentro de um LaunchedEffect do FiestaNav:
     * ele amostra a cada [SAMPLE_MS] e salva a viagem quando ela termina.
     */
    suspend fun run() {
        while (coroutineContext.isActive) {
            sample()
            delay(SAMPLE_MS)
        }
        // Ao sair, fecha uma viagem aberta (se tiver dado suficiente).
        finishIfWorthSaving()
    }

    private fun sample() {
        val now = System.currentTimeMillis()
        val rpm = bus.value(Signal.RPM) ?: 0f
        val speed = bus.value(Signal.SPEED) ?: 0f
        val temp = bus.value(Signal.COOLANT)?.toInt()
        val fuelRate = bus.value(Signal.FUEL_RATE) // L/h
        val running = rpm > 0f || speed > 0f
        if (running) {
            if (!active) {
                active = true
                startedAt = now
                distanceKm = 0f
                fuelUsedLiters = 0f
                maxTempC = null
                idleSince = 0L
            }
            if (lastSampleAt > 0L) {
                val dtHours = (now - lastSampleAt) / 3_600_000f
                if (dtHours in 0f..0.01f) { // ignora saltos grandes (app em pausa)
                    distanceKm += speed * dtHours // km/h * h = km
                    if (fuelRate != null) fuelUsedLiters += fuelRate * dtHours
                }
            }
            if (temp != null) {
                maxTempC = maxOf(maxTempC ?: temp, temp)
            }
            idleSince = 0L
        } else if (active) {
            if (idleSince == 0L) idleSince = now
            if (now - idleSince >= IDLE_TO_END_MS) {
                finishIfWorthSaving()
            }
        }
        lastSampleAt = now
    }

    private fun finishIfWorthSaving() {
        if (!active) return
        active = false
        val now = System.currentTimeMillis()
        val durationMin = (now - startedAt) / 60_000
        // Só salva viagem de verdade: mais de 0,5 km ou mais de 2 minutos.
        if (distanceKm < 0.5f && durationMin < 2) return
        val avg = FuelMath.averageConsumptionKmPerLiter(
            distanceKm, fuelUsedLiters.takeIf { it > 0f },
        )
        prefs.saveTrip(
            TripSummary(
                id = startedAt,
                startedAtEpochMs = startedAt,
                endedAtEpochMs = now,
                distanceKm = distanceKm,
                maxCoolantTempC = maxTempC,
                avgConsumptionKmPerLiter = avg,
                fuelUsedLiters = fuelUsedLiters.takeIf { it > 0f },
            ),
        )
    }

    companion object {
        const val SAMPLE_MS = 5_000L
        const val IDLE_TO_END_MS = 90_000L
    }
}
