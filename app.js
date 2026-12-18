(() => {
'use strict';

/* ================= helpers ================= */
const $ = (s, r = document) => r.querySelector(s);
const el = (tag, cls, text) => { const n = document.createElement(tag); if (cls) n.className = cls; if (text != null) n.textContent = text; return n; };
const store = {
  get(k, d) { try { const v = localStorage.getItem(k); return v == null ? d : JSON.parse(v); } catch { return d; } },
  set(k, v) { try { localStorage.setItem(k, JSON.stringify(v)); } catch { /* private mode */ } },
};
const hash = s => { let h = 0; for (let i = 0; i < s.length; i++) h = (h * 31 + s.charCodeAt(i)) >>> 0; return h; };
const shuffle = a => { for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(Math.random() * (i + 1)); [a[i], a[j]] = [a[j], a[i]]; } return a; };
const debounce = (fn, ms) => { let t; return (...a) => { clearTimeout(t); t = setTimeout(() => fn(...a), ms); }; };
const reducedMotion = matchMedia('(prefers-reduced-motion: reduce)').matches;

async function fetchT(url, ms = 12000) {
  const ctl = new AbortController();
  const t = setTimeout(() => ctl.abort(), ms);
  try { const r = await fetch(url, { signal: ctl.signal }); if (!r.ok) throw new Error('HTTP ' + r.status); return r; }
  finally { clearTimeout(t); }
}

const ICON = {
  play: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M8 5v14l11-7z"/></svg>',
  pause: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M6 5h4v14H6zM14 5h4v14h-4z"/></svg>',
  star: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"><path d="m12 3 2.7 5.6 6.1.8-4.5 4.3 1.1 6.1L12 16.9 6.6 19.8l1.1-6.1L3.2 9.4l6.1-.8z"/></svg>',
  starOn: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="m12 3 2.7 5.6 6.1.8-4.5 4.3 1.1 6.1L12 16.9 6.6 19.8l1.1-6.1L3.2 9.4l6.1-.8z"/></svg>',
};

/* ================= countries ================= */
const BY_A2 = {};
for (const [num, [a2, he]] of Object.entries(window.COUNTRIES)) BY_A2[a2] = { num, a2, he };
const cName = a2 => (BY_A2[a2] && BY_A2[a2].he) || a2 || '';
const flag = a2 => /^[A-Z]{2}$/.test(a2 || '') ? String.fromCodePoint(...[...a2].map(c => 0x1F1E6 + c.charCodeAt(0) - 65)) : '🌐';

/* ================= state ================= */
const state = {
  cc: store.get('lg.cc', 'IL'),
  filter: 'all',
  favs: store.get('lg.favs', []),
  recent: store.get('lg.recent', []),
  radioCounts: null,
};
const dead = new Set();

/* ================= Radio Browser ================= */
let radioHosts = ['de1.api.radio-browser.info'];
fetchT('https://all.api.radio-browser.info/json/servers', 6000).then(r => r.json()).then(list => {
  const names = [...new Set(list.map(s => s.name).filter(Boolean))];
  if (names.length) radioHosts = shuffle(names);
}).catch(() => {});

async function radioApi(path) {
  let err;
  for (const host of radioHosts) {
    try { return await (await fetchT(`https://${host}/json/${path}`)).json(); }
    catch (e) { err = e; }
  }
  throw err || new Error('radio api');
}
function toRadio(s) {
  const url = s.url_resolved || s.url || '';
  const tags = (s.tags || '').split(',').map(t => t.trim()).filter(Boolean).slice(0, 2).join(', ');
  return {
    id: 'r:' + s.stationuuid, kind: 'radio', uuid: s.stationuuid,
    name: (s.name || '').trim() || 'תחנה ללא שם', url,
    logo: /^https:/.test(s.favicon || '') ? s.favicon : '',
    cc: (s.countrycode || '').toUpperCase(), sub: tags, hls: s.hls == 1,
  };
}
async function radioSearch(params, limit = 60, offset = 0) {
  const q = new URLSearchParams({ hidebroken: 'true', is_https: 'true', order: 'clickcount', reverse: 'true', limit, offset, ...params });
  const raw = await radioApi('stations/search?' + q);
  const seen = new Set(); const out = [];
  for (const s of raw) {
    const it = toRadio(s);
    const key = it.name.toLowerCase() + '|' + it.cc;
    if (!/^https:/.test(it.url) || seen.has(key)) continue;
    seen.add(key); out.push(it);
  }
  out.rawCount = raw.length;
  return out;
}

/* ================= iptv-org ================= */
const TV_BASE = 'https://iptv-org.github.io/iptv/';
const tvCache = new Map();
function parseM3U(text) {
  const out = []; const seen = new Set();
  let info = null, blocked = false;
  for (const raw of text.split(/\r?\n/)) {
    const line = raw.trim();
    if (!line) continue;
    if (line.startsWith('#EXTINF')) {
      const attrs = {}; let m; const re = /([\w-]+)="([^"]*)"/g; let last = 0;
      while ((m = re.exec(line))) { attrs[m[1]] = m[2]; last = re.lastIndex; }
      const comma = line.indexOf(',', last);
      info = { attrs, name: comma >= 0 ? line.slice(comma + 1).trim() : '' }; blocked = false;
    } else if (line.startsWith('#EXTVLCOPT') || line.startsWith('#KODIPROP')) {
      blocked = true; // needs custom headers a browser cannot send
    } else if (line[0] !== '#' && info) {
      const url = line; const cur = info; info = null;
      if (blocked || !/^https:/.test(url) || /\.mpd(\?|$)/i.test(url) || seen.has(url)) continue;
      seen.add(url);
      const id = cur.attrs['tvg-id'] || '';
      const cm = id.match(/\.([a-z]{2})(?:@|$)/i);
      let cc = cm ? cm[1].toUpperCase() : ''; if (cc === 'UK') cc = 'GB';
      const quality = (cur.name.match(/\((\d{3,4}p)\)/) || [])[1] || '';
      const geo = /\[Geo-blocked\]/i.test(cur.name);
      const name = cur.name.replace(/\s*\(\d{3,4}p\)/g, '').replace(/\s*\[[^\]]*\]/g, '').trim() || 'ערוץ ללא שם';
      const group = (cur.attrs['group-title'] || '').split(';')[0];
      out.push({ id: 't:' + url, kind: 'tv', name, url, logo: /^https:/.test(cur.attrs['tvg-logo'] || '') ? cur.attrs['tvg-logo'] : '', cc, sub: TV_CAT[group.toLowerCase()] || '', quality, geo, hls: /\.m3u8(\?|$)/i.test(url) });
    }
  }
  return out.sort((a, b) => a.geo - b.geo);
}
function tvList(path) {
  if (!tvCache.has(path)) {
    const p = fetchT(TV_BASE + path, 25000).then(r => r.text()).then(parseM3U);
    p.catch(() => tvCache.delete(path));
    tvCache.set(path, p);
  }
  return tvCache.get(path);
}
const tvCountry = async cc => {
  const code = cc === 'GB' ? 'uk' : cc.toLowerCase();
  try { return await tvList(`countries/${code}.m3u`); }
  catch (e) { if (/HTTP 404/.test(e.message)) return []; throw e; }
};
const TV_CAT = { news: 'חדשות', music: 'מוזיקה', kids: 'ילדים', sports: 'ספורט', documentary: 'דוקו', movies: 'סרטים', entertainment: 'בידור', general: 'כללי', culture: 'תרבות', religious: 'דת', education: 'חינוך', lifestyle: 'לייף סטייל', travel: 'טיולים', cooking: 'בישול', science: 'מדע', comedy: 'קומדיה', animation: 'אנימציה', series: 'סדרות', business: 'עסקים', classic: 'קלאסיקות', outdoor: 'טבע ושטח', weather: 'מזג אוויר', family: 'משפחה', auto: 'רכב', shop: 'קניות', legislative: 'פרלמנט' };

