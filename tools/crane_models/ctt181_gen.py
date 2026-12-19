# Flat Top bokštinis kranas pagal Terex Comedil CTT 181/B-8 TS21 (techninė specifikacija + dalių sąrašas, vartotojo nuotraukos 2026-12-15):
# procedūrinis modelis, CRN2. Sukurta iš flat_top_gen.py (CTT 331) – ta pati rūšių sistema, kitokie matmenys.
# Krano aukštis (projekto Ho) – nuo pagrindo (0, kur kranas stovi) iki sukimosi pradžios (atraminio žiedo); viskas virš jo – sukasi.
# Rūšys (paskutinis baitas): 0 – stiebas (z normuojama 0..1 → 0..Ho−SUP), 6 – nesisukanti bokšto viršaus dalis (z metrais nuo
# sukimosi lygio, ≤ 0): atraminio žiedo pagrindas ir montažinės aikštelės; 1 – sukasi (y ištempiama pagal strėlės / uodegos ilgį);
# 2 – kablys su kroviniu; 3 – lynas; 4 – uodegos galas (atsvarai, gervė, galinė aikštelė – pastumiami, ne ištempiami); 5 – karutis.
# Sukimosi dalies z – nuo sukimosi lygio (Ho). Kabina kairėje, žiūrint išilgai strėlės (programa ją atspindi į dešinę – C.cabR).
# Paleidimas: python3 ctt181_gen.py crane_181.bin [flat.pkl]
import struct,sys,math,pickle
H0=36.0          # stiebo vardinis aukštis generatoriuje (kind 0 z normuojama)
SUP=0.6          # nesisuka virš stiebo grotelių: apatinis žiedas tiesiai ant bokšto sekcijos; jo viršus (guolis) = Ho
MW=2.10          # TS21 bokšto sekcija 2,10 × 2,10 m (Terex CTT 181B-8 dalių sąrašas)
CHT=0.2          # stiebo juostų storis
MC=MW/2-CHT/2    # juostų ašys
RU=0.7           # viršutinis (sukamas) žiedas: guolis, flanšai, būgnas
CTH=3.0          # Cab Tower Section aukštis (brėžinyje 3 m; nuo bokšto viršaus iki strėlės apačios 4,3 m)
JZ=RU+CTH        # strėlės apatinės juostos (karučio bėgiai) virš sukimosi lygio
JH=1.70
JW=0.47          # strėlės plotis 1,11 m: apatinių juostų ašys ±0,47
APX=JZ+2.4-0.17  # šaknies sekcijos Nr. 22 aukštis 2,4 m (viršutinė juosta)
YR=7.2
TZ=JZ-0.1-0.3    # uodegos šoninių sijų apačia
TGH=0.3          # uodegos šoninių sijų aukštis
TW=0.55          # uodega 1,35 m pločio: šoninės sijos ±0,55
TWO=TW+0.5
YT=1.2+3*15.8/8
# strėlės sekcijos (Terex CTT 181B-8 dalių sąrašas: ilgis, aukštis m; plotis 1,11): bazinė 35 m = 22 (per galvą) + 23 + 24 + 25 + galas P1;
# papildomos sekcijos 5, 6, 7, 8, 9, 10 – rūšys 21…26 (+5 m kiekviena iki 65 m; programa rodo tiek, kiek reikia pagal siekį), galas – 30 / 31
JSECS=[('22',11.9,2.4,'B',1),('23',10.3,2.2,'W',1),('24',10.3,2.2,'W',1),('25',10.3,1.83,'W',1),
       ('5',5.22,1.8,'W',21),('6',5.2,1.8,'W',22),('7',5.2,1.3,'W',23),('8',5.2,1.3,'W',24),('9',5.2,1.3,'W',25),('10',5.2,1.3,'W',26)]
