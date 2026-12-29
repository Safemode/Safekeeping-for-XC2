from core import *
# ---- salvage
P=I('common_gmk/FLD_SalvagePointList'); CY={1:'Normal',2:'Silver',3:'Golden',4:'Premium',5:'Booster'}
def odds(t,pre):
    o={}; tot=sum(int(t.get(f'{pre}Percent{i}') or 0) for i in(1,2,3)) or 1
    for i in(1,2,3):
        s=get(t,f'{pre}{i}'); w=int(t.get(f'{pre}Percent{i}') or 0)/tot
        if not s: continue
        per=[(clean(s.get(f'itm{j}ID','')),int(s.get(f'itm{j}Per') or 0),int(s.get(f'itm{j}Num') or 0)) for j in range(1,9)]
        per=[x for x in per if ok(x[0])]; tp=sum(x[1] for x in per) or 1
        for nm,p,nu in per: o[nm]=o.get(nm,0)+w*(p/tp if p else (1 if nu else 0))
    return [[k,round(v*100,1) if v<.1 else round(v*100)] for k,v in sorted(o.items(),key=lambda x:-x[1]) if v>0]
def enem(t):
    o={}
    for i in(1,2,3):
        s=get(t,f'EnemyPopTable{i}')
        if not s or int(t.get(f'EnemyPopTablePercent{i}') or 0)==0: continue
        for j in range(1,9):
            e=get(s,f'ene{j}ID') if s.get(f'ene{j}ID') else None
            if e and ok(clean(e['Name'])): o.setdefault(clean(e['Name']),int(e['Lv']))
    return [f'{k} (Lv. {v})' for k,v in sorted(o.items(),key=lambda x:x[1])]
def cyl(p):
    o=[]
    for i in range(1,6):
        t=get(p,f'SalvageTable{i}') or (I('FLD_SalvageTable').get(p.get(f'SalvageTable{i}')) if p.get(f'SalvageTable{i}') not in('','0',None) else None)
        if t: o.append(dict(cylinder=CY[i],chest=round(int(t['TresureBoxHit'] or 0)/100),monsters=round(int(t.get('EnemyPopHit') or 0)/100),treasure=odds(t,'TresureTable'),items=odds(t,'ColleTable'),enemies=enem(t)))
    return o
AREA={'02':'Argentum Trade Guild','05':'Gormott Province','06':'Gormott Province','08':'Empire of Mor Ardain','09':'Empire of Mor Ardain','10':'Temperantia','11':'Indoline Praetorium','15':'Leftherian Archipelago','16':'Spirit Crucible Elpys','17':'Cliffs of Morytha','20':'World Tree'}
AREA['06']='Gormott Province'
NOTE={'27':'Low tide only.','49':'Only during the quest "Salvage King".','50':'Opens during "Salvage King" (needs the Orbital Skyreader).','66':'Only during the Expansion Pass quest "Upgrades and Tinkering".','67':'Only during the Expansion Pass quest "Upgrades and Tinkering".','68':'Only during the Expansion Pass quest "Upgrades and Tinkering".','69':'Only during the Expansion Pass quest "Upgrades and Tinkering".','28':'Holds the Hammershead (Greataxe) during a thunderstorm.','29':'A Nopon Doubloon can come up here.','23':'The Greedy Monster can appear here once you buy the information. It holds the Lucky Core Crystal (Kasandra).'}
NOTE.pop('28')
sal=[]
for i in ['10','11','12','7','8','9','13','15','16','17','18','19','20','67','27','21','22','23','24','25','26','68','28','29','30','34','35','36','37','38','39','40','41','66','49','50','51','52','69','53','54']:
    p=P[i]; m=p['name'][6:8]; nm=clean(p['SalvagePointName']).replace('Transpt.','Transport').replace('Perim.','Perimeter')
    v=[dict(label='',cylinders=cyl(p))]
    if i in('36','37','38','39','40','41'): v[0]['label']='Before the last part of Chapter 9'; v.append(dict(label='From the last part of Chapter 9',cylinders=cyl(P[str(int(i)+7)])))
    sal.append({k:x for k,x in dict(id='sal_'+i,name=dash(nm),area=AREA[m],note=NOTE.get(i,''),dlc=i in('66','67','68','69'),variants=v).items() if x})
