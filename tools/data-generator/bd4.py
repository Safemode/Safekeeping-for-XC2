from core import *
SHORT=[('Argentum Trade Guild','Argentum'),('Gormott Province','Gormott'),('Kingdom of Uraya','Uraya'),('Empire of Mor Ardain','Mor Ardain'),('Kingdom of Tantal','Tantal'),('Leftherian Archipelago','Leftheria'),('Indoline Praetorium','Indol'),('Spirit Crucible Elpys','Elpys'),('First Low Orbit Station','Low Orbit Station')]
def sh(s):
    for a,b in SHORT: s=s.replace(a,b)
    return s
# ----- sources
SRC={}
def add(nm,kind,where):
    d=SRC.setdefault(nm,{}).setdefault(kind,[]); 
    if where not in d: d.append(where)
for s in json.load(open('out/shops.json',encoding='utf-8')):
    if s['location'].startswith('Shop'):
        for x in s['steps']: add(x.split(' - ')[0],'Shop',f"{s['title']} ({sh(s['section'])})" if not s['title'].startswith('Informant') else s['title'].replace(' Trade Guild',''))
MAINZ=set(MAPNAMES)|{'Ancient Ship'}
bestiary={}
for r in T('CHR_EnArrange'):
    nm=clean(r['Name']); z=clean(r['ZoneID'])
    if not ok(nm) or z not in MAINZ or not r.get('BookID@'): continue
    dr=[]
    for k in('DropTableID','DropTableID2','DropTableID3'):
        d=get(r,k) if r.get(k) else None
        if not d: continue
        for j in range(1,9):
            x=clean(d.get(f'ItemID{j}',''))
            if ok(x): 
                add(x,'Drop',f"{nm} (Lv. {r['Lv']}, {sh(z)})"); dr.append(x)
    p=get(r,'ParamID') or {}
    b=bestiary.setdefault(nm,dict(lv=[],z=[],dr=[],atr=set(),rst={},boss=False,named=False,book=r['BookID@'].split('#')[1],fam=None))
    b['lv'].append(int(r['Lv'] or 0)+0); 
    if z not in b['z']: b['z'].append(z)
    for x in dr: 
        if x not in b['dr']: b['dr'].append(x)
    a=r.get('BladeAtr') or 'None'; a2=p.get('Atr') or 'None'
    for q in(a,a2):
        if q!='None' and ok(q): b['atr'].add(q)
    b['named']|=r.get('Named')=='True'; b['boss']|=r.get('mBoss')=='True'
    b['phys']=int(p.get('RstPower') or 0); b['eth']=int(p.get('RstEther') or 0); b['spike']=(p.get('Aura') or '')
for m in MAPS+['04a']:
    for r in T(f'common_gmk/ma{m}_FLD_TboxPop'):
        for j in range(1,9):
            x=clean(r.get(f'itm{j}ID',''))
            if ok(x): add(x,'Chest',sh(ZONE['ma'+m]))
CPOP={}; SPOTS={}
for m in MAPS:
    for r in T(f'common_gmk/ma{m}_FLD_CollectionPopList'):
        got=collections.OrderedDict()   # a point can have an item twice, and then both chances count
        for j in range(1,5):
            x=clean(r.get(f'itm{j}ID',''))
            if ok(x): got[x]=got.get(x,0)+int(r.get(f'itm{j}Per') or 0)
        if not got: continue            # unused rows
        k=(ZONE['ma'+m],clean(r['FSID'])); SPOTS.setdefault((m,*k),[]).append((r,got))
        for x,p in got.items():
            c=CPOP.setdefault(x,{}); c.setdefault(k,[0,0,set()]); c[k][0]+=1; c[k][1]=max(c[k][1],p); c[k][2].add(r['POP_TIME'])
for f in('quests_side','quests_blade','quests_dlc'):
    for q in json.load(open(f'out/{f}.json',encoding='utf-8')):
        for a,b in q.get('facts',[]):
            if a=='Rewards':
                for x in b.split(', '): add(re.sub(r'^\d+x ','',x),'Quest',q['title'])
