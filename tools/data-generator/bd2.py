from core import *
from charts import achtask
B=I('CHR_Bl')
CO={}
for l in open('hand/charts.txt',encoding='utf-8'):
    k,v=l.rstrip('\n').split('|',1); CO[k]=v
CAT={'25':'own {n} shop deeds','Insect':'Hold {n} insects','16':'Hold {n} Art pouch items','17':'Hold {n} Literature pouch items','12':'Hold {n} Seafood pouch items','11':'Hold {n} Meat pouch items'}
MAPSHORT=[('Argentum Trade Guild','Argentum'),('Gormott Province','Gormott'),('Kingdom of Uraya','Uraya'),('Empire of Mor Ardain','Mor Ardain'),('Kingdom of Tantal','Tantal'),('Leftherian Archipelago','Leftheria'),('Indoline Praetorium','Indol')]
UNC=[]
def req(k,i,sp,bl):
    log=clean(k[f'TaskLog{i}']); key=f"{k['ID']}.{i}"
    if key in CO: return CO[key],1
    m=re.search(r'Heart-to-Heart ["\'](.+?)["\'](?:[.,]| at|$)',log)
    if m and k[f'TaskType{i}']=='QuestCondition':
        inn=re.search(r"(?:at the inn in|Stay at the inn in|inn in) ([A-Z][A-Za-z ,]+?)(?: to| and|, then|\.|$)",log); c=re.search(r"at (Corr?inne's(?: House)?)",log)
        w=''
        if inn: w=f' (starts at the inn in {inn.group(1).strip(", ")})'
        elif c: w=" (starts at Corinne's House)"
        return f'Watch the heart-to-heart "{m.group(1)}"{w}',1
    m=re.search(r'Merc Mission "(.+?)"',log)
    if m and k[f'TaskType{i}']=='QuestCondition': return f'Finish the Merc Mission "{m.group(1)}"',1
    if k[f'TaskType{i}']=='Collect':
        r=get(k,f'TaskID{i}')
        if r and r.get('Category') in CAT and not ok(clean(r.get('ItemID',''))):
            c=int(r['Count']); s=CAT[r['Category']].format(n=c); s=s[0].upper()+s[1:]; return re.sub(r'^(Own 1 shop deed)s',r'\1',s),(c if c>1 else 1)
    t,c=achtask(k,i,bl,sp)
    if t is None: UNC.append((bl,key,log)); t='?'
    t=re.sub(r'Defeat (\d+) of: ([^,]+)$',r'Defeat \1x \2',t)
    t=re.sub(r'^Collect 1x ','Collect ',t)
    for a,b in MAPSHORT: t=t.replace(a,b)
    return t,c
def tiers(setid,sp,bl):
    st=I('FLD_AchievementSet').get(setid); out=[]
    if not st: return out
    for j in range(1,6):
        aid=st.get(f'AchievementID{j}')
        if not aid or aid not in I('FLD_AchievementList'): continue
        q=get(I('FLD_AchievementList')[aid],'Task'); rq=[];cnt=1
        if q:
            for x in chain('FLD_QuestListAchievement',q):
                k=I('FLD_QuestTaskAchievement').get(x['PurposeID'])
                if not k: continue
                for i in range(1,5):
                    if k[f'TaskType{i}']:
                        t,c=req(k,i,sp,bl)
                        if t in rq: continue
                        rq.append(t); cnt=c if len(rq)==1 else 1
        out.append((j,'; '.join(rq),cnt))
    return out
def sp_eff(a,lv):
    r=a.get(f'DmgMgn{lv}'); e=eref(a,f'Enhance{lv}'); o=[]
    if r not in(None,'','0'): o.append(f'{r}% damage')
    if e: o.append(e)
    return ', '.join(o)
