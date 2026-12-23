// Testes das regras puras dos alertas. Rodar:
// kotlinc fiesta/FiestaAlertLogic.kt fiesta/FuelMath.kt fiesta/FiestaConfig.kt tests/AlertLogicTest.kt -include-runtime -d t.jar && java -jar t.jar
import com.fiestastreetos.fiesta.*

private var n = 0
private fun check(name: String, ok: Boolean) {
    n++
    if (!ok) { println("FALHOU: $name"); kotlin.system.exitProcess(1) }
}

private fun s(seconds: Int) = seconds * 1000L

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
    a.step(115f, 0)
    check("voz pede", a.step(115f, 5000).speak); check("voz insiste", a.step(115f, 6000).speak)
    // Leitura solta do adaptador não dispara; 5 s seguidos, sim.
    a = CoolantAlarm()
    for (s in 0 until 60) a.step(if (s % 10 in 0..3) 180f else 92f, s * 1000L).let { r -> check("leitura solta $s", !r.beep && !a.active) }
    a = CoolantAlarm()
    val first = (0 until 30).first { a.step(111f, it * 1000L).beep }
    check("quente de verdade avisa em 5 s ($first)", first == 5)
    a = CoolantAlarm(); a.step(115f, 0); a.step(null, 3000); a.step(115f, 6000); check("leitura perdida recomeça", !a.active)
    // 110 não dispara; silenciar resiste à oscilação e só rearma depois de esfriar.
    a = CoolantAlarm(); a.step(110f, 0); check("110 não dispara", !a.active)
    a.step(111f, 1000); a.step(111f, 6000); check("111 dispara", a.active); a.mute()
    for ((i, t) in listOf(110f, 111f, 108f, 112f).withIndex()) check("mudo em $t", !a.step(t, 20_000L * (i + 1)).beep)
    a.step(106f, 200_000); check("esfriou", !a.active)
    a.step(112f, 201_000); check("novo alerta toca", a.step(112f, 206_000).beep)
    // Leitura perdida por pouco tempo não encerra.
    a.step(null, 210_000); check("segura", a.active); a.step(null, 240_000); check("solta", !a.active)

    val N = HeadlightWarning.NIGHT
    var h = HeadlightAlarm()
    for (s in 0..60) check("de dia calado", !h.step(false, 60f, false, N, s * 1000L) && !h.active)
    h = HeadlightAlarm()
    var rings = 0
    for (s in 0 until 600) if (h.step(false, 60f, true, N, s * 1000L)) rings++
    check("no máximo 3 sons ($rings)", rings == 3 && h.active)
    h.mute(); check("entendido", !h.step(false, 60f, true, N, 700_000) && !h.active)
    h.step(true, 60f, true, N, 701_000); h.step(false, 60f, true, N, 702_000); check("rearma", h.step(false, 60f, true, N, 707_000))
    h = HeadlightAlarm()
    val D = HeadlightWarning.ALWAYS
    val day = (0 until 60).filter { h.step(false, 40f, false, D, it * 1000L) }
    check("de dia avisa ($day)", day == listOf(5, 35))
    // Pulo do GPS parado: nada.
    h = HeadlightAlarm()
    for (s in 0 until 300) check("GPS pulando $s", !h.step(false, if (s % 20 in 0..3) 14f else 0f, false, D, s * 1000L) && !h.active)
    // Semáforo curto não zera a conta; estacionar 5 min, sim, mesmo depois do "Entendido".
    h = HeadlightAlarm(); h.step(false, 40f, false, D, 0); h.step(false, 40f, false, D, 5000); h.mute()
    for (s in 6..60) h.step(false, 0f, false, D, s * 1000L)
    for (s in 61..120) check("mudo depois do semáforo", !h.step(false, 40f, false, D, s * 1000L) && !h.active)
    for (s in 121..425) h.step(false, null, false, D, s * 1000L)
    check("outra saída avisa", (426..440).any { h.step(false, 40f, false, D, s(it)) })
    // Acendeu: some na hora.
    h = HeadlightAlarm(); h.step(false, 40f, false, D, 0); h.step(false, 40f, false, D, 5000); check("ligado antes", h.active)
    h.step(true, 40f, false, D, 6000); check("farol aceso apaga o aviso", !h.active)
    h = HeadlightAlarm()
    for (t in 0..20) check("desligado", !h.step(false, 60f, true, HeadlightWarning.OFF, s(t)) && !h.active)
    h = HeadlightAlarm()
    for (t in 0..20) check("sem leitura", !h.step(null, 60f, true, D, s(t)) && !h.active)

    // Alarme configurável: 100 avisa em 101, 115 não avisa em 112; o amarelo vem 5 °C antes.
    FiestaConfig.COOLANT_ALERT_C = 100
    a = CoolantAlarm(); a.step(101f, 0); a.step(101f, 5000); check("limite 100", a.active)
    FiestaConfig.COOLANT_ALERT_C = 115
    a = CoolantAlarm()
    for (t in 0..60) check("limite 115 sem som em 112", !a.step(112f, s(t)).beep && !a.active)
    check("112 com alarme em 115 é amarelo", a.warming)
    a.mute(); check("amarelo entendido", !a.warming)
    a.step(112f, s(70)); check("amarelo segue calado", !a.warming)
    a.step(106f, s(71)); a.step(110f, s(72)); a.step(110f, s(78)); check("esfriou e voltou: amarelo de novo", a.warming)
    a.step(116f, s(80)); a.step(116f, s(86)); check("vira vermelho", a.active && !a.warming)
    a.clear(); check("desligado esquece", !a.active && !a.warming)
    FiestaConfig.COOLANT_ALERT_C = 110
    a = CoolantAlarm(); a.step(104f, 0); a.step(104f, s(10)); check("104 não é amarelo", !a.warming)
    a.step(180f, s(11)); a.step(95f, s(13)); check("leitura solta não é amarelo", !a.warming)
    check("simulação para em 105 com alarme em 115", run { FiestaConfig.COOLANT_ALERT_C = 115; simulationMustStop(0f, 106f) })
    FiestaConfig.COOLANT_ALERT_C = 110

    // Velocidade: 3 s acima, um bipe a cada 30 s.
    var v = SpeedAlarm()
    var beepsAt = (0..100).filter { v.step(72f, 60, 110, true, s(it)) }
    check("bipes em 3, 33, 63, 93 ($beepsAt)", beepsAt == listOf(3, 33, 63, 93))
    v = SpeedAlarm()
    for (t in 0..60) check("60 em ponto não avisa", !v.step(60f, 60, 110, true, s(t)) && !v.active)
    for (t in 61..120) check("pico curto não avisa", !v.step(if (t % 10 < 2) 66f else 58f, 60, 110, true, s(t)))
    // Entendido: calado em cima do limite; baixou de verdade, volta a valer.
    v = SpeedAlarm(); for (t in 0..5) v.step(70f, 60, 110, true, s(t)); check("ativo", v.active); v.mute()
    for (t in 6..60) check("entendido", !v.step(if (t % 9 < 3) 57f else 70f, 60, 110, true, s(t)) && !v.active)
    for (t in 61..75) v.step(40f, 60, 110, true, s(t))
    check("rearma", (76..82).any { v.step(70f, 60, 110, true, s(it)) })
    // Oscilar em volta do limite: o cartão pode voltar, o bipe não repete antes de 30 s.
    v = SpeedAlarm(); beepsAt = (0..59).filter { v.step(if (it % 12 < 6) 64f else 55f, 60, 110, true, s(it)) }
    check("no máximo 2 bipes em 1 min ($beepsAt)", beepsAt.size <= 2)
    // Estrada.
    v = SpeedAlarm(); for (t in 0..5) v.step(90f, 60, 110, true, s(t)); v.choose(SpeedZone.ROAD)
    for (t in 6..200) check("90 na estrada", !v.step(90f, 60, 110, true, s(t)) && !v.active)
    check("118 na estrada avisa", (201..206).any { v.step(118f, 60, 110, true, s(it)) })
    for (t in 207..400) v.step(0f, 60, 110, true, s(t)); check("pedágio não muda", v.zone == SpeedZone.ROAD)
    for (t in 401..510) v.step(0f, 60, 110, true, s(t)); check("5 min parado: cidade", v.zone == SpeedZone.CITY)
    v = SpeedAlarm(); v.step(90f, 60, 110, true, 0); v.choose(SpeedZone.ROAD); v.step(0f, 60, 110, true, s(1)); v.step(30f, 60, 110, true, s(9000))
    check("dormiu desligada: cidade", v.zone == SpeedZone.CITY)
    v = SpeedAlarm(); for (t in 0..60) check("desligado ou sem leitura", !v.step(if (t < 30) 90f else null, 60, 110, t >= 30, s(t)) && !v.active)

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
