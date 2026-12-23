package com.fiestastreetos.fiesta

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.TileSpecs
import com.irvingguerra.litedash.feature.dashboard.MIN_CELL_DP
import com.irvingguerra.litedash.feature.dashboard.SizeLimits
import com.irvingguerra.litedash.feature.dashboard.Tile
import com.irvingguerra.litedash.feature.dashboard.TileTypes
import kotlin.math.roundToInt

/** Tamanhos menores que os do LiteDash: quase tudo cabe em 2 × 1 células (uns 95 × 50 dp). */
object FiestaSizes {
    private val SMALLEST = SizeLimits(1, 1)
    private val SMALL = SizeLimits(2, 1)
    private val DRAWN = SizeLimits(3, 2)

    fun min(type: String): SizeLimits = when (type) {
        TileTypes.VOLUME, TileTypes.APP, TileTypes.PHONE -> SMALLEST
        TileTypes.CAR, TileTypes.ROAD, TileTypes.IMAGE, TileTypes.MAP, TileTypes.PHONE_SCREEN,
        TileTypes.FIESTA_NEON_MAP, TileTypes.FIESTA_MINIMAP, TileTypes.FIESTA_CHART,
        -> DRAWN
        else -> SMALL
    }

    /** O tamanho para o qual a peça foi desenhada; menor que ele, encolhe por inteiro. */
    fun drawnFor(type: String): SizeLimits = when (type) {
        // Estes já se ajustam sozinhos a qualquer tamanho.
        TileTypes.FIESTA_NEON_MAP, TileTypes.FIESTA_MINIMAP, TileTypes.FIESTA_STREET, TileTypes.FIESTA_NAV,
        in FiestaDatum.TYPES,
        -> SMALLEST
        else -> TileSpecs.firstOrNull { it.type == type }?.limits ?: SMALLEST
    }

    /** O número que representa a peça quando ela fica pequena demais para o desenho inteiro. */
    internal fun mainDatum(type: String): FiestaDatum? = when (type) {
        TileTypes.FIESTA_SPEEDOMETER, TileTypes.FIESTA_CLUSTER, TileTypes.FIESTA_ANIMALS, TileTypes.FIESTA_GLOW,
        TileTypes.FIESTA_STREET, TileTypes.SPEEDOMETER,
        -> FiestaDatum.SPEED
        TileTypes.FIESTA_GAUGES, TileTypes.FIESTA_INDICATORS -> FiestaDatum.COOLANT
        TileTypes.FIESTA_FUEL -> FiestaDatum.RANGE
        TileTypes.TRIP -> FiestaDatum.DISTANCE
        else -> null
    }
}

/** A peça [p] em qualquer tamanho: abaixo do mínimo de antes, vira o número principal ou encolhe sem cortar. */
@Composable
fun FiestaFit(d: Dependencies, p: Tile, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val datum = FiestaSizes.mainDatum(p.type)
        if (datum != null && (w < COMPACT_W || h < COMPACT_H)) {
            FiestaDataTile(d, datum)
            return@BoxWithConstraints
        }
        val base = FiestaSizes.drawnFor(p.type)
        val fit = minOf(1f, w / (base.minWidth * MIN_CELL_DP - GAPS), h / (base.minHeight * MIN_CELL_DP - GAPS))
        if (fit > 0.98f) content() else Box(
            Modifier.layout { measurable, room ->
                val inside = measurable.measure(
                    Constraints.fixed((room.maxWidth / fit).roundToInt(), (room.maxHeight / fit).roundToInt()),
                )
                layout(room.maxWidth, room.maxHeight) {
                    inside.placeWithLayer(0, 0) {
                        scaleX = fit
                        scaleY = fit
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                }
            },
        ) { content() }
    }
}

private const val COMPACT_W = 130f
private const val COMPACT_H = 80f
/** O ar em volta de cada peça na grade. */
private const val GAPS = 12f
