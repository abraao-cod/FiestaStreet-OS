package com.fiestastreetos.fiesta

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Tela da câmera de ré em tela cheia.
 *
 * A câmera de ré já está instalada no Fiesta e, na multimídia Essgoo, a
 * imagem aparece sozinha ao engatar a ré (gatilho do sistema, pelo chicote).
 * O app não tem acesso ao sinal de vídeo CVBS da câmera, então esta tela é
 * o botão manual provisório combinado: abre a visão de ré e explica a
 * situação. O gatilho automático (abrir sozinho ao engatar a ré) depende de
 * confirmar como a Essgoo sinaliza a ré — teste no carro.
 *
 * @param showing true enquanto a visão de ré está aberta.
 * @param onToggle liga/desliga a visão de ré (manual, provisório).
 * @param close volta para a tela inicial.
 */
@Composable
fun FiestaReverseScreen(
    showing: Boolean,
    onToggle: (Boolean) -> Unit,
    close: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(16.dp),
    ) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            FiestaText("Câmera de ré", size = 24.sp, bold = true, color = Color.White)
            VGap(8.dp)
            if (showing) {
                // Moldura da imagem da câmera (o vídeo CVBS é do sistema).
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FiestaText(
                            "Visão de ré ligada (manual)",
                            size = 18.sp,
                            color = Color.White,
                            align = TextAlign.Center,
                        )
                        VGap(8.dp)
                        FiestaText(
                            "Na Essgoo, a imagem da câmera aparece sozinha ao engatar " +
                                "a ré. Se a imagem não aparecer, confira o chicote da " +
                                "câmera e o gatilho de ré da multimídia.",
                            size = 14.sp,
                            color = Color(0xFFAAAAAA),
                            align = TextAlign.Center,
                        )
                    }
                }
                FiestaButton("Desligar visão de ré", { onToggle(false) }, Modifier, danger = true)
            } else {
                FiestaText(
                    "Engate a ré: a imagem aparece sozinha na multimídia.\n" +
                        "Use o botão abaixo para abrir a visão manualmente.",
                    size = 15.sp,
                    color = Color(0xFFAAAAAA),
                    align = TextAlign.Center,
                )
                VGap(16.dp)
                FiestaButton("Ligar visão de ré", { onToggle(true) }, Modifier, primary = true)
            }
            VGap(12.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FiestaButton("Voltar", close, Modifier)
            }
        }
    }
}
