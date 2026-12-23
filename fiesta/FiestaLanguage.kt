package com.fiestastreetos.fiesta

import android.content.Context
import android.util.Log
import com.irvingguerra.litedash.LanguagePack
import com.irvingguerra.litedash.parseLanguagePack

/**
 * O português dentro do app (assets/lang/pt.json, montado no build com o pacote
 * do LiteDash e as frases deste projeto): vale sem internet, e completa o
 * pacote baixado, que não conhece as nossas peças.
 */
object FiestaLanguage {
    const val TAG = "pt"
    private const val DONE = "portuguese_first"
    private var own: LanguagePack? = null

    /**
     * Uma vez só: quem nunca escolheu idioma, ou estava no inglês em que o app
     * caía sem o pacote, passa para o português. Depois vale o que se escolher.
     */
    fun first(context: Context, file: String, key: String, saved: String): String {
        val mine = context.getSharedPreferences("fiesta", Context.MODE_PRIVATE)
        if (mine.getBoolean(DONE, false)) return saved
        mine.edit().putBoolean(DONE, true).apply()
        if (saved.isNotEmpty() && saved != "en") return saved
        context.getSharedPreferences(file, Context.MODE_PRIVATE).edit().putString(key, TAG).apply()
        return TAG
    }

    fun isPortuguese(tag: String) = tag == TAG || tag == "pt-BR"

    fun complete(context: Context, tag: String, downloaded: LanguagePack?): LanguagePack? {
        if (!isPortuguese(tag)) return downloaded
        val inside = inside(context) ?: return downloaded
        if (downloaded == null) return inside
        return LanguagePack(
            downloaded.tag, downloaded.name, downloaded.base,
            inside.strings + downloaded.strings, inside.plurals + downloaded.plurals, inside.arrays + downloaded.arrays,
        )
    }

    @Synchronized
    private fun inside(context: Context): LanguagePack? = own ?: runCatching {
        parseLanguagePack(context.assets.open("lang/pt.json").bufferedReader().use { it.readText() })
    }.onFailure { Log.w("Fiesta", "Português do app ilegível", it) }.getOrNull().also { own = it }
}