for q in json.load(open('out/merc_missions.json',encoding='utf-8')):
    for a,b in q.get('facts',[]):
        if a.endswith('rewards'):
            for x in b.split(', '): add(re.sub(r'^\d+x ','',x),'Merc Mission',q['title'])
for s in json.load(open('out/salvage.json',encoding='utf-8')):
    for v in s['variants']:
        for c in v['cylinders']:
            for x,_p in c['treasure']+c['items']: add(x,'Salvage',f"{s['name']} ({sh(s['area'])})")
for r in T('BTL_ChBtlRewardItem'):
    x=clean(r['ItemID']); 
    if ok(x): add(x,'Challenge Battle','rewards')
def src(nm,lim=6,kinds=('Shop','Quest','Merc Mission','Chest','Salvage','Drop','Challenge Battle')):
    d=SRC.get(nm,{}); o=[]
    for k in kinds:
        if k in d: l=d[k]; o.append((k if k!='Drop' else 'Dropped by',', '.join(l[:lim])+(f' and {len(l)-lim} more' if len(l)>lim else '') if k!='Challenge Battle' else 'Possible reward'))
    return o
RO={'Common':0,'Rare':1,'Legendary':2}
# ----- accessories
def fam(e): 
    e=e or ''; 
    for k,rx in (('HP and stats',r'^\+\d+%? (max HP|Strength|Ether|Dexterity|Agility|Luck|critical rate|physical defense|ether defense|block rate|physical and ether)$'),('Healing',r'[Hh]eal|HP Potion|revive|Restor'),('Chain Attacks and Party Gauge',r'Chain Attack|Party Gauge'),('Driver Combos',r'Break|Topple|toppled|Launch|launched|Smash|Blowdown|Knockback'),('Resistances and defense',r'resist|damage taken|deflect|Blocking|barrier|terrain|-\d+% damage'),('Aggro',r'aggro|Aggro'),('Damage',r'damage|attack|Specials|critical|hit|Arts'),):
        if re.search(rx,e): return k
    return 'Other'
g={}
for r in T('ITM_PcEquip'):
    nm=clean(r['Name'])
    if ok(nm): g.setdefault(nm,[]).append(r)
acc=[]; torna=0
for nm,rs in g.items():
    rs.sort(key=lambda r:RO.get(r['Rarity'],9)); e=[eref(r,'Enhance1') for r in rs]
    so=src(nm)
    zs=[clean(r['Zone']) for r in rs if ok(clean(r['Zone'])) and clean(r['Zone']) in MAINZ]
    if not so and not zs: torna+=1; continue
    vals=list(dict.fromkeys(x for x in e if x))
    if not vals: warn('acc no effect',nm,rs[0].get('Enhance1')); continue
    tag='/'.join(dict.fromkeys(r['Rarity'] for r in rs)) if len(rs)<3 else ''
    acc.append(item('acc_'+rs[0]['ID'],nm,detail=merge(vals),section=fam(vals[0]),tag=tag,facts=[(r['Rarity'],eref(r,'Enhance1')) for r in rs if len(rs)>1]+so))
acc.sort(key=lambda a:(['HP and stats','Damage','Driver Combos','Chain Attacks and Party Gauge','Healing','Resistances and defense','Aggro','Other'].index(a['section']),a['title'])); write('accessories',acc); print('skipped without main-game source',torna, collections.Counter(a['section'] for a in acc))
# ----- aux cores (group tiers)
RN={'I':1,'II':2,'III':3,'IV':4,'V':5,'VI':6}
g={}
for r in T('ITM_OrbEquip'):
    nm=clean(r['Name']); m=re.match(r'(.*?)\s+(I{1,3}|IV|V|VI)$',nm)
    if ok(nm): g.setdefault(m.group(1) if m else nm,[]).append((RN[m.group(2)] if m else 0,r))
