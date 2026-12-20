#!/usr/bin/env python3
"""Gera os ícones do FiestaStreet-OS a partir do logo escolhido (opção 5:
mapa escuro, rota verde, seta branca — decisão do Abraão em 20/12/2026).

Uso (na raiz do repositório FiestaStreet-OS):
    python3 scripts/gerar-icone.py

Saídas:
  identidade/icones.b64 — zip em base64 (binário não sobe pelo conector
      do GitHub) com os recursos prontos pra decodificar em app/src/main/res/:
        mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.webp
        mipmap-{...}/ic_launcher_round.webp        (máscara circular)
        drawable-xxxhdpi/fiesta_launcher_foreground.png
            (adaptive icon: logo a 76% do quadro de 108dp, margem segura
            pra máscara redonda/squircle não cortar a seta)
        drawable/ic_launcher_foreground.xml        (bitmap do foreground)
        drawable/ic_launcher_monochrome.xml        (seta+rota em vetor,
            ícone temático do Android 13+)
        mipmap-anydpi-v26/ic_launcher{,_round}.xml (background da cor da
            moldura do logo, foreground e monochrome novos)
  docs/logo/folha-icone.png — prova de legibilidade: 48/72/96px sobre
      fundo claro e escuro + simulação de máscara adaptativa.

O apply-fiesta.py decodifica identidade/icones.b64 por cima do res/ do
LiteDash (mesmo padrão do carro-rocam/pacote.b64).
"""
import base64
import io
import pathlib
import zipfile

from PIL import Image, ImageDraw

ROOT = pathlib.Path(__file__).resolve().parent.parent
LOGO = ROOT / "docs/logo/media-generation-fiestastreet-logo-5-0-9323c172-5c87-44a7-bfeb-e8c1da83ac91.webp"
DENSITIES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
FOREGROUND_PX = 432          # 108dp em xxxhdpi
FOREGROUND_SCALE = 0.76      # margem segura do adaptive icon


def circle_masked(img: Image.Image, size: int) -> Image.Image:
    """Ícone redondo: logo recortado em círculo, fundo transparente."""
    base = img.resize((size, size), Image.LANCZOS).convert("RGBA")
    mask = Image.new("L", (size * 4, size * 4), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, size * 4, size * 4), fill=255)
    base.putalpha(mask.resize((size, size), Image.LANCZOS))
    return base


