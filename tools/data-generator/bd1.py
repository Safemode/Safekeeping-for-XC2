import choices
from core import *
HAND={}
for l in open('hand/steps.txt',encoding='utf-8'):
    if '|' in l: k,v=l.rstrip('\n').split('|',1); HAND[k]=v
TIMED={l.split(' | ')[0] for l in open('hand/step_times.txt',encoding='utf-8') if l[0]!='#'}
# ---------- story
STEPS={}
for l in open('hand/story_steps.txt',encoding='utf-8'):
    if l[0]!='#' and l.count('|')>=2: c_,t_,v_=l.rstrip('\n').split('|',2); STEPS[(int(c_),t_)]=[x.strip() for x in v_.split(';;')]
story=[];ch=0;n_=0
for l in open('hand/story.txt',encoding='utf-8'):
    l=l.strip()
    if not l: continue
    p=l.split('|')
    if l[0]=='#': ch=int(p[0][1:]); n_=0; real=T('MNU_MsgEvthChapter')[ch-1]['name'].split(': ',1)[1]; head=('Chapter %d: '%ch if ch<10 else 'Final Chapter: ')+real; continue
    n_+=1
    boss=p[3] if len(p)>3 else ''
    z=[k for k in ZONE.values() if norm(k)==norm(p[1])]
    story.append(item(f'story_{ch:02d}_{n_:02d}',p[0],location=p[1],detail=p[2],section=head,tag='Boss' if boss else '',facts=[('Boss level',boss.replace('Boss Lv. ',''))] if boss else [],chapter=ch))
    if (ch,p[0]) in STEPS: story[-1]['steps']=STEPS.pop((ch,p[0]))
assert not STEPS,STEPS
write('story',story)
# ---------- quests
def reward(rid):
    r=I('FLD_QuestReward').get(rid); o=[]
    if not r: return o
    if r.get('Gold','0') not in('','0'): o.append(f"{int(r['Gold']):,} G")
    if r.get('EXP','0') not in('','0'): o.append(f"{int(r['EXP']):,} EXP")
    if r.get('Sp',r.get('SP','0')) not in('','0'): o.append(f"{int(r.get('Sp',r.get('SP'))):,} SP")
    for i in range(1,5):
        it=clean(r.get(f'ItemID{i}',''))
        if ok(it): o.append(n(r.get(f'ItemNumber{i}') or 1,it))
    return o
giver={}
for m,r in npcpop():
    q=r.get('QuestID@'); 
    if not q: continue
    qid=q.split('#')[1]
    if int(r.get('QuestFlagMin') or 0)==0:
        giver.setdefault(qid,(clean(r['NpcID']),ZONE['ma'+m],int(r.get('ScenarioFlagMin') or 0)))
SEC={}; cur=None
for r in sheet('A_quests'):
    if not r or not r[0]: continue
    if r[0] in('TRUE','FALSE'): SEC[norm(r[1].replace('Langauge','Language'))]=(cur,r)
    elif 'Quests' in r[0]: cur='dlc' if 'DLC' in r[0] else 'blade' if 'Blade' in r[0] else 'side'
