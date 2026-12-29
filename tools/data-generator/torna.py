"""Builds every torna_*.json: the lists, charts and maps of Torna ~ The Golden Country.

Torna has tables of its own for some things and shares the main game's for others, so nothing here goes
through the other steps. What the tables leave out (how quests open, who joins the Community and when, where
recipes come from, the story in plain steps) is in hand/torna_*.txt. Positions come from FrontierNav.
Writes straight into the finished folder and doesn't touch the main game's files.
"""
import choices
from core import *
from charts import tiers, sp_eff
from linker import Names, texts, unique
from navmap import *
DEST = sys.argv[1]
ART = os.path.join(DEST, '..', 'maps'); os.makedirs(ART, exist_ok=True)
SITE = 'https://frontiernav.net/wiki/xenoblade-chronicles-2-torna-the-golden-country/visualisations/maps/entities/'
NAV = Nav('https://frontiernav.net/files/user-content/xenoblade-chronicles-2-torna-the-golden-country/so-z0Dk1cZEmZdBdrtVG9w.199482.json', 'frontiernav-torna.json')
near = NAV.near
TORNA, GORMOTT, INSIDE = 'Kingdom of Torna', 'Gormott', 'Tornan Titan Interior'
REGIONS = ['Lasaria Region', 'Gormott', 'Aletta Region', 'Dannagh Region', 'Auresco', INSIDE]
AREAS = {'f01': 'Lasaria Region', 'f02': 'Aletta Region', 'f03': 'Dannagh Region', 'c01': 'Auresco', 'd01': INSIDE, 'd02': INSIDE, 'd03': INSIDE, 'd04': INSIDE}
CODES = ('40a', '41a')
L = {}      # every finished list, by the name of its file

def lines(name): return [l.rstrip('\n') for l in open(f'hand/{name}.txt', encoding='utf-8') if l.strip() and not l.startswith('# ') or re.match(r'# \d', l)]
def cells(l): return [x.strip() for x in l.split('|')]
def gmk(name): return [(m, r) for m in CODES for r in T(f'common_gmk/ma{m}_FLD_{name}')]
def slug(s): return re.sub(r'[^a-z0-9]+', '_', norm_keep(s)).strip('_')
def norm_keep(s): return s.lower().replace("'", '').replace('é', 'e').replace('á', 'a').replace('à', 'a').replace('ó', 'o')
def add(name, rows):
    """A list on its own, in the order of its sections. Everything in Torna needs the Expansion Pass."""
    for x in rows: x['dlc'] = True
    ids = [x['id'] for x in rows]; assert len(ids) == len(set(ids)), (name, [i for i in ids if ids.count(i) > 1][:5])
    first = {}
    for x in rows: first.setdefault(x.get('section'), len(first))
    L['torna_' + name] = sorted(rows, key=lambda x: first[x.get('section')])
def ref_id(row, k): return (row.get(k + '@') or '#').replace('../', '').split('/')[-1]      # "ITM_PcEquip#26"
def short(area): return area.replace(' Region', '').replace('Tornan ', '')
def money(v): return f'{int(v):,} G' if v not in ('', '0', None) else ''

# ---------- where every point of the maps is
def region(code):
    name = code.replace('dlc3_', ''); return GORMOTT if name.startswith('ma41a') else AREAS[name.split('_')[1]]
SPOT = {}       # the table name of a chest or collection point: its region
for m in NAV.maps():
    for f in near(m, 'MapFeature-MAP-Map'):
        for t in near(f, 'MapFeature-MAP_TARGET'):
            if t['data'].get('game_name') or t['type'] == 'CollectionPoint': SPOT[t['data'].get('game_name') or t['data']['game_id']] = region(m['data']['game_name'])

# ---------- where items come from, by the row they are in the tables, so a rarity is only listed where it is found
SRC = collections.defaultdict(lambda: collections.defaultdict(list)); TITLES = {}
def found(ref, title, kind, where):
    if ok(title) and where and where not in SRC[ref][kind]: SRC[ref][kind].append(where)
    TITLES.setdefault(title, set()).add(ref)
KINDS = ('Shop', 'Quest', 'Crafted by', 'Chest', 'Dropped by')
def sources(refs, limit=6):
    out = []
    for k in KINDS:
        v = list(dict.fromkeys(w for r in refs for w in SRC.get(r, {}).get(k, [])))
        if k == 'Chest': v.sort(key=REGIONS.index)
        if v: out.append((k, ', '.join(v[:limit]) + (f' and {len(v) - limit} more' if len(v) > limit else '')))
    return out

NPC = I('RSC_NpcList')
PLACE = {clean(r['MSGID']): (GORMOTT if m == '41a' else re.sub(', Royal Capital', '', clean(r.get('menuGroup', '')))) for m, r in gmk('LandmarkPop') if ok(clean(r['MSGID']))}
PLACE.update({'Tasteless Altar': 'Aletta Region', 'Lasaria Woodland': 'Lasaria Region', 'Strategy Room': GORMOTT, 'Dannagh Desert Camp': 'Dannagh Region'})
PLACE.update({'Porton Village Camp': 'Lasaria Region', 'Feltley Village Camp': 'Lasaria Region', 'Aletta Garrison Camp': 'Aletta Region', "Olnard's Trail Campsite": 'Aletta Region', 'Holy Gate Camp': 'Dannagh Region'})

# shops: number of the shop -> where it is
SHOPS = [(247, GORMOTT, 'Lascham peddler', 'Lascham Cove'), (248, GORMOTT, 'Lascham peddler', 'Lascham Cove'), (249, 'Aletta Region', 'Aletta peddler', 'Aletta: Militia Garrison'),
    (250, 'Aletta Region', 'Aletta peddler', 'Aletta: Militia Garrison'), (251, 'Aletta Region', 'Hyber peddler', 'Hyber Village'), (252, 'Aletta Region', 'Hyber peddler', 'Hyber Village'),
    (253, 'Auresco', 'Yrissa', 'Formide Shopping Ward'), (254, 'Auresco', 'Tranc', 'Formide Shopping Ward')]
shops = []
for i, area, who, place in SHOPS:
    s = I('MNU_ShopList')[str(i)]; stock = get(s, 'TableID') or I('MNU_ShopNormal')[s['TableID']]; steps = []
    for k in [f'DefItem{j}' for j in range(1, 11)] + [f'Addtem{j}' for j in range(1, 6)]:
        t = clean(stock.get(k, ''))
        if not ok(t): continue
        r = get(stock, k); late = stock.get(k.replace('Addtem', 'AddCondition')) == '3648'      # the only condition used is the attack on Auresco
        steps.append(f"{t} - {money(r['Price'])}" + (', after the attack on Auresco' if late else ''))
        found(ref_id(stock, k), t, 'Shop', f"{clean(s['Name'])} ({short(area)})")
    shops.append(item(f'torna_shop_{i}', s['Name'], section='Shops', location=f'{who}, {place}', steps=steps))

# drops, and the beasts themselves
LETTER = {'a': 'Lasaria Region', 'b': 'Lasaria Region', 'c': 'Lasaria Region', 'd': 'Aletta Region', 'f': 'Dannagh Region', 'h': INSIDE, 'i': INSIDE, 'g': 'Dannagh Region'}
LIVES = collections.defaultdict(list); SPAWN = {}
for m, r in gmk('EnemyPop'):
    q = re.match(r'ma4\da_([a-z])\d\d_', r['name'] or ''); where = GORMOTT if m == '41a' else LETTER.get(q.group(1)) if q else None
    for j in range(1, 5):
        k = ref_id(r, f'ene{j}ID')
        if k != '#': SPAWN.setdefault(k, r); LIVES[k] += [where] if where and where not in LIVES[k] else []
