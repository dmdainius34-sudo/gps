# Liebherr 290 HC (Turmdrehkran, „Hammerhead“; 1983 m. lankstinukas Nr. 120 P-2297-FEM-3.83, vartotojo PDF 2026-12-16):
# procedūrinis modelis, CRN2 – ta pati rūšių sistema kaip ctt181_gen.py (0 stiebas, 6 nesisukanti viršaus dalis, 1 sukasi / tempiama,
# 2 kablys, 3 lynas, 4 uodegos galas (atsvarai, gervė), 5 karutis, 8/9 kėlimo būgnas).
# Matmenys pagal lankstinuką: bokšto sekcija 2,3 × 2,3 × 4,14 m; bokšto galva 8,88 × 1,64 × 1,80 m; strėlė 1,63 plotis × 1,87 aukštis (sekcijos 12,02;
# 10,36; 5,36; galas 2,21 m); kontrastrėlė 22,7 m nuo ašies (kontrastrėlės galva 8,06 × 2,42; tarpinė 5,22; ankstinė 8,44 × 1,77 × 0,92);
# kėlimo gervės rėmas 4,12 × 2,40 × 1,66; karutis 1,89 × 1,83 × 1,20; kabina kairėje, žiūrint išilgai strėlės (programa ją atspindi – C.cabR).
# Paleidimas: python3 liebherr290_gen.py crane_290.bin [pkl]
import sys,math,struct,pickle
sys.path.insert(0,__file__.rsplit('/',1)[0] if '/' in __file__ else '.')
import ctt181_gen as G
from ctt181_gen import beam,boxaa,cyl,tube,hexa,grate,railing,chord,nodes,frustum,pack
H0=36.0
SUP=1.9
MW=2.30; MC=MW/2-0.1
RU=2.6              # bokšto galvos grotelių pradžia (virš kabinos stogo)
JZ=3.3              # strėlės apatinės juostos (karučio bėgiai) z
JH=1.87; JW=0.70    # strėlės aukštis ir apatinių juostų ašys ±0,70 (plotis 1,63 su juostomis)
ZT=JZ+JH-0.17       # viršutinė juosta
TZ=2.55             # kontrastrėlės apatinės juostos
TH=0.92             # kontrastrėlės aukštis
DK=TZ+TH            # kontrastrėlės takas (viršutinių juostų lygis)
HY=[-0.45,1.60]     # bokšto galva (nesisukanti dalis nuo strėlės pasukimo): y ribos apačioje
APZ=JZ+8.8          # bokšto galvos viršus
APY=0.55
TAILE=22.7          # uodegos galas nuo ašies
Y0J=1.6             # strėlės šaknis
# strėlės sekcijos (ilgis, aukštis m): šaknis 12,02 (1,96), 12,02 ×2, 10,36, 5,36, galas
JS=[(12.02,1.96),(12.02,1.87),(12.02,1.87),(10.36,1.87),(5.36,1.87)]
TIPL=2.21
JIB0=Y0J+sum(s[0] for s in JS)+TIPL
TR=25.0
ROPE_TOP=JZ-0.45; HOOK_TOP=-6.0; HOOK_BOT=HOOK_TOP-2.01
YEL=(0.97,0.76,0.06); YELD=(0.88,0.66,0.05); STEEL=(0.55,0.57,0.58); DARK=G.DARK; GREY=G.GREY; GALV=G.GALV; GLASS=G.GLASS
CONC=(0.62,0.62,0.60); CONC2=(0.55,0.55,0.53); BLACKM=(0.12,0.12,0.13)
def build(lod):
    fixed=[]; top=[]; rot=[]
    # ---------- stiebas 2,3 × 2,3 (z 0..H0 → 0..Ho−SUP) ----------
    cs=[(-MC,-MC),(MC,-MC),(MC,MC),(-MC,MC)]
    for (x,y) in cs: beam(fixed,(x,y,0),(x,y,H0),0.2 if not lod else 0.26,YEL,0)
    n=int(round(H0/(2.07 if not lod else 4.14)))
    for k in range(n+1):
        z0=H0*k/n
        for i in range(4):
            a=cs[i]; b=cs[(i+1)%4]
            beam(fixed,(a[0],a[1],z0),(b[0],b[1],z0),0.10 if not lod else 0.13,YEL,0)
            if k<n:
                z1=H0*(k+1)/n; s,e=(a,b) if (k+i)%2==0 else (b,a)
                beam(fixed,(s[0],s[1],z0),(e[0],e[1],z1),0.09 if not lod else 0.13,YEL,0)
    for (x,y) in cs: boxaa(fixed,(x-0.3,y-0.3,0),(x+0.3,y+0.3,0.2),GREY,0)
    # ---------- nesisukanti viršaus dalis: bokšto viršaus kūginė atrama (nuotrauka) ir aikštelė su turėklais ----------
    zr=-SUP
    def rcone(z0,r0,z1,r1,n,col):                                                                # apvali nupjauta atrama (tas pats n kaip guolio)
        for i in range(n):
            a0=2*math.pi*i/n; a1=2*math.pi*(i+1)/n
            P0=(r0*math.cos(a0),r0*math.sin(a0),z0); P1=(r0*math.cos(a1),r0*math.sin(a1),z0)
            Q0=(r1*math.cos(a0),r1*math.sin(a0),z1); Q1=(r1*math.cos(a1),r1*math.sin(a1),z1)
            top.append((col,6,[P0,P1,Q1])); top.append((col,6,[P0,Q1,Q0]))
    rcone(zr,1.45,zr+0.8,1.55,28,YEL)                                                           # išsiplečianti atrama, apvali kaip žiedas
    zf=zr-1.25
    grate(top,-MW/2-0.9,MW/2+0.9,-MW/2-0.9,MW/2+0.9,zf,6,lod)
    railing(top,[(-MW/2-0.9,-MW/2-0.9),(MW/2+0.9,-MW/2-0.9),(MW/2+0.9,MW/2+0.9),(-MW/2-0.9,MW/2+0.9),(-MW/2-0.9,-MW/2-0.9)],zf,GALV,6,lod)
    # ---------- sukamoji dalis (vartotojo nuotrauka): guolis, plokščias žiedas, atraminis rėmas su trikampėmis kniedėmis, kabina, jungčių sija ----------
    tube(rot,1.55,1.30,zr+0.8,zr+0.95,BLACKM,1,28)                                              # sukimosi guolis (juodas)
    tube(rot,1.55,1.30,zr+0.95,-0.45,YEL,1,28)                                                   # plokščias žiedas (aštuonkampis)
    cyl(rot,(0,0,-0.5),(0,0,-0.45),1.5,16,YELD,1)
    def tri(P,Q,R,c): rot.append((c,1,[P,Q,R]))
    for (xl,yl) in ((-0.5,-0.85),(0.5,-0.85),(-0.5,0.85),(0.5,0.85)): boxaa(rot,(xl-0.15,yl-0.15,-0.45),(xl+0.15,yl+0.15,0.6),YEL,1)   # kampiniai stulpai
    for sx in (-1,1):                                                                            # trikampės kniedės šonuose (V)
        x=sx*0.65
        tri((x,-0.7,-0.45),(x,-0.7,0.6),(x,0.0,-0.45),YEL); tri((x,0.7,-0.45),(x,0.7,0.6),(x,0.0,-0.45),YEL)
    for sy in (-1.0,1.0):
        tri((-0.5,sy,-0.45),(-0.5,sy,0.6),(0.0,sy,-0.45),YEL); tri((0.5,sy,-0.45),(0.5,sy,0.6),(0.0,sy,-0.45),YEL)
    for yy in (-0.45,0.45):                                                                       # du vertikalūs posūkio variklių reduktoriai
        cyl(rot,(0.35,yy,-0.45),(0.35,yy,0.3),0.2,12 if not lod else 6,YELD,1); cyl(rot,(0.35,yy,0.3),(0.35,yy,0.5),0.13,10,YEL,1)
    boxaa(rot,(-0.7,-1.05,0.45),(0.7,1.05,0.6),YELD,1)                                           # kabinos grindų rėmas
    # ---------- kabina (2,0 × 1,3 m, aukštis 1,9): balta dėžė su dideliu apvaliu šoniniu langu, priekyje du stiklai; ant atraminio rėmo ----------
    X0=-0.65; X1=0.65; Y0=-1.0; Y1=1.0; Z0=0.6; Z1=2.5
    def qd(P,c): rot.append((c,1,[P[0],P[1],P[2]])); rot.append((c,1,[P[0],P[2],P[3]]))
    def panelx(x,y0,y1,z0,z1,w,c=G.CABW):                       # siena x=const (y,z): w=(y0,y1,z0,z1) – langas
        wy0,wy1,wz0,wz1=w
        qd([(x,y0,z0),(x,y1,z0),(x,y1,wz0),(x,y0,wz0)],c); qd([(x,y0,wz1),(x,y1,wz1),(x,y1,z1),(x,y0,z1)],c)
        qd([(x,y0,wz0),(x,wy0,wz0),(x,wy0,wz1),(x,y0,wz1)],c); qd([(x,wy1,wz0),(x,y1,wz0),(x,y1,wz1),(x,wy1,wz1)],c)
        qd([(x,wy0,wz0),(x,wy1,wz0),(x,wy1,wz1),(x,wy0,wz1)],GLASS)
    def panely(y,x0,x1,z0,z1,w,c=G.CABW):
        wx0,wx1,wz0,wz1=w
        qd([(x0,y,z0),(x1,y,z0),(x1,y,wz0),(x0,y,wz0)],c); qd([(x0,y,wz1),(x1,y,wz1),(x1,y,z1),(x0,y,z1)],c)
        qd([(x0,y,wz0),(wx0,y,wz0),(wx0,y,wz1),(x0,y,wz1)],c); qd([(wx1,y,wz0),(x1,y,wz0),(x1,y,wz1),(wx1,y,wz1)],c)
        qd([(wx0,y,wz0),(wx1,y,wz0),(wx1,y,wz1),(wx0,y,wz1)],GLASS)
    for x in (X0,X1): panelx(x,Y0,Y1,Z0,Z1,(-0.3,0.95,1.2,2.2))                                    # šoniniai langai
    panely(Y1,X0,X1,Z0,Z1,(-0.55,0.55,1.15,2.3))                                                  # priekinis stiklas
    qd([(X0,Y1+0.0,Z0),(X1,Y1,Z0),(X1,Y1,1.05),(X0,Y1,1.05)],GLASS) if False else None
    panely(Y0,X0,X1,Z0,Z1,(0.0,0.6,0.7,2.0))                                                    # galinė siena (durys / langas)
    boxaa(rot,(X0-0.04,Y0-0.04,Z1),(X1+0.04,Y1+0.04,Z1+0.1),G.CABW,1)                            # stogas
    boxaa(rot,(X1,Y0+0.2,1.7),(X1+0.02,Y0+0.45,1.95),(0.1,0.1,0.1),1)                           # juodas Liebherr ženklas
    def chair(xc,yc,fz):
        C1=(0.10,0.10,0.12); C2=(0.20,0.20,0.22)
        cyl(rot,(xc,yc,fz),(xc,yc,fz+0.06),0.26,12,C1,1); cyl(rot,(xc,yc,fz+0.06),(xc,yc,fz+0.46),0.045,8,C2,1)
        boxaa(rot,(xc-0.22,yc-0.22,fz+0.46),(xc+0.22,yc+0.24,fz+0.54),C1,1)
        boxaa(rot,(xc-0.21,yc-0.31,fz+0.54),(xc+0.21,yc-0.21,fz+1.12),C1,1)
        boxaa(rot,(xc-0.14,yc-0.31,fz+1.12),(xc+0.14,yc-0.23,fz+1.38),C1,1)
        for sx in (-1,1):
            xa=xc+sx*0.26; boxaa(rot,(xa-0.04,yc-0.18,fz+0.62),(xa+0.04,yc+0.26,fz+0.67),C2,1)
            xp=xc+sx*0.38; boxaa(rot,(xp-0.08,yc-0.02,fz+0.30),(xp+0.08,yc+0.45,fz+0.74),G.MESHD,1)
            if not lod: cyl(rot,(xp,yc+0.12,fz+0.74),(xp,yc+0.12,fz+0.93),0.016,6,C1,1); cyl(rot,(xp,yc+0.12,fz+0.93),(xp,yc+0.12,fz+0.98),0.032,8,(0.85,0.15,0.1),1)
    chair((X0+X1)/2,Y0+0.8,Z0)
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
    operator((X0+X1)/2,Y0+0.8,Z0)
    # ---------- jungčių sija virš kabinos: skersinė sija su dviem šarnyrų ritinėliais galuose (strėlės / kontrastrėlės šarnyrai) ----------
    for sx in (-1,1):
        beam(rot,(sx*0.6,-0.8,Z1+0.1),(sx*0.55,0.5,RU+0.3),0.16,YEL,1); beam(rot,(sx*0.6,0.8,Z1+0.1),(sx*0.55,0.8,RU+0.3),0.16,YEL,1)
        cyl(rot,(sx*0.95,0.8,RU+0.25),(sx*0.95,1.7,RU+0.25),0.2,10 if not lod else 6,YELD,1)
    beam(rot,(-1.0,0.8,RU+0.25),(1.0,0.8,RU+0.25),0.2,YEL,1)
    # ---------- bokšto galva (Turmspitze): grotelinė, siaurėjanti į viršų ----------
    HB=RU
    bz=[RU+(APZ-RU)*k/(5 if not lod else 3) for k in range((6 if not lod else 4))]
    def head(z):
        t=(z-RU)/(APZ-RU); hx=0.82-0.50*t; y0=HY[0]+(APY-0.30-HY[0])*t; y1=HY[1]+(APY+0.30-HY[1])*t
        return [(-hx,y0),(hx,y0),(hx,y1),(-hx,y1)]
    for i in range(4): beam(rot,(head(HB)[i][0],head(HB)[i][1],HB),(head(APZ)[i][0],head(APZ)[i][1],APZ),0.16,YEL,1)
    for k in range(len(bz)):
        P=head(bz[k])
        for i in range(4): beam(rot,(P[i][0],P[i][1],bz[k]),(P[(i+1)%4][0],P[(i+1)%4][1],bz[k]),0.10,YEL,1)
        if k+1<len(bz):
            Q=head(bz[k+1])
            for i in range(4):
                a=P[i]; b=P[(i+1)%4]; c=Q[i]; d=Q[(i+1)%4]
                if (k+i)%2==0: beam(rot,(a[0],a[1],bz[k]),(d[0],d[1],bz[k+1]),0.09,YEL,1)
                else: beam(rot,(b[0],b[1],bz[k]),(c[0],c[1],bz[k+1]),0.09,YEL,1)
    boxaa(rot,(-0.45,APY-0.55,APZ),(0.45,APY+0.55,APZ+0.35),YEL,1)                             # galvos viršus
    cyl(rot,(-0.35,APY,APZ+0.2),(0.35,APY,APZ+0.2),0.3,12 if not lod else 6,DARK,1)             # skridinys
    if not lod:
        for k in range(1,12): zz=RU+0.5*k; beam(rot,(-0.3,HY[0]-0.05,zz),(0.3,HY[0]-0.05,zz),0.04,GALV,1)
    # ---------- strėlė: trikampė santvara, sekcijos pagal lankstinuką ----------
    y=Y0J; prevH=None; k=0
    for (ln,hh) in JS:
        nn=max(2,int(round(ln/3.0))) if not lod else max(1,int(round(ln/6.0)))
        h0=(prevH if prevH is not None else hh)-0.17; h1=hh-0.17
        for i in range(nn):
            ya=y+ln*i/nn; yb=y+ln*(i+1)/nn
            za=JZ+(h0 if i==0 else h1); zb=JZ+h1
            L0=(-JW,ya,JZ); R0=(JW,ya,JZ); T0=(0,ya,za); L1=(-JW,yb,JZ); R1=(JW,yb,JZ); T1=(0,yb,zb)
            beam(rot,L0,L1,0.14,YEL,1); beam(rot,R0,R1,0.14,YEL,1); beam(rot,T0,T1,0.14,YEL,1)
            tj=0.12 if i==0 else 0.07
            beam(rot,L0,R0,tj+0.01,YEL,1); beam(rot,L0,T0,tj,YEL,1); beam(rot,R0,T0,tj,YEL,1)
            beam(rot,T0,L1,0.065,YEL,1); beam(rot,T0,R1,0.065,YEL,1)
            if not lod: beam(rot,L0 if k%2==0 else R0,R1 if k%2==0 else L1,0.05,YEL,1)
            k+=1
        y+=ln; prevH=hh
    ye=y+TIPL; zl=JZ+1.14-0.17                                                             # galas: viršutinė juosta nusileidžia
    for sx in (-1,1): beam(rot,(sx*JW,y,JZ),(sx*JW,ye,JZ),0.17,YEL,30); beam(rot,(sx*JW,y,JZ),(0,y,JZ+JH-0.17),0.12,YEL,30)
    beam(rot,(0,y,JZ+JH-0.17),(0,ye,zl),0.15,YEL,30); beam(rot,(-JW,y,JZ),(JW,y,JZ),0.13,YEL,30)
    for sx in (-1,1): beam(rot,(sx*JW,ye,JZ),(0,ye,zl),0.14,YEL,30)
    beam(rot,(-JW,ye,JZ),(JW,ye,JZ),0.14,YEL,30)
    cyl(rot,(-0.1,ye+0.1,JZ-0.3),(0.1,ye+0.1,JZ-0.3),0.22,10 if not lod else 6,DARK,30)       # lyno skridinys gale
    # strėlės galo uždarymas (vartotojo nuotraukos): UŽ paskutinio strėlės trikampio – aikštelė (rifliuota plokštė) su raudonu rėmu ir
    # U formos turėklu (du stovai išoriniuose kampuose, viršutinis ir vidurinis skersiniai, šonai iki strėlės galo), grandinėlė dešinėje;
    # apatinė sija-buferis ir atramos ratams ant apatinių juostų – karutis neišvažiuoja
    GR=(0.70,0.22,0.15); PL=(0.45,0.44,0.42); zg=JZ+0.92; yo=ye+0.6; W=JW+0.08; zm=(JZ+zg)/2+0.05
    boxaa(rot,(-W,ye,JZ+0.06),(W,yo,JZ+0.1),PL,30)                                   # rifliuota plokštė
    beam(rot,(-W,ye,JZ),(W,ye,JZ),0.12,GR,30); beam(rot,(-W,yo,JZ),(W,yo,JZ),0.12,GR,30)   # rėmas
    for sx in (-1,1):
        beam(rot,(sx*W,ye,JZ),(sx*W,yo,JZ),0.12,GR,30)
        boxaa(rot,(sx*JW-0.07,ye-0.2,JZ+0.1),(sx*JW+0.07,ye-0.04,JZ+0.34),GR,30)        # atramos ratams
        beam(rot,(sx*W,yo,JZ),(sx*W,yo,zg),0.07,GR,30)                                  # stovai išoriniuose kampuose
    for z,t in ((zg,0.06),(zm,0.05)):
        beam(rot,(-W,yo,z),(W,yo,z),t,GR,30)                                            # skersai
        beam(rot,(-W,yo,z),(-W,ye,z),t,GR,30)                                           # kairys šonas iki strėlės galo
        beam(rot,(W,yo,z),(W,ye+0.25*(0.6),z),t,GR,30)                                   # dešinys – trumpesnis (anga)
    beam(rot,(W,ye+0.25*(0.6),zg),(W,ye+0.15*(0.6),JZ+0.12),0.025,DARK,30)              # grandinėlė
    # strėlės ankštinis kabliukas ir pakabos (pendant) – iš bokšto galvos viršaus
    yp=0.62*JIB0
    for sx in (-1,1):
        beam(rot,(sx*0.28,APY,APZ+0.1),(sx*0.28,yp,ZT),0.07,STEEL,1)                        # strėlės pakaba (dvi šakos)
        beam(rot,(sx*0.28,APY,APZ+0.1),(sx*0.28,0.3*JIB0,ZT),0.06,STEEL,1)                   # trumpesnė pakaba
        beam(rot,(sx*0.8,APY-0.1,APZ+0.1),(sx*0.85,-8.5,DK+TH+0.05),0.07,STEEL,1)           # kontrastrėlės pakabos
        beam(rot,(sx*0.8,APY-0.1,APZ+0.1),(sx*1.0,-16.0,DK+TH+0.05),0.07,STEEL,1)
    # ---------- kontrastrėlė (nuo bokšto galvos iki −22,7 m) ----------
    def hw(yy): return 0.88 if yy>-14.64 else 1.21
    ys=nodes(-0.9,-TAILE,2.2 if not lod else 4.4)
    for sx in (-1,1):
        for a_,b_ in zip(ys,ys[1:]):
            W=hw((a_+b_)/2)
            beam(rot,(sx*W,a_,TZ),(sx*W,b_,TZ),0.14,YEL,1); beam(rot,(sx*W,a_,TZ+TH),(sx*W,b_,TZ+TH),0.14,YEL,1)
    for k_,yy in enumerate(ys):
        W=hw(yy)
        beam(rot,(-W,yy,TZ),(W,yy,TZ),0.09,YEL,1); beam(rot,(-W,yy,TZ+TH),(W,yy,TZ+TH),0.09,YEL,1)
        for sx in (-1,1): beam(rot,(sx*W,yy,TZ),(sx*W,yy,TZ+TH),0.08,YEL,1)
        if k_+1<len(ys):
            for sx in (-1,1):
                W2=hw((yy+ys[k_+1])/2)
                if k_%2==0: beam(rot,(sx*W2,yy,TZ),(sx*W2,ys[k_+1],TZ+TH),0.07,YEL,1)
                else: beam(rot,(sx*W2,yy,TZ+TH),(sx*W2,ys[k_+1],TZ),0.07,YEL,1)
    grate(rot,-0.78,0.78,-TAILE+0.6,-0.9,DK,1,lod)                                          # takas per kontrastrėlės vidurį
    for sx in (-1,1): railing(rot,[(sx*0.95,-0.9),(sx*0.95,-14.6),(sx*1.28,-15.0),(sx*1.28,-TAILE+0.6)],DK+0.04,GALV,1,lod,step=1.4,t=0.045)
    # ---------- uodegos galas (rūšis 4): kėlimo gervė 4,12 × 2,40 × 1,66, atsvarų plokštės ----------
    DRY=-15.8; DRZ=DK+1.0; DR=0.55
    boxaa(rot,(-1.2,DRY-2.06,DK+0.04),(1.2,DRY+2.06,DK+0.3),YELD,4)                           # rėmas
    for x in (-0.95,0.95): boxaa(rot,(x-0.06,DRY-0.7,DK+0.3),(x+0.06,DRY+0.7,DRZ-0.1),YELD,4)   # būgno stovai
    cyl(rot,(-0.9,DRY,DRZ),(0.9,DRY,DRZ),DR+0.08,14 if not lod else 8,GREY,4)
    nv=14 if not lod else 1
    for k in range(nv):
        xa=-0.85+1.7*k/nv; xb=-0.85+1.7*(k+1)/nv
        cyl(rot,(xa,DRY,DRZ),(xb,DRY,DRZ),DR,14 if not lod else 8,G.ROPE1 if k%2==0 else G.ROPE2,9)
    boxaa(rot,(-1.15,DRY-0.5,DRZ-0.35),(-0.95,DRY+0.5,DRZ+0.35),GREY,4)                      # reduktorius
    cyl(rot,(-1.9,DRY,DRZ),(-1.15,DRY,DRZ),0.35,12 if not lod else 6,G.MOTOR,4)                # variklis
    boxaa(rot,(0.7,DRY+1.0,DK+0.3),(1.15,DRY+1.9,DK+1.6),G.CABW,4)                            # elektros spinta
    # atsvarai kaip CTT-331: aukštos siauros betono plokštės (1,22 m pločio, 0,32 m storio) kaba nuo tako žemyn tarp šoninių sijų,
    # viršuje kėlimo išpjova ir šoniniai kaiščiai
    ya=-TAILE+0.45; zb=DK+1.1; XW=0.61; NW=0.13; ND=0.3; TT=0.32
    y=ya
    for k in range(8):
        hh=4.0 if k%3 else 3.2; c=CONC2 if k%2 else CONC
        y0=y+0.01; y1=y+TT-0.01; za=zb-hh
        boxaa(rot,(-XW,y0,za),(XW,y1,zb-ND),c,4)
        for sx in (-1,1): boxaa(rot,(min(sx*NW,sx*XW),y0,zb-ND),(max(sx*NW,sx*XW),y1,zb),c,4)
        if not lod:
            for (sx,zz) in ((-1,za+hh*0.62),(1,za+hh*0.3)): cyl(rot,(sx*XW,(y0+y1)/2,zz),(sx*(XW+0.08),(y0+y1)/2,zz),0.035,6,DARK,4)
        y+=TT
    for sx in (-1,1): beam(rot,(sx*1.25,-TAILE+0.05,DK),(sx*1.25,-TAILE+0.05,DK+2.1),0.08,YELD,4)    # galinis rėmas
    # ---------- kėlimo lynai: iš būgno į bokšto galvos skridinį ir strėle iki karučio ----------
    R0=(0.0,DRY,DRZ+DR+0.01); S1=(0.0,APY,APZ+0.5)
    beam(rot,R0,S1,0.035,DARK,8)
    beam(rot,S1,(0.0,Y0J+0.3,ZT+0.12),0.035,DARK,1)
    beam(rot,(0.0,Y0J+0.3,ZT+0.12),(0.0,TR,ZT+0.12),0.035,DARK,7)
    # ---------- karutis 1,89 × 1,83 × 1,20, lynai, kablys ----------
    for sx in (-1,1):
        wz=JZ+0.1+0.15
        for y in (-0.7,0.7):
            cyl(rot,(sx*(JW+0.0),TR+y,wz),(sx*(JW+0.1),TR+y,wz),0.16,12 if not lod else 6,YELD,5)
            boxaa(rot,(min(sx*0.78,sx*0.83),TR+y-0.12,JZ-0.5),(max(sx*0.78,sx*0.83),TR+y+0.12,wz+0.06),YEL,5)
        boxaa(rot,(sx*0.86-0.06,TR-0.92,JZ-0.58),(sx*0.86+0.06,TR+0.92,JZ-0.46),YEL,5)
        for y in (-0.8,0.8): boxaa(rot,(sx*0.86-0.045,TR+y-0.045,JZ-1.0),(sx*0.86+0.045,TR+y+0.045,JZ-0.46),YEL,5)
    for y in (-0.8,0.0,0.8): boxaa(rot,(-0.86,TR+y-0.05,JZ-0.58),(0.86,TR+y+0.05,JZ-0.46),YEL,5)
    boxaa(rot,(-0.32,TR-0.3,JZ-0.8),(0.32,TR+0.3,JZ-0.45),YEL,5)
    for x in (-0.16,0.16): cyl(rot,(x-0.03,TR,JZ-0.62),(x+0.03,TR,JZ-0.62),0.18,8,DARK,5)
    ht=HOOK_TOP
    def Y(v): return TR+v
    for y in (-0.3,-0.1,0.1,0.3): beam(rot,(0,Y(y),ROPE_TOP),(0,Y(y),ht),0.035,DARK,3)
    boxaa(rot,(-0.2,Y(-0.3),ht-0.54),(0.2,Y(0.3),ht),YEL,2)
    cyl(rot,(-0.23,TR,ht-0.27),(0.23,TR,ht-0.27),0.19,10 if not lod else 6,DARK,2)
    boxaa(rot,(-0.06,Y(-0.06),ht-0.62),(0.06,Y(0.06),ht-0.52),DARK,2)
    zl2=ht-0.6; zc=ht-1.08; zb=ht-1.26
    boxaa(rot,(-0.3,Y(-0.595),zc),(0.3,Y(0.595),zl2),YEL,2)
    hexa(rot,[(xx,Y((-0.595 if iy==0 else 0.595)*(1.0 if iz==1 else 0.68)),(zb,zc)[iz]) for xx in (-0.3,0.3) for iy in (0,1) for iz in (0,1)],YEL,2)
    for v in (-0.27,0.27): cyl(rot,(-0.33,Y(v),zl2-0.27),(0.33,Y(v),zl2-0.27),0.2,10 if not lod else 6,DARK,2)
    boxaa(rot,(-0.04,Y(-0.04),HOOK_BOT+0.35),(0.04,Y(0.04),zb),DARK,2)
    hk=[(0,0.36),(0.09,0.3),(0.13,0.17),(0.08,0.04),(-0.04,0.0),(-0.12,0.06),(-0.14,0.16)]
    for k in range(len(hk)-1): beam(rot,(0,Y(hk[k][0]),HOOK_BOT+hk[k][1]),(0,Y(hk[k+1][0]),HOOK_BOT+hk[k+1][1]),0.07,G.RUST,2)
    return fixed,top,rot
if __name__=='__main__':
    a,na=pack(*build(False)); b,nb=pack(*build(True))
    open(sys.argv[1],'wb').write(b'CRN2'+a+b); print('trikampių',na,nb)
    if len(sys.argv)>2:
        fx,tp,rt=build(False); Ho=H0+SUP
        pk=[('f',c+(1.0,),[tuple(p) for p in t]) for (c,k,t) in fx]
        pk+=[('t',c+(1.0,),[(p[0],p[1],p[2]+Ho) for p in t]) for (c,k,t) in tp]
        pk+=[('r',c+(1.0,),[(p[0],p[1],p[2]+Ho) for p in t]) for (c,k,t) in rt]
        pickle.dump(pk,open(sys.argv[2],'wb'))
    print('jib0',JIB0,'cab0',RU,'jibZ',JZ+JH/2,'tailZ',TZ+TH/2,'apexH',APZ,'ropeTop',ROPE_TOP,'drumY',DRY if False else -15.8,'drumZ',DK+1.0)