/* ================= favourites / recent ================= */
const slim = it => ({ id: it.id, kind: it.kind, uuid: it.uuid, name: it.name, url: it.url, logo: it.logo, cc: it.cc, sub: it.sub, hls: it.hls });
const isFav = it => state.favs.some(f => f.id === it.id);
function toggleFav(it) {
  if (isFav(it)) state.favs = state.favs.filter(f => f.id !== it.id);
  else state.favs.unshift(slim(it));
  store.set('lg.favs', state.favs);
  toast(isFav(it) ? 'נוסף למועדפים' : 'הוסר מהמועדפים');
  syncFavButtons(); refreshLocalRows();
}
function addRecent(it) {
  state.recent = [slim(it), ...state.recent.filter(r => r.id !== it.id)].slice(0, 24);
  store.set('lg.recent', state.recent);
}

/* ================= cards ================= */
function artNode(it) {
  const art = el('span', 'art');
  art.style.setProperty('--h', hash(it.name) % 360);
  const letters = it.name.replace(/[^\p{L}\p{N} ]/gu, ' ').trim().split(/\s+/).slice(0, 2).map(w => w[0] || '').join('').toUpperCase() || '•';
  art.append(el('span', 'fallback', letters));
  if (it.logo) {
    const img = new Image();
    img.loading = 'lazy'; img.decoding = 'async'; img.alt = ''; img.referrerPolicy = 'no-referrer';
    img.onerror = () => img.remove();
    img.src = it.logo; art.append(img);
  }
  return art;
}
function cardNode(it, list) {
  const b = el('button', 'card ' + it.kind);
  b.dataset.id = it.id; b.type = 'button';
  const art = artNode(it);
  if (it.quality) art.append(el('span', 'badge', it.quality));
  art.append(el('span', 'badge badge-live', 'חי'));
  b.append(art, el('span', 'card-name', it.name));
  const sub = it.kind === 'radio' ? (it.sub || cName(it.cc)) : [it.sub, it.geo ? 'מוגבל לפי אזור' : ''].filter(Boolean).join(', ') || cName(it.cc);
  b.append(el('span', 'card-sub', sub || '\u00a0'));
  b.title = it.name;
  if (dead.has(it.id)) b.classList.add('is-dead');
  if (player.current && player.current.id === it.id) b.classList.add('is-on');
  b.addEventListener('click', () => player.play(it, list));
  return b;
}
const skeletons = (kind, n = 8) => Array.from({ length: n }, () => { const c = el('div', 'card skeleton ' + kind); c.append(el('span', 'art'), el('span', 'card-name', '\u00a0')); return c; });
function markCards() {
  document.querySelectorAll('.card.is-on').forEach(c => c.classList.remove('is-on'));
  if (!player.current) return;
  document.querySelectorAll(`.card[data-id="${CSS.escape(player.current.id)}"]`).forEach(c => c.classList.add('is-on'));
}
const markDead = id => document.querySelectorAll(`.card[data-id="${CSS.escape(id)}"]`).forEach(c => c.classList.add('is-dead'));

