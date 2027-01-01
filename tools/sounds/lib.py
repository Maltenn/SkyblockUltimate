import numpy as np, soundfile as sf, subprocess, librosa, warnings
warnings.filterwarnings('ignore')
SR=44100
def load(path, sr=SR, t0=0, t1=None, mono=True):
    a=['ffmpeg','-v','error','-ss',str(t0),'-i',path]
    if t1 is not None: a+=['-t',str(t1-t0)]
    a+=['-vn','-ac','1' if mono else '2','-ar',str(sr),'-f','f32le','-']
    x=np.frombuffer(subprocess.run(a,capture_output=True,timeout=60).stdout,np.float32).copy()
    return x if mono else x.reshape(-1,2)
def envelope(x,sr=SR,win=.005):
    h=int(sr*win); n=max(1,len(x)//h)
    return np.sqrt((x[:n*h].reshape(n,h)**2).mean(1)+1e-12) if len(x)>=h else np.array([1e-6])
def active(x,sr=SR,db=-40):
    e=envelope(x,sr); pk=e.max(); on=np.where(e>pk*10**(db/20))[0]
    return on[0]*.005,(on[-1]+1)*.005
def onsets(x,sr=SR):
    """Hits: rises of >=8 dB over the previous 30 ms that reach within 22 dB of the peak, 35 ms apart."""
    e=20*np.log10(envelope(x,sr)+1e-9); pk=e.max(); out=[]
    for i in range(len(e)):
        prev=e[max(0,i-6):i].min() if i else -120
        if e[i]>pk-22 and e[i]-prev>=8 and (not out or i*.005-out[-1]>=.035): out.append(round(i*.005,3))
    return out
def pitch_share(x,sr=SR):
    """Share of 40 ms frames (within 30 dB of peak) with a clear steady period, and the pitch slope in semitones."""
    n=int(.04*sr);h=n//2; pk=np.abs(x).max()+1e-9; f=[];tot=0
    for i in range(0,len(x)-n,h):
        w=x[i:i+n]
        if np.sqrt((w**2).mean())<pk*10**(-36/20): continue
        tot+=1; w=w*np.hanning(n); S=np.abs(np.fft.rfft(w,2*n))**2; ac=np.fft.irfft(S)[:n]; ac/=ac[0]+1e-12
        lo=sr//2500;hi=sr//90; k=lo+ac[lo:hi].argmax()
        if ac[k]>.62 and ac[:k].min()<.1: f.append(sr/k)
    if not tot: return 0,0
    sl=0
    if len(f)>3: 
        q=12*np.log2(np.array(f)); a=len(q)//3; sl=float(np.median(q[-a:])-np.median(q[:a]))
    return len(f)/tot,sl
def features(x,sr=SR):
    if len(x)<200: return None
    a,b=active(x,sr); y=x[int(a*sr):int(b*sr)]
    if len(y)<64: return None
    S=np.abs(np.fft.rfft(y))**2; fr=np.fft.rfftfreq(len(y),1/sr); t=S.sum()+1e-12
    e=envelope(x,sr); noise=np.percentile(e,8)
    i=e.argmax(); p,sl=pitch_share(y,sr)
    after=e[i:]; k=np.where(after<e[i]*.1)[0]
    return dict(len=round(b-a,3),start=round(a,3),attack_ms=round((i*.005-a)*1000),decay20_ms=round(k[0]*5) if len(k) else round(len(after)*5),
      hits=onsets(y,sr)[:24],centroid=round(float((S*fr).sum()/t)),low=round(float(S[fr<200].sum()/t),2),harsh=round(float(S[(fr>2500)&(fr<5500)].sum()/t),2),
      high=round(float(S[fr>7000].sum()/t),2),pitched=round(p,2),slope=round(sl,1),noise_db=round(float(20*np.log10(noise/e.max()+1e-9))))
