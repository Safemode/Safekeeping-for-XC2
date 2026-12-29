"""Builds maps.json: where collection points, landmarks, treasure, shops, enemies and the rest are on each map.

The game tables have no positions, so those come from FrontierNav. What a point is, gives or needs still
comes from the tables and the finished lists. The pictures behind the points are the PNG files in maps/ at the
top of the project, each named after its map on the site, and are saved as WebP in assets/maps. Also stores on
each entry which maps show it. Runs after links.py, on the finished files.
"""
from core import *
from navmap import *
from linker import texts, unique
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
    'collection_points', 'shops', 'bestiary', 'collectibles', 'treasures', 'pouch_items', 'accessories', 'aux_cores', 'core_chips', 'misc_items', 'field_skills')}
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
    code = x['data']['game_name']; m, r = BOXES[code]; lines = opens(r)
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
    return dict(k='treasure', e=('chests', code.replace('tbox_', 'box_')), s=lines)
def collect(x):
    m, r = COLLECT[x['data']['name'].split('#')[1]]; fs = clean(r['FSID']); got = {}
    for j in range(1, 5):
        n = clean(r.get(f'itm{j}ID', ''))
        if ok(n): got[n] = got.get(n, 0) + int(r[f'itm{j}Per'] or 0)
    lines = [f"{r['randitmPopMin']}-{r['randitmPopMax']} items a visit"] + (['At night only (19:00-7:00)'] if r['POP_TIME'] == 'Nighttime' else []) + when(r['Condition'])
    return dict(k=fs.lower(), e=('collection_points', f'cp_{m}_{fs.lower()}'), s=lines + [f'{n}: {p}%' for n, p in sorted(got.items(), key=lambda g: -g[1])])
def place(x):
    r = MARKS.get(x['data']['game_name'], (0, None))[1]
    if not r or not ok(clean(r['MSGID'])): return None
    for n, p in (('secret_areas', 'sec_'), ('locations', 'lm_')):
        if (n, p + r['ID']) in BY_ID:
            kind = 'secret' if n == 'secret_areas' else 'travel' if BY_ID[n, p + r['ID']].get('tag') == 'Travel point' else 'place'
            return dict(k=kind, t=clean(r['MSGID']), e=(n, p + r['ID']))
    # The Ancient Ship can't be gone back to, so its landmarks have no entry to say what they are.
    landmark = any(k.endswith('__landmark') for k in x['data'].get('Location-CATEGORY', {}))
    return dict(k='travel' if landmark else 'place', t=clean(r['MSGID']))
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
SERVICES = {'Shop': 'shop', 'Exchange': 'exchange', 'AuxCoreShop': 'refinery', 'Inn': 'inn'}
SPOTS = gimmicks('MapGimmick')
def spot(x):
    """Something to work or clear on the way. Those that take a field skill are told apart from the rest."""
    r = SPOTS[str(x['data']['game_id'])]; need = opens(r); return dict(k='gate' if need else 'interest', t=clean(r['tgtMSG_ID']), s=need)
def shop(x):
    """The shop's own entry. Some shops change their stock as the story goes on, and share one."""
    kind = SERVICES[x['type']]; i = str(x['data']['game_id'])
    e = ('shops', 'shop_' + i)
    if e not in BY_ID:
        r = next(r for r in T('MNU_ShopList') if r['ID'] == i); code = near(near(x, f"MapFeature-MAP_TARGET-{x['type']}")[0], 'MapFeature-MAP')[0]['data']['game_name']
        zone = ZONE[re.match(r'ma\d\da', code).group()]
        e = next(('shops', s['id']) for s in LISTS['shops'] if s['section'] == zone and norm(s['title'].split(',')[0]) == norm(clean(r['Name'])))
    s = BY_ID[e]; return dict(k=kind, t=s['title'], e=e, s=[l.replace('Stay - ', 'A night: ') for l in s['steps']] if kind == 'inn' else [])
KEYS = {r['name']: r for m in MAPS + ['04a'] if os.path.exists(os.path.join(os.environ['RAW'], f'common_gmk__ma{m}_FLD_PreciousPopList.html')) for r in T(f'common_gmk/ma{m}_FLD_PreciousPopList')}
def quest_of(r):
    """The quest whose step a row waits for. Only a quest's first step has its title."""
    table, _, i = (r.get('QuestFlag@') or '#').split('/')[-1].partition('#')
    for back in range(40 if table else 0):
        title = clean(I(table).get(str(int(i) - back), {}).get('QuestTitle', ''))
        if ok(title): return BY_TITLE.get(norm(title))
