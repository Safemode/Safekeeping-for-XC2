"""Fills gaps the other steps leave: outfits, the Events Theater, the Traveling Bards, the Land of
Challenge shops, chapters for quests the tables don't date, and sources for items without one.

Runs after bd_sw2.py and before bd6.py, on the files in out/. What the tables don't say (who a bard
is standing next to, which quest opens a workshop, when some quests start) was looked up on the
Xeno Series Wiki and is written out here.
"""
from core import *
from effects import eref

L = lambda n: json.load(open(f'{OUT}/{n}.json', encoding='utf-8'))
D = {n: L(n) for n in ('shops', 'quests_side', 'quests_blade', 'quests_dlc', 'challenge_battles',
                       'accessories', 'aux_cores', 'core_chips', 'poppi_parts', 'misc_items', 'pouch_items', 'merc_missions')}


def one(name, title, **match):
    found = [x for x in D[name] if x['title'] == title and all(x.get(k) == v for k, v in match.items())]
    assert len(found) == 1, (name, title, len(found))
    return found[0]


def fact(entry, label, value, after=()):
    """Sets a fact, right behind the first of the [after] labels the entry has, or first of all."""
    facts = entry.setdefault('facts', [])
    for f in facts:
        if f[0] == label:
            f[1] = value
            return
    at = max((i + 1 for i, f in enumerate(facts) if f[0] in after), default=0 if after else len(facts))
    facts.insert(at, [label, value])


def trade(task):
    """(name, cost, what you get) of one exchange."""
    cost = [n(task.get(f'SetNumber{j}') or 1, clean(task.get(f'SetItem{j}', ''))) for j in range(1, 6)
            if ok(clean(task.get(f'SetItem{j}', '')))]
    reward = get(task, 'Reward') or {}
    got = [(reward[f'ItemID{j}@'].split('#'), n(reward.get(f'ItemNumber{j}') or 1, clean(reward[f'ItemID{j}'])))
           for j in range(1, 5) if ok(clean(reward.get(f'ItemID{j}', '')))]
    return dash(clean(task['Name'])), ', '.join(cost), got


# ---------- Noponstone Exchange: outfits, Skill RAM and Idea boosts
TASK = I('MNU_ShopChangeTask')
LAND = 'Land of Challenge'


def opens(row):
    needs = []
    for key in ('Condition', 'Condition2'):
        c = I('FLD_ConditionList').get(row.get(key))
        if not c:
            continue
        for i in range(1, 9):
            r = get(c, f'Condition{i}') if c.get(f'ConditionType{i}') else None
            if r and c[f'ConditionType{i}'] == 'Item':
                needs.append('the ' + INVITES[r['ItemID']])
            elif r and c[f'ConditionType{i}'] == 'Scenario':
                needs.append(f"Chapter {int(r['ScenarioMin']) // 1000}")
    return ' and '.join(needs)


IDEA = {'Brav.': 'Bravery', 'Truth': 'Truth', 'Comp.': 'Compassion', 'Just.': 'Justice'}
WHO = {('ITM_PcEquip', r['ID']): clean(I('CHR_Dr')[r['Driver']]['Name'])
       for r in T('ITM_PcEquip') if r.get('Driver') not in ('', '0', None)}
for table in ('ITM_OrbEquip', 'ITM_HanaAssist'):
    WHO.update({(table, r['ID']): clean(I('CHR_Bl')[r['Blade']]['Name'])
                for r in T(table) if r.get('Blade') not in ('', '0', None)})
SLOT = {'ITM_PcEquip': 'Accessory', 'ITM_OrbEquip': 'Aux Core', 'ITM_HanaAssist': 'Skill RAM'}
ORDER = ['Rex', 'Nia', 'Tora', 'Mòrag', 'Zeke', 'Pyra', 'Mythra', 'Dromarch', 'Nia (Blade)', 'Brighid',
         'Pandoria', 'Poppi α', 'Poppi QT', 'Poppi QTπ']
