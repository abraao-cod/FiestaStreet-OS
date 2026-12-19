package com.fiestastreetos.fiesta

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.BasicText

/**
 * Paleta e componentes visuais do FiestaStreet-OS.
 *
 * Dois temas: Tesla limpo (padrão, escuro minimalista, cinza claro) e
 * NFS (legado da v2, escuro e esportivo, laranja). Tudo desenhado com Compose básico,
 * sem depender dos componentes do LiteDash, para a UI do Fiesta ser
 * independente da base.
 */
data class FiestaPalette(
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val text: Color,
    val textMuted: Color,
    val accent: Color,
    val accentText: Color,
    val danger: Color,
    val warn: Color,
    val ok: Color,
    val jarvis: Color,
    val border: Color,
)

fun paletteFor(theme: FiestaTheme): FiestaPalette = when (theme) {
    FiestaTheme.NFS -> FiestaPalette(
        background = Color(0xFF0B0E13),
        surface = Color(0xFF151A22),
        surfaceHigh = Color(0xFF1E2530),
        text = Color(0xFFF2F4F7),
        textMuted = Color(0xFF9AA5B1),
        accent = Color(0xFFFF6B00),
        accentText = Color(0xFFFFFFFF),
        danger = Color(0xFFFF3B30),
        warn = Color(0xFFFFB020),
        ok = Color(0xFF34C759),
        jarvis = Color(0xFF35D0FF),
        border = Color(0xFF2A323E),
    )
    FiestaTheme.TESLA -> FiestaPalette(
        background = Color(0xFF101214),
        surface = Color(0xFF1A1D20),
        surfaceHigh = Color(0xFF23272B),
        text = Color(0xFFF5F5F5),
        textMuted = Color(0xFF9E9E9E),
        accent = Color(0xFFE8E8E8),
        accentText = Color(0xFF101214),
        danger = Color(0xFFFF5252),
        warn = Color(0xFFFFC107),
        ok = Color(0xFF4CAF50),
        jarvis = Color(0xFF90CAF9),
        border = Color(0xFF33373B),
    )
}

val LocalFiestaPalette = compositionLocalOf { paletteFor(FiestaThemes.DEFAULT) }

@Composable
fun FiestaTheme(theme: FiestaTheme, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalFiestaPalette provides paletteFor(theme)) {
        content()
    }
}

/** Texto simples (sem depender do Material3). */
@Composable
fun FiestaText(
    text: String,
    size: TextUnit = 16.sp,
    color: Color = LocalFiestaPalette.current.text,
    bold: Boolean = false,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
    modifier: Modifier = Modifier,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = androidx.compose.ui.text.TextStyle(
            color = color,
            fontSize = size,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            textAlign = align,
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Cartão com fundo, borda e cantos arredondados. */
@Composable
fun FiestaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalFiestaPalette.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(p.surface)
            .border(1.dp, p.border, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(12.dp),
        content = content,
    )
}

/** Botão retangular do Fiesta. */
@Composable
fun FiestaButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
) {
    val p = LocalFiestaPalette.current
    val bg = when {
        danger -> p.danger
        primary -> p.accent
        else -> p.surfaceHigh
    }
    val fg = when {
        danger -> Color.White
        primary -> p.accentText
        else -> p.text
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg.copy(alpha = if (enabled) 1f else 0.4f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        FiestaText(label, size = 15.sp, color = fg, bold = true, align = TextAlign.Center)
    }
}

/** Rótulo pequeno em caixa alta para seções. */
@Composable
fun FiestaLabel(text: String, modifier: Modifier = Modifier) {
    FiestaText(
        text = text.uppercase(),
        size = 11.sp,
        color = LocalFiestaPalette.current.textMuted,
        bold = true,
        modifier = modifier,
    )
}

/** Linha de dado: rótulo à esquerda, valor à direita. */
@Composable
fun FiestaDataRow(label: String, value: String, valueColor: Color? = null) {
    val p = LocalFiestaPalette.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        FiestaText(label, size = 14.sp, color = p.textMuted)
        FiestaText(value, size = 15.sp, color = valueColor ?: p.text, bold = true)
    }
}

/** Barra de progresso horizontal (ex.: nível do tanque). */
@Composable
fun FiestaBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp,
) {
    val p = LocalFiestaPalette.current
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(p.surfaceHigh),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(height)
                .clip(RoundedCornerShape(height / 2))
                .background(color),
        )
    }
}

/** Espaçadores rápidos. */
@Composable
fun RowScope.FSpacer(weight: Float = 1f) {
    Spacer(Modifier.weight(weight))
}

@Composable
fun ColumnScope.FSpacer(weight: Float = 1f) {
    Spacer(Modifier.weight(weight))
}

@Composable
fun HGap(w: Dp) {
    Spacer(Modifier.width(w))
}

@Composable
fun VGap(h: Dp) {
    Spacer(Modifier.height(h))
}
