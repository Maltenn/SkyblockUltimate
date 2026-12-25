"""Replace player names and ids in a /sbu recording. Usage: scrub.py in.jsonl out.jsonl"""
import sys,json,re,collections
sys.stdout.reconfigure(encoding="utf-8")
src,dst=sys.argv[1],sys.argv[2]
lines=[json.loads(l) for l in open(src,encoding='utf-8')]
RANK=r'\[(?:VIP\+?|MVP\+{0,2}|YOUTUBE|ADMIN|GM|MOD|HELPER|PIG\+{3}|INNIT|OWNER|STAFF)\]'
names=collections.Counter()
def texts(o):
    f=o['fact']; t=o['type']
    if t=='chat': yield f['text']
    elif t=='scoreboard': yield f['title']; yield from f['lines']
    elif t=='tab_list': yield f['header']; yield f['footer']; yield from f['entries']
    elif t=='menu_opened': yield f['title']
    elif t=='title': yield f['text']
    elif t=='menu_contents':
        for it in f['items']: yield it['name']; yield from it['lore']
for o in lines:
    for g in texts(o):
        p=g['plain']
        for m in re.finditer(RANK+r' ([A-Za-z0-9_]{3,16})\b',p): names[m.group(1)]+=1
        if o['type']=='tab_list':
            m=re.match(r'^(?:\[\d+\] )?([A-Za-z0-9_]{3,16})(?: .*)?$',p)
            if m and (p.startswith('[') or '(Offline' in p or m.group(0)==m.group(1)): names[m.group(1)]+=1
# a tab entry may cut a long name short ("sigilwe" for "sigilwet"): find full words that extend one
allwords=collections.Counter()
for o in lines:
    for g in texts(o): allwords.update(re.findall(r'[A-Za-z0-9_]{3,16}',g['plain']))
for n in list(names):
    if len(n)>=6:
        for w in allwords:
            if w!=n and w.startswith(n) and len(w)<=16: names[w]+=1
names.pop('Player',None)
profiles=[e for o in lines if o['type']=='entities' for e in o['fact']['entities']
          if e['kind']=='player_profile']
names.update(e['name'] for e in profiles if e.get('name'))
order=sorted(names,key=lambda n:(-len(n),n))
alias={n:f'Player{i+1}' for i,n in enumerate(sorted(names))}
for e in profiles:
    e['name']=alias.get(e.get('name'),'Player0')
    e['texture']=f"00000000-0000-4000-8000-{int(e['name'][6:]):012x}"
print('names:',len(alias))
def plain_re(n): return re.compile(r'(?<![A-Za-z0-9_])'+re.escape(n)+r'(?![A-Za-z0-9_])')
def fmt_re(n): return re.compile(r'(?:(?<=§.)|(?<![A-Za-z0-9_]))'+r'(?:§.)*'.join(re.escape(c) for c in n)+r'(?![A-Za-z0-9_])')
pres=[(plain_re(n),alias[n]) for n in order]; fres=[(fmt_re(n),alias[n]) for n in order]
UUID=re.compile(r'[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}')
def fix(g):
    p,f=g['plain'],g['formatted']
    for r,a in pres: p=r.sub(a,p)
    for r,a in fres: f=r.sub(a,f)
    g['plain']=UUID.sub('00000000-0000-0000-0000-000000000000',p)
    g['formatted']=UUID.sub('00000000-0000-0000-0000-000000000000',f)
for o in lines:
    for g in texts(o): fix(g)
# looks for the quest menus (since 2026-12-24) never name a player on purpose: drop one that does after all
lines=[o for o in lines if o['type']!='entity_look' or not any(r.search(o['fact']['name']) for r,a in pres)]
# pet identities (since 2026-12-23): other ids, but twins stay apart and a pet stays the same pet
pets={}
for o in lines:
    if o['type']!='menu_contents': continue
    for it in o['fact']['items']:
        pet=it.get('pet')
        if pet and pet.get('uuid'):
            pet['uuid']=pets.setdefault(pet['uuid'],f'00000000-0000-4000-9000-{len(pets)+1:012x}')
# the rest: chat hovers, party members' account ids, names in entity tags. Made-up ids stay as they are, one id stays one id
ids={}; seen={}
KEEP=('plain','formatted','kind','role','itemId','skyblockId','serverType','mode')
def rest(v,key=None):
    if isinstance(v,dict): return {k:rest(x,k) for k,x in v.items()}
    if isinstance(v,list): return [rest(x,key) for x in v]
    if not isinstance(v,str) or key in KEEP: return v
    if v in seen: return seen[v]
    was=v
    for (p,a),(f,_) in zip(pres,fres): v=f.sub(a,p.sub(a,v))
    seen[was]=UUID.sub(lambda m: m[0] if m[0].startswith('00000000-') else ids.setdefault(m[0],f'00000000-0000-4000-a000-{len(ids)+1:012x}'),v)
    return seen[was]
for o in lines: o['fact']=rest(o['fact'])
with open(dst,'w',encoding='utf-8',newline='\n') as out:
    for o in lines: out.write(json.dumps(o,ensure_ascii=False,separators=(',',':'))+'\n')
# leftovers to review by eye
left=collections.Counter()
for o in lines:
    for g in texts(o):
        for m in re.finditer(RANK+r' ([A-Za-z0-9_]{3,16})',g['plain']):
            if not m.group(1).startswith('Player'): left[m.group(0)]+=1
print('ranked names left:',left.most_common(10))
raw=open(dst,encoding='utf-8').read()
print('original names still present:',[n for n in names if re.search(r'(?<![A-Za-z0-9_])'+re.escape(n)+r'(?![A-Za-z0-9_])',raw.replace('§',' '))])