outfits, stock = [], []
by_id = {x['id']: x for l in D.values() for x in l}
for r in T('MNU_ShopChangeNopon'):
    name, cost, got = trade(TASK[r['TaskSet']])
    need = opens(r)
    if not got:
        idea = IDEA[name.split(': ')[1]]
        stock.append(f"{name}: give {cost} to raise Tora's {idea}" + (f' - needs {need}' if need else ''))
        continue
    (table, number), what = got[0]
    table = table.split('/')[-1]
    if (table, number) not in WHO:
        stock.append(f'{name}: give {cost} for {what}')
        tier = re.match(r'(.+?)(?: (?:I|II|III|IV|V))?$', what).group(1)
        fact(one('poppi_parts', tier), 'Noponstone Exchange', f'{what} for {cost}')
        continue
    who = WHO[(table, number)]
    if who == 'Nia' and table == 'ITM_OrbEquip':
        who = 'Nia (Blade)'
    row = I(table)[number]
    outfits.append(item(f'outfit_{r["ID"]}', name, section=who, location=cost, level=None,
                        detail=eref(row, 'Enhance1' if table == 'ITM_PcEquip' else 'Enhance'),
                        facts=[('Where', f'Noponstone Exchange, {LAND}'), ('Cost', cost),
                               ('Available', f'With {need}' if need else 'From the start'),
                               ('Worn as', SLOT[table])], dlc=True))
    entry = by_id.get({'ITM_OrbEquip': 'aux_', 'ITM_HanaAssist': 'pp_', 'ITM_PcEquip': 'acc_'}[table] + number)
    if entry:
        fact(entry, 'Noponstone Exchange', cost + (f', with {need}' if need else ''))
assert {o['section'] for o in outfits} <= set(ORDER), {o['section'] for o in outfits}
outfits.sort(key=lambda o: ORDER.index(o['section']))
write('outfits', outfits)

# ---------- Shops: Land of Challenge
swaps = [TASK[k[1]] for k in (ref(I('MNU_ShopChange')['116'], f'DefTaskSet{i}') for i in range(1, 9)) if k]
emporium = I('MNU_ShopNormal')['118']
price = lambda k: f"{clean(emporium[k])} - {int(get(emporium, k)['Price']):,} G"
# The missions whose contracts add to its stock.
LATER = {'Snowbaby Potato Salad': '"Sinking Storehouse?"', 'Glarna Stir-Fry': '"Ship Lane Lighting"',
         'Fish and Herb Broth': '"Cold Storage"', 'Snow Dumplings': '"Beat the Heat"',
         'Crispy Blendshake': 'finding all the Brothersisterpons'}
menu = [price(f'DefItem{i}') for i in range(1, 11) if ok(clean(emporium.get(f'DefItem{i}', '')))]
menu += [f"{clean(emporium[f'Addtem{i}'])} - after {LATER[clean(emporium[f'Addtem{i}'])]}"
         for i in range(1, 6) if ok(clean(emporium.get(f'Addtem{i}', '')))]
new = [
    item('shop_256', 'Noponstone Exchange', section=LAND, location="Exchange - Archsage's Orderly",
         steps=stock, facts=[('Outfits', f'{len(outfits)}, listed under Outfits')], dlc=True),
    item('shop_258', 'Flawless Noponstone Exchange', section=LAND, location="Exchange - Orderly's Orderly",
         steps=[f'{trade(t)[0]}: give {trade(t)[1]} for {trade(t)[2][0][1]}' for t in swaps], dlc=True),
    item('shop_259', 'Pouch Item Emporium', section=LAND, location="Shop - Archsage's Private Chef",
         steps=menu, dlc=True),
]

