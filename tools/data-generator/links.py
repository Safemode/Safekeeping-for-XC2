"""Links the names an entry needs to the entries that explain them, so the app can open one from the other.

Runs last, on the finished files. A link is stored on the entry (or the chart node) as the name exactly as
the text has it, the list it is in and its id. The app underlines that name wherever the entry shows it.
"""
import collections, json, os, re, sys
from linker import Names, texts, unique
DEST = sys.argv[1]
def load(n): return json.load(open(os.path.join(DEST, n + '.json'), encoding='utf-8'))
def save(n, d):
    s = json.dumps(d, ensure_ascii=False, separators=(',', ':'))
    open(os.path.join(DEST, n + '.json'), 'w', encoding='utf-8', newline='\n').write(s)

QUESTS = ['quests_side', 'quests_blade', 'quests_dlc']
# What each kind of name may point at.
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
    'shop': ['shops'],
    'point': ['salvage'],
}
LISTS = {n: load(n) for n in dict.fromkeys(n for ns in KINDS.values() for n in ns)}
for x in LISTS['salvage']: x['title'] = x['name']
# Blades the story hands over need no looking up, and are named in half the quests.
STORY = {b['title'] for b in LISTS['rare_blades'] if b['location'].startswith('Story')}
NAMES = Names(KINDS, LISTS, skip=lambda kind, title: kind == 'blade' and title in STORY)
INDEX, scan, quoted, parts = NAMES.index, NAMES.scan, NAMES.quoted, NAMES.parts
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
    return ([x for t in re.findall(r'"([^"]+)" \(Merc Mission\)', text) for x in parts(t, 'mission')]
        + [x for t in re.findall(r'([^,]+) \(Heart-to-Heart\)', text) for x in parts(t, 'talk')]
        + [x for t in re.findall(r'([^,]+) \(Merc Mission\)', text) for x in parts(t, 'mission')]
        + [x for t in re.findall(r'([^,]+) \(information\)', text) for x in bought('Have ' + t.strip())]
        + scan(missions, 'quest', 'blade', 'skill'))

def facts(x, *labels): return [v for k, v in x.get('facts', []) if any(k.startswith(l) for l in labels)]
def quest(x):
    out = [l for s in x.get('steps', []) for l in step(s) + scan(s, 'skill')]
    out += [l for v in facts(x, 'Requires', 'Party needed', 'In the party') for l in requires(v)]
    for v in facts(x, 'Answer', 'Ending'):
        out += quoted(v, 'mission' if 'Merc Mission' in v else 'quest') + scan(re.sub(r'"[^"]+"', '""', v), 'item', 'skill', 'blade')
        out += [l for f in re.findall(r'\(from ([^)]+)\)', v) for l in parts(f, 'enemy')]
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
# The other direction: where an item comes from, and what an enemy, a quest or a shop gives.
def names(text):
    """The names in a list such as "Zalidor Guldo (Lv. 53, Land of Morytha), Elidor Parisax (Lv. 55) and 3 more", each with what is in its brackets."""
    text = re.sub(r' and \d+ more$', '', text)
    return [(re.sub(r'^\d+x ', '', n.strip()), note or '') for n, note in re.findall(r'([^,()]+(?:\([ivx]+\))?)(?: \(([^)]*)\))?(?:, |; |$)', text)]
def goods(text):
    """Items, Aux Cores, chips and Poppi parts. A rank at the end is not part of the entry's name."""
    out = []
    for p in text.split(', '):
        name = re.sub(r'^\d+x ', '', p.strip()); plain = re.sub(r' [IVX]+$', '', name)
        for n in dict.fromkeys((name, plain)):
            hit = next((INDEX[k][n.lower()] for k in ('item', 'core', 'part') if n.lower() in INDEX[k]), None)
            if hit: out.append((n, *hit)); break
    return out
FOES = collections.defaultdict(list)
for n in ('uniques', 'bestiary'):
    for x in LISTS[n]: FOES[x['title'].lower()].append((x.get('level'), n, x['id']))
def foes(text):
    out = []
    for name, note in names(text):
        level = re.search(r'Lv\. (\d+)', note); found = FOES.get(name.lower(), [])
        found = [f for f in found if level and f[0] == int(level.group(1))] or found
        if found: out.append((name, *found[0][1:]))
    return out
SOLD = collections.defaultdict(list)
for x in LISTS['shops']: SOLD[x['title'].lower()].append(x)
def shops(text):
    """Two shops can share a name, so the place beside it decides."""
    text = re.sub(r', during .*', '', text)
    return [(name, 'shops', next((x['id'] for x in SOLD[name.lower()] if note and note in x['section']), SOLD[name.lower()][0]['id'])) for name, note in names(text) if name.lower() in SOLD]
