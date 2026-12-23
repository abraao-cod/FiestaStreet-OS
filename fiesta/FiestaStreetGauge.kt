package com.fiestastreetos.fiesta

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.KeepTripRunning
import com.irvingguerra.litedash.core.ui.LocalColors
import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.Source
import com.irvingguerra.litedash.core.vehicle.watch
import com.irvingguerra.litedash.rememberObd
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Quanto do que está atrás aparece no Painel Street. */
enum class StreetBackdrop(val label: String, val alpha: Float) {
    NONE("Sem fundo", 0f),
    LIGHT("Leve", 0.30f),
    HALF("Médio", 0.50f),
    STRONG("Forte", 0.75f),
}

enum class StreetEffects(val label: String, val glow: Int, val motion: Boolean) {
    FULL("Completo", 2, true),
    LIGHT("Leve", 1, false),
    OFF("Desligado", 0, false),
}

/** As escolhas de Ajustes → Fiesta → Painel Street, valendo na hora na peça. */
object StreetLook {
    var backdrop by mutableStateOf(StreetBackdrop.HALF)
        private set
    var effects by mutableStateOf(StreetEffects.FULL)
        private set
    var themeColors by mutableStateOf(false)
        private set
    var shifts by mutableStateOf(ShiftPoints.DEFAULT)
        private set
    /** Compartilhado: esquecer nos Ajustes vale também para a peça aberta. */
    var learner by mutableStateOf(RatioLearner())
        private set
    var learned by mutableStateOf(false)
        private set
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = FiestaPrefs(context)
        backdrop = prefs.streetBackdrop
        effects = prefs.streetEffects
        themeColors = prefs.streetThemeColors
        shifts = prefs.streetShifts
        learner = RatioLearner(prefs.streetRatios)
        learned = learner.ratios != null
    }

    fun setBackdrop(prefs: FiestaPrefs, value: StreetBackdrop) {
        prefs.streetBackdrop = value
        backdrop = value
    }

    fun setEffects(prefs: FiestaPrefs, value: StreetEffects) {
        prefs.streetEffects = value
        effects = value
    }

    fun setThemeColors(prefs: FiestaPrefs, value: Boolean) {
        prefs.streetThemeColors = value
        themeColors = value
    }

    fun setShifts(prefs: FiestaPrefs, value: List<Int>) {
        prefs.streetShifts = value
        shifts = value
    }

    fun learn(speed: Float?, rpm: Float?): Boolean {
        val counted = learner.add(speed, rpm)
        if (counted) learned = learner.ratios != null
        return counted
    }

    fun save(prefs: FiestaPrefs) {
        prefs.streetRatios = learner.encode()
    }

    fun forget(prefs: FiestaPrefs) {
        prefs.streetRatios = null
        learner = RatioLearner()
        learned = false
    }
}

/**
 * Painel Street: giro e combustível em barras, marcha provável, velocidade
 * digital e em arco, em neon sobre um fundo escuro translúcido, para ficar por
 * cima de outros cartões. Não usa o cartão do LiteDash, que é opaco, e não
 * responde a toque. Sem leitura, "—".
 *
 * Velocidade do OBD ou do GPS; giro só do OBD; combustível do OBD ou o nível
 * manual, com "≈". A marcha vem de [GearGuess].
 */
