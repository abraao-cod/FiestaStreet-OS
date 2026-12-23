import bpy,numpy as np,math
from mathutils import Vector,Matrix
import os
D=os.getcwd()+'/'
# cantos sup-esq, sup-dir, inf-dir, inf-esq, vistos de quem le a placa
PLACA_T=[(.090,y,z) for y,z in((.20,.950),(-.20,.950),(-.20,.820),(.20,.820))]
PLACA_F=[(4.215,y,z) for y,z in((-.20,.593),(.20,.593),(.20,.463),(-.20,.463))]
def M(t,op,a,b=None,c=None):
    n=t.nodes.new('ShaderNodeMath');n.operation=op
    for i,v in enumerate((a,b,c)):
        if v is None: continue
        if isinstance(v,(int,float)): n.inputs[i].default_value=v
        else: t.links.new(v,n.inputs[i])
    return n.outputs[0]
def mix(t,f,a,b,ty='RGBA'):
    n=t.nodes.new('ShaderNodeMix');n.data_type=ty;k={'RGBA':(6,7,2),'FLOAT':(2,3,0)}[ty]
    for i,v in((0,f),(k[0],a),(k[1],b)):
        if isinstance(v,(int,float,tuple)): n.inputs[i].default_value=v
        else: t.links.new(v,n.inputs[i])
    return n.outputs[k[2]]
def comb(t,x,y):
    n=t.nodes.new('ShaderNodeCombineXYZ');t.links.new(x,n.inputs[0]);t.links.new(y,n.inputs[1]);return n.outputs[0]
def ss(t,v,a,b):
    n=t.nodes.new('ShaderNodeMapRange');n.interpolation_type='SMOOTHSTEP';t.links.new(v,n.inputs[0]);n.inputs[1].default_value=a;n.inputs[2].default_value=b;return n.outputs[0]
def mat(n):
    m=bpy.data.materials.new(n);m.use_nodes=True;t=m.node_tree;return m,t,t.nodes,t.links,t.nodes['Principled BSDF']
def simple(n,c,r,me=0,coat=0):
    m,t,N,L,B=mat(n);B.inputs['Base Color'].default_value=(*c,1);B.inputs['Roughness'].default_value=r;B.inputs['Metallic'].default_value=me;B.inputs['Coat Weight'].default_value=coat;B.inputs['Coat Roughness'].default_value=.04;return m
def mesh(C,n,v,f,m=None,smooth=True):
    me=bpy.data.meshes.new(n);me.from_pydata([tuple(map(float,p)) for p in v],[],[tuple(map(int,q)) for q in f]);me.update()
    if smooth: me.shade_smooth()
    o=bpy.data.objects.new(n,me);C.objects.link(o)
    if m: me.materials.append(m)
    return o
def lathe(C,n,prof,m,seg=96):                        # perfil (raio, y) em torno do eixo Y
    a=np.linspace(0,2*np.pi,seg,endpoint=False);v=[(r*np.cos(t),y,r*np.sin(t)) for r,y in prof for t in a];k=len(prof)
    f=[(i*seg+j,i*seg+(j+1)%seg,(i+1)*seg+(j+1)%seg,(i+1)*seg+j) for i in range(k-1) for j in range(seg)]
    return mesh(C,n,v,f,m)
