"""Adds the hours, tide or weather a quest step needs, from hand/step_times.txt, and puts hours to "daytime only".

bd1.py leaves the steps' keys in `keys`. This runs after links.py, which reads names off the bare steps.
"""
import json, os, re, sys
DEST = sys.argv[1]
WHEN = {'dawn': 'only at dawn, 5:00-7:00', 'morning': 'only in the morning, 7:00-12:00', 'day': 'only by day, 7:00-19:00',
        'afternoon': 'only in the afternoon, 16:00-19:00', 'night': 'only at night, 19:00-7:00', 'late': 'only late at night, 0:00-5:00',
        'high tide': 'only at high tide. Resting at an inn changes the tide', 'low tide': 'only at low tide. Resting at an inn changes the tide'}
HOURS = [(re.compile(r'\b([Dd]aytime only)\b'), r'\1 (7:00-19:00)'), (re.compile(r'\b([Nn]ighttime only)\b'), r'\1 (19:00-7:00)')]
TIMES = {}
with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'hand', 'step_times.txt'), encoding='utf-8') as f:
    for line in f:
        if line.strip() and line[0] != '#':
            key, when, *place = [p.strip() for p in line.split(' | ')]
            assert key not in TIMES, key
            TIMES[key] = ', '.join(place + [WHEN.get(when, when)])
for name in ('quests_side', 'quests_blade', 'quests_dlc'):
    path = os.path.join(DEST, name + '.json')
    with open(path, encoding='utf-8') as f: quests = json.load(f)
    for q in quests:
        for key, index, said in q.pop('keys', []):
            if key in TIMES:
                assert q['steps'][index] == said, (q['title'], said, q['steps'][index])
                q['steps'][index] += ' - ' + TIMES.pop(key)
        for fact in q.get('facts', []):
            for old, new in HOURS: fact[1] = old.sub(new, fact[1])
    with open(path, 'w', encoding='utf-8', newline='\n') as f: json.dump(quests, f, ensure_ascii=False, separators=(',', ':'))
assert not TIMES, f'steps that no quest has: {TIMES}'
