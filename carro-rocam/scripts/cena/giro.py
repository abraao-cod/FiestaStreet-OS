import bpy,sys,math,os
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)));from carro import *;import carro as K
a=sys.argv;ANG=float(a[1]);SPP=int(a[2]);W=int(a[3]);OUT=a[4];MODO=a[5] if len(a)>5 else 'normal';ELEV=float(a[6]) if len(a)>6 else 5
bpy.ops.wm.read_factory_settings(use_empty=True);S=bpy.context.scene;C=S.collection
parts=carro(C,'mascara' if MODO=='mascara' else 'normal')
w=bpy.data.worlds.new('w');S.world=w;w.use_nodes=True;t=w.node_tree;bg=t.nodes['Background']
def ex(o,p): o.rotation_euler=(Vector(p)-o.location).to_track_quat('-Z','Y').to_euler()
th=math.radians(ANG);c=Vector((2.11,0,.82));dist=11
S.render.engine='CYCLES';S.cycles.samples=SPP;S.cycles.use_denoising=True;S.cycles.max_bounces=5;S.view_settings.view_transform='Standard'
cam=bpy.data.cameras.new('c');co=bpy.data.objects.new('c',cam);C.objects.link(co);S.camera=co
el=math.radians(ELEV);co.location=c+Vector((math.cos(th)*math.cos(el),math.sin(th)*math.cos(el),math.sin(el)))*dist;ex(co,c)
cam.sensor_width=36;cam.lens=36*dist/5.45
if MODO!='mascara':
    # estudio: ceu claro, horizonte escuro, faixas de luz que desenham a lataria
    tc=t.nodes.new('ShaderNodeTexCoord');s=t.nodes.new('ShaderNodeSeparateXYZ');t.links.new(tc.outputs['Generated'],s.inputs[0]);r=t.nodes.new('ShaderNodeValToRGB');t.links.new(s.outputs[2],r.inputs[0])
    E=r.color_ramp.elements;E[0].position=0;E[0].color=(.030,.032,.036,1);E[1].position=1;E[1].color=(1.5,1.54,1.6,1)
    for p,k in((.015,.035),(.05,1.05),(.16,.62),(.34,.26),(.60,.95)): e=E.new(p);e.color=(k,k*1.02,k*1.05,1)
    t.links.new(r.outputs[0],bg.inputs[0]);bg.inputs[1].default_value=.9
    d=Vector((math.cos(th),math.sin(th),0));q=Vector((-d.y,d.x,0))
    for p,en,sx,sy in((c+Vector((0,2.6,4.6)),80,.7,6.5),(c+Vector((0,-2.6,4.6)),80,.7,6.5),(c+d*6+q*5+Vector((0,0,3.2)),210,1.6,5),(c+d*5-q*6+Vector((0,0,2.4)),120,1.6,5)):
        l=bpy.data.lights.new('l','AREA');l.shape='RECTANGLE';l.size=sx;l.size_y=sy;l.energy=en;o=bpy.data.objects.new('l',l);C.objects.link(o);o.location=p;o.visible_glossy=(sy>6);ex(o,c if abs(p.x-c.x)>.1 else Vector((c.x,p.y*.2,1)))
    bpy.ops.mesh.primitive_plane_add(size=60);g=bpy.context.object;g.data.materials.append(simple('piso',(.045,.045,.048),.4));g.visible_camera=False

import json;from bpy_extras.object_utils import world_to_camera_view as wv
def proj(ps): return [[round(v.x,5),round(1-v.y,5)] for v in (wv(S,S.camera,Vector(p)) for p in ps)]
bpy.context.view_layer.update()
if len(a)>7: json.dump(dict(tras=proj(K.PLACA_T),frente=proj(K.PLACA_F),lanternas=proj([(.11,.655,.89),(.11,-.655,.89)]),farois=proj([(3.93,-.60,.73),(3.93,.60,.73)])),open(a[7],'w'))
S.render.film_transparent=True;S.render.resolution_x=W;S.render.resolution_y=int(W*600/1140)
S.render.image_settings.file_format='PNG';S.render.image_settings.color_mode='RGBA';S.render.image_settings.color_depth='16';S.render.filepath=OUT;bpy.ops.render.render(write_still=True)
