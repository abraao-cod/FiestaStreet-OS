// kotlinc <LiteDash com o apply-fiesta>/feature/map/.../{MapDots,...tileX,tileY,ScreenPoint}.kt <android.graphics de mentira> tests/MapDotsTest.kt -include-runtime -d d.jar && java -jar d.jar
package com.irvingguerra.litedash.feature.map

import android.graphics.Canvas

private var ok = 0
private fun check(name: String, value: Boolean) {
    if (!value) error("FALHOU: $name")
    ok++
}

fun main() {
    val home = MapDot(-16.68, -49.25, 0xFFFFC22E.toInt(), "Casa")
    val work = MapDot(-16.70, -49.27, 0xFF35C8FF.toInt(), "Trabalho")
    val far = MapDot(-23.55, -46.63, 0xFF9B7BFF.toInt(), "Longe")
    val zoom = 14
    // Uma tela de 1000 × 500 com a casa no meio, 256 px por tesela.
    val screen = object : ScreenPoint {
        override fun toScreen(x: Double, y: Double, out: FloatArray): Boolean {
            out[0] = 500f + ((x - tileX(home.lon, zoom)) * 256).toFloat()
            out[1] = 250f + ((y - tileY(home.lat, zoom)) * 256).toFloat()
            out[2] = 1f
            return true
        }
    }
    val layer = DotLayer()
    check("antes de desenhar, nada", layer.nearest(500f, 250f, 40f) == -1)
    layer.draw(Canvas(), listOf(home, work, far), zoom, 1f, 1000f, 500f, screen)
    check("toque em cima", layer.nearest(500f, 250f, 40f) == 0)
    check("toque ao lado", layer.nearest(520f, 262f, 40f) == 0)
    check("toque no vazio", layer.nearest(900f, 40f, 40f) == -1)
    val x = 500f + ((tileX(work.lon, zoom) - tileX(home.lon, zoom)) * 256).toFloat()
    val y = 250f + ((tileY(work.lat, zoom) - tileY(home.lat, zoom)) * 256).toFloat()
    check("a segunda", layer.nearest(x, y, 40f) == 1)
    check("fora da tela não se toca", (0..1000 step 50).none { px -> (0..500 step 50).any { py -> layer.nearest(px.toFloat(), py.toFloat(), 40f) == 2 } })
    layer.draw(Canvas(), emptyList(), zoom, 1f, 1000f, 500f, screen)
    check("sem favoritos", layer.nearest(500f, 250f, 40f) == -1)
    println("MapDotsTest: $ok ok")
}
