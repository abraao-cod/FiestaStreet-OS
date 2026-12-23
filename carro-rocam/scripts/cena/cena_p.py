import bpy,numpy as np,math,sys
from mathutils import Vector
import os
a=sys.argv; CX,CZ,CP,CF,CY,CG=dict(alta=(-4.5,3.5,19.5,1.05,0,0),persegue=(-5.3,1.45,5.8,1.45,0,0),lateral=(-4.3,1.85,9.3,1.38,3.2,-27))[os.environ['CAM']]; MODE=a[1]; SPP=int(a[2]); PCT=int(a[3]); OUT=a[4]
D=os.getcwd()+'/';P=os.environ['PAIS']
bpy.ops.wm.read_factory_settings(use_empty=True)
S=bpy.context.scene;C=S.collection
def obj(n,me): o=bpy.data.objects.new(n,me);C.objects.link(o);return o
def mat(n):
    m=bpy.data.materials.new(n);m.use_nodes=True;t=m.node_tree;return m,t,t.nodes,t.links,t.nodes['Principled BSDF']
def img(t,f,cs='sRGB'):
    n=t.nodes.new('ShaderNodeTexImage');n.image=bpy.data.images.load(D+f);n.image.colorspace_settings.name=cs;n.extension='EXTEND';n.interpolation='Cubic';return n
def M(t,op,a,b=None,c=None):
    n=t.nodes.new('ShaderNodeMath');n.operation=op
    for i,v in enumerate((a,b,c)):
        if v is None: continue
        if isinstance(v,(int,float)): n.inputs[i].default_value=v
        else: t.links.new(v,n.inputs[i])
    return n.outputs[0]
def mix(t,f,a,b,ty='RGBA'):
    n=t.nodes.new('ShaderNodeMix');n.data_type=ty
    k={'RGBA':(6,7,2),'FLOAT':(2,3,0)}[ty]
    for i,v in((0,f),(k[0],a),(k[1],b)):
        if isinstance(v,(int,float,tuple)): n.inputs[i].default_value=v
        else: t.links.new(v,n.inputs[i])
    return n.outputs[k[2]]
def comb(t,x,y):
    n=t.nodes.new('ShaderNodeCombineXYZ');t.links.new(x,n.inputs[0]);t.links.new(y,n.inputs[1]);return n.outputs[0]
def smooth(t,v,a,b):
    n=t.nodes.new('ShaderNodeMapRange');n.interpolation_type='SMOOTHSTEP';t.links.new(v,n.inputs[0]);n.inputs[1].default_value=a;n.inputs[2].default_value=b;return n.outputs[0]
HEAD=MODE in('farol','tudo');TAIL=MODE in('lanterna','tudo');CAR=MODE.startswith('carro') or MODE.startswith('reflexo')
def simple(n,c,r,me=0):
    m,t,N,L,B=mat(n);B.inputs['Base Color'].default_value=(*c,1);B.inputs['Roughness'].default_value=r;B.inputs['Metallic'].default_value=me;return m
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import carro as K
EM={'carro_luz':2.2,'carro_freio':5.0}.get(MODE,0)
parts=K.carro(C,'mascara' if MODE=='carro_mask' else 'normal',lanterna=EM,freio=MODE=='carro_freio')
# ---------- pista (faixa central 0,55 m a esquerda, como na referencia)
LEFT,RIGHT=4.05,-3.35
def plane(n,x0,x1,y0,y1,z=0,nx=1,ny=1):
    xs=np.linspace(x0,x1,nx+1);ys=np.linspace(y0,y1,ny+1);V=[(x,y,z) for x in xs for y in ys]
    F=[(i*(ny+1)+j,(i+1)*(ny+1)+j,(i+1)*(ny+1)+j+1,i*(ny+1)+j+1) for i in range(nx) for j in range(ny)]
    me=bpy.data.meshes.new(n);me.from_pydata(V,[],F);return obj(n,me)
def tc(t,sx,sy,off=0):
    g=t.nodes.new('ShaderNodeNewGeometry');m=t.nodes.new('ShaderNodeMapping');t.links.new(g.outputs['Position'],m.inputs[0]);m.inputs['Scale'].default_value=(sx,sy,1);m.inputs['Location'].default_value=(off,off,0);return m.outputs[0]
