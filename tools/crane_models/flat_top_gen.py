# Flat Top bokštinis kranas pagal Terex CTT 331-16 HD23 (lankstinukas + vartotojo nuotraukos 2026-12-14): procedūrinis modelis, CRN2.
# Krano aukštis (projekto Ho) – nuo pagrindo (0, kur kranas stovi) iki sukimosi pradžios (atraminio žiedo); viskas virš jo – sukasi.
# Rūšys (paskutinis baitas): 0 – stiebas (z normuojama 0..1 → 0..Ho−SUP), 6 – nesisukanti bokšto viršaus dalis (z metrais nuo
# sukimosi lygio, ≤ 0): atraminio žiedo pagrindas ir montažinės aikštelės; 1 – sukasi; 2 – kablys su kroviniu; 3 – lynas;
# 4 – atsvarai (uodegos gale, pastumiami); 5 – karutis.
# Sukimosi dalies z – nuo sukimosi lygio (Ho). Kabina kairėje, žiūrint išilgai strėlės (programa ją atspindi į dešinę – C.cabR).
# Paleidimas: python3 flat_top_gen.py crane_ft.bin flat.pkl
import struct,sys,math,pickle
H0=36.0          # stiebo vardinis aukštis generatoriuje (kind 0 z normuojama)
SUP=0.9          # nesisukantis atraminio žiedo pagrindas virš stiebo, m (jo viršus = Ho)
MW=2.28          # stiebo sekcija HD23 – išorinis plotis, m
CHT=0.2          # stiebo juostų storis
MC=MW/2-CHT/2    # juostų ašys
JZ=2.95          # strėlės apatinės juostos virš sukimosi lygio (kabinos stogo aukštyje)
JH=1.75          # strėlės aukštis (trikampis pjūvis)
JW=0.9           # pusė strėlės pločio
TW=0.95          # pusė uodegos (atsvarų strėlės) sijų tarpo
JIB=50.0; TAIL=17.0; TR=25.0
CAB0=0.7         # kabinos grindys virš sukimosi lygio
PF=-SUP-0.1      # montažinių aikštelių grindys (m nuo sukimosi lygio) – stiebo viršuje
PO=MW/2+0.85     # aikštelių išorinis kraštas nuo ašies
ROPE_TOP=JZ-0.45; HOOK_TOP=-6.0; HOOK_BOT=HOOK_TOP-1.5
# „Terex raudona“ modelyje – mėlyna: raudona rodo susidūrimus (vartotojas 2026-12-12)
BLUE=(0.16,0.40,0.85); WHITE=(0.93,0.92,0.88); CABW=(0.96,0.95,0.92); MAST=(0.17,0.17,0.18); GREY=(0.62,0.63,0.64)
GALV=(0.72,0.73,0.74); GRATE=(0.50,0.51,0.52); CONC=(0.80,0.79,0.75); GLASS=(0.22,0.30,0.40); TEAL=(0.10,0.55,0.55)
YEL=(0.95,0.75,0.10); DARK=(0.28,0.28,0.30)
def sub(a,b): return (a[0]-b[0],a[1]-b[1],a[2]-b[2])
def cross(a,b): return (a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])
def nrm(a):
    l=math.sqrt(sum(x*x for x in a)) or 1; return tuple(x/l for x in a)
# 8 viršūnės: indeksas = ix*4 + iy*2 + iz
F=[(0,1,3),(0,3,2),(4,6,7),(4,7,5),(0,4,5),(0,5,1),(2,3,7),(2,7,6),(0,2,6),(0,6,4),(1,5,7),(1,7,3)]
def hexa(out,v,col,kind):
    for f in F: out.append((col,kind,[v[i] for i in f]))
def boxaa(out,a,b,col,kind):
    hexa(out,[(x,y,z) for x in (a[0],b[0]) for y in (a[1],b[1]) for z in (a[2],b[2])],col,kind)
def frustum(out,z0,h0,z1,h1,col,kind):
    """Kvadratinė nupjauta piramidė apie ašį: apačia z0 (pusė pločio h0), viršus z1 (h1)."""
    hexa(out,[(sx*(h0 if iz==0 else h1),sy*(h0 if iz==0 else h1),(z0,z1)[iz]) for sx in (-1,1) for sy in (-1,1) for iz in (0,1)],col,kind)
