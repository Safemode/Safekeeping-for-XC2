"""Adds what the Nintendo Switch 2 Edition brought: MOMO, three quests and Merc Assault.

The published game tables predate it, so the facts here come from the Xeno Series Wiki, in this app's
own words. Runs before bd6.py, which builds field skills, favorites and the rest from these lists.
"""
import json
import re

L = lambda n: json.load(open(f'out/{n}.json', encoding='utf-8'))


def save(n, d):
    json.dump(d, open(f'out/{n}.json', 'w', encoding='utf-8'), ensure_ascii=False)
    print(n, len(d))


def nodes(effects, needs, rings=None):
    """needs: None for a node that opens with its ring, else text or (text with {n}, count)."""
    out = []
    for i, (e, need) in enumerate(zip(effects, needs)):
        n = dict(t=rings[i] if rings else i + 1, e=e)
        if isinstance(need, tuple):
            n['r'] = need[0].format(n=f'{need[1]:,}')
            if need[1] > 1:
                n['n'] = need[1]
            else:
                n['r'] = n['r'].replace('items', 'item')
        elif need:
            n['r'] = need
        out.append(n)
    return out


def times(text, counts):
    return [None] + [(text, c) for c in counts]


def steps(text, values):
    return [text.format(v) for v in values]


def chart(blade, dark, skills, fields):
    end = ' (Dark)' if dark else ''
    use = lambda name, counts: times(f'Use {name}{end} {{n}} times', counts)
    cols = [
        ('key', 'Affinity', 'Affinity', nodes(
            [f'Opens ring {i} of the chart' for i in range(1, 6)],
            [None, 'Reach 100 trust', 'Reach 700 trust', 'Reach 2,000 trust', 'Finish "The Home of the Soul"'])),
        ('sp1', 'Star Strike' + end, 'Special 1', nodes(
            steps('+{}% damage to launched enemies', (100, 110, 120, 130, 150)), use('Star Strike', (5, 10, 20, 30)))),
        ('sp2', 'Freeze Shock' + end, 'Special 2', nodes(
            steps('Specials raise Affinity by {}', (60, 70, 80, 90, 100)), use('Freeze Shock', (3, 5, 10, 15)))),
        ('sp3', 'Angel Arrow' + end, 'Special 3', nodes(
            steps('Hits drop a small HP Potion, with a {}% chance of 2', (60, 70, 80, 90, 100)),
            use('Angel Arrow', (2, 3, 7, 10)))),
    ]
    cols += [(f'bs{i + 1}', n, 'Battle Skill', nodes(e, r)) for i, (n, e, r) in enumerate(skills)]
    cols += [(f'fs{i + 1}', n, 'Field Skill', nodes([f'{n} Lv. {j + 1}' for j in range(len(r))], r, t))
             for i, (n, t, r) in enumerate(fields)]
    return dict(id=blade, columns=[dict(key=k, name=n, kind=c, nodes=v) for k, n, c, v in cols])


SYSTEM = steps('{}% chance to add an element in a Blade Combo', (60, 70, 80, 90, 100))
RARE = steps('+{}% enemy item drop rate', (60, 70, 80, 90, 100))
SALVAGE = 'Salvage {n} times (total)'
charts = L('charts')
charts.append(chart('bl_momo', False, [
    ('100-Series System', SYSTEM, [None, ('Take part in {n} Blade Combos', 5), ('Take part in {n} Blade Combos', 7),
                                   ('Finish {n} Blade Combos', 3), ('Use {n} Chain Attacks', 10)]),
    ('Rare Hunter', RARE, times(SALVAGE, (5, 10, 15, 15))),
    ('Heart Recharge', steps('+{}% Special recharge after canceling', (20, 25, 30, 35, 40)),
     times('Heal {n} HP with Specials', (4000, 12000, 150000, 400000))),
], [
    ('Light Mastery', (1, 3, 4), [('Pick up {n} HP Potions', 15), ('Raise Affinity in battle {n} times', 5),
                                  ('Raise Affinity in battle {n} times', 10)]),
    ('100-Series Observation', (1, 3, 4), [None, ('Use {n} Art items in a pouch with MOMO engaged', 6),
                                           ("Use {n}x Master's Curry in a pouch with MOMO engaged", 2)]),
    ('Ancient Wisdom', (1, 3, 5), [('Collect {n} Mechanical collectibles', 20),
                                   ('Collect {n} Mechanical collectibles', 40), ('Salvage {n} treasures', 10)]),
]))
charts.append(chart('bl_momo_i', True, [
    ('100-Series System', SYSTEM, times('Fight {n} battles', (10, 20, 30, 40))),
    ('Rare Hunter', RARE, times(SALVAGE, (5, 10, 15, 20))),
    ('D.S.S.S.', steps("{}% chance to ignore the enemy's guard", (60, 70, 80, 90, 100)),
     times('Land {n} finishing blows', (20, 20, 30, 40))),
], [
    ('Dark Mastery', (1, 3, 4), [('Talk to people {n} times (total)', 100), ('Talk to people {n} times (total)', 200),
                                 ('Walk {n} steps (total)', 400000)]),
    ("Girls' Talk", (1, 2, 3, 4, 5), [('Use {n} Literature items in a pouch with MOMO (i) engaged', c) for c in (1, 2, 4, 4)]
     + [('Use {n}x Mumuni the Littlepon in a pouch with MOMO (i) engaged', 3)]),
    ('Superstrength', (1, 2, 3, 4, 5), [('Finish {n} Merc Missions', c) for c in (2, 4, 6, 8, 10)]),
]))
save('charts', charts)

