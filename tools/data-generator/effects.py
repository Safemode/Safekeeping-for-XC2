from quests import *
PH={}
for l in open('hand/effects.txt',encoding='utf-8'):
    k,v=l.rstrip('\n').split('|',1); PH[k]=v
SP={'21':r'damage dealt to (.+?) by','22':r'felling (an? .+?) on attack','58':r'(?:Reduces|reduces) (\w+) damage','60':r'On Block, (\w+) ','61':r'On Block, (\w+) ','119':r'attack power of (.+?)-?\s?class','113':r'assigned to (\w)'}
bad=[]
def effect(eid):
    """my phrase for BTL_Enhance row id"""
    e=I('BTL_Enhance').get(eid)
    if not e: return None
    k=e.get('EnhanceEffect@'); k=k.split('#')[1] if k else e['EnhanceEffect']
    cap=clean(e.get('Caption','')); p=PH.get(k)
    if not p: return None
    nums=re.findall(r'(?<![A-Za-z])\d+(?:\.\d+)?',re.sub(r'\blv(\d)',r'lv \1',cap))
    def sub(m):
        g=m.group(1)
        if g in('S','B'):
            x=re.search(SP[k],cap,re.I); 
            if not x: bad.append((k,cap)); return '?'
            v=x.group(1); return v.lower() if k in('58','60','61') else v
        i=int(g)-1
        if i>=len(nums): bad.append((k,cap)); return '?'
        return nums[i]
    return re.sub(r'\{(\w)\}',sub,p)
def eref(r,k):
    h=r.get(k+'@'); return effect(h.split('#')[1]) if h and 'BTL_Enhance#' in h else None
def merge(vals):
    """combine per-level phrases: +10/12/15% """
    v=[x for x in vals if x]
    if not v: return ''
    rx=re.compile(r'\d+(?:\.\d+)?')
    if len({rx.sub('#',x) for x in v})>1: return ' / '.join(dict.fromkeys(v))
    cols=list(zip(*[rx.findall(x) for x in v])); it=iter(cols)
    def s(m):
        c=next(it); return c[0] if len(set(c))==1 else '/'.join(c)
    return rx.sub(s,v[0])
if __name__=='__main__':
    seen={}
    for r in T('BTL_Enhance'):
        c=clean(r.get('Caption','')); k=r.get('EnhanceEffect@','').split('#')[-1]
        x=effect(r['ID'])
        if x and k not in seen: seen[k]=1; print(k,'|',c,'|',x)
    print('BAD',len(bad),bad[:20])
