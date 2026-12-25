"""Links the names an entry needs to the entries that explain them, so the app can open one from the other.

Runs last, on the finished files. A link is stored on the entry (or the chart node) as the name exactly as
the text has it, the list it is in and its id. The app underlines that name wherever the entry shows it.
"""
import collections, json, os, re, sys
DEST = sys.argv[1]
def load(n): return json.load(open(os.path.join(DEST, n + '.json'), encoding='utf-8'))
def save(n, d):
    s = json.dumps(d, ensure_ascii=False, separators=(',', ':'))
    open(os.path.join(DEST, n + '.json'), 'w', encoding='utf-8', newline='\n').write(s)

QUESTS = ['quests_side', 'quests_blade', 'quests_dlc']
# What each kind of name may point at. The first list that has the name wins.
KINDS = {
    'item': ['collectibles', 'treasures', 'pouch_items', 'accessories', 'core_chips', 'misc_items'],
    'enemy': ['uniques', 'bestiary'],
    'quest': QUESTS + ['merc_missions', 'challenge_battles', 'heart_to_hearts'],
    'mission': ['merc_missions'] + QUESTS,
    'battle': ['challenge_battles'],
    'talk': ['heart_to_hearts'],
    'blade': ['rare_blades'],
    'skill': ['field_skills'],
    'core': ['aux_cores'],
    'part': ['poppi_parts'],
}
LISTS = {n: load(n) for n in dict.fromkeys(n for ns in KINDS.values() for n in ns)}
# Blades the story hands over need no looking up, and are named in half the quests.
STORY = {b['title'] for b in LISTS['rare_blades'] if b['location'].startswith('Story')}
INDEX = {}
for kind, lists in KINDS.items():
    INDEX[kind] = {}
    for n in lists:
        for x in LISTS[n]:
            if kind == 'blade' and x['title'] in STORY: continue
            INDEX[kind].setdefault(x['title'].lower(), (n, x['id']))
FIND = {k: re.compile(r'(?<!\w)(' + '|'.join(map(re.escape, sorted(v, key=len, reverse=True))) + r')(?!\w)', re.I) for k, v in INDEX.items()}

def scan(text, *kinds, sentence=True):
    """Every known name in [text], leaving out one that is only part of a longer name ("Tirkin Turf").
    The word before it may still have a capital when it starts a [sentence]."""
    out = []
    for kind in kinds:
        for m in FIND[kind].finditer(text):
            if not m.group(1)[0].isupper() and not m.group(1)[0].isdigit(): continue
            before = re.search(r"(\S+) $", text[:m.start()]); after = text[m.end():]
            starts = sentence and before and re.search(r'(^|[.;:] )$', text[:before.start()])
            if before and before.group(1)[0].isupper() and not starts and before.group(1)[-1] not in ',;:.': continue
            if re.match(r" [A-Z]", after) and not re.match(r' (Blade Quest|Aux|Lv)', after): continue
            out.append((m.group(1), *INDEX[kind][m.group(1).lower()]))
    return out
# Things only a shop or an informant has, which are looked up in the shop that stocks them. Deeds have a list of their own.
STOCK = collections.defaultdict(list)
for x in load('shops'):
    for s in x.get('steps', []):
        if ': give ' not in s: STOCK[re.split(r' - (?=[\d,]+ G|after|unlocks|needs)', s)[0].lower()].append(x)
DEEDS = {f[1].lower(): x['id'] for x in load('deeds') for f in x['facts'] if f[0] == 'Deed'}
DOUBLOON = next(x['id'] for x in load('hidden') if x['title'].startswith('Nopon Doubloon '))
def bought(text):
    m = re.match(r'(?:Collect|Have) (?:\d+x )?(.+?)(?: in ([A-Z][a-z]+(?: [A-Z][a-z]+)?))?(?: for .+)?$', text)
    if not m: return []
    name, area = m.group(1), m.group(2) or ''
    if name.lower() == 'nopon doubloon': return [(name, 'hidden', DOUBLOON)]
    if name.lower() in DEEDS: return [(name, 'deeds', DEEDS[name.lower()])]
    if any(name.lower() in INDEX[k] for k in ('item', 'part')): return []
    shops = STOCK.get(name.lower(), [])
    return [(name, 'shops', x['id']) for x in sorted(shops, key=lambda x: area not in x['section'])[:1]]
