from core import *
E_=I('BTL_Enhance')
STAT={ '19':'Put an item in a pouch','20':'Finish {n} Merc Missions','21':'Fall {n} peds from a height','22':'Talk to people {n} times','23':'Talk to {n} different people','24':'Speak to a Gormotti {n} times','26':'Speak to an Ardainian {n} times','28':'Speak to a Tantalese {n} times','29':'Speak to a Nopon {n} times','31':'Speak to women {n} times',
'1':'Finish {n} quests (total)','2':'Jump {n} times (total)','4':'Salvage {n} times (total)','5':'Get {n} collectibles (total)','6':'Collect {n} wood items','7':'Collect {n} flowers','8':'Collect {n} vegetables','9':'Collect {n} insects','10':'Collect {n} fish','11':'Collect {n} ore','13':'Collect {n} mechanical items','15':'Salvage {n} treasures',
'32':'Shop {n} times (total)','33':'Sell {n} items (total)','34':'Trade at an exchange {n} times','35':'Stay at an inn {n} times (total)','37':'Open {n} treasure troves (total)','38':'Awaken {n} Blades','40':'Awaken {n} female Blades','49':'Awaken {n} Blades (total)','50':'Awaken {n} Blades','51':'Find {n} landmarks (total)','52':'Find {n} areas (total)','53':'Find {n} secret areas (total)','54':'Earn {n} G','56':'Hold {n} G','57':'Spend {n} G in shops (total)','58':'Earn {n} G at exchanges','59':'Earn {n} G by selling items','60':'Walk {n} paces (total)','61':'Walk {n} paces','62':'Swim {n} strokes (total)','63':'Swim {n} strokes','64':'Finish {n} Merc Missions','65':'Collect {n} items at collection points (total)','66':'Collect {n} items at collection points','68':'Score {n} in Tiger! Tiger!','69':'Save {n} G in the Goldmouth Warehouse piggy bank','70':'Cook {n} dishes (total)','71':'Make {n} desserts (total)','72':'Make {n} dumplings in Torigoth (total)','73':'Weave {n} textiles (total)','74':'Craft {n} items with Icecraft at Goldmouth Warehouse (total)','75':'Watch {n} heart-to-hearts (total)','76':'Clear Tiger! Tiger! stage 4','77':'Clear Tiger! Tiger! stage 5',
'97':'Use {n} Blade Arts','98':'Use {n} Specials','99':'Land {n} finishing blows (total)','100':'Land {n} finishing blows','101':'Fight {n} battles (total)','102':'Fight {n} battles','104':'Fight {n} battles beside a female Blade','106':'Fight {n} battles beside a Greataxe Blade','107':'Fight {n} battles beside a Megalance Blade','109':'Fight {n} battles beside a Shield Hammer Blade','110':'Fight {n} battles beside a Chroma Katana Blade','113':'Fight {n} battles beside Pyra or Mythra','114':'Land {n} critical hits (total)','115':'Land {n} critical hits','117':'Take {n} critical hits','118':'Raise affinity in battle {n} times (total)','119':'Raise affinity in battle {n} times','121':'Take part in {n} Driver Combos','122':'Take part in {n} Driver Combo finishers (total)','123':'Take part in {n} Driver Combo finishers','125':'Take part in {n} Blade Combos','126':'Finish {n} Blade Combos (total)','127':'Finish {n} Blade Combos','128':'Use {n} Chain Attacks (total)','129':'Use {n} Chain Attacks','130':'Pass {n} battle button challenges (total)','131':'Pass {n} battle button challenges','132':'Revive allies {n} times','133':'Revive allies {n} times','134':'Pick up {n} HP Potions (total)','135':'Pick up {n} HP Potions','136':'Evade {n} attacks','137':'Evade {n} attacks','138':'Block {n} attacks','139':'Block {n} attacks','140':'Switch Blades in battle {n} times (total)','141':'Switch Blades in battle {n} times','142':'Deal {n} damage in total','143':'Deal {n} damage in total','144':'Take {n} damage in total','145':'Take {n} damage in total','147':'Deal {n} damage in one hit','148':'Heal {n} HP with Specials','149':'Heal {n} HP with Specials','150':'Attack from behind {n} times','155':'Overkill {n} enemies in Chain Attacks','156':'Collect {n} Ether Cubes in one Challenge Battle','157':'Collect {n} Ether Cubes in Challenge Battles (total)','158':'Finish {n} Challenge Battles','159':'Finish {n} Challenge Battles (total)'}
def fmt(x):
    try: return f'{int(x):,}'
    except: return x
