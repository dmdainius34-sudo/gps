# Flat Top bokštinis kranas pagal Terex CTT 331-16 HD23 (lankstinukas + vartotojo nuotraukos 2026-12-14): procedūrinis modelis, CRN2.
# Krano aukštis (projekto Ho) – nuo pagrindo (0, kur kranas stovi) iki sukimosi pradžios (atraminio žiedo); viskas virš jo – sukasi.
# Rūšys (paskutinis baitas): 0 – stiebas (z normuojama 0..1 → 0..Ho−SUP), 6 – nesisukanti bokšto viršaus dalis (z metrais nuo
# sukimosi lygio, ≤ 0): atraminio žiedo pagrindas ir montažinės aikštelės; 1 – sukasi (y ištempiama pagal strėlės / uodegos ilgį);
# 2 – kablys su kroviniu; 3 – lynas; 4 – uodegos galas (atsvarai, gervė, galinė aikštelė – pastumiami, ne ištempiami); 5 – karutis.
# Sukimosi dalies z – nuo sukimosi lygio (Ho). Kabina kairėje, žiūrint išilgai strėlės (programa ją atspindi į dešinę – C.cabR).
# Paleidimas: python3 flat_top_gen.py crane_ft.bin [flat.pkl]
import struct,sys,math,pickle
H0=36.0          # stiebo vardinis aukštis generatoriuje (kind 0 z normuojama)
SUP=0.85         # nesisuka virš stiebo grotelių: apatinis masyvus žiedas (0,85 m) tiesiai ant bokšto sekcijos (vartotojo kranas – be TSK 212); jo viršus (guolis) = Ho
MW=2.44          # stiebo sekcija TS 212 / TSK 212 – išorinis plotis 8'0", m (Arcomet)
CHT=0.2          # stiebo juostų storis
MC=MW/2-CHT/2    # juostų ašys
RU=0.8           # viršutinis (sukamas) masyvus žiedas: guolis, flanšai, būgnas
CTH=3.61         # Cab Tower Section for LX Cabin – aukštis 11'10" (Arcomet)
JZ=RU+CTH        # strėlės apatinės juostos (karučio bėgiai) virš sukimosi lygio – kabinos stogo aukštyje
JH=1.70          # strėlės aukštis (trikampis pjūvis; sekcija 1,87 × 1,86 m pagal Terex duomenų lapą)
JW=0.855         # pusė strėlės pločio (apatinių juostų ašys; plotis 1,88 m)
APX=JZ+2.49-0.17 # (sekcijos 14 viršus) galvos viršus = strėlės viršutinė juosta: be kupros – horizontali santvara per galvą (vartotojas, BC cranes / Terex nuotraukos)
YR=7.2           # strėlės šaknies sekcija (viršutinė juosta kyla į viršūnę) iki y
TZ=JZ-0.1-0.3    # uodegos šoninių sijų apačia: viršus 0,1 m žemiau sekcijos 14 apačios, sija žema (0,3 m – vartotojas)
TGH=0.3          # uodegos šoninių sijų aukštis (siaura sija)
TW=0.7           # uodegos šoninės sijos – siauriau nei sekcijos 14 apatinės juostos (±0,855)
TWO=TW+0.6       # uodegos tako išorinis kraštas (turėklai)
YT=1.2+3*15.8/8  # uodegos viršutinė santvara (nuo galvos) iki y = −YT (šoninių santvarų mazge); toliau – tempikliai iki uodegos galo
# strėlės sekcijos (Arcomet CTT 331-16 dalių sąrašas: ilgis, aukštis m; plotis 1,88): 45 m – 14, 15, 4, 5, 6, 7 ir galas 2,26 m
# (14 – per galvą: pusė virš uodegos; vidinė dalis 14 + 15, išorinė 40 m – 4 5 6 T, 45 m – + 7)
# 8 strėlės ilgiai (Arcomet): 40 m – 14 15 4 5 6 + galas; kiekviena papildoma ~5 m sekcija (7…13) – +5 m, iki 75 m.
# Papildomos sekcijos – rūšys 21…27 (programa rodo tiek, kiek reikia pagal siekį), galas – rūšis 30 (pastumiamas už paskutinės).
JSECS=[('14',11.96,2.49,'B',1),('15',10.21,2.51,'W',1),('4',5.38,2.54,'W',1),('5',10.29,2.54,'W',1),('6',10.29,2.18,'W',1),
       ('7',5.28,2.18,'W',21),('8',5.26,1.85,'W',22),('9',5.23,1.85,'W',23),('10',5.18,1.85,'W',24),('11',5.16,1.85,'W',25),
       ('12',5.13,1.85,'W',26),('13',5.11,1.85,'W',27)]   # B – Terex raudona (modelyje mėlyna)
TAPER={'5':(2.18,0.5),'7':(1.85,1.0)}   # lankstinuko brėžinys: 5 žemėja pirmus ~5 m (2,54→2,18), 7 – visu ilgiu (2,18→1,85)
JTIP=0.0   # P1 (Jib Tip / punta) – galo uždarymas su skridiniu, ne santvaros sekcija: paskutinė sekcija baigiasi kablys + 1,3 m. Anksčiau 1,3 — galas P1: lankstinukai – kablys prie ribotuvo 1,3 m iki strėlės galo (CTT-181 – 1,5: 65 + 1,5 = 66,5 m); Arcomet 2,26 m – su jungtimi
S14Y0=1.2-0.5*11.96   # sekcija 14: kvadratinė pusė – virš uodegos ir galvos (iki galvos priekio y = +1,2), tada susieina į trikampį
JIB=S14Y0+sum(x[1] for x in JSECS if x[4]==1)+JTIP; TAIL=17.0; TR=25.0   # JIB – 40 m konfigūracijos galas
CAB0=JZ-0.05-2.11   # LX kabinos (aukštis 2,11 m) grindys virš sukimosi lygio: stogas iki strėlės apačios (vartotojas)
PF=-SUP-1.1      # montažinių krepšių grindys (m nuo sukimosi lygio) – kabo ~1 m žemiau stiebo viršaus (vartotojas)
PO=MW/2+0.85     # aikštelių išorinis kraštas nuo ašies
CWL=2.2          # atsvarų paketo ilgis išilgai uodegos
ROPE_TOP=JZ-0.45; HOOK_TOP=-6.0; HOOK_BOT=HOOK_TOP-2.01   # kėlimo blokas 0,61 × 1,19 × 2,01 m (Combination Load Block)
# „Terex raudona“ modelyje – mėlyna: raudona rodo susidūrimus (vartotojas 2026-12-12)
BLUE=(0.16,0.40,0.85); WHITE=(0.93,0.92,0.88); CABW=(0.96,0.95,0.92); MAST=(0.17,0.17,0.18); GREY=(0.62,0.63,0.64)
GALV=(0.72,0.73,0.74); GRATE=(0.62,0.63,0.64); MESHD=(0.20,0.21,0.22); CONC=(0.80,0.79,0.75); CONC2=(0.70,0.69,0.65); GLASS=(0.04,0.05,0.07)
TEAL=(0.10,0.55,0.55); RUST=(0.55,0.30,0.18); ROPE1=(0.36,0.37,0.38); MOTOR=(0.16,0.20,0.19); MOTOR2=(0.22,0.27,0.25); LIMIT=(0.78,0.68,0.52); ROPE2=(0.48,0.49,0.50); YEL=(0.95,0.75,0.10); DARK=(0.28,0.28,0.30)
def sub(a,b): return (a[0]-b[0],a[1]-b[1],a[2]-b[2])
def cross(a,b): return (a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])
def nrm(a):
    l=math.sqrt(sum(x*x for x in a)) or 1; return tuple(x/l for x in a)
def lerp(a,b,t): return tuple(a[i]+(b[i]-a[i])*t for i in range(3))
# 8 viršūnės: indeksas = ix*4 + iy*2 + iz
F=[(0,1,3),(0,3,2),(4,6,7),(4,7,5),(0,4,5),(0,5,1),(2,3,7),(2,7,6),(0,2,6),(0,6,4),(1,5,7),(1,7,3)]
def hexa(out,v,col,kind):
    for f in F: out.append((col,kind,[v[i] for i in f]))
def boxaa(out,a,b,col,kind):
    hexa(out,[(x,y,z) for x in (a[0],b[0]) for y in (a[1],b[1]) for z in (a[2],b[2])],col,kind)
def frustum(out,z0,h0,z1,h1,col,kind):
    """Kvadratinė nupjauta piramidė apie ašį: apačia z0 (pusė pločio h0), viršus z1 (h1)."""
    hexa(out,[(sx*(h0 if iz==0 else h1),sy*(h0 if iz==0 else h1),(z0,z1)[iz]) for sx in (-1,1) for sy in (-1,1) for iz in (0,1)],col,kind)
def cyl(out,p,q,r,n,col,kind):
    """n-kampis cilindras ašimi p→q (su dangteliais)."""
    d=nrm(sub(q,p)); up=(0,0,1) if abs(d[2])<0.9 else (1,0,0)
    u=nrm(cross(d,up)); w=cross(d,u)
    ring=[tuple(r*(math.cos(2*math.pi*(i+0.5)/n)*u[j]+math.sin(2*math.pi*(i+0.5)/n)*w[j]) for j in range(3)) for i in range(n)]
    for i in range(n):
        a=ring[i]; b=ring[(i+1)%n]
        A0=tuple(p[j]+a[j] for j in range(3)); B0=tuple(p[j]+b[j] for j in range(3)); A1=tuple(q[j]+a[j] for j in range(3)); B1=tuple(q[j]+b[j] for j in range(3))
        out.append((col,kind,[A0,B0,B1])); out.append((col,kind,[A0,B1,A1]))
        out.append((col,kind,[p,B0,A0])); out.append((col,kind,[q,A1,B1]))
