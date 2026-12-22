package com.fiestastreetos.fiesta

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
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
 * - Cluster e Velocímetro: arco de 270 graus com zona de alerta e
 *   valor animado, adaptado do ArcGaugeView do RoadOS (MIT, Copyright
 *   (c) 2026 RoadOS Contributors) e barra segmentada do
 *   SegmentedBarView (idem), reescritos em Compose.
 * - Medidores: tiles de cluster no espírito do OBD Dashboard (Apache-2.0)
 *   e do Redline (GPL-3.0); desenho nosso.
 * - Brilho de movimento: conceito "motion glow" do Open Car Project
 *   (Apache-2.0) — borda que reage a freio/aceleração; desenho nosso.
 */

internal val LibGreen = Color(0xFF22E06C)
internal val LibRed = Color(0xFFFF3B30)
internal val LibAmber = Color(0xFFFFB020)
internal val LibBlue = Color(0xFF35A7FF)

@Composable
internal fun LibTileCard(baseW: Float, baseH: Float, content: @Composable () -> Unit) {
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
internal fun LibArcGauge(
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
internal fun LibSegmentedBar(fraction: Float?, segments: Int = 10, modifier: Modifier = Modifier) {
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
    // Faixa baixa (ex.: Design Fiesta): valores em linha, sem arco espremido.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxHeight < 130.dp) {
            Card(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    specs.forEachIndexed { i, spec ->
                        val value = values[i]
                        val frac = value?.let { (it - spec.min) / (spec.max - spec.min) }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FiestaText(
                                value?.let(spec.format) ?: "—",
                                size = 16.sp,
                                color = if (frac != null && frac >= spec.warnFrom) LibRed else colors.text,
                                bold = true,
                            )
                            FiestaText(spec.label, size = 10.sp, color = colors.textMuted, bold = true)
                        }
                    }
                }
            }
        } else {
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
    }
}

/**
 * Velocímetro da biblioteca (pedido do Abraão em 20/12/2026, no lugar
 * do de animais na tela pronta): arco de 270 graus estilo ArcGaugeView
 * do RoadOS (MIT), escala 0–200 km/h com marcas a cada 20, agulha
 * animada, zona de atenção âmbar a partir de 100 e vermelha a partir
 * de 140, velocidade digital grande no centro. Sem leitura, agulha no
 * zero e "—" no centro, nunca valor inventado.
 */
