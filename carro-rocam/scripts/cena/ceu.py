# Ceu de cada paisagem como funcao de (azimute, elevacao) em graus; azimute + = esquerda. Valores lineares BGR.
import numpy as np
from scipy.ndimage import gaussian_filter1d as g1, gaussian_filter as gf, map_coordinates as mc
def ss(a,b,x): t=np.clip((x-a)/(b-a),0,1);return t*t*(3-2*t)
def cores(el,pts):
    e=[p[0] for p in pts];return np.stack([np.interp(el,e,[p[1][c] for p in pts]) for c in(2,1,0)],-1)
def crista(seed,base,amp,rough=1.):
    r=np.random.default_rng(seed);n=7200;y=sum(a*(lambda q:q/q.std())(g1(r.standard_normal(n),s,mode='wrap')) for s,a in((170,1.),(62,.42),(24,.20*rough),(9,.09*rough),(3.5,.04*rough)));return base+amp*y
def altura(c,az): return np.interp((az%360)*20,np.arange(7201),np.r_[c,c[:1]])
def nuvem(seed,az,el):
    r=np.random.default_rng(seed);t=np.zeros((400,1600));
    for sx,sy,a in((60,9,1.),(26,4.5,.6),(11,2.2,.35),(4,1.1,.18)): q=gf(r.standard_normal(t.shape),(sy,sx),mode='wrap');t+=a*q/q.std()
    k=1/np.tan(np.radians(np.clip(el,1.2,80)));return mc(t/t.std(),[np.clip(200-22*k+el*2.,0,399),((az%360)/360*1600)],order=1,mode='wrap')
SOL=(-13.,5.2)
def serra(az,el):
    d=np.hypot((az-SOL[0]+180)%360-180,(el-SOL[1])*1.35)
    c=cores(el,[(-90,(.25,.13,.08)),(0,(.95,.42,.13)),(4,(.92,.40,.16)),(10,(.70,.32,.23)),(19,(.33,.22,.31)),(34,(.13,.14,.30)),(90,(.05,.07,.19))])
    op=ss(20,170,np.abs((az-SOL[0]+180)%360-180))[...,None];c=c*(1-op)+op*cores(el,[(-90,(.10,.08,.09)),(0,(.40,.28,.33)),(12,(.36,.27,.38)),(40,(.12,.15,.30)),(90,(.05,.07,.19))])
    n=nuvem(4,az,el);m=ss(.25,1.5,n)*ss(1.5,7,el);bd=np.exp(-d/22)
    c=c*(1-.62*m[...,None])+(m*.62)[...,None]*(np.array([.22,.17,.36])*.9+bd[...,None]*np.array([.16,.62,1.35]));lim=np.exp(-((n-.35)/.22)**2)*ss(1.5,7,el)*np.exp(-d/16);c=c+lim[...,None]*np.array([.10,.38,.75])*.8
    c=c+np.exp(-d/9)[...,None]*np.array([.10,.38,.85])*.9+np.exp(-(d/2.6)**2)[...,None]*np.array([.35,.75,1.])*1.2+ss(1.25,1.0,d)[...,None]*np.array([1.2,2.,2.4])
    for i,(sd,b,a,cor) in enumerate(((11,3.6,1.05,(.60,.27,.20)),(12,2.7,.95,(.37,.165,.165)),(13,1.75,.75,(.165,.085,.105)),(14,.85,.5,(.060,.038,.050)))):
        h=altura(crista(sd,b,a,1+.4*i),az);px=.05;m=ss(-px,px,h-el)[...,None];nev=np.exp(-np.clip(el,0,9)/(1.3-.2*i))[...,None]*(.55-.12*i)
        q=np.array(cor)[::-1]*(1+1.6*np.exp(-d/13)[...,None]*np.array([.4,.8,1.]));q=q*(1-nev)+nev*np.array([.17,.36,.72])*(.62-.14*i);c=c*(1-m)+q*m
    return c