TAPER={'25':1.83,'6':1.3}   # nuožulnios sekcijos: galo aukštis, m (pradžia – ankstesnės sekcijos aukštis)
JTIP=0.0         # P1 (Jib point section 0,90 m, 70 kg) – galo uždarymas su skridiniu, ne santvara: paskutinė sekcija baigiasi kablys + 1,5 m (anksčiau 1,5)
#         # galas P1 (0,9 m) + atrama
S14Y0=5.8-11.9   # sekcija 22 (raudona, 11,9 m) – centruota ties bokšto ašimi: 5,8 m prieš ašį ir 6,1 m už jos (vartotojo atkarpa tikro CTT 181 nuotraukoje: ±6 m)
PS=1.8           # kėlimo skridinių blokas (po sekcijos 22 priekiu) pastumtas į priekį: nuotraukoje lynai kabo ~4,2 m prieš ašį
JIB=S14Y0+sum(x[1] for x in JSECS if x[4]==1)+JTIP; TAIL=14.4; TR=20.0   # JIB – 35 m konfigūracijos galas
CAB0=JZ-0.05-2.5   # kabina (2,0 × 1,3 × 2,5 m): stogas iki strėlės apačios
PF=-SUP-1.1
PO=MW/2+0.85     # aikštelių išorinis kraštas nuo ašies
CWL=2.2
DRYG=-5.2; DRZG=JZ-0.1+0.8   # kėlimo gervės (30 AFC 40) būgno ašis – sekcijos 22 gale už bokšto
TDY=-3.2                     # karučio gervės būgno ašis – taip pat už kabinos (šalia kėlimo gervės); variklis horizontalus, nukreiptas į priekį (į strėlę)
ROPE_TOP=JZ-0.45; HOOK_TOP=-6.0; HOOK_BOT=HOOK_TOP-2.01
# „Terex raudona“ modelyje – mėlyna: raudona rodo susidūrimus (vartotojas 2026-12-12)
BLUE=(0.16,0.40,0.85); WHITE=(0.93,0.92,0.88); CABW=(0.96,0.95,0.92); MAST=(0.91,0.90,0.85); GREY=(0.62,0.63,0.64)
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
def ctube(out,r0,r1,ri,z0,z1,col,kind,n=32):
    """Nupjautas kūgis su apvalia skyle: išorinis spindulys r0 (apačioje z0) → r1 (viršuje z1), vidinis ri."""
    for i in range(n):
        t0=2*math.pi*i/n; t1=2*math.pi*(i+1)/n; c0=math.cos(t0); s0=math.sin(t0); c1=math.cos(t1); s1=math.sin(t1)
        A0=(r0*c0,r0*s0,z0); B0=(r0*c1,r0*s1,z0); A1=(r1*c0,r1*s0,z1); B1=(r1*c1,r1*s1,z1)
        out.append((col,kind,[A0,B0,B1])); out.append((col,kind,[A0,B1,A1]))
        for (z,r) in ((z0,r0),(z1,r1)):
            I0=(ri*c0,ri*s0,z); I1=(ri*c1,ri*s1,z); O0=(r*c0,r*s0,z); O1=(r*c1,r*s1,z)
            out.append((col,kind,[I0,O0,O1])); out.append((col,kind,[I0,O1,I1]))
        J0=(ri*c0,ri*s0,z0); J1=(ri*c1,ri*s1,z0); K0=(ri*c0,ri*s0,z1); K1=(ri*c1,ri*s1,z1)
        out.append((col,kind,[J0,J1,K1])); out.append((col,kind,[J0,K1,K0]))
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
def sec14(out,ys,col,lod,kind=1,L=11.96,W=JW,H=2.49-0.17):
    """Jib Section No. 14 (11,96 × 1,88 × 2,49 m; vartotojo brėžinys): prie galvos – stačiakampis pjūvis (4 juostos), per vidurį
    viršutinės juostos susieina į vieną (trikampis viršaus plokštumoje), toliau – trikampis pjūvis iki sekcijos Nr. 4."""
    b=beam; Z=JZ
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
            b(out,(sx*W,y0,Z),(sx*W,y1,Z),0.16,col,kind)                                   # apatinės juostos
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
    hx0,hx1,hy0,hy1=0.25,0.9,0.4,0.95
    grate(top,-a,hx0,-a,a,zf,6,lod); grate(top,hx0,a,-a,hy0,zf,6,lod); grate(top,hx0,a,hy1,a,zf,6,lod); grate(top,hx1,a,hy0,hy1,zf,6,lod)
    for (a1,b1,c1,d1) in ((hx0,hy0,hx1,hy0+0.04),(hx0,hy1-0.04,hx1,hy1),(hx0,hy0,hx0+0.04,hy1),(hx1-0.04,hy0,hx1,hy1)): boxaa(top,(a1,b1,zf),(c1,d1,zf+0.08),DARK,6)
    if not lod:
        for x in (0.45,0.75): beam(top,(x,0.95,zf-4.0),(x,0.95,zr),0.05,GALV,6)
        for k in range(1,14): zz=zf-4.0+(zr-zf+4.0)*k/14; beam(top,(0.45,0.95,zz),(0.75,0.95,zz),0.035,GALV,6)
    # apatinis masyvus kvadratinis žiedas (nesisuka): plati juosta ant bokšto sekcijos, siaurėja į viršų, padas guoliui
    HR=0.45   # apvali skylė per abu žiedus ir guolį – pro ją laipioja kranistas (vartotojas)
    holed(top,zr,1.2,zr+0.15,1.2,HR,BLUE,6)                                             # kvadratinis pagrindas ant kvadratinio bokšto
    tube(top,1.25,HR,zr+0.15,zr+0.3,BLUE,6,32)                                          # virš jo – apvalus žiedas (CTT 181)
    ctube(top,1.25,1.05,HR,zr+0.3,zr+0.5,BLUE,6)
    tube(top,1.05,HR,-0.1,0.0,BLUE,6,32)
    # ---------- sukasi (z nuo sukimosi lygio): guolis, viršutinis masyvus žiedas, pavaros, galvos rėmas ----------
    tube(rot,0.92,HR,0.0,0.08,DARK,1)                                                    # sukimo guolis (Ho – jo apačia)
    tube(rot,1.0,HR,0.08,0.16,BLUE,1,32)                                              # apatinis flanšas
    tube(rot,0.88,HR,0.16,0.52,BLUE,1)                                                  # būgnas
    tube(rot,1.08,HR,0.52,RU,BLUE,1,32)                                            # viršutinis flanšas
    if not lod:                                                                         # kopėčios pro skylę: nuo aikštelės su liuku į galvą
        for x in (-0.18,0.18): beam(rot,(x,0.3,zr-1.25),(x,0.3,RU+1.2),0.04,GALV,1)
        for k in range(1,9): zz=zr-1.25+(RU+1.2-zr+1.25)*k/9; beam(rot,(-0.18,0.3,zz),(0.18,0.3,zz),0.03,GALV,1)
    for k in (0,2):                                                                     # 2 sukimo pavaros (CTT 181) viduje aplink angą, priešingose pusėse
        an=math.radians(45+90*k); x=0.72*math.cos(an); y=0.72*math.sin(an)
        cyl(rot,(x,y,RU-0.3),(x,y,RU+0.15),0.2,10,GREY,1); cyl(rot,(x,y,RU+0.15),(x,y,RU+0.5),0.16,10,MOTOR,1)
        cyl(rot,(x,y,RU+0.5),(x,y,RU+0.9),0.12,10,GREY,1); cyl(rot,(x,y,RU+0.9),(x,y,RU+1.0),0.08,8,DARK,1)
    # (CTT 181: elektros skydinės žiede nėra – vartotojas)
    # (CTT 181: aikštelių žiede nėra – varikliai viduje, vartotojas)
    # maža pintinė vienam darbininkui (vartotojo nuotraukos): galvanizuota, grindys ~0,8 m žemiau žiedo viršaus, dvi nuožulnios atramos nuo grindų į žiedą
    # ir du horizontalūs laikikliai su įstrižainėmis; turėklai (viršus 1,1 m, vidurys 0,55 m) iš trijų pusių; sukasi kartu su viršutiniu žiedu;
    # gale, priešingoje pusėje nei kabina – įstrižai (x+, y−)
    def ry(r,t): return (0.7071*(r+t),0.7071*(-r+t))
    zk=RU-0.8
    cr=[ry(r,t) for (r,t) in ((1.2,-0.3),(1.9,-0.3),(1.9,0.3),(1.2,0.3))]
    hexa(rot,[(*ry(r,t),z) for r in (1.2,1.9) for t in (-0.3,0.3) for z in (zk,zk+0.05)],GRATE,1)      # grindys
    railing(rot,[ry(1.2,-0.3),ry(1.9,-0.3),ry(1.9,0.3),ry(1.2,0.3)],zk+0.05,GALV,1,lod,step=0.7,t=0.04)
    for t in (-0.2,0.2):
        beam(rot,(*ry(1.25,t),zk+0.05),(*ry(1.0,t),RU-0.05),0.06,GALV,1)                                   # nuožulni atramos į žiedą
        beam(rot,(*ry(1.0,t),RU-0.05),(*ry(1.3,t),RU-0.05),0.05,GALV,1)                                    # viršutiniai horizontalūs laikikliai
        beam(rot,(*ry(1.0,t),RU-0.3),(*ry(1.3,t),RU-0.3),0.05,GALV,1)
        beam(rot,(*ry(1.3,t),RU-0.05),(*ry(1.0,t),RU-0.3),0.04,GALV,1)
    # Cab Tower Section (2,01 × 2,31 × 3,61): kampų stovai, rėmai apačioje / kabinos grindų lygyje / viršuje; viršuje X, apačioje V
    Px=0.85; Py=0.85; C2=[(-Px,-Py),(Px,-Py),(Px,Py),(-Px,Py)]; zm=CAB0
    for (x,y) in C2: boxaa(rot,(x-0.085,y-0.085,RU),(x+0.085,y+0.085,JZ),BLUE,1)
    for zz in (RU+0.1,zm,JZ-0.1):
        for i in range(4): a_=C2[i]; b_=C2[(i+1)%4]; beam(rot,(a_[0],a_[1],zz),(b_[0],b_[1],zz),0.13,BLUE,1)
    for i in range(4):
        a_=C2[i]; b_=C2[(i+1)%4]; m_=((a_[0]+b_[0])/2,(a_[1]+b_[1])/2)
        beam(rot,(a_[0],a_[1],zm),(b_[0],b_[1],JZ-0.1),0.09,BLUE,1); beam(rot,(b_[0],b_[1],zm),(a_[0],a_[1],JZ-0.1),0.09,BLUE,1)
        beam(rot,(a_[0],a_[1],RU+0.1),(m_[0],m_[1],zm),0.09,BLUE,1); beam(rot,(b_[0],b_[1],RU+0.1),(m_[0],m_[1],zm),0.09,BLUE,1)
    if not lod:
        for x in (0.3,0.6): beam(rot,(x,Py-0.1,RU+0.1),(x,Py-0.1,JZ-0.1),0.05,GALV,1)
        for k in range(1,12): zz=RU+0.1+(JZ-RU-0.2)*k/12; beam(rot,(0.3,Py-0.1,zz),(0.6,Py-0.1,zz),0.035,GALV,1)
    # ---------- LX kabina (5'4" × 3'7" × 6'11" → gylis 1,63, plotis 1,09, aukštis 2,11), kairėje, žiūrint išilgai strėlės ----------
    # pagal Terex / Comedil kabinos nuotraukas: balti rėmai, viršutinis priekio kampas nuožulnus – stoglangis su apsaugos grotelėmis,
    # priekyje du stiklai (viršutinis ir apatinis), grindų langas, didelis šoninis langas, durys su langu gale, elektros spinta
    cz=CAB0; X0=-Px-0.2-1.3; X1=-Px-0.2; YB=-0.2; YF=1.8; CT=cz+2.5   # kabina pastumta į priekį nuo galinės aikštelės (vartotojas)
    W=X1-X0; xc=(X0+X1)/2
    def rect_has(rs,u,v):
        for r in rs:
            if r[0]<=u<=r[2] and r[1]<=v<=r[3]: return r[4] if len(r)>4 else GLASS
        return None
    def wall(O,U,V,lu,lv,glass,col=CABW):
        """Plokščia siena: O kampas, U ir V – vienetiniai kryptys, lu × lv m; glass – stiklo / rėmo stačiakampiai (u0, v0, u1, v1[, spalva]) m."""
        us=sorted(set([0.0,lu]+[g[0] for g in glass]+[g[2] for g in glass])); vs=sorted(set([0.0,lv]+[g[1] for g in glass]+[g[3] for g in glass]))
        for i in range(len(us)-1):
            for j in range(len(vs)-1):
                u0,u1,v0,v1=us[i],us[i+1],vs[j],vs[j+1]
                c=rect_has(glass,(u0+u1)/2,(v0+v1)/2) or col
                P=[tuple(O[k]+U[k]*u+V[k]*v for k in range(3)) for (u,v) in ((u0,v0),(u1,v0),(u1,v1),(u0,v1))]
                rot.append((c,1,[P[0],P[1],P[2]])); rot.append((c,1,[P[0],P[2],P[3]]))
    def poly(P,c):   # iškilas daugiakampis – vėduoklė
        for i in range(1,len(P)-1): rot.append((c,1,[P[0],P[i],P[i+1]]))
    GALV2=(0.72,0.73,0.74)
    # ---------- kabina „Terex“ pagal vartotojo apibrėžtą geometriją (CAD atvaizdas, nuotraukos, vartotojo apvedimai ant tikro krano 2026-12-15) ----------
    # šoninis kontūras: gale – nuožulnus stogelis virš durų (stogas kyla nuo žemo galinio krašto iki viršūnės ir išgaubtu lanku leidžiasi į priekį iki plono
    # galiuko virš stiklo); durys TIK gale, įleistos 20 cm į kabiną; priekis išgaubtas, apačioje smailus „dantis“ žemiau grindų.
    # Šone – kreminė siena (raudonas Terex ženklas, įstrižas užrašas TEREX | COMEDIL) ir stiklo pleištas, platus viršuje ir smailėjantis į danties smaigalį.
    zV=CT-0.70; ov=0.10; ya_=YB+0.25; tooth=0.40; NA=8 if not lod else 4   # ya_ – įstrižainės viršus (iš vartotojo apvedimo ~9 % nuo galinio krašto)
    y_c=YB-0.20; z_c=CT-0.40; y_p=YB+1.0; y_t=YF+ov; z_tip=zV+0.10   # trumpesnis galinis stogelis, švelnus nuolydis (~17°), mažesnis stogo išlinkimas (vartotojas)                                # stogelio galas, viršūnė, priekinis galiukas
    def zroof(y):
        if y<=y_p: return CT-(CT-z_c)*(1-math.sin(math.pi/2*(y-y_c)/(y_p-y_c)))
        u=(y-y_p)/(y_t-y_p); return CT-(CT-z_tip)*(1-math.cos(math.pi/2*u))
    z_r0=zroof(YB)                                                                                # galinės sienos viršus
    # priekinis profilis (išgaubtas): atitraukimas nuo YF kaip z funkcija; apačioje smailus dantis žemiau grindų
    zT=cz-tooth; zf=cz+1.5
    def retr(z):
        if z>=zf: return 0.04*((z-zf)/(zV-zf))**2
        return 0.50*((zf-z)/(zf-zT))**1.7
    nz=12 if not lod else 6
    zl=[zV-(zV-zT)*(k/nz)**1.0 for k in range(nz+1)]                                              # aukščiai nuo stiklo viršaus iki danties smaigalio
    prof=[(YF-retr(z),z) for z in zl]                                                              # (y, z) priekinis kontūras
    T=prof[-1]; yk=T[0]-0.28                                                                       # danties smaigalys ir pasvirusios apačios pradžia
    def yL(z): return ya_+(T[0]-ya_)*(zV-z)/(zV-zT)                                                # stiklo pleišto įstrižainė
    NR=4 if not lod else 2; NF2=9 if not lod else 4
    ys=[y_c+(y_p-y_c)*k/NR for k in range(NR)]+[y_p+(y_t-y_p)*k/NF2 for k in range(NF2+1)]        # stogo stotys (y)
    yU=sorted(set([round(y,6) for y in ys if YB<=y<=YF]+[round(YB,6),round(YF,6),round(ya_,6)]))    # sienos viršaus stotys
    def arch(y):                                                                                  # stiklo viršaus arka (apvali, viršūnė ~40 %), iki 0,22 m virš zV
        if y<=ya_: return zV
        sn=(y-ya_)/(YF-ya_); sn=sn**0.756; return zV+0.22*4*sn*(1-sn)
    # --- išorinė siena (x=X0)
    xx=X0
    poly([(xx,YB,cz),(xx,yk,cz),(xx,ya_,zV),(xx,YB,zV)],CABW)                                    # kreminė dalis kairėje nuo įstrižainės
    poly([(xx,yk,cz),(xx,T[0],T[1]),(xx,ya_,zV)],CABW)                                           # ... ir smailus kreminis dantis iki smaigalio
    for i in range(len(yU)-1):                                                                    # virš stiklo / sienos: juosta nuo stiklo arkos iki lenkto stogo
        y0,y1=yU[i],yU[i+1]; poly([(xx,y0,arch(y0)),(xx,y1,arch(y1)),(xx,y1,zroof(y1)),(xx,y0,zroof(y0))],CABW)
    ak=[ya_+(YF-ya_)*k/(10 if not lod else 5) for k in range(11 if not lod else 6)]
    for i in range(len(ak)-1):                                                                    # stiklas virš zV iki arkos
        a,b=ak[i],ak[i+1]; poly([(xx,a,zV),(xx,b,zV),(xx,b,arch(b)),(xx,a,arch(a))],GLASS)
    for i in range(len(prof)-1):                                                                  # stiklo pleištas: juostos tarp įstrižainės ir priekinio kontūro
        (yr0,z0),(yr1,z1)=prof[i],prof[i+1]
        poly([(xx,yL(z0),z0),(xx,yr0,z0),(xx,yr1,z1),(xx,yL(z1),z1)],GLASS)
    # --- vidinė siena (x=X1): kreminė, kontūras kaip išorinės
    poly([(X1,YB,cz),(X1,yk,cz),(X1,yk,zV),(X1,YB,zV)],CABW)
    poly([(X1,yk,cz),(X1,T[0],T[1])]+[(X1,y,z) for (y,z) in prof[::-1][1:]]+[(X1,yk,zV)],CABW)
    for i in range(len(yU)-1):
        y0,y1=yU[i],yU[i+1]; poly([(X1,y0,zV),(X1,y1,zV),(X1,y1,zroof(y1)),(X1,y0,zroof(y0))],CABW)
    # --- priekis: siaura kreminė juosta virš stiklo ir tamsus stiklas išilgai išgaubto kontūro
    poly([(X0,YF,zV),(X1,YF,zV),(X1,YF,zroof(YF)),(X0,YF,zroof(YF))],CABW)
    for i in range(len(prof)-1):
        (y0,z0),(y1,z1)=prof[i],prof[i+1]
        poly([(X0,y0,z0),(X1,y0,z0),(X1,y1,z1),(X0,y1,z1)],GLASS)
    # --- stogas: lenktas, su nuožulniu stogeliu gale, du tamsūs stoglangiai (didelis priekinėje dalyje, mažas gale)
    mP=0.1
    for i in range(len(ys)-1):
        y0,y1=ys[i],ys[i+1]; z0,z1=zroof(y0),zroof(y1); ym=(y0+y1)/2
        pan=(YB+0.15<=ym<=YB+0.65, YB+1.1<=ym<=YF-0.15)
        if (pan[0] or pan[1]):
            m=0.3 if pan[0] else mP
            for (xa,xb,c) in ((X0,X0+m,CABW),(X0+m,X1-m,GLASS),(X1-m,X1,CABW)):
                poly([(xa,y0,z0),(xb,y0,z0),(xb,y1,z1),(xa,y1,z1)],c)
        else: poly([(X0,y0,z0),(X1,y0,z0),(X1,y1,z1),(X0,y1,z1)],CABW)
    # galinis stogelis – storas „plastmasinis“ korpusas (storis th): apačia lygiagreti viršui, šoniniai paviršiai, nuožulnus galinis kraštas
    th=0.14; cs=[y_c+(YB-y_c)*k/3 for k in range(4)]
    for i in range(3):
        a,b=cs[i],cs[i+1]
        poly([(X0,a,zroof(a)-th),(X1,a,zroof(a)-th),(X1,b,zroof(b)-th),(X0,b,zroof(b)-th)],(0.86,0.86,0.83))              # apačia
        for xx_ in (X0,X1): poly([(xx_,a,zroof(a)-th),(xx_,b,zroof(b)-th),(xx_,b,zroof(b)),(xx_,a,zroof(a))],CABW)          # šonai
    poly([(X0,y_c,zroof(y_c)),(X1,y_c,zroof(y_c)),(X1,y_c+0.05,zroof(y_c)-th),(X0,y_c+0.05,zroof(y_c)-th)],CABW)           # nuožulnus galinis kraštas
    poly([(X0,YF,zV),(X1,YF,zV),(X1,y_t,z_tip-0.02),(X0,y_t,z_tip-0.02)],(0.86,0.86,0.83))
    poly([(X0,y_t,z_tip),(X1,y_t,z_tip),(X1,y_t,z_tip-0.02),(X0,y_t,z_tip-0.02)],CABW)
    # --- apačia: plokščia grindų dalis ir pasvira (iki danties smaigalio)
    poly([(X0,YB,cz),(X1,YB,cz),(X1,yk,cz),(X0,yk,cz)],GREY)
    poly([(X0,yk,cz),(X1,yk,cz),(X1,T[0],T[1]),(X0,T[0],T[1])],CABW)
    # --- galinė siena: durys ĮLEISTOS 20 cm į kabiną (nišoje), virš jų – stogelis; šone durų nėra
    dw=0.8; d0=0.2; dh=1.95; rec=0.20
    xd0=X0+d0; xd1=X0+d0+dw
    wall((X0,YB,cz),(1,0,0),(0,0,1),d0,z_r0-cz,[])                                               # kairysis stulpas (išorėje)
    wall((xd1,YB,cz),(1,0,0),(0,0,1),X1-xd1,z_r0-cz,[])                                          # dešinysis stulpas
    wall((xd0,YB,cz+dh),(1,0,0),(0,0,1),dw,z_r0-cz-dh,[])                                        # sąramos juosta virš durų
    poly([(xd0,YB,cz),(xd0,YB+rec,cz),(xd0,YB+rec,cz+dh),(xd0,YB,cz+dh)],CABW)                  # nišos šonai
    poly([(xd1,YB,cz),(xd1,YB+rec,cz),(xd1,YB+rec,cz+dh),(xd1,YB,cz+dh)],CABW)
    poly([(xd0,YB,cz+dh),(xd1,YB,cz+dh),(xd1,YB+rec,cz+dh),(xd0,YB+rec,cz+dh)],(0.86,0.86,0.83))  # nišos lubos
    wall((xd0,YB+rec,cz),(1,0,0),(0,0,1),dw,dh,[(0,0,0.04,dh,DARK),(dw-0.04,0,dw,dh,DARK),(0,dh-0.04,dw,dh,DARK),(0,0,dw,0.04,DARK),
        (0.1,1.0,dw-0.1,1.8),(dw-0.17,0.95,dw-0.1,1.02,DARK)])
    # --- raudonas Terex ženklas ir įstrižas užrašas TEREX | COMEDIL išorinėje sienoje (lygiagretus stiklo įstrižainei; skaitosi iš išorės, žiūrint į priekį dešinėn)
    def qd(P,c): rot.append((c,1,[P[0],P[1],P[2]])); rot.append((c,1,[P[0],P[2],P[3]]))
    xo_=X0-0.012
    qd([(xo_,ya_-0.42,zV-0.12),(xo_,ya_-0.24,zV-0.12),(xo_,ya_-0.24,zV-0.3),(xo_,ya_-0.42,zV-0.3)],(0.8,0.1,0.1))
    if not lod:
        ln=math.hypot(T[0]-ya_,zV-zT); rd=((T[0]-ya_)/ln,-(zV-zT)/ln); up=((zV-zT)/ln,(T[0]-ya_)/ln)    # (y, z): skaitymo kryptis (į priekį ir žemyn) ir raidės viršus (į priekį ir aukštyn)
        GL={'T':[((0,1),(1,1)),((0.5,1),(0.5,0))],'E':[((1,1),(0,1)),((0,1),(0,0)),((0,0),(1,0)),((0,0.5),(0.8,0.5))],
            'R':[((0,0),(0,1)),((0,1),(0.85,1)),((0.85,1),(0.85,0.5)),((0.85,0.5),(0,0.5)),((0.3,0.5),(0.9,0))],'X':[((0,0),(1,1)),((0,1),(1,0))],
            'C':[((1,1),(0,1)),((0,1),(0,0)),((0,0),(1,0))],'O':[((0,0),(1,0)),((1,0),(1,1)),((1,1),(0,1)),((0,1),(0,0))],
            'M':[((0,0),(0,1)),((0,1),(0.5,0.5)),((0.5,0.5),(1,1)),((1,1),(1,0))],
            'D':[((0,0),(0,1)),((0,1),(0.7,1)),((0.7,1),(1,0.7)),((1,0.7),(1,0.3)),((1,0.3),(0.7,0)),((0.7,0),(0,0))],
            'I':[((0.5,0),(0.5,1))],'L':[((0,1),(0,0)),((0,0),(1,0))],'|':[((0.5,-0.15),(0.5,1.15))]}
        txt=[(c,0.19,0.16,0.12) for c in 'TEREX']+[('|',0.12,0.16,0.0)]+[(c,0.115,0.09,0.07) for c in 'COMEDIL']   # (raidė, žingsnis, aukštis, plotis)
        s0=0.07*ln; pos=0.0
        for (ch,adv,hh,wl) in txt:
            for (pa,pb) in GL[ch]:
                P=[]
                for (sx,tx) in (pa,pb):
                    sA=s0+pos+sx*wl; tA=-(0.16+0.06)+tx*hh                   # užrašo eilutė rąžtu nuo įstrižainės (virš jos – raidžių viršus)
                    bx=ya_+rd[0]*sA+up[0]*tA; bz=zV+rd[1]*sA+up[1]*tA
                    P.append((X0-0.0125,bx,bz))
                beam(rot,P[0],P[1],0.022,DARK,1)
            pos+=adv
    # --- apačia: plieniniai ilgiai
    for x in (X0+0.15,X1-0.15): boxaa(rot,(x-0.06,YB-0.1,cz-0.24),(x+0.06,yk+0.1,cz-0.02),(0.72,0.73,0.74),1)
    # elektros dėžutė gale ir laidai į galvos rėmą
    boxaa(rot,(X1-0.36,YB-0.16,cz+0.95),(X1-0.08,YB-0.005,cz+1.4),GREY,1)
    for dx in (-0.04,0.04):
        P=[(X1-0.22+dx,YB-0.08,cz+0.95),(X1-0.22+dx,YB-0.08,cz+0.25),(-Px+dx,YB-0.08,cz+0.25),(-Px+dx,-Py+0.1,cz+0.25)]
        chord(rot,P,0.025,DARK,1)
    # konsolės: kabina pritvirtinta prie galvos rėmo šono (kabinos grindų lygyje)
    for y in (0.0,1.1):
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
    grate(rot,X0-0.05,-Px,YB-0.95,YB-0.04,cz-0.05,1,lod)
    railing(rot,[(X0-0.05,YB-0.08),(X0-0.05,YB-0.95),(-Px,YB-0.95)],cz,WHITE,1,lod)
    # ---------- strėlė pagal Arcomet / Terex CTT 331-16 dalių sąrašą: 45 m = sekcijos 14 + 4 + 5 + 6 + 7 + galas ----------
    # trikampis pjūvis, apatinės juostos x=±JW (karučio bėgiai, lygios), viršutinė x=0 – aukštis pagal sekciją (perėjimas – pirmame
    # žemesnės sekcijos skyde); stovai kiekviename mazge, šonų įstrižainės viena kryptimi (N), sekcijų sandūros – stipresni rėmai
    zt=JZ+JSECS[-1][2]-0.17
    y=S14Y0; prevH=None; k=0   # CTT 181: visa strėlė (ir šaknies sekcija 22) – paprastas trikampis pjūvis, be V pastiprinimo
    y40=None
    for si,(nm,ln,hh,cc,kk) in enumerate(JSECS):
        col=BLUE if si%2==0 else WHITE   # sekcijos pakaitomis mėlyna / balta (22 – mėlyna) – matosi sandūros ir numeriai (vartotojas)
        n=max(2,int(round(ln/2.6))) if not lod else max(1,int(round(ln/5.2)))
        h0=(prevH if prevH is not None else hh)-0.17; h1=hh-0.17
        tap=nm in TAPER; he=TAPER.get(nm,hh)-0.17   # lankstinuko brėžinys: 25 (2,20→1,83) ir 6 (1,80→1,30) žemėja tolygiai visu ilgiu
        for i in range(n):
            y0=y+ln*i/n; y1=y+ln*(i+1)/n
            if tap: za=JZ+h0+(he-h0)*i/n; zb=JZ+h0+(he-h0)*(i+1)/n
            else: za=JZ+(h0 if i==0 else h1); zb=JZ+h1
            L0=(-JW,y0,JZ); R0=(JW,y0,JZ); T0=(0,y0,za); L1=(-JW,y1,JZ); R1=(JW,y1,JZ); T1=(0,y1,zb)
            beam(rot,L0,L1,0.14,col,kk); beam(rot,R0,R1,0.14,col,kk); beam(rot,T0,T1,0.12,col,kk)
            tj=0.12 if i==0 else 0.07                                                          # sandūros rėmas storesnis
            if i==0 and si>0:   # sekcijų sandūra (kaip CTT-331): viršutinėje juostoje paguldytos ausys ir stačias juodas kaištis
                boxaa(rot,(-0.12,y0-0.12,za-0.035),(0.12,y0+0.12,za+0.035),GREY,kk)
                cyl(rot,(0.0,y0,za-0.16),(0.0,y0,za+0.16),0.06,12 if not lod else 6,DARK,kk)
            beam(rot,L0,R0,tj+0.01,col,kk); beam(rot,L0,T0,tj,col,kk); beam(rot,R0,T0,tj,col,kk)
            beam(rot,T0,L1,0.065,col,kk); beam(rot,T0,R1,0.065,col,kk)
            if not lod: beam(rot,L0 if k%2==0 else R0,R1 if k%2==0 else L1,0.05,col,kk)
            k+=1
        y+=ln; prevH=TAPER.get(nm,hh)
        if nm=='25': y40=y
    # strėlės galas (Jib Tip, 2,26 m, aukštis 1,47 m): viršutinė juosta nusileidžia, galinis rėmas ir atrama
    # strėlės galas: du variantai pagal paskutinės sekcijos aukštį – 30 (po 6 / 7, 2,18 m), 31 (po 8…13, 1,85 m), kad nebūtų laiptelio;
    # gale išorėje – karučio lyno skridinys
    for (kk,hl,tc) in ((30,1.8,WHITE),(31,1.3,WHITE),(32,1.8,BLUE),(33,1.3,BLUE)):   # galas – paskutinės sekcijos spalvos (vartotojas: atskiros baltos dalies nėra)
        y=y40; ye=y+JTIP; zl=JZ+hl-0.17; ze=zl   # galas nukirstas stačiai – paskutinės sekcijos aukščiu (lankstinuko brėžinys, vartotojas)
        boxaa(rot,(-0.12,y-0.12,zl-0.035),(0.12,y+0.12,zl+0.035),GREY,kk)                    # sandūra su paskutine sekcija: ausys
        cyl(rot,(0.0,y,zl-0.16),(0.0,y,zl+0.16),0.06,12 if not lod else 6,DARK,kk)            # stačias juodas kaištis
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
        GR=(0.70,0.22,0.15); PL=(0.45,0.44,0.42); zg=JZ+0.9; yo=ye+0.45; W=JW+0.08; zm=(JZ+zg)/2+0.05
        boxaa(rot,(-W,ye,JZ+0.06),(W,yo,JZ+0.1),PL,kk)                                   # rifliuota plokštė
        beam(rot,(-W,ye,JZ),(W,ye,JZ),0.12,GR,kk); beam(rot,(-W,yo,JZ),(W,yo,JZ),0.12,GR,kk)   # rėmas
        for sx in (-1,1):
            beam(rot,(sx*W,ye,JZ),(sx*W,yo,JZ),0.12,GR,kk)
            boxaa(rot,(sx*JW-0.07,ye-0.2,JZ+0.1),(sx*JW+0.07,ye-0.04,JZ+0.34),GR,kk)        # atramos ratams
            beam(rot,(sx*W,yo,JZ),(sx*W,yo,zg),0.07,GR,kk)                                  # stovai išoriniuose kampuose
        for z,t in ((zg,0.06),(zm,0.05)):
            beam(rot,(-W,yo,z),(W,yo,z),t,GR,kk)                                            # skersai
            beam(rot,(-W,yo,z),(-W,ye,z),t,GR,kk)                                           # kairys šonas iki strėlės galo
            beam(rot,(W,yo,z),(W,ye+0.25*(0.45),z),t,GR,kk)                                   # dešinys – trumpesnis (anga)
        beam(rot,(W,ye+0.25*(0.45),zg),(W,ye+0.15*(0.45),JZ+0.12),0.025,DARK,kk)              # grandinėlė
        for x in (-0.04,0.16): boxaa(rot,(x-0.02,ye+0.05,JZ-0.45),(x+0.02,ye+0.45,JZ),tc,kk)   # skridinio laikikliai
        cyl(rot,(-0.01,ye+0.3,JZ-0.25),(0.13,ye+0.3,JZ-0.25),0.18,10 if not lod else 6,DARK,kk)          # karučio lyno skridinys (x −0,2)
        zTop=zl; zI=zTop-0.32                                                       # vidinis galo skridinys po viršutine juosta
        cyl(rot,(0.13,ye-1.0,zI),(0.27,ye-1.0,zI),0.15,10 if not lod else 6,DARK,kk)
        beam(rot,(0.2,ye-1.0,zI),(0.0,ye-1.0,zTop),0.04,tc,kk)
        boxaa(rot,(-0.12,ye-0.36,JZ-0.08),(0.0,ye-0.22,JZ+0.04),DARK,kk)                                  # kėlimo lyno galo tvirtinimas (mažas, juodas, apačioje viduje)
        boxaa(rot,(-0.1,ye-0.23,JZ-0.07),(-0.02,ye-0.05,JZ+0.03),tc,kk)                                # jo laikiklis – privirintas prie galinio skersinio ir atramos (vartotojas)
    # ---------- uodega (atsvarų strėlė) ----------
    # dvi šoninės santvaros (apačia TZ, viršus TZ+TGH) su stovais ir įstrižainėmis, skersiniai, takas su grotelėmis,
    # turėklai abiejose pusėse, lenta; viršuje nuo galvos – santvara (iki −YT), nuo jos – du tempikliai iki uodegos galo.
    ty=-1.2; td=TZ+TGH; TE=-TAIL+0.2   # (galinio rėmo išorė = -TAIL-1.0 = -15,4 m nuo ašies pagal specifikaciją) uodegos galas (prie atsvarų plokščių); už jo išorėje kabo mažų blokų rėmas (vartotojas)
    tstep=2.0 if not lod else 4.0
    yt=nodes(S14Y0,TE,tstep)   # uodega tvirtinama sekcijos 14 gale (vartotojo žymė), ne prie galvos
    for sx in (-1,1):   # šoninės sijos – vientisos (dvitėjis / dėžė), ne santvaros (vartotojas)
        boxaa(rot,(sx*TW-0.09,TE,TZ),(sx*TW+0.09,S14Y0,td),WHITE,1)
    DK=TZ+TGH   # (= JZ − 0,1; sijų viršus) takas – sekcijos 14 apatinių juostų lygyje: per jos vidurį ir toliau uodegos viduryje tarp šoninių sijų (vartotojo nuotraukos)
    for y in yt:
        beam(rot,(-TW,y,DK-0.1),(TW,y,DK-0.1),0.08,WHITE,1)                                    # tako sijos – po grotelėmis
        if not lod: beam(rot,(-TW,y,TZ),(TW,y,TZ),0.07,WHITE,1)
    grate(rot,-TW+0.08,TW-0.08,TE+3.7,S14Y0,DK,1,lod)                                   # uodegos takas (tinklinės grotelės)
    # tako galas prie atsvarų juda kartu su jais (rūšis 4): prie išimto bloko vietos (-TAIL+3,7…4,02) – skylė (vartotojas)
    grate(rot,-TW+0.08,TW-0.08,TE+1.74,TE+3.7,DK,4,lod)
    for yy in (TE+1.38,TE+1.74): beam(rot,(-TW,yy,DK-0.04),(TW,yy,DK-0.04),0.06,WHITE,4)   # skylės kraštai                                   # uodegos takas (tinklinės grotelės) – iki atsvarų
    grate(rot,-0.6,0.6,S14Y0,ty,DK,1,lod)                                                  # takas sekcijos 14 viduje
    railing(rot,[(-0.65,ty),(-0.65,S14Y0)],DK+0.05,GALV,1,lod,step=1.5,t=0.045)
    railing(rot,[(0.65,ty),(0.65,S14Y0)],DK+0.05,GALV,1,lod,step=1.5,t=0.045)
    for sx in (-1,1): railing(rot,[(sx*TW,S14Y0),(sx*TW,TE+3.7)],DK+0.05,GALV,1,lod,step=1.5,t=0.045)
    # tempikliai (vartotojo nuotrauka): vienas baltas strypas kiekvienoje pusėje – nuo galvos viršaus (skersinis balkis) beveik horizontaliai iki
    # sąlinkio taško už galvos galo, ten perlenkiamas ir nusileidžia ~20° iki uodegos šoninės sijos ties atsvarų blokais (iki blokų)
    YP=TE+2.0; ZE=DK+0.05; sl=math.tan(math.radians(21))
    yc=YP+(APX-ZE)/sl                                   # kampas: kur nusileidžianti tiesė kerta viršaus lygį
    dl=math.hypot(1,sl); dy,dz=-1/dl,-sl/dl               # nusileidimo kryptis (nuo galvos link uodegos: y mažėja)
    Q0=(yc+0.25,APX); Q1=(yc,APX); Q2=(yc+dy*0.5,APX+dz*0.5)   # A viršūnė prasideda ties jungtimi (galvos galo viršus), toliau pratęsimų nėra
    arc=[((1-t)**2*Q0[0]+2*(1-t)*t*Q1[0]+t*t*Q2[0],(1-t)**2*Q0[1]+2*(1-t)*t*Q1[1]+t*t*Q2[1]) for t in [k/8 for k in range(9)]]   # glotnus perlenkimas
    XA=0.15                                                   # viršuje (galvos viršuje) juostos beveik susijungia – „gulinti A“ plane: prie uodegos išsiskiria iki sijų ±TW
    def xb(y): return XA+(TW-XA)*max(0.0,min(1.0,(Q0[0]-y)/(Q0[0]-YP)))
    yb_=Q2[0]-1.3; zb_=Q2[1]+(yb_-Q2[0])*(ZE-Q2[1])/(YP-Q2[0])           # skersinė horizontali sija tarp juostų (A skersinis)
    pts=arc+[(yb_,zb_),(YP,ZE)]
    for sx in (-1,1):   # A detalė (ruda) iki skersinės sijos, toliau – baltos sijos iki uodegos šoninių sijų (vartotojas)
        for a_,b_ in zip(pts,pts[1:]): beam(rot,(sx*xb(a_[0]),a_[0],a_[1]),(sx*xb(b_[0]),b_[0],b_[1]),0.09,RUST if b_[0]>=yb_-1e-9 else WHITE,1)
    beam(rot,(-xb(yb_),yb_,zb_),(xb(yb_),yb_,zb_),0.1,RUST,1)
    for sx in (-1,1):
        cyl(rot,(sx*TW,YP+3.2,TZ),(sx*TW,YP+3.2,TZ-1.2),0.05,8,DARK,1)                                 # kojelė iš apačios
        boxaa(rot,(sx*TW-0.1,YP+3.1,TZ-0.04),(sx*TW+0.1,YP+3.3,TZ),DARK,1)
    # ---------- uodegos galas (rūšis 4 – pastumiama į uodegos galą): atsvarai, gervė, spintos ----------
    # iš tako pusės: atsvarų blokas viduryje (viršus ~1,1 m virš tako), už jo galinė aikštelė su gerve ir spintomis
    # atsvarai – takų viduje: prie atsvarų takas praplatėja, šoniniai tilteliai apeina bloką iš abiejų pusių (vartotojo nuotrauka)
    WO=TW   # CTT 181: išorinių darbo takų nėra – tik vidinė ėjimo aikštelė, uodega siaura (vartotojas)
    for sx in (-1,1):
        railing(rot,[(sx*TW,TE+3.7),(sx*WO,TE)],DK+0.05,GALV,4,lod,step=1.2,t=0.045)
        for y in (TE,TE+0.9,TE+2.1): beam(rot,(-WO,y,DK-0.1),(WO,y,DK-0.1),0.08,WHITE,4)   # konsolės
    # atsvarai (CTT 181, vartotojo nuotraukos): aukštos siauros betono plokštės kabo uodegos viduryje tarp šoninių sijų; už jų – raudonas
    # atsvarų krepšys (1,2 × 0,75 × 2,7 m) su X sutvirtinimais ir Cranbalt ženklu
    ya=TE; zb=DK+0.7; XW=0.5; NW=0.1; ND=0.25; TH=0.4
    plates=[(2.7,CONC2),(2.7,CONC),(2.7,CONC2),(2.0,CONC2)]   # pirmoji plokštė (prie mažų blokų rėmo) išimta – uodegoje lieka kiaurymė (vartotojas)
    y=ya+TH
    for yy in (ya,ya+TH): beam(rot,(-TW,yy,DK-0.04),(TW,yy,DK-0.04),0.06,WHITE,4)                      # kiaurymės kraštai
    for (hh,c) in plates:
        y0=y+0.01; y1=y+TH-0.01; za=zb-hh
        boxaa(rot,(-XW,y0,za),(XW,y1,zb-ND),c,4)                         # plokštės kūnas
        for sx in (-1,1): boxaa(rot,(min(sx*NW,sx*XW),y0,zb-ND),(max(sx*NW,sx*XW),y1,zb),c,4)   # viršaus pečiai abipus išpjovos
        if not lod:
            for (sx,zz) in ((-1,za+hh*0.62),(1,za+hh*0.3)): cyl(rot,(sx*XW,(y0+y1)/2,zz),(sx*(XW+0.08),(y0+y1)/2,zz),0.035,6,DARK,4)
        y+=TH
    # krepšys uodegos gale: kampiniai stovai, viršutinis ir apatinis rėmas, X sutvirtinimai šonuose, ženklas gale
    RED=(0.70,0.13,0.11)
    bx=0.68; by1=TE; by0=TE-1.2; bz0=DK-2.3; bz1=DK+0.5
    for (x,yy) in ((-bx,by0),(bx,by0),(bx,by1),(-bx,by1)): boxaa(rot,(x-0.05,yy-0.05,bz0),(x+0.05,yy+0.05,bz1),RED,4)
    for z in (bz0,bz1,DK-0.9):
        beam(rot,(-bx,by0,z),(bx,by0,z),0.08,RED,4); beam(rot,(-bx,by1,z),(bx,by1,z),0.08,RED,4)
        beam(rot,(-bx,by0,z),(-bx,by1,z),0.08,RED,4); beam(rot,(bx,by0,z),(bx,by1,z),0.08,RED,4)
    for sx in (-1,1):
        beam(rot,(sx*bx,by0,bz0),(sx*bx,by1,DK-0.9),0.06,RED,4); beam(rot,(sx*bx,by1,bz0),(sx*bx,by0,DK-0.9),0.06,RED,4)
        beam(rot,(sx*bx,by0,DK-0.9),(sx*bx,by1,bz1),0.06,RED,4); beam(rot,(sx*bx,by1,DK-0.9),(sx*bx,by0,bz1),0.06,RED,4)
    boxaa(rot,(-0.45,by0-0.03,bz0+0.15),(0.45,by0,bz0+1.05),(0.10,0.14,0.30),4)                        # tamsiai mėlyna lenta
    for (a1,b1) in (((-0.2,0.0),(0.0,0.2)),((0.0,0.2),(0.2,0.0)),((0.2,0.0),(0.0,-0.2)),((0.0,-0.2),(-0.2,0.0))):
        beam(rot,(a1[0]*0.9,by0-0.04,bz0+0.6+a1[1]),(b1[0]*0.9,by0-0.04,bz0+0.6+b1[1]),0.035,(0.85,0.65,0.15),4)   # Cranbalt rombas (geltonas)
    # atsvarų blokai krepšio viduje (nuotrauka): 4 gulsčios betono plokštės viena ant kitos, viršus – tuščias rėmas su turėklu
    for k in range(4):
        za=bz0+0.12+0.56*k
        boxaa(rot,(-0.60,by0+0.1,za),(0.60,by1-0.1,za+0.54),CONC2 if k%2==0 else CONC,4)
    # kėlimo gervė 30 AFC 40 (1,5 × 0,88 × 1,8 m): sekcijos 22 gale prie bokšto – grindys su turėklais, rėmas, būgnas, reduktorius ir variklis
    DRY=DRYG; DRZ=DRZG; DR=0.45
    grate(rot,-1.0,1.0,DRY-0.95,TDY+1.0,DK,1,lod)                                                       # bendra grindų aikštelė abiem gervėm
    railing(rot,[(-1.0,TDY+1.0),(-1.0,DRY-0.95),(1.0,DRY-0.95),(1.0,TDY+1.0)],DK+0.05,GALV,1,lod,step=1.5,t=0.045)
    boxaa(rot,(-0.72,DRY-0.7,DK+0.05),(0.9,DRY+0.7,DK+0.18),BLUE,1)                                       # rėmas
    for x in (-0.4,0.52): boxaa(rot,(x-0.05,DRY-0.42,DK+0.18),(x+0.05,DRY+0.42,DRZ-0.1),BLUE,1)         # būgno stovai
    for x in (-0.37,0.49): cyl(rot,(x-0.04,DRY,DRZ),(x+0.04,DRY,DRZ),DR+0.1,12 if not lod else 8,GREY,9)
    nv=18 if not lod else 1                                                                              # vijos – gretimi segmentai pakaitomis tamsesni / šviesesni
    for k in range(nv):
        xa=-0.33+0.78*k/nv; xb=-0.33+0.78*(k+1)/nv
        cyl(rot,(xa,DRY,DRZ),(xb,DRY,DRZ),DR,12 if not lod else 8,ROPE1 if k%2==0 else ROPE2,9)
    for x in (-0.37,0.49): boxaa(rot,(x-0.05,DRY+0.45,DRZ-0.05),(x+0.05,DRY+0.55,DRZ+0.05),DARK,9)       # varžtai
    boxaa(rot,(-0.72,DRY-0.4,DRZ-0.3),(-0.45,DRY+0.4,DRZ+0.3),GREY,1)                                    # reduktorius
    cyl(rot,(-0.95,DRY,DRZ),(-0.72,DRY,DRZ),0.22,12 if not lod else 8,MOTOR,1)                          # variklis
    boxaa(rot,(0.57,DRY-0.08,DRZ-0.08),(0.7,DRY+0.08,DRZ+0.08),YEL,1)                                    # ribotuvas
    boxaa(rot,(-0.95,-2.6,DK+0.05),(-0.5,-2.1,DK+1.5),CABW,1)                                            # elektros spinta
    # kėlimo lynas: nuo būgno viršaus (rūšis 8 – galas su atsvarais) per galvą iki karučio (rūšis 7 – galas juda su karučiu)
    # lynas eina viršumi: nuo būgno viršaus įstrižai aukštyn virš atsvarų į skridinį sekcijos 14 gale (viršuje, viduje),
    # toliau per sekcijos vidų prie viršaus į skridinį ties galva ir žemyn strėlės viduje iki karučio (vartotojo nuotrauka)
    zs=APX-0.35
    S1=(0.0,-2.4,zs); S2=(0.0,1.0+PS,zs)
    R0=(0.0,DRY,DRZ+DR+0.01); R2=(0.0,TR,JZ-0.05)
    beam(rot,R0,(0.0,S1[1],S1[2]+0.2),0.035,DARK,8)   # tiesiai, be lūžio (vartotojas)
    beam(rot,(0.0,S1[1],S1[2]+0.2),(0.0,S2[1],S2[2]+0.2),0.035,DARK,1)
    # po strėle prie bokšto – du skridiniai (vartotojo nuotrauka): didelis kėlimo (r 0,45) ir mažas karučio (r 0,22), su laikikliais
    beam(rot,(0.0,S2[1],S2[2]+0.2),(0.06,2.15+PS,JZ-0.5),0.035,DARK,1)   # kėlimo lynas žemyn palei galvą į didelį skridinį; toliau – programa
    cyl(rot,(0.0,2.6+PS,JZ-0.5),(0.12,2.6+PS,JZ-0.5),0.45,14 if not lod else 8,DARK,1)
    for x in (-0.04,0.16): boxaa(rot,(x-0.02,2.45+PS,JZ-0.6),(x+0.02,2.75+PS,JZ),BLUE,1)
    cyl(rot,(-0.1,1.6+PS,JZ-0.3),(-0.02,1.6+PS,JZ-0.3),0.22,10 if not lod else 6,DARK,1)
    for x in (-0.14,0.02): boxaa(rot,(x-0.02,1.5+PS,JZ-0.38),(x+0.02,1.7+PS,JZ),BLUE,1)
    for (sy,sz) in ((S1[1],S1[2]),(S2[1],S2[2])):   # skridiniai su laikikliais nuo viršutinių juostų
        cyl(rot,(-0.05,sy,sz),(0.05,sy,sz),0.22,10 if not lod else 6,DARK,1)
        for sx in (-1,1): beam(rot,(sx*0.07,sy,sz),(0.0,sy,APX),0.05,BLUE,1)
    # ---------- karutis, lynai, kablys ----------
    # karučio gervė – strėlės viduje virš kabinos (vartotojo nuotraukos): ilgas būgnas skersai su lyno vijomis, vienoje pusėje
    # tame pačiame ašies tęsinyje cilindrinis variklis, kitoje – mažas ribotuvas su kabeliu; po jais rėmas su plokšte
    gy=TDY; gz=JZ+0.55   # kaip tikrovėje – variklis išlenda iš konstrukcijų (vartotojas), tik dailesnis
    boxaa(rot,(-0.75,gy-0.35,JZ+0.2),(0.85,gy+0.35,JZ+0.26),WHITE,1)                               # plokštė
    for x in (-0.62,0.37): boxaa(rot,(x-0.04,gy-0.12,JZ+0.26),(x+0.04,gy+0.12,gz),WHITE,1)          # stovai
    nv=12 if not lod else 1
    for k in range(nv):
        xa=-0.58+0.93*k/nv; xb=-0.58+0.93*(k+1)/nv
        cyl(rot,(xa,gy,gz),(xb,gy,gz),0.2,12 if not lod else 6,ROPE1 if k%2==0 else ROPE2,10)
    # karučio būgnas – rūšis 10: sukasi apie ašį (gy, gz) pagal karučio poslinkį (r 0,2); tamsios juostos išilgai – matytųsi sukimasis
    for an in (0.0,math.pi):
        beam(rot,(-0.58,gy+0.2*math.sin(an),gz+0.2*math.cos(an)),(0.35,gy+0.2*math.sin(an),gz+0.2*math.cos(an)),0.05,DARK,10)
    for x in (-0.6,0.36): cyl(rot,(x-0.02,gy,gz),(x+0.02,gy,gz),0.26,12 if not lod else 6,GREY,1)
    boxaa(rot,(0.38,gy-0.17,gz-0.17),(0.62,gy+0.17,gz+0.17),MOTOR,1)                             # reduktorius būgno gale
    cyl(rot,(0.5,gy+0.17,gz),(0.5,gy+0.22,gz),0.21,12 if not lod else 6,MOTOR2,1)                 # flanšas
    nf=6 if not lod else 1                                                                         # variklis HORIZONTALUS, nukreiptas į priekį (į strėlę) – su aušinimo briaunomis
    for k in range(nf):
        ya=gy+0.22+0.6*k/nf; yb=gy+0.22+0.6*(k+1)/nf
        cyl(rot,(0.5,ya,gz),(0.5,yb,gz),0.18 if k%2==0 else 0.165,12 if not lod else 6,MOTOR if k%2==0 else MOTOR2,1)
    cyl(rot,(0.5,gy+0.82,gz),(0.5,gy+0.95,gz),0.15,12 if not lod else 6,MOTOR2,1)                 # ventiliatoriaus gaubtas
    cyl(rot,(0.5,gy+0.95,gz),(0.5,gy+0.99,gz),0.05,8,DARK,1)
    boxaa(rot,(0.6,gy+0.4,gz-0.1),(0.73,gy+0.58,gz+0.1),MOTOR2,1)                                 # gnybtų dėžutė
    boxaa(rot,(-0.76,gy-0.07,gz-0.06),(-0.62,gy+0.07,gz+0.08),LIMIT,1)                            # ribotuvas
    chord(rot,[(-0.69,gy+0.07,gz),(-0.69,gy+0.25,JZ+0.27),(0.6,gy+0.25,JZ+0.27),(0.66,gy+0.45,gz+0.12)],0.02,DARK,1)   # kabelis
    # trečias karučio lyno skridinys – strėlės viduje po viršutine juosta prie galvos (iš jo lynas leidžiasi į karučio gervę)
    cyl(rot,(0.13,3.2+PS,JZ+1.95),(0.27,3.2+PS,JZ+1.95),0.15,10 if not lod else 6,DARK,1)
    beam(rot,(0.2,3.2+PS,JZ+1.95),(0.0,3.2+PS,JZ+2.32),0.04,BLUE,1)
    # karutis (CTT 181: 1,35 × 1,60 × 0,90 m): 4 balti ratai rėmo viršutiniuose taškuose, rėmas iš šoninių sijų ir skersinių, skridinių blokas;
    # ratai 1,25 m vienas nuo kito (lankstinuko brėžinys, mastelis pagal 5,20 m sekcijas – vartotojas)
    for sx in (-1,1):
        wz=JZ+0.1+0.15
        for y in (-0.625,0.625):
            cyl(rot,(sx*(JW+0.0),TR+y,wz),(sx*(JW+0.1),TR+y,wz),0.15,12 if not lod else 6,WHITE,5)         # ratas
            cyl(rot,(sx*(JW-0.05),TR+y,wz),(sx*0.72,TR+y,wz),0.045,8,DARK,5)                                # ašis – kiaurai ratą
            boxaa(rot,(min(sx*0.72,sx*0.77),TR+y-0.12,JZ-0.5),(max(sx*0.72,sx*0.77),TR+y+0.12,wz+0.06),BLUE,5)   # plokštė
        boxaa(rot,(sx*0.8-0.06,TR-0.68,JZ-0.58),(sx*0.8+0.06,TR+0.68,JZ-0.46),BLUE,5)                       # šoninė sija
        for y in (-0.6,0.6): boxaa(rot,(sx*0.8-0.045,TR+y-0.045,JZ-0.95),(sx*0.8+0.045,TR+y+0.045,JZ-0.46),BLUE,5)   # kojos
    for y in (-0.6,0.0,0.6): boxaa(rot,(-0.8,TR+y-0.05,JZ-0.58),(0.8,TR+y+0.05,JZ-0.46),BLUE,5)            # skersiniai
    boxaa(rot,(-0.3,TR-0.28,JZ-0.75),(0.3,TR+0.28,JZ-0.45),BLUE,5)                                          # skridinių blokas
    for x in (-0.15,0.15): cyl(rot,(x-0.03,TR,JZ-0.6),(x+0.03,TR,JZ-0.6),0.18,8,DARK,5)
    # karučio aptarnavimo aikštelė: kabinos pusėje, narvas su turėklais
    zf=JZ-0.58; xo=-1.45; xi=-0.85
    grate(rot,xo,xi,TR-0.55,TR+0.55,zf,5,lod)
    for y in (-0.55,0.55): boxaa(rot,(xo,TR+y-0.04,zf-0.1),(xi,TR+y+0.04,zf),BLUE,5)
    for (x,y) in ((xo,-0.55),(xo,0.55),(xi,-0.55),(xi,0.55)): beam(rot,(x,TR+y,zf-0.4),(x,TR+y,zf+1.9),0.06,BLUE,5)
    for h in ((0.55,1.1,1.6) if not lod else (1.1,1.9)):
        beam(rot,(xo,TR-0.55,zf+h),(xo,TR+0.55,zf+h),0.045,BLUE,5)
        for y in (-0.55,0.55): beam(rot,(xo,TR+y,zf+h),(xi,TR+y,zf+h),0.045,BLUE,5)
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
    print('PS',PS,'jib0',JIB,'jibOpt',[x[1] for x in JSECS if x[4]>1]); print('drumY',DRYG,'drumZ',DRZG,'tdY',TDY); print('Model: cab0',CAB0,'jibZ',JZ+JH/2,'tailZ',TZ+TGH/2,'apexH',APX,'ropeTop',ROPE_TOP,'hookTop',HOOK_TOP,'loadBot',HOOK_BOT,'cwOut',-TAIL-1.0,'mastTop',SUP,'tail0',TAIL+1.0,'trolley0',TR)
