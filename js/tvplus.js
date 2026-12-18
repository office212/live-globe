/* גלובוס חי — television extras: quality, tracks, picture, stats, screenshots, multi-view, zapping, alternates. */
(() => {
'use strict';
const { $, $$, el, btn, S, on, emit, hooks, player, toast, sheet, defaults, saveSettings, setSetting, tvCountry, tvList, dead, download, cName, nav, syncLock, artNode, ICON, noMotion } = LG;
defaults({ tvFit: 'contain', tvBright: 1, tvContrast: 1, tvSat: 1, tvNight: false, tvAutoHide: true, wake: true, orient: true, miniSize: 'm', miniCorner: 'bl', tvAlt: true, autoPip: false });
const tv = $('#tv'), video = $('#video');
const isTv = () => player.current && player.current.kind === 'tv';

/* ---------- picture ---------- */
function applyPicture() {
  video.style.objectFit = S.tvFit;
  const f = [S.tvBright !== 1 && `brightness(${S.tvBright})`, S.tvContrast !== 1 && `contrast(${S.tvContrast})`, S.tvSat !== 1 && `saturate(${S.tvSat})`, S.tvNight && 'sepia(.3) brightness(.78)'].filter(Boolean).join(' ');
  video.style.filter = f; tv.dataset.size = S.miniSize; tv.dataset.corner = S.miniCorner;
  try { video.autoPictureInPicture = !!S.autoPip; } catch { /* not supported */ }
}
function pictureSheet() {
  const box = el('div', 'sheet-sliders');
  for (const [key, label] of [['tvBright', 'בהירות'], ['tvContrast', 'ניגודיות'], ['tvSat', 'רוויית צבע']]) {
    const r = el('input'); r.type = 'range'; r.min = 0.5; r.max = 1.6; r.step = 0.05; r.value = S[key]; r.setAttribute('aria-label', label);
    r.addEventListener('input', () => { S[key] = +r.value; saveSettings(); applyPicture(); });
    const l = el('label', 'sheet-range'); l.append(el('span', '', label), r); box.append(l);
  }
  sheet.open('כוונוני תמונה', [
    { icon: 'moon', label: 'מצב לילה: תמונה חמה ועמומה', on: S.tvNight, run: () => { setSetting('tvNight', !S.tvNight); applyPicture(); } },
    { icon: 'x', label: 'איפוס הכוונונים', run: () => { Object.assign(S, { tvBright: 1, tvContrast: 1, tvSat: 1, tvNight: false }); saveSettings(); applyPicture(); } },
  ], { node: box });
}
const FITS = { contain: 'התאמה למסך', cover: 'מילוי המסך', fill: 'מתיחה' };

/* ---------- quality, audio, subtitles (HLS streams) ---------- */
const pickSheet = (title, options, current, onPick) => sheet.open(title, options.map(([val, label, hint]) => ({ icon: val === current ? 'check' : '', label, hint, on: val === current, run: () => onPick(val) })));
function qualitySheet() {
  const h = player.hls; if (!h || !h.levels || h.levels.length < 2) return toast('לשידור הזה יש רמת איכות אחת');
  const cur = h.autoLevelEnabled ? -1 : h.currentLevel;
  pickSheet('איכות התמונה', [[-1, 'אוטומטית', 'לפי מהירות החיבור'], ...h.levels.map((l, i) => [i, l.height ? `${l.height}p` : `רמה ${i + 1}`, l.bitrate ? `${Math.round(l.bitrate / 1000)} kbps` : ''])], cur, v => { h.currentLevel = v; toast(v < 0 ? 'איכות אוטומטית' : 'האיכות הוחלפה'); });
}
function audioSheet() {
  const h = player.hls; if (!h || !h.audioTracks || h.audioTracks.length < 2) return toast('לשידור הזה יש רצועת שמע אחת');
  pickSheet('רצועת שמע', h.audioTracks.map((t, i) => [i, t.name || t.lang || `רצועה ${i + 1}`, t.lang || '']), h.audioTrack, v => { h.audioTrack = v; });
}
function subsSheet() {
  const h = player.hls; const tracks = h && h.subtitleTracks ? h.subtitleTracks : [];
  if (!tracks.length) return toast('לשידור הזה אין כתוביות');
  pickSheet('כתוביות', [[-1, 'בלי כתוביות'], ...tracks.map((t, i) => [i, t.name || t.lang || `כתוביות ${i + 1}`, t.lang || ''])], h.subtitleTrack, v => { h.subtitleDisplay = v >= 0; h.subtitleTrack = v; });
}
function goLive() {
  const h = player.hls; const edge = h && h.liveSyncPosition ? h.liveSyncPosition : (video.seekable.length ? video.seekable.end(video.seekable.length - 1) - 2 : 0);
  if (edge > 0) { video.currentTime = edge; video.play().catch(() => {}); toast('חזרנו לשידור החי'); }
}
on('hls', h => { if (S.saver && h.levels && h.levels.length > 1) { const cap = h.levels.reduce((best, l, i) => (l.height && l.height <= 480 ? i : best), 0); h.autoLevelCapping = cap; } });

/* ---------- stats for nerds ---------- */
const statsBox = $('#tvStats'); let statsT = 0;
function toggleStats(force) {
  const show = force === undefined ? statsBox.hidden : force; statsBox.hidden = !show; clearInterval(statsT);
  if (!show) return;
  const paint = () => {
    const h = player.hls; const q = video.getVideoPlaybackQuality ? video.getVideoPlaybackQuality() : null; const b = video.buffered;
    const ahead = b.length ? Math.max(0, b.end(b.length - 1) - video.currentTime) : 0; const lvl = h && h.levels && h.levels[h.currentLevel];
    statsBox.textContent = [`רזולוציה: ${video.videoWidth}×${video.videoHeight}`, lvl && lvl.bitrate ? `קצב: ${Math.round(lvl.bitrate / 1000)} kbps` : '', `מאגר: ${ahead.toFixed(1)} שנ׳`, q ? `פריימים שנפלו: ${q.droppedVideoFrames}/${q.totalVideoFrames}` : '', h && h.latency ? `השהיה מהשידור: ${h.latency.toFixed(1)} שנ׳` : '', h ? 'נגן: HLS' : 'נגן: מובנה'].filter(Boolean).join('\n');
  };
  paint(); statsT = setInterval(paint, 1000);
}
function screenshot() {
  try {
    const c = document.createElement('canvas'); c.width = video.videoWidth; c.height = video.videoHeight; if (!c.width) return toast('אין עדיין תמונה לצלם');
    c.getContext('2d').drawImage(video, 0, 0);
    c.toBlob(b => { if (b) { download(`${(player.current.name || 'tv').replace(/[^\p{L}\p{N} _-]/gu, '')}.png`, b, 'image/png'); toast('צילום המסך נשמר'); } });
  } catch { toast('השידור הזה לא מאפשר צילום מסך'); }
}
function cast(media) {
  if (media.remote && media.remote.prompt) media.remote.prompt().catch(() => toast('לא נמצא מסך לשידור'));
  else if (media.webkitShowPlaybackTargetPicker) media.webkitShowPlaybackTargetPicker();
  else toast('הדפדפן הזה לא תומך בשידור למסך אחר');
}
LG.cast = cast;
{ const nt = $('.now-tools'); if (nt) nt.append(btn('pill', 'שידור למכשיר', () => player.current && cast(player.mediaOf(player.current)), 'cast')); }

/* ---------- screen: wake lock, orientation, auto-hide, touch lock, audio only ---------- */
let wake = null;
async function syncWake() {
  const want = S.wake && player.status === 'playing' && (isTv() || document.body.classList.contains('mode-on')) && !document.hidden;
  try { if (want && !wake && navigator.wakeLock) { wake = await navigator.wakeLock.request('screen'); wake.addEventListener('release', () => { wake = null; }); } else if (!want && wake) { await wake.release(); wake = null; } } catch { wake = null; }
}
LG.syncWake = syncWake;
on('status', syncWake); document.addEventListener('visibilitychange', syncWake);
document.addEventListener('fullscreenchange', () => { if (S.orient && document.fullscreenElement === tv && screen.orientation && screen.orientation.lock) screen.orientation.lock('landscape').catch(() => {}); });
let idleT = 0;
const wakeUi = () => { tv.classList.remove('is-idle'); clearTimeout(idleT); if (S.tvAutoHide && player.status === 'playing' && isTv()) idleT = setTimeout(() => { if ($('#tvList').hidden && !sheet.isOpen && !tv.classList.contains('is-tall')) tv.classList.add('is-idle'); }, 3500); };
for (const ev of ['pointermove', 'pointerdown', 'keydown']) tv.addEventListener(ev, wakeUi, { passive: true });
on('status', wakeUi);
const lock = $('#tvLock'); let holdT = 0;
function touchLock(lockOn) { lock.hidden = !lockOn; if (lockOn) toast('המסך נעול. לחיצה ארוכה על המנעול משחררת'); }
const unlockBtn = $('#tvUnlock');
unlockBtn.addEventListener('pointerdown', () => { holdT = setTimeout(() => touchLock(false), 1100); });
for (const ev of ['pointerup', 'pointerleave', 'pointercancel']) unlockBtn.addEventListener(ev, () => clearTimeout(holdT));
function audioOnly(set) { tv.classList.toggle('audio-only', set); if (set && isTv()) { $('#tvCover').replaceChildren(artNode(player.current), el('p', '', 'האזנה בלבד. התמונה כבויה כדי לחסוך סוללה ונתונים')); if (player.hls) player.hls.nextLevel = 0; } }
on('play', () => { tv.classList.remove('audio-only'); lock.hidden = true; toggleStats(false); });
on('tv:close', () => { toggleStats(false); lock.hidden = true; });
video.addEventListener('dblclick', () => player.tvFull());

/* ---------- mini player: size and corner ---------- */
const miniOpen = $('#tvMiniOpen'); let drag = null;
miniOpen.addEventListener('pointerdown', e => { drag = { x: e.clientX, y: e.clientY, moved: false }; miniOpen.setPointerCapture(e.pointerId); });
miniOpen.addEventListener('pointermove', e => { if (drag && Math.hypot(e.clientX - drag.x, e.clientY - drag.y) > 14) { drag.moved = true; tv.style.transform = `translate(${e.clientX - drag.x}px, ${e.clientY - drag.y}px)`; } });
miniOpen.addEventListener('pointerup', e => {
  if (!drag) return; tv.style.transform = '';
  if (drag.moved) { const corner = (e.clientY < innerHeight / 2 ? 't' : 'b') + (e.clientX < innerWidth / 2 ? 'l' : 'r'); setSetting('miniCorner', corner); applyPicture(); }
  miniOpen.dataset.dragged = drag.moved ? '1' : ''; drag = null;
});
miniOpen.addEventListener('click', e => { if (miniOpen.dataset.dragged) { e.stopImmediatePropagation(); miniOpen.dataset.dragged = ''; } }, true);

/* ---------- zapping: arrows, swipes, channel numbers, last channel ---------- */
const full = () => !tv.hidden && !tv.classList.contains('is-mini');
// swipe down closes the player; swipe sideways changes channel (the list and the buttons do the same)
for (const zone of [$('#tvStage'), $('.tv-top')]) LG.swipe(zone, (dx, dy) => {
  if (!full() || !lock.hidden) return;
  if (dy > 90 && Math.abs(dx) < 80) player.closeTv(); else if (zone.id === 'tvStage' && Math.abs(dx) > 80 && Math.abs(dy) < 60) player.step(dx < 0 ? 1 : -1);
});
// a live broadcast has no timeline: the badge says "חי", and offers the way back after a pause
const liveBtn = $('#tvLive'); let liveT = 0;
video.addEventListener('timeupdate', () => {
  const now = Date.now(); if (now - liveT < 1500) return; liveT = now;
  const h = player.hls; let edge = h && h.liveSyncPosition ? h.liveSyncPosition : (video.seekable.length ? video.seekable.end(video.seekable.length - 1) : 0);
  const behind = isFinite(edge) && edge > 0 && edge - video.currentTime > 25;
  liveBtn.classList.toggle('is-behind', behind); liveBtn.lastElementChild.textContent = behind ? 'חזרה לשידור החי' : 'חי';
});
on('play', () => { liveBtn.classList.remove('is-behind'); liveBtn.lastElementChild.textContent = 'חי'; });
const numBox = $('#tvNum'); let digits = '', numT = 0;
function typeDigit(d) {
  digits = (digits + d).slice(-4); numBox.textContent = digits; numBox.hidden = false; clearTimeout(numT);
  numT = setTimeout(() => { const n = +digits; digits = ''; numBox.hidden = true; const q = player.queue; if (n >= 1 && n <= q.length) player.play(q[n - 1], q); else toast(`אין ערוץ מספר ${n} ברשימה`); }, 1400);
}
const lastChannel = () => { const p = player.prev; if (p) player.play(p, player.queue.some(q => q.id === p.id) ? player.queue : [p]); else toast('עוד לא היה ערוץ קודם'); };
LG.keys.push(
  { key: 'ArrowUp', label: '↑ / ↓ בטלוויזיה', desc: 'זפזופ בין ערוצים', when: full, run: () => player.step(-1) }, { key: 'ArrowDown', when: full, run: () => player.step(1) },
  { key: 'PageUp', when: full, run: () => player.step(-1) }, { key: 'PageDown', when: full, run: () => player.step(1) },
  ...'0123456789'.split('').map((d, i) => ({ key: d, label: i ? '' : '0–9 בטלוויזיה', desc: i ? '' : 'הקלדת מספר ערוץ', when: full, run: () => typeDigit(d) })),
  { key: 'Backspace', label: '⌫', desc: 'חזרה לערוץ הקודם', run: lastChannel },
  { key: 'l', desc: 'רשימת הערוצים', when: full, run: () => $('#tvListBtn').click() },
  { key: 'i', desc: 'סטטיסטיקות שידור', when: full, run: () => toggleStats() },
  { key: 'a', desc: 'החלפת יחס התמונה', when: full, run: () => { const k = Object.keys(FITS); setSetting('tvFit', k[(k.indexOf(S.tvFit) + 1) % 3]); applyPicture(); toast(FITS[S.tvFit]); } },
);
// the number keys above must win over the favourites quick-dial while the TV fills the screen
LG.keys.sort((a, b) => (b.when === full) - (a.when === full));

/* ---------- alternate sources ---------- */
const tvAlternates = async it => { if (!it.ch) return []; const pool = [...await tvCountry(it.cc || 'US').catch(() => []), ...await tvList('index.m3u').catch(() => [])]; const seen = new Set([it.url]); return pool.filter(c => c.ch === it.ch && !dead.has(c.id) && !seen.has(c.url) && seen.add(c.url)); };
hooks.fail.push((it, opts, queue) => {
  if (it.kind !== 'tv' || !S.tvAlt || opts.alt || !it.ch) return false;
  player.setStatus('loading');
  tvAlternates(it).then(list => {
    if (!player.current || player.current.id !== it.id) return;
    if (!list.length) return player.giveUp(it);
    dead.add(it.id); toast('עברנו למקור חלופי של הערוץ'); player.play(list[0], queue, { alt: true, auto: true });
  }, () => player.giveUp(it));
  return true;
});
function altSheet(it) { tvAlternates(it).then(list => { if (!list.length) return toast('לא נמצאו מקורות נוספים לערוץ'); sheet.open('מקורות חלופיים', list.slice(0, 12).map((a, i) => ({ icon: 'play', label: `מקור ${i + 1}${a.quality ? ' · ' + a.quality : ''}`, hint: a.geo ? 'מוגבל לפי אזור' : '', run: () => player.play(a, player.queue, { alt: true }) }))); }); }

/* ---------- multi-view: up to four channels at once ---------- */
const multi = (() => {
  const root = $('#multi'), grid = $('#multiGrid'); let cells = [], layer = null;
  function cell(it) {
    const box = el('div', 'multi-cell'); const v = el('video'); v.playsInline = true; v.muted = true; v.autoplay = true;
    const label = el('span', 'multi-name', it.name); const x = btn('icon-btn multi-x', null, e => { e.stopPropagation(); remove(c); }, 'x'); x.setAttribute('aria-label', `הסרת ${it.name}`);
    box.append(v, label, x); const c = { it, box, v, hls: null };
    box.addEventListener('click', () => focus(c));
    if (window.Hls && Hls.isSupported() && it.hls) { c.hls = new Hls({ maxBufferLength: 10, capLevelToPlayerSize: true }); c.hls.on(Hls.Events.ERROR, (_, d) => { if (d.fatal) box.classList.add('is-dead'); }); c.hls.loadSource(it.url); c.hls.attachMedia(v); }
    else v.src = it.url;
    v.play().catch(() => {}); v.addEventListener('error', () => box.classList.add('is-dead'));
    return c;
  }
  function focus(c) { for (const x of cells) { x.v.muted = x !== c; x.box.classList.toggle('is-on', x === c); } }
  function remove(c) { if (c.hls) c.hls.destroy(); c.v.removeAttribute('src'); c.v.load(); c.box.remove(); cells = cells.filter(x => x !== c); layout(); if (!cells.length) close(); else if (!cells.some(x => !x.v.muted)) focus(cells[0]); }
  function layout() { grid.dataset.n = cells.length; $('#multiAdd').hidden = cells.length >= 4; }
  async function add(it) {
    if (cells.some(c => c.it.id === it.id)) return toast('הערוץ כבר על המסך');
    if (cells.length >= 4) return toast('אפשר להציג עד ארבעה ערוצים');
    if (it.hls && !window.Hls) await new Promise(res => { const s = document.createElement('script'); s.src = 'vendor/hls.min.js'; s.onload = s.onerror = res; document.head.append(s); });
    const c = cell(it); cells.push(c); grid.append(c.box); layout(); if (cells.length === 1) focus(c);
  }
  function open(items) {
    if (root.hidden) { player.stop(); root.hidden = false; document.body.classList.add('mode-on'); layer = nav.push(() => { layer = null; close(true); }); syncLock(); }
    items.forEach(add);
  }
  function close(fromPop) {
    if (root.hidden) return; for (const c of cells.slice()) { if (c.hls) c.hls.destroy(); c.v.removeAttribute('src'); c.v.load(); c.box.remove(); } cells = [];
    root.hidden = true; document.body.classList.remove('mode-on'); syncLock(); if (layer && !fromPop) nav.drop(layer); layer = null;
  }
  let pool = [];
  $('#multiAdd').addEventListener('click', () => sheet.open('איזה ערוץ להוסיף?', pool.filter(p => !cells.some(c => c.it.id === p.id)).slice(0, 40).map(p => ({ icon: 'plus', label: p.name, hint: cName(p.cc), run: () => add(p) }))));
  $('#multiClose').addEventListener('click', () => close());
  on('mode:exit', () => close());
  return { open(items, from) { pool = (from || items).filter(i => i.kind === 'tv'); open(items); }, get isOpen() { return !root.hidden; } };
})();
LG.multi = multi;

/* ---------- menus ---------- */
hooks.tvMenu.push(it => [
  { icon: 'sliders', label: 'איכות התמונה', run: qualitySheet },
  { icon: 'volume', label: 'רצועת שמע', run: audioSheet },
  { icon: 'list', label: 'כתוביות', run: subsSheet },
  { icon: 'full', label: 'יחס תמונה: ' + FITS[S.tvFit], run: () => sheet.open('יחס תמונה', Object.entries(FITS).map(([k, label]) => ({ icon: k === S.tvFit ? 'check' : '', label, on: k === S.tvFit, run: () => { setSetting('tvFit', k); applyPicture(); } }))) },
  { icon: 'gear', label: 'כוונוני תמונה', run: pictureSheet },
  { icon: 'camera', label: 'צילום מסך', run: screenshot },
  { icon: 'grid', label: 'מולטי־מסך: עוד ערוצים במקביל', run: () => { const q = player.queue.slice(); multi.open([it], q); } },
  { icon: 'similar', label: 'מקורות חלופיים לערוץ', run: () => altSheet(it) },
  { icon: 'clock', label: 'חזרה לשידור החי', run: goLive },
  { icon: 'back', label: 'חזרה לערוץ הקודם', run: lastChannel },
  { icon: 'wave', label: 'האזנה בלבד', on: tv.classList.contains('audio-only'), run: () => audioOnly(!tv.classList.contains('audio-only')) },
  { icon: 'cast', label: 'שידור למסך אחר', run: () => cast(video) },
  { icon: 'hide', label: 'נעילת מסך נגד נגיעות', run: () => touchLock(true) },
  { icon: 'chart', label: 'סטטיסטיקות שידור', on: !statsBox.hidden, run: () => toggleStats() },
  { icon: 'mini', label: 'גודל הנגן הממוזער', run: () => sheet.open('גודל הנגן הממוזער', [['s', 'קטן'], ['m', 'בינוני'], ['l', 'גדול']].map(([k, label]) => ({ icon: k === S.miniSize ? 'check' : '', label, on: k === S.miniSize, run: () => { setSetting('miniSize', k); applyPicture(); } }))) },
  { icon: 'moon', label: 'טיימר שינה', run: LG.sleepSheet },
  { icon: 'more', label: 'עוד פעולות על הערוץ', run: () => LG.itemSheet(it, player.queue) },
]);
hooks.actions.push((it, list) => it.kind === 'tv' ? [{ icon: 'grid', label: 'פתיחה במולטי־מסך', run: () => multi.open([it], list && list.length ? list : [it]) }] : []);
hooks.settings.push(({ playGroup: g, toggle, choice }) => {
  toggle(g, 'tvAutoHide', 'להסתיר פקדים בזמן צפייה', 'הכפתורים נעלמים אחרי כמה שניות וחוזרים בנגיעה');
  toggle(g, 'tvAlt', 'מקור חלופי לערוץ שלא עולה');
  toggle(g, 'wake', 'לא לכבות את המסך בזמן צפייה');
  toggle(g, 'orient', 'לסובב לרוחב במסך מלא');
  toggle(g, 'autoPip', 'תמונה בתוך תמונה ביציאה מהלשונית', 'נתמך בעיקר כשהאפליקציה מותקנת');
  choice(g, 'tvFit', 'יחס תמונה', Object.entries(FITS));
});
on('settings', applyPicture); applyPicture();
if ('mediaSession' in navigator) { try { navigator.mediaSession.setActionHandler('enterpictureinpicture', () => video.requestPictureInPicture && video.requestPictureInPicture().catch(() => {})); } catch { /* not supported */ } }
Object.assign(LG, { tvx: { qualitySheet, audioSheet, subsSheet, screenshot, toggleStats, pictureSheet, goLive, lastChannel, audioOnly, touchLock } });
})();
