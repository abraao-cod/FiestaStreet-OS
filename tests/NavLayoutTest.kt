// Testes do que cabe na peça Navegação. Rodar:
// kotlinc fiesta/NavLayout.kt tests/NavLayoutTest.kt -include-runtime -d l.jar && java -jar l.jar
import com.fiestastreetos.fiesta.NavLayout

private var n = 0
private fun check(name: String, ok: Boolean) {
    n++
    if (!ok) { println("FALHOU: $name"); kotlin.system.exitProcess(1) }
}

fun main() {
    // Do menor ao maior, nada passa da peça.
    for (w in 90..900 step 15) for (h in 44..520 step 12) {
        val l = NavLayout(w.toFloat(), h.toFloat())
        check("altura $w x $h", l.used <= l.room + 0.5f)
        check("seta $w x $h", l.arrow <= w && l.arrow <= h)
        check("largura $w x $h", l.textWidth > 40f && l.distance * 4.2f <= maxOf(l.textWidth, 50.4f) + 0.5f)
    }
    val low = NavLayout(320f, 44f)
    check("baixa: seta e distância grandes", !low.stacked && low.roadLines == 0 && !low.showThen)
    val usual = NavLayout(290f, 100f)
    check("de fábrica: com a rua", !usual.stacked && usual.roadLines >= 1)
    val big = NavLayout(420f, 200f)
    check("grande: rua e a seguinte", big.roadLines >= 1 && big.showThen)
    val tall = NavLayout(160f, 260f)
    check("em pé", tall.stacked && tall.roadLines >= 1)
    println("$n testes da peça ok")
}
