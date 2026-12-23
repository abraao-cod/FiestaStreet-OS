package com.fiestastreetos.fiesta

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.core.ui.Icon
import com.irvingguerra.litedash.core.ui.Icons
import com.irvingguerra.litedash.core.ui.LocalCardLook
import com.irvingguerra.litedash.core.ui.LocalColors
import com.irvingguerra.litedash.core.ui.MIN_OPACITY
import com.irvingguerra.litedash.rememberLightsNight
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Vista da via do Rocam (pedido do Abraão, 22 e 23/12/2026), em três
 * câmeras: Alta, Perseguição e Lateral ([RoadCamera]).
 *
 * Pista, mato e carro são renders próprios de uma cena 3D: o casco tem as
 * medidas reais do sedan (4,227 × 1,487 m, entre-eixos 2,488, pneus
 * 175/65 R14) e os detalhes seguem fotos do modelo (ver
 * carro-rocam/scripts/cena/). Cada LUZ é uma camada separada, somada
 * sobre a noite: farol, lanternas no chão, lanternas e brake light no
 * carro. Assim farol e freio reais continuam mandando.
 *
 * Com o carro andando, o reflexo dos postes corre pela lataria: 8 renders
 * da mesma faixa de luz em posições seguidas, fundidos entre si. A placa
 * é desenhada por cima, em perspectiva ([drawPlate]).
 *
 * O que passa pelo carro e as cores de cada paisagem ficam em
 * FiestaRoadScenery.kt; o balanço da carroceria, em CarSway.kt.
 */
internal class SceneView(
    val x: Float,
    private val y: Float,
    val z: Float,
    pitchDeg: Double,
    /** Giro para a direita, negativo; 0 = olhando para a frente. */
    yawDeg: Double,
    /** Distância focal, em alturas da cena. */
    val focal: Float,
    /** Recorte do carro (x, y, largura, altura), em alturas da cena. */
    val car: FloatArray,
    /** Cantos da placa, em frações da cena inteira. */
    val plate: FloatArray,
) {
    /** A curva da rota; null ou reta = a pista de sempre. Só o desenho mexe nela. */
    var bend: RoadBend? = null

    private fun bent(px: Float, py: Float): Float = bend?.across(px, py) ?: py

    private val c = cos(Math.toRadians(pitchDeg)).toFloat()
    private val s = sin(Math.toRadians(pitchDeg)).toFloat()

    /** Altura do horizonte, em frações da cena. */
    val horizon = 0.5f - focal * s / c
    private val cg = cos(Math.toRadians(yawDeg)).toFloat()
    private val sg = sin(Math.toRadians(yawDeg)).toFloat()

    /** Distância até a câmera, no eixo dela; perto de 0 ou negativa = atrás. */
    fun depth(px: Float, py: Float, pz: Float = 0f): Float =
        ((px - x) * cg + (bent(px, py) - y) * sg) * c + (z - pz) * s

    /**
     * Metros ([px] à frente, [py] à esquerda, [pz] acima do chão) para a
     * tela; [h] = altura da cena. Atrás da câmera: [Offset.Unspecified].
     */
    fun project(px: Float, py: Float, h: Float, centerX: Float, top: Float, pz: Float = 0f): Offset {
        if (depth(px, py, pz) < NEAREST_M) return Offset.Unspecified
        return place(px, bent(px, py), h, centerX, top, pz)
    }

    /** Como [project], mas nunca falta: atrás da câmera, encosta nela. */
    fun projectNear(px: Float, py: Float, h: Float, centerX: Float, top: Float): Offset =
        place(px, bent(px, py), h, centerX, top, 0f)

    /** Para onde o carro aponta, faça a pista curva ou não. */
    fun vanish(h: Float, centerX: Float, top: Float): Offset = place(100_000f, 0f, h, centerX, top, 0f)

    private fun place(px: Float, py: Float, h: Float, centerX: Float, top: Float, pz: Float): Offset {
        val ahead = (px - x) * cg + (py - y) * sg
        val far = (ahead * c + (z - pz) * s).coerceAtLeast(NEAREST_M)
        val side = (py - y) * cg - (px - x) * sg
        val up = ahead * s - (z - pz) * c
        return Offset(centerX - focal * h * side / far, top + h / 2f - focal * h * up / far)
    }

    /** O ponto à frente, na linha [py] e altura [pz], que fica a [far] metros da câmera. */
    fun aheadAt(far: Float, py: Float, pz: Float = 0f): Float =
        x + ((far - (z - pz) * s) / c - (py - y) * sg) / cg

    /** Até que altura se enxerga em ([px], [py]) antes de sair pelo alto da tela. */
    fun visibleHeight(px: Float, py: Float): Float {
        val k = 0.55f / focal
        val ahead = (px - x) * cg + (bent(px, py) - y) * sg
        return z + ahead * (k * c - s) / (c + k * s)
    }

    /** O contrário de [project] sem curva: em [out], metros à frente e à esquerda. Mesmos eixos de [groundLeft]. */
    fun groundAt(across: Float, down: Float, out: FloatArray) {
        val a = down / focal
        val far = z / (s - a * c).coerceAtLeast(0.0005f)
        val ahead = far * (c + a * s)
        val side = far * across / focal
        out[0] = x + ahead * cg - side * sg
        out[1] = y + ahead * sg + side * cg
    }

    /**
     * O contrário de [project], para um pixel no chão: quantos metros à
     * esquerda do carro. [across] e [down] em alturas da cena, a partir do
     * centro (positivos para a esquerda e para cima). NaN = céu.
     */
    fun groundLeft(across: Float, down: Float): Float {
        val a = down / focal
        val drop = s - a * c
        if (drop < 0.002f) return Float.NaN
        val far = z / drop
        return y + far * (c + a * s) * sg + far * across / focal * cg
    }
}