def quoted(text, kind='quest'):
    return [(q, *INDEX[kind][q.lower()]) for q in re.findall(r'"([^"]+)"', text) if q.lower() in INDEX[kind]]
def parts(text, kind):
    """A comma separated list of whole names, some with a count in front."""
    out = []
    for p in text.split(', '):
        name = re.sub(r'^\d+x ', '', p.strip())
        if name.lower() in INDEX[kind]: out.append((name, *INDEX[kind][name.lower()]))
    return out
def step(text, items=True):
    """One objective: what to collect, what to beat and which quest or mission to finish."""
    out = quoted(text, 'mission' if 'Merc Mission' in text else 'talk' if 'heart-to-heart' in text else 'battle' if 'Challenge Battle' in text else 'quest')
    if items: out += scan(re.sub(r'"[^"]+"', '""', text), 'item')
    out += [x for t in text.split('; ') for x in bought(t)]
    if re.match(r'Collect ', text): out += scan(re.sub(r'(?<=\w) (I|II|III|IV|V)$', '', text), 'part')
    foe = re.match(r'(?:Defeat|Beat|Fight|Chase) (.+)', text)
    if foe: out += scan(re.sub(r'^\d+ of: ', '', foe.group(1)), 'enemy', sentence=False)
    out += [x for f in re.findall(r'\(from ([^)]+)\)', text) for x in parts(f, 'enemy')]
    return out
def requires(text):
    """The conditions of a quest, which name quests with and without quotes."""
    talks = re.sub(r'([^,]+) \(Heart-to-Heart\)', '', text); missions = re.sub(r'([^,]+) \(Merc Mission\)', '', talks)
    return ([x for t in re.findall(r'([^,]+) \(Heart-to-Heart\)', text) for x in parts(t, 'talk')]
        + [x for t in re.findall(r'([^,]+) \(Merc Mission\)', text) for x in parts(t, 'mission')]
        + [x for t in re.findall(r'([^,]+) \(information\)', text) for x in bought('Have ' + t.strip())]
        + scan(missions, 'quest', 'blade', 'skill'))

def facts(x, *labels): return [v for k, v in x.get('facts', []) if any(k.startswith(l) for l in labels)]
def quest(x):
    out = [l for s in x.get('steps', []) for l in step(s) + scan(s, 'skill')]
    out += [l for v in facts(x, 'Requires', 'Party needed', 'In the party') for l in requires(v)]
    return out + [l for v in facts(x, 'Blade') for l in scan(v.replace('/', ', '), 'blade')]
def shop(x):
    out = []
    for s in x.get('steps', []):
        give = re.search(r': give (.+?)(?: for .+| to raise .+)?$', s)
        if give: out += parts(give.group(1), 'item')
        out += quoted(s, 'mission' if 'Merc Mission' in s else 'quest')
    return out + [l for v in facts(x, 'Opens') for l in quoted(v, 'mission' if 'Merc Mission' in v else 'quest')]
def recipe(x): return [l for v in facts(x, 'Recipe') for l in parts(v, 'item')] + [l for v in facts(x, 'Shop', 'How to get') for l in quoted(v)]
POINTS = {(x['section'], x['title']): x['id'] for x in load('collection_points')}
def spots(x):
    """"Gormott: Forestry points (17), up to 40%" leads to the entry for that type of point in that region."""
    out = []
    for v in facts(x, 'Collection points'):
        for area, kind in re.findall(r'(?:^|; )(.+?): (.+? points)', v):
            found = [i for (region, title), i in POINTS.items() if title == kind and area in region]
            assert len(found) == 1, (area, kind, found)
            out.append((f'{area}: {kind}', 'collection_points', found[0]))
    return out
