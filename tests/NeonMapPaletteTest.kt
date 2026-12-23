// kotlinc <LiteDash com o apply-fiesta>/feature/map/src/main/java/com/irvingguerra/litedash/feature/map/{MapPalette,Mvt,NeonMapPalette}.kt tests/NeonMapPaletteTest.kt -include-runtime -d p.jar && java -jar p.jar
package com.irvingguerra.litedash.feature.map

private var ok = 0
private fun check(name: String, value: Boolean) {
    if (!value) error("FALHOU: $name")
    ok++
}

private fun contrast(a: Int, b: Int): Double {
    val x = luminance(a) + 0.05
    val y = luminance(b) + 0.05
    return maxOf(x, y) / minOf(x, y)
}

fun main() {
    val colors = listOf(0xFF22E06C, 0xFF299EFF, 0xFFFF851A, 0xFFFF389E, 0xFFFFFFFF).map { it.toInt() }
    for (c in colors) {
        val p = MapPalette.neon(c)
        val name = Integer.toHexString(c)
        check("$name do maior ao menor", p.roads.toList().zipWithNext().all { (a, b) -> luminance(a) > luminance(b) })
        check("$name rua pequena se vê", contrast(p.roads[3], p.land) > 1.45)
        check("$name avenida bem visível", contrast(p.roads[1], p.land) > 3.3)
        check("$name a rota manda", contrast(c, p.roads[1]) > 1.7)
        check("$name nome legível", contrast(p.label, p.halo) > 7.0 && contrast(p.label, p.roads[1]) > 3.0)
        check("$name brilho cresce para dentro", p.glow!!.toList().zipWithNext().all { (a, b) -> luminance(a) < luminance(b) })
        check("$name brilho não passa da rua", luminance(p.glow!!.last()) < luminance(p.roads[2]))
        check("$name água e parque aparecem", contrast(p.water, p.land) > 1.3 && contrast(p.park, p.land) > 1.3)
        check("$name opaco", (p.roads.toList() + p.casings.toList() + p.glow!!.toList() + p.land).all { it ushr 24 == 0xFF })
    }
    check("tons diferentes", colors.map { MapPalette.neon(it).roads.toList() }.toSet().size == colors.size)
    check("os outros mapas sem brilho", MapPalette.NIGHT.glow == null && MapPalette.NEON_FIESTA.glow == null)
    val g = MapPalette.neon(0)
    check("transparente sem chão", g.glass && g.land == 0 && g.water == 0 && g.park == 0 && g.glow == null)
    check("ruas opacas, da maior à menor", g.roads.all { it ushr 24 == 0xFF } && g.roads.toList().zipWithNext().all { (a, b) -> luminance(a) > luminance(b) })
    check("contorno translúcido", g.casings.all { it ushr 24 in 1..0xFE })
    check("linhas finas em ordem", NeonMapPalette.GLASS_WIDTH.toList().zipWithNext().all { (a, b) -> a > b } && NeonMapPalette.GLASS_WIDTH.size == 5)
    check("nenhuma cor vira transparente", colors.none { MapPalette.neon(it).glass })
    val line = Shape(floatArrayOf(0f, 0f, 1f, 1f), intArrayOf(0))
    val names = listOf(RoadName("a", RoadTier.MINOR, line), RoadName("b", RoadTier.PRIMARY, line))
    check("só principais", NeonMapPalette.mainNames(names).map { it.name } == listOf("b"))
    check("bairro sem avenida mantém nomes", NeonMapPalette.mainNames(names.take(1)).size == 1)
    println("NeonMapPaletteTest: $ok ok")
}
