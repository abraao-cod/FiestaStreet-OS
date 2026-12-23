# Casco do Fiesta Rocam Sedan 2013/14: 4,227 x 1,765(arcos ~1,71) x 1,487 m, entre-eixos 2,488.
import numpy as np
from scipy import ndimage as nd
from scipy.interpolate import PchipInterpolator as P
from skimage import measure
import cv2
RX=lambda px:np.interp((np.asarray(px,float)-127)/209.4,[0,.86,3.53,4.227],[0,.95,3.438,4.227])
RZ=lambda py:(469-np.asarray(py,float))*.00456
RY=lambda px:(299-np.asarray(px,float))/198.
RZ2=lambda py:(338-np.asarray(py,float))/198.
FPY=[168,285,318,345,411,441,458,469,480];FPZ=[1.487,.90,.765,.665,.42,.30,.22,.0,-.1]
FZ=lambda py:np.interp(np.asarray(py,float),FPY,FPZ)
WX=(.95,3.438);WR=.297
if __name__=='__main__':
    h=.0105
    gx=np.arange(-.10,4.33,h);gy=np.arange(-.98,.98+h,h);gz=np.arange(.12,1.56,h)
    prof=[(127,226),(143,225.5),(152,223),(165,221.5),(200,220),(228,217),(260,200),(300,177.5),(330,161.5),(360,150.5),(400,145),(450,143),(520,143),(570,146),(620,152.5),(650,161),(700,186),(750,215),(781,233),(800,241),(850,252),(900,265),(940,280),(970,299),(990,317),(1003,338),(1012,365)]
    a=np.array(prof);o=np.argsort(a[:,0]);x=RX(a[o,0]);z=RZ(a[o,1]);ZT=P(x,z,extrapolate=True)(gx);ZT=nd.gaussian_filter1d(np.where(gx<0,z[0],ZT),2)
    X,Z=np.meshgrid(gx,gz,indexing='ij')
    rear=P([.10,.26,.31,.37,.46,.60,.70,.728,.742,.80,.95,1.08,1.12,1.3,1.6],[.20,.10,.055,.030,.008,.0,.006,.014,.040,.050,.078,.103,.098,.10,.10])(gz)
    front=4.227-P([.10,.20,.26,.36,.50,.62,.72,.80,.90,1.1,1.6],[.16,.05,.02,.0,.0,.025,.065,.13,.40,1.1,2.0])(gz)
    bot=np.interp(gx,[0,.5,.7,1.25,3.1,3.9,4.2],[.285,.27,.235,.225,.225,.22,.22])
    rear=nd.gaussian_filter1d(rear,1.0);front=nd.gaussian_filter1d(front,1.5);bot=nd.gaussian_filter1d(bot,6)
    ZT=nd.gaussian_filter1d(ZT,5);sT=np.sqrt(1+np.gradient(ZT,h)**2)
    sR=np.sqrt(1+np.gradient(rear,h)**2);sF=np.sqrt(1+np.gradient(front,h)**2)
    def smax(a,b,k):
        q=np.clip(k-np.abs(a-b),0,None)/k;return np.maximum(a,b)+q*q*k*.25
    W=P([.1,.22,.30,.42,.56,.70,.82,.92,.985,1.04,1.12,1.22,1.32,1.40,1.47,1.6],[.76,.80,.822,.832,.836,.832,.822,.806,.782,.752,.712,.664,.617,.578,.54,.47])(gz)
    r=np.clip((.75-gx)/.75,0,1);f=np.clip((gx-3.2)/1.027,0,1)
    T=1-.070*r**1.25-.05*np.clip((.22-gx)/.22,0,1)**2.2-.10*f**1.6-.21*np.clip((gx-3.85)/.377,0,1)**2.3
    HW=W[None]*T[:,None]
    for wx in WX:                                    # paralamas alargados, com labio
        d=np.hypot(X-wx,Z-.30);k=np.exp(-(np.clip(d-.345,0,None)/.085)**2)*(d>.30)
        HW=HW+.034*k*(Z<.80)
    # vinco do ombro
    HW=HW+.006*np.exp(-((Z-.905)/.03)**2)*((X>.3)&(X<3.6))
    HW=nd.gaussian_filter(HW,1.0)
    vol=np.empty((len(gx),len(gy),len(gz)),np.float32);kk=.045
    for j,y in enumerate(gy):
        cr=.050*(y/.7)**2
        yc=min(abs(y),.86)
        top=(Z+cr-ZT[:,None])/sT[:,None]
        # traseira e frente levemente curvas em planta
        re=(rear[None]+.055*(yc/.8)**3-X)/sR[None];fe=(X-(front[None]-.16*(yc/.8)**2.6))/sF[None]
        a=smax(smax(top,re,.030),smax(fe,(bot[:,None]-Z),.03),.05)
        vol[:,j]=smax(a,abs(y)-HW,.060)
    Yg,Zg=np.meshgrid(gy,gz,indexing='ij')
    def polym(pts):
        S=8;im=np.zeros((len(gy)*S,len(gz)*S),np.uint8)
        p=[[(zz-gz[0])/h*S*16,(yy-gy[0])/h*S*16] for yy,zz in pts];cv2.fillPoly(im,[np.round(p).astype(np.int32)],255,cv2.LINE_AA,4)
        return cv2.resize(im,(len(gz),len(gy)),interpolation=cv2.INTER_AREA)/255.
    # recuo da placa: 4 cm
    rec=[(RY(a),RZ2(b)) for a,b in((236,147.5),(249,170),(256,177),(342,177),(349,170),(362,147.5))]
    m=nd.gaussian_filter(polym(rec),.5)
    base=np.interp(gz,gz,rear)
    dep=(base[None]+.045*m)[None]                   # nova face em x
    d=(dep-gx[:,None,None]).astype(np.float32); d[:,m<.02]=-9
    vol=np.maximum(vol,d)
    # canal do para-choque traseiro: 1,4 cm
    can=[(RY(a),RZ2(b)) for a,b in((199,250.5),(398,250.5),(391,255),(383,262),(214,262),(206,255))]
    m=nd.gaussian_filter(polym(can),.7);d=((rear[None]+.012*m)[None]-gx[:,None,None]).astype(np.float32);d[:,m<.02]=-9;vol=np.maximum(vol,d)
    # grade dianteira e entrada inferior: 5 cm
    fy=lambda px:(570-np.asarray(px,float))/ (456/1.70); fz=FZ
    gr=[(fy(a),fz(b)) for a,b in((424,411),(478,357),(662,357),(716,411),(682,441),(458,441))]
    m=nd.gaussian_filter(polym(gr),.6);d=(gx[:,None,None]-(front[None]-.035*m-.0*m)[None]).astype(np.float32);d[:,m<.02]=-9;vol=np.maximum(vol,d)
    # caixas de roda
    for wx in WX:
        d=.338-np.hypot(X-wx,Z-.30)
        for j,y in enumerate(gy):
            if abs(y)>.52: vol[:,j]=np.maximum(vol[:,j],d)
    vol=nd.gaussian_filter(vol,.9)
    v,f,_,_=measure.marching_cubes(vol,0,spacing=(h,h,h));v+=[gx[0],gy[0],gz[0]]
    np.savez('car.npz',v=v,f=f);print(v.shape,v.min(0),v.max(0))
