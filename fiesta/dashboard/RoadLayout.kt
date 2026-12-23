package com.irvingguerra.litedash.feature.dashboard

/** FiestaStreet-OS: como a Estrada em tela cheia vem montada: dados à direita, mapinha à esquerda e música embaixo. */
object RoadLayout {
    fun first(grid: Grid): List<Tile> {
        val right = grid.columns - DATA_W
        val wanted = listOf(
            Tile("road-speed", TileTypes.FIESTA_DATA_SPEED, 0, 0, 5, 3),
            Tile("road-coolant", TileTypes.FIESTA_DATA_COOLANT, right, 0, DATA_W, 2),
            Tile("road-distance", TileTypes.FIESTA_DATA_DISTANCE, right, 2, DATA_W, 2),
            Tile("road-time", TileTypes.FIESTA_DATA_TIME, right, 4, DATA_W, 2),
            Tile("road-average", TileTypes.FIESTA_DATA_AVERAGE, right, 6, DATA_W, 2),
            Tile("road-map", TileTypes.FIESTA_NEON_MAP, 0, grid.rows - 6, 6, 6),
            Tile("road-music", TileTypes.MUSIC, grid.columns - 7, grid.rows - 2, 7, 2),
        )
        // Tela pequena: entra o que couber, na ordem de importância.
        return wanted.fold(emptyList()) { placed, t ->
            val fits = t.col >= 0 && t.row >= 0 && t.col + t.width <= grid.columns && t.row + t.height <= grid.rows
            if (fits && placed.none { it.overlaps(t) }) placed + t else placed
        }
    }

    private const val DATA_W = 4
}
