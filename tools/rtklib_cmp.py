#!/usr/bin/env python3
"""Vault sprendinių palyginimas su RTKLIB (spp.pos, sp3.pos, rtk.pos ir Vault CSV tame pačiame kataloge). Žr. rtklib.md."""
import csv,math,statistics as st,sys
def tow_from_unix(ms): return round(((ms/1000.0)-315964800+18)%604800)
def load_pos(f):
    d={}
    for l in open(f):
        if l.startswith('%'): continue
        p=l.split(); d[round(float(p[1]))]=(float(p[2]),float(p[3]),float(p[4]),int(p[5]))
    return d
def load_csv(f,la,lo,h,extra=None):
    d={}
    for r in csv.DictReader(open(f)):
        try: d[tow_from_unix(int(r['laikas_ms']))]=(float(r[la]),float(r[lo]),float(r[h]),r.get(extra) if extra else None)
        except: pass
    return d
S={'RTKLIB SPP (brdc)':load_pos('spp.pos'),'RTKLIB SPP (SP3)':load_pos('sp3.pos'),
   'RTKLIB RTK':load_pos('rtk.pos'),
   'Vault':load_csv('gnss_vault.csv','platuma','ilguma','aukstis_m'),
   'Vault išlygintas':load_csv('gnss_vault.csv','islyg_platuma','islyg_ilguma','islyg_aukstis_m'),
   'Vault RTK':load_csv('gnss_rtk_live.csv','platuma','ilguma','aukstis_m','fix'),
   'Lustas':load_csv('gnss_fix.csv','platuma','ilguma','aukstis_elips_m')}
t0=min(S['RTKLIB SPP (brdc)']); t1=max(S['RTKLIB SPP (brdc)'])
for k in S: S[k]={t:v for t,v in S[k].items() if t0<=t<=t1}
ref=S['RTKLIB SPP (SP3)']
la0=st.median(v[0] for v in ref.values()); lo0=st.median(v[1] for v in ref.values()); h0=st.median(v[2] for v in ref.values())
def enu(v): return ((v[1]-lo0)*math.radians(1)*6378137*math.cos(math.radians(la0)),(v[0]-la0)*math.radians(1)*6378137,v[2]-h0)
print('Laikotarpis GPST TOW %d–%d (%.1f min); atskaita – RTKLIB SPP (SP3) mediana'%(t0,t1,(t1-t0)/60))
print('%-20s %5s %8s %8s %8s %9s %9s'%('sprendinys','ep.','R m','Š m','aukš m','sklaida_h','sklaida_v'))
for k,d in S.items():
    if not d: print(k,'nėra'); continue
    e=[enu(v) for v in d.values()]
    E=st.median(x[0] for x in e); N=st.median(x[1] for x in e); U=st.median(x[2] for x in e)
    sh=st.median(math.hypot(x[0]-E,x[1]-N) for x in e); sv=st.median(abs(x[2]-U) for x in e)
    print('%-20s %5d %8.2f %8.2f %8.2f %9.2f %9.2f'%(k,len(d),E,N,U,sh,sv))
# per-epoch Vault vs RTKLIB SP3
c=[t for t in S['Vault'] if t in ref]
dh=[math.hypot(*[a-b for a,b in zip(enu(S['Vault'][t])[:2],enu(ref[t])[:2])]) for t in c]
print('Vault − RTKLIB SP3 kiekvienoje epochoje: n=%d, horizontalus skirtumas mediana %.2f m, 95%% %.2f m'%(len(c),st.median(dh),sorted(dh)[int(.95*len(dh))-1]))
