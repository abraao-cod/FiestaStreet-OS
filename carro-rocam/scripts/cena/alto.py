# Vista do alto da Oficina: junta q00..q23 e m00..m23 (giro.py com elevacao 30)
# em carro-rocam/alto.b64 e grava as posicoes em fiesta/FiestaTopFrames.kt.
# Uso: alto.py <pasta dos renders> <repo>
import cv2,numpy as np,json,io,zipfile,base64,sys
from PIL import Image
SRC,REPO=sys.argv[1],sys.argv[2];N=24;GRIS=.612   # o mesmo "gris" do auto.json: a pintura do app divide por ele
def ler(k): return cv2.imread(f'{SRC}/{k}.png',-1).astype(np.float32)/65535
q=[ler(f'q{i:02d}') for i in range(N)];m=[ler(f'm{i:02d}') for i in range(N)];H,W=q[0].shape[:2]
# corta a sobra comum a todas, para o carro aparecer maior
u=np.max([a[...,3] for a in q],0)>.02;ys,xs=np.where(u);M=14
half=max(W/2-xs.min(),xs.max()-W/2)+M;x0,x1=max(0,int(W/2-half)),min(W,int(W/2+half));y0,y1=max(0,ys.min()-M),min(H,ys.max()+M+16);w,h=x1-x0,y1-y0
lum=[np.median(a[...,:3].mean(2)[(b[...,0]>.9)&(b[...,3]>.5)]) for a,b in zip(q,m)];ganho=min(1.35,GRIS*.86/float(np.mean(lum)))
def enc(a,k): b=io.BytesIO();Image.fromarray((np.clip(a,0,1)*255+.5).astype(np.uint8),'RGBA').save(b,'WEBP',quality=k,method=6);return b.getvalue()
out={}
for i in range(N):
    a=q[i][...,3];c=q[i][...,:3][...,::-1];c=1-np.clip(1-np.clip(c,0,None)*ganho,0,1)
    s=cv2.GaussianBlur(np.roll(a,9,0),(0,0),15)*.55;s[:3]=0;A=a+s*(1-a)          # sombra suave no piso
    rgb=np.where(A[...,None]>.003,c*a[...,None]/np.maximum(A[...,None],.003),0)
    p=np.clip(m[i][...,0],0,1)*(m[i][...,3]>.5)
    out[f'alto/{i:02d}.webp']=enc(np.dstack([rgb,A])[y0:y1,x0:x1],74)
    out[f'alto/{i:02d}-pintura.webp']=enc(np.dstack([np.ones((H,W,3),np.float32),p])[y0:y1,x0:x1],60)
b=io.BytesIO()
with zipfile.ZipFile(b,'w',zipfile.ZIP_DEFLATED) as z:
    for k in sorted(out): z.writestr(zipfile.ZipInfo(k,(2026,12,23,0,0,0)),out[k])
t=base64.b64encode(b.getvalue()).decode();open(REPO+'/carro-rocam/alto.b64','w').write('\n'.join(t[i:i+76] for i in range(0,len(t),76))+'\n')
fx=lambda x:(x*W-x0)/w;fy=lambda y:(y*H-y0)/h
num=lambda v:f'{v:.4f}f'
L=[];P=[]
for i in range(N):
    j=json.load(open(f'{SRC}/q{i:02d}.json'));v=[]
    for k in('farois','lanternas','pisca_f','pisca_t','zonas'):
        for x,y,o in j[k]: v+=[num(fx(x)),num(fy(y)),f'{o}f']
    L.append('    floatArrayOf('+', '.join(v)+'),')
    pl=j['tras'] or j['frente'];P.append('    floatArrayOf('+', '.join(f'{num(fx(x))}, {num(fy(y))}' for x,y in pl)+'),')
open(REPO+'/fiesta/FiestaTopFrames.kt','w').write(f'''package com.fiestastreetos.fiesta

// Gerado por carro-rocam/scripts/cena/alto.py: não editar à mão.

/** Altura / largura das imagens do alto. */
internal const val TOP_RATIO = {h/w:.5f}f

/** x, y (fração da imagem) e se está à vista: 2 faróis, 2 lanternas, 4 piscas e 8 peças. */
private val TOP_DATA = listOf(
'''+'\n'.join(L)+'''
)

internal val TOP_POINTS: List<CarPoints> = TOP_DATA.map { d ->
    val p = List(d.size / 3) { CarPoint(d[it * 3], d[it * 3 + 1], d[it * 3 + 2] > 0.5f) }
    CarPoints(headlights = p.subList(0, 2), taillights = p.subList(2, 4), blinkers = p.subList(4, 8), zones = p.subList(8, 16))
}

/** Cantos da placa em cada posição; vazio quando ela não aparece. */
internal val TOP_PLATES: List<FloatArray> = listOf(
'''+'\n'.join(P)+'''
)
''')
print('imagem',w,h,'ganho',round(ganho,2),'b64',len(t))