/** Mais perto que isto a projeção estoura. */
internal const val NEAREST_M = 0.6f

/** Mesmos números de carro-rocam/scripts/cena/cena.py; recortes saem de compoe.py. */
private val HIGH_VIEW = SceneView(
    -4.5f, 0f, 3.5f, 19.5, 0.0, 1.05f,
    floatArrayOf(0.85938f, 0.39583f, 0.41146f, 0.43229f),
    floatArrayOf(0.48099f, 0.67674f, 0.51901f, 0.67674f, 0.51885f, 0.69991f, 0.48115f, 0.69991f),
)
private val CHASE_VIEW = SceneView(
    -5.3f, 0f, 1.45f, 5.8, 0.0, 1.45f,
    floatArrayOf(0.80729f, 0.27083f, 0.52083f, 0.44792f),
    floatArrayOf(0.47489f, 0.48734f, 0.52511f, 0.48734f, 0.52505f, 0.52193f, 0.47495f, 0.52193f),
)

private val SIDE_VIEW = SceneView(
    -4.3f, 3.2f, 1.85f, 9.3, -27.0, 1.38f,
    floatArrayOf(0.75521f, 0.27083f, 0.72917f, 0.46875f),
    floatArrayOf(0.58223f, 0.50927f, 0.62126f, 0.50165f, 0.6208f, 0.53354f, 0.5819f, 0.5422f),
)

private fun viewOf(camera: RoadCamera) = when (camera) {
    RoadCamera.HIGH -> HIGH_VIEW
    RoadCamera.CHASE -> CHASE_VIEW
    RoadCamera.SIDE -> SIDE_VIEW
}

/** Largura do render em alturas dele. */
internal const val ASPECT = 2048f / 960f
/** Lanternas junto com o farol, sem frear. */
private const val TAIL_ALPHA = 0.5f

private const val SHINE_FRAMES = 8

/**
 * Volta da contagem, em períodos da faixa (720 m). Tudo que passa se
 * repete num divisor disto: 48 m, 24 m, 120 m, 180 m. Assim nada pula.
 */
private const val LAPS = 60