def prism(out,r,z0,z1,n,col,kind,cx=0.0,cy=0.0):
    """Taisyklinga n-kampė prizmė (cilindras) apie (cx, cy)."""
    p=[(cx+r*math.cos(2*math.pi*(i+0.5)/n),cy+r*math.sin(2*math.pi*(i+0.5)/n)) for i in range(n)]
    for i in range(n):
        a=p[i]; b=p[(i+1)%n]
        out.append((col,kind,[(a[0],a[1],z0),(b[0],b[1],z0),(b[0],b[1],z1)])); out.append((col,kind,[(a[0],a[1],z0),(b[0],b[1],z1),(a[0],a[1],z1)]))
        out.append((col,kind,[(cx,cy,z1),(a[0],a[1],z1),(b[0],b[1],z1)])); out.append((col,kind,[(cx,cy,z0),(b[0],b[1],z0),(a[0],a[1],z0)]))
def beam(out,p,q,t,col,kind):
    d=nrm(sub(q,p)); up=(0,0,1) if abs(d[2])<0.9 else (1,0,0)
    u=nrm(cross(d,up)); w=cross(d,u); h=t/2
    v=[]
    for e in (p,q):
        for su in (-h,h):
            for sw in (-h,h): v.append(tuple(e[i]+u[i]*su+w[i]*sw for i in range(3)))
    hexa(out,v,col,kind)
def railing(out,pts,zf,col,kind,lod,step=1.0,t=0.05):
    """Turėklai palei laužtę pts (x, y) ant grindų zf: stovai ~kas step m, viršutinis (1,1 m) ir vidurinis (0,55 m, tik detaliame) skersiniai."""
    for i in range(len(pts)-1):
        a=pts[i]; b=pts[i+1]; L=math.hypot(b[0]-a[0],b[1]-a[1]); n=max(1,int(round(L/(step if not lod else step*2))))
        for k in range(n+1 if i==len(pts)-2 else n):
            x=a[0]+(b[0]-a[0])*k/n; y=a[1]+(b[1]-a[1])*k/n
            beam(out,(x,y,zf),(x,y,zf+1.1),t,col,kind)
        beam(out,(a[0],a[1],zf+1.1),(b[0],b[1],zf+1.1),t,col,kind)
        if not lod: beam(out,(a[0],a[1],zf+0.55),(b[0],b[1],zf+0.55),t*0.8,col,kind)
