package com.irvingguerra.litedash.feature.map

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import kotlin.math.hypot

/** FiestaStreet-OS: um favorito no mapa, em bolinha, com o nome ao lado se houver. */
data class MapDot(val lat: Double, val lon: Double, val color: Int, val name: String)

/** Onde cada bolinha cai na tela; guarda para saber em qual se tocou. */
internal class DotLayer {
    private var at = FloatArray(0)
    private val point = FloatArray(3)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }

    fun draw(canvas: Canvas, dots: List<MapDot>, zoom: Int, unit: Float, width: Float, height: Float, screen: ScreenPoint) {
        if (at.size != dots.size * 2) at = FloatArray(dots.size * 2)
        for ((i, dot) in dots.withIndex()) {
            at[i * 2] = Float.NaN
            if (!screen.toScreen(tileX(dot.lon, zoom), tileY(dot.lat, zoom), point)) continue
            val x = point[0]
            val y = point[1]
            val r = (if (dot.name.isEmpty()) 5f else 9f) * unit
            if (x < -r || y < -r || x > width + r || y > height + r) continue
            at[i * 2] = x
            at[i * 2 + 1] = y
            // Halo, aro branco e miolo: aparece sobre rua clara e escura.
            paint.color = dot.color and 0xFFFFFF or (0x40 shl 24)
            canvas.drawCircle(x, y, r * 1.7f, paint)
            paint.color = 0xFFFFFFFF.toInt()
            canvas.drawCircle(x, y, r, paint)
            paint.color = dot.color
            canvas.drawCircle(x, y, r * 0.74f, paint)
            if (dot.name.isEmpty()) continue
            text.textSize = 13f * unit
            text.style = Paint.Style.STROKE
            text.strokeWidth = 3.5f * unit
            text.color = 0xE605070A.toInt()
            canvas.drawText(dot.name, x + r * 1.5f, y + 4.5f * unit, text)
            text.style = Paint.Style.FILL
            text.color = 0xFFFFFFFF.toInt()
            canvas.drawText(dot.name, x + r * 1.5f, y + 4.5f * unit, text)
        }
    }

    /** A bolinha mais perto do toque, até [reach] px; -1 = nenhuma. */
    fun nearest(x: Float, y: Float, reach: Float): Int {
        var best = -1
        var distance = reach
        for (i in 0 until at.size / 2) {
            if (at[i * 2].isNaN()) continue
            val d = hypot(at[i * 2] - x, at[i * 2 + 1] - y)
            if (d <= distance) {
                best = i
                distance = d
            }
        }
        return best
    }
}
