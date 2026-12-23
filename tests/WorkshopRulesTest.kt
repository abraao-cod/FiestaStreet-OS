import com.fiestastreetos.fiesta.*
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// Regras da Oficina. Rodar:
//   kotlinc fiesta/WorkshopRules.kt fiesta/FiestaConfig.kt tests/WorkshopRulesTest.kt -include-runtime -d t.jar && java -jar t.jar
private var n = 0
private fun check(name: String, ok: Boolean) {
    n++
    if (!ok) { println("FALHOU: $name"); kotlin.system.exitProcess(1) }
}

fun main() {
    val car = listOf("speed", "rpm", "load", "coolant_temp", "intake_temp", "voltage", "throttle")
    check("de fábrica, só o que o carro dá", SensorChoice.shown(null, car) == listOf("rpm", "coolant_temp", "voltage", "load"))
    check("desligado mostra todos", SensorChoice.shown(null, emptyList()) == SensorChoice.DEFAULT)
    check("adicionar", SensorChoice.shown(SensorChoice.add(null, "speed"), car).last() == "speed")
    check("adicionar duas vezes", SensorChoice.add(listOf("rpm"), "rpm") == listOf("rpm"))
    check("tirar", "rpm" !in SensorChoice.shown(SensorChoice.remove(null, "rpm"), car))
    check("tirou, dá para pôr de volta", "rpm" in SensorChoice.available(SensorChoice.remove(null, "rpm"), car))
    check("não oferece o que já está", "rpm" !in SensorChoice.available(null, car))
    check("guarda o que este carro não dá", "fuel" in SensorChoice.remove(null, "rpm"))
    check("vazio continua vazio", SensorChoice.shown(emptyList(), car).isEmpty())
    val abc = listOf("a", "b", "c", "d")
    check("mover para frente", SensorChoice.move(abc, "a", "c") == listOf("b", "c", "a", "d"))
    check("mover para trás", SensorChoice.move(abc, "d", "a") == listOf("d", "a", "b", "c"))
    check("mover para o último", SensorChoice.move(abc, "a", "d") == listOf("b", "c", "d", "a"))
    check("mover com escondido no meio", SensorChoice.move(listOf("a", "x", "b"), "b", "a") == listOf("b", "a", "x"))
    check("alvo que não existe", SensorChoice.move(abc, "a", "z") == abc)
    fun drop(from: Int, dx: Float, dy: Float, count: Int = 5) = SensorChoice.dropIndex(from, dx, dy, 100f, 80f, 2, count)
    check("não saiu do lugar", drop(0, 30f, 20f) == 0)
    check("para o lado", drop(0, 90f, 0f) == 1)
    check("para baixo", drop(0, 0f, 85f) == 2)
    check("fora da grade", drop(0, 900f, 900f) == 4 && drop(4, -900f, -900f) == 0)

    check("temperatura normal", sensorLevel("coolant_temp", 92f, null) == SensorLevel.GOOD)
    check("temperatura amarela", sensorLevel("coolant_temp", 106f, null) == SensorLevel.WARN)
    check("temperatura vermelha", sensorLevel("coolant_temp", 111f, null) == SensorLevel.BAD)
    check("bateria carregando", sensorLevel("voltage", 14.1f, 850f) == SensorLevel.GOOD)
    check("bateria sem carga", sensorLevel("voltage", 12.1f, 850f) == SensorLevel.WARN)
    check("bateria em repouso", sensorLevel("voltage", 12.1f, 0f) == SensorLevel.GOOD)
    check("tanque baixo", sensorLevel("fuel", 12f, null) == SensorLevel.WARN)
    check("rotação não tem cor", sensorLevel("rpm", 5000f, null) == SensorLevel.NONE)
    check("sem leitura", sensorLevel("coolant_temp", null, null) == SensorLevel.NONE)

    // Um carro visto de longe, câmera a 8 graus: as rodas dizem onde estão as luzes.
    for (deg in 0 until 360 step 5) {
        val t = Math.toRadians(deg.toDouble())
        val e = Math.toRadians(8.0)
        // Câmera no azimute t; x do carro para a frente, y para a esquerda.
        fun see(x: Double, y: Double, z: Double): Pair<Float, Float> {
            val right = -sin(t) * x + cos(t) * y
            val depth = cos(t) * x + sin(t) * y
            return (500 + 100 * right).toFloat() to (400 + 100 * (depth * sin(e) - z * cos(e))).toFloat()
        }
        val p = pointsFromWheels(listOf(see(2.5, .74, .0), see(2.5, -.74, .0), see(.0, .74, .0), see(.0, -.74, .0)))!!
        for ((i, y) in listOf(0.62, -0.62).withIndex()) {
            val f = see(3.04, y, .68)
            val r = see(-.80, y, .85)
            check("farol $i em $deg", abs(p.headlights[i].x - f.first) < 6 && abs(p.headlights[i].y - f.second) < 6)
            check("lanterna $i em $deg", abs(p.taillights[i].x - r.first) < 6 && abs(p.taillights[i].y - r.second) < 6)
        }
        val front = cos(t)
        if (front > .5) check("de frente em $deg", p.headlights.all { it.visible } && p.taillights.none { it.visible })
        if (front < -.5) check("de trás em $deg", p.headlights.none { it.visible } && p.taillights.all { it.visible })
        check("peças em $deg", p.zones.size == 8 && p.blinkers.size == 4)
    }
    check("rodas demais ou de menos", pointsFromWheels(emptyList()) == null)
    check("tudo no mesmo ponto", pointsFromWheels(List(4) { 1f to 1f }) == null)
    println("$n testes ok")
}
