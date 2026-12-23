package com.fiestastreetos.fiesta

import android.graphics.Bitmap
import android.graphics.Matrix as NativeMatrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

internal const val DASH_PERIOD_M = 12f
private const val DASH_M = 4f

/** A faixa central, em metros à esquerda do carro: perto, mas nunca sob as rodas. */
private const val LINE_Y = 1.5f
private const val LINE_HALF = 0.065f

/** Bordas do asfalto na cena 3D. */
internal const val ROAD_LEFT = 4.0f
internal const val ROAD_RIGHT = -3.3f

/** Onde está o poste quando o reflexo entra na frente do carro. */
private const val LAMP_START_M = 9.5f

/** Riscos de vento: mesma quantidade da via original do LiteDash. */
private const val STREAKS = 18
private const val GRASS = 56
private const val GRASS_SPAN_M = 48f

private const val BLOCK_M = 15f
private const val BLOCKS = 8

/** Pedaços do contorno da pista na curva. */
private const val OUTLINE = 28

private const val PINES = 24
/** A linha da rota: do para-choque até onde a pista já é um fio. */
private const val ROUTE_FROM_M = 4.3f
private const val ROUTE_TO_M = 150f
private const val ROUTE_PIECES = 30
/** Meia largura, em metros. */
private const val LINE_WIDE = 0.55f
/** 0,35 × 720 m é múltiplo de 9 m e de 2,25 m: a volta da contagem não dá pulo. */
private const val ARROW_GAP_M = 9f
private const val ARROWS = 9

/** O rastro da Perseguição vai até embaixo do carro. */
private const val TRAIL_TO_M = 0.6f
private const val TRAIL_PIECES = 28
private const val TRAIL_GAP_M = 2.25f

private const val PINE_SPAN_M = 180f

/** Figuras que passam: fachadas na Cidade neon, pinheiros no Pôr do sol. */
internal class SceneryImages(val facades: List<Bitmap>, val mirrored: List<Bitmap>, val pines: List<ImageBitmap>) {
    companion object {
        fun load(landscape: RoadLandscape, open: (String) -> Bitmap, light: (Bitmap) -> Bitmap): SceneryImages {
            val facades = if (landscape == RoadLandscape.NEON) List(BLOCKS) { open("neon/fachada-$it") } else emptyList()
            // As mesmas fachadas, borradas, para o reflexo no asfalto molhado.
            val mirrored = List(facades.size) { light(open("neon/espelho-$it")) }
            val pines = if (landscape == RoadLandscape.SIERRA) List(4) { open("serra/pinheiro-$it").asImageBitmap() } else emptyList()
            return SceneryImages(facades, mirrored, pines)
        }
    }
}

/**
 * Tudo que passa pelo carro, desenhado em código com a velocidade real.
 * As posições vêm de contas fixas, não de sorteio: nada pisca.
 */
