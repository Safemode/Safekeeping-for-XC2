"""Last step: derives the lists built from other lists and writes everything into the app's assets."""
import json, os, sys, re, collections
from quests import T, I, clean, get, INVITES
from core import IDEAS
S=os.path.dirname(os.path.abspath(__file__))
OUT=os.path.join(S,'out'); DEST=sys.argv[1]
L=lambda n: json.load(open(os.path.join(OUT,n+'.json'),encoding='utf-8'))
os.makedirs(DEST,exist_ok=True)
def save(n,d):
    # Drop empty values, so the files stay small and an absent field always means "nothing to show".
    if isinstance(d,list): d=[{k:v for k,v in x.items() if v not in (None,'',[],False)} if isinstance(x,dict) else x for x in d]
    # One unbroken run per section, in order of first appearance.
    if any(isinstance(x,dict) and 'section' in x for x in d):
        first={}
        for x in d: first.setdefault(x.get('section'),len(first))
        before=[x['id'] for x in d]; d.sort(key=lambda x:first[x.get('section')])
        if before!=[x['id'] for x in d]: print('  regrouped',n)
    s=json.dumps(d,ensure_ascii=False,separators=(',',':'))
    s=s.replace('Overkill 1 enemie ','Overkill 1 enemy ')
    s=re.sub(r'\(Cooking \((\w+)\)\)',r"(\1's cooking)",s)
    assert '\u2014' not in s and '\u2013' not in s, n
    open(os.path.join(DEST,n+'.json'),'w',encoding='utf-8',newline='\n').write(s); print(n,len(d))
for n in 'story quests_side quests_blade quests_dlc heart_to_hearts merc_missions uniques secret_areas hidden shops deeds accessories aux_cores core_chips pouch_items collectibles misc_items bestiary challenge_battles poppi_parts driver_arts charts driver_charts salvage combos outfits event_theater collection_points'.split():
    save(n,L(n))
# --- Cross references, built from the finished lists ---
import collections as _c
D={n:L(n) for n in 'quests_side quests_blade quests_dlc heart_to_hearts merc_missions uniques bestiary collectibles pouch_items poppi_parts'.split()}
QUESTS=[q for n in ('quests_side','quests_blade','quests_dlc') for q in D[n]]
BLADE={b['id']:b['name'] for b in L('blades')}
def targets(text,verb):
    """The things a requirement names: 'Defeat 5 of: A, B' and 'Defeat 5x A' and 'Defeat A' alike."""
    m=re.match(verb+r' (?:any )?(?:(\d+) of: |(\d+)x )?(.+)$',text)
    if not m: return []
    # A comma only separates names in the "of:" form; some names contain one.
    return [x.strip() for x in m.group(3).split(', ')] if m.group(1) else [m.group(3).strip()]
need=_c.defaultdict(lambda:_c.OrderedDict())   # name -> {label: [who]}
def add(name,label,who):
    l=need[name.lower()].setdefault(label,[])
    if who not in l: l.append(who)
for q in QUESTS:
    for s in q.get('steps',[]):
        for v in ('Defeat','Collect'):
            for t in targets(s,v): add(t,'Quests',q['title'])
for c in L('charts'):
    for col in c['columns']:
        for n in col['nodes']:
            r=n.get('r') or ''
            for t in targets(r,'Defeat')+targets(r,'Collect'): add(t,'Affinity nodes',f"{BLADE[c['id']]} ({col['name']}, ring {n['t']})")
            m=re.match(r'Use (?:(\d+)x )?(.+?) in a pouch',r)
            if m: add(re.sub('^any ','',m.group(2)),'Affinity nodes',f"{BLADE[c['id']]} ({col['name']}, ring {n['t']})")
# The few collectibles that only a monster has are never at a collection point, but a quest says which one.
carrier=_c.defaultdict(list)
for q in QUESTS:
    for s_ in q.get('steps',[]):
        m=re.match(r'Collect (?:\d+x )?(.+?) \(from (.+?)\)',s_)
        if m and m.group(2) not in carrier[m.group(1)]: carrier[m.group(1)].append(m.group(2))
    for k_,v_ in q.get('facts',[]):
        for it_,foe_ in re.findall(r"([A-Z][A-Za-z' ]+) \(from ([^)]+)\)",v_) if k_.startswith('Answer') else []:
            if foe_ not in carrier[it_]: carrier[it_].append(foe_)
