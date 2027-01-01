#!/usr/bin/env python3
"""render.py <moment> [option number]: cuts picks/<moment>.json to clips/<moment>/NN_role.wav, measures every clip, tags what a listening model hears, and prints problems."""
import sys,json,os,csv;sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)));import lib,scan,numpy as np,soundfile as sf,pyloudnorm as pl,librosa
from scipy.signal import butter,sosfiltfilt
B=__import__('os').environ.get('SND','/home/user/snd')+'/';SR=44100
LEVEL=dict(terminal_done=-24,slide=-32,click=-27,tab=-27,typing=-29,trail=-30,terminal=-28,npc=-29,item=-27,switch=-26,menu=-26,deny=-25,coins=-27,notice=-25,ready=-24,person=-24,done=-24,warning=-22,danger=-20,rare_mob=-22,record=-23,level_up=-22,unlock=-23,rare_drop=-22,max_level=-21,huge_drop=-21)
MAXLEN=dict(terminal_done=.9,slide=.09,click=.16,tab=.28,typing=.25,trail=.2,terminal=.2,npc=.4,item=.35,switch=.45,menu=.75,deny=.5,coins=.7,notice=1,ready=1.3,person=1.1,done=.9,warning=1.1,danger=1,rare_mob=1.5,record=1.6,level_up=1.6,unlock=1.8,rare_drop=1.2,max_level=3,huge_drop=3.2)
IDX={r['path']:r for r in csv.DictReader(open(B+'raw/index.tsv'),delimiter='\t',quoting=csv.QUOTE_NONE)}
def part(p):
    assert p['path'] in IDX,'not in index: '+p['path']
    t0=p.get('t0',0);t1=p.get('t1');x=lib.load(B+'raw/'+p['path'],t0=max(0,t0),t1=t1,mono=False)
    r=p.get('rate',1);assert .8<=r<=1.25
    if r!=1:x=librosa.resample(x.T,orig_sr=int(SR*r),target_sr=SR).T
    i=max(1,int(SR*p.get('fade_in',.001)));o=max(1,int(SR*p.get('fade_out',.02)));i=min(i,len(x)//2);o=min(o,len(x)//2)
    x=x.copy();x[:i]*=np.linspace(0,1,i)[:,None];x[-o:]*=(np.cos(np.linspace(0,np.pi,o))/2+.5)[:,None]
    pk=np.abs(x).max()+1e-9
    return x/pk*10**(p.get('gain_db',0)/20)
def loud(x):
    y=np.pad(x,((0,max(0,int(SR*.45)-len(x))),(0,0)));m=pl.Meter(SR,block_size=.4);return max(m.integrated_loudness(y),-70)
def clip(parts,level):
    xs=[(int(p.get('at',0)*SR),part(p)) for p in parts];n=max(a+len(x) for a,x in xs);m=np.zeros((n,2),np.float32)
    for a,x in xs:m[a:a+len(x)]+=x
    hp=max([p.get('highpass',45) for p in parts]);m=sosfiltfilt(butter(2,hp,'hp',fs=SR,output='sos'),m,axis=0)
    lp=min([p.get('lowpass',16000) for p in parts]);m=sosfiltfilt(butter(2,lp,'lp',fs=SR,output='sos'),m,axis=0)
    a,b=lib.active(m.mean(1)) if np.abs(m.mean(1)).max()>1e-6 else (0,len(m)/SR);m=m[int(a*SR):min(len(m),int((b+.01)*SR))];k=min(len(m)//4,200);m[-k:]*=np.linspace(1,0,k)[:,None]
    for _ in range(3):
        m=m*10**((level-loud(m))/20);c=.7;h=np.abs(m)>c*.6  # soft knee: never above 0.7
        m=np.where(h,np.sign(m)*(c*.6+(c*.4)*np.tanh((np.abs(m)-c*.6)/(c*.4))),m)
    return m
def main(mo,only=None):
    P=json.load(open(f'{B}picks/{mo}.json'));os.makedirs(f'{B}final/{mo}',exist_ok=True);mp=f'{B}final/{mo}/measure.json';M=json.load(open(mp)) if os.path.exists(mp) else {}
    for n,o in enumerate(P,1):
        if only and n!=only: continue
        for role,parts in o['clips'].items():
            key=f'{n:02d}_{role}'
            try: x=clip(parts,LEVEL[mo])
            except Exception as e: print(key,'ERROR',e);continue
            sf.write(f'{B}final/{mo}/{key}.wav',x,SR,subtype='PCM_16');y=x.mean(1);f=lib.features(y);f['lufs']=round(loud(x),1);f['peak']=round(float(np.abs(x).max()),2)
            f['heard']=[(a,b) for a,b in scan.tag(librosa.resample(y.astype(np.float32),orig_sr=SR,target_sr=16000)) if b>.05];M[key]=f
            w=[]
            if f['len']>MAXLEN[mo]:w.append(f"LONG>{MAXLEN[mo]}")
            if f['pitched']>.5:w.append('PITCHED')
            if f['harsh']>.55:w.append('HARSH')
            if f['noise_db']>-22 and f['len']>.25:w.append('NOISY')
            if f['attack_ms']>60:w.append('SLOW START')
            if f['lufs']<LEVEL[mo]-3:w.append('TOO QUIET')
            print(key,'|',o['title'],'|',f"len {f['len']} att {f['attack_ms']} dec {f['decay20_ms']} hits {f['hits'][:8]} cen {f['centroid']} low {f['low']} harsh {f['harsh']} pitch {f['pitched']} noise {f['noise_db']} lufs {f['lufs']} | hears",', '.join(f'{a} {b}' for a,b in f['heard'][:3]),'|',' '.join(w))
    json.dump(M,open(mp,'w'))
if __name__=='__main__': main(sys.argv[1],int(sys.argv[2]) if len(sys.argv)>2 else None)