RULES = {
    'story': lambda x: [l for s in x.get('steps', []) for l in step(s)] + quoted(x.get('detail', '')),
    'quests_side': quest, 'quests_blade': quest, 'quests_dlc': quest,
    'heart_to_hearts': lambda x: scan(x.get('detail', ''), 'blade') + [l for v in facts(x, 'Before it appears') for l in quoted(v) + scan(v, 'blade', 'skill')],
    'merc_missions': lambda x: [l for v in facts(x, 'Unlocked by') for l in quoted(v)] + [l for v in facts(x, 'Blades needed') for l in scan(v.replace(' + ', ', '), 'blade', 'skill')],
    'challenge_battles': lambda x: [l for v in facts(x, 'Available', 'Opens in') for l in quoted(v, 'battle') + scan(v, 'enemy')],
    'deeds': lambda x: [l for v in facts(x, 'Unlocks its full stock') for l in scan(re.sub(r'([^,]+) \(Quest\)', '', v), 'mission') + parts(re.sub(r' \(Quest\)', '', v), 'quest')],
    'uniques': lambda x: scan(x.get('detail', ''), 'skill') + quoted(x.get('detail', '')) + [l for v in facts(x, 'Appears') for l in scan(v, 'enemy')],
    'collection_points': lambda x: [l for s in x['steps'] for l in parts(s.rsplit(': ', 1)[0], 'item')] + [l for v in facts(x, 'Field skill') for l in parts(v, 'skill')],
    'collectibles': lambda x: spots(x) + [l for v in facts(x, 'Dropped by') for l in parts(v, 'enemy')] + [l for v in facts(x, 'Merc Mission') for l in parts(v, 'mission')],
    'hidden': lambda x: scan(x.get('detail', ''), 'skill'), 'secret_areas': lambda x: scan(x.get('detail', ''), 'skill'),
    'shops': shop, 'pouch_items': recipe, 'accessories': recipe, 'misc_items': recipe,
    'favorite_items': lambda x: scan(x.get('detail', ''), 'item'),
    'rare_blades': lambda x: [l for v in facts(x, 'Favorite items') for l in scan(v, 'item')] + [l for v in facts(x, 'Quests') for l in scan(v, 'quest')]
        + [l for v in facts(x, 'Heart-to-hearts') for l in parts(v, 'talk')] + quoted(x.get('location', '')) + scan(x.get('location', ''), 'item'),
    'dlc_gifts': lambda x: quoted(x.get('detail', '')),
    'combat_guide': lambda x: quoted(x.get('detail', '')) + [l for k, v in x.get('facts', []) for l in quoted(v) + (scan(v, 'item', 'core') if k == 'Resisted with' else [])],
}

def unique(links, own, texts):
    """One link per name, without the names that only ever stand inside a longer one, as the app would never show them."""
    seen = collections.OrderedDict()
    for name, n, i in links:
        if i != own: seen.setdefault(name, dict(n=name, c=n, i=i))
    if not seen: return []
    names = re.compile(r'(?<!\w)(' + '|'.join(map(re.escape, sorted(seen, key=len, reverse=True))) + r')(?!\w)')
    shown = {m for t in texts for m in names.findall(t)}
    return [l for name, l in seen.items() if name in shown]
total = collections.Counter()
for n, rule in RULES.items():
    d = load(n)
    for x in d:
        links = unique(rule(x), x['id'], [x.get('location', ''), x.get('detail', '')] + [f[1] for f in x.get('facts', [])] + x.get('steps', []))
        if links: x['links'] = links; total[n] += len(links)
    save(n, d)
charts = load('charts')
for c in charts:
    for col in c['columns']:
        for node in col['nodes']:
            r = node.get('r', '')
            links = unique(step(r, items=r.startswith('Collect') or ' in a pouch' in r), None, [r])
            if links: node['l'] = links; total['charts'] += len(links)
save('charts', charts)
print('links', sum(total.values()), dict(total))