PEOPLE = {b['title'].lower(): b['id'] for b in LISTS['rare_blades']}
def people(text): return [(name, 'rare_blades', PEOPLE[name.lower()]) for name, _ in names(text) if name.lower() in PEOPLE]
def spots_in(text): return [(name, *INDEX['point'][name.lower()]) for name, _ in names(text) if name.lower() in INDEX['point']]
SOURCES = {'Shop': shops, 'Dropped by': foes, 'Drops': goods, 'Rewards': goods, 'First-time rewards': goods, 'Repeat rewards': goods, 'Favorite of': people, 'Affinity nodes': people, 'Salvage': spots_in,
    'Where': shops, 'Rare Blades with': people, 'Quest': lambda t: parts(t, 'quest'), 'Merc Mission': lambda t: parts(t, 'mission')}
def sources(x):
    out = [l for k, v in x.get('facts', []) for label, find in SOURCES.items() if k == label or k == label + 's' or label in ('Rewards', 'Rare Blades with') and k.startswith(label + ' ') for l in find(v)]
    if x.get('location', '').startswith('Best at '): out += spots_in(x['location'][8:])
    return out
def stock(x): return [l for s in x.get('steps', []) for l in goods(re.split(r' - |: ', s)[0])]
RULES = {
    'story': lambda x: [l for s in x.get('steps', []) for l in step(s)] + quoted(x.get('detail', '')),
    'quests_side': quest, 'quests_blade': quest, 'quests_dlc': quest,
    'heart_to_hearts': lambda x: scan(x.get('detail', ''), 'blade') + [l for v in facts(x, 'Before it appears', 'Field skills on the way') for l in quoted(v) + scan(v, 'blade', 'skill')],
    'merc_missions': lambda x: [l for v in facts(x, 'Unlocked by') for l in quoted(v) + scan(v, 'blade', 'skill')] + [l for v in facts(x, 'Blades needed') for l in scan(v.replace(' + ', ', '), 'blade', 'skill')],
    'challenge_battles': lambda x: [l for v in facts(x, 'Available', 'Opens in') for l in quoted(v, 'battle') + scan(v, 'enemy')],
    'deeds': lambda x: [l for v in facts(x, 'Unlocks its full stock') for l in scan(re.sub(r'([^,]+) \(Quest\)', '', v), 'mission') + parts(re.sub(r' \(Quest\)', '', v), 'quest')],
    'uniques': lambda x: scan(x.get('detail', ''), 'skill') + quoted(x.get('detail', '')) + [l for v in facts(x, 'Appears') for l in scan(v, 'enemy')],
    'collection_points': lambda x: [l for s in x['steps'] for l in parts(s.rsplit(': ', 1)[0], 'item')] + [l for v in facts(x, 'Field skill') for l in parts(v, 'skill')],
    'collectibles': lambda x: spots(x) + [l for v in facts(x, 'Dropped by') for l in parts(v, 'enemy')] + [l for v in facts(x, 'Merc Mission') for l in parts(v, 'mission')],
    'hidden': lambda x: scan(x.get('detail', ''), 'skill'), 'secret_areas': lambda x: scan(x.get('detail', ''), 'skill'),
    'aux_cores': lambda x: [l for v in facts(x, 'To refine') for p in v.split('; ') for l in parts(re.sub(r'^[IV]+: ', '', p), 'item')],
    'shops': shop, 'pouch_items': recipe, 'accessories': recipe, 'misc_items': recipe,
    'favorite_items': lambda x: scan(x.get('detail', ''), 'item'),
    'rare_blades': lambda x: [l for v in facts(x, 'Booster', 'Favorite items') for l in scan(v, 'item')] + [l for v in facts(x, 'Quests') for l in scan(v, 'quest')]
        + [l for v in facts(x, 'Heart-to-hearts') for l in parts(v, 'talk')] + quoted(x.get('location', '')) + scan(x.get('location', ''), 'item'),
    'dlc_gifts': lambda x: quoted(x.get('detail', '')),
    'combat_guide': lambda x: quoted(x.get('detail', '')) + [l for k, v in x.get('facts', []) for l in quoted(v) + (scan(v, 'item', 'core') if k == 'Resisted with' else [])],
}

total = collections.Counter()
GIVES = ['accessories', 'aux_cores', 'core_chips', 'misc_items', 'collectibles', 'pouch_items', 'treasures', 'poppi_parts', 'outfits', 'bestiary', 'uniques', 'quests_side', 'quests_blade', 'quests_dlc', 'merc_missions', 'rare_blades']
for n in dict.fromkeys([*RULES, *GIVES]):
    d = load(n); rule = RULES.get(n, lambda x: [])
    for x in d:
        links = unique(rule(x) + (sources(x) if n in GIVES else stock(x) if n == 'shops' else []), x['id'], texts(x))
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
