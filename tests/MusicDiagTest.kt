// kotlinc fiesta/FiestaName.kt fiesta/MusicDiag.kt fiesta/music/PhoneSongRule.kt tests/MusicDiagTest.kt -include-runtime -d m.jar && java -jar m.jar
import com.fiestastreetos.fiesta.FiestaName
import com.fiestastreetos.fiesta.MusicDiag
import com.irvingguerra.litedash.feature.music.PhoneSongRule
import com.irvingguerra.litedash.feature.music.PhoneSongRule.Local

private var ok = 0
private fun check(name: String, value: Boolean) {
    if (!value) error("FALHOU: $name")
    ok++
}

fun main() {
    // Música do celular (LiteDash Connect) contra o que há na central.
    val zlinkMudo = Local(playing = true, titled = false, projection = true)
    check("Zlink sem nome não esconde a música do celular", PhoneSongRule.show(true, zlinkMudo))
    check("pausou no celular: o nome continua", PhoneSongRule.show(false, zlinkMudo))
    check("Zlink com nome tocando manda", !PhoneSongRule.show(true, zlinkMudo.copy(titled = true)))
    check("Spotify da central tocando manda", !PhoneSongRule.show(true, Local(true, true, false)))
    check("app da central sem nome tocando manda, como antes", !PhoneSongRule.show(true, Local(true, false, false)))
    check("app da central pausado: celular tocando aparece", PhoneSongRule.show(true, Local(false, true, false)))
    check("os dois pausados: fica o da central", !PhoneSongRule.show(false, Local(false, true, false)))
    check("nada na central: aparece", PhoneSongRule.show(false, null))
    check("sem app escolhido", PhoneSongRule.chosenAllows(null, "bt", false))
    check("Bluetooth escolhido", PhoneSongRule.chosenAllows("bt", "bt", false))
    check("Zlink escolhido", PhoneSongRule.chosenAllows("zlink", "bt", true))
    check("Spotify escolhido não cede", !PhoneSongRule.chosenAllows("spotify", "bt", false))

    // Conclusão do diagnóstico.
    val vazia = MusicDiag.Session("", "", "tocando")
    val base = MusicDiag(access = true, installed = true, sessions = listOf(vazia))
    check("sem acesso vem primeiro", "acesso às notificações" in base.copy(access = false).verdict())
    check("sessão vazia", "não informa o nome" in base.verdict())
    check("sessão com nome", "informa o nome da música. O cartão" in base.copy(sessions = listOf(vazia, vazia.copy(title = "X"))).verdict())
    check("aviso com nome", "aviso" in base.copy(heardTitle = true).verdict())
    check("fonte da central", "fonte própria" in base.copy(factorySource = true).verdict())
    check("não instalado", "não foi encontrado" in base.copy(installed = false, sessions = emptyList()).verdict())
    check("sem sessão", "nenhuma sessão" in base.copy(sessions = emptyList()).verdict())

    // Nome do app nos idiomas baixados.
    check("troca", FiestaName.text("make_home", "Escolher LiteDash") == "Escolher FiestaStreet-OS")
    check("Connect fica", FiestaName.text("music_phone_link", "Usar o LiteDash Connect") == "Usar o LiteDash Connect")
    check("os dois no mesmo texto", FiestaName.text("x", "LiteDash e LiteDash Connect") == "FiestaStreet-OS e LiteDash Connect")
    check("estatística fica", "LiteDash" in FiestaName.text("stats_help", "quantas pessoas usam o LiteDash"))
    check("fundos", FiestaName.text("wallpaper_included", "Fundos do LiteDash") == "Fundos prontos")
    check("conta", FiestaName.text("phone_help", "Sua conta do LiteDash fica no app LiteDash Connect") == "Sua conta fica no app LiteDash Connect")
    check("marcador", FiestaName.text("new_version", "LiteDash %1\$s está pronto") == "FiestaStreet-OS %1\$s está pronto")
    println("MusicDiagTest: $ok ok")
}
