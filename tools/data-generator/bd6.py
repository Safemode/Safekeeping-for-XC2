"""Last step: derives the lists built from other lists and writes everything into the app's assets."""
import json, os, sys, re, collections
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
    s=re.sub(r'\(Cooking \((\w+)\)\)',r"(\1's cooking)",s)
    assert '\u2014' not in s and '\u2013' not in s, n
    open(os.path.join(DEST,n+'.json'),'w',encoding='utf-8',newline='\n').write(s); print(n,len(d))
for n in 'story quests_side quests_blade quests_dlc heart_to_hearts merc_missions uniques secret_areas hidden shops deeds accessories aux_cores core_chips pouch_items collectibles misc_items bestiary challenge_battles poppi_parts driver_arts charts driver_charts salvage combos'.split():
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
rb=[]
for b in blades:
    f=[['Weapon',f"{b['weapon']} ({ROLE[b['role']]})"]]
    f+=[['Stat bonus',b.get('stats')],['Defense',f"{b['pdef']}% physical, {b['edef']}% ether" if 'pdef' in b else None],['Aux Core slots',str(b.get('orbs') or '') or None],['Blade Arts',', '.join(b.get('arts',[]))]]
    f+=[[f'Special Lv. {i+1}',f'{s[0]}: {s[1]}'] for i,s in enumerate(b.get('specials',[]))]
    f+=[['Special Lv. 4',b.get('lv4')]]
    f+=[['Battle Skill',f'{s[0]}: {s[1]}'] for s in b.get('skills',[])]
    f+=[['Field Skills',', '.join(b.get('field',[]))],['Favorite types',', '.join(b.get('favTypes',[]))],['Favorite items',', '.join(b.get('favItems',[]))],['Quests',', '.join(quest_of.get(b['name'],[]))],['Heart-to-hearts',', '.join(talk_of.get(b['name'],[]))],['Merc Group name',b.get('merc')]]
    rb.append(dict(id=b['id'],title=b['name'],section=b['element'] if b['element']!='Any' else 'Any element',location=b['how'],detail=f"{b['weapon']}, {ROLE[b['role']]}",tag=None,facts=[x for x in f if x[1]],ng=b.get('ng'),dlc=b.get('dlc'),chart=b['id'] in charts))
order=['Light','Dark','Fire','Water','Wind','Ice','Electric','Earth','Any element']
rb.sort(key=lambda x:order.index(x['section']))
save('rare_blades',rb)
save('blade_info',[dict(id=b['id'],name=b['name'],element=b['element'],weapon=b['weapon'],role=ROLE[b['role']],ng=b.get('ng'),dlc=b.get('dlc')) for b in blades])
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
    rows.append(dict(id=idf(n),title=n,section='Element masteries' if ELEM else 'Other field skills',detail=(f"{len(v)} rare Blades, Lv. {sum(x[0] for x in v[:9])} "+('with the best nine' if len(v)>9 else 'between them')) if len(v)>1 else f"1 rare Blade, Lv. {v[0][0]}",facts=[[b['name'],f"Lv. {lv}, {b['element']} {b['weapon']}"+(', NG+' if b.get('ng') else '')+(', Expansion Pass' if b.get('dlc') else '')] for lv,b in v]))
rows.sort(key=lambda r:r['section']!='Element masteries'); save('field_skills',rows)
# Favorite pouch items for Drivers and Blades.
g=[]
for d in L('driver_favorites'): g.append(dict(id='gift_'+d['id'],title=d['name'],section='Drivers',location=', '.join(d['favTypes']),detail=', '.join(d['favItems'])))
for b in sorted(blades,key=lambda b:b['name']):
    if b.get('favTypes'): g.append(dict(id='gift_'+b['id'],title=b['name'],section='Rare Blades',location=', '.join(b['favTypes']),detail=', '.join(b['favItems']),ng=b.get('ng'),dlc=b.get('dlc')))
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
    if '@SEALS' in parts[0]: parts[0]=parts[0].replace(' @SEALS',''); facts=[[f'Ends in {k}',v] for k,v in seals.items()]
    guide.append(dict(id='guide_'+re.sub(r'[^a-z0-9]+','_',title.lower()).strip('_'),title=title,section=sec,tag=None if tag=='-' else tag,detail=parts[0],facts=facts,steps=steps))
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