def holed(out,z0,h0,z1,h1,r,col,kind,n=16):
    """Kvadratinis kūnas (apačioje pusplotis h0, viršuje h1 – nupjauta piramidė arba dėžė) su apvalia skyle per vidurį (spindulys r)."""
    def sq(t,h): c=math.cos(t); s_=math.sin(t); m=max(abs(c),abs(s_)); return (h*c/m,h*s_/m)
    for i in range(n):
        t0=2*math.pi*i/n; t1=2*math.pi*(i+1)/n
        c0=(r*math.cos(t0),r*math.sin(t0)); c1=(r*math.cos(t1),r*math.sin(t1))
        for (z,h) in ((z0,h0),(z1,h1)):
            a=sq(t0,h); b=sq(t1,h)
            out.append((col,kind,[(c0[0],c0[1],z),(a[0],a[1],z),(b[0],b[1],z)])); out.append((col,kind,[(c0[0],c0[1],z),(b[0],b[1],z),(c1[0],c1[1],z)]))
        a0=sq(t0,h0); b0=sq(t1,h0); a1=sq(t0,h1); b1=sq(t1,h1)
        out.append((col,kind,[(a0[0],a0[1],z0),(b0[0],b0[1],z0),(b1[0],b1[1],z1)])); out.append((col,kind,[(a0[0],a0[1],z0),(b1[0],b1[1],z1),(a1[0],a1[1],z1)]))
        out.append((col,kind,[(c0[0],c0[1],z0),(c1[0],c1[1],z0),(c1[0],c1[1],z1)])); out.append((col,kind,[(c0[0],c0[1],z0),(c1[0],c1[1],z1),(c0[0],c0[1],z1)]))
def tube(out,ro,ri,z0,z1,col,kind,n=24):
    """Vamzdis (žiedas): išorinis ro, vidinis ri spindulys."""
    for i in range(n):
        t0=2*math.pi*i/n; t1=2*math.pi*(i+1)/n
        o0=(ro*math.cos(t0),ro*math.sin(t0)); o1=(ro*math.cos(t1),ro*math.sin(t1)); i0=(ri*math.cos(t0),ri*math.sin(t0)); i1=(ri*math.cos(t1),ri*math.sin(t1))
        for (a,b) in ((o0,o1),(i0,i1)):
            out.append((col,kind,[(a[0],a[1],z0),(b[0],b[1],z0),(b[0],b[1],z1)])); out.append((col,kind,[(a[0],a[1],z0),(b[0],b[1],z1),(a[0],a[1],z1)]))
        for z in (z0,z1):
            out.append((col,kind,[(i0[0],i0[1],z),(o0[0],o0[1],z),(o1[0],o1[1],z)])); out.append((col,kind,[(i0[0],i0[1],z),(o1[0],o1[1],z),(i1[0],i1[1],z)]))
def prism(out,r,z0,z1,n,col,kind):
    cyl(out,(0,0,z0),(0,0,z1),r,n,col,kind)
def beam(out,p,q,t,col,kind):
    d=nrm(sub(q,p)); up=(0,0,1) if abs(d[2])<0.9 else (1,0,0)
    u=nrm(cross(d,up)); w=cross(d,u); h=t/2
    v=[]
    for e in (p,q):
        for su in (-h,h):
            for sw in (-h,h): v.append(tuple(e[i]+u[i]*su+w[i]*sw for i in range(3)))
    hexa(out,v,col,kind)
def truss(out,A,B,col,kind,tv,td,diag0=0,verts=True,first=True,last=True):
    """Santvaros plokštuma tarp dviejų juostų mazgų sąrašų A ir B (vienodo ilgio): stovai kiekviename mazge, įstrižainės pakaitomis."""
    n=len(A)-1
    for k in range(n+1):
        if verts and (k>0 or first) and (k<n or last): beam(out,A[k],B[k],tv,col,kind)
        if k<n:
            if (k+diag0)%2==0: beam(out,A[k],B[k+1],td,col,kind)
            else: beam(out,B[k],A[k+1],td,col,kind)
def chord(out,P,t,col,kind):
    for k in range(len(P)-1): beam(out,P[k],P[k+1],t,col,kind)
def railing(out,pts,zf,col,kind,lod,step=1.0,t=0.05):
    """Turėklai palei laužtę pts (x, y) ant grindų zf: stovai ~kas step m, viršutinis (1,1 m) ir vidurinis (0,55 m, tik detaliame) skersiniai."""
    for i in range(len(pts)-1):
        a=pts[i]; b=pts[i+1]; L=math.hypot(b[0]-a[0],b[1]-a[1]); n=max(1,int(round(L/(step if not lod else step*2))))
        for k in range(n+1 if i==len(pts)-2 else n):
            x=a[0]+(b[0]-a[0])*k/n; y=a[1]+(b[1]-a[1])*k/n
            beam(out,(x,y,zf),(x,y,zf+1.1),t,col,kind)
        beam(out,(a[0],a[1],zf+1.1),(b[0],b[1],zf+1.1),t,col,kind)
        if not lod: beam(out,(a[0],a[1],zf+0.55),(b[0],b[1],zf+0.55),t*0.8,col,kind)
def nodes(y0,y1,step):
    n=max(1,int(round(abs(y1-y0)/step))); return [y0+(y1-y0)*k/n for k in range(n+1)]
def grate(out,x0,x1,y0,y1,z,kind,lod):
    """Tinklinės grotelės: viena plokštuma iš nepersidengiančių juostelių (šviesus strypelis / tamsi akutė) – sluoksniai nebeišlenda
    vienas per kitą (dailininko algoritmas); tolimame modelyje – plokštė."""
    if lod: boxaa(out,(x0,y0,z),(x1,y1,z+0.04),GRATE,kind); return
    zt=z+0.04; L=abs(y1-y0); n=max(1,int(L/0.11)); sg=1 if y1>y0 else -1
    for k in range(n):
        ya=y0+sg*L*k/n; yb=y0+sg*L*(k+1)/n; ym=ya+sg*0.03
        for (a,b,c) in ((ya,ym,GRATE),(ym,yb,MESHD)):
            P=[(x0,a,zt),(x1,a,zt),(x1,b,zt),(x0,b,zt)]
            out.append((c,kind,[P[0],P[1],P[2]])); out.append((c,kind,[P[0],P[2],P[3]]))
def sec14(out,ys,col,lod,kind=1):
    """Jib Section No. 14 (11,96 × 1,88 × 2,49 m; vartotojo brėžinys): prie galvos – stačiakampis pjūvis (4 juostos), per vidurį
    viršutinės juostos susieina į vieną (trikampis viršaus plokštumoje), toliau – trikampis pjūvis iki sekcijos Nr. 4."""
    L=11.96; W=JW; H=2.49-0.17; b=beam; Z=JZ
    f=[0,0.25,0.5,0.66,0.83,1.0] if not lod else [0,0.5,0.66,1.0]
    yy=[ys+L*t for t in f]
    def tops(t):   # viršutinių juostų x: kvadratas → susieina į 0
        if t<=0.5: return (-W,W)
        if t>=0.66: return (0.0,0.0)
        a=W*(0.66-t)/0.16; return (-a,a)
    for i in range(len(yy)-1):
        y0,y1=yy[i],yy[i+1]; t0,t1=f[i],f[i+1]; heavy=t0<0.5
        a0=tops(t0); a1=tops(t1)
        for k,sx in enumerate((-1,1)):
            b(out,(sx*W,y0,Z),(sx*W,y1,Z),0.2,col,kind)                                   # apatinės juostos
            if not (a0[k]==0 and a1[k]==0 and k==1): b(out,(a0[k],y0,Z+H),(a1[k],y1,Z+H),0.18,col,kind)   # viršutinė(s)
            b(out,(sx*W,y0,Z),(a0[k],y0,Z+H),0.14 if i==0 else 0.09,col,kind)                # stovas
            b(out,(a0[k],y0,Z+H),(sx*W,y1,Z),0.09,col,kind)                                   # įstrižainė
            if heavy and not lod: b(out,(sx*W,y0,Z),(a1[k],y1,Z+H),0.09,col,kind)            # kryžminė (kvadratinė dalis)
            if t1<=0.5 and not lod: b(out,(sx*W,y0,Z+H*0.5),(sx*W,y1,Z+H*0.5),0.08,col,kind)   # vidurinis išilginis
        b(out,(-W,y0,Z),(W,y0,Z),0.12,col,kind)
        if a0[0]!=a0[1]: b(out,(a0[0],y0,Z+H),(a0[1],y0,Z+H),0.12,col,kind)
        if not lod: b(out,(-W,y0,Z) if i%2==0 else (W,y0,Z),(W,y1,Z) if i%2==0 else (-W,y1,Z),0.07,col,kind)
        if a0[0]!=a0[1] and a1[0]!=a1[1] and not lod: b(out,(a0[1],y0,Z+H),(a1[0],y1,Z+H),0.07,col,kind)
    # galai: prie galvos – stačiakampis rėmas su įstrižaine, prie sekcijos 4 – trikampis
    # (galinio rėmo įstrižainės nėra – pro jį eina takas; vartotojas)
    for sx in (-1,1): b(out,(sx*W,ys+L,Z),(0,ys+L,Z+H),0.16,col,kind)
    b(out,(-W,ys+L,Z),(W,ys+L,Z),0.16,col,kind)
    return ys+L