write('salvage',sal); print([ (s['name'],s['area']) for s in sal])
# treasure list
tr=[]
for r in T('ITM_TresureList'):
    nm=clean(r['Name'])
    if ok(nm): tr.append(dict(id='tr_'+r['ID'],name=dash(nm),price=int(r['Price'] or 0),rarity=r['Rarity'],area=clean(r['Zone']) if ok(clean(r.get('Zone',''))) else ''))
names={t[0] for s in sal for v in s['variants'] for c in v['cylinders'] for t in c['treasure']}
print('treasure',len(tr),'not in points',[t['name'] for t in tr if t['name'] not in names]); 
write('treasures',tr)
# ---- uniques
TIP=dict(l.rstrip('\n').split('|',1) for l in open('hand/uniques.txt',encoding='utf-8') if '|' in l)
EA={}
for r in T('BTL_NamedList'):
    e=get(r,'EnemyID')
    if e and ok(clean(e['Name'])): EA[norm(clean(e['Name']))]=(r['ID'],e)
def drops(e,n_=10):
    o=[]
    for k in('DropTableID','DropTableID2','DropTableID3'):
        d=get(e,k) if e.get(k) else None
        if not d: continue
        for j in range(1,9):
            x=clean(d.get(f'ItemID{j}',''))
            if ok(x) and x not in o: o.append(x)
    return o
sb={norm(r[0]):r for r in sheet('B_uniques')}
ALI={'vagrantbaldrq':'vagrantbaldr','springshowerelliot':'springshowerelliott','insectivoremalcolm':'insectivoremalcom','remorsefulvacla':'remorsefulvaclav'}
sb={ALI.get(k,k):v for k,v in sb.items()}
un=[]
for r in sheet('A_uniques')[2:]:
    k=norm(r[1]); k=ALI.get(k,k); e=EA.get(k)
    if not e: 
        c=[x for x in EA if x[:9]==k[:9] or x[-7:]==k[-7:]]; print('unique?',r[1],c); 
        if len(c)==1: e=EA[c[0]]
        else: continue
    nm=clean(e[1]['Name']); b=sb.get(norm(nm)) or sb.get(k)
    if not b: print('no B row',nm)
    sk=re.sub(r'\s+',' ',b[3]).replace('Adrainian','Ardainian').strip() if b else ''
    w=r[6]; chap=11 if 'Final' in w else 0
    wd=w.replace(', Final Chapter','').replace('Final Chapter','Anytime')
    if int(e[1]['Lv'])!=int(re.sub(r'\D','',r[2])): print('  level differs',nm,e[1]['Lv'],r[2])
    if nm not in TIP: print('  no tip',nm)
    un.append(item('um_'+e[0],nm,location=r[5].replace('\ufffd','é'),section=r[4],detail=TIP.get(nm,''),tag='Lv. '+e[1]['Lv'],facts=[('Type',r[3]),('Nearest travel point',sk if sk!='N/A' else ''),('Appears',wd.replace('Elliot has','Elliott has').replace('Nighttime','Nighttime (19:00-7:00)').replace('(Night)','(night, 19:00-7:00)')),('Available from','After the story' if chap==11 else ''),('Drops',', '.join(drops(e[1])))],chapter=chap,level=int(e[1]['Lv'])))
