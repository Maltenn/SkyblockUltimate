#!/usr/bin/env python3
"""map.py <path under raw/> [t0 t1]: where things happen in a file, so a cut can be chosen. One char per step, 0-9 = level in 6 dB steps (9 loudest)."""
import sys;sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__)));import lib,numpy as np
p=sys.argv[1];t0=float(sys.argv[2]) if len(sys.argv)>2 else 0;t1=float(sys.argv[3]) if len(sys.argv)>3 else None
x=lib.load(__import__('os').environ.get('SND','/home/user/snd')+'/raw/'+p,t0=t0,t1=t1);d=len(x)/44100;st=max(.005,round(d/240,3));e=20*np.log10(lib.envelope(x,win=st)+1e-9);pk=e.max()
print(f'{d:.3f}s, one char = {st*1000:.0f} ms');s=''.join(str(int(max(0,9-(pk-v)//6))) for v in e)
for i in range(0,len(s),80): print(f'{t0+i*st:7.3f} {s[i:i+80]}')
print('hits',[round(t0+h,3) for h in lib.onsets(x)][:60])
