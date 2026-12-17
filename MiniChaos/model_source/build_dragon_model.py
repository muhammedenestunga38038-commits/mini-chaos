#!/usr/bin/env python3
"""Rebuild the Celestial Judgment dragon mesh with added anatomical detail.
The binary format stays compatible with DragonMesh.java (CJDM v2).
"""
from __future__ import annotations
import gzip, struct, math, os, json
from pathlib import Path
from collections import defaultdict
import numpy as np

ROOT=Path(__file__).resolve().parent
RESOURCE=ROOT/'src/main/resources/assets/mini_chaos/models/entity/celestial_judgment_dragon.mesh.gz'
MODEL_DIR=ROOT/'model_source'
MODEL_DIR.mkdir(exist_ok=True)
MAGIC=0x434A444D

# Colors are stored per material group and shaded per face by the existing renderer.
MATS={
 'obsidian':(0.014,0.010,0.028), 'hide':(0.095,0.030,0.165),
 'shadow':(0.105,0.026,0.180), 'armor':(0.190,0.045,0.335),
 'armor_hi':(0.385,0.105,0.605), 'wing':(0.060,0.012,0.115),
 'wing_hi':(0.225,0.052,0.390), 'bone':(0.255,0.095,0.390),
 'horn':(0.295,0.090,0.455), 'vein':(0.91,0.37,1.0),
 'vein_hi':(1.0,0.79,1.0), 'eye':(1.0,0.94,1.0),
 'tooth':(0.92,0.86,1.0), 'belly':(0.265,0.085,0.405),
 'scale_edge':(0.055,0.012,0.112), 'scale_core':(0.305,0.075,0.485),
 'amethyst':(0.49,0.145,0.82), 'membrane':(0.055,0.012,0.118),
 'membrane_hi':(0.185,0.042,0.335), 'blue_glow':(0.25,0.39,0.98),
 'silver':(0.39,0.30,0.55), 'glow_core':(1.0,0.66,1.0),
 'iris':(0.68,0.19,1.0), 'mouth':(0.004,0.002,0.012),
 'horn_tip':(0.78,0.53,0.96), 'plum_shadow':(0.040,0.009,0.082),
}

# Read and preserve all original animated parts.
original=[]
with gzip.open(RESOURCE,'rb') as f:
    magic,version,count=struct.unpack('>III',f.read(12))
    if magic!=MAGIC or version!=2: raise RuntimeError('Unexpected dragon mesh format')
    for _ in range(count):
        part=struct.unpack('>B',f.read(1))[0]
        rgb=struct.unpack('>fff',f.read(12))
        n=struct.unpack('>I',f.read(4))[0]
        data=np.frombuffer(f.read(n*16),dtype='>f4').reshape(-1,4).copy()
        if part>10 or n%3: raise RuntimeError('Invalid original mesh group')
        original.append((part,tuple(round(x,6) for x in rgb),data))

# Remove the original round skull/jaw groups. They are replaced below with a
# continuous tapered dragon skull and a separate, animated lower jaw.
original=[(part,rgb,data) for part,rgb,data in original if part not in (5,10)]

added=defaultdict(list)
def v3(p): return np.asarray(p,dtype=np.float64)
def add_tri(part,mat,a,b,c,bias=1.0):
    a,b,c=v3(a),v3(b),v3(c)
    n=np.cross(b-a,c-a); ln=np.linalg.norm(n)
    if ln<1e-9:return
    n/=ln
    light=v3((-.35,.78,.52)); light/=np.linalg.norm(light)
    shade=.79+.24*max(0,float(n@light))+.08*max(0,float(n[1]))
    center=(a+b+c)/3
    grain=.965+.035*(.5+.5*math.sin(center[0]*13+center[2]*9)*math.sin(center[1]*11-center[2]*5))
    shade=max(.40,min(1.2,shade*grain*bias))
    rgb=MATS[mat]
    added[(part,mat,rgb)].append([(float(x),float(y),float(z),float(shade)) for x,y,z in (a,b,c)])

