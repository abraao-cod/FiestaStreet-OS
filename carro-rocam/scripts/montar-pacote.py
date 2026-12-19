#!/usr/bin/env python3
"""Monta o pacote LiteDash do Fiesta Rocam a partir dos renders de estúdio.

Uso: python3 montar-pacote.py quadro00.webp quadro01.webp ... quadro07.webp
(8 quadros, na ordem do giro: 00 perfil frente p/ direita, 01 3/4 frente
direita, 02 frente, 03 3/4 frente esquerda [repouso], 04 perfil frente
p/ esquerda, 05 3/4 trás direita, 06 trás, 07 3/4 trás esquerda.)

Saída em ../pacote/: giro/NN.webp (fundo transparente), NN-pintura.webp
(máscara), NN-sombra.webp, NN-reflejo.webp, auto.json, miniatura.webp
(480px) e luzes.json (posição de farol/lanterna por quadro, camada nossa).

Recorte: flood-fill a partir das bordas sobre o fundo escuro do estúdio,
com feather. Máscara de pintura: pixels claros e pouco saturados
(prata) dentro do carro, excluindo vidros/pneus escuros; é aproximação,
não máscara de render 3D — trocar a cor funciona, com resíduo possível
em rodas claras e faróis.
"""
import json, sys
from collections import deque
from pathlib import Path
from PIL import Image, ImageFilter, ImageDraw

BASE = Path(__file__).resolve().parent.parent
OUT = BASE / "pacote"
GIRO = OUT / "giro"
W, H = 1140, 600  # caixa 1,9

