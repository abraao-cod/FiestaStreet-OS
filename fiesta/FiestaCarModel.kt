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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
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
private val REAR_TAILLIGHTS = listOf(0.361f to 0.506f, 0.636f to 0.506f)


/**
 * Caixa real onde o quadro do pacote (1140x600, aspecto 1.9) é desenhado
 * dentro do componente: o LiteDash (drawCarLayers) escala pra caber e
 * centra, então a caixa do componente nem sempre é a do quadro (ex.:
 * Ajustes, com altura 0.72 da caixa; home, com padding lateral). As
 * posições de luzes.json são sobre o QUADRO; mapear pra caixa inteira
 * jogava o brilho pra fora do carro (feedback do Abraão, 20/12/2026).
 */
private fun DrawScope.frameRect(): Pair<Offset, Size> {
    val w = minOf(size.width, size.height * 1.9f)
    val h = w / 1.9f
    return Offset((size.width - w) / 2f, (size.height - h) / 2f) to Size(w, h)
}

private fun DrawScope.glowAt(frame: Pair<Offset, Size>, x: Float, y: Float, color: Color, alpha: Float, radiusFrac: Float) {
    val (origin, box) = frame
    val center = Offset(origin.x + box.width * x, origin.y + box.height * y)
    val radius = box.width * radiusFrac
    drawCircle(
        Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center, radius),
        radius = radius,
        center = center,
    )
    drawCircle(color.copy(alpha = alpha), box.width * 0.014f, center)
}

/**
 * Elipse de luz com feather TOTAL: gradiente radial desenhado num
 * circulo escalado na vertical, alpha caindo em curva suave ate zero
 * na borda. Nenhum poligono, nenhum corte seco — e assim que a luz
 * real se espalha no asfalto (referencia do Abraao, 22/12/2026:
 * vista alta noturna, feixe longo e macio, centro brilhante).
 */
private fun DrawScope.softLight(center: Offset, radiusX: Float, radiusY: Float, color: Color, alpha: Float) {
    if (alpha <= 0.003f || radiusX <= 0f || radiusY <= 0f) return
    withTransform({ scale(1f, radiusY / radiusX, center) }) {
        drawCircle(
            Brush.radialGradient(
                0f to color.copy(alpha = alpha),
                0.35f to color.copy(alpha = alpha * 0.55f),
                0.65f to color.copy(alpha = alpha * 0.20f),
                0.85f to color.copy(alpha = alpha * 0.06f),
                1f to Color.Transparent,
                center = center,
                radius = radiusX,
            ),
            radius = radiusX,
            center = center,
        )
    }
}

