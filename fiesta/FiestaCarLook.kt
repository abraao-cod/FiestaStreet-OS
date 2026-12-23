package com.fiestastreetos.fiesta

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.hypot
import kotlin.math.roundToInt

/** De onde se vê o carro na peça Estrada (Ajustes → Fiesta). */
enum class RoadCamera(
    val label: String,
    /** Pasta em assets/fiesta-cena/. */
    val folder: String,
    /** Caixa das pastilhas dos pneus: altura e distância da base, em frações da peça. */
    val pillBox: Float,
    val pillLift: Float,
) {
    HIGH("Alta", "alta", 0.37f, 0.17f),
    CHASE("Perseguição", "persegue", 0.45f, 0.20f),
    SIDE("Lateral", "lateral", 0.45f, 0.21f),
}

/** Por onde o carro anda na peça Estrada (Ajustes → Fiesta). */
enum class RoadLandscape(
    val label: String,
    /** Pasta em assets/fiesta-cena/; vazia = a cena original, na pasta da câmera. */
    val folder: String,
    /** Tem o carro renderizado com a luz dela. */
    val ownCar: Boolean,
    /** Quanto a pista e a faixa se enxergam sem farol. */
    val daylight: Float,
    /** Força do vermelho das lanternas no chão. */
    val tailOnRoad: Float,
    /** Luz mínima na placa. */
    val plateLight: Float,
    /** Um poste a cada tantos períodos da faixa (12 m); 0 = sem postes. */
    val lampEvery: Int,
    /** Sombra nos cantos de cima, sob os textos. */
    val shade: Float,
    /** Na peça do início: metros de margem que ficam e metros em que ela some. */
    val vergeM: Float,
    val vergeFadeM: Float,
) {
    NIGHT("Noite", "", false, 0.17f, 1f, 0f, 4, 0f, 0f, 0.5f),
    NEUTRAL("Neutra", "neutra", false, 0.42f, 0.9f, 0f, 0, 0f, 0f, 0.5f),
    SIERRA("Pôr do sol", "serra", true, 0.80f, 0.45f, 0.72f, 0, 0.42f, 1.5f, 3.5f),
    NEON("Cidade neon", "neon", true, 0.70f, 0.8f, 0f, 2, 0.25f, 0.25f, 5f),
}

/**
 * Aparência do Rocam que muda na hora em todas as peças: a placa, a
 * câmera e a paisagem da estrada. Fica só no aparelho (preferências do app): a placa
 * nunca entra no código nem nas imagens do repositório, que é público.
 */
object FiestaCarLook {
    var plate by mutableStateOf("")
        private set
    var camera by mutableStateOf(RoadCamera.HIGH)
        private set
    var landscape by mutableStateOf(RoadLandscape.NIGHT)
        private set
    var routeLine by mutableStateOf(true)
        private set
    var neonColor by mutableStateOf(NeonColor.GREEN)
        private set
    var neonArrows by mutableStateOf(false)
        private set
    private var loaded = false
    /** O modelo transparente do minimapa neon. */
    var neonGlass by mutableStateOf(false)
        private set

    /** Largura do degradê nas bordas do mapinha transparente, em % de cada lado. */
    var neonFade by mutableStateOf(20)
        private set

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = FiestaPrefs(context)
        plate = prefs.carPlate
        camera = prefs.roadCamera
        landscape = prefs.roadLandscape
        routeLine = prefs.routeLine
        neonColor = prefs.neonColor
        neonArrows = prefs.neonArrows
        neonGlass = prefs.neonGlass
        neonFade = prefs.neonFade
    }

    fun setPlate(prefs: FiestaPrefs, text: String) {
        val clean = MercosulPlate.clean(text)
        prefs.carPlate = clean
        plate = clean
    }

    fun setCamera(prefs: FiestaPrefs, value: RoadCamera) {
        prefs.roadCamera = value
        camera = value
    }

    fun setLandscape(prefs: FiestaPrefs, value: RoadLandscape) {
        prefs.roadLandscape = value
        landscape = value
    }

    fun setRouteLine(prefs: FiestaPrefs, value: Boolean) {
        prefs.routeLine = value
        routeLine = value
    }

    fun setNeonColor(prefs: FiestaPrefs, value: NeonColor) {
        prefs.neonColor = value
        neonColor = value
    }

    fun setNeonArrows(prefs: FiestaPrefs, value: Boolean) {
        prefs.neonArrows = value
        neonArrows = value
    }

    fun setNeonFade(prefs: FiestaPrefs, value: Int) {
        prefs.neonFade = value
        neonFade = value
    }

    fun setNeonGlass(prefs: FiestaPrefs, value: Boolean) {
        prefs.neonGlass = value
        neonGlass = value
    }
}

/** Placa brasileira padrão Mercosul, desenhada em código (400 × 130 mm). */
object MercosulPlate {
    private val MERCOSUL = Regex("[A-Z]{3}[0-9][A-Z][0-9]{2}")
    private val OLD = Regex("[A-Z]{3}[0-9]{4}")
    private const val W = 400f
    private const val H = 130f
    private const val BAND = 30f

