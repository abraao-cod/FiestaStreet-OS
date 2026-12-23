package com.irvingguerra.litedash.feature.dashboard

/**
 * FiestaStreet-OS: as contas do que se ajusta em cada widget, sem Android nem
 * Compose (tests/TileRulesTest.kt): transparência, camada e tamanho.
 */
object TileRules {
    const val FADE_STEP = 10

    /** "id:40,id2:70" -> transparência de cada widget, de 0 a 100. */
    fun decodeFades(text: String?): Map<String, Int> =
        text.orEmpty().split(',').mapNotNull { pair ->
            val id = pair.substringBeforeLast(':', "")
            val value = pair.substringAfterLast(':').toIntOrNull() ?: return@mapNotNull null
            if (id.isEmpty()) null else id to value.coerceIn(0, 100)
        }.toMap()

    fun encodeFades(fades: Map<String, Int>): String = fades.entries.joinToString(",") { "${it.key}:${it.value}" }

    /** Quanto se vê do fundo de um cartão com [fade] de transparência. */
    fun cardAlpha(fade: Int): Float = 1f - fade.coerceIn(0, 100) / 100f

    /** Quanto se vê de uma peça que é só desenho (mapa, painel): nunca some, senão não dá para achar. */
    fun wholeAlpha(fade: Int): Float = 1f - 0.85f * fade.coerceIn(0, 100) / 100f

    fun toFront(tiles: List<Tile>, id: String): List<Tile> {
        val tile = tiles.firstOrNull { it.id == id } ?: return tiles
        return tiles.filterNot { it.id == id } + tile
    }

    fun toBack(tiles: List<Tile>, id: String): List<Tile> {
        val tile = tiles.firstOrNull { it.id == id } ?: return tiles
        return listOf(tile) + tiles.filterNot { it.id == id }
    }

    /** [tile] com [dw] e [dh] células a mais; na borda, cresce para o outro lado. */
    fun resized(tile: Tile, dw: Int, dh: Int, limits: SizeLimits, grid: Grid): Tile {
        val width = (tile.width + dw).coerceIn(minOf(limits.minWidth, grid.columns), grid.columns)
        val height = (tile.height + dh).coerceIn(minOf(limits.minHeight, grid.rows), grid.rows)
        return tile.copy(
            width = width,
            height = height,
            col = tile.col.coerceAtMost(grid.columns - width),
            row = tile.row.coerceAtMost(grid.rows - height),
        )
    }

    /** A barra de ajustes fica no lado oposto ao do widget. */
    fun barAtTop(tile: Tile, grid: Grid): Boolean = tile.row * 2 + tile.height > grid.rows

    /** Cabem os botões de canto sem tapar o widget? */
    fun roomy(tile: Tile): Boolean = tile.width >= 5 && tile.height >= 3
}
