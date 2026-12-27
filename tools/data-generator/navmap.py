"""What the map steps share: FrontierNav's data, the pictures, and turning a map's features into points.

The game tables have no positions, so those come from FrontierNav (https://frontiernav.net). Its files hold
entities and the relationships between them, with positions stored as longitude and latitude.
"""
import json, math, os, re, subprocess
from concurrent.futures import ThreadPoolExecutor
from PIL import Image
from core import I, T, clean, ok

class Nav:
    """One game's data file, which the site's own maps page loads. The name changes with every edit there, so
    if [source] is gone, open that page and take the new name from the browser's network log."""
    def __init__(self, source, file):
        path = os.path.join(os.environ['RAW'], file)
        if not os.path.exists(path): subprocess.run(['curl', '-sfL', '--compressed', '-m', '90', '-o', path, source], check=True)
        nav = json.load(open(path, encoding='utf-8')); self.nodes, self.edges = nav['entities'], nav['relationships']

    def near(self, x, k):
        """The entities on the other side of [x]'s relationships of one kind."""
        out = []
        for i in x['data'].get(k) or {}:
            r = self.edges.get(i)
            if r: out.append(self.nodes[r['end'] if r['start'] == x['id'] else r['start']])
        return out

    def maps(self): return sorted((x for x in self.nodes.values() if x['type'] == 'Map'), key=lambda x: x['data'].get('menu_order', 0))

SIZE = 1000     # the site's square world, flattened from the longitude and latitude it stores
def flat(f):
    lon, lat = f['data']['geometry']['coordinates']; y = math.degrees(math.log(math.tan(math.pi / 4 + math.radians(lat) / 2)))
    return (lon + 180) / 360 * SIZE, (180 - y) / 360 * SIZE

def point(f, p):
    x, y = flat(f); return {'k': p['k'], 'x': round(x, 1), 'y': round(y, 1), **{a: p[a] for a in ('t', 'e', 's', 'r') if p.get(a)}}

def thin_climbs(points):
    """A ladder or vine is stored at its top and at its bottom, one on the other from above."""
    climbs = []
    for p in [p for p in points if p['k'] == 'climb']:
        if any(math.hypot(p['x'] - q['x'], p['y'] - q['y']) < 1.5 for q in climbs): points.remove(p)
        else: climbs.append(p)

PICTURES = os.environ.get('MAPS', os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'maps'))
PIXELS = 8_000_000      # about 32 MB once a phone has unpacked it
def picture(name, target):
    """Saves a map's picture without its empty margins, and says which part of the square world is left."""
    source = os.path.join(PICTURES, name + '_full.png')
    im = Image.open(source).convert('RGBA'); side = im.width; assert im.height == side, name
    box = im.getchannel('A').getbbox(); area = [round(v / side * SIZE, 2) for v in box]
    if os.path.exists(target) and os.path.getmtime(target) > os.path.getmtime(source): return area
    im = im.crop(box); shrink = min(1, math.sqrt(PIXELS / (im.width * im.height)))
    if shrink < 1: im = im.resize((round(im.width * shrink), round(im.height * shrink)), Image.LANCZOS)
    im.save(target, quality=88); return area
def pictures(pairs):
    with ThreadPoolExecutor(4) as pool: return list(pool.map(lambda p: picture(*p), pairs))

def opens(r):
    """The field skills a chest asks for."""
    out = []
    for k in ('FSID', 'FSID2'):
        s = I('FLD_FieldSkillSetting').get((r.get(k + '@') or '#').split('#')[1])
        need = [f"{clean(s[f'FieldSkillID{j}'])} {s[f'FieldSkillLevel{j}']}" for j in (1, 2) if ok(clean(s.get(f'FieldSkillID{j}', '')))] if s else []
        if s and any(int(s[f'FieldSkillLevel{j}'] or 0) > 20 for j in (1, 2)): continue     # one chest asks for a level nobody has
        if need: out.append(f"{clean(s['Name']) if ok(clean(s['Name'])) else 'Field skill'}: needs {', '.join(need)}")
    return out

def gimmicks(table): return {r['ID']: r for r in T(f'common_gmk/FLD_{table}')}
def spot_name(i):
    """What the game calls a door or a lever. The first name is only what an unnamed one falls back on."""
    n = clean(I('common_ms/fld_gmkname').get(i, {}).get('name', '')); return n if i != '1' and ok(n) else ''

def leap(x):
    """A place to jump or dive from, called what the field skill for it is called."""
    r = gimmicks('WarpGimmick' if x['type'] == 'WarpPoint' else 'JumpGimmick')[str(x['data']['game_id'])]; need = opens(r)
    if not need: return dict(k='gate', t=spot_name(r['tgtMSG_ID']))
    name, _, needs = need[0].partition(': '); return dict(k='gate', t=name, s=[needs[0].upper() + needs[1:]])