/* ================= rows ================= */
const RADIO_TAGS = [['news', 'רדיו חדשות ואקטואליה'], ['pop', 'פופ'], ['rock', 'רוק'], ['jazz', "ג'אז"], ['classical', 'מוזיקה קלאסית'], ['electronic', 'אלקטרונית'], ['hip hop', 'היפ הופ'], ['80s', 'שנות השמונים'], ['oldies', 'להיטי זהב'], ['chillout', "צ'יל ורגוע"], ['latin', 'לטינית'], ['world music', 'מוזיקת עולם'], ['talk', 'דיבורים ותוכניות אירוח'], ['sports', 'רדיו ספורט']];
const TV_ROWS = [['news', 'ערוצי חדשות מכל העולם'], ['music', 'ערוצי מוזיקה'], ['sports', 'ספורט'], ['kids', 'ילדים'], ['documentary', 'דוקו'], ['movies', 'סרטים'], ['entertainment', 'בידור'], ['travel', 'טיולים'], ['cooking', 'בישול'], ['science', 'מדע'], ['religious', 'דת ומסורת'], ['culture', 'תרבות']];

function rowDefs() {
  const cc = state.cc, from = 'מ' + cName(cc);
  const defs = [
    { id: 'recent', kind: 'mixed', local: true, title: 'ממשיכים מאיפה שהפסקתם', load: async () => state.recent },
    { id: 'favs', kind: 'mixed', local: true, title: 'המועדפים שלי', load: async () => state.favs },
    { id: 'ctv', kind: 'tv', title: 'טלוויזיה ' + from, keep: true, load: () => tvCountry(cc), emptyMsg: `לא מצאנו ערוצי טלוויזיה פתוחים ${from}.` },
    { id: 'cradio', kind: 'radio', title: 'רדיו ' + from, keep: true, paged: true, load: (off = 0) => radioSearch({ countrycode: cc }, 100, off), emptyMsg: `לא מצאנו תחנות רדיו פתוחות ${from}.` },
    { id: 'wradio', kind: 'radio', title: 'התחנות הכי מושמעות בעולם', paged: true, load: (off = 0) => radioSearch({}, 100, off) },
    { id: 'tv-news', kind: 'tv', title: TV_ROWS[0][1], load: () => tvList('categories/news.m3u') },
    { id: 'hebrew', kind: 'radio', title: 'רדיו בעברית', paged: true, load: (off = 0) => radioSearch({ language: 'hebrew' }, 100, off) },
  ];
  const tags = RADIO_TAGS.map(([tag, title]) => ({ id: 'tag-' + tag, kind: 'radio', title, paged: true, load: (off = 0) => radioSearch({ tag }, 100, off) }));
  const tvs = TV_ROWS.slice(1).map(([cat, title]) => ({ id: 'tv-' + cat, kind: 'tv', title, load: () => tvList(`categories/${cat}.m3u`) }));
  for (let i = 0; i < Math.max(tags.length, tvs.length); i++) { if (tvs[i]) defs.push(tvs[i]); if (tags[i]) defs.push(tags[i]); }
  return defs;
}

let rowObserver;
const rowState = new Map(); // id -> {def, node, items}
function renderRows() {
  const root = $('#rows');
  root.textContent = ''; rowState.clear();
  if (rowObserver) rowObserver.disconnect();
  rowObserver = new IntersectionObserver(entries => {
    for (const e of entries) if (e.isIntersecting) { rowObserver.unobserve(e.target); loadRow(e.target.dataset.row); }
  }, { rootMargin: '500px 0px' });
  for (const def of rowDefs()) {
    if (state.filter !== 'all' && def.kind !== 'mixed' && def.kind !== state.filter) continue;
    const node = el('section', 'row'); node.dataset.row = def.id;
    const head = el('div', 'row-head');
    const more = el('button', 'row-more', 'לכל הרשימה'); more.type = 'button'; more.hidden = true;
    more.addEventListener('click', () => openList(def, rowState.get(def.id).items || []));
    const sc = el('div', 'scroller');
    const tools = el('div', 'row-tools');
    for (const [dir, label, d] of [[1, 'הקודמים', 'm9 6 6 6-6 6'], [-1, 'הבאים', 'm15 6-6 6 6 6']]) {
      const a = el('button', 'row-arrow'); a.type = 'button'; a.setAttribute('aria-label', label);
      a.innerHTML = `<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="${d}"/></svg>`;
      a.addEventListener('click', () => sc.scrollBy({ left: dir * sc.clientWidth * 0.85, behavior: reducedMotion ? 'auto' : 'smooth' }));
      tools.append(a);
    }
    tools.append(more);
    head.append(el('h2', '', def.title), tools);
    node.append(head, sc);
    rowState.set(def.id, { def, node, items: null });
    if (def.local) { node.hidden = true; root.append(node); loadRow(def.id); }
    else { sc.append(...skeletons(def.kind === 'tv' ? 'tv' : 'radio')); root.append(node); rowObserver.observe(node); }
  }
}
async function loadRow(id) {
  const rs = rowState.get(id); if (!rs) return;
  const { def, node } = rs; const sc = $('.scroller', node); const more = $('.row-more', node);
  node.querySelector('.row-note')?.remove();
  try {
    let items = await def.load(0);
    if (rowState.get(id) !== rs) return; // rows were re-rendered meanwhile
    if (state.filter !== 'all' && def.kind === 'mixed') items = items.filter(i => i.kind === state.filter);
    rs.items = items; sc.textContent = '';
    if (!items.length) {
      if (def.keep) { sc.hidden = true; node.append(el('p', 'row-note', def.emptyMsg)); } else node.hidden = true;
      if (id === 'ctv' || id === 'cradio') updateHeroSub();
      return;
    }
    node.hidden = false; sc.hidden = false;
    sc.append(...items.slice(0, 24).map(it => cardNode(it, items)));
    more.hidden = !(items.length > 6 || def.paged);
    if (id === 'ctv' || id === 'cradio') updateHeroSub();
  } catch {
    if (rowState.get(id) !== rs) return;
    sc.textContent = ''; sc.hidden = true;
    const note = el('p', 'row-note', 'הרשימה לא נטענה. בדקו את החיבור לאינטרנט.');
    const again = el('button', '', 'לנסות שוב'); again.type = 'button';
    again.addEventListener('click', () => { sc.hidden = false; sc.append(...skeletons(def.kind === 'tv' ? 'tv' : 'radio')); loadRow(id); });
    note.append(again); node.append(note);
  }
}
const refreshLocalRows = () => { loadRow('recent'); loadRow('favs'); };