internal class Scenery(val landscape: RoadLandscape) {
    private val path = Path()
    private val quad = NativeMatrix()
    private val from = FloatArray(8)
    private val to = FloatArray(8)
    private val source = Rect()
    private val target = RectF()
    private val solid = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val added = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }

    /** [lap] conta os períodos da faixa já andados; [h] e [top] posicionam a cena. */
    fun DrawScope.drawPassing(
        images: SceneryImages,
        view: SceneView,
        h: Float,
        top: Float,
        head: Float,
        lap: Float,
        effect: Float,
        rush: Float,
        melt: Boolean,
        line: Float,
        near: Float,
    ) {
        val driven = lap * DASH_PERIOD_M
        // Pintada no chão: o que estiver na frente, numa curva, cobre a linha.
        if (line > 0.01f) drawRouteLine(view, h, top, driven, line, near)
        when (landscape) {
            RoadLandscape.NIGHT -> {
                if (effect > 0.02f) drawGrass(view, h, top, head, driven, effect)
                drawDashes(view, h, top, head, driven)
                drawLamps(view, h, top, driven)
                drawPosts(view, h, top, head, driven)
                // Sem o mato em volta, são as linhas de borda que desenham a estrada.
                if (melt) for (y in EDGE_LINES) {
                    val near = view.aheadAt(0.95f, y)
                    val pieces = if (view.bend == null) 1 else OUTLINE
                    for (i in 0 until pieces) {
                        val t0 = i / pieces.toFloat()
                        val t1 = (i + 1f) / pieces
                        ground(
                            view, h, top, near + (220f - near) * t0 * t0, near + (220f - near) * t1 * t1,
                            y - 0.06f, y + 0.06f, POST, 0.35f + 0.35f * effect,
                        )
                    }
                }
            }
            RoadLandscape.NEUTRAL -> {
                drawFloorLines(view, h, top, driven)
                drawDashes(view, h, top, head, driven)
            }
            RoadLandscape.SIERRA -> {
                drawPines(images.pines, view, h, top, driven)
                drawRailPosts(view, h, top, driven)
                if (effect > 0.02f) drawGrass(view, h, top, head, driven, effect)
                drawDashes(view, h, top, head, driven)
            }
            RoadLandscape.NEON -> {
                drawBuildings(images, view, h, top, driven)
                drawNeonLamps(view, h, top, driven)
                drawDashes(view, h, top, head, driven)
            }
        }
        if (effect > 0.02f) drawWind(view, h, top, effect, rush)
    }

    private fun DrawScope.drawDashes(view: SceneView, h: Float, top: Float, head: Float, driven: Float) {
        // Perto demais da câmera a projeção estoura: a faixa começa logo à frente dela.
        val near = view.aheadAt(0.95f, LINE_Y)
        val color = when (landscape) {
            RoadLandscape.NIGHT -> Color(0xFFF7F0DB)
            RoadLandscape.NEUTRAL -> Color(0xFFEDEDED)
            RoadLandscape.SIERRA -> Color(0xFFFAE6CC)
            RoadLandscape.NEON -> Color(0xFFCCF2FF)
        }
        val fade = when (landscape) {
            RoadLandscape.NIGHT -> 60f
            RoadLandscape.NEUTRAL -> 45f
            else -> 70f
        }
        var start = -3f - driven % DASH_PERIOD_M
        while (start < 200f) {
            val a = maxOf(start, near)
            val b = start + DASH_M
            if (b > a + 0.05f) {
                // Clara dentro do farol, sumindo com a distância.
                val mid = (a + b) / 2f
                val alpha = (landscape.daylight * exp(-maxOf(mid, 0f) / fade) + 0.85f * beamAt(mid, head)).coerceAtMost(0.95f)
                if (landscape == RoadLandscape.NEON) {
                    ground(view, h, top, a, b, LINE_Y - 0.20f, LINE_Y + 0.20f, NEON_BLUE, 0.22f * alpha, BlendMode.Plus)
                }
                ground(view, h, top, a, b, LINE_Y - LINE_HALF, LINE_Y + LINE_HALF, color, alpha)
            }
            start += DASH_PERIOD_M
        }
    }

    /**
     * A rota no asfalto, do verde dela no minimapa: sai da frente do carro,
     * segue a curva e some ao longe. As setas correm para a frente com a
     * velocidade e ficam mais fortes chegando na manobra ([near]).
     */
    private fun DrawScope.drawRouteLine(view: SceneView, h: Float, top: Float, driven: Float, shown: Float, near: Float) {
        for (i in 0 until ROUTE_PIECES) {
            val x0 = routeX(i)
            val x1 = routeX(i + 1)
            // Nasce no para-choque e se apaga ao longe, sem ponta.
            val mid = (x0 + x1) / 2f
            val fade = ((mid - ROUTE_FROM_M) / 2.5f).coerceIn(0.35f, 1f) * (1f - mid / ROUTE_TO_M).coerceIn(0f, 1f).pow(0.6f) * shown
            ribbon(view, h, top, x0, x1, LINE_WIDE * 1.9f, ROUTE, 0.16f * fade, BlendMode.Plus)
            ribbon(view, h, top, x0, x1, LINE_WIDE, ROUTE, 0.62f * fade, BlendMode.SrcOver)
        }
        val run = driven * 0.35f % ARROW_GAP_M
        val strong = (0.35f + 0.60f * near) * shown
        for (k in ARROWS downTo 0) {
            val away = 1.5f + run + k * ARROW_GAP_M
            val fade = (away / 5f).coerceIn(0f, 1f) * ((ARROW_GAP_M * ARROWS - away) / 25f).coerceIn(0f, 1f)
            arrow(view, h, top, ROUTE_FROM_M + away, strong * fade)
        }
        // Câmera baixa atrás do carro: ele tapa a linha à frente. Um rastro sai de baixo dele.
        if (view.z < 1.6f) {
            val from = view.aheadAt(0.95f, 0f)
            val step = (TRAIL_TO_M - from) / TRAIL_PIECES
            for (i in 0 until TRAIL_PIECES) {
                val x = from + i * step
                val fade = ((i + 0.5f) / TRAIL_PIECES).pow(1.3f) * shown
                ribbon(view, h, top, x, x + step, LINE_WIDE, ROUTE, 0.55f * fade, BlendMode.SrcOver)
            }
            for (k in 0..2) {
                val x = from + driven * 0.35f % TRAIL_GAP_M + k * TRAIL_GAP_M
                arrow(view, h, top, x, strong * ((x - from) / 2.5f).coerceIn(0f, 1f) * ((TRAIL_TO_M - x) / 0.8f).coerceIn(0f, 1f), 0.5f)
            }
        }
    }

    /** Uma seta deitada no chão, com a ponta para a frente. */
    private fun DrawScope.arrow(view: SceneView, h: Float, top: Float, x: Float, alpha: Float, size: Float = 1f) {
        if (alpha < 0.01f) return
        val cx = this.size.width / 2f
        for (side in SIDES) {
            val y = side * LINE_WIDE * 0.72f
            shape(
                view.project(x + 1.5f * size, 0f, h, cx, top), view.project(x, y, h, cx, top),
                view.project(x - 0.9f * size, y, h, cx, top), view.project(x + 0.6f * size, 0f, h, cx, top),
                Color.White, alpha,
            )
        }
    }

    /** Pedaços curtos perto, longos longe. */
    private fun routeX(i: Int): Float {
        val t = i / ROUTE_PIECES.toFloat()
        return ROUTE_FROM_M + (ROUTE_TO_M - ROUTE_FROM_M) * t * t
    }

    private fun DrawScope.ribbon(
        view: SceneView, h: Float, top: Float, x0: Float, x1: Float, half: Float, color: Color, alpha: Float, blend: BlendMode,
    ) = ground(view, h, top, x0, x1, -half, half, color, alpha, blend)

    /** Um retângulo no chão. */
    private fun DrawScope.ground(
        view: SceneView, h: Float, top: Float, x0: Float, x1: Float, y0: Float, y1: Float,
        color: Color, alpha: Float, blend: BlendMode = BlendMode.SrcOver,
    ) {
        val cx = size.width / 2f
        shape(
            view.project(x0, y1, h, cx, top), view.project(x0, y0, h, cx, top),
            view.project(x1, y0, h, cx, top), view.project(x1, y1, h, cx, top),
            color, alpha, blend,
        )
    }

    private fun DrawScope.shape(
        a: Offset, b: Offset, c: Offset, d: Offset, color: Color, alpha: Float, blend: BlendMode = BlendMode.SrcOver,
    ) {
        if (alpha <= 0.004f || !trace(a, b, c, d)) return
        drawPath(path, color, alpha = alpha.coerceAtMost(1f), blendMode = blend)
    }

    private fun trace(a: Offset, b: Offset, c: Offset, d: Offset): Boolean {
        if (!a.isSpecified || !b.isSpecified || !c.isSpecified || !d.isSpecified) return false
        path.reset()
        path.moveTo(a.x, a.y)
        path.lineTo(b.x, b.y)
        path.lineTo(c.x, c.y)
        path.lineTo(d.x, d.y)
        path.close()
        return true
    }

    /** Mato das margens correndo para trás: riscos rentes ao chão, claros e escuros. */
    private fun DrawScope.drawGrass(view: SceneView, h: Float, top: Float, head: Float, driven: Float, effect: Float) {
        val cx = size.width / 2f
        val dusk = landscape == RoadLandscape.SIERRA
        val length = 0.5f + 2.4f * effect
        for (i in 0 until GRASS) {
            val out = 6f * scatter(i, 0.618f).pow(1.6f)
            val y = if (i % 2 == 0) 4.4f + out else -3.7f - out
            val gone = (scatter(i, 0.7548f) * GRASS_SPAN_M - driven) % GRASS_SPAN_M
            val x = view.x + 1.2f + if (gone < 0f) gone + GRASS_SPAN_M else gone
            val near = view.project(x, y, h, cx, top, 0.12f)
            if (!near.isSpecified) continue
            val dark = i % 3 == 0
            val lit = 0.5f * beamAt(x, head) * (1f - abs(y) / 14f)
            val width = (0.05f * view.focal * h / view.depth(x, y, 0.12f)).coerceAtLeast(1f)
            val color = if (dusk) (if (dark) DUSK_DARK else DUSK_GRASS) else if (dark) GRASS_DARK else GRASS_LIGHT
            val alpha = if (dusk) 0.34f else (if (dark) 0.35f else 0.10f) + lit
            stroke(near, view.project(x + length, y, h, cx, top, 0.12f), width, color, effect * alpha)
        }
    }

    /**
     * Postes à direita, um a cada 48 m, com a luz no asfalto. O que passa
     * pelo carro é o mesmo que acende o reflexo na lataria.
     */
    private fun DrawScope.drawLamps(view: SceneView, h: Float, top: Float, driven: Float) {
        val cx = size.width / 2f
        val spacing = landscape.lampEvery * DASH_PERIOD_M
        for (k in 2 downTo 0) {
            val x = LAMP_START_M - driven % spacing + spacing * k
            if (x < view.x - 2f) continue
            // O mais distante aparece aos poucos.
            val fade = ((LAMP_START_M + spacing * 2f - x) / DASH_PERIOD_M).coerceIn(0f, 1f)
            val pool = view.project(x, -0.9f, h, cx, top)
            val ahead = view.project(x + 1.5f, -0.9f, h, cx, top)
            if (pool.isSpecified && ahead.isSpecified) {
                val far = view.depth(x, -0.9f)
                val rx = 3.4f * view.focal * h / far
                val ry = maxOf(rx * 0.10f, abs(ahead.y - pool.y) * 2.2f)
                glow(LAMP_GLOW, pool, rx, ry, 0.17f * fade * (30f / far).coerceAtMost(1f))
            }
            pole(view, h, top, x, -4.7f, 6.4f, -2.0f, 6.9f, POLE, 0.9f * fade)
            val lamp = view.project(x, -2.0f, h, cx, top, 6.9f)
            if (lamp.isSpecified) {
                val r = 5f * (0.30f * view.focal * h / view.depth(x, -2.0f, 6.9f)).coerceAtLeast(2f)
                glow(LAMP_GLOW, lamp, r, r, 0.95f * fade)
            }
        }
    }

    /** Haste em [y] até a altura [tall] e braço até ([armY], [armZ]). */
    private fun DrawScope.pole(
        view: SceneView, h: Float, top: Float, x: Float, y: Float, tall: Float, armY: Float, armZ: Float, color: Color, alpha: Float,
    ) {
        val cx = size.width / 2f
        val head = view.project(x, y, h, cx, top, tall)
        if (!head.isSpecified) return
        val foot = view.project(x, y, h, cx, top)
        if (foot.isSpecified) stroke(foot, head, (0.13f * view.focal * h / view.depth(x, y)).coerceAtLeast(1f), color, alpha)
        val width = (0.09f * view.focal * h / view.depth(x, y, tall)).coerceAtLeast(1f)
        stroke(head, view.project(x, armY, h, cx, top, armZ), width, color, alpha)
    }

    /** Balizadores brancos com refletor laranja nas duas margens. */
    private fun DrawScope.drawPosts(view: SceneView, h: Float, top: Float, head: Float, driven: Float) {
        val cx = size.width / 2f
        for (k in 7 downTo 0) {
            val x = k * DASH_PERIOD_M + 6.5f - driven % DASH_PERIOD_M + view.x
            val lit = (0.12f + 0.88f * beamAt(x, head)).coerceAtMost(1f)
            for (y in POST_SIDES) {
                val far = view.depth(x, y)
                if (far < NEAREST_M) continue
                val scale = view.focal * h / far
                stroke(
                    view.project(x, y, h, cx, top), view.project(x, y, h, cx, top, 0.85f),
                    (0.10f * scale).coerceAtLeast(1.2f), POST, 0.9f * lit,
                )
                stroke(
                    view.project(x, y, h, cx, top, 0.62f), view.project(x, y, h, cx, top, 0.76f),
                    (0.11f * scale).coerceAtLeast(1.4f), REFLECTOR, 1.2f * lit,
                )
            }
        }
    }

    /** Neutra: linhas finas atravessadas no piso, uma a cada 12 m. */
    private fun DrawScope.drawFloorLines(view: SceneView, h: Float, top: Float, driven: Float) {
        val cx = size.width / 2f
        for (k in 9 downTo 0) {
            val away = k * DASH_PERIOD_M + 2.2f - driven % DASH_PERIOD_M
            val x = view.x + away
            val fade = ((110f - away) / 40f).coerceIn(0f, 1f)
            for (side in SIDES) {
                val inner = if (side > 0f) 4.3f else -3.6f
                val a = view.project(x, inner, h, cx, top)
                if (!a.isSpecified) continue
                val width = (0.035f * view.focal * h / view.depth(x, inner)).coerceAtLeast(1f)
                stroke(a, view.project(x, inner + side * 22f, h, cx, top), width, FLOOR_LINE, 0.16f * fade)
            }
        }
    }

    /** Pés da defensa metálica, a cada 4 m; a chapa contínua já está no render. */
    private fun DrawScope.drawRailPosts(view: SceneView, h: Float, top: Float, driven: Float) {
        val cx = size.width / 2f
        for (k in 24 downTo 0) {
            val away = k * 4f + 0.6f - driven % 4f
            val x = view.x + away
            val fade = ((96f - away) / 20f).coerceIn(0f, 1f)
            for (y in RAIL_SIDES) {
                val foot = view.project(x, y, h, cx, top)
                if (!foot.isSpecified) continue
                val width = (0.11f * view.focal * h / view.depth(x, y)).coerceAtLeast(1f)
                stroke(foot, view.project(x, y, h, cx, top, 0.72f), width, RAIL_POST, 0.9f * fade)
            }
        }
    }

    /** Pinheiros contra o sol, do mais longe ao mais perto; ao longe, somem na névoa. */
    private fun DrawScope.drawPines(pines: List<ImageBitmap>, view: SceneView, h: Float, top: Float, driven: Float) {
        if (pines.isEmpty()) return
        val cx = size.width / 2f
        val gone = driven % PINE_SPAN_M
        val step = PINE_SPAN_M / PINES
        for (j in PINES downTo 0) {
            val n = floor(gone / step).toInt() + j
            val i = n % PINES
            val x = view.x + n * step + 4f * scatter(i, 0.618f) - gone
            val out = 8.5f + 11f * scatter(i, 0.7548f)
            val y = if (i % 2 == 0) out + 0.7f else -out
            val far = view.depth(x, y)
            if (far < 2f) continue
            val foot = view.project(x, y, h, cx, top)
            val tall = (5.5f + 5f * scatter(i, 0.5698f)) * view.focal * h / far
            val wide = tall * 0.57f
            if (foot.x + wide < 0f || foot.x - wide > size.width) continue
            val fade = ((PINE_SPAN_M - 4f - (x - view.x)) / 40f).coerceIn(0f, 1f)
            val color = lerp(PINE_MIST, PINE_NEAR, exp(-far / 110f))
            layer(
                pines[i * 7 % pines.size], foot.x - wide / 2f, foot.y - tall, wide, tall,
                fade, tint = ColorFilter.tint(color),
            )
        }
    }

    /** Quarteirões dos dois lados, com o reflexo no asfalto molhado. */
    private fun DrawScope.drawBuildings(images: SceneryImages, view: SceneView, h: Float, top: Float, driven: Float) {
        if (images.facades.isEmpty()) return
        val cx = size.width / 2f
        val first = floor(driven / BLOCK_M).toInt()
        val part = driven - first * BLOCK_M
        for (j in BLOCKS - 1 downTo 0) {
            val k = (first + j) % BLOCKS
            val away = j * BLOCK_M - 12f - part
            // O último quarteirão surge aos poucos sobre a cidade ao fundo.
            val fade = ((BLOCKS - 1) * BLOCK_M - 12f - away) / 40f
            for (side in SIDES) block(images, view, h, top, cx, k, side, view.x + away, fade.coerceIn(0f, 1f), mirror = false)
        }
        if (!traceRoad(view, h, cx, top)) return
        clipPath(path) {
            for (j in BLOCKS - 1 downTo 0) {
                val away = j * BLOCK_M - 12f - part
                val fade = ((BLOCKS - 1) * BLOCK_M - 12f - away) / 40f
                for (side in SIDES) {
                    block(images, view, h, top, cx, (first + j) % BLOCKS, side, view.x + away, fade.coerceIn(0f, 1f), mirror = true)
                }
            }
        }
    }

    /** O contorno do asfalto; na curva, em pedaços. */
    private fun traceRoad(view: SceneView, h: Float, cx: Float, top: Float): Boolean {
        val nearLeft = view.aheadAt(0.95f, ROAD_LEFT)
        val nearRight = view.aheadAt(0.95f, ROAD_RIGHT)
        if (view.bend == null) {
            return trace(
                view.project(nearLeft, ROAD_LEFT, h, cx, top), view.project(400f, ROAD_LEFT, h, cx, top),
                view.project(400f, ROAD_RIGHT, h, cx, top), view.project(nearRight, ROAD_RIGHT, h, cx, top),
            )
        }
        path.reset()
        for (i in 0..OUTLINE) {
            val o = view.projectNear(outlineX(nearLeft, i), ROAD_LEFT, h, cx, top)
            if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
        }
        for (i in OUTLINE downTo 0) {
            val o = view.projectNear(outlineX(nearRight, i), ROAD_RIGHT, h, cx, top)
            path.lineTo(o.x, o.y)
        }
        path.close()
        return true
    }

    /** Passos curtos perto, longos longe, até 400 m. */
    private fun outlineX(near: Float, i: Int): Float {
        val t = i / OUTLINE.toFloat()
        return near + (400f - near) * t * t * t
    }

    private fun DrawScope.block(
        images: SceneryImages, view: SceneView, h: Float, top: Float, cx: Float,
        k: Int, side: Float, x0: Float, fade: Float, mirror: Boolean,
    ) {
        if (fade <= 0.01f) return
        val left = side > 0f
        val y = if (left) 10.2f else -9.5f
        val x1 = x0 + BLOCK_M - 0.4f
        // À direita, prédios mais baixos: a Lateral olha para lá e a lua aparece.
        val seed = if (left) k else k + BLOCKS
        val height = if (left) 8f + 16f * scatter(seed, 0.618f) else 5f + 6.5f * scatter(seed, 0.618f)
        // Só a parte que cabe na tela e fica à frente da câmera.
        val shown = if (mirror) height else minOf(height, view.visibleHeight(x1, y))
        if (shown <= 0.5f) return
        val a = maxOf(x0, view.aheadAt(0.8f, y, if (mirror) 0f else shown))
        if (a > x1 - 0.2f) return
        val z = if (mirror) -shown else shown
        val topA = view.project(a, y, h, cx, top, z)
        val topB = view.project(x1, y, h, cx, top, z)
        val lowB = view.project(x1, y, h, cx, top)
        val lowA = view.project(a, y, h, cx, top)
        if (!topA.isSpecified || !topB.isSpecified || !lowA.isSpecified || !lowB.isSpecified) return
        val minX = minOf(lowA.x, lowB.x, topA.x, topB.x)
        if (minX > size.width || maxOf(lowA.x, lowB.x, topA.x, topB.x) < 0f) return

        if (!mirror && a == x0) {
            // Empena escura do prédio, virada para a câmera.
            val back = y + side * 11f
            shape(topA, view.project(a, back, h, cx, top, shown), view.project(a, back, h, cx, top), lowA, SIDE_WALL, fade)
        }

        val which = (k * 3 + if (left) 0 else 5) % BLOCKS
        val image = if (mirror) images.mirrored[which] else images.facades[which]
        val w = image.width.toFloat()
        val tall = image.height.toFloat()
        val cut = (a - x0) / (x1 - x0) * w
        val uA = if (left) cut else w - cut
        val uB = if (left) w else 0f
        val v = tall * (1f - shown / height)
        put(from, uA, v, uB, v, uB, tall, uA, tall)
        put(to, topA.x, topA.y, topB.x, topB.y, lowB.x, lowB.y, lowA.x, lowA.y)
        quad.reset()
        if (!quad.setPolyToPoly(from, 0, to, 0, 4)) return
        source.set(floor(minOf(uA, uB)).toInt(), floor(v).toInt(), ceil(maxOf(uA, uB)).toInt(), image.height)
        target.set(source)
        val paint = if (mirror) added else solid
        paint.alpha = (255f * fade * if (mirror) 0.55f else 1f).toInt()
        drawIntoCanvas {
            val canvas = it.nativeCanvas
            canvas.save()
            canvas.concat(quad)
            canvas.drawBitmap(image, source, target, paint)
            canvas.restore()
        }
    }

    private fun put(out: FloatArray, a: Float, b: Float, c: Float, d: Float, e: Float, f: Float, g: Float, i: Float) {
        out[0] = a; out[1] = b; out[2] = c; out[3] = d
        out[4] = e; out[5] = f; out[6] = g; out[7] = i
    }

    /** Postes dos dois lados da Cidade neon, um a cada 24 m. */
    private fun DrawScope.drawNeonLamps(view: SceneView, h: Float, top: Float, driven: Float) {
        val cx = size.width / 2f
        val spacing = landscape.lampEvery * DASH_PERIOD_M
        for (k in 4 downTo 0) {
            val x = LAMP_START_M - driven % spacing + spacing * k
            val fade = ((LAMP_START_M + 4 * spacing - x) / 20f).coerceIn(0f, 1f)
            for (side in SIDES) {
                val y = if (side > 0f) 5.6f else -4.9f
                val tip = y - side * 2.4f
                pole(view, h, top, x, y, 7f, tip, 7.3f, NEON_POLE, 0.95f * fade)
                val lamp = view.project(x, tip, h, cx, top, 7.3f)
                val glow = if (side > 0f) BLUE_GLOW else PINK_GLOW
                if (lamp.isSpecified) {
                    val scale = view.focal * h / view.depth(x, tip, 7.3f)
                    stroke(lamp, view.project(x, y - side * 3.3f, h, cx, top, 7.3f), (0.16f * scale).coerceAtLeast(1.5f), Color.White, 0.95f * fade)
                    val r = (1.5f * scale).coerceAtLeast(8f)
                    glow(glow, lamp, r, r * 0.8f, 0.55f * fade)
                }
                val pool = view.project(x, y - side * 3.6f, h, cx, top)
                if (pool.isSpecified) {
                    val r = 2.6f * view.focal * h / view.depth(x, y - side * 3.6f)
                    glow(glow, pool, r, r * 0.34f, 0.20f * fade)
                }
            }
        }
    }

    /** Os riscos de vento da via original do LiteDash, saindo do ponto de fuga desta câmera. */
    private fun DrawScope.drawWind(view: SceneView, h: Float, top: Float, effect: Float, rush: Float) {
        val vanish = view.vanish(h, size.width / 2f, top)
        val color = when (landscape) {
            RoadLandscape.SIERRA -> Color(0xFFFFE6CC)
            RoadLandscape.NEON -> Color(0xFFE0CCFF)
            else -> Color(0xFFADB3B8)
        }
        val reach = size.width * 0.75f
        for (i in 0 until STREAKS) {
            val side = if (i % 2 == 0) -1f else 1f
            val angle = Math.toRadians((-22f + scatter(i, 0.618f) * 40f).toDouble())
            val t = (rush + i * 0.37f) % 1f
            val start = reach * t * t
            val length = reach * (0.05f + 0.22f * t) * effect
            val dx = side * cos(angle).toFloat()
            val dy = sin(angle).toFloat()
            stroke(
                Offset(vanish.x + dx * start, vanish.y + dy * start),
                Offset(vanish.x + dx * (start + length), vanish.y + dy * (start + length)),
                (1f + 2.5f * t) * density, color, 0.45f * effect * t, StrokeCap.Round,
            )
        }
    }
}

