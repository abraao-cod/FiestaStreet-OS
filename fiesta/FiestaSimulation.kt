package com.fiestastreetos.fiesta

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.Source
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min

/**
 * Modo de simulação (pedido do Abraão em 22/12/2026): ver tudo
 * funcionando parado, sem sair com o carro.
 *
 * Injeta dados fictícios na fonte única do LiteDash (o VehicleBus,
 * fonte SIM com prioridade máxima — seção 16 do apply-fiesta.py),
 * então todas as peças que já leem o barramento respondem igual ao
 * dado real: velocímetro, cluster, medidores, estrada e luz de
 * freio (derivada da velocidade), consumo/autonomia, alertas de
 * arrefecimento e de farol. Nada de tela duplicada.
 *
 * Ciclo de ~2 minutos, repetindo: sai do parado, acelera até ~60,
 * depois ~95, freada forte até ~40 (luz de freio forte), para,
 * arranca de novo e para. O arrefecimento sobe de frio até a faixa
 * normal (~92 °C) e, uma vez por ciclo, passa do alarme por alguns
 * segundos pra testar o banner/som de alerta. O farol simulado fica
 * apagado no começo andando (dispara o "Ligue o farol"), acende no
 * meio do ciclo e apaga no fim.
 *
 * Desligar limpa a fonte SIM na hora e volta o dado real (OBD/GPS).
 * Trava de segurança (FiestaAlertMonitor): para sozinha se o carro
 * andar acima de 5 km/h, se o motor real passar de 105 °C ou em 10 min.
 * Não persiste: fechou o app, a simulação nasce desligada — nunca
 * confundir com dado real. Enquanto ativa, a home mostra faixa
 * "MODO SIMULAÇÃO" e botão pra parar (ver FiestaOverlay).
 */
object FiestaSimulation {
    var enabled by mutableStateOf(false)
    var headlights by mutableStateOf(false)

    /** Desliga já e devolve o dado real, sem esperar a tela redesenhar. */
    fun stop(d: Dependencies) {
        enabled = false
        headlights = false
        d.bus.clear(Source.SIM)
    }
}

/** Interpolação linear entre pontos (segundo, valor) do ciclo. */
private fun track(t: Float, points: List<Pair<Float, Float>>): Float {
    if (t <= points.first().first) return points.first().second
    for (i in 1 until points.size) {
        val (t1, v1) = points[i]
        if (t <= t1) {
            val (t0, v0) = points[i - 1]
            return v0 + (v1 - v0) * (t - t0) / (t1 - t0)
        }
    }
    return points.last().second
}

private val SPEED_TRACK = listOf(
    0f to 0f, 5f to 0f, 20f to 60f, 35f to 62f, 50f to 95f,
    65f to 98f, 72f to 40f, 80f to 38f, 90f to 0f, 100f to 0f,
    112f to 45f, 116f to 20f, 120f to 0f,
)
/** Pico da curva; ao tocar, vira 2 °C acima do alarme escolhido. */
private const val PEAK = 112f
private val COOLANT_TRACK = listOf(
    0f to 32f, 30f to 70f, 60f to 92f, 90f to 94f, 100f to PEAK,
    114f to PEAK, 119f to 94f, 120f to 92f,
)
private const val CYCLE_SECONDS = 120f

/**
 * Roda a simulação enquanto [FiestaSimulation.enabled]. Chamado uma
 * vez no FiestaOverlay (home). Publica a cada 250 ms.
 */
@Composable
fun rememberFiestaSimulation(d: Dependencies) {
    val enabled = FiestaSimulation.enabled
    DisposableEffect(enabled) {
        onDispose {
            if (enabled) {
                d.bus.clear(Source.SIM)
                FiestaSimulation.headlights = false
            }
        }
    }
    LaunchedEffect(enabled) {
        if (!enabled) return@LaunchedEffect
        var t = 0f
        var fuel = 62f
        var lastSpeed = 0f
        while (FiestaSimulation.enabled) {
            val speed = track(t, SPEED_TRACK)
            val accel = (speed - lastSpeed) * 4f // km/h por segundo
            lastSpeed = speed
            // Passa do alarme escolhido em Ajustes, seja qual for.
            val coolant = track(t, COOLANT_TRACK).let { if (it <= 94f) it else 94f + (it - 94f) * (FiestaConfig.COOLANT_ALERT_C + 2 - 94f) / (PEAK - 94f) }
            FiestaSimulation.headlights = t in 25f..95f
            val rpm = if (speed < 1f) 850f else min(5200f, 1300f + speed * 27f + max(0f, accel) * 60f)
            val throttle = when {
                speed < 1f -> 4f
                accel > 1f -> min(85f, 35f + accel * 8f)
                accel < -1f -> 0f
                else -> 22f
            }
            val fuelRate = 0.8f + speed * 0.045f + max(0f, accel) * 0.25f
            fuel = max(5f, fuel - fuelRate / 3600f * 0.25f / 0.55f)
            val bus = d.bus
            bus.publish(Signal.SPEED, speed, Source.SIM)
            bus.publish(Signal.RPM, rpm, Source.SIM)
            bus.publish(Signal.COOLANT, coolant, Source.SIM)
            bus.publish(Signal.FUEL, fuel, Source.SIM)
            bus.publish(Signal.FUEL_RATE, fuelRate, Source.SIM)
            bus.publish(Signal.CONSUMPTION, if (speed > 3f) speed / fuelRate else 0f, Source.SIM)
            bus.publish(Signal.THROTTLE, throttle, Source.SIM)
            bus.publish(Signal.LOAD, min(95f, 18f + throttle * 0.8f), Source.SIM)
            bus.publish(Signal.VOLTAGE, 14.1f, Source.SIM)
            bus.publish(Signal.INTAKE, 36f, Source.SIM)
            delay(250)
            t += 0.25f
            if (t >= CYCLE_SECONDS) t = 0f
        }
    }
}

/** Botão discreto no canto da home: liga/desliga a simulação. */
@Composable
fun FiestaSimulationButton(d: Dependencies, modifier: Modifier = Modifier) {
    val on = FiestaSimulation.enabled
    Box(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (on) Color(0xFFD32F2F) else Color(0x66000000))
            .clickable { if (on) FiestaSimulation.stop(d) else FiestaSimulation.enabled = true }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        FiestaText(
            if (on) "Parar simulação" else "Simulação",
            size = 13.sp,
            color = Color.White,
            bold = on,
        )
    }
}

/** Faixa de aviso enquanto a simulação está ativa. */
@Composable
fun FiestaSimulationBanner(modifier: Modifier = Modifier) {
    if (!FiestaSimulation.enabled) return
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFFFC107))
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        FiestaText(
            // Numa tela estreita, a frase curta: sempre uma linha só.
            if (LocalConfiguration.current.screenWidthDp < 480) "SIMULAÇÃO — dados fictícios" else "MODO SIMULAÇÃO — dados fictícios, não é o carro",
            size = 14.sp,
            color = Color(0xFF212121),
            bold = true,
            maxLines = 1,
        )
    }
}
