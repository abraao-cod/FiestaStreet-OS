#!/usr/bin/env python3
"""Monta o pacote LiteDash do Fiesta Rocam a partir dos renders de estúdio.

Uso: PYTHONPATH=<libs com opencv> python3 montar-pacote.py [quadro00 ... quadro07]
Sem argumentos usa os renders padrão em ../renders/ (ordem do giro:
00 perfil frente p/ direita, 01 3/4 frente direita, 02 frente,
03 3/4 frente esquerda [repouso], 04 perfil frente p/ esquerda,
05 3/4 trás, 06 trás, 07 3/4 trás).

Saída em ../pacote/: giro/NN.webp (fundo transparente), NN-pintura.webp,
NN-sombra.webp, NN-reflejo.webp, auto.json, miniatura.webp e
luzes.json (posições de farol/lanterna medidas, camada nossa).
Folhas de contato claro/escuro em ../../docs/preview-popkamaps/.

Recorte (v2, 20/12/2026): GrabCut semeado pela prata clara da
carroceria. O flood-fill antigo comia a traseira do perfil (lanterna
escura encostando no fundo), vazava barras cinzas do piso pelo
preenchimento de vãos horizontais e deixava o pneu oposto como
meia-lua solta. Aqui: maior componente (carroceria) + componentes
vizinhos dentro da caixa dela (vidros, aros, espelhos), fechamento
leve, buracos internos preenchidos, elipse de pneu ao redor de cada
aro revelando os pixels originais do render, pneu oposto pequeno sob
o para-choque nos 3/4 e pneus sob os cantos na frente/trás.
Todos os quadros alinhados pelo chão (base dos pneus em y=472) e
centrados, pra sombra/reflexo encostarem no carro sem flutuar.

Requer opencv-python-headless (pip install opencv-python-headless).
"""
import json, sys
from pathlib import Path
import numpy as np
import cv2
from PIL import Image, ImageFilter, ImageDraw

BASE = Path(__file__).resolve().parent.parent
OUT = BASE / "pacote"
GIRO = OUT / "giro"
W, H = 1140, 600
GROUND = 472

DEFAULT_FRAMES = [
    "media-generation-quadro-00-perfil-lateral-direi-0-79d9f551-300e-437f-91c6-f655cec20d10.webp",
    "media-generation-quadro-01-tres-quartos-frente-0-c4cd33a6-fa72-450b-831c-2407a5908807.webp",
    "media-generation-quadro-02-frente-exata-photore-0-39cce9ee-8b1e-49fc-8012-3f57b0d77e1e.webp",
    "media-generation-photorealistic-studio-render-w-0-c5375db3-70ff-4c9c-868b-fdb79aa1cb97.webp",
    "media-generation-quadro-04-perfil-lateral-esque-0-b994aea9-9988-4a03-92d9-ff10d6a9f6dd.webp",
    "media-generation-photorealistic-studio-render-w-0-f5067073-a2b5-4e95-8986-f8ecd80096c0.webp",
    "media-generation-photorealistic-studio-render-w-0-8af7e98f-f6f5-437c-977a-7b22f731f829.webp",
    "media-generation-photorealistic-studio-render-w-0-0cad99d8-d3aa-4aa8-a303-3814c1d0d768.webp",
]

# Posições de farol/lanterna medidas nos renders (quadro 1140x600
# antes do alinhamento pelo chão); o script desloca junto com o carro.
LUZES = {
    0: {"angulo": "perfil, frente p/ direita", "farois": [[0.838, 0.524]], "lanternas": [[0.144, 0.474]]},
    1: {"angulo": "3/4 frente direita", "farois": [[0.644, 0.523], [0.821, 0.521]], "lanternas": [[0.172, 0.468]]},
    2: {"angulo": "frente", "farois": [[0.361, 0.518], [0.641, 0.518]], "lanternas": []},
    3: {"angulo": "3/4 frente esquerda (repouso)", "farois": [[0.354, 0.527], [0.18, 0.528]], "lanternas": [[0.829, 0.468]]},
    4: {"angulo": "perfil, frente p/ esquerda", "farois": [[0.166, 0.525]], "lanternas": [[0.852, 0.465]]},
    5: {"angulo": "3/4 trás direita", "farois": [[0.17, 0.535]], "lanternas": [[0.592, 0.478], [0.818, 0.452]]},
    6: {"angulo": "trás", "farois": [], "lanternas": [[0.362, 0.458], [0.637, 0.458]]},
    7: {"angulo": "3/4 trás esquerda", "farois": [[0.829, 0.502]], "lanternas": [[0.339, 0.465], [0.167, 0.458]]},
}

