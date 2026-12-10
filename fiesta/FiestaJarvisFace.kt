package com.fiestastreetos.fiesta

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Rosto do Jarvis desenhado em Canvas.
 *
 * O mesmo rosto do dash do Jarvis, adaptado para a multimídia: pequeno na
 * tela inicial, grande na tela dedicada. As expressões seguem o humor
 * resolvido por [JarvisMoodResolver]: feliz, sonolento, preocupado, bravo,
 * surpreso, pensando e falando. Pisca de tempos em tempos.
 *
 * @param mood humor atual (define olhos, sobrancelhas e boca).
 * @param size tamanho do rosto.
 * @param speaking true enquanto a voz do Jarvis está falando (boca abre e fecha).
 */
@Composable
fun JarvisFace(
    mood: JarvisMood,
    size: Dp,
    speaking: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val p = LocalFiestaPalette.current
    var blink by remember { mutableStateOf(false) }
    var mouthOpen by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2600L + (Math.random() * 2200L).toLong())
            blink = true
            delay(140L)
            blink = false
        }
    }
    LaunchedEffect(speaking) {
        while (speaking) {
            mouthOpen = !mouthOpen
            delay(180L)
        }
        mouthOpen = false
    }
    val faceColor = p.jarvis
    val dimColor = p.textMuted
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        // Cabeça: círculo com anel.
        drawCircle(color = faceColor.copy(alpha = 0.10f), radius = w * 0.48f, center = Offset(cx, cy))
        drawCircle(
            color = faceColor,
            radius = w * 0.46f,
            center = Offset(cx, cy),
            style = Stroke(width = w * 0.03f),
        )
        // Antena.
        drawLine(
            color = faceColor,
            start = Offset(cx, cy - h * 0.46f),
            end = Offset(cx, cy - h * 0.60f),
            strokeWidth = w * 0.03f,
            cap = StrokeCap.Round,
        )
        drawCircle(color = faceColor, radius = w * 0.045f, center = Offset(cx, cy - h * 0.62f))
        // Posição dos olhos.
        val eyeY = cy - h * 0.10f
        val eyeDX = w * 0.17f
        val eyeR = w * 0.075f
        val left = Offset(cx - eyeDX, eyeY)
        val right = Offset(cx + eyeDX, eyeY)
        // Sobrancelhas (variam com o humor).
        val browY = eyeY - h * 0.16f
        val browLen = w * 0.13f
        val browTilt = when (mood) {
            JarvisMood.ANGRY -> 0.45f       // inclinadas para dentro (bravo)
            JarvisMood.WORRIED -> -0.35f    // levantadas no meio (preocupado)
            JarvisMood.SURPRISED -> -0.15f
            JarvisMood.THINKING -> 0.20f
            else -> 0f
        }
        val browColor = if (mood == JarvisMood.ANGRY) Color(0xFFFF3B30) else faceColor
        // Esquerda: da ponta externa até o centro; direita: espelhado.
        drawLine(
            color = browColor,
            start = Offset(left.x - browLen / 2, browY - browTilt * browLen),
            end = Offset(left.x + browLen / 2, browY + browTilt * browLen),
            strokeWidth = w * 0.035f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = browColor,
            start = Offset(right.x - browLen / 2, browY + browTilt * browLen),
            end = Offset(right.x + browLen / 2, browY - browTilt * browLen),
            strokeWidth = w * 0.035f,
            cap = StrokeCap.Round,
        )
        // Olhos.
        when (mood) {
            JarvisMood.SLEEPY -> {
                // Olhos quase fechados: traço reto.
                drawLine(faceColor, Offset(left.x - eyeR, eyeY), Offset(left.x + eyeR, eyeY), w * 0.035f, StrokeCap.Round)
                drawLine(faceColor, Offset(right.x - eyeR, eyeY), Offset(right.x + eyeR, eyeY), w * 0.035f, StrokeCap.Round)
            }
            JarvisMood.HAPPY -> {
                // Olhos felizes: arcos para cima (^^).
                val happyPath = { c: Offset ->
                    Path().apply {
                        moveTo(c.x - eyeR, c.y + eyeR * 0.4f)
                        quadraticTo(c.x, c.y - eyeR * 1.1f, c.x + eyeR, c.y + eyeR * 0.4f)
                    }
                }
                drawPath(happyPath(left), faceColor, style = Stroke(width = w * 0.035f, cap = StrokeCap.Round))
                drawPath(happyPath(right), faceColor, style = Stroke(width = w * 0.035f, cap = StrokeCap.Round))
            }
            JarvisMood.SURPRISED -> {
                drawCircle(faceColor, eyeR * 1.25f, left)
                drawCircle(Color.Black, eyeR * 0.55f, left)
                drawCircle(faceColor, eyeR * 1.25f, right)
                drawCircle(Color.Black, eyeR * 0.55f, right)
            }
            JarvisMood.THINKING -> {
                // Um olho normal, o outro semicerrado.
                drawCircle(faceColor, eyeR, left)
                drawCircle(Color.Black, eyeR * 0.45f, left)
                drawLine(faceColor, Offset(right.x - eyeR, eyeY), Offset(right.x + eyeR, eyeY), w * 0.035f, StrokeCap.Round)
            }
            else -> {
                if (blink) {
                    drawLine(faceColor, Offset(left.x - eyeR, eyeY), Offset(left.x + eyeR, eyeY), w * 0.035f, StrokeCap.Round)
                    drawLine(faceColor, Offset(right.x - eyeR, eyeY), Offset(right.x + eyeR, eyeY), w * 0.035f, StrokeCap.Round)
                } else {
                    drawCircle(faceColor, eyeR, left)
                    drawCircle(Color.Black, eyeR * 0.45f, left)
                    drawCircle(faceColor, eyeR, right)
                    drawCircle(Color.Black, eyeR * 0.45f, right)
                }
            }
        }
        // Boca.
        val mouthY = cy + h * 0.20f
        val mouthW = w * 0.20f
        when {
            speaking || mood == JarvisMood.SPEAKING -> {
                // Boca aberta (falando): elipse que abre e fecha.
                val openH = if (mouthOpen) h * 0.075f else h * 0.03f
                drawRoundRect(
                    color = faceColor,
                    topLeft = Offset(cx - mouthW / 2, mouthY - openH / 2),
                    size = Size(mouthW, openH),
                    cornerRadius = CornerRadius(openH / 2, openH / 2),
                )
            }
            mood == JarvisMood.HAPPY -> {
                val smile = Path().apply {
                    moveTo(cx - mouthW / 2, mouthY - h * 0.02f)
                    quadraticTo(cx, mouthY + h * 0.10f, cx + mouthW / 2, mouthY - h * 0.02f)
                }
                drawPath(smile, faceColor, style = Stroke(width = w * 0.035f, cap = StrokeCap.Round))
            }
            mood == JarvisMood.ANGRY -> {
                val frown = Path().apply {
                    moveTo(cx - mouthW / 2, mouthY + h * 0.05f)
                    quadraticTo(cx, mouthY - h * 0.05f, cx + mouthW / 2, mouthY + h * 0.05f)
                }
                drawPath(frown, Color(0xFFFF3B30), style = Stroke(width = w * 0.035f, cap = StrokeCap.Round))
            }
            mood == JarvisMood.SURPRISED -> {
                drawCircle(faceColor, w * 0.05f, Offset(cx, mouthY))
            }
            mood == JarvisMood.SLEEPY -> {
                drawLine(dimColor, Offset(cx - mouthW / 2, mouthY), Offset(cx + mouthW / 2, mouthY), w * 0.03f, StrokeCap.Round)
            }
            else -> {
                val small = Path().apply {
                    moveTo(cx - mouthW / 3, mouthY)
                    quadraticTo(cx, mouthY + h * 0.04f, cx + mouthW / 3, mouthY)
                }
                drawPath(small, faceColor, style = Stroke(width = w * 0.03f, cap = StrokeCap.Round))
            }
        }
    }
}