/* ================= hero ================= */
function updateHero() {
  const name = cName(state.cc);
  const h = $('#heroTitle'); h.textContent = name; h.classList.toggle('is-long', name.length > 9);
  document.title = `גלובוס חי – ${name}`;
  updateHeroSub();
}
function updateHeroSub() {
  const parts = [];
  const tv = rowState.get('ctv')?.items; if (tv && tv.length) parts.push(`${tv.length.toLocaleString('he')} ערוצי טלוויזיה`);
  const rc = state.radioCounts && state.radioCounts[state.cc]; if (rc) parts.push(`${rc.toLocaleString('he')} תחנות רדיו`);
  $('#heroSub').textContent = parts.length ? parts.join(' ו־') + ' בשידור חי' : 'סובבו את הגלובוס ולחצו על מדינה';
}
function setCountry(cc, { fly = true } = {}) {
  if (!BY_A2[cc]) return;
  const changed = cc !== state.cc;
  state.cc = cc; store.set('lg.cc', cc);
  updateHero();
  if (changed) renderRows();
  if (fly) globe.flyTo(cc);
  globe.draw();
}
radioApi('countrycodes?hidebroken=true').then(list => {
  state.radioCounts = {}; for (const c of list) state.radioCounts[(c.name || '').toUpperCase()] = c.stationcount;
  updateHeroSub();
}).catch(() => {});