def noise(t,vec,sc,det=6,ro=.6):
    n=t.nodes.new('ShaderNodeTexNoise');t.links.new(vec,n.inputs['Vector']);n.inputs['Scale'].default_value=sc;n.inputs['Detail'].default_value=det;n.inputs['Roughness'].default_value=ro;return n.outputs[0]
road=plane('pista',-9,420,RIGHT,LEFT);ma,t,N,L,B=mat('asfalto');road.data.materials.append(ma)
grain=noise(t,tc(t,1.1,55),1,5,.7);fine=noise(t,tc(t,9,70),1,3,.8);patch=noise(t,tc(t,.12,.7,7),1,4)
val=M(t,'ADD',M(t,'MULTIPLY',grain,.17),M(t,'ADD',M(t,'MULTIPLY',fine,.09),M(t,'MULTIPLY',patch,.06)))
g=N.new('ShaderNodeNewGeometry');sp=N.new('ShaderNodeSeparateXYZ');L.new(g.outputs['Position'],sp.inputs[0])
# trilhas de pneu mais lisas e escuras
tr=0
val=M(t,'SUBTRACT',val,.065)
for c in(-.75,.75,3.0-.1):
    d=M(t,'DIVIDE',M(t,'SUBTRACT',sp.outputs[1],c),.32);e=M(t,'EXPONENT',M(t,'MULTIPLY',M(t,'MULTIPLY',d,d),-1));val=M(t,'SUBTRACT',val,M(t,'MULTIPLY',e,.016))
cc=N.new('ShaderNodeCombineColor')
for i,k in enumerate((1.03,1.0,.96)): L.new(M(t,'MULTIPLY',val,k),cc.inputs[i])
L.new(cc.outputs[0],B.inputs['Base Color']);B.inputs['Roughness'].default_value=.60
if P=='cidade':
    B.inputs['Roughness'].default_value=.20
if P=='estudio': B.inputs['Roughness'].default_value=.24
bp=N.new('ShaderNodeBump');bp.inputs['Strength'].default_value=dict(estudio=.04,cidade=.10).get(P,.35);bp.inputs['Distance'].default_value=.01;L.new(M(t,'ADD',grain,fine),bp.inputs['Height']);L.new(bp.outputs[0],B.inputs['Normal'])
# acostamento e mato: relevo + riscos no sentido do movimento
if P=='estudio':
    for s,e in((1,LEFT),(-1,RIGHT)):
        o=plane('piso',-9,420,min(e,e+s*300),max(e,e+s*300));m_=simple('piso',(.020,.021,.024),.30);o.data.materials.append(m_)
if P=='cidade':
    cal=simple('calcada',(.085,.080,.075),.55);gu=simple('guia',(.17,.165,.155),.6);chao_=simple('chao',(.02,.02,.022),.8)
    for s,e in((1,LEFT),(-1,RIGHT)):
        def cx_(a_,b_,h_,m_):
            y0,y1=sorted((e+s*a_,e+s*b_));V=[(x_,y_,z_) for x_ in(-9,420) for y_ in(y0,y1) for z_ in(0,h_)];me=bpy.data.meshes.new('c');me.from_pydata(V,[],[(1,3,7,5),(0,1,5,4),(2,6,7,3),(0,2,3,1)]);me.update();me.materials.append(m_);obj('c',me)
        ne=bpy.data.materials.new('neon');ne.use_nodes=True;ne.node_tree.nodes['Principled BSDF'].inputs['Emission Color'].default_value=(*((.02,.75,1) if s>0 else (1,.05,.62)),1);ne.node_tree.nodes['Principled BSDF'].inputs['Emission Strength'].default_value=5.5
        cx_(0,.18,.15,gu);cx_(.02,.09,.19,ne);cx_(.18,4.2,.15,cal);cx_(4.2,60,.1,chao_)
