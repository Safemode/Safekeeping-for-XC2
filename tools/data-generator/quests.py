from lib import *
MAPS=['02a','03a','05a','07a','08a','10a','11a','13a','15a','16a','17a','18a','20a','21a']
ZONE={'ma02a':'Argentum Trade Guild','ma03a':'C.S.E.V. Maelstrom','ma04a':'Ancient Ship','ma05a':'Gormott Province','ma07a':'Kingdom of Uraya','ma08a':'Empire of Mor Ardain','ma10a':'Temperantia','ma11a':'Indoline Praetorium','ma13a':'Kingdom of Tantal','ma15a':'Leftherian Archipelago','ma16a':'Spirit Crucible Elpys','ma17a':'Cliffs of Morytha','ma18a':'Land of Morytha','ma20a':'World Tree','ma21a':'First Low Orbit Station'}
# Two key items newer than the tables, which only have their ids.
INVITES={'25542':'Nopon Invitation','25543':'Nopon Invitation, Pt. 2'}
jp=re.compile(r'[\u3040-\u30ff\u4e00-\u9fff]')
def clean(s): 
    s=(s or '').replace('\n',' ').replace('[ML:HomuriName ]','Mythra').replace('’',"'"); s=re.sub(r'\[[^\]]*\]','',s); return re.sub(r'\s+',' ',s).strip()
def ok(s): return bool(s) and not s.isdigit() and not jp.search(s)
def full(v):
    t,i=v.split('#'); t=t.replace('../',''); t=t if '/' in t else 'common/'+t
    return t,i
def get(row,k):
    v=row.get(k+'@'); 
    if not v: return None
    t,i=full(v)
    try: return I(t).get(i)
    except Exception: return None
def n(c,name): return f"{c}x {name}" if int(c or 1)>1 else name
def group(gid):
    g=I('FLD_EnemyGroup').get(gid); 
    return sorted({clean(g[k]) for k in g if re.match(r'EnemyID\d+$',k) and ok(clean(g[k]))}) if g else []
def condtext(cid):
    c=I('FLD_ConditionList').get(cid); out=[]; un=False
    if not c: return [],True
    for i in range(1,9):
        ty=c.get(f'ConditionType{i}'); 
        if not ty: continue
        r=get(c,f'Condition{i}')
        if r is None: un=True; continue
        if ty=='Quest' and ok(clean(r.get('QuestFlag1',''))): out.append(f'Finish "{clean(r["QuestFlag1"])}"')
        elif ty=='Idea' and r.get('TrustPoint') not in('','0',None): out.append(f'Reach {int(r["TrustPoint"]):,} trust')
        elif ty=='Item' and ok(clean(r['ItemID'])): out.append(f'Have {n(r["Number"],clean(r["ItemID"]))}')
        else: un=True
    return out,un
def task(t,i):
    ty=t[f'TaskType{i}']; r=get(t,f'TaskID{i}')
    if ty=='Mercenary': return None
    if r is None: return None
    m=clean(r.get('MapID','')); m=m if ok(m) else ''
    if ty=='Talk':
        p=clean(r['NpcID']); return f'Talk to {p}'+(f' in {m}' if m else '') if ok(p) else None
    if ty=='Battle':
        e=clean(r['EnemyID']); 
        if r.get('ReduceEnemyHP') not in('','0',None) and ok(e): return f'Fight {e}'
        if ok(e): return f'Defeat {n(r["Count"],e)}'
        g=group(r['EnemyGroupID']) if r.get('EnemyGroupID') else []
        if g: return f'Defeat {r["Count"]} of: '+', '.join(g[:6])+(' and others' if len(g)>6 else '')
        if ok(r.get('EnemySpeciesID','')): return f'Defeat {n(r["Count"],r["EnemySpeciesID"])}'
        return None
    if ty=='Collect':
        it=clean(r['ItemID']); 
        if not ok(it): return None
        s=f'Collect {n(r["Count"],it)}'; e=clean(r.get('EnemyID','')); p=clean(r.get('NpcID',''))
        if ok(e): s+=f' (from {e})'
        elif m: s+=f' in {m}'
        if ok(p): s+=f' for {p}'
        return s
    if ty=='UseItem':
        it=clean(r['ItemID']); b=clean(r.get('bladeID','')); what=it if ok(it) else ('any '+clean(r['Category']) if ok(clean(r['Category'])) else None)
        if not what: return None
        return f'Use {n(r["ItemNumber"],what)} in a pouch'+(f' with {b} engaged' if ok(b) else '')
    if ty=='ReachPlace':
        if r['Category']=='Landmark':
            l=get(r,'PlaceID'); nm=clean(l['MSGID']) if l else ''
            if ok(nm): return f'Go to {nm}, {m}'
        return None
    if ty=='QuestCondition':
        c=get(r,'ConditionID'); 
        o,un=condtext(r['ConditionID']); return '; '.join(o) if o and not un else None
    return None
def chain(t,r):
    I_=I(t); out=[r]; seen={r['ID']}
    while r['NextQuestA'] in I_ and r['NextQuestA'] not in seen:
        r=I_[r['NextQuestA']]; seen.add(r['ID']); out.append(r)
    return out
TT={'FLD_QuestList':'FLD_QuestTask','FLD_QuestListNormal':'FLD_QuestTaskNormal','FLD_QuestListBlade':'FLD_QuestTaskBlade','FLD_QuestListMini':'FLD_QuestTaskMini'}
def quests():
    names=set()
    import csv
    for r in csv.reader(open('sheets/A_quests.csv',encoding='utf-8')):
        if r and r[0] in('FALSE','TRUE'): names.add(r[1].lower().replace('langauge','language'))
    out=[]
    for t in ['FLD_QuestListNormal','FLD_QuestListMini','FLD_QuestListBlade']:
        for r in T(t):
            ti=clean(r['QuestTitle'])
            if not ok(ti): continue
            ch=chain(t,r); steps=[]; 
            for x in ch:
                k=I(TT[t]).get(x['PurposeID']); 
                if not k: continue
                for i in range(1,5):
                    if k[f'TaskType{i}']: steps.append((t[13:]+k['ID']+'.'+str(i),task(k,i),clean(k[f'TaskLog{i}'])))
            out.append(dict(table=t,id=r['ID'],title=ti,steps=steps,rows=ch,insheet=ti.lower() in names))
    # titles hidden behind JP placeholder text
    return out,names
if __name__=='__main__':
    q,names=quests(); have={x['title'].lower() for x in q}
    print('sheet names w/o table title:',sorted(names-have)); print('table titles not in sheet:',[ (x['id'],x['title']) for x in q if not x['insheet']])
    un=[(x['title'],s) for x in q for s in x['steps'] if s[1] is None]
    print(len(q),sum(len(x['steps']) for x in q),'unresolved',len(un))
    last=None
    for t,s in un:
        if t!=last: print('#',t); last=t
        print(' ',s[0],'|',s[2][:150])
