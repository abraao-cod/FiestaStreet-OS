// Testes do balanço do carro. Rodar:
// kotlinc fiesta/CarSway.kt tests/CarSwayTest.kt -include-runtime -d s.jar && java -jar s.jar
import com.fiestastreetos.fiesta.CarSway
import kotlin.math.abs

private var n = 0
private fun check(name: String, ok: Boolean) {
    n++
    if (!ok) { println("FALHOU: $name"); kotlin.system.exitProcess(1) }
}

/** Média do mergulho enquanto a velocidade vai de [from] a [to] em [seconds]. */
private fun meanPitch(from: Float, to: Float, seconds: Float, fps: Int = 60): Float {
    val s = CarSway()
    repeat(fps * 3) { s.advance(from, 1f / fps) }
    val frames = (seconds * fps).toInt()
    var sum = 0f
    for (i in 1..frames) { s.advance(from + (to - from) * i / frames, 1f / fps); sum += s.pitch }
    return sum / frames
}

fun main() {
    val still = CarSway()
    repeat(600) { still.advance(0f, 1f / 60) }
    check("parado não mexe", still.pitch == 0f && still.heave == 0f && still.roll == 0f)
    check("freando mergulha", meanPitch(90f, 20f, 3f) > 0.012f)
    check("acelerando levanta a frente", meanPitch(0f, 60f, 4f) < -0.008f)
    check("igual a 30 e a 60 quadros", abs(meanPitch(90f, 20f, 3f, 30) - meanPitch(90f, 20f, 3f, 60)) < 0.004f)

    val fast = CarSway()
    var most = 0f
    var moved = 0f
    repeat(3600) { fast.advance(110f, 1f / 60); most = maxOf(most, abs(fast.heave), abs(fast.roll)); moved += abs(fast.heave) / 3600 }
    check("andando treme", moved > 0.001f)
    check("mas pouco", most < 0.05f)

    // GPS a 1 Hz, com salto de valor: nunca exagera.
    val gps = CarSway()
    var peak = 0f
    for (t in 0 until 600) { gps.advance(if ((t / 60) % 2 == 0) 100f else 0f, 1f / 60); peak = maxOf(peak, abs(gps.pitch)) }
    check("salto do GPS não exagera", peak < 0.08f)

    // Travada longa não faz o carro pular.
    val lag = CarSway()
    lag.advance(80f, 1f / 60)
    lag.advance(80f, 30f)
    check("travada longa", abs(lag.heave) < 0.03f && abs(lag.pitch) < 0.03f)
    fast.rest()
    check("descanso zera", fast.heave == 0f && fast.pitch == 0f && fast.roll == 0f)
    println("$n testes do balanço ok")
}
