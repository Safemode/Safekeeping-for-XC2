"""Builds maps.json: where collection points, landmarks, treasure and the rest are on each map.

The game tables have no positions, so those come from FrontierNav. What a point is, gives or needs still
comes from the tables and the finished lists. The pictures behind the points are the PNG files in maps/ at the
top of the project, each named after its map on the site, and are saved as WebP in assets/maps. Also stores on
each entry which maps show it. Runs after links.py, on the finished files.
"""
from core import *
from navmap import *
DEST = sys.argv[1]
ART = os.path.join(DEST, '..', 'maps'); os.makedirs(ART, exist_ok=True)
SITE = 'https://frontiernav.net/wiki/xenoblade-chronicles-2/visualisations/maps/entities/'
SOURCE = 'https://frontiernav.net/files/user-content/xenoblade-chronicles-2/g-a1ZZ3Kay7BxbMajHKZ_w.2541471.json'
NAV = Nav(SOURCE, 'frontiernav.json'); near = NAV.near
def load(n): return json.load(open(os.path.join(DEST, n + '.json'), encoding='utf-8'))
def save(n, d):
    s = json.dumps(d, ensure_ascii=False, separators=(',', ':')); assert not re.search('[–—]', s), n
    open(os.path.join(DEST, n + '.json'), 'w', encoding='utf-8', newline='\n').write(s)
LISTS = {n: load(n) for n in ('locations', 'secret_areas', 'uniques', 'salvage', 'quests_side', 'quests_blade', 'quests_dlc', 'heart_to_hearts',
    'collection_points', 'collectibles', 'treasures', 'pouch_items', 'accessories', 'aux_cores', 'core_chips', 'misc_items', 'field_skills')}
BY_ID = {(n, x['id']): x for n, l in LISTS.items() for x in l}
BY_TITLE = {}
for n in ('quests_side', 'quests_blade', 'quests_dlc'):
    for x in LISTS[n]: BY_TITLE.setdefault(norm(x['title']), (n, x['id']))
UNIQUE = {norm(x['title']): ('uniques', x['id']) for x in LISTS['uniques']}
ITEMS = {}
for n in ('collectibles', 'treasures', 'pouch_items', 'accessories', 'aux_cores', 'core_chips', 'misc_items', 'field_skills'):
    for x in LISTS[n]: ITEMS.setdefault(x['title'], (n, x['id']))
ITEMS['Nopon Doubloon'] = next(('hidden', x['id']) for x in load('hidden') if x['title'].startswith('Nopon Doubloon '))
def known(n):
    """The name an entry has: Aux Cores leave out the rank, so "Damage Heal II" is under "Damage Heal"."""
    base = re.sub(r' [IV]+$', '', n); return n if n in ITEMS else base if ITEMS.get(base, ('',))[0] == 'aux_cores' else None
def rows(table, key):
    out = {}
    for m in MAPS + ['04a']:
        for r in T(f'common_gmk/ma{m}_FLD_{table}'): out[r[key]] = (m, r)
    return out
MARKS, BOXES, COLLECT = rows('LandmarkPop', 'name'), rows('TboxPop', 'name'), rows('CollectionPopList', 'ID')
SALVAGE = {r['name']: 'sal_' + r['ID'] for r in T('common_gmk/FLD_SalvagePointList')}

def when(cid):
    """When a condition list lets something appear, as far as the chapter goes."""
    n = scen(cid); return [f'From {CH[n]}' if n <= 10 else CH[n]] if n > 1 else []