# ---------- Shops: Traveling Bards. Neither they nor their prices are in the shop tables.
BARDS = [
    ('Argentum Trade Guild', 'Argentum', 'Lemour Inn', 'Accessory Expander Kit', 200_000),
    ('Gormott Province', 'Gormott', 'Grodd Residential Zone', '20,000 ether crystals', 200_000),
    ('Kingdom of Uraya', 'Uraya', 'Commercial District, Fonsa Myma', 'Legendary Core Crystal', 200_000),
    ('Empire of Mor Ardain', 'Mor Ardain', "Jakolo's Inn, Alba Cavanich", 'Ultimate Weaponry', 400_000),
    ('Kingdom of Tantal', 'Tantal', 'Cafe down the stairs from Elmos Square, Theosoir', 'Overdrive Protocol', 1_000_000),
    ('Spirit Crucible Elpys', 'Spirit Crucible', 'Spirit Crucible Entrance', 'Elemental Core: Light', 1_000_000),
    ('Cliffs of Morytha', 'Morytha Inlet', 'Cliffs of Morytha Inlet', 'Master Ether Mod', 500_000),
    ('Cliffs of Morytha', 'Jubilee Gate', 'On top of the Jubilee Gate', 'Master Luck Mod', 500_000),
    ('Land of Morytha', 'View of a Lost Time', 'View of a Lost Time', 'Master Muscle Mod', 500_000),
    ('Land of Morytha', 'World Tree', 'World Tree', 'Master Strike Mod', 500_000),
    ('World Tree', 'Lower Deck', 'Lv. 2, Mizar: Lower Deck', 'Master Tank Mod', 500_000),
    ('World Tree', 'Skywalk', 'Skywalk', 'Master Evasion Mod', 500_000),
]
USE = {'Accessory Expander Kit': 'Opens a third accessory slot. Works once per Driver.',
       'Overdrive Protocol': 'Moves a Blade to another Driver.',
       'Ultimate Weaponry': 'Gives a lot of WP to one weapon class.'}
for zone, short, place, what, exp in BARDS:
    new.append(item('shop_bard_' + re.sub('[^a-z]+', '_', short.lower()), f'Traveling Bard, {short}', section=zone,
                    location=f'Bonus EXP - {place}', detail=USE.get(what, ''),
                    steps=[f'{what} - {exp:,} bonus EXP'], ng=True))
    for name in ('poppi_parts', 'misc_items'):
        for x in D[name]:
            if x['title'] == what:
                fact(x, 'Traveling Bard (NG+)', f'{exp:,} bonus EXP, {place}')
D['shops'] += new
zones = MAPNAMES + [LAND]
D['shops'].sort(key=lambda s: zones.index(s['section']))

# Barhanen's own entry only lists the quest's materials. The crafting list is a second one.
artisan = one('shops', 'So-Called Best Artisan')
artisan['steps'] = [f'{name}: give {cost} for {got[0][1]}' for name, cost, got in
                    (trade(TASK[k[1]]) for k in (ref(I('MNU_ShopChange')['89'], f'DefTaskSet{i}') for i in range(1, 9)) if k)]
OPENS = {'Falala, Pop Star': '"Fame and Family"', 'Cylinder Craftsman': '"M.I.A. Nopon"', "Dahlia's Icecraft": '"Fly in the Ointment"',
         'Fiercest Fire': '"Making Love Source"', "Crossette's Cooking": 'Crossette reaches Ardent Cooking Lv. 1',
         "Vess's Dumplings": '"Tranquility"', 'Dilettante Artisan': '"A Smith\'s Pastime"',
         'Novice Cylinder-Crafter': '"Sunken Boosters"', 'Just Desserts': '"Follow Your Passion"',
         'So-Called Best Artisan': '"Artisanal Accessories"', 'Dokkdokk Trading': '"A Ripe New Frontier"'}
QUESTS = [q for k in ('quests_side', 'quests_blade', 'quests_dlc') for q in D[k]]
for title, after in OPENS.items():
    if after[0] == '"':
        assert after.strip('"') in {q['title'] for q in QUESTS}, after
    fact(one('shops', title), 'Opens after', after)
fact(one('shops', "Vale's Weaving"), 'Opens after', 'Talking to Meske at Future Crafts with Vale in the party')
for s in D['shops']:
    if s['location'].startswith('Aux core refining'):
        s['detail'] = 'Turns unrefined Aux Cores into ones a Blade can equip, for collectibles.'
fact(one('shops', 'Topsten Trading', section='Argentum Trade Guild'), 'Opens', 'During Chapter 9')
fact(one('shops', 'Cafe Lutino', section='Leftherian Archipelago'), 'Opens', 'During Chapter 9')

