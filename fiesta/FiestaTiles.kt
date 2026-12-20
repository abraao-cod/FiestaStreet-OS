package com.fiestastreetos.fiesta

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.core.ui.Card
import com.irvingguerra.litedash.core.ui.LocalColors
import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.watch
import com.irvingguerra.litedash.feature.obd.ObdState
import com.irvingguerra.litedash.rememberLightsNight
import com.irvingguerra.litedash.rememberObd
import kotlinx.coroutines.delay

/**
 * Peças nativas do FiestaStreet-OS (correção de rumo do Abraão,
 * 19/12/2026): nada de HUD sobreposto. Cada elemento é uma peça da grade
 * como as do LiteDash — mesmo cartão (Card do core/ui, cantos e vidro do
 * tema), arrastável e redimensionável em Personalizar, oferecida em
 * Adicionar widget. Registro via patches em Model.kt (tipos), Tiles.kt
 * (TileSpecs), Home.kt (TileContent) e Panels.kt (grupo/ícone).
 *
 * O conteúdo se escala pra caber na célula sem corte em 1024×600
 * horizontal, em qualquer tema. Dados reais do OBD/GPS do LiteDash;
 * sem leitura, "sem leitura"/"—", nunca valor inventado.
 */

/** Encaixa [content] (desenhado em [baseW]×[baseH] dp) na célula, sem corte. */
@Composable
private fun FiestaTileCard(
    baseW: Float,
    baseH: Float,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Card(Modifier.fillMaxSize()) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val fit = minOf(maxWidth.value / baseW, maxHeight.value / baseH, 1.15f).coerceAtLeast(0.4f)
            Box(Modifier.graphicsLayer { scaleX = fit; scaleY = fit }) { content() }
        }
    }
}

/** Minimapa circular: mapa vivo real do LiteDash (posição/direção do GPS). */
@Composable
fun FiestaMinimapTile(d: Dependencies, tileId: String) {
    val speed = d.bus.watch(Signal.SPEED)
    Card(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
            FiestaCircularMinimap(d = d, speedKmh = speed, tileId = tileId)
        }
    }
}

/** Indicadores: arrefecimento, check engine e farol, como peça. */
@Composable
fun FiestaIndicatorsTile(d: Dependencies, onOpenObd: () -> Unit) {
    val obd = rememberObd(d)
    val temp = d.bus.watch(Signal.COOLANT)?.toInt()
    val speed = d.bus.watch(Signal.SPEED)
    val obdConnected = obd?.state == ObdState.ON
    LaunchedEffect(obd, obdConnected) {
        if (obdConnected && obd?.lastReport == null) obd?.report()
    }
    val checkCount = if (obdConnected) {
        obd?.lastReport?.let { (it.stored + it.pending + it.permanent).distinct().size } ?: 0
    } else 0
    val headlightsOn = rememberLightsNight(d.prefs)
    FiestaTileCard(210f, 52f) {
        FiestaIndicators(
            tempC = temp,
            checkCount = checkCount,
            headlightsOn = headlightsOn,
            headlightAlert = headlightsOn == false && (speed ?: 0f) > 5f,
            onOpenObd = onOpenObd,
        )
    }
}

/**
 * Farol sozinho, grande e visível (pedido do Abraão em 20/12/2026: o
 * farol dentro de Indicadores ele não achou). Estado pelo sinal ILL que
 * o LiteDash já aprende (CarLights/rememberLightsNight): azul aceso,
 * cinza apagado e "sem leitura" honesto quando não há sinal aprendido
 * nem ILL de fábrica. Andando acima de 5 km/h com o farol apagado, o
 * alerta "Ligue o farol" aparece na própria peça. Toque abre Ajustes →
 * Aparência, onde fica o "Aprender" do sinal.
 */
@Composable
fun FiestaHeadlightTile(d: Dependencies, onOpenAppearance: () -> Unit) {
    val headlightsOn = rememberLightsNight(d.prefs)
    val speed = d.bus.watch(Signal.SPEED)
    val alert = headlightsOn == false && (speed ?: 0f) > 5f
    val colors = LocalColors.current
    val (title, subtitle, titleColor) = when {
        alert -> Triple("Ligue o farol", "andando com o farol apagado", Color(0xFFFFB020))
        headlightsOn == true -> Triple("Farol aceso", "sinal ILL do carro", Color(0xFF35A7FF))
        headlightsOn == false -> Triple("Farol apagado", "sinal ILL do carro", colors.textMuted)
        else -> Triple("Farol: sem leitura", "toque pra aprender o sinal", colors.textMuted)
    }
    FiestaTileCard(400f, 92f, onClick = onOpenAppearance) {
        Row(
            Modifier
                .then(
                    if (alert) {
                        Modifier
                            .background(Color(0xFF5A3700).copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .border(2.dp, Color(0xFFFFB020), RoundedCornerShape(14.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    } else {
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    },
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Ícone do farol ampliado: é a peça inteira dele, tem que se
            // ver de longe. O desenho é o mesmo dos Indicadores.
            Box(
                Modifier
                    .padding(horizontal = 28.dp, vertical = 18.dp)
                    .graphicsLayer { scaleX = 2.1f; scaleY = 2.1f },
            ) {
                FiestaHeadlightIcon(on = headlightsOn == true, alert = alert)
            }
            Column {
                FiestaText(title, size = 24.sp, color = titleColor, bold = true)
                FiestaText(subtitle, size = 13.sp, color = colors.textMuted, bold = true)
            }
        }
    }
}

/** Bomba rotativa: autonomia → consumo médio → instantâneo, a cada 3 s. */
@Composable
fun FiestaFuelTile(d: Dependencies) {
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
    FiestaTileCard(210f, 72f) {
        FiestaFuelRotator(rangeKm = range, avgKmPerLiter = avg, instantKmPerLiter = instant)
    }
}

/** Velocímetro de animais: ponteiro e digital reais, nomes sem emoji. */
@Composable
fun FiestaAnimalsTile(d: Dependencies) {
    val speed = d.bus.watch(Signal.SPEED)
    FiestaTileCard(260f, 158f) {
        AnimalSpeedometer(speedKmh = speed)
    }
}

/**
 * Alerta "Ligue o farol" (acima de 5 km/h com farol desligado, ILL
 * aprendido): som/voz a cada 30 s. Vive no FiestaOverlay, sempre
 * visível na home em qualquer tema — não é bloco do HUD removido.
 */
@Composable
fun FiestaHeadlightAlert(d: Dependencies) {
    val context = LocalContext.current
    val prefs = remember { FiestaPrefs(context) }
    val headlightsOn = rememberLightsNight(d.prefs)
    val speed = d.bus.watch(Signal.SPEED)
    val alert = headlightsOn == false && (speed ?: 0f) > 5f
    val voiceEngine = remember { JarvisVoiceEngine(context) }
    DisposableEffect(voiceEngine) { onDispose { voiceEngine.shutdown() } }
    var lastWarnAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(alert) {
        if (!alert) {
            lastWarnAt = 0L
            return@LaunchedEffect
        }
        while (true) {
            val now = System.currentTimeMillis()
            if (now - lastWarnAt >= 30_000L) {
                lastWarnAt = now
                voiceEngine.beep()
                if (prefs.voiceAlerts) voiceEngine.speak("Ligue o farol!")
            }
            delay(5_000L)
        }
    }
    if (alert) {
        Row(
            Modifier
                .padding(top = 72.dp)
                .background(Color(0xE65A3700), RoundedCornerShape(14.dp))
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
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
