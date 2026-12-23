// kotlinc <LiteDash com o apply-fiesta>/feature/dashboard/src/main/java/com/irvingguerra/litedash/feature/dashboard/{Model,CardOverlap}.kt <Immutable de mentira> tests/CardOverlapTest.kt -include-runtime -d c.jar && java -jar c.jar
package com.irvingguerra.litedash.feature.dashboard

private var ok = 0
private fun check(name: String, value: Boolean) {
    if (!value) error("FALHOU: $name")
    ok++
}

fun main() {
    val grid = Grid(20, 10)
    val a = Tile("a", TileTypes.MUSIC, 0, 0, 6, 4)
    val b = Tile("b", TileTypes.CLOCK, 8, 0, 6, 4)
    val car = Tile("car", TileTypes.CAR, 0, 5, 6, 4)
    val all = listOf(a, b, car)

    val on = CardOverlap.place(all, b.copy(col = 3), grid, resizing = false)!!
    check("ninguém sai do lugar", on.first { it.id == "a" } == a && on.first { it.id == "car" } == car)
    check("o solto fica na frente", on.last().id == "b" && on.last().col == 3)
    check("o empurrar original mexe no outro", all.arrange(b.copy(col = 3), grid)!!.first { it.id == "a" } != a)
    check("fora da tela não", CardOverlap.place(all, b.copy(col = 16), grid, false) == null)
    check("soltar no mesmo lugar não muda nada", CardOverlap.place(all, b, grid, false) == all)
    val big = CardOverlap.place(all, a.copy(width = 10), grid, resizing = true)!!
    check("tamanho não muda a camada", big.map { it.id } == listOf("a", "b", "car"))

    check("sem encostar, o carro atrás", CardOverlap.drawOrder(all).map { it.id } == listOf("car", "a", "b"))
    val over = CardOverlap.place(all, car.copy(row = 2), grid, false)!!
    check("carro em cima fica em cima", CardOverlap.drawOrder(over).last().id == "car")

    check("na frente", CardOverlap.inFront(on, "b") && !CardOverlap.inFront(on, "a"))
    val back = CardOverlap.flip(on, "b")
    check("vai para trás", CardOverlap.inFront(back, "a") && !CardOverlap.inFront(back, "b"))
    check("e volta", CardOverlap.inFront(CardOverlap.flip(back, "b"), "b"))
    check("tocar de novo passa para o de trás", CardOverlap.below(on, "b") == "a" && CardOverlap.below(on, "a") == null)
    check("não perde cartão", back.map { it.id }.toSet() == setOf("a", "b", "car"))

    val limits = { _: String -> SizeLimits(2, 2) }
    check("reabrir mantém sobreposto", on.adaptTo(grid, limits) == on)
    check("reabrir tela limpa igual", all.adaptTo(grid, limits) == all)
    val smaller = on.adaptTo(Grid(18, 10), limits)
    check("tela menor mantém todos", smaller.size == 3 && smaller.first { it.id == "b" }.col == 3)
    val damaged = listOf(a, b.copy(col = 14)).adaptTo(Grid(12, 10), limits)
    check("quem não encostava não passa a cobrir", damaged.size == 2 && !damaged[0].overlaps(damaged[1]))
    val covered = listOf(a, a.copy(id = "c", type = TileTypes.CLOCK))
    check("um exatamente sobre o outro", covered.adaptTo(grid, limits) == covered)
    check("no meio", CardOverlap.center(6, 4, grid) == (7 to 3) && CardOverlap.center(30, 12, grid) == (0 to 0))
    println("CardOverlapTest: $ok ok")
}
