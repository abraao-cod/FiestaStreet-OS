# Junta os renders nas camadas do app e mede recorte do carro e placa.
import cv2,numpy as np,math,json,os,sys
O=sys.argv[1]+'/'
CAMS=dict(alta=(-4.5,3.5,19.5,1.05,0,0),persegue=(-5.3,1.45,5.8,1.45,0,0),lateral=(-4.3,1.85,9.3,1.38,3.2,-27))  # x, z, inclinacao, foco, y, giro
rd=lambda f:cv2.imread(f+'.png',-1).astype(np.float32)/65535
lin=lambda s:np.where(s<=.04045,s/12.92,((s+.055)/1.055)**2.4).astype(np.float32);srgb=lambda l:np.where(l<=.0031308,l*12.92,1.055*np.clip(l,0,None)**(1/2.4)-.055).astype(np.float32)
bl=lambda im,s:cv2.GaussianBlur(im,(0,0),s)
def road_mask(cam,W,H):
    if cam[5]:                                   # camera girada: mascara direto do plano, com 3x3 amostras
        _,Y,g=chao(cam,W*3,H*3);m=((Y<4.0)&(Y>-3.3)&(g>0)).astype(np.float32);return cv2.resize(m,(W,H),interpolation=cv2.INTER_AREA)[...,None]
    cx,cz,p,f=cam[:4];t=math.radians(p);r=[]
    for x,y in((cx+1.9,4.0),(400,4.0),(400,-3.3),(cx+1.9,-3.3)):
        dx=x-cx;d=dx*math.cos(t)+cz*math.sin(t);u=dx*math.sin(t)-cz*math.cos(t);r.append([W/2-f*H*y/d,H/2-f*H*u/d])
    m=np.zeros((H,W),np.uint8);cv2.fillPoly(m,[np.round(np.array(r)*16).astype(np.int32)],255,cv2.LINE_AA,4);return cv2.GaussianBlur(m/255.,(0,0),1.0)[...,None].astype(np.float32)
def chao(cam,W,H):
    cx,cz,p,f,cy,yaw=cam;t=math.radians(p);w=math.radians(yaw);u,v=np.meshgrid(np.arange(W)+.5,np.arange(H)+.5)
    a=(H/2-v)/(f*H);b=(W/2-u)/(f*H);dn=math.sin(t)-a*math.cos(t);gd=dn>.004;d=np.where(gd,cz/np.maximum(dn,.004),1e4)
    fr=d*(math.cos(t)+a*math.sin(t));es=d*b
    return cx+fr*math.cos(w)-es*math.sin(w),cy+fr*math.sin(w)+es*math.cos(w),gd.astype(np.float32)
def facho(X,Y):
    """Iluminacao na pista: leque principal, tapete longo e duas asas laterais. Devolve luz e 'quao central'."""
    x=X-3.75;p=np.clip(x,0,None);sob=1/(1+np.exp(-(x-.9)/.35))
    lon=1/(1+(p/6.4)**2.9);w=.74+.118*p;c=.42+.036*p
    nuc=sum(np.exp(-((Y-s*c)/w)**2) for s in(1,-1))*.5
    tap=np.exp(-(np.abs(Y)/(2.3+.17*p))**2.4)
    main=sob*(1.95*nuc*lon+.060*tap/(1+(p/20)**1.7)+.028*tap*np.exp(-p/90))
    asa=0
    for s in(1,-1):
        dy=s*Y-.62;dx=X-3.85;r=np.hypot(dx,dy);ph=np.degrees(np.arctan2(dy,dx));q=(ph-70)/np.where(ph<70,11,17)
        asa=asa+np.exp(-q*q)*np.exp(-np.clip(r,0,None)/1.15)*(1-np.exp(-(r/.5)**2))*(dy>-.3)
    I=main+.40*asa;return I.astype(np.float32),np.clip(1.15*nuc*lon*sob,0,1).astype(np.float32)
