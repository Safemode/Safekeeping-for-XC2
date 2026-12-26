"""Reads hand/quest_choices.txt: the answers to give in a quest, and how to reach each of its endings."""
import re


def load(prefix):
    quests = {}; cur = None
    for line in open('hand/quest_choices.txt', encoding='utf-8'):
        line = line.strip(); head = re.match(r'# ((?:torna_quest|q)_\S+) \| (.+)', line)
        if head:
            cur = dict(title=head[2], answers=[], endings=[])
            assert head[1] not in quests, head[1]
            quests[head[1]] = cur
        elif line and line[0] != '#':
            name, text = line.split(' = ', 1); end = re.match(r'@(\d) (.+)', name)
            if end:
                assert int(end[1]) == len(cur['endings']) + 1, line
                cur['endings'].append((end[2], text))
            else: cur['answers'].append((name, text))
    assert all(len(q['endings']) in (0, 2) for q in quests.values())
    return {k: v for k, v in quests.items() if k.startswith(prefix)}


def add(quests, items, rewards):
    """[rewards] gives a quest id's two sets of rewards. The second is empty unless the quest can end two ways."""
    seen = set()
    for item in items:
        choice = quests.get(item['id']); first, second = rewards(item['id'])
        assert not second or choice and choice['endings'], f"{item['id']} {item['title']} ends two ways: {second}"
        if not choice: continue
        seen.add(item['id'])
        assert re.sub(r'\W', '', choice['title']) == re.sub(r'\W', '', item['title']), (choice['title'], item['title'])
        at = [i for i, f in enumerate(item['facts']) if f[0] == 'Rewards']; at = at[0] if at else len(item['facts'])
        item['facts'][at:at] = [[f'Answer: {name}', text] for name, text in choice['answers']]
        if choice['endings']:
            item['facts'] = [f for f in item['facts'] if f[0] != 'Rewards']; at += len(choice['answers'])
            item['facts'][at:at] = [f for n, ((name, text), got) in enumerate(zip(choice['endings'], (first, second)), 1)
                                    for f in ([f'Ending {n}: {name}', text], [f'Rewards for ending {n}', ', '.join(got) or 'Trust only'])]
    assert seen == set(quests), f'no such quest: {set(quests) - seen}'
