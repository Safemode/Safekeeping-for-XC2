"""Says which story step has to be done before an entry opens, from hand/story_points.txt.

Runs after links.py, on the finished files. The step's id goes in `after`, and quests and heart-to-hearts name it
under "Available from".
"""
import json, os, re, sys
from core import REGION_CHAPTER
DEST = sys.argv[1]
LISTS = ['quests_side', 'quests_blade', 'quests_dlc', 'heart_to_hearts', 'merc_missions', 'uniques', 'secret_areas', 'hidden']
NAMED = LISTS[:4]
MERCS_FROM = 4


def load(name):
    with open(os.path.join(DEST, name + '.json'), encoding='utf-8') as f: return json.load(f)


STORY = load('story')
ORDER = {s['id']: n for n, s in enumerate(STORY)}
STEPS = {(s['chapter'], s['title']): s for s in STORY}
RULES = []
with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'hand', 'story_points.txt'), encoding='utf-8') as f:
    for line in f:
        if line.strip() and line[0] != '#':
            kind, what, chapter, step = [p.strip() for p in line.split(' | ')]
            RULES.append((kind, what, int(chapter), STEPS[int(chapter), step]))
used = set()


def region(entry):
    return next((r for r in REGION_CHAPTER if r == entry.get('section') or r in entry.get('location', '')), None)


def opens_in(entry, name):
    """The same as `opensIn` in WhatsNext.kt."""
    return entry.get('chapter') or max(REGION_CHAPTER.get(region(entry), 1), MERCS_FROM if name == 'merc_missions' else 1)


def party(entry, name):
    facts = dict((f[0], f[1]) for f in entry.get('facts', []))
    return re.split(', ', entry.get('detail', '').replace('Needs ', '') if name == 'heart_to_hearts' else facts.get('In the party', ''))


for name in LISTS:
    entries = load(name)
    for e in entries:
        chapter = opens_in(e, name)
        found = []
        for n, (kind, what, when, step) in enumerate(RULES):
            fits = {'region': region(e) == what, 'place': name != 'merc_missions' and what in e.get('location', ''),
                    'party': what in party(e, name), 'entry': name != 'merc_missions' and e['title'] == what,
                    'giver': name == 'merc_missions' and f' in {what}' in dict((f[0], f[1]) for f in e['facts'])['Unlocked by']}[kind]
            if not fits: continue
            if when == chapter: found.append(step); used.add(n)
            else: assert when < chapter or kind == 'party' and when == 8, f"{e['title']} is in chapter {chapter}, but {what} is in {when}"
        if not found: continue
        step = max(found, key=lambda s: ORDER[s['id']])
        e['after'] = step['id']
        if name in NAMED:
            e['chapter'] = chapter
            text = f"Chapter {chapter}, after {step['title']}"
            fact = next((f for f in e['facts'] if f[0] == 'Available from'), None)
            if fact: fact[1] = text
            else: e['facts'].insert(next((n for n, f in enumerate(e['facts']) if f[0].startswith(('Rewards', 'Answer', 'Ending'))), len(e['facts'])), ['Available from', text])
            # Not where the same words mean something else in the entry, as they would open the step there too.
            said = ' '.join([' '.join(f[1:]) for f in e['facts']] + e.get('steps', []))
            if said.count(step['title']) == 1 and all(l['n'] != step['title'] for l in e.get('links', [])):
                e.setdefault('links', []).append({'n': step['title'], 'c': 'story', 'i': step['id']})
    print(name, sum('after' in e for e in entries), 'of', len(entries), 'open partway through a chapter')
    with open(os.path.join(DEST, name + '.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump(entries, f, ensure_ascii=False, separators=(',', ':'))
idle = [RULES[n][:3] for n in range(len(RULES)) if n not in used]
assert not idle, f'story points nothing uses: {idle}'
