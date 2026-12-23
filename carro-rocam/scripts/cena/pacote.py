# Monta carro-rocam/pacote.b64 a partir dos 8 renders (q0..q7, m0..m7 e json).
import cv2,numpy as np,json,io,zipfile,base64,sys
from PIL import Image,ImageDraw,ImageFilter
SRC,DST=sys.argv[1],sys.argv[2];W,H,G=1140,600,472
old=zipfile.ZipFile(io.BytesIO(base64.b64decode(open(DST).read())));names=old.namelist();auto=json.loads(old.read([n for n in names if n.endswith('auto.json')][0]));pre=[n for n in names if n.endswith('auto.json')][0][:-9]
out={};luz={};lum=[];meta={}
def enc(im,q): b=io.BytesIO();im.save(b,'WEBP',quality=q,method=6);return b.getvalue()
def mv(p,dy): return [[round(x,4),round(y+dy/H,4)] for x,y in p]
ANG=['perfil, frente p/ direita','3/4 frente direita','frente','3/4 frente esquerda (repouso)','perfil, frente p/ esquerda','3/4 trás direita','trás','3/4 trás esquerda']
VF,VT={0:[0],1:[0,1],2:[0,1],3:[0,1],4:[1],5:[],6:[],7:[]},{0:[1],1:[],2:[],3:[],4:[0],5:[0,1],6:[0,1],7:[0,1]}
for i in range(8):
    q=cv2.imread(f'{SRC}/q{i}.png',-1).astype(np.float32)/65535;m=cv2.imread(f'{SRC}/m{i}.png',-1).astype(np.float32)/65535
    dy=G-int(np.where(q[...,3]>.5)[0].max());sh=lambda a:cv2.warpAffine(a,np.float32([[1,0,0],[0,1,dy]]),(W,H),flags=cv2.INTER_NEAREST)
    q,m=sh(q),sh(m);a=q[...,3];rgb=np.clip(np.clip(q[...,:3],0,1)**1.12*1.03,0,1);rgb[a<.004]=0
    car=Image.fromarray((np.dstack([rgb[...,::-1],a])*255+.5).astype(np.uint8),'RGBA');n=f'{i:02d}'
    pa=np.clip(m[...,0],0,1)*(m[...,3]>.5);lum.append(np.median(rgb.mean(2)[pa>.9]))
    out[f'giro/{n}.webp']=enc(car,90);out[f'giro/{n}-pintura.webp']=enc(Image.fromarray((np.dstack([np.ones((H,W,3)),pa])*255+.5).astype(np.uint8),'RGBA'),85)
    bb=car.getchannel('A').point(lambda v:255 if v>90 else 0).getbbox();s=Image.new('RGBA',(W,H),(0,0,0,0));ImageDraw.Draw(s).ellipse([bb[0]+14,G-20,bb[2]-14,G+14],fill=(0,0,0,150));out[f'giro/{n}-sombra.webp']=enc(s.filter(ImageFilter.GaussianBlur(13)),80)
    r=Image.new('RGBA',(W,H),(0,0,0,0));r.alpha_composite(car.transpose(Image.FLIP_TOP_BOTTOM),(0,2*G-H));al=np.array(r.getchannel('A')).astype(float)*.30*np.clip(1-(np.arange(H)-G)/120.,0,1)[:,None];r.putalpha(Image.fromarray(al.astype('uint8')));out[f'giro/{n}-reflejo.webp']=enc(r,80)
    j=json.load(open(f'{SRC}/q{i}.json'));f,t=mv(j['farois'],dy),mv(j['lanternas'],dy);luz[n]=dict(angulo=ANG[i],farois=[f[k] for k in VF[i]],lanternas=[t[k] for k in VT[i]])
    meta[i]=dict(placa=mv(j['tras'],dy) if i in(5,6,7) else mv(j['frente'],dy) if i in(1,2,3) else [],**luz[n])
    if i==3: th=car.copy();th.thumbnail((480,480),Image.LANCZOS);out['miniatura.webp']=enc(th,85)
auto['gris']=round(float(np.mean(lum)),3);auto['autor']='FiestaStreet-OS (render 3D próprio)';auto['fuente']='modelo 3D nas medidas do carro, detalhes conferidos em fotos'
out['auto.json']=json.dumps(auto,ensure_ascii=False,indent=2).encode();out['luzes.json']=json.dumps(dict(nota='Posições normalizadas (0..1 no quadro 1140x600) calculadas pela câmera do render.',quadros=luz),ensure_ascii=False,indent=1).encode()
b=io.BytesIO()
with zipfile.ZipFile(b,'w',zipfile.ZIP_DEFLATED) as z:
    for k in sorted(out): z.writestr(zipfile.ZipInfo(pre+k,(2026,12,23,0,0,0)),out[k])
t=base64.b64encode(b.getvalue()).decode();open(DST,'w').write('\n'.join(t[i:i+76] for i in range(0,len(t),76))+'\n')
json.dump(meta,open(SRC+'/giro.json','w'));print(pre,sorted(set(k.split('/')[-1] for k in names))==sorted(set(k.split('/')[-1] for k in out)),len(t),auto['gris'],lum)
