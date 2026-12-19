package com.fiestastreetos.fiesta

import android.content.Context
import java.io.File

/**
 * Instala o pacote do Fiesta Rocam (carro-rocam/pacote, renders gerados
 * das fotos do dono) na pasta de carros do LiteDash na primeira abertura.
 *
 * O pacote viaja embutido no APK em assets/carro-rocam/ (o
 * scripts/apply-fiesta.py decodifica carro-rocam/pacote.b64 no build,
 * porque o push via conector do GitHub só aceita texto UTF-8).
 * O LiteDash lê os carros de filesDir/cars/<id>/, então aqui copiamos
 * os assets para lá uma única vez. Se a pasta já existir, não mexe:
 * a escolha/edição do usuário sempre vence.
 */
object FiestaCarPackage {
    private const val ASSET_DIR = "carro-rocam"
    private const val CAR_ID = "ford-fiesta-rocam-sedan-2014"

    fun installIfNeeded(context: Context) {
        runCatching {
            val dest = File(File(context.filesDir, "cars"), CAR_ID)
            if (File(dest, "auto.json").isFile) return
            val staging = File(dest.parentFile, "$CAR_ID.staging")
            staging.deleteRecursively()
            copyAssetDir(context, ASSET_DIR, staging)
            if (!File(staging, "auto.json").isFile) {
                staging.deleteRecursively()
                return
            }
            dest.deleteRecursively()
            staging.renameTo(dest)
        }
    }

    private fun copyAssetDir(context: Context, assetPath: String, dest: File) {
        val children = context.assets.list(assetPath).orEmpty()
        if (children.isEmpty()) {
            dest.parentFile?.mkdirs()
            context.assets.open(assetPath).use { input ->
                dest.outputStream().use { input.copyTo(it) }
            }
            return
        }
        dest.mkdirs()
        for (child in children) {
            copyAssetDir(context, "$assetPath/$child", File(dest, child))
        }
    }
}
