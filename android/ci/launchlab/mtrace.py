# ART sampled method trace -> inclusive/self wall ms of the main thread, in the first N seconds
import sys, struct, collections
f = sys.argv[1]; d = open(f, 'rb').read(); LIM = float(sys.argv[2]) * 1e6
i = d.index(b'*end\n') + 5; head = d[:i].decode(errors='replace'); b = d[i:]
sec = None; th = {}; me = {}
for l in head.split('\n'):
    if l.startswith('*'): sec = l[1:]; continue
    if sec == 'threads' and '\t' in l: a, n = l.split('\t', 1); th[int(a)] = n
    if sec == 'methods' and '\t' in l: p = l.split('\t'); me[int(p[0], 16)] = p[1] + '.' + p[2]
main = next(k for k, v in th.items() if v == 'main')
mag, ver, off, t0 = struct.unpack_from('<IHHQ', b, 0); rs = struct.unpack_from('<H', b, 16)[0] if ver >= 3 else 9
print('MT', f, 'version', ver, 'records', (len(b) - off) // rs)
S = []; inc = collections.Counter(); slf = collections.Counter(); cpu = collections.Counter(); edge = collections.Counter(); on = collections.Counter(); lt = 0; lc = 0
for o in range(off, len(b) - rs + 1, rs):
    t, m, c, w = struct.unpack_from('<HIII', b, o)
    if t != main: continue
    if w > LIM: break
    dt = w - lt; dc = c - lc; lt = w; lc = c
    if S:
        slf[S[-1]] += dt
        for x in set(S): inc[x] += dt; cpu[x] += dc
        seen = set()
        ours = [me.get(x, '?') for x in S if 'liveglobe' in me.get(x, '')]
        if ours: edge[ours[-1]] += dt
    a = m & 3; m &= ~3
    if a == 0: S.append(m)
    elif m in S:
        while S and S.pop() != m: pass
print('MT total', lt / 1000)
def show(title, C, n, flt=lambda x: True):
    print('MT ---', title)
    k = 0
    for x, v in C.most_common():
        nm = x if isinstance(x, str) else me.get(x, hex(x))
        if not flt(nm): continue
        print('MT %8.1f %s %s' % (v / 1000, '' if isinstance(x, str) else '(cpu %.1f)' % (cpu[x] / 1000), nm)); k += 1
        if k >= n: break
show('inclusive, wall ms (cpu)', inc, 110)
show('inclusive, our code', inc, 60, lambda s: 'liveglobe' in s)
show('innermost frame of ours', edge, 50)
show('self', slf, 45)
