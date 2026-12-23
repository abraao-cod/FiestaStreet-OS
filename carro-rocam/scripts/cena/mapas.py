# Mapas vetoriais por vista. Canais: cor (sRGB) e mat: B=tinta G=vidro/lente R=altura(relevo)
import cv2,numpy as np
from casco import RX,RZ,RY,RZ2,FZ,FPY,FPZ
import os;A=os.environ['GIRO_ANTIGO']+'/'
P=1000
class V:
    def __init__(s,u0,u1,v0,v1):
        s.u0,s.v1=u0,v1;s.w=int((u1-u0)*P);s.h=int((v1-v0)*P)
        s.cor=np.full((s.h,s.w,3),150,np.uint8);s.paint=np.full((s.h,s.w),255,np.uint8);s.gl=np.zeros((s.h,s.w),np.uint8);s.alt=np.full((s.h,s.w),128,np.uint8)
    def p(s,pts):return [np.round([[(u-s.u0)*P*8,(s.v1-v)*P*8] for u,v in pts]).astype(np.int32)]
    def fill(s,pts,cor=None,paint=0,gl=0,alt=None):
        q=s.p(pts)
        if cor is not None: cv2.fillPoly(s.cor,q,cor,cv2.LINE_AA,3);cv2.fillPoly(s.paint,q,paint,cv2.LINE_AA,3);cv2.fillPoly(s.gl,q,gl,cv2.LINE_AA,3)
        if alt is not None: cv2.fillPoly(s.alt,q,alt,cv2.LINE_AA,3)
    def seam(s,pts,w=4,closed=False,cor=(18,18,18)):
        q=s.p(pts);cv2.polylines(s.alt,q,closed,40,w+5,cv2.LINE_AA,3);cv2.polylines(s.cor,q,closed,cor,w,cv2.LINE_AA,3);cv2.polylines(s.paint,q,closed,0,w,cv2.LINE_AA,3)
    def line(s,pts,w,cor,paint=0,gl=0,closed=False):
        q=s.p(pts);cv2.polylines(s.cor,q,closed,cor,w,cv2.LINE_AA,3);cv2.polylines(s.paint,q,closed,paint,w,cv2.LINE_AA,3);cv2.polylines(s.gl,q,closed,gl,w,cv2.LINE_AA,3)
    def photo(s,img,mapa,pts,feather=2):            # cola um pedaco de foto dentro do poligono
        m=np.zeros((s.h,s.w),np.uint8);cv2.fillPoly(m,s.p(pts),255,cv2.LINE_AA,3);x,y,w,h=cv2.boundingRect(m)
        uu,vv=np.meshgrid(s.u0+(np.arange(x,x+w)+.5)/P,s.v1-(np.arange(y,y+h)+.5)/P);mx,my=mapa(uu,vv)
        t=cv2.remap(img,mx.astype(np.float32),my.astype(np.float32),cv2.INTER_LANCZOS4);b=cv2.GaussianBlur(t,(0,0),3);t=cv2.addWeighted(t,1.5,b,-.5,0)
        k=m[y:y+h,x:x+w,None]/255.;s.cor[y:y+h,x:x+w]=(s.cor[y:y+h,x:x+w]*(1-k)+t*k).astype(np.uint8)
    def save(s,n):
        a=cv2.GaussianBlur(s.alt,(0,0),2.2);cv2.imwrite(n+'_cor.png',s.cor);cv2.imwrite(n+'_mat.png',np.dstack([s.paint,s.gl,a]))
def curve(pts,n=14):                                 # catmull-rom
    p=np.array(pts,float);p=np.vstack([2*p[0]-p[1],p,2*p[-1]-p[-2]]);o=[]
    for i in range(1,len(p)-2):
        for t in np.linspace(0,1,n,endpoint=False):
            a,b,c,d=p[i-1:i+3];o.append(.5*((2*b)+(-a+c)*t+(2*a-5*b+4*c-d)*t*t+(-a+3*b-3*c+d)*t**3))
    return [tuple(q) for q in o]+[tuple(p[-2])]