def chest(x):
    m, r = BOXES[x['data']['game_name']]; lines = opens(r)
    quests = [q['data']['name'].replace(' (Quest)', '') for q in near(x, 'TreasurePoint-QUEST')]
    lines += [f'Only during "{q}"' for q in quests] or when(r['Condition'])
    rand = int(r['randitmPopMax'] or 0)
    for j in range(1, 9):
        n = clean(r.get(f'itm{j}ID', ''))
        if not ok(n): continue
        num, per = int(r[f'itm{j}Num'] or 1), int(r[f'itm{j}Per'] or 0)
        lines.append((f'{num}x ' if num > 1 else '') + n + (f': {per}%' if rand and 0 < per < 100 else ''))
    lo, hi = int(r['goldMin'] or 0), int(r['goldMax'] or 0)
    if hi and int(r['goldPopMax'] or 0): lines.append(f'{lo:,} G' if lo == hi else f'{lo:,}-{hi:,} G')
    return dict(k='treasure', s=lines)
def collect(x):
    m, r = COLLECT[x['data']['name'].split('#')[1]]; fs = clean(r['FSID']); got = {}
    for j in range(1, 5):
        n = clean(r.get(f'itm{j}ID', ''))
        if ok(n): got[n] = got.get(n, 0) + int(r[f'itm{j}Per'] or 0)
    lines = [f"{r['randitmPopMin']}-{r['randitmPopMax']} items a visit"] + (['At night only'] if r['POP_TIME'] == 'Nighttime' else []) + when(r['Condition'])
    return dict(k=fs.lower(), e=('collection_points', f'cp_{m}_{fs.lower()}'), s=lines + [f'{n}: {p}%' for n, p in sorted(got.items(), key=lambda g: -g[1])])
def place(x):
    r = MARKS.get(x['data']['game_name'], (0, None))[1]
    if not r or not ok(clean(r['MSGID'])): return None
    for n, p in (('secret_areas', 'sec_'), ('locations', 'lm_')):
        if (n, p + r['ID']) in BY_ID:
            kind = 'secret' if n == 'secret_areas' else 'travel' if BY_ID[n, p + r['ID']].get('tag') == 'Travel point' else 'place'
            return dict(k=kind, t=clean(r['MSGID']), e=(n, p + r['ID']))
    return dict(k='place', t=clean(r['MSGID']))
def tomb(x):
    names = [e['data']['name'].replace(' (Enemy)', '') for p in near(x, 'TombstonePoint-ENEMY_SPAWN_POINT') for s in near(p, 'EnemySpawnPoint-SPAWNS') for e in near(s, 'EnemySpawn-ENEMY')]
    e = next(UNIQUE[norm(n)] for n in names if norm(n) in UNIQUE); u = BY_ID[e]
    return dict(k='unique', t=u['title'], e=e, s=[f"Lv. {u['level']}"] if u.get('level') else [])
def salvage(x):
    e = ('salvage', SALVAGE.get(x['data']['game_name']))     # the leftovers are the same spots during a quest
    return dict(k='salvage', t=BY_ID[e]['name'], e=e) if e in BY_ID else None
def quest(x):
    e = BY_TITLE[norm(x['data']['name'].replace(' (Quest)', ''))]; return dict(k='quest', t=BY_ID[e]['title'], e=e)
def heart(x):
    e = ('heart_to_hearts', f"h2h_{x['data']['game_id']}"); return dict(k='heart', t=BY_ID[e]['title'], e=e)
MAKE = {'CollectionPoint': collect, 'Location': place, 'TreasurePoint': chest, 'TombstonePoint': tomb, 'SalvagePoint': salvage, 'Quest': quest,
    'HeartToHeart': heart, 'ClimbingPoint': lambda x: dict(k='climb')}
ORDER = ['travel', 'place', 'secret', 'treasure', 'unique', 'salvage', 'quest', 'heart', 'climb', 'agronomy', 'botany', 'entomology', 'forestry', 'ichthyology', 'mineralogy']

CROSSED = {'spirit-crucible-upper-level': 'spirit-crucible-bone-road', 'spirit-crucible-bone-road': 'spirit-crucible-upper-level'}     # the site has these two the wrong way round
def label(m, area, region):
    """The site's names say which "Upper Level" is meant in brackets. The region is left to the heading."""
    name, _, inner = m['data']['name'].rstrip(')').partition(' (')
    outer = inner or ('Titan Battleship' if area == 'Titan Battleship' else 'Torigoth' if area == 'Torigoth' else '')
    name = name.replace(' - ', ' ').replace('Goetius', 'Goetuis')
    return name if not outer or outer in region or name == outer or outer == 'Goldmouth' else f'{outer}, {name}'
