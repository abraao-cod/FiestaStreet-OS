package com.irvingguerra.litedash.feature.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate

/**
 * FiestaStreet-OS: a seta do carro no mapa transparente, dentro de um
 * círculo fino. [you] = onde o carro está; [side] = o menor lado do mapa;
 * [dp] = px por dp.
 */
internal fun DrawScope.drawGlassYou(you: Offset, side: Float, dp: Float, degrees: Float) {
    val r = (side * 0.05f).coerceIn(11f * dp, 22f * dp)
    val line = r * 0.1f
    drawCircle(Color.Black.copy(alpha = 0.35f), r + line, you)
    drawCircle(DISC, r, you)
    drawCircle(RIM, r, you, style = Stroke(line))
    translate(you.x, you.y) {
        rotate(degrees, Offset.Zero) {
            drawPath(
                Path().apply {
                    moveTo(0f, -r * 0.6f)
                    lineTo(r * 0.46f, r * 0.46f)
                    lineTo(0f, r * 0.18f)
                    lineTo(-r * 0.46f, r * 0.46f)
                    close()
                },
                BODY,
            )
        }
    }
}

private val DISC = Color(0x8C050D12)
private val RIM = Color(0xFF59E6FF)
private val BODY = Color(0xFF9EF5FF)