rec={}
for r in T('ITM_Orb'):
    q=get(r,'Recipe')
aux=[]
for nm,rs in g.items():
    rs.sort(key=lambda x:x[0]); v=[eref(r,'Enhance') for _,r in rs]
    if not any(v): warn('aux no effect',nm); continue
    f=[]
    for t,r in rs:
        s_=src(clean(r['Name']),3); 
        f.append((clean(r['Name']),(eref(r,'Enhance') or '')+(''.join(f'. {a}: {b}' for a,b in s_[:2]))))
    aux.append(item('aux_'+rs[0][1]['ID'],nm,detail=merge(v),section=fam(v[0]),facts=f if len(rs)>1 else src(clean(rs[0][1]['Name']))))
aux.sort(key=lambda a:(['HP and stats','Damage','Driver Combos','Chain Attacks and Party Gauge','Healing','Resistances and defense','Aggro','Other'].index(a['section']),a['title'])); write('aux_cores',aux)
# ----- chips
ch=[]; WT={r['Name']:r for r in T('ITM_PcWpnType')}
for r in T('ITM_PcWpnChip'):
    nm=clean(r['Name']); 
    if not ok(nm): continue
    st=[]
    for i in range(1,30):
        w=get(r,f'CreateWpn{i}') if r.get(f'CreateWpn{i}@') else None
        if not w or not ok(clean(w['Name'])) or w['WpnType'] in('Broadsword',): continue
        x=[f"{w['Damage']} attack",f"{w['CriRate'] or 0}% critical",f"{w['GuardRate'] or 0}% block"]
        for j in(1,2,3):
            e=eref(w,f'Enhance{j}')
            if e: x.append(e)
        st.append(f"{w['WpnType']}: {clean(w['Name'])}, "+', '.join(x))
    ch.append(item('chip_'+r['ID'],nm,section=f"Rank {int(r['Rank']):02d}".replace('Rank 0','Rank '),steps=st,facts=src(nm,5),rank=int(r['Rank'])))
ch.sort(key=lambda c:c['rank']); write('core_chips',ch)
# ----- pouch items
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
LOV={}
for b in json.load(open('out/blades.json',encoding='utf-8')):
    for x in b.get('favItems',[]): LOV.setdefault(re.sub(r' \(.*','',x),[]).append(b['name'])
pi=[];seen=set()
for r in T('ITM_FavoriteList'):
    nm=clean(r['Name'])
    if not ok(nm) or nm in seen: continue
    so=src(nm); z=clean(r['Zone'])
    if z not in MAINZ and not so: continue
    seen.add(nm); e=pouch(r); mn=int(r['Time'] or 0)
    pi.append(item('pouch_'+r['ID'],nm,section=r['Category'],location=z if z in MAINZ else '',detail=', '.join(e),tag=r['Rarity'] if r['Rarity']!='Common' else '',facts=[('Lasts',f'{mn} min' if mn else ''),('Trust',r['TrustPoint']),('Price',f"{int(r['Price']):,} G" if r['Price'] not in('','0') else ''),('Favorite of',', '.join(LOV.get(nm,[])))]+so))
write('pouch_items',pi); print(collections.Counter(p['section'] for p in pi)); allf={x for x in LOV}; print('favorites w/o pouch item',[x for x in allf if x not in seen])
# ----- collectibles
co=[];seen=set(); CTY={'Tree':'Wood'}
for r in T('ITM_CollectionList'):
    nm=clean(r['Name']); z=clean(r['Zone'])
    if not ok(nm) or nm in seen or (z not in MAINZ and nm not in CPOP and nm not in SRC): continue
    seen.add(nm); wh=[]
    for (a,fs),(c,p,t) in sorted(CPOP.get(nm,{}).items(),key=lambda x:-x[1][1]): wh.append(f"{sh(a)}: {fs or 'open'} points ({c}), up to {p}%")
    co.append(item('col_'+r['ID'],nm,section=CTY.get(r['Category'],r['Category']),location=z if z in MAINZ else '',tag=r['Rarity'] if r['Rarity']!='Common' else '',facts=[('Collection points','; '.join(wh[:5])),('Value',f"{int(r['Price']):,} G" if r['Price'] not in('','0') else '')]+[x for x in src(nm,5) if x[0] in('Salvage','Dropped by','Shop')]))