UNIQUE = {ref_id(r, 'EnemyID').split('#')[1]: r for r in T('BTL_NamedListIra')}
UNIQUE_NAMES = {clean(r['EnemyID']) for r in UNIQUE.values()}
beasts = collections.OrderedDict()
for r in T('CHR_EnArrange'):
    nm, zone = clean(r['Name']), clean(r['ZoneID'])
    if not ok(nm) or zone not in (TORNA, GORMOTT) or not r.get('BookID@'): continue
    if 'CHR_EnArrange#' + r['ID'] not in SPAWN and r.get('mBoss') != 'True': continue        # leftovers no map uses
    b = beasts.setdefault(nm, dict(rows=[], zones=[], drops=[], book=r['BookID@'].split('#')[1])); b['rows'].append(r)
    for z in LIVES['CHR_EnArrange#' + r['ID']] or [GORMOTT if zone == GORMOTT else None]:
        if z and z not in b['zones']: b['zones'].append(z)
    for k in ('DropTableID', 'DropTableID2', 'DropTableID3'):
        d = get(r, k) if r.get(k) else None
        for j in range(1, 9):
            t = clean(d.get(f'ItemID{j}', '')) if d else ''
            if not ok(t) or ref_id(d, f'ItemID{j}').startswith('ITM_Precious'): continue
            if t not in b['drops']: b['drops'].append(t)
            found(ref_id(d, f'ItemID{j}'), t, 'Dropped by', f"{nm} (Lv. {r['Lv']})")

for m, r in gmk('TboxPop'):
    if r['name'] not in SPOT: continue
    for j in range(1, 9): found(ref_id(r, f'itm{j}ID'), clean(r.get(f'itm{j}ID', '')), 'Chest', SPOT[r['name']])

# ---------- quests
QUEST = I('FLD_QuestListNormalIra'); JOIN = {}; quests = []; cur = None
def rewards(row, key='RewardSetA'):
    r = get(row, key) or I('FLD_QuestReward').get(row.get(key, '')); out = []
    if not r: return out
    out += [money(r['Gold'])] if money(r.get('Gold')) else []
    out += [f"{int(r[k]):,} {l}" for k, l in (('EXP', 'EXP'), ('Sp', 'SP')) if r.get(k) not in ('', '0', None)]
    for i in range(1, 5):
        t = clean(r.get(f'ItemID{i}', ''))
        if ok(t): out.append(n(r.get(f'ItemNumber{i}') or 1, t)); found(ref_id(r, f'ItemID{i}'), t, 'Quest', clean(row['QuestTitle']))
    return out
for l in lines('torna_quests'):
    if l.startswith('# '):
        i, area, by, needs = cells(l[2:]); row = QUEST[i]; got = rewards(row); who, _, place = by.partition(', '); assert area in REGIONS, area
        cur = item(f'torna_quest_{i}', row['QuestTitle'], section=area, location=place, tag='Story' if who == 'Story' else '',
            facts=[('Given by', '' if who == 'Story' else who), ('Requires' if '"' in needs else 'Available', needs), ('Rewards', ', '.join(got))])
        cur.setdefault('steps', []); quests.append(cur)
    elif l.startswith('+ '):
        names = l[2:].split(', '); cur['facts'].append(['Joins the Community', l[2:]])
        for x in names: assert x not in JOIN, x; JOIN[x] = f'Finish "{cur["title"]}"'
    elif l.startswith('! '): cur['detail'] = dash(l[2:])
    elif l.startswith('> '): cur['steps'].append(dash(l[2:]))
titled = {i for i, r in QUEST.items() if ok(clean(r['QuestTitle']))}; assert titled == {q['id'][12:] for q in quests}, titled ^ {q['id'][12:] for q in quests}
choices.add(choices.load('torna_quest_'), quests, lambda i: (rewards(QUEST[i[12:]]), rewards(QUEST[i[12:]], 'RewardSetB')))
quests.sort(key=lambda q: REGIONS.index(q['section'])); add('quests', quests)

# ---------- story
story = []; head = None
for l in lines('torna_story'):
    if l.startswith('= '): head = l[2:]
    elif l.startswith('> '): story[-1].setdefault('steps', []).append(l[2:])
    else:
        t, place, text, *boss = cells(l)
        story.append(item('torna_story_' + slug(t), t, section=head, location=place, detail=text, tag='Boss' if boss else '', facts=[('Boss level', boss[0])] if boss else []))
add('story', story)

# ---------- Community
for l in lines('torna_community'):
    who, how = cells(l); assert who not in JOIN, who; JOIN[who] = how
people = collections.OrderedDict()
for r in T('RSC_NpcList'):
    if r.get('HitonowaFlag') in (None, '', '0'): continue
    nm = clean(r['Name']); p = people.setdefault(nm, dict(id=r['ID'], job=clean(r['Job']), at=[]))
    for k in ('MSGID', 'MSGID2', 'MSGID3'):
        w = clean(r.get(k, ''))
        if ok(w) and w not in p['at']: p['at'].append(w)
missing = set(people) ^ set(JOIN); assert not missing, missing
community = []
for nm, p in people.items():
    at = [PLACE[w] for w in p['at'] if PLACE.get(w)]
    community.append(item(f"torna_person_{p['id']}", nm, section=at[0] if at else TORNA, location=p['job'], detail=JOIN[nm], facts=[('Found at', '; '.join(p['at']))]))
community.sort(key=lambda x: (REGIONS + [TORNA]).index(x['section'])); add('community', community)

# ---------- the nine characters, their Arts and their charts
TEAM = [('Lora', "Lora's team", '1124', 'From the start'), ('Jin', "Lora's team", '1127', 'From the start'), ('Haze', "Lora's team", '1128', 'Story, on the way to Feltley Village'),
    ('Addam', "Addam's team", '1125', 'Story, after the fight in the Great Crater'), ('Mythra', "Addam's team", '1129', 'Story, after the fight in the Great Crater'), ('Minoth', "Addam's team", '1130', "Story, on Olnard's Trail"),
    ('Hugo', "Hugo's team", '1126', 'Story, after the fight with Brighid'), ('Brighid', "Hugo's team", '1131', 'Story, after the fight with Brighid'), ('Aegaeon', "Hugo's team", '1132', 'Story, after the fight with Brighid')]
CRAFT = {'Lora': ('105', 'Charm-making'), 'Jin': ('108', 'Home cooking'), 'Haze': ('109', 'Talisman-making'), 'Addam': ('106', 'Replica-artifact-making'), 'Mythra': ('110', '"Creative" cuisine'),
    'Minoth': ('111', 'Dramaturgy'), 'Hugo': ('107', 'Machine-tinkering'), 'Brighid': ('112', 'Perfumery'), 'Aegaeon': ('113', 'Refined cuisine')}
CRAFT = {who: CRAFT[who] for who, *_ in TEAM}
WEAPON = {r['Driver']: r['WpnType'] for r in T('BTL_Arts_Dr') if 585 <= int(r['ID']) <= 671}
SPOKEN = {'Lowers enemy resist rate.': "Lowers the enemy's resistance to reactions", 'Increases backstab dmg; halves aggro.': 'Raises damage from the back and halves aggro', 'Cancels debuffs from enemies.': 'Clears debuffs',
    'Lowers enemy ether defense.': "Lowers the enemy's ether defense", 'Lowers enemy physical defense.': "Lowers the enemy's physical defense", 'Increases critical hit rate.': 'Raises the critical rate',
    'Boosts Arts recharge from auto-attack.': 'Auto-attacks recharge Arts faster', 'Boosts power of next Art.': 'Makes the next Art stronger', 'Increases accuracy.': 'Raises accuracy',
    'Evade enemy attacks during Arts.': 'Dodges attacks during the Art', 'Draw aggro from enemies in battle.': 'Draws aggro', 'Nullifies one reaction.': 'Blocks one reaction',
    'Erects a barrier that absorbs fixed dmg.': 'Puts up a barrier that takes damage', 'Spawns a small HP Potion when landing a hit.': 'Hits drop a small HP Potion',
    'Restores 10% HP of damage dealt when an Art connects.': 'Heals 10% of the damage dealt', 'Increases aggro drawn from Arts and Specials by 50%.': '+50% aggro',
    'Counters Driver Arts with 100% of physical damage and Blowdown.': 'Counters with Blowdown'}