/** Quanto do farol chega a [x] metros à frente; ao lado do carro, some em 2,5 m, sem corte. */
private fun beamAt(x: Float, head: Float) =
    if (x > 4.2f) head * exp(-(x - 4.2f) / 38f) else head * (1f - (4.2f - x) / 2.5f).coerceAtLeast(0f)

/** Espalha valores de 0 a 1 que parecem ao acaso, mas são sempre os mesmos. */
private fun scatter(i: Int, step: Float) = (i * step) % 1f

private fun DrawScope.stroke(a: Offset, b: Offset, width: Float, color: Color, alpha: Float, cap: StrokeCap = StrokeCap.Butt) {
    if (a.isSpecified && b.isSpecified && alpha > 0.004f) {
        drawLine(color.copy(alpha = alpha.coerceAtMost(1f)), a, b, width, cap)
    }
}

/** Mancha de luz somada à cena; o degradê é um só, esticado para cada tamanho. */
private fun DrawScope.glow(brush: Brush, center: Offset, rx: Float, ry: Float, alpha: Float) {
    if (alpha <= 0.004f) return
    withTransform({
        translate(center.x, center.y)
        scale(rx, ry, Offset.Zero)
    }) {
        drawCircle(brush, 1f, Offset.Zero, alpha = alpha.coerceAtMost(1f), blendMode = BlendMode.Plus)
    }
}