for x in D['collectibles']:
    if x['title'] in carrier and not any(k in('Collection points','Salvage') for k,_ in x.get('facts',[])): x.setdefault('facts',[]).insert(0,['Dropped by',', '.join(carrier[x['title']])])
# Others come only from Merc Missions.
paid=_c.defaultdict(list)
for q in D['merc_missions']:
    for k,v in q.get('facts',[]):
        if k.endswith('rewards'):
            for r in v.split(', '):
                r=re.sub(r'^\d+x ','',r)
                if q['title'] not in paid[r]: paid[r].append(q['title'])
for x in D['collectibles']:
    if x['title'] in paid and not any(k in('Collection points','Salvage','Dropped by') for k,_ in x.get('facts',[])): x.setdefault('facts',[]).insert(0,['Merc Mission',', '.join(paid[x['title']])])
stat=_c.Counter()
def crop(l,k=8): return ', '.join(l[:k])+(f' and {len(l)-k} more' if len(l)>k else '')
for n in ('uniques','bestiary','collectibles','pouch_items'):
    for x in D[n]:
        for label,who in need.get(x['title'].lower(),{}).items():
            x.setdefault('facts',[]).append([label,crop(who)]); stat[n+' '+label]+=1
print(dict(stat))
for x in D['bestiary']:
    f=dict(x.get('facts',[])); bits=[x.get('detail','')]+([f['Element']] if f.get('Element') else [])+([f"weak to {f['Weak to']}"] if f.get('Weak to') else [])
    x['detail']=', '.join(b for b in bits if b)
for x in D['poppi_parts']:
    if ' / ' in x.get('detail',''): x['detail']='At its best: '+x['detail'].split(' / ')[-1]
# Recipes sit under the kitchen or workshop that makes them. Show them on the item as well.
recipe={}
for shop in L('shops'):
    if not shop['location'].startswith('Exchange'): continue
    for st in shop.get('steps',[]):
        m=re.match(r'(.+?): give (.+) for (.+)$',st)
        if m and m.group(3)==m.group(1): recipe.setdefault(m.group(1),[f"Recipe ({shop['title']})",m.group(2)])
others={n:L(n) for n in ('accessories','misc_items')}
made=[x for l in (D['pouch_items'],*others.values()) for x in l if x['title'] in recipe]
for x in made: x.setdefault('facts',[]).append(recipe[x['title']])
for n,l in others.items(): save(n,l)
print('recipes on items',len(made),'only in their shop',sorted(set(recipe)-{x['title'] for x in made}))
# Tiger! Tiger! chests: two rows of drops per stage, small chests then the big one at the bottom.
FROM8=lambda c:'Chapter 8 on' if c=='1486' else ('' if not c else 'before Chapter 8')
tiger=_c.defaultdict(lambda:_c.OrderedDict())
drops=I('MIN_TT_Tdef')
for b in T('MIN_TT_Tbox'):
    n=int(b['ID'] or 0)
    if n>9: continue
    for i in range(1,9):
        d=drops.get(b.get(f'tdef{i}',''))
        for j in range(1,20):
            name=clean((d or {}).get(f'item{j}','')) if d else ''
            if not name or name.isdigit(): continue
            m=re.match(r'(.+?)(?: (I|II|III|IV|V))?$',name)
            key=f"Stage {n//2+1}, {'big' if n%2 else 'small'} chest"
            tiger[m.group(1)].setdefault(key,_c.OrderedDict()).setdefault(FROM8(b[f'cond{i}']),[]).append(m.group(2) or '')
def tier(v): return '/'.join(sorted({t for t in v if t},key=['I','II','III','IV','V'].index))
found=set()
for q in D['poppi_parts']:
    for key,when in tiger.get(q['title'],{}).items():
        found.add(q['title']); q['facts'].append([f'Tiger! Tiger! {key}',', '.join(' '.join(z for z in (tier(v),f'({w})' if w else '') if z) for w,v in when.items()) or 'Yes'])
