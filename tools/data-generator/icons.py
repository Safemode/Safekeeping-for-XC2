"""Gives every entry its icon and saves the pictures the app needs of them. Runs on the finished files.

The pictures come from maps/icons at the top of the project. They are trimmed, squared and saved as WebP in
res/drawable-nodpi. GameIcon.kt lists the same ids.
"""
from core import *
from navmap import PICTURES
from PIL import Image
DEST = sys.argv[1]
RES = os.environ.get('RES', os.path.join(DEST, '..', '..', 'res', 'drawable-nodpi')); os.makedirs(RES, exist_ok=True)
SOURCE = os.path.join(PICTURES, 'icons')

def named(folder, prefix, **other):
    names = {f[:-4]: prefix + '_' + f[:-4].replace('-', '_') for f in sorted(os.listdir(os.path.join(SOURCE, 'base', folder))) if f.endswith('.png') and not f.endswith('_thumbnail.png')}
    return {f'base/{folder}/{f}.png': other.get(i, i) for f, i in names.items()}
# White shapes, which the app draws in the color it needs.
PLAIN = {**named('accessory-types', 'acc', acc_other_accessory_type='acc_other'), **named('collectible-categories', 'col'), **named('pouch-item-categories', 'pouch'),
    **named('item-types', 'item', item_key_item_item_type='item_key'), 'base/enemy-types/normal.png': 'enemy', 'base/point-types/aux-core-shop.png': 'point_refinery',
    'base/point-types/exchange.png': 'point_exchange', 'base/point-types/inn.png': 'point_inn'}
# Finished pictures, drawn as they are. Where there are two sizes this is the larger one.
P = 'base/point-types/'; Z = 'base/location-categories/'
ART = {**named('weapon-types', 'weapon'), 'base/weapon-types/XC2_Bunnie_icon.webp': 'weapon_bunnie', Z + 'landmark.png': 'point_travel', Z + 'location-location-category.png': 'point_location', Z + 'secret-area.png': 'point_secret',
    P + 'climbing-point.png': 'point_climb', P + 'collection-point_thumbnail.png': 'point_collection', P + 'door-point.png': 'point_door', P + 'elevator-point.png': 'point_elevator',
    P + 'field-action_thumbnail.png': 'point_action', P + 'heart-to-heart_thumbnail.png': 'point_heart', P + 'new-quest_thumbnail.png': 'point_quest', P + 'point-of-interest.png': 'point_interest',
    P + 'quest-objective_thumbnail.png': 'point_objective', P + 'salvage-point_thumbnail.png': 'point_salvage', P + 'shop.png': 'point_shop', P + 'tombstone-point.png': 'point_tombstone',
    'torna/point-types/camp-point.png': 'point_camp'}