TALENT = {'Lora': 'Halves her HP to recharge all her Arts', 'Jin': 'Spends red HP to raise attack, accuracy, evasion and speed', 'Haze': "Spends her Vanguard Arts' charge to freeze enemies",
    'Addam': 'Spends HP to make Driver Combo reactions last longer', 'Mythra': 'The party dodges the next few attacks', 'Minoth': 'Doubles the next Art\'s damage and triples its aggro. Needs max Affinity',
    'Hugo': 'Spends HP to make enemies target him', 'Brighid': 'Burns nearby enemies and strengthens the party. Needs low HP', 'Aegaeon': 'Counters after every dodge'}
ROLE = {'ATK': 'Attack', 'TNK': 'Tank', 'HLR': 'Healer'}
ARTKIND = {'0': 'Vanguard Art', '1': 'Rear Guard Art', '2': 'Switch Art', '3': 'Talent Art'}
RANGE = {'OneTarget': 'Single target', 'Ahead': 'Enemies ahead', 'CircleUser': 'Enemies around you', 'CircleBullet': 'Area around the target'}
arts = []; named = collections.defaultdict(lambda: collections.defaultdict(list))
for r in T('BTL_Arts_Dr'):
    nm = clean(r['Name'])
    if not 585 <= int(r['ID']) <= 686 or not ok(nm) or 675 <= int(r['ID']) <= 677: continue       # the last three are Jin's for one story battle
    span = lambda k, a=6: [r[f'{k}{j}'] for j in range(1, a + 1) if r.get(f'{k}{j}') not in (None, '', '0')]
    hits = list(dict.fromkeys(re.sub(r'Lv\d', '', v) for v in span('ReAct', 16))); dmg, cast = span('DmgMgn'), span('Recast'); kind = ARTKIND[r['IrType']]
    cap = clean((get(r, 'Enhance1') or {}).get('Caption', '')); eff = SPOKEN.get(cap) or merge([eref(r, f'Enhance{j}') for j in range(1, 7)]); eff = TALENT[r['Driver']] if r['IrType'] == '3' else eff; assert '?' not in eff, (nm, cap, eff)
    heal = r['ArtsType'] == 'Recovery'
    what = (f"Heals {dmg[0]}-{dmg[-1]}%" if heal else f'{dmg[0]}% damage' if dmg[0] == dmg[-1] else f'{dmg[0]}-{dmg[-1]}% damage') if dmg else ''
    wp = sum(int(v) for v in [r.get(f'NeedWP{j}') or 0 for j in range(2, 6)])
    react = {'Down': 'Topple'}.get(hits[0], hits[0]) if hits else 'Heal' if heal else ''
    named[r['Driver']][kind].append(nm)
    arts.append((r['Driver'], r['IrType'], item('torna_art_' + r['ID'], nm, section=r['Driver'], location=kind, detail=f'{what}, {eff[0].lower()}{eff[1:]}' if what and eff else what or eff, tag=react,
        facts=[('Type', r['ArtsType'] if r['ArtsType'] in ('Physical', 'Ether', 'Recovery') else 'Support'), ('Target', '' if heal else RANGE.get(r['RangeType'], '')),
            ('Recharge', '' if not cast else cast[0] if cast[0] == cast[-1] else f'{cast[0]}-{cast[-1]}'), ('WP to max', f'{wp:,}' if wp else '')])))
order = [t[0] for t in TEAM]; arts.sort(key=lambda a: (order.index(a[0]), a[1])); add('arts', [a[2] for a in arts])

charts, infos, characters, field = [], [], [], collections.defaultdict(list)
for who, team, i, how in TEAM:
    b = I('CHR_Bl')[i]; weapon = WEAPON[who]; blade = int(i) >= 1127; role = ROLE[next(r['Role'] for r in T('ITM_PcWpnType') if r['Name'] == weapon)]
    sps = [get(b, f'BArts{j}') for j in (1, 2, 3)]; names = [clean(s['Name']) if s else '' for s in sps]; skills = []; facts = []
    favs = [clean(b.get(f'Favorite{k}', '')) for k in ('Category1', 'Category2', 'Item1', 'Item2')]
    last = get(b, 'BartsEx')
    for j, s in enumerate(sps):
        if s: facts.append((f'Special Lv. {j + 1}', f'{names[j]}: ' + ', '.join(x for x in (f"{s['DmgMgn1']}-{s['DmgMgn5']}% damage" if s.get('DmgMgn5') not in (None, '', '0') else '', s['ArtsType'].lower(), merge([eref(s, f'Enhance{k}') for k in range(1, 6)])) if x)))
    if last and ok(clean(last['Name'])): facts.append(('Special Lv. 4', clean(last['Name'])))
    for j in (1, 2, 3):
        s = get(b, f'BSkill{j}') if blade else None
        if s: facts.append(('Battle Skill', f"{clean(s['Name'])}: {merge([eref(s, f'Enhance{k}') for k in range(1, 6)])}"))
    if blade:
        cols = []
        def column(key, name, kind, effect, group):
            nodes = [dict([('t', t), ('e', dash(effect(t)))] + ([('r', dash(re.sub(' with Utsuro engaged', '', rq)))] if rq else []) + ([('n', c)] if c > 1 else [])) for t, rq, c in tiers(b[group], names, who)]
            if nodes and name: cols.append(dict(key=key, name=dash(name), kind=kind, nodes=nodes)); return nodes
        column('key', 'Affinity', 'Affinity', lambda t: f'Opens ring {t} of the chart', 'KeyAchievement')
        for j in (1, 2, 3): column(f'sp{j}', names[j - 1], f'Special {j}', lambda t, s=sps[j - 1]: sp_eff(s, t), f'ArtsAchievement{j}')
        for j in (1, 2, 3):
            s = get(b, f'BSkill{j}'); column(f'bs{j}', clean(s['Name']), 'Battle Skill', lambda t, s=s: eref(s, f'Enhance{t}') or '', f'SkillAchievement{j}')
        for j in (1, 2, 3):
            s = get(b, f'FSkill{j}')
            if not s or not ok(clean(s['Name'])): continue
            # A field skill's levels don't sit on rings 1 to 3, so the level is counted.
            level = [0]
            def lv(t, s=s): level[0] += 1; return f"{clean(s['Name'])} Lv. {level[0]}"
            if column(f'fs{j}', clean(s['Name']), 'Field Skill', lv, f'FskillAchivement{j}'): field[clean(s['Name'])].append((who, level[0]))
        charts.append(dict(id='torna_bl_' + slug(who), columns=cols))
        infos.append(dict(id='torna_bl_' + slug(who), name=who, element=b['Atr'], weapon=weapon, role=role, dlc=True))
    f = [('Weapon', f'{weapon} ({role})'), ('Defense', f"{b['PArmor']}% physical, {b['EArmor']}% ether")] + [(k + 's' if len(v) > 1 else k, ', '.join(v)) for k, v in named[who].items()] + facts
    f += [('Field Skills', ', '.join(clean(b.get(f'FSkill{j}', '')) for j in (1, 2, 3) if ok(clean(b.get(f'FSkill{j}', '')))) if blade else ''), ('Crafting', CRAFT[who][1]),
        ('Favorite types', ', '.join(x for x in favs[:2] if ok(x))), ('Favorite items', ', '.join(x for x in favs[2:] if ok(x)))]
    characters.append(item('torna_bl_' + slug(who), who, section=team, location=how, detail=', '.join([weapon, role] + ([b['Atr']] if blade else ['Driver'])), facts=f, chart=blade))
