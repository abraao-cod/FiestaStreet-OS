package com.fiestastreetos.fiesta

/**
 * O nome do app nos idiomas baixados: os textos chegam prontos do
 * LiteDash, com o nome dele. A mesma regra vale no apply-fiesta.py para
 * espanhol e inglês, que já vêm no APK.
 *
 * "LiteDash Connect" é outro app e mantém o nome. Alguns textos falam do
 * LiteDash de verdade (a estatística vai para o servidor dele): trocar o
 * nome ali seria mentira.
 */
object FiestaName {
    const val APP = "FiestaStreet-OS"

    /** Falam do LiteDash de verdade; só mudam se houver frase própria em [PHRASES]. */
    private val KEEP = setOf("stats_help", "wallpaper_help", "wallpaper_included", "phone_help")

    /** Papéis de parede e conta são do LiteDash: a frase perde o nome, sem dizer que são deste app. */
    private val PHRASES = mapOf(
        "wallpaper_included" to listOf("Fundos do LiteDash" to "Fundos prontos"),
        "wallpaper_help" to listOf("Um dos fundos do LiteDash" to "Um dos fundos prontos"),
        "phone_help" to listOf("Sua conta do LiteDash" to "Sua conta"),
    )

    private val NAME = Regex("LiteDash(?! Connect)")

    /** O texto [value] do recurso [key] com o nome deste app. */
    fun text(key: String, value: String): String {
        if ("LiteDash" !in value) return value
        if (key in KEEP) return PHRASES[key].orEmpty().fold(value) { v, (from, to) -> v.replace(from, to) }
        return NAME.replace(value, APP)
    }
}