def ellipsoid(part,mat,center,radii,seg=18,rings=10,bias=1.0):
    cx,cy,cz=center;rx,ry,rz=radii; rows=[]
    for j in range(rings+1):
        phi=-math.pi/2+math.pi*j/rings; row=[]
        for i in range(seg):
            th=2*math.pi*i/seg
            row.append((cx+rx*math.cos(phi)*math.cos(th),cy+ry*math.sin(phi),cz+rz*math.cos(phi)*math.sin(th)))
        rows.append(row)
    for j in range(rings):
        for i in range(seg):
            a=rows[j][i];b=rows[j][(i+1)%seg];c=rows[j+1][(i+1)%seg];d=rows[j+1][i]
            add_tri(part,mat,a,b,c,bias);add_tri(part,mat,a,c,d,bias)

def tube(part,mat,points,radii,radial=8,bias=1.0):
    ps=[v3(p) for p in points]
    if isinstance(radii,(int,float)): rs=[float(radii)]*len(ps)
    else:
        rs=list(map(float,radii))
        if len(rs)!=len(ps):rs=np.interp(np.linspace(0,len(rs)-1,len(ps)),np.arange(len(rs)),rs).tolist()
    rings=[]
    for i,p in enumerate(ps):
        tang=ps[min(i+1,len(ps)-1)]-ps[max(0,i-1)]
        ln=np.linalg.norm(tang); tang=tang/ln if ln>1e-9 else v3((0,0,1))
        ref=v3((0,1,0))
        if abs(float(tang@ref))>.92:ref=v3((1,0,0))
        u=np.cross(tang,ref);u/=max(1e-9,np.linalg.norm(u));w=np.cross(tang,u);w/=max(1e-9,np.linalg.norm(w))
        ring=[]
        for k in range(radial):
            ang=2*math.pi*k/radial;q=p+rs[i]*(math.cos(ang)*u+math.sin(ang)*w);ring.append(tuple(q))
        rings.append(ring)
    for i in range(len(rings)-1):
        for k in range(radial):
            a=rings[i][k];b=rings[i][(k+1)%radial];c=rings[i+1][(k+1)%radial];d=rings[i+1][k]
            add_tri(part,mat,a,b,c,bias);add_tri(part,mat,a,c,d,bias)

def cone(part,mat,base,tip,radius,radial=9,bias=1.0):
    base=v3(base);tip=v3(tip);d=tip-base;ln=np.linalg.norm(d)
    if ln<1e-9:return
    d/=ln;ref=v3((0,1,0))
    if abs(float(d@ref))>.92:ref=v3((1,0,0))
    u=np.cross(d,ref);u/=np.linalg.norm(u);w=np.cross(d,u);w/=np.linalg.norm(w)
    ring=[tuple(base+radius*(math.cos(2*math.pi*i/radial)*u+math.sin(2*math.pi*i/radial)*w)) for i in range(radial)]
    for i in range(radial):add_tri(part,mat,ring[i],ring[(i+1)%radial],tip,bias)

def scale_plate(part,mat,center,normal,tangent,length=.12,width=.075,height=.04):
    c=v3(center);n=v3(normal);n/=max(1e-9,np.linalg.norm(n));t=v3(tangent);t-=n*(t@n);t/=max(1e-9,np.linalg.norm(t));b=np.cross(n,t);b/=max(1e-9,np.linalg.norm(b))
    p0=c+t*length;p1=c+b*width;p2=c-t*length;p3=c-b*width;top=c+n*height;under=c-n*(height*.18)
    add_tri(part,mat,p0,top,p1,1.04);add_tri(part,mat,p1,top,p2,1.02);add_tri(part,mat,p2,top,p3,.98);add_tri(part,mat,p3,top,p0,1.02)
    edge='obsidian'
    add_tri(part,edge,p1,under,p0,.88);add_tri(part,edge,p2,under,p1,.88);add_tri(part,edge,p3,under,p2,.88);add_tri(part,edge,p0,under,p3,.88)
    if height>.045:
        add_tri(part,'horn_tip',c+t*(length*.55)+n*(height*.45),c+n*(height*.86),c-t*(length*.55)+n*(height*.45),.82)

def loft_sections(part, mat, sections, segments=24, bias=1.0):
    """Create a tapered, anatomically blended loft along +Z.
    Each section is (z, center_y, half_width_x, half_height_y).
    """
    rings=[]
    for z, cy, rx, ry in sections:
        ring=[]
        for i in range(segments):
            a=2.0*math.pi*i/segments
            ring.append((rx*math.cos(a), cy+ry*math.sin(a), z))
        rings.append(ring)
    for j in range(len(rings)-1):
        for i in range(segments):
            a=rings[j][i]
            b=rings[j][(i+1)%segments]
            c=rings[j+1][(i+1)%segments]
            d=rings[j+1][i]
            add_tri(part,mat,a,b,c,bias)
            add_tri(part,mat,a,c,d,bias)
    # Close both ends with small fan caps.
    for ring, reverse in ((rings[0], True),(rings[-1], False)):
        center=(sum(p[0] for p in ring)/segments, sum(p[1] for p in ring)/segments, sum(p[2] for p in ring)/segments)
        for i in range(segments):
            a=ring[i]; b=ring[(i+1)%segments]
            if reverse: add_tri(part,mat,center,b,a,bias)
            else: add_tri(part,mat,center,a,b,bias)