add('characters', characters); L['torna_charts'] = charts; L['torna_blade_info'] = infos
drivers = []
for who, table in (('Lora', '17'), ('Addam', '18'), ('Hugo', '19')):
    sk = []
    for r in T('BTL_Skill_Dr_Table' + table):
        s = get(r, 'SkillID'); sk.append(dict(id=r['ID'], name=dash(clean(s['Name'])), effect=eref(s, 'Enhance'), sp=int(r['NeedSp'] or 0), round=int(r['Round'] or 1), col=int(r['ColumnNum']), row=int(r['RowNum'])))
        assert sk[-1]['effect'], sk[-1]
    drivers.append(dict(id='torna_dr_' + slug(who), name=who, skills=sk))
L['torna_driver_charts'] = drivers

# ---------- crafting
HOW = {}
for l in lines('torna_crafting'):
    nm, eff, src_ = cells(l); assert nm not in HOW, nm; HOW[nm] = (eff, src_)
def source(s):
    m = re.match(r'(Quest|During the quest) (.+)', s)
    if not m: return s
    assert any(q['title'] == m.group(2) for q in quests), m.group(2)
    return f'"{m.group(2)}"' if m.group(1) == 'Quest' else f'During "{m.group(2)}"'
FOOD = {clean(r['Name']): r for r in T('ITM_FavoriteList')}
crafting = []; used_how = set(); cost_of = {}
for who, (sid, craft) in CRAFT.items():
    s = I('MNU_ShopChange')[sid]
    for k in [f'{a}TaskSet{j}' for a in ('Def', 'Add') for j in range(1, 9)]:
        t = get(s, k)
        if not t: continue
        nm = dash(clean(t['Name'])); cost = ', '.join(n(t[f'SetNumber{j}'], clean(t[f'SetItem{j}'])) for j in range(1, 6) if ok(clean(t.get(f'SetItem{j}', ''))))
        eff, src_ = HOW.get(nm, ('-', '-')); used_how.add(nm)
        assert (src_ == '-') == k.startswith('Def') , (nm, k, src_)
        food = FOOD.get(nm); assert (eff == '-') == bool(food), nm
        cost_of[nm] = (who, cost)
        if food: found('ITM_FavoriteList#' + food['ID'], nm, 'Crafted by', who)
        crafting.append(item(f"torna_craft_{t['ID']}", nm, section=f'{who}: {craft}', location='' if food else 'Key item', detail=', '.join(pouch(food)) if food else eff,
            facts=[('Needs', cost), ('Recipe', source(src_) if src_ != '-' else 'Known from the start')]))
assert used_how >= set(HOW), set(HOW) - used_how
add('crafting', crafting)

# ---------- trades that count towards a quest
TRADE = {'93': ('Obibi', 'Bolstering Sales'), '94': ('Wayton', 'Safety Measures'), '95': ('Palva', 'The Secret of Dannagh'), '96': ('Marcus', 'Nuts About Bugs'), '97': ('Tyler', 'The Fish That Could Be'), '98': ('Tyler', 'The Fish That Could Be'),
    '99': ('Gideon', 'Salvage the Salvager'), '100': ('Gideon', 'Salvage the Salvager'), '101': ('Omnom', 'Hungry for More'), '102': ('Omnom', 'Hungry for More'), '103': ('Momimi', '100k in the Red')}
for i, (who, q) in TRADE.items():
    s = I('MNU_ShopChange')[i]; nm = next(clean(x['Name']) for x in T('MNU_ShopList') if x.get('TableID') == i and x['ShopType'] == 'Exchange'); steps = []
    for k in [f'{a}TaskSet{j}' for a in ('Def', 'Add') for j in range(1, 9)]:
        t = get(s, k)
        if not t: continue
        cost = ', '.join(n(t[f'SetNumber{j}'], clean(t[f'SetItem{j}'])) for j in range(1, 6) if ok(clean(t.get(f'SetItem{j}', '')))); pts = int(t.get('AddFlagValue') or 0)
        title = clean(t['Name']); steps.append((cost if cost == title else f'{title}: give {cost}') + (f' - worth {pts}' if pts else ''))
    assert any(x['title'] == q for x in quests), q
    shops.append(item(f'torna_trade_{i}', nm, section='Quest trades', location=who, detail=f'For the quest "{q}".', steps=steps))
halfsage = I('MNU_ShopNormal')['117']
shops.append(item('torna_shop_255', 'Golden Beast Info', section='Shops', location='Nopon Halfsage, Tasteless Altar', detail='Behind the Cavern of the Seal, which takes all 16 slate pieces to open. Each of the four Golden Monsters only appears once you have bought its location.',
    steps=[f'{clean(halfsage[f"DefItem{j}"])} - {p} G' for j, p in zip((1, 2, 3, 4), ('50,000', '200,000', '400,000', '700,000'))]))
shops.append(item('torna_shop_225', 'Spefan Inn', section='Shops', location='Fred, Auresco', detail='100 G a night. The camps do the same for free, and let you craft.'))
add('shops', shops)

# ---------- collection points
TABLE = I('common_gmk/FLD_CollectionTable') or I('FLD_CollectionTable'); WORDS = I('common_ms/fld_gmkname')
PATCH = {'Vegetable': 'Vegetable patch'}      # names that say too little by themselves
points = {}
for m, r in gmk('CollectionPopList'):
    t = TABLE.get(r['CollectionTable'])
    if not t or r['name'] not in SPOT: continue
    kind = clean(t.get('FSID', '')); label_ = clean(WORDS.get(t.get('categoryName', ''), {}).get('name', ''))
    got = {}
    for j in range(1, 5):
        x = clean(t.get(f'itm{j}ID', ''))
        if ok(x): got[x] = got.get(x, 0) + int(t.get(f'itm{j}Per') or 0)
    points[r['name']] = dict(row=r, table=t, fs=kind if ok(kind) else '', label=label_, got=got, area=SPOT[r['name']], quest='qst' in r['name'] or '_sq' in r['name'])
CP_TITLE = {}; CPOP = collections.defaultdict(dict); groups = collections.OrderedDict(); listed = []
for p in points.values():
    if not p['got'] or p['quest']: continue
    p['kind'] = p['fs'] or PATCH.get(p['label'], p['label']); assert p['kind'], p
    groups.setdefault((p['area'], p['kind']), []).append(p)
for (area, kind), ps in sorted(groups.items(), key=lambda g: (REGIONS.index(g[0][0]), g[0][1])):
    odds = collections.defaultdict(list); steps = []
    for p in ps:
        for x, c in p['got'].items(): odds[x].append(c)
    for x, cs in sorted(odds.items(), key=lambda e: (-sum(e[1]), e[0])):
        steps.append(f'{x}: ' + (f'{cs[0]}%' if min(cs) == max(cs) else f'{min(cs)}-{max(cs)}%') + ('' if len(cs) == len(ps) else f' at {len(cs)} of {len(ps)} points'))
        CPOP[x][area, kind] = (len(cs), max(cs))
    night = sum(p['row']['POP_TIME'] == 'Nighttime' for p in ps); lo, hi = min(int(p['table']['randitmPopMin']) for p in ps), max(int(p['table']['randitmPopMax']) for p in ps)
    i = f"torna_cp_{slug(area)}_{slug(kind)}"
    for p in ps: p['entry'] = i
    title = f'{kind} points' if ps[0]['fs'] else kind; CP_TITLE[area, kind] = (title, i)
    listed.append(item(i, title, section=area, location=f'{len(ps)} in {area}', steps=steps, facts=[('Field skill', ps[0]['fs']), ('Items per point', f'{lo}-{hi}' if lo != hi else str(lo)),
        ('At night only (19:00-7:00)', f'{night} of {len(ps)} points' if night and night < len(ps) else 'All of them' if night else '')]))
