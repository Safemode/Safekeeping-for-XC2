"""Turns hand/spoilers.txt into spoilers.json. Fails on a name or entry that is no longer in the data."""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))


def build(out):
    lists = {}
    for name in sorted(os.listdir(out)):
        if name.endswith('.json') and name != 'spoilers.json':
            with open(os.path.join(out, name), encoding='utf-8') as f:
                lists[name[:-5]] = f.read()

    def named(scope):
        if scope == 'all': return list(lists)
        if scope == 'main': return [n for n in lists if not n.startswith('torna_')]
        names = [n.strip() for n in scope.split(',')]
        for n in names: assert n in lists, f'spoilers: no list {n}'
        return names

    chapters, terms, entries = [], [], {}
    with open(os.path.join(HERE, 'hand', 'spoilers.txt'), encoding='utf-8') as f:
        rows = [[p.strip() for p in line.split('|')] for line in f if line.strip() and not line.startswith('#')]
    for kind, *row in rows:
        if kind == 'chapters':
            chapters += named(row[0])
            continue
        chapter, scope, text = int(row[0]), row[1], row[2]
        names = named(scope)
        if kind == 'term':
            assert any(text in lists[n] for n in names), f'spoilers: {text} is nowhere in {scope}'
            terms.append({'text': text, 'chapter': chapter,
                          **({} if scope == 'all' else {'main': True} if scope == 'main' else {'lists': names})})
            continue
        items = json.loads(lists[names[0]])
        at = [i for i, x in enumerate(items) if x['title'] == text]
        assert len(at) == 1, f'spoilers: {len(at)} entries called {text} in {scope}'
        hidden = items[at[0]:] if kind == 'from' else [items[at[0]]]
        entries.setdefault(scope, {}).update({x['id']: chapter for x in hidden})
    # A longer name goes first, so that a name inside it can't leave the rest standing.
    terms.sort(key=lambda t: (-len(t['text']), t['text']))
    with open(os.path.join(out, 'spoilers.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump({'chapters': chapters, 'terms': terms, 'entries': entries}, f, ensure_ascii=False,
                  separators=(',', ':'))
    print('spoilers', len(terms), 'terms', sum(map(len, entries.values())), 'entries')


if __name__ == '__main__':
    build(sys.argv[1])
