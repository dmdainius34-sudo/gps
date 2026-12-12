# Flat Top bokštinis kranas (pagal Terex CTT 331-16 HD23): procedūrinis modelis, CRN2 formatas
import struct,sys,math,pickle
H0=30.0          # stiebo vardinis aukštis (fiksuotos dalies z normuojama 0..1)
JZ=2.0           # strėlės apačia virš sukimosi lygio
JH=1.6           # strėlės aukštis (trikampis pjūvis)
JW=0.9           # pusė strėlės pločio
JIB=50.0; TAIL=17.0; TR=25.0
ROPE_TOP=JZ-0.45; HOOK_TOP=-6.0; HOOK_BOT=HOOK_TOP-1.5
BLACK=(0.13,0.13,0.14); ORANGE=(0.88,0.33,0.16); WHITE=(0.93,0.92,0.88); GREY=(0.62,0.63,0.64)
CONC=(0.80,0.79,0.75); GLASS=(0.25,0.33,0.42); TEAL=(0.10,0.55,0.55); YEL=(0.95,0.75,0.10); DARK=(0.30,0.30,0.32)
def sub(a,b): return (a[0]-b[0],a[1]-b[1],a[2]-b[2])
def cross(a,b): return (a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])
def nrm(a):
    l=math.sqrt(sum(x*x for x in a)) or 1; return tuple(x/l for x in a)
F=[(0,1,3),(0,3,2),(4,6,7),(4,7,5),(0,4,5),(0,5,1),(2,3,7),(2,7,6),(0,2,6),(0,6,4),(1,5,7),(1,7,3)]
def boxaa(out,a,b,col,kind):
    v=[(x,y,z) for x in (a[0],b[0]) for y in (a[1],b[1]) for z in (a[2],b[2])]
    for f in F: out.append((col,kind,[v[i] for i in f]))
def beam(out,p,q,t,col,kind):
    d=nrm(sub(q,p)); up=(0,0,1) if abs(d[2])<0.9 else (1,0,0)
    u=nrm(cross(d,up)); w=cross(d,u); h=t/2
    v=[]
    for e in (p,q):
        for su in (-h,h):
            for sw in (-h,h): v.append(tuple(e[i]+u[i]*su+w[i]*sw for i in range(3)))
    # tvarka: (galas, u, w) -> kaip boxaa (x=galas, y=u, z=w)
    for f in F: out.append((col,kind,[v[i] for i in f]))
