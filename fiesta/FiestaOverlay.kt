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
 * Computador de bordo sobre o LiteDash original (decisões do Abraão em
 * 19/12/2026, a partir do vídeo e das fotos do dash dele).
 *
 * NÃO substitui a tela inicial: home, widgets, barra de apps, estrada com o
 * Rocam de costas (farol/freio de [FiestaRoadLights]), mapa e painéis
 * continuam sendo os do LiteDash. Esta camada acrescenta, por cima:
 *
 * 1. Indicadores por ícone no topo direito, sem o texto "Arrefecimento":
 *    temperatura azul normal, âmbar aos 105 °C, vermelha acima de 110 °C;
 *    check engine quando há código de falha; farol azul quando o farol
 *    real está ligado (sinal ILL). Toque abre a Oficina/OBD original.
 * 2. Alerta de segurança "Ligue o farol" se passar de 5 km/h com o farol
 *    desligado (só quando o detector ILL sabe que está desligado; sem
 *    detector aprendido, não inventa estado). Some ao ligar o farol ou
 *    baixar a velocidade; som/voz repetem com intervalo.
 * 3. Minimapa neon circular no lugar do círculo, velocímetro de animais
 *    com ponteiro e digital reais, bomba alternando autonomia, consumo
 *    médio e instantâneo a cada 3 s, e widget de música com
 *    anterior/pausar/próxima. Ver [FiestaBordo.kt].
 * 4. Acima de 110 °C: faixa vermelha + som + voz em pt-BR.
 *
 * Sem dado do OBD, mostra "—" e nunca inventa valor. O OBD é o do próprio
 * LiteDash ([rememberObd]): mesma conexão ELM327, nada duplicado.
 */
@Composable
fun FiestaOverlay(
    d: Dependencies,
    onOpenObd: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { FiestaPrefs(context) }

    // Instala o pacote do Rocam na pasta de carros do LiteDash (uma vez).
    // O normal é já vir instalado pelo patch em LiteDashApp.kt, antes do
    // escaneamento do catálogo; aqui é só rede de segurança. Se nenhum
    // modelo estiver escolhido, pré-seleciona o Rocam (a escolha do
    // usuário em Ajustes → Seu carro sempre vence depois).
    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            FiestaCarPackage.installIfNeeded(context)
        }
        if (d.prefs.carModel == null) d.prefs.carModel = FiestaCarPackage.CAR_ID
    }

    // Liga o OBD do LiteDash e pede os sinais do computador de bordo: o
    // barramento só pergunta o que é mostrado.
    val obd = rememberObd(d)
    val coolant = d.bus.watch(Signal.COOLANT)
    val speed = d.bus.watch(Signal.SPEED)
    val fuelPercent = d.bus.watch(Signal.FUEL)
    val instantConsumption = d.bus.watch(Signal.CONSUMPTION)
    // Vazão de combustível: entra no cálculo do consumo médio da sessão.
    d.bus.watch(Signal.FUEL_RATE)
    val temp = coolant?.toInt()

    // Check engine: códigos do último relatório do motor. Ao conectar, se
    // ainda não houver relatório, lê uma vez (mesma regra da peça Saúde).
    val obdConnected = obd?.state == ObdState.ON
    LaunchedEffect(obd, obdConnected) {
        if (obdConnected && obd?.lastReport == null) obd?.report()
    }
    val report = if (obdConnected) obd?.lastReport else null
    val checkCount = report?.let {
        (it.stored + it.pending + it.permanent).distinct().size
    } ?: 0

    // Farol real pelo detector ILL do LiteDash. Null = ainda não aprendido:
    // sem ícone aceso e sem alerta, para não inventar estado.
    val headlightsOn = rememberLightsNight(d.prefs)
    val headlightAlert = headlightsOn == false && (speed ?: 0f) > 5f

    // Consumo médio da sessão: integra distância e litros desde que a
    // camada abriu. Sem litros medidos, fica null e a bomba mostra "—".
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
    val litersInTank = FuelMath.litersFromPercent(fuelPercent?.toInt())
        ?: FuelMath.litersFromManual(prefs.manualFuelLevel)
    val rangeKm = FuelMath.estimatedRangeKm(litersInTank, avgConsumption)

    val voiceEngine = remember { JarvisVoiceEngine(context) }
    DisposableEffect(voiceEngine) {
        onDispose { voiceEngine.shutdown() }
    }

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

    // Alerta de farol: som/voz ao entrar no estado e repetindo a cada 30 s
    // enquanto andar com o farol desligado.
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

    Box(Modifier.fillMaxSize()) {
        // Minimapa neon circular no lugar do círculo, topo central.
        FiestaCircularMinimap(
            homeSet = prefs.homeLatLng != null,
            speedKmh = speed,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp),
        )

        // Indicadores por ícone, topo direito, sem texto "Arrefecimento".
        FiestaIndicators(
            tempC = temp,
            checkCount = checkCount,
            headlightsOn = headlightsOn,
            headlightAlert = headlightAlert,
            onOpenObd = onOpenObd,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 48.dp, end = 12.dp),
        )

        // Velocímetro de animais, canto inferior esquerdo, acima da barra.
        AnimalSpeedometer(
            speedKmh = speed,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 72.dp),
        )

        // Bomba girando autonomia/médio/instantâneo, centro inferior.
        FiestaFuelRotator(
            rangeKm = rangeKm,
            avgKmPerLiter = avgConsumption,
            instantKmPerLiter = instantConsumption,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 72.dp),
        )

        // Widget de música com pular/pausar, canto inferior direito.
        FiestaMusicWidget(
            d = d,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 72.dp),
        )

        // Alerta de farol desligado andando.
        if (headlightAlert && !alertActive) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 214.dp)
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

        // Faixa de alerta de temperatura, só acima do limite.
        if (alertActive) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 214.dp)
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
