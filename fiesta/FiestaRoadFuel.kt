package com.fiestastreetos.fiesta

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.watch
import com.irvingguerra.litedash.rememberObd
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Consumo e autonomia pra vista da estrada (pedido do Abraão em
 * 22/12/2026: toggles de consumo médio, instantâneo e autonomia junto
 * dos dados da viagem). Mesma fonte e mesmo cálculo da bomba de
 * gasolina (FiestaFuelTile): nada de número novo inventado.
 *
 * - Instantâneo: Signal.CONSUMPTION (km/l derivado de velocidade +
 *   vazão/MAF pelo LiteDash; parado, sem leitura).
 * - Médio: km ÷ litros da sessão, somados no [FiestaAlertMonitor] só
 *   quando velocidade e gasto existem juntos. Gasto pelo PID 5E ou, se
 *   o carro não der, pelo MAF (mesma conta do instantâneo). É o mesmo
 *   número em todas as peças.
 * - Autonomia: litros no tanque × consumo médio. Nível do PID 0x2F; sem
 *   ele, o nível manual de Ajustes → Fiesta, se foi marcado.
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
    val avg = FiestaAlertMonitor.averageKmPerLiter
    val range = FuelMath.estimatedRangeKm(rememberTankLiters(fuelPercent), avg)
    val kmPerLiter = { v: Float? -> v?.let { String.format(Locale("pt", "BR"), "%.1f km/l", it) } }
    return FiestaFuelStats(
        average = kmPerLiter(avg),
        instant = kmPerLiter(instant),
        range = range?.let { "${it.roundToInt()} km" },
    )
}

/** Litros no tanque: pelo OBD ou, sem ele, pelo nível manual menos o que já foi gasto. */
@Composable
internal fun rememberTankLiters(fuelPercent: Float?): Float? {
    val context = LocalContext.current
    val prefs = remember { FiestaPrefs(context) }
    return FuelMath.litersFromPercent(fuelPercent?.toInt()) ?: prefs.manualFuelLitersLeft
}