def build(lod):
    fixed=[]; top=[]; rot=[]
    # ---------- stiebas (nesisuka; z 0..H0 → 0..Ho−SUP) ----------
    corners=[(-MC,-MC),(MC,-MC),(MC,MC),(-MC,MC)]
    for (x,y) in corners: beam(fixed,(x,y,0),(x,y,H0),CHT if not lod else 0.24,MAST,0)
    bay=1.8 if not lod else 3.6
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
    # pagrindo atramos (ant pamato inkarų)
    for (x,y) in corners: boxaa(fixed,(x-0.25,y-0.25,0),(x+0.25,y+0.25,0.15),GREY,0)
    # ---------- nesisukanti viršaus dalis (z nuo sukimosi lygio): atraminio žiedo pagrindas ----------
    boxaa(top,(-MW/2-0.06,-MW/2-0.06,-SUP),(MW/2+0.06,MW/2+0.06,-SUP+0.12),BLUE,6)     # jungė ant stiebo viršaus
    frustum(top,-SUP+0.12,MW/2-0.05,-0.22,0.82,BLUE,6)                                  # piramidinis pagrindas
    prism(top,1.0,-0.22,-0.06,12,BLUE,6)                                               # apatinis žiedo korpusas
    prism(top,1.06,-0.06,0.0,12,DARK,6)                                                # guolio apatinė pusė (sukimosi riba – Ho)
    # montažinės aikštelės aplink stiebo viršų: grindys, atramos, turėklai (nesisuka)
    a=MW/2
    for (x0,y0,x1,y1) in [(-PO,a,PO,PO),(-PO,-PO,PO,-a),(-PO,-a,-a,a),(a,-a,PO,a)]:
        boxaa(top,(x0,y0,PF-0.06),(x1,y1,PF),GRATE,6)
    for (sx,sy) in [(-1,-1),(1,-1),(1,1),(-1,1)]:
        beam(top,(sx*MC,sy*MC,PF-1.0),(sx*(PO-0.1),sy*(PO-0.1),PF-0.07),0.08,GREY,6)
    for (sx,sy) in [(-1,0),(1,0),(0,-1),(0,1)]:
        if not lod: beam(top,(sx*MC,sy*MC,PF-0.9),(sx*(PO-0.1),sy*(PO-0.1),PF-0.07),0.07,GREY,6)
    railing(top,[(-PO,-PO),(PO,-PO),(PO,PO),(-PO,PO),(-PO,-PO)],PF,GALV,6,lod)
    # ---------- sukasi (z nuo sukimosi lygio) ----------
    prism(rot,1.06,0.0,0.06,12,DARK,1)                                                 # guolio viršutinė pusė
    prism(rot,1.0,0.06,0.3,12,BLUE,1)                                                  # sukamasis žiedas
    boxaa(rot,(-1.3,-1.6,0.3),(1.3,1.6,0.75),BLUE,1)                                    # sukimosi platforma
    # bokšto viršūnė (žema „Flat Top“ galva) iki strėlės pado
    for (sx,sy) in [(-1,-1),(1,-1),(1,1),(-1,1)]:
        beam(rot,(sx*1.15,sy*1.35,0.75),(sx*0.9,sy*1.2,JZ-0.2),0.2,BLUE,1)
    for sx in (-1,1):
        beam(rot,(sx*1.15,-1.35,0.75),(sx*0.9,1.2,JZ-0.2),0.1,BLUE,1); beam(rot,(sx*1.15,1.35,0.75),(sx*0.9,-1.2,JZ-0.2),0.1,BLUE,1)
    for sy in (-1,1):
        beam(rot,(-1.15,sy*1.35,0.75),(0.9,sy*1.2,JZ-0.2),0.1,BLUE,1)
    boxaa(rot,(-1.0,-1.5,JZ-0.25),(1.0,1.5,JZ),BLUE,1)                                 # strėlės ir uodegos padas
    zt=JZ+JH
    for (sx,sy) in [(-1,-1),(1,-1),(1,1),(-1,1)]: beam(rot,(sx*0.9,sy*1.2,JZ),(0,sy*1.2,zt),0.12,BLUE,1)
    beam(rot,(0,-1.2,zt),(0,1.2,zt),0.16,BLUE,1)
    boxaa(rot,(1.07,-1.25,1.0),(1.12,-0.25,1.75),WHITE,1)                              # lentelė su ženklu
    # kabina (kairėje, žiūrint išilgai strėlės), ant konsolės šalia sukimosi platformos; priekis – į strėlę
    cz=CAB0
    boxaa(rot,(-3.2,-0.4,cz),(-1.6,1.9,cz+2.2),CABW,1)
    boxaa(rot,(-3.28,-0.48,cz+2.2),(-1.52,1.98,cz+2.3),WHITE,1)                        # stogas
    boxaa(rot,(-3.1,1.9,cz+0.25),(-1.7,1.94,cz+2.1),GLASS,1)                           # priekinis langas
    boxaa(rot,(-3.24,-0.25,cz+1.0),(-3.2,1.8,cz+2.1),GLASS,1)                          # išorinis šoninis
    boxaa(rot,(-1.6,0.4,cz+1.2),(-1.56,1.8,cz+2.1),GLASS,1)                            # vidinis šoninis
    boxaa(rot,(-2.7,-0.44,cz+1.1),(-2.1,-0.4,cz+2.0),GLASS,1)                          # durų langas
    for y in (-0.25,1.75):
        beam(rot,(-1.3,y,cz-0.1),(-3.1,y,cz-0.1),0.18,BLUE,1)                           # konsolė
        beam(rot,(-3.0,y,cz-0.15),(-1.3,y,0.35),0.12,BLUE,1)
    beam(rot,(-3.05,-0.35,cz-0.1),(-3.05,1.85,cz-0.1),0.12,BLUE,1)
    # takas prie kabinos durų su turėklais
    boxaa(rot,(-3.2,-1.55,cz-0.06),(-1.3,-0.4,cz),GRATE,1)
    railing(rot,[(-3.2,-0.45),(-3.2,-1.55),(-1.3,-1.55)],cz,WHITE,1,lod)
    # ---------- strėlė: trikampis pjūvis, apatinės juostos x=±JW (karučio bėgiai), viršutinė x=0 ----------
    def sect_col(y):
        return BLUE if (y<12 or 20<=y<26) else WHITE
    pstep=2.0 if not lod else 4.0
    y=1.2
    while y<JIB-0.01:
        y1=min(JIB,y+pstep); col=sect_col(y)
        beam(rot,(-JW,y,JZ),(-JW,y1,JZ),0.16,col,1); beam(rot,(JW,y,JZ),(JW,y1,JZ),0.16,col,1)
        beam(rot,(0,y,zt),(0,y1,zt),0.14,col,1)
        beam(rot,(-JW,y,JZ),(JW,y,JZ),0.07,col,1)
        beam(rot,(-JW,y,JZ),(0,y1,zt),0.06,col,1); beam(rot,(JW,y,JZ),(0,y1,zt),0.06,col,1)
        if not lod: beam(rot,(-JW,y,JZ),(JW,y1,JZ),0.05,col,1)
        y=y1
    beam(rot,(-JW,JIB,JZ),(JW,JIB,JZ),0.1,WHITE,1); beam(rot,(-JW,JIB,JZ),(0,JIB,zt),0.08,WHITE,1); beam(rot,(JW,JIB,JZ),(0,JIB,zt),0.08,WHITE,1)
    beam(rot,(-JW,1.2,JZ),(0,1.2,zt),0.1,BLUE,1); beam(rot,(JW,1.2,JZ),(0,1.2,zt),0.1,BLUE,1)
    # ---------- uodega (atsvarų strėlė): dvi sijos, santvara viršuje, takai su turėklais abiejose pusėse ----------
    ty=-1.2; tz=JZ; tend=-TAIL+2.4
    beam(rot,(-TW,ty,tz),(-TW,-TAIL,tz),0.25,BLUE,1); beam(rot,(TW,ty,tz),(TW,-TAIL,tz),0.25,BLUE,1)
    def ztop(y): return zt+(y-ty)*((tz+0.75)-zt)/(tend-ty)
    beam(rot,(0,ty,zt),(0,tend,ztop(tend)),0.14,BLUE,1)
    tstep=2.0 if not lod else 4.0
    yy=ty
    while yy>-TAIL+0.01:
        y1=max(-TAIL,yy-tstep)
        beam(rot,(-TW,yy,tz),(TW,yy,tz),0.1,BLUE,1)
        if yy>tend+0.01:
            ye=max(tend,y1)
            beam(rot,(-TW,yy,tz),(0,ye,ztop(ye)),0.07,BLUE,1); beam(rot,(TW,yy,tz),(0,ye,ztop(ye)),0.07,BLUE,1)
        yy=y1
    wo=TW+0.65
    boxaa(rot,(-wo,-TAIL+0.2,tz+0.1),(wo,ty,tz+0.16),GRATE,1)                           # takai
    railing(rot,[(-wo,ty),(-wo,tend)],tz+0.16,WHITE,1,lod,step=2.0,t=0.045)
    railing(rot,[(wo,ty),(wo,tend)],tz+0.16,WHITE,1,lod,step=2.0,t=0.045)
    # kėlimo gervė ir elektros spinta
    boxaa(rot,(-0.8,-6.2,tz+0.16),(0.8,-4.4,tz+1.1),DARK,1)
    boxaa(rot,(-0.7,-8.8,tz+0.16),(0.7,-7.6,tz+1.25),GREY,1)
    boxaa(rot,(-0.9,-TAIL+0.4,tz+1.3),(0.9,-TAIL+0.6,tz+2.3),TEAL,4)                 # lenta virš atsvarų – kartu su jais
    # atsvarai: betono plokštės uodegos gale, kabo žemyn
    boxaa(rot,(-1.1,-TAIL,tz-2.6),(1.1,-TAIL+2.2,tz+0.1),CONC,4)
    if not lod:
        for k in range(1,4): boxaa(rot,(-1.12,-TAIL+0.55*k,tz-2.6),(1.12,-TAIL+0.55*k+0.03,tz+0.1),GREY,4)
    # ---------- karutis, lynai, kablys ----------
    boxaa(rot,(-0.8,TR-0.8,JZ-0.45),(0.8,TR+0.8,JZ-0.05),BLUE,5)
    for x in (-0.25,0.25): beam(rot,(x,TR,ROPE_TOP),(x,TR,HOOK_TOP),0.04,DARK,3)
    boxaa(rot,(-0.35,TR-0.25,HOOK_TOP-0.9),(0.35,TR+0.25,HOOK_TOP),BLUE,2)
    boxaa(rot,(-0.08,TR-0.08,HOOK_BOT),(0.08,TR+0.08,HOOK_TOP-0.9),YEL,2)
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
    print('Model: cab0',CAB0,'jibZ',JZ+JH/2,'tailZ',JZ+0.2,'apexH',JZ+JH,'ropeTop',ROPE_TOP,'hookTop',HOOK_TOP,'loadBot',HOOK_BOT,'mastTop',SUP,'mastW',MW)