print('uniques',len(un),'tables not used',[k for k in EA if k not in {norm(u['title']) for u in un}])
un.sort(key=lambda u:(MAPNAMES.index(u['section']),u['level'])); write('uniques',un)
# ---- locations
loc=[];
for m in MAPS:
    z=ZONE['ma'+m]; seen={}
    for r in T(f'common_gmk/ma{m}_FLD_LandmarkPop'):
        nm=clean(r['MSGID'])
        if not ok(nm): continue
        g=clean(r.get('menuGroup','')); g=g if ok(g) else ''
        c={'Landmark':'Travel point','Location':'','SecretArea':'Secret area'}[r['category']]
        if nm in seen:
            if c and not seen[nm].get('tag'): seen[nm]['tag']=c
            continue
        d=item(f'lm_{r["ID"]}',nm,section=z,location=g,tag=c,facts=[('EXP',f"{int(r['getEXP']):,}" if r['getEXP'] not in('','0') else ''),('SP',r['getSP'] if r['getSP'] not in('','0') else '')]); seen[nm]=d; loc.append(d)
write('locations',loc); print(collections.Counter((l['section'],l.get('tag','')) for l in loc))
print({l['title'] for l in loc if not l.get('location')}.__len__())
# ---- secret areas
ln={norm(l['title']):l for l in loc}; sec=[]
WHERE={'bathein':1}
STIP={'dawnviewgrotto':'Through the rock tunnel at Tirkin Turf.','clearskybreak':"North from Nocclia Timber Site, ride the water slide and jump into Zeno's Deadbole, then dive into the Underground Spring. Needs Water Mastery 3 and Fortitude 3.",'dragonswhiskers':'Dive from the Cataracts of Rujah.','raquraaquagardens':'Dive from the spring below the Ruins of Fountain Park.','batheinwatchtower':'Enter from Hardhaigh Dock, Lv. 2.','fiefofforgetfulness':'Low tide only.','noponpioneersspring':"Enter from Ruined Laborers' Bridge.",'profanedplace':'Tyrannotitan Kurodil lives here.','runocavein':'On the story path, so you will pass through it.','viewofalosttime':'From Highway 8, use the street sign. Needs Earth Mastery 8 and Superstrength 5.','airbornethrone':'Past the Gates of Ulcaria, northwest. Two unique monsters guard the way.','wayofthepractitioner':'Needs Earth Mastery 2 and Leaping 3.'}
for i,r in enumerate(sheet('A_secret')[2:]):
    k=norm(r[1]); m=re.match(r'(.*?) \((.*)\)$',r[2]); l=ln.get({'clearskybreak':'clearskybeak'}.get(k,k))
    if not l: print('secret not in table',r[1])
    sec.append(item('sec_'+(l['id'][3:] if l else k),l['title'] if l else r[1],section=m.group(1),location=m.group(2),detail=STIP.get(k,''),facts=[('EXP',l['facts'][0][1])] if l and l.get('facts') else []))
