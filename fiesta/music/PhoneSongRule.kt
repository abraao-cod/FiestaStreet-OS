package com.irvingguerra.litedash.feature.music

/**
 * FiestaStreet-OS: quando a música do celular (LiteDash Connect) aparece no
 * cartão, no método App. O Zlink costuma avisar "tocando" sem dizer o nome;
 * ele não pode esconder a música que o celular informou.
 */
internal object PhoneSongRule {
    /** O app da central que tem sessão de mídia agora (fora o Bluetooth). */
    data class Local(val playing: Boolean, val titled: Boolean, val projection: Boolean)

    /** Com app escolhido: só o do Bluetooth ou o de Android Auto, que tocam a música do próprio celular. */
    fun chosenAllows(chosen: String?, bluetooth: String?, projection: Boolean): Boolean =
        chosen == null || chosen == bluetooth || projection

    fun show(phonePlaying: Boolean, local: Local?): Boolean {
        val rival = local?.takeUnless { it.projection && !it.titled } ?: return true
        // Regra original do LiteDash: o que toca na central manda.
        return !rival.playing && phonePlaying
    }
}