@Composable
fun FiestaStreetGaugeTile(d: Dependencies) {
    rememberObd(d)
    // Sem o adaptador, a velocidade vem do GPS.
    KeepTripRunning(d.trip)
    val context = LocalContext.current
    val prefs = remember { FiestaPrefs(context).also { StreetLook.load(context) } }
    val speed = d.bus.watch(Signal.SPEED)
    val rpm = d.bus.watch(Signal.RPM)
    val fuel = d.bus.watch(Signal.FUEL)
    val liters = rememberTankLiters(fuel)
    val effects = StreetLook.effects

    var gear by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(d) {
        val guess = GearGuess()
        var tick = 0
        var unsaved = 0
        while (true) {
            val v = d.bus.value(Signal.SPEED)
            val fromObd = d.bus.source(Signal.SPEED) == Source.OBD
            // A velocidade do GPS atrasa: só a do adaptador combina com o giro.
            val turns = d.bus.value(Signal.RPM).takeIf { fromObd }
            // Na simulação os números não são do carro.
            val real = !FiestaSimulation.enabled
            gear = guess.step(v, turns, StreetLook.shifts, StreetLook.learner.ratios.takeIf { real }, System.currentTimeMillis())
            if (tick++ % 2 == 0 && real && StreetLook.learn(v.takeIf { fromObd }, turns) && ++unsaved >= SAVE_EVERY) {
                StreetLook.save(prefs)
                unsaved = 0
            }
            delay(TICK_MS)
        }
    }
    DisposableEffect(Unit) { onDispose { StreetLook.save(prefs) } }

    val percent = fuel ?: liters?.let { it / FiestaConfig.FUEL_TANK_LITERS * 100f }
    val reading = StreetReading(speed, rpm, percent, fuelEstimated = fuel == null, gear = gear)
    val accent = LocalColors.current.accent
    val painter = remember(effects, StreetLook.backdrop, StreetLook.themeColors, accent) {
        val colors = if (StreetLook.themeColors) StreetColors.of(onDark(accent).toArgb()) else StreetColors.NEON
        StreetGaugePainter(colors, effects.glow, StreetLook.backdrop.alpha)
    }

    // Lidos só ao desenhar: a animação não recompõe a peça.
    val arcSpeed = animateFloatAsState(speed ?: 0f, tween(350), label = "streetSpeed")
    var shake by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(gear, effects.motion) {
        if (gear != null && effects.motion) for (s in SHAKE) {
            shake = s
            delay(35)
        }
        shake = 0f
    }
    val blinking = effects.motion && rpm != null && rpm >= StreetGaugePainter.RED_RPM
    var dim by remember { mutableStateOf(false) }
    LaunchedEffect(blinking) {
        while (blinking) {
            dim = !dim
            delay(140)
        }
        dim = false
    }
    val scan = remember { Animatable(-1f) }
    LaunchedEffect(effects.motion) {
        // Uma passada e uma pausa: parada, a tela não redesenha à toa.
        while (effects.motion) {
            scan.snapTo(0f)
            scan.animateTo(1f, tween(1500, easing = LinearEasing))
            scan.snapTo(-1f)
            delay(4000)
        }
        scan.snapTo(-1f)
    }

    val spoken = "Painel Street. " + (speed?.let { "${it.roundToInt()} km/h" } ?: "Sem leitura") + (gear?.let { ", marcha $it" } ?: "")
    Box(Modifier.fillMaxSize().semantics { contentDescription = spoken }) {
        Canvas(Modifier.fillMaxSize()) { framed { painter.still(it) } }
        Canvas(Modifier.fillMaxSize()) { framed { painter.live(it, reading, arcSpeed.value, shake, dim) } }
        if (effects.motion) Canvas(Modifier.fillMaxSize()) {
            val at = scan.value
            if (at >= 0f) framed { painter.scan(it, at) }
        }
    }
}

/** O quadro do desenho inteiro dentro da peça, centrado, em qualquer tamanho. */
private inline fun DrawScope.framed(draw: (android.graphics.Canvas) -> Unit) = drawIntoCanvas {
    val c = it.nativeCanvas
    val fit = minOf(size.width / StreetGaugePainter.W, size.height / StreetGaugePainter.H)
    c.save()
    c.translate((size.width - StreetGaugePainter.W * fit) / 2f, (size.height - StreetGaugePainter.H * fit) / 2f)
    c.scale(fit, fit)
    draw(c)
    c.restore()
}

/** O fundo é sempre escuro: um destaque escuro do tema clareia para aparecer. */
private fun onDark(c: Color): Color {
    val light = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
    if (light >= 0.45f) return c
    val k = (0.45f - light) / (1f - light)
    return Color(c.red + (1f - c.red) * k, c.green + (1f - c.green) * k, c.blue + (1f - c.blue) * k)
}

private const val TICK_MS = 250L
/** Um minuto de leitura boa entre uma gravação e outra. */
private const val SAVE_EVERY = 120
private val SHAKE = floatArrayOf(7f, -6f, 5f, -4f, 2f)