private class SceneImages(
    val road: ImageBitmap,
    val beam: ImageBitmap,
    val tail: ImageBitmap,
    val car: ImageBitmap,
    val carLight: ImageBitmap,
    val carBrake: ImageBitmap,
    val shine: List<ImageBitmap>,
    /** Rodas borradas pelo giro; só na câmera que mostra o lado do carro. */
    val wheels: ImageBitmap?,
    val props: SceneryImages,
    private val view: SceneView,
) {
    // Só existem se uma rota pedir curva.
    val roadGround by lazy { GroundImage(road, view) }
    val beamGround by lazy { GroundImage(beam, view) }
}

/**
 * Uma cena por vez na memória para a tela cheia e outra, pequena, para a
 * peça do início; trocar de câmera ou paisagem solta a anterior.
 */
private object SceneCache {
    private class Slot(val key: Key, val images: SceneImages)
    private data class Key(val height: Int, val paint: Int, val camera: RoadCamera, val landscape: RoadLandscape)

    private var whole: Slot? = null
    private var melted: Slot? = null

    /** Decodifica uma vez por tamanho: numa peça pequena não carrega a imagem inteira. */
    @Synchronized
    fun load(
        context: Context, wanted: Int, paint: Color, camera: RoadCamera, landscape: RoadLandscape, melt: Boolean,
    ): SceneImages? {
        val now = Key(wanted, paint.toArgb(), camera, landscape)
        (if (melt) melted else whole)?.let {
            if (it.key.height >= wanted && it.key.copy(height = wanted) == now) return it.images
        }
        return runCatching {
            val h = wanted.coerceIn(200, 1152)
            fun raw(path: String): Bitmap = context.assets.open("fiesta-cena/$path.webp").use { BitmapFactory.decodeStream(it) }
            // O que muda com a paisagem fica na pasta dela; o resto é comum às câmeras.
            val base = camera.folder
            val own = if (landscape.folder.isEmpty()) base else "${landscape.folder}/$base"
            val lit = if (landscape.ownCar) own else base
            fun bitmap(folder: String, name: String, width: Float): Bitmap {
                val raw = raw("$folder/$name")
                val w = width.roundToInt().coerceAtLeast(1)
                if (w >= raw.width) return raw
                val small = Bitmap.createScaledBitmap(raw, w, (raw.height * w / raw.width.toFloat()).roundToInt(), true)
                if (small !== raw) raw.recycle()
                return small
            }
            val full = h * ASPECT
            val view = viewOf(camera)
            val carW = h * view.car[2]
            fun image(folder: String, name: String, width: Float) = bitmap(folder, name, width).asImageBitmap()
            // Na peça, as luzes vão sobre o papel de parede: preto tem que ser nada, não preto.
            fun light(folder: String, name: String, width: Float) =
                bitmap(folder, name, width).let { if (melt) lightOnly(it) else it }.asImageBitmap()
            SceneImages(
                bitmap(own, "pista", full).let { if (melt) meltedRoad(it, view, landscape) else it }.asImageBitmap(),
                (if (melt) beamOnly(bitmap(own, "farol", full)) else bitmap(own, "farol", full)).asImageBitmap(), light(base, "lanterna", full),
                painted(bitmap(lit, "carro", carW), bitmap(base, "carro-pintura", carW), paint).asImageBitmap(),
                image(base, "carro-luz", carW), image(base, "carro-freio", carW),
                // Sempre sem o fundo preto: o carro é uma camada só dele, sem pista embaixo.
                List(SHINE_FRAMES) { lightOnly(bitmap(base, "reflexo-$it", carW)).asImageBitmap() },
                if (camera == RoadCamera.SIDE) image(lit, "rodas", carW) else null,
                SceneryImages.load(landscape, ::raw) { if (melt) lightOnly(it) else it },
                view,
            )
        }.onSuccess { if (melt) melted = Slot(now, it) else whole = Slot(now, it) }.getOrNull()
    }
}

/** Conta os períodos da faixa sem recompor nada: só o desenho lê. */
private class Laps {
    private var last = 0f
    private var count = 0

    fun advance(phase: Float): Float {
        if (phase < last - 0.5f) count = (count + 1) % LAPS
        last = phase
        return count + phase
    }
}

/** O balanço anda junto com o desenho: só há quadro novo com o carro em movimento. */
private class SwayClock {
    val sway = CarSway()
    private var last = 0L

