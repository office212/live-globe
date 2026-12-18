/* גלובוס חי — the library: collections, favourites management, history, details, import/export, transfer, statistics, passport. */
(() => {
'use strict';
const { $, $$, el, btn, S, state, store, raw, on, emit, hooks, player, toast, sheet, ask, page, seg, selectNode, overlay, defaults, cName, flagNode, flag, BY_A2, CONTINENTS, TAGS, TV_CAT, num, slim, isFav, toggleFav, cardNode, artNode, download, parseM3U, radioApi, cleanRadio, dead, refreshLocalRows, renderRows, shareUrl, shareLink, openList, hash, ICON } = LG;
const save = { favs: () => { store.set('lg.favs', state.favs); refreshLocalRows(); emit('favs'); }, custom: () => { store.set('lg.custom', state.custom); refreshLocalRows(); } };
const esc = s => String(s == null ? '' : s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));

/* ---------- collections ---------- */
let cols = store.get('lg.cols', []);
const saveCols = () => { store.set('lg.cols', cols); renderRows(); };
const newCol = (name, items = []) => { const c = { id: 'col' + Date.now().toString(36), name, items: items.map(slim) }; cols.push(c); saveCols(); return c; };
function colSheet(items) {
  const list = Array.isArray(items) ? items : [items]; const one = list.length === 1 ? list[0] : null;
  sheet.open(one ? `לאיזה אוסף להוסיף את "${one.name}"?` : `הוספת ${num(list.length)} פריטים לאוסף`, [
    ...cols.map(c => { const has = one && c.items.some(i => i.id === one.id); return { icon: has ? 'check' : 'folder', label: c.name, hint: `${num(c.items.length)} פריטים`, on: has, run: () => { if (has) c.items = c.items.filter(i => i.id !== one.id); else for (const it of list) if (!c.items.some(i => i.id === it.id)) c.items.push(slim(it)); saveCols(); toast(has ? `הוסר מ"${c.name}"` : `נוסף ל"${c.name}"`); } }; }),
    { icon: 'plus', label: 'אוסף חדש…', run: async () => { const name = await ask('שם האוסף', { placeholder: 'למשל: בוקר, נסיעות, ילדים' }); if (name) { newCol(name.slice(0, 40), list); toast(`האוסף "${name}" נוצר`); } } },
  ]);
}
hooks.rows.push(defs => { const i = defs.findIndex(d => d.id === 'custom'); defs.splice(i + 1, 0, ...cols.filter(c => c.items.length).map(c => ({ id: c.id, group: 'mine', kind: 'mixed', local: true, title: c.name, load: async () => c.items }))); return defs; });
hooks.actions.push(it => [{ icon: 'folder', label: 'הוספה לאוסף', run: () => colSheet(it) }, { icon: 'info', label: 'פרטים מלאים', run: () => details(it) }]);
hooks.listTools.push(({ items, root }) => [btn('tool-btn', 'שמירה כאוסף', async () => { const name = await ask('שם האוסף', { value: root.title.slice(0, 40) }); if (name) { newCol(name, items().slice(0, 300)); toast('הרשימה נשמרה כאוסף'); } }, 'folder')]);

/* ---------- notes, aliases, pins ---------- */
const favOf = it => state.favs.find(f => f.id === it.id);
async function editFav(it, field, title, placeholder) {
  if (!isFav(it)) toggleFav(it);
  const f = favOf(it); const v = await ask(title, { value: f[field] || '', placeholder });
  if (v === null && !f[field]) return; f[field] = v || ''; if (field === 'alias') it.alias = f.alias; save.favs(); toast('נשמר');
}

/* ---------- details page ---------- */
function qrNode(text, size = 5) { try { const q = qrcode(0, 'M'); q.addData(text); q.make(); const d = el('div', 'qr'); d.innerHTML = q.createSvgTag({ cellSize: size, margin: 2, scalable: true }); return d; } catch { return el('p', 'empty', 'הקישור ארוך מדי לקוד QR.'); } }
const voted = new Set();
function details(it) {
  page(it.alias || it.name, body => {
    const head = el('div', 'detail-head'); const art = el('div', 'detail-art ' + it.kind); art.append(artNode(it)); const info = el('div');
    const sub = el('p', 'detail-sub'); sub.append(flagNode(it.cc), cName(it.cc) || (it.custom ? 'תחנה שהוספתי' : '')); info.append(el('h3', '', it.name), sub);
    const f = favOf(it); if (f && f.note) info.append(el('p', 'detail-note', f.note));
    head.append(art, info); body.append(head);
    const acts = el('div', 'now-actions detail-acts');
    acts.append(btn('pill', 'ניגון', () => player.play(it, [it]), 'play'), btn('pill' + (isFav(it) ? ' is-fav' : ''), isFav(it) ? 'במועדפים' : 'למועדפים', () => { toggleFav(it); overlay.refresh(overlay.top()); }, isFav(it) ? 'starOn' : 'star'),
      btn('pill', 'לאוסף', () => colSheet(it), 'folder'), btn('pill', 'הערה', () => editFav(it, 'note', 'הערה אישית', 'מה כדאי לזכור על התחנה?').then(() => overlay.refresh(overlay.top())), 'edit'), btn('pill', 'שם משלי', () => editFav(it, 'alias', 'שם שיוצג במקום השם המקורי', it.name).then(() => overlay.refresh(overlay.top())), 'edit'));
    if (it.kind === 'radio' && it.uuid) acts.append(btn('pill', 'הצבעה במאגר', async () => { if (voted.has(it.uuid)) return toast('כבר הצבעתם לתחנה הזו'); try { const r = await radioApi('vote/' + it.uuid); voted.add(it.uuid); toast(r.ok ? 'ההצבעה נרשמה במאגר הפתוח' : 'אפשר להצביע לתחנה פעם ב־10 דקות'); } catch { toast('ההצבעה לא נשלחה'); } }, 'thumb'));
    if (it.pos) acts.append(btn('pill', 'הצגה על הגלובוס', async () => { await overlay.closeAll(); scrollTo({ top: 0 }); LG.globe.flyToPoint(it.pos, 4); }, 'target'));
    body.append(acts);
    const dl = el('dl', 'facts');
    const fact = (k, v) => { if (v || v === 0) dl.append(el('dt', '', k), el('dd', '', String(v))); };
    fact('סוג', it.kind === 'tv' ? 'ערוץ טלוויזיה' : 'תחנת רדיו'); fact('מדינה', cName(it.cc)); fact('אזור', it.region); fact('שפה', it.lang);
    fact('קטגוריה', TV_CAT[it.group]); fact('תגיות', (it.tags || []).map(t => TAGS[t] || t).join(', ')); fact('פורמט', it.codec); fact('קצב', it.bitrate ? it.bitrate + ' kbps' : ''); fact('איכות', it.quality);
    fact('הצבעות במאגר', it.votes ? num(it.votes) : ''); fact('האזנות ביממה האחרונה', it.clicks ? num(it.clicks) : ''); fact('מגמה', it.trend ? (it.trend > 0 ? '+' : '') + num(it.trend) : ''); fact('מיקום', it.pos ? `${it.pos[1].toFixed(2)}, ${it.pos[0].toFixed(2)}` : '');
    const st = stats.byItem[it.id]; fact('האזנתם', st ? fmtDur(st.s) : '');
    body.append(el('h3', 'group-title', 'פרטים'), dl);
    const url = shareUrl(it); const tools = el('div', 'now-actions detail-acts');
    tools.append(btn('pill', 'העתקת כתובת השידור', () => navigator.clipboard ? navigator.clipboard.writeText(it.url).then(() => toast('הכתובת הועתקה')) : toast(it.url), 'copy'),
      btn('pill', 'פתיחה בנגן חיצוני', () => download(safeName(it.name) + '.m3u', `#EXTM3U\n#EXTINF:-1,${it.name}\n${it.url}\n`, 'audio/x-mpegurl'), 'link'),
      btn('pill', 'שיתוף', () => shareLink(url, it.name, `${it.name} בשידור חי`), 'share'), btn('pill', 'כרטיס שיתוף כתמונה', () => shareCard(it), 'camera'));
    if (it.home) { const a = el('a', 'pill'); a.href = it.home; a.target = '_blank'; a.rel = 'noopener'; a.innerHTML = ICON.link; a.append(el('span', '', 'אתר התחנה')); tools.append(a); }
    body.append(el('h3', 'group-title', 'שיתוף ופתיחה'), tools, el('h3', 'group-title', 'קוד QR'), qrNode(url));
  });
}
const safeName = s => s.replace(/[^\p{L}\p{N} _-]/gu, '').trim().slice(0, 50) || 'live-globe';
function cardCanvas(draw) { const c = document.createElement('canvas'); c.width = c.height = 1080; const x = c.getContext('2d'); x.direction = 'rtl'; draw(x); return c; }
function finishCard(c, name, title) { c.toBlob(async b => { if (!b) return; const file = new File([b], name + '.png', { type: 'image/png' }); if (navigator.canShare && navigator.canShare({ files: [file] })) navigator.share({ files: [file], title }).catch(() => {}); else { download(name + '.png', b, 'image/png'); toast('התמונה נשמרה'); } }); }
function shareCard(it) {
  const h = hash(it.name) % 360;
  finishCard(cardCanvas(x => {
    const g = x.createLinearGradient(0, 0, 1080, 1080); g.addColorStop(0, `hsl(${h} 60% 32%)`); g.addColorStop(1, `hsl(${(h + 40) % 360} 65% 10%)`); x.fillStyle = g; x.fillRect(0, 0, 1080, 1080);
    x.fillStyle = 'rgba(255,255,255,.75)'; x.font = '500 44px Heebo, sans-serif'; x.textAlign = 'right'; x.fillText('מאזינים עכשיו ל־', 1000, 380);
    x.fillStyle = '#fff'; x.font = '700 150px Karantina, Heebo, sans-serif'; wrapText(x, it.name, 1000, 520, 920, 140);
    x.font = '500 48px Heebo, sans-serif'; x.fillStyle = 'rgba(255,255,255,.8)'; x.fillText([flag(it.cc), cName(it.cc)].filter(Boolean).join(' '), 1000, 900);
    x.textAlign = 'left'; x.font = '700 64px Karantina, Heebo, sans-serif'; x.fillStyle = '#fff'; x.fillText('גלובוס חי', 80, 1000); x.fillStyle = '#FF4D4D'; x.beginPath(); x.arc(60, 978, 12, 0, 7); x.fill();
  }), safeName(it.name), it.name);
}
function wrapText(x, text, rx, y, maxW, lh) { const words = text.split(/\s+/); let ln = ''; let n = 0; for (const w of words) { const t = ln ? ln + ' ' + w : w; if (x.measureText(t).width > maxW && ln) { x.fillText(ln, rx, y + n * lh); ln = w; if (++n >= 2) break; } else ln = t; } if (n < 3 && ln) x.fillText(ln, rx, y + n * lh); }

/* ---------- export / import ---------- */
const EXPORTS = {
  m3u: ['M3U לנגנים כמו VLC', l => '#EXTM3U\n' + l.map(i => `#EXTINF:-1 tvg-logo="${i.logo || ''}" group-title="${i.kind === 'tv' ? 'TV' : 'Radio'}",${i.name}\n${i.url}`).join('\n') + '\n', 'audio/x-mpegurl'],
  pls: ['PLS', l => '[playlist]\n' + l.map((i, n) => `File${n + 1}=${i.url}\nTitle${n + 1}=${i.name}\nLength${n + 1}=-1`).join('\n') + `\nNumberOfEntries=${l.length}\nVersion=2\n`, 'audio/x-scpls'],
  csv: ['CSV לגיליון אלקטרוני', l => '\ufeffname,kind,country,url\n' + l.map(i => [i.name, i.kind, i.cc || '', i.url].map(v => `"${String(v).replace(/"/g, '""')}"`).join(',')).join('\n') + '\n', 'text/csv'],
  opml: ['OPML', l => `<?xml version="1.0" encoding="UTF-8"?>\n<opml version="2.0"><head><title>Live Globe</title></head><body>\n${l.map(i => `<outline type="audio" text="${esc(i.name)}" URL="${esc(i.url)}"/>`).join('\n')}\n</body></opml>\n`, 'text/x-opml'],
  json: ['גיבוי מלא (JSON)', () => JSON.stringify(backup(), null, 1), 'application/json'],
};
const backup = () => ({ app: 'live-globe', version: 3, favs: state.favs, custom: state.custom, cols, hidden: [...state.hidden], pins: store.get('lg.pins', []), followC: store.get('lg.followC', []), settings: S });
const exportSheet = (items, name = 'live-globe') => sheet.open('באיזה פורמט לייצא?', Object.entries(EXPORTS).map(([ext, [label, make, type]]) => ({ icon: 'link', label, run: () => { if (!items.length && ext !== 'json') return toast('אין פריטים לייצא'); download(`${safeName(name)}.${ext}`, make(items), type); } })));
const okItem = i => i && typeof i.id === 'string' && typeof i.name === 'string' && /^https:/.test(i.url || '') && (i.kind === 'radio' || i.kind === 'tv');
function restore(d) {
  if (!d || d.app !== 'live-globe') throw new Error('not ours');
  const merge = (mine, theirs) => { const have = new Set(mine.map(i => i.id)); return [...mine, ...(Array.isArray(theirs) ? theirs.filter(okItem).filter(i => !have.has(i.id)).map(i => ({ ...slim(i), alias: i.alias, note: i.note, pin: i.pin })) : [])]; };
  state.favs = merge(state.favs, d.favs); state.custom = merge(state.custom, d.custom).map(c => ({ ...c, custom: true }));
  for (const c of Array.isArray(d.cols) ? d.cols : []) if (c && typeof c.name === 'string' && Array.isArray(c.items)) { const mine = cols.find(x => x.name === c.name); if (mine) mine.items = merge(mine.items, c.items); else cols.push({ id: 'col' + Math.random().toString(36).slice(2, 9), name: c.name.slice(0, 40), items: c.items.filter(okItem).map(slim) }); }
  if (Array.isArray(d.pins)) store.set('lg.pins', [...store.get('lg.pins', []), ...d.pins.filter(p => p && p.k && !store.get('lg.pins', []).some(x => x.k === p.k && x.v === p.v))].slice(0, 30));
  if (Array.isArray(d.followC)) store.set('lg.followC', [...new Set([...store.get('lg.followC', []), ...d.followC.filter(c => BY_A2[c])])]);
  if (d.settings && typeof d.settings === 'object') { for (const k of Object.keys(LG.DEF)) if (typeof d.settings[k] === typeof LG.DEF[k]) S[k] = d.settings[k]; LG.saveSettings(); LG.applySettings(); LG.globe.refresh(); }
  store.set('lg.favs', state.favs); store.set('lg.custom', state.custom); store.set('lg.cols', cols); renderRows(); emit('favs');
}
function importPlaylist(text, name) {
  const got = parseM3U(text, { strict: false }).map(i => ({ ...slim(i), id: 'c:' + i.url, kind: /radio|fm|\.mp3|\.aac|\.ogg|\/;|icecast|shoutcast/i.test(i.name + ' ' + i.url) && !/\.m3u8/i.test(i.url) ? 'radio' : 'tv', custom: true }));
  if (!got.length) return toast('לא מצאנו בקובץ שידורים בכתובת https');
  newCol((name || 'פלייליסט מיובא').replace(/\.(m3u8?|txt)$/i, '').slice(0, 40), got.slice(0, 2000)); toast(`יובאו ${num(Math.min(got.length, 2000))} שידורים לאוסף חדש`);
}
async function importFile(file) {
  const text = await file.text();
  if (/^\s*\{/.test(text)) { try { restore(JSON.parse(text)); toast('הגיבוי נטען'); } catch { toast('הקובץ הזה אינו גיבוי של גלובוס חי'); } }
  else importPlaylist(text, file.name);
}
function pickFile() { const i = el('input'); i.type = 'file'; i.accept = '.json,.m3u,.m3u8,.txt,application/json,audio/x-mpegurl'; i.addEventListener('change', () => i.files[0] && importFile(i.files[0])); i.click(); }
async function importUrl() {
  const u = await ask('כתובת של פלייליסט M3U', { type: 'url', placeholder: 'https://…' }); if (!u) return;
  if (!/^https:\/\//i.test(u)) return toast('הכתובת צריכה להתחיל ב־https://');
  try { importPlaylist(await (await LG.fetchT(u, 30000)).text(), new URL(u).pathname.split('/').pop()); } catch { toast('לא הצלחנו לקרוא את הכתובת. אפשר להוריד את הקובץ ולייבא אותו מהמכשיר'); }
}
addEventListener('dragover', e => { if (e.dataTransfer && [...e.dataTransfer.types].includes('Files')) e.preventDefault(); });
addEventListener('drop', e => { const f = e.dataTransfer && e.dataTransfer.files[0]; if (f) { e.preventDefault(); importFile(f); } });

/* ---------- move everything to another device with one link ---------- */
const b64 = { enc: bytes => btoa(String.fromCharCode(...bytes)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, ''), dec: s => Uint8Array.from(atob(s.replace(/-/g, '+').replace(/_/g, '/')), c => c.charCodeAt(0)) };
async function pack(obj) {
  const bytes = new TextEncoder().encode(JSON.stringify(obj));
  if (!window.CompressionStream) return 'j' + b64.enc(bytes);
  const z = new Uint8Array(await new Response(new Blob([bytes]).stream().pipeThrough(new CompressionStream('gzip'))).arrayBuffer());
  let s = ''; for (let i = 0; i < z.length; i += 8000) s += String.fromCharCode(...z.subarray(i, i + 8000));
  return 'z' + btoa(s).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}
async function unpack(s) {
  const bytes = b64.dec(s.slice(1));
  const out = s[0] === 'z' ? new Uint8Array(await new Response(new Blob([bytes]).stream().pipeThrough(new DecompressionStream('gzip'))).arrayBuffer()) : bytes;
  return JSON.parse(new TextDecoder().decode(out));
}
async function transfer(data = backup(), title = 'העברה למכשיר אחר') {
  const link = `${location.origin}${location.pathname}#import=${await pack(data)}`;
  page(title, body => {
    body.append(el('p', 'form-note', 'פתחו את הקישור במכשיר השני והכול יעבור: מועדפים, אוספים, תחנות שהוספתם והגדרות. המידע נמצא בתוך הקישור עצמו ולא נשמר בשום שרת.'));
    const acts = el('div', 'now-actions detail-acts'); acts.append(btn('pill', 'שיתוף הקישור', () => shareLink(link, 'גלובוס חי', 'הספרייה שלי בגלובוס חי'), 'share'), btn('pill', 'העתקה', () => navigator.clipboard && navigator.clipboard.writeText(link).then(() => toast('הקישור הועתק')), 'copy'));
    body.append(acts, link.length < 2400 ? qrNode(link, 4) : el('p', 'empty', 'הספרייה גדולה מדי לקוד QR, אבל הקישור עובד.'));
  });
}
on('boot', async () => {
  const m = /^#import=(.+)$/.exec(location.hash); if (!m) return;
  history.replaceState(null, '', location.pathname);
  try { const d = await unpack(m[1]); const n = (d.favs || []).length + (d.cols || []).reduce((a, c) => a + (c.items || []).length, 0); if (await LG.confirm(`לייבא ספרייה עם ${num(n)} פריטים למכשיר הזה?`, 'ייבוא', false)) { restore(d); toast('הספרייה יובאה'); } } catch { toast('קישור הייבוא פגום'); }
});

/* ---------- health check ---------- */
async function healthCheck() {
  const radios = state.favs.filter(f => f.kind === 'radio' && f.uuid); if (!radios.length) return toast('אין במועדפים תחנות רדיו לבדיקה');
  toast('בודקים את המועדפים מול המאגר…'); let ok = 0, bad = 0, moved = 0, gone = 0;
  try {
    for (let i = 0; i < radios.length; i += 40) {
      const chunk = radios.slice(i, i + 40); const got = await radioApi('stations/byuuid?uuids=' + chunk.map(c => c.uuid).join(','), 30000); const map = new Map(got.map(g => [g.stationuuid, g]));
      for (const f of chunk) { const g = map.get(f.uuid); if (!g) { gone++; continue; } const u = g.url_resolved || g.url; if (u && u !== f.url && /^https:/.test(u)) { f.url = u; moved++; } if (g.lastcheckok == 1) { ok++; dead.delete(f.id); } else { bad++; dead.add(f.id); } }
    }
    save.favs(); LG.markCards();
    sheet.open('בדיקת המועדפים הסתיימה', [{ icon: 'check', label: `${num(ok)} תחנות תקינות` }, bad && { icon: 'x', label: `${num(bad)} לא משדרות כרגע`, hint: 'סומנו בעמעום' }, moved && { icon: 'link', label: `${num(moved)} כתובות עודכנו` }, gone && { icon: 'hide', label: `${num(gone)} כבר לא במאגר` }]);
  } catch { toast('הבדיקה לא הושלמה. בדקו את החיבור'); }
}

/* ---------- listening statistics, passport, achievements ---------- */
const stats = Object.assign({ total: 0, tv: 0, byItem: {}, byCc: {}, byTag: {}, byHour: Array(24).fill(0), byDay: {} }, store.get('lg.stats', {}));
const dayKey = (d = new Date()) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
const fmtDur = s => s >= 3600 ? `${(s / 3600).toFixed(1)} שעות` : s >= 60 ? `${Math.round(s / 60)} דקות` : `${Math.round(s)} שניות`;
const TICK = 15; let dirty = 0;
setInterval(() => {
  const it = player.current; if (!it || it.ghost || player.status !== 'playing') return;
  stats.total += TICK; if (it.kind === 'tv') stats.tv += TICK;
  const e = stats.byItem[it.id] || (stats.byItem[it.id] = { n: it.name, k: it.kind, c: it.cc, s: 0 }); e.s += TICK;
  if (it.cc) stats.byCc[it.cc] = (stats.byCc[it.cc] || 0) + TICK;
  const tag = it.kind === 'tv' ? it.group && 'tv:' + it.group : (it.tags || []).find(t => TAGS[t]); if (tag) stats.byTag[tag] = (stats.byTag[tag] || 0) + TICK;
  stats.byHour[new Date().getHours()] += TICK; const k = dayKey(); stats.byDay[k] = (stats.byDay[k] || 0) + TICK;
  if (++dirty >= 4) { dirty = 0; trim(); store.set('lg.stats', stats); checkBadges(); }
}, TICK * 1000);
function trim() { const ids = Object.keys(stats.byItem); if (ids.length > 400) for (const id of ids.sort((a, b) => stats.byItem[a].s - stats.byItem[b].s).slice(0, ids.length - 300)) delete stats.byItem[id]; const days = Object.keys(stats.byDay).sort(); for (const d of days.slice(0, Math.max(0, days.length - 120))) delete stats.byDay[d]; }
const passport = () => new Set(Object.keys(stats.byCc).filter(c => stats.byCc[c] >= 30 && BY_A2[c]));
LG.passport = passport;
function streak() { let n = 0; const d = new Date(); if (!stats.byDay[dayKey(d)]) d.setDate(d.getDate() - 1); while (stats.byDay[dayKey(d)] >= 60) { n++; d.setDate(d.getDate() - 1); } return n; }
const BADGES = [
  ['first', 'האזנה ראשונה', 'ניגנתם שידור ראשון', () => stats.total >= 30], ['h1', 'שעה באוויר', 'שעת האזנה מצטברת', () => stats.total >= 3600], ['h10', 'עשר שעות', '10 שעות האזנה', () => stats.total >= 36000], ['h100', 'מאה שעות', '100 שעות האזנה', () => stats.total >= 360000],
  ['c5', 'תייר', '5 מדינות בדרכון', () => passport().size >= 5], ['c20', 'גלובטרוטר', '20 מדינות בדרכון', () => passport().size >= 20], ['c50', 'אזרח העולם', '50 מדינות בדרכון', () => passport().size >= 50],
  ['cont', 'שש יבשות', 'האזנה מכל יבשת', () => CONTINENTS.every(([c]) => [...passport()].some(a => BY_A2[a].cont === c))],
  ['owl', 'ינשוף לילה', 'שעה של האזנה אחרי חצות', () => stats.byHour.slice(0, 5).reduce((a, b) => a + b, 0) >= 3600], ['bird', 'ציפור מוקדמת', 'שעה של האזנה לפני שמונה בבוקר', () => stats.byHour.slice(5, 8).reduce((a, b) => a + b, 0) >= 3600],
  ['streak7', 'שבוע רצוף', '7 ימים ברצף', () => streak() >= 7], ['fav10', 'אספן', '10 מועדפים', () => state.favs.length >= 10], ['tv1', 'מול המסך', 'שעת צפייה בטלוויזיה', () => stats.tv >= 3600], ['genres', 'טעם רחב', '8 ז\'אנרים שונים', () => Object.keys(stats.byTag).length >= 8],
];
let earned = store.get('lg.badges', []);
function checkBadges() { for (const [id, name, , test] of BADGES) if (!earned.includes(id) && test()) { earned.push(id); store.set('lg.badges', earned); toast(`הישג חדש: ${name}`, { label: 'לכל ההישגים', run: openStats }); } }
const bars = (rows, max, fmt) => { const box = el('div', 'bars'); for (const [label, v, node] of rows) { const r = el('div', 'bar-row'); const l = el('span', 'bar-label'); if (node) l.append(node); l.append(label); const t = el('span', 'bar-track'); const f = el('i'); f.style.width = Math.max(2, v / max * 100) + '%'; t.append(f); r.append(l, t, el('small', '', fmt(v))); box.append(r); } return box; };
function openStats() {
  page('הסטטיסטיקות שלי', body => {
    if (stats.total < 30) { body.append(el('p', 'empty', 'עוד אין מה להראות. אחרי כמה דקות האזנה יופיעו כאן התחנות, המדינות והשעות שלכם.')); return; }
    const kpi = el('div', 'kpis'); for (const [v, l] of [[fmtDur(stats.total), 'זמן האזנה וצפייה'], [num(passport().size), 'מדינות בדרכון'], [num(Object.keys(stats.byItem).length), 'תחנות וערוצים'], [num(streak()), 'ימים ברצף']]) { const k = el('div', 'kpi'); k.append(el('strong', '', v), el('span', '', l)); kpi.append(k); } body.append(kpi);
    const top = (obj, n) => Object.entries(obj).sort((a, b) => (b[1].s || b[1]) - (a[1].s || a[1])).slice(0, n);
    const items = top(stats.byItem, 6); body.append(el('h3', 'group-title', 'הכי הרבה זמן'), bars(items.map(([, v]) => [v.n, v.s]), items[0][1].s, fmtDur));
    const ccs = top(stats.byCc, 6).filter(([c]) => BY_A2[c]); if (ccs.length) body.append(el('h3', 'group-title', 'מדינות'), bars(ccs.map(([c, s]) => [cName(c), s, flagNode(c)]), ccs[0][1], fmtDur));
    const tags = top(stats.byTag, 6); if (tags.length) body.append(el('h3', 'group-title', "ז'אנרים וקטגוריות"), bars(tags.map(([t, s]) => [t.startsWith('tv:') ? 'טלוויזיה: ' + TV_CAT[t.slice(3)] : TAGS[t] || t, s]), tags[0][1], fmtDur));
    const hours = el('div', 'hours'); const hm = Math.max(1, ...stats.byHour); stats.byHour.forEach((v, h) => { const c = el('span', 'hour'); c.style.setProperty('--v', v / hm); c.title = `${h}:00 · ${fmtDur(v)}`; if (h % 6 === 0) c.dataset.h = h; hours.append(c); }); body.append(el('h3', 'group-title', 'באילו שעות'), hours);
    const days = []; for (let i = 6; i >= 0; i--) { const d = new Date(); d.setDate(d.getDate() - i); days.push([d.toLocaleDateString('he', { weekday: 'short' }), stats.byDay[dayKey(d)] || 0]); }
    body.append(el('h3', 'group-title', 'שבעת הימים האחרונים'), bars(days, Math.max(60, ...days.map(d => d[1])), fmtDur));
    body.append(el('h3', 'group-title', `הישגים (${earned.length}/${BADGES.length})`)); const bg = el('div', 'badges'); for (const [id, name, desc] of BADGES) { const b = el('div', 'badge-card' + (earned.includes(id) ? ' is-on' : '')); b.append(el('strong', '', name), el('small', '', desc)); bg.append(b); } body.append(bg);
    const acts = el('div', 'now-actions detail-acts'); acts.append(btn('pill', 'הדרכון שלי', openPassport, 'globe'), btn('pill', 'סיכום כתמונה', wrapped, 'camera'), btn('pill', 'איפוס הסטטיסטיקות', async () => { if (!await LG.confirm('למחוק את כל הסטטיסטיקות, הדרכון וההישגים?', 'מחיקה')) return; Object.assign(stats, { total: 0, tv: 0, byItem: {}, byCc: {}, byTag: {}, byHour: Array(24).fill(0), byDay: {} }); earned = []; store.set('lg.stats', stats); store.set('lg.badges', []); overlay.refresh(overlay.top()); }, 'trash')); body.append(acts);
  });
}
function openPassport() {
  page('הדרכון שלי', body => {
    const seen = passport(); body.append(el('p', 'form-note', `האזנתם לשידורים מ־${num(seen.size)} מדינות. כל מדינה שמאזינים לה חצי דקה מקבלת חותמת.`));
    for (const [c, name] of CONTINENTS) {
      const all = Object.values(BY_A2).filter(x => x.cont === c).sort((a, b) => a.he.localeCompare(b.he, 'he')); const got = all.filter(x => seen.has(x.a2)).length;
      body.append(el('h3', 'group-title', `${name} · ${got}/${all.length}`)); const pr = el('div', 'progress'); const f = el('i'); f.style.width = got / all.length * 100 + '%'; pr.append(f); body.append(pr);
      const g = el('div', 'stamps'); for (const x of all) { const b = btn('stamp' + (seen.has(x.a2) ? ' is-on' : ''), null, async () => { await overlay.closeAll(); LG.setCountry(x.a2); scrollTo({ top: 0 }); }); b.title = x.he; b.setAttribute('aria-label', x.he + (seen.has(x.a2) ? ', יש חותמת' : '')); b.append(flagNode(x.a2, 'fl fl-stamp')); g.append(b); } body.append(g);
    }
  });
}
function wrapped() {
  const top = Object.values(stats.byItem).sort((a, b) => b.s - a.s).slice(0, 3); const ccs = Object.entries(stats.byCc).sort((a, b) => b[1] - a[1]).slice(0, 3).filter(([c]) => BY_A2[c]);
  finishCard(cardCanvas(x => {
    const g = x.createLinearGradient(0, 0, 0, 1080); g.addColorStop(0, '#16224a'); g.addColorStop(1, '#070A12'); x.fillStyle = g; x.fillRect(0, 0, 1080, 1080); x.textAlign = 'right';
    x.fillStyle = LG.accent(); x.font = '500 44px Heebo, sans-serif'; x.fillText('הסיכום שלי בגלובוס חי', 1000, 130);
    x.fillStyle = '#fff'; x.font = '700 200px Karantina, Heebo, sans-serif'; x.fillText(fmtDur(stats.total), 1000, 330);
    x.font = '500 46px Heebo, sans-serif'; x.fillStyle = 'rgba(255,255,255,.75)'; x.fillText(`${passport().size} מדינות · ${Object.keys(stats.byItem).length} תחנות וערוצים · ${streak()} ימים ברצף`, 1000, 420);
    x.fillStyle = LG.accent(); x.fillText('הכי הרבה האזנתי ל־', 1000, 560); x.fillStyle = '#fff'; x.font = '700 76px Karantina, Heebo, sans-serif'; top.forEach((t, i) => x.fillText(t.n.slice(0, 26), 1000, 650 + i * 86));
    x.font = '500 46px Heebo, sans-serif'; x.fillStyle = 'rgba(255,255,255,.8)'; x.fillText(ccs.map(([c]) => `${flag(c)} ${cName(c)}`).join('   '), 1000, 960);
  }), 'live-globe-summary', 'הסיכום שלי בגלובוס חי');
}
hooks.card.push((c, it) => { if (stats.byItem[it.id]) c.classList.add('was-played'); const f = it.note && c.querySelector('.card-main'); if (f) f.title += ' · ' + it.note; });

/* ---------- library page ---------- */
const hiddenInfo = store.get('lg.hiddenInfo', {});
on('hide', it => { hiddenInfo[it.id] = it.name; store.set('lg.hiddenInfo', hiddenInfo); });
function rowItem(it, list, extra = []) {
  const r = el('div', 'lib-row'); const main = btn('lib-main', null, () => player.play(it, list)); const art = el('span', 'lib-art ' + it.kind); art.append(artNode(it));
  const t = el('span', 'lib-text'); const sub = el('small'); sub.append(flagNode(it.cc), [it.kind === 'tv' ? 'טלוויזיה' : 'רדיו', cName(it.cc), it.note].filter(Boolean).join(' · ')); t.append(el('strong', '', (it.pin ? '📌 ' : '') + (it.alias || it.name)), sub);
  main.append(art, t); r.append(main, ...extra, btn('icon-btn', null, () => LG.itemSheet(it, list), 'more')); return r;
}
function openLibrary(tab = 'favs') {
  const st = { tab, sel: null, colId: null };
  const view = {
    title: 'הספרייה שלי', placeholder: 'חיפוש בספרייה',
    tools() {
      const t = [seg([['favs', 'מועדפים'], ['cols', 'אוספים'], ['history', 'היסטוריה'], ['custom', 'שהוספתי'], ['hidden', 'מוסתרים']], st.tab, v => { st.tab = v; st.sel = null; st.colId = null; overlay.refresh(view); })];
      if (st.tab === 'favs') {
        t.push(selectNode([['', 'מיון…'], ['name', 'לפי שם'], ['cc', 'לפי מדינה'], ['kind', 'רדיו ואז טלוויזיה']], '', v => { if (!v) return; state.favs.sort((a, b) => v === 'name' ? (a.alias || a.name).localeCompare(b.alias || b.name) : v === 'cc' ? cName(a.cc).localeCompare(cName(b.cc), 'he') : a.kind.localeCompare(b.kind)); save.favs(); overlay.refresh(view); }, 'מיון המועדפים'));
        t.push(btn('tool-btn' + (st.sel ? ' is-on' : ''), st.sel ? `נבחרו ${st.sel.size}` : 'בחירה מרובה', () => { st.sel = st.sel ? null : new Set(); overlay.refresh(view); }, 'check'));
        if (st.sel && st.sel.size) { const picked = () => state.favs.filter(f => st.sel.has(f.id)); t.push(btn('tool-btn', 'לאוסף', () => colSheet(picked()), 'folder'), btn('tool-btn', 'ייצוא', () => exportSheet(picked(), 'favorites'), 'link'), btn('tool-btn', 'הסרה', async () => { if (!await LG.confirm(`להסיר ${st.sel.size} מועדפים?`, 'הסרה')) return; state.favs = state.favs.filter(f => !st.sel.has(f.id)); st.sel = null; save.favs(); overlay.refresh(view); }, 'trash')); }
        else t.push(btn('tool-btn', 'ייצוא', () => exportSheet(state.favs, 'favorites'), 'link'), btn('tool-btn', 'בדיקת תקינות', healthCheck, 'check'));
      }
      if (st.tab === 'cols') t.push(btn('tool-btn', 'אוסף חדש', async () => { const n = await ask('שם האוסף'); if (n) { newCol(n.slice(0, 40)); overlay.refresh(view); } }, 'plus'), btn('tool-btn', 'ייבוא קובץ', pickFile, 'folder'), btn('tool-btn', 'ייבוא מכתובת', importUrl, 'link'));
      if (st.tab === 'custom') t.push(btn('tool-btn', 'הוספת תחנה', () => editCustom(), 'plus'), btn('tool-btn', 'ייצוא', () => exportSheet(state.custom, 'my-stations'), 'link'));
      if (st.tab === 'history') t.push(btn('tool-btn', 'סטטיסטיקות', openStats, 'chart'), btn('tool-btn', 'דרכון', openPassport, 'globe'));
      return t;
    },
    render(body, q) {
      const match = i => !q || (i.alias || i.name || '').toLowerCase().includes(q.toLowerCase());
      if (st.tab === 'favs') {
        const list = [...state.favs.filter(f => f.pin), ...state.favs.filter(f => !f.pin)].filter(match);
        if (!list.length) return body.append(q ? el('p', 'empty', 'אין מועדף בשם הזה.') : LG.emptyNote('אין עדיין מועדפים. לחצו על הכוכב ליד תחנה או ערוץ כדי לשמור אותם כאן.', 'גלו תחנות', async () => { await overlay.closeAll(); LG.openBrowse(); }, 'compass'));
        const move = (it, d) => { const i = state.favs.indexOf(it), j = i + d; if (j < 0 || j >= state.favs.length) return; [state.favs[i], state.favs[j]] = [state.favs[j], state.favs[i]]; save.favs(); overlay.refresh(view); };
        list.forEach((it, n) => {
          const extra = st.sel ? [] : [btn('icon-btn sm', null, () => { it.pin = !it.pin; save.favs(); overlay.refresh(view); }, 'pin'), btn('icon-btn sm', null, () => move(it, -1), 'up'), btn('icon-btn sm', null, () => move(it, 1), 'down')];
          if (!st.sel) { extra[0].setAttribute('aria-label', it.pin ? 'ביטול נעיצה' : 'נעיצה לראש'); extra[0].classList.toggle('is-fav', !!it.pin); extra[1].setAttribute('aria-label', 'למעלה'); extra[2].setAttribute('aria-label', 'למטה'); }
          const r = rowItem(it, list, extra); if (n < 9 && !q) r.dataset.n = n + 1;
          if (st.sel) { const cb = el('input'); cb.type = 'checkbox'; cb.checked = st.sel.has(it.id); cb.setAttribute('aria-label', 'בחירת ' + it.name); cb.addEventListener('change', () => { cb.checked ? st.sel.add(it.id) : st.sel.delete(it.id); overlay.refresh(view); }); r.prepend(cb); }
          body.append(r);
        });
      } else if (st.tab === 'cols') {
        const c = cols.find(x => x.id === st.colId);
        if (!c) {
          if (!cols.length) return body.append(el('p', 'empty', 'אוסף הוא רשימה משלכם: תחנות לבוקר, לנסיעה, לילדים. אפשר גם לייבא קובץ M3U.'));
          const g = el('div', 'tiles'); for (const x of cols.filter(x => !q || x.name.includes(q))) g.append(LG.tile(x.name, () => { st.colId = x.id; overlay.refresh(view); }, `${num(x.items.length)} פריטים`, 'folder')); body.append(g);
        } else {
          const acts = el('div', 'now-actions detail-acts');
          acts.append(btn('pill', 'כל האוספים', () => { st.colId = null; overlay.refresh(view); }, 'back'), btn('pill', 'ניגון', () => c.items[0] && player.play(c.items[0], c.items), 'play'), btn('pill', 'שינוי שם', async () => { const n = await ask('שם האוסף', { value: c.name }); if (n) { c.name = n.slice(0, 40); saveCols(); overlay.refresh(view); } }, 'edit'),
            btn('pill', 'ייצוא', () => exportSheet(c.items, c.name), 'link'), btn('pill', 'שיתוף', () => transfer({ app: 'live-globe', version: 3, cols: [c] }, 'שיתוף האוסף'), 'share'), btn('pill', 'מחיקה', async () => { if (!await LG.confirm(`למחוק את האוסף "${c.name}"?`, 'מחיקה')) return; cols = cols.filter(x => x !== c); st.colId = null; saveCols(); overlay.refresh(view); }, 'trash'));
          body.append(el('h3', 'group-title', c.name), acts);
          const list = c.items.filter(match); if (!list.length) body.append(el('p', 'empty', 'האוסף ריק. הוסיפו אליו מתפריט שלוש הנקודות של כל תחנה.'));
          for (const it of list) body.append(rowItem(it, list, [btn('icon-btn sm', null, () => { c.items = c.items.filter(i => i !== it); saveCols(); overlay.refresh(view); }, 'x')]));
        }
      } else if (st.tab === 'history') {
        const list = state.recent.filter(match); if (!list.length) return body.append(q ? el('p', 'empty', 'אין בהיסטוריה שידור בשם הזה.') : LG.emptyNote('עוד לא ניגנתם כלום. כל תחנה או ערוץ שתפעילו יופיעו כאן.', 'הפתיעו אותי', async () => { await overlay.closeAll(); LG.surprise(); }, 'dice'));
        let last = '';
        for (const it of list) {
          const d = it.at ? new Date(it.at) : null; const label = !d ? 'מוקדם יותר' : dayKey(d) === dayKey() ? 'היום' : d.toLocaleDateString('he', { weekday: 'long', day: 'numeric', month: 'long' });
          if (label !== last) { body.append(el('h3', 'group-title', label)); last = label; }
          const time = el('small', 'lib-time', d ? d.toLocaleTimeString('he', { hour: '2-digit', minute: '2-digit' }) : '');
          body.append(rowItem(it, list, [time, btn('icon-btn sm', null, () => { state.recent = state.recent.filter(r => r !== it); store.set('lg.recent', state.recent); refreshLocalRows(); overlay.refresh(view); }, 'x')]));
        }
      } else if (st.tab === 'custom') {
        const list = state.custom.filter(match); if (!list.length) return body.append(el('p', 'empty', 'יש לכם כתובת שידור משלכם? הוסיפו אותה והיא תופיע בדף הבית.'));
        for (const it of list) body.append(rowItem(it, list, [btn('icon-btn sm', null, () => editCustom(it), 'edit')]));
      } else {
        const ids = [...state.hidden]; if (!ids.length) return body.append(el('p', 'empty', 'לא הסתרתם שום דבר.'));
        for (const id of ids) { const r = el('div', 'lib-row'); const t = el('span', 'lib-text'); t.append(el('strong', '', hiddenInfo[id] || 'פריט מוסתר')); r.append(t, btn('set-btn', 'להחזיר', () => { state.hidden.delete(id); store.set('lg.hidden', [...state.hidden]); renderRows(); overlay.refresh(view); })); body.append(r); }
      }
    },
  };
  overlay.open(view);
}

/* ---------- add / edit my own station ---------- */
function editCustom(it) {
  page(it ? 'עריכת תחנה' : 'הוספת תחנה', body => {
    const f = el('form', 'form'); let kind = it ? it.kind : 'radio';
    const field = (ph, val, type = 'text') => { const i = el('input', 'field'); i.placeholder = ph; i.value = val || ''; i.type = type; if (type === 'url') i.dir = 'ltr'; return i; };
    const name = field('שם התחנה', it && it.name); name.required = true; name.maxLength = 60;
    const url = field('כתובת השידור, מתחילה ב־https://', it && it.url, 'url'); url.required = true;
    const logo = field('כתובת של תמונה או לוגו (לא חובה)', it && it.logo, 'url');
    const cc = selectNode([['', 'בלי מדינה'], ...Object.values(BY_A2).sort((a, b) => a.he.localeCompare(b.he, 'he')).map(c => [c.a2, c.he])], (it && it.cc) || '', () => {}, 'מדינה');
    const kinds = el('div'); const paint = () => kinds.replaceChildren(seg([['radio', 'רדיו'], ['tv', 'טלוויזיה']], kind, k => { kind = k; paint(); })); paint();
    const test = btn('btn btn-ghost', 'בדיקת השידור', () => {
      const u = url.value.trim(); if (!/^https:\/\//i.test(u)) return toast('הכתובת צריכה להתחיל ב־https://'); toast('בודקים…');
      if (/\.m3u8(\?|$)/i.test(u)) return LG.fetchT(u, 10000).then(r => r.text()).then(t => toast(/#EXTM3U/.test(t) ? 'השידור עונה ונראה תקין' : 'הכתובת עונה, אבל לא נראית כמו שידור'), () => toast('לא הצלחנו לבדוק מכאן. ייתכן שהשידור עדיין ינגן'));
      const a = new Audio(); let done = false; const end = msg => { if (done) return; done = true; a.removeAttribute('src'); a.load(); toast(msg); };
      a.addEventListener('canplay', () => end('השידור עונה ונראה תקין')); a.addEventListener('error', () => end('השידור לא עלה. בדקו את הכתובת')); setTimeout(() => end('השידור לא ענה בזמן'), 10000); a.preload = 'auto'; a.muted = true; a.src = u; a.load();
    });
    const saveBtn = el('button', 'btn btn-primary', 'שמירה'); saveBtn.type = 'submit'; const row = el('div', 'hero-actions'); row.append(saveBtn, test);
    f.append(name, url, logo, cc, kinds, el('p', 'form-note', 'דפדפנים מנגנים רק שידורים בכתובת מאובטחת (https). כתובת של קובץ m3u8 מתאימה גם לרדיו וגם לטלוויזיה.'), row);
    f.addEventListener('submit', e => {
      e.preventDefault(); const u = url.value.trim();
      if (!/^https:\/\/\S+$/i.test(u)) { toast('הכתובת צריכה להתחיל ב־https://'); url.focus(); return; }
      const next = { id: 'c:' + u, kind, name: name.value.trim(), url: u, logo: /^https:/.test(logo.value.trim()) ? logo.value.trim() : '', cc: cc.value, tags: [], group: '', hls: /\.m3u8(\?|$)/i.test(u), custom: true };
      state.custom = [next, ...state.custom.filter(c => c.id !== next.id && (!it || c.id !== it.id))]; save.custom();
      toast(it ? 'התחנה עודכנה' : 'נוסף לתחנות שלי'); overlay.back(); if (!it) player.play(next, state.custom);
    });
    body.append(f);
  });
}
async function playUrl() { const u = await ask('כתובת שידור לניגון מיידי', { type: 'url', placeholder: 'https://…/stream.m3u8' }); if (!u) return; if (!/^https:\/\//i.test(u)) return toast('הכתובת צריכה להתחיל ב־https://'); const it = { id: 'c:' + u, kind: /\.m3u8(\?|$)/i.test(u) ? 'tv' : 'radio', name: 'שידור מכתובת', url: u, logo: '', cc: '', tags: [], group: '', hls: /\.m3u8(\?|$)/i.test(u) }; player.play(it, [it]); }
async function storagePage() {
  const est = navigator.storage && navigator.storage.estimate ? await navigator.storage.estimate() : null; let ls = 0; try { for (const k of Object.keys(localStorage)) if (k.startsWith('lg.')) ls += k.length + localStorage[k].length; } catch { /* private mode */ }
  sheet.open('אחסון במכשיר', [{ icon: 'info', label: `הספרייה וההגדרות: ${(ls / 1024).toFixed(1)} ק"ב` }, est && { icon: 'info', label: `מטמון האפליקציה: ${(est.usage / 1048576).toFixed(1)} מ"ב` },
    { icon: 'trash', label: 'ניקוי המטמון', hint: 'הלוגואים וקובצי האפליקציה יירדו מחדש', run: async () => { if ('caches' in window) for (const k of await caches.keys()) await caches.delete(k); toast('המטמון נוקה'); } }]);
}

hooks.settings.push(({ group, action }) => {
  const g = group('הספרייה שלי');
  action(g, 'ספרייה', `${num(state.favs.length)} מועדפים, ${num(cols.length)} אוספים`, 'פתיחה', () => openLibrary());
  action(g, 'הוספת תחנה או ערוץ', 'כתובת שידור משלכם, עם שם, לוגו ומדינה', 'הוספה', () => editCustom());
  action(g, 'ניגון מכתובת', 'להדביק קישור ולנגן בלי לשמור', 'ניגון', playUrl);
  action(g, 'ייבוא', 'גיבוי של גלובוס חי או פלייליסט M3U. אפשר גם לגרור קובץ לחלון', 'בחירת קובץ', pickFile);
  action(g, 'ייבוא פלייליסט מכתובת', 'קישור לקובץ M3U ברשת', 'הדבקת כתובת', importUrl);
  action(g, 'ייצוא', 'M3U, PLS, CSV, OPML או גיבוי מלא', 'בחירת פורמט', () => exportSheet(state.favs, 'live-globe'));
  action(g, 'העברה למכשיר אחר', 'קישור אחד או קוד QR, בלי חשבון ובלי שרת', 'יצירת קישור', () => transfer());
  action(g, 'בדיקת המועדפים', 'מוודא מול המאגר שהתחנות עדיין משדרות ומעדכן כתובות שהשתנו', 'בדיקה', healthCheck);
  action(g, 'סטטיסטיקות, דרכון והישגים', `${fmtDur(stats.total)} · ${num(passport().size)} מדינות · ${earned.length}/${BADGES.length} הישגים`, 'פתיחה', openStats);
  action(g, 'אחסון', 'כמה מקום האפליקציה תופסת', 'בדיקה', storagePage);
});
hooks.browse.push(({ section, tile }) => section('אצלי', [tile('הספרייה שלי', () => openLibrary(), `${num(state.favs.length)} מועדפים`, 'star'), tile('אוספים', () => openLibrary('cols'), `${num(cols.length)} אוספים`, 'folder'), tile('היסטוריה', () => openLibrary('history'), '', 'clock'), tile('סטטיסטיקות', openStats, fmtDur(stats.total), 'chart'), tile('הדרכון שלי', openPassport, `${num(passport().size)} מדינות`, 'globe')]));
LG.keys.push({ key: 'y', desc: 'הספרייה שלי', run: () => !overlay.isOpen && openLibrary() });
Object.assign(LG.views, { library: openLibrary, stats: openStats, passport: openPassport, add: () => editCustom() });
Object.assign(LG, { openLibrary, openStats, openPassport, details, colSheet, exportSheet, transfer, healthCheck, editCustom, playUrl, pickFile, importUrl, stats, qrNode, fmtDur, lib: { cols: () => cols, backup, restore, streak, BADGES } });
})();
