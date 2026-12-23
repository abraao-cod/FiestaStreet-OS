package com.irvingguerra.litedash.feature.dashboard

/**
 * FiestaStreet-OS: um cartão pode ficar em cima do outro. Ligado, soltar um
 * cartão sobre outro deixa os dois onde estão, o solto na frente. Desligado,
 * vale o do LiteDash: os outros se afastam. Quem fica na frente é a ordem da
 * lista, que já é salva com a tela.
 */
object CardOverlap {
    /** Ajustes → Fiesta. */
    @Volatile var enabled = true

    /** Como ficam os cartões com [moved] no lugar novo; null = sai da tela. */
    fun place(tiles: List<Tile>, moved: Tile, grid: Grid, resizing: Boolean): List<Tile>? {
        if (moved.col < 0 || moved.row < 0 || moved.col + moved.width > grid.columns || moved.row + moved.height > grid.rows) return null
        val before = tiles.firstOrNull { it.id == moved.id }
        if (before == moved) return tiles
        // Mudar o tamanho não muda quem está na frente.
        return if (resizing) tiles.replace(moved) else tiles.filterNot { it.id == moved.id } + moved
    }

    /** De trás para a frente. O carro fica atrás, como sempre, até encostar em outro cartão. */
    fun drawOrder(tiles: List<Tile>): List<Tile> =
        tiles.sortedBy { t -> if (t.type == TileTypes.CAR && !touchesAny(tiles, t)) 0 else 1 }

    fun touchesAny(tiles: List<Tile>, tile: Tile): Boolean = tiles.any { it.id != tile.id && it.overlaps(tile) }

    /** [id] está na frente de todos em que encosta. */
    fun inFront(tiles: List<Tile>, id: String): Boolean {
        val at = tiles.indexOfFirst { it.id == id }
        return at >= 0 && tiles.drop(at + 1).none { it.overlaps(tiles[at]) }
    }

    /** Troca a camada: o da frente vai para trás de todos; os outros vêm para a frente. */
    fun flip(tiles: List<Tile>, id: String): List<Tile> {
        val tile = tiles.firstOrNull { it.id == id } ?: return tiles
        val rest = tiles.filterNot { it.id == id }
        return if (inFront(tiles, id)) listOf(tile) + rest else rest + tile
    }

    /** O cartão mais à frente entre os que ficam atrás de [id] e encostam nele: tocar de novo passa para ele. */
    fun below(tiles: List<Tile>, id: String): String? {
        val at = tiles.indexOfFirst { it.id == id }
        return if (at < 0) null else tiles.take(at).lastOrNull { it.overlaps(tiles[at]) }?.id
    }

    /** Sem lugar livre: no meio da tela, na frente dos outros. */
    fun center(width: Int, height: Int, grid: Grid): Pair<Int, Int> =
        ((grid.columns - width) / 2).coerceAtLeast(0) to ((grid.rows - height) / 2).coerceAtLeast(0)
}

/** Os cartões que já se sobrepunham em [saved]: ao abrir a tela, continuam assim. */
internal class SavedOverlaps(private val saved: List<Tile>) {
    /** [spot] pode ficar com [placed]: cabe sem encostar ou só encosta em quem já encostava. */
    fun allows(spot: Tile, placed: List<Tile>): Boolean {
        val before = saved.firstOrNull { it.id == spot.id } ?: return false
        return placed.all { other -> !other.overlaps(spot) || saved.any { it.id == other.id && it.overlaps(before) } }
    }
}
