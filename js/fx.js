/* גלובוס חי — sound: equaliser, visualiser, tuning effect, fades, reconnect, alternate sources, background noise. */
(() => {
'use strict';
const { $, el, btn, S, state, on, emit, hooks, player, toast, sheet, page, seg, defaults, saveSettings, setSetting, store, radioSearch, visible, dead, noMotion, cName, ICON } = LG;
defaults({ fx: false, eq: [0, 0, 0, 0, 0], eqPreset: 'flat', boost: 1, pan: 0, mono: false, viz: 'bars', tune: true, fadeIn: true, fadeSleep: true, reconnect: true, altAuto: true, noise: '', noiseVol: 0.35, volPer: false, stillHours: 0, autoplay: false });

const AC = window.AudioContext || window.webkitAudioContext;
const fxAudio = new Audio(); fxAudio.crossOrigin = 'anonymous'; fxAudio.preload = 'none'; fxAudio.volume = S.volume; player.wire(fxAudio);
const noCors = new Set(); // stations whose servers refuse cross-origin audio processing
let ctx = null, graph = null;
const BANDS = [[60, 'lowshelf', 'בס'], [250, 'peaking', 'נמוכים'], [1000, 'peaking', 'אמצע'], [4000, 'peaking', 'גבוהים'], [12000, 'highshelf', 'טרבל']];
const PRESETS = { flat: ['ללא', [0, 0, 0, 0, 0]], bass: ['בס מוגבר', [7, 4, 0, 0, 1]], vocal: ['דיבור ברור', [-3, -1, 4, 5, 1]], treble: ['טרבל מוגבר', [0, 0, 1, 4, 7]], rock: ['רוק', [5, 2, -2, 3, 5]], night: ['לילה שקט', [-5, -2, 1, 1, -3]], classic: ['קלאסי', [3, 1, 0, 2, 4]] };
const audioCtx = () => { if (!ctx && AC) ctx = new AC(); if (ctx && ctx.state === 'suspended') ctx.resume().catch(() => {}); return ctx; };
function ensureGraph() {
  if (graph || !audioCtx()) return graph;
  const src = ctx.createMediaElementSource(fxAudio);
  const filters = BANDS.map(([f, type]) => { const b = ctx.createBiquadFilter(); b.type = type; b.frequency.value = f; b.Q.value = 1; return b; });
  const gain = ctx.createGain(); const mono = ctx.createGain(); const pan = ctx.createStereoPanner ? ctx.createStereoPanner() : ctx.createGain(); const analyser = ctx.createAnalyser();
  analyser.fftSize = 256; analyser.smoothingTimeConstant = 0.82;
  [src, ...filters, gain, mono, pan, analyser, ctx.destination].reduce((a, b) => (a.connect(b), b));
  graph = { filters, gain, mono, pan, analyser }; applyFx();
  return graph;
}
function applyFx() {
  if (!graph) return;
  graph.filters.forEach((f, i) => { f.gain.value = S.eq[i] || 0; });
  graph.gain.gain.value = S.boost; if (graph.pan.pan) graph.pan.pan.value = S.pan;
  graph.mono.channelCountMode = S.mono ? 'explicit' : 'max'; graph.mono.channelCount = S.mono ? 1 : 2;
}
player.audioFor = (it, opts) => (S.fx && AC && !opts.plain && !noCors.has(it.id) && ensureGraph()) ? fxAudio : null;
const onFx = () => player.current && player.current.kind === 'radio' && player.mediaOf(player.current) === fxAudio;
hooks.fail.push((it, opts, queue) => { // the effects path needs the station's permission; fall back to plain playback when it is refused
  if (it.kind !== 'radio' || !S.fx || opts.plain || noCors.has(it.id)) return false;
  noCors.add(it.id); player.play(it, queue, { ...opts, plain: true, auto: true }); return true;
});

/* ---------- reconnect and alternate sources ---------- */
const started = new Set(); const retries = new Map();
on('started', it => { started.add(it.id); retries.delete(it.id); });
hooks.fail.push((it, opts, queue) => {
  if (!S.reconnect || !started.has(it.id) || (retries.get(it.id) || 0) >= 2) return false;
  retries.set(it.id, (retries.get(it.id) || 0) + 1); player.setStatus('loading', 'השידור נפל, מתחבר מחדש…');
  setTimeout(() => { if (player.current && player.current.id === it.id) player.play(it, queue, { ...opts, auto: true }); }, 1500);
  return true;
});
on('dropped', it => { if (S.reconnect) { toast('השידור נעצר, מתחבר מחדש'); player.replay({ auto: true }); } });
// the duplicates merged into this station are its first alternates; after them, stations with the same name in the database
const alternates = async it => {
  const merged = visible(it.alts || []).filter(a => a.url !== it.url && !dead.has(a.id)); if (merged.length) return merged.map(a => ({ ...a, name: it.name, alts: (it.alts || []).filter(x => x.id !== a.id) }));
  return visible(await radioSearch({ name: it.orig || it.name, nameExact: 'true' }, 20)).filter(a => a.url !== it.url && !dead.has(a.id));
};
hooks.fail.push((it, opts, queue) => {
  if (it.kind !== 'radio' || !S.altAuto || (opts.alt && !(it.alts && it.alts.length)) || !it.uuid) return false;
  player.setStatus('loading', 'מחפש מקור חלופי…');
  alternates(it).then(list => {
    if (!player.current || player.current.id !== it.id) return;
    if (!list.length) return player.giveUp(it);
    dead.add(it.id); toast(`עברנו למקור חלופי של "${it.name}"`); player.play(list[0], queue, { alt: true, auto: true });
  }, () => player.giveUp(it));
  return true;
});
hooks.actions.push(it => it.kind === 'radio' && it.uuid ? [{ icon: 'similar', label: 'מקורות חלופיים לתחנה', run: () => LG.openList({ id: 'alt', kind: 'radio', title: 'מקורות חלופיים: ' + it.name, load: () => alternates(it), emptyMsg: 'לא נמצאו מקורות נוספים לתחנה הזו.' }) }] : []);

/* ---------- tuning effect, fades ---------- */
function noiseBuffer(type, secs = 2) {
  const c = audioCtx(); const buf = c.createBuffer(1, c.sampleRate * secs, c.sampleRate); const d = buf.getChannelData(0); let b0 = 0, b1 = 0, b2 = 0, last = 0;
  for (let i = 0; i < d.length; i++) {
    const w = Math.random() * 2 - 1;
    if (type === 'pink') { b0 = 0.99765 * b0 + w * 0.099046; b1 = 0.963 * b1 + w * 0.2965164; b2 = 0.57 * b2 + w * 1.0526913; d[i] = (b0 + b1 + b2 + w * 0.1848) * 0.2; }
    else if (type === 'brown') { last = (last + 0.02 * w) / 1.02; d[i] = last * 3.2; }
    else d[i] = w * 0.5;
  }
  return buf;
}
function tuneSound() { // a short burst of dial static between stations
  if (!S.tune || !AC || document.hidden) return;
  try {
    const c = audioCtx(); const src = c.createBufferSource(); src.buffer = noiseBuffer('white', 0.5);
    const bp = c.createBiquadFilter(); bp.type = 'bandpass'; bp.Q.value = 1.4; bp.frequency.setValueAtTime(500, c.currentTime); bp.frequency.exponentialRampToValueAtTime(4200, c.currentTime + 0.32);
    const g = c.createGain(); const v = 0.18 * S.volume; g.gain.setValueAtTime(0.0001, c.currentTime); g.gain.exponentialRampToValueAtTime(Math.max(0.001, v), c.currentTime + 0.05); g.gain.exponentialRampToValueAtTime(0.0001, c.currentTime + 0.38);
    src.connect(bp).connect(g).connect(c.destination); src.start(); src.stop(c.currentTime + 0.42);
  } catch { /* sound effects are optional */ }
}
let rampT = 0;
function ramp(from, to, ms, done) {
  clearInterval(rampT); const t0 = performance.now();
  rampT = setInterval(() => { const t = Math.min(1, (performance.now() - t0) / ms); const v = from + (to - from) * t; for (const m of player.medias) m.volume = Math.max(0, Math.min(1, v)); if (t >= 1) { clearInterval(rampT); if (done) done(); } }, 40);
}
const volFor = store.get('lg.volFor', {});
on('play', (it, opts) => {
  if (ctx) audioCtx();
  if (it.kind === 'radio' && !opts.auto) tuneSound();
  if (S.volPer && volFor[it.id] != null) player.setVolume(volFor[it.id], true);
  if (S.fadeIn && !noMotion()) for (const m of player.medias) m.volume = 0;
});
on('started', () => { if (S.fadeIn && !noMotion()) ramp(0, S.volume, 900); });
on('status', s => { if (s === 'error' || s === 'paused') { clearInterval(rampT); for (const m of player.medias) m.volume = S.volume; } });
on('volume', v => { if (S.volPer && player.current) { volFor[player.current.id] = v; store.set('lg.volFor', volFor); } });
let fading = false;
setInterval(() => { // soften the last seconds before the sleep timer stops playback
  const left = state.sleepUntil ? state.sleepUntil - Date.now() : 0;
  if (S.fadeSleep && left > 0 && left < 12000 && !fading && player.status === 'playing') { fading = true; ramp(S.volume, 0.02, left - 300); }
}, 1000);
on('sleep', until => { if (!until && fading) { fading = false; clearInterval(rampT); setTimeout(() => { for (const m of player.medias) m.volume = S.volume; }, 400); } });

/* ---------- "still listening?" ---------- */
let lastTouch = Date.now();
for (const ev of ['pointerdown', 'keydown']) addEventListener(ev, () => { lastTouch = Date.now(); }, { passive: true });
setInterval(() => {
  if (!S.stillHours || player.status !== 'playing' || Date.now() - lastTouch < S.stillHours * 3600e3) return;
  player.pause(); lastTouch = Date.now();
  sheet.open('עדיין מאזינים?', [{ icon: 'play', label: 'כן, להמשיך לנגן', run: () => player.toggle() }, { icon: 'x', label: 'לא, אפשר לעצור' }]);
}, 60000);

/* ---------- background noise mixer ---------- */
const NOISES = { '': 'כבוי', white: 'רעש לבן', pink: 'רעש ורוד', brown: 'רעש חום', rain: 'גשם', ocean: 'גלי ים', wind: 'רוח' };
let noiseNodes = null;
function setNoise(type) {
  if (noiseNodes) { try { noiseNodes.src.stop(); noiseNodes.lfo && noiseNodes.lfo.stop(); } catch { /* already stopped */ } noiseNodes = null; }
  S.noise = type; saveSettings(); if (!type || !AC) return;
  const c = audioCtx(); const src = c.createBufferSource(); src.buffer = noiseBuffer(type === 'rain' ? 'pink' : type === 'ocean' ? 'brown' : type === 'wind' ? 'white' : type, 4); src.loop = true;
  const g = c.createGain(); g.gain.value = S.noiseVol; let node = src, lfo = null;
  if (type === 'rain') { const hp = c.createBiquadFilter(); hp.type = 'highpass'; hp.frequency.value = 900; node = src.connect(hp); }
  if (type === 'wind') { const bp = c.createBiquadFilter(); bp.type = 'bandpass'; bp.frequency.value = 420; bp.Q.value = 0.7; node = src.connect(bp); lfo = c.createOscillator(); lfo.frequency.value = 0.09; const d = c.createGain(); d.gain.value = 260; lfo.connect(d).connect(bp.frequency); lfo.start(); }
  if (type === 'ocean') { const swell = c.createGain(); swell.gain.value = 0.55; lfo = c.createOscillator(); lfo.frequency.value = 0.11; const d = c.createGain(); d.gain.value = 0.45; lfo.connect(d).connect(swell.gain); lfo.start(); node = src.connect(swell); }
  node.connect(g).connect(c.destination); src.start(); noiseNodes = { src, g, lfo };
}
function noiseSheet() {
  const vol = el('input'); vol.type = 'range'; vol.min = 0; vol.max = 1; vol.step = 0.01; vol.value = S.noiseVol; vol.setAttribute('aria-label', 'עוצמת רעש הרקע');
  vol.addEventListener('input', () => { S.noiseVol = +vol.value; saveSettings(); if (noiseNodes) noiseNodes.g.gain.value = S.noiseVol; });
  const box = el('label', 'sheet-range'); box.append(el('span', '', 'עוצמה'), vol);
  sheet.open('רעש רקע מרגיע', Object.entries(NOISES).map(([k, label]) => ({ icon: k ? 'wave' : 'x', label, on: S.noise === k, run: () => { setNoise(k); toast(k ? `${label} מתנגן ברקע` : 'רעש הרקע כובה'); } })), { node: box });
}

/* ---------- equaliser page ---------- */
function openEq() {
  const view = page('אקולייזר ואפקטים', body => {
    const again = () => LG.overlay.refresh(view0);
    const row = (label, node, desc) => { const r = el('div', 'set-row'); const t = el('div', 'set-text'); t.append(el('strong', '', label)); if (desc) t.append(el('small', '', desc)); r.append(t, node); return r; };
    const sw = el('button', 'switch' + (S.fx ? ' is-on' : '')); sw.type = 'button'; sw.setAttribute('role', 'switch'); sw.setAttribute('aria-checked', S.fx); sw.setAttribute('aria-label', 'אפקטים קוליים');
    sw.addEventListener('click', () => { setSetting('fx', !S.fx); if (player.current && player.current.kind === 'radio') player.replay({ auto: true }); again(); });
    const box = el('div', 'settings'); box.append(row('אפקטים קוליים', sw, 'אקולייזר, מגבר וויזואלייזר. עובד בתחנות שמאפשרות עיבוד שמע, ובשאר הניגון נשאר רגיל'));
    body.append(box);
    if (!S.fx) return;
    if (player.current && player.current.kind === 'radio' && !onFx()) body.append(el('p', 'form-note', 'התחנה שמתנגנת עכשיו לא מאפשרת עיבוד שמע, ולכן האפקטים לא חלים עליה.'));
    body.append(el('h3', 'group-title', 'אקולייזר'), seg(Object.entries(PRESETS).map(([k, v]) => [k, v[0]]), S.eqPreset, k => { S.eqPreset = k; S.eq = PRESETS[k][1].slice(); saveSettings(); applyFx(); again(); }));
    const eq = el('div', 'eq');
    BANDS.forEach(([f, , name], i) => {
      const col = el('label', 'eq-band'); const r = el('input'); r.type = 'range'; r.min = -12; r.max = 12; r.step = 1; r.value = S.eq[i]; r.setAttribute('aria-label', `${name}, ${f} הרץ`);
      const val = el('small', '', (S.eq[i] > 0 ? '+' : '') + S.eq[i]);
      r.addEventListener('input', () => { S.eq[i] = +r.value; S.eqPreset = ''; val.textContent = (S.eq[i] > 0 ? '+' : '') + S.eq[i]; saveSettings(); applyFx(); });
      col.append(val, r, el('span', '', name)); eq.append(col);
    });
    body.append(eq);
    const slider = (key, min, max, step, label, desc, fmt) => { const r = el('input'); r.type = 'range'; r.min = min; r.max = max; r.step = step; r.value = S[key]; r.setAttribute('aria-label', label); const out = el('small', 'range-val', fmt(S[key])); const w = el('div', 'range-wrap'); w.append(r, out); r.addEventListener('input', () => { S[key] = +r.value; out.textContent = fmt(S[key]); saveSettings(); applyFx(); }); return row(label, w, desc); };
    const more = el('div', 'settings');
    more.append(slider('boost', 0.5, 2, 0.05, 'מגבר עוצמה', 'עד פי שניים מהעוצמה הרגילה', v => Math.round(v * 100) + '%'), slider('pan', -1, 1, 0.1, 'איזון ימין ושמאל', '', v => v === 0 ? 'מרכז' : v < 0 ? 'שמאל' : 'ימין'));
    const mono = el('button', 'switch' + (S.mono ? ' is-on' : '')); mono.type = 'button'; mono.setAttribute('role', 'switch'); mono.setAttribute('aria-checked', S.mono); mono.setAttribute('aria-label', 'מונו');
    mono.addEventListener('click', () => { S.mono = !S.mono; saveSettings(); applyFx(); again(); }); more.append(row('מונו', mono, 'שני הערוצים מתאחדים, נוח לאוזנייה אחת'));
    body.append(el('h3', 'group-title', 'עוצמה וערוצים'), more);
  });
  let view0; view.then(v => { view0 = v; });
}

/* ---------- visualiser in the full player ---------- */
const viz = el('canvas', 'viz'); viz.height = 96; viz.title = 'לחיצה מחליפה את סגנון התצוגה';
const tools = el('div', 'now-tools');
const vizNote = el('p', 'viz-note');
$('#nowExtra').append(viz, vizNote, tools);
tools.append(btn('pill', 'אקולייזר', openEq, 'sliders'), btn('pill', 'רעש רקע', noiseSheet, 'wave'));
viz.addEventListener('click', () => { const order = ['bars', 'wave', 'ring']; S.viz = order[(order.indexOf(S.viz) + 1) % 3]; saveSettings(); });
let vizRaf = 0;
function drawViz() {
  cancelAnimationFrame(vizRaf);
  if ($('#now').hidden) return;
  const live = S.fx && graph && onFx(); viz.hidden = !S.fx; vizNote.hidden = !S.fx || live || !player.current;
  vizNote.textContent = 'התחנה הזו לא מאפשרת ויזואלייזר, הניגון ממשיך כרגיל.';
  if (!live) return;
  const c = viz.getContext('2d'); const W = viz.width = viz.clientWidth * 2 || 600, H = viz.height = 192; const data = new Uint8Array(graph.analyser.frequencyBinCount);
  const frame = () => {
    if ($('#now').hidden || !onFx()) return;
    c.clearRect(0, 0, W, H); c.fillStyle = c.strokeStyle = LG.accent();
    if (S.viz === 'wave') { graph.analyser.getByteTimeDomainData(data); c.lineWidth = 4; c.beginPath(); data.forEach((v, i) => { const x = i / data.length * W, y = v / 255 * H; i ? c.lineTo(x, y) : c.moveTo(x, y); }); c.stroke(); }
    else {
      graph.analyser.getByteFrequencyData(data); const n = 48;
      for (let i = 0; i < n; i++) {
        const v = data[Math.floor(i * 1.6)] / 255;
        if (S.viz === 'ring') { const a = i / n * Math.PI * 2, r0 = H * 0.22, r1 = r0 + v * H * 0.26; c.lineWidth = 5; c.beginPath(); c.moveTo(W / 2 + Math.cos(a) * r0, H / 2 + Math.sin(a) * r0); c.lineTo(W / 2 + Math.cos(a) * r1, H / 2 + Math.sin(a) * r1); c.stroke(); }
        else { const bw = W / n; c.globalAlpha = 0.45 + v * 0.55; c.fillRect(i * bw + 2, H - Math.max(4, v * H), bw - 4, Math.max(4, v * H)); }
      }
      c.globalAlpha = 1;
    }
    vizRaf = requestAnimationFrame(frame);
  };
  frame();
}
on('now:open', drawViz); on('status', drawViz); on('settings', () => { if (!$('#now').hidden) drawViz(); });

/* ---------- bar extras: mute button, wheel volume, swipes ---------- */
const muteBtn = $('#barMute');
muteBtn.addEventListener('click', () => player.mute());
on('mute', m => { muteBtn.innerHTML = m ? ICON.mute : ICON.volume; muteBtn.classList.toggle('is-fav', m); muteBtn.setAttribute('aria-label', m ? 'ביטול השתקה' : 'השתקה'); });
$('#bar').addEventListener('wheel', e => { e.preventDefault(); player.setVolume(S.volume + (e.deltaY < 0 ? 0.05 : -0.05)); toast(`עוצמה ${Math.round(S.volume * 100)}%`); }, { passive: false });
function swipe(node, onSwipe) {
  let sx = 0, sy = 0, t = 0;
  node.addEventListener('touchstart', e => { sx = e.touches[0].clientX; sy = e.touches[0].clientY; t = Date.now(); }, { passive: true });
  node.addEventListener('touchend', e => { const dx = e.changedTouches[0].clientX - sx, dy = e.changedTouches[0].clientY - sy; if (Date.now() - t < 600) onSwipe(dx, dy); }, { passive: true });
}
LG.swipe = swipe;
swipe($('#bar'), (dx, dy) => { if (Math.abs(dx) > 70 && Math.abs(dy) < 40) player.step(dx < 0 ? 1 : -1); else if (dy < -50 && Math.abs(dx) < 40) LG.nowView.open(); });
swipe($('.now-head'), (dx, dy) => { if (dy > 70) LG.nowView.close(); });

LG.keys.push(
  { key: 'ArrowUp', label: '↑ / ↓', desc: 'עוצמת קול', when: () => $('#tv').hidden && !S.tvMode && !LG.overlay.isOpen, run: () => player.setVolume(S.volume + 0.05) },
  { key: 'ArrowDown', when: () => $('#tv').hidden && !S.tvMode && !LG.overlay.isOpen, run: () => player.setVolume(S.volume - 0.05) },
  { key: 'e', desc: 'אקולייזר', run: () => !LG.overlay.isOpen && openEq() },
  ...'123456789'.split('').map((d, i) => ({ key: d, label: i ? '' : '1–9', desc: i ? '' : 'ניגון מועדף לפי מספר', when: () => $('#tv').hidden || $('#tv').classList.contains('is-mini'), run: () => { const f = state.favs[i]; if (f) player.play(f, state.favs); else toast(`אין מועדף מספר ${i + 1}`); } })),
);
hooks.settings.push(({ playGroup: g, toggle, choice, action }) => {
  action(g, 'אקולייזר ואפקטים', S.fx ? 'פעיל' : 'כבוי', 'פתיחה', openEq);
  toggle(g, 'tune', 'צליל כיוונון במעבר תחנות', 'רחש קצר של חוגת רדיו');
  toggle(g, 'fadeIn', 'כניסה הדרגתית', 'העוצמה עולה בעדינות כשתחנה מתחילה');
  toggle(g, 'fadeSleep', 'דעיכה לפני כיבוי', 'טיימר השינה מנמיך את הקול בשניות האחרונות');
  toggle(g, 'reconnect', 'חיבור מחדש אוטומטי', 'כשהשידור נופל, מנסים שוב לפני שמוותרים');
  toggle(g, 'altAuto', 'מעבר למקור חלופי', 'כשתחנה לא עולה, מחפשים אותה בכתובת אחרת');
  toggle(g, 'volPer', 'לזכור עוצמה לכל תחנה');
  toggle(g, 'autoplay', 'להתחיל לנגן מיד בפתיחה', 'התחנה האחרונה תתחיל לבד, אם הדפדפן מרשה');
  choice(g, 'stillHours', 'לשאול "עדיין מאזינים?"', [[0, 'אף פעם'], [2, 'אחרי שעתיים'], [4, 'אחרי 4 שעות']], 'עוצר את הניגון אם לא נגעתם במכשיר');
  action(g, 'רעש רקע מרגיע', NOISES[S.noise] || 'כבוי', 'בחירה', noiseSheet);
});
on('boot', q => { if (S.autoplay && !q.get('s') && !q.get('t') && !q.get('u') && state.recent[0] && state.recent[0].kind === 'radio') player.play(state.recent[0], state.recent.filter(r => r.kind === 'radio')); });
Object.assign(LG.views, { eq: openEq });
Object.assign(LG, { openEq, noiseSheet, fx: { onFx, setNoise, NOISES } });
})();
