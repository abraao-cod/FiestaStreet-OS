package com.fiestastreetos.fiesta

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.core.ui.Card
import com.irvingguerra.litedash.core.ui.LocalColors
import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.watch
import com.irvingguerra.litedash.rememberObd
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Biblioteca FiestaStreet-OS — segunda leva P1 (20/12/2026).
 *
 * Peças nativas da grade (Adicionar widget -> Seu carro), adaptadas de
 * projetos open source permitidos. Catálogo em docs/BIBLIOTECA.md,
 * créditos em docs/THIRD-PARTY.md. Dados reais do barramento do
 * LiteDash; sem leitura, "—"/"sem leitura", nunca valor inventado.
 *
 * - Gráfico ao vivo: telemetria em linha (RPM, arrefecimento,
 *   velocidade), no espírito do LiveTelemetryChartView do RoadOS
 *   (MIT); desenho nosso.
 * - Medidor configurável: arco de sinal escolhido por toque,
 *   referência dos gauges configuráveis do Redline (GPL-3.0);
 *   desenho nosso.
 * - Alertas: limiares generalizados (arrefecimento, voltagem,
 *   combustível, RPM), referência do AlertBanner do Redline
 *   (GPL-3.0) e dos alarmes do OBD Dashboard (Apache-2.0);
 *   desenho nosso.
 */

private data class ChartSample(val rpm: Float?, val coolant: Float?, val speed: Float?)

/**
 * Gráfico ao vivo de telemetria: últimos 60 segundos de RPM (azul),
 * arrefecimento (âmbar) e velocidade (verde), amostrados a cada 1 s
 * dos valores reais. Sem nenhuma leitura, mostra "sem leitura" e
 * nenhuma linha é desenhada.
 */
@Composable
fun FiestaChartTile(d: Dependencies) {
    rememberObd(d)
    val rpm = d.bus.watch(Signal.RPM)
    val coolant = d.bus.watch(Signal.COOLANT)
    val speed = d.bus.watch(Signal.SPEED)
    val colors = LocalColors.current
    val samples = remember { mutableStateListOf<ChartSample>() }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            val sample = ChartSample(
                d.bus.value(Signal.RPM),
                d.bus.value(Signal.COOLANT),
                d.bus.value(Signal.SPEED),
            )
            if (sample.rpm != null || sample.coolant != null || sample.speed != null) {
                samples.add(sample)
                while (samples.size > 60) samples.removeAt(0)
            }
        }
    }
    Card(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FiestaText("Telemetria ao vivo", size = 13.sp, color = colors.textMuted, bold = true)
                FiestaText(
                    "RPM ${rpm?.roundToInt()?.toString() ?: "—"} · " +
                        "${coolant?.roundToInt()?.toString() ?: "—"}°C · " +
                        "${speed?.roundToInt()?.toString() ?: "—"} km/h",
                    size = 12.sp,
                    color = colors.text,
                    bold = true,
                )
            }
            Box(Modifier.fillMaxSize().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                if (samples.size < 2) {
                    FiestaText(
                        if (rpm == null && coolant == null && speed == null) "sem leitura" else "coletando…",
                        size = 14.sp,
                        color = colors.textMuted,
                        bold = true,
                    )
                } else {
                    val snapshot = samples.toList()
                    Canvas(Modifier.fillMaxSize()) {
                        // Grades horizontais discretas (0, 50, 100% da escala).
                        for (f in listOf(0f, 0.5f, 1f)) {
                            val y = size.height * (1f - f)
                            drawLine(colors.line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        }
                        fun line(values: List<Float?>, max: Float, color: Color) {
                            val path = Path()
                            var pen = false
                            values.forEachIndexed { i, v ->
                                if (v == null) {
                                    pen = false
                                } else {
                                    val x = size.width * i / (values.size - 1).coerceAtLeast(1)
                                    val y = size.height * (1f - (v / max).coerceIn(0f, 1f))
                                    if (pen) path.lineTo(x, y) else path.moveTo(x, y)
                                    pen = true
                                }
                            }
                            drawPath(path, color, style = Stroke(width = 3f))
                        }
                        line(snapshot.map { it.rpm }, 7000f, LibBlue)
                        line(snapshot.map { it.coolant }, 130f, LibAmber)
                        line(snapshot.map { it.speed }, 180f, LibGreen)
                    }
                }
            }
        }
    }
}

private data class ConfigGaugeSpec(
    val label: String,
    val signal: String,
    val min: Float,
    val max: Float,
    val warnFrom: Float,
    val accent: Color,
    val format: (Float) -> String,
)

private val ConfigGauges get() = listOf(
    ConfigGaugeSpec("RPM", Signal.RPM, 0f, 7000f, 5500f / 7000f, LibBlue) { it.roundToInt().toString() },
    ConfigGaugeSpec("Arrefecimento", Signal.COOLANT, 0f, 130f, FiestaConfig.COOLANT_WARN_C / 130f, LibAmber) { "${it.roundToInt()}°C" },
    ConfigGaugeSpec("Voltagem", Signal.VOLTAGE, 9f, 16f, 0.92f, LibGreen) {
        String.format(Locale("pt", "BR"), "%.1f V", it)
    },
    ConfigGaugeSpec("Acelerador", Signal.THROTTLE, 0f, 100f, 0.9f, LibAmber) { "${it.roundToInt()}%" },
    ConfigGaugeSpec("Carga motor", Signal.LOAD, 0f, 100f, 0.9f, LibBlue) { "${it.roundToInt()}%" },
    ConfigGaugeSpec("Admissão", Signal.INTAKE, 0f, 80f, 0.85f, LibGreen) { "${it.roundToInt()}°C" },
    ConfigGaugeSpec("Consumo", Signal.CONSUMPTION, 0f, 25f, 0.95f, LibGreen) {
        String.format(Locale("pt", "BR"), "%.1f km/l", it)
    },
)