if P=='serra':                                         # defensa metalica continua dos dois lados (postes sao do app)
    for s,e in((1,LEFT+1.15),(-1,RIGHT-1.15)):
        pf=[(.0,.44),(-.045,.49),(-.045,.54),(.02,.60),(-.045,.66),(-.045,.71),(.0,.76)];V=[(x_,e-s*(-q[0]),q[1]) for x_ in(-9,420) for q in pf];me=bpy.data.meshes.new('d');me.from_pydata(V,[],[(i,i+1,i+8,i+7) for i in range(6)]);me.shade_smooth();me.materials.append(simple('zinco',(.50,.50,.52),.38,.85));obj('d',me)
for s,e in((1,LEFT),(-1,RIGHT)) if P=='serra' else ():
    xs=np.concatenate([np.arange(-9,45,.09),np.geomspace(45,420,260)]);ys=np.concatenate([np.linspace(0,7,110),np.linspace(7.3,60,50)])
    rng=np.random.default_rng(3+s)
    from scipy.ndimage import gaussian_filter as gf
    R=gf(rng.standard_normal((len(xs),len(ys))),(34,.8));R/=R.std();R2=gf(rng.standard_normal((len(xs),len(ys))),(70,5));R2/=R2.std()
    ramp=np.clip(ys/1.2,0,1);H=(.028*R+.04*R2+.06)*ramp+.02*ys*0+np.clip(ys-3,0,8)*.05
    V=np.stack([np.repeat(xs,len(ys)),np.tile(e+s*ys,len(xs)),(H-.03).ravel()],1)
    I=np.arange(len(xs)*len(ys)).reshape(len(xs),len(ys));q=np.stack([I[:-1,:-1],I[1:,:-1],I[1:,1:],I[:-1,1:]],-1).reshape(-1,4)
    me=bpy.data.meshes.new('mato');me.from_pydata(V.tolist(),[],q.tolist());me.shade_smooth();o=obj('mato',me)
    ma,t,N,L,B=mat('mato');me.materials.append(ma)
    n1=noise(t,tc(t,.45,26),1,6,.75);n2=noise(t,tc(t,.25,1.2,3),1,4)
    r=N.new('ShaderNodeValToRGB');L.new(n1,r.inputs[0]);E=r.color_ramp.elements;E[0].position=.33;E[0].color=(.030,.030,.010,1);E[1].position=.70;E[1].color=(.42,.32,.11,1);x=E.new(.5);x.color=(.13,.12,.035,1)
    g=N.new('ShaderNodeNewGeometry');sp=N.new('ShaderNodeSeparateXYZ');L.new(g.outputs['Position'],sp.inputs[0])
    edge=M(t,'MULTIPLY',M(t,'SUBTRACT',sp.outputs[1],e),s);dirt=M(t,'SUBTRACT',1,smooth(t,M(t,'ADD',edge,M(t,'MULTIPLY',n2,.8)),.35,.95))
    dc=N.new('ShaderNodeValToRGB');L.new(n1,dc.inputs[0]);dc.color_ramp.elements[0].color=(.035,.027,.017,1);dc.color_ramp.elements[1].color=(.15,.12,.08,1)
    L.new(mix(t,dirt,mix(t,smooth(t,n2,.35,.7),r.outputs[0],(.26,.19,.07,1)),dc.outputs[0]),B.inputs['Base Color']);B.inputs['Roughness'].default_value=.95;B.inputs['Specular IOR Level'].default_value=.1
    bp=N.new('ShaderNodeBump');bp.inputs['Strength'].default_value=.9;bp.inputs['Distance'].default_value=.05;L.new(n1,bp.inputs['Height']);L.new(bp.outputs[0],B.inputs['Normal'])
    # copas escuras no fundo
    tm=simple('copa',(.004,.007,.004),1)
    bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=4,radius=1);base=bpy.context.object;b=base.data
    co=np.empty(len(b.vertices)*3);b.vertices.foreach_get('co',co);co=co.reshape(-1,3)
    n=sum(a*np.sin(co@(rng.standard_normal(3)*f)+rng.uniform(0,6)) for f,a in ((3,.10),(5,.09),(9,.06),(9,.06),(17,.05),(17,.05),(30,.04),(30,.04),(45,.03)))
    b.vertices.foreach_set('co',(co*(1+n[:,None])).ravel());b.materials.append(tm)
    for k in range(0):
        dx=5+rng.uniform(0,1)**1.7*330;dy=9+dx*.035+rng.uniform(0,9);hh=rng.uniform(2.2,5.2)+dx*.012
        for q in range(4):
            o=bpy.data.objects.new('t',b);C.objects.link(o);w=rng.uniform(.8,1.7)
            o.location=(dx+rng.uniform(-1.3,1.3),e+s*(dy+rng.uniform(-1.2,1.2)),hh*rng.uniform(.15,.85));o.scale=(w,w,w*rng.uniform(.7,1.2));o.rotation_euler=tuple(rng.uniform(0,6,3))
    base.location=(0,0,-50)
