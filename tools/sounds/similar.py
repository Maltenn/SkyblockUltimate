"""For each moment: closest pairs by MFCC shape + envelope, to spot options that would be hard to tell apart."""
import json,glob,sys,numpy as np,librosa,soundfile as sf
sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)))
def vec(p):
    x,sr=sf.read(p);x=x.mean(1).astype(np.float32);x=x[:int(sr*3.2)]
    m=librosa.feature.mfcc(y=np.pad(x,(0,max(0,2048-len(x)))),sr=sr,n_mfcc=14,hop_length=256)[1:]
    e=np.sqrt(np.interp(np.linspace(0,1,24),np.linspace(0,1,max(2,len(x)//200)),np.array([np.abs(x[i*200:(i+1)*200]).max() if len(x)>400 else 0 for i in range(max(2,len(x)//200))])))
    return np.concatenate([m.mean(1)/25,m.std(1)/40,e*1.5/max(e.max(),1e-6)*.5,[np.log2(len(x)/sr+.02)]])
for d in sorted(glob.glob('final/*/')):
    mo=d.split('/')[1];P=json.load(open(f'picks/{mo}.json'));r=list(P[0]['clips'])[0]
    V=[vec(f'{d}{n:02d}_{r}.wav') for n in range(1,len(P)+1)];D=sorted((float(np.linalg.norm(V[i]-V[j])),i+1,j+1) for i in range(len(V)) for j in range(i))
    print(mo,'median',round(np.median([a for a,_,_ in D]),2),[(round(a,2),P[i-1]['title'],P[j-1]['title']) for a,i,j in D[:3]])