/**
 * Medidor configurável: um sinal por vez em arco; tocar na peça troca
 * o sinal (a escolha fica salva). Sem leitura, arco vazio e "—".
 */
@Composable
fun FiestaConfigGaugeTile(d: Dependencies) {
    rememberObd(d)
    val context = LocalContext.current
    val prefs = remember { FiestaPrefs(context) }
    var index by remember { mutableIntStateOf(prefs.gaugeSignalIndex.coerceIn(0, ConfigGauges.lastIndex)) }
    val gauges = ConfigGauges
    val spec = gauges[index]
    val value = d.bus.watch(spec.signal)
    val colors = LocalColors.current
    Card(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    index = (index + 1) % gauges.size
                    prefs.gaugeSignalIndex = index
                }
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                    LibArcGauge(
                        fraction = value?.let { (it - spec.min) / (spec.max - spec.min) },
                        warnFrom = spec.warnFrom,
                        accent = spec.accent,
                        modifier = Modifier.fillMaxSize(),
                    )
                    FiestaText(
                        value?.let(spec.format) ?: "—",
                        size = 20.sp,
                        color = colors.text,
                        bold = true,
                    )
                }
                FiestaText(spec.label, size = 13.sp, color = colors.text, bold = true)
                FiestaText("toque pra trocar o sinal", size = 11.sp, color = colors.textMuted, bold = true)
            }
        }
    }
}

private const val VOLTAGE_LOW = 11.8f
private const val VOLTAGE_HIGH = 15.0f

/** [on] só vale depois de [holdMs] seguidos. */
@Composable
private fun rememberHeld(on: Boolean, holdMs: Long): Boolean {
    var held by remember { mutableStateOf(false) }
    LaunchedEffect(on) {
        held = false
        if (on) {
            delay(holdMs)
            held = true
        }
    }
    return on && held
}

private data class ThresholdAlert(val severity: Int, val text: String, val color: Color)

/**
 * Alertas de limiar: arrefecimento (âmbar a partir de 105 °C, vermelho
 * acima de 110 °C, como a pastilha), voltagem fora de 11,8–15,0 V,
 * combustível até 15% e RPM a partir de 5.500. Mostra o mais grave e
 * quantos outros há; sem nenhuma leitura, "sem leitura".
 */
@Composable
fun FiestaAlertsTile(d: Dependencies) {
    rememberObd(d)
    val coolant = d.bus.watch(Signal.COOLANT)
    val voltage = d.bus.watch(Signal.VOLTAGE)
    val fuel = d.bus.watch(Signal.FUEL)
    val rpm = d.bus.watch(Signal.RPM)
    val colors = LocalColors.current
    // Leitura solta não vira alerta; a voltagem ainda cai na partida.
    val hot = rememberHeld(coolant != null && coolant >= FiestaConfig.COOLANT_WARN_C, 5_000)
    val voltageOff = rememberHeld(voltage != null && (voltage < VOLTAGE_LOW || voltage > VOLTAGE_HIGH), 10_000)
    // O tanque balança nas curvas e a rotação lê errado de vez em quando.
    val lowFuel = rememberHeld(fuel != null && fuel <= FiestaConfig.FUEL_LOW_PERCENT, 10_000)
    val highRpm = rememberHeld(rpm != null && rpm >= 5500f, 1_500)
    val alerts = mutableListOf<ThresholdAlert>()
    coolant?.takeIf { hot }?.let {
        when {
            it > FiestaConfig.COOLANT_ALERT_C -> alerts += ThresholdAlert(3, "Arrefecimento ${it.roundToInt()}°C — pare e confira", LibRed)
            it >= FiestaConfig.COOLANT_WARN_C -> alerts += ThresholdAlert(2, "Arrefecimento ${it.roundToInt()}°C — atenção", LibAmber)
        }
    }
    voltage?.takeIf { voltageOff }?.let {
        val v = String.format(Locale("pt", "BR"), "%.1f V", it)
        when {
            it < VOLTAGE_LOW -> alerts += ThresholdAlert(2, "Voltagem baixa: $v", LibAmber)
            it > VOLTAGE_HIGH -> alerts += ThresholdAlert(2, "Voltagem alta: $v", LibAmber)
        }
    }
    fuel?.takeIf { lowFuel }?.let {
        alerts += ThresholdAlert(1, "Combustível em ${it.roundToInt()}% — abasteça", LibAmber)
    }
    rpm?.takeIf { highRpm }?.let {
        alerts += ThresholdAlert(1, "RPM alto: ${it.roundToInt()}", LibAmber)
    }
    val anyReading = coolant != null || voltage != null || fuel != null || rpm != null
    val top = alerts.maxByOrNull { it.severity }
    Card(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
            when {
                !anyReading -> FiestaText("Alertas: sem leitura", size = 14.sp, color = colors.textMuted, bold = true)
                top == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).background(LibGreen),
                    )
                    FiestaText("  Tudo normal", size = 15.sp, color = colors.text, bold = true)
                }
                else -> Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(top.color.copy(alpha = 0.18f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    FiestaText(top.text, size = 15.sp, color = top.color, bold = true)
                    if (alerts.size > 1) {
                        FiestaText(
                            "+${alerts.size - 1} alerta(s)",
                            size = 12.sp,
                            color = colors.textMuted,
                            bold = true,
                        )
                    }
                }
            }
        }
    }
}