print('parts with a stage',len(found),'of',len(D['poppi_parts']),'not matched',sorted(set(tiger)-found)[:12])
# Which rare Blades bring the field skills a mission asks for.
have=_c.defaultdict(list)
for b in L('blades'):
    for s in b.get('field',[]): have[s].append(b['name'])
for x in D['merc_missions']:
    m=re.match(r'Field skills: (.+)',x.get('location',''))
    if m:
        for s in m.group(1).split(', '):
            if have.get(s): x['facts'].append([f'Rare Blades with {s}',', '.join(have[s])])
for n,d in D.items(): save(n,d)
quest_of=_c.defaultdict(list); talk_of=_c.defaultdict(list)
for q in D['quests_blade']: quest_of[q['section']].append(q['title'])
for h in D['heart_to_hearts']:
    m=re.search(r'Needs (.+)',h.get('detail',''))
    if m:
        for w in m.group(1).split(', '): talk_of[w].append(h['title'])
secret={x['id'].split('_')[1] for x in L('secret_areas')}
save('locations',[x for x in L('locations') if x['id'].split('_')[1] not in secret and x.get('tag')!='Secret area'])
blades=L('blades'); charts={c['id']:c for c in L('charts')}
ROLE={'ATK':'Attack','TNK':'Tank','HLR':'Healer','Any':'Any'}
HOW={'T-elos':'Any Core Crystal (random), once the story has been finished','Corvin':'Divine Core Crystal, from Sorinosori at Goldmouth Return Port','Crossette':'Ebullient Core Crystal, from Hurryscurry at the Bower Lounge in Argentum'}
# The odds before Core Crystal, Idea and Luck bonuses, in each of the five groups a save file can be in.
# A bug gives groups 2 to 5 the pity Blades meant for the group before, so nobody gets group 5's.
MEANT=[1,1,2,3,4]
odds={}; pity=collections.defaultdict(list)
for r in T('BLD_RareList'):
    p=[r[f'Prob{i}'] for i in range(1,6)]
    if len(set(p))==1:
        t=f'{p[0]}%'+(' (0.5% on Switch 2)' if r['Blade']=='KOS-MOS' else '')
    else: t=', '.join(f"{x}%"+(' (pity)' if r.get(f'Assure{MEANT[i]}')=='1' else '') for i,x in enumerate(p))
    odds[r['Blade']]=['Odds per crystal' if len(set(p))==1 else 'Odds by save group 1-5',t]
    for i in range(1,6):
        if r.get(f'Assure{MEANT[i-1]}')=='1': pity[i].append(r['Blade'])
RANDOM=('Any Core Crystal','Random')
rb=[]
for b in blades:
    b['how']=HOW.get(b['name'],b['how'])
    f=[['Weapon',f"{b['weapon']} ({ROLE[b['role']]})"]]
    f+=[['Stat bonus',b.get('stats')],['Defense',f"{b['pdef']}% physical, {b['edef']}% ether" if 'pdef' in b else None],['Aux Core slots',str(b.get('orbs') or '') or None],['Blade Arts',', '.join(b.get('arts',[]))]]
    f+=[[f'Special Lv. {i+1}',f'{s[0]}: {s[1]}'] for i,s in enumerate(b.get('specials',[]))]
    f+=[['Special Lv. 4',b.get('lv4')]]
    f+=[['Battle Skill',f'{s[0]}: {s[1]}'] for s in b.get('skills',[])]
    f+=[['Field Skills',', '.join(b.get('field',[]))],['Favorite types',', '.join(b.get('favTypes',[]))],['Favorite items',', '.join(b.get('favItems',[]))],['Quests',', '.join(quest_of.get(b['name'],[]))],['Heart-to-hearts',', '.join(talk_of.get(b['name'],[]))],['Merc Group name',b.get('merc')]]
    if b['how'].startswith(RANDOM) and b['name'] in odds: f[:0]=[odds[b['name']],['Booster',next(f'{i} Booster' for i,e in IDEAS.items() if b['element'] in e)]]
    rb.append(dict(id=b['id'],title=b['name'],section=b['element'] if b['element']!='Any' else 'Any element',location=b['how'],detail=f"{b['weapon']}, {ROLE[b['role']]}",tag=None,facts=[x for x in f if x[1]],ng=b.get('ng'),dlc=b.get('dlc'),sw2=b.get('sw2'),chart=b['id'] in charts))
