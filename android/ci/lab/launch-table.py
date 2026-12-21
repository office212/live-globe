# medians of all runs, side by side
import re, sys, collections, statistics as st
D = collections.defaultdict(list); order = []
def add(v, n, k, x):
    if k not in order: order.append(k)
    D[(v, n, k)].append(float(x))
for l in open(sys.argv[1], errors='ignore'):
    m = re.search(r'LAB_L (\w+) (first|again) r\d (.*)', l)
    if not m: continue
    v, n, t = m.groups(); taps = None
    if (x := re.match(r'TotalTime: (\d+)', t)): add(v, n, 'activity shown', x[1])
    elif (x := re.search(r'stage (\S+) at=(\d+) took=(-?\d+)', t)): add(v, n, 'stage ' + x[1], x[3])
    elif (x := re.search(r'until (\w+): total=(\d+) longest=(\d+) over100=(\d+)', t)): add(v, n, 'main blocked to ' + x[1], x[2]); add(v, n, 'longest block to ' + x[1], x[3])
    elif (x := re.search(r'answered_ms=(\d+)', t)): add(v, n, 'tap answered', x[1])
    elif (x := re.search(r'(GlobeFirstFrame|GlobeHiRes) \S+?=(\d+)', t)): add(v, n, x[1], x[2])
    elif (x := re.search(r'avg=([\d.]+)ms', t)): add(v, n, 'globe frame avg', x[1])
vs = ['round2', 'now']
for n in ('first', 'again'):
    print('LAB_T == %s open ==  median ms (n)' % n, '%30s' % '', *['%14s' % v for v in vs])
    for k in order: print('LAB_T %-34s' % k, *['%9.0f (%d)' % (st.median(D[(v, n, k)]), len(D[(v, n, k)])) if D[(v, n, k)] else '        -    ' for v in vs])
