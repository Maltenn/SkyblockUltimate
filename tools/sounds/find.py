#!/usr/bin/env python3
"""find.py 'ratchet|pawl' [--not 'x|y'] [--len 0.03 0.4] [--hits 1 3] [--maxpitch .4] [--maxharsh .5] [--maxnoise -30] [--per 2] [--n 40] [--sort len]
Searches title, path and tags. --per: at most so many files per origin."""
import argparse,csv,json,re,collections
B=__import__('os').environ.get('SND','/home/user/snd')+'/raw/'
a=argparse.ArgumentParser();a.add_argument('q');a.add_argument('--not',dest='no');a.add_argument('--len',nargs=2,type=float,default=[0,999]);a.add_argument('--hits',nargs=2,type=int,default=[0,99])
a.add_argument('--maxpitch',type=float,default=1);a.add_argument('--maxharsh',type=float,default=1);a.add_argument('--maxnoise',type=float,default=0);a.add_argument('--per',type=int,default=2);a.add_argument('--n',type=int,default=40);a.add_argument('--sort',default='')
o=a.parse_args()
F={}
for l in open(B+'features.jsonl'):
    p,f=json.loads(l)
    if f: F[p]=f
c=collections.Counter();out=[];tot=0
for r in csv.DictReader(open(B+'index.tsv'),delimiter='\t',quoting=csv.QUOTE_NONE):
    t=r['path']+' '+r['original_title_or_description']+' '+re.sub(r'kind=[^;]*;','',r['tags'])
    if not re.search(o.q,t,re.I) or (o.no and re.search(o.no,t,re.I)) or r['path'] not in F: continue
    f=F[r['path']]
    if not(o.len[0]<=f['len']<=o.len[1] and o.hits[0]<=len(f['hits'])<=o.hits[1] and f['pitched']<=o.maxpitch and f['harsh']<=o.maxharsh and f['noise_db']<=o.maxnoise): continue
    tot+=1;c[r['origin_url']]+=1
    if c[r['origin_url']]>o.per: continue
    out.append((r,f))
if o.sort: out.sort(key=lambda z:z[1][o.sort])
print(tot,'match; showing',min(len(out),o.n),'of',len(out))
for r,f in out[:o.n]:
    print(f"{r['path']}\n   {r['original_title_or_description'][:110]} | {r['author'][:24]} | {r['origin_url'][-50:]}\n   len {f['len']} start {f['start']} att {f['attack_ms']}ms dec {f['decay20_ms']}ms hits {f['hits'][:10]} cen {f['centroid']} low {f['low']} harsh {f['harsh']} high {f['high']} pitch {f['pitched']}/{f['slope']} noise {f['noise_db']}")