def load_frame(path):
    return np.array(Image.open(path).convert("RGB").resize((W, H), Image.LANCZOS))

def cutout(im, frame_index):
    """Alpha do carro via GrabCut semeado; devolve (RGBA PIL, dx, dy)."""
    mx = im.max(2).astype(int)
    mask = np.full(mx.shape, cv2.GC_PR_BGD, np.uint8)
    mask[mx > 95] = cv2.GC_PR_FGD
    mask[mx > 150] = cv2.GC_FGD
    mask[:25, :] = cv2.GC_BGD; mask[-15:, :] = cv2.GC_BGD
    mask[:, :15] = cv2.GC_BGD; mask[:, -15:] = cv2.GC_BGD
    bgd = np.zeros((1, 65), np.float64); fgd = np.zeros((1, 65), np.float64)
    cv2.grabCut(cv2.cvtColor(im, cv2.COLOR_RGB2BGR), mask, None,
                bgd, fgd, 5, cv2.GC_INIT_WITH_MASK)
    m = np.where((mask == 2) | (mask == 0), 0, 255).astype("uint8")
    n, lab, stats, _ = cv2.connectedComponentsWithStats((m > 0).astype("uint8"), 8)
    k = 1 + int(np.argmax(stats[1:, cv2.CC_STAT_AREA]))
    bx, by, bw, bh, _ = [int(v) for v in stats[k]]
    keep = np.zeros_like(m)
    rims = []
    for j in range(1, n):
        x, y, w, h, a = [int(v) for v in stats[j]]
        if j == k:
            keep[lab == j] = 255
            continue
        if a < 250 or (w > 420 and h < 30):
            continue  # ruído ou filete de piso/reflexo
        if x + w < bx - 15 or x > bx + bw + 15 or y > by + bh - 8 or y + h < by - 5:
            continue  # fora da caixa da carroceria
        keep[lab == j] = 255
        if y > 340 and 35 < w < 110 and 35 < h < 120:
            rims.append((x, y, w, h))
    m = cv2.morphologyEx(keep, cv2.MORPH_CLOSE, np.ones((7, 7), np.uint8))
    # buracos internos (vidros, grade) preenchidos
    ff = m.copy(); flood = np.zeros((H + 2, W + 2), np.uint8)
    cv2.floodFill(ff, flood, (0, 0), 128)
    m = np.where(ff == 128, 0, 255).astype("uint8")
    # pneu ao redor de cada aro, revelando os pixels originais
    ground = by + bh
    for x, y, w, h in rims:
        cx, cy = x + w // 2, y + h // 2
        cv2.ellipse(m, (cx, cy), (int(w * 0.78), int(h * 0.78)),
                    0, 0, 360, 255, -1)
        ground = max(ground, cy + int(h * 0.78))
    # pneu do lado oposto sob o para-choque nos 3/4: segmento pequeno,
    # base um pouco acima do chão das rodas visíveis (perspectiva)
    # centros medidos nos renders: o pneu oposto encosta no para-choque
    oposto = {1: ((865, 445), (56, 47)), 3: ((275, 445), (56, 47)),
              5: ((815, 442), (40, 47)), 7: ((325, 442), (40, 47))}
    if frame_index in oposto:
        centro, eixos = oposto[frame_index]
        cv2.ellipse(m, centro, eixos, 0, 0, 360, 255, -1)
    # frente/trás: pneus sob os cantos do para-choque
    if frame_index in (2, 6):
        for tx in (bx + 26, bx + bw - 26):
            cv2.ellipse(m, (tx, ground - 30), (27, 34), 0, 0, 360, 255, -1)
        ground = ground + 4
    m = cv2.GaussianBlur(m, (0, 0), 0.8)
    car = Image.fromarray(np.dstack([im, m]).astype("uint8"), "RGBA")
    # alinha pelo chão e centra na caixa
    bbox = car.getchannel("A").getbbox()
    dx = (W - (bbox[2] - bbox[0])) // 2 - bbox[0]
    dy = GROUND - bbox[3]
    aligned = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    aligned.alpha_composite(car, (dx, dy))
    return aligned, dx, dy

def paint_mask(car):
    rgb = np.array(car.convert("RGB")).astype(int)
    alpha = np.array(car.getchannel("A"))
    mx, mn = rgb.max(2), rgb.min(2)
    mask = np.where((alpha >= 200) & (mx > 105) & (mx - mn < 42), 255, 0).astype("uint8")
    out = Image.new("RGBA", car.size, (255, 255, 255, 0))
    m = Image.fromarray(mask).filter(ImageFilter.MedianFilter(5)).filter(ImageFilter.GaussianBlur(1.5))
    out.putalpha(m)
    return out