write('secret_areas',sec)
# ---- hidden collectibles
H=[]
D={'bsp':{1:'The shopkeeper of 12 Brothersisterpon.',2:'On a pointed ledge off the cliff, in sight of the Torigoth Arch travel point.',3:'Northeast corner of the balcony. Opens with the story.',4:'Behind the coral by the cliff.',5:"Ground level inside the building. Start from Ruined Laborers' Bridge.",6:'South of the Ether Refinery Corridor travel point.',7:'On the spit beside the salvage point.',8:'Next to the wall.',9:'On a ledge on the south side, after the bridge.',10:'South side of the room across the bridge.',11:'In the hole Malos made.',12:'Next to the first one. Appears later in the story.'},
'doubloon':{1:'On the boxes behind the exchange. Only while the quest is active.',2:'Aboard the Maelstrom.',3:"From Varnax's Plunge (upper level, right) at low tide, jump down the waterfall.",4:'Climb the ladder and pass the Wind Mastery checks.',5:"Go down Old Pilgrim's Road and jump off before the Ruins of Fountain Park.",6:'Southwest of the travel point, by the cliff.',7:'Salvage it.',8:'On your story path through the palace.',9:'In a dig spot at the short end.',10:'On your story path.',11:'Below the View of a Lost Time secret area. From Highway 8, use the street sign. Needs Earth Mastery 8 and Superstrength 5.'},
'foorara':{1:'On a crane outside the lounge, above the Salvage Deck.',2:'On top of the windmill. Climb the watchtower and jump across the roofs.',3:'Needs Fire Mastery 3 and Wind Mastery 2.',4:'From Mymoma Playhouse, go down to the Commercial District and jump up the buildings.',5:'Northeast corner of the dock.',6:'Before Chapter 8: in a cave at the Indol Refugee Campground (Earth Mastery 4, Superstrength 3).',7:'Jump down to the hot springs and go out to the balcony.',8:'Northwest of Fonsett Village.',9:''}}
for f,p,sn in (('bsp','Brothersisterpon','Brothersisterpons'),('doubloon','Nopon Doubloon','Nopon Doubloons'),('foorara','Foorara','Foorara')):
    for r in sheet('A_'+f)[2:]:
        if len(r)<4 or not r[1]: continue
        m=re.match(r'(.*?) \((.*)\)$',r[2]); H.append(item(f'{f}_{int(r[1]):02d}',f'{p} {r[1]}',section=sn,location=f'{r[3]}, {m.group(1)}',detail=D[f].get(int(r[1]),'')))
PK=['Story: after the Dughall battle.','Fast travel to Boulderbore Gate.','From Smuide Mountain, ride the cargo lift and jump to the lone island. The chest is past its northeast edge.','Story: after the Giga Rosa battle.','Ride the moving island until it reaches the one with the chest.','Under the staircase.']
for i,r in enumerate(sheet('A_pouch')[2:]):
    a=re.sub(r' \(.*','',r[2]); H.append(item(f'pouch_{i+1:02d}',f'Pouch Expansion Kit {i+1}',section='Pouch Expansion Kits',location='Story' if r[2]=='-' else (f'{r[3]}, {a}' if r[3]!='None' else a),detail=PK[i]))
    # Where these are says nothing about when the story gets there.
    if i in (0,1,3): H[-1]['chapter']={0:2,1:4,3:6}[i]
PM=['In the chest by the travel point.','4th floor, on the balcony.','In the storage room.','West end of the skybridge.','Down the elevator, in the room with Haywire Radclyffe.']
for i,r in enumerate(sheet('A_poppi')[2:]):
    a=re.sub(r' \(.*','',r[2]); H.append(item(f'manual_{i+1:02d}',r[1],section='Poppiswap Manuals',location=f'{r[3]}, {a}',detail=PM[i]))
write('hidden',H)
# ---- shops and deeds
SH={}
for m,r in npcpop():
    s=(r.get('ShopID@') or '#').split('#')[1]
    if s: 
        d=SH.setdefault(s,[set(),set()]); d[0].add(m)
        if ok(clean(r['NpcID'])): d[1].add(clean(r['NpcID']))
shops=[]; byn={}
def cond(c):
    t,u=condtext(c); ch_=scen(c); o=list(t)
    if ch_: o.insert(0,CH[ch_])
    cl=I('FLD_ConditionList').get(c)
    if cl:
        for i in range(1,9):
            if cl.get(f'ConditionType{i}')=='Flag':
                f=get(cl,f'Condition{i}')
                if f and f['FlagType']=='4' and f['FlagID'] in DEV and f['FlagMin'] not in('','0'): o.append(f'development Lv. {f["FlagMin"]}')
                elif f and f['FlagType']=='2': o.append(MF.get(f['FlagID'],''))
    o2=[]
    for x in o:
        x=re.sub(r'^Finish (".*")$',r'\1',x); m=re.match(r'Have (.*Contract)$',x)
        if m: x=f'the Merc Mission "{CT[m.group(1)]}"' if m.group(1) in CT else m.group(1)
        if x and x not in o2: o2.append(x)
    return ', '.join(o2)
