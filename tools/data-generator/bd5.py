from core import *
print([ (r['Name'],{k:clean(v) for k,v in r.items() if 'Fav' in k and not k.endswith('@')}) for r in T('CHR_Dr')][:8])
names={norm(clean(r['Name'])):clean(r['Name']) for r in T('ITM_FavoriteList') if ok(clean(r['Name']))}
import difflib
fd=[];cur=None
for r in sheet('A_fav')[2:]:
    if r[0].startswith('Blade'): break
    if r[0]: cur=dict(id='dr_'+norm(r[0]),name=r[0].replace('Morag','Mòrag'),favTypes=[r[2],r[4]],favItems=[]); fd.append(cur)
    k=norm(r[6]); k=k if k in names else (difflib.get_close_matches(k,names,1,.7) or [None])[0]
    if not k: warn('fav?',r[6]); continue
    if names[k]!=r[6]: print('fixed',r[6],'->',names[k])
    cur['favItems'].append(f'{names[k]} ({r[8]})')
for f in fd: f['favTypes']=[{'Meats':'Meat','Veggies':'Vegetables','Paintings':'Art'}.get(x,x) for x in f['favTypes']]
write('driver_favorites',fd)
# story boss check
en={}
for r in T('CHR_EnArrange'):
    nm=norm(clean(r['Name'])); en.setdefault(nm,set()).add(r['Lv'])
for s in json.load(open('out/story.json',encoding='utf-8')):
    if s.get('tag')=='Boss':
        lv=re.findall(r'\d+',s['facts'][0][1]); 
        for p in re.split(r', | and ',s['title']):
            k=norm(p); 
            if k not in en: print('boss name?',s['title'],'|',p,lv)
            elif not (set(lv)&en[k]): print('level?',s['title'],lv,sorted(en[k]))
print('\n'.join(WARN))
