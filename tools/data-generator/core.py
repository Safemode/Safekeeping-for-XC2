import csv,functools
import collections
from effects import *
OUT='out'; os.makedirs(OUT,exist_ok=True)
WARN=[]
# The two elements each Idea, and so each booster, helps.
IDEAS={'Bravery':('Fire','Water'),'Truth':('Wind','Ice'),'Compassion':('Electric','Earth'),'Justice':('Light','Dark')}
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
# The chapter the story first reaches each region in, as REGIONS in WhatsNext.kt has it, and the one each party member who joins after Chapter 2 is there from.
REGION_CHAPTER={'Argentum Trade Guild':1,'Gormott Province':2,'Kingdom of Uraya':3,'Empire of Mor Ardain':4,'Leftherian Archipelago':5,'Indoline Praetorium':5,'Temperantia':5,'Kingdom of Tantal':6,'Spirit Crucible Elpys':7,'Cliffs of Morytha':7,'Land of Morytha':8,'World Tree':8,'First Low Orbit Station':10}
JOINS={'Mythra':4,'Roc':4,'Poppi QT':4,'Mòrag':4,'Brighid':4,'Zeke':5,'Pandoria':5,'Aegaeon':7,'Poppi QTπ':8}
CAST={'Rex','Nia','Tora','Pyra','Dromarch','Poppi α'}|set(JOINS)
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
# ----- shared by the item lists of the base game and of Torna
RO={'Common':0,'Rare':1,'Legendary':2}
RN={'I':1,'II':2,'III':3,'IV':4,'V':5,'VI':6}
OPP={'Fire':'Water','Water':'Fire','Wind':'Ice','Ice':'Wind','Electric':'Earth','Earth':'Electric','Light':'Dark','Dark':'Light'}
FAMS=['HP and stats','Damage','Driver Combos','Chain Attacks and Party Gauge','Healing','Resistances and defense','Aggro','Other']
def fam(e): 
    e=e or ''; 
    for k,rx in (('HP and stats',r'^\+\d+%? (max HP|Strength|Ether|Dexterity|Agility|Luck|critical rate|physical defense|ether defense|block rate|physical and ether)$'),('Healing',r'[Hh]eal|HP Potion|revive|Restor'),('Chain Attacks and Party Gauge',r'Chain Attack|Party Gauge'),('Driver Combos',r'Break|Topple|toppled|Launch|launched|Smash|Blowdown|Knockback'),('Resistances and defense',r'resist|damage taken|deflect|Blocking|barrier|terrain|-\d+% damage'),('Aggro',r'aggro|Aggro'),('Damage',r'damage|attack|Specials|critical|hit|Arts'),):
        if re.search(rx,e): return k
    return 'Other'
PB=['{}% of max HP as a damage barrier','+{}% HP recovery','-{}% physical damage taken','-{}% ether damage taken','Arts recharge by {} per second','+{}% Party Gauge gain','+{} base Affinity','+{}% Affinity gain','-{}% Affinity loss','Specials recharge by {} per second','+{}% Blade Arts effect','+{}% Special damage']
KEYS=[('dmg barrier',0),('HP recovery',1),('physical dmg',2),('ether dmg',3),('Recharges Arts',4),('Party Gauge',5),('base Affinity',6),('Affinity gain',7),('Affinity loss',8),('Specials recharge',9),('Blade Arts',10),('dmg dealt by Specials',11)]
def pouch(r):
    s=get(r,'Type'); o=[]
    if not s: return o
    for i in(1,2,3):
        t=clean(s.get(f'PBuff{i}','')); 
        if not ok(t): continue
        for k,ix in KEYS:
            if k in t: o.append(PB[ix].format(s[f'PBuffParam{i}'])); break
        else: warn('pouch buff',t)
    return o