# ---------- Quest chapters. The first chapter a quest can be started in, going by the quest that
# leads to it, the area it starts in, and who has to be in the party (Mòrag joins at the end of
# Chapter 4, Zeke in Chapter 5).
CHAPTER = {
    1: "Big Job Preparations|Better Late Than Never|Cargo Escort|Hide and Seek",
    2: "The Race to Find Nia|Artificial Blade Parts 1|Artificial Blade Parts 2|Knocked About Nopon|Fresh and Fruity|"
       "Repair Torigoth's Crane|Crane Criminals",
    3: "Umon's Ship|Mysterious Note|Go for it, Electra!",
    4: "Stop, Thief!|Vandham's Last Wish|Marvelous Mercenaries|Lila's Location|Unspoken Suspicion|Nature Boy|All's Fair",
    5: "Lost Kingdom|Dagas's Past: Leftheria|Dagas's Past: Gormott|Limits of Awareness|Adenine's Password|Birds of a Feather|"
       "Flames of Justice|Our Daily Bread|Newt Recruits|A Phonex Tale|Eternal Spirit|Fool's Gold",
    6: "Bana the Schemer|Dagas's Past: Tantal|Dagas's Past: Folktales|Defeat Wiggins|Defeat Bhianc|Defeat Arrodh|"
       "Hero of the Nopon|Fly in the Ointment|Girl Power-Off|Tender-Hearted Beast|Follow Your Passion|A Real Challenge",
    7: "Pest Control 1|Pest Control 2|Pest Control 3|Tirkin Suppression|Boys and Bullies|Family vs. Fiends|Jeline and Shaun",
    9: "Farewell, Good Friend",
    10: "Language Teacher|Science Teacher|History Teacher|Search for Tekuteku|Search for Alec|Search for Sarrac",
}
title = {}
for q in QUESTS:
    title.setdefault(q['title'], []).append(q)
for chapter, names in CHAPTER.items():
    for name in names.split('|'):
        q, = title[name]
        assert not q.get('chapter'), name
        q['chapter'] = chapter
        fact(q, 'Available from', CH[chapter], after=('Given by', 'Blade', 'Requires'))
print('quests still without a chapter', [q['title'] for q in QUESTS if not q.get('chapter')])

# What else has to be true before these Blade Quests start.
ALL = 'Nia, Tora, Mòrag, Zeke'
NEEDS = {
    'Limits of Awareness': ('Lv. 5 Affinity', ALL + ', Pyra'), "All's Fair": ('Lv. 2 Affinity', 'Nia, Tora, Mòrag, Pyra'),
    'Hero of the Nopon': ('', ALL + ', Pyra'),
    'Lost Kingdom': ('Blue Blood (Heart-to-Heart), between 16:00 and 19:00', ALL + ', Pyra'),
    'Fly in the Ointment': ("Lv. 3 Affinity, meet Kastina at Elmos Square, then rest at Anastatia's", ALL + ', Pyra'),
    'Go for it, Electra!': ('', 'Nia, Tora, Pyra'), 'Birds of a Feather': ("Bird's-Eye View (Heart-to-Heart)", ALL),
    'Flames of Justice': ('', ALL + ', Pyra'), 'Follow Your Passion': ('Sweet Strategy (Heart-to-Heart)', ALL),
    'Our Daily Bread': ('rest at Coedwig Inn', ALL + ', Pyra'), 'Girl Power-Off': ("rest at Anastatia's", ALL + ', Mythra'),
    'Newt Recruits': ('Lv. 4 Affinity', ALL + ', Pyra'), 'A Phonex Tale': ('Lv. 3 Affinity', ALL + ', Pyra'),
    'Eternal Spirit': ('Lv. 4 Affinity', ALL), "Fool's Gold": ('', ALL),
    'Tender-Hearted Beast': ('Lv. 3 Affinity', ALL + ', Pyra'), 'A Real Challenge': ('Lv. 5 Affinity', ALL + ', Mythra'),
}
for name, (extra, party) in NEEDS.items():
    q, = title[name]
    now = dict(q['facts']).get('Requires', '')
    if extra and extra not in now:
        text = f'{now}, {extra}' if now else extra
        fact(q, 'Requires', text[0].upper() + text[1:], after=('Given by', 'Blade'))
    fact(q, 'In the party', f"{party}, {dict(q['facts'])['Blade']}", after=('Given by', 'Blade', 'Requires'))
