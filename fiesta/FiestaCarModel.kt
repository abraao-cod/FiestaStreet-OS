package com.fiestastreetos.fiesta

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.watch
import com.irvingguerra.litedash.rememberLightsNight
import kotlinx.coroutines.delay

/**
 * Luzes do Fiesta Rocam sobre o modelo NATIVO do LiteDash.
 *
 * Decisão do Abraão (vídeo de 19/12/2026): nada de bloco estático nosso
 * na home ("não é um papel de parede"). O carro vive onde o LiteDash já
 * o mostra: selecionável em Ajustes → Seu carro → Modelos (pacote
 * instalado por [FiestaCarPackage] antes do escaneamento do catálogo,
 * ver patch em LiteDashApp.kt no scripts/apply-fiesta.py) e de costas
 * na vista da via (Road.kt), que já movimenta a estrada com a
 * velocidade usando o quadro traseiro do pacote (giro/06.webp,
 * REAR_TURN = 0.75 × 8 quadros).
 *
 * Esta camada só acrescenta, sobre esse quadro traseiro:
 * - luz de freio acendendo nas lanternas quando a velocidade cai
 *   rápido (derivada de Signal.SPEED, como o CarWebGuru; não há PID
 *   OBD padrão de pedal);
 * - farol clareando a estrada à frente enquanto o farol real estiver
 *   aceso, pelo detector do próprio LiteDash ([rememberLightsNight]:
 *   sinal ILL aprendido em Ajustes → Aparência → "Quando é noite?" →
 *   Luces del auto, ou o ILL de fábrica das centrais NWD). Farol real
 *   apagado (ou ainda não aprendido) = sem feixe.
 *
 * Posições das lanternas no quadro traseiro: carro-rocam/pacote/
 * luzes.json, quadro "06".
 */
object BrakeLight {
    /** Queda mínima (km/h) dentro da janela pra considerar freada. */
    const val DROP_KMH = 3f
    /** Janela de observação da queda (ms). */
    const val WINDOW_MS = 1500L
    /** Abaixo disso não acende (manobra/parado). */
    const val MIN_SPEED_KMH = 8f
    /** Tempo mínimo aceso depois de acender (ms), anti-piscada. */
    const val HOLD_MS = 900L
    /** Parado: velocidade ate aqui (km/h) acende a lanterna suave. */
    const val STOPPED_KMH = 1f
    /** Brilho parado (suave, continuo) x freando (forte). */
    const val STOPPED_ALPHA = 0.30f
    const val BRAKING_ALPHA = 1.0f
}

/**
 * Intensidade da lanterna de freio (0..1), suave: parado (velocidade
 * ~0, ideia do Abraao 20/12/2026) acende continuo e suave pra mostrar
 * que esta parado; andando apaga; desacelerando acende forte. Sem
 * sinal de freio de mao no barramento do LiteDash (Signal nao tem),
 * velocidade zero e o criterio. Sem leitura de velocidade, 0.
 */
@Composable
private fun rememberBrakeGlow(d: Dependencies): Float {
    val speed = d.bus.watch(Signal.SPEED)
    val braking = rememberBraking(d)
    val target = when {
        braking -> BrakeLight.BRAKING_ALPHA
        speed != null && speed <= BrakeLight.STOPPED_KMH -> BrakeLight.STOPPED_ALPHA
        else -> 0f
    }
    val glow by animateFloatAsState(target, tween(400), label = "brakeGlow")
    return glow
}

/** Lanternas no quadro traseiro giro/06.webp (normalizado 0..1). */
private val REAR_TAILLIGHTS = listOf(0.35f to 0.58f, 0.65f to 0.58f)

@Composable
fun FiestaRoadLights(d: Dependencies, modifier: Modifier = Modifier) {
    val headlights = rememberLightsNight(d.prefs) == true
    val brakeGlow = rememberBrakeGlow(d)
    if (!headlights && brakeGlow <= 0.01f) return

    Canvas(modifier.fillMaxSize()) {
        if (headlights) {
            // Feixe clareando a via à frente: sai das laterais dianteiras
            // do carro (atrás da traseira que vemos) e abre pro horizonte.
            val beam = Path().apply {
                moveTo(size.width * 0.30f, size.height * 0.52f)
                lineTo(size.width * 0.70f, size.height * 0.52f)
                lineTo(size.width * 0.92f, -size.height * 0.55f)
                lineTo(size.width * 0.08f, -size.height * 0.55f)
                close()
            }
            drawPath(
                beam,
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color(0xFFFFE9A8).copy(alpha = 0.30f)),
                    startY = -size.height * 0.55f,
                    endY = size.height * 0.52f,
                ),
            )
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFFFE9A8).copy(alpha = 0.35f), Color.Transparent),
                    Offset(size.width * 0.5f, size.height * 0.30f),
                    size.width * 0.42f,
                ),
                radius = size.width * 0.42f,
                center = Offset(size.width * 0.5f, size.height * 0.30f),
            )
        }
        if (brakeGlow > 0.01f) {
            for ((x, y) in REAR_TAILLIGHTS) {
                val center = Offset(size.width * x, size.height * y)
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0xFFFF2A1A).copy(alpha = brakeGlow), Color.Transparent),
                        center,
                        size.width * 0.09f,
                    ),
                    radius = size.width * 0.09f,
                    center = center,
                )
                drawCircle(Color(0xFFFF2A1A).copy(alpha = brakeGlow), size.width * 0.022f, center)
            }
        }
    }
}

