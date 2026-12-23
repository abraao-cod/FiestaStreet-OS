package com.fiestastreetos.fiesta

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

// Regras da Oficina, sem Android nem Compose (tests/WorkshopRulesTest.kt).

/** Quais sensores aparecem na Oficina e em que ordem. */
object SensorChoice {
    /** Os de fábrica, na ordem; entram os que o carro informa. */
    val DEFAULT = listOf("rpm", "coolant_temp", "voltage", "fuel", "consumption", "load")

    /**
     * Os que aparecem: a escolha guardada, ou os de fábrica. Com o carro
     * conectado ([readable] não vazio) saem os que ele não informa, sem
     * apagar da escolha: com outro adaptador podem voltar.
     */
    fun shown(saved: List<String>?, readable: List<String>): List<String> {
        val wanted = (saved ?: DEFAULT).distinct()
        return if (readable.isEmpty()) wanted else wanted.filter { it in readable }
    }

    /** Os que dá para adicionar: o carro informa e ainda não estão na tela. */
    fun available(saved: List<String>?, readable: List<String>): List<String> = readable.filter { it !in (saved ?: DEFAULT) }

    fun add(saved: List<String>?, signal: String): List<String> = ((saved ?: DEFAULT) + signal).distinct()

    fun remove(saved: List<String>?, signal: String): List<String> = (saved ?: DEFAULT) - signal

    /** Leva [signal] para o lugar onde está [target] entre os que aparecem. */
    fun move(saved: List<String>?, signal: String, target: String): List<String> {
        val list = (saved ?: DEFAULT).toMutableList()
        val to = list.indexOf(target)
        if (to < 0 || !list.remove(signal)) return list
        list.add(to.coerceAtMost(list.size), signal)
        return list
    }

    /** O cartão sob o dedo: o de índice [from], arrastado [dx], [dy], numa grade de [columns]. */
    fun dropIndex(from: Int, dx: Float, dy: Float, cellWidth: Float, cellHeight: Float, columns: Int, count: Int): Int {
        if (cellWidth <= 0f || cellHeight <= 0f || count == 0) return from
        val column = (from % columns + Math.round(dx / cellWidth)).coerceIn(0, columns - 1)
        val row = (from / columns + Math.round(dy / cellHeight)).coerceIn(0, (count - 1) / columns)
        return (row * columns + column).coerceIn(0, count - 1)
    }
}

/** Como está um sensor; [NONE] = não há faixa certa para ele, só o valor. */
enum class SensorLevel { NONE, GOOD, WARN, BAD }

/** As mesmas faixas dos alertas: só temperatura, bateria e tanque têm uma. */
fun sensorLevel(signal: String, value: Float?, rpm: Float?): SensorLevel = when {
    value == null -> SensorLevel.NONE
    signal == "coolant_temp" -> when {
        value > FiestaConfig.COOLANT_ALERT_C -> SensorLevel.BAD
        value >= FiestaConfig.COOLANT_WARN_C -> SensorLevel.WARN
        else -> SensorLevel.GOOD
    }
    signal == "voltage" -> when {
        value > 15.3f -> SensorLevel.WARN
        rpm == null -> SensorLevel.NONE
        rpm > 400f && value < 12.3f || value < 11.9f -> SensorLevel.WARN
        else -> SensorLevel.GOOD
    }
    signal == "fuel" -> if (value <= FiestaConfig.FUEL_LOW_PERCENT) SensorLevel.WARN else SensorLevel.GOOD
    else -> SensorLevel.NONE
}

/** Um ponto no desenho e se ele está à vista. */
data class CarPoint(val x: Float, val y: Float, val visible: Boolean)

/** Onde ficam as luzes e as peças do carro num quadro do giro. */
class CarPoints(
    val headlights: List<CarPoint>,
    val taillights: List<CarPoint>,
    val blinkers: List<CarPoint>,
    /** Na ordem de Zone: motor, combustível e ar, arrefecimento, bateria, transmissão, emissões, rodas, carroceria. */
    val zones: List<CarPoint>,
)

/**
 * Luzes de qualquer carro a partir de onde as quatro rodas pisam (o LiteDash
 * publica isso por modelo): com entre-eixos e bitola de um carro comum dá
 * para saber a escala e o lado, e daí o para-choque. É aproximado.
 *
 * [wheels]: dianteira esquerda, dianteira direita, traseira esquerda,
 * traseira direita, na unidade do desenho, y para baixo.
 */
fun pointsFromWheels(wheels: List<Pair<Float, Float>>): CarPoints? {
    if (wheels.size != 4) return null
    val (fl, fr, rl, rr) = wheels
    // Metade da soma dos dois lados: comprimento (de trás para a frente) e largura (da direita para a esquerda).
    val ax = (fl.first - rl.first + fr.first - rr.first) / 2
    val ay = (fl.second - rl.second + fr.second - rr.second) / 2
    val lx = (fl.first - fr.first + rl.first - rr.first) / 2
    val ly = (fl.second - fr.second + rl.second - rr.second) / 2
    val scale = sqrt((ax / WHEELBASE) * (ax / WHEELBASE) + (lx / TRACK) * (lx / TRACK))
    if (scale <= 0f || hypot(ax, lx) <= 0f) return null
    val x0 = (rl.first + rr.first) / 2
    val y0 = (rl.second + rr.second) / 2
    // Quanto a frente olha para quem vê: 1 = de frente, -1 = de costas, 0 = de lado.
    val facing = (abs(lx) / (TRACK * scale)).coerceAtMost(1f) * if (ay >= 0f) 1f else -1f
    // O lado mais perto pisa mais embaixo no desenho.
    val nearLeft = ly >= 0f
    fun at(along: Float, side: Float, up: Float, visible: Boolean = true) = CarPoint(
        x0 + ax * along / WHEELBASE + lx * side / TRACK,
        y0 + ay * along / WHEELBASE + ly * side / TRACK - up * scale,
        visible,
    )
    fun lamps(along: Float, side: Float, up: Float, toViewer: Float) = listOf(1, -1).map { s ->
        val near = (s == 1) == nearLeft
        at(along, s * side, up, toViewer > if (near) -0.12f else 0.3f)
    }
    val front = WHEELBASE + 0.62f
    return CarPoints(
        headlights = lamps(front - 0.08f, 0.62f, 0.68f, facing),
        taillights = lamps(-0.80f, 0.62f, 0.85f, -facing),
        blinkers = lamps(front - 0.18f, 0.72f, 0.70f, facing) + lamps(-0.80f, 0.66f, 0.80f, -facing),
        zones = listOf(
            at(WHEELBASE + 0.05f, 0f, 0.98f),
            at(WHEELBASE + 0.25f, 0.3f, 0.92f),
            at(front, 0f, 0.62f, facing > -0.1f),
            at(WHEELBASE - 0.1f, 0.42f, 0.96f),
            at(WHEELBASE - 0.1f, -0.42f, 0.96f),
            at(-0.85f, -0.4f, 0.28f, facing < 0.1f),
            at(WHEELBASE, if (nearLeft) 0.78f else -0.78f, 0.32f),
            at(WHEELBASE / 2, 0f, 1.45f),
        ),
    )
}

private const val WHEELBASE = 2.5f
private const val TRACK = 1.48f