SPECIALS = [
    '345-552% damage, physical, +100/110/120/130/150% damage to launched enemies',
    '500-725% damage, ether, Specials raise Affinity by 60/70/80/90/100',
    '675-918% damage, ether, Hits drop a small HP Potion, with a 60/70/80/90/100% chance of 2',
]


def blade(id, name, element, pdef, edef, types, items, arts, skills, field, dark):
    end = ' (Dark)' if dark else ''
    names = ['Star Strike', 'Freeze Shock', 'Angel Arrow']
    return dict(id=id, name=name, element=element, weapon='Bunnie', role='HLR', orbs=3,
                stats='Ether +40%, HP, Dexterity and Agility +5% (both modes together)', pdef=pdef, edef=edef,
                how="Pretty Core Crystal, from the quest \"Tora's Secret Stash\"", merc='Peach Blossoms', favTypes=types,
                favItems=items, arts=arts, specials=[[n + end, s] for n, s in zip(names, SPECIALS)],
                lv4='Crown End' + end, skills=skills, field=field, sw2=True)


blades = L('blades')
sys_skill = ['100-Series System', '60/70/80/90/100% chance to add an element in a Blade Combo']
rare_skill = ['Rare Hunter', '+60/70/80/90/100% enemy item drop rate']
blades += [
    blade('bl_momo', 'MOMO', 'Light', 5, 35, ['Staple Foods', 'Art'],
          ["Master's Curry (Fonsa Myma)", 'Sparkling Snowglobe (Argentum Trade Guild)'],
          ['Nullify Reaction', 'Debuff Cancel', 'Absorb Damage'],
          [sys_skill, rare_skill, ['Heart Recharge', '+20/25/30/35/40% Special recharge after canceling']],
          ['Light Mastery', '100-Series Observation', 'Ancient Wisdom'], False),
    blade('bl_momo_i', 'MOMO (i)', 'Dark', 10, 25, ['Staple Foods', 'Literature'],
          ["Master's Curry (Fonsa Myma)", 'Mumuni the Littlepon (Argentum Trade Guild)'],
          ['Critical Up', 'Accuracy Up', 'Arts Plus'],
          [sys_skill, rare_skill, ['D.S.S.S.', "60/70/80/90/100% chance to ignore the enemy's guard"]],
          ['Dark Mastery', "Girls' Talk", 'Superstrength'], True),
]
save('blades', blades)

side = L('quests_side')
side += [
    dict(id='q_sw2_toras_secret_stash', title="Tora's Secret Stash", location="Tora's House, Torigoth",
         section='Gormott Province', chapter=2, sw2=True, detail='Gives the Pretty Core Crystal, which awakens MOMO.',
         facts=[['Given by', 'Tora'], ['Available from', 'Chapter 2, once Poppi is awake']],
         steps=['Awaken MOMO from the Pretty Core Crystal and put her in the party', "Talk to Tora at Tora's House"]),
    dict(id='q_sw2_vandhams_other_ask', title="Vandham's Other Ask", location='Mercenary HQ, Garfont Village',
         section='Kingdom of Uraya', chapter=4, sw2=True,
         detail='Unlocks Merc Assault, and the new designs for Pyra and Mythra.',
         facts=[['Given by', 'Yew'], ['Requires', "Vandham's Last Wish"]],
         steps=['Clear a Merc Assault mission', 'Talk to Yew at Mercenary HQ']),
]
save('quests_side', side)
quests = L('quests_blade')
quests.append(
    dict(id='q_sw2_the_home_of_the_soul', title='The Home of the Soul', location="Near Loska's Gap, Kingdom of Uraya",
         section='MOMO', chapter=6, sw2=True, detail="Bring MOMO's 100-Series Observation to Lv. 3 before you start.",
         facts=[['Blade', 'MOMO'], ['Available from', 'Chapter 6'],
                ['Party needed', 'Nia, Tora, Mòrag, Zeke, Pyra, Dromarch, Poppi α, Brighid, Pandoria, MOMO'],
                ['Rewards', '11,910 G, 13,460 EXP, 478 SP, 3x Dilaton Chip, Beta Scope']],
         steps=['Defeat 3x Bandit at Stone Gate Ruins', 'Look for the stolen lifestone at the Old Quarry',
                'Defeat the Bandit Chief and 3 Bandits at the Old Quarry', 'Go to Elmos Square, Tantal',
                'Ask the Town Youth and the Town Boy about Rose', 'Ask the Town Girl about Rose', "Talk to Rose at Anastatia's",
                'Look for traces at Sekis Pillar (100-Series Observation Lv. 3)', 'Defeat 3x Rooka Ansel at Sekis Pillar',
                "Talk to Rose at Anastatia's", 'Look for Lazarus at the Old Quarry, Uraya']))
save('quests_blade', quests)

misc = L('misc_items')
at = next(i for i, x in enumerate(misc) if x['title'] == 'Ebullient Core Crystal') + 1
misc.insert(at, dict(id='core_sw2_pretty', title='Pretty Core Crystal', section='Core Crystals', detail='Awakens MOMO', sw2=True))
save('misc_items', misc)

# Which Merc Missions can be played as Merc Assault, how hard, and the extra crystal.
assault = {}
for line in open('hand/merc_assault.txt', encoding='utf-8'):
    if '|' in line and line[0] != '#':
        name, hard, crystal = line.rstrip('\n').split('|')
        assault[name.lower()] = (hard, crystal)
missions = L('merc_missions')
for m in missions:
    a = assault.pop(m['title'].lower(), None)
    if a:
        m['facts'].append(['Merc Assault (Switch 2)', f'Difficulty {a[0]} of 10, bonus {a[1]} Core Crystal'])
assert not assault, assault
save('merc_missions', missions)