order=['Light','Dark','Fire','Water','Wind','Ice','Electric','Earth','Any element']
rb.sort(key=lambda x:order.index(x['section']))
save('rare_blades',rb)
save('blade_info',[dict(id=b['id'],name=b['name'],element=b['element'],weapon=b['weapon'],role=ROLE[b['role']],ng=b.get('ng'),dlc=b.get('dlc'),sw2=b.get('sw2')) for b in blades])
# Field skills, with each Blade's top level read off its chart.
fs=collections.defaultdict(list)
for b in blades:
    for c in charts.get(b['id'],{}).get('columns',[]):
        if c['kind']=='Field Skill':
            lv=max(int(re.search(r'Lv\. (\d+)',n['e']).group(1)) for n in c['nodes'])
            fs[c['name']].append((lv,b))
names=sorted(fs)
idf=lambda s:'field_'+re.sub(r'[^a-z0-9]+','_',s.lower()).strip('_')
rows=[]
for n in names:
    v=sorted(fs[n],key=lambda x:(-x[0],x[1]['name']))
    ELEM=n.split()[0] in order and n.endswith(' Mastery')
    rows.append(dict(id=idf(n),title=n,section='Element masteries' if ELEM else 'Other field skills',detail=(f"{len(v)} rare Blades, Lv. {sum(x[0] for x in v[:9])} "+('with the best nine' if len(v)>9 else 'between them')) if len(v)>1 else f"1 rare Blade, Lv. {v[0][0]}",facts=[[b['name'],f"Lv. {lv}, {b['element']} {b['weapon']}"+(', NG+' if b.get('ng') else '')+(', Expansion Pass' if b.get('dlc') else '')+(', Switch 2' if b.get('sw2') else '')] for lv,b in v],sw2=all(b.get('sw2') for _,b in v)))
rows.sort(key=lambda r:r['section']!='Element masteries'); save('field_skills',rows)
# Favorite pouch items for Drivers and Blades.
g=[]
for d in L('driver_favorites'): g.append(dict(id='gift_'+d['id'],title=d['name'],section='Drivers',location=', '.join(d['favTypes']),detail=', '.join(d['favItems'])))
for b in sorted(blades,key=lambda b:b['name']):
    if b.get('favTypes'): g.append(dict(id='gift_'+b['id'],title=b['name'],section='Rare Blades',location=', '.join(b['favTypes']),detail=', '.join(b['favItems']),ng=b.get('ng'),dlc=b.get('dlc'),sw2=b.get('sw2')))
save('favorite_items',g)
# Salvage treasure, looked up the other way round: the best points for each item.
sal=L('salvage'); best=collections.defaultdict(list)
for p in sal:
    for v in p['variants']:
        per=collections.defaultdict(list)
        for c in v['cylinders']:
            for t,pc in c['treasure']: per[t].append((c['cylinder'],pc))
        for t,cs in per.items():
            best[t].append((max(x[1] for x in cs),p['name']+(f" ({v['label'].lower()})" if v['label'] else ''),p['area'],cs,p.get('dlc')))
tr=[]
for t in L('treasures'):
    b=sorted(best[t['name']],key=lambda x:-x[0]); assert b,t
    fmt=lambda x:f'{x:g}%'
    tr.append(dict(id=t['id'],title=t['name'],section=t['area'],tag=t['rarity'] if t['rarity']!='Common' else None,detail=f"Sells for {t['price']:,} G",location=f"Best at {b[0][1]}",facts=[[n,', '.join(f'{c} {fmt(x)}' for c,x in cs)+f'. {a}'] for _,n,a,cs,_ in b[:6]]))