/* ================= globe ================= */
const globe = (() => {
  const canvas = $('#globe'); const ctx = canvas.getContext('2d');
  const projection = d3.geoOrthographic().clipAngle(90).precision(0.4);
  const path = d3.geoPath(projection, ctx);
  const graticule = d3.geoGraticule10();
  let features = [], byA2 = {}, w = 0, h = 0, zoom = 1, hover = null, userTouched = false, flying = false, raf = 0;
  const numToA2 = {}; for (const [num, [a2]] of Object.entries(window.COUNTRIES)) numToA2[num] = a2;

  function resize() {
    const r = canvas.getBoundingClientRect(); const dpr = Math.min(devicePixelRatio || 1, 2);
    w = r.width; h = r.height; if (!w || !h) return;
    canvas.width = Math.round(w * dpr); canvas.height = Math.round(h * dpr);
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    projection.translate([w / 2, h / 2]).scale(Math.min(w, h) / 2 / 1.13 * zoom);
    draw();
  }
  function draw() {
    if (!w) return;
    ctx.clearRect(0, 0, w, h);
    const R = projection.scale(), cx = w / 2, cy = h / 2;
    // atmosphere
    const glow = ctx.createRadialGradient(cx, cy, R * 0.96, cx, cy, R * 1.12);
    glow.addColorStop(0, 'rgba(96,130,255,.35)'); glow.addColorStop(1, 'rgba(96,130,255,0)');
    ctx.fillStyle = glow; ctx.beginPath(); ctx.arc(cx, cy, R * 1.12, 0, 7); ctx.fill();
    // ocean
    const sea = ctx.createRadialGradient(cx - R * .35, cy - R * .4, R * .05, cx, cy, R);
    sea.addColorStop(0, '#16224a'); sea.addColorStop(1, '#090d1c');
    ctx.fillStyle = sea; ctx.beginPath(); path({ type: 'Sphere' }); ctx.fill();
    ctx.strokeStyle = 'rgba(140,160,220,.08)'; ctx.lineWidth = 1; ctx.beginPath(); path(graticule); ctx.stroke();
    // land
    ctx.fillStyle = '#1d2947'; ctx.strokeStyle = '#33426e'; ctx.lineWidth = .7;
    ctx.beginPath(); for (const f of features) if (f !== byA2[state.cc] && f !== hover) path(f); ctx.fill(); ctx.stroke();
    if (hover && hover !== byA2[state.cc]) { ctx.fillStyle = '#3a4c80'; ctx.beginPath(); path(hover); ctx.fill(); }
    const sel = byA2[state.cc];
    if (sel) {
      ctx.save(); ctx.shadowColor = '#FFB547'; ctx.shadowBlur = 22; ctx.fillStyle = '#FFB547';
      ctx.beginPath(); path(sel); ctx.fill(); ctx.restore();
      const c = d3.geoCentroid(sel);
      if (d3.geoDistance(c, [-projection.rotate()[0], -projection.rotate()[1]]) < Math.PI / 2) {
        const p = projection(c);
        ctx.fillStyle = '#FF4D4D'; ctx.strokeStyle = '#070A12'; ctx.lineWidth = 2;
        ctx.beginPath(); ctx.arc(p[0], p[1], 5, 0, 7); ctx.fill(); ctx.stroke();
      }
    }
    // rim light
    ctx.strokeStyle = 'rgba(150,175,255,.35)'; ctx.lineWidth = 1.2; ctx.beginPath(); path({ type: 'Sphere' }); ctx.stroke();
  }
  function featureAt(x, y) {
    const p = projection.invert([x, y]); if (!p || isNaN(p[0])) return null;
    const dx = x - w / 2, dy = y - h / 2; if (dx * dx + dy * dy > projection.scale() ** 2) return null;
    return features.find(f => f.a2 && d3.geoContains(f, p)) || null;
  }
  function flyTo(cc) {
    const f = byA2[cc]; if (!f) return;
    const c = d3.geoCentroid(f); const from = projection.rotate(); const to = [-c[0], -c[1] * 0.75, 0];
    to[0] = from[0] + ((((to[0] - from[0]) % 360) + 540) % 360 - 180); // shortest way round
    if (reducedMotion) { projection.rotate(to); draw(); return; }
    const ip = d3.interpolate(from, to); const t0 = performance.now(); flying = true; cancelAnimationFrame(raf);
    const step = now => {
      const t = Math.min(1, (now - t0) / 1100);
      projection.rotate(ip(d3.easeCubicInOut(t))); draw();
      if (t < 1) raf = requestAnimationFrame(step); else { flying = false; idle(); }
    };
    raf = requestAnimationFrame(step);
  }
  function idle() { // slow drift until the first touch
    if (userTouched || reducedMotion || flying) return;
    let last = performance.now(); cancelAnimationFrame(raf);
    const step = now => {
      if (userTouched || flying) return;
      if (!document.hidden && canvas.getBoundingClientRect().bottom > 0) {
        const r = projection.rotate(); projection.rotate([r[0] + (now - last) * 0.004, r[1], 0]); draw();
      }
      last = now; raf = requestAnimationFrame(step);
    };
    raf = requestAnimationFrame(step);
  }

  // pointer handling: one finger rotates, two fingers zoom, a tap selects
  const pts = new Map(); let start = null, pinch0 = 0, zoom0 = 1;
  canvas.addEventListener('pointerdown', e => {
    canvas.setPointerCapture(e.pointerId); pts.set(e.pointerId, [e.offsetX, e.offsetY]);
    userTouched = true; if (!flying) cancelAnimationFrame(raf);
    if (pts.size === 1) start = { x: e.offsetX, y: e.offsetY, t: performance.now(), moved: 0 };
    if (pts.size === 2) { const [a, b] = [...pts.values()]; pinch0 = Math.hypot(a[0] - b[0], a[1] - b[1]); zoom0 = zoom; start = null; }
  });
  canvas.addEventListener('pointermove', e => {
    if (!pts.has(e.pointerId)) {
      if (e.pointerType === 'mouse') { const f = featureAt(e.offsetX, e.offsetY); if (f !== hover) { hover = f; canvas.title = f ? cName(f.a2) : ''; draw(); } }
      return;
    }
    const prev = pts.get(e.pointerId); pts.set(e.pointerId, [e.offsetX, e.offsetY]);
    if (pts.size === 1) {
      const dx = e.offsetX - prev[0], dy = e.offsetY - prev[1];
      if (start) start.moved += Math.abs(dx) + Math.abs(dy);
      if (flying) { flying = false; cancelAnimationFrame(raf); }
      const k = 180 / (Math.PI * projection.scale()); const r = projection.rotate();
      projection.rotate([r[0] + dx * k, Math.max(-75, Math.min(75, r[1] - dy * k)), 0]); draw();
    } else if (pts.size === 2 && pinch0) {
      const [a, b] = [...pts.values()];
      zoom = Math.max(1, Math.min(5, zoom0 * Math.hypot(a[0] - b[0], a[1] - b[1]) / pinch0)); resize();
    }
  });
  const up = e => {
    if (!pts.has(e.pointerId)) return; pts.delete(e.pointerId);
    if (start && e.type === 'pointerup' && start.moved < 8 && performance.now() - start.t < 500) {
      const f = featureAt(e.offsetX, e.offsetY); if (f) setCountry(f.a2);
    }
    start = null; pinch0 = 0;
  };
  canvas.addEventListener('pointerup', up); canvas.addEventListener('pointercancel', up);
  canvas.addEventListener('wheel', e => {
    if (!e.ctrlKey) return; // plain wheel scrolls the page; pinch on a trackpad zooms
    e.preventDefault(); userTouched = true; zoom = Math.max(1, Math.min(5, zoom * (e.deltaY < 0 ? 1.12 : 0.89))); resize();
  }, { passive: false });
  new ResizeObserver(resize).observe(canvas);

  fetch('vendor/countries-110m.json').then(r => r.json()).then(topo => {
    features = topojson.feature(topo, topo.objects.countries).features;
    for (const f of features) { f.a2 = numToA2[f.id] || null; if (f.a2) byA2[f.a2] = f; }
    const f = byA2[state.cc];
    if (f) { const c = d3.geoCentroid(f); projection.rotate([-c[0], -c[1] * 0.75, 0]); }
    draw(); idle();
  }).catch(() => {});

  return { draw, flyTo };
})();

