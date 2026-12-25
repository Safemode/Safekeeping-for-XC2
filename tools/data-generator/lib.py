import os,sys,json,re,pickle
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from fetch import table
C=os.path.join(os.environ['RAW'],'cache'); os.makedirs(C,exist_ok=True)
_m={}
def T(n):
    if '/' not in n: n='common/'+n
    if n in _m: return _m[n]
    p=os.path.join(C,n.replace('/','__')+'.pkl')
    if os.path.exists(p): d=pickle.load(open(p,'rb'))
    else:
        try: d=table(n)
        except Exception: d=[]
        pickle.dump(d,open(p,'wb'))
    _m[n]=d; return d
_i={}
def I(n):
    if n not in _i: _i[n]={r['ID']:r for r in T(n)}
    return _i[n]
def ref(row,k):
    h=row.get(k+'@')
    if not h: return None
    t,i=h.split('#'); t=t.replace('../','')
    return t.split('/')[-1] if not t.startswith('common_gmk') and not t.startswith('flags') else t, i
def slim(r): return {k:v for k,v in r.items() if not k.startswith('Referenced') and v not in('','0','False') and not k.startswith('Visible_') and not k.startswith('Invisible_')}