save('treasures',tr)
guide=[]; seals=L('seals')
for i,line in enumerate(open(os.path.join(S,'hand','guide.txt'),encoding='utf-8').read().splitlines()[1:]):
    sec,title,tag,text=[x.strip() for x in line.split('|',3)]
    parts=[x.strip() for x in text.split(';;')]; facts=[p.split(' = ',1) for p in parts[1:] if ' = ' in p]; steps=[p[2:] for p in parts[1:] if p.startswith('> ')]
    if '@PITY' in parts[0]: parts[0]=parts[0].replace(' @PITY',''); facts+=[[f'Group {i}',', '.join(v)] for i,v in sorted(pity.items())]
    if '@SEALS' in parts[0]: parts[0]=parts[0].replace(' @SEALS',''); facts=[[f'Ends in {k}',v] for k,v in seals.items()]
    guide.append(dict(id='guide_'+re.sub(r'[^a-z0-9]+','_',title.lower()).strip('_'),title=title,section=sec,tag=None if tag=='-' else tag,detail=parts[0],facts=facts,steps=steps,sw2=sec=='Switch 2 Edition'))
save('combat_guide',guide)
save('seals',seals)
# A crystal that awakens one Blade is found where that Blade's entry says it is.
where={b['title']:b['location'] for b in json.load(open(os.path.join(DEST,'rare_blades.json'),encoding='utf-8'))}
crystals=L('misc_items')
for x in crystals:
    b=re.match('Awakens (.+)',x.get('detail',''))
    w=where.get(b.group(1),'') if b else ''
    w=re.sub(r' \(%s\)$'%re.escape(x['title']),'',w); w=re.sub('^%s, '%re.escape(x['title']),'',w)
    if w and w!=x['title']: x['facts']=[['How to get',w[0].upper()+w[1:]]]+x.get('facts',[])
save('misc_items',crystals)
# What the Expansion Pass hands out, one entry per gift.
gifts=_c.OrderedDict(); quest_titles={q['title'] for n in ('quests_side','quests_blade','quests_dlc') for q in L(n)}
EXTRA={'Nopon Summons':'Challenge Battles, at Olethro Ruins from Chapter 4','Nopon Summons, Pt. 2':'More Challenge Battles at Olethro Ruins','Nopon Invitation':'More outfits at the Noponstone Exchange','Nopon Invitation, Pt. 2':'Swimwear and other outfits at the Noponstone Exchange','Extra Game Options':'Extra game options in the settings menu','New Difficulty Levels':'Bringer of Chaos and Custom difficulty','A Boy of Two Swords':"Corvin's Core Crystal, from Sorinosori at Goldmouth Return Port",'A Firecracker of a Gal':"Crossette's Core Crystal, from Hurryscurry at the Bower Lounge in Argentum"}
def when(c):
    r=I('FLD_ConditionList').get(c) or {}
    for i in range(1,9):
        k=r.get(f'ConditionType{i}'); v=get(r,f'Condition{i}') if k else None
        if k=='Scenario' and v: return f"From Chapter {int(v['ScenarioMin'])//1000}"
        if k=='Quest' and v:
            q=I('FLD_QuestListNormal').get(v['QuestFlag1']) or {}
            t=clean(q.get('QuestTitle',''))
            if t: return f'After "{t}"'
    return ''
for r in T('MNU_DlcGift'):
    name=INVITES.get(r['item_id'],clean(r['item_id'])); n=int(r['value'])
    what={'2':f'{n:,} G','3':f'{n:,} ether crystals for Poppi'}.get(r['category'])
    if not what:
        if not name or name.isdigit(): continue
        what=EXTRA.get(name) or (f'Quest "{name}"' if name in quest_titles else f'{n}x {name}' if n>1 else name)
    gifts.setdefault((r['releasecount'],clean(r['title'])),dict(ids=[],what=[],when=when(r['condition'])))
    g_=gifts[(r['releasecount'],clean(r['title']))]; g_['ids'].append(r['ID']); g_['what'].append(what)
save('dlc_gifts',[dict(id='gift_dlc_'+g_['ids'][0],title=t,section='Quests and Blades' if any('Quest "' in w or 'Core Crystal, from' in w for w in g_['what']) else 'Features' if any(w in EXTRA.values() for w in g_['what']) else 'Items',location=g_['when'],detail=', '.join(g_['what']),dlc=True) for (rel,t),g_ in gifts.items()])