/* ================= player ================= */
const player = (() => {
  const audio = new Audio(); audio.preload = 'none';
  const video = $('#video');
  const bar = $('#bar'), tv = $('#tv');
  let hls = null, token = 0, queue = [], qi = -1, status = 'idle', watchdog = 0, autoSkips = 0;
  const api = { current: null, play, stop };

  let hlsLib;
  const loadHls = () => hlsLib || (hlsLib = new Promise((res, rej) => { const s = document.createElement('script'); s.src = 'vendor/hls.min.js'; s.onload = res; s.onerror = rej; document.head.append(s); }));

  function setStatus(s, msg) {
    status = s;
    const it = api.current; if (!it) return;
    if (it.kind === 'radio') {
      bar.classList.toggle('is-playing', s === 'playing');
      $('#barStatus').textContent = msg || { loading: 'מתחבר…', playing: 'בשידור חי', paused: 'מושהה', error: 'התחנה לא זמינה כרגע' }[s] || '';
      $('#barPlay').innerHTML = s === 'loading' ? '<span class="spinner"></span>' : s === 'playing' ? ICON.pause : ICON.play;
      $('#barPlay').setAttribute('aria-label', s === 'playing' ? 'השהה' : 'נגן');
    } else {
      const box = $('#tvState');
      box.hidden = !(s === 'loading' || s === 'error');
      box.classList.toggle('is-loading', s === 'loading');
      $('#tvMsg').textContent = s === 'loading' ? 'מתחבר לשידור…' : (msg || 'הערוץ לא זמין כרגע. ייתכן שהוא חסום באזור שלכם.');
    }
    if ('mediaSession' in navigator) navigator.mediaSession.playbackState = s === 'playing' ? 'playing' : s === 'paused' ? 'paused' : 'none';
  }

  function teardown() {
    clearTimeout(watchdog);
    if (hls) { hls.destroy(); hls = null; }
    for (const m of [audio, video]) { m.pause(); m.removeAttribute('src'); m.load(); }
  }

  async function play(it, list, { auto = false } = {}) {
    const my = ++token; if (!auto) autoSkips = 0;
    teardown();
    api.current = it; queue = list && list.length ? list : [it]; qi = queue.findIndex(q => q.id === it.id);
    const media = it.kind === 'tv' ? video : audio;
    if (it.kind === 'tv') {
      bar.hidden = true; document.body.classList.remove('has-bar');
      if (tv.hidden) { tv.hidden = false; document.body.classList.add('locked'); nav.push('tv'); }
      $('#tvName').textContent = it.name; $('#tvSub').textContent = [flag(it.cc), cName(it.cc), it.sub].filter(Boolean).join(' ');
    } else {
      if (!tv.hidden) closeTv(true);
      bar.hidden = false; document.body.classList.add('has-bar');
      $('#barName').textContent = it.name;
      $('#barArt').replaceChildren(artNode(it));
    }
    syncFavButtons(); markCards(); setStatus('loading');
    if ('mediaSession' in navigator && window.MediaMetadata) {
      navigator.mediaSession.metadata = new MediaMetadata({ title: it.name, artist: cName(it.cc) || 'גלובוס חי', album: 'גלובוס חי', artwork: it.logo ? [{ src: it.logo }] : [{ src: 'icon-512.png', sizes: '512x512', type: 'image/png' }] });
    }
    watchdog = setTimeout(() => { if (my === token && status === 'loading') fail(my); }, 20000);
    try {
      const wantsHls = it.hls || /\.m3u8(\?|$)/i.test(it.url);
      if (wantsHls) {
        await loadHls().catch(() => {});
        if (my !== token) return;
        if (window.Hls && Hls.isSupported()) {
          hls = new Hls({ maxBufferLength: 20 });
          hls.on(Hls.Events.ERROR, (_, d) => { if (d.fatal) fail(my); });
          hls.loadSource(it.url); hls.attachMedia(media);
        } else media.src = it.url;
      } else media.src = it.url;
      await media.play();
    } catch (e) {
      if (my !== token || e.name === 'AbortError') return;
      if (e.name === 'NotAllowedError') { clearTimeout(watchdog); setStatus('paused', 'לחצו על נגן כדי להתחיל'); return; }
      fail(my);
    }
  }

  function fail(my) {
    if (my !== token || status === 'error') return;
    const it = api.current; clearTimeout(watchdog);
    dead.add(it.id); markDead(it.id);
    if (hls) { hls.destroy(); hls = null; }
    if (queue.length > 1 && autoSkips < 3 && it.kind === 'radio') { autoSkips++; toast(`"${it.name}" לא זמינה, עוברים לבאה`); step(1, true); return; }
    setStatus('error');
  }

  function step(dir, auto = false) {
    if (queue.length < 2) return;
    let i = qi;
    for (let n = 0; n < queue.length; n++) { i = (i + dir + queue.length) % queue.length; if (!dead.has(queue[i].id)) break; }
    play(queue[i], queue, { auto });
  }

  function onPlaying(media) {
    if (!api.current || media !== (api.current.kind === 'tv' ? video : audio)) return;
    clearTimeout(watchdog); const first = status === 'loading'; setStatus('playing');
    if (first) {
      autoSkips = 0; addRecent(api.current); loadRow('recent');
      if (api.current.uuid) radioApi('url/' + api.current.uuid).catch(() => {}); // counts the listen for the open directory
    }
  }
  for (const m of [audio, video]) {
    m.addEventListener('playing', () => onPlaying(m));
    m.addEventListener('waiting', () => { if (status === 'playing' && api.current && api.current.kind === 'radio') $('#barStatus').textContent = 'טוען…'; });
    m.addEventListener('pause', () => { if (status === 'playing') setStatus('paused'); });
    m.addEventListener('error', () => { if (m.getAttribute('src')) fail(token); });
  }

  function toggle() {
    const it = api.current; if (!it) return;
    const media = it.kind === 'tv' ? video : audio;
    if (status === 'playing' || status === 'loading') { media.pause(); clearTimeout(watchdog); setStatus('paused'); }
    else if (status === 'error' || !media.currentSrc) play(it, queue);
    else { setStatus('loading'); media.play().catch(() => fail(token)); } // live stream: resume jumps to now on most servers
  }
  function closeTv(silent) {
    if (tv.hidden) return;
    if (!silent) { token++; teardown(); api.current = null; markCards(); }
    tv.hidden = true; document.body.classList.remove('locked');
    if (document.fullscreenElement) document.exitFullscreen().catch(() => {});
    nav.pop('tv');
  }
  function stop() { token++; teardown(); api.current = null; bar.hidden = true; document.body.classList.remove('has-bar'); closeTv(true); markCards(); }

  $('#barPlay').addEventListener('click', toggle);
  $('#barNext').addEventListener('click', () => step(1));
  $('#barFav').addEventListener('click', () => api.current && toggleFav(api.current));
  $('#tvFav').addEventListener('click', () => api.current && toggleFav(api.current));
  $('#tvClose').addEventListener('click', () => closeTv());
  $('#tvNext').addEventListener('click', () => step(1));
  $('#tvPrev').addEventListener('click', () => step(-1));
  $('#tvNextBtn').addEventListener('click', () => step(1));
  if ('mediaSession' in navigator) {
    const set = (a, f) => { try { navigator.mediaSession.setActionHandler(a, f); } catch { /* unsupported action */ } };
    set('play', toggle); set('pause', toggle); set('nexttrack', () => step(1)); set('previoustrack', () => step(-1));
  }
  api.closeTv = closeTv; api.step = step; api.toggle = toggle;
  return api;
})();