add('collection_points', listed); print('collection kinds', collections.Counter(k for _, k in groups), 'quest points', [(p['row']['name'], p['got']) for p in points.values() if p['quest']][:40])

# ---------- items
def by_name(table):
    g = collections.OrderedDict()
    for r in T(table):
        nm = clean(r['Name'])
        if ok(nm) and f"{table}#{r['ID']}" in SRC: g.setdefault(nm, []).append(r)
    return g
OWNER = {'10': 'Lora', '11': 'Addam', '12': 'Hugo'}
accessories = []
for nm, rs in by_name('ITM_PcEquip').items():
    rs.sort(key=lambda r: RO.get(r['Rarity'], 9)); vals = list(dict.fromkeys(x for x in (eref(r, 'Enhance1') for r in rs) if x)); assert vals, nm
    own = OWNER.get(rs[0]['Icon']) if rs[0].get('ArmorType') == '2' else None
    accessories.append(item('torna_acc_' + rs[0]['ID'], nm, section=f'Weapon accessories, {own}' if own else fam(vals[0]), detail=merge(vals), tag='/'.join(dict.fromkeys(r['Rarity'] for r in rs)) if len(rs) < 3 else '',
        facts=[(r['Rarity'], eref(r, 'Enhance1')) for r in rs if len(vals) > 1] + sources([f"ITM_PcEquip#{r['ID']}" for r in rs])))
heads = [f'Weapon accessories, {d}' for d in ('Lora', 'Addam', 'Hugo')] + FAMS
accessories.sort(key=lambda a: (heads.index(a['section']), a['title'])); add('accessories', accessories)
g = {}
for nm, rs in by_name('ITM_OrbEquip').items():
    m = re.match(r'(.*?)\s+(I{1,3}|IV|V|VI)$', nm); g.setdefault(m.group(1) if m else nm, []).append((RN[m.group(2)] if m else 0, rs[0]))
aux = []
for nm, rs in g.items():
    rs.sort(key=lambda x: x[0]); v = [eref(r, 'Enhance') for _, r in rs]; assert any(v), nm; where = [sources([f"ITM_OrbEquip#{r['ID']}"], 3) for _, r in rs]
    aux.append(item('torna_aux_' + rs[0][1]['ID'], nm, detail=merge(v), section=fam(v[0]), facts=where[0] if len(rs) == 1 else [(clean(r['Name']), (e or '') + ''.join(f'. {a}: {b}' for a, b in w[:3])) for (_, r), e, w in zip(rs, v, where)]))
aux.sort(key=lambda a: (FAMS.index(a['section']), a['title'])); add('aux_cores', aux)
chips = []; HELD = {WEAPON[w]: w for w, _, i, _ in TEAM if int(i) >= 1127}
for nm, rs in by_name('ITM_PcWpnChip').items():
    r = rs[0]; st = {}
    for j in range(1, 40):
        w = get(r, f'CreateWpn{j}') if r.get(f'CreateWpn{j}@') else None
        if not w or w['WpnType'] not in HELD or not ok(clean(w['Name'])): continue
        st[HELD[w['WpnType']]] = f"{HELD[w['WpnType']]}: {clean(w['Name'])}, " + ', '.join([f"{w['Damage']} attack", f"{w['CriRate'] or 0}% critical", f"{w['GuardRate'] or 0}% block"] + [e for e in (eref(w, f'Enhance{k}') for k in (1, 2, 3)) if e])
    chips.append(item('torna_chip_' + r['ID'], nm, section=f"Rank {r['Rank']}", steps=[st[w] for w in order if w in st], facts=sources(['ITM_PcWpnChip#' + r['ID']], 5), rank=int(r['Rank'])))
chips.sort(key=lambda c: c['rank']); add('core_chips', chips)
favorite = collections.defaultdict(list)
for c in characters:
    for x in dict(map(tuple, c['facts'])).get('Favorite items', '').split(', '): favorite[x].append(c['title'])
pouches = []
for r in T('ITM_FavoriteList'):
    nm = clean(r['Name']); k = 'ITM_FavoriteList#' + r['ID']
    if not ok(nm) or k not in SRC: continue
    where = [x for x in sources([k]) if x[0] != 'Crafted by']; who, cost = cost_of.get(nm, ('', ''))
    pouches.append(item('torna_pouch_' + r['ID'], nm, section=r['Category'], detail=', '.join(pouch(r)), location=f'Crafted by {who}' if who else '', tag=r['Rarity'] if r['Rarity'] != 'Common' else '',
        facts=[('Lasts', f"{r['Time']} min" if r['Time'] not in ('', '0') else ''), ('Trust', r['TrustPoint']), ('Favorite of', ', '.join(favorite.get(nm, []))), ('Recipe', cost)] + where))
add('pouch_items', pouches); print('favorites without an entry', [x for x in favorite if x not in {p['title'] for p in pouches}])
collectibles = []; made = collections.defaultdict(list)
for nm, (who, cost) in cost_of.items():
    for x in cost.split(', '): made[re.sub(r'^\d+x ', '', x)].append(nm)
for r in T('ITM_CollectionList'):
    nm = clean(r['Name']); k = 'ITM_CollectionList#' + r['ID']
    if not ok(nm) or (nm not in CPOP and k not in SRC and clean(r['Zone']) not in (TORNA, GORMOTT)) or any(c['title'] == nm for c in collectibles): continue
    wh = '; '.join(f"{short(a)}: {CP_TITLE[a, f][0]} ({c}), up to {p}%" for (a, f), (c, p) in sorted(CPOP.get(nm, {}).items(), key=lambda x: -x[1][1])[:6])
    asks = [q['title'] for q in quests if any(re.search(r'(?<!\w)' + re.escape(nm) + r'(?!\w)', s) for s in q['steps'])]
    collectibles.append(item('torna_col_' + r['ID'], nm, section={'Tree': 'Wood'}.get(r['Category'], r['Category']), tag=r['Rarity'] if r['Rarity'] != 'Common' else '',
        facts=[('Collection points', wh)] + sources([k]) + [('Value', money(r['Price'])), ('Quests', ', '.join(asks)), ('Crafting', ', '.join(made.get(nm, [])))]))
add('collectibles', collectibles); print('collectibles without a source', [c['title'] for c in collectibles if not any(f[0] in ('Collection points',) + KINDS for f in c.get('facts', []))])

# ---------- bestiary and unique monsters
needed = collections.defaultdict(list)
for c, i in zip(charts, infos):
    for col in c['columns']:
        for node in col['nodes']:
            m = re.match(r'Defeat (?:\d+x )?(.+)', node.get('r', ''))
            if m: needed[m.group(1)].append(f"{i['name']} ({col['name']}, ring {node['t']})")
asked = collections.defaultdict(list)
for q in quests:
    for s in q['steps']:
        for nm in beasts:
            if re.match(r'(Defeat|Either defeat)', s) and re.search(r'(?<!\w)' + re.escape(nm) + r's?(?!\w)', s) and q['title'] not in asked[nm]: asked[nm].append(q['title'])