def carro(C,modo='normal',lanterna=0.,farol=0.,freio=False):
    """modo: normal | mascara (so tinta) . lanterna/farol = brilho emitido"""
    z=np.load(D+'car.npz');v,f=z['v'].astype(np.float32),z['f'].astype(np.int32)
    me=bpy.data.meshes.new('casco');me.vertices.add(len(v));me.vertices.foreach_set('co',v.ravel());me.loops.add(f.size);me.loops.foreach_set('vertex_index',f.ravel());me.polygons.add(len(f));me.polygons.foreach_set('loop_start',np.arange(0,f.size,3,dtype=np.int32));me.update(calc_edges=True);me.validate();me.shade_smooth()
    car=bpy.data.objects.new('casco',me);C.objects.link(car);parts=[car]
    m,t,N,L,B=mat('casco');me.materials.append(m)
    g=N.new('ShaderNodeNewGeometry');s=N.new('ShaderNodeSeparateXYZ')
    tc=N.new('ShaderNodeTexCoord');L.new(tc.outputs['Object'],s.inputs[0]);X,Y,Z=s.outputs
    vt=N.new('ShaderNodeVectorTransform');vt.vector_type='NORMAL';vt.convert_from='WORLD';vt.convert_to='OBJECT';L.new(g.outputs['Normal'],vt.inputs[0])
    sn=N.new('ShaderNodeSeparateXYZ');L.new(vt.outputs[0],sn.inputs[0]);nx,ny,nz=sn.outputs
    yy=M(t,'DIVIDE',M(t,'ADD',Y,.95),1.9);zz=M(t,'DIVIDE',M(t,'SUBTRACT',Z,.10),1.2);xx=M(t,'DIVIDE',M(t,'ADD',X,.05),4.35);zl=M(t,'DIVIDE',M(t,'SUBTRACT',Z,.10),1.45)
    def tex(f,uv,cs='sRGB'):
        n=N.new('ShaderNodeTexImage');n.image=bpy.data.images.load(D+f,check_existing=True);n.image.colorspace_settings.name=cs;n.extension='EXTEND';n.interpolation='Cubic';L.new(uv,n.inputs[0]);return n.outputs[0]
    uv={'tras':comb(t,yy,zz),'frente':comb(t,yy,zz),'lado':comb(t,xx,zl),'topo':comb(t,xx,yy)}
    cor={k:tex(k+'_cor.png',u) for k,u in uv.items()};mt={k:tex(k+'_mat.png',u,'Non-Color') for k,u in uv.items()}
    # pesos por orientacao; vidro traseiro/para-brisa sempre do mapa de topo
    alto=M(t,'GREATER_THAN',Z,1.105)
    ws=ss(t,M(t,'SUBTRACT',M(t,'ABSOLUTE',ny),M(t,'ABSOLUTE',nx)),-.10,.02)
    nariz=M(t,'MULTIPLY',ss(t,X,3.66,3.70),M(t,'LESS_THAN',Z,.925));wt=mix(t,nariz,ss(t,nz,.60,.72),ss(t,nz,.93,.97),'FLOAT');wt=M(t,'MAXIMUM',wt,M(t,'MULTIPLY',alto,M(t,'MULTIPLY',ss(t,nz,.22,.30),M(t,'LESS_THAN',M(t,'ABSOLUTE',ny),.62))))
    fr=M(t,'GREATER_THAN',X,2.0)
    def pick(d):
        a=mix(t,fr,d['tras'],d['frente']);a=mix(t,ws,a,d['lado']);return mix(t,wt,a,d['topo'])
    col=pick(cor);mm=pick(mt);se=N.new('ShaderNodeSeparateColor');L.new(mm,se.inputs[0]);alt,gl,pa=se.outputs[0],se.outputs[1],se.outputs[2]
    # embaixo do carro: preto
    un=ss(t,M(t,'MULTIPLY',nz,-1),.45,.6);pa=M(t,'MULTIPLY',pa,M(t,'SUBTRACT',1,un))
    if modo=='mascara':
        e=N.new('ShaderNodeEmission');L.new(pa,e.inputs[1]);L.new(e.outputs[0],N['Material Output'].inputs[0])
    prata=(.70,.71,.725,1);cc=mix(t,pa,mix(t,un,col,(.01,.01,.01,1)),prata)
    # floco metalico: variacao minuscula de brilho
    nf=N.new('ShaderNodeTexNoise');nf.inputs['Scale'].default_value=900;L.new(tc.outputs['Object'],nf.inputs['Vector'])
    L.new(cc,B.inputs['Base Color']);L.new(M(t,'MULTIPLY',pa,.82),B.inputs['Metallic'])
    ro=mix(t,pa,mix(t,gl,.55,.045,'FLOAT'),M(t,'ADD',.25,M(t,'MULTIPLY',nf.outputs[0],.10)),'FLOAT');L.new(ro,B.inputs['Roughness'])
    L.new(M(t,'MAXIMUM',pa,M(t,'MULTIPLY',gl,.8)),B.inputs['Coat Weight']);B.inputs['Coat Roughness'].default_value=.025;B.inputs['Coat IOR'].default_value=1.6
    bp=N.new('ShaderNodeBump');bp.inputs['Strength'].default_value=.8;bp.inputs['Distance'].default_value=.011;L.new(alt,bp.inputs['Height']);L.new(bp.outputs[0],B.inputs['Normal'])
    if lanterna or farol:
        sc=N.new('ShaderNodeSeparateColor');L.new(col,sc.inputs[0]);r_,g_,b_=sc.outputs
        ay=M(t,'ABSOLUTE',Y);tr=M(t,'LESS_THAN',X,.50);fz=M(t,'GREATER_THAN',X,3.4);lens=M(t,'MULTIPLY',gl,ss(t,ay,.42,.47))
        # lanterna: zona vermelha no meio, contorno mais fraco no resto da lente
        faixa=M(t,'MULTIPLY',ss(t,Z,.835,.875),M(t,'SUBTRACT',1,ss(t,Z,.955,.985)))
        lr=M(t,'MULTIPLY',M(t,'MULTIPLY',lens,tr),M(t,'MULTIPLY',ss(t,Z,.79,.80),M(t,'ADD',.10,M(t,'MULTIPLY',faixa,1.0))))
        lb=M(t,'MULTIPLY',M(t,'MULTIPLY',tr,gl),M(t,'MULTIPLY',M(t,'GREATER_THAN',Z,1.2),M(t,'MULTIPLY',M(t,'LESS_THAN',ay,.15),M(t,'GREATER_THAN',X,1.09))))
        lf=M(t,'MULTIPLY',M(t,'MULTIPLY',lens,fz),M(t,'MULTIPLY',ss(t,b_,.25,.6),M(t,'GREATER_THAN',Z,.45)))
        em=mix(t,fz,mix(t,M(t,'MULTIPLY',faixa,.85),(1,.004,.004,1),(1,.028,.014,1)),(1,.93,.78,1));L.new(em,B.inputs['Emission Color'])
        L.new(M(t,'ADD',M(t,'ADD',M(t,'MULTIPLY',lr,lanterna),M(t,'MULTIPLY',lb,2.5 if freio else 0)),M(t,'MULTIPLY',lf,farol)),B.inputs['Emission Strength'])
    if modo=='mascara':
        def flat(n,on):
            m,t,N,L,B=mat(n);e=N.new('ShaderNodeEmission');e.inputs[1].default_value=on;L.new(e.outputs[0],N['Material Output'].inputs[0]);return m
        prt,blk,brr,chr_,vid=flat('p',1),flat('b',0),flat('c',0),flat('d',0),flat('e',0)
    else:
        prt=simple('tinta',prata[:3],.28,.82,1);blk=simple('plast',(.012,.012,.013),.5);chr_=simple('liga',(.62,.63,.65),.22,.9,.6);vid=simple('espelho',(.02,.025,.03),.03,0,1)
        brr,t,N,L,B=mat('pneu');B.inputs['Base Color'].default_value=(.017,.017,.018,1);B.inputs['Roughness'].default_value=.62
        # desenho da banda: ranhuras diagonais por angulo
        tc=N.new('ShaderNodeTexCoord');s=N.new('ShaderNodeSeparateXYZ');L.new(tc.outputs['Object'],s.inputs[0]);an=M(t,'ARCTAN2',s.outputs[2],s.outputs[0]);rr=M(t,'SQRT',M(t,'ADD',M(t,'MULTIPLY',s.outputs[0],s.outputs[0]),M(t,'MULTIPLY',s.outputs[2],s.outputs[2])))
        wv=M(t,'FRACT',M(t,'ADD',M(t,'MULTIPLY',an,64/6.28318),M(t,'MULTIPLY',M(t,'ABSOLUTE',s.outputs[1]),16)));gr=M(t,'MULTIPLY',M(t,'LESS_THAN',wv,.28),M(t,'GREATER_THAN',rr,.283))
        bp=N.new('ShaderNodeBump');bp.inputs['Strength'].default_value=1;bp.inputs['Distance'].default_value=.008;L.new(M(t,'SUBTRACT',1,gr),bp.inputs['Height']);L.new(bp.outputs[0],B.inputs['Normal']);L.new(mix(t,gr,(.02,.02,.021,1),(.003,.003,.003,1)),B.inputs['Base Color'])
    # ---- rodas 175/65 R14
    R,w=.292,.0875;rim=.1778
    tp=[(rim-.004,-w+.012),(rim+.02,-w-.003),(.245,-w-.006),(.272,-w+.002),(.286,-w+.014)]
    for c in(-.045,0,.045): tp+=[(R-.001-abs(c)*.03,c-.0062),(R-.007,c-.0045),(R-.007,c+.0045),(R-.001-abs(c)*.03,c+.0062)]
    tp+=[(.286,w-.014),(.272,w-.002),(.245,w+.006),(rim+.02,w+.003),(rim-.004,w-.012)]
    for wx in(.95,3.438):
        for sg in(1,-1):
            loc=Vector((wx,sg*(.735 if wx<2 else .742),R));grp=[]
            grp.append(lathe(C,'pneu',tp,brr))
            grp.append(lathe(C,'aro',[(rim+.004,w-.006),(rim-.006,w-.002),(rim-.014,w-.012),(rim-.020,w-.05),(rim-.022,-w+.02)],chr_))
            grp.append(lathe(C,'fundo',[(rim-.02,-.02),(.02,-.02)],blk));grp.append(lathe(C,'cubo',[(.0001,.071),(.022,.070),(.031,.063),(.056,.056),(.060,.030)],chr_,48))
            for k in range(5):
                for dd in(-.17,.17):
                    th=k*2*math.pi/5+dd;a=[];n=9
                    for i in range(n):
                        u=i/(n-1);r=.045+u*(rim-.058);ang=th+dd*.35*u;hw=.0165+.006*u;y0=.060-.012*math.sin(math.pi*u)+.010*u
                        c=Vector((math.cos(ang),0,math.sin(ang)));tn=Vector((-c.z,0,c.x))
                        for q,yq in((-1.25,-.03),(-1,-.004),(-.6,.003),(.6,.003),(1,-.004),(1.25,-.03)): p=c*r+tn*hw*q;a.append((p.x,y0+yq,p.z))
                    f=[(i*6+j,i*6+j+1,(i+1)*6+j+1,(i+1)*6+j) for i in range(n-1) for j in range(5)];grp.append(mesh(C,'raio',a,f,chr_))
            for k in range(4):
                th=k*math.pi/2+.4;o=lathe(C,'paraf',[(.0001,.062),(.006,.062),(.007,.05)],blk,16);o.data.transform(Matrix.Translation((.040*math.cos(th),0,.040*math.sin(th))));grp.append(o)
            for o in grp:
                if sg<0: o.data.transform(Matrix.Scale(-1,4,(0,1,0)))
                o.location=loc
            parts+=grp
    # caixas de roda e assoalho escuros
    def cube(loc,sc,m):
        bpy.ops.mesh.primitive_cube_add(size=1,location=loc);o=bpy.context.object;o.scale=sc;o.data.materials.append(m);parts.append(o);return o
    cube((2.15,0,.33),(3.6,1.02,.18),blk);cube((.62,.22,.30),(.42,.40,.10),blk)
    for wx in(.95,3.438): 
        for sg in(1,-1): cube((wx,sg*.55,.42),(.62,.10,.44),blk)
    # escapamento
    e=lathe(C,'escape',[(.021,0),(.024,-.0),(.024,.16)],chr_,24);e.rotation_euler=(0,0,-math.pi/2);e.location=(.10,-.42,.265);parts.append(e)
    # retrovisores
    for sg in(1,-1):
        n1,n2=24,14;vv=[];ff=[]
        for i in range(n2+1):
            u=i/n2;x=2.78+.155*u;k=math.sqrt(max(0,1-(u*.985)**2.6))
            for j in range(n1):
                a=j/n1*2*math.pi;cy,sy=math.cos(a),math.sin(a);p=2.8;ry=abs(cy)**(2/p)*np.sign(cy);rz=abs(sy)**(2/p)*np.sign(sy)
                vv.append((x,sg*(.925+.112*ry*k-.02*u),1.015+.072*rz*k))
        ff=[(i*n1+j,i*n1+(j+1)%n1,(i+1)*n1+(j+1)%n1,(i+1)*n1+j) for i in range(n2) for j in range(n1)]+[tuple(range(n2*n1,n2*n1+n1))];parts.append(mesh(C,'retro',vv,ff,prt))
        parts.append(mesh(C,'borda',vv[:n1],[tuple(range(n1))],blk,False));gv=[(2.777,sg*.925+(y-sg*.925)*.88,1.015+(zq-1.015)*.86) for _,y,zq in vv[:n1]];parts.append(mesh(C,'espelho',gv,[tuple(range(n1))],vid,False))
        cube((2.86,sg*.80,.975),(.07,.09,.03),blk)
    # antena e base
    o=lathe(C,'antena',[(.0045,0),(.003,.46),(.0001,.462)],blk,12);o.rotation_euler=(math.radians(90),0,0);o.rotation_euler=(Matrix.Rotation(math.radians(-38),3,'Y')@Matrix.Rotation(math.radians(90),3,'X')).to_euler();o.location=(2.17,0,1.487);parts.append(o)
    bpy.ops.mesh.primitive_uv_sphere_add(location=(2.18,0,1.488));o=bpy.context.object;o.scale=(.045,.02,.014);o.data.materials.append(blk);parts.append(o)
    # placas em branco (0,40 x 0,13 m): o texto e desenhado pelo app
    plc=simple('placa',(.74,.74,.73),.35) if modo!='mascara' else blk
    for q in(PLACA_T,PLACA_F):
        sx=-1 if q is PLACA_T else 1;xs=q[0][0];ce=cube((xs-sx*.004,0,(q[0][2]+q[2][2])/2),(.008,.40,.13),plc)
    # macanetas em relevo
    for px,pz in((372,270),(572,282)):
        x=np.interp((px-127)/209.4,[0,.86,3.53,4.227],[0,.95,3.438,4.227]);zq=(469-pz)*.00456
        for sg in(1,-1):
            bpy.ops.mesh.primitive_uv_sphere_add(segments=32,ring_count=16,location=(x,sg*.832,zq));o=bpy.context.object;o.scale=(.105,.022,.017);bpy.ops.object.shade_smooth();o.data.materials.append(prt);parts.append(o)
    return parts
