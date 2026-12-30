import sys,re
from collections import defaultdict
def rd(f):
    d={}
    for l in open(f,errors='replace'):
        if ' => ' in l: k,v=l.rstrip('\n').split(' => ',1); d[k]=v
    return d
a,b=rd(sys.argv[1]),rd(sys.argv[2]); g=defaultdict(list)
noise=set(); 
if len(sys.argv)>3 and sys.argv[3]!='-':
    c=rd(sys.argv[3]); noise={k for k in a if a.get(k)!=c.get(k)}
for k in b:
    if k not in a:
        if re.match(r'\S+ (REMOVE|PREP|HOME)',k): g[('—',b[k][:150])].append(k)
        continue
    if a[k]!=b[k] and k not in noise: g[(a[k][:90],b[k][:150])].append(k)
print('比對',len(set(a)&set(b)),'不同',sum(map(len,g.values())),'只有Paper',len(set(a)-set(b)))
for (x,y),ks in sorted(g.items(),key=lambda t:-len(t[1])): 
    u=defaultdict(list)
    for k in ks: t,n=k.split(' ',1); u[n].append(t)
    print(f'\n[{len(ks)}] Paper: {x}\n     Foliage: {y}'); 
    for n,t in list(u.items())[:int(sys.argv[4]) if len(sys.argv)>4 else 12]: print('      ',n[:110],'/'.join(t))