def shadow(car):
    bbox = car.getchannel("A").getbbox()
    sh = Image.new("RGBA", car.size, (0, 0, 0, 0))
    if bbox:
        ImageDraw.Draw(sh).ellipse(
            [bbox[0] + 14, GROUND - 20, bbox[2] - 14, GROUND + 14],
            fill=(0, 0, 0, 150))
    return sh.filter(ImageFilter.GaussianBlur(13))

def reflection(car):
    # espelho em torno da linha do chão, desvanecendo pra baixo
    flip = car.transpose(Image.FLIP_TOP_BOTTOM)
    out = Image.new("RGBA", car.size, (0, 0, 0, 0))
    out.alpha_composite(flip, (0, 2 * GROUND - H))
    alpha = np.array(out.getchannel("A")).astype(float) * 0.30
    fade = np.clip(1 - (np.arange(H) - GROUND) / 120.0, 0, 1)
    alpha *= fade[:, None]
    out.putalpha(Image.fromarray(alpha.astype("uint8")))
    return out

def main():
    frames = sys.argv[1:] or [str(BASE / "renders" / f) for f in DEFAULT_FRAMES]
    assert len(frames) == 8, "esperados 8 quadros"
    GIRO.mkdir(parents=True, exist_ok=True)
    piso, luzes = {}, {}
    for i, path in enumerate(frames):
        car, dx, dy = cutout(load_frame(path), i)
        name = f"{i:02d}"
        car.save(GIRO / f"{name}.webp", quality=88)
        paint_mask(car).save(GIRO / f"{name}-pintura.webp", quality=88)
        shadow(car).save(GIRO / f"{name}-sombra.webp", quality=80)
        reflection(car).save(GIRO / f"{name}-reflejo.webp", quality=80)
        piso[f"giro/{name}"] = [0.0, 0.0, 1.0, round(H / W, 4)]
        luz = dict(LUZES[i])
        for campo in ("farois", "lanternas"):
            luz[campo] = [[round(x + dx / W, 3), round(y + dy / H, 3)]
                          for x, y in luz[campo]]
        luzes[name] = luz
        print(name, Path(path).name, "deslocamento", dx, dy)
    auto = {
        "id": "ford-fiesta-rocam-sedan-2014",
        "nombre": "Fiesta Rocam Sedan",
        "marca": "Ford",
        "anio": 2014,
        "autor": "FiestaStreet-OS (renders gerados das fotos do dono)",
        "licencia": "Uso pessoal",
        "fuente": "fotos do carro + geração de imagem",
        "gris": 0.55,
        "giro": 8,
        "piso": piso,
    }
    (OUT / "auto.json").write_text(json.dumps(auto, ensure_ascii=False, indent=2))
    (OUT / "luzes.json").write_text(json.dumps({
        "nota": "Posições normalizadas (x,y em 0..1 sobre o quadro 1140x600) "
                "de farol e lanterna por quadro, medidas nos renders e "
                "deslocadas junto com o alinhamento pelo chão (base dos "
                "pneus em y=472). O código mapeia pra caixa real do quadro.",
        "quadros": luzes}, ensure_ascii=False, indent=1))
    thumb = Image.open(GIRO / "03.webp").convert("RGBA")
    thumb.thumbnail((480, 480), Image.LANCZOS)
    thumb.save(OUT / "miniatura.webp", quality=85)
    # folhas de contato claro/escuro, com sombra+reflexo, pra validação
    docs = BASE.parent / "docs" / "preview-popkamaps"
    docs.mkdir(parents=True, exist_ok=True)
    for bg, nome in [((240, 240, 242), "claro"), ((18, 18, 22), "escuro")]:
        sheet = Image.new("RGB", (2280, 1260), bg)
        d = ImageDraw.Draw(sheet)
        for i in range(8):
            comp = Image.new("RGBA", (W, H), (0, 0, 0, 0))
            for suf in ("-reflejo", "-sombra", ""):
                comp.alpha_composite(
                    Image.open(GIRO / f"{i:02d}{suf}.webp").convert("RGBA"))
            comp.thumbnail((550, 290), Image.LANCZOS)
            x, y = (i % 4) * 570 + 10, (i // 4) * 630 + 50
            sheet.paste(comp, (x, y), comp)
            d.text((x + 8, y - 28), f"quadro {i:02d}",
                   fill=(200, 30, 30) if nome == "claro" else (255, 120, 120))
        sheet.save(docs / f"folha-contato-rocam-{nome}.png")
    print("pacote em", OUT)

if __name__ == "__main__":
    main()