def achtask(k,i,blade,sp):
    ty=k[f'TaskType{i}']; log=clean(k[f'TaskLog{i}'])
    if ty=='StatCount':
        a=I('FLD_Achievement').get(k[f'TaskID{i}']); s=a['StatsID']; c=int(a['Count'] or 1)
        if s in('93','94','95'):
            nm=sp[int(s)-93]; return f'Use {nm} {c:,} times',c
        m=re.search(r'Challenge Battle "([^"]+)"',log)
        if 160<=int(s)<=181 and m: return f'Finish the Challenge Battle "{m.group(1)}"',1
        t=STAT.get(s)
        if t:
            out=t.format(n=fmt(c)); 
            if c==1: out=re.sub(r'\b1 times\b','once',out); out=re.sub(r'\b1 ([a-zA-Z ]+?)s\b',r'1 \1',out,1)
            return out,(c if '{n}' in t and 'in one hit' not in t and 'Hold' not in t and 'Score' not in t and 'damage in total' not in t and ' G' not in t and 'peds' not in t and 'HP with' not in t and 'paces' not in t and 'strokes' not in t else 1)
        return None,1
    r=get(k,f'TaskID{i}'); t=task(k,i); c=1
    if r and ty in('Battle','Collect','UseItem'): 
        c=int(r.get('Count') or r.get('ItemNumber') or 1)
    return t,c
def blade_chart(b,un):
    cols=[]; sp=[]
    for i in(1,2,3):
        a=get(b,f'BArts{i}'); sp.append(clean(a['Name']) if a else f'Lv. {i} Special')
    def tiers(setid,maker):
        st=I('FLD_AchievementSet').get(setid); out=[]
        if not st: return out
        for j in range(1,6):
            aid=st.get(f'AchievementID{j}')
            if not aid or aid not in I('FLD_AchievementList'): continue
            q=get(I('FLD_AchievementList')[aid],'Task'); reqs=[];cnt=1
            if q:
                for x in chain('FLD_QuestListAchievement',q):
                    k=I('FLD_QuestTaskAchievement').get(x['PurposeID'])
                    if not k: continue
                    for i in range(1,5):
                        if k[f'TaskType{i}']:
                            t,c=achtask(k,i,b['Name'],sp)
                            if t is None: 
                                log=clean(k[f'TaskLog{i}']); un.append((clean(b['Name']),'A'+k['ID']+'.'+str(i),k[f'TaskType{i}'],log)); t='?A'+k['ID']+'.'+str(i)
                            reqs.append(t); cnt=c if len(reqs)==1 else 1
            out.append((j,reqs,cnt))
        return out
    col=[]
    col.append(('key',None,tiers(b['KeyAchievement'],None)))
    for i in(1,2,3): col.append((f'sp{i}',get(b,f'BArts{i}'),tiers(b[f'ArtsAchievement{i}'],None)))
    for i in(1,2,3): col.append((f'bs{i}',get(b,f'BSkill{i}'),tiers(b[f'SkillAchievement{i}'],None)))
    for i in(1,2,3): col.append((f'fs{i}',get(b,f'FSkill{i}'),tiers(b[f'FskillAchivement{i}'],None)))
    return col
# What a node needs, in full: the tables, then the hand-written lines for what they leave out.
CO={}
for l in open('hand/charts.txt',encoding='utf-8'):
    k,v=l.rstrip('\n').split('|',1); CO[k]=v
CAT={'25':'own {n} shop deeds','Insect':'Hold {n} insects','16':'Hold {n} Art pouch items','17':'Hold {n} Literature pouch items','12':'Hold {n} Seafood pouch items','11':'Hold {n} Meat pouch items'}
MAPSHORT=[('Argentum Trade Guild','Argentum'),('Gormott Province','Gormott'),('Kingdom of Uraya','Uraya'),('Empire of Mor Ardain','Mor Ardain'),('Kingdom of Tantal','Tantal'),('Leftherian Archipelago','Leftheria'),('Indoline Praetorium','Indol')]
UNC=[]
def req(k,i,sp,bl):
    log=clean(k[f'TaskLog{i}']); key=f"{k['ID']}.{i}"
    if key in CO: t,_,c=CO[key].partition('|'); return t,int(c or 1)     # with how many times, when a line ends in |15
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
if __name__=='__main__':
    un=[]; tot=0
    ids=[r['ID'] for r in T('CHR_Bl') if r['KeyAchievement'] not in('','0') and ok(clean(r['Name']))]
    print([(i,clean(I('CHR_Bl')[i]['Name']),I('CHR_Bl')[i]['Condition']) for i in ids])
    for i in ids:
        c=blade_chart(I('CHR_Bl')[i],un); tot+=sum(len(x[2]) for x in c)
    print(tot,len(un)); seen=set()
    c=blade_chart(I('CHR_Bl')['1018'],[]); 
    for x in c: print(x[0],x[1] and x[1]['Name'],x[2])
    for u in un:
        if u[1] in seen: continue
        seen.add(u[1]); print(u[1],u[0],u[2],'|',u[3])