    /** Só letras e números, maiúsculas, até 7. */
    fun clean(text: String): String =
        text.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(7)

    /** ABC1D23, ou ABC1234 de quem ainda não trocou. */
    fun isValid(plate: String): Boolean = MERCOSUL.matches(plate) || OLD.matches(plate)

    private var cachedText: String? = null
    private var cachedWidth = 0
    private var cached: Bitmap? = null

    /** A placa com [width] px; guarda a última, porque é redesenhada a cada quadro. */
    fun bitmap(plate: String, width: Int): Bitmap {
        val w = width.coerceIn(64, 800)
        cached?.let { if (cachedText == plate && cachedWidth == w) return it }
        val out = Bitmap.createBitmap(w, (w * H / W).roundToInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.scale(w / W, w / W)
        draw(canvas, plate)
        cached = out
        cachedText = plate
        cachedWidth = w
        return out
    }

    private fun draw(c: Canvas, plate: String) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val body = RectF(0f, 0f, W, H)
        p.color = 0xFFF7F7F5.toInt()
        c.drawRoundRect(body, 9f, 9f, p)
        // Faixa azul (Pantone 286) com o nome do país.
        c.save()
        c.clipPath(Path().apply { addRoundRect(body, 9f, 9f, Path.Direction.CW) })
        p.color = 0xFF0033A0.toInt()
        c.drawRect(0f, 0f, W, BAND, p)
        c.restore()
        p.color = 0xFFFFFFFF.toInt()
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        p.textSize = 21f
        c.drawText("BRASIL", W / 2f, 22.5f, p)
        // Mercosul: quatro estrelas sobre o arco do horizonte.
        for ((x, y) in listOf(24f to 8f, 24f to 17f, 19f to 12.5f, 29f to 12.5f)) c.drawCircle(x, y, 1.7f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.8f
        c.drawArc(RectF(8f, 17f, 40f, 37f), 200f, 140f, false, p)
        p.style = Paint.Style.FILL
        // Bandeira do Brasil.
        p.color = 0xFF009739.toInt()
        c.drawRect(358f, 5f, 388f, 25f, p)
        p.color = 0xFFFEDD00.toInt()
        c.drawPath(
            Path().apply {
                moveTo(373f, 7f)
                lineTo(386f, 15f)
                lineTo(373f, 23f)
                lineTo(360f, 15f)
                close()
            },
            p,
        )
        p.color = 0xFF012169.toInt()
        c.drawCircle(373f, 15f, 4.6f, p)
        // País e caracteres, espaçados como na chapa.
        p.color = 0xFF111111.toInt()
        p.textSize = 15f
        c.drawText("BR", 20f, 120f, p)
        p.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        p.textSize = 92f
        val step = 50f
        val first = W / 2f - step * (plate.length - 1) / 2f + 4f
        // Cada letra cabe no seu espaço, como na chapa: O, N e C não encostam.
        plate.forEachIndexed { i, ch ->
            val text = ch.toString()
            p.textScaleX = 1f
            p.textScaleX = (44f / p.measureText(text)).coerceAtMost(1f)
            c.drawText(text, first + step * i, 112f, p)
        }
        p.textScaleX = 1f
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        c.drawRoundRect(RectF(1.5f, 1.5f, W - 1.5f, H - 1.5f), 8f, 8f, p)
    }
}

/**
 * Encaixa a placa em perspectiva sobre a chapa em branco do render.
 * [corners]: sup-esq, sup-dir, inf-dir, inf-esq de quem lê. [light] é
 * quanto a luz da cena deixa ver (1 = dia).
 */
internal fun DrawScope.drawPlate(plate: String, corners: List<Offset>, light: Float) {
    if (plate.isEmpty() || corners.size != 4) return
    val (tl, tr, br, bl) = corners
    val width = hypot(tr.x - tl.x, tr.y - tl.y)
    if (width < 14f) return
    // Pouco maior que o alvo: reduzir demais serrilha as letras.
    val image = MercosulPlate.bitmap(plate, (width * 1.5f).roundToInt())
    val w = image.width.toFloat()
    val h = image.height.toFloat()
    val matrix = Matrix()
    matrix.setPolyToPoly(
        floatArrayOf(0f, 0f, w, 0f, w, h, 0f, h), 0,
        floatArrayOf(tl.x, tl.y, tr.x, tr.y, br.x, br.y, bl.x, bl.y), 0, 4,
    )
    val v = (light.coerceIn(0f, 1f) * 255).roundToInt()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    paint.colorFilter = PorterDuffColorFilter(
        (0xFF shl 24) or ((v * 0.97f).toInt() shl 16) or (v shl 8) or v,
        PorterDuff.Mode.MULTIPLY,
    )
    drawIntoCanvas { it.nativeCanvas.drawBitmap(image, matrix, paint) }
}