    fun advance(kmh: Float, effect: Float): CarSway {
        val now = System.nanoTime()
        val seconds = (now - last) / 1e9f
        // Primeiro quadro, ou volta de uma pausa: só acerta o relógio.
        if (last != 0L && seconds < 0.5f) sway.advance(kmh, seconds)
        last = now
        if (effect == 0f) sway.rest()
        return sway
    }
}

/**
 * Como a estrada aparece. Sem valor (a peça do início, a tela dividida):
 * conforme os cartões ([fiestaRoadWhole]). Com valor (tela cheia, aberta com um
 * toque): a cena inteira, que surge conforme a peça cresce, de 0 a 1.
 */
val LocalRoadFill = staticCompositionLocalOf<(() -> Float)?> { null }

/**
 * A cena inteira, com fundo? Em tela cheia, sempre. Na peça, segue Ajustes →
 * Tela inicial → Interface → Cartões: Sólidos = inteira; Vidro e Foscos =
 * desfeita no papel de parede.
 */
@Composable
fun fiestaRoadWhole(): Boolean = LocalRoadFill.current != null || !LocalCardLook.current.style.see

/**
 * [phase], [effect] e [rush] são os mesmos da via original (RoadView): o
 * avanço da faixa, a força do efeito de velocidade e o passo dos riscos.
 * [speed], em km/h, move o balanço do carro.
 * Parado, nenhum deles muda e nada é redesenhado.
 */
@Composable
fun FiestaRoadScene(
    d: Dependencies,
    phase: () -> Float,
    effect: () -> Float,
    rush: () -> Float,
    speed: () -> Float,
    onReady: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val camera = FiestaCarLook.camera
    val landscape = FiestaCarLook.landscape
    val plate = FiestaCarLook.plate
    val paint = d.prefs.carPaint.color
    val fill = LocalRoadFill.current
    val melt = !fiestaRoadWhole()
    // «Quanto aparecem», dos cartões de vidro: aqui, o quanto o asfalto fecha.
    val closed = ((LocalCardLook.current.opacity - MIN_OPACITY) / (1f - MIN_OPACITY)).coerceIn(0f, 1f)
    val view = viewOf(camera)
    var images by remember(camera, landscape, melt) { mutableStateOf<SceneImages?>(null) }
    var heightPx by remember { mutableStateOf(0) }
    LaunchedEffect(heightPx, paint, camera, landscape, melt) {
        if (heightPx <= 0) return@LaunchedEffect
        images = withContext(Dispatchers.IO) { SceneCache.load(context, heightPx, paint, camera, landscape, melt) }
        onReady?.invoke()
    }

    val headlights = rememberLightsNight(d.prefs) == true
    val head by animateFloatAsState(if (headlights) 1f else 0f, tween(350), label = "sceneBeam")
    val brake = rememberBrakeGlow(d)
    val laps = remember { Laps() }
    val clock = remember { SwayClock() }
    val route = remember { RouteBend() }
    val mesh = rememberGroundMesh(view)
    val scenery = remember(landscape) { Scenery(landscape) }
    // Duas camadas: a pista pode se desfazer nas bordas; o carro, nunca.
    Canvas(
        modifier
            .fillMaxSize()
            .onSizeChanged { heightPx = sceneHeight(view, it.width.toFloat(), it.height.toFloat(), melt).roundToInt() }
            .then(if (melt) Modifier else Modifier.clip(RoundedCornerShape(20.dp)))
            .graphicsLayer {
                if (fill != null) alpha = fill().coerceIn(0f, 1f)
                if (melt) compositingStrategy = CompositingStrategy.Offscreen
            },
    ) {
        val scene = images ?: return@Canvas
        val h = sceneHeight(view, size.width, size.height, melt)
        val bend = route.advance(speed())
        view.bend = bend.takeUnless { it.straight }
        val line = if (FiestaCarLook.routeLine) bend.presence else 0f
        drawRoadLayer(scene, scenery, mesh, view, h, head, brake, laps.advance(phase()), effect(), rush(), melt, closed, line, bend.closeness())
        view.bend = null
    }
    Canvas(modifier.fillMaxSize()) {
        val scene = images ?: return@Canvas
        val h = sceneHeight(view, size.width, size.height, melt)
        val rate = effect()
        drawCarLayer(
            scene, landscape, view, h, head, brake, laps.advance(phase()), rate,
            clock.advance(speed(), rate), camera == RoadCamera.SIDE, plate,
        )
    }
}