qs,_=quests(); seen=set(); out={'side':[],'blade':[],'dlc':[]}; un=[]
BY={}; REWARDS={}
for q in qs:
    if q['id']=='2248' or q['title']=='Viltsbine Mercs': continue
    k=norm(q['title']); 
    if k in seen: continue
    seen.add(k)
    steps=[]; keys=[]  # The keys are for step_times.py.
    for key,auto,log in q['steps']:
        s=HAND.get(key) or auto
        if s is None:
            if log and (not steps): un.append((q['title'],key,log))
            elif log and log!=last: un.append((q['title'],key,log))
            last=log; continue
        last=log
        s=re.sub(r'^Collect 1x ','Collect ',s)
        for a,b in (('Argentum Trade Guild','Argentum'),('Gormott Province','Gormott'),('Kingdom of Uraya','Uraya'),('Empire of Mor Ardain','Mor Ardain'),('Kingdom of Tantal','Tantal'),('Leftherian Archipelago','Leftheria'),('Indoline Praetorium','Indol')): s=s.replace(a,b)
        s=re.sub(r"^Talk to (the )?(Agate's Mining|Ancient tablet|Bana's treasure trove|Blackboard|Dalnes Stone|Dead Imperial soldier|Dead Volff|Dead woman|Ellenora's corpse|Footprints|Green barrel|Hut door|Mysterious lance|Pupunin's den|Saffronia tree|Stone Statue|Watch Post|Wounded Saffronia|Fiercest Fire)",lambda m:'Check the '+m.group(2)[0].lower()+m.group(2)[1:] if m.group(2).split()[0] in('Ancient','Blackboard','Dead','Footprints','Green','Hut','Mysterious','Stone','Watch','Wounded') and 'Imperial' not in m.group(2) and 'Volff' not in m.group(2) else 'Check '+m.group(2),s)
        s=re.sub(r'^Talk to Dig up','Dig',s); s=s.replace("Check Ellenora's corpse",'Check on Ellenora')
        for a,b in (('Check the watch Post','Check the watch post'),('Check the stone Statue','Check the stone statue'),('Check Saffronia tree','Check the Saffronia tree'),('Check Dalnes','Check the Dalnes'),('Check Dead Volff','Check the dead Volff'),('Check Dead Imperial soldier','Check the dead imperial soldier'),("Check Agate's Mining","Mine with Agate")): s=s.replace(a,b)
        if steps and steps[-1]==s: continue
        steps.append(s); keys.append([key,len(steps)-1,s])
    cat,row=SEC.get(k,(None,None))
    g=giver.get(q['id'])
    rs=[]
    for x in q['rows']:
        for a in reward(x.get('RewardSetA@','#').split('#')[1]): 
            if a not in rs: rs.append(a)
    chapter=0
    if g and g[2]: chapter=g[2]//1000 if g[2]<10048 else 11
    if row is None:
        area=g[1] if g else ''; loc=''; who=g[0] if g and ok(g[0]) else ''; pre=''
        cat='story'; area={'The Race to Find Nia':'Gormott Province','Artificial Blade Parts 1':'Gormott Province','Artificial Blade Parts 2':'Gormott Province',"Umon's Ship":'Gormott Province',"Vandham's Last Wish":'Kingdom of Uraya','Stop, Thief!':'Gormott Province',"Lila's Location":'Empire of Mor Ardain','Bana the Schemer':'Empire of Mor Ardain'}.get(q['title'],area)
    else:
        area=row[2]; loc=row[3]; who=row[4]; pre=dash(row[5]).replace('completed" completed','completed')
    if cat=='dlc': who=''
    m=re.search(r'Chapter (\d+)',pre)
    if m and not chapter: chapter=int(m.group(1))
    if re.search(r'Main story completed',pre): chapter=11
    facts=[('Given by' if cat!='blade' else 'Blade',who),('Requires','' if re.fullmatch(r'Chapter \d+',pre) else pre),('Available from',CH.get(chapter,'')),('Rewards',', '.join(rs))]
    it=item('q_'+q['id'],q['title'],location=loc or area,section=area if cat!='blade' else '',facts=facts,steps=steps,chapter=chapter,dlc=cat=='dlc' or 'DLC Blade' in pre,tag={'story':'Story-linked'}.get(cat,''))
    if any(k_[0] in TIMED for k_ in keys): it['keys']=keys
    if cat=='blade': it['section']=who; it['location']=f'{loc}, {area}'; 
    REWARDS[it['id']]=(rs,[a for x in q['rows'] for a in reward(x.get('RewardSetB@','#').split('#')[1])])
    BY[k]=it; out['side' if cat=='story' else cat].append(it)
for k,(c,r) in SEC.items():
    if k not in BY: warn('quest not built',r[1])
zo=MAPNAMES
def zkey(i): 
    s=i.get('section',''); return zo.index(s) if s in zo else 50
