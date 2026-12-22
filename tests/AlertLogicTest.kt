// Testes das regras puras dos alertas. Rodar:
// kotlinc fiesta/FiestaAlertLogic.kt fiesta/FuelMath.kt fiesta/FiestaConfig.kt tests/AlertLogicTest.kt -include-runtime -d t.jar && java -jar t.jar
import com.fiestastreetos.fiesta.*

private var n = 0
private fun check(name: String, ok: Boolean) {
    n++
    if (!ok) { println("FALHOU: $name"); kotlin.system.exitProcess(1) }
}

fun main() {
    // Parado em 115 °C por 2 min: continua tocando.
    var a = CoolantAlarm(); var beeps = 0; var talks = 0
    for (s in 0 until 120) {
        val r = a.step(115f, s * 1000L)
        if (r.beep) beeps++
        if (r.speak) { talks++; a.spoken(s * 1000L) }
    }
    check("bipe a cada 10 s ($beeps)", beeps == 12)
    check("voz a cada 30 s ($talks)", talks == 4)
    // Voz não pronta: tenta de novo na passada seguinte.
    a = CoolantAlarm()
    check("voz pede", a.step(115f, 0).speak); check("voz insiste", a.step(115f, 1000).speak)
    // 110 não dispara; silenciar resiste à oscilação e só rearma depois de esfriar.
    a = CoolantAlarm(); a.step(110f, 0); check("110 não dispara", !a.active)
    a.step(111f, 1000); check("111 dispara", a.active); a.mute()
    for ((i, t) in listOf(110f, 111f, 108f, 112f).withIndex()) check("mudo em $t", !a.step(t, 20_000L * (i + 1)).beep)
    a.step(106f, 200_000); check("esfriou", !a.active)
    check("novo alerta toca", a.step(112f, 201_000).beep)
    // Leitura perdida por pouco tempo não encerra.
    a.step(null, 210_000); check("segura", a.active); a.step(null, 240_000); check("solta", !a.active)

    val N = HeadlightWarning.NIGHT
    var h = HeadlightAlarm()
    check("de dia calado", !h.step(false, 60f, false, N, 0) && !h.active)
    var rings = 0
    for (s in 0 until 600) if (h.step(false, 60f, true, N, s * 1000L)) rings++
    check("no máximo 3 sons ($rings)", rings == 3 && h.active)
    h.mute(); check("entendido", !h.step(false, 60f, true, N, 700_000) && !h.active)
    h.step(true, 60f, true, N, 701_000); check("rearma", h.step(false, 60f, true, N, 702_000))
    h = HeadlightAlarm()
    check("sempre", h.step(false, 60f, false, HeadlightWarning.ALWAYS, 0))
    check("desligado", !h.step(false, 60f, true, HeadlightWarning.OFF, 0) && !h.active)
    check("sem leitura", !h.step(null, 60f, true, N, 0) && !h.active)

    // 10 min só de GPS, depois 1 h a 60 km/h gastando 5 L/h = 12 km/l.
    val f = FuelSession(); var t = 0L
    repeat(600) { f.add(60f, null, t); t += 1000 }
    check("sem gasto, sem km", f.km == 0f && f.average == null)
    repeat(3600) { f.add(60f, 5f, t); t += 1000 }
    check("média ${f.average}", Math.abs(f.average!! - 12f) < 0.05f)
    check("MAF", Math.abs(FuelSession.litersPerHour(null, 10f)!! - 3.323f) < 0.01f)
    check("5E vence", FuelSession.litersPerHour(4f, 10f) == 4f)

    check("andando para", simulationMustStop(20f, null)); check("quente para", simulationMustStop(0f, 106f))
    check("parado pode", !simulationMustStop(0f, 90f) && !simulationMustStop(null, null))
    println("$n testes ok")
}