# ---------- luz
W=bpy.data.worlds.new('w');S.world=W;W.use_nodes=True;t=W.node_tree;bg=t.nodes['Background']
import ceu
_e=ceu.equi(P).astype(np.float32);_i=bpy.data.images.new('ceu',_e.shape[1],_e.shape[0],float_buffer=True,is_data=False);_i.colorspace_settings.name='Linear Rec.709';_i.pixels.foreach_set(np.dstack([_e[...,::-1],np.ones(_e.shape[:2],np.float32)]).astype(np.float32).ravel());_i.pack()
_n=t.nodes.new('ShaderNodeTexEnvironment');_n.image=_i;t.links.new(_n.outputs[0],bg.inputs[0])
if MODE.startswith('carro_giro'):
    MODE_K=int(MODE[10:]);MODE='carro'
    for o in parts:
        if o.name.split('.')[0] in('aro','cubo','raio','paraf'): o.rotation_euler=(0,math.radians(72*MODE_K/8),0)
AMB=dict(serra={'base':.85,'carro':.95},estudio={'base':1,'carro':1},cidade={'base':1,'carro':1.2})[P].get(MODE,0);bg.inputs[1].default_value=AMB
def light(ty,loc,rot,en,col,**k):
    l=bpy.data.lights.new('l',ty);l.energy=en;l.color=col
    for a,b in k.items(): setattr(l,a,b)
    o=obj('l',l);o.location=loc;o.rotation_euler=rot;return o
def mira(o,p): o.rotation_euler=(Vector(p)-o.location).to_track_quat('-Z','Y').to_euler()
if P=='serra' and MODE in('base','carro'):
    d=Vector((math.cos(math.radians(ceu.SOL[0])),math.sin(math.radians(ceu.SOL[0])),math.tan(math.radians(7))));o=light('SUN',(0,0,9),(0,0,0),3.2,(1,.56,.27),angle=math.radians(1.5));o.rotation_euler=d.to_track_quat('Z','Y').to_euler()
if P=='estudio' and MODE=='base':
    o=light('AREA',(2,0,6),(0,0,0),190,(.93,.96,1),size=4);o.data.shape='RECTANGLE';o.data.size=11;o.data.size_y=5
if P=='cidade' and MODE=='base':
    for y in(-4.6,5.3):                               # calha de luz continua: as pocas dos postes sao do app, porque se movem
        o=light('AREA',(140,y,7),(0,0,0),4200,(.50,.42,1),size=310);o.data.shape='RECTANGLE';o.data.size_y=.6;o.visible_glossy=False
if P=='cidade' and MODE=='carro':                     # vitrines e janelas correndo na lataria
    for x_,y_,z_,en,cor in((1,7,1.6,330,(.05,.70,1)),(2,-7,1.8,360,(1,.08,.62)),(-5,-6,2,170,(.75,.12,1)),(-5,6.5,2.2,150,(.10,.55,1))):
        l=light('AREA',(x_,y_,z_),(0,0,0),en,cor,size=.9);l.data.shape='RECTANGLE';l.data.size_y=3.5;mira(l,(1.5,0,.9))
if False:
    mira(light('AREA',(-3,-7,9),(0,0,0),45,(.62,.76,1),size=5),(2,0,.8))