BLK=(16,16,16);PLA=(34,33,32)
# ================= TRASEIRA (u=y, v=z). foto oficial 600x363
R=V(-.95,.95,.10,1.30);foto=cv2.imread(os.environ['FOTO_TRASEIRA'])
q=lambda l:[(float(RY(a)),float(RZ2(b))) for a,b in l]
mp=lambda u,v:(299-u*198,338-v*198)
mir=lambda l:[(598-a,b) for a,b in l]
# tampa
lid=[(178,117),(186,137),(202,178.5),(222,194.3),(375,194.3),(396,178.5),(412,137),(420,117)]
R.seam(q(lid),6)
# lanternas (contorno, lente fume com o miolo da foto)
lan=curve([(178.5,124),(168,130),(160,139),(155.5,150),(152.5,163),(150,179.5)])+[(200.5,179.5),(190,152),(181.5,131)]
for l in(lan,mir(lan)):
    R.fill(q(l),(46,46,48),0,255,alt=150);R.photo(foto,mp,q(l));R.seam(q(l),5,True)
# barra cromada/prata + emblema + recuo
R.fill(q([(230,128),(367,128),(362.5,146.5),(234.5,146.5)]),None,alt=200);R.seam(q([(230,128),(367,128),(362.5,146.5),(234.5,146.5)]),2,True,(70,70,72))
R.line(q([(231,129.5),(366,129.5)]),4,(235,235,235),255)
em=lambda rx,ry,cx=298.5,cy=139.5:[(cx+rx*np.cos(t),cy+ry*np.sin(t)) for t in np.linspace(0,2*np.pi,72)]
R.fill(q(em(16.5,7.4)),(225,225,225),0,255,alt=235);R.photo(foto,mp,q(em(15.8,6.9)))
R.fill(q([(236,147.5),(249,170),(256,177),(342,177),(349,170),(362,147.5)]),(120,120,122),255,0)
for x in(262,336): R.fill(q([(x-7,147.6),(x+7,147.6),(x+6,149.5),(x-6,149.5)]),(210,210,205),0,255)
# placa em branco: o texto entra no app
R.fill(q([(256.5,149.8),(341.5,149.8),(341.5,175.6),(256.5,175.6)]),(228,228,228),0,0,alt=170)
# chave, FIESTA, 1.6
R.fill(q(em(2.6,2.6,378.5,156.3)),(40,40,42),0,0);R.fill(q(em(1.7,1.7,378.5,156.3)),(190,190,190),0,255)
def letra(t,x,y,w,hh):
    im=np.zeros((160,900),np.uint8);cv2.putText(im,t,(10,120),cv2.FONT_HERSHEY_DUPLEX,3.4,255,9,cv2.LINE_AA);ys,xs=np.where(im>40);im=im[ys.min():ys.max()+1,xs.min():xs.max()+1]
    W,H=int(w/198*P),int(hh/198*P);im=cv2.resize(im,(W,H),interpolation=cv2.INTER_AREA);u,v=RY(x),RZ2(y);x0=int((-u-.95+1.9-.95+.95)*P) if 0 else None
    return im,W,H,u,v
# vista de tras: +y fica a esquerda, entao a imagem u cresce para a esquerda; escreve espelhado
for t,x,y,w,hh in(('FIESTA',193,132,31,4.6),('1.6',393.5,132.5,10,4.6)):
    im,W,H,u,v=letra(t,x,y,w,hh);im=im[:,::-1];xx=int((u-R.u0)*P)-W;yy=int((R.v1-v)*P);k=im[...,None]/255.
    R.cor[yy:yy+H,xx:xx+W]=(R.cor[yy:yy+H,xx:xx+W]*(1-k)+np.array([238,238,238])*k);R.paint[yy:yy+H,xx:xx+W]=(R.paint[yy:yy+H,xx:xx+W]*(1-im/255.));R.gl[yy:yy+H,xx:xx+W]=im;R.alt[yy:yy+H,xx:xx+W]=np.maximum(R.alt[yy:yy+H,xx:xx+W],128+(im*.4).astype(np.uint8))
# para-choque: vinco superior, canal, refletores
R.line(q([(158,200),(170,202.5),(300,203),(428,202.5),(440,200)]),0+2,(150,150,150),255)
can=[(166,250),(196,249.5),(206,254),(214,261.5),(384,261.5),(392,254),(402,249.5),(432,250)]
topo=[(200,250),(300,250),(398,250)]
for ln in([(172,249.5),(200,250.5),(207,255),(215,262),(299,262.5),(383,262),(391,255),(398,250.5),(426,249.5)],):
    cv2.polylines(R.alt,R.p(q(curve(ln))),False,70,9,cv2.LINE_AA,3)
for l in([(167.5,254.5),(192.5,254.5),(192,262),(168,262)],):
    for z in(l,mir(l)):
        c=np.mean(z,0);g=[tuple(c+(np.array(a)-c)*1.13) for a in z];R.fill(q(g),None,alt=80);R.fill(q(z),(28,20,120),0,255,alt=140);R.seam(q(z),2,True)