CT={}
for r in T('FLD_MercenariesMission'):
    q=get(r,'QuestID')
    if not q: continue
    w=I('FLD_QuestReward').get((q.get('RewardSetA@') or '#').split('#')[1])
    for j in range(1,5):
        x=clean((w or {}).get(f'ItemID{j}',''))
        if x.endswith('Contract'): CT.setdefault(x,clean(q['QuestTitle']))
DEV={str(i) for i in range(630,650)}
MF={}
for t in('FLD_QuestListMercenaries','FLD_QuestListNormal','FLD_QuestListMini','FLD_QuestListBlade'):
    for q in T(t):
        if ok(clean(q['QuestTitle'])) and q.get('FlagPRT') not in('','0',None): MF[q['FlagPRT']]=f'"{clean(q["QuestTitle"])}"'
for r in T('MNU_ShopList'):
    nm=clean(r['Name']); 
    if not ok(nm) or r['ID'] not in SH: continue
    z=ZONE['ma'+sorted(SH[r['ID']][0])[0]]; t=r['ShopType']; steps=[]; deed=''
    if t=='Normal':
        s=get(r,'TableID'); 
        if not s: continue
        for i in range(1,11):
            x=clean(s.get(f'DefItem{i}','')); 
            if ok(x): 
                it=get(s,f'DefItem{i}'); steps.append(x+(f" - {int(it['Price'])*(5 if 0 else 1):,} G" if it and it.get('Price') not in(None,'','0') else ''))
        for i in range(1,6):
            x=clean(s.get(f'Addtem{i}',''))
            if ok(x): c=cond(s.get(f'AddCondition{i}','')); steps.append(x+(f' - after {c}' if c else ' - unlocks later'))
        deed=clean(s.get('PrivilegeItem','')); deed=deed if ok(deed) else ''
    elif t=='Exchange':
        s=get(r,'TableID')
        if not s: continue
        for i in range(1,9):
            for p in('DefTaskSet','AddTaskSet'):
                k=get(s,f'{p}{i}')
                if not k or not ok(clean(k['Name'])): continue
                need=[n(k.get(f'SetNumber{j}') or 1,clean(k.get(f'SetItem{j}',''))) for j in range(1,6) if ok(clean(k.get(f'SetItem{j}','')))]
                rw=get(k,'Reward'); got=[]
                if rw:
                    if rw.get('Gold','0') not in('','0'): got.append(f"{int(rw['Gold']):,} G")
                    if rw.get('EXP','0') not in('','0'): got.append(f"{int(rw['EXP']):,} EXP")
                    got+=[n(rw.get(f'ItemNumber{j}') or 1,clean(rw.get(f'ItemID{j}',''))) for j in range(1,5) if ok(clean(rw.get(f'ItemID{j}','')))]
                if need==[clean(k['Name'])] and not got: steps.append(need[0])
                elif need: steps.append(f"{clean(k['Name'])}: give {', '.join(need)}"+(f" for {', '.join(got)}" if got else ''))
    elif t=='Inn':
        s=get(r,'TableID'); steps=[f"Stay - {int(s['Price']):,} G" if s.get('Price') not in('','0',None) else 'Stay - free'] if s else []
    if not steps and t!='AuxCore': continue
    if len(steps)>30: print('long',nm,len(steps))
    kind={'Normal':'Shop','Exchange':'Exchange','Inn':'Inn','AuxCore':'Aux core refining'}[t]
    if nm=='Informant': nm='Informant, '+z.replace('Kingdom of ','').replace('Empire of ','').replace(' Province','')
    key=(nm,z,kind)
    if key in byn:
        for s_ in steps:
            if s_ not in byn[key]['steps']: byn[key]['steps'].append(s_)
        continue
    d=item('shop_'+r['ID'],nm,section=z,location=kind+((' - '+sorted(SH[r['ID']][1])[0]) if SH[r['ID']][1] and kind!='Inn' else ''),steps=steps,facts=[('Deed',deed)]); d.setdefault('steps',[]); byn[key]=d; shops.append(d)