# 1) Body armor: overlapping raised scutes that follow the rib cage surface.
for row in range(15):
    z=-1.22+row*.172
    taper=1.0-.15*max(0,abs(z)-.72)
    for ring in range(16):
        a=2*math.pi*ring/16;sn,cs=math.sin(a),math.cos(a)
        pos=(.89*taper*sn,-.05+.715*taper*cs,z)
        n=v3((sn/.93,cs/.78,0));n/=np.linalg.norm(n)
        mat='armor_hi' if (row*7+ring)%17==0 else ('scale_core' if (row+ring)%5 else 'scale_edge')
        scale_plate(0,mat,pos,n,(0,0,1),.132*taper,.086*taper,.058 if mat!='scale_edge' else .044)
# Raised dorsal armor ridge, like overlapping scutes along the spine.
for i in range(17):
    z=-1.25+i*.19
    taper=max(.35,1.0-abs(z)*.22)
    scale_plate(0,'armor_hi' if i%4==0 else 'scale_core',(0,.725*taper,z),
                (0,1,0),(1,0,0),.155*taper,.095*taper,.065*taper)
    if i%2==0:
        cone(0,'horn',(0,.78*taper,z),(0,.96*taper,z-.13),.060*taper,9)
# Pectoral/hip shield rows: larger plates break up the smooth ellipsoids.
for side in (-1,1):
    for row in range(7):
        z=.90-row*.30
        for col in range(3):
            y=-.24+col*.22;x=side*(.67+.035*math.sin(row+col))
            n=v3((side*.86,.20,.20));n/=np.linalg.norm(n)
            scale_plate(0,'armor_hi' if (row+col)%3==0 else 'scale_core',(x,y,z),n,(0,0,1),.155,.112,.070)
# 2) Neck mane: overlapping armored plates and swept quills along both sides.
for i in range(18):
    f=i/17;z=.82+f*1.72;y=.56-f*.30;w=.365-f*.105
    for side in (-1,1):
        scale_plate(3,'armor_hi' if i%5==0 else 'scale_core',(side*w,y,z),
                    (side*.72,.52,.10),(0,0,1),.125,.086,.055)
        # Side frill plates create a layered, predatory neck silhouette.
        if i%2==0:
            tube(3,'bone',[(side*w,y-.01,z),(side*(w+.11),y+.11,z-.055),
                           (side*(w+.22),y+.17,z-.16)], [.048,.034,.004],8,.95)
    # Tall swept dorsal spines, gradually shorter toward the skull.
    if i%2==0:
        h=.27*(1.0-.28*f)
        cone(3,'horn',(0,y+.39,z),(0,y+.39+h,z-.22),.075*(1-.25*f),10)
# segmented throat/belly plates, visibly lighter than the side armor
for i in range(11):
    f=i/10;z=.95+f*1.35;y=.30-f*.18
    scale_plate(3,'belly',(0,y-.18,z),(0,-1,.12),(1,0,0),.19-.035*f,.105,.038)

# 3) Rebuilt dragon head: broad predatory skull, muscular muzzle and separate jaw.
# The snout is broad and blunt enough to read as a dragon rather than a bird beak.
loft_sections(10,'obsidian',[
    (1.90,.48,.245,.205),(2.10,.535,.385,.305),(2.32,.505,.475,.355),
    (2.54,.445,.495,.345),(2.76,.365,.455,.305),(2.96,.305,.425,.278),
    (3.14,.265,.395,.252),(3.30,.240,.365,.225),(3.45,.235,.335,.198),
    (3.58,.230,.285,.165),(3.69,.220,.215,.128)],32)
