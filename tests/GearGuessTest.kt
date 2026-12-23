import com.fiestastreetos.fiesta.*
import kotlin.math.abs

// Marcha provável do Painel Street. Rodar:
//   kotlinc fiesta/GearGuess.kt tests/GearGuessTest.kt -include-runtime -d t.jar && java -jar t.jar
private var n = 0
private fun check(name: String, ok: Boolean) {
    n++
    if (!ok) { println("FALHOU: $name"); kotlin.system.exitProcess(1) }
}

// Relações de exemplo (rpm por km/h), só para o teste.
private val BOX = listOf(132f, 71f, 47f, 35f, 28f)

private fun drive(l: RatioLearner, gears: List<Int>, samples: Int) {
    for (g in gears) {
        l.add(null, null)
        repeat(samples) { i ->
            val rpm = 1900f + (i % 20) * 60f
            // Velocidade inteira, como o OBD entrega.
            l.add(Math.round(rpm / BOX[g - 1]).toFloat(), rpm)
        }
    }
}

fun main() {
    val p = ShiftPoints.DEFAULT
    check("padrão vale", ShiftPoints.valid(p))
    check("empurra as de cima", ShiftPoints.change(p, 0, 58) == listOf(58, 63, 68, 80))
    check("empurra as de baixo", ShiftPoints.change(p, 3, 45) == listOf(20, 35, 40, 45))
    for (i in 0..3) for (v in listOf(-50, 10, 85, 400)) check("sempre em ordem $i $v", ShiftPoints.valid(ShiftPoints.change(p, i, v)))
    check("guarda e lê", ShiftPoints.decode(ShiftPoints.encode(listOf(25, 45, 65, 90))) == listOf(25, 45, 65, 90))
    for (bad in listOf(null, "", "a,b", "20,10,60,80", "20,40,60")) check("estragado volta ao padrão: $bad", ShiftPoints.decode(bad) == p)

    var g = GearGuess()
    fun s(v: Float?, rpm: Float? = null, r: List<Float>? = null, t: Long = 0) = g.step(v, rpm, p, r, t)
    check("sem leitura", s(null) == null)
    check("parado", s(0f) == null && s(2f) == null)
    check("saindo", s(5f) == 1)
    check("sobe na troca", s(19f) == 1 && s(20f) == 2 && s(40f) == 3 && s(60f) == 4 && s(80f) == 5 && s(150f) == 5)
    check("não pisca", s(77f) == 5 && s(76f) == 5 && s(75f) == 4 && s(79f) == 4)
    check("freada forte", s(12f) == 1)
    check("abriu já andando", GearGuess().step(70f, null, p, null, 0) == 4)
    check("giro sem aprender usa a média", GearGuess().step(50f, 3550f, p, null, 0) == 3)

    // Com as relações: 2ª esticada até 60 continua 2ª.
    g = GearGuess()
    s(60f, 60 * 71f, BOX, 0)
    check("2ª esticada", s(60f, 60 * 71f, BOX, 250) == 2)
    check("um cruzamento não troca", s(60f, 60 * 47f, BOX, 500) == 2)
    check("duas leituras trocam", s(60f, 60 * 47f, BOX, 750) == 3)
    check("embreagem segura", s(60f, 900f, BOX, 1500) == 3)
    check("ponto morto apaga", s(58f, 850f, BOX, 2600) == null)
    s(50f, 50 * 47f, BOX, 2800)
    check("engatou de novo", s(50f, 50 * 47f, BOX, 3000) == 3)
    check("perdeu o giro, volta à média", s(65f, null, BOX, 3200) == 4)
    check("motor apagado andando", GearGuess().step(50f, 0f, p, BOX, 9000) == null)

    val l = RatioLearner()
    check("vazio", l.ratios == null && l.encode() == "")
    drive(l, listOf(1, 2, 3, 4), 120)
    check("faltando a 5ª", l.ratios == null)
    drive(l, listOf(5, 3, 2, 4, 1), 120)
    val r = l.ratios
    check("aprendeu as cinco: $r", r != null && r.indices.all { abs(r[it] / BOX[it] - 1f) < 0.04f })
    check("guarda e lê o que aprendeu", RatioLearner(l.encode()).ratios == r)
    check("texto estragado não derruba", RatioLearner("x,3:,:4,9999:9,5:-1,,1:2:3").ratios == null)
    val idle = RatioLearner()
    repeat(500) { idle.add(40f, 850f) }
    check("ponto morto não ensina", idle.encode() == "")
    val slip = RatioLearner()
    repeat(500) { slip.add(40f, 1500f + (it % 5) * 500f) }
    check("giro solto não ensina", slip.encode() == "")
    val many = RatioLearner()
    repeat(20000) { many.add(50f, 2350f) }
    check("contagem não estoura", many.encode().split(',').all { it.substringAfter(':').toInt() < 4000 })
    println("GearGuessTest: $n verificações OK")
}