/**
 * Tela cheia: a cena cobre tudo; se sobrar altura, corta o céu, nunca o
 * carro. Na peça não há o que cobrir (o fundo é o papel de parede), então
 * a estrada aparece até o horizonte.
 */
private fun sceneHeight(view: SceneView, width: Float, height: Float, melt: Boolean): Float {
    val cover = width / ASPECT
    val toHorizon = height / (1f - (view.horizon - 0.15f).coerceAtLeast(0f))
    return maxOf(height, if (melt) minOf(cover, toHorizon) else cover)
}

private fun DrawScope.drawRoadLayer(
    s: SceneImages,
    scenery: Scenery,
    mesh: GroundMesh,
    view: SceneView,
    h: Float,
    head: Float,
    brake: Float,
    lap: Float,
    effect: Float,
    rush: Float,
    melt: Boolean,
    closed: Float,
    line: Float,
    near: Float,
) {
    val w = h * ASPECT
    val left = (size.width - w) / 2f
    val top = size.height - h
    val tail = maxOf(brake, head * TAIL_ALPHA)
    val look = scenery.landscape
    val bent = view.bend != null
    if (!bent || !melt) layer(s.road, left, top, w, h)
    if (bent) with(mesh) { drawGround(s.roadGround, h, top, sides = !melt) }
    // Translúcida sobre ela mesma: o asfalto fecha e o céu continua livre.
    if (melt && closed > 0.01f) {
        if (bent) with(mesh) { drawGround(s.roadGround, h, top, closed) } else layer(s.road, left, top, w, h, closed)
    }
    if (melt) {
        // O asfalto translúcido clareia a sombra do render: reforça sob o carro.
        withTransform({
            translate(left + h * (view.car[0] + view.car[2] / 2f), top + h * (view.car[1] + view.car[3] * 0.88f))
            scale(h * view.car[2] * 0.56f, h * view.car[3] * 0.24f, Offset.Zero)
        }) { drawCircle(SHADE, 1f, Offset.Zero, alpha = 0.75f) }
    }
    if (head > 0.01f) {
        if (bent) with(mesh) { drawGround(s.beamGround, h, top, head, add = true) }
        else layer(s.beam, left, top, w, h, head, BlendMode.Plus)
    }
    if (tail > 0.01f) layer(s.tail, left, top, w, h, tail * look.tailOnRoad, BlendMode.Plus)
    with(scenery) { drawPassing(s.props, view, h, top, head, lap, effect, rush, melt, line, near) }
    if (melt) {
        // Some aos poucos nas quatro bordas, como a via original do LiteDash.
        val from = maxOf(0f, left)
        drawRect(fadeAcross(from, size.width - from), blendMode = BlendMode.DstIn)
        drawRect(FADE_DOWN, blendMode = BlendMode.DstIn)
    } else if (look.shade > 0f) {
        // Velocidade e dados da viagem ficam legíveis sobre céu claro.
        shade(0f, look.shade)
        shade(size.width, look.shade)
    }
}

private fun fadeAcross(from: Float, to: Float) = Brush.horizontalGradient(
    0f to Color.Transparent, 0.12f to Color.Black, 0.88f to Color.Black, 1f to Color.Transparent,
    startX = from, endX = to,
)

private val FADE_DOWN = Brush.verticalGradient(
    0f to Color.Transparent, 0.16f to Color.Black, 0.82f to Color.Black, 1f to Color.Transparent,
)