KL=dict(serra=.34,estudio=1,cidade=.50)[P]
if MODE in('carro','tudo'):
    for y in(2.7,-2.7):                          # fios de luz nos ombros e teto
        l=light('AREA',(1.6,y,4.4),(0,0,0),85*KL,(.86,.92,1),size=.5);l.data.shape='RECTANGLE';l.data.size_y=8;mira(l,(1.6,y*.15,1));l.rotation_euler=(l.rotation_euler[0],l.rotation_euler[1],l.rotation_euler[2])
    mira(light('AREA',(-6,-4.5,3.6),(0,0,0),200*KL,(.82,.89,1),size=3),(0,0,.7))
    o=light('AREA',(-7,3,1.6),(0,0,0),70*KL,(.75,.83,1),size=3);mira(o,(0,0,.6));o.visible_glossy=False
    mira(light('AREA',(8.5,0,.9),(0,0,0),110*KL,(1,.93,.8),size=5),(3.5,0,1))
if MODE.startswith('reflexo'):
    k=int(MODE[7:]);x=9.5-k*2.0
    o=light('AREA',(x,0,4.6),(0,0,0),260,(1,.86,.62),size=.45);o.data.shape='RECTANGLE';o.data.size_y=3.4;o.rotation_euler=(0,0,0)
if HEAD:
    for y in(.58,-.58):
        for pitch,yaw,en,ang,bl in((-3.2,0,5200,58,1),(-1.5,0,26000,20,1),(-6,0,1500,75,1),(-13,math.copysign(40,y),420,95,1)):
            d=Vector((math.cos(math.radians(pitch))*math.cos(math.radians(yaw)),math.cos(math.radians(pitch))*math.sin(math.radians(yaw)),math.sin(math.radians(pitch))))
            light('SPOT',(4.32,y,.72),d.to_track_quat('-Z','Y').to_euler(),en,(1,.90,.72),spot_size=math.radians(ang),spot_blend=bl,shadow_soft_size=.06)
if TAIL and not CAR:
    for y in(.62,-.62): light('SPOT',(-.10,y,.90),(Vector((-1.15,y*1.35,0))-Vector((-.10,y,.90))).to_track_quat('-Z','Y').to_euler(),46,(1,.015,.03),spot_size=math.radians(105),spot_blend=1,shadow_soft_size=.12)
# ---------- camera
cam=bpy.data.cameras.new('c');co=obj('c',cam);S.camera=co;cam.sensor_width=36;cam.lens=36*CF*960/2048
co.location=(CX,CY,CZ);co.rotation_euler=(math.radians(90-CP),0,-math.pi/2+math.radians(CG));cam.clip_end=1000

import json;from bpy_extras.object_utils import world_to_camera_view as wv
def proj(ps): return [[round(v.x,5),round(1-v.y,5)] for v in (wv(S,S.camera,Vector(p)) for p in ps)]
bpy.context.view_layer.update()
S.render.engine='CYCLES';S.cycles.device='CPU';S.cycles.samples=SPP;S.cycles.use_denoising=True;S.cycles.max_bounces=4;S.cycles.use_adaptive_sampling=True;S.cycles.sample_clamp_indirect=3;S.cycles.sample_clamp_direct=12
S.render.resolution_x=2048;S.render.resolution_y=960;S.render.resolution_percentage=PCT
S.view_settings.view_transform='Standard'
S.render.film_transparent=True
if CAR:
    for o in list(C.objects):
        if o.type=='MESH' and o not in parts: o.visible_camera=False
    S.render.use_border=True;S.render.border_min_x=.36 if CG==0 else .24;S.render.border_max_x=.64 if CG==0 else .76;S.render.border_min_y=.10;S.render.border_max_y=.72
elif MODE!='tudo':
    for o in parts: o.visible_camera=False
S.render.image_settings.file_format='PNG';S.render.image_settings.color_mode='RGBA';S.render.image_settings.color_depth='16'
S.render.filepath=OUT
if MODE=='carro': json.dump(proj(K.PLACA_T),open(OUT[:-4]+'.json','w'))
bpy.ops.render.render(write_still=True)
