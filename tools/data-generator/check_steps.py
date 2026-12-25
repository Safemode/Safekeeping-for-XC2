"""Every capitalised name in the story steps should exist in the finished data or the game's quest log."""
import re,glob,sys
A=sys.argv[1]
from quests import T,task
txt=' '.join(open(f,encoding='utf-8').read() for f in glob.glob(A+'/*.json') if 'story' not in f)
txt+=' '.join(v for r in T('FLD_QuestTask') for k,v in r.items() if k.startswith('TaskLog'))

for r in T('FLD_QuestTask'):
    for i in range(1,5):
        try: txt+=' '+(task(r,i) or '')
        except Exception: pass
txt=txt.replace('’',"'")
skip={'Go','Talk','Walk','Take','Look','Head','Enter','Search','Keep','Leave','Cross','Use','Finish','Return','Get','Follow','Find','Beat','Stock','Climb','Win','Meet','Chase','Check','Clear','Reach','Set','Explore','Destroy','Ride','Explore'}
for l in open('hand/story_steps.txt',encoding='utf-8'):
    if l[0]=='#': continue
    for st in l.rstrip().split('|')[2].split(';;'):
        for m in re.findall(r"[A-Z0-9][\wò']*(?:(?: (?:of|the|&|la|#1|to|Lv\.|2))* [A-Z#0-9][\wò']*)*",st):
            w=m.split(' ',1); m=(w[1] if len(w)>1 else '') if w[0] in skip else m
            for q in re.split(r' to | the ',' '+m):
                q=re.sub(r'^(the|to|\d+) ','',q.strip())
                if q and q.removesuffix("'s") not in txt: print('not in the data:',l.split('|')[1],'|',q)