def key(f, x):
    """A quest's own item, or a key the story asks for."""
    r = KEYS[f['data'].get('game_id') or f['data']['name'].split(' ')[0]]; n = clean(r['itmID']); e = quest_of(r)
    if not e:
        about = [q for q in BY_TITLE.values() if n in json.dumps(BY_ID[q], ensure_ascii=False)]; e = about[0] if len(about) == 1 else None
    return dict(k='quest', t=n, e=e, s=[f'Only during "{BY_ID[e]["title"]}"']) if e else dict(k='key', t=n)
POPS = {r['name']: r for m in MAPS + ['04a'] if os.path.exists(os.path.join(os.environ['RAW'], f'common_gmk__ma{m}_FLD_EnemyPop.html')) for r in T(f'common_gmk/ma{m}_FLD_EnemyPop')}
SKIES = {}
for r in T('FLD_maplist'): SKIES.setdefault(r['resource'], [{'Night incense': 'falling leaves', 'Cloud Sea mist': 'Ether mist'}.get(r[f'w{c}_type'], r[f'w{c}_type'].lower()) for c in 'abcd'])
def weather(r, area):
    """A bit for each of the area's four kinds of weather, and a fifth for when there is none of them."""
    bits = int(r['popWeather'] or 255); kinds = SKIES[area]
    here = [k for i, k in enumerate(kinds) if k and bits >> i & 1]; gone = sorted({k for k in kinds if k} - set(here))
    if not gone and bits & 16: return []
    if bits & 16: return ['Only in clear weather' if not here else f"Not in {' or '.join(gone)} weather"]
    return [f"Only in {' or '.join(sorted(set(here)))} weather"] if here else []
def chapters(r):
    """When in the story a row counts. The story ends at 10048."""
    lo, hi = int(r['ScenarioFlagMin'] or 0), int(r['ScenarioFlagMax'] or 0) or 10048; a, b = lo // 1000, hi // 1000
    if lo >= 10048: return ['After the story']
    if hi >= 10048: return [f'From Chapter {a}'] if a > 1 else []
    return [f'Only in Chapter {a}' if a == b else f'From Chapter {a} until Chapter {b}' if a > 1 else f'Until Chapter {b}']
TIMES = {'Nighttime': 'At night only (19:00-7:00)', 'Daytime': 'In the daytime only (7:00-19:00)', 'Morning': 'In the morning only (7:00-12:00)'}
# A step of a quest is 0 before it starts, 1 while it is on and 2 when it is done.
DURING = {('1', '2'): 'Once "{}" is under way', ('2', '2'): 'Once "{}" is under way', ('0', '0'): 'Until "{}" is under way', ('0', '1'): 'Until "{}" is under way'}
FOES = {norm(x['title']): ('bestiary', x['id']) for x in LISTS['bestiary']}
def enemy(f, x, area):
    r = POPS.get(f['data'].get('game_id') or f['data']['name'].split(' ')[0], {}); group = collections.OrderedDict()
    for s in near(x, 'EnemySpawnPoint-SPAWNS'):
        n = clean(near(s, 'EnemySpawn-ENEMY')[0]['data']['name'].replace(' (Enemy)', '')); slot = next((j for j in range(1, 5) if norm(clean(r.get(f'ene{j}ID', ''))) == norm(n)), 0)
        group.setdefault((n, s['data']['level']), [int(r.get(f'ene{slot}num') or 1), int(r.get(f'ene{slot}Per') or 100)])
    names = list(collections.OrderedDict.fromkeys(BY_ID[FOES[norm(n)]]['title'] if norm(n) in FOES else n for n, _ in group)); e = FOES.get(norm(names[0])) if len(names) == 1 else None
    if len(group) == 1:
        (_, lv), (num, per) = next(iter(group.items())); lines = [f'Lv. {lv}' + (f', {num} together' if num > 1 else '')] + ([f'There {per}% of the time'] if per < 100 else [])
    else: lines = [(f'{num}x ' if num > 1 else '') + f'{BY_ID[FOES[norm(n)]]["title"] if norm(n) in FOES else n}: Lv. {lv}' for (n, lv), (num, _) in group.items()]
    if r:
        q = quest_of(r); when_ = [DURING.get((r['QuestFlagMin'] or '0', r['QuestFlagMax'] or '0'), 'Only during "{}"').format(BY_ID[q]['title'])] if q else ['Only during a quest'] if r['QuestFlag'] not in ('', '0') else []
        when_ += chapters(r) + ([TIMES[r['POP_TIME']]] if r['POP_TIME'] in TIMES else []) + weather(r, area)
    else: when_ = []
    if x['data'].get('quest') and not when_: when_ = ['Only during a quest or the story']
    ranks = [BY_ID[FOES[norm(n)]].get('tag') for n in names if norm(n) in FOES]
    return dict(k='enemy', t=', '.join(names), e=e, s=lines + when_, r='boss' if 'Boss' in ranks else 'unique' if 'Unique' in ranks else None)