# What the game tables ask for and the checklist sheet leaves out or has wrong. "With ... under way" is a mission that only
# ends once the quest starts.
REQUIRES = {
    'Cargo Escort': '"Big Job Preparations" completed', 'Hide and Seek': '"Big Job Preparations" completed',
    'Difficult Decisions': '"Would-Be Mercs" completed',
    'The Supply Situation': '500 Merc points in total',
    'A Test of Strength': '"The Supply Situation" completed, 3,000 Merc points in total',
    'Leadership Qualities': '"A Test of Strength" completed, 8,000 Merc points in total',
    'Marvelous Mercenaries': '"Leadership Qualities" completed, 20,000 Merc points in total',
    'Nopon Doubloons Ahoy': 'At least 1 Nopon Doubloon',
    'The Riddle on the Wall': '"Mysterious Note" completed, wall painting at Tretl Windmill Plaza checked with Lv. 2 Keen Eye and Lv. 2 Ancient Wisdom',
    'School is in Session': 'Daytime only', "Buoy Can't Swim": 'Daytime only', 'Mellica the Chorister': 'Daytime only',
    'A Ripe New Frontier': '', "Indol's Teachings": '',
    'Unspoken Suspicion': 'Floren Affinity Lv. 5, Lv. 4 Beguiling Charms, Silver Pendant from Gheena',
    "All's Fair": 'With "Surveillance" (Merc Mission) under way; Lv. 2 Affinity',
    'A Real Challenge': 'With "We Need To Talk!" (Merc Mission) under way; Lv. 5 Affinity',
    'Artificial Intelligence': 'Lv. 4 Affinity, late in Chapter 9',
    'Precious Yearnings': 'Lv. 2 Affinity',
    'The Calm and the Storm': 'Atonement (Heart-to-Heart), Lv. 5 Affinity',
    'Bearing Her Soul': '"Vandham\'s Last Wish" completed, Not Quite Comfortable Yet (Heart-to-Heart), nighttime only',
    "Corvin's Approach": 'Lv. 5 Affinity, Lv. 4 Light Mastery', 'Bright Spark': 'Lv. 5 Affinity, Lv. 4 Ardent Cooking',
}
for name, text in REQUIRES.items():
    q, = title[name]
    if text:
        fact(q, 'Requires', text, after=('Given by', 'Blade'))
    else:
        q['facts'] = [f for f in q['facts'] if f[0] != 'Requires']
for name, party in {'Unspoken Suspicion': 'Nia, Tora, Mòrag, Mythra, Floren', 'Precious Yearnings': ALL + ', Pyra, Agate'}.items():
    fact(title[name][0], 'In the party', party, after=('Given by', 'Blade', 'Requires'))
# The table has it open before Zeke is there.
title['Precious Yearnings'][0]['chapter'] = 5
fact(title['Precious Yearnings'][0], 'Available from', CH[5])
fact(title['Insurgent Investigations'][0], 'Requires', '"We Meet Again" completed')

# A Blade a quest gives isn't needed to start it, so it goes under another label.
given = {f'Quest "{q["title"]}"': q for q in D['quests_blade']}
for b in L('blades'):
    if b.get('how') in given:
        label = next(f for f in given[b['how']]['facts'] if f == ['Blade', b['name']])
        label[0] = 'Blade earned'

# ---------- Merc Missions: how each one is unlocked, and no chapter before the quest or mission it follows
UNUSED = {'mm_200', 'mm_201', 'mm_202', 'mm_254', 'mm_270'}  # In the tables, but nothing in the game gives them.
MISSIONS = D['merc_missions'] = [m for m in D['merc_missions'] if m['id'] not in UNUSED]
UNLOCKS = {}
for line in open('hand/merc_unlocks.txt', encoding='utf-8'):
    if line[0] != '#':
        key, name, how, *chapter = [x.strip() for x in line.split(' | ')]
        UNLOCKS['mm_' + key] = (name, how, int(chapter[0]) if chapter else 0)
