import re,sys,collections
rep=sys.argv[1]; headA=sys.argv[2]
L=[l.rstrip('\n') for l in open(rep,errors='replace')]
loop=[l for l in L if l.startswith('LOOP '+headA+' ')][0]
tasks={}
for m in re.finditer(r'([0-9A-F]+)->\[([^\]]*)\]',loop[len('LOOP '+headA+' tasks '):]):
    ex=[tuple(int(x,16) for x in e.split('<-')) for e in m.group(2).split(', ') if e]
    tasks[int(m.group(1),16)]=ex
print('tasks',len(tasks),'exits total',sum(len(v) for v in tasks.values()))
nex=collections.Counter(len(set(t for t,f in v)) for v in tasks.values())
print('distinct exit targets per task',sorted(nex.items()))
ent={}  # last per (routine,addr)
for l in L:
    if l.startswith('ENTRY '):
        p=l.split(); ent[(p[1],int(p[2],16))]=(p[3][6:],int(p[4][5:]))
fam=[k for k in ent if k[0]==headA or int(k[0],16) in tasks]
print('family entries',len(fam), collections.Counter(k[0]==headA for k in fam))
tk=sorted(tasks)
import bisect
def taskof(a):
    i=bisect.bisect_right(tk,a)-1
    return tk[i] if i>=0 else None
exit_to=collections.defaultdict(set)
for t,v in tasks.items():
    for to,fr in v: exit_to[to].add(t)
kinds=collections.Counter(); ex_kinds={}
addrs=sorted(set(k[1] for k in fam))
for a in addrs:
    own=a in tasks; xt=a in exit_to; 
    sib = any(t!=taskof(a) for t in exit_to.get(a,()))
    k=('taskentry' if own else 'interior')+('+exitTarget' if xt else '')
    ex_kinds[a]=k; kinds[k]+=1
print('distinct addrs',len(addrs),dict(kinds))
cause=collections.Counter(ent[k][0] for k in fam); print('cause',dict(cause))
callers=set()
for l in L:
    if l.startswith('CALLER '):
        p=l.split(); callers.add((int(p[1],16),int(p[3],16)))
exitsites={(fr,to) for v in tasks.values() for to,fr in v}
byk=collections.Counter(); 
for s,t in callers:
    if t in ex_kinds:
        byk[(ex_kinds[t],'exit-site' if (s,t) in exitsites else 'other')]+=1
print('caller sites into family addrs',sum(byk.values()))
for k,v in sorted(byk.items()): print(k,v)
print('callers total distinct',len(callers),'to non-family',sum(1 for s,t in callers if t not in ex_kinds))
# tail of task entries
sz={a:ent[(headA,a)][1] for a in tasks if (headA,a) in ent}
print('task-entry tails known',len(sz),sorted(sz.values())[len(sz)//2] if sz else 0,sum(sz.values()),max(sz.values()) if sz else 0)
cnt=collections.Counter(len(v) for v in tasks.values()); print('exits per task hist',sorted(cnt.items()))
# size estimate by span
span={}
for i,t in enumerate(tk):
    span[t]=max([f for to,f in tasks[t]]+[t])-t+3
print('est sum span bytes',sum(span.values()),'small<=64:',sum(1 for v in span.values() if v<=64),' <=256',sum(1 for v in span.values() if v<=256))
single=[t for t,v in tasks.items() if len(set(to for to,f in v))==1]
print('tasks with a single distinct exit target',len(single))
print('single-target tasks whose target is 8206 (head loop top?)',sum(1 for t in single if tasks[t][0][0]==0x8206))
tgt=collections.Counter(to for v in tasks.values() for to,f in v); print('top exit targets',[(hex(a),c) for a,c in tgt.most_common(6)])
print('---- callers after first dispatch')
seen=set(); first=True; post=[]; cnt=0
started=False
for l in L:
    if l.startswith('ENTRY '+headA+' '):
        a=l.split()[2]
        if a in seen and False: pass
        started=True
    if l.startswith('CALLER ') and started:
        p=l.split(); post.append((int(p[1],16),int(p[3],16)))
# first 139 callers right after first emission = head start switch
head_start=set(post[:139]); rest=post[139:]
print('head-start switch callers',len(head_start),'rest',len(rest),'distinct rest',len(set(rest)))
inspan=lambda s: any(t<=s<=t+span[t] for t in tasks)
cl=collections.Counter()
for s,t in set(rest):
    k='exitpair' if (s,t) in exitsites else ('fromTask' if inspan(s) else 'fromOutside/head')
    cl[(k, 'toTaskEntry' if t in tasks else ('toFamilyInterior' if t in ex_kinds else 'toNonFamily'))]+=1
for k,v in sorted(cl.items()): print(k,v)
print('---- interior and indegree')
ind=collections.defaultdict(set)
for t,v in tasks.items():
    for to,fr in v: ind[to].add(t)
inter=[a for a in addrs if a not in tasks]
print('interior',[(hex(a),ent[(headA,a)][0] if (headA,a) in ent else '?',hex(taskof(a)),len(ind.get(a,()))) for a in inter])
nt=[a for a in tasks if a not in exit_to]; print('task entries not exit target',[hex(a) for a in nt])
d=collections.Counter(min(len(ind.get(a,())),4) for a in tasks); print('task in-degree from other tasks (4=4+)',sorted(d.items()))
d1=[a for a in tasks if len(ind.get(a,()))==1 and a not in nt]
print('in-degree 1 tasks',len(d1),'of which with single distinct exit',sum(1 for a in d1 if len({to for to,f in tasks[a]})==1))
print('exits to 8206',sum(1 for v in tasks.values() for to,f in v if to==0x8206),'tasks exiting to 8206',sum(1 for v in tasks.values() if any(to==0x8206 for to,f in v)))
print('tasks that exit only to 8206',sum(1 for v in tasks.values() if {to for to,f in v}=={0x8206}))
print('exits whose target is the head 9F25 or inside head (non-task target)',sum(1 for v in tasks.values() for to,f in v if to not in tasks and to not in addrs))
