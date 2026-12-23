// Testes da curva da pista pela rota. Rodar:
// kotlinc fiesta/RoadBend.kt tests/RoadBendTest.kt -include-runtime -d b.jar && java -jar b.jar
import com.fiestastreetos.fiesta.RoadBend
import com.fiestastreetos.fiesta.RoadTurn
import kotlin.math.abs

private var n = 0
private fun check(name: String, ok: Boolean) {
    n++
    if (!ok) { println("FALHOU: $name"); kotlin.system.exitProcess(1) }
}

/** Parado a [away] metros de uma manobra de [angle] graus. */
private fun stoppedAt(away: Double, angle: Float): RoadBend {
    val b = RoadBend()
    val route = Any()
    val turns = listOf(RoadTurn(500.0, angle))
    repeat(3) { b.advance(route, turns, 500.0 - away, 0f, 0.016f) }
    return b
}

fun main() {
    // Sem rota: idêntico a hoje.
    val none = RoadBend()
    none.advance(null, emptyList(), 0.0, 60f, 0.016f)
    check("sem rota, reta", none.straight && none.across(80f, 1.5f) == 1.5f)

    check("longe, reta", stoppedAt(200.0, 90f).straight)
    check("na janela, começa", !stoppedAt(120.0, 90f).straight)
    check("à direita vai para a direita", stoppedAt(40.0, 90f).across(100f, 0f) < -20f)
    check("à esquerda vai para a esquerda", stoppedAt(40.0, -90f).across(100f, 0f) > 20f)
    check("ângulo real a 60 m", abs(stoppedAt(60.0, 35f).heading(100f) - 35f) < 0.1f)
    check("teto", stoppedAt(30.0, 170f).heading(100f) == RoadBend.MAX_DEG)
    check("atrás do carro não mexe", stoppedAt(10.0, 90f).across(-3f, 2f) == 2f)

    // Quanto mais perto, mais vira: até entrar na curva.
    var before = 0f
    for (d in listOf(145.0, 130.0, 110.0, 90.0, 70.0, 60.0)) {
        val now = stoppedAt(d, 45f).heading(200f)
        check("mais perto vira mais ($d m)", now > before)
        before = now
    }

    // Aproximar, passar e seguir, com GPS a 1 Hz: termina reta e sem salto. Salto
    // de verdade não diminui com quadros menores; movimento contínuo, sim.
    fun drive(fps: Int): Triple<Float, Float, RoadBend> {
        val b = RoadBend()
        val route = Any()
        val turns = listOf(RoadTurn(300.0, 90f), RoadTurn(420.0, -60f))
        var real = 0.0
        var seen = 0.0
        var last = 0f
        var most = 0f
        var peak = 0f
        for (f in 0 until 60 * fps) {
            real += 40 / 3.6 / fps
            if (f % fps == 0) seen = real
            b.advance(route, turns, seen, 40f, 1f / fps)
            val y = b.across(40f, 0f)
            if (f > 0) most = maxOf(most, abs(y - last))
            peak = maxOf(peak, abs(y))
            last = y
        }
        return Triple(most, peak, b)
    }
    val (coarse, peak, end) = drive(60)
    val (fine, _, _) = drive(240)
    check("curvou de verdade ($peak m)", peak > 15f)
    check("sem salto ($coarse e $fine m por quadro)", fine < coarse * 0.35f)
    check("depois, reta", end.straight)

    // Rota trocada no meio da curva: some e volta, sem salto.
    val c = RoadBend()
    val one = Any()
    val two = Any()
    repeat(120) { c.advance(one, listOf(RoadTurn(50.0, 45f)), 10.0 + it * 0.09, 20f, 1f / 60) }
    var last = c.across(60f, 0f)
    var most = 0f
    repeat(240) {
        c.advance(two, listOf(RoadTurn(60.0, -45f)), 5.0 + it * 0.09, 20f, 1f / 60)
        val y = c.across(60f, 0f)
        most = maxOf(most, abs(y - last))
        last = y
    }
    check("troca de rota sem salto ($most m)", most < 1.6f)
    check("troca de rota chega na nova", c.across(60f, 0f) > 5f)

    // Terminou a rota: volta a reta.
    repeat(120) { c.advance(null, emptyList(), 0.0, 20f, 1f / 60) }
    check("sem rota outra vez, reta", c.straight)

    // Linha da rota: aparece com rota, some sem ela; as setas acendem chegando perto.
    check("sem rota, sem linha", none.presence == 0f && c.presence == 0f)
    check("com rota, linha inteira", stoppedAt(400.0, 90f).presence == 1f)
    check("longe, setas calmas", stoppedAt(200.0, 90f).closeness() == 0f)
    check("perto, setas fortes", stoppedAt(50.0, 90f).closeness() == 1f)

    // Nunca dobra sobre si mesma: a borda esquerda fica sempre à esquerda da direita.
    for (angle in listOf(-170f, -90f, -30f, 30f, 90f, 170f)) for (d in 0..140 step 10) {
        val s = stoppedAt(d.toDouble(), angle)
        for (x in 0..400 step 5) check("larga $angle $d $x", s.across(x.toFloat(), 4f) - s.across(x.toFloat(), -3.3f) >= 7.29f)
    }
    println("$n testes da curva ok")
}
