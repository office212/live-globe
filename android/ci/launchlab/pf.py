import sys
from perfetto.trace_processor import TraceProcessor
for f in sys.argv[1:]:
    tp = TraceProcessor(trace=f)
    q = lambda s: list(tp.query(s))
    pr = q("select upid from process where name like '%liveglobe%' order by upid desc limit 1")
    if not pr: print('PF', f, 'no process', [x.name for x in q("select name from process where name is not null order by upid desc limit 12")]); continue
    up = pr[0].upid
    t0 = q(f"select min(s.ts) s from thread_state s join thread t using(utid) where t.upid={up} and t.is_main_thread=1")[0].s
    print('PF ==', f)
    u = q(f"select utid from thread where upid={up} and is_main_thread=1")[0].utid
    for a, b in ((0, 1), (1, 2), (2, 3), (3, 4), (4, 5), (5, 6), (6, 8), (8, 10)):
        r = q(f"select state, sum(min(ts+dur,{t0}+{b}e9)-max(ts,{t0}+{a}e9))/1e6 ms from thread_state where utid={u} and ts<{t0}+{b}e9 and ts+dur>{t0}+{a}e9 group by state order by ms desc")
        r2 = q(f"select t.name n, sum(min(ts+dur,{t0}+{b}e9)-max(ts,{t0}+{a}e9))/1e6 ms from thread_state s join thread t using(utid) where state='Running' and t.name not like 'swapper%' and ts<{t0}+{b}e9 and ts+dur>{t0}+{a}e9 group by utid order by ms desc limit 9")
        print('PF', f'{a}-{b}s main:', ' '.join(f'{x.state}={x.ms:.0f}' for x in r), '| cpu:', ' '.join(f'{x.n}={x.ms:.0f}' for x in r2))
    print('PF slices on main, >=25 ms')
    for x in q(f"select s.name n, s.ts ts, s.dur dur, s.depth d, (select sum(min(st.ts+st.dur,s.ts+s.dur)-max(st.ts,s.ts)) from thread_state st where st.utid={u} and st.state='Running' and st.ts<s.ts+s.dur and st.ts+st.dur>s.ts) run from slice s join thread_track tt on s.track_id=tt.id where tt.utid={u} and s.dur>25e6 and s.ts<{t0}+12e9 order by s.ts"):
        print('PF %7.0f %6.0f (cpu %5.0f) %s%s' % ((x.ts - t0) / 1e6, x.dur / 1e6, (x.run or 0) / 1e6, '. ' * x.d, x.n[:130]))
    print('PF totals by slice name on main, first 6 s')
    for x in q(f"select case when s.name like 'VerifyClass%' then 'VerifyClass' when s.name like 'Lock contention%' then 'Lock contention' else substr(s.name,1,70) end n, count(*) c, sum(s.dur)/1e6 ms from slice s join thread_track tt on s.track_id=tt.id where tt.utid={u} and s.ts<{t0}+6e9 group by n order by ms desc limit 40"):
        print('PF %7.0f x%d %s' % (x.ms, x.c, x.n))
    print('PF other threads, slices >=100 ms')
    for x in q(f"select t.name tn, s.name n, s.ts ts, s.dur dur from slice s join thread_track tt on s.track_id=tt.id join thread t using(utid) where t.upid={up} and tt.utid!={u} and s.dur>100e6 and s.ts<{t0}+12e9 order by s.ts limit 60"):
        print('PF %7.0f %6.0f [%s] %s' % ((x.ts - t0) / 1e6, x.dur / 1e6, x.tn, x.n[:110]))
    print('PF GL thread and render thread, states per second')
    for x in q(f"select utid, name from thread where upid={up} and (name like 'GLThread%' or name='RenderThread')"):
        for a in range(0, 6):
            r = q(f"select state, sum(min(ts+dur,{t0}+{a+1}e9)-max(ts,{t0}+{a}e9))/1e6 ms from thread_state where utid={x.utid} and ts<{t0}+{a+1}e9 and ts+dur>{t0}+{a}e9 group by state order by ms desc")
            print('PF', x.name, a, ' '.join(f'{y.state}={y.ms:.0f}' for y in r))
        for y in q(f"select s.name n, s.ts ts, s.dur dur, s.depth d from slice s join thread_track tt on s.track_id=tt.id where tt.utid={x.utid} and s.dur>40e6 and s.ts<{t0}+6e9 order by s.ts limit 60"):
            print('PF %7.0f %6.0f [%s] %s%s' % ((y.ts - t0) / 1e6, y.dur / 1e6, x.name, '. ' * y.d, y.n[:90]))
