"""Finds the names of entries in a text. links.py uses it for the base game and torna.py for Torna."""
import collections, re

class Names:
    """[kinds] says which lists a kind of name may point at. The first list that has the name wins."""
    def __init__(self, kinds, lists, skip=lambda kind, title: False):
        self.index = {}
        for kind, names in kinds.items():
            self.index[kind] = {}
            for n in names:
                for x in lists[n]:
                    if not skip(kind, x['title']): self.index[kind].setdefault(x['title'].lower(), (n, x['id']))
        self.find = {k: re.compile(r'(?<!\w)(' + '|'.join(map(re.escape, sorted(v, key=len, reverse=True))) + r')(?!\w)', re.I) for k, v in self.index.items()}

    def scan(self, text, *kinds, sentence=True):
        """Every known name in [text], leaving out one that is only part of a longer name ("Tirkin Turf").
        The word before it may still have a capital when it starts a [sentence]."""
        out = []
        for kind in kinds:
            for m in self.find[kind].finditer(text):
                if not m.group(1)[0].isupper() and not m.group(1)[0].isdigit(): continue
                before = re.search(r"(\S+) $", text[:m.start()]); after = text[m.end():]
                starts = sentence and before and re.search(r'(^|[.;:] )$', text[:before.start()])
                if before and before.group(1)[0].isupper() and not starts and before.group(1)[-1] not in ',;:.': continue
                if re.match(r" [A-Z]", after) and not re.match(r' (Blade Quest|Aux|Lv)', after): continue
                out.append((m.group(1), *self.index[kind][m.group(1).lower()]))
        return out

    def quoted(self, text, kind='quest'):
        return [(q, *self.index[kind][q.lower()]) for q in re.findall(r'"([^"]+)"', text) if q.lower() in self.index[kind]]

    def parts(self, text, kind):
        """A comma separated list of whole names, some with a count in front."""
        out = []
        for p in text.split(', '):
            name = re.sub(r'^\d+x ', '', p.strip())
            if name.lower() in self.index[kind]: out.append((name, *self.index[kind][name.lower()]))
        return out

def texts(x): return [x.get('location', ''), x.get('detail', '')] + [f[1] for f in x.get('facts', [])] + x.get('steps', [])

def unique(links, own, texts):
    """One link per name, without the names that only ever stand inside a longer one, as the app would never show them."""
    seen = collections.OrderedDict()
    for name, n, i in links:
        if i != own: seen.setdefault(name, dict(n=name, c=n, i=i))
    if not seen: return []
    names = re.compile(r'(?<!\w)(' + '|'.join(map(re.escape, sorted(seen, key=len, reverse=True))) + r')(?!\w)')
    shown = {m for t in texts for m in names.findall(t)}
    return [l for name, l in seen.items() if name in shown]