def adaptive_foreground(img: Image.Image) -> Image.Image:
    """Foreground do adaptive icon: logo a 76% centrado, transparente
    em volta (o background é a cor da moldura do logo)."""
    inner = round(FOREGROUND_PX * FOREGROUND_SCALE)
    canvas = Image.new("RGBA", (FOREGROUND_PX, FOREGROUND_PX), (0, 0, 0, 0))
    canvas.paste(img.resize((inner, inner), Image.LANCZOS).convert("RGBA"),
                 ((FOREGROUND_PX - inner) // 2, (FOREGROUND_PX - inner) // 2))
    return canvas


def main() -> int:
    logo = Image.open(LOGO).convert("RGB")
    assert logo.width == logo.height, "logo precisa ser quadrado"
    # Cor da moldura (canto do logo) = background do adaptive icon, pra
    # emendar sem faixa visível com o foreground.
    frame = logo.getpixel((8, 8))
    frame_hex = "#%02X%02X%02X" % frame
    print(f"gerar-icone: logo {logo.width}x{logo.height}, moldura {frame_hex}")

    files: dict[str, bytes] = {}

    def add(name: str, data: bytes) -> None:
        files[name] = data
        print(f"  {name} ({len(data)} bytes)")

    for density, size in DENSITIES.items():
        buf = io.BytesIO()
        logo.resize((size, size), Image.LANCZOS).save(buf, "WEBP", quality=92)
        add(f"mipmap-{density}/ic_launcher.webp", buf.getvalue())
        buf = io.BytesIO()
        circle_masked(logo, size).save(buf, "WEBP", quality=92)
        add(f"mipmap-{density}/ic_launcher_round.webp", buf.getvalue())

    buf = io.BytesIO()
    adaptive_foreground(logo).save(buf, "PNG", optimize=True)
    add("drawable-xxxhdpi/fiesta_launcher_foreground.png", buf.getvalue())

    add("drawable/ic_launcher_foreground.xml", (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        "<!-- FiestaStreet-OS: logo mapa+rota+seta (scripts/gerar-icone.py). -->\n"
        '<bitmap xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:src="@drawable/fiesta_launcher_foreground"\n'
        '    android:gravity="fill" />\n'
    ).encode())

    # Monocromático (ícone temático): seta branca + rota, vetor nosso
    # desenhado sobre as proporções do logo, dentro da zona segura.
    add("drawable/ic_launcher_monochrome.xml", (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        "<!-- FiestaStreet-OS: seta e rota do logo (scripts/gerar-icone.py). -->\n"
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="108dp" android:height="108dp"\n'
        '    android:viewportWidth="108" android:viewportHeight="108">\n'
        '    <path android:fillColor="#FF000000"\n'
        '        android:pathData="M54,20 L76,54 L54,45 L32,54 Z" />\n'
        '    <path android:strokeColor="#FF000000" android:strokeWidth="5"\n'
        '        android:strokeLineCap="round" android:fillColor="#00000000"\n'
        '        android:pathData="M54,45 C54,58 40,60 40,70 C40,80 54,78 54,90" />\n'
        "</vector>\n"
    ).encode())

    for name in ("ic_launcher", "ic_launcher_round"):
        add(f"mipmap-anydpi-v26/{name}.xml", (
            '<?xml version="1.0" encoding="utf-8"?>\n'
            '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
            f'    <background android:drawable="@color/fiesta_icon_bg" />\n'
            '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
            '    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />\n'
            "</adaptive-icon>\n"
        ).encode())

    # Cor do background (patch no colors.xml é do apply-fiesta.py; aqui
    # só registra o valor pra ele e pra conferência).
    (ROOT / "identidade").mkdir(exist_ok=True)
    (ROOT / "identidade" / "cor-fundo-icone.txt").write_text(frame_hex + "\n", encoding="utf-8")

    raw = io.BytesIO()
    with zipfile.ZipFile(raw, "w", zipfile.ZIP_DEFLATED) as zf:
        for name, data in sorted(files.items()):
            zf.writestr(name, data)
    b64_path = ROOT / "identidade" / "icones.b64"
    b64_path.write_text(base64.encodebytes(raw.getvalue()).decode(), encoding="utf-8")
    print(f"gerar-icone: {b64_path} ({b64_path.stat().st_size} bytes de texto, "
          f"zip de {len(raw.getvalue())} bytes)")

    # Folha de prova: legibilidade em tamanhos pequenos, claro e escuro,
    # mais a máscara adaptativa (círculo e squircle) sobre o foreground.
    sizes = [48, 72, 96]
    pad, label_h = 24, 28
    cell_w = max(sizes) + pad * 2
    sheet_w = cell_w * len(sizes)
    sheet_h = (max(sizes) + label_h + pad) * 2 + pad
    sheet = Image.new("RGB", (sheet_w, sheet_h), (255, 255, 255))
    draw = ImageDraw.Draw(sheet)
    fg = adaptive_foreground(logo)
    for row, bg in enumerate([(255, 255, 255), (18, 18, 24)]):
        y0 = pad + row * (max(sizes) + label_h + pad)
        draw.rectangle((0, y0 - pad // 2, sheet_w, y0 + max(sizes) + label_h + pad // 2), fill=bg)
        fg_color = (20, 20, 28) if row == 0 else (235, 235, 240)
        for col, size in enumerate(sizes):
            x0 = col * cell_w + (cell_w - size) // 2
            if col == 2:
                # Simulação adaptive: background + foreground mascarado em círculo.
                sim = Image.new("RGBA", (FOREGROUND_PX, FOREGROUND_PX), frame + (255,))
                sim.alpha_composite(fg)
                icon = circle_masked(sim.convert("RGB"), size)
            else:
                icon = logo.resize((size, size), Image.LANCZOS).convert("RGBA")
            sheet.paste(icon, (x0, y0), icon)
            label = f"{size}px" + (" circulo" if col == 2 else "")
            tw = draw.textlength(label)
            draw.text((col * cell_w + (cell_w - tw) / 2, y0 + max(sizes) + 6),
                      label, fill=fg_color)
    proof = ROOT / "docs/logo/folha-icone.png"
    sheet.save(proof)
    print(f"gerar-icone: prova em {proof} ({sheet.width}x{sheet.height})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