MAKE = {'CollectionPoint': collect, 'Location': place, 'TreasurePoint': chest, 'TombstonePoint': tomb, 'SalvagePoint': salvage, 'Quest': quest,
    'HeartToHeart': heart, 'ClimbingPoint': lambda x: dict(k='climb'), 'ElevatorPoint': lambda x: dict(k='elevator'),
    'InteractionPoint': spot, 'JumpPoint': leap, 'WarpPoint': leap, 'Shop': shop, 'Exchange': shop, 'AuxCoreShop': shop, 'Inn': shop}
ORDER = ['travel', 'place', 'shop', 'exchange', 'refinery', 'inn', 'secret', 'treasure', 'unique', 'salvage', 'quest', 'heart', 'key', 'gate', 'interest', 'climb', 'elevator', 'door', 'agronomy', 'botany', 'entomology', 'forestry', 'ichthyology', 'mineralogy', 'enemy']

CROSSED = {'spirit-crucible-upper-level': 'spirit-crucible-bone-road', 'spirit-crucible-bone-road': 'spirit-crucible-upper-level'}     # the site has these two the wrong way round
def label(m, area, region):
    """The site's names say which "Upper Level" is meant in brackets. The region is left to the heading."""
    name, _, inner = m['data']['name'].rstrip(')').partition(' (')
    outer = inner or ('Titan Battleship' if area == 'Titan Battleship' else 'Torigoth' if area == 'Torigoth' else '')
    name = name.replace(' - ', ' ').replace('Goetius', 'Goetuis')
    return name if not outer or outer in region or name == outer or outer == 'Goldmouth' else f'{outer}, {name}'
NEEDS = re.compile(r': needs |^Needs ')
LISTS['chests'] = []
maps, used, seen_on, skipped = [], {}, collections.defaultdict(collections.OrderedDict), collections.Counter()
for m in NAV.maps():
    code = m['data']['game_name']; region = ZONE[re.match(r'ma\d\da', code).group()]
    area = near(m, 'Map-AREA')[0]['data']['name']; points = []
    feats = [(f, (near(f, 'MapFeature-MAP_TARGET') or [None])[0]) for f in near(m, 'MapFeature-MAP-Map')]
    for f, target in feats:
        if not target or target['type'] == 'DoorPoint': continue
        p = key(f, target) if target['type'] == 'KeyItemPoint' else enemy(f, target, code[:5]) if target['type'] == 'EnemySpawnPoint' else MAKE[target['type']](target) if target['type'] in MAKE else None
        if p is None: skipped[target['type']] += 1; continue
        p = point(f, p)
        if p in points: continue     # one to the player, such as a stand whose stock the story changes
        points.append(p)
    points += [point(f, p) for f, p in doors(feats)]
    thin_climbs(points)
    if not points: skipped['empty map'] += 1; continue
    points.sort(key=lambda p: (ORDER.index(p['k']), p.get('t', ''), p['y']))
    name = label(m, area, region)
    for p in points:
        here = set()
        if 'e' in p:
            c, i = p.pop('e'); p.update(c=c, i=i); here.add((c, i))
            if c == 'chests' and (c, i) not in BY_ID: BY_ID[c, i] = chest_entry(i, p['s'] + (['Only in Chapter 1'] if region == 'Ancient Ship' else []), region, name); LISTS['chests'].append(BY_ID[c, i])
            for flag in ('dlc', 'ng', 'sw2'):
                if BY_ID[c, i].get(flag): p[flag] = True
        for s in p.get('s', []):
            for part in re.sub(r'^(.+: n|N)eeds ', '', s).split(', ') if NEEDS.search(s) else [re.sub(r'^\d+x |: \d+%$', '', s)]:
                n = re.sub(r' \d+$', '', part) if NEEDS.search(s) else part
                n = known(n)
                if n:
                    used[n] = ITEMS[n]
                    if ITEMS[n][0] != 'hidden': here.add(ITEMS[n])
            foe = re.match(r'(?:\d+x )?(.+): Lv\. \d+$', s)
            if foe and norm(foe.group(1)) in FOES:
                n = foe.group(1); assert used.get(n, FOES[norm(n)]) == FOES[norm(n)], n
                used[n] = FOES[norm(n)]; here.add(used[n])
            q = re.match(r'(?:Only during|Once|Until) "(.+)"(?: is under way)?$', s)
            if q and norm(q.group(1)) in BY_TITLE: used[q.group(1)] = BY_TITLE[norm(q.group(1))]; here.add(used[q.group(1)])
        for e in here: seen_on[e].setdefault(code, [name, region, 0])[2] += 1
    maps.append({'id': code, 'name': name, 'region': region, 'url': SITE + m['id'], 'art': (m['id'], code), 'points': points})
