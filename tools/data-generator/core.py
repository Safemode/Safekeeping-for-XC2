import csv,functools
import collections
from effects import *
OUT='out'; os.makedirs(OUT,exist_ok=True)
WARN=[]
def warn(*a): WARN.append(' '.join(map(str,a)))
def sheet(n): return list(csv.reader(open(f'sheets/{n}.csv',encoding='utf-8')))
def norm(s): 
    s=(s or '').lower().replace('ò','o').replace('ó','o').replace('é','e').replace('’',"'"); return re.sub(r'[^a-z0-9π]','',s)
def dash(s): return (s or '').replace('–','-').replace('—','-').replace('\xa0',' ').replace('…','...').replace('　',' ').strip()
def item(id,t,**k):
    d={'id':id,'title':dash(clean(t))}
    for a,v in k.items():
        if v in (None,'',[],{},False): continue
        if isinstance(v,str): v=dash(v)
        if a=='facts': v=[[dash(x),dash(str(y))] for x,y in v if y not in(None,'')]
        if a=='steps': v=[dash(x) for x in v]
        if v: d[a]=v
    return d
def write(name,data,check=True):
    if check:
        ids=[x['id'] for x in data]; dup={i for i in ids if ids.count(i)>1} if len(ids)<3000 else set()
        if dup: warn(name,'dup ids',list(dup)[:8])
    s=json.dumps(data,ensure_ascii=False,separators=(',',':'))
    for m in set(jp.findall(s)): warn(name,'JP char',m); break
    for ch in '–—': 
        if ch in s: warn(name,'dash')
    if '[ML' in s: warn(name,'markup')
    open(f'{OUT}/{name}.json','w',encoding='utf-8').write(s); print(f'{name}: {len(data)} entries, {len(s)//1024} KB')
def scen(cid,seen=None):
    """minimum story chapter demanded by a condition list (AND)"""
    c=I('FLD_ConditionList').get(cid); best=0
    if not c: return 0
    vals=[]
    for i in range(1,9):
        ty=c.get(f'ConditionType{i}')
        if not ty: continue
        r=get(c,f'Condition{i}')
        if r is None: continue
        if ty=='Scenario':
            v=int(r.get('ScenarioMin') or 0); vals.append(v//1000 if v<10048 else 11)
        elif ty=='Quest':
            pass
        else: pass
    if not vals: return 0
    return max(vals) if c.get('Premise')!='OR' else min(vals)
CH={**{i:f'Chapter {i}' for i in range(1,11)},11:'After the story'}
MAPNAMES=[ZONE['ma'+m] for m in MAPS]
@functools.lru_cache(None)
def landmarks():
    out={}
    for m in MAPS+['04a']:
        try: rows=T(f'common_gmk/ma{m}_FLD_LandmarkPop')
        except Exception: continue
        for r in rows:
            n_=clean(r['MSGID']); 
            if ok(n_): out.setdefault(norm(n_),(n_,ZONE['ma'+m],r))
    return out
@functools.lru_cache(None)
def npcpop():
    o=[]
    for m in MAPS+['04a']:
        for r in T(f'common_gmk/ma{m}_FLD_NpcPop'): o.append((m,r))
    return o
