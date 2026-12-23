package com.fiestastreetos.fiesta

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.feature.dashboard.TileTypes
import com.irvingguerra.litedash.feature.map.MapDot
import com.irvingguerra.litedash.feature.map.NeonRoute
import com.irvingguerra.litedash.feature.map.SearchHit
import com.irvingguerra.litedash.placesFromJson

/**
 * O mapa grande aberto pelo mapinha: o mesmo do LiteDash (busca, rota, zoom),
 * nas cores do mapinha e com os favoritos marcados.
 */
object FiestaBigMap {
    /** O mapa grande que está aberto veio do mapinha. */
    var neon by mutableStateOf(false)
        private set

    fun opened(fromType: String?) {
        neon = isMinimap(fromType)
    }

    fun isMinimap(type: String?) = type == TileTypes.FIESTA_NEON_MAP || type == TileTypes.FIESTA_MINIMAP

    fun route(): NeonRoute? = if (neon) NeonRoute(FiestaCarLook.neonColor.argb.toInt(), arrows = false) else null
}

/** Dentro do mapa grande aberto pelo mapinha: a cor da rota; null = o mapa de sempre. */
val LocalBigNeon = compositionLocalOf<NeonRoute?> { null }

/** Os favoritos do app (até 12), cada um com a sua cor, na ordem da lista. */
@Composable
internal fun rememberMapFavorites(d: Dependencies): List<SearchHit> {
    val saved = d.prefs.favoritePlaces
    return remember(saved) { placesFromJson(saved) }
}

internal fun dotsOf(places: List<SearchHit>, named: Boolean): List<MapDot> =
    places.mapIndexed { i, p -> MapDot(p.lat, p.lon, DOT_COLORS[i % DOT_COLORS.size], if (named) p.name.take(DOT_NAME) else "") }

private const val DOT_NAME = 22
private val DOT_COLORS = intArrayOf(
    0xFFFFC22E.toInt(), 0xFFFF4F8B.toInt(), 0xFF35C8FF.toInt(), 0xFF9B7BFF.toInt(), 0xFFFF7A3D.toInt(), 0xFF4BE38A.toInt(),
)
