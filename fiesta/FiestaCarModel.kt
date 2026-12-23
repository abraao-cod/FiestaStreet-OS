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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.watch
import com.irvingguerra.litedash.rememberLightsNight
import kotlinx.coroutines.delay
import kotlin.math.exp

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
 * - farol clareando a estrada à frente (por baixo do carro)
 *   enquanto o farol real estiver aceso, pelo detector do próprio LiteDash ([rememberLightsNight]:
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
internal fun rememberBrakeGlow(d: Dependencies): Float {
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

/** Horizonte da via (Road.kt, 0,34 da peca) em fracao da caixa do Rocam (0,50 da peca, a 0,03 da base). */
private const val BEAM_HORIZON = -0.26f

/** Queda gaussiana que chega a zero exato na borda: sem degrau nenhum. */
private val SOFT_FALLOFF = FloatArray(11) { i ->
    val t = i / 10f
    ((exp(-4.5f * t * t) - exp(-4.5f)) / (1f - exp(-4.5f))).coerceAtLeast(0f)
}

/**
 * Elipse de luz difusa, em fracoes da caixa do carro: gradiente radial
 * num circulo achatado, com alpha caindo a zero na borda.
 */
private fun DrawScope.softLight(x: Float, y: Float, rx: Float, ry: Float, color: Color, alpha: Float) {
    val radiusX = size.width * rx
    val radiusY = size.height * ry
    if (alpha <= 0.003f || radiusX <= 0f || radiusY <= 0f) return
    val center = Offset(size.width * x, size.height * y)
    val stops = Array(SOFT_FALLOFF.size) { i -> i / 10f to color.copy(alpha = alpha * SOFT_FALLOFF[i]) }
    withTransform({ scale(1f, radiusY / radiusX, center) }) {
        drawCircle(Brush.radialGradient(*stops, center = center, radius = radiusX), radiusX, center)
    }
}

/**
 * Farol no asfalto (v1.11.21, referencia do Abraao: vista alta
 * noturna). Elipses difusas empilhadas do para-choque ao horizonte,
 * estreitando com a perspectiva da via. Nenhuma passa do horizonte
 * (o raio vertical e limitado a distancia ate ele) e nao ha recorte.
 */
private fun DrawScope.drawBeam() {
    val warm = Color(0xFFFFF0CC)
    val hot = Color(0xFFFFFAEC)
    // Noite sobre a pista, pra luz ser a protagonista.
    softLight(0.50f, 0.46f, 1.05f, 0.72f, Color(0xFF05070A), 0.70f)
    // Tapete de luz: largo perto do carro, fino la longe.
    for (i in 0 until 14) {
        val t = i / 13f
        val y = 0.30f + (BEAM_HORIZON + 0.05f - 0.30f) * t
        val k = (y - BEAM_HORIZON) / (0.30f - BEAM_HORIZON)
        softLight(0.50f, y, 0.03f + 0.37f * k, minOf(0.26f * k + 0.04f, y - BEAM_HORIZON), warm, 0.055f + 0.075f * (1f - t))
    }
    for (side in intArrayOf(-1, 1)) {
        // Um facho por farol, convergindo no horizonte.
        for (i in 0 until 8) {
            val t = i / 7f
            val y = 0.28f + (BEAM_HORIZON + 0.06f - 0.28f) * t
            val k = (y - BEAM_HORIZON) / (0.28f - BEAM_HORIZON)
            softLight(0.50f + side * 0.085f * k, y, 0.015f + 0.085f * k, minOf(0.22f * k + 0.03f, y - BEAM_HORIZON), hot, 0.12f * (1f - 0.4f * t))
        }
        // Respingo ao lado dos para-lamas.
        softLight(0.50f + side * 0.20f, 0.35f, 0.24f, 0.13f, warm, 0.17f)
    }
    // Onde a luz bate primeiro, logo a frente do capo.
    softLight(0.50f, 0.24f, 0.24f, 0.17f, Color(0xFFFFFCF2), 0.55f)
}

/** Brilho vermelho das lanternas no chao, atras do carro. */
private fun DrawScope.drawTailGlow(tail: Float) {
    softLight(0.50f, 0.91f, 0.60f, 0.14f, Color(0xFFC81428), 0.50f * tail)
    softLight(0.50f, 0.90f, 0.36f, 0.11f, Color(0xFFFF2430), 0.36f * tail)
}

/** Luz no CHAO: desenhada antes do carro, entao nunca cobre a lataria. */
@Composable
fun FiestaRoadGroundLights(d: Dependencies, modifier: Modifier = Modifier) {
    val headlights = rememberLightsNight(d.prefs) == true
    val brakeGlow = rememberBrakeGlow(d)
    if (!headlights && brakeGlow <= 0.01f) return

    Canvas(modifier.fillMaxSize()) {
        if (headlights) drawBeam()
        drawTailGlow(maxOf(brakeGlow, if (headlights) 0.45f else 0f))
    }
}

/** Lanternas acesas, por cima do carro: suaves com o farol, fortes no freio. */
@Composable
fun FiestaRoadLights(d: Dependencies, modifier: Modifier = Modifier) {
    val headlights = rememberLightsNight(d.prefs) == true
    val brakeGlow = rememberBrakeGlow(d)
    val lamp = maxOf(brakeGlow, if (headlights) 0.35f else 0f)
    if (lamp <= 0.01f) return

    Canvas(modifier.fillMaxSize()) {
        val frame = frameRect()
        for ((x, y) in REAR_TAILLIGHTS) glowAt(frame, x, y, Color(0xFFFF2A1A), lamp, 0.055f)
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

/** As mesmas posições nos renders 3D do Rocam (1.11.24), calculadas pela câmera. */
private val ROCAM_HEADLIGHTS: List<List<Pair<Float, Float>>> = listOf(
    listOf(0.8528f to 0.5075f),
    listOf(0.6871f to 0.5035f, 0.8402f to 0.4635f),
    listOf(0.3684f to 0.5208f, 0.6316f to 0.5208f),
    listOf(0.1598f to 0.4635f, 0.3129f to 0.5035f),
    listOf(0.1472f to 0.5075f),
    emptyList(),
    emptyList(),
    emptyList(),
)
private val ROCAM_TAILLIGHTS: List<List<Pair<Float, Float>>> = listOf(
    listOf(0.1096f to 0.4546f),
    emptyList(),
    emptyList(),
    emptyList(),
    listOf(0.8903f to 0.4546f),
    listOf(0.7104f to 0.4598f, 0.8771f to 0.4206f),
    listOf(0.3532f to 0.4806f, 0.6468f to 0.4806f),
    listOf(0.1229f to 0.4206f, 0.2897f to 0.4598f),
)

/** Cantos da placa em cada quadro (dianteira ou traseira); vazio nos perfis. */
private val ROCAM_PLATES: List<List<Pair<Float, Float>>> = listOf(
    emptyList(),
    listOf(0.7892f to 0.5512f, 0.8397f to 0.5358f, 0.8392f to 0.5835f, 0.7887f to 0.6002f),
    listOf(0.4548f to 0.5908f, 0.5452f to 0.5908f, 0.5451f to 0.6424f, 0.4549f to 0.6424f),
    listOf(0.1603f to 0.5358f, 0.2109f to 0.5512f, 0.2113f to 0.6002f, 0.1608f to 0.5835f),
    emptyList(),
    listOf(0.7756f to 0.4233f, 0.8264f to 0.4119f, 0.8260f to 0.4597f, 0.7752f to 0.4724f),
    listOf(0.4550f to 0.4577f, 0.5450f to 0.4577f, 0.5449f to 0.5093f, 0.4551f to 0.5093f),
    listOf(0.1736f to 0.4119f, 0.2244f to 0.4233f, 0.2248f to 0.4724f, 0.1740f to 0.4597f),
)

/**
 * Luzes em qualquer ângulo do giro (home/Ajustes, CarTurntable): farol
 * aceso pelo ILL e lanterna de freio pela derivada de velocidade, nas
 * posições do quadro [frame] (0..7). No Rocam ([carId]) usa as posições
 * do render e mostra a placa de Ajustes → Fiesta; nos demais modelos as
 * posições são aproximadas.
 */
@Composable
fun FiestaCarLights(d: Dependencies, frame: Int, carId: String, modifier: Modifier = Modifier) {
    val headlights = rememberLightsNight(d.prefs) == true
    val brakeGlow = rememberBrakeGlow(d)
    val rocam = carId == FiestaCarPackage.CAR_ID
    val plate = if (rocam) FiestaCarLook.plate else ""
    if (!headlights && brakeGlow <= 0.01f && plate.isEmpty()) return
    val f = ((frame % 8) + 8) % 8
    Canvas(modifier.fillMaxSize()) {
        val box = frameRect()
        val (origin, area) = box
        if (plate.isNotEmpty()) {
            drawPlate(plate, ROCAM_PLATES[f].map { (x, y) -> Offset(origin.x + area.width * x, origin.y + area.height * y) }, 0.93f)
        }
        if (headlights) {
            for ((x, y) in (if (rocam) ROCAM_HEADLIGHTS else FRAME_HEADLIGHTS)[f]) {
                glowAt(box, x, y, Color(0xFFFFE9A8), 0.85f, 0.055f)
            }
        }
        if (brakeGlow > 0.01f) {
            for ((x, y) in (if (rocam) ROCAM_TAILLIGHTS else FRAME_TAILLIGHTS)[f]) {
                glowAt(box, x, y, Color(0xFFFF2A1A), brakeGlow, 0.055f)
            }
        }
    }
}