for m, area in zip(maps, pictures([(CROSSED.get(m['art'][0], m['art'][0]), os.path.join(ART, m['art'][1] + '.webp')) for m in maps])): m['art'] = area
name_chests(LISTS['chests'], maps, 'chests')
for x in LISTS['chests']:
    inside = [re.sub(r'^\d+x |: \d+%$', '', s) for s in x['steps']]; said = [x.get('detail', ''), *x['steps']]; quests = re.findall(r'"(.+?)"', x.get('detail', ''))
    skills = re.findall(r"([A-Z][A-Za-z' ]+?) \d+", x.get('detail', '').replace('Needs ', ''))
    links = unique([(known(n), *ITEMS[known(n)]) for n in inside + skills if known(n)] + [(q, *BY_TITLE[norm(q)]) for q in quests if norm(q) in BY_TITLE], x['id'], said)
    if links: x['links'] = links
save('maps', {'links': [dict(n=n, c=c, i=i) for n, (c, i) in sorted(used.items())], 'maps': maps})

SHORT = {'Argentum Trade Guild': 'Argentum', 'Gormott Province': 'Gormott', 'Kingdom of Uraya': 'Uraya', 'Empire of Mor Ardain': 'Mor Ardain', 'Kingdom of Tantal': 'Tantal',
    'Leftherian Archipelago': 'Leftheria', 'Indoline Praetorium': 'Indol', 'Spirit Crucible Elpys': 'Elpys', 'First Low Orbit Station': 'Low Orbit Station', 'C.S.E.V. Maelstrom': 'Maelstrom'}
touched = collections.Counter()
for n, entries in LISTS.items():
    for x in entries:
        x.pop('maps', None); on = seen_on.get((n, x['id']))
        # Core Crystals turn up nearly everywhere, which is no help in finding one.
        if on and (len(on) <= 20 or n == 'field_skills'):
            x['maps'] = [dict(m=c, n=v[0] if SHORT.get(v[1], v[1]) in v[0] else f'{SHORT.get(v[1], v[1])}: {v[0]}', p=v[2]) for c, v in on.items()]; touched[n] += 1
    save(n, entries)
# These say where in words, so their buttons lead to the places they name.
for n in ('story', 'hidden', 'quests_side', 'quests_blade', 'quests_dlc'):
    rows_ = LISTS.get(n) or load(n); touched[n + ' by name'] = place_spots(rows_, {k: LISTS[k] for k in ('locations', 'secret_areas')}, texts); save(n, rows_)
print('maps', len(maps), 'points', sum(len(m['points']) for m in maps), dict(collections.Counter(p['k'] for m in maps for p in m['points'])))
print('left out', dict(skipped)); print('entries with maps', dict(touched), 'most maps', max((len(v), k) for k, v in seen_on.items()))