SIDE = 96
def draw(source, target, plain):
    im = Image.open(os.path.join(SOURCE, source)).convert('RGBA'); a = im.getchannel('A')
    im = im.crop(a.point(lambda v: 255 if v > 24 else 0).getbbox()); side = max(im.size)
    sheet = Image.new('RGBA', (side, side), (255, 255, 255, 0)); sheet.paste(im, ((side - im.width) // 2, (side - im.height) // 2))
    sheet = sheet.resize((SIDE, SIDE), Image.LANCZOS)
    if plain: a = sheet.getchannel('A'); sheet = Image.new('RGBA', sheet.size, (255, 255, 255, 255)); sheet.putalpha(a)
    sheet.save(target, lossless=True, method=6)
for table, plain in ((PLAIN, True), (ART, False)):
    for source, i in table.items(): draw(source, os.path.join(RES, f'icon_{i}.webp'), plain)
IDS = set(PLAIN.values()) | set(ART.values())

SECTION = {'Wood': 'col_tree', 'Idea boosters': 'item_booster', 'Core Crystals': 'item_core_crystal', 'Salvage cylinders': 'item_cylinder'}
def slug_(s): return re.sub(r'[^a-z]+', '_', s.lower()).strip('_')
def by_section(prefix): return lambda x: SECTION.get(x['section']) or f"{prefix}_{slug_(x['section'])}"
WEAR = dict(zip('0123456789', ['acc_shoes', 'acc_hat', 'acc_vest', 'acc_choker', 'acc_belt', 'acc_other', 'acc_gloves', 'acc_cube', 'acc_jewelry', 'acc_medal']))
WORN = {}
for r in T('ITM_PcEquip'): WORN.setdefault(clean(r['Name']), WEAR.get(r['Icon'], 'item_core_chip'))     # the last three are Torna's weapons
def weapon(name): i = 'weapon_' + slug_(name); return i if i in IDS else None
GATHER = {'Agronomy': 'col_vegetable', 'Botany': 'col_flower', 'Entomology': 'col_insect', 'Forestry': 'col_tree', 'Ichthyology': 'col_fish', 'Mineralogy': 'col_ore'}
def gather(x): return GATHER.get(x['title'].split(' ')[0]) or ('col_mechanical' if 'machine' in x['title'] else 'point_collection')
def load(n): return json.load(open(os.path.join(DEST, n + '.json'), encoding='utf-8'))
POUCH = {x['title']: by_section('pouch')(x) for n in ('pouch_items', 'torna_pouch_items') for x in load(n)}
def shop(x):
    """What a shop deals in: the kind of pouch item more than half of its stock is, or what its trade is."""
    title, kind = x['title'], x['location'].split(' - ')[0]
    if title.startswith('Traveling Bard'): return 'item_booster'
    if kind == 'Inn' or title.endswith(' Inn'): return 'point_inn'
    if kind == 'Aux core refining': return 'point_refinery'
    if title.startswith('Informant') or title == 'Golden Beast Info': return 'item_info_item'
    for words, icon in ((('Accessories', 'Jewelry'), 'acc_jewelry'), (('Smith', 'smith', 'Weapons'), 'item_core_chip'), (('Salvag', 'Cylinder'), 'item_cylinder'), (('Cookie', 'Flan'), 'pouch_desserts'), (('Vegetable',), 'pouch_vegetables')):
        if any(w in title for w in words): return icon
    stock = [re.split(r' - |: give ', s)[0] for s in x.get('steps', [])]; kinds = collections.Counter(POUCH[s] for s in stock if s in POUCH)
    if kinds and kinds.most_common(1)[0][1] * 2 > len(stock): return kinds.most_common(1)[0][0]
    return 'point_exchange' if kind == 'Exchange' or x.get('section') == 'Quest trades' else 'point_shop'
def always(i): return lambda x: i
LISTS = {'pouch_items': by_section('pouch'), 'collectibles': by_section('col'), 'accessories': lambda x: WORN[x['title']], 'misc_items': by_section('item'), 'aux_cores': always('item_aux_core'),
    'core_chips': always('item_core_chip'), 'treasures': always('item_treasure'), 'bestiary': always('enemy'), 'uniques': always('point_tombstone'), 'secret_areas': always('point_secret'),
    'locations': lambda x: {'Travel point': 'point_travel', 'Camp': 'point_camp', 'Secret area': 'point_secret'}.get(x.get('tag'), 'point_location'), 'heart_to_hearts': always('point_heart'),
    'quests': always('point_quest'), 'quests_side': always('point_quest'), 'quests_blade': always('point_quest'), 'quests_dlc': always('point_quest'), 'shops': shop, 'collection_points': gather,
    'rare_blades': lambda x: weapon(x.get('detail', '').split(', ')[0]), 'characters': lambda x: weapon(x.get('detail', '').split(', ')[0]), 'driver_arts': lambda x: weapon(x.get('location', ''))}
count = {}; plainest = []
for n in sorted(os.listdir(DEST)):
    n = n[:-5]; pick = LISTS.get(n.removeprefix('torna_'))
    if not pick: continue
    rows = load(n)
    for x in rows:
        x.pop('icon', None); i = pick(x)
        if i: assert i in IDS, (n, x['title'], i); x['icon'] = i
        if n == 'shops' and i in ('point_shop', 'point_exchange'): plainest.append(x['title'])
    count[n] = f"{sum('icon' in x for x in rows)}/{len(rows)}"
    open(os.path.join(DEST, n + '.json'), 'w', encoding='utf-8', newline='\n').write(json.dumps(rows, ensure_ascii=False, separators=(',', ':')))
SHOP = {x['title']: x['icon'] for x in load('shops')}; deeds = load('deeds')
for x in deeds:
    if x['title'] in SHOP: x['icon'] = SHOP[x['title']]
open(os.path.join(DEST, 'deeds.json'), 'w', encoding='utf-8', newline='\n').write(json.dumps(deeds, ensure_ascii=False, separators=(',', ':')))
print('icons', len(IDS), count, 'deeds without', [x['title'] for x in deeds if 'icon' not in x]); print('shops of no one kind', plainest)
