package com.fiestastreetos.fiesta

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
 * Biblioteca FiestaStreet-OS — primeira leva (20/12/2026).
 *
 * Peças nativas da grade (Adicionar widget -> Seu carro), no design do
 * LiteDash, adaptadas de projetos open source permitidos. Catálogo
 * completo, origens e licenças em docs/BIBLIOTECA.md e
 * docs/THIRD-PARTY.md. Nada de HUD fixo; dados reais do barramento do
 * LiteDash; sem leitura, "—", nunca valor inventado.
 *
 * - Cluster: arco de 270 graus com zona de alerta e valor animado,
 *   adaptado do ArcGaugeView do RoadOS (MIT, Copyright (c) 2026 RoadOS
 *   Contributors) e barra segmentada do SegmentedBarView (idem),
 *   reescritos em Compose.
 * - Medidores: tiles de cluster no espírito do OBD Dashboard (Apache-2.0)
 *   e do Redline (GPL-3.0); desenho nosso.
 * - Brilho de movimento: conceito "motion glow" do Open Car Project
 *   (Apache-2.0) — borda que reage a freio/aceleração; desenho nosso.
 */

private val LibGreen = Color(0xFF22E06C)
private val LibRed = Color(0xFFFF3B30)
private val LibAmber = Color(0xFFFFB020)
private val LibBlue = Color(0xFF35A7FF)

@Composable
private fun LibTileCard(baseW: Float, baseH: Float, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
            val fit = minOf(maxWidth.value / baseW, maxHeight.value / baseH, 1.15f).coerceAtLeast(0.4f)
            Box(Modifier.graphicsLayer { scaleX = fit; scaleY = fit }) { content() }
        }
    }
}

/**
 * Arco de medidor estilo RoadOS ArcGaugeView: varredura de 270 graus
 * começando em 135 graus, zona de alerta no fim da escala, valor animado.
 */