def build(lod):
    fixed=[]; top=[]; rot=[]
    # ---------- stiebas (nesisuka; z 0..H0 → 0..Ho−SUP) ----------
    corners=[(-MC,-MC),(MC,-MC),(MC,MC),(-MC,MC)]
    for (x,y) in corners: beam(fixed,(x,y,0),(x,y,H0),CHT if not lod else 0.24,MAST,0)
    bay=1.8 if not lod else 4.5
    n=int(round(H0/bay))
    for k in range(n+1):
        z0=H0*k/n
        for i in range(4):
            a=corners[i]; b=corners[(i+1)%4]
            beam(fixed,(a[0],a[1],z0),(b[0],b[1],z0),0.09 if not lod else 0.12,MAST,0)
            if k<n:
                z1=H0*(k+1)/n
                s,e=(a,b) if (k+i)%2==0 else (b,a)
                beam(fixed,(s[0],s[1],z0),(e[0],e[1],z1),0.08 if not lod else 0.12,MAST,0)
    for (x,y) in corners: boxaa(fixed,(x-0.25,y-0.25,0),(x+0.25,y+0.25,0.15),GREY,0)   # pagrindo atramos
    # ---------- nesisukanti viršaus dalis (z nuo sukimosi lygio, ≤ 0): krepšiai bokšto viršuje, apatinis masyvus žiedas ----------
    # (vartotojo CTT 331 – be TSK 212: apatinis žiedas tiesiai ant bokšto sekcijos)
    zr=-SUP                                                                              # bokšto viršus = apatinio žiedo apačia
    # du pakabinti krepšiai bokšto viršuje, priešingose pusėse (x−, x+), grindys ~1,25 m žemiau bokšto viršaus
    a=MW/2; zf=zr-1.25
    for sx in (-1,1):
        x0,x1=(a,PO) if sx>0 else (-PO,-a)
        grate(top,x0,x1,-a,a,zf,6,lod)
        xo=sx*PO
        railing(top,[(sx*a,-a),(xo,-a),(xo,a),(sx*a,a)],zf,GALV,6,lod)
        for y in (-a+0.1,a-0.1): beam(top,(xo,y,zf+1.1),(sx*MC,y,zr-0.05),0.05,GALV,6)
    # aikštelė su liuku bokšto viduje – krepšių grindų lygyje (vartotojas); kopėčios iš apačios pro liuką iki žiedo
    hx0,hx1,hy0,hy1=0.3,1.05,0.45,1.15
    grate(top,-a,hx0,-a,a,zf,6,lod); grate(top,hx0,a,-a,hy0,zf,6,lod); grate(top,hx0,a,hy1,a,zf,6,lod); grate(top,hx1,a,hy0,hy1,zf,6,lod)
    for (a1,b1,c1,d1) in ((hx0,hy0,hx1,hy0+0.04),(hx0,hy1-0.04,hx1,hy1),(hx0,hy0,hx0+0.04,hy1),(hx1-0.04,hy0,hx1,hy1)): boxaa(top,(a1,b1,zf),(c1,d1,zf+0.08),DARK,6)
    if not lod:
        for x in (0.5,0.85): beam(top,(x,1.12,zf-4.0),(x,1.12,zr),0.05,GALV,6)
        for k in range(1,14): zz=zf-4.0+(zr-zf+4.0)*k/14; beam(top,(0.5,1.12,zz),(0.85,1.12,zz),0.035,GALV,6)
    # apatinis masyvus kvadratinis žiedas (nesisuka): juosta ant bokšto sekcijos (2,5 m – beveik sekcijos 2,44 pločio, vartotojas), siaurėja į viršų, padas guoliui
    HR=0.45   # apvali skylė per abu žiedus ir guolį – pro ją laipioja kranistas (vartotojas)
    holed(top,zr,1.25,zr+0.25,1.25,HR,BLUE,6)
    holed(top,zr+0.25,1.25,zr+0.7,1.15,HR,BLUE,6)
    holed(top,-0.15,1.15,0.0,1.15,HR,BLUE,6)
    # ---------- sukasi (z nuo sukimosi lygio): guolis, viršutinis masyvus žiedas, pavaros, galvos rėmas ----------
    tube(rot,1.1,HR,0.0,0.08,DARK,1)                                                    # sukimo guolis (Ho – jo apačia)
    holed(rot,0.08,1.15,0.18,1.15,HR,BLUE,1)                                              # apatinis flanšas
    tube(rot,1.05,HR,0.18,0.68,BLUE,1)                                                  # būgnas
    holed(rot,0.68,1.25,RU,1.25,HR,BLUE,1)                                            # viršutinis flanšas
    if not lod:                                                                         # kopėčios pro skylę: nuo aikštelės su liuku į galvą
        for x in (-0.18,0.18): beam(rot,(x,0.3,zr-1.25),(x,0.3,RU+1.2),0.04,GALV,1)
        for k in range(1,9): zz=zr-1.25+(RU+1.2-zr+1.25)*k/9; beam(rot,(-0.18,0.3,zz),(0.18,0.3,zz),0.03,GALV,1)
    for k in range(4):                                                                  # 4 sukimo pavaros viduje aplink angą
        an=math.radians(45+90*k); x=0.72*math.cos(an); y=0.72*math.sin(an)
        cyl(rot,(x,y,RU),(x,y,RU+0.15),0.2,10,GREY,1); cyl(rot,(x,y,RU+0.15),(x,y,RU+0.5),0.16,10,MOTOR,1)
        cyl(rot,(x,y,RU+0.5),(x,y,RU+0.9),0.12,10,GREY,1); cyl(rot,(x,y,RU+0.9),(x,y,RU+1.0),0.08,8,DARK,1)
    # elektros skydinė – plati, siaura ir stačia (vartotojas): stovi ant flanšo prie galvos rėmo šono (priešingai kopėčioms)
    boxaa(rot,(-0.45,-1.1,RU),(0.45,-0.85,RU+1.35),CABW,1)
    boxaa(rot,(-0.02,-0.855,RU+0.1),(0.02,-0.845,RU+1.25),GREY,1)                        # durelių siūlė
    # krepšys priešingoje pusėje nei kabina (x+), šiek tiek aukščiau viršutinio žiedo
    zk=RU+0.15; xa=1.5; xb=2.45
    grate(rot,xa,xb,-0.9,0.9,zk,1,lod); railing(rot,[(xa,-0.9),(xb,-0.9),(xb,0.9),(xa,0.9)],zk,GALV,1,lod)
    for y in (-0.7,0.7): beam(rot,(xa,y,zk-0.05),(1.0,y,RU-0.1),0.07,BLUE,1)
    # Cab Tower Section (2,01 × 2,31 × 3,61): kampų stovai, rėmai apačioje / kabinos grindų lygyje / viršuje; viršuje X, apačioje V
    Px=1.0; Py=1.155; C2=[(-Px,-Py),(Px,-Py),(Px,Py),(-Px,Py)]; zm=CAB0
    for (x,y) in C2: boxaa(rot,(x-0.085,y-0.085,RU),(x+0.085,y+0.085,JZ),BLUE,1)
    for zz in (RU+0.1,zm,JZ-0.1):
        for i in range(4): a_=C2[i]; b_=C2[(i+1)%4]; beam(rot,(a_[0],a_[1],zz),(b_[0],b_[1],zz),0.13,BLUE,1)
    for i in range(4):
        a_=C2[i]; b_=C2[(i+1)%4]; m_=((a_[0]+b_[0])/2,(a_[1]+b_[1])/2)
        beam(rot,(a_[0],a_[1],zm),(b_[0],b_[1],JZ-0.1),0.09,BLUE,1); beam(rot,(b_[0],b_[1],zm),(a_[0],a_[1],JZ-0.1),0.09,BLUE,1)
        beam(rot,(a_[0],a_[1],RU+0.1),(m_[0],m_[1],zm),0.09,BLUE,1); beam(rot,(b_[0],b_[1],RU+0.1),(m_[0],m_[1],zm),0.09,BLUE,1)
    grate(rot,-0.95,Px,-1.1,0.3,zm,1,lod); grate(rot,-0.95,0.3,0.3,1.1,zm,1,lod)          # aikštelė kabinos grindų lygyje (anga kopėčioms)
    if not lod:
        for x in (0.4,0.75): beam(rot,(x,1.05,RU+0.1),(x,1.05,JZ-0.1),0.05,GALV,1)
        for k in range(1,12): zz=RU+0.1+(JZ-RU-0.2)*k/12; beam(rot,(0.4,1.05,zz),(0.75,1.05,zz),0.035,GALV,1)
    # ---------- LX kabina (5'4" × 3'7" × 6'11" → gylis 1,63, plotis 1,09, aukštis 2,11), kairėje, žiūrint išilgai strėlės ----------
    # pagal Terex / Comedil kabinos nuotraukas: balti rėmai, viršutinis priekio kampas nuožulnus – stoglangis su apsaugos grotelėmis,
    # priekyje du stiklai (viršutinis ir apatinis), grindų langas, didelis šoninis langas, durys su langu gale, elektros spinta
    cz=CAB0; X0=-Px-0.2-1.09; X1=-Px-0.2; YB=-0.53; YF=1.1; FT=cz+1.7; CT=cz+2.11; CH=0.4
    # sienos – nepersidengiantys langeliai (rėmas / stiklas toje pačioje plokštumoje): dailininko algoritmas nemaišo stiklo su siena
    W=X1-X0; L=YF-YB
    def rect_has(rs,u,v):
        for r in rs:
            if r[0]<=u<=r[2] and r[1]<=v<=r[3]: return r[4] if len(r)>4 else GLASS
        return None
    def wall(O,U,V,lu,lv,glass,col=CABW):
        """Siena: O kampas, U ir V – vienetiniai kryptys, lu × lv m; glass – stiklo stačiakampiai (u0, v0, u1, v1) m."""
        us=sorted(set([0.0,lu]+[g[0] for g in glass]+[g[2] for g in glass])); vs=sorted(set([0.0,lv]+[g[1] for g in glass]+[g[3] for g in glass]))
        for i in range(len(us)-1):
            for j in range(len(vs)-1):
                u0,u1,v0,v1=us[i],us[i+1],vs[j],vs[j+1]
                c=rect_has(glass,(u0+u1)/2,(v0+v1)/2) or col
                P=[tuple(O[k]+U[k]*u+V[k]*v for k in range(3)) for (u,v) in ((u0,v0),(u1,v0),(u1,v1),(u0,v1))]
                rot.append((c,1,[P[0],P[1],P[2]])); rot.append((c,1,[P[0],P[2],P[3]]))
    def quad(P,c):
        rot.append((c,1,[P[0],P[1],P[2]])); rot.append((c,1,[P[0],P[2],P[3]]))
    fh=FT-cz
    wall((X0,YF,cz),(1,0,0),(0,0,1),W,fh,[(0.07,0.12,W-0.07,0.85),(0.07,1.0,W-0.07,fh-0.07)])
    wall((X0,YB,cz),(1,0,0),(0,1,0),W,L,[(0.12,L-0.7,W-0.12,L-0.08)])
    wall((X0,YB,cz),(0,1,0),(0,0,1),L,fh,[(L-1.0,0.12,L-0.08,0.85),(L-1.0,1.0,L-0.08,fh-0.1)])   # mažas viršutinis langelis gale pašalintas (vartotojas)
    quad([(X0,YB,FT),(X0,YF,FT),(X0,YF-CH,CT),(X0,YB,CT)],CABW)
    wall((X1,YB,cz),(0,1,0),(0,0,1),L,fh,[(L-0.9,0.12,L-0.08,0.85),(L-0.9,1.0,L-0.08,fh-0.1)])
    quad([(X1,YB,FT),(X1,YF,FT),(X1,YF-CH,CT),(X1,YB,CT)],CABW)
    du0,du1,dv0,dv1,fw=0.12,0.92,0.05,1.98,0.04   # durys: tamsus apvadas ir rankena – sienos langeliai (nedingsta)
    wall((X0,YB,cz),(1,0,0),(0,0,1),W,CT-cz,[(0.24,1.0,0.8,1.88),(du0,dv0,du0+fw,dv1,DARK),(du1-fw,dv0,du1,dv1,DARK),(du0,dv1-fw,du1,dv1,DARK),(du0,dv0,du1,dv0+fw,DARK),(du1-0.17,0.95,du1-0.07,1.01,DARK)])
    quad([(X0,YB,CT),(X1,YB,CT),(X1,YF-CH,CT),(X0,YF-CH,CT)],WHITE)
    sl=math.hypot(CH,CT-FT); dv=(0,-CH/sl,(CT-FT)/sl)
    wall((X0,YF,FT),(1,0,0),dv,W,sl,[(0.08,0.05,W-0.08,sl-0.05)])
    nl=(0,(CT-FT)/sl,CH/sl)
    def chp(t,off): return (YF+dv[1]*sl*t+nl[1]*off,FT+dv[2]*sl*t+nl[2]*off)
    for t in ((0.3,0.62) if not lod else (0.5,)):
        yy,zz=chp(t,0.04); beam(rot,(X0+0.06,yy,zz),(X1-0.06,yy,zz),0.03,WHITE,1)
    if not lod:
        for x in (X0+0.35,X1-0.35):
            a1=chp(0.04,0.04); a2=chp(0.96,0.04); beam(rot,(x,a1[0],a1[1]),(x,a2[0],a2[1]),0.03,WHITE,1)
    # elektros dėžutė gale ir laidai į galvos rėmą
    boxaa(rot,(X1-0.36,YB-0.16,cz+0.95),(X1-0.08,YB-0.005,cz+1.4),GREY,1)
    for dx in (-0.04,0.04):
        P=[(X1-0.22+dx,YB-0.08,cz+0.95),(X1-0.22+dx,YB-0.08,cz+0.25),(-Px+dx,YB-0.08,cz+0.25),(-Px+dx,-Py+0.1,cz+0.25)]
        chord(rot,P,0.025,DARK,1)
    # konsolės: kabina pritvirtinta prie galvos rėmo šono (kabinos grindų lygyje)
    for y in (-0.3,0.8):
        beam(rot,(-Px,y,cz-0.08),(X0+0.05,y,cz-0.08),0.14,BLUE,1)
        beam(rot,(-Px,y,cz-0.75),(X0+0.4,y,cz-0.1),0.1,BLUE,1)
    # kranisto kėdė su valdymo svirtimis (matoma pro permatomą stiklą): kėdė žiūri į priekį (+y), po šonais pultai su svirtimis
    def chair(xc,yc,fz):
        CH_=(0.10,0.10,0.12); CH2=(0.20,0.20,0.22)
        cyl(rot,(xc,yc,fz),(xc,yc,fz+0.06),0.28,16 if not lod else 8,CH_,1)                      # pagrindas
        cyl(rot,(xc,yc,fz+0.06),(xc,yc,fz+0.46),0.045,8,CH2,1)                                    # kolona
        boxaa(rot,(xc-0.24,yc-0.22,fz+0.46),(xc+0.24,yc+0.24,fz+0.54),CH_,1)                    # sėdynė
        boxaa(rot,(xc-0.23,yc-0.31,fz+0.54),(xc+0.23,yc-0.21,fz+1.12),CH_,1)                     # atlošas
        boxaa(rot,(xc-0.15,yc-0.31,fz+1.12),(xc+0.15,yc-0.23,fz+1.38),CH_,1)                     # galvos atrama
        for sx in (-1,1):
            xa=xc+sx*0.28
            boxaa(rot,(xa-0.04,yc-0.18,fz+0.62),(xa+0.04,yc+0.26,fz+0.67),CH2,1)                 # porankis
            boxaa(rot,(xa-0.04,yc-0.12,fz+0.54),(xa+0.04,yc-0.08,fz+0.62),CH2,1)
            xp=xc+sx*0.40                                                                       # pultas su svirtimi
            boxaa(rot,(xp-0.09,yc-0.02,fz+0.30),(xp+0.09,yc+0.50,fz+0.74),MESHD,1)
            boxaa(rot,(xp-0.09,yc+0.30,fz+0.74),(xp+0.09,yc+0.50,fz+0.80),CH2,1)
            if not lod:
                cyl(rot,(xp,yc+0.12,fz+0.74),(xp,yc+0.12,fz+0.93),0.016,6,CH_,1)               # svirtis
                cyl(rot,(xp,yc+0.12,fz+0.93),(xp,yc+0.12,fz+0.98),0.032,8,(0.85,0.15,0.1),1)    # rankenėlė
                boxaa(rot,(xp-0.05,yc+0.34,fz+0.80),(xp+0.05,yc+0.46,fz+0.83),(0.7,0.7,0.2),1)  # mygtukai
        for sx in (-1,1): boxaa(rot,(xc+sx*0.12-0.07,yc+0.62,fz),(xc+sx*0.12+0.07,yc+0.80,fz+0.10),CH_,1)   # pedalai
    chair((X0+X1)/2,YB+0.75,cz)
    def operator(xc,yc,fz):                                                                   # kranistas sėdi kėdėje: oranžinė liemenė, geltonas šalmas
        SK=(0.85,0.65,0.52); VEST=(1.0,0.42,0.04); SIL=(0.80,0.82,0.80); PNT=(0.14,0.15,0.20); BOOT=(0.09,0.09,0.09); HEL=(1.0,0.82,0.02)
        s=fz+0.54; yb=yc-0.02
        for sx in (-1,1):
            x0=xc+sx*0.13
            boxaa(rot,(x0-0.07,yb-0.18,s),(x0+0.07,yb+0.32,s+0.15),PNT,1)                         # šlaunys
            boxaa(rot,(x0-0.065,yb+0.26,fz+0.10),(x0+0.065,yb+0.40,s+0.15),PNT,1)                 # blauzdos
            boxaa(rot,(x0-0.07,yb+0.25,fz),(x0+0.07,yb+0.55,fz+0.10),BOOT,1)                      # batai
            xa=xc+sx*0.255
            boxaa(rot,(xa-0.04,yb-0.14,s+0.40),(xa+0.04,yb+0.02,s+0.66),VEST,1)                   # žastas
            boxaa(rot,(xa-0.035,yb+0.02,s+0.22),(xa+0.035,yb+0.36,s+0.34),PNT,1)                   # dilbis ant porankio
            boxaa(rot,(xa-0.04,yb+0.36,s+0.20),(xa+0.04,yb+0.44,s+0.34),SK,1)                      # plaštaka
        boxaa(rot,(xc-0.21,yb-0.17,s+0.15),(xc+0.21,yb+0.13,s+0.70),VEST,1)                        # liemuo
        for zz in (0.30,0.48): boxaa(rot,(xc-0.215,yb-0.175,s+zz),(xc+0.215,yb+0.135,s+zz+0.05),SIL,1)   # šviesą atspindinčios juostos
        boxaa(rot,(xc-0.045,yb-0.05,s+0.70),(xc+0.045,yb+0.03,s+0.78),SK,1)                        # kaklas
        cyl(rot,(xc,yb-0.01,s+0.78),(xc,yb-0.01,s+0.98),0.095,10,SK,1)                             # galva
        cyl(rot,(xc,yb-0.01,s+0.90),(xc,yb-0.01,s+1.00),0.112,10,HEL,1)                            # šalmas
        boxaa(rot,(xc-0.10,yb+0.05,s+0.90),(xc+0.10,yb+0.17,s+0.93),HEL,1)                         # snapelis
    operator((X0+X1)/2,YB+0.75,cz)
    # takas prie kabinos durų (iš galvos aikštelės) su turėklais
    grate(rot,X0-0.05,-Px,YB-0.7,YB-0.04,cz-0.05,1,lod)
    railing(rot,[(X0-0.05,YB-0.08),(X0-0.05,YB-0.7),(-Px,YB-0.7)],cz,WHITE,1,lod)
    # ---------- strėlė pagal Arcomet / Terex CTT 331-16 dalių sąrašą: 45 m = sekcijos 14 + 4 + 5 + 6 + 7 + galas ----------
    # trikampis pjūvis, apatinės juostos x=±JW (karučio bėgiai, lygios), viršutinė x=0 – aukštis pagal sekciją (perėjimas – pirmame
    # žemesnės sekcijos skyde); stovai kiekviename mazge, šonų įstrižainės viena kryptimi (N), sekcijų sandūros – stipresni rėmai
    zt=JZ+JSECS[-1][2]-0.17
    def top_sheave(y,zc,kind,hc):
        """Karučio / būgno lyno skridinys prie viršutinės juostos (vartotojo nuotraukos): ant juostos viršaus tamsi plokštė su 4 varžtais, per ją
        du U formos kabliai (plokščios juostos abiejuose juostos šonuose), po juosta – jungiamoji plokštė, joje ant ašies pakabintas skridinys
        (r 0,15; storis 7 cm) tarp dviejų skruostų; zc – juostos ašies z, hc – pusė jos storio."""
        zb=zc-hc
        boxaa(rot,(-0.13,y-0.13,zc+hc),(0.13,y+0.13,zc+hc+0.015),DARK,kind)                                   # plokštė ant juostos
        if not lod:
            for bx in (-0.09,0.09):
                for by in (-0.09,0.09): cyl(rot,(bx,y+by,zc+hc+0.015),(bx,y+by,zc+hc+0.035),0.02,8,GREY,kind)   # varžtai
        for yy in (y-0.075,y+0.075):
            for sx in (-1,1):
                xa,xb=sorted((sx*hc,sx*(hc+0.024)))
                boxaa(rot,(xa,yy-0.025,zb-0.14),(xb,yy+0.025,zc+hc+0.015),DARK,kind)                             # kablio šonas
        boxaa(rot,(-hc-0.024,y-0.12,zb-0.035),(hc+0.024,y+0.12,zb),DARK,kind)                                   # jungiamoji plokštė po juosta
        zs=zb-0.28
        for sx in (-1,1):
            xa,xb=sorted((sx*0.045,sx*0.06))
            boxaa(rot,(xa,y-0.09,zs-0.17),(xb,y+0.09,zb-0.035),DARK,kind)                                        # skruostai
        cyl(rot,(-0.035,y,zs),(0.035,y,zs),0.15,12 if not lod else 6,DARK,kind)                                  # skridinys
        cyl(rot,(-0.07,y,zs),(0.07,y,zs),0.035,8,GREY,kind)                                                      # ašis
    y=1.2; prevH=None; k=0
    y40=None
    for si,(nm,ln,hh,cc,kk) in enumerate(JSECS):
        col=BLUE if si%2==0 else WHITE   # sekcijos pakaitomis mėlyna / balta (14 – mėlyna) – matosi sandūros ir numeriai (vartotojas)
        if nm=='14': y=sec14(rot,S14Y0,col,lod); prevH=hh; continue
        n=max(2,int(round(ln/2.6))) if not lod else max(1,int(round(ln/5.2)))
        h0=(prevH if prevH is not None else hh)-0.17; h1=hh-0.17
        tp=TAPER.get(nm); he=(tp[0] if tp else hh)-0.17   # nuožulni sekcija: galo aukštis ir žemėjanti ilgio dalis
        for i in range(n):
            y0=y+ln*i/n; y1=y+ln*(i+1)/n
            if tp: za=JZ+h0+(he-h0)*min(1.0,i/n/tp[1]); zb=JZ+h0+(he-h0)*min(1.0,(i+1)/n/tp[1])
            else: za=JZ+(h0 if i==0 else h1); zb=JZ+h1
            L0=(-JW,y0,JZ); R0=(JW,y0,JZ); T0=(0,y0,za); L1=(-JW,y1,JZ); R1=(JW,y1,JZ); T1=(0,y1,zb)
            beam(rot,L0,L1,0.17,col,kk); beam(rot,R0,R1,0.17,col,kk); beam(rot,T0,T1,0.15,col,kk)
            tj=0.12 if i==0 else 0.07                                                          # sandūros rėmas storesnis
            if i==0:   # sekcijų sandūra: tik viršutinė juosta – paguldytos ausys ir stačias (pasuktas −90°) masyvus apvalus kaištis; apatinių nėra (vartotojas)
                boxaa(rot,(-0.15,y0-0.15,za-0.04),(0.15,y0+0.15,za+0.04),GREY,kk)                      # paguldytos ausys
                cyl(rot,(0.0,y0,za-0.20),(0.0,y0,za+0.20),0.075,12 if not lod else 6,DARK,kk)           # stačias kaištis
            beam(rot,L0,R0,tj+0.01,col,kk); beam(rot,L0,T0,tj,col,kk); beam(rot,R0,T0,tj,col,kk)
            beam(rot,T0,L1,0.065,col,kk); beam(rot,T0,R1,0.065,col,kk)
            if not lod: beam(rot,L0 if k%2==0 else R0,R1 if k%2==0 else L1,0.05,col,kk)
            k+=1
        y+=ln; prevH=TAPER[nm][0] if nm in TAPER else hh
        if nm=='6': y40=y
    # strėlės galas (Jib Tip; modelyje 1,3 m – karučio centras prie ribotuvo ties galo pradžia, kaip CTT-181; galo aukštis 1,47 m): viršutinė juosta nusileidžia, galinis rėmas ir atrama
    # strėlės galas: du variantai pagal paskutinės sekcijos aukštį – 30 (po 6 / 7, 2,18 m), 31 (po 8…13, 1,85 m), kad nebūtų laiptelio;
    # gale išorėje – karučio lyno skridinys
    for (kk,hl,tc) in ((30,2.18,WHITE),(31,1.85,WHITE),(32,2.18,BLUE),(33,1.85,BLUE)):   # galas – paskutinės sekcijos spalvos (vartotojas: atskiros baltos dalies nėra)
        y=y40; ye=y+JTIP; zl=JZ+hl-0.17; ze=zl   # galas nukirstas stačiai paskutinės sekcijos aukščiu; trikampėlis brėžinyje – skridinys (vartotojas)
        boxaa(rot,(-0.15,y-0.15,zl-0.04),(0.15,y+0.15,zl+0.04),GREY,kk)                      # sandūra su paskutine sekcija: paguldytos ausys
        cyl(rot,(0.0,y,zl-0.20),(0.0,y,zl+0.20),0.075,12 if not lod else 6,DARK,kk)           # stačias juodas kaištis
        if JTIP>0.01:   # santvaros galas už paskutinės sekcijos (nebenaudojama – P1 yra uždarymas, ne santvara)
            for sx in (-1,1): beam(rot,(sx*JW,y,JZ),(sx*JW,ye,JZ),0.17,tc,kk); beam(rot,(sx*JW,y,JZ),(0,y,zl),0.12,tc,kk)
            beam(rot,(0,y,zl),(0,ye,ze),0.15,tc,kk); beam(rot,(-JW,y,JZ),(JW,y,JZ),0.13,tc,kk)
            Le=(-JW,ye,JZ); Re=(JW,ye,JZ); Te=(0,ye,ze)
            beam(rot,Le,Re,0.1,tc,kk); beam(rot,Le,Te,0.09,tc,kk); beam(rot,Re,Te,0.09,tc,kk)
            for sx in (-1,1): beam(rot,(sx*JW,y,JZ),(0,ye,ze),0.065,tc,kk)
        else:   # paskutinės sekcijos galinis rėmas – stačias trikampis (nukirsta); už jo tvirtinamas P1 (uždarymas, skridinys)
            Le=(-JW,ye,JZ); Re=(JW,ye,JZ); Te=(0,ye,ze)
            beam(rot,Le,Re,0.13,tc,kk); beam(rot,Le,Te,0.12,tc,kk); beam(rot,Re,Te,0.12,tc,kk)
        boxaa(rot,(-0.35,ye-0.1,JZ-0.35),(0.35,ye+0.1,JZ+0.1),tc,kk)                      # galo atrama
        # strėlės galo uždarymas (vartotojo nuotraukos): UŽ paskutinio strėlės trikampio – aikštelė (rifliuota plokštė) su raudonu rėmu ir
        # U formos turėklu (du stovai išoriniuose kampuose, viršutinis ir vidurinis skersiniai, šonai iki strėlės galo), grandinėlė dešinėje;
        # apatinė sija-buferis ir atramos ratams ant apatinių juostų – karutis neišvažiuoja
        GR=(0.70,0.22,0.15); PL=(0.45,0.44,0.42); zg=JZ+1.25; yo=ye+0.6; W=JW+0.08; zm=(JZ+zg)/2+0.05
        boxaa(rot,(-W,ye,JZ+0.06),(W,yo,JZ+0.1),PL,kk)                                   # rifliuota plokštė
        beam(rot,(-W,ye,JZ),(W,ye,JZ),0.12,GR,kk); beam(rot,(-W,yo,JZ),(W,yo,JZ),0.12,GR,kk)   # rėmas
        for sx in (-1,1):
            beam(rot,(sx*W,ye,JZ),(sx*W,yo,JZ),0.12,GR,kk)
            boxaa(rot,(sx*JW-0.07,ye-0.2,JZ+0.1),(sx*JW+0.07,ye-0.04,JZ+0.34),GR,kk)        # atramos ratams
            beam(rot,(sx*W,yo,JZ),(sx*W,yo,zg),0.07,GR,kk)                                  # stovai išoriniuose kampuose
        for z,t in ((zg,0.06),(zm,0.05)):
            beam(rot,(-W,yo,z),(W,yo,z),t,GR,kk)                                            # skersai
            beam(rot,(-W,yo,z),(-W,ye,z),t,GR,kk)                                           # kairys šonas iki strėlės galo
            beam(rot,(W,yo,z),(W,ye+0.25*(0.6),z),t,GR,kk)                                   # dešinys – trumpesnis (anga)
        beam(rot,(W,ye+0.25*(0.6),zg),(W,ye+0.15*(0.6),JZ+0.12),0.025,DARK,kk)              # grandinėlė
        for x in (-0.04,0.16): boxaa(rot,(x-0.02,ye+0.05,JZ-0.45),(x+0.02,ye+0.45,JZ),tc,kk)   # skridinio laikikliai
        cyl(rot,(-0.01,ye+0.3,JZ-0.25),(0.13,ye+0.3,JZ-0.25),0.18,10 if not lod else 6,DARK,kk)          # karučio lyno skridinys (x −0,2)
        zTop=zl; zI=zTop-0.32                                                       # vidinis galo skridinys po viršutine juosta
        top_sheave(ye-1.0,zTop,kk,0.075)                                                                    # vidinis galo skridinys (kaip nuotraukoje)
        boxaa(rot,(-0.12,ye-0.36,JZ-0.08),(0.0,ye-0.22,JZ+0.04),DARK,kk)                                  # kėlimo lyno galo tvirtinimas (mažas, juodas, apačioje viduje)
        boxaa(rot,(-0.1,ye-0.23,JZ-0.07),(-0.02,ye-0.05,JZ+0.03),tc,kk)                                # jo laikiklis – privirintas prie galinio skersinio ir atramos (vartotojas)
    # ---------- uodega (atsvarų strėlė) ----------
    # dvi šoninės santvaros (apačia TZ, viršus TZ+TGH) su stovais ir įstrižainėmis, skersiniai, takas su grotelėmis,
    # turėklai abiejose pusėse, lenta; viršuje nuo galvos – santvara (iki −YT), nuo jos – du tempikliai iki uodegos galo.
    ty=-1.2; td=TZ+TGH
    tstep=2.0 if not lod else 4.0
    yt=nodes(S14Y0,-TAIL,tstep)   # uodega tvirtinama sekcijos 14 gale (vartotojo žymė), ne prie galvos
    for sx in (-1,1):   # šoninės sijos – vientisos (dvitėjis / dėžė), ne santvaros (vartotojas)
        boxaa(rot,(sx*TW-0.09,-TAIL,TZ),(sx*TW+0.09,S14Y0,td),WHITE,1)
    DK=TZ+TGH   # (= JZ − 0,1; sijų viršus) takas – sekcijos 14 apatinių juostų lygyje: per jos vidurį ir toliau uodegos viduryje tarp šoninių sijų (vartotojo nuotraukos)
    for y in yt:
        beam(rot,(-TW,y,DK-0.1),(TW,y,DK-0.1),0.08,WHITE,1)                                    # tako sijos – po grotelėmis
        if not lod: beam(rot,(-TW,y,TZ),(TW,y,TZ),0.07,WHITE,1)
    grate(rot,-TW+0.08,TW-0.08,-TAIL+6.0,S14Y0,DK,1,lod)                                   # uodegos takas (tinklinės grotelės)
    # tako galas prie atsvarų juda kartu su jais (rūšis 4): prie išimto bloko vietos (-TAIL+3,7…4,02) – skylė (vartotojas)
    grate(rot,-TW+0.08,TW-0.08,-TAIL+4.04,-TAIL+6.0,DK,4,lod)
    for yy in (-TAIL+3.68,-TAIL+4.04): beam(rot,(-TW,yy,DK-0.04),(TW,yy,DK-0.04),0.06,WHITE,4)   # skylės kraštai                                   # uodegos takas (tinklinės grotelės) – iki atsvarų
    grate(rot,-0.6,0.6,S14Y0,ty,DK,1,lod)                                                  # takas sekcijos 14 viduje
    railing(rot,[(-0.65,ty),(-0.65,S14Y0)],DK+0.05,GALV,1,lod,step=1.5,t=0.045)
    railing(rot,[(0.65,ty),(0.65,S14Y0)],DK+0.05,GALV,1,lod,step=1.5,t=0.045)
    for sx in (-1,1): railing(rot,[(sx*TW,S14Y0),(sx*TW,-TAIL+5.0)],DK+0.05,GALV,1,lod,step=1.5,t=0.045)
    for sx in (-1,1): beam(rot,(sx*JW,S14Y0,APX),(sx*(TW+0.25),-TAIL+4.6,td),0.07,BLUE,1)   # tempikliai (Terex – raudoni, modelyje mėlyni)
    # ---------- uodegos galas (rūšis 4 – pastumiama į uodegos galą): atsvarai, gervė, spintos ----------
    # iš tako pusės: atsvarų blokas viduryje (viršus ~1,1 m virš tako), už jo galinė aikštelė su gerve ir spintomis
    # atsvarai – takų viduje: prie atsvarų takas praplatėja, šoniniai tilteliai apeina bloką iš abiejų pusių (vartotojo nuotrauka)
    WO=1.35
    for sx in (-1,1):
        railing(rot,[(sx*TW,-TAIL+5.0),(sx*WO,-TAIL+4.5),(sx*WO,-TAIL-1.0)],DK+0.05,GALV,4,lod,step=1.2,t=0.045)
        grate(rot,min(sx*0.76,sx*WO),max(sx*0.76,sx*WO),-TAIL+1.95,-TAIL+4.5,DK,4,lod)       # šoniniai tilteliai pro atsvarus
    grate(rot,-WO,WO,-TAIL-1.0,-TAIL+1.95,DK,4,lod)                                          # galinė aikštelė (gervė, spintos)
    railing(rot,[(-WO,-TAIL-1.0),(WO,-TAIL-1.0)],DK+0.05,GALV,4,lod,step=1.2,t=0.045)
    for y in (-TAIL-0.95,-TAIL-0.4): beam(rot,(-WO,y,DK-0.1),(WO,y,DK-0.1),0.08,WHITE,4)   # praplatinto galo konsolės
    for y in (-TAIL+0.3,-TAIL+1.9,-TAIL+3.2,-TAIL+4.4): beam(rot,(-WO,y,DK-0.1),(WO,y,DK-0.1),0.08,WHITE,4)   # konsolės
    # atsvarai – Arcomet lentelė: E1 4'0" × 14'6" (1,22 × 4,42 m, 4,2 t), C1 4'0" × 8'8" (1,22 × 2,64 m, 2,5 t), storis ~0,32 m
    # (iš svorio, betonas); 45 m strėlei 2 × C1 + 4 × E1. Kabo nuo viršaus (viršūnės lygios), viršuje kėlimo išpjova, šonuose kaiščiai
    ya=-TAIL+2.1; zb=DK+1.1; XW=0.61; NW=0.13; ND=0.3; TH=0.32
    # tikrovėje (vartotojas): arčiausiai bokšto C1 nėra – lieka tarpas; viena E1 – ruda
    plates=[(2.64,CONC),(4.42,CONC2),(4.42,CONC2),(4.42,RUST),(4.42,CONC2),(0,None)]
    y=ya
    for (hh,c) in plates:
        if hh==0: y+=TH; continue
        y0=y+0.01; y1=y+TH-0.01; za=zb-hh
        boxaa(rot,(-XW,y0,za),(XW,y1,zb-ND),c,4)                         # plokštės kūnas
        for sx in (-1,1): boxaa(rot,(min(sx*NW,sx*XW),y0,zb-ND),(max(sx*NW,sx*XW),y1,zb),c,4)   # viršaus pečiai abipus išpjovos
        if not lod:
            for (sx,zz) in ((-1,za+hh*0.62),(1,za+hh*0.3)):              # kaiščiai šonuose (įstrižai kaip brėžinyje)
                cyl(rot,(sx*XW,(y0+y1)/2,zz),(sx*(XW+0.08),(y0+y1)/2,zz),0.035,6,DARK,4)
        y+=TH
    # kėlimo gervė: būgnas skersai, reduktorius ir variklis į šoną
    boxaa(rot,(-0.95,-TAIL+0.45,DK+0.05),(1.15,-TAIL+1.6,DK+0.2),BLUE,4)
    # būgnas – rūšis 9: sukasi apie savo ašį (DRY, DRZ) kartu su kabliu (programa); ant jo tamsios lyno vijų juostos – kad matytųsi sukimasis
    DRY=-TAIL+1.02; DRZ=DK+1.2; DR=0.6   # būgnas didesnis ir pakeltas: lynas tiesiai iki skridinio virš atsvarų
    for x in (-0.46,1.0): boxaa(rot,(x-0.06,DRY-0.45,DK+0.2),(x+0.06,DRY+0.45,DRZ-0.1),BLUE,4)   # būgno stovai
    for x in (-0.42,0.96): cyl(rot,(x-0.04,DRY,DRZ),(x+0.04,DRY,DRZ),DR+0.12,12 if not lod else 8,GREY,9)
    # ant būgno – suvyniotas lynas: tankios vijos aplink (žiedai), ne išilginiai strypai (vartotojas)
    nv=24 if not lod else 1   # vijos – gretimi segmentai be persidengimo, pakaitomis tamsesni / šviesesni
    for k in range(nv):
        xa=-0.38+1.30*k/nv; xb=-0.38+1.30*(k+1)/nv
        cyl(rot,(xa,DRY,DRZ),(xb,DRY,DRZ),DR,12 if not lod else 8,ROPE1 if k%2==0 else ROPE2,9)
    for x in (-0.42,0.96):   # varžtai ant flanšų
        boxaa(rot,(x-0.06,DRY+0.45,DRZ-0.05),(x+0.06,DRY+0.55,DRZ+0.05),DARK,9)
    # kėlimo lynas: nuo būgno viršaus (rūšis 8 – galas su atsvarais) per galvą iki karučio (rūšis 7 – galas juda su karučiu)
    # lynas eina viršumi: nuo būgno viršaus įstrižai aukštyn virš atsvarų į skridinį sekcijos 14 gale (viršuje, viduje),
    # toliau per sekcijos vidų prie viršaus į skridinį ties galva ir žemyn strėlės viduje iki karučio (vartotojo nuotrauka)
    zs=APX-0.35
    S1=(0.0,S14Y0+0.3,zs); S2=(0.0,1.0,zs)
    R0=(0.0,DRY,DRZ+DR+0.01); R2=(0.0,TR,JZ-0.05)
    beam(rot,R0,(0.0,S1[1],S1[2]+0.2),0.035,DARK,8)   # tiesiai, be lūžio (vartotojas)
    beam(rot,(0.0,S1[1],S1[2]+0.2),(0.0,S2[1],S2[2]+0.2),0.035,DARK,1)
    # po strėle prie bokšto – du skridiniai (vartotojo nuotrauka): didelis kėlimo (r 0,45) ir mažas karučio (r 0,22), su laikikliais
    beam(rot,(0.0,S2[1],S2[2]+0.2),(0.06,2.15,JZ-0.5),0.035,DARK,1)   # kėlimo lynas žemyn palei galvą į didelį skridinį; toliau – programa
    cyl(rot,(0.0,2.6,JZ-0.5),(0.12,2.6,JZ-0.5),0.45,14 if not lod else 8,DARK,1)
    for x in (-0.04,0.16): boxaa(rot,(x-0.02,2.45,JZ-0.6),(x+0.02,2.75,JZ),BLUE,1)
    cyl(rot,(-0.1,1.6,JZ-0.3),(-0.02,1.6,JZ-0.3),0.22,10 if not lod else 6,DARK,1)
    for x in (-0.14,0.02): boxaa(rot,(x-0.02,1.5,JZ-0.38),(x+0.02,1.7,JZ),BLUE,1)
    for (sy,sz) in ((S1[1],S1[2]),(S2[1],S2[2])):   # skridiniai su laikikliais nuo viršutinių juostų
        cyl(rot,(-0.05,sy,sz),(0.05,sy,sz),0.22,10 if not lod else 6,DARK,1)
        for sx in (-1,1): beam(rot,(sx*0.07,sy,sz),(sx*JW,sy,APX),0.05,BLUE,1)
    # variklis ir reduktorius – kitame būgno gale (−x), už turėklų neišlenda, iki turėklų lieka ~0,4 m praėjimas aptarnauti
    boxaa(rot,(-0.95,DRY-0.6,DRZ-0.22),(-0.55,DRY+0.6,DRZ+0.18),GREY,4)                      # variklis – gulintis stačiakampis išilgai
    boxaa(rot,(-0.55,DRY-0.12,DRZ-0.12),(-0.46,DRY+0.12,DRZ+0.12),DARK,4)                     # jungtis su būgnu
    # kėlimo ribotuvas – maža geltona dėžutė būgno gale (+x) su kabeliu į spintą
    boxaa(rot,(1.06,DRY-0.08,DRZ-0.08),(1.2,DRY+0.08,DRZ+0.08),YEL,4)
    chord(rot,[(1.13,DRY,DRZ-0.08),(1.13,DRY,DK+0.25),(0.3,-TAIL-0.3,DK+0.25)],0.025,DARK,4)
    # spintos galiniame kampe (Terex – raudonos, modelyje mėlynos): rezistorių (su žaliuzėmis) ir valdymo
    boxaa(rot,(-1.0,-TAIL-0.9,DK+0.05),(-0.35,-TAIL-0.3,DK+2.0),BLUE,4)
    boxaa(rot,(-0.3,-TAIL-0.9,DK+0.05),(0.3,-TAIL-0.35,DK+1.6),BLUE,4)
    # ---------- karutis, lynai, kablys ----------
    # karučio gervė – strėlės viduje virš kabinos (vartotojo nuotraukos): ilgas būgnas skersai su lyno vijomis, vienoje pusėje
    # tame pačiame ašies tęsinyje cilindrinis variklis, kitoje – mažas ribotuvas su kabeliu; po jais rėmas su plokšte
    gy=5.8; gz=JZ+0.40   # gervė VIDUJE strėlės rėmo, sekcijos 14 trikampėje dalyje (bokšto posūkis 5,1…7,18 m, vidurys – kryžiuko vieta pagal vartotoją):
    # trikampio pusplotis aukštyje z: 0,855·(1 − z/2,32); būgnas ir guli variklis eina iki rėmo korpuso (viršus JZ+0,52 → pusplotis 0,66);
    # ašis žema (JZ+0,40, programoje tdZ 4,81, tdY 5,8), po būgnu – plona skardos plokštė (2,5 cm) ant apatinių juostų
    boxaa(rot,(-0.77,gy-0.28,JZ+0.10),(0.77,gy+0.28,JZ+0.125),WHITE,1)                                # plokštė – plona skarda, iki rėmo korpuso (apatinių juostų)
    for x in (-0.64,0.07): boxaa(rot,(x-0.015,gy-0.23,JZ+0.125),(x+0.015,gy+0.23,gz),WHITE,1)          # stovai – plonos skardos
    nv=12 if not lod else 1
    for k in range(nv):
        xa=-0.58+0.60*k/nv; xb=-0.58+0.60*(k+1)/nv
        cyl(rot,(xa,gy,gz),(xb,gy,gz),0.2,12 if not lod else 6,ROPE1 if k%2==0 else ROPE2,10)
    # karučio būgnas – rūšis 10: sukasi apie ašį (gy, gz) pagal karučio poslinkį (r 0,2); tamsios juostos išilgai – matytųsi sukimasis
    for an in (0.0,math.pi):
        beam(rot,(-0.58,gy+0.2*math.sin(an),gz+0.2*math.cos(an)),(0.02,gy+0.2*math.sin(an),gz+0.2*math.cos(an)),0.05,DARK,10)
    for x in (-0.60,0.04): cyl(rot,(x-0.02,gy,gz),(x+0.02,gy,gz),0.26,12 if not lod else 6,GREY,1)
    boxaa(rot,(0.08,gy-0.13,gz-0.13),(0.32,gy+0.13,gz+0.13),MOTOR,1)                                 # reduktorius būgno gale
    # variklis STAČIAS, pilno aukščio (vartotojas: nekirpti), siauras (r 0,12) ir arti vidurio (x 0,20) – viršus JZ+1,36, ten rėmo pusplotis 0,355
    MX=0.20
    cyl(rot,(MX,gy,gz+0.12),(MX,gy,gz+0.17),0.14,12 if not lod else 6,MOTOR2,1)                      # flanšas
    nf=6 if not lod else 1                                                                         # su aušinimo briaunomis
    for k in range(nf):
        za=gz+0.17+0.62*k/nf; zb=gz+0.17+0.62*(k+1)/nf
        cyl(rot,(MX,gy,za),(MX,gy,zb),0.12 if k%2==0 else 0.105,12 if not lod else 6,MOTOR if k%2==0 else MOTOR2,1)
    cyl(rot,(MX,gy,gz+0.79),(MX,gy,gz+0.92),0.10,12 if not lod else 6,MOTOR2,1)                     # ventiliatoriaus gaubtas
    cyl(rot,(MX,gy,gz+0.92),(MX,gy,gz+0.96),0.04,8,DARK,1)
    boxaa(rot,(0.14,gy+0.12,gz+0.30),(0.26,gy+0.20,gz+0.46),MOTOR2,1)                                # gnybtų dėžutė (į šoną išilgai strėlės)
    boxaa(rot,(-0.70,gy-0.07,gz-0.06),(-0.64,gy+0.07,gz+0.08),LIMIT,1)                            # ribotuvas
    chord(rot,[(-0.67,gy+0.07,gz),(-0.67,gy+0.25,JZ+0.15),(0.26,gy+0.25,JZ+0.15),(0.26,gy+0.20,gz+0.46)],0.02,DARK,1)   # kabelis
    # būgno lyno skridinys – VIRŠUJE strėlės viduje, po viršutine juosta, priekyje už būgno (vartotojas): be plokštelių, ant dviejų plonų kabyklų
    top_sheave(gy+0.9,JZ+2.32,1,0.09)
    # karutis (2,44 × 2,16 × 1,17 m; vartotojo nuotrauka): ratų vežimėliai ant apatinių juostų, po jais rėmas iš šoninių sijų ir
    # skersinių, nuožulnūs statramsčiai, kampuose trumpos kojos, viduryje skridinių blokas – pro jį eina lynai
    for sx in (-1,1):
        # 4 balti ratai rėmo viršutiniuose taškuose – rieda ant strėlės apatinių juostų viršaus (vartotojas); juosta 0,2 m,
        # jos viršus JZ+0,1; ratą laiko išorinė stačia plokštė (eina šalia juostos žemyn iki šoninės sijos), ašis – skersai
        wz=JZ+0.1+0.15
        for y in (-0.9,0.9):
            cyl(rot,(sx*(JW+0.0),TR+y,wz),(sx*(JW+0.1),TR+y,wz),0.15,12 if not lod else 6,WHITE,5)          # ratas be antbriaunio (vartotojas)
            cyl(rot,(sx*(JW-0.05),TR+y,wz),(sx*1.0,TR+y,wz),0.045,8,DARK,5)                                 # ašis – kiaurai ratą
            boxaa(rot,(min(sx*1.0,sx*1.05),TR+y-0.12,JZ-0.55),(max(sx*1.0,sx*1.05),TR+y+0.12,wz+0.06),BLUE,5)   # plokštė
        # rėmas 2,0 m (lankstinuko brėžinyje ~2,1 m): prie ribotuvo (1,3 m iki strėlės galo) lieka tarpas, į galą neatsitrenkia (vartotojas)
        boxaa(rot,(sx*1.08-0.07,TR-1.0,JZ-0.62),(sx*1.08+0.07,TR+1.0,JZ-0.48),BLUE,5)                       # šoninė sija
        for y in (-0.94,0.94): boxaa(rot,(sx*1.08-0.05,TR+y-0.05,JZ-1.05),(sx*1.08+0.05,TR+y+0.05,JZ-0.5),BLUE,5)   # kojos
    for y in (-0.94,0.0,0.94): boxaa(rot,(-1.08,TR+y-0.06,JZ-0.62),(1.08,TR+y+0.06,JZ-0.5),BLUE,5)            # skersiniai
    boxaa(rot,(-0.3,TR-0.3,JZ-0.75),(0.3,TR+0.3,JZ-0.45),BLUE,5)                                              # skridinių blokas
    for x in (-0.15,0.15): cyl(rot,(x-0.03,TR,JZ-0.6),(x+0.03,TR,JZ-0.6),0.2,8,DARK,5)
    # karučio aptarnavimo aikštelė (vartotojo nuotrauka): kabinos pusėje (strėlė į rytus – pietuose), aukštas narvas su turėklais
    zf=JZ-0.62; xo=-1.95; xi=-1.15
    grate(rot,xo,xi,TR-0.8,TR+0.8,zf,5,lod)
    for y in (-0.8,0.8): boxaa(rot,(xo,TR+y-0.04,zf-0.1),(xi,TR+y+0.04,zf),BLUE,5)
    for (x,y) in ((xo,-0.8),(xo,0.8),(xi,-0.8),(xi,0.8)): beam(rot,(x,TR+y,zf-0.45),(x,TR+y,zf+2.1),0.06,BLUE,5)   # stovai ir kojos
    for h in ((0.55,1.1,1.6,2.1) if not lod else (1.1,2.1)):
        beam(rot,(xo,TR-0.8,zf+h),(xo,TR+0.8,zf+h),0.045,BLUE,5)
        for y in (-0.8,0.8): beam(rot,(xo,TR+y,zf+h),(xi,TR+y,zf+h),0.045,BLUE,5)
    # kėlimo blokas 16 t (4 šakos) pagal Terex krovumo brėžinį: viršutinis blokas su vienu skridiniu, po juo apatinis – du skridiniai
    # greta išilgai strėlės, nuožulnūs apatiniai kampai, kotas ir kablys (Combination Load Block 0,61 × 1,19 × 2,01 m)
    ht=HOOK_TOP
    def Y(v): return TR+v
    for y in (-0.3,-0.1,0.1,0.3): beam(rot,(0,Y(y),ROPE_TOP),(0,Y(y),ht),0.035,DARK,3)
    boxaa(rot,(-0.2,Y(-0.3),ht-0.54),(0.2,Y(0.3),ht),BLUE,2)                                   # viršutinis blokas
    cyl(rot,(-0.23,TR,ht-0.27),(0.23,TR,ht-0.27),0.19,10 if not lod else 6,DARK,2)
    boxaa(rot,(-0.06,Y(-0.06),ht-0.62),(0.06,Y(0.06),ht-0.52),DARK,2)                           # jungtis
    zl=ht-0.6; zc=ht-1.08; zb=ht-1.26
    boxaa(rot,(-0.3,Y(-0.595),zc),(0.3,Y(0.595),zl),BLUE,2)                                     # apatinis blokas
    hexa(rot,[(xx,Y((-0.595 if iy==0 else 0.595)*(1.0 if iz==1 else 0.68)),(zb,zc)[iz]) for xx in (-0.3,0.3) for iy in (0,1) for iz in (0,1)],BLUE,2)   # nuožulnūs kampai
    for v in (-0.27,0.27): cyl(rot,(-0.33,Y(v),zl-0.27),(0.33,Y(v),zl-0.27),0.2,10 if not lod else 6,DARK,2)
    boxaa(rot,(-0.04,Y(-0.04),HOOK_BOT+0.35),(0.04,Y(0.04),zb),DARK,2)                          # kotas
    hk=[(0,0.36),(0.09,0.3),(0.13,0.17),(0.08,0.04),(-0.04,0.0),(-0.12,0.06),(-0.14,0.16)]     # kablys (J)
    for k in range(len(hk)-1): beam(rot,(0,Y(hk[k][0]),HOOK_BOT+hk[k][1]),(0,Y(hk[k+1][0]),HOOK_BOT+hk[k+1][1]),0.07,RUST,2)
    return fixed,top,rot