private fun DrawScope.drawCarLayer(
    s: SceneImages,
    look: RoadLandscape,
    view: SceneView,
    h: Float,
    head: Float,
    brake: Float,
    lap: Float,
    effect: Float,
    sway: CarSway,
    fromSide: Boolean,
    plate: String,
) {
    val w = h * ASPECT
    val left = (size.width - w) / 2f
    val top = size.height - h
    val tail = maxOf(brake, head * TAIL_ALPHA)
    val x = left + h * view.car[0]
    val y = top + h * view.car[1]
    val cw = h * view.car[2]
    val ch = h * view.car[3]
    withTransform({ transform(bodyMatrix(sway, x + cw / 2f, y + ch * 0.93f, h, fromSide)) }) {
        layer(s.car, x, y, cw, ch)
        if (s.wheels != null && effect > 0.01f) layer(s.wheels, x, y, cw, ch, effect * 5f)
        // Reflexo do poste: dois quadros vizinhos se misturam, sem degrau.
        val shine = if (look.lampEvery > 0) lap % look.lampEvery else 1f
        if (shine < 1f) {
            val at = shine * (SHINE_FRAMES - 1)
            val i = at.toInt().coerceIn(0, SHINE_FRAMES - 2)
            val mix = at - i
            // Entra e sai aos poucos.
            val gain = (minOf(shine, 1f - shine) * 8f).coerceAtMost(1f)
            layer(s.shine[i], x, y, cw, ch, (1f - mix) * gain, BlendMode.Plus)
            layer(s.shine[i + 1], x, y, cw, ch, mix * gain, BlendMode.Plus)
        }
        val corners = List(4) { Offset(left + w * view.plate[it * 2], top + h * view.plate[it * 2 + 1]) }
        // Com o farol ligado, a luz de placa também acende.
        drawPlate(plate, corners, maxOf(look.plateLight, 0.60f + 0.32f * head))
        if (tail > 0.01f) layer(s.carLight, x, y, cw, ch, tail)
        if (brake > 0.01f) layer(s.carBrake, x, y, cw, ch, brake)
    }
}

/**
 * O [sway] em pixels: a carroceria se mexe presa ao chão (centro
 * [cx], base [ground]), a sombra e a pista ficam. De lado, o mergulho
 * aparece como a frente mais baixa; de trás, como a traseira mais alta.
 */
private fun bodyMatrix(sway: CarSway, cx: Float, ground: Float, h: Float, fromSide: Boolean): Matrix {
    val lean = if (fromSide) sway.roll * 0.6f else sway.roll
    val slope = if (fromSide) -sway.pitch * 0.85f else sway.roll * 0.45f
    val stretch = if (fromSide) sway.heave else sway.heave + sway.pitch * 0.9f
    val lift = if (fromSide) 0f else sway.pitch * h * 0.075f
    val m = Matrix()
    // x' = x - lean·(y - base);  y' = y + stretch·(y - base) + slope·(x - centro) - lift
    m[1, 0] = -lean
    m[0, 1] = slope
    m[1, 1] = 1f + stretch
    m[3, 0] = lean * ground
    m[3, 1] = -stretch * ground - slope * cx - lift
    return m
}

private fun DrawScope.shade(x: Float, alpha: Float) = withTransform({
    translate(x, 0f)
    scale(size.width * 0.42f, size.height * 0.45f, Offset.Zero)
}) {
    drawCircle(SHADE, 1f, Offset.Zero, alpha = alpha)
}

private val SHADE = Brush.radialGradient(
    0f to Color.Black,
    0.4f to Color.Black.copy(alpha = 0.55f),
    0.75f to Color.Black.copy(alpha = 0.16f),
    1f to Color.Transparent,
    center = Offset.Zero,
    radius = 1f,
)

internal fun DrawScope.layer(
    image: ImageBitmap,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    alpha: Float = 1f,
    blend: BlendMode = BlendMode.SrcOver,
    tint: ColorFilter? = null,
) = drawImage(
    image,
    dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
    dstSize = IntSize(w.roundToInt(), h.roundToInt()),
    alpha = alpha.coerceIn(0f, 1f),
    colorFilter = tint,
    blendMode = blend,
    filterQuality = FilterQuality.Medium,
)

/** Quanto vale um canal do prata do render quando a tinta é a de fábrica. */
private const val SILVER = 0.79f