write('collectibles',co); print(collections.Counter(p['section'] for p in co),'no source',sum(1 for c in co if len(c.get('facts',[]))<2))
# ----- collection points, one entry for each region and type
cp=[]
for (m,a,fs),pts in sorted(SPOTS.items(),key=lambda x:(MAPS.index(x[0][0]),x[0][2])):
    odds=collections.defaultdict(list)
    for _,got in pts:
        for x,p in got.items(): odds[x].append(p)
    lines=[]
    for x,ps in sorted(odds.items(),key=lambda e:(-sum(e[1]),e[0])):   # what the type gives most of comes first
        lines.append(f"{x}: "+(f'{ps[0]}%' if min(ps)==max(ps) else f'{min(ps)}-{max(ps)}%')+('' if len(ps)==len(pts) else f' at {len(ps)} of {len(pts)} points'))
    lo=min(int(r['randitmPopMin']) for r,_ in pts); hi=max(int(r['randitmPopMax']) for r,_ in pts)
    night=sum(1 for r,_ in pts if r['POP_TIME']=='Nighttime'); from_=min(scen(r['Condition']) for r,_ in pts)
    cp.append(item(f'cp_{m}_{fs.lower()}',f'{fs} points',section=a,location=f'{len(pts)} in {a}',steps=lines,facts=[('Field skill',fs),('Items per point',f'{lo}-{hi}'),('At night only',f'{night} of {len(pts)} points' if night else ''),('Available from',CH[from_] if from_ else '')]))
write('collection_points',cp); print('collection points',sum(len(p) for p in SPOTS.values()))
# ----- key items & boosters etc
mi=[]
for r in T('ITM_BoosterList'):
    if ok(clean(r['Name'])): mi.append(item('boost_'+r['ID'],r['Name'],section='Idea boosters',detail=f"Raises a Blade's {r['Category']}",facts=src(clean(r['Name']),5)))
CC={'Common Core Crystal':'Standard chance of a rare Blade','Rare Core Crystal':'Better chance of a rare Blade','Legendary Core Crystal':'Best chance of a rare Blade','Unnamed Core Crystal':'Awakens a common Wind Blade with Knuckle Claws'}
for r in T('ITM_CrystalList'):
    nm=clean(r['Name'])
    if ok(nm) and nm not in {m['title'] for m in mi}: 
        bl=clean(r.get('BladeID','')); mi.append(item('core_'+r['ID'],nm,section='Core Crystals',detail=CC.get(nm,f'Awakens {bl}' if ok(bl) else ''),facts=src(nm,5)))
CYD={'Normal Cylinder':'500 G','Silver Cylinder':'2,000 G','Golden Cylinder':'10,000 G','Premium Cylinder':'50,000 G','Booster Cylinder':'2,000 G'}
for r in T('ITM_SalvageList'):
    nm=clean(r['Name'])
    if nm in CYD: mi.append(item('cyl_'+r['ID'],nm,section='Salvage cylinders',detail=CYD[nm],facts=src(nm,6)))
write('misc_items',mi)
# ----- bestiary
FAMN={}
be=[]; OPP={'Fire':'Water','Water':'Fire','Wind':'Ice','Ice':'Wind','Electric':'Earth','Earth':'Electric','Light':'Dark','Dark':'Light'}
for nm,b in bestiary.items():
    lv=sorted(set(b['lv'])); at=[a for a in b['atr'] if a in OPP]
    be.append(item('en_'+b['book'],nm,section=b['z'][0],location=', '.join(sh(z) for z in b['z'][1:]) and 'Also in '+', '.join(sh(z) for z in b['z'][1:]),tag='Unique' if b['named'] else 'Boss' if b['boss'] else '',detail=f'Lv. {lv[0]}' if len(lv)==1 else f'Lv. {lv[0]}-{lv[-1]}',facts=[('Element',', '.join(at)),('Weak to',', '.join(OPP[a] for a in at)),('Physical resistance',f"{b['phys']}%" if b['phys'] else ''),('Ether resistance',f"{b['eth']}%" if b['eth'] else ''),('Drops',', '.join(b['dr'][:16]))],level=lv[0]))
