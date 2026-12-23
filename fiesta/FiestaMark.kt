package com.fiestastreetos.fiesta

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import com.irvingguerra.litedash.R

/** O desenho do ícone tem margem para a máscara do Android: isto amplia até só o mapa arredondado aparecer. */
private const val CROP = 1.6f

/**
 * O logo do FiestaStreet-OS (o mesmo do ícone) na abertura e no widget de
 * imagem sem foto. [progress] de 0 a 1: aparece e cresce um pouco.
 */
@Composable
fun FiestaMark(modifier: Modifier = Modifier, progress: () -> Float = { 1f }) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .aspectRatio(1f)
                .graphicsLayer {
                    val t = progress().coerceIn(0f, 1f)
                    alpha = (t * 2f).coerceAtMost(1f)
                    scaleX = 0.86f + 0.14f * t
                    scaleY = scaleX
                }
                .clip(RoundedCornerShape(20)),
        ) {
            Image(
                painterResource(R.drawable.fiesta_launcher_foreground),
                null,
                Modifier.fillMaxSize().graphicsLayer { scaleX = CROP; scaleY = CROP },
            )
        }
    }
}
