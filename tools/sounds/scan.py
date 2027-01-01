import csv,json,sys,glob
from concurrent.futures import ProcessPoolExecutor
sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__))); import lib,numpy as np
B=__import__('os').environ.get('SND','/home/user/snd')+'/'; M=glob.glob(B+'models/sherpa*/')[0]; T=None
def tagger():
    global T
    if T is None:
        import sherpa_onnx as s
        T=s.AudioTagging(s.AudioTaggingConfig(model=s.AudioTaggingModelConfig(ced=M+'model.int8.onnx',num_threads=1),labels=M+'class_labels_indices.csv',top_k=5))
    return T
def tag(x16):
    if len(x16)<16000: x16=np.pad(x16,(0,16000-len(x16)))
    t=tagger(); st=t.create_stream(); st.accept_waveform(16000,x16/(np.abs(x16).max()+1e-9)*.5); return [(e.name,round(e.prob,2)) for e in t.compute(st)]
def one(p):
    try:
        x=lib.load(B+'raw/'+p,t1=30); f=lib.features(x)
        if not f: return p,None
        return p,f
    except Exception as e: return p,{'error':str(e)}
if __name__=='__main__':
    r=[x['path'] for x in csv.DictReader(open(B+'raw/index.tsv'),delimiter='\t',quoting=csv.QUOTE_NONE)]
    if len(sys.argv)>1: r=r[:int(sys.argv[1])]
    with ProcessPoolExecutor(4) as ex, open(B+'raw/features.jsonl','w') as o:
        for p,f in ex.map(one,r,chunksize=8):
            o.write(json.dumps([p,f])+'\n')