ids=set(); o=[]
for x in be:
    while x['id'] in ids: x['id']+='b'
    ids.add(x['id'])
be.sort(key=lambda x:((MAPNAMES+['Ancient Ship']).index(x['section']),x['level'])); write('bestiary',be); print(collections.Counter(x.get('tag') for x in be))
# ----- challenge battles
cb=[]
DIFF=lambda d:f"{d} of 10"
SEAS={'Attack of the Aspar'}
for r in T('BTL_ChBtl'):
    nm=clean(r['Name']); 
    if not ok(nm): continue
    rw=[]
    for i in(1,2,3):
        s=get(r,f'TresureSet{i}'); 
        if not s: continue
        x=[(f"{s['ItemNumMin']}-{s['ItemNumMax']} items" if s['ItemNumMin']!=s['ItemNumMax'] else f"{s['ItemNumMin']} item")]; 
        a=clean(s.get('AppointItem','')); 
        if ok(a): x.append(n(s['AppointItemNum'],a))
        rw.append((f'Chest {i}',f"{r[f'TresureNeed{i}']} score: "+', '.join(x)))
    cb.append(item('cb_'+r['ID'],nm,location=f"Lv. {r['MaxLevel']} cap",detail='',facts=[('Difficulty',r['Difficult']),('Waves',r['Wave']),('Time limit',f"{int(r['TimeLimit'])//60} min" if r['TimeLimit'] not in('','0') else ''),('Party size',r['JoinNumber']),('Opens in',CH.get(scen(r.get('Condition','')),''))]+rw,dlc=True,order=int(r['ListNum'] or 0)))
cb.sort(key=lambda c:c['order']); write('challenge_battles',cb); print(json.dumps(cb[3],ensure_ascii=False))
# ----- combos
SE={r['Atr1']:clean(r['Name']).replace('Seal ','') for r in T('BTL_ElementalEffect')}
C=I('BTL_ElementalCombo'); cm=[]
for i in range(1,50):
    r=C[str(i)]; p=r.get('PreCombo@'); cm.append(dict(id=r['ID'],name=clean(r['Name']),element=r['Atr'],stage=int(r['ComboStage']),parent=p.split('#')[1] if p else ''))
write('combos',dict(combos=cm,seals=SE).get('combos')); json.dump(SE,open('out/seals.json','w')); print(SE); print(collections.Counter(c['stage'] for c in cm))
# ----- poppi parts
pp=[]
RM={'ATK':'Attacker','TNK':'Tank','HLR':'Healer'}
FT=lambda r:', '.join(x for x,k in(('α','JS'),('QT','JK'),('QTπ','JD')) if r.get(k)=='True')
def cost(r): return [('Fits',FT(r)),('Power',r.get('NeedPow')),('Ether Crystals',f"{int(r['NeedEther']):,}" if r.get('NeedEther') not in(None,'','0') else '')]
def pgroup(t,sec,ef):
    g={}
    for r in T(t):
        nm=clean(r['Name'])
        if not ok(nm): continue
        m=re.match(r'(.*?)\s+(I{1,3}|IV|V|VI)$',nm); g.setdefault(m.group(1) if m else nm,[]).append((RN[m.group(2)] if m else 0,r))
    for nm,rs in g.items():
        rs.sort(key=lambda x:x[0]); v=[ef(r) for _,r in rs]
        f=[(clean(r['Name']),', '.join(x for x in[ef(r)]+[f"{a.lower()} {b}" for a,b in cost(r)[1:] if b not in(None,'','0')] if x)) for _,r in rs]
        fits=FT(rs[0][1]); pp.append(item(f"pp_{rs[0][1]['ID']}",nm,section=sec,detail=merge(v),location=f'Fits {fits}' if fits else '',facts=f if len(rs)>1 else cost(rs[0][1])[1:]))
