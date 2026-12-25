import subprocess,sys,os,re,json,html,urllib.request,time
from html.parser import HTMLParser
sys.stdout.reconfigure(encoding='utf-8')
RAW=os.environ['RAW']; BASE='https://xenobladedata.github.io/xb2/bdat/'
class P(HTMLParser):
    def __init__(s):
        super().__init__(); s.rows=[];s.row=None;s.cell=None
    def handle_starttag(s,t,a):
        a=dict(a)
        if t=='tr': s.row=[]
        elif t in('td','th'): s.cell={'t':'','h':None,'th':t=='th'}
        elif t=='a' and s.cell is not None: s.cell['h']=a.get('href')
        elif t=='br' and s.cell is not None: s.cell['t']+='\n'
    def handle_endtag(s,t):
        if t=='tr' and s.row is not None: s.rows.append(s.row); s.row=None
        elif t in('td','th') and s.cell is not None:
            if s.row is not None: s.row.append(s.cell)
            s.cell=None
    def handle_data(s,d):
        if s.cell is not None: s.cell['t']+=d
def fetch(name):
    p=os.path.join(RAW,name.replace('/','__')+'.html')
    if not os.path.exists(p):
        subprocess.run(['curl','-sfL','-m','90','--retry','2','-o',p,BASE+name+'.html'],check=True); time.sleep(0.1)
    return open(p,encoding='utf-8').read()
def table(name):
    q=P(); q.feed(fetch(name)); rows=[r for r in q.rows if r]
    if not rows: return []
    hd=[c['t'].strip() for c in rows[0]]
    out=[]
    for r in rows[1:]:
        d={}
        for i,(h,c) in enumerate(zip(hd,r)):
            k=h if h not in d else f'{h}#{i}'
            d[k]=c['t'].strip()
            if c['h']: d[k+'@']=c['h'].replace('\\','/').replace('.html','')
        out.append(d)
    return out
if __name__=='__main__':
    for n in sys.argv[1:]:
        try:
            t=table(n); print('##',n,len(t)); 
            if t: x=t[len(t)//2]; print(json.dumps({k:v for k,v in x.items() if not k.startswith('Referenced') and v not in('','0')},ensure_ascii=False)[:1100])
        except Exception as e: print('##',n,'ERR',e)