def traits(b):
    p = get(b['rows'][-1], 'ParamID') or {}; at = [a for a in dict.fromkeys([b['rows'][-1].get('BladeAtr'), p.get('Atr')]) if a in OPP]; lv = sorted({int(r['Lv'] or 0) for r in b['rows']})
    return at, lv, [('Element', ', '.join(at)), ('Weak to', ', '.join(OPP[a] for a in at)), ('Physical resistance', f"{p['RstPower']}%" if p.get('RstPower') not in (None, '', '0') else ''),
        ('Ether resistance', f"{p['RstEther']}%" if p.get('RstEther') not in (None, '', '0') else '')]
def level(lv): return f'Lv. {lv[0]}' if len(lv) == 1 else f'Lv. {lv[0]}-{lv[-1]}'
bestiary = []; uniques = []; HUNT = {l[0]: l[1:] for l in (cells(x) for x in lines('torna_uniques'))}
for nm, b in beasts.items():
    at, lv, res = traits(b); extra = [('Drops', ', '.join(b['drops'][:16])), ('Quests', ', '.join(asked.get(nm, []))), ('Affinity nodes', ', '.join(needed.get(nm, [])))]
    zones = sorted(b['zones'], key=REGIONS.index); boss = any(r.get('mBoss') == 'True' for r in b['rows'])
    if nm in UNIQUE_NAMES:
        area, place, how = HUNT.pop(nm); row = next(SPAWN[k] for k in ('CHR_EnArrange#' + r['ID'] for r in b['rows']) if k in SPAWN)
        seen_at = {'Nighttime': 'At night (19:00-7:00)', 'Daytime': 'By day (7:00-19:00)'}.get(row['POP_TIME'], 'Anytime')
        uniques.append(item('torna_um_' + b['book'], nm, section='Golden Monsters' if 'Golden Beast Info' in how else area, location=place if 'Golden Beast Info' not in how else f'{place}, {area}', detail=how if how != '-' else '', tag=level(lv), facts=[('Appears', seen_at)] + res + extra, level=lv[0]))
        zones = [area]
    bestiary.append(item('torna_en_' + b['book'], nm, section=zones[0] if zones else 'Story and quests', location='Also in ' + ', '.join(zones[1:]) if len(zones) > 1 else '', tag='Unique' if nm in UNIQUE_NAMES else 'Boss' if boss else '',
        detail=', '.join([level(lv)] + at + ([f"weak to {', '.join(OPP[a] for a in at)}"] if at else [])), facts=res + extra, level=lv[0]))
assert not HUNT, HUNT
bestiary.sort(key=lambda x: ((REGIONS + ['Story and quests']).index(x['section']), x['level'])); uniques.sort(key=lambda x: ((REGIONS + ['Golden Monsters']).index(x['section']), x['level']))
ids = set()
for x in bestiary:
    while x['id'] in ids: x['id'] += 'b'
    ids.add(x['id'])
add('bestiary', bestiary); add('uniques', uniques)

# ---------- places
places = []; CAMPS = {clean(r['CampPointName']) for r in T('common_gmk/FLD_CampPop')}; PLACE_ID = {}
for m, r in gmk('LandmarkPop'):
    nm = clean(r['MSGID']); area = PLACE.get(nm)
    if not ok(nm) or nm in PLACE_ID: continue
    kind = {'Landmark': 'Travel point', 'Location': '', 'SecretArea': 'Secret area'}[r['category']]; PLACE_ID[nm] = ('torna_lm_' + r['ID'], kind)
    row = next((x for y, x in gmk('LandmarkPop') if clean(x['MSGID']) == nm and x['getEXP'] != '0'), r)
    places.append(item('torna_lm_' + r['ID'], nm, section=area, tag=kind, location='Camp' if nm in CAMPS else '', facts=[('EXP', f"{int(row['getEXP'] or 0):,}"), ('SP', row['getSP'])]))
for r in T('common_gmk/FLD_CampPop'):
    nm = clean(r['CampPointName'])
    if nm in PLACE_ID: continue
    PLACE_ID[nm] = ('torna_camp_' + r['ID'], 'Camp'); places.append(item('torna_camp_' + r['ID'], nm, section=PLACE[nm], tag='Camp'))
places.sort(key=lambda x: REGIONS.index(x['section'])); add('locations', places)

# ---------- Events Theater
scenes = []
for r in T('MNU_EventTheater_ira'):
    nm, place = clean(r['title']), clean(r.get('map_id', ''))
    scenes.append(item('torna_scene_' + r['ID'], nm, location=place if ok(place) else ''))
add('event_theater', scenes)

# ---------- slate pieces, Barney Stones and Antibody Cores
secrets = []; SECRET_AT = {}; head = None
for l in lines('torna_secrets'):
    if l.startswith('= '): head = l[2:]; continue
    nm, area, where, at, *more = cells(l); assert area in REGIONS, area
    x = item('torna_secret_' + slug(nm), nm, section=head, location=area, detail=where + '.', steps=more[0].split('; ') if more else [], facts=[('Its chest has the recipe for', more[1])] if len(more) > 1 else [])
    secrets.append(x); SECRET_AT[at] = x
add('secrets', secrets)

# ---------- guide
guide = []
for l in lines('torna_guide'):
    sec, title, tag, text = [x.strip() for x in l.split('|', 3)]; parts_ = [x.strip() for x in text.split(';;')]
    facts = [p.split(' = ', 1) for p in parts_[1:] if ' = ' in p]
    if '@FIELD' in parts_[0]: parts_[0] = parts_[0].replace(' @FIELD', ''); facts = [(s, ', '.join(f'{w} (Lv. {v})' for w, v in who)) for s, who in sorted(field.items())]
    guide.append(item('torna_guide_' + slug(title), title, section=sec, tag='' if tag == '-' else tag, detail=parts_[0], facts=facts, steps=[p[2:] for p in parts_[1:] if p.startswith('> ')]))
add('guide', guide)

# ---------- links, from a name in the text to the entry about it
NAMES = Names({'item': ['collectibles', 'pouch_items', 'accessories', 'core_chips', 'crafting'], 'core': ['aux_cores'], 'enemy': ['uniques', 'bestiary'], 'quest': ['quests'], 'person': ['community'], 'secret': ['secrets'], 'shop': ['shops']},
    {n[6:]: rows for n, rows in L.items() if rows and 'title' in rows[0]})
scan, quoted, parts = NAMES.scan, NAMES.quoted, NAMES.parts
def facts(x, *labels): return [v for k, v in x.get('facts', []) if k in labels]
def ranked(text):       # "2x Aggro Attack Up I" is under "Aggro Attack Up"
    return [(re.sub(r' (I{1,3}|IV|V|VI)$', '', p), *NAMES.index['core'][re.sub(r' (I{1,3}|IV|V|VI)$', '', p).lower()]) for p in (re.sub(r'^\d+x ', '', q.strip()) for q in text.split(', ')) if re.sub(r' (I{1,3}|IV|V|VI)$', '', p).lower() in NAMES.index['core']]
def dropped(x): return [l for v in facts(x, 'Dropped by') for l in parts(re.sub(r' \(Lv\. \d+\)| and \d+ more', '', v), 'enemy')]
def points_of(x): return [(f'{short(a)}: {t}', 'collection_points', i) for (a, _), (t, i) in CP_TITLE.items() for v in facts(x, 'Collection points') if f'{short(a)}: {t} (' in v]
def titles(x): return [l for v in facts(x, 'Quests', 'Quest') for l in parts(re.sub(r' and \d+ more', '', v), 'quest')]
def recipes(x): return [l for v in facts(x, 'Crafting') for l in parts(v, 'crafting')]
def objective(s):
    foe = re.match(r'(?:Defeat|Either defeat|Look for his two attendants) (.+)', s)
    return scan(s, 'item', 'person', 'secret') + (scan(re.sub(r'(Antol|Flier|Gogol|Skeeter)s', r'\1', foe.group(1)), 'enemy', sentence=False) if foe else []) + quoted(s)
