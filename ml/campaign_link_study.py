"""Does linking by shared indicators catch scams the message model missed? Real UCI SMS, out-of-fold scores, near-duplicates removed."""
import json,re,random,sys,statistics as st
rows=[r for r in json.load(open(sys.argv[1],encoding='utf-8'))['rows'] if r[0]=='uci']
seen=set();U=[]
for s,y,p,t,x in rows:
    k=re.sub(r'[^a-z0-9]+',' ',x.lower()).strip()
    if k not in seen: seen.add(k); U.append((y,p,t,x))
def ind(x):
    x=x.lower(); out=set()
    for h in re.findall(r'(?:https?://|www\.)([a-z0-9.-]+\.[a-z]{2,})',x): out.add('h:'+h.removeprefix('www.'))
    for d in re.findall(r'(?<![\d.£$])\d[\d ]{3,13}\d(?![\d.])',x):
        d=d.replace(' ',''); 
        if 5<=len(d)<=13: out.add('n:'+d)
    return out
D=[(y,p,t,ind(x)) for y,p,t,x in U]; n1=sum(y for y,*_ in D); n0=len(D)-n1
from collections import Counter
cnt=Counter(i for y,_,_,I in D if y for i in I)
print('unique msgs',len(D),'scam',n1,'| scams with an indicator',sum(bool(I) for y,_,_,I in D if y),'| scams sharing one with another scam',sum(any(cnt[i]>1 for i in I) for y,_,_,I in D if y))
def run(order,retro,two):
    flagged={};hit=set();held={}
    for k in order:
        y,p,t,I=D[k]; f=p>=t
        if not f and any(i in flagged for i in I): f=True; 
        if f:
            hit.add(k)
            if p>=t:
                for i in I:
                    flagged[i]=1
                    if retro: hit|=held.get(i,set())
        else:
            for i in I: held.setdefault(i,set()).add(k)
    return sum(D[k][0] for k in hit)/n1,sum(1-D[k][0] for k in hit)/n0,len(hit)
base=[k for k in range(len(D)) if D[k][1]>=D[k][2]]
print('model only  recall %.4f fpr %.4f missed %d'%(sum(D[k][0] for k in base)/n1,sum(1-D[k][0] for k in base)/n0,n1-sum(D[k][0] for k in base)))
for retro in(False,True):
    R=[]
    for s in range(50):
        o=list(range(len(D)));random.Random(s).shuffle(o);R.append(run(o,retro,0))
    print('linked retro' if retro else 'linked live ','recall %.4f (sd %.4f) fpr %.4f missed %.1f'%(st.mean(r[0] for r in R),st.pstdev(r[0] for r in R),st.mean(r[1] for r in R),n1*(1-st.mean(r[0] for r in R))))