# Dark mouth opening is visible between the upper muzzle and lower jaw.
ellipsoid(10,'mouth',(0,.006,3.285),(.292,.022,.270),24,12,1.0)
for side in (-1,1):
    # Crown/brow ridge and recessed eye socket.
    tube(10,'armor_hi',[(side*.15,.785,2.30),(side*.29,.855,2.43),
                        (side*.45,.795,2.57),(side*.52,.675,2.68)],
         [.060,.084,.073,.018],11,1.0)
    ellipsoid(10,'mouth',(side*.465,.505,2.635),(.040,.082,.124),18,10)
    ellipsoid(10,'eye',(side*.493,.520,2.642),(.018,.050,.090),18,10,1.0)
    ellipsoid(10,'iris',(side*.507,.521,2.647),(.009,.031,.064),14,8,1.0)
    ellipsoid(10,'mouth',(side*.514,.522,2.649),(.005,.012,.047),10,6,1.0)
    ellipsoid(10,'glow_core',(side*.519,.541,2.682),(.008,.013,.020),8,5,1.0)
    tube(10,'obsidian',[(side*.31,.735,2.50),(side*.43,.765,2.58),
                        (side*.525,.675,2.70)], [.075,.088,.018],10,1.0)
    # Cheek shields and pronounced jaw hinge plates.
    scale_plate(10,'armor_hi',(side*.425,.255,2.78),(side*.88,.33,.14),(0,0,1),.205,.138,.075)
    scale_plate(10,'scale_core',(side*.385,.205,3.005),(side*.83,.42,.14),(0,0,1),.175,.112,.060)
    scale_plate(10,'silver',(side*.305,.190,3.235),(side*.75,.55,.12),(0,0,1),.125,.082,.045)
    tube(10,'bone',[(side*.39,.13,2.92),(side*.56,.12,2.76),
                    (side*.79,.19,2.55),(side*1.03,.32,2.30)],
         [.105,.083,.045,.006],11,.96)
    # Five overlapping snout scales on each side.
    for k in range(4):
        z=3.04+k*.135;x=side*(.292-k*.032);y=.300-k*.014
        scale_plate(10,'scale_core' if k%2==0 else 'armor_hi',(x,y,z),
                    (side*.70,.64,.18),(0,0,1),.112-k*.010,.075-k*.006,.040)
    # Nostrils are inset dark openings with a raised amethyst rim.
    ellipsoid(10,'silver',(side*.160,.177,3.565),(.052,.034,.061),14,8)
    ellipsoid(10,'mouth',(side*.160,.203,3.576),(.030,.018,.038),12,7)
    ellipsoid(10,'glow_core',(side*.170,.215,3.582),(.009,.007,.014),8,5,1.0)
    for k in range(3):
        z=2.78-k*.16
        cone(10,'horn',(side*(.48+.018*k),.30,z),
             (side*(.79+.045*k),.27,z-.22),.078-.013*k,10)
# Main horns sweep backward from broad bony roots.
for side in (-1,1):
    horn_points=[(side*.265,.775,2.48),(side*.425,1.015,2.34),
                 (side*.67,1.13,2.10),(side*.96,.985,1.83),(side*1.20,.625,1.53)]
    hp=[v3(p) for p in horn_points];smooth=[]
    for i in range(len(hp)-1):
        for k in range(6):
            t=k/6;smooth.append(tuple(hp[i]*(1-t)+hp[i+1]*t))
    smooth.append(tuple(hp[-1]))
    tube(10,'horn',smooth,np.linspace(.165,.006,len(smooth)),12,1.0)
    for k in range(3):
        q=np.array(smooth[2+k*3]);ellipsoid(10,'silver',q,
            (.105-.018*k,.078-.012*k,.075-.012*k),12,7,.92)
# Side temple armor and swept cheek spurs.
for side in (-1,1):
    for row in range(4):
        z=2.34+row*.17;x=side*(.405+row*.025);y=.43-row*.035
        scale_plate(10,'armor_hi' if row==0 else 'scale_core',(x,y,z),
                    (side*.90,.34,.10),(0,0,1),.105,.080,.045)
    tube(10,'bone',[(side*.48,.21,2.68),(side*.66,.17,2.56),
                    (side*.86,.20,2.39)], [.065,.040,.004],9,.95)
# Crown crest and dorsal head spines.
for i in range(9):
    z=2.48-i*.16;y=.80-i*.038
    cone(10,'amethyst',(0,y,z),(0,y+.30,z-.20),.090-i*.006,10)
    if i%2==0:
        for side in (-1,1):
            cone(10,'horn',(side*.37,y-.04,z-.015),
                 (side*.66,y+.10,z-.21),.070,9)