@Composable
fun FiestaSpeedometerTile(d: Dependencies) {
    val speed = d.bus.watch(Signal.SPEED)
    val colors = LocalColors.current
    val fraction = speed?.let { (it / 200f).coerceIn(0f, 1f) }
    val animated by animateFloatAsState(fraction ?: 0f, tween(350), label = "speedometer")
    val accent = when {
        speed == null -> colors.textMuted
        speed >= 140f -> LibRed
        speed >= 100f -> LibAmber
        else -> LibGreen
    }
    LibTileCard(260f, 190f) {
        Box(Modifier.size(182.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = size.minDimension * 0.07f
                val inset = stroke / 2f + 4f
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val topLeft = Offset(inset, inset)
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f - inset
                // Trilha.
                drawArc(colors.line, 135f, 270f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                // Zonas de atenção: âmbar 100–140, vermelha 140–200.
                drawArc(LibAmber.copy(alpha = 0.55f), 135f + 270f * 0.5f, 270f * 0.2f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(LibRed.copy(alpha = 0.55f), 135f + 270f * 0.7f, 270f * 0.3f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                // Valor.
                if (fraction != null && animated > 0.001f) {
                    drawArc(accent, 135f, 270f * animated, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                // Marcas a cada 20 km/h.
                for (kmh in 0..200 step 20) {
                    val ang = Math.toRadians((135f + 270f * kmh / 200f).toDouble())
                    val inner = Offset(
                        center.x + (radius * 0.84f * cos(ang)).toFloat(),
                        center.y + (radius * 0.84f * sin(ang)).toFloat(),
                    )
                    val outer = Offset(
                        center.x + (radius * 0.94f * cos(ang)).toFloat(),
                        center.y + (radius * 0.94f * sin(ang)).toFloat(),
                    )
                    drawLine(colors.textMuted, inner, outer, 3f, cap = StrokeCap.Round)
                }
                // Agulha.
                val ang = Math.toRadians((135f + 270f * animated).toDouble())
                drawLine(
                    accent,
                    center,
                    Offset(
                        center.x + (radius * 0.68f * cos(ang)).toFloat(),
                        center.y + (radius * 0.68f * sin(ang)).toFloat(),
                    ),
                    6f,
                    cap = StrokeCap.Round,
                )
                drawCircle(accent, 8f, center)
            }
            // Números da escala a cada 40 (marcas a cada 20), dentro do arco.
            for (kmh in 0..200 step 40) {
                val ang = Math.toRadians((135f + 270f * kmh / 200f).toDouble())
                val x = 91f + (62f * cos(ang)).toFloat()
                val y = 91f + (62f * sin(ang)).toFloat()
                FiestaText(
                    kmh.toString(),
                    size = 10.sp,
                    color = when {
                        kmh >= 140 -> LibRed
                        kmh >= 100 -> LibAmber
                        else -> colors.textMuted
                    },
                    bold = true,
                    modifier = Modifier.offset(x = (x - 91f - 11f).dp, y = (y - 91f - 7f).dp),
                )
            }
            Column(
                Modifier.offset(y = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FiestaText(
                    speed?.roundToInt()?.toString() ?: "—",
                    size = 40.sp,
                    color = if (speed == null) colors.textMuted else accent,
                    bold = true,
                )
                FiestaText(
                    if (speed == null) "sem leitura" else "km/h",
                    size = 12.sp,
                    color = colors.textMuted,
                    bold = true,
                )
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
    // Brilho lateral por curva (conceito core/pure/turn do Open Car
    // Project): taxa de giro do rumo (vetor de rotação) acende a borda
    // do lado da curva. Sem sensor, só o brilho longitudinal.
    val context = LocalContext.current
    var yawRate by remember { mutableFloatStateOf(0f) }
    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotation = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        var listener: SensorEventListener? = null
        if (sensorManager != null && rotation != null) {
            listener = object : SensorEventListener {
                private val rotMatrix = FloatArray(9)
                private val orientation = FloatArray(3)
                private var lastHeading: Float? = null
                private var lastAt = 0L
                override fun onSensorChanged(event: SensorEvent) {
                    SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                    SensorManager.getOrientation(rotMatrix, orientation)
                    val heading = Math.toDegrees(orientation[0].toDouble()).toFloat()
                    val now = System.currentTimeMillis()
                    val last = lastHeading
                    if (last != null && now - lastAt in 100..2000) {
                        var delta = heading - last
                        if (delta > 180f) delta -= 360f
                        if (delta < -180f) delta += 360f
                        yawRate = delta / ((now - lastAt) / 1000f)
                    }
                    lastHeading = heading
                    lastAt = now
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            runCatching { sensorManager.registerListener(listener, rotation, SensorManager.SENSOR_DELAY_UI) }
        }
        onDispose {
            if (listener != null) runCatching { sensorManager?.unregisterListener(listener) }
        }
    }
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
    // Curva: rumo girando acima de 8 graus/s com o carro andando.
    val turning = moving && kotlin.math.abs(yawRate) >= 8f
    val turnAlpha by animateFloatAsState(
        if (turning) (kotlin.math.abs(yawRate) / 45f).coerceIn(0.35f, 1f) else 0f,
        tween(300),
        label = "turnGlow",
    )
    Card(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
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
                        turning && yawRate > 0f -> "curva à direita"
                        turning -> "curva à esquerda"
                        else -> "constante"
                    },
                    size = 13.sp,
                    color = if (moving) glow else colors.textMuted,
                    bold = true,
                )
                FiestaText("km/h", size = 12.sp, color = colors.textMuted, bold = true)
            }
        }
        // Borda lateral do lado da curva (direita: rumo crescente).
        if (turnAlpha > 0.01f) {
            Box(
                Modifier
                    .align(if (yawRate > 0f) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 6.dp)
                    .size(width = 6.dp, height = 72.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(LibBlue.copy(alpha = turnAlpha)),
            )
        }
        }
    }
}
