/* גלובוס חי — the globe: projections, skins, station lights, day and night, labels, heat map. */
(() => {
'use strict';
const { $, S, state, BY_A2, cName, flagNode, el, num, on, emit, noMotion, player, toast, download } = LG;
const canvas = $('#globe'), ctx = canvas.getContext('2d'), tip = $('#globeTip'), wrap = canvas.parentElement;
const SKINS = {
  night: { sea: ['#1b2b5e', '#0b1124'], land: '#26365f', border: '#3d4f85', hover: '#465c98', glow: '96,130,255', grat: 'rgba(140,160,220,.08)', shade: 'rgba(4,6,14,.5)', label: 'rgba(232,238,255,.9)', halo: 'rgba(7,10,18,.85)' },
  ocean: { sea: ['#3d8fe0', '#0e3f80'], land: '#86c995', border: '#3f8a57', hover: '#aee4b8', glow: '120,190,255', grat: 'rgba(255,255,255,.14)', shade: 'rgba(2,10,30,.42)', label: 'rgba(8,30,18,.95)', halo: 'rgba(255,255,255,.75)' },
  mono: { sea: ['#2c2e33', '#121316'], land: '#5a5d64', border: '#868a93', hover: '#8f939c', glow: '200,200,210', grat: 'rgba(255,255,255,.07)', shade: 'rgba(0,0,0,.45)', label: 'rgba(255,255,255,.9)', halo: 'rgba(0,0,0,.8)' },
  neon: { sea: ['#0a0d22', '#02030a'], land: 'rgba(255,255,255,.03)', border: null, hover: 'rgba(255,255,255,.14)', glow: '90,255,230', grat: 'rgba(120,255,240,.1)', shade: 'rgba(0,0,0,.35)', label: 'rgba(255,255,255,.92)', halo: 'rgba(0,0,0,.9)', lineW: 1.1 },
  paper: { sea: ['#f6f1e4', '#e0d6bd'], land: '#cfc1a0', border: '#8a7b5c', hover: '#b7a57e', glow: '170,150,110', grat: 'rgba(90,70,40,.13)', shade: 'rgba(60,45,20,.22)', label: 'rgba(48,36,16,.95)', halo: 'rgba(246,241,228,.85)' },
};
const stars = Array.from({ length: 150 }, (_, i) => { const r = n => { const x = Math.sin(i * 127.1 + n * 311.7) * 43758.5453; return x - Math.floor(x); }; return [r(1), r(2), 0.4 + r(3) * 1.1, 0.25 + r(4) * 0.6]; });
const graticule = d3.geoGraticule10(); const nightCircle = d3.geoCircle().radius(90);
let projection = d3.geoOrthographic().clipAngle(90).precision(0.4), path = d3.geoPath(projection, ctx), flat = false;
let features = [], byA2 = {}, dots = [], dotIds = new Set(), w = 0, h = 0, zoom = 1, zoomFx = 1, baseScale = 100, panY = 0, hover = null, touched = false, flying = false, raf = 0, timeOff = 0, lastTap = 0, tick = 0, maxCount = 1;
const numToA2 = {}; for (const [n, c] of Object.entries(window.COUNTRIES)) numToA2[n] = c[0];
const passport = () => LG.passport ? LG.passport() : new Set();

function sunPos(d) {
  const start = Date.UTC(d.getUTCFullYear(), 0, 0); const day = Math.floor((d - start) / 864e5);
  const g = 2 * Math.PI / 365 * (day - 1 + (d.getUTCHours() - 12) / 24);
  const decl = 0.006918 - 0.399912 * Math.cos(g) + 0.070257 * Math.sin(g) - 0.006758 * Math.cos(2 * g) + 0.000907 * Math.sin(2 * g) - 0.002697 * Math.cos(3 * g) + 0.00148 * Math.sin(3 * g);
  const eqt = 229.18 * (0.000075 + 0.001868 * Math.cos(g) - 0.032077 * Math.sin(g) - 0.014615 * Math.cos(2 * g) - 0.040849 * Math.sin(2 * g));
  const mins = d.getUTCHours() * 60 + d.getUTCMinutes() + d.getUTCSeconds() / 60;
  return [((180 - (mins + eqt) / 4 + 540) % 360) - 180, decl * 180 / Math.PI];
}
function setup() {
  flat = S.proj === 'flat'; wrap.classList.toggle('is-flat', flat);
  const rot = projection.rotate();
  projection = flat ? d3.geoNaturalEarth1().precision(0.4) : d3.geoOrthographic().clipAngle(90).precision(0.4);
  projection.rotate(flat ? [rot[0], 0, 0] : rot); path = d3.geoPath(projection, ctx);
}
function resize() {
  const r = canvas.getBoundingClientRect(); const dpr = Math.min(devicePixelRatio || 1, 2);
  w = r.width; h = r.height; if (!w || !h) return;
  if (canvas.width !== Math.round(w * dpr) || canvas.height !== Math.round(h * dpr)) { canvas.width = Math.round(w * dpr); canvas.height = Math.round(h * dpr); }
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  baseScale = flat ? Math.min(w / 5.6, h / 2.9) : Math.min(w, h) / 2 / 1.13;
  applyScale(); draw();
}
function applyScale() { if (zoom <= 1.01) panY = 0; projection.translate([w / 2, h / 2 + panY]).scale(baseScale * zoom * zoomFx); }
const centre = () => { const r = projection.rotate(); return [-r[0], flat ? 0 : -r[1]]; };
const isVisible = p => flat || d3.geoDistance(p, centre()) < 1.5;

function draw() {
  if (!w) return;
  const sk = SKINS[S.skin] || SKINS.night; const accent = LG.accent();
  ctx.clearRect(0, 0, w, h);
  const R = projection.scale(), cx = w / 2, cy = h / 2 + panY;
  if (S.stars && !flat && S.skin !== 'paper') {
    const off = projection.rotate()[0] / 1400;
    for (const [sx, sy, sr, sa] of stars) { ctx.globalAlpha = sa; ctx.fillStyle = '#fff'; ctx.beginPath(); ctx.arc((((sx + off) % 1) + 1) % 1 * w, sy * h, sr, 0, 7); ctx.fill(); }
    ctx.globalAlpha = 1;
  }
  if (!flat) {
    const glow = ctx.createRadialGradient(cx, cy, R * 0.96, cx, cy, R * 1.12);
    glow.addColorStop(0, `rgba(${sk.glow},.36)`); glow.addColorStop(1, `rgba(${sk.glow},0)`);
    ctx.fillStyle = glow; ctx.beginPath(); ctx.arc(cx, cy, R * 1.12, 0, 7); ctx.fill();
  }
  const sea = flat ? ctx.createLinearGradient(0, 0, 0, h) : ctx.createRadialGradient(cx - R * .35, cy - R * .4, R * .05, cx, cy, R);
  sea.addColorStop(0, sk.sea[0]); sea.addColorStop(1, sk.sea[1]);
  ctx.fillStyle = sea; ctx.beginPath(); path({ type: 'Sphere' }); ctx.fill();
  ctx.save(); ctx.beginPath(); path({ type: 'Sphere' }); ctx.clip();
  if (S.grat) { ctx.strokeStyle = sk.grat; ctx.lineWidth = 1; ctx.beginPath(); path(graticule); ctx.stroke(); }
  const sel = byA2[state.cc];
  ctx.fillStyle = sk.land; ctx.strokeStyle = sk.border || accent; ctx.lineWidth = sk.lineW || .7;
  ctx.beginPath(); for (const f of features) if (f !== sel && f !== hover) path(f); ctx.fill(); ctx.stroke();
  if (S.mapMode !== 'none') { // colour countries by station count, or by where you have listened
    const seen = S.mapMode === 'visited' ? passport() : null; ctx.fillStyle = accent;
    for (const f of features) {
      if (f === sel || !f.a2) continue;
      const t = seen ? (seen.has(f.a2) ? 0.75 : 0) : (state.radioCounts && state.radioCounts[f.a2] ? 0.12 + 0.78 * Math.log(1 + state.radioCounts[f.a2]) / Math.log(1 + maxCount) : 0);
      if (t > 0) { ctx.globalAlpha = t; ctx.beginPath(); path(f); ctx.fill(); }
    }
    ctx.globalAlpha = 1;
  }
  if (hover && hover !== sel) { ctx.fillStyle = sk.hover; ctx.beginPath(); path(hover); ctx.fill(); }
  const now = new Date(Date.now() + timeOff * 3600e3); const sun = sunPos(now);
  if (S.terminator) { ctx.fillStyle = sk.shade; ctx.beginPath(); path(nightCircle.center([sun[0] + 180, -sun[1]])()); ctx.fill(); }
  if (sel) { ctx.save(); ctx.shadowColor = accent; ctx.shadowBlur = 22; ctx.fillStyle = accent; ctx.beginPath(); path(sel); ctx.fill(); ctx.restore(); }
  if (dots.length) {
    ctx.fillStyle = accent; ctx.globalAlpha = .85; const base = Math.max(1.2, Math.min(3, 1.05 * Math.sqrt(zoom) + .35));
    ctx.beginPath();
    for (const d of dots) {
      if (!isVisible(d.pos)) { d.xy = null; continue; }
      const p = projection(d.pos); d.xy = p; const r = base * (d.big || 1); ctx.moveTo(p[0] + r, p[1]); ctx.arc(p[0], p[1], r, 0, 7);
    }
    ctx.fill(); ctx.globalAlpha = 1;
  }
  if (S.labels && zoom * (flat ? 1.6 : 1) >= 1.7) {
    ctx.font = `600 ${Math.min(15, 10 + zoom)}px Heebo, sans-serif`; ctx.textAlign = 'center'; ctx.textBaseline = 'middle'; ctx.lineWidth = 3; ctx.lineJoin = 'round';
    for (const f of features) {
      if (!f.a2 || f.area * zoom * zoom < 0.02 || !isVisible(f.c)) continue;
      const p = projection(f.c); if (p[0] < 0 || p[0] > w || p[1] < 0 || p[1] > h) continue;
      const name = cName(f.a2); ctx.strokeStyle = sk.halo; ctx.strokeText(name, p[0], p[1]); ctx.fillStyle = sk.label; ctx.fillText(name, p[0], p[1]);
    }
  }
  if (S.sun && S.terminator && isVisible(sun)) { // where the sun is straight overhead
    const p = projection(sun); ctx.fillStyle = '#FFD86B'; ctx.strokeStyle = '#FFD86B'; ctx.lineWidth = 1.4; ctx.beginPath(); ctx.arc(p[0], p[1], 4.5, 0, 7); ctx.fill();
    for (let i = 0; i < 8; i++) { const a = i * Math.PI / 4; ctx.beginPath(); ctx.moveTo(p[0] + Math.cos(a) * 7, p[1] + Math.sin(a) * 7); ctx.lineTo(p[0] + Math.cos(a) * 10, p[1] + Math.sin(a) * 10); ctx.stroke(); }
  }
  const cur = player.current; const target = cur && cur.pos ? cur.pos : (cur && BY_A2[cur.cc] ? [BY_A2[cur.cc].lng, BY_A2[cur.cc].lat] : (sel ? sel.c : BY_A2[state.cc] && [BY_A2[state.cc].lng, BY_A2[state.cc].lat]));
  const home = BY_A2[S.home];
  if (S.arc && home && cur && target && player.status === 'playing') { // flight line from home to what is playing
    ctx.strokeStyle = accent; ctx.lineWidth = 1.6; ctx.setLineDash([6, 7]); ctx.lineDashOffset = -tick * 0.6; ctx.globalAlpha = .9;
    ctx.beginPath(); path({ type: 'LineString', coordinates: [[home.lng, home.lat], target] }); ctx.stroke(); ctx.setLineDash([]); ctx.globalAlpha = 1;
  }
  if (target && isVisible(target)) {
    const p = projection(target);
    if (cur && player.status === 'playing' && !noMotion()) { const t = (tick % 40) / 40; ctx.strokeStyle = '#FF4D4D'; ctx.globalAlpha = 1 - t; ctx.lineWidth = 2; ctx.beginPath(); ctx.arc(p[0], p[1], 6 + t * 20, 0, 7); ctx.stroke(); ctx.globalAlpha = 1; }
    ctx.fillStyle = '#FF4D4D'; ctx.strokeStyle = sk.halo; ctx.lineWidth = 2; ctx.beginPath(); ctx.arc(p[0], p[1], 5, 0, 7); ctx.fill(); ctx.stroke();
  }
  ctx.restore();
  ctx.strokeStyle = `rgba(${sk.glow},.4)`; ctx.lineWidth = 1.2; ctx.beginPath(); path({ type: 'Sphere' }); ctx.stroke();
}
function featureAt(x, y) {
  const p = projection.invert([x, y]); if (!p || isNaN(p[0]) || Math.abs(p[1]) > 90 || Math.abs(p[0]) > 180.01) return null;
  if (!flat) { const dx = x - w / 2, dy = y - h / 2 - panY; if (dx * dx + dy * dy > projection.scale() ** 2) return null; }
  return features.find(f => f.a2 && d3.geoContains(f, p)) || null;
}
function dotAt(x, y, reach) {
  let best = null, bd = reach * reach;
  for (const d of dots) { if (!d.xy) continue; const q = (d.xy[0] - x) ** 2 + (d.xy[1] - y) ** 2; if (q < bd) { bd = q; best = d; } }
  return best;
}
const moveEnd = LG.debounce(() => emit('globe:moveend', centre(), zoom), 280);
function rotateTo(to, ms = 1100, done) {
  const from = projection.rotate(); if (flat) to[1] = 0;
  const delta = ((((to[0] - from[0]) % 360) + 540) % 360 - 180); const far = Math.min(1, (Math.abs(delta) + Math.abs(to[1] - from[1])) / 120);
  to[0] = from[0] + delta + (to.turns || 0) * 360;
  if (noMotion()) { projection.rotate(to); draw(); moveEnd(); if (done) done(); return; }
  const ip = d3.interpolate(from, [to[0], to[1], 0]); const t0 = performance.now(); flying = true; cancelAnimationFrame(raf);
  const step = now => {
    const t = Math.min(1, (now - t0) / ms);
    zoomFx = zoom > 1.05 || flat ? 1 : 1 - 0.2 * far * Math.sin(Math.PI * t); // pull back a little on long flights
    projection.rotate(ip(d3.easeCubicInOut(t))); applyScale(); draw();
    if (t < 1) raf = requestAnimationFrame(step); else { flying = false; zoomFx = 1; applyScale(); draw(); moveEnd(); if (done) done(); idle(); }
  };
  raf = requestAnimationFrame(step);
}
const pointOf = cc => { const f = byA2[cc]; return f ? f.c : (BY_A2[cc] ? [BY_A2[cc].lng, BY_A2[cc].lat] : null); };
function flyToPoint(p, z) { if (!p) return; if (z) { zoom = Math.max(1, Math.min(8, z)); applyScale(); } rotateTo([-p[0], flat ? 0 : -p[1] * (zoom > 1.5 ? 1 : 0.75), 0]); }
const flyTo = cc => flyToPoint(pointOf(cc));
function idle() {
  cancelAnimationFrame(raf);
  if (touched || noMotion() || flying || !S.spin || document.body.classList.contains('explore')) return;
  let last = performance.now(); const speed = [0, 0.002, 0.004, 0.009][S.spinSpeed] || 0.004;
  const step = now => {
    if (touched || flying || !S.spin) return;
    if (!document.hidden && canvas.getBoundingClientRect().bottom > 0) { const r = projection.rotate(); projection.rotate([r[0] + (now - last) * speed, r[1], 0]); draw(); }
    last = now; raf = requestAnimationFrame(step);
  };
  raf = requestAnimationFrame(step);
}
function zoomBy(k) { touched = true; zoom = Math.max(1, Math.min(8, zoom * k)); applyScale(); draw(); moveEnd(); }
function coast(vx, vy) { // keep turning for a moment after the finger lets go
  if (noMotion() || Math.hypot(vx, vy) < 0.12) { moveEnd(); return; }
  let last = performance.now(); flying = false; cancelAnimationFrame(raf);
  const step = now => {
    const dt = now - last; last = now; vx *= 0.94; vy *= 0.94;
    const k = 180 / (Math.PI * projection.scale()); const r = projection.rotate();
    projection.rotate([r[0] + vx * dt * k, flat ? 0 : Math.max(-80, Math.min(80, r[1] - vy * dt * k)), 0]); draw();
    if (Math.hypot(vx, vy) > 0.02) raf = requestAnimationFrame(step); else moveEnd();
  };
  raf = requestAnimationFrame(step);
}

/* pointer: one finger turns, two fingers zoom, a tap selects, a double tap zooms in */
const pts = new Map(); let start = null, pinch0 = 0, zoom0 = 1, vel = [0, 0], lastMove = 0;
canvas.addEventListener('pointerdown', e => {
  canvas.setPointerCapture(e.pointerId); pts.set(e.pointerId, [e.offsetX, e.offsetY]);
  touched = true; cancelAnimationFrame(raf); flying = false; zoomFx = 1; vel = [0, 0];
  if (pts.size === 1) start = { t: performance.now(), moved: 0 };
  if (pts.size === 2) { const [a, b] = [...pts.values()]; pinch0 = Math.hypot(a[0] - b[0], a[1] - b[1]); zoom0 = zoom; start = null; }
});
canvas.addEventListener('pointermove', e => {
  if (!pts.has(e.pointerId)) {
    if (e.pointerType === 'mouse') {
      const d = dotAt(e.offsetX, e.offsetY, 8); const f = d ? null : featureAt(e.offsetX, e.offsetY);
      canvas.style.cursor = d || f ? 'pointer' : '';
      if (d || f) {
        const a2 = d ? d.cc : f.a2; const rc = state.radioCounts && state.radioCounts[a2];
        tip.replaceChildren(flagNode(a2), el('strong', '', d ? d.name : cName(a2)), el('small', '', d ? cName(a2) : [rc ? `${num(rc)} תחנות רדיו` : '', passport().has(a2) ? 'האזנתם כאן' : ''].filter(Boolean).join(' · ')));
        tip.hidden = false; tip.style.transform = `translate(${Math.min(w - 170, Math.max(0, e.offsetX + 14))}px, ${e.offsetY + 14}px)`;
      } else tip.hidden = true;
      if (f !== hover) { hover = f; draw(); }
    }
    return;
  }
  const prev = pts.get(e.pointerId); pts.set(e.pointerId, [e.offsetX, e.offsetY]);
  if (pts.size === 1) {
    const dx = e.offsetX - prev[0], dy = e.offsetY - prev[1]; const now = performance.now(); const dt = Math.max(1, now - lastMove); lastMove = now;
    if (start) start.moved += Math.abs(dx) + Math.abs(dy);
    vel = [vel[0] * 0.5 + dx / dt * 0.5, vel[1] * 0.5 + dy / dt * 0.5];
    const k = 180 / (Math.PI * projection.scale()); const r = projection.rotate();
    if (flat) { projection.rotate([r[0] + dx * k, 0, 0]); if (zoom > 1.01) { panY = Math.max(-h * zoom / 2, Math.min(h * zoom / 2, panY + dy)); applyScale(); } }
    else projection.rotate([r[0] + dx * k, Math.max(-80, Math.min(80, r[1] - dy * k)), 0]);
    draw(); tip.hidden = true;
  } else if (pts.size === 2 && pinch0) {
    const [a, b] = [...pts.values()];
    zoom = Math.max(1, Math.min(8, zoom0 * Math.hypot(a[0] - b[0], a[1] - b[1]) / pinch0)); applyScale(); draw();
  }
});
const up = e => {
  if (!pts.has(e.pointerId)) return; pts.delete(e.pointerId);
  const tap = start && e.type === 'pointerup' && start.moved < 8 && performance.now() - start.t < 500;
  if (tap) {
    const now = performance.now();
    if (now - lastTap < 320) { const p = projection.invert([e.offsetX, e.offsetY]); lastTap = 0; if (p && !isNaN(p[0])) flyToPoint(p, zoom * 1.9); }
    else {
      lastTap = now;
      const d = dotAt(e.offsetX, e.offsetY, e.pointerType === 'mouse' ? 8 : 16);
      if (d) { if (d.cc && d.cc !== state.cc) LG.setCountry(d.cc, { fly: false }); player.play(d, dots.filter(x => x.cc === d.cc)); toast(`${LG.flag(d.cc)} ${d.name}`); }
      else { const f = featureAt(e.offsetX, e.offsetY); if (f) LG.setCountry(f.a2); }
    }
  } else if (start && e.type === 'pointerup' && pts.size === 0 && performance.now() - lastMove < 90) coast(vel[0], vel[1]);
  else if (pts.size === 0) moveEnd();
  start = null; pinch0 = 0;
};
canvas.addEventListener('pointerup', up); canvas.addEventListener('pointercancel', up);
canvas.addEventListener('pointerleave', () => { tip.hidden = true; if (hover) { hover = null; draw(); } });
canvas.addEventListener('wheel', e => { if (!e.ctrlKey && !document.body.classList.contains('explore')) return; e.preventDefault(); zoomBy(e.deltaY < 0 ? 1.12 : 0.89); }, { passive: false });
canvas.tabIndex = 0;
canvas.addEventListener('keydown', e => { // turn and zoom the globe from the keyboard
  const step = 12 / zoom; const r = projection.rotate(); let hit = true;
  if (e.key === 'ArrowLeft') projection.rotate([r[0] + step, r[1], 0]); else if (e.key === 'ArrowRight') projection.rotate([r[0] - step, r[1], 0]);
  else if (e.key === 'ArrowUp' && !flat) projection.rotate([r[0], Math.max(-80, r[1] - step), 0]); else if (e.key === 'ArrowDown' && !flat) projection.rotate([r[0], Math.min(80, r[1] + step), 0]);
  else if (e.key === '+' || e.key === '=') zoomBy(1.3); else if (e.key === '-') zoomBy(1 / 1.3);
  else if (e.key === 'Enter') { const f = featureAt(w / 2, h / 2 + panY); if (f) LG.setCountry(f.a2, { fly: false }); }
  else hit = false;
  if (hit) { e.preventDefault(); e.stopPropagation(); touched = true; cancelAnimationFrame(raf); draw(); moveEnd(); }
});
new ResizeObserver(resize).observe(canvas);
setInterval(() => { if (S.terminator && !document.hidden) draw(); }, 60000);
setInterval(() => { // pulse ring and flight line only need a slow, cheap redraw
  if (document.hidden || noMotion() || player.status !== 'playing' || flying || pts.size || canvas.getBoundingClientRect().bottom < 0) return;
  tick++; if (touched || !S.spin) draw();
}, 70);
on('status', () => draw()); on('counts', () => { maxCount = Math.max(1, ...Object.values(state.radioCounts || {})); legend(); draw(); }); on('settings', () => legend());

function legend() {
  const box = $('#globeLegend'); if (!box) return;
  box.hidden = S.mapMode === 'none';
  box.textContent = S.mapMode === 'heat' ? 'ככל שהצבע חזק יותר, יש במדינה יותר תחנות רדיו' : S.mapMode === 'visited' ? `מדינות שהאזנתם להן: ${num(passport().size)}` : '';
}
function addDots(list) {
  const top = Math.max(1, ...list.map(d => d.clicks || 0));
  for (const d of list) { if (dotIds.has(d.id)) continue; dotIds.add(d.id); d.big = 0.8 + 0.7 * Math.sqrt((d.clicks || 0) / top); dots.push(d); }
  if (dots.length > 2500) { dots = dots.slice(-2500); dotIds = new Set(dots.map(d => d.id)); }
  draw();
}
function roulette() { // spin the globe and land on a random country
  const pool = Object.keys(byA2).filter(a => !state.radioCounts || state.radioCounts[a] > 3); if (!pool.length) return;
  const cc = LG.pick(pool); const p = pointOf(cc); touched = true; const to = [-p[0], flat ? 0 : -p[1] * 0.75, 0]; to.turns = noMotion() ? 0 : 2;
  rotateTo(to, 2600, () => { LG.setCountry(cc, { fly: false }); toast(`${LG.flag(cc)} נחתנו ב${cName(cc)}`); });
}
function exportPng() {
  const c = document.createElement('canvas'); c.width = canvas.width; c.height = canvas.height; const x = c.getContext('2d');
  x.fillStyle = getComputedStyle(document.documentElement).getPropertyValue('--night').trim() || '#070A12'; x.fillRect(0, 0, c.width, c.height); x.drawImage(canvas, 0, 0);
  c.toBlob(b => { if (b) download(`live-globe-${state.cc}.png`, b, 'image/png'); });
}

fetch('vendor/countries-110m.json').then(r => r.json()).then(topo => {
  features = topojson.feature(topo, topo.objects.countries).features;
  for (const f of features) { f.a2 = numToA2[f.id] || null; f.c = d3.geoCentroid(f); f.area = d3.geoArea(f); if (f.a2) byA2[f.a2] = f; }
  const p = pointOf(state.cc); if (p) projection.rotate([-p[0], flat ? 0 : -p[1] * 0.75, 0]);
  draw(); idle(); emit('globe:ready');
}).catch(() => {});

Object.assign(LG.globe, {
  draw, flyTo, flyToPoint, idle, zoomBy, roulette, exportPng, addDots,
  spin() { touched = false; idle(); },
  refresh() { setup(); resize(); legend(); },
  reset() { zoom = 1; panY = 0; applyScale(); flyTo(state.cc); },
  setDots(list) { dots = []; dotIds = new Set(); addDots(list); },
  setTimeOffset(hrs) { timeOff = hrs; draw(); },
  countryAt(lon, lat) { const f = features.find(x => x.a2 && d3.geoContains(x, [lon, lat])); return f ? f.a2 : null; },
  center: centre, zoom: () => zoom,
  nearestDot(reach = 60) { return dotAt(w / 2, h / 2 + panY, reach); },
  hasCountry: cc => !!byA2[cc],
});
setup();
})();
