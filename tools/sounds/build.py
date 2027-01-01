import json,glob,os,subprocess,numpy as np,soundfile as sf,sys
sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)));import lib
B=__import__('os').environ.get('SND','/home/user/snd')+'/';SR=44100;OGG=__import__('os').path.dirname(__import__('os').path.abspath(__file__))+'/../../platform/src/main/resources/assets/skyblockultimate/sounds/ui/'
M=[ # id, name, when, group, play pattern, today {role:ogg}, note about today
('click','Button click','Any button in any menu. You hear this more than everything else together.','Menus','many',{'main':'click'},''),
('tab','Change tab or page','Moving between tabs, pages and categories.','Menus','many',{'main':'click'},'Today it is the button click.'),
('slide','Slider step','A tiny tick for every step while you drag a slider.','Menus','fast',{'main':'slide'},''),
('switch','Switch on and off','Turning a setting on, then off.','Menus','pair',{'on':'switch_on','off':'switch_off'},''),
('menu','Menu opens and closes','Opening a chest menu or one of ours, then closing it.','Menus','pair',{'open':'open','close':'close'},''),
('deny','Not possible','You click something that cannot be done.','Menus','once',{'main':'deny'},'We have this sound, but nothing plays it yet.'),
('item','Pick up and put down an item','Lifting an item out of a slot, then placing it.','Menus','pair',{'up':'pick_up','down':'put_down'},''),
('typing','Typing','Letters, space, delete and Enter in chat, search and signs. Off by default.','Menus','type',{'k1':'key_1','k2':'key_2','k3':'key_3','k4':'key_4','k5':'key_5','space':'space','delete':'delete','enter':'enter'},''),
('notice','Small news','A gentle heads-up. Nothing to do right away.','Notices','once',{'main':'notice'},''),
('ready','Something is ready','A timer ran out, a commission or the Forge is done.','Notices','once',{'main':'timer'},''),
('person','Somebody wants you','A party invite or a message from a player.','Notices','once',{'main':'notice'},'Today it is the same as small news.'),
('warning','Warning','Something is starting to go wrong.','Notices','once',{'main':'warning'},''),
('danger','Danger, act now','A boss attack you have to answer this second.','Notices','once',{'main':'warning'},'Today it is the same as the warning.'),
('coins','Coins come in','A sale or a profit.','Rewards','some',{'main':'coins'},''),
('done','Small goal done','A quest step or a small task is ticked off.','Rewards','once',{'main':'timer'},'Today it is the same as something being ready.'),
('record','New record','A personal best, a faster boss kill.','Rewards','once',{'main':'level_up'},'Today it is the level up sound.'),
('level_up','Level up','First an early level, then the same thing at a high level, where there is more of it.','Rewards','pair',{'low':'level_up'},'Today every level sounds the same.'),
('max_level','Last level of a skill','The one time a skill is finished. The same object as your level up, doing what it never did before.','Rewards','once',{'main':'level_up'},'Today it is the level up sound.'),
('unlock','Something unlocks','A new collection, recipe or area.','Rewards','once',{'main':'level_up'},'Today it is the level up sound.'),
('rare_drop','Rare drop','Quick, and clearly not a normal pickup.','Rewards','once',{'main':'rare_drop'},''),
('huge_drop','Huge drop','The one you tell your friends about. Up to three seconds.','Rewards','once',{'main':'huge_drop'},''),
('rare_mob','Rare mob near you','Something rare is close. Look around.','In the world','once',{'main':'rare_mob'},''),
('trail','Collecting the guide dots','One dot about every half second while you walk.','In the world','walk',{'k%d'%i:'dot_light_%d'%i for i in range(1,6)},'You picked this one on December 29. Change it only if something here beats it.'),
('terminal','Right click in a terminal','Each correct click in a dungeon puzzle.','In the world','many',{'main':'notice'},'Off by default today.'),
('terminal_done','Terminal solved','The last click of a dungeon puzzle.','In the world','once',{'main':'level_up'},'Off by default today.'),
('npc','An NPC speaks','A new line appears in the dialogue box.','In the world','some',None,'Silent today.')]
def peaks(x,d,n):
    m=np.abs(x).max(1);e=np.array([m[int(i*len(m)/n):max(int(i*len(m)/n)+1,int((i+1)*len(m)/n))].max() for i in range(n)]);return [int(round(99*v)) for v in np.sqrt(e/max(e.max(),1e-6))]
def sprite(name,clips,lo=34):
    pos=.1;out=[np.zeros((int(.1*SR),2))];R=[]
    for x in clips:
        d=len(x)/SR;n=int(np.clip(round(d*70),lo,90));R.append([round(pos,4),round(d,4),peaks(x,d,n)]);gap=np.zeros((int(.25*SR),2));out+=[x,gap];pos+=(len(x)+len(gap))/SR
    w=f'/tmp/{name}.wav';sf.write(w,np.concatenate(out),SR);subprocess.run(['ffmpeg','-v','error','-y','-i',w,'-c:a','libmp3lame','-b:a','128k',f'{B}page/audio/{name}.mp3'],check=True);os.remove(w);return R
D=[];now=[];nowref=[]
import render
for id,name,when,group,pat,today,tn in M:
    P=json.load(open(f'{B}picks/{id}.json'));clips=[];refs=[]
    for n,o in enumerate(P,1):
        for r in o['clips']:
            x,_=sf.read(f'{B}final/{id}/{n:02d}_{r}.wav');clips.append(x);refs.append((n-1,r))
    R=sprite(id,clips,12 if id in('typing','trail') else 34);O=[dict(t=o['title'],w=o['what'],b=int(bool(o.get('bold'))),c={}) for o in P]
    for (i,r),c in zip(refs,R):O[i]['c'][r]=c
    D.append(dict(id=id,name=name,when=when,group=group,pat=pat,tn=tn,today=None,o=O))
    for r,f in (today or {}).items():
        x=lib.load(OGG+f+'.ogg',mono=False);l=render.loud(x);x=x*10**((render.LEVEL[id]-l)/20);now.append(x/max(1,np.abs(x).max()/.95));nowref.append((len(D)-1,r))
for (i,r),c in zip(nowref,sprite('today',now)):
    D[i]['today']=D[i]['today'] or {};D[i]['today'][r]=c
json.dump(D,open(B+'page/data.json','w'),separators=(',',':'))
print(len(D),sum(len(d['o']) for d in D),{f:os.path.getsize(f)//1024 for f in glob.glob(B+'page/audio/*')})