for c in out: out[c].sort(key=(lambda i:(i.get('section',''),)) if c=='blade' else zkey)
for i in out['side']+out['dlc']:
    if i.get('section') not in zo: warn('quest section',i['title'],i.get('section'))
choices.add(choices.load('q_'),out['side']+out['blade']+out['dlc'],REWARDS.get)
write('quests_side',out['side']); write('quests_blade',out['blade']); write('quests_dlc',out['dlc'])
print('unresolved steps',len(un)); 
for u in un: print('  ',u)
print('no steps',[i['title'] for c in out.values() for i in c if not i.get('steps')])
# ---------- heart to hearts
kt={}
for r in T('common_gmk/FLD_KizunaTalk'):
    if r['ConditionID'] in('','0'): continue
    kt[norm(clean(r['Title']))]=r
ANSWERS={}
for l in open('hand/heart_answers.txt',encoding='utf-8'):
    if l[0]!='#' and '|' in l: k,t_,*a_=[x.strip() for x in l.split('|')]; ANSWERS[k]=(t_,[x.rsplit(' = ',1) for x in a_])
def answers(g):
    t_,a_=ANSWERS.pop(g['ID']); assert t_==clean(g['Title']),(t_,g['Title'])
    if not a_: return [('Answers','None to pick')]
    return [(f'Answer {i}: {say}','No Trust' if trust=='none' else 'Trust: '+re.sub(r' (\d+)(?=,|$)',r' +\1',trust)) for i,(say,trust) in enumerate(a_,1)]
NEEDS={}
for l in open('hand/heart_needs.txt',encoding='utf-8'):
    if l[0]!='#' and '|' in l: k,*n_=[x.strip() for x in l.split('|')]; NEEDS[k]=(n_+['','',''])[:3]
KEYSET={}
for r in T('CHR_Bl'): KEYSET.setdefault(r['KeyAchievement'],clean(r['Name']))
def conds(cid,kind):
    r=I('FLD_ConditionList').get(cid) or {}
    return [r[f'Condition{i}'] for i in range(1,9) if r.get(f'ConditionType{i}')==kind]
def there(g):
    """Who the talk needs in the party: a rare Blade's own talk names that Blade first, as its Driver has to be there."""
    pt=[I('FLD_ConditionPT')[c] for c in conds(g['EVCondition'],'Party')]
    return list(dict.fromkeys(clean(p['PCID1']) for p in sorted(pt,key=lambda p:p['Category']!='DriverInParty')))
def level(g):
    out=[]
    for a in conds(g['ConditionID'],'Achievement'):
        a=I('FLD_ConditionAchievement')[a]; out.append(f"{KEYSET[a['AchievementSetID']]} Affinity Lv. {a['Value']}")
    return out
h=[]
for r in sheet('A_h2h')[2:]:
    k={'jackofalltrades':'classofhisown','fivecenturiesofmemories':'fivecenturiesofmemory'}.get(norm(r[1]),norm(r[1])); g=kt.pop(k)
    needs,skills,ch_=NEEDS.pop(g['ID'],('','','')); c=scen(g['ConditionID']) or int(ch_ or 0); party=there(g)
    # The inn scene comes first only where its flag has to be set already. Elsewhere it is an extra.
    inn=any(I('FLD_ConditionFlag')[f]['FlagMin']=='1' for f in conds(g['ConditionID'],'Flag'))
    assert inn==('Sleep' in needs) or g['ID']=='42',(g['Title'],inn,needs)
    # A Blade from a Core Crystal who has to be there as well, and isn't in the conditions yet.
    also=[f'{p} in the party' for p in party if p not in CAST and p not in ' '.join(level(g)+[needs])]
    # The region alone would show some talks before everyone in them has joined.
    joined=max([JOINS.get(p,0) for p in party]+[0]); c=c or (joined if joined>REGION_CHAPTER[r[2]] else 0)
    place=r[3].replace('Colbalt','Cobalt').replace(':',': ')
    h.append(item('h2h_'+g['ID'],clean(g['Title']),location=place,section=r[2],detail='Needs '+', '.join(party) if party else 'Nobody in particular has to be there',facts=[('Before it appears',', '.join(level(g)+[needs]*bool(needs)+also)),('Field skills on the way',skills),('Available from',CH.get(c,''))]+answers(g),chapter=c,ng='New Game Plus' in r[5]))