# Raised central nose ridge plus layered plates along the top of the muzzle.
tube(10,'armor_hi',[(0,.71,2.71),(0,.585,2.97),(0,.47,3.20),
                    (0,.365,3.42),(0,.285,3.59)],
     [.105,.096,.080,.060,.020],12,1.0)
scale_plate(10,'silver',(0,.245,3.58),(0,1,0),(1,0,0),.145,.082,.052)
for row in range(5):
    z=2.95+row*.125;w=.285-row*.015;y=.485-row*.035
    for side in (-1,0,1):
        x=side*w
        scale_plate(10,'armor_hi' if (row+side)%3==0 else 'scale_core',(x,y,z),
                    (0,1,0),(1,0,0),.075,.057,.032)
for side in (-1,1):
    tube(10,'scale_core',[(side*.32,.20,3.02),(side*.30,.16,3.27),
                          (side*.24,.15,3.48),(side*.16,.17,3.61)],
         [.040,.036,.025,.004],9,.98)
# Separate lower jaw rotates from the jaw hinge and exposes both rows of teeth.
loft_sections(5,'obsidian',[(2.86,-.095,.17,.070),(3.06,-.120,.285,.095),
    (3.29,-.105,.285,.095),(3.50,-.045,.235,.080),(3.68,.005,.155,.055)],28)
ellipsoid(5,'mouth',(0,-.025,3.30),(.245,.018,.265),20,10)
ellipsoid(5,'vein',(0,-.002,3.31),(.13,.012,.19),16,8,.95)
ellipsoid(5,'glow_core',(0,.012,3.31),(.075,.010,.12),12,7,1.0)
for side in (-1,1):
    for k in range(5):
        z=3.00+k*.125;x=side*(.205+(.02 if k%2 else 0))
        cone(10,'tooth',(x,.155,z),(x*1.02,-.075,z+.035),.040 if k%2==0 else .030,9)
        cone(5,'tooth',(x,-.035,z+.060),(x,.105,z+.095),.034 if k%2 else .042,9)
    cone(10,'tooth',(side*.245,.175,3.43),(side*.235,-.12,3.52),.058,11)
    cone(5,'tooth',(side*.245,-.025,3.48),(side*.235,.145,3.56),.046,10)
cone(5,'amethyst',(0,-.145,3.55),(0,-.335,3.85),.115,12)
for side in (-1,1):
    scale_plate(5,'armor_hi',(side*.17,-.095,3.22),(side*.45,-.55,.2),(0,0,1),.085,.055,.032)

# 4) Wing anatomy: secondary ribs and capillary veins follow the existing membrane arcs.
for side in (-1,1):
    part=1 if side<0 else 2
    for j in range(1,8):
        f=j/9
        root=(side*(.95+f*3.85),.97+f*1.34,.27-f*.35)
        tip=(side*(1.25+f*3.92),.18-f*.72,-1.42-f*.75)
        mid=((root[0]+tip[0])*.5,(root[1]+tip[1])*.5+.10,(root[2]+tip[2])*.5)
        points=[root,mid,tip]
        tube(part,'bone',points,[.052,.032,.006],9,.98)
        tube(part,'vein',[(x+side*.014,y+.014,z) for x,y,z in points],[.016,.010,.002],7,1.0)
        # Thin membrane channels branch from each finger rib for a natural bat-wing structure.
        branch=[(root[0]+side*.16,root[1]-.05,root[2]-.02),
                (mid[0]+side*.14,mid[1]-.19,mid[2]-.12),
                (tip[0]-side*.10,tip[1]-.08,tip[2]+.03)]
        tube(part,'membrane_hi',branch,[.010,.007,.0015],6,.90)
    for j in range(4):
        f=j/4
        x=side*(1.15+f*3.8);y=.92+f*.95;z=.22-f*.28
        ellipsoid(part,'amethyst',(x,y,z),(.055,.045,.065),10,6,.95)
    for j in range(11):
        f=j/10
        x=side*(1.02+f*3.95);y=1.02+f*.92;z=.23-f*.48
        scale_plate(part,'armor_hi' if j%3==0 else 'scale_core',(x,y,z),
                    (side*.72,.58,.16),(0,0,1),.085,.050,.028)
    # Fine branching veins divide the membrane into anatomical web panels.
    for j in range(6):
        f=(j+1)/7
        root=(side*(1.10+f*3.55),.98+f*.78,.18-f*.25)
        mid=(side*(1.42+f*3.28),.50+f*.25,-.58-f*.36)
        tip=(side*(1.36+f*3.75),.16-f*.58,-1.48-f*.67)
        tube(part,'wing_hi',[root,mid,tip],[.018,.011,.002],7,.92)
        ellipsoid(part,'vein',mid,(.025,.020,.030),8,5,.90)