def build(lod):
    fixed=[]; rot=[]
    # --- stiebas (fiksuotas, z metrais 0..H0) ---
    m=1.14; c=0.2 if not lod else 0.25
    corners=[(-m,-m),(m,-m),(m,m),(-m,m)]
    for (x,y) in corners: beam(fixed,(x,y,0),(x,y,H0),c,BLACK,0)
    step=1.5 if not lod else 3.0
    n=int(H0/step)
    for k in range(n):
        z0=k*step; z1=z0+step
        for i in range(4):
            a=corners[i]; b=corners[(i+1)%4]
            beam(fixed,(a[0],a[1],z0),(b[0],b[1],z0),0.08 if not lod else 0.12,BLACK,0)
            if not lod or k%2==0:
                s,e=(a,b) if k%2==0 else (b,a)
                beam(fixed,(s[0],s[1],z0),(e[0],e[1],z1),0.07 if not lod else 0.12,BLACK,0)
    # aikštelė stiebo viršuje (pilka, su turėklais)
    boxaa(fixed,(-1.9,-1.9,H0-0.75),(1.9,1.9,H0-0.6),GREY,0)
    if not lod:
        for (x,y) in [(-1.9,-1.9),(1.9,-1.9),(1.9,1.9),(-1.9,1.9)]: beam(fixed,(x,y,H0-0.6),(x,y,H0+0.4),0.05,GREY,0)
        for i in range(4):
            a=[(-1.9,-1.9),(1.9,-1.9),(1.9,1.9),(-1.9,1.9)][i]; b=[(-1.9,-1.9),(1.9,-1.9),(1.9,1.9),(-1.9,1.9)][(i+1)%4]
            beam(fixed,(a[0],a[1],H0+0.4),(b[0],b[1],H0+0.4),0.05,GREY,0)
    # --- sukimo mazgas (oranžinis, z nuo sukimosi lygio) ---
    boxaa(rot,(-1.4,-1.4,0),(1.4,1.4,0.6),ORANGE,1)                 # atraminis žiedas / platforma
    for (x,y) in [(-1.1,-1.1),(1.1,-1.1),(1.1,1.1),(-1.1,1.1)]: beam(rot,(x,y,0.6),(x*0.8,y*0.8,JZ),0.18,ORANGE,1)
    for (a,b) in [((-1.1,-1.1),(1.1,1.1)),((1.1,-1.1),(-1.1,1.1))]:
        beam(rot,(a[0],a[1],0.6),(b[0]*0.8,b[1]*0.8,JZ),0.1,ORANGE,1)
    boxaa(rot,(-1.3,-1.6,JZ-0.25),(1.3,1.6,JZ),ORANGE,1)            # strėlės atrama
    # kabina (kairėje, žiūrint išilgai strėlės)
    boxaa(rot,(-3.4,-0.2,0.5),(-1.4,1.9,2.7),WHITE,1)
    boxaa(rot,(-3.45,1.9,1.4),(-1.5,1.95,2.6),GLASS,1)              # priekinis langas
    boxaa(rot,(-3.45,0.0,1.4),(-3.4,1.8,2.6),GLASS,1)               # šoninis langas
    # --- strėlė: trikampis pjūvis, apatinės juostos x=±JW, viršutinė x=0 ---
    def sect_col(y):
        return ORANGE if (y<12 or 20<=y<26) else WHITE
    pstep=2.0 if not lod else 4.0
    y=1.2
    zt=JZ+JH
    while y<JIB-0.01:
        y1=min(JIB,y+pstep); col=sect_col(y)
        beam(rot,(-JW,y,JZ),(-JW,y1,JZ),0.16,col,1); beam(rot,(JW,y,JZ),(JW,y1,JZ),0.16,col,1)
        beam(rot,(0,y,zt),(0,y1,zt),0.14,col,1)
        beam(rot,(-JW,y,JZ),(JW,y,JZ),0.07,col,1)
        beam(rot,(-JW,y,JZ),(0,y1,zt),0.06,col,1); beam(rot,(JW,y,JZ),(0,y1,zt),0.06,col,1)
        if not lod: beam(rot,(-JW,y,JZ),(JW,y1,JZ),0.05,col,1)
        y=y1
    beam(rot,(-JW,JIB,JZ),(JW,JIB,JZ),0.1,WHITE,1); beam(rot,(-JW,JIB,JZ),(0,JIB,zt),0.08,WHITE,1); beam(rot,(JW,JIB,JZ),(0,JIB,zt),0.08,WHITE,1)
    # strėlės šaknis virš kabinos (oranžinė viršūnėlė – „Flat Top“ be bokštelio)
    beam(rot,(-JW,-1.2,JZ),(0,1.2,zt),0.1,ORANGE,1); beam(rot,(JW,-1.2,JZ),(0,1.2,zt),0.1,ORANGE,1)
    # --- uodega (atsvarų strėlė): dvi sijos, takas su turėklais ---
    ty=-1.2; tz=JZ
    beam(rot,(-JW,ty,tz),(-JW,-TAIL,tz),0.22,ORANGE,1); beam(rot,(JW,ty,tz),(JW,-TAIL,tz),0.22,ORANGE,1)
    boxaa(rot,(-JW,-TAIL,tz+0.1),(JW,ty,tz+0.16),GREY,1)             # takas
    yy=ty
    while yy>-TAIL+0.01:
        y1=max(-TAIL,yy-(2.0 if not lod else 4.0))
        beam(rot,(-JW,yy,tz),(JW,yy,tz),0.08,ORANGE,1)
        if not lod:
            beam(rot,(-JW-0.05,yy,tz+0.16),(-JW-0.05,yy,tz+1.1),0.04,WHITE,1); beam(rot,(JW+0.05,yy,tz+0.16),(JW+0.05,yy,tz+1.1),0.04,WHITE,1)
            beam(rot,(-JW-0.05,yy,tz+1.1),(-JW-0.05,y1,tz+1.1),0.04,WHITE,1); beam(rot,(JW+0.05,yy,tz+1.1),(JW+0.05,y1,tz+1.1),0.04,WHITE,1)
        yy=y1
    # gervė ir spinta uodegoje
    boxaa(rot,(-0.8,-6.5,tz+0.16),(0.8,-4.3,tz+1.4),DARK,1)
    boxaa(rot,(-0.7,-9.0,tz+0.16),(0.7,-7.6,tz+1.2),GREY,1)
    boxaa(rot,(-0.9,-TAIL+0.4,tz+1.3),(0.9,-TAIL+0.6,tz+2.3),TEAL,4)  # žalia lenta (kaip nuotraukoje) – kartu su atsvarais
    # atsvarai: betono blokai uodegos gale, kabo žemyn
    boxaa(rot,(-1.0,-TAIL,tz-2.6),(1.0,-TAIL+2.2,tz+0.1),CONC,4)
    if not lod:
        for k in range(1,4): boxaa(rot,(-1.02,-TAIL+0.55*k,tz-2.6),(1.02,-TAIL+0.55*k+0.03,tz+0.1),GREY,4)
    # --- karutis, lynai, kablys ---
    boxaa(rot,(-0.8,TR-0.8,JZ-0.45),(0.8,TR+0.8,JZ-0.05),ORANGE,5)
    for x in (-0.25,0.25): beam(rot,(x,TR,ROPE_TOP),(x,TR,HOOK_TOP),0.04,DARK,3)
    boxaa(rot,(-0.35,TR-0.25,HOOK_TOP-0.9),(0.35,TR+0.25,HOOK_TOP),ORANGE,2)
    boxaa(rot,(-0.08,TR-0.08,HOOK_BOT),(0.08,TR+0.08,HOOK_TOP-0.9),YEL,2)
    return fixed,rot
def pack(fixed,rot):
    out=bytearray(); n=0
    for (col,kind,t) in fixed+rot:
        v=[]
        for p in t:
            if kind==0: v+=[p[0],p[1],p[2]/H0]
            else: v+=list(p)
        out+=struct.pack('<9f',*v)+bytes(int(max(0,min(1,k))*255) for k in col)+bytes([kind]); n+=1
    return struct.pack('<I',n)+out, n
a,na=pack(*build(False)); b,nb=pack(*build(True))
open(sys.argv[1],'wb').write(b'CRN2'+a+b); print(na,nb)
# peržiūrai (render.py formatas): stiebas H0 aukščio, sukama dalis ant viršaus
fx,rt=build(False)
pk=[]
for (col,kind,t) in fx: pk.append(('f',col+(1.0,),[tuple(p) for p in t]))
for (col,kind,t) in rt: pk.append(('r',col+(1.0,),[(p[0],p[1],p[2]+H0) for p in t]))
pickle.dump(pk,open(sys.argv[2],'wb'))
print('cab0',0.5,'jibZ',JZ+JH/2,'apex',JZ+JH,'rope',ROPE_TOP,'hookTop',HOOK_TOP,'loadBot',HOOK_BOT)
