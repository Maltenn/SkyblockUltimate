"""Applies ux-settings-names.tsv to the lang files of the worktree given as argument. A text that changed since is reported and left."""
import json,sys
root=sys.argv[1]
rows=[l.rstrip("\n").split("\t") for l in open(sys.argv[2],encoding="utf-8") if l.strip() and not l.startswith("#")]
done=0
for space,key,now,new in rows:
    f=f"{root}/platform/src/main/resources/assets/{space}/lang/en_us.json"
    s=open(f,encoding="utf-8").read(); d=json.loads(s)
    if key in d:
        if d[key]==new: continue
        if d[key]!=now: print("CHANGED SINCE",key,"|",d[key],"| wanted",new); continue
        for ascii in (False,True):
            old=json.dumps(key)+": "+json.dumps(now,ensure_ascii=ascii)
            if old in s: s=s.replace(old,json.dumps(key)+": "+json.dumps(new,ensure_ascii=False)); break
        else: print("NOT FOUND",key); continue
    elif now: print("GONE",key); continue
    else: s=s.rstrip()[:-1].rstrip()+",\n  "+json.dumps(key)+": "+json.dumps(new,ensure_ascii=False)+"\n}\n"
    json.loads(s); open(f,"w",encoding="utf-8").write(s); done+=1
print(done,"applied")