# 5) Four limbs: shin scutes, knuckle ridges and sharper hooked talons.
for part,side,hip,front in [(6,-1,(-.60,.05,.95),True),(7,1,(.60,.05,.95),True),(8,-1,(-.52,-.05,-.80),False),(9,1,(.52,-.05,-.80),False)]:
    for i in range(5):
        f=(i+1)/6;z=hip[2]+(.24 if front else -.25)*f;x=side*(.74+.18*f);y=-.18-.52*f
        scale_plate(part,'armor_hi' if i%3==0 else 'scale_edge',(x,y,z),(side*.72,-.25,.25),(0,0,1),.09,.067,.04)
    pawx=side*(1.15 if front else 1.05);pawy=-1.12;pawz=1.81 if front else -.72
    for j in range(4):
        spread=(j-1.5)*.13;x=pawx+spread
        ellipsoid(part,'scale_core',(x,pawy-.02,pawz+.18),(.075,.07,.12),10,7)
        tube(part,'tooth',[(x,pawy-.06,pawz+.20),(x+spread*.20,pawy-.13,pawz+.35),(x+spread*.34,pawy-.22,pawz+.52)], [.052,.034,.006],8,1.0)
# 6) Tail scales and extra dorsal blades.
for i in range(20):
    f=i/21;z=-1.45-f*4.15;x=.30*math.sin(f*math.pi);y=-.30+.35*f;r=.36*(1-f)+.025
    for side in (-1,1):
        scale_plate(4,'scale_core' if i%4==0 else 'armor',(x+side*r*.48,y+r*.35,z),(side*.65,.72,0),(0,0,1),max(.025,r*.55),max(.018,r*.34),max(.016,r*.17))
    if i%2==0:cone(4,'horn',(x,y+r*.78,z),(x+.04,y+r*1.72,z-.14),max(.02,r*.28),8)
# Tail fan blades, attached to tail animation part 4.
def tri_wing(part, mat, a,b,c, steps=8):
    a=v3(a);b=v3(b);c=v3(c)
    grid={}
    for i in range(steps+1):
        for j in range(steps+1-i):
            u=i/steps;v=j/steps;w=1-u-v;q=w*a+u*b+v*c
            q[1]+=.06*math.sin(math.pi*u)*math.sin(math.pi*v)
            grid[(i,j)]=tuple(q)
    for i in range(steps):
        for j in range(steps-i):
            add_tri(part,mat,grid[(i,j)],grid[(i+1,j)],grid[(i,j+1)],.94)
            if i+j<steps-1:add_tri(part,mat,grid[(i+1,j)],grid[(i+1,j+1)],grid[(i,j+1)],.93)
tri_wing(4,'membrane_hi',(0,.15,-4.95),(.62,.10,-5.60),(0,.50,-6.25),8)
tri_wing(4,'membrane', (0,.15,-4.95),(-.62,.10,-5.60),(0,.50,-6.25),8)

# Combine original groups (after head proportion adjustment) with new groups.
all_groups=[]
for part,rgb,data in original:
    if part in (5,10):
        continue
    all_groups.append((part,rgb,data))
for (part,mat,rgb),triangles in added.items():
    flat=np.array([v for tri in triangles for v in tri],dtype=np.float32)
    if len(flat)%3:raise RuntimeError('Generated group is not triangles')
    all_groups.append((part,rgb,flat))
if len(all_groups)>512:raise RuntimeError('Too many dragon material groups')
with gzip.open(RESOURCE,'wb',compresslevel=9) as f:
    f.write(struct.pack('>III',MAGIC,2,len(all_groups)))
    total=0
    for part,rgb,data in all_groups:
        if data.shape[0]%3:raise RuntimeError('Bad vertex count')
        f.write(struct.pack('>BfffI',part,*rgb,len(data)))
        f.write(data.astype('>f4').tobytes())
        total+=len(data)
