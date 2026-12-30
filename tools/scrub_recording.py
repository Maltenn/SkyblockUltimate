"""Replace player names, account ids and server ids in a /sbu recording. Usage: scrub.py in.jsonl out.jsonl"""
import sys,json,re,collections,itertools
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
# menus also name players without a rank: co-op lists, collection contributions, bank history, sellers, profiles
NAME=r'([A-Za-z0-9_]{3,16})'
LINE=re.compile(r"(?:.* ago by |.* coins(?: each)?(?: \(total [^)]*\))? by |(?:Player|Seller|Buyer|Bidder|Owner): |Co-op with )"+NAME+r"|(?:To )?"+NAME+r"'s (?:Profile|Museum)")
BLOCKS=(('Co-op Contributions:',re.compile(NAME+r': [\d.,]+[kMB]?')),('Co-op with ',re.compile(r'- '+NAME)))
for o in lines:
    if o['type']=='menu_opened': pages=[[o['fact']['title']['plain']]]
    elif o['type']=='menu_contents': pages=[[g['plain'] for g in [it['name'],*it['lore']]] for it in o['fact']['items']]
    else: continue
    for page in pages:
        block=None
        for p in map(str.strip,page):
            if not p: block=None
            m=LINE.fullmatch(p) or (block and block.fullmatch(p))
            if m: names[next(g for g in m.groups() if g)]+=1
            block=next((r for start,r in BLOCKS if p.startswith(start)),block)
# what a chat line shows under the mouse names players too: the co-op partners of a profile, with or without a rank
PARTNER=re.compile(r'- '+NAME)
for o in lines:
    if o['type']!='chat': continue
    for hover in o['fact'].get('hover') or ():
        page=re.sub('§.','',hover)
        names.update(re.findall(RANK+r' ([A-Za-z0-9_]{3,16})\b',page))
        if 'Co-op partners:' in page:
            names.update(m.group(1) for p in page.split('\n') if (m:=PARTNER.fullmatch(p.strip())))
# lines that name a player without a rank: chat, name tags and what stands under the mouse (long recording of 2026-12-30)
ANYWHERE=re.compile(r"^ ?☠ "+NAME+r" (?:was |fell |died|burned |drowned|suffocated|disconnected)|\[Auction\] "+NAME+r" (?:bought|bid|purchased|collected) "
    r"|(?:Friend|Guild|Officer|Party|Co-op) > "+NAME+r" (?:joined|left)|(?:Buyer|Purchased by|[Ss]old to|Bought by|Spawned by):? "+NAME+r"\b|^"+NAME+r"'s? SLAYER BOSS$",re.M)
def unranked(o):
    f=o['fact']
    if o['type']=='entities': yield from (e['name'] for e in f['entities'] if e.get('name') and e['kind']=='name_tag')
    else:
        yield from (g['plain'] for g in texts(o))
        yield from f.get('hover') or ()
for o in lines:
    for t in unranked(o):
        for m in ANYWHERE.finditer(re.sub('§.','',t)): names[next(g for g in m.groups() if g)]+=1
# words that stand where a name does: "the [VIP] rank", "sold to the ..."
for word in ('rank','the','your','you','You','Unknown','None'): names.pop(word,None)
# a tab entry may cut a long name short ("Exampl" for "Example1"): find full words that extend one
allwords=collections.Counter()
for o in lines:
    for g in texts(o): allwords.update(re.findall(r'[A-Za-z0-9_]{3,16}',g['plain']))
for n in list(names):
    if len(n)>=6:
        for w in allwords:
            if w!=n and w.startswith(n) and len(w)<=16: names[w]+=1
profiles=[e for o in lines if o['type']=='entities' for e in o['fact']['entities']
          if e['kind']=='player_profile']
names.update(e['name'] for e in profiles if e.get('name'))
# silent recordings (since 2026-12-29): the players around, and the heads on the dungeon map
people=[e for o in lines if o['type']=='people' for e in o['fact']['players']]
people+=[e for o in lines if o['type']=='dungeon_map' for e in o['fact']['marks']]
names.update(e['name'] for e in people if e.get('name'))
# names made up by an earlier run stay as they are, so a scrubbed recording can go through again
made={n for n in names if re.fullmatch(r'Player\d*',n)}
for n in made: del names[n]
order=sorted(names,key=lambda n:(-len(n),n))
free=(n for n in (f'Player{i}' for i in itertools.count(1)) if n not in allwords)
alias={n:next(free) for n in sorted(names)}
alias.update((n,n) for n in made if n!='Player')
for e in profiles:
    e['name']=alias.get(e.get('name'),'Player0')
    e['texture']=f"00000000-0000-4000-8000-{int(e['name'][6:]):012x}"
for e in people:
    if e.get('name'): e['name']=alias.get(e['name'],'Player0')
print('names:',len(names))
# one pattern for all names: a long recording has hundreds of names and hundreds of thousands of texts
NOBODY='(?!)'
PLAIN=re.compile(r'(?<![A-Za-z0-9_])(?:'+('|'.join(map(re.escape,order)) or NOBODY)+r')(?![A-Za-z0-9_])')
FORMATTED=re.compile(r'(?:(?<=§.)|(?<![A-Za-z0-9_]))(?:'+('|'.join(r'(?:§.)*'.join(n) for n in order) or NOBODY)+r')(?![A-Za-z0-9_])')
def plain(t): return PLAIN.sub(lambda m: alias[m[0]],t)
def formatted(t): return FORMATTED.sub(lambda m: alias[re.sub('§.','',m[0])],t)
UUID=re.compile(r'[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}')
# server ids: "mini123AB" in the location and in chat is "m123AB" in the sidebar, where colors may stand between the
# characters. One server stays one server. "§m" is a style, not a sidebar id
SERVER=re.compile(r'(?:(?<=§.)|(?<![A-Za-z0-9_§]))(mini|mega|[mM])((?:(?:§.)*\d)+(?:(?:§.)*[A-Z]){1,3})(?![A-Za-z0-9_])')
servers={}
def server(m):
    colors=''.join(re.findall('§.',m[2]))
    return m[1]+colors+servers.setdefault(re.sub('§.','',m[2]),f'{len(servers)+1}A')
def fix(g):
    p,f=plain(g['plain']),formatted(g['formatted'])
    g['plain']=SERVER.sub(server,UUID.sub('00000000-0000-0000-0000-000000000000',p))
    g['formatted']=SERVER.sub(server,UUID.sub('00000000-0000-0000-0000-000000000000',f))
for o in lines:
    for g in texts(o): fix(g)
# looks for the quest menus (since 2026-12-24) never name a player on purpose: drop one that does after all
lines=[o for o in lines if o['type']!='entity_look' or not PLAIN.search(o['fact']['name'])]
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
KEEP=('plain','formatted','kind','role','itemId','skyblockId','serverType','mode','colors')
def rest(v,key=None):
    if isinstance(v,dict): return {k:rest(x,k) for k,x in v.items()}
    if isinstance(v,list): return [rest(x,key) for x in v]
    if not isinstance(v,str) or key in KEEP: return v
    if v in seen: return seen[v]
    was=v
    v=SERVER.sub(server,formatted(plain(v)))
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
print('original names still present:',sorted(set(names)&set(re.findall('[A-Za-z0-9_]+',raw.replace('§',' ')))))
