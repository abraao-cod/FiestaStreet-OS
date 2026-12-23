# Camadas das paisagens (neutra, serra, neon): pista, farol, carro e rodas por camera; fachadas e pinheiros.
import cv2,numpy as np,math,json,os,sys,ceu
O=sys.argv[1]+'/';AQ=os.path.dirname(os.path.abspath(__file__))
src=open(AQ+'/compoe.py').read();exec(src[src.index('CAMS='):src.index('rd=lambda')]);exec(src[src.index('lin=lambda'):src.index('bl=lambda')]);exec(src[src.index('def road_mask'):src.index('res={}')])
NOME=dict(estudio='neutra',serra='serra',cidade='neon');COR=dict(estudio=(.93,.93,.93),serra=(.80,.90,.98));FEIXE=dict(estudio=.55,serra=.22,cidade=.50);D=dict(estudio=55,serra=150,cidade=130)
M=json.load(open('medidas.json'))
def sv(p,im,q): os.makedirs(os.path.dirname(O+p),exist_ok=True);cv2.imwrite(O+p+'.webp',(np.clip(im,0,1)*255+.5).astype(np.uint8),[cv2.IMWRITE_WEBP_QUALITY,q])
for p in(sys.argv[2:] or NOME):
  for c,cam in CAMS.items():
    b=cv2.imread(f'f/{p}-{c}-base.png',-1).astype(np.float32)/65535;H,W=b.shape[:2];A,E=ceu.raio(p,cam,W,H);fundo=ceu.F[p](A,np.maximum(E,.02)).astype(np.float32)
    a=b[...,3:];l=lin(b[...,:3]/np.maximum(a,1e-3));X,Y,g=chao(cam,W,H);dist=np.hypot(X-cam[0],Y-cam[4])
    hz=cv2.GaussianBlur(ceu.F[p](A,np.full_like(E,.35)).astype(np.float32),(0,0),36)*dict(serra=.80,cidade=.45).get(p,1)
    k=(1-np.exp(-(dist/D[p])**1.5))[...,None]*(.8 if p=='serra' else 1);k=np.where(g[...,None]>0,k,1);l=l*(1-k)+hz*k
    if p=='serra': l=np.where((((E<0)&(E>-.45))|((b[...,3]<.98)&(E<0)))[...,None],hz,l)
    a=np.where(E[...,None]<-.02,1,a);im=l*a+fundo*(1-a)
    if p!='cidade':                                      # linhas de borda
        fy=np.abs(np.gradient(Y,axis=1))+np.abs(np.gradient(Y,axis=0))
        for y in(3.78,-3.08): w=np.clip((.06-np.abs(Y-y))/np.maximum(fy,.01)+.5,0,1)*np.minimum(1,.12/np.maximum(fy,.02))*g*np.exp(-dist/140)*dict(estudio=.30,serra=.62)[p];im=im*(1-w[...,None])+w[...,None]*lin(np.float32(COR[p]))*.8
    rm=road_mask(cam,W,H);I,Q=facho(X,Y);q=np.dstack([.60+.20*Q,.86+.07*Q,np.ones_like(Q)]).astype(np.float32);tx=np.clip(l/np.maximum(cv2.GaussianBlur(l,(0,0),5),1e-4),.6,1.5)
    L=(I[...,None]*q*FEIXE[p]*tx*(rm+.10*(1-rm)*g[...,None])).astype(np.float32);L=L/(1+.3*L);im=np.clip(im,0,1).astype(np.float32);s0=srgb(im)
    dz=np.random.default_rng(1).normal(0,.6/255,(H,W))[...,None];n=NOME[p]
    sv(f'{n}/{c}/pista',s0+dz,90);sv(f'{n}/{c}/farol',np.clip(srgb(np.clip(im+L,0,1))-s0,0,1)+dz*(L>.002),88)
    if p=='estudio': continue
    q=cv2.imread(f'f/{p}-{c}-carro.png',-1).astype(np.float32)/65535;K=q.shape[0];x,y,w,h=[round(v*K) for v in M[c]['car']];q=q[y:y+h,x:x+w];q=np.dstack([np.clip(q[...,:3]/np.maximum(q[...,3:],1e-3)*(q[...,3:]>.002),0,1),q[...,3]]) if q[...,:3].max()<=0 else q
    sv(f'{n}/{c}/carro',q,93)
    if c=='lateral':                                     # rodas em giro na luz desta paisagem
        r=cv2.imread(O+'lateral/rodas.webp',-1).astype(np.float32)/255;m=r[...,3]>.5;_,lb=cv2.connectedComponents(m.astype(np.uint8))
        for i in range(1,lb.max()+1): z=lb==i;zz=cv2.dilate(z.astype(np.uint8),np.ones((5,5)))>0;r[zz,:3]=np.clip(r[zz,:3]*(q[z][:,:3].mean(0)/np.maximum(r[z][:,:3].mean(0),1e-3)),0,1)
        sv(f'{n}/{c}/rodas',r,90)