NAMES.index['crafting'] = {x['title'].lower(): ('crafting', x['id']) for x in crafting}
RULES = {
    'story': lambda x: [l for s in x.get('steps', []) for l in quoted(s) + scan(s, 'item')] + [l for s in x.get('steps', []) if s.startswith(('Defeat', 'Beat')) for l in scan(s, 'enemy', sentence=False)],
    'quests': lambda x: [l for s in x['steps'] for l in objective(s)] + quoted(x.get('detail', '')) + scan(x.get('detail', ''), 'person', 'enemy') + [l for v in facts(x, 'Requires') for l in quoted(v)]
        + [l for v in facts(x, 'Answer', 'Ending') for l in quoted(v) + scan(v, 'item', 'enemy')]
        + [l for v in facts(x, 'Rewards') for l in parts(v, 'item') + ranked(v)] + [l for v in facts(x, 'Given by', 'Joins the Community') for l in parts(v, 'person')],
    'community': lambda x: quoted(x['detail']),
    'characters': lambda x: [l for v in facts(x, 'Favorite items') for l in parts(v, 'item')],
    'crafting': lambda x: [l for v in facts(x, 'Needs') for l in parts(v, 'item')] + [l for v in facts(x, 'Recipe') for l in quoted(v) + scan(v, 'person') + scan(v, 'secret')],
    'shops': lambda x: [l for s in x.get('steps', []) for l in parts(re.sub(r'^.+: give ', '', s).split(' - ')[0], 'item')] + quoted(x.get('detail', '')) + scan(x['location'], 'person'),
    'collection_points': lambda x: [l for s in x['steps'] for l in parts(s.rsplit(': ', 1)[0], 'item')],
    'collectibles': lambda x: points_of(x) + dropped(x) + titles(x) + recipes(x), 'pouch_items': lambda x: [l for v in facts(x, 'Recipe') for l in parts(v, 'item')] + titles(x),
    'aux_cores': lambda x: [l for _, v in x['facts'] for q in re.findall(r'Quest: (.+?)(?:\. (?=Chest|Dropped)|$)', v) for l in parts(q, 'quest')]
        + [l for _, v in x['facts'] for q in re.findall(r'Dropped by: (.+)$', v) for l in parts(re.sub(r' \(Lv\. \d+\)| and \d+ more', '', q), 'enemy')],
    'accessories': lambda x: dropped(x) + titles(x), 'core_chips': lambda x: dropped(x) + titles(x),
    'uniques': lambda x: quoted(x.get('detail', '')) + scan(x.get('detail', ''), 'enemy', 'shop') + titles(x) + [l for v in facts(x, 'Drops') for l in parts(v, 'item') + ranked(v)],
    'bestiary': lambda x: titles(x) + [l for v in facts(x, 'Drops') for l in parts(v, 'item') + ranked(v)],
    'secrets': lambda x: [l for s in x.get('steps', []) for l in parts(s, 'enemy')] + quoted(x['detail']) + [l for v in facts(x, 'Its chest has the recipe for') for l in parts(v, 'crafting')],
}
linked = collections.Counter()
for n_, rule in RULES.items():
    for x in L['torna_' + n_]:
        found_ = [dict(l, c='torna_' + l['c']) for l in unique(rule(x), x['id'], texts(x))]
        if found_: x['links'] = found_; linked[n_] += len(found_)
for c in charts:
    for col in c['columns']:
        for node in col['nodes']:
            r = node.get('r', ''); found_ = [dict(l, c='torna_' + l['c']) for l in unique((scan(re.sub('^Defeat ', '', r), 'enemy', sentence=False) if r.startswith('Defeat') else []) + (scan(r, 'item') if ' in a pouch' in r else []), None, [r])]
            if found_: node['l'] = found_; linked['charts'] += len(found_)
print('links', sum(linked.values()), dict(linked))

# ---------- maps
BY_ID = {(n_, x['id']): x for n_, rows in L.items() for x in rows if 'title' in x}
UM = {x['title']: ('torna_uniques', x['id']) for x in uniques}; QUEST_ID = {x['title']: ('torna_quests', x['id']) for x in quests}
BOXES = {r['name']: r for _, r in gmk('TboxPop')}; GMK = {r['ID']: r for r in T('common_gmk/FLD_MapGimmick')}
GRAVES = {r['name']: r for r in T('common_gmk/FLD_GravePopList')}; POPS = {r['ID']: r for _, r in gmk('EnemyPop')}
KEYS_ = {r['name']: clean(r['itmID']) for r in T('common_gmk/ma40a_FLD_PreciousPopList')}
ITEMS = {}
for n_ in ('collectibles', 'pouch_items', 'accessories', 'core_chips'):
    for x in L['torna_' + n_]: ITEMS.setdefault(x['title'], ('torna_' + n_, x['id']))
CORES = {x['title']: ('torna_aux_cores', x['id']) for x in aux}
WANTED = {'Pestronella': 'Further Feeding Issues', 'Purestone': 'Helping the Helper', 'Panacellin': 'The Malcontent Doctor', 'Golden Sand Cocoon': 'A Small Promise', 'Vault Key': 'What Matters Most'}
ORDER = ['travel', 'place', 'secret', 'camp', 'treasure', 'barrel', 'unique', 'quest', 'slate', 'barney', 'core', 'miasma', 'machine', 'gate', 'climb', 'elevator', 'door', 'botany', 'entomology', 'forestry', 'ichthyology', 'mineralogy', 'patch']
def odds_of(got): return [f'{x}: {c}%' for x, c in sorted(got.items(), key=lambda g: -g[1])]
def quest_point(title, about, lines_=()): return dict(k='quest', t=about, e=QUEST_ID[title], s=[f'Only during "{title}"', *lines_])
def collect(t, gates):
    p = points.get(t['data']['game_id'])
    if not p or not p['got']: return None
    if p['quest']:
        x = next(iter(p['got']))
        if x in WANTED: return quest_point(WANTED[x], x, odds_of(p['got']))
        return quest_point('What Bars the Way', 'Ether miasma', ['Ether Healing: needs Manipulate Ether 1', *odds_of(p['got'])]) if 'shouki' in p['row']['name'] else None
    first = f"{p['table']['randitmPopMin']}-{p['table']['randitmPopMax']} items a visit"; night = ['At night only (19:00-7:00)'] if p['row']['POP_TIME'] == 'Nighttime' else []
    e = ('torna_collection_points', p['entry']); rows_ = [first] + night + odds_of(p['got'])
    if p['fs']: return dict(k=p['fs'].lower(), e=e, s=rows_)
    if 'machine' in p['kind']: return dict(k='machine', t=p['kind'], e=e, s=[f"Needs a {'Golden' if 'Large' in p['kind'] else 'Silver'} Seeker"] + rows_)
    if p['kind'].startswith('Miasma'): return dict(k='miasma', e=e, s=gates + rows_)
    return dict(k='patch', t=p['kind'], e=e, s=rows_)
