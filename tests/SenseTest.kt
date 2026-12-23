import com.fiestastreetos.fiesta.*
import kotlin.math.abs

// Luz de freio e giro em curva. Rodar:
//   kotlinc fiesta/BrakeSense.kt fiesta/FiestaAlertLogic.kt fiesta/FiestaConfig.kt fiesta/FuelMath.kt tests/SenseTest.kt -include-runtime -d s.jar && java -jar s.jar
private var n = 0
private fun check(name: String, ok: Boolean) {
    n++
    if (!ok) { println("FALHOU: $name"); kotlin.system.exitProcess(1) }
}

/** Freia de 80 a 50 aos 5 s e segue a 50: (quando acendeu, quando apagou de vez), em ms. */
private fun brake(readEvery: Long, offset: Long, kmhPerS: Double): Pair<Long, Long> {
    val sense = BrakeSense()
    var speed: Float? = null
    var on = -1L
    var lastOn = -1L
    for (now in 0L..40_000L step 50) {
        var fresh = false
        if (now >= offset && (now - offset) % readEvery == 0L) {
            val t = now / 1000.0
            val v = Math.round(if (t < 5) 80.0 else maxOf(50.0, 80 - (t - 5) * kmhPerS)).toFloat()
            fresh = v != speed
            speed = v
        }
        // Como na tela: a cada leitura nova e, aceso, a cada 150 ms.
        if (fresh || now % 150 == 0L) if (sense.step(speed, now)) {
            if (on < 0) on = now
            lastOn = now
        }
    }
    return on to lastOn
}

fun main() {
    for (every in listOf(200L, 250L, 400L, 600L, 1000L)) for (rate in listOf(5.0, 10.0, 20.0)) for (k in 0 until 10) {
        val (on, off) = brake(every, k * every / 10 / 50 * 50, rate)
        val end = 5_000 + (30 / rate * 1000).toLong()
        check("acende freando ($every ms, $rate)", on in 5_000..(5_000 + 3_300 + every))
        check("apaga depois ($every ms, $rate): $off", off < end + 2_600 + every)
    }
    val calm = BrakeSense()
    check("andando constante não acende", (0L..60_000L step 500).none { calm.step(80f + (it / 500 % 2), it) })
    check("sem leitura apaga", calm.step(null, 61_000) == false)
    val slow = BrakeSense()
    check("manobra não acende", (0L..4_000L step 500).none { slow.step(7f - it / 1000f, it) })

    for (every in listOf(20L, 66L, 120L, 200L)) {
        val turn = TurnSense()
        // 30 graus por segundo para a direita, passando pelo norte.
        for (now in 0L..4_000L step every) turn.step((340f + now * 0.03f) % 360f, now)
        check("curva com sensor a $every ms: ${turn.rate}", abs(turn.rate - 30f) < 1.5f)
    }
    val still = TurnSense()
    for (now in 0L..4_000L step 66) still.step(90f, now)
    check("reto não gira", still.rate == 0f)

    // Simulação parada no pico, sem adaptador: o alerta some na hora.
    FiestaConfig.COOLANT_ALERT_C = 110
    val hot = CoolantAlarm()
    for (now in 0L..9_000L step 1000) hot.step(112f, now)
    check("simulação chegou ao alarme", hot.active)
    hot.clear()
    check("parou, sumiu", !hot.active && !hot.warming && !hot.step(null, 10_000).beep)
    val dark = HeadlightAlarm()
    var rang = 0
    for (now in 0L..80_000L step 1000) if (dark.step(false, 40f, false, HeadlightWarning.ALWAYS, now)) rang++
    check("três avisos na simulação", rang == 3)
    dark.clear()
    check("depois dela, avisa de novo no carro", (81_000L..90_000L step 1000).any { dark.step(false, 40f, false, HeadlightWarning.ALWAYS, it) })
    println("SenseTest: $n verificações OK")
}