R.fill(q([(120,300),(150,293),(174,276.5),(300,274),(424,276.5),(448,293),(480,300),(480,345),(120,345)]),BLK,0,0)
R.save('tras')
# ================= LATERAL (u=x, v=z). contorno medido na foto lateral
L=V(-.05,4.30,.10,1.55);ft=cv2.imread(A+'00.webp',-1);al=ft[...,3:]/255.;ft=(ft[...,:3]*al+90*(1-al)).astype(np.uint8)
s=lambda l:[(float(RX(a)),float(RZ(b))) for a,b in l]
xs=np.linspace(127,1012,600);xr=RX(xs);ml=lambda u,v:(np.interp(u,xr,xs),469-v/.00456)
jan=curve([(292,215),(318,190),(345,170),(368,157.5),(400,153),(450,150.5),(520,150),(570,152),(615,158),(650,169),(700,194),(745,220),(786,256)])+[(786,266),(700,256),(530,247),(380,238),(312,237)]
L.fill(s(jan),(17,17,18),0,0,alt=95)
gl1=[(300,214.5)]+curve([(306,206),(326,187),(350,185)][:3])+[(342,235),(314,234)]
gl2=curve([(385,176),(390,166),(400,162),(450,158.5),(498,158.5)])+[(506,166),(513,242),(369,236)]
gl3=curve([(534,166),(540,160),(570,160.5),(610,167),(650,181),(690,202),(716,220)])+[(712,250),(548,244)]
for g in([(300,214),(326,188),(351,183),(341,236),(314,234.5)],gl2,gl3):
    L.fill(s(g),(40,38,36),0,255,alt=100)
# encostos/bancos visiveis pelo vidro
for c in((500,205),(690,215)):
    pass
L.line(s([(312,239.5),(380,240.5),(530,249.5),(700,258.5),(786,268)]),5,(24,24,24))
# portas
L.seam(s([(345,239),(338,262),(337,300),(341,318),(355,330)]+curve([(355,330),(376,352),(390,378),(400,394)])+[(536,395),(758,395)]),4)
L.seam(s([(516,152),(521,166),(531,247),(536,300),(535,395)]),4)
L.seam(s(curve([(752,225),(765,250),(769,300),(767,350),(758,395)])),4)
# macanetas
for x in(372,572):
    y=269 if x<500 else 281
    L.fill(s(em(17,9,x,y+1)),None,alt=70);L.fill(s([(x-25,y-5),(x+24,y-4),(x+25,y+4),(x-24,y+3)]),None,alt=225);L.line(s([(x-25,y-5),(x+24,y-4),(x+25,y+4),(x-24,y+3)]),2,(80,80,82),closed=True)
