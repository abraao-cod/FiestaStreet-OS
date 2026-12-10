package com.fiestastreetos.fiesta

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Minimapa estilizado do FiestaStreet-OS.
 *
 * Desenha ruas, a rota até a Casa e o carro, em estilo NFS. Toca para abrir
 * o mapa real em tela cheia (LiteDash, com Casa favorita e recentes). Gira
 * com a bússola do aparelho quando ela existe; sem bússola, fica fixo com o
 * norte para cima. O desenho é ilustrativo: a navegação de verdade acontece
 * no mapa em tela cheia.
 *
 * @param homeSet true quando a posição da Casa foi definida nas Ajustes.
 * @param onClick abre o mapa em tela cheia.
 */
@Composable
fun FiestaMinimap(
    homeSet: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalFiestaPalette.current
    val context = LocalContext.current
    var heading by remember { mutableFloatStateOf(0f) }
    DisposableEffect(context) {
        val sensorManager =
            context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotation = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        var listener: SensorEventListener? = null
        if (sensorManager != null && rotation != null) {
            listener = object : SensorEventListener {
                private val rotMatrix = FloatArray(9)
                private val orientation = FloatArray(3)
                override fun onSensorChanged(event: SensorEvent) {
                    SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                    SensorManager.getOrientation(rotMatrix, orientation)
                    // Azimute em graus (0 = norte). O mapa gira ao contrário dele.
                    heading = Math.toDegrees(orientation[0].toDouble()).toFloat()
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            runCatching {
                sensorManager.registerListener(
                    listener, rotation, SensorManager.SENSOR_DELAY_UI,
                )
            }
        }
        onDispose {
            if (listener != null) {
                runCatching { sensorManager?.unregisterListener(listener) }
            }
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(0.dp),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            // Fundo do mapa.
            drawRect(color = Color(0xFF0E141B), size = size)
            rotate(degrees = -heading, pivot = Offset(cx, cy)) {
                // Ruas: grade suave + duas avenidas.
                val road = Color(0xFF2A3442)
                val roadWide = Color(0xFF232D3A)
                for (i in -2..6) {
                    val x = w * 0.12f + i * w * 0.16f
                    drawLine(road, Offset(x, 0f), Offset(x, h), w * 0.02f)
                }
                for (i in -1..5) {
                    val y = h * 0.10f + i * h * 0.18f
                    drawLine(road, Offset(0f, y), Offset(w, y), w * 0.02f)
                }
                drawLine(roadWide, Offset(w * 0.15f, 0f), Offset(w * 0.85f, h), w * 0.035f)
                drawLine(roadWide, Offset(w * 0.80f, 0f), Offset(w * 0.30f, h), w * 0.035f)
                // Rota até a Casa: linha laranja do carro até o marcador.
                val car = Offset(cx, h * 0.78f)
                val home = Offset(w * 0.72f, h * 0.22f)
                val route = Path().apply {
                    moveTo(car.x, car.y)
                    // Curva suave: dois trechos com controle.
                    quadraticTo(cx + w * 0.10f, h * 0.55f, w * 0.60f, h * 0.45f)
                    quadraticTo(w * 0.68f, h * 0.32f, home.x, home.y)
                }
                drawPath(route, Color(0xFFFF6B00), style = Stroke(width = w * 0.02f, cap = StrokeCap.Round))
                // Marcador da Casa.
                drawCircle(Color(0xFFFF6B00), w * 0.045f, home)
                drawCircle(Color.White, w * 0.018f, home)
                // Carro: triângulo apontando para cima.
                val carPath = Path().apply {
                    moveTo(car.x, car.y - h * 0.06f)
                    lineTo(car.x - w * 0.035f, car.y + h * 0.04f)
                    lineTo(car.x + w * 0.035f, car.y + h * 0.04f)
                    close()
                }
                drawPath(carPath, Color.White)
                drawCircle(Color(0xFF35D0FF), w * 0.012f, car)
            }
            // Bússola (não gira com o mapa): N no topo.
            drawCircle(Color(0xFF1E2530), w * 0.055f, Offset(w * 0.90f, h * 0.14f))
            val angle = (-heading * PI / 180f).toFloat()
            val nx = w * 0.90f + sin(angle) * w * 0.035f
            val ny = h * 0.14f - cos(angle) * w * 0.035f
            drawLine(Color(0xFFFF3B30), Offset(w * 0.90f, h * 0.14f), Offset(nx, ny), w * 0.015f, StrokeCap.Round)
        }
        // Rótulo "Casa" ou aviso.
        Column(
            Modifier
                .fillMaxSize()
                .padding(10.dp),
        ) {
            FiestaText(
                if (homeSet) "Casa" else "Toque para abrir o mapa",
                size = 13.sp,
                color = p.text,
                bold = true,
            )
            if (!homeSet) {
                FiestaText(
                    "Defina a Casa nas Ajustes",
                    size = 11.sp,
                    color = p.textMuted,
                )
            }
        }
        // Toque em toda a área.
        Box(
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                ),
        )
    }
}