KEEP=[str(i) for i in list(range(1001,1003))+list(range(1004,1012))+list(range(1014,1042))+list(range(1043,1051))+[1104,1105,1106,1107,1108,1109,1111]]
STAT=[('HpMaxRev','Max HP'),('StrengthRev','Strength'),('PowEtherRev','Ether'),('DexRev','Dexterity'),('AgilityRev','Agility'),('LuckRev','Luck')]
HOW={'Pyra':'Story, Chapter 1','Mythra':'Story, Chapter 4','Dromarch':'Story, joins with Nia in Chapter 2','Poppi α':'Story, Chapter 2','Poppi QT':'Story, Chapter 4','Poppi QTπ':'Quest "Powered-Up Poppi", after the heart-to-heart "Growing Up"','Roc':'Story, Chapter 4','Brighid':'Story, joins with Mòrag','Pandoria':'Story, joins with Zeke','Nia':'Story, Chapter 7','Aegaeon':'Story, Chapter 7','Wulfric':'Story, Chapter 4 (Beastly Core Crystal)','Kasandra':'Lucky Core Crystal, from the Greedy Monster at the Near Chansagh Wastes salvage point','Praxis':'Quest "Crystal Clear"','Theory':'Quest "Blade-Sharp Memory"','Vess':'Quest "Tranquility"','Sheba':'Inherited Core Crystal, sold in Torigoth','Herald':'Sealed Core Crystal, from Chapter 6: break the wall near the south exit of Theosoir (Superstrength, Earth Mastery) and make the offering','Mikhail':'New Game Plus: talk to him at Megaflote Base after Chapter 9','Poppibuster':'Quest "Shiny New Power"','Shulk':'Joins at the Land of Challenge. Usable elsewhere after "Dino Drama"','Fiora':'Joins at the Land of Challenge. Usable elsewhere after "Dino Drama"','Elma':'Challenge Battle "Otherworldly Fighter". Usable elsewhere after "Elma: Redux"','Corvin':'Divine Core Crystal','Crossette':'Ebullient Core Crystal','Dagas (awakened)':'Finish Dagas\'s quest "Lost Kingdom". His chart starts over and he gets new skills'}
NG={'Akhos','Patroka','Mikhail','Obrona','Perdido','Cressidus','Sever'}; DLC={'Poppibuster','Shulk','Fiora','Corvin','Crossette','Elma'}
sa={}
for r in sheet('A_blades'):
    if r[0] in('TRUE','FALSE'): sa[norm(r[1])]=r
blades=[];charts=[]; FAVLOC={}
for r in sheet('A_fav'):
    if len(r)>8 and r[6]: FAVLOC[norm(r[6])]=(r[7],r[8])
for i in KEEP:
    b=B[i]; nm=clean(b['Name']); nm='Dagas (awakened)' if i=='1050' else nm
    a=sa.get(norm(nm)); 
    if not a and i!='1050': warn('blade not in sheet',nm)
    sps=[get(b,f'BArts{j}') for j in(1,2,3)]; spn=[clean(x['Name']) if x else '' for x in sps]
    poppi=nm.startswith('Poppi') and nm!='Poppibuster'
    cols=[]
    def add(key,name,kind,ts,eff):
        if not ts or not name: 
            if ts and not name: warn('chart col without name',nm,key,ts[:1])
            return
        cols.append({'key':key,'name':dash(name),'kind':dash(kind),'nodes':[dict([('t',t)]+([('e',dash(eff(t,k+1)))] if eff(t,k+1) else [])+([('r',dash(rq))] if rq else [])+([('n',c)] if c>1 else [])) for k,(t,rq,c) in enumerate(ts)]})
    add('key','Affinity','Affinity',tiers(b['KeyAchievement'],spn,nm),lambda t,k:f'Opens ring {t} of the chart')
    for j in(1,2,3): 
        s=sps[j-1]
        if s: add(f'sp{j}',spn[j-1],f'Special {j}',tiers(b[f'ArtsAchievement{j}'],spn,nm),lambda t,k,s=s:sp_eff(s,k))
    for j in(1,2,3):
        s=get(b,f'BSkill{j}')
        if s: add(f'bs{j}',clean(s['Name']),'Battle Skill',tiers(b[f'SkillAchievement{j}'],spn,nm),lambda t,k,s=s:eref(s,f'Enhance{k}') or '')
    for j in(1,2,3):
        s=get(b,f'FSkill{j}')
        if s: add(f'fs{j}',clean(s['Name']),'Field Skill',tiers(b[f'FskillAchivement{j}'],spn,nm),lambda t,k,s=s:f"{clean(s['Name'])} Lv. {k}")
    st=[(l,int(b.get(c) or 0)) for c,l in STAT if b.get(c) not in(None,'','0')]
    how=HOW.get(nm) or ('Random, New Game Plus only' if nm in NG else 'Any Core Crystal (random)')
    role=I('ITM_PcWpnType')[b['WeaponType@'].split('#')[1]]['Role']
    fav=[clean(b.get('FavoriteCategory1','')),clean(b.get('FavoriteCategory2',''))]; fav=[f for f in fav if ok(f)]
    fi=[]
    for j in(1,2):
        x=clean(b.get(f'FavoriteItem{j}',''))
        if ok(x): 
            l=FAVLOC.get(norm(x)); fi.append(x+(f' ({l[1]})' if l and l[1] else ''))
    ex=get(b,'BartsEx'); 
    nar=[clean(b.get(f'NArts{j}','')) for j in(1,2,3)]
    skills=[]
    for j in(1,2,3):
        s=get(b,f'BSkill{j}')
        if s: skills.append([clean(s['Name']),merge([eref(s,f'Enhance{l}') for l in range(1,int(s.get('MaxLv') or 5)+1)])])
    if poppi: st=[]
    spl=[]
    for j,s in enumerate(sps):
        if s: 
            es=merge([eref(s,f'Enhance{l}') for l in range(1,6)]); spl.append([spn[j],', '.join(x for x in [f"{s['DmgMgn1']}-{s['DmgMgn5']}% damage" if s.get('DmgMgn5') not in(None,'','0') else '',s['ArtsType'].lower(),es] if x)])
    blades.append({k:v for k,v in dict(id='bl_'+i,name=dash(nm),element='Any' if poppi else b['Atr'],weapon=b['WeaponType'],role='Any' if poppi else role,gender=b.get('Gender',''),orbs=int(b.get('OrbNum') or 0),stats='' if not st else ', '.join(f'{l} +{v}%' for l,v in st),pdef=int(b.get('PArmor') or 0),edef=int(b.get('EArmor') or 0),how=how,merc=clean(b.get('MerceName','')),favTypes=fav,favItems=fi,arts=[x for x in nar if ok(x)],specials=spl,lv4=clean(ex['Name']) if ex else '',skills=skills,field=[clean(b.get(f'FSkill{j}','')) for j in(1,2,3) if ok(clean(b.get(f'FSkill{j}','')))],ng=nm in NG,dlc=nm in DLC).items() if v not in('',0,[],False)})
    charts.append({'id':'bl_'+i,'columns':cols})
    if len(cols)!=10: print('cols',nm,[(c['key'],c['name'],len(c['nodes'])) for c in cols])