@Composable
private fun LibArcGauge(
    fraction: Float?,
    warnFrom: Float,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val colors = LocalColors.current
    val target = (fraction ?: 0f).coerceIn(0f, 1f)
    val animated by animateFloatAsState(target, tween(350), label = "arcGauge")
    Canvas(modifier) {
        val stroke = size.minDimension * 0.075f
        val inset = stroke / 2f + 2f
        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
        val topLeft = Offset(inset, inset)
        // Trilha.
        drawArc(
            color = colors.line,
            startAngle = 135f,
            sweepAngle = 270f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
        // Zona de alerta.
        drawArc(
            color = LibRed.copy(alpha = 0.55f),
            startAngle = 135f + 270f * warnFrom,
            sweepAngle = 270f * (1f - warnFrom),
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
        // Valor.
        if (fraction != null && animated > 0.001f) {
            val inWarn = animated >= warnFrom
            drawArc(
                color = if (inWarn) LibRed else accent,
                startAngle = 135f,
                sweepAngle = 270f * animated,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
    }
}

/** Barra segmentada estilo RoadOS SegmentedBarView (combustível). */
@Composable
private fun LibSegmentedBar(fraction: Float?, segments: Int = 10, modifier: Modifier = Modifier) {
    val colors = LocalColors.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (i in 0 until segments) {
            val on = fraction != null && (i + 1).toFloat() / segments <= fraction + 0.001f
            val color = when {
                !on -> colors.line
                fraction != null && fraction <= 0.15f -> LibRed
                fraction != null && fraction <= 0.3f -> LibAmber
                else -> LibGreen
            }
            Box(
                Modifier
                    .weight(1f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(color),
            )
        }
    }
}

/**
 * Cluster: RPM no arco (zona vermelha a partir de 5.500 rpm), velocidade
 * digital no centro, combustível segmentado embaixo. Sem OBD, "—".
 */
@Composable
fun FiestaClusterTile(d: Dependencies) {
    rememberObd(d)
    val rpm = d.bus.watch(Signal.RPM)
    val speed = d.bus.watch(Signal.SPEED)
    val fuel = d.bus.watch(Signal.FUEL)
    val colors = LocalColors.current
    LibTileCard(260f, 190f) {
        Column(
            Modifier.size(width = 252.dp, height = 182.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
                LibArcGauge(
                    fraction = rpm?.let { it / 7000f },
                    warnFrom = 5500f / 7000f,
                    accent = LibBlue,
                    modifier = Modifier.fillMaxSize(),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FiestaText(
                        speed?.roundToInt()?.toString() ?: "—",
                        size = 40.sp,
                        color = colors.text,
                        bold = true,
                    )
                    FiestaText("km/h", size = 13.sp, color = colors.textMuted, bold = true)
                    FiestaText(
                        rpm?.let { "${(it / 1000f).let { v -> String.format(Locale("pt", "BR"), "%.1f", v) }} mil rpm" }
                            ?: "sem leitura",
                        size = 12.sp,
                        color = if (rpm != null && rpm >= 5500f) LibRed else colors.textMuted,
                        bold = true,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FiestaFuelIcon(Modifier.size(22.dp))
                LibSegmentedBar(fuel?.let { it / 100f }, modifier = Modifier.weight(1f))
                FiestaText(
                    fuel?.let { "${it.roundToInt()}%" } ?: "—",
                    size = 13.sp,
                    color = colors.text,
                    bold = true,
                )
            }
        }
    }
}

private data class LibGaugeSpec(
    val label: String,
    val signal: String,
    val min: Float,
    val max: Float,
    val warnFrom: Float,
    val accent: Color,
    val format: (Float) -> String,
)

/**
 * Medidores do motor: arrefecimento, voltagem, acelerador e carga.
 * Arcos pequenos com valor real; sem leitura, arco vazio e "—".
 */
@Composable
fun FiestaGaugesTile(d: Dependencies) {
    rememberObd(d)
    val colors = LocalColors.current
    val specs = listOf(
        LibGaugeSpec("Arrefecimento", Signal.COOLANT, 0f, 130f, 105f / 130f, LibBlue) { "${it.roundToInt()}°C" },
        LibGaugeSpec("Voltagem", Signal.VOLTAGE, 9f, 16f, 0.92f, LibGreen) {
            String.format(Locale("pt", "BR"), "%.1f V", it)
        },
        LibGaugeSpec("Acelerador", Signal.THROTTLE, 0f, 100f, 0.9f, LibAmber) { "${it.roundToInt()}%" },
        LibGaugeSpec("Carga motor", Signal.LOAD, 0f, 100f, 0.9f, LibBlue) { "${it.roundToInt()}%" },
    )
    val values = specs.map { d.bus.watch(it.signal) }
    LibTileCard(300f, 150f) {
        Row(
            Modifier.size(width = 292.dp, height = 142.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            specs.forEachIndexed { i, spec ->
                val value = values[i]
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(66.dp), contentAlignment = Alignment.Center) {
                        LibArcGauge(
                            fraction = value?.let { (it - spec.min) / (spec.max - spec.min) },
                            warnFrom = spec.warnFrom,
                            accent = spec.accent,
                            modifier = Modifier.fillMaxSize(),
                        )
                        FiestaText(
                            value?.let(spec.format) ?: "—",
                            size = 13.sp,
                            color = colors.text,
                            bold = true,
                        )
                    }
                    FiestaText(spec.label, size = 11.sp, color = colors.textMuted, bold = true)
                }
            }
        }
    }
}

/**
 * Brilho de movimento (conceito do Open Car Project): a borda da peça
 * acende conforme o carro acelera (verde), freia (vermelho forte) ou
 * anda constante (azul discreto); parado, sem brilho. Derivada da
 * velocidade real, mesma lógica da luz de freio.
 */
@Composable
fun FiestaMotionGlowTile(d: Dependencies) {
    val speed = d.bus.watch(Signal.SPEED)
    val colors = LocalColors.current
    var accel by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastSpeed: Float? = null
        var lastAt = System.currentTimeMillis()
        while (true) {
            delay(500L)
            val now = System.currentTimeMillis()
            val current = d.bus.value(Signal.SPEED)
            val dt = (now - lastAt) / 1000f
            if (current != null && lastSpeed != null && dt > 0.1f) {
                accel = (current - lastSpeed!!) / dt
            } else if (current == null) {
                accel = 0f
            }
            lastSpeed = current
            lastAt = now
        }
    }
    val moving = (speed ?: 0f) > 1f
    val glow = when {
        !moving -> colors.line
        accel <= -2.0f -> LibRed
        accel >= 2.0f -> LibGreen
        else -> LibBlue
    }
    val glowAlpha by animateFloatAsState(
        if (moving) (0.35f + (kotlin.math.abs(accel) / 8f).coerceAtMost(0.65f)) else 0.25f,
        tween(300),
        label = "motionGlow",
    )
    Card(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(6.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(4.dp, glow.copy(alpha = glowAlpha), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FiestaText(
                    speed?.roundToInt()?.toString() ?: "—",
                    size = 44.sp,
                    color = colors.text,
                    bold = true,
                )
                FiestaText(
                    when {
                        speed == null -> "sem leitura"
                        !moving -> "parado"
                        accel <= -2.0f -> "freando"
                        accel >= 2.0f -> "acelerando"
                        else -> "constante"
                    },
                    size = 13.sp,
                    color = if (moving) glow else colors.textMuted,
                    bold = true,
                )
                FiestaText("km/h", size = 12.sp, color = colors.textMuted, bold = true)
            }
        }
    }
}