def chest(t):
    r = BOXES[t['data']['game_name']]; lines_ = opens(r); barrel = r.get('NoponBarrel') == 'True'
    for j in range(1, 9):
        x = clean(r.get(f'itm{j}ID', '')); x = I('common_ms/itm_precious').get(x, {}).get('name', '') if x.isdigit() else x
        if ok(x): num, per = int(r[f'itm{j}Num'] or 1), int(r[f'itm{j}Per'] or 0); lines_.append((f'{num}x ' if num > 1 else '') + x + (f': {per}%' if int(r['randitmPopMax'] or 0) and 0 < per < 100 else ''))
    lo, hi = int(r['goldMin'] or 0), int(r['goldMax'] or 0)
    if hi and int(r['goldPopMax'] or 0): lines_.append(f'{lo:,} G' if lo == hi else f'{lo:,}-{hi:,} G')
    if barrel: return dict(k='barrel', e=QUEST_ID['A Rare Sense of Justice'], s=lines_)
    return dict(k='treasure', e=('torna_chests', t['data']['game_name'].replace('tbox_', 'torna_box_')), s=lines_)
def place(t):
    nm = next((x for x in PLACE_ID if norm(x) == norm(t['data']['name'])), None)
    if not nm: print('place without an entry', t['data']['name']); return None
    i, kind = PLACE_ID[nm]; e = ('torna_locations', i)
    return dict(k='camp' if nm in CAMPS else 'travel' if kind == 'Travel point' else 'secret' if kind else 'place', t=nm, e=e)
def gimmick(t):
    i = str(t['data']['game_id']); r = GMK[i]
    if i in SECRET_AT: x = SECRET_AT[i]; return dict(k='barney' if x['section'] == 'Barney Stones' else 'core', t=x['title'], e=('torna_secrets', x['id']), s=[f'Wave {j}: {w}' for j, w in enumerate(x['steps'], 1)])
    if 'qst7003' in r['name']: return quest_point('Lighting the Way', 'Lantern')
    need = opens(r)
    if 'shouki' in r['name'] or 'kikai' in r['name'] or not need or 'qst' in r['name']: return None       # miasma and machines are drawn as what they give
    name_, _, needs = need[0].partition(': '); return dict(k='gate', t=name_, s=[needs[0].upper() + needs[1:]])
CHESTS = {}
maps, used, seen_on, skipped = [], {}, collections.defaultdict(collections.OrderedDict), collections.Counter()
for m in sorted(NAV.maps(), key=lambda m: (region(m['data']['game_name']) == GORMOTT, region(m['data']['game_name']) == INSIDE, REGIONS.index(region(m['data']['game_name'])), m['data']['game_name'])):
    code = m['data']['game_name']; area = region(code); points_ = []
    feats = [(f, (near(f, 'MapFeature-MAP_TARGET') or [None])[0]) for f in near(m, 'MapFeature-MAP-Map')]
    clouds = [(flat(f), opens(GMK[str(t['data']['game_id'])])) for f, t in feats if t and t['type'] == 'InteractionPoint' and 'shouki' in GMK[str(t['data']['game_id'])]['name']]
    for f, t in feats:
        p = None
        if t is None:
            g_ = GRAVES.get(f['data'].get('game_id', ''))
            if g_:
                u = BY_ID[UM[clean(POPS[g_['en_popID']]['ene1ID'])]]; p = dict(k='unique', t=u['title'], e=UM[u['title']], s=[u['tag']])
        elif t['type'] == 'CollectionPoint': p = collect(t, min(clouds, key=lambda c: math.dist(c[0], flat(f)))[1] if clouds else [])
        elif t['type'] == 'TreasurePoint': p = chest(t)
        elif t['type'] == 'Location': p = place(t)
        elif t['type'] == 'InteractionPoint': p = gimmick(t)
        elif t['type'] == 'ClimbingPoint': p = dict(k='climb')
        elif t['type'] == 'JumpPoint': p = leap(t)
        elif t['type'] == 'ElevatorPoint': p = dict(k='elevator')
        elif t['type'] == 'DoorPoint': continue
        elif t['type'] == 'KeyItemPoint':
            i = t['data']['game_name']
            if i in SECRET_AT: p = dict(k='slate', t=SECRET_AT[i]['title'], e=('torna_secrets', SECRET_AT[i]['id']))
            else: p = quest_point(WANTED[KEYS_[i]], KEYS_[i])
        if p is None: skipped[t['type'] if t else 'no target'] += 1; continue
        p = point(f, p)
        if p not in points_: points_.append(p)      # two in one spot that give the same are one to the player
    points_ += [point(f, p) for f, p in doors(feats)]; thin_climbs(points_); points_.sort(key=lambda p: (ORDER.index(p['k']), p.get('t', ''), p['y']))
    name = m['data']['name'].replace(' (Map)', '').replace('Tornan Titan Interior - ', '').replace(', Royal Capital', '')
    head = area if area in (INSIDE, GORMOTT) else TORNA; where = f'Titan Interior: {name}' if area == INSIDE else name; mid = 'torna_' + code.replace('dlc3_', '')
    for p in points_:
        here = set(); p['dlc'] = True
        if 'e' in p: c, i = p.pop('e'); p.update(c=c, i=i); here.add((c, i))
        if p['k'] == 'treasure' and i not in CHESTS: CHESTS[i] = chest_entry(i, p.get('s', []), head, name, True)
        for s in p.get('s', []):
            q = re.match(r'Only during "(.+)"$', s)
            if q: used[q.group(1)] = QUEST_ID[q.group(1)]
            if s.startswith('Wave '): used.update({l['n']: ('torna_' + l['c'], l['i']) for l in unique(parts(s.split(': ')[1], 'enemy'), None, [s])}); continue
            x = re.sub(r'^\d+x |: \d+%$', '', s); e = ITEMS.get(x); base = re.sub(r' (I{1,3}|IV|V|VI)$', '', x)
            if not e and base in CORES: x, e = base, CORES[base]
            if e: used[x] = e; here.add(e)
        for e in here: seen_on[e].setdefault(mid, [where, 0])[1] += 1
    maps.append(dict(id=mid, name=name, region=head, url=SITE + m['id'], art=m['id'], points=points_))
for m, box in zip(maps, pictures([('torna/' + m['art'], os.path.join(ART, m['id'] + '.webp')) for m in maps])): m['art'] = box
L['torna_chests'] = list(CHESTS.values()); name_chests(L['torna_chests'], maps, 'torna_chests')
for x in L['torna_chests']:
    found = []
    for s in x['steps']:
        t_ = re.sub(r'^\d+x |: \d+%$', '', s); b_ = re.sub(r' (I{1,3}|IV|V|VI)$', '', t_); found += [(t_, *ITEMS[t_])] if t_ in ITEMS else [(b_, *CORES[b_])] if b_ in CORES else []
    links = unique(found, x['id'], x['steps'])
    if links: x['links'] = links
for n_, rows in L.items():
    for x in rows:
        on = seen_on.get((n_, x['id']))
        if on: x['maps'] = [dict(m=c, n=v[0], p=v[1]) for c, v in on.items()]
PLACES = {k: L[k] for k in ('torna_locations', 'torna_secrets')}
print('maps by name', {k: place_spots(L[k], PLACES, texts) for k in ('torna_story', 'torna_quests', 'torna_community', 'torna_shops')})
L['torna_maps'] = {'links': [dict(n=k, c=c, i=i) for k, (c, i) in sorted(used.items())], 'maps': maps}
print('maps', [(m['name'], m['region'], len(m['points'])) for m in maps]); print(collections.Counter(p['k'] for m in maps for p in m['points']), 'left out', dict(skipped))

for name, d in L.items():
    s = json.dumps(d, ensure_ascii=False, separators=(',', ':')); assert not re.search('[\u2013\u2014]', s) and not jp.search(s) and 'Utsuro' not in s, name
    open(os.path.join(DEST, name + '.json'), 'w', encoding='utf-8', newline='\n').write(s)
print({name: len(rows) for name, rows in L.items()}); print('\n'.join(WARN[:20]))
