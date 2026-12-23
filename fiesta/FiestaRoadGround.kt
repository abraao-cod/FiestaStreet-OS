package com.fiestastreetos.fiesta

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.irvingguerra.litedash.Driving
import com.irvingguerra.litedash.feature.map.ManeuverType
import com.irvingguerra.litedash.feature.map.Route
import kotlin.math.abs
import kotlin.math.roundToInt

/** Só o chão de uma imagem da cena, do horizonte para baixo: é o que se dobra na curva. */
internal class GroundImage(image: ImageBitmap, view: SceneView) {
    val bitmap: Bitmap = image.asAndroidBitmap().let {
        val y = (view.horizon * it.height).roundToInt().coerceIn(0, it.height - 1)
        Bitmap.createBitmap(it, 0, y, it.width, it.height - y)
    }
}

/**
 * Dobra o chão do render pela [RoadBend]: cada vértice da malha sabe que
 * ponto do chão mostra, e vai para onde esse ponto fica com a curva. A
 * mesma conta leva faixas, postes e prédios ([SceneView.project]), então
 * tudo dobra junto. Com a pista reta nada disto é usado.
 */
internal class GroundMesh(private val view: SceneView) {
    /** Por vértice, metros à frente e à esquerda; fora da imagem, para o lado que a curva descobre. */
    private val plain = ground(0)
    private val toLeft by lazy { ground(1) }
    private val toRight by lazy { ground(-1) }
    private val verts = FloatArray((ROWS + 1) * (COLS + 1) * 2)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val adding = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }

    private fun ground(mirror: Int): FloatArray {
        val out = FloatArray((ROWS + 1) * (COLS + 1) * 2)
        val p = FloatArray(2)
        for (j in 0..ROWS) for (i in 0..COLS) {
            val inside = (0.5f - i / COLS.toFloat()) * ASPECT
            // Refletida na borda da imagem, a margem continua sem emenda.
            val across = if (mirror == 0) inside else mirror * ASPECT - inside
            val down = view.horizon + (1f - view.horizon) * maxOf(j.toFloat(), 0.15f) / ROWS
            view.groundAt(across, 0.5f - down, p)
            val k = (j * (COLS + 1) + i) * 2
            out[k] = p[0]
            out[k + 1] = p[1]
        }
        return out
    }

    fun DrawScope.drawGround(image: GroundImage, h: Float, top: Float, alpha: Float = 1f, add: Boolean = false, sides: Boolean = false) {
        if (alpha <= 0.004f) return
        val p = if (add) adding else paint
        p.alpha = (alpha.coerceAtMost(1f) * 255f).roundToInt()
        val towards = view.bend?.towards ?: 0f
        if (sides && abs(towards) > 0.02f) place(image, if (towards > 0f) toLeft else toRight, h, top, p)
        place(image, plain, h, top, p)
    }

    private fun DrawScope.place(image: GroundImage, ground: FloatArray, h: Float, top: Float, p: Paint) {
        val cx = size.width / 2f
        for (k in 0 until verts.size / 2) {
            val o = view.projectNear(ground[k * 2], ground[k * 2 + 1], h, cx, top)
            verts[k * 2] = o.x
            verts[k * 2 + 1] = o.y
        }
        drawIntoCanvas { it.nativeCanvas.drawBitmapMesh(image.bitmap, COLS, ROWS, verts, 0, null, 0, p) }
    }

    private companion object {
        const val ROWS = 96
        const val COLS = 24
    }
}

/** A curva da vez, lida da guia do LiteDash no momento de desenhar. */
internal class RouteBend {
    val bend = RoadBend()
    private var route: Route? = null
    private var turns: List<RoadTurn> = emptyList()
    private var last = 0L

    fun advance(kmh: Float): RoadBend {
        val now = System.nanoTime()
        val seconds = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.25f)
        last = now
        val session = Driving.session
        val state = session?.state
        // Fora da rota ou já no destino não há manobra que valha.
        val on = session?.route?.takeIf { state != null && !state.offRoute && !state.arrived }
        if (on != null && on !== route) {
            route = on
            turns = on.maneuvers.filter { it.type != ManeuverType.DEPART && it.type != ManeuverType.ARRIVE }.map { RoadTurn(it.atM, it.angle) }
        }
        bend.advance(on, turns, state?.doneM ?: 0.0, kmh, seconds)
        return bend
    }
}

@Composable
internal fun rememberGroundMesh(view: SceneView): GroundMesh = remember(view) { GroundMesh(view) }