STN=[('HpMaxRev','max HP'),('StrengthRev','Strength'),('PowEtherRev','Ether'),('DexRev','Dexterity'),('AgilityRev','Agility'),('LuckRev','Luck')]
pgroup('ITM_HanaRole','Role CPU',lambda r:', '.join([RM.get(r['Role'],r['Role'])]+[f"+{r[k]}% {l}" for k,l in STN if r.get(k) not in(None,'','0')]+([f"{r['PArmor']}% physical defense"] if r.get('PArmor') not in(None,'','0') else [])+([f"{r['EArmor']}% ether defense"] if r.get('EArmor') not in(None,'','0') else [])))
pgroup('ITM_HanaAtr','Element Core',lambda r:f"{r['Atr']} element")
pgroup('ITM_HanaNArtsSet','Arts Cards',lambda r:f"Adds the Blade Art {clean(r['NArts'])}")
pgroup('ITM_HanaArtsEnh','Specials Enhancing RAM',lambda r:eref(r,'Enhance') or '')
pgroup('ITM_HanaAssist','Skill RAM',lambda r:eref(r,'Enhance') or '')
write('poppi_parts',pp); print(collections.Counter(p['section'] for p in pp))
# ----- arts
ar=json.load(open('arts_tmp.json')); BU={}
RT={'OneTarget':'Single target','Ahead':'Enemies ahead','CircleUser':'Enemies around you','CircleBullet':'Area around the target'}
an=[]
for d,w,nm,ty,rg,re_,dm,rc,ef,wp,bf,i in ar:
    if w=='Broadsword' : continue
    ds=[x for x in dm if x not in(None,'','0')]; rc=[x for x in rc if x not in(None,'','0')]
    dt=[]
    if ty=='Recovery': dt.append(f'Heals {ds[0]}-{ds[-1]}%' if ds else 'Heals'); rg2=''
    elif ds: dt.append(f'{ds[0]}-{ds[-1]}% damage' if ds[0]!=ds[-1] else f'{ds[0]}% damage')
    if ef: dt.append(ef)
    if bf in('Accuracy Up','Arts Plus'): dt.append({'Accuracy Up':'Raises accuracy','Arts Plus':'Boosts the next Art'}[bf])
    an.append(item('art_'+i,nm,section=d,location=w,detail=', '.join(dt),tag=re_[0] if re_ else ('Heal' if ty=='Recovery' else ''),facts=[('Type',ty),('Target',RT.get(rg,'') if ty not in('Recovery','Defensive') else ('Whole party' if rg=='CircleUser' else '')),('Recharge',f'{rc[0]}-{rc[-1]}' if rc and rc[0]!=rc[-1] else (rc and rc[0]) or ''),('WP to max',f'{wp:,}' if wp else '')]))
write('driver_arts',an); print({a.get('tag') for a in an}); 
json.dump(sorted({clean(r['Name']):r['Role'] for r in T('ITM_PcWpnType') if ok(clean(r['Name']))}.items()),open('out/weapon_roles.json','w'))
print([ (clean(r['Name']),r['Role1'],r.get('Role2'),r.get('Role3'),r.get('DamageUP'),r.get('DamageDown'),r.get('HealUP'),r.get('ArtsHate')) for r in T('BTL_Class')])
print('\n'.join(WARN[:40]),len(WARN))
for f,i in(('accessories',30),('aux_cores',30),('core_chips',8),('pouch_items',100),('collectibles',100),('bestiary',100),('poppi_parts',60),('driver_arts',8)):
    print(json.dumps(json.load(open(f'out/{f}.json',encoding='utf-8'))[i],ensure_ascii=False)[:700])
