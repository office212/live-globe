# medians of all runs, side by side
import re, sys, collections, statistics as st
D = collections.defaultdict(list); order = []; seen = set()
def add(v, n, k, x):
    if k not in order: order.append(k)
    D[(v, n, k)].append(float(x))
for l in open(sys.argv[1], errors='ignore'):
    m = re.search(r'LAB_L (\w+) (first|again|compiled) r\d (.*)', l)
    if not m: continue
    v, n, t = m.groups(); taps = None
    if (x := re.match(r'TotalTime: (\d+)', t)): add(v, n, 'activity shown', x[1])
    elif (x := re.search(r'stage (\S+) at=(\d+) took=(-?\d+)', t)): add(v, n, 'stage ' + x[1], x[3])
    elif (x := re.search(r'until (\w+): total=(\d+) longest=(\d+) over100=(\d+)', t)): add(v, n, 'main blocked to ' + x[1], x[2]); add(v, n, 'longest block to ' + x[1], x[3])
    elif (x := re.search(r'answered_ms=(\d+)', t)):
        add(v, n, 'tap answered', x[1])
        if (r := (v, n, re.search(r' r(\d) ', l)[1])) not in seen: seen.add(r); add(v, n, 'first tap answered', x[1])
    elif (x := re.search(r'(GlobeFirstFrame|GlobeHiRes) \S+?=(\d+)', t)): add(v, n, x[1], x[2])
    elif (x := re.search(r'avg=([\d.]+)ms', t)): add(v, n, 'globe frame avg', x[1])
vs = sys.argv[2:]
for n in ('first', 'again', 'compiled'):
    print('LAB_T == %s open ==  median ms (n)' % n, '%30s' % '', *['%14s' % v for v in vs])
    for k in order: print('LAB_T %-34s' % k, *['%9.0f (%d)' % (st.median(D[(v, n, k)]), len(D[(v, n, k)])) if D[(v, n, k)] else '        -    ' for v in vs])

# the biggest single blocks of the main thread, by kind (median of each run's largest)
B = collections.defaultdict(list)
for l in open(sys.argv[1], errors='ignore'):
    if (m := re.search(r'LAB_L (\w+) (\w+) r(\d) PROBE_BLOCK end=(\d+) ms=(\d+) (.*)', l)):
        k = 'draw a frame' if 'FrameDisplayEvent' in m[6] else 'service/bind' if 'ServiceDispatcher' in m[6] or ': 11' in m[6] else re.sub(r'@.*|\{.*?\}', '', m[6])[:70]
        B[(m[2], m[1], k)].append(int(m[5]))
for k, v in sorted(B.items(), key=lambda x: (x[0][0], x[0][1], -sum(x[1]))): print('LAB_B', *k, 'n=%d total=%d max=%d' % (len(v), sum(v), max(v)))
for l in open(sys.argv[1], errors='ignore'):
    if re.match(r'LAB_[PMCK]', l): print(l.strip())