for d in shops:
    if not d['steps']: d.pop('steps')
shops.sort(key=lambda i:MAPNAMES.index(i['section'])); write('shops',shops)
print(json.dumps(shops[5],ensure_ascii=False)[:900]); print(json.dumps([s for s in shops if 'Exchange' in s['location']][3],ensure_ascii=False)[:900])
# deeds
prec={clean(r['Name']):r for r in T('ITM_PreciousList')}
sb_=[(r[1].lstrip('* ').strip(),r[2],r[3]) for r in sheet('B_deeds') if len(r)>2 and r[1].endswith('Deeds')]
SN={norm(s['title']):s for s in shops}
WL={'Goldmouth':'Argentum Trade Guild','Torigoth':'Gormott Province','Garfont Village':'Kingdom of Uraya','Garfont':'Kingdom of Uraya','Fonsa Myma':'Kingdom of Uraya','Alba Cavanich':'Empire of Mor Ardain','Fonsett':'Leftherian Archipelago','Fonsett Village':'Leftherian Archipelago','Theosoir':'Kingdom of Tantal'}
deeds=[]
print({r[2] for r in sheet('A_deeds')[2:]})
B_EFF={}
def deff(s):
    s=s.strip().rstrip('.'); s=re.sub(r'^Increases Dev Point gains by one','+1 development points',s)
    s=re.sub(r'^Increases Idea Point gains by one','+1 idea points',s); s=re.sub(r'^Increases capacity for lifestyle items by ten','+10 capacity for lifestyle items',s)
    s=re.sub(r'^Decreases enemy detection range by (\d+)%',r'-\1% enemy detection range',s); s=re.sub(r'^Increases item drop collection range by (\d+)\s?cm',r'+\1 cm item pickup range',s)
    s=re.sub(r'^Increases battle experience by (\d+)%',r'+\1% battle EXP',s); s=re.sub(r'^Increases item discovery rate by (\d+)%',r'+\1% item discovery',s); s=re.sub(r'^Increases running speed by (\d+)%',r'+\1% running speed',s)
    s=re.sub(r'^Decreases out-of-battle Party Gauge drain rate by (\d+)%',r'-\1% Party Gauge drain outside battle',s); s=re.sub(r'^Increases gold earned in battle by (\d+)%',r'+\1% gold from battle',s); s=re.sub(r'^Increases lure range by (\d+)\s?m',r'+\1 m lure range',s); s=re.sub(r'^Reduces terrain damage by (\d+)%',r'-\1% terrain damage',s); return s
for i,r in enumerate(sheet('A_deeds')[2:]):
    s=SN.get(norm(r[1])); 
    dn=dict((s or {}).get('facts',[])).get('Deed','')
    if not s: print('deed shop missing',r[1])
    e=deff(r[3]); tb=prec.get(dn); 
    if tb and deff(clean(tb['Caption']))!=e: print('  deed effect differs',r[1],e,'|',deff(clean(tb['Caption']))); e=deff(clean(tb['Caption']))
    if re.match('Increases|Decreases|Reduces',e): print('raw effect',e)
    need=dash(r[5]) if len(r)>5 else ''
    need=re.sub(r'^Must finish.*','Find all 12 Brothersisterpons',need)
    deeds.append(item('deed_'+(s['id'][5:] if s else str(i)),r[1],location=r[2],section=WL.get(r[2],r[2]),detail=e,facts=[('Deed',dn),('Price',f"{int(tb['Price']):,} G" if tb and tb['Price'] not in('','0') else ''),('Items to buy first',r[4]),('Unlocks its full stock',need)]))
write('deeds',deeds); print([d['title'] for d in deeds if len(d.get('facts',[]))<2],deeds[0])
print('\n'.join(WARN))
