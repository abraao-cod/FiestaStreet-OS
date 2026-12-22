package com.fiestastreetos.fiesta

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.watch
import com.irvingguerra.litedash.rememberObd
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Consumo e autonomia pra vista da estrada (pedido do Abraão em
 * 22/12/2026: toggles de consumo médio, instantâneo e autonomia junto
 * dos dados da viagem). Mesma fonte e mesmo cálculo da bomba de
 * gasolina (FiestaFuelTile): nada de número novo inventado.
 *
 * - Instantâneo: Signal.CONSUMPTION (km/l derivado de velocidade +
 *   vazão/MAF pelo LiteDash; parado, sem leitura).
 * - Médio: km da sessão ÷ litros da sessão (velocidade e
 *   Signal.FUEL_RATE integrados a cada segundo, desde que o dado foi
 *   ligado na peça). Sem distância/litros suficientes, null.
 * - Autonomia: litros no tanque (Signal.FUEL %, PID 0x2F) × consumo
 *   médio (FuelMath). Se o carro não responder o nível, null.
 *
 * Campo null = a peça mostra "—", como os outros dados da viagem.
 */
class FiestaFuelStats(val average: String?, val instant: String?, val range: String?)

@Composable
fun rememberFiestaFuelStats(d: Dependencies, live: Boolean): FiestaFuelStats {
    // Na prévia de Personalizar (live = false) não pede OBD nem acumula:
    // os três mostram "—" e o Abraão julga só o visual/posição.
    if (!live) return FiestaFuelStats(null, null, null)
    rememberObd(d)
    val fuelPercent = d.bus.watch(Signal.FUEL)
    val instant = d.bus.watch(Signal.CONSUMPTION)
    d.bus.watch(Signal.FUEL_RATE)
    d.bus.watch(Signal.SPEED)
    var sessionKm by remember { mutableFloatStateOf(0f) }
    var sessionLiters by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastAt = System.currentTimeMillis()
        while (true) {
            delay(1_000L)
            val now = System.currentTimeMillis()
            val dtHours = (now - lastAt) / 3_600_000f
            lastAt = now
            if (dtHours in 0f..0.01f) {
                sessionKm += (d.bus.value(Signal.SPEED) ?: 0f) * dtHours
                d.bus.value(Signal.FUEL_RATE)?.let { sessionLiters += it * dtHours }
            }
        }
    }
    val avg = FuelMath.averageConsumptionKmPerLiter(
        sessionKm.takeIf { it > 0.2f },
        sessionLiters.takeIf { it > 0f },
    )
    val range = FuelMath.estimatedRangeKm(FuelMath.litersFromPercent(fuelPercent?.toInt()), avg)
    val kmPerLiter = { v: Float? -> v?.let { String.format(Locale("pt", "BR"), "%.1f km/l", it) } }
    return FiestaFuelStats(
        average = kmPerLiter(avg),
        instant = kmPerLiter(instant),
        range = range?.let { "${it.roundToInt()} km" },
    )
}