print('CJDM groups',len(all_groups),'vertices',total,'triangles',total//3)

# Export editable OBJ/MTL grouped by animated part and material.
mtl_names={tuple(round(v,6) for v in rgb):mat for mat,rgb in MATS.items()}
for idx,(part,rgb,data) in enumerate(all_groups):
    key=tuple(round(v,6) for v in rgb)
    if key not in mtl_names:
        name=f'original_part_{part}_{idx}'
        mtl_names[key]=name
        MATS[name]=rgb
mtl=MODEL_DIR/'Celestial_Judgment_Reference_Dragon.mtl'
obj=MODEL_DIR/'Celestial_Judgment_Reference_Dragon.obj'
with open(mtl,'w') as f:
    f.write('# Celestial Judgment cosmic dragon – layered material palette\n')
    for name,c in MATS.items():
        f.write(f'newmtl {name}\nKa {c[0]*.28:.4f} {c[1]*.28:.4f} {c[2]*.28:.4f}\nKd {c[0]:.4f} {c[1]:.4f} {c[2]:.4f}\nKs .30 .30 .42\nNs 72\n')
with open(obj,'w') as f:
    f.write('mtllib '+mtl.name+'\n');offset=1
    for part,rgb,data in all_groups:
        name=mtl_names.get(tuple(round(x,6) for x in rgb),'custom_'+str(part))
        f.write(f'\ng part_{part}_{name}\nusemtl {name}\n')
        for tri in data.reshape(-1,3,4):
            for v in tri:f.write(f'v {v[0]:.6f} {v[1]:.6f} {v[2]:.6f}\n')
            f.write(f'f {offset} {offset+1} {offset+2}\n');offset+=3

# GLB: named mesh nodes preserve the animated body-part groupings for Blender/Blockbench.
try:
    import trimesh
    scene=trimesh.Scene()
    names={0:'Torso_Armor',1:'Left_Wing',2:'Right_Wing',3:'Neck_Mane',4:'Tail',5:'Lower_Jaw',6:'Front_Left_Leg',7:'Front_Right_Leg',8:'Hind_Left_Leg',9:'Hind_Right_Leg',10:'Skull'}
    for part,rgb,data in all_groups:
        xyz=data[:,:3].astype(np.float32); shade=data[:,3]
        col=np.clip(np.array(rgb)[None,:]*shade[:,None],0,1)
        vc=np.column_stack([col,np.ones(len(col))])
        mesh=trimesh.Trimesh(vertices=xyz,faces=np.arange(len(xyz)).reshape(-1,3),process=False)
        mesh.visual.vertex_colors=(vc*255).astype(np.uint8)
        material=names.get(part,'Part')+'_'+mtl_names.get(rgb,'detail')
        scene.add_geometry(mesh,node_name=material,geom_name=material)
    scene.export(MODEL_DIR/'Celestial_Judgment_Reference_Dragon.glb')
except Exception as exc:
    print('GLB export warning:',exc)

# Rig reference for future animation authoring.
rig={
  'model':'Celestial_Judgment_Reference_Dragon', 'binary_format':'CJDM v2',
  'animation_parts':{
    '0':{'name':'torso_and_armor','pivot':[0,0,0]},
    '1':{'name':'left_wing','pivot':[-0.56,0.70,0.65]},
    '2':{'name':'right_wing','pivot':[0.56,0.70,0.65]},
    '3':{'name':'neck_mane','pivot':[0,0.34,0.88]},
    '4':{'name':'tail','pivot':[0,0.02,-0.96]},
    '5':{'name':'lower_jaw','pivot':[0,0.18,3.10]},
    '6':{'name':'front_left_leg','pivot':[-0.60,0.05,0.95]},
    '7':{'name':'front_right_leg','pivot':[0.60,0.05,0.95]},
    '8':{'name':'hind_left_leg','pivot':[-0.52,-0.05,-0.80]},
    '9':{'name':'hind_right_leg','pivot':[0.52,-0.05,-0.80]},
    '10':{'name':'skull_and_horns','pivot':[0,0.48,2.58]}
  },
  'notes':['Runtime mesh stays shader-independent using position/color vertices.',
           'OBJ and GLB are static bind-pose exports; runtime Java animates groups 1–10.']
}
(MODEL_DIR/'DragonRig.json').write_text(json.dumps(rig,indent=2))
(MODEL_DIR/'build_dragon_model.py').write_text(Path(__file__).read_text())
print('OBJ/MTL/GLB and rig sources exported')