@Composable
fun FiestaRoadLights(d: Dependencies, modifier: Modifier = Modifier) {
    val headlights = rememberLightsNight(d.prefs) == true
    val brakeGlow = rememberBrakeGlow(d)
    if (!headlights && brakeGlow <= 0.01f) return

    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (headlights) {
            // Feixe do farol como LUZ, nao como forma (v1.11.20,
            // referencia do Abraao: carro preto em vista alta, feixe
            // longo e difuso). A caixa desta camada e a do carro na
            // vista da via (Road.kt: altura 0,50 da peca pro Rocam,
            // encostada embaixo), entao o horizonte (0,34 da peca) cai
            // a cerca de -0,28 desta altura e o teto do Rocam fica a
            // ~0,31. Camadas de elipses suaves empilhadas: ambiente
            // larga, poca principal, nucleo quente e alongado rumo ao
            // horizonte e os dois cones dos farois. Tudo some antes
            // do horizonte e nada tem borda visivel.
            val warm = Color(0xFFFFE9A8)
            val hot = Color(0xFFFFF6DC)
            clipRect(bottom = h * 0.40f) {
                // Ambiente: o clarão geral sobre a pista à frente.
                softLight(Offset(w * 0.50f, h * 0.02f), w * 0.38f, h * 0.48f, warm, 0.18f)
                // Poça principal projetada no asfalto.
                softLight(Offset(w * 0.50f, h * 0.10f), w * 0.29f, h * 0.42f, warm, 0.34f)
                // Núcleo brilhante e longo, o centro do feixe.
                softLight(Offset(w * 0.50f, -h * 0.04f), w * 0.145f, h * 0.40f, hot, 0.50f)
                // Os dois cones, um de cada farol, convergindo à frente.
                softLight(Offset(w * 0.40f, h * 0.08f), w * 0.105f, h * 0.32f, hot, 0.22f)
                softLight(Offset(w * 0.60f, h * 0.08f), w * 0.105f, h * 0.32f, hot, 0.22f)
                // Brilho perto do carro, onde a luz bate primeiro.
                softLight(Offset(w * 0.50f, h * 0.26f), w * 0.22f, h * 0.17f, warm, 0.28f)
                // Respingo ao lado dos para-lamas dianteiros.
                softLight(Offset(w * 0.20f, h * 0.40f), w * 0.13f, h * 0.16f, warm, 0.07f)
                softLight(Offset(w * 0.80f, h * 0.40f), w * 0.13f, h * 0.16f, warm, 0.07f)
            }
        }
        // Brilho vermelho difuso no chao ATRAS do carro, como na
        // referencia: lanterna acesa junto com o farol (suave) e
        // freio por cima (forte, pela derivada de velocidade).
        val tail = maxOf(brakeGlow, if (headlights) 0.50f else 0f)
        if (tail > 0.01f) {
            val red = Color(0xFFFF2015)
            softLight(Offset(w * 0.50f, h * 0.90f), w * 0.31f, h * 0.19f, red, 0.34f * tail)
            softLight(Offset(w * 0.50f, h * 0.86f), w * 0.19f, h * 0.11f, red, 0.42f * tail)
        }
        if (brakeGlow > 0.01f) {
            val frame = frameRect()
            for ((x, y) in REAR_TAILLIGHTS) {
                glowAt(frame, x, y, Color(0xFFFF2A1A), brakeGlow, 0.055f)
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
 * luzes.json, MEDIDAS nos renders em 20/12/2026 — grade e centróides
 * dos pixels das lanternas/faróis; prova em docs/preview-popkamaps/
 * folha-luzes-marcadores-8-quadros.png). Quadro sem farol
 * ou sem lanterna visível = lista vazia, sem brilho inventado:
 * 02 (frente) não tem lanterna; 06 (trás) não tem farol.
 */
private val FRAME_HEADLIGHTS: List<List<Pair<Float, Float>>> = listOf(
    listOf(0.839f to 0.487f),
    listOf(0.640f to 0.465f, 0.817f to 0.463f),
    listOf(0.360f to 0.531f, 0.640f to 0.531f),
    listOf(0.354f to 0.472f, 0.180f to 0.473f),
    listOf(0.161f to 0.500f),
    listOf(0.173f to 0.445f),
    emptyList(),
    listOf(0.830f to 0.442f),
)
private val FRAME_TAILLIGHTS: List<List<Pair<Float, Float>>> = listOf(
    listOf(0.145f to 0.437f),
    listOf(0.168f to 0.410f),
    emptyList(),
    listOf(0.829f to 0.413f),
    listOf(0.847f to 0.440f),
    listOf(0.595f to 0.388f, 0.821f to 0.362f),
    listOf(0.361f to 0.506f, 0.636f to 0.506f),
    listOf(0.340f to 0.405f, 0.168f to 0.398f),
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
        val frame = frameRect()
        if (headlights) {
            for ((x, y) in FRAME_HEADLIGHTS[f]) {
                glowAt(frame, x, y, Color(0xFFFFE9A8), 0.85f, 0.055f)
            }
        }
        if (brakeGlow > 0.01f) {
            for ((x, y) in FRAME_TAILLIGHTS[f]) {
                glowAt(frame, x, y, Color(0xFFFF2A1A), brakeGlow, 0.055f)
            }
        }
    }
}
