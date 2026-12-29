"""Writes pull_odds.json: the odds of each random rare Blade, and what tells the five save groups apart.

A save file is in one of five groups, which the game never shows. Each group has its own odds, so which Blades a player
has says which group is likely. `found` is how often each Blade is among the first n in each group, counted over
simulated save files. The rules are the Xeno Series Wiki's: https://www.xenoserieswiki.org/wiki/Core_Crystal

Needs numpy.
"""
import json, os, sys
import numpy as np
from core import T, clean
DEST = sys.argv[1]
RUNS, CRYSTALS, NEW_FILE = 8000, 700, 20
rows = T('BLD_RareList')
with open(os.path.join(DEST, 'rare_blades.json'), encoding='utf-8') as f: blades = {b['title']: b for b in json.load(f)}
# The ones a Core Crystal of any kind can give. The rest come from their own crystal first.
RANDOM = [r for r in rows if blades.get(clean(r['Blade']), {}).get('location', '').startswith(('Any Core Crystal', 'Random'))]
names = [clean(r['Blade']) for r in RANDOM]
# T-elos and the New Game Plus Blades have to wait, and have the same odds in every group.
later = [bool(r.get('Condition')) for r in RANDOM]
first = [i for i, l in enumerate(later) if not l]
assert len(first) == NEW_FILE and first == list(range(NEW_FILE)), names
odds = np.array([[float(r[f'Prob{g}']) for g in range(1, 6)] for r in RANDOM])


def pity(group):
    """The pity Blades of a group, 1-5. A bug gives every group but the first the ones meant for the group before."""
    meant = max(group - 1, 1)
    return [i for i in first if RANDOM[i][f'Assure{meant}'] == '1']


def simulate(group, rng):
    p = odds[:NEW_FILE, group - 1] / 100
    is_pity = np.zeros(NEW_FILE, bool); is_pity[pity(group)] = True
    owned = np.zeros((RUNS, NEW_FILE), bool); count = np.zeros(RUNS, int); points = np.zeros(RUNS); every = np.arange(RUNS)
    among = np.zeros((NEW_FILE, NEW_FILE)); reached = np.zeros(NEW_FILE)
    mix = rng.dirichlet([6, 3, 1], RUNS)  # Mostly Common Core Crystals, some Rare, few Legendary.
    for n in range(CRYSTALS):
        u = rng.random(RUNS); kind = (u > mix[:, 0]).astype(int) + (u > mix[:, 0] + mix[:, 1])
        points += np.array([5, 25, 50])[kind]
        tries = rng.random(RUNS) < np.array([.24, .99, .99])[kind]
        boost = np.array([1, 1.5, 3])[kind] * (1.05 + .25 * n / CRYSTALS)  # Luck, which grows with the party.
        hit = (rng.random((RUNS, NEW_FILE)) < p * boost[:, None]) & ~owned & tries[:, None]
        # Of several, the Blade with the lowest odds wins.
        got = np.where(hit.any(1), np.where(hit, p + rng.random(hit.shape) * 1e-6, 9).argmin(1), -1)
        left = is_pity & ~owned; due = (got < 0) & (points >= 100) & left.any(1)
        draw = -np.log(rng.random((RUNS, NEW_FILE))) / np.where(left, p, 1e-12)
        got = np.where(due, draw.argmin(1), got)
        new = every[got >= 0]; owned[new, got[new]] = True; count[new] += 1; points[new] = 0
        for run in new: among[count[run] - 1] += owned[run]
        reached += np.bincount(count[new] - 1, minlength=NEW_FILE)
    # Never quite 0 or 1, so that no Blade alone rules a group out.
    return [[round(float(x), 4) for x in (among[k] + 1) / (reached[k] + 2)] for k in range(NEW_FILE - 1)]


rng = np.random.default_rng(2)
data = dict(
    blades=[dict(id=blades[n]['id'], odds=[float(x) for x in odds[i]], **({'sw2': 0.5} if n == 'KOS-MOS' else {}), **({'later': True} if later[i] else {})) for i, n in enumerate(names)],
    pity=[[blades[names[i]]['id'] for i in pity(g)] for g in range(1, 6)],
    found=[simulate(g, rng) for g in range(1, 6)])
with open(os.path.join(DEST, 'pull_odds.json'), 'w', encoding='utf-8', newline='\n') as f: json.dump(data, f, separators=(',', ':'))
print('pull odds:', len(names), 'Blades,', sum(later), 'later;', [[names[i] for i in pity(g)] for g in range(1, 6)])
