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
    x, y = flat(f); return {'k': p['k'], 'x': round(x, 1), 'y': round(y, 1), **{a: p[a] for a in ('t', 'e', 's') if p.get(a)}}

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