function syncFavButtons() {
  const it = player.current; const on = !!it && isFav(it);
  for (const b of [$('#barFav'), $('#tvFav')]) { b.innerHTML = on ? ICON.starOn : ICON.star; b.classList.toggle('is-fav', on); b.setAttribute('aria-label', on ? 'הסרה מהמועדפים' : 'הוספה למועדפים'); }
}

/* ================= back-button aware layers ================= */
const nav = (() => {
  const stack = []; let skip = 0;
  addEventListener('popstate', () => {
    if (skip) { skip--; return; }
    const top = stack.pop();
    if (top === 'tv') player.closeTv(); else if (top === 'overlay') overlay.close(true);
  });
  return {
    push(name) { stack.push(name); history.pushState({ layer: name }, ''); },
    pop(name) { const i = stack.lastIndexOf(name); if (i >= 0) { stack.splice(i, 1); skip++; history.back(); } },
  };
})();

/* ================= overlay: lists, search, countries ================= */
const overlay = (() => {
  const root = $('#overlay'), body = $('#overlayBody'), input = $('#overlayInput');
  let onInput = null, obs = null;
  input.addEventListener('input', () => onInput && onInput(input.value.trim()));
  $('#overlayBack').addEventListener('click', () => close());
  function open({ title, placeholder, handler, focus }) {
    $('#overlayTitle').textContent = title; input.value = ''; input.placeholder = placeholder; onInput = handler;
    body.textContent = ''; body.scrollTop = 0;
    if (root.hidden) { root.hidden = false; document.body.classList.add('locked'); nav.push('overlay'); }
    if (focus) input.focus();
    return body;
  }
  function close(fromPop) {
    if (root.hidden) return;
    root.hidden = true; if (obs) obs.disconnect(); onInput = null;
    if ($('#tv').hidden) document.body.classList.remove('locked');
    if (!fromPop) nav.pop('overlay');
  }
  // renders a long list in chunks as the user scrolls
  function grid(container, items, kind, onEnd) {
    const g = el('div', 'grid ' + kind); const sentinel = el('div', 'sentinel'); container.append(g, sentinel);
    let shown = 0, busy = false;
    const more = async () => {
      if (busy) return; busy = true;
      if (shown >= items.length && onEnd) { const extra = await onEnd().catch(() => []); if (!extra.length) onEnd = null; }
      g.append(...items.slice(shown, shown + 90).map(it => cardNode(it, items))); shown = Math.min(items.length, shown + 90);
      busy = false;
      if (shown >= items.length && !onEnd) o.disconnect();
    };
    const o = new IntersectionObserver(es => { if (es.some(e => e.isIntersecting)) more(); }, { root: body, rootMargin: '600px' });
    o.observe(sentinel); obs = o; more();
    return g;
  }
  return { open, close, grid, get body() { return body; } };
})();

function openList(def, items) {
  const all = items.slice(); let off = items.rawCount || items.length, done = !def.paged;
  const kind = def.kind === 'tv' ? 'tv' : 'radio';
  const render = q => {
    const b = overlay.body; b.textContent = '';
    const list = q ? all.filter(i => i.name.toLowerCase().includes(q.toLowerCase())) : all;
    if (!list.length) { b.append(el('p', 'empty', `אין ברשימה הזו תוצאה ל"${q}".`)); return; }
    overlay.grid(b, list, kind, q || done ? null : async () => {
      const next = await def.load(off); off += next.rawCount || next.length;
      if (!next.rawCount) done = true;
      const have = new Set(all.map(i => i.id)); const fresh = next.filter(i => !have.has(i.id));
      all.push(...fresh); if (list !== all) list.push(...fresh);
      return next.rawCount ? [1] : [];
    });
  };
  overlay.open({ title: def.title, placeholder: 'סינון לפי שם', handler: debounce(render, 150) });
  render('');
}