private fun lightGlow(color: Color) = Brush.radialGradient(
    0f to color,
    0.25f to color.copy(alpha = 0.50f),
    0.5f to color.copy(alpha = 0.19f),
    0.75f to color.copy(alpha = 0.04f),
    1f to color.copy(alpha = 0f),
    center = Offset.Zero,
    radius = 1f,
)

private val SIDES = floatArrayOf(1f, -1f)
private val EDGE_LINES = floatArrayOf(3.78f, -3.08f)
private val POST_SIDES = floatArrayOf(4.75f, -4.05f)
private val RAIL_SIDES = floatArrayOf(5.27f, -4.57f)
private val GRASS_LIGHT = Color(0xFF787838)
private val GRASS_DARK = Color(0xFF080805)
private val DUSK_GRASS = Color(0xFFB88C4D)
private val DUSK_DARK = Color(0xFF241A0D)
private val POLE = Color(0xFF2E3033)
private val POST = Color(0xFFEBEBE6)
private val REFLECTOR = Color(0xFFFF590D)
private val FLOOR_LINE = Color(0xFF80878C)
private val RAIL_POST = Color(0xFF30292B)
private val PINE_NEAR = Color(0xFF161313)
private val PINE_MIST = Color(0xFF85595C)
/** A mesma cor da linha do minimapa (Ajustes → Fiesta). */
private val ROUTE: Color get() = FiestaCarLook.neonColor.color
private val NEON_BLUE = Color(0xFF40BFFF)
private val NEON_POLE = Color(0xFF1F1729)
private val SIDE_WALL = Color(0xFF180E21)
private val LAMP_GLOW = lightGlow(Color(0xFFFFD699))
private val BLUE_GLOW = lightGlow(Color(0xFF9EDBFF))
private val PINK_GLOW = lightGlow(Color(0xFFEB9EFF))