/** Freando agora, pela derivada da velocidade (limiares em [BrakeLight]). */
@Composable
private fun rememberBraking(d: Dependencies): Boolean {
    val speed = d.bus.watch(Signal.SPEED)
    var braking by remember { mutableStateOf(false) }
    var samples by remember { mutableStateOf<List<Pair<Long, Float>>>(emptyList()) }
    LaunchedEffect(speed) {
        val now = System.currentTimeMillis()
        val v = speed ?: return@LaunchedEffect
        samples = (samples + (now to v)).filter { now - it.first <= BrakeLight.WINDOW_MS }
        val peak = samples.maxOfOrNull { it.second } ?: v
        if (!braking && v >= BrakeLight.MIN_SPEED_KMH && peak - v >= BrakeLight.DROP_KMH) {
            braking = true
        }
    }
    LaunchedEffect(braking) {
        if (braking) {
            delay(BrakeLight.HOLD_MS)
            // Só apaga se a velocidade parou de cair rápido.
            val now = System.currentTimeMillis()
            val recent = samples.filter { now - it.first <= BrakeLight.WINDOW_MS }
            val peak = recent.maxOfOrNull { it.second } ?: 0f
            val v = speed ?: 0f
            if (peak - v < BrakeLight.DROP_KMH / 2) braking = false
        }
    }
    return braking
}

/**
 * Posições de farol/lanterna por quadro do giro (carro-rocam/pacote/
 * luzes.json, estimadas visualmente; calibrar no carro). Quadro sem farol
 * ou sem lanterna visível = lista vazia, sem brilho inventado:
 * 02 (frente) não tem lanterna; 06 (trás) não tem farol.
 */
private val FRAME_HEADLIGHTS: List<List<Pair<Float, Float>>> = listOf(
    listOf(0.90f to 0.52f),
    listOf(0.82f to 0.52f, 0.91f to 0.54f),
    listOf(0.36f to 0.56f, 0.64f to 0.56f),
    listOf(0.18f to 0.53f, 0.09f to 0.55f),
    listOf(0.08f to 0.52f),
    listOf(0.09f to 0.57f),
    emptyList(),
    listOf(0.91f to 0.57f),
)
private val FRAME_TAILLIGHTS: List<List<Pair<Float, Float>>> = listOf(
    listOf(0.08f to 0.50f),
    listOf(0.10f to 0.50f),
    emptyList(),
    listOf(0.91f to 0.52f),
    listOf(0.92f to 0.50f),
    listOf(0.82f to 0.55f, 0.93f to 0.55f),
    listOf(0.35f to 0.58f, 0.65f to 0.58f),
    listOf(0.18f to 0.57f, 0.07f to 0.57f),
)

/**
 * Luzes do Rocam em qualquer ângulo do giro (home/Ajustes, CarTurntable):
 * farol aceso pelo ILL e lanterna de freio pela derivada de velocidade,
 * nas posições do quadro [frame] (0..7). Só chamar para o pacote do Rocam.
 */
@Composable
fun FiestaCarLights(d: Dependencies, frame: Int, modifier: Modifier = Modifier) {
    val headlights = rememberLightsNight(d.prefs) == true
    val brakeGlow = rememberBrakeGlow(d)
    if (!headlights && brakeGlow <= 0.01f) return
    val f = ((frame % 8) + 8) % 8
    Canvas(modifier.fillMaxSize()) {
        if (headlights) {
            for ((x, y) in FRAME_HEADLIGHTS[f]) {
                val center = Offset(size.width * x, size.height * y)
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0xFFFFE9A8).copy(alpha = 0.85f), Color.Transparent),
                        center,
                        size.width * 0.055f,
                    ),
                    radius = size.width * 0.055f,
                    center = center,
                )
                drawCircle(Color(0xFFFFF3C4), size.width * 0.014f, center)
            }
        }
        if (brakeGlow > 0.01f) {
            for ((x, y) in FRAME_TAILLIGHTS[f]) {
                val center = Offset(size.width * x, size.height * y)
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0xFFFF2A1A).copy(alpha = brakeGlow), Color.Transparent),
                        center,
                        size.width * 0.055f,
                    ),
                    radius = size.width * 0.055f,
                    center = center,
                )
                drawCircle(Color(0xFFFF2A1A).copy(alpha = brakeGlow), size.width * 0.014f, center)
            }
        }
    }
}