def pack(fixed,top,rot):
    out=bytearray(); n=0
    for (col,kind,t) in fixed+top+rot:
        v=[]
        for p in t:
            if kind==0: v+=[p[0],p[1],p[2]/H0]
            else: v+=list(p)
        out+=struct.pack('<9f',*v)+bytes(int(max(0,min(1,k))*255) for k in col)+bytes([kind]); n+=1
    return struct.pack('<I',n)+out, n
if __name__=='__main__':
    a,na=pack(*build(False)); b,nb=pack(*build(True))
    open(sys.argv[1],'wb').write(b'CRN2'+a+b); print('trikampių',na,nb)
    if len(sys.argv)>2:
        # peržiūrai: stiebas H0 aukščio (Ho = H0 + SUP), nesisukanti viršaus dalis ir sukama – ant viršaus
        fx,tp,rt=build(False); Ho=H0+SUP
        pk=[('f',c+(1.0,),[tuple(p) for p in t]) for (c,k,t) in fx]
        pk+=[('t',c+(1.0,),[(p[0],p[1],p[2]+Ho) for p in t]) for (c,k,t) in tp]
        pk+=[('r',c+(1.0,),[(p[0],p[1],p[2]+Ho) for p in t]) for (c,k,t) in rt]
        pickle.dump(pk,open(sys.argv[2],'wb'))
    print('jib0',JIB,'jibOpt',[x[1] for x in JSECS if x[4]>1]); print('drumY',-TAIL+1.02,'drumZ',JZ-0.1+1.2); print('Model: cab0',CAB0,'jibZ',JZ+JH/2,'tailZ',TZ+TGH/2,'apexH',APX,'ropeTop',ROPE_TOP,'hookTop',HOOK_TOP,'loadBot',HOOK_BOT,'cwOut',-TAIL,'mastTop',SUP)