/**
 * A cor escolhida em Ajustes → Seu carro, só onde há pintura ([mask]).
 * Feito pixel a pixel, uma vez por cor: o modo Multiply do Compose não
 * existe no Android 9 da central.
 */
private fun painted(car: Bitmap, mask: Bitmap, color: Color): Bitmap {
    val r = color.red / SILVER
    val g = color.green / SILVER
    val b = color.blue / SILVER
    if (minOf(r, g, b) > 0.96f && maxOf(r, g, b) < 1.1f) return car
    if (car.width != mask.width || car.height != mask.height) return car
    val w = car.width
    val px = IntArray(w * car.height)
    val m = IntArray(px.size)
    car.getPixels(px, 0, w, 0, 0, w, car.height)
    mask.getPixels(m, 0, w, 0, 0, w, car.height)
    fun channel(v: Int, k: Float, a: Float) = (v * (1f + (k - 1f) * a)).toInt().coerceIn(0, 255)
    for (i in px.indices) {
        val a = (m[i] ushr 24) / 255f
        if (a == 0f) continue
        val c = px[i]
        px[i] = (c and 0xFF000000.toInt()) or
            (channel((c shr 16) and 0xFF, r, a) shl 16) or
            (channel((c shr 8) and 0xFF, g, a) shl 8) or
            channel(c and 0xFF, b, a)
    }
    return Bitmap.createBitmap(px, w, car.height, Bitmap.Config.ARGB_8888)
}

/** Muda cada pixel de [bitmap] uma vez só, ao carregar. */
private inline fun remade(bitmap: Bitmap, pixel: (x: Int, y: Int, color: Int) -> Int): Bitmap {
    val w = bitmap.width
    val h = bitmap.height
    val px = IntArray(w * h)
    bitmap.getPixels(px, 0, w, 0, 0, w, h)
    for (y in 0 until h) for (x in 0 until w) px[y * w + x] = pixel(x, y, px[y * w + x])
    return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
}

/** Luz sobre preto vira luz sobre nada: a opacidade é o canal mais forte. */
private fun lightOnly(bitmap: Bitmap) = remade(bitmap) { _, _, c ->
    val r = (c shr 16) and 0xFF
    val g = (c shr 8) and 0xFF
    val b = c and 0xFF
    val a = maxOf(r, g, b)
    if (a == 0) 0 else (a shl 24) or (r * 255 / a shl 16) or (g * 255 / a shl 8) or (b * 255 / a)
}

/** O farol numa cor só: onde é fraco, a compressão da imagem deixa manchas que o papel de parede revela. */
private fun beamOnly(bitmap: Bitmap) = remade(bitmap) { _, _, c ->
    (maxOf((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF) shl 24) or 0xFFF3DB
}

/**
 * A pista da peça: sem céu e sem margem, com o asfalto translúcido, mais
 * fechado perto do carro e sumindo no horizonte.
 */
private fun meltedRoad(bitmap: Bitmap, view: SceneView, landscape: RoadLandscape): Bitmap {
    val w = bitmap.width
    val h = bitmap.height.toFloat()
    val horizon = view.horizon * h
    return remade(bitmap) { x, y, c ->
        val left = view.groundLeft((w / 2f - x - 0.5f) / h, (h / 2f - y - 0.5f) / h)
        if (left.isNaN()) return@remade 0
        val out = maxOf(left - ROAD_LEFT, ROAD_RIGHT - left)
        val side = 1f - ((out - landscape.vergeM) / landscape.vergeFadeM).coerceIn(0f, 1f)
        val near = ((y - horizon) / (h - horizon)).coerceIn(0f, 1f)
        val alpha = 0.86f * near.pow(0.55f) * side * side * (3f - 2f * side)
        ((alpha * 255f).toInt() shl 24) or (c and 0xFFFFFF)
    }
}

/** Ícone do farol sob a velocidade, só com o farol aceso. */
@Composable
fun FiestaRoadLightIcon(d: Dependencies) {
    if (rememberLightsNight(d.prefs) == true) {
        Icon(Icons.headlight, LocalColors.current.text, 30.dp, Modifier.padding(top = 8.dp))
    }
}