def fachada(seed):
    r=np.random.default_rng(seed);im=np.full((384,224,3),(38,16,26),np.uint8);im=(im*r.uniform(.8,1.5)).clip(0,255).astype(np.uint8);pal=[(255,215,60),(225,70,215),(120,190,255),(200,120,250)];p=pal[seed%4];q=pal[(seed+1)%4];nx=r.integers(5,8);ny=r.integers(10,15)
    for i in range(nx):
        for j in range(ny):
            x=int((i+.2)*224/nx);y=int((j+.25)*320/ny)+8;c=np.array(p)*r.uniform(.45,.95) if r.random()>.55 else np.array((60,30,42));cv2.rectangle(im,(x,y),(x+int(224/nx*.6),y+int(320/ny*.5)),tuple(int(v) for v in c),-1)
    cv2.rectangle(im,(8,338),(216,376),tuple(int(v*.75) for v in q),-1);[cv2.line(im,(8+k*30,338),(8+k*30,376),(30,14,24),4) for k in range(8)]
    g=np.ones((384,1,1),np.float32);g[338:]=np.linspace(.85,.32,46)[:,None,None];im=(im*g).astype(np.uint8);cv2.line(im,(0,330),(224,330),q,4);cv2.line(im,(0,3),(224,3),p,6)
    if seed%3==0: cv2.rectangle(im,(178,60),(204,220),q,5);[cv2.line(im,(184,80+k*24),(198,80+k*24),(255,240,255),5) for k in range(6)]
    return im
def pinheiro(seed):
    r=np.random.default_rng(seed);im=np.zeros((840,480),np.uint8);cv2.line(im,(240,830),(240,40),255,10)
    for k in range(420):
        u=k/420;y=40+u*690;w=(10+186*u**.95)*r.uniform(.35,1.05)*(1 if u<.86 else 1-(u-.86)*2.6)
        for s in(-1,1): cv2.line(im,(240,int(y)),(int(240+s*w),int(y+w*r.uniform(.18,.46))),255,int(3+7*u),cv2.LINE_AA)
    return cv2.resize(cv2.GaussianBlur(im,(0,0),1.6),(240,420),interpolation=cv2.INTER_AREA)
for k in range(8): sv(f'neon/fachada-{k}',fachada(k)/255.,88)
for k in range(4): m=pinheiro(k)/255.;sv(f'serra/pinheiro-{k}',np.dstack([np.ones((420,240,3)),m]),85)
for k in range(8):                                       # reflexo no asfalto molhado: fachada borrada, sem bordas, mais fraca no alto
    f=cv2.resize(fachada(k).astype(np.float32)/255,(112,192),interpolation=cv2.INTER_AREA);f=cv2.GaussianBlur(f,(0,0),sigmaX=5,sigmaY=15,borderType=cv2.BORDER_CONSTANT)
    u=np.clip(np.minimum(np.arange(112)+.5,111.5-np.arange(112))/24,0,1);v=np.clip((np.arange(192)+.5)/192,0,1);f=f*(u*u*(3-2*u))[None,:,None]*(v**.8)[:,None,None]*1.25;sv(f'neon/espelho-{k}',f,85)