res={}
for n,cam in CAMS.items():
    os.makedirs(O+n,exist_ok=True)
    def sv(k,im,q):cv2.imwrite(O+n+'/'+k+'.webp',(np.clip(im,0,1)*255+.5).astype(np.uint8),[cv2.IMWRITE_WEBP_QUALITY,q])
    b,h,t=[rd(f'{n}-{f}')[...,:3] for f in('base','farol','lanterna')];H,W=b.shape[:2]
    RM=road_mask(cam,W,H);lb=lin(b);det=lb/np.maximum(bl(lb,4),1e-5);det=np.clip(det.mean(2,keepdims=True),.4,1.8)
    g=np.random.default_rng(5).normal(0,1,(H,W)).astype(np.float32);g=cv2.GaussianBlur(g,(0,0),sigmaX=.5,sigmaY=1.3);g=(1+.05*g/g.std())[...,None]
    tx=1+RM*(det**1.4*g-1)
    b2=srgb(lb*tx*.55);gr=b2.mean(2,keepdims=True);b2=gr+(b2-gr)*.75
    # Farol: luz calculada no plano da pista (metros), igual nas duas cameras.
    X,Y,gd=chao(cam,W,H);I,Q=facho(X,Y)
    quente=np.dstack([.60+.20*Q,.86+.07*Q,np.ones_like(Q)])          # BGR: amarelado na borda, claro no centro
    road=(I[...,None]*quente*tx*.95).astype(np.float32)
    # mato e arvores: relevo do render, so perto da pista e ate onde o facho alcanca
    lat=np.exp(-np.clip(np.abs(Y-.35)-3.7,0,None)/2.1)*gd+(1-gd)*.10
    m_=lin(h);m_=(m_/(bl(m_,26)+.012))**1.25;alc=(I*.5+.12*np.exp(-np.clip(X-4,0,None)/48)*(1/(1+np.exp(-(X-5.2)/.9))))*gd+(1-gd)*.02
    off=np.clip(m_,0,3)*(lat*alc)[...,None]*np.array([.17,.36,.36],np.float32)
    L=(road*RM+off*(1-RM)).astype(np.float32);L=L/(1+.30*L)+.05*bl(L,11)
    hz=H*(.5-cam[3]*math.tan(math.radians(cam[2])));yy=np.arange(H)[:,None]
    ceu=((b[...,0]>.055)&(b[...,0]>b[...,2]*1.3)&(yy<hz-2)).astype(np.uint8);ceu=cv2.erode(ceu,np.ones((5,5)))   # estrelas discretas
    rs=np.random.default_rng(12);st=np.zeros((H,W),np.float32)
    for _ in range(420 if n!='alta' else 160): st[rs.integers(0,max(2,int(hz))),rs.integers(0,W)]=rs.uniform(.15,1)**2.2
    st=(st*.55+bl(st,.7)*1.2)*ceu*np.clip(1-yy/hz,0,1)**.4;b2=np.clip(b2+st[...,None]*np.array([.95,.9,.82],np.float32)*.8,0,1)
    dz=np.random.default_rng(1).normal(0,.6/255,(H,W))[...,None]
    sv('pista',b2+dz*(b2>.01),88);sv('farol',np.clip(srgb(lin(b2)+L)-b2,0,1)+dz*(L>.002),88);sv('lanterna',np.clip(srgb(lin(b2)+1.5*lin(t))-b2,0,1),85)
    c=rd(n+'-carro');K=c.shape[0];ys,xs=np.where(c[...,3]>.02)
    x0,x1,y0,y1=[int(round(v/6)*6) for v in(xs.min()-60,xs.max()+60,ys.min()-12,ys.max()+36)]
    cut=lambda q:q[y0:y1,x0:x1]
    sv('carro',np.dstack([np.clip(cut(c)[...,:3]**1.12*.95,0,1),cut(c)[...,3]]),93)
    def luz(k,ga,a1,a2):
        e=lin(cut(rd(f'{n}-{k}'))[...,:3]);e=np.clip(srgb(ga*(e+a1*bl(e,6)+a2*bl(e,22))),0,1);a=e.max(2,keepdims=True);return np.dstack([e/np.maximum(a,1e-4),a])
    sv('carro-luz',luz('carro_luz',1.0,.45,.55),90);sv('carro-freio',luz('carro_freio',1.0,.7,1.0),90)
    m=cut(rd(n+'-carro_mask'));sv('carro-pintura',np.dstack([np.ones_like(m[...,:3]),np.clip(m[...,0],0,1)*(m[...,3]>.5)]),85)
    a=cut(c)[...,3:]
    for k in range(8):
        r=rd(f'{n}-r{k}')[...,:3];r=cv2.resize(r,(c.shape[1],K),interpolation=cv2.INTER_CUBIC);r=np.clip(cut(r),0,1);sv(f'reflexo-{k}',np.clip(r*.40,0,1)*(a>.3),82)
    if n=='lateral':                              # rodas em giro: media de 8 posicoes, so onde muda
        ws=[cut(rd(f'{n}-w{k}')) for k in range(8)];md=np.mean([lin(q[...,:3]) for q in ws],0);mm=np.mean(ws,0)
        df=np.max([np.abs(q[...,:3]-ws[0][...,:3]).max(2) for q in ws],0);k_=cv2.dilate((df>.10).astype(np.uint8),np.ones((3,3)));q_,lb_,st,_=cv2.connectedComponentsWithStats(cv2.morphologyEx(k_,cv2.MORPH_CLOSE,np.ones((13,13))))
        al=np.zeros(k_.shape,np.float32)
        for i in[i for i in range(1,q_) if st[i,4]>400]:   # cada roda: elipse -> circulo, media em volta do cubo -> elipse
            hull=cv2.convexHull(cv2.findContours((lb_==i).astype(np.uint8),cv2.RETR_EXTERNAL,cv2.CHAIN_APPROX_NONE)[0][0]);(ex,ey),(ea,eb),an=cv2.fitEllipse(hull)
            t_=math.radians(an);R_=np.array([[math.cos(t_),math.sin(t_)],[-math.sin(t_),math.cos(t_)]]);A=np.diag([200/ea,200/eb])@R_;A=np.hstack([A,(np.array([128,128])-A@[ex,ey])[:,None]])
            ci=cv2.warpAffine(md.astype(np.float32),A,(256,256),flags=cv2.INTER_CUBIC);ro=np.mean([cv2.warpAffine(ci,cv2.getRotationMatrix2D((128,128),v,1),(256,256)) for v in np.linspace(-20,20,41)],0)
            bk=cv2.warpAffine(ro,A,(md.shape[1],md.shape[0]),flags=cv2.INTER_LINEAR|cv2.WARP_INVERSE_MAP);e=np.zeros(k_.shape,np.uint8);cv2.ellipse(e,((ex,ey),(ea,eb),an),255,-1,cv2.LINE_AA);m_=e[...,None]/255.;md=md*(1-m_)+bk*m_;al=np.maximum(al,e/255.)
        sv('rodas',np.dstack([np.clip(srgb(md),0,1),cv2.GaussianBlur(al.astype(np.float32),(0,0),.8)*mm[...,3]]),90)
    res[n]=dict(car=[round(v/K,5) for v in(x0,y0,x1-x0,y1-y0)],placa=[v for p in json.load(open(n+'-carro.json')) for v in p])
json.dump(res,open('medidas.json','w'));print(res)