assert {m['id']: m['title'] for m in MISSIONS} == {k: v[0] for k, v in UNLOCKS.items()}
BY_NAME = {x['title']: x for x in MISSIONS + QUESTS}  # Quests last, as one shares its name with its own mission.


def opens_in(entry):
    """The first chapter an entry can be done in, going by what it follows as well."""
    if entry['id'] not in UNLOCKS:
        return entry['chapter']
    _, how, chapter = UNLOCKS[entry['id']]
    before = [opens_in(BY_NAME[t]) for t in re.findall(r'"([^"]+)"', how)]
    return max([4, REGION_CHAPTER[entry['section']], chapter or entry.get('chapter', 0)] + before)


for m, chapter in [(m, opens_in(m)) for m in MISSIONS]:
    _, how, _ = UNLOCKS[m['id']]
    first = '' if "Vandham's Last Wish" in how else '; Finish "Vandham\'s Last Wish"'
    fact(m, 'Unlocked by', how + first, after=('Blades needed', 'Time'))
    # Left out where the region says as much.
    if m.get('chapter') or chapter > max(4, REGION_CHAPTER[m['section']]):
        m['chapter'] = chapter
        fact(m, 'Available from', CH[chapter], after=('Unlocked by',))

# ---------- Challenge Battles: say when every one of them opens
for c in D['challenge_battles']:
    known = dict(c['facts'])
    if 'Opens in' in known:
        continue
    row = I('BTL_ChBtl')[c['id'][3:]]
    when = {'Chickenheart Challenge': 'After beating Chickenheart Dagmara', "Cloud King's Revenge": 'After beating Cloud Sea King Ken',
            'Elma: Redux': 'After "Otherworldly Fighter", which it replaces'}.get(
        c['title'], 'After the story' if row.get('Condition') == '3071' else 'From the start')
    fact(c, 'Available', when, after=('Difficulty', 'Waves', 'Time limit', 'Party size'))

# ---------- Items that had no source
fact(one('accessories', 'Abyss Vest'), 'Shop', "Shynini's Accessories (Argentum), during \"Big Job Preparations\"")
assert 'Passion of the Artisan' in title
fact(one('accessories', 'Avian Totem Carving'), 'Quest', 'Passion of the Artisan')
fact(one('core_chips', 'Lead Chip'), 'How to get', 'Fitted to many Blades when they awaken. Not an item of its own.')
fact(one('misc_items', 'Unnamed Core Crystal'), 'How to get', 'Story, Chapter 2')

# ---------- Events Theater
blades = {b['name']: b for b in L('blades')}
ROMAN = {f'Chapter {w}': i for i, w in enumerate('One Two Three Four Five Six Seven Eight Nine'.split(), 1)}
scenes = []
for r in T('MNU_EventTheater'):
    name, place = clean(r['title']), clean(r.get('map_id', ''))
    k = dict(location=place if ok(place) else '')
    if r['category'] == '1':
        head = clean(r['chapter']).split(':')[0]
        k['chapter'] = ROMAN.get(head, 10)
        k['section'] = CH[k['chapter']]
    else:
        cast = clean(r['maincast']) if r['category'] == '2' else name.replace("'s Awakening", '')
        b = blades.get(cast.split(' and ')[0].split(' & ')[0], {})
        k.update(ng=b.get('ng'), dlc=b.get('dlc'))
        if r['category'] == '2':
            k.update(section='Blade Quests', location=', '.join(x for x in (re.sub(r' #(\d)', r', part \1', cast), k['location']) if x))
        else:
            k.update(section='Awakenings', location='Rare Blade' if b else 'Common Blade')
    scenes.append(item('scene_' + r['ID'], name, **k))
write('event_theater', scenes)
print(collections.Counter((s['section'], bool(s.get('ng')), bool(s.get('dlc'))) for s in scenes))
for k, rows in D.items():
    write(k, rows)
print('\n'.join(WARN))