assert not NEEDS,NEEDS
assert not ANSWERS,ANSWERS
print('h2h left over in tables',[clean(r['Title']) for r in kt.values()])
write('heart_to_hearts',h)
# ---------- merc missions
bm={}
for r in sheet('B_merc'):
    r=r+['']*10
    if r[1] and r[0] not in('Mission Name',): bm[norm(r[0])]=r
# The missions of the Expansion Pass quests, which came last. Most name such a quest as what unlocks them or are a step
# of one, but the table has no flag for it.
MERC_DLC=260
mm=[]; am={}; 
for r in sheet('A_merc')[2:]: am.setdefault(norm(r[1]),[]).append(r)
used=set(); dup={}
for r in T('FLD_MercenariesMission'):
    t=clean(r['QuestID'])
    if not ok(t): continue
    q=get(r,'QuestID'); hint=get(q,'HintsID') or {}
    z=clean(hint.get('ZoneID','')); k=norm(t); used.add(k)
    a=am.get(k); area=a[0][2] if a else (z if ok(z) else '')
    fs=[clean(hint.get(f'FSkillID{i}','')) for i in(1,2,3)]; fs=[f for f in fs if ok(f)]
    rw=reward(q.get('RewardSetA@','#').split('#')[1]); rep=reward(q.get('RewardSetB@','#').split('#')[1]) if r['Repeatable'] not in('','0') else []
    rs=I('FLD_QuestReward').get(q.get('RewardSetA@','#').split('#')[1],{})
    c=scen(r['AutoStart']); ct,_u=condtext(r['AutoStart'])
    b=bm.get(k); tm=''; need=''
    if b:
        p=b[1].split(':'); tm=(f'{int(p[0])} h ' if len(p)==3 and int(p[0] or 0) else '')+(f'{int(p[1])} min' if len(p)==3 and int(p[1] or 0) else '') if all(x.isdigit() for x in p) else ''
        need=re.sub(r'\s+',' ',b[3]).replace(' / ',', ').replace('Wisdeom','Wisdom').replace('91)','(1)')
    dup[k]=dup.get(k,0)+1
    ls=[x.strip() for x in q.get('ResultA','').split('\n') if x.strip()]; un_=''
    if ls and re.match(r'New ranges? available at',ls[0]): un_='New stock at '+', '.join(ls[1:])
    mm.append(item('mm_'+r['ID'],t,section=area,location=', '.join(fs) and 'Field skills: '+', '.join(fs),facts=[('Blades needed',need),('Time',tm.strip()),('Unlocked by','; '.join(dict.fromkeys(ct))),('Available from',CH.get(c,'')),('Merc points',rs.get('MercenariesPoint') if rs.get('MercenariesPoint')!='0' else ''),('First-time rewards',', '.join(rw)),('Repeat rewards',', '.join(rep)),('Unlocks',un_)],tag='' if r['Repeatable'] not in('','0') else 'One time',chapter=c,
        dlc=int(r['ID'])>=MERC_DLC))
print('merc sheet not in table',[v[0][1] for k,v in am.items() if k not in used]); print('merc not in sheet',[m['title'] for m in mm if norm(m['title']) not in am][:20]); print('merc dups',[k for k,v in dup.items() if v>1])
print('sections',{m.get('section') for m in mm})
mm.sort(key=lambda i:zo.index(i['section']) if i.get('section') in zo else 60)
write('merc_missions',mm)
print({clean(I('FLD_QuestListMercenaries')[r['QuestID@'].split('#')[1]].get('ResultA',''))[:40] for r in T('FLD_MercenariesMission') if r.get('QuestID@')})
print('\n'.join(WARN)); 
