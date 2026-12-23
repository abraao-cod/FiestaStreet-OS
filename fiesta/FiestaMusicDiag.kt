package com.fiestastreetos.fiesta

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.irvingguerra.litedash.feature.music.BroadcastMeta
import com.irvingguerra.litedash.feature.music.MusicRepository
import com.irvingguerra.litedash.feature.music.NotificationService
import com.irvingguerra.litedash.feature.music.SystemSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val ZLINK = "com.zjinnova.zlink"
private const val MAX_HEARD = 8

/** Um aviso que chegou com a tela aberta: só os nomes dos campos e se trouxe música. */
private data class Heard(val text: String, val titled: Boolean)

private class Reading(val diag: MusicDiag, val lines: List<String>)

/**
 * Ajustes → Fiesta → Diagnóstico da música: mostra o que o Zlink entrega de
 * verdade ao Android. Só lê, só quando se toca no botão, e nada sai do
 * aparelho.
 */
@Composable
internal fun MusicDiagCard(music: MusicRepository) {
    val p = LocalFiestaPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val heard = remember { mutableStateListOf<Heard>() }
    var reading by remember { mutableStateOf<Reading?>(null) }
    var busy by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                val action = intent?.action ?: return
                // Extras de outro app podem não abrir: o aviso conta mesmo assim.
                val extras = runCatching {
                    @Suppress("DEPRECATION")
                    intent.extras?.let { b -> b.keySet().associateWith { b.get(it) } }
                }.getOrNull().orEmpty()
                val meta = runCatching { BroadcastMeta.parse(action, extras) }.getOrNull()
                val item = Heard("$action (${extras.keys.sorted().joinToString().ifEmpty { "sem campos" }})", meta?.title != null)
                if (item in heard) return
                if (heard.size >= MAX_HEARD) heard.removeAt(0)
                heard.add(item)
            }
        }
        val filter = IntentFilter().apply {
            BroadcastMeta.ACTIONS.forEach(::addAction)
            addAction(ZLINK)
        }
        // São avisos de outros apps: o receptor precisa aceitar os de fora.
        val on = runCatching { ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED) }.isSuccess
        onDispose { if (on) runCatching { context.unregisterReceiver(receiver) } }
    }

    FiestaCard(Modifier.fillMaxWidth()) {
        FiestaLabel("Diagnóstico da música")
        VGap(4.dp)
        FiestaText(
            "Mostra o que o Zlink informa ao Android. Com o carro parado e a música tocando pelo Android Auto, abra esta tela, troque de música uma vez e toque em Ler agora.",
            size = 13.sp,
            color = p.textMuted,
        )
        VGap(8.dp)
        FiestaButton(if (busy) "Lendo…" else "Ler agora", {
            if (!busy) {
                busy = true
                val access = music.hasPermission()
                val method = music.mode.name + (music.modeApp?.let { " ($it)" } ?: "")
                val card = music.music.song?.let { "${it.title} · ${it.app}" + if (it.phone) " · pelo celular" else "" }
                val notices = heard.toList()
                scope.launch {
                    reading = withContext(Dispatchers.IO) { read(context, access, method, card, notices) { music.isProjection?.invoke(it) == true } }
                    busy = false
                }
            }
        }, Modifier.fillMaxWidth(), primary = true)
        reading?.let { r ->
            VGap(10.dp)
            FiestaText(r.diag.verdict(), size = 15.sp, color = p.text)
            VGap(6.dp)
            for (line in r.lines) FiestaText(line, size = 12.sp, color = p.textMuted)
        }
    }
}

private fun read(
    context: Context,
    access: Boolean,
    method: String,
    card: String?,
    heard: List<Heard>,
    projection: (String) -> Boolean,
): Reading {
    val version = runCatching { context.packageManager.getPackageInfo(ZLINK, 0).versionName }.getOrNull()
    val all = if (!access) emptyList() else runCatching {
        context.getSystemService(MediaSessionManager::class.java)
            .getActiveSessions(ComponentName(context, NotificationService::class.java))
    }.getOrDefault(emptyList())
    val factory = runCatching { SystemSource.describe(context) }.getOrNull()
    val diag = MusicDiag(
        access = access,
        installed = version != null,
        sessions = all.filter { projection(it.packageName) }.map(::session),
        heardTitle = heard.any { it.titled },
        factorySource = factory != null,
    )
    val lines = buildList {
        add("Zlink: ${version?.let { "versão $it" } ?: "não encontrado como $ZLINK"}")
        add("Método da música: $method")
        card?.let { add("Cartão agora: $it") }
        if (access && all.isEmpty()) add("Sessões de mídia: nenhuma")
        for (c in all) {
            val s = session(c)
            add("Sessão ${c.packageName}: ${s.state}; título: ${s.title.ifBlank { "vazio" }}; artista: ${s.artist.ifBlank { "vazio" }}")
        }
        // O texto do aviso não aparece: pode ser uma ligação ou mensagem do celular.
        val notices = NotificationService.active().filter { projection(it.packageName) }
        for (n in notices) {
            val media = runCatching { n.notification.extras.containsKey("android.mediaSession") }.getOrDefault(false)
            add("Notificação ${n.packageName}: ${if (media) "de mídia" else "comum"}")
        }
        add("Avisos recebidos: ${if (heard.isEmpty()) "nenhum" else ""}")
        for (h in heard) add("  ${h.text}${if (h.titled) " → trouxe o nome da música" else ""}")
        add(factory ?: "Fonte própria da central (HCN): não existe")
    }
    return Reading(diag, lines)
}

private fun session(c: MediaController): MusicDiag.Session {
    val m = c.metadata
    return MusicDiag.Session(
        title = m?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
            ?: m?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE).orEmpty(),
        artist = m?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
        state = when (c.playbackState?.state) {
            null -> "sem estado"
            PlaybackState.STATE_PLAYING -> "tocando"
            PlaybackState.STATE_PAUSED -> "pausada"
            else -> "estado ${c.playbackState?.state}"
        },
    )
}