def estudio(az,el):
    e=np.clip(el,0,90);b=.0045+.034*np.exp(-e/3.2)+.012*np.exp(-e/16);return b[...,None]*np.array([1.10,1.02,.96])
LUA=(-10.,5.6,4.3)
def cidade(az,el):
    e=np.clip(el,0,90);dz=(az-LUA[0]+180)%360-180;d=np.hypot(dz*np.cos(np.radians(e)),e-LUA[1])
    c=cores(e,[(0,(.42,.075,.36)),(3.5,(.23,.045,.33)),(9,(.075,.028,.21)),(20,(.022,.016,.10)),(45,(.008,.009,.045)),(90,(.004,.005,.025))]);n=nuvem(9,az,e)
    c=c*(1+.30*np.clip(n,-1.4,2)*ss(.5,6,e))[...,None]+np.exp(-np.clip(d-LUA[2],0,None)/5.5)[...,None]*np.array([.34,.17,.13])
    r=np.random.default_rng(21);cr=[(r.uniform(-1,1),r.uniform(-1,1),r.uniform(.05,.30),r.uniform(-.12,.06)) for _ in range(60)];mu=np.zeros_like(d);X=dz/LUA[2];Y=(e-LUA[1])/LUA[2]
    for a,b,q,f in cr: mu+=f*np.exp(-((X-a)**2+(Y-b)**2)/(q*q))
    m=ss(LUA[2]+.06,LUA[2]-.06,d)[...,None];c=c*(1-m)+m*(np.array([1.0,.86,.76])*np.clip(.86+mu-.16*np.clip(d/LUA[2],0,1)**3,.25,1.1)[...,None])
    paleta=np.array([[1.0,.72,.10],[.85,.16,.80],[.95,.42,.30],[.35,.60,1.0]])
    for cor,hb,k,px,py in(((.105,.030,.150),5.2,.34,.20,.24),((.030,.014,.062),3.1,.95,.26,.30)):
        a=-180.
        while a<180:
            w=r.uniform(.9,2.4);h=hb*r.uniform(.40,1.45);i=(az>=a)&(az<a+w)&(el<h)&(el>=0)
            if i.any():
                c[i]=np.array(cor)[::-1]*(1+.8*np.exp(-el[i]/1.1))[:,None];u=(az[i]-a)/px;v=el[i]/py;q=np.sin(np.floor(u)*12.99+np.floor(v)*78.2+a*37)*43758.5;q=q-np.floor(q)
                on=(q>.60)&(u%1>.22)&(u%1<.80)&(v%1>.30)&(v%1<.72)&(el[i]<h-.18);p=paleta[r.integers(0,4)];c[i]=np.where(on[:,None],p*k*(.30+.7*((q*7)%1))[:,None],c[i])
                if r.random()<.30: t=el[i]>h-.10;c[i]=np.where(t[:,None],p*1.1*k,c[i])
            a+=w*r.uniform(.85,1.35)
    return np.where(el[...,None]<0,.01,c)
F=dict(serra=serra,estudio=estudio,cidade=cidade)
def equi(n,W=2048):
    az=(.5-(np.arange(W)+.5)/W)*360;el=((np.arange(W//2)+.5)/(W//2)-.5)*180;A,E=np.meshgrid(az,el);return F[n](A,E)   # linha 0 = nadir (ordem do Blender)
def raio(n,cam,W,H,sub=1):
    import math
    cx,cz,p,f,cy,yaw=cam;t=math.radians(p);u,v=np.meshgrid(np.arange(W)+.5,np.arange(H)+.5);a=(H/2-v)/(f*H);b=(W/2-u)/(f*H)
    fr=math.cos(t)+a*math.sin(t);z=a*math.cos(t)-math.sin(t);return np.degrees(np.arctan2(b,fr))+yaw,np.degrees(np.arctan2(z,np.hypot(fr,b)))