def load_frame(path):
    im = Image.open(path).convert("RGB")
    # encaixa na caixa 1,9 sem deformar, fundo escuro do estúdio
    scale = min(W / im.width, H / im.height)
    nw, nh = round(im.width * scale), round(im.height * scale)
    im = im.resize((nw, nh), Image.LANCZOS)
    canvas = Image.new("RGB", (W, H), (18, 18, 20))
    canvas.paste(im, ((W - nw) // 2, (H - nh) // 2))
    return canvas

def _components(mask, w, h):
    """Componentes conectados de mask (bytearray 0/1)."""
    seen = bytearray(w * h)
    comps = []
    for sy in range(h):
        for sx in range(w):
            i = sy * w + sx
            if not mask[i] or seen[i]:
                continue
            comp = []
            q = deque([(sx, sy)])
            seen[i] = 1
            while q:
                x, y = q.popleft()
                comp.append((x, y))
                for nx, ny in ((x-1, y), (x+1, y), (x, y-1), (x, y+1)):
                    if 0 <= nx < w and 0 <= ny < h and not seen[ny * w + nx] and mask[ny * w + nx]:
                        seen[ny * w + nx] = 1
                        q.append((nx, ny))
            comps.append(comp)
    return comps

def cutout(im, frame_index=None):
    """Alpha por flood-fill do fundo escuro, protegendo os pneus.

    O pneu preto encosta no fundo escuro do estúdio e o flood-fill o
    comia, sobrando só o aro claro. Correção: cada aro detectado ganha
    uma elipse de pneu ao redor (diâmetro ~1,55x o do aro, pixels
    originais do render); nos quadros de frente/trás, onde não há aro
    visível, entram dois blocos de pneu sob os cantos do para-choque.
    Nos três-quartos de frente (01/03), o pneu dianteiro do lado
    oposto — visível sob o para-choque, sem aro — ganha um bloco
    equivalente, revelando os pixels originais do render. No fim fica
    só o maior componente conectado, o que elimina as manchas de
    reflexo do piso.
    """
    px = im.load()
    w, h = im.size
    bg = bytearray(w * h)
    q = deque()
    for x in range(w):
        q.append((x, 0)); q.append((x, h - 1))
    for y in range(h):
        q.append((0, y)); q.append((w - 1, y))
    def dark(x, y):
        r, g, b = px[x, y]
        return max(r, g, b) < 70
    while q:
        x, y = q.popleft()
        i = y * w + x
        if bg[i] or not dark(x, y):
            continue
        bg[i] = 1
        if x > 0: q.append((x - 1, y))
        if x < w - 1: q.append((x + 1, y))
        if y > 0: q.append((x, y - 1))
        if y < h - 1: q.append((x, y + 1))
    fg = bytearray(0 if bg[i] else 1 for i in range(w * h))
    comps = _components(fg, w, h)
    comps.sort(key=len, reverse=True)
    body = comps[0]
    alpha = Image.new("L", (w, h), 0)
    ap = alpha.load()
    for x, y in body:
        ap[x, y] = 255
    draw = ImageDraw.Draw(alpha)
    # aros: componentes claros cercados pelo pneu escuro, na metade
    # inferior, tamanho de roda e formato aproximadamente quadrado
    rims = []
    for comp in comps[1:]:
        if len(comp) < 500:
            continue
        xs = [c[0] for c in comp]; ys = [c[1] for c in comp]
        bw, bh = max(xs) - min(xs), max(ys) - min(ys)
        if min(ys) < h * 0.48 or max(ys) > h * 0.88 or max(ys) < h * 0.62:
            continue
        if not (30 < bw < 190 and 30 < bh < 190 and 0.45 < bw / max(bh, 1) < 2.2):
            continue
        rims.append((min(xs), min(ys), max(xs), max(ys)))
    ground = 0
    for x0, y0, x1, y1 in rims:
        cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
        rx, ry = (x1 - x0) / 2 * 1.55, (y1 - y0) / 2 * 1.55
        draw.ellipse([cx - rx, cy - ry, cx + rx, cy + ry], fill=255)
        ground = max(ground, cy + ry)
    # repinta os aros por cima da elipse (já estão no alpha via elipse)
    xs = [c[0] for c in body]; ys = [c[1] for c in body]
    bx0, bx1, by1 = min(xs), max(xs), max(ys)
    # três-quartos de frente: pneu dianteiro do lado oposto sob o
    # para-choque (01: frente à direita; 03: frente à esquerda). Sem
    # aro visível, ele era comido pelo flood-fill. O bloco revela os
    # pixels originais; o topo fica escondido atrás do para-choque e
    # a base um pouco acima do chão das rodas visíveis (perspectiva).
    # Só calcula aqui; desenha depois do fechamento/preenchimento de
    # vãos, senão essas etapas alargam o segmento e revelam piso ao
    # lado do pneu.
    # A caixa do componente inicial inclui reflexos do piso e
    # deslocaria o pneu; a posição é calculada no desenho, a partir
    # da caixa já limpa do alpha.
    opposite_tire = frame_index in (1, 3) and bool(ground)
    # frente/trás: sem aro visível, pneus sob os cantos do para-choque
    if bx1 - bx0 < w * 0.62:
        tw = (bx1 - bx0) * 0.13
        for tx0 in (bx0 + 4, bx1 - 4 - tw):
            draw.rounded_rectangle(
                [tx0, by1 - 46, tx0 + tw, by1 + 30], radius=12, fill=255)
    # fechamento leve + preencher buracos internos (vidros)
    alpha = alpha.filter(ImageFilter.MaxFilter(35)).filter(ImageFilter.MinFilter(35))
    ap = alpha.load()
    outside = bytearray(w * h)
    q = deque()
    for x in range(w):
        q.append((x, 0)); q.append((x, h - 1))
    for y in range(h):
        q.append((0, y)); q.append((w - 1, y))
    while q:
        x, y = q.popleft()
        i = y * w + x
        if outside[i] or ap[x, y] > 0:
            continue
        outside[i] = 1
        if x > 0: q.append((x - 1, y))
        if x < w - 1: q.append((x + 1, y))
        if y > 0: q.append((x, y - 1))
        if y < h - 1: q.append((x, y + 1))
    for y in range(h):
        for x in range(w):
            if not outside[y * w + x]:
                ap[x, y] = 255
    # lanterna/farol escuros na borda: preenche vãos curtos entre
    # trechos sólidos da carroceria (ex.: triângulo da lanterna)
    ap = alpha.load()
    for y in range(int(h * 0.78)):
        xs = [x for x in range(w) if ap[x, y] > 0]
        if len(xs) < 40:
            continue
        solids = []
        start = prev = xs[0]
        for x in xs[1:]:
            if x - prev > 1:
                solids.append((start, prev)); start = x
            prev = x
        solids.append((start, prev))
        for (a0, a1), (b0, b1) in zip(solids, solids[1:]):
            if b1 - b0 > 30 and 0 < b0 - a1 <= 170:
                for x in range(a1, b0 + 1):
                    ap[x, y] = 255
    # remove filetes de reflexo do piso: pixels com corrida vertical
    # curta na parte baixa (linha fina), preservando pneus/carroceria
    ap = alpha.load()
    for x in range(w):
        y = int(h * 0.55)
        while y < h:
            if ap[x, y] > 0:
                y0 = y
                while y < h and ap[x, y] > 0:
                    y += 1
                if y - y0 < 16:
                    for yy in range(y0, y):
                        ap[x, yy] = 0
            else:
                y += 1
    # pneu dianteiro oposto (01/03): meia-elipse, segmento do pneu
    # sem os cantos de piso que um retângulo revelaria ao lado da
    # banda de rodagem; o topo encosta no para-choque, então entra
    # no maior componente logo abaixo
    if opposite_tire:
        ax0, _, ax1, _ = alpha.getbbox()
        bw = ax1 - ax0
        cx = ax1 - bw * 0.147 if frame_index == 1 else ax0 + bw * 0.147
        tw = bw * 0.14
        bottom = ground - 22
        ImageDraw.Draw(alpha).pieslice(
            [cx - tw / 2, bottom - 95, cx + tw / 2, bottom],
            start=0, end=180, fill=255)
        ap = alpha.load()
    # só o maior componente: manchas de piso/reflexo somem
    mask = bytearray(1 if ap[x, y] > 0 else 0 for y in range(h) for x in range(w))
    comps = _components(mask, w, h)
    comps.sort(key=len, reverse=True)
    alpha = Image.new("L", (w, h), 0)
    ap = alpha.load()
    for x, y in comps[0]:
        ap[x, y] = 255
    alpha = alpha.filter(ImageFilter.GaussianBlur(1.2))
    out = im.convert("RGBA")
    out.putalpha(alpha)
    return out

def paint_mask(car):
    """Prata claro pouco saturado = pintura (aproximação)."""
    rgb = car.convert("RGB"); alpha = car.getchannel("A")
    w, h = car.size
    mask = Image.new("L", (w, h), 0)
    rp, ap, mp = rgb.load(), alpha.load(), mask.load()
    for y in range(h):
        for x in range(w):
            if ap[x, y] < 200:
                continue
            r, g, b = rp[x, y]
            mx, mn = max(r, g, b), min(r, g, b)
            if mx > 105 and mx - mn < 42:
                mp[x, y] = 255
    mask = mask.filter(ImageFilter.MedianFilter(5)).filter(ImageFilter.GaussianBlur(1.5))
    out = Image.new("RGBA", (w, h), (255, 255, 255, 0))
    out.putalpha(mask)
    return out

def shadow(car):
    alpha = car.getchannel("A")
    bbox = alpha.getbbox()
    sh = Image.new("RGBA", car.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(sh)
    if bbox:
        x0, y0, x1, y1 = bbox
        d.ellipse([x0 + 10, y1 - 26, x1 - 10, y1 + 6], fill=(0, 0, 0, 150))
    return sh.filter(ImageFilter.GaussianBlur(14))

def reflection(car):
    flip = car.transpose(Image.FLIP_TOP_BOTTOM)
    alpha = flip.getchannel("A").point(lambda a: int(a * 0.28))
    # gradiente: some pra baixo
    grad = Image.linear_gradient("L").resize(car.size)
    alpha = Image.composite(alpha, Image.new("L", car.size, 0),
                            grad.point(lambda v: 255 - v))
    flip.putalpha(alpha)
    # encosta o reflexo embaixo do carro
    bbox = car.getchannel("A").getbbox()
    out = Image.new("RGBA", car.size, (0, 0, 0, 0))
    if bbox:
        out.alpha_composite(flip, (0, bbox[3] - (car.height - bbox[3])))
    return out

def main():
    frames = sys.argv[1:]
    assert len(frames) == 8, "esperados 8 quadros"
    GIRO.mkdir(parents=True, exist_ok=True)
    piso = {}
    for i, path in enumerate(frames):
        car = cutout(load_frame(path), frame_index=i)
        name = f"{i:02d}"
        car.save(GIRO / f"{name}.webp", quality=88)
        paint_mask(car).save(GIRO / f"{name}-pintura.webp", quality=88)
        # sombra/reflexo na mesma caixa do quadro: piso cobre a caixa toda
        shadow(car).save(GIRO / f"{name}-sombra.webp", quality=80)
        reflection(car).save(GIRO / f"{name}-reflejo.webp", quality=80)
        piso[f"giro/{name}"] = [0.0, 0.0, 1.0, round(H / W, 4)]
        print(name, path)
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
    # miniatura 480px do quadro de repouso (03)
    thumb = Image.open(GIRO / "03.webp").convert("RGBA")
    thumb.thumbnail((480, 480), Image.LANCZOS)
    thumb.save(OUT / "miniatura.webp", quality=85)
    # folha de contato dos 8 quadros sobre fundo azul (conferência)
    sheet = Image.new("RGB", (1140, 2400), (38, 64, 96))
    for i in range(8):
        car = Image.open(GIRO / f"{i:02d}.webp").convert("RGBA")
        car.thumbnail((550, 290), Image.LANCZOS)
        sheet.paste(car, ((i % 2) * 570 + 10, (i // 2) * 600 + 150), car)
    sheet.save(BASE / "renders" / "folha-contato-8-quadros.png")
    print("pacote em", OUT)

if __name__ == "__main__":
    main()
