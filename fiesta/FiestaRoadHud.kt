package com.fiestastreetos.fiesta

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.watch
import com.irvingguerra.litedash.feature.obd.ObdState
import com.irvingguerra.litedash.rememberLightsNight
import com.irvingguerra.litedash.rememberObd
import kotlinx.coroutines.delay

/**
 * HUD da vista do carro em movimento (aprovado pelo Abraão em 19/12/2026,
 * "Perfeito bora fazer"): minimapa neon circular no topo central, indicadores
 * por ícone no topo direito, velocímetro de animais no canto inferior
 * esquerdo, bomba alternando autonomia/médio/instantâneo a cada 3 s no centro
 * inferior e widget de música no canto inferior direito.
 *
 * Só aparece nessa vista (patch em Road.kt, tela grande e ao vivo): a home
 * NÃO muda. A estrada, o farol (ILL) e a luz de freio já são os do LiteDash +
 * [FiestaRoadLights]. Sem dado do OBD, mostra "—"/"sem leitura", nunca
 * inventa valor. Sem ABS, sem Jarvis.
 */
@Composable
fun FiestaRoadHud(d: Dependencies, configData: String = "", widthDp: Float = 1024f, heightDp: Float = 600f) {
    // Adaptacao horizontal (19/12/2026): a multimidia fica presa deitada e
    // cada tema da a peca Estrada um tamanho; o HUD se adapta ao tamanho
    // real da vista pra nenhum dado importante sumir. Grande = completo;
    // medio (tela dividida, peca larga) = completo reduzido; pequeno
    // (peca dos temas Pista/Esmeralda/Bosque) = indicadores + bomba +
    // alertas, que sao o dado importante; minimapa/animais/musica voltam
    // na vista grande ao tocar no carro.
    val tier = when {
        widthDp >= 700f && heightDp >= 400f -> 2
        widthDp >= 480f && heightDp >= 320f -> 1
        else -> 0
    }
    val fit = when (tier) {
        2 -> minOf(1f, widthDp / 1024f, heightDp / 600f).coerceAtLeast(0.8f)
        1 -> 0.66f
        else -> 0.8f
    }
    val alertTop = when (tier) { 2 -> 196.dp; 1 -> 120.dp; else -> 56.dp }
    val hud = FiestaHudConfig.parse(configData)
    val context = LocalContext.current
    val prefs = remember { FiestaPrefs(context) }
    val obd = rememberObd(d)
    val coolant = d.bus.watch(Signal.COOLANT)
    val speed = d.bus.watch(Signal.SPEED)
    val fuelPercent = d.bus.watch(Signal.FUEL)
    val instantConsumption = d.bus.watch(Signal.CONSUMPTION)
    d.bus.watch(Signal.FUEL_RATE)
    val temp = coolant?.toInt()

    // Check engine: códigos do último relatório do motor; ao conectar, lê
    // uma vez se ainda não houver relatório (mesma regra da peça Saúde).
    val obdConnected = obd?.state == ObdState.ON
    LaunchedEffect(obd, obdConnected) {
        if (obdConnected && obd?.lastReport == null) obd?.report()
    }
    val report = if (obdConnected) obd?.lastReport else null
    val checkCount = report?.let {
        (it.stored + it.pending + it.permanent).distinct().size
    } ?: 0

    // Farol real pelo detector ILL. Null = não aprendido: sem ícone e sem
    // alerta, para não inventar estado.
    val headlightsOn = rememberLightsNight(d.prefs)
    val headlightAlert = headlightsOn == false && (speed ?: 0f) > 5f

    // Consumo médio da sessão nesta vista: integra distância e litros.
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
                val v = d.bus.value(Signal.SPEED) ?: 0f
                val rate = d.bus.value(Signal.FUEL_RATE)
                sessionKm += v * dtHours
                if (rate != null) sessionLiters += rate * dtHours
            }
        }
    }
    val avgConsumption = FuelMath.averageConsumptionKmPerLiter(
        sessionKm.takeIf { it > 0.2f },
        sessionLiters.takeIf { it > 0f },
    )
    // Autonomia só com nível real do PID 0x2F: sem leitura, "sem leitura"
    // (o nível manual das Ajustes não vira número fingido aqui).
    val litersInTank = FuelMath.litersFromPercent(fuelPercent?.toInt())
    val rangeKm = FuelMath.estimatedRangeKm(litersInTank, avgConsumption)

    val voiceEngine = remember { JarvisVoiceEngine(context) }
    DisposableEffect(voiceEngine) {
        onDispose { voiceEngine.shutdown() }
    }

    // Alerta de farol desligado andando: som/voz ao entrar e a cada 30 s.
    var lastHeadlightWarnAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(headlightAlert) {
        if (!headlightAlert) {
            lastHeadlightWarnAt = 0L
            return@LaunchedEffect
        }
        while (true) {
            val now = System.currentTimeMillis()
            if (now - lastHeadlightWarnAt >= 30_000L) {
                lastHeadlightWarnAt = now
                voiceEngine.beep()
                if (prefs.voiceAlerts) voiceEngine.speak("Ligue o farol!")
            }
            delay(5_000L)
        }
    }

    // Temperatura acima de 110 °C: faixa + som/voz (a home já faz o mesmo;
    // aqui a vista da via não pode ficar sem o aviso).
    val alertActive = temp != null && temp > FiestaConfig.COOLANT_ALERT_C
    var alertMuted by remember { mutableStateOf(false) }
    var lastSpokenAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(alertActive) {
        if (!alertActive) alertMuted = false
    }
    LaunchedEffect(temp) {
        if (temp != null && temp > FiestaConfig.COOLANT_ALERT_C && !alertMuted) {
            voiceEngine.beep()
            if (prefs.voiceAlerts) {
                val now = System.currentTimeMillis()
                if (now - lastSpokenAt >= JarvisVoice.ALERT_REPEAT_INTERVAL_MS) {
                    lastSpokenAt = now
                    voiceEngine.speak(
                        "Atenção: temperatura do arrefecimento em $temp graus, acima de " +
                            "${FiestaConfig.COOLANT_ALERT_C}. Encosta e deixa esfriar!",
                    )
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        // Farol ligado: ícone azul grande no topo esquerdo, como na prévia.
        if (headlightsOn == true) {
            Box(Modifier.align(Alignment.TopStart).padding(top = 54.dp, start = 36.dp)) {
                FiestaHeadlightIcon(on = true, modifier = Modifier.padding(0.dp))
            }
        }

        // Minimapa neon circular no lugar do círculo, topo central. É o mapa
        // vivo real do LiteDash (LiveMap) recortado em círculo; a próxima
        // curva só aparece com navegação ativa, senão modo Livre.
        hud.getValue(FiestaHudElement.MINIMAP).takeIf { it.show && tier > 0 }?.let { item ->
            FiestaCircularMinimap(
                d = d,
                speedKmh = speed,
                modifier = Modifier
                    .align(item.alignment)
                    .padding(14.dp)
                    .fiestaHudScale(item, fit),
            )
        }

        // Indicadores por ícone, topo direito.
        hud.getValue(FiestaHudElement.INDICATORS).takeIf { it.show }?.let { item ->
            FiestaIndicators(
                tempC = temp,
                checkCount = checkCount,
                headlightsOn = headlightsOn,
                headlightAlert = headlightAlert,
                onOpenObd = {},
                modifier = Modifier
                    .align(item.alignment)
                    .padding(14.dp)
                    .fiestaHudScale(item, fit),
            )
        }

        hud.getValue(FiestaHudElement.ANIMALS).takeIf { it.show && tier > 0 }?.let { item ->
            AnimalSpeedometer(
                speedKmh = speed,
                modifier = Modifier
                    .align(item.alignment)
                    .padding(14.dp)
                    .fiestaHudScale(item, fit),
            )
        }

        hud.getValue(FiestaHudElement.FUEL).takeIf { it.show }?.let { item ->
            FiestaFuelRotator(
                rangeKm = rangeKm,
                avgKmPerLiter = avgConsumption,
                instantKmPerLiter = instantConsumption,
                modifier = Modifier
                    .align(item.alignment)
                    .padding(14.dp)
                    .fiestaHudScale(item, fit),
            )
        }

        hud.getValue(FiestaHudElement.MUSIC).takeIf { it.show && tier > 0 }?.let { item ->
            FiestaMusicWidget(
                d = d,
                modifier = Modifier
                    .align(item.alignment)
                    .padding(14.dp)
                    .fiestaHudScale(item, fit),
            )
        }

        if (headlightAlert && !alertActive) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = alertTop)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xE65A3700))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FiestaHeadlightIcon(on = false, alert = true)
                    FiestaText(
                        "  Ligue o farol",
                        size = 22.sp,
                        color = Color(0xFFFFD978),
                        bold = true,
                    )
                }
            }
        }

        if (alertActive) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = alertTop)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFD32F2F))
                    .padding(12.dp),
            ) {
                Column {
                    FiestaText(
                        "ALERTA: arrefecimento em $temp °C — encoste e deixe o motor esfriar!",
                        size = 16.sp,
                        color = Color.White,
                        bold = true,
                    )
                    Row(Modifier.padding(top = 6.dp)) {
                        FiestaButton(
                            "Entendido (silenciar voz)",
                            { alertMuted = true },
                            Modifier,
                        )
                    }
                }
            }
        }
    }
}
