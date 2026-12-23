// kotlinc <LiteDash com o apply-fiesta>/feature/dashboard/src/main/java/com/irvingguerra/litedash/feature/dashboard/{Model,CardOverlap,TileRules,RoadLayout}.kt <Immutable de mentira> tests/TileRulesTest.kt -include-runtime -d t.jar && java -jar t.jar
package com.irvingguerra.litedash.feature.dashboard

private var ok = 0
private fun check(name: String, value: Boolean) {
    if (!value) error("FALHOU: $name")
    ok++
}

fun main() {
    val r = TileRules
    val fades = mapOf("clock-abc" to 40, "road-map" to 100)
    check("guarda e lê", r.decodeFades(r.encodeFades(fades)) == fades)
    check("vazio", r.decodeFades(null).isEmpty() && r.decodeFades("").isEmpty())
    check("estragado não derruba", r.decodeFades("x,:3,a:b,c:900,d:-5") == mapOf("c" to 100, "d" to 0))
    check("fundo some, desenho não", r.cardAlpha(100) == 0f && r.cardAlpha(0) == 1f && r.wholeAlpha(100) > 0.1f && r.wholeAlpha(0) == 1f)

    val grid = Grid(20, 11)
    val a = Tile("a", TileTypes.MUSIC, 0, 0, 6, 4)
    val b = Tile("b", TileTypes.CLOCK, 2, 1, 6, 4)
    val c = Tile("c", TileTypes.TRIP, 4, 2, 6, 4)
    val all = listOf(a, b, c)
    check("trazer para frente", r.toFront(all, "a") == listOf(b, c, a))
    check("enviar para trás", r.toBack(all, "c") == listOf(c, a, b))
    check("já na frente fica igual", r.toFront(all, "c") == all && r.toBack(all, "a") == all)
    check("id que não existe", r.toFront(all, "z") == all && r.toBack(all, "z") == all)

    val min = SizeLimits(2, 1)
    check("diminui até o mínimo", r.resized(a, -9, -9, min, grid).let { it.width == 2 && it.height == 1 && it.col == 0 })
    check("cresce na borda para o outro lado", r.resized(a.copy(col = 14, row = 7), 1, 1, min, grid).let { it.col == 13 && it.width == 7 && it.row == 6 && it.height == 5 })
    check("não passa da tela", r.resized(a, 99, 99, min, grid).let { it.width == 20 && it.height == 11 && it.col == 0 && it.row == 0 })
    for (col in 0..18) for (row in 0..10) for (d in listOf(-3, -1, 1, 3)) {
        val t = r.resized(Tile("t", "x", col, row, 2, 1), d, d, min, grid)
        check("sempre dentro", t.col >= 0 && t.row >= 0 && t.col + t.width <= 20 && t.row + t.height <= 11)
    }
    check("barra do lado oposto", !r.barAtTop(a, grid) && r.barAtTop(a.copy(row = 7), grid))

    for (g in listOf(Grid(20, 11), Grid(18, 10), Grid(10, 6), Grid(12, 20), Grid(8, 6))) {
        val road = RoadLayout.first(g)
        check("Estrada cabe em ${g.key}", road.all { it.col >= 0 && it.row >= 0 && it.col + it.width <= g.columns && it.row + it.height <= g.rows })
        check("Estrada sem sobrepor em ${g.key}", road.all { t -> road.none { it.id != t.id && it.overlaps(t) } })
        check("Estrada com velocidade em ${g.key}", road.any { it.type == TileTypes.FIESTA_DATA_SPEED })
    }
    val wide = RoadLayout.first(grid).map { it.type }
    for (t in listOf(
        TileTypes.FIESTA_DATA_DISTANCE, TileTypes.FIESTA_DATA_TIME, TileTypes.FIESTA_DATA_AVERAGE, TileTypes.FIESTA_DATA_COOLANT,
        TileTypes.FIESTA_NEON_MAP, TileTypes.MUSIC,
    )) check("Estrada traz $t", t in wide)
    println("TileRulesTest: $ok ok")
}
