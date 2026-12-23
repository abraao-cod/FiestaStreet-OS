package com.irvingguerra.litedash.feature.map

/**
 * FiestaStreet-OS: as cores do mapa do minimapa neon, no tom da rota. As
 * ruas ficam escuras e pouco saturadas, para a linha da rota mandar; as
 * avenidas são mais claras e têm um brilho em volta. Água e parques têm cor
 * própria. Testes em tests/NeonMapPaletteTest.kt.
 */
internal object NeonMapPalette {
    /**
     * O mapa transparente: só as ruas, em tons claros e opacos (na emenda de
     * dois blocos não escurecem), com um contorno escuro para não sumirem num
     * fundo claro. Sem chão, água nem parque.
     */
    val GLASS = MapPalette(
        land = 0, water = 0, park = 0,
        casings = IntArray(5) { 0x59000000 },
        roads = intArrayOf(
            0xFFEAF2F8.toInt(), 0xFFE0E9F0.toInt(), 0xFFCDD8E0.toInt(), 0xFF9AA8B3.toInt(), 0xFF75838E.toInt(),
        ),
        label = 0, halo = 0,
        glass = true,
    )

    /** Larguras (dp) das ruas no mapa transparente, da maior à menor, e quanto o contorno passa. */
    val GLASS_WIDTH = floatArrayOf(3f, 2.8f, 2.3f, 1.5f, 1f)
    const val GLASS_EDGE = 1.7f

    /** [color] 0 = o mapa transparente. */
    fun of(color: Int): MapPalette {
        if (color == 0) return GLASS
        val (hue, sat) = hueSat(color)
        val soft = minOf(sat, 0.34f)
        val road = minOf(sat, 0.52f)
        fun t(s: Float, light: Double) = tone(hue, s, light)
        val edge = t(soft, 0.0042)
        return MapPalette(
            land = t(soft, 0.0024),
            water = 0xFF0B2F52.toInt(),
            park = 0xFF0C2C1E.toInt(),
            casings = intArrayOf(edge, edge, edge, edge, edge),
            roads = intArrayOf(t(road, 0.17), t(road, 0.13), t(road, 0.075), t(soft, 0.03), t(soft, 0.017)),
            label = t(minOf(sat, 0.30f), 0.62),
            halo = t(soft, 0.002),
            glow = intArrayOf(t(road, 0.008), t(road, 0.018), t(road, 0.036)),
        )
    }

    /** Quanto o brilho passa da largura da avenida (dp), de fora para dentro. */
    val SPREAD = floatArrayOf(9.5f, 6f, 3f)

    /** Só as ruas principais têm nome; onde não há nenhuma, ficam todas. */
    fun mainNames(names: List<RoadName>): List<RoadName> =
        names.filter { it.tier.ordinal <= RoadTier.SECONDARY.ordinal }.ifEmpty { names }
}
