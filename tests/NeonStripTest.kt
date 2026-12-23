// kotlinc fiesta/map/NeonStrip.kt tests/NeonStripTest.kt -include-runtime -d n.jar && java -jar n.jar
package com.irvingguerra.litedash.feature.map

import kotlin.math.abs
import kotlin.math.hypot

private var ok = 0
private fun check(name: String, value: Boolean) {
    if (!value) error("FALHOU: $name")
    ok++
}

private fun segments(vararg p: Pair<Float, Float>): FloatArray =
    p.toList().zipWithNext().flatMap { (a, b) -> listOf(a.first, a.second, b.first, b.second) }.toFloatArray()

private const val X = 200f
private const val Y = 280f

fun main() {
    val out = FloatArray(NeonStrip.MAX * 4)
    // Mapa plano: a fita tem a largura pedida e segue a rota.
    val flat = NeonStrip().apply { camera(X, Y, 0f, 1f) }
    val straight = segments(X to Y, X to 80f)
    check("consome tudo", flat.load(straight, straight.size, 0, 5f) == straight.size)
    check("tamanho", abs(flat.length - 200f) < 6f)
    val n = flat.outline(0f, flat.length, 10f, out)
    check("tem contorno", n == flat.count * 4)
    check("começo redondo", abs(out[0] - out[n - 2]) < 0.1f)
    check("fim redondo", abs(out[n / 2 - 2] - out[n / 2]) < 0.1f)
    for (k in 2 until n / 4 - 2) {
        val a = k * 2
        val b = n - 2 - k * 2
        check("largura $k", abs(hypot(out[a] - out[b], out[a + 1] - out[b + 1]) - 20f) < 0.1f)
        check("centro $k", abs((out[a] + out[b]) / 2 - X) < 0.1f)
    }
    check("sem trecho não desenha", flat.outline(900f, 950f, 10f, out) == 0)

    // O pulso afina nas duas pontas e é mais gordo perto da cabeça.
    val p = flat.outline(50f, 150f, 10f, out, comet = true)
    fun wide(k: Int) = abs(out[k * 2] - out[p - 2 - k * 2])
    check("pontas finas", wide(0) < 0.5f && wide(p / 4 - 1) < 0.5f)
    check("cabeça na frente", (0 until p / 4).maxByOrNull { wide(it) }!! > p / 8)

    // Inclinado como o mapa da guia: longe fica mais fino, e a reta continua reta.
    val tilted = NeonStrip().apply { camera(X, Y, 0.669f / 576f, 0.743f) }
    tilted.load(straight, straight.size, 0, 5f)
    val m = tilted.outline(0f, tilted.length, 10f, out)
    var last = Float.MAX_VALUE
    for (k in 3 until m / 4) {
        val wide = abs(out[k * 2] - out[m - 2 - k * 2])
        check("afina $k", wide <= last + 1e-3f)
        last = wide
    }
    check("longe é bem mais fino", last < 17f && abs(out[(m / 4 - 4) * 2] - out[m - 2 - (m / 4 - 4) * 2]) > 10f)
    check("começa no carro", abs(out[1] - Y) < 0.5f)
    check("chega onde a rota chega", abs(out[m / 2 - 1] - 80f) < 6f)

    // Curva: a virada aparece só perto dela e as quinas ficam macias.
    val corner = segments(X to Y, X to 180f, 360f to 180f)
    flat.load(corner, corner.size, 0, 5f)
    check("reta não vira", flat.turn(40f, 20f) < 0.05f)
    check("na curva vira", flat.turn(100f, 20f) > 0.9f)
    check("depois não vira", flat.turn(200f, 20f) < 0.05f)
    val c = flat.outline(0f, flat.length, 8f, out)
    for (i in 0 until c step 2) check("dentro $i", out[i] in 180f..372f && out[i + 1] in 160f..290f)

    // Setas apontam para onde a rota vai.
    val tip = FloatArray(6)
    check("seta na reta", flat.arrow(50f, 10f, tip) == 1f)
    check("bico para cima", tip[3] < tip[1] && tip[3] < tip[5] && abs(tip[2] - X) < 0.5f)
    check("simétrica", abs((tip[0] + tip[4]) / 2 - tip[2]) < 0.5f && abs(tip[1] - tip[5]) < 0.5f)
    flat.arrow(200f, 10f, tip)
    check("bico para a direita", tip[2] > tip[0] && tip[2] > tip[4])
    check("fora da rota", flat.arrow(5000f, 10f, tip) == 0f)

    // Rota em dois pedaços (sai e volta à vista): um de cada vez.
    val two = segments(X to Y, X to 200f) + segments(300f to 200f, 300f to 100f)
    val next = flat.load(two, two.size, 0, 5f)
    check("para no buraco", next == 4)
    check("segundo pedaço", flat.load(two, two.size, next, 5f) == two.size && flat.count > 10)

    // Rota enorme e trechos no céu não estouram.
    val long = FloatArray(4000) { i -> if (i % 2 == 0) X + (i / 4 % 7) * 30f else Y - (i / 4 % 9) * 25f }
    var at = 0
    var turns = 0
    while (at + 3 < long.size) { at = tilted.load(long, long.size, at, 0.5f); turns++; check("limite", tilted.count <= NeonStrip.MAX) }
    check("termina", turns <= 1000)
    val sky = segments(X to Y, X to -900f)
    tilted.load(sky, sky.size, 0, 5f)
    check("céu", tilted.count == 0)
    println("NeonStripTest: $ok ok")
}