print('unresolved chart',UNC)
write('blades',blades); write('charts',charts)
print(sum(len(c['nodes']) for x in charts for c in x['columns']),'nodes'); print({c['name'] for x in charts for c in x['columns'] if c['key'].startswith('fs')})
miss=[(x['id'],c['name'],n_['t']) for x in charts for c in x['columns'] for n_ in c['nodes'] if not n_.get('e')]; print('nodes w/o effect',len(miss),miss[:30])
for k in sa: 
    if not any(norm(b['name'])==k for b in blades): warn('sheet blade missing',k)
    else:
        b=[b for b in blades if norm(b['name'])==k][0]; r=sa[k]
        if b['weapon']!=r[4] or b['element']!=r[5]: print('  differs',r[1],b['weapon'],b['element'],r[4],r[5])
        s=re.match(r'(.*) (\d+)%',r[3]); 
        if s and f'{s.group(1)} +{s.group(2)}%'.lower() != b.get('stats','').lower(): print('  stat',r[1],b.get('stats'),r[3])
# ---- drivers
drv=[]
for n_,(tb,nm) in enumerate([('01','Rex'),('02','Nia'),('05','Vandham'),('04','Tora'),('06','Mòrag'),('03','Zeke')]):
    sk=[]
    for r in T('BTL_Skill_Dr_Table'+tb):
        s=get(r,'SkillID')
        if not s or not ok(clean(s['Name'])): warn('driver skill',nm,r['ID']); continue
        sk.append(dict(id=f"{r['ID']}",name=dash(clean(s['Name'])),effect=eref(s,'Enhance') or '?',sp=int(r['NeedSp'] or 0),round=int(r['Round'] or 1),col=int(r['ColumnNum']),row=int(r['RowNum'])))
    drv.append(dict(id='dr_'+norm(nm),name=nm,skills=sk)); print(nm,len(sk),sum(x['sp'] for x in sk),{(x['round'],x['col']) for x in sk})
write('driver_charts',drv)
# ---- arts
RE={'Break':'Break','Topple':'Topple','Launch':'Launch','Smash':'Smash','Down':'Topple'}
arts=[];seen=set()
WD={x['weapon']:x['name'] for x in blades if x.get('ng')}
for r in T('BTL_Arts_Dr'):
    d=r['Driver']; nm=clean(r['Name'])
    if d not in('Rex','Nia','Vandham','Tora','Mòrag','Zeke') or not ok(nm) or not ok(r['WpnType']): continue
    k=(d,r['WpnType'],nm)
    if k in seen: continue
    seen.add(k)
    re_=[]
    for j in range(1,17):
        v=r.get(f'ReAct{j}','')
        if v and v not in('0',): 
            v=re.sub(r'Lv\d','',v)
            if v not in re_: re_.append(v)
    dm=[r.get(f'DmgMgn{j}') for j in range(1,6)]; rc=[r.get(f'Recast{j}') for j in range(1,6)]
    ef=merge([eref(r,f'Enhance{j}') for j in range(1,6)])
    wp=sum(int(r.get(f'NeedWP{j}') or 0) for j in range(2,6))
    arts.append((d,r['WpnType'],nm,r['ArtsType'],r['RangeType'],re_,dm,rc,ef,wp,r.get('ArtsBuff',''),r['ID']))
print(len(arts),collections.Counter(a[0] for a in arts)); print({a[1] for a in arts}); print(collections.Counter(x for a in arts for x in a[5]),collections.Counter(a[4] for a in arts),collections.Counter(a[3] for a in arts),collections.Counter(a[10] for a in arts))
json.dump(arts,open('arts_tmp.json','w'))
print('\n'.join(WARN)); print(json.dumps(blades[14],ensure_ascii=False)); print(json.dumps(charts[14],ensure_ascii=False)[:1800]); print(arts[5],arts[60])
