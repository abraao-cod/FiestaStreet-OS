package com.fiestastreetos.fiesta

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.KeepTripRunning
import com.irvingguerra.litedash.core.ui.Card
import com.irvingguerra.litedash.core.ui.Label
import com.irvingguerra.litedash.core.ui.LocalColors
import com.irvingguerra.litedash.core.ui.Typography
import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.watch
import com.irvingguerra.litedash.feature.dashboard.TileTypes
import com.irvingguerra.litedash.rememberObd
import com.irvingguerra.litedash.rememberTripStats
import com.irvingguerra.litedash.speedText
import com.irvingguerra.litedash.speedUnit
import java.util.Locale
import kotlin.math.roundToInt

/** Um dado por cartão, para montar a Estrada e a tela inicial como quiser. */
enum class FiestaDatum(val type: String, val label: String) {
    SPEED(TileTypes.FIESTA_DATA_SPEED, "Velocidade"),
    DISTANCE(TileTypes.FIESTA_DATA_DISTANCE, "Distância"),
    TIME(TileTypes.FIESTA_DATA_TIME, "Tempo"),
    AVERAGE(TileTypes.FIESTA_DATA_AVERAGE, "Média"),
    COOLANT(TileTypes.FIESTA_DATA_COOLANT, "Arrefecimento"),
    CONSUMPTION(TileTypes.FIESTA_DATA_CONSUMPTION, "Consumo médio"),
    INSTANT(TileTypes.FIESTA_DATA_INSTANT, "Consumo agora"),
    RANGE(TileTypes.FIESTA_DATA_RANGE, "Autonomia"),
    RPM(TileTypes.FIESTA_DATA_RPM, "RPM"),
    FUEL(TileTypes.FIESTA_DATA_FUEL, "Combustível"),
    VOLTAGE(TileTypes.FIESTA_DATA_VOLTAGE, "Bateria"),
    ;

    companion object {
        val TYPES = entries.map { it.type }.toSet()
        fun of(type: String) = entries.firstOrNull { it.type == type } ?: SPEED
    }
}

private class DatumReading(val value: String?, val unit: String, val color: Color? = null)

/** O cartão de um dado: o número do tamanho que couber, a unidade e o nome. Sem leitura, "—". */
@Composable
fun FiestaDataTile(d: Dependencies, datum: FiestaDatum) {
    val c = LocalColors.current
    val r = read(d, datum)
    Card(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
            val w = maxWidth.value
            val h = maxHeight.value
            val text = r.value ?: "—"
            val named = h >= NAMED_H
            val room = if (named) h * 0.62f else h
            // Numa fonte normal, cada letra ocupa pouco mais de meia altura.
            val letters = text.length + if (r.value != null && r.unit.isNotEmpty()) r.unit.length * UNIT_SHARE + 0.5f else 0f
            val size = minOf(room * 0.80f, w / (letters.coerceAtLeast(2f) * 0.60f)).coerceIn(12f, 110f)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (named) Label(datum.label, Typography.small.copy(fontSize = (h * 0.17f).coerceIn(11f, 20f).fixed()), c.textMuted, maxLines = 1)
                Row(verticalAlignment = Alignment.Bottom) {
                    Label(text, Typography.clock.copy(fontSize = size.fixed()), r.color ?: if (r.value == null) c.textMuted else c.text, maxLines = 1)
                    if (r.value != null && r.unit.isNotEmpty()) Box(Modifier.padding(start = 4.dp, bottom = (size * 0.14f).dp)) {
                        Label(r.unit, Typography.small.copy(fontSize = (size * UNIT_SHARE).coerceAtLeast(10f).fixed()), c.textMuted, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun read(d: Dependencies, datum: FiestaDatum): DatumReading {
    rememberObd(d)
    val c = LocalColors.current
    val pt = Locale("pt", "BR")
    return when (datum) {
        FiestaDatum.SPEED -> {
            KeepTripRunning(d.trip)
            val miles = d.prefs.units.miles
            val v = d.bus.watch(Signal.SPEED)
            DatumReading(v?.let { speedText(it, miles) }, speedUnit(miles))
        }
        FiestaDatum.DISTANCE, FiestaDatum.TIME, FiestaDatum.AVERAGE -> {
            KeepTripRunning(d.trip)
            val s = rememberTripStats(d.trip, d.prefs.units.miles)
            when (datum) {
                FiestaDatum.DISTANCE -> DatumReading(s.distance, s.unit)
                FiestaDatum.TIME -> DatumReading(s.time, "h")
                else -> DatumReading(s.average?.substringBefore(' '), s.average?.substringAfter(' ', "").orEmpty())
            }
        }
        FiestaDatum.COOLANT -> {
            val v = d.bus.watch(Signal.COOLANT)
            DatumReading(
                v?.roundToInt()?.toString(), "°C",
                when {
                    v == null -> null
                    v > FiestaConfig.COOLANT_ALERT_C -> c.danger
                    v >= FiestaConfig.COOLANT_WARN_C -> c.warning
                    else -> null
                },
            )
        }
        FiestaDatum.CONSUMPTION -> DatumReading(FiestaAlertMonitor.averageKmPerLiter?.let { String.format(pt, "%.1f", it) }, "km/l")
        FiestaDatum.INSTANT -> DatumReading(d.bus.watch(Signal.CONSUMPTION)?.let { String.format(pt, "%.1f", it) }, "km/l")
        FiestaDatum.RANGE -> {
            val liters = rememberTankLiters(d.bus.watch(Signal.FUEL))
            DatumReading(FuelMath.estimatedRangeKm(liters, FiestaAlertMonitor.averageKmPerLiter)?.roundToInt()?.toString(), "km")
        }
        FiestaDatum.RPM -> DatumReading(d.bus.watch(Signal.RPM)?.let { ((it / 50f).roundToInt() * 50).toString() }, "")
        FiestaDatum.FUEL -> {
            val read = d.bus.watch(Signal.FUEL)
            val percent = read ?: rememberTankLiters(null)?.let { it / FiestaConfig.FUEL_TANK_LITERS * 100f }
            // "≈" = nível marcado à mão.
            DatumReading(percent?.let { (if (read == null) "≈" else "") + it.roundToInt() }, "%", c.warning.takeIf { percent != null && percent <= FiestaConfig.FUEL_LOW_PERCENT })
        }
        FiestaDatum.VOLTAGE -> DatumReading(d.bus.watch(Signal.VOLTAGE)?.let { String.format(pt, "%.1f", it) }, "V")
    }
}

/** Letra em dp: cabe também com a fonte do sistema aumentada. */
@Composable
private fun Float.fixed(): TextUnit = with(LocalDensity.current) { this@fixed.dp.toSp() }

private const val NAMED_H = 52f
private const val UNIT_SHARE = 0.36f
