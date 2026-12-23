# Modelo 3D do Fiesta Rocam e cena da estrada

Tudo sai de código: `casco.py` (forma), `mapas.py` (detalhes por vista),
`carro.py` (carro completo: rodas, pneus, placas, pintura), `cena.py`
(estrada nas três câmeras) e `giro.py` (8 ângulos do pacote).

Precisa de `bpy` (Blender), `scikit-image`, `scipy`, `Pillow` e
`opencv-python-headless`. Rodar numa pasta de trabalho vazia, com os PNG de
`mapas/` copiados para ela (já prontos; `mapas.py` só é preciso para
redesenhar os detalhes e depende das fotos de referência, que não estão no
repositório).

1. `python3 casco.py`
2. Para `CAM=alta`, `CAM=persegue` e `CAM=lateral`:
   `cena.py base|farol|lanterna 20 75 $PWD/$CAM-<modo>.png`,
   `cena.py carro 56 120 ...`, `carro_luz|carro_freio 16 120 ...`,
   `carro_mask 6 120 ...` e `reflexo0..7 14 100 $PWD/$CAM-r<n>.png`.
   Só na `lateral`, também `carro_giro0..7 14 120 $PWD/$CAM-w<n>.png` (rodas)
3. `compoe.py <repo>/fiesta-cena` grava as camadas e `medidas.json`
   (números usados em `FiestaRoadScene.kt`).
4. Ângulos 270 315 0 45 90 135 180 225, com i de 0 a 7:
   `giro.py <ang> 28 1140 $PWD/q<i>.png normal 6 $PWD/q<i>.json` e
   `giro.py <ang> 6 1140 $PWD/m<i>.png mascara 6`
5. `pacote.py . <repo>/carro-rocam/pacote.b64` (posições em `giro.json`,
   usadas em `FiestaCarModel.kt`).

## Vista do alto (Oficina)

24 posições, com faróis e lanternas acesos. Para i de 00 a 23 e ângulo
`(270 + 15·i) % 360`: `giro.py <ang> 40 960 $PWD/q<i>.png normal 30 $PWD/q<i>.json`
e `giro.py <ang> 6 960 $PWD/m<i>.png mascara 30`. Depois
`alto.py . <repo>` grava `carro-rocam/alto.b64` e `fiesta/FiestaTopFrames.kt`.

## Paisagens (neutra, serra, neon)

`ceu.py` tem o céu de cada uma; `cena_p.py` é a cena com `PAIS=estudio|serra|cidade`.
Para cada `PAIS` e `CAM`, na pasta `f/`:
`cena_p.py base 32 75 $PWD/f/$PAIS-$CAM-base.png` e, menos no `estudio`,
`cena_p.py carro 48 120 $PWD/f/$PAIS-$CAM-carro.png`. Depois
`compoe_p.py <repo>/fiesta-cena` (usa `medidas.json` e as rodas da etapa 3).
As cores e o que passa pelo carro ficam em `FiestaRoadScenery.kt`.

A placa fica em branco nos renders: o app desenha o texto.