# para-choque traseiro / paralama
L.seam(s([(206,292),(236,322),(262,323)]),3);L.seam(s(curve([(238,326),(255,312),(285,302),(312,300),(345,306),(372,325),(392,360),(398,392)])),2,cor=(60,60,60))
L.seam(s(curve([(772,350),(785,330),(812,308),(850,299),(888,304),(915,322),(925,330)])),2,cor=(60,60,60));L.seam(s([(911,330),(945,300)]),3)
# lanterna lateral
ll=[(151,233),(160,240),(206,290.5),(204,292),(136,290),(140,262)]
L.fill(s(ll),(46,46,48),0,255,alt=150);L.photo(ft,ml,s(ll));L.seam(s(ll),4,True)
# farol lateral
lf=curve([(905,273),(935,281),(965,297),(985,315),(998,319)])+[(985,316),(950,302),(925,290)]
lf=curve([(905,273),(935,280),(962,293),(984,310),(997,319)])+[(985,316),(955,307),(935,296)]
L.fill(s(lf),(150,150,150),0,255,alt=145);L.photo(ft,ml,s(lf));L.seam(s(lf),3,True)
L.fill(s([(388,396),(775,398),(775,412),(388,410)]),None,alt=100)
# tampa do tanque (lado direito) entra so na lateral direita
L.save('lado')
# ================= FRENTE (u=y, v=z). foto 02
F=V(-.95,.95,.10,1.30);fr=cv2.imread(A+'02.webp',-1);al=fr[...,3:]/255.;fr=(fr[...,:3]*al+60*(1-al)).astype(np.uint8);K=456/1.70
f=lambda l:[((a-570)/K,float(FZ(b))) for a,b in l];mf=lambda u,v:(570+u*K,np.interp(-v,-np.array(FPZ),FPY));mr=lambda l:[(1140-a,b) for a,b in l]
F.seam(f([(455,318),(500,318),(570,317),(640,318),(685,318)]),4)
F.fill(f([(459,320),(570,318),(681,320),(681,331),(570,333),(459,331)]),PLA,0,0,alt=90)
fa=curve([(366,290),(362,310),(363,325),(385,336),(425,345),(440,341),(459,327)])+curve([(459,327),(435,303),(405,289),(385,285),(366,290)])
for l in(fa,mr(fa)): F.fill(f(l),(150,150,150),0,255,alt=150);F.photo(fr,mf,f(l));F.seam(f(l),4,True)
gd=[(424,411),(478,357),(662,357),(716,411),(682,441),(458,441)]
F.fill(f(gd),PLA,0,0);F.photo(fr,mf,f(gd));F.seam(f(gd),4,True)
F.fill(f([(516,365),(624,365),(624,400),(516,400)]),(228,228,228),0,0,alt=170)
F.fill(f(em(21.5,8.3,570,330)),(225,225,225),0,255,alt=225);F.photo(fr,mf,f(em(20.6,7.7,570,330)))
nb=[(361,386),(385,399),(420,425),(433,442),(405,441),(372,437)]
for l in(nb,mr(nb)): F.fill(f(l),BLK,0,0,alt=80);F.photo(fr,mf,f(l))
F.fill(f([(340,462),(800,462),(800,480),(340,480)]),BLK,0,0)
F.save('frente')
# ================= TOPO (u=x, v=-y)
T=V(-.05,4.30,-.95,.95)
def sym(l):return l+[(x,-y) for x,y in l[::-1]]
g=sym([(.515,0),(.50,.36)]+curve([(.505,.60),(.53,.675),(.58,.700)])+curve([(.62,.685),(.90,.595),(1.13,.525),(1.185,.44)])+[(1.20,0)])
g2=sym([(.545,0),(.53,.35)]+curve([(.535,.585),(.56,.645),(.605,.660)])+curve([(.64,.645),(.90,.560),(1.11,.495),(1.155,.41)])+[(1.17,0)])
T.fill(g,BLK,0,60,alt=95);T.fill(g2,(34,32,30),0,255,alt=100)
w=sym([(2.30,0),(2.32,.36)]+curve([(2.35,.49),(2.40,.545),(2.47,.565)])+curve([(2.80,.665),(3.05,.735),(3.10,.70),(3.17,.40)])+[(3.21,0)])
w2=sym([(2.335,0),(2.355,.35)]+curve([(2.385,.46),(2.43,.505),(2.50,.527)])+curve([(2.80,.62),(3.01,.69),(3.06,.655),(3.12,.38)])+[(3.155,0)])
T.fill(w,BLK,0,60,alt=95);T.fill(w2,(34,32,30),0,255,alt=100)
# interior pelo vidro traseiro: tampao, encostos, brake light; desembacador
T.fill([(.60,-.60),(.60,.60),(.80,.55),(.80,-.55)],(20,19,18),0,255)
for y in(-.34,.34): T.fill([(.90+.055*np.cos(a),y+.13*np.sin(a)) for a in np.linspace(0,6.28,40)],(23,22,21),0,255)
for k in range(13):
    x=.60+k*.041;y=.635-(x-.55)*.24;T.line([(x,-y),(x+.012,0),(x,y)],1,(52,50,48),0,255)
T.fill([(1.10,-.15),(1.10,.15),(1.145,.13),(1.145,-.13)],(24,18,40),0,255)
T.seam(sym(curve([(.115,.625),(.30,.665),(.46,.69),(.52,.70)]))[:0] or curve([(.10,.605),(.30,.655),(.44,.685),(.50,.70)]),5);T.seam(curve([(.10,-.605),(.30,-.655),(.44,-.685),(.50,-.70)]),5)
T.seam(curve([(3.20,.74),(3.5,.72),(3.8,.66),(4.02,.52),(4.09,.40)]),4);T.seam(curve([(3.20,-.74),(3.5,-.72),(3.8,-.66),(4.02,-.52),(4.09,-.40)]),4)
for s_ in(1,-1):
    T.seam([(1.15,s_*.548),(1.7,s_*.545),(2.40,s_*.560)],6,cor=(26,26,26))
    T.line([(3.35,s_*.40),(3.75,s_*.36),(4.05,s_*.27)],3,(150,150,150),255)
T.fill([(3.13,-.72),(3.17,0),(3.13,.72),(3.24,.70),(3.27,0),(3.24,-.70)],PLA,0,0,alt=90)
T.save('topo')