WORKED = ('controls', 'panel', 'Switchboard', 'lever', 'Valve')
def doors(feats):
    """A map's doors, given its (feature, target) pairs. One that only stands for the obstacle it is on, such as
    a stack of boxes, is left out, and so is the other half of a double door."""
    table, spots = gimmicks('DoorGimmick'), gimmicks('MapGimmick'); out = []
    at = {str(t['data']['game_id']): flat(f) for f, t in feats if t and t['type'] == 'InteractionPoint'}
    for f, t in feats:
        name = t['data'].get('game_name') if t else f['data'].get('game_id', '')
        if t and t['type'] != 'DoorPoint' or not t and '_door_' not in name: continue
        r = next((r for r in table.values() if r['name'] == name), None)
        if not r: continue     # the site has a few the game no longer uses
        here = flat(f); by = r['OP_gimmickID'] if r['OP_gimmickType'] == '1' else ''
        if by in at and math.dist(at[by], here) < 5 or any(math.dist(flat(o), here) < 2 for o, _ in out): continue
        with_ = spots[by]['tgtMSG_ID'] if by else ''; title = spot_name(r['tgtMSG_ID'])
        out.append((f, dict(k='door', t='' if title == 'Door' else title, s=[f'Opens with: {with_}'] if any(w in with_ for w in WORKED) else [])))
    return out

# What the first line of a chest can say about when it is there, as opposed to what is in it.
WHEN = re.compile(r'Only during|From Chapter|Only in|Until|After the story|At night|Once ')
def chest_entry(i, lines, region, name, dlc=False):
    """The list entry for a chest. Its title comes later, from what is near it."""
    needs = [s.split('needs ')[1] for s in lines if ': needs ' in s]; when = [s for s in lines if WHEN.match(s)]
    gold = [s for s in lines if s.endswith(' G')]; inside = [s for s in lines if s not in gold and s not in when and ': needs ' not in s]
    x = {'id': i, 'title': '', 'section': region, 'location': name, 'detail': '. '.join([f'Needs {n}' for n in needs] + when), 'tag': 'Field skill' if needs else '',
        'facts': [['Gold', gold[0]]] if gold else [], 'steps': inside or ['Gold only'], 'dlc': dlc}
    return {k: v for k, v in x.items() if v}
def name_chests(entries, maps, category):
    """Calls each chest after the nearest named place on its map, numbered from the closest one out."""
    near_ = {}
    for m in maps:
        marks = [p for p in m['points'] if p['k'] in ('travel', 'place', 'secret', 'camp') and p.get('t')]
        for p in m['points']:
            if p['k'] != 'treasure' or p.get('c') != category or p['i'] in near_: continue
            d, t = min(((math.hypot(p['x'] - q['x'], p['y'] - q['y']), q['t']) for q in marks), default=(0, m['name'])); near_[p['i']] = (m['region'], t, d)
    groups = {}
    for x in entries: r, t, d = near_[x['id']]; groups.setdefault((r, t), []).append((d, x['id'], x))
    for (r, t), group in groups.items():
        for n, (_, _, x) in enumerate(sorted(group, key=lambda g: g[:2]), 1): x['title'] = f'Near {t}' + (f' - {n}' if len(group) > 1 else '')
    order = {m['region']: j for j, m in reversed(list(enumerate(maps)))}
    entries.sort(key=lambda x: (order[x['section']], x['location'], [int(v) if v.isdigit() else v for v in re.split(r'(\d+)', x['title'])]))

def place_spots(entries, places, texts, limit=6):
    """Map buttons for the places an entry names, for one that is not on a map itself. They pick out the place."""
    from linker import Names
    by_name = {}
    for n, rows in places.items():
        for x in rows:
            if x.get('maps'): by_name.setdefault(x['title'].lower(), []).append((n, x))
    names = Names({'place': ['p']}, {'p': [{'title': t, 'id': t} for t in by_name]}); done = 0
    for x in entries:
        if x.get('maps'): continue
        said = texts(x); whole = ' '.join(said); spots = []
        for t in dict.fromkeys(m[0].lower() for s in said for m in names.scan(s, 'place')):
            hits = by_name[t]
            # Some rooms share a name, so the region has to settle it.
            if len(hits) > 1: hits = [h for h in hits if h[1]['section'] in whole or h[1]['section'] == x.get('section')]
            if len(hits) == 1: n, at = hits[0]; where, _, inner = at['maps'][0]['n'].partition(': '); spots.append(dict(m=at['maps'][0]['m'], n=f"{at['title']} ({where})" if inner and where not in at['title'] else at['title'], p=at['maps'][0]['p'], c=n, i=at['id']))
        if spots: x['maps'] = spots[:limit]; done += 1
    return done
