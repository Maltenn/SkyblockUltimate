import json,glob,collections,sys
u=collections.defaultdict(set)
for f in glob.glob(__import__('os').environ.get('SND','/home/user/snd')+'/picks/*.json'):
    for o in json.load(open(f)):
        for ps in o['clips'].values():
            for p in ps:u[p['path']].add(f.split('/')[-1][:-5])
for p,m in sorted(u.items()):
    if len(m)>1 or '-a' in sys.argv: print(p,sorted(m))