function openCountries() {
  const all = Object.values(BY_A2).sort((a, b) => a.he.localeCompare(b.he, 'he'));
  const render = q => {
    const b = overlay.body; b.textContent = '';
    const list = q ? all.filter(c => c.he.includes(q) || c.a2 === q.toUpperCase()) : all;
    if (!list.length) { b.append(el('p', 'empty', `לא מצאנו מדינה בשם "${q}".`)); return; }
    const wrap = el('div', 'countries');
    for (const c of list) wrap.append(countryBtn(c.a2));
    b.append(wrap);
  };
  overlay.open({ title: 'בחירת מדינה', placeholder: 'שם המדינה', handler: render });
  render('');
}
function countryBtn(a2) {
  const btn = el('button', 'country'); btn.type = 'button';
  btn.append(el('span', 'flag', flag(a2)), el('span', 'c-name', cName(a2)));
  const n = state.radioCounts && state.radioCounts[a2]; if (n) btn.append(el('small', '', n.toLocaleString('he')));
  btn.addEventListener('click', () => { overlay.close(); setCountry(a2); scrollTo({ top: 0, behavior: reducedMotion ? 'auto' : 'smooth' }); });
  return btn;
}

function openSearch() {
  let run = 0;
  const hint = () => { overlay.body.replaceChildren(el('p', 'empty', 'חפשו תחנת רדיו, ערוץ טלוויזיה או מדינה. למשל: גלגלצ, BBC, יפן.')); };
  const search = debounce(async q => {
    const my = ++run; const b = overlay.body;
    if (q.length < 2) return hint();
    b.textContent = '';
    const cs = Object.values(BY_A2).filter(c => c.he.includes(q)).slice(0, 6);
    if (cs.length) { const w = el('div', 'countries'); cs.forEach(c => w.append(countryBtn(c.a2))); b.append(el('h3', 'group-title', 'מדינות'), w); }
    const rBox = el('div'), tBox = el('div'); b.append(rBox, tBox);
    rBox.append(el('h3', 'group-title', 'רדיו'), ...wrapGrid(skeletons('radio', 6), 'radio'));
    tBox.append(el('h3', 'group-title', 'טלוויזיה'), ...wrapGrid(skeletons('tv', 4), 'tv'));
    const fill = (box, title, kind, items, failed) => {
      if (my !== run) return; box.textContent = '';
      if (failed) { box.append(el('h3', 'group-title', title), el('p', 'empty', 'החיפוש לא הצליח. בדקו את החיבור ונסו שוב.')); return; }
      if (!items.length) { box.dataset.empty = '1'; if (rBox.dataset.empty && tBox.dataset.empty && !cs.length) b.replaceChildren(el('p', 'empty', `לא מצאנו שידור בשם "${q}". נסו שם אחר או איות באנגלית.`)); return; }
      box.append(el('h3', 'group-title', title)); const g = el('div', 'grid ' + kind); g.append(...items.slice(0, 60).map(it => cardNode(it, items))); box.append(g);
    };
    radioSearch({ name: q }, 60).then(r => fill(rBox, 'רדיו', 'radio', r), () => fill(rBox, 'רדיו', 'radio', [], true));
    tvList('index.m3u').then(all => { const ql = q.toLowerCase(); fill(tBox, 'טלוויזיה', 'tv', all.filter(c => c.name.toLowerCase().includes(ql))); }, () => fill(tBox, 'טלוויזיה', 'tv', [], true));
  }, 350);
  overlay.open({ title: 'חיפוש', placeholder: 'תחנה, ערוץ או מדינה', handler: search, focus: true });
  hint();
}
const wrapGrid = (nodes, kind) => { const g = el('div', 'grid ' + kind); g.append(...nodes); return [g]; };

/* ================= surprise ================= */
async function surprise() {
  const btn = $('#btnSurprise'); btn.disabled = true;
  try {
    const wantTv = state.filter === 'tv' || (state.filter === 'all' && Math.random() < 0.3);
    let list;
    if (wantTv) {
      const all = await tvList('index.m3u');
      list = shuffle(all.filter(c => !c.geo && c.cc && BY_A2[c.cc]).slice()).slice(0, 12);
    } else {
      list = await radioSearch({ order: 'random', reverse: 'false' }, 12);
      list = list.filter(s => BY_A2[s.cc]);
    }
    if (!list.length) throw new Error('empty');
    const pick = list[0];
    setCountry(pick.cc);
    toast(`${flag(pick.cc)} ${cName(pick.cc)}: ${pick.name}`);
    player.play(pick, list);
  } catch { toast('לא הצלחנו להגריל שידור. בדקו את החיבור ונסו שוב.'); }
  finally { btn.disabled = false; }
}

/* ================= toast ================= */
let toastT;
function toast(msg) { const t = $('#toast'); t.textContent = msg; t.hidden = false; clearTimeout(toastT); toastT = setTimeout(() => { t.hidden = true; }, 3200); }

/* ================= wiring ================= */
$('#btnSurprise').addEventListener('click', surprise);
$('#btnCountries').addEventListener('click', openCountries);
$('#btnSearch').addEventListener('click', openSearch);
document.querySelectorAll('.chip').forEach(ch => ch.addEventListener('click', () => {
  state.filter = ch.dataset.filter;
  document.querySelectorAll('.chip').forEach(c => { const on = c === ch; c.classList.toggle('is-on', on); c.setAttribute('aria-selected', on); });
  renderRows();
}));
addEventListener('scroll', () => $('#top').classList.toggle('is-solid', scrollY > 40), { passive: true });
addEventListener('keydown', e => {
  if (e.key === 'Escape') { if (!$('#tv').hidden) player.closeTv(); else if (!$('#overlay').hidden) overlay.close(); }
  if (e.key === '/' && $('#overlay').hidden && $('#tv').hidden) { e.preventDefault(); openSearch(); }
});

if (!BY_A2[state.cc]) state.cc = 'IL';
updateHero(); renderRows(); syncFavButtons();

if ('serviceWorker' in navigator && location.protocol === 'https:') navigator.serviceWorker.register('sw.js').catch(() => {});
})();