maps, used, seen_on, skipped = [], {}, collections.defaultdict(collections.OrderedDict), collections.Counter()
for m in NAV.maps():
    code = m['data']['game_name']; region = ZONE[re.match(r'ma\d\da', code).group()]
    area = near(m, 'Map-AREA')[0]['data']['name']; points = []
    for f in near(m, 'MapFeature-MAP-Map'):
        target = near(f, 'MapFeature-MAP_TARGET')
        if not target: continue
        p = MAKE[target[0]['type']](target[0]) if target[0]['type'] in MAKE else None
        if p is None: skipped[target[0]['type']] += 1; continue
        points.append(point(f, p))
    thin_climbs(points)
    if not points: skipped['empty map'] += 1; continue
    points.sort(key=lambda p: (ORDER.index(p['k']), p.get('t', ''), p['y']))
    name = label(m, area, region)
    for p in points:
        here = set()
        if 'e' in p:
            c, i = p.pop('e'); p.update(c=c, i=i); here.add((c, i))
            for flag in ('dlc', 'ng', 'sw2'):
                if BY_ID[c, i].get(flag): p[flag] = True
        for s in p.get('s', []):
            for part in re.sub(r'^.+: needs ', '', s).split(', ') if ': needs ' in s else [re.sub(r'^\d+x |: \d+%$', '', s)]:
                n = re.sub(r' \d+$', '', part) if ': needs ' in s else part
                n = known(n)
                if n:
                    used[n] = ITEMS[n]
                    if ITEMS[n][0] not in ('field_skills', 'hidden'): here.add(ITEMS[n])
            q = re.match(r'Only during "(.+)"$', s)
            if q and norm(q.group(1)) in BY_TITLE: used[q.group(1)] = BY_TITLE[norm(q.group(1))]; here.add(used[q.group(1)])
        for e in here: seen_on[e].setdefault(code, [name, region, 0])[2] += 1
    maps.append({'id': code, 'name': name, 'region': region, 'url': SITE + m['id'], 'art': (m['id'], code), 'points': points})
for m, area in zip(maps, pictures([(CROSSED.get(m['art'][0], m['art'][0]), os.path.join(ART, m['art'][1] + '.webp')) for m in maps])): m['art'] = area
save('maps', {'links': [dict(n=n, c=c, i=i) for n, (c, i) in sorted(used.items())], 'maps': maps})

SHORT = {'Argentum Trade Guild': 'Argentum', 'Gormott Province': 'Gormott', 'Kingdom of Uraya': 'Uraya', 'Empire of Mor Ardain': 'Mor Ardain', 'Kingdom of Tantal': 'Tantal',
    'Leftherian Archipelago': 'Leftheria', 'Indoline Praetorium': 'Indol', 'Spirit Crucible Elpys': 'Elpys', 'First Low Orbit Station': 'Low Orbit Station', 'C.S.E.V. Maelstrom': 'Maelstrom'}
touched = collections.Counter()
for n, entries in LISTS.items():
    for x in entries:
        x.pop('maps', None); on = seen_on.get((n, x['id']))
        # Core Crystals turn up nearly everywhere, which is no help in finding one.
        if on and len(on) <= 20:
            x['maps'] = [dict(m=c, n=v[0] if SHORT.get(v[1], v[1]) in v[0] else f'{SHORT.get(v[1], v[1])}: {v[0]}', p=v[2]) for c, v in on.items()]; touched[n] += 1
    save(n, entries)
print('maps', len(maps), 'points', sum(len(m['points']) for m in maps), dict(collections.Counter(p['k'] for m in maps for p in m['points'])))
print('left out', dict(skipped)); print('entries with maps', dict(touched), 'most maps', max((len(v), k) for k, v in seen_on.items()))
