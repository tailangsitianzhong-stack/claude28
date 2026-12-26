import sys, numpy as np
from PIL import Image, ImageDraw
x=np.fromfile(sys.argv[1],dtype=np.float32); sr=22050; hop=512; n=2048
frames=1+(len(x)-n)//hop
win=np.hanning(n)
idx=np.arange(n)[None,:]+hop*np.arange(frames)[:,None]
M=np.abs(np.fft.rfft(x[idx]*win,axis=1)).astype(np.float32)
f=np.fft.rfftfreq(n,1/sr); t=np.arange(frames)*hop/sr+n/2/sr
def band(a,b): return np.sqrt((M[:,(f>=a)&(f<b)]**2).sum(1))
rms=np.sqrt((x[idx]**2).mean(1)); low=band(20,150); mid=band(150,2000); high=band(2000,11000)
L=np.log1p(10*M); flux=np.maximum(0,np.diff(L,axis=0,prepend=L[:1])).sum(1)
def smooth(v,s):
    k=max(1,int(s*sr/hop)); return np.convolve(v,np.ones(k)/k,'same')
on=np.maximum(0,flux-smooth(flux,0.5))
# tempo
fps=sr/hop
def tempo(seg):
    s=seg-seg.mean(); ac=np.correlate(s,s,'full')[len(s)-1:]
    lags=np.arange(int(fps*60/200),int(fps*60/55))
    bpm=60*fps/lags; w=np.exp(-0.5*(np.log2(bpm/110)/0.9)**2)
    sc=ac[lags]*w; order=np.argsort(sc)[::-1]
    out=[]
    for i in order:
        if all(abs(bpm[i]-b)>6 for b,_ in out): out.append((bpm[i],sc[i]/sc[order[0]]))
        if len(out)==3: break
    return [(round(float(b),1),round(float(v),2)) for b,v in out]
print("tempo all",tempo(on))
for a in range(0,int(t[-1]),15):
    m=(t>=a)&(t<a+15)
    if m.sum()>fps*6: print(f"tempo {a}-{a+15}",tempo(on[m]))
print("per 2s: time  rms_db low mid high onsets/s")
ref=np.percentile(rms,99)
peaks=[i for i in range(2,len(on)-2) if on[i]==on[i-2:i+3].max() and on[i]>np.percentile(on,85)]
for a in np.arange(0,t[-1],2):
    m=(t>=a)&(t<a+2)
    db=20*np.log10(rms[m].mean()/ref+1e-6)
    np_=sum(1 for p in peaks if a<=t[p]<a+2)/2
    print(f"{a:5.0f} {db:6.1f} {low[m].mean()/low.max():.2f} {mid[m].mean()/mid.max():.2f} {high[m].mean()/high.max():.2f} {np_:.1f}")
# section boundaries: jumps of timbre and level (4 s before against 4 s after)
edges=np.geomspace(40,11000,25)
B=np.stack([np.log1p(M[:,(f>=a)&(f<b)].sum(1)) for a,b in zip(edges[:-1],edges[1:])],1)
w=int(4*fps)
C=np.cumsum(np.vstack([np.zeros(B.shape[1]),B]),axis=0)
nov=np.zeros(frames)
for i in range(w,frames-w):
    nov[i]=np.linalg.norm((C[i+w]-C[i])/w-(C[i]-C[i-w])/w)
b=[]
for i in np.argsort(nov)[::-1]:
    if all(abs(t[i]-u)>6 for u,_ in b) and nov[i]>0: b.append((float(t[i]),float(nov[i])))
    if len(b)==10: break
print("changes at", [(round(u,1),round(v,2)) for u,v in sorted(b)])
# biggest sudden hits
jump=smooth(rms,0.1); d=np.zeros_like(jump); k=int(0.5*fps)
d[k:]=jump[k:]-jump[:-k]
h=[]
for i in np.argsort(d)[::-1]:
    if all(abs(t[i]-u)>3 for u in h): h.append(float(t[i]))
    if len(h)==8: break
print("sudden rises", sorted(round(u,2) for u in h))
# picture
W,H=1600,520; im=Image.new("RGB",(W,H),(16,16,20)); d_=ImageDraw.Draw(im); dur=len(x)/sr
for px in range(W):
    seg=x[int(px/W*len(x)):int((px+1)/W*len(x))]
    if len(seg): d_.line([(px,100-seg.max()*95),(px,100-seg.min()*95)],fill=(120,200,255))
F=np.geomspace(30,11000,300)
cols=(t/dur*W).astype(int)
S_=np.zeros((300,W)); cnt=np.zeros(W)
R=20*np.log10(M+1e-4)
binof=np.clip(np.searchsorted(f,F),0,len(f)-1)
for i in range(frames):
    c=min(W-1,cols[i]); S_[:,c]+=R[i,binof]; cnt[c]+=1
S_/=np.maximum(cnt,1)
v=np.clip((S_-(S_.max()-60))/60,0,1)[::-1]
rgb=np.stack([np.clip(v*2,0,1),np.clip(v*2-0.7,0,1),np.clip(0.3+v*0.4-v*v*0.5,0,1)],2)
im.paste(Image.fromarray((rgb*255).astype(np.uint8)),(0,200))
for s in range(0,int(dur),10):
    px=int(s/dur*W); d_.line([(px,500),(px,510)],fill=(255,255,255)); d_.text((px+2,506),f"{s}s",fill=(255,255,255))
im.save(sys.argv[2])
