(() => {
'use strict';

/* ================= helpers ================= */
const $ = (s, r = document) => r.querySelector(s);
const $$ = (s, r = document) => [...r.querySelectorAll(s)];
const el = (tag, cls, text) => { const n = document.createElement(tag); if (cls) n.className = cls; if (text != null) n.textContent = text; return n; };
const store = {
  get(k, d) { try { const v = localStorage.getItem(k); return v == null ? d : JSON.parse(v); } catch { return d; } },
  set(k, v) { try { localStorage.setItem(k, JSON.stringify(v)); } catch { /* private mode */ } },
};
const hash = s => { let h = 0; for (let i = 0; i < s.length; i++) h = (h * 31 + s.charCodeAt(i)) >>> 0; return h; };
const shuffle = a => { for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(Math.random() * (i + 1)); [a[i], a[j]] = [a[j], a[i]]; } return a; };
const debounce = (fn, ms) => { let t; return (...a) => { clearTimeout(t); t = setTimeout(() => fn(...a), ms); }; };
const reducedMotion = matchMedia('(prefers-reduced-motion: reduce)').matches;
const num = n => Number(n).toLocaleString('he');

async function fetchT(url, ms = 12000) {
  const ctl = new AbortController();
  const t = setTimeout(() => ctl.abort(), ms);
  try { const r = await fetch(url, { signal: ctl.signal }); if (!r.ok) throw new Error('HTTP ' + r.status); return r; }
  finally { clearTimeout(t); }
}

const line = d => `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${d}</svg>`;
const solid = d => `<svg viewBox="0 0 24 24" fill="currentColor">${d}</svg>`;
const STAR = 'm12 3 2.7 5.6 6.1.8-4.5 4.3 1.1 6.1L12 16.9 6.6 19.8l1.1-6.1L3.2 9.4l6.1-.8z';
const ICON = {
  play: solid('<path d="M8 5v14l11-7z"/>'), playSolid: solid('<path d="M8 5v14l11-7z"/>'),
  pause: solid('<path d="M6 5h4v14H6zM14 5h4v14h-4z"/>'),
  next: solid('<path d="M6 6v12l9-6zM17 6h2v12h-2z"/>'), prev: solid('<path d="M18 6v12l-9-6zM5 6h2v12H5z"/>'),
  star: line(`<path d="${STAR}"/>`), starOn: solid(`<path d="${STAR}"/>`),
  search: line('<circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/>'),
  compass: line('<circle cx="12" cy="12" r="9"/><path d="m15.5 8.5-2 5-5 2 2-5z"/>'),
  gear: line('<circle cx="12" cy="12" r="3"/><path d="M12 2v3M12 19v3M2 12h3M19 12h3M4.9 4.9 7 7M17 17l2.1 2.1M19.1 4.9 17 7M7 17l-2.1 2.1"/>'),
  back: line('<path d="m9 6 6 6-6 6"/>'), down: line('<path d="m6 9 6 6 6-6"/>'), x: line('<path d="M6 6l12 12M18 6 6 18"/>'),
  more: solid('<circle cx="12" cy="5" r="1.8"/><circle cx="12" cy="12" r="1.8"/><circle cx="12" cy="19" r="1.8"/>'),
  share: line('<circle cx="18" cy="5" r="2.5"/><circle cx="6" cy="12" r="2.5"/><circle cx="18" cy="19" r="2.5"/><path d="m8.2 10.8 7.6-4.6M8.2 13.2l7.6 4.6"/>'),
  moon: line('<path d="M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z"/>'),
  list: line('<path d="M4 6h16M4 12h16M4 18h16"/>'),
  pip: line('<rect x="3" y="5" width="18" height="14" rx="2"/><rect x="12" y="11" width="7" height="6" rx="1" fill="currentColor"/>'),
  full: line('<path d="M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5"/>'),
  mini: line('<path d="M9 4v5H4M15 4v5h5M9 20v-5H4M15 20v-5h5"/>'),
  dice: line('<rect x="4" y="4" width="16" height="16" rx="3"/><circle cx="9" cy="9" r="1" fill="currentColor"/><circle cx="15" cy="15" r="1" fill="currentColor"/><circle cx="15" cy="9" r="1" fill="currentColor"/><circle cx="9" cy="15" r="1" fill="currentColor"/>'),
  plus: line('<path d="M12 5v14M5 12h14"/>'), minus: line('<path d="M5 12h14"/>'),
  locate: line('<circle cx="12" cy="12" r="4"/><path d="M12 2v4M12 18v4M2 12h4M18 12h4"/>'),
  link: line('<path d="M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1M14 10a4 4 0 0 0-5.7 0l-3 3A4 4 0 0 0 11 18.700l1-1"/>'),
  hide: line('<path d="M3 3l18 18M10.6 6.200A9.700 9.700 0 0 1 12 6c5 0 8.500 4 9.500 6a13 13 0 0 1-2.600 3.400M6.300 7.700A13 13 0 0 0 2.500 12c1 2 4.500 6 9.500 6 1.300 0 2.500-.3 3.600-.7"/>'),
  trash: line('<path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13"/>'),
  volume: line('<path d="M4 10v4h4l5 4V6L8 10z"/><path d="M16.500 9a4 4 0 0 1 0 6"/>'),
  globe: line('<circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18"/>'),
  similar: line('<circle cx="8" cy="12" r="5"/><circle cx="16" cy="12" r="5"/>'),
};
$$('[data-icon]').forEach(n => { n.innerHTML = ICON[n.dataset.icon] || ''; });

/* ================= static data ================= */
const BY_A2 = {};
for (const [n, [a2, he, cont]] of Object.entries(window.COUNTRIES)) BY_A2[a2] = { num: n, a2, he, cont };
const cName = a2 => (BY_A2[a2] && BY_A2[a2].he) || '';
const flag = a2 => /^[A-Z]{2}$/.test(a2 || '') ? String.fromCodePoint(...[...a2].map(c => 0x1F1E6 + c.charCodeAt(0) - 65)) : '🌐';
const CONTINENTS = [['EU', 'אירופה'], ['AS', 'אסיה'], ['NA', 'צפון ומרכז אמריקה'], ['SA', 'דרום אמריקה'], ['AF', 'אפריקה'], ['OC', 'אוקיאניה']];
const QUICK = ['IL', 'US', 'GB', 'FR', 'DE', 'IT', 'ES', 'GR', 'JP', 'BR', 'IN', 'CA', 'AU', 'TR', 'MX', 'AR', 'NL', 'KR'];

const TAGS = { news: 'חדשות', talk: 'דיבורים', pop: 'פופ', rock: 'רוק', jazz: "ג'אז", classical: 'קלאסית', electronic: 'אלקטרונית', dance: 'דאנס', house: 'האוס', techno: 'טכנו', trance: 'טראנס', 'hip hop': 'היפ הופ', hiphop: 'היפ הופ', rap: 'ראפ', rnb: 'אר אנד בי', soul: 'סול', funk: 'פאנק', reggae: 'רגאיי', blues: 'בלוז', country: 'קאנטרי', folk: 'פולק', metal: 'מטאל', indie: 'אינדי', alternative: 'אלטרנטיב', '60s': 'שנות ה־60', '70s': 'שנות ה־70', '80s': 'שנות ה־80', '90s': 'שנות ה־90', oldies: 'להיטי זהב', chillout: "צ'יל", ambient: 'אמביינט', lounge: "לאונג'", latin: 'לטינית', 'world music': 'מוזיקת עולם', soundtrack: 'פסקולים', children: 'ילדים', kids: 'ילדים', jewish: 'יהודית', sports: 'ספורט', sport: 'ספורט', comedy: 'קומדיה', instrumental: 'אינסטרומנטלי', disco: 'דיסקו', hits: 'להיטים', 'top 40': 'להיטים', music: 'מוזיקה', culture: 'תרבות', 'classic rock': 'רוק קלאסי', 'smooth jazz': "ג'אז רך", punk: 'פאנק רוק', gospel: 'גוספל', religious: 'דת', christian: 'נוצרית', salsa: 'סלסה', opera: 'אופרה', piano: 'פסנתר', relax: 'רגוע', israeli: 'ישראלית', 'public radio': 'רדיו ציבורי', variety: 'מגוון', 'adult contemporary': 'פופ למבוגרים', 'classic hits': 'להיטים קלאסיים', information: 'אקטואליה', 'news talk': 'חדשות ודיבורים', edm: 'אלקטרונית', christmas: 'חג המולד', tropical: 'טרופית', schlager: 'שלאגר', romantic: 'רומנטית', love: 'שירי אהבה', dubstep: 'דאבסטפ', 'drum and bass': "דראם אנד בייס", acoustic: 'אקוסטי', anime: 'אנימה', 'k-pop': 'קיי־פופ', bollywood: 'בוליווד', arabic: 'ערבית', greek: 'יוונית', turkish: 'טורקית', mizrahi: 'מזרחית', torah: 'תורה' };
const BROWSE_TAGS = ['news', 'talk', 'pop', 'rock', 'hits', 'jazz', 'classical', 'electronic', 'dance', 'house', 'techno', 'trance', 'hip hop', 'rnb', 'soul', 'funk', 'reggae', 'blues', 'country', 'folk', 'metal', 'indie', 'alternative', '60s', '70s', '80s', '90s', 'oldies', 'chillout', 'ambient', 'lounge', 'latin', 'world music', 'soundtrack', 'children', 'jewish', 'sports', 'comedy', 'instrumental', 'disco', 'opera', 'gospel', 'bollywood', 'k-pop', 'anime', 'acoustic'];
const TV_CAT = { news: 'חדשות', general: 'כללי', entertainment: 'בידור', music: 'מוזיקה', sports: 'ספורט', kids: 'ילדים', movies: 'סרטים', series: 'סדרות', documentary: 'דוקו', culture: 'תרבות', education: 'חינוך', science: 'מדע', travel: 'טיולים', cooking: 'בישול', lifestyle: 'לייף סטייל', comedy: 'קומדיה', animation: 'אנימציה', family: 'משפחה', classic: 'קלאסיקות', outdoor: 'טבע ושטח', relax: 'רוגע', religious: 'דת ומסורת', business: 'עסקים', weather: 'מזג אוויר', auto: 'רכב', shop: 'קניות', legislative: 'פרלמנט', public: 'ערוצים ציבוריים', interactive: 'אינטראקטיבי', woman: 'נשים' };
const LANGS = [['heb', 'hebrew', 'עברית'], ['eng', 'english', 'אנגלית'], ['ara', 'arabic', 'ערבית'], ['rus', 'russian', 'רוסית'], ['fra', 'french', 'צרפתית'], ['spa', 'spanish', 'ספרדית'], ['deu', 'german', 'גרמנית'], ['ita', 'italian', 'איטלקית'], ['por', 'portuguese', 'פורטוגזית'], ['yid', 'yiddish', 'יידיש'], ['amh', 'amharic', 'אמהרית'], ['fas', 'persian', 'פרסית'], ['tur', 'turkish', 'טורקית'], ['ell', 'greek', 'יוונית'], ['hin', 'hindi', 'הינדי'], ['zho', 'chinese', 'סינית'], ['jpn', 'japanese', 'יפנית'], ['kor', 'korean', 'קוריאנית'], ['nld', 'dutch', 'הולנדית'], ['pol', 'polish', 'פולנית'], ['ukr', 'ukrainian', 'אוקראינית'], ['ron', 'romanian', 'רומנית'], ['hun', 'hungarian', 'הונגרית'], ['swe', 'swedish', 'שוודית']];
const FAME = /\b(kan ?11|kan ?educational|keshet|channel 1[1234]|reshet|i24 ?news|knesset|bbc|cnn|al ?jazeera|dw|france ?24|euronews|sky news|nasa|bloomberg|abc news|cbs news|nbc news|cnbc|red bull|rai ?(1|2|3|news)|tve|arte|nhk|trt|cgtn|wion|ndtv|africanews|tv5 ?monde|zdf|das erste|la 1|tf1|rtl|globo|pbs|cbc|cna|euronews|reuters|c-span|tagesschau|welt|n-tv|rtve|antena 3|ert|alpha|tvp|rtp|svt|nrk|yle|abc|fox)\b/i;

/* ================= settings & state ================= */
const DEF = { accent: 'amber', bg: 'night', cards: 'normal', spin: true, terminator: true, dots: true, resume: false, autoskipRadio: true, autoskipTv: false, hideGeo: false, logos: true, start: 'last', startCc: 'IL', volume: 1 };
const S = { ...DEF, ...store.get('lg.settings', {}) };
const state = {
  cc: S.start === 'fixed' ? S.startCc : store.get('lg.cc', 'IL'),
  filter: 'all',
  favs: store.get('lg.favs', []),
  recent: store.get('lg.recent', []),
  custom: store.get('lg.custom', []),
  hidden: new Set(store.get('lg.hidden', [])),
  visited: store.get('lg.visited', []),
  radioCounts: null, sleepUntil: 0,
};
if (!BY_A2[state.cc]) state.cc = 'IL';
const dead = new Set();
let logoMap = null;
const ACCENTS = { amber: '#FFB547', red: '#FF6B6B', teal: '#3DDBD9', violet: '#B9A2FF', green: '#86E08A' };

function applySettings() {
  const r = document.documentElement;
  r.dataset.accent = S.accent; r.dataset.bg = S.bg; r.dataset.cards = S.cards;
  $('meta[name=theme-color]').content = S.bg === 'black' ? '#000000' : '#070A12';
}
function setSetting(k, v) {
  S[k] = v; store.set('lg.settings', S); applySettings();
  if (k === 'hideGeo') renderRows();
  if (k === 'logos' && v) loadLogos();
  if (k === 'dots') { if (v) loadDots(); else globe.setDots([]); }
  if (k === 'spin') globe.spin();
  globe.draw();
}
applySettings();
const visible = items => items.filter(i => !state.hidden.has(i.id) && !(S.hideGeo && i.geo));

/* ================= Radio Browser ================= */
let radioHosts = ['de1.api.radio-browser.info'];
fetchT('https://all.api.radio-browser.info/json/servers', 6000).then(r => r.json()).then(list => {
  const names = [...new Set(list.map(s => s.name).filter(Boolean))];
  if (names.length) radioHosts = shuffle(names);
}).catch(() => {});

async function radioApi(path, ms) {
  let err;
  for (const host of radioHosts) {
    try { return await (await fetchT(`https://${host}/json/${path}`, ms)).json(); }
    catch (e) { err = e; }
  }
  throw err || new Error('radio api');
}
function toRadio(s) {
  const tags = (s.tags || '').split(',').map(t => t.trim().toLowerCase()).filter(Boolean);
  const geo = s.geo_lat != null && s.geo_long != null ? [+s.geo_long, +s.geo_lat] : null;
  return {
    id: 'r:' + s.stationuuid, kind: 'radio', uuid: s.stationuuid,
    name: (s.name || '').trim() || 'תחנה ללא שם', url: s.url_resolved || s.url || '',
    logo: /^https:/.test(s.favicon || '') ? s.favicon : '',
    cc: (s.countrycode || '').toUpperCase(), tags: tags.slice(0, 8), hls: s.hls == 1,
    bitrate: +s.bitrate || 0, codec: s.codec || '', home: /^https?:/.test(s.homepage || '') ? s.homepage : '', pos: geo,
  };
}
function cleanRadio(raw) {
  const seen = new Set(); const out = [];
  for (const s of raw) {
    const it = toRadio(s); const key = it.name.toLowerCase() + '|' + it.cc;
    if (!/^https:/.test(it.url) || seen.has(key)) continue;
    seen.add(key); out.push(it);
  }
  out.raw = raw.length;
  return out;
}
const RADIO_SORT = { '': ['clickcount', 'true'], votes: ['votes', 'true'], trend: ['clicktrend', 'true'], bitrate: ['bitrate', 'true'], name: ['name', 'false'], random: ['random', 'false'] };
async function radioSearch(params, limit = 60, offset = 0, sort = '') {
  const [order, reverse] = RADIO_SORT[sort] || RADIO_SORT[''];
  const q = new URLSearchParams({ hidebroken: 'true', is_https: 'true', order, reverse, limit, offset, ...params });
  const out = cleanRadio(await radioApi('stations/search?' + q));
  out.more = out.raw >= limit;
  return out;
}
const radioLoader = (params, sorts = true) => ({ paged: true, sorts: sorts ? 'radio' : null, load: (off = 0, sort = '') => radioSearch(params, 100, off, sort) });
const radioSub = it => { for (const t of it.tags || []) if (TAGS[t]) return TAGS[t]; return cName(it.cc); };

/* ================= iptv-org ================= */
const TV_BASE = 'https://iptv-org.github.io/iptv/';
const tvCache = new Map();
const qNum = q => parseInt(q, 10) || 0;
function parseM3U(text) {
  const out = []; const seen = new Set();
  let info = null, blocked = false;
  for (const raw of text.split(/\r?\n/)) {
    const ln = raw.trim();
    if (!ln) continue;
    if (ln.startsWith('#EXTINF')) {
      const attrs = {}; let m; const re = /([\w-]+)="([^"]*)"/g; let last = 0;
      while ((m = re.exec(ln))) { attrs[m[1]] = m[2]; last = re.lastIndex; }
      const comma = ln.indexOf(',', last);
      info = { attrs, name: comma >= 0 ? ln.slice(comma + 1).trim() : '' }; blocked = false;
    } else if (ln.startsWith('#EXTVLCOPT') || ln.startsWith('#KODIPROP')) {
      blocked = true; // needs custom headers a browser cannot send
    } else if (ln[0] !== '#' && info) {
      const url = ln; const cur = info; info = null;
      if (blocked || !/^https:/.test(url) || /\.mpd(\?|$)/i.test(url) || seen.has(url)) continue;
      const groups = (cur.attrs['group-title'] || '').toLowerCase().split(';').map(g => g.trim()).filter(Boolean);
      if (groups.includes('xxx')) continue;
      seen.add(url);
      const tid = cur.attrs['tvg-id'] || '';
      const cm = tid.match(/\.([a-z]{2})(?:@|$)/i);
      let cc = cm ? cm[1].toUpperCase() : ''; if (cc === 'UK') cc = 'GB';
      const quality = (cur.name.match(/\((\d{3,4}p)\)/) || [])[1] || '';
      const geo = /\[Geo-blocked\]/i.test(cur.name);
      const name = cur.name.replace(/\s*\(\d{3,4}p\)/g, '').replace(/\s*\[[^\]]*\]/g, '').trim() || 'ערוץ ללא שם';
      const group = groups.find(g => TV_CAT[g]) || '';
      out.push({ id: 't:' + url, kind: 'tv', ch: tid.split('@')[0], name, url, logo: /^https:/.test(cur.attrs['tvg-logo'] || '') ? cur.attrs['tvg-logo'] : '', cc, group, quality, geo, hls: /\.m3u8(\?|$)/i.test(url), fame: FAME.test(name) ? 1 : 0 });
    }
  }
  return tvSort(out, '');
}
function tvSort(list, sort) {
  const a = list.slice();
  if (sort === 'name') a.sort((x, y) => x.name.localeCompare(y.name));
  else if (sort === 'quality') a.sort((x, y) => qNum(y.quality) - qNum(x.quality));
  else a.sort((x, y) => (x.geo - y.geo) || (y.fame - x.fame) || (Math.min(qNum(y.quality), 1080) - Math.min(qNum(x.quality), 1080)));
  return a;
}
function tvList(path) {
  if (!tvCache.has(path)) {
    const p = fetchT(TV_BASE + path, 30000).then(r => r.text()).then(parseM3U);
    p.catch(() => tvCache.delete(path));
    tvCache.set(path, p);
  }
  return tvCache.get(path);
}
const tvSoft = async path => { try { return await tvList(path); } catch (e) { if (/HTTP 404/.test(e.message)) return []; throw e; } };
const tvCountry = cc => tvSoft(`countries/${cc === 'GB' ? 'uk' : cc.toLowerCase()}.m3u`);
const tvLoader = path => ({ sorts: 'tv', load: async (off, sort) => tvSort(await tvSoft(path), sort) });
const tvSub = it => [TV_CAT[it.group], it.geo ? 'מוגבל לפי אזור' : ''].filter(Boolean).join(', ') || cName(it.cc);

/* channel logos: one background download, kept for a week */
async function loadLogos() {
  if (logoMap || !S.logos || (navigator.connection && navigator.connection.saveData)) return;
  try {
    let map = null; const cache = 'caches' in window ? await caches.open('live-globe-data') : null;
    const hit = cache && await cache.match('logos-v1');
    if (hit && Date.now() - +(hit.headers.get('x-saved') || 0) < 7 * 864e5) map = await hit.json();
    if (!map) {
      const list = await (await fetchT('https://iptv-org.github.io/api/logos.json', 60000)).json();
      map = {};
      const score = l => (l.in_use === false ? -5 : 0) + (l.feed ? -1 : 0) + (/svg|png|webp/i.test(l.format || '') ? 1 : 0) - Math.abs((l.width || 300) - 400) / 1000;
      const best = {};
      for (const l of list) { if (!l.channel || !/^https:/.test(l.url || '')) continue; const s = score(l); if (!(l.channel in best) || s > best[l.channel]) { best[l.channel] = s; map[l.channel] = l.url; } }
      if (cache) cache.put('logos-v1', new Response(JSON.stringify(map), { headers: { 'content-type': 'application/json', 'x-saved': String(Date.now()) } })).catch(() => {});
    }
    logoMap = map;
    $$('.card.tv[data-ch]').forEach(c => { const u = logoMap[c.dataset.ch]; const art = $('.art', c); if (u && art && !$('img', art)) addLogo(art, u); });
  } catch { /* cards keep their lettered tiles */ }
}

/* ================= favourites, history, hidden, custom ================= */
const slim = it => ({ id: it.id, kind: it.kind, uuid: it.uuid, ch: it.ch, name: it.name, url: it.url, logo: it.logo, cc: it.cc, tags: it.tags, group: it.group, hls: it.hls, bitrate: it.bitrate, codec: it.codec, home: it.home, custom: it.custom });
const isFav = it => state.favs.some(f => f.id === it.id);
function toggleFav(it) {
  if (isFav(it)) state.favs = state.favs.filter(f => f.id !== it.id); else state.favs.unshift(slim(it));
  store.set('lg.favs', state.favs);
  toast(isFav(it) ? 'נוסף למועדפים' : 'הוסר מהמועדפים');
  syncFavButtons(); refreshLocalRows();
}
function addRecent(it) {
  state.recent = [slim(it), ...state.recent.filter(r => r.id !== it.id)].slice(0, 60);
  store.set('lg.recent', state.recent);
}
function hideItem(it) {
  state.hidden.add(it.id); store.set('lg.hidden', [...state.hidden]);
  $$(`.card[data-id="${CSS.escape(it.id)}"]`).forEach(c => c.remove());
  toast('הוסתר. אפשר לבטל בהגדרות');
}

/* ================= cards ================= */
function addLogo(art, url) {
  const img = new Image();
  img.loading = 'lazy'; img.decoding = 'async'; img.alt = ''; img.referrerPolicy = 'no-referrer';
  img.onerror = () => img.remove();
  img.src = url; art.append(img);
}
function artNode(it) {
  const art = el('span', 'art');
  art.style.setProperty('--h', hash(it.name) % 360);
  const letters = it.name.replace(/[^\p{L}\p{N} ]/gu, ' ').trim().split(/\s+/).slice(0, 2).map(w => w[0] || '').join('').toUpperCase() || '•';
  art.append(el('span', 'fallback', letters));
  const logo = it.logo || (it.kind === 'tv' && logoMap && logoMap[it.ch]) || '';
  if (logo) addLogo(art, logo);
  return art;
}
function cardNode(it, list) {
  const c = el('div', 'card ' + it.kind); c.dataset.id = it.id; if (it.ch) c.dataset.ch = it.ch;
  const main = el('button', 'card-main'); main.type = 'button'; main.title = it.name;
  const art = artNode(it);
  if (it.quality) art.append(el('span', 'badge', it.quality));
  else if (it.kind === 'radio' && it.bitrate >= 256) art.append(el('span', 'badge', 'HQ'));
  art.append(el('span', 'badge badge-live', 'חי'));
  main.append(art, el('span', 'card-name', it.name), el('span', 'card-sub', (it.kind === 'radio' ? radioSub(it) : tvSub(it)) || '\u00a0'));
  main.addEventListener('click', () => player.play(it, list));
  const more = el('button', 'card-more'); more.type = 'button'; more.innerHTML = ICON.more; more.setAttribute('aria-label', `עוד פעולות: ${it.name}`);
  more.addEventListener('click', e => { e.stopPropagation(); itemSheet(it, list); });
  c.addEventListener('contextmenu', e => { e.preventDefault(); itemSheet(it, list); });
  c.append(main, more);
  if (dead.has(it.id)) c.classList.add('is-dead');
  if (player.current && player.current.id === it.id) c.classList.add('is-on');
  return c;
}
const skeletons = (kind, n = 8) => Array.from({ length: n }, () => { const c = el('div', 'card skeleton ' + kind); c.append(el('span', 'art'), el('span', 'card-name', '\u00a0')); return c; });
function markCards() {
  $$('.card.is-on').forEach(c => c.classList.remove('is-on'));
  if (player.current) $$(`.card[data-id="${CSS.escape(player.current.id)}"]`).forEach(c => c.classList.add('is-on'));
}
const markDead = id => $$(`.card[data-id="${CSS.escape(id)}"]`).forEach(c => c.classList.add('is-dead'));

/* ================= rows ================= */
function rowDefs() {
  const cc = state.cc, from = 'מ' + cName(cc);
  const R = (id, title, params, extra) => ({ id, kind: 'radio', title, ...radioLoader(params), ...extra });
  const T = (id, title, path, extra) => ({ id, kind: 'tv', title, ...tvLoader(path), ...extra });
  const tagRow = t => R('tag-' + t, TAGS[t] === 'חדשות' ? 'רדיו חדשות ואקטואליה' : 'רדיו: ' + TAGS[t], { tag: t });
  const catRow = c => T('tv-' + c, 'טלוויזיה: ' + TV_CAT[c], `categories/${c}.m3u`);
  return [
    { id: 'recent', kind: 'mixed', local: true, title: 'ממשיכים מאיפה שהפסקתם', load: async () => state.recent },
    { id: 'favs', kind: 'mixed', local: true, title: 'המועדפים שלי', load: async () => state.favs },
    { id: 'custom', kind: 'mixed', local: true, title: 'התחנות שהוספתי', load: async () => state.custom },
    T('ctv', 'טלוויזיה ' + from, '', { keep: true, load: async (off, sort) => tvSort(await tvCountry(cc), sort), emptyMsg: `לא מצאנו ערוצי טלוויזיה פתוחים ${from}.` }),
    R('cradio', 'רדיו ' + from, { countrycode: cc }, { keep: true, emptyMsg: `לא מצאנו תחנות רדיו פתוחות ${from}.` }),
    { id: 'live', kind: 'radio', title: 'מאזינים להן ממש עכשיו', load: async () => cleanRadio(await radioApi('stations/lastclick/80?hidebroken=true')) },
    R('wradio', 'התחנות הכי מושמעות בעולם', {}),
    T('tv-news', 'ערוצי חדשות מכל העולם', 'categories/news.m3u'),
    R('hebrew', 'רדיו בעברית', { language: 'hebrew' }),
    T('tv-heb', 'טלוויזיה בעברית', 'languages/heb.m3u'),
    R('trend', 'במגמת עלייה', {}, { sorts: null, load: (off = 0) => radioSearch({}, 100, off, 'trend') }),
    catRow('music'), tagRow('news'), catRow('sports'), tagRow('pop'), catRow('kids'), tagRow('rock'),
    R('loved', 'הכי אהובות על המאזינים', {}, { sorts: null, load: (off = 0) => radioSearch({}, 100, off, 'votes') }),
    catRow('documentary'), tagRow('jazz'), catRow('movies'), tagRow('classical'), catRow('entertainment'), tagRow('electronic'),
    R('hq', 'רדיו באיכות גבוהה', { bitrateMin: 256 }),
    catRow('travel'), tagRow('hip hop'), catRow('cooking'), tagRow('80s'), catRow('science'), tagRow('oldies'),
    R('jewish', 'מוזיקה ותוכן יהודי', { tag: 'jewish' }),
    catRow('religious'), tagRow('chillout'), catRow('culture'), tagRow('latin'), catRow('comedy'), tagRow('world music'),
    catRow('animation'), tagRow('talk'), catRow('series'), tagRow('sports'), catRow('lifestyle'), tagRow('reggae'), catRow('outdoor'), tagRow('metal'),
  ];
}

let rowObserver;
const rowState = new Map();
function renderRows() {
  const root = $('#rows');
  root.textContent = ''; rowState.clear();
  if (rowObserver) rowObserver.disconnect();
  rowObserver = new IntersectionObserver(entries => {
    for (const e of entries) if (e.isIntersecting) { rowObserver.unobserve(e.target); loadRow(e.target.dataset.row); }
  }, { rootMargin: '500px 0px' });
  for (const def of rowDefs()) {
    if (state.filter !== 'all' && def.kind !== 'mixed' && def.kind !== state.filter) continue;
    const { node } = buildRow(def);
    if (def.local) { node.hidden = true; root.append(node); loadRow(def.id); }
    else { root.append(node); rowObserver.observe(node); }
  }
}
function buildRow(def, registry = rowState) {
  const node = el('section', 'row'); node.dataset.row = def.id;
  const head = el('div', 'row-head'); const sc = el('div', 'scroller'); const tools = el('div', 'row-tools');
  const dice = el('button', 'row-arrow row-dice'); dice.type = 'button'; dice.innerHTML = ICON.dice; dice.setAttribute('aria-label', `שידור אקראי מתוך ${def.title}`); dice.hidden = true;
  dice.addEventListener('click', () => { const items = (registry.get(def.id) || {}).items || []; const pool = items.filter(i => !dead.has(i.id)); if (pool.length) player.play(pool[Math.floor(Math.random() * pool.length)], items); });
  tools.append(dice);
  for (const [dir, label, d] of [[1, 'הקודמים', 'm9 6 6 6-6 6'], [-1, 'הבאים', 'm15 6-6 6 6 6']]) {
    const a = el('button', 'row-arrow row-scroll'); a.type = 'button'; a.setAttribute('aria-label', label); a.innerHTML = line(`<path d="${d}"/>`);
    a.addEventListener('click', () => sc.scrollBy({ left: dir * sc.clientWidth * 0.85, behavior: reducedMotion ? 'auto' : 'smooth' }));
    tools.append(a);
  }
  const more = el('button', 'row-more', 'לכל הרשימה'); more.type = 'button'; more.hidden = true;
  more.addEventListener('click', () => openList(def, (registry.get(def.id) || {}).items));
  tools.append(more);
  head.append(el('h2', '', def.title), tools);
  sc.append(...skeletons(def.kind === 'tv' ? 'tv' : 'radio'));
  node.append(head, sc);
  const rs = { def, node, items: null }; registry.set(def.id, rs);
  return rs;
}
async function loadRow(id, registry = rowState) {
  const rs = registry.get(id); if (!rs) return;
  const { def, node } = rs; const sc = $('.scroller', node);
  node.querySelector('.row-note')?.remove();
  try {
    const got = await def.load(0, '');
    if (registry.get(id) !== rs) return;
    let items = visible(got); items.more = got.more; items.raw = got.raw;
    if (state.filter !== 'all' && def.kind === 'mixed' && registry === rowState) items = items.filter(i => i.kind === state.filter);
    rs.items = items; sc.textContent = '';
    if (!items.length) {
      if (def.keep) { sc.hidden = true; node.append(el('p', 'row-note', def.emptyMsg)); } else node.hidden = true;
    } else {
      node.hidden = false; sc.hidden = false;
      sc.append(...items.slice(0, 24).map(it => cardNode(it, items)));
      $('.row-more', node).hidden = !(items.length > 6 || def.paged);
      $('.row-dice', node).hidden = items.length < 3;
    }
    if (id === 'ctv' || id === 'cradio') updateHeroSub();
  } catch {
    if (registry.get(id) !== rs) return;
    sc.textContent = ''; sc.hidden = true;
    const note = el('p', 'row-note', 'הרשימה לא נטענה. בדקו את החיבור לאינטרנט.');
    const again = el('button', '', 'לנסות שוב'); again.type = 'button';
    again.addEventListener('click', () => { sc.hidden = false; sc.append(...skeletons(def.kind === 'tv' ? 'tv' : 'radio')); loadRow(id, registry); });
    note.append(again); node.append(note);
  }
}
const refreshLocalRows = () => { loadRow('recent'); loadRow('favs'); loadRow('custom'); };

/* ================= hero & quick countries ================= */
function updateHero() {
  const name = cName(state.cc);
  const h = $('#heroTitle'); h.textContent = name; h.classList.toggle('is-long', name.length > 9);
  document.title = `גלובוס חי – ${name}`;
  updateHeroSub(); renderQuick();
}
function updateHeroSub() {
  const parts = [];
  const tv = rowState.get('ctv')?.items; if (tv && tv.length) parts.push(`${num(tv.length)} ערוצי טלוויזיה`);
  const rc = state.radioCounts && state.radioCounts[state.cc]; if (rc) parts.push(`${num(rc)} תחנות רדיו`);
  $('#heroSub').textContent = parts.length ? parts.join(' ו־') + ' בשידור חי' : 'סובבו את הגלובוס ולחצו על מדינה';
}
function renderQuick() {
  const list = [...new Set([...state.visited, ...QUICK])].filter(a => BY_A2[a]).slice(0, 18);
  $('#quick').replaceChildren(...list.map(a2 => {
    const b = el('button', 'qchip' + (a2 === state.cc ? ' is-on' : '')); b.type = 'button';
    b.append(el('span', 'flag', flag(a2)), el('span', '', cName(a2)));
    b.addEventListener('click', () => setCountry(a2));
    return b;
  }));
}
function setCountry(cc, { fly = true } = {}) {
  if (!BY_A2[cc]) return;
  const changed = cc !== state.cc;
  state.cc = cc; store.set('lg.cc', cc);
  state.visited = [cc, ...state.visited.filter(c => c !== cc)].slice(0, 8); store.set('lg.visited', state.visited);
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
  const nightCircle = d3.geoCircle().radius(90);
  let features = [], byA2 = {}, dots = [], w = 0, h = 0, zoom = 1, hover = null, userTouched = false, flying = false, raf = 0;
  const numToA2 = {}; for (const [n, [a2]] of Object.entries(window.COUNTRIES)) numToA2[n] = a2;

  function sunPos(d = new Date()) { // sub-solar point, good to a fraction of a degree
    const start = Date.UTC(d.getUTCFullYear(), 0, 0); const day = Math.floor((d - start) / 864e5);
    const g = 2 * Math.PI / 365 * (day - 1 + (d.getUTCHours() - 12) / 24);
    const decl = 0.006918 - 0.399912 * Math.cos(g) + 0.070257 * Math.sin(g) - 0.006758 * Math.cos(2 * g) + 0.000907 * Math.sin(2 * g) - 0.002697 * Math.cos(3 * g) + 0.00148 * Math.sin(3 * g);
    const eqt = 229.18 * (0.000075 + 0.001868 * Math.cos(g) - 0.032077 * Math.sin(g) - 0.014615 * Math.cos(2 * g) - 0.040849 * Math.sin(2 * g));
    const mins = d.getUTCHours() * 60 + d.getUTCMinutes() + d.getUTCSeconds() / 60;
    return [((180 - (mins + eqt) / 4 + 540) % 360) - 180, decl * 180 / Math.PI];
  }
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
    const accent = ACCENTS[S.accent] || ACCENTS.amber;
    ctx.clearRect(0, 0, w, h);
    const R = projection.scale(), cx = w / 2, cy = h / 2, rot = projection.rotate(), centre = [-rot[0], -rot[1]];
    ctx.save(); ctx.beginPath(); ctx.rect(0, 0, w, h); ctx.clip();
    const glow = ctx.createRadialGradient(cx, cy, R * 0.96, cx, cy, R * 1.12);
    glow.addColorStop(0, 'rgba(96,130,255,.35)'); glow.addColorStop(1, 'rgba(96,130,255,0)');
    ctx.fillStyle = glow; ctx.beginPath(); ctx.arc(cx, cy, R * 1.12, 0, 7); ctx.fill();
    const sea = ctx.createRadialGradient(cx - R * .35, cy - R * .4, R * .05, cx, cy, R);
    sea.addColorStop(0, '#1b2b5e'); sea.addColorStop(1, '#0b1124');
    ctx.fillStyle = sea; ctx.beginPath(); path({ type: 'Sphere' }); ctx.fill();
    ctx.strokeStyle = 'rgba(140,160,220,.08)'; ctx.lineWidth = 1; ctx.beginPath(); path(graticule); ctx.stroke();
    ctx.fillStyle = '#26365f'; ctx.strokeStyle = '#3d4f85'; ctx.lineWidth = .7;
    ctx.beginPath(); for (const f of features) if (f !== byA2[state.cc] && f !== hover) path(f); ctx.fill(); ctx.stroke();
    if (hover && hover !== byA2[state.cc]) { ctx.fillStyle = '#465c98'; ctx.beginPath(); path(hover); ctx.fill(); }
    if (S.terminator) {
      const sun = sunPos();
      ctx.fillStyle = 'rgba(4,6,14,.5)'; ctx.beginPath(); path(nightCircle.center([sun[0] + 180, -sun[1]])()); ctx.fill();
    }
    const sel = byA2[state.cc];
    if (sel) { ctx.save(); ctx.shadowColor = accent; ctx.shadowBlur = 22; ctx.fillStyle = accent; ctx.beginPath(); path(sel); ctx.fill(); ctx.restore(); }
    if (dots.length) { // every dot is a station you can tap
      ctx.fillStyle = accent; ctx.globalAlpha = .85;
      const r = Math.max(1.3, Math.min(3, 1.1 * Math.sqrt(zoom) + .4));
      ctx.beginPath();
      for (const d of dots) {
        if (d3.geoDistance(d.pos, centre) > 1.5) { d.xy = null; continue; }
        const p = projection(d.pos); d.xy = p; ctx.moveTo(p[0] + r, p[1]); ctx.arc(p[0], p[1], r, 0, 7);
      }
      ctx.fill(); ctx.globalAlpha = 1;
    }
    const cur = player.current;
    if (cur && cur.pos && d3.geoDistance(cur.pos, centre) < 1.5) pin(projection(cur.pos));
    else if (sel) { const c = d3.geoCentroid(sel); if (d3.geoDistance(c, centre) < 1.5) pin(projection(c)); }
    ctx.strokeStyle = 'rgba(150,175,255,.35)'; ctx.lineWidth = 1.2; ctx.beginPath(); path({ type: 'Sphere' }); ctx.stroke();
    ctx.restore();
  }
  function pin(p) { ctx.fillStyle = '#FF4D4D'; ctx.strokeStyle = '#070A12'; ctx.lineWidth = 2; ctx.beginPath(); ctx.arc(p[0], p[1], 5, 0, 7); ctx.fill(); ctx.stroke(); }
  function featureAt(x, y) {
    const p = projection.invert([x, y]); if (!p || isNaN(p[0])) return null;
    const dx = x - w / 2, dy = y - h / 2; if (dx * dx + dy * dy > projection.scale() ** 2) return null;
    return features.find(f => f.a2 && d3.geoContains(f, p)) || null;
  }
  function dotAt(x, y, reach) {
    let best = null, bd = reach * reach;
    for (const d of dots) { if (!d.xy) continue; const q = (d.xy[0] - x) ** 2 + (d.xy[1] - y) ** 2; if (q < bd) { bd = q; best = d; } }
    return best;
  }
  function rotateTo(to, ms = 1100) {
    const from = projection.rotate();
    to[0] = from[0] + ((((to[0] - from[0]) % 360) + 540) % 360 - 180);
    if (reducedMotion) { projection.rotate(to); draw(); return; }
    const ip = d3.interpolate(from, to); const t0 = performance.now(); flying = true; cancelAnimationFrame(raf);
    const step = now => {
      const t = Math.min(1, (now - t0) / ms);
      projection.rotate(ip(d3.easeCubicInOut(t))); draw();
      if (t < 1) raf = requestAnimationFrame(step); else { flying = false; idle(); }
    };
    raf = requestAnimationFrame(step);
  }
  function flyTo(cc) { const f = byA2[cc]; if (!f) return; const c = d3.geoCentroid(f); rotateTo([-c[0], -c[1] * 0.75, 0]); }
  function idle() {
    cancelAnimationFrame(raf);
    if (userTouched || reducedMotion || flying || !S.spin) return;
    let last = performance.now();
    const step = now => {
      if (userTouched || flying || !S.spin) return;
      if (!document.hidden && canvas.getBoundingClientRect().bottom > 0) { const r = projection.rotate(); projection.rotate([r[0] + (now - last) * 0.004, r[1], 0]); draw(); }
      last = now; raf = requestAnimationFrame(step);
    };
    raf = requestAnimationFrame(step);
  }
  function zoomBy(k) { userTouched = true; zoom = Math.max(1, Math.min(6, zoom * k)); resize(); }

  const pts = new Map(); let start = null, pinch0 = 0, zoom0 = 1;
  canvas.addEventListener('pointerdown', e => {
    canvas.setPointerCapture(e.pointerId); pts.set(e.pointerId, [e.offsetX, e.offsetY]);
    userTouched = true; if (!flying) cancelAnimationFrame(raf);
    if (pts.size === 1) start = { t: performance.now(), moved: 0 };
    if (pts.size === 2) { const [a, b] = [...pts.values()]; pinch0 = Math.hypot(a[0] - b[0], a[1] - b[1]); zoom0 = zoom; start = null; }
  });
  canvas.addEventListener('pointermove', e => {
    if (!pts.has(e.pointerId)) {
      if (e.pointerType === 'mouse') {
        const d = dotAt(e.offsetX, e.offsetY, 8); const f = d ? null : featureAt(e.offsetX, e.offsetY);
        canvas.title = d ? d.name : f ? cName(f.a2) : ''; canvas.style.cursor = d || f ? 'pointer' : '';
        if (f !== hover) { hover = f; draw(); }
      }
      return;
    }
    const prev = pts.get(e.pointerId); pts.set(e.pointerId, [e.offsetX, e.offsetY]);
    if (pts.size === 1) {
      const dx = e.offsetX - prev[0], dy = e.offsetY - prev[1];
      if (start) start.moved += Math.abs(dx) + Math.abs(dy);
      if (flying) { flying = false; cancelAnimationFrame(raf); }
      const k = 180 / (Math.PI * projection.scale()); const r = projection.rotate();
      projection.rotate([r[0] + dx * k, Math.max(-80, Math.min(80, r[1] - dy * k)), 0]); draw();
    } else if (pts.size === 2 && pinch0) {
      const [a, b] = [...pts.values()];
      zoom = Math.max(1, Math.min(6, zoom0 * Math.hypot(a[0] - b[0], a[1] - b[1]) / pinch0)); resize();
    }
  });
  const up = e => {
    if (!pts.has(e.pointerId)) return; pts.delete(e.pointerId);
    if (start && e.type === 'pointerup' && start.moved < 8 && performance.now() - start.t < 500) {
      const d = dotAt(e.offsetX, e.offsetY, e.pointerType === 'mouse' ? 8 : 16);
      if (d) { if (d.cc && d.cc !== state.cc) setCountry(d.cc, { fly: false }); player.play(d, dots.filter(x => x.cc === d.cc)); toast(`${flag(d.cc)} ${d.name}`); }
      else { const f = featureAt(e.offsetX, e.offsetY); if (f) setCountry(f.a2); }
    }
    start = null; pinch0 = 0;
  };
  canvas.addEventListener('pointerup', up); canvas.addEventListener('pointercancel', up);
  canvas.addEventListener('wheel', e => { if (!e.ctrlKey) return; e.preventDefault(); zoomBy(e.deltaY < 0 ? 1.12 : 0.89); }, { passive: false });
  new ResizeObserver(resize).observe(canvas);
  setInterval(() => { if (S.terminator && !document.hidden) draw(); }, 60000);

  fetch('vendor/countries-110m.json').then(r => r.json()).then(topo => {
    features = topojson.feature(topo, topo.objects.countries).features;
    for (const f of features) { f.a2 = numToA2[f.id] || null; if (f.a2) byA2[f.a2] = f; }
    const f = byA2[state.cc];
    if (f) { const c = d3.geoCentroid(f); projection.rotate([-c[0], -c[1] * 0.75, 0]); }
    draw(); idle();
  }).catch(() => {});

  return {
    draw, flyTo, idle, zoomBy,
    spin() { userTouched = false; idle(); },
    setDots(list) { dots = list; draw(); },
    countryAt(lon, lat) { const f = features.find(x => x.a2 && d3.geoContains(x, [lon, lat])); return f ? f.a2 : null; },
  };
})();

async function loadDots() {
  if (!S.dots) return;
  try {
    const q = new URLSearchParams({ has_geo_info: 'true', hidebroken: 'true', is_https: 'true', order: 'clickcount', reverse: 'true', limit: 600 });
    const list = cleanRadio(await radioApi('stations/search?' + q, 40000));
    globe.setDots(visible(list).filter(s => s.pos && isFinite(s.pos[0]) && isFinite(s.pos[1]) && (s.pos[0] || s.pos[1])));
  } catch { /* globe simply stays without station lights */ }
}

/* ================= back-button aware layers ================= */
const nav = (() => {
  const stack = []; let skip = 0; const waiters = [];
  addEventListener('popstate', () => {
    if (skip) { skip--; const w = waiters.shift(); if (w) w(); return; }
    const top = stack.pop(); if (top) top.close();
  });
  const settle = () => new Promise(res => { waiters.push(res); setTimeout(res, 500); });
  return {
    push(close) { const l = { close }; stack.push(l); history.pushState({ lg: stack.length }, ''); return l; },
    drop(l) { const i = stack.indexOf(l); if (i < 0) return Promise.resolve(); stack.splice(i, 1); skip++; history.back(); return settle(); },
    dropMany(layers) { const n = layers.filter(l => stack.includes(l)).length; if (!n) return Promise.resolve(); for (const l of layers) { const i = stack.indexOf(l); if (i >= 0) stack.splice(i, 1); } skip++; history.go(-n); return settle(); },
  };
})();
function syncLock() {
  const tv = $('#tv');
  document.body.classList.toggle('locked', !$('#overlay').hidden || !$('#now').hidden || !$('#sheet').hidden || (!tv.hidden && !tv.classList.contains('is-mini')));
}

/* ================= player ================= */
const player = (() => {
  const audio = new Audio(); audio.preload = 'none';
  const video = $('#video');
  const bar = $('#bar'), tv = $('#tv');
  let hls = null, token = 0, queue = [], qi = -1, status = 'idle', watchdog = 0, autoSkips = 0, tvLayer = null;
  const api = { current: null, play, get status() { return status; }, get queue() { return queue; } };
  audio.volume = video.volume = S.volume;

  let hlsLib;
  const loadHls = () => hlsLib || (hlsLib = new Promise((res, rej) => { const s = document.createElement('script'); s.src = 'vendor/hls.min.js'; s.onload = res; s.onerror = rej; document.head.append(s); }));
  const mediaOf = it => it.kind === 'tv' ? video : audio;

  function setStatus(s, msg) {
    status = s;
    const it = api.current; if (!it) return;
    if (it.kind === 'radio') {
      const text = msg || { loading: 'מתחבר…', playing: 'בשידור חי', paused: 'מושהה', error: 'התחנה לא זמינה כרגע' }[s] || '';
      bar.classList.toggle('is-playing', s === 'playing');
      $('#barStatus').textContent = sleepLabel() ? `${text} · ${sleepLabel()}` : text;
      $('#nowLive').textContent = text; $('#nowLive').classList.toggle('is-playing', s === 'playing');
      for (const b of [$('#barPlay'), $('#nowPlay')]) {
        b.innerHTML = s === 'loading' ? '<span class="spinner"></span>' : s === 'playing' ? ICON.pause : ICON.play;
        b.setAttribute('aria-label', s === 'playing' ? 'השהה' : 'נגן');
      }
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
  function showUi(it) {
    if (it.kind === 'tv') {
      bar.hidden = true; document.body.classList.remove('has-bar');
      if (!$('#now').hidden) nowView.close();
      if (tv.hidden) { tv.hidden = false; tv.classList.remove('is-mini'); tvLayer = nav.push(() => { tvLayer = null; closeTv(true); }); }
      $('#tvName').textContent = it.name; $('#tvSub').textContent = [flag(it.cc), cName(it.cc), TV_CAT[it.group]].filter(Boolean).join(' ');
      $('#tvList').hidden = true;
    } else {
      hideTv();
      bar.hidden = false; document.body.classList.add('has-bar');
      $('#barName').textContent = it.name; $('#barArt').replaceChildren(artNode(it));
      nowView.fill();
    }
    syncLock(); syncFavButtons(); markCards(); globe.draw();
  }
  // show a station in the bar without starting it (used for "resume on open")
  function prime(it, list) { api.current = it; queue = list && list.length ? list : [it]; qi = queue.findIndex(q => q.id === it.id); showUi(it); setStatus('paused', 'לחצו על נגן כדי להמשיך'); }

  async function play(it, list, { auto = false } = {}) {
    const my = ++token; if (!auto) autoSkips = 0;
    teardown();
    api.current = it; queue = list && list.length ? list : [it]; qi = queue.findIndex(q => q.id === it.id);
    const media = mediaOf(it);
    showUi(it); setStatus('loading');
    if ('mediaSession' in navigator && window.MediaMetadata) {
      navigator.mediaSession.metadata = new MediaMetadata({ title: it.name, artist: cName(it.cc) || 'גלובוס חי', album: 'גלובוס חי', artwork: it.logo ? [{ src: it.logo }] : [{ src: 'icon-512.png', sizes: '512x512', type: 'image/png' }] });
    }
    watchdog = setTimeout(() => { if (my === token && status === 'loading') fail(my); }, 20000);
    try {
      if (it.hls || /\.m3u8(\?|$)/i.test(it.url)) {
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
    const auto = it.kind === 'radio' ? S.autoskipRadio : S.autoskipTv;
    if (auto && queue.length > 1 && autoSkips < 4) { autoSkips++; toast(`"${it.name}" לא עולה, עוברים הלאה`); step(1, true); return; }
    setStatus('error');
  }
  function step(dir, auto = false) {
    if (queue.length < 2) return;
    let i = qi;
    for (let n = 0; n < queue.length; n++) { i = (i + dir + queue.length) % queue.length; if (!dead.has(queue[i].id)) break; }
    play(queue[i], queue, { auto });
  }
  function onPlaying(media) {
    if (!api.current || media !== mediaOf(api.current)) return;
    clearTimeout(watchdog); const first = status === 'loading'; setStatus('playing');
    if (first) {
      autoSkips = 0; addRecent(api.current); loadRow('recent');
      if (api.current.uuid) radioApi('url/' + api.current.uuid).catch(() => {}); // counts the listen for the open directory
    }
  }
  for (const m of [audio, video]) {
    m.addEventListener('playing', () => onPlaying(m));
    m.addEventListener('waiting', () => { if (status === 'playing' && api.current && api.current.kind === 'radio') $('#barStatus').textContent = 'טוען…'; });
    m.addEventListener('pause', () => { if (status === 'playing' && api.current && m === mediaOf(api.current)) setStatus('paused'); });
    m.addEventListener('error', () => { if (m.getAttribute('src')) fail(token); });
  }
  function toggle() {
    const it = api.current; if (!it) return;
    const media = mediaOf(it);
    if (status === 'playing' || status === 'loading') { media.pause(); clearTimeout(watchdog); setStatus('paused'); }
    else if (status === 'error' || !media.currentSrc) play(it, queue);
    else { setStatus('loading'); media.play().catch(() => fail(token)); }
  }
  function pause() { if (api.current && (status === 'playing' || status === 'loading')) toggle(); }
  function hideTv() {
    if (tv.hidden) return;
    tv.hidden = true; tv.classList.remove('is-mini'); $('#tvList').hidden = true;
    if (document.fullscreenElement) document.exitFullscreen().catch(() => {});
    if (document.pictureInPictureElement) document.exitPictureInPicture().catch(() => {});
    if (tvLayer) { nav.drop(tvLayer); tvLayer = null; }
    syncLock();
  }
  function closeTv(fromPop) {
    if (tv.hidden) return;
    if (fromPop) tvLayer = null;
    if (api.current && api.current.kind === 'tv') { token++; teardown(); api.current = null; markCards(); }
    hideTv();
  }
  function setMini(on) {
    if (tv.hidden) return;
    tv.classList.toggle('is-mini', on); $('#tvList').hidden = true;
    if (on && tvLayer) { nav.drop(tvLayer); tvLayer = null; }
    if (!on && !tvLayer) tvLayer = nav.push(() => { tvLayer = null; closeTv(true); });
    syncLock();
  }
  function tvListToggle() {
    const box = $('#tvList'); if (!box.hidden) { box.hidden = true; return; }
    box.replaceChildren(...queue.slice(0, 400).map(q => {
      const b = el('button', 'tv-list-item' + (api.current && q.id === api.current.id ? ' is-on' : '') + (dead.has(q.id) ? ' is-dead' : ''), q.name); b.type = 'button';
      b.addEventListener('click', () => play(q, queue)); return b;
    }));
    box.hidden = false; $('.is-on', box)?.scrollIntoView({ block: 'center' });
  }
  function setVolume(v) { v = Math.max(0, Math.min(1, v)); audio.volume = video.volume = v; audio.muted = video.muted = false; S.volume = v; store.set('lg.settings', S); $('#volume').value = v; }
  function mute() { audio.muted = video.muted = !audio.muted; toast(audio.muted ? 'מושתק' : 'הקול חזר'); }

  $('#barPlay').addEventListener('click', toggle); $('#nowPlay').addEventListener('click', toggle);
  $('#barNext').addEventListener('click', () => step(1)); $('#nowNext').addEventListener('click', () => step(1)); $('#nowPrev').addEventListener('click', () => step(-1));
  for (const id of ['#barFav', '#tvFav', '#nowFav']) $(id).addEventListener('click', () => api.current && toggleFav(api.current));
  $('#tvClose').addEventListener('click', () => closeTv()); $('#tvMiniClose').addEventListener('click', () => closeTv());
  $('#tvNext').addEventListener('click', () => step(1)); $('#tvPrev').addEventListener('click', () => step(-1)); $('#tvNextBtn').addEventListener('click', () => step(1));
  $('#tvListBtn').addEventListener('click', tvListToggle);
  $('#tvMini').addEventListener('click', () => setMini(true)); $('#tvMiniOpen').addEventListener('click', () => setMini(false));
  $('#tvFull').addEventListener('click', () => {
    if (document.fullscreenElement) document.exitFullscreen();
    else if (tv.requestFullscreen) tv.requestFullscreen().catch(() => {});
    else if (video.webkitEnterFullscreen) video.webkitEnterFullscreen();
  });
  if (document.pictureInPictureEnabled) $('#tvPip').addEventListener('click', () => { (document.pictureInPictureElement ? document.exitPictureInPicture() : video.requestPictureInPicture()).catch(() => toast('תמונה בתוך תמונה לא זמינה לשידור הזה')); });
  else $('#tvPip').hidden = true;
  $('#volume').value = S.volume; $('#volume').addEventListener('input', e => setVolume(+e.target.value));
  if ('mediaSession' in navigator) {
    const set = (a, f) => { try { navigator.mediaSession.setActionHandler(a, f); } catch { /* unsupported action */ } };
    set('play', toggle); set('pause', toggle); set('nexttrack', () => step(1)); set('previoustrack', () => step(-1));
  }
  Object.assign(api, { closeTv, step, toggle, pause, prime, setMini, setVolume, mute, tvFull: () => $('#tvFull').click() });
  return api;
})();

function syncFavButtons() {
  const it = player.current; const on = !!it && isFav(it);
  for (const b of [$('#barFav'), $('#tvFav')]) { b.innerHTML = on ? ICON.starOn : ICON.star; b.classList.toggle('is-fav', on); b.setAttribute('aria-label', on ? 'הסרה מהמועדפים' : 'הוספה למועדפים'); }
  const n = $('#nowFav'); n.innerHTML = (on ? ICON.starOn : ICON.star) + `<span>${on ? 'במועדפים' : 'למועדפים'}</span>`; n.classList.toggle('is-fav', on);
}

/* ================= sleep timer ================= */
function sleepLabel() { if (!state.sleepUntil) return ''; const m = Math.max(1, Math.ceil((state.sleepUntil - Date.now()) / 60000)); return `כיבוי בעוד ${m} ד׳`; }
function syncSleep() { $('#nowSleep').innerHTML = ICON.moon + `<span>${sleepLabel() || 'טיימר שינה'}</span>`; $('#nowSleep').classList.toggle('is-fav', !!state.sleepUntil); }
function setSleep(mins) {
  state.sleepUntil = mins ? Date.now() + mins * 60000 : 0;
  toast(mins ? `הניגון ייעצר בעוד ${mins} דקות` : 'טיימר השינה בוטל'); syncSleep();
}
setInterval(() => {
  if (!state.sleepUntil) return;
  if (Date.now() >= state.sleepUntil) { state.sleepUntil = 0; player.pause(); toast('טיימר השינה עצר את הניגון'); }
  syncSleep();
}, 15000);
function sleepSheet() {
  const acts = [15, 30, 45, 60, 90, 120].map(m => ({ icon: 'moon', label: `בעוד ${m} דקות`, run: () => setSleep(m) }));
  if (state.sleepUntil) acts.unshift({ icon: 'x', label: 'ביטול הטיימר', run: () => setSleep(0) });
  sheet.open('עצירת הניגון', acts);
}

/* ================= action sheet ================= */
const sheet = (() => {
  const root = $('#sheet'); let layer = null;
  function close(fromPop) { if (root.hidden) return Promise.resolve(); root.hidden = true; syncLock(); const l = layer; layer = null; return fromPop || !l ? Promise.resolve() : nav.drop(l); }
  function open(title, actions) {
    $('#sheetTitle').textContent = title;
    $('#sheetBody').replaceChildren(...actions.filter(Boolean).map(a => {
      const b = el(a.href ? 'a' : 'button', 'sheet-item'); if (a.href) { b.href = a.href; b.target = '_blank'; b.rel = 'noopener'; } else b.type = 'button';
      b.innerHTML = ICON[a.icon] || ''; b.append(el('span', '', a.label));
      b.addEventListener('click', async () => { await close(); if (a.run) a.run(); });
      return b;
    }));
    if (root.hidden) { root.hidden = false; layer = nav.push(() => { layer = null; close(true); }); }
    syncLock();
  }
  $('#sheetBackdrop').addEventListener('click', () => close());
  return { open, close };
})();

function shareItem(it) {
  const u = new URL(location.origin + location.pathname);
  if (it.kind === 'radio' && it.uuid) u.searchParams.set('s', it.uuid);
  else if (it.kind === 'tv' && it.ch && it.cc) { u.searchParams.set('t', it.ch); u.searchParams.set('c', it.cc); }
  else if (it.cc) u.searchParams.set('c', it.cc);
  const data = { title: it.name, text: `${it.name} בשידור חי בגלובוס חי`, url: u.href };
  if (navigator.share) navigator.share(data).catch(() => {});
  else if (navigator.clipboard) navigator.clipboard.writeText(u.href).then(() => toast('הקישור הועתק'), () => toast(u.href));
  else toast(u.href);
}
function similarDef(it) {
  if (it.kind === 'radio') { const t = (it.tags || []).find(x => TAGS[x]) || (it.tags || [])[0]; return t ? { id: 'sim', kind: 'radio', title: `עוד ${TAGS[t] || t}`, ...radioLoader({ tag: t }) } : (BY_A2[it.cc] ? { id: 'sim', kind: 'radio', title: `עוד רדיו מ${cName(it.cc)}`, ...radioLoader({ countrycode: it.cc }) } : null); }
  return it.group && TV_CAT[it.group] ? { id: 'sim', kind: 'tv', title: 'טלוויזיה: ' + TV_CAT[it.group], ...tvLoader(`categories/${it.group}.m3u`) } : null;
}
function itemSheet(it, list) {
  const sim = similarDef(it);
  sheet.open(it.name, [
    { icon: 'play', label: 'ניגון', run: () => player.play(it, list) },
    { icon: isFav(it) ? 'starOn' : 'star', label: isFav(it) ? 'הסרה מהמועדפים' : 'הוספה למועדפים', run: () => toggleFav(it) },
    { icon: 'share', label: 'שיתוף קישור', run: () => shareItem(it) },
    sim && { icon: 'similar', label: sim.title, run: () => openList(sim) },
    it.cc && BY_A2[it.cc] && { icon: 'globe', label: `מעבר אל ${cName(it.cc)}`, run: async () => { await overlay.closeAll(); nowView.close(); setCountry(it.cc); scrollTo({ top: 0 }); } },
    it.home && { icon: 'link', label: 'אתר התחנה', href: it.home },
    it.custom ? { icon: 'trash', label: 'מחיקת התחנה שהוספתי', run: () => { state.custom = state.custom.filter(c => c.id !== it.id); store.set('lg.custom', state.custom); refreshLocalRows(); toast('התחנה נמחקה'); } }
      : { icon: 'hide', label: 'הסתרה מהרשימות', run: () => hideItem(it) },
  ]);
}

/* ================= expanded radio player ================= */
const nowView = (() => {
  const root = $('#now'); let layer = null; const reg = new Map();
  function fill() {
    const it = player.current; if (!it || it.kind !== 'radio') return;
    $('#nowArt').replaceChildren(artNode(it)); $('#nowName').textContent = it.name;
    $('#nowSub').textContent = [cName(it.cc) ? flag(it.cc) + ' ' + cName(it.cc) : (it.custom ? 'תחנה שהוספתי' : ''), it.codec && it.bitrate ? `${it.codec} ${it.bitrate}kbps` : it.codec || ''].filter(s => s.trim()).join('  ·  ');
    $('#nowTags').replaceChildren(...(it.tags || []).filter(t => TAGS[t] || !/\d+\s?k(bps)?$|^(aac|mp3|ogg|hls|fm|am)$|stations$|^.{1,2}$/.test(t)).sort((a, b) => !!TAGS[b] - !!TAGS[a]).slice(0, 6).map(t => { const b = el('button', 'tag', TAGS[t] || t); b.type = 'button'; b.addEventListener('click', () => openList({ id: 'tag', kind: 'radio', title: 'רדיו: ' + (TAGS[t] || t), ...radioLoader({ tag: t }) })); return b; }));
    syncSleep();
    if (!root.hidden) similar();
  }
  function similar() {
    const it = player.current; const box = $('#nowSimilar'); if (!it) return;
    if (box.dataset.for === it.id) return; box.dataset.for = it.id; box.textContent = ''; reg.clear();
    const def = similarDef(it); if (!def) return;
    def.id = 'now-sim'; def.title = 'תחנות דומות'; box.append(buildRow(def, reg).node); loadRow('now-sim', reg);
  }
  function open() { if (!player.current || player.current.kind !== 'radio' || !root.hidden) return; root.hidden = false; layer = nav.push(() => { layer = null; close(true); }); syncLock(); fill(); similar(); }
  function close(fromPop) { if (root.hidden) return Promise.resolve(); root.hidden = true; syncLock(); const l = layer; layer = null; return fromPop || !l ? Promise.resolve() : nav.drop(l); }
  $('#barOpen').addEventListener('click', open); $('#nowClose').addEventListener('click', () => close());
  $('#nowSleep').addEventListener('click', sleepSheet);
  $('#nowShare').addEventListener('click', () => player.current && shareItem(player.current));
  $('#nowMore').addEventListener('click', () => player.current && itemSheet(player.current, player.queue));
  return { open, close, fill, get isOpen() { return !root.hidden; } };
})();

/* ================= stacked overlay views ================= */
const overlay = (() => {
  const root = $('#overlay'), body = $('#overlayBody'), input = $('#overlayInput'), tools = $('#overlayTools');
  const stack = []; let obs = null;
  const top = () => stack[stack.length - 1];
  function show(v) {
    $('#overlayTitle').textContent = v.title;
    input.hidden = !v.placeholder; input.placeholder = v.placeholder || ''; input.value = v.q || '';
    paint(v); body.scrollTop = v.scroll || 0;
  }
  function paint(v) {
    if (obs) { obs.disconnect(); obs = null; }
    const t = v.tools ? v.tools() : []; tools.replaceChildren(...t); tools.hidden = !t.length;
    body.textContent = ''; v.render(body, v.q || '');
  }
  async function open(v) {
    if (nowView.isOpen) await nowView.close();
    if (top()) top().scroll = body.scrollTop;
    v.q = ''; v.layer = nav.push(() => back(true)); stack.push(v);
    root.hidden = false; syncLock(); show(v);
    if (v.focus) input.focus();
  }
  function back(fromPop) {
    const v = stack.pop(); if (!v) return Promise.resolve();
    const p = fromPop ? Promise.resolve() : nav.drop(v.layer);
    if (top()) show(top()); else { root.hidden = true; if (obs) obs.disconnect(); syncLock(); }
    return p;
  }
  function closeAll() {
    if (!stack.length) return Promise.resolve();
    const layers = stack.map(v => v.layer); stack.length = 0; root.hidden = true; if (obs) obs.disconnect(); syncLock();
    return nav.dropMany(layers);
  }
  input.addEventListener('input', debounce(() => { const v = top(); if (!v) return; v.q = input.value.trim(); paint(v); }, 220));
  $('#overlayBack').addEventListener('click', () => back());
  // renders a long list in chunks while the user scrolls
  function grid(container, items, kind, onEnd) {
    const g = el('div', 'grid ' + kind); const sentinel = el('div', 'sentinel'); container.append(g, sentinel);
    let shown = 0, busy = false;
    const more = async () => {
      if (busy) return; busy = true;
      if (shown >= items.length && onEnd) { const grew = await onEnd().catch(() => false); if (!grew) onEnd = null; }
      g.append(...items.slice(shown, shown + 90).map(it => cardNode(it, items))); shown = Math.min(items.length, shown + 90);
      busy = false;
      if (shown >= items.length && !onEnd) o.disconnect();
      else if (sentinel.getBoundingClientRect().top < innerHeight + 600) more();
    };
    const o = new IntersectionObserver(es => { if (es.some(e => e.isIntersecting)) more(); }, { root: body, rootMargin: '600px' });
    o.observe(sentinel); obs = o; more();
  }
  return { open, back, closeAll, grid, refresh(v) { if (top() === v) paint(v); }, get isOpen() { return !root.hidden; } };
})();

const seg = (options, value, onPick) => {
  const box = el('div', 'seg');
  for (const [val, label] of options) { const b = el('button', val === value ? 'is-on' : '', label); b.type = 'button'; b.addEventListener('click', () => onPick(val)); box.append(b); }
  return box;
};
const selectNode = (options, value, onPick, label) => {
  const s = el('select', 'select'); s.setAttribute('aria-label', label);
  for (const [val, text] of options) { const o = el('option', '', text); o.value = val; if (val === value) o.selected = true; s.append(o); }
  s.addEventListener('change', () => onPick(s.value)); return s;
};

/* one list view for every "see all" */
function openList(def, seed) {
  const variants = def.variants || [def];
  const st = { vi: 0, sort: '', group: '', items: null, off: 0, more: false, error: false };
  const cur = () => variants[st.vi];
  const view = {
    title: def.title, placeholder: 'סינון לפי שם',
    tools() {
      const v = cur(); const t = [];
      if (variants.length > 1) t.push(seg(variants.map((x, i) => [i, x.label]), st.vi, i => { st.vi = i; st.sort = ''; st.group = ''; fetchList(); }));
      if (v.sorts === 'radio') t.push(selectNode([['', 'הכי מושמעות'], ['votes', 'הכי אהובות'], ['trend', 'במגמת עלייה'], ['bitrate', 'איכות שמע'], ['name', 'לפי א-ב']], st.sort, s => { st.sort = s; fetchList(); }, 'מיון'));
      if (v.sorts === 'tv') {
        t.push(selectNode([['', 'מומלצים תחילה'], ['name', 'לפי א-ב'], ['quality', 'איכות תמונה']], st.sort, s => { st.sort = s; fetchList(); }, 'מיון'));
        const groups = [...new Set((st.items || []).map(i => i.group).filter(Boolean))];
        if (groups.length > 1) t.push(selectNode([['', 'כל הקטגוריות'], ...groups.map(g => [g, TV_CAT[g]]).sort((a, b) => a[1].localeCompare(b[1], 'he'))], st.group, g => { st.group = g; overlay.refresh(view); }, 'קטגוריה'));
      }
      if (st.items && st.items.length > 2) { const d = el('button', 'tool-btn'); d.type = 'button'; d.innerHTML = ICON.dice + '<span>אקראי</span>'; d.addEventListener('click', () => { const pool = shownItems(view.q).filter(i => !dead.has(i.id)); if (pool.length) player.play(pool[Math.floor(Math.random() * pool.length)], pool); }); t.push(d); }
      return t;
    },
    render(body, q) {
      if (st.error) { const p = el('p', 'empty', 'הרשימה לא נטענה. בדקו את החיבור לאינטרנט. '); const b = el('button', 'link-btn', 'לנסות שוב'); b.type = 'button'; b.addEventListener('click', fetchList); p.append(b); body.append(p); return; }
      if (!st.items) { const g = el('div', 'grid ' + kind()); g.append(...skeletons(kind(), 12)); body.append(g); return; }
      const list = shownItems(q);
      if (!list.length) { body.append(el('p', 'empty', q ? `אין ברשימה הזו תוצאה ל"${q}".` : (def.emptyMsg || 'הרשימה הזו ריקה כרגע.'))); return; }
      const v = cur();
      overlay.grid(body, list, kind(), q || st.group || !v.paged || !st.more ? null : async () => {
        const next = await v.load(st.off, st.sort); st.off += next.raw || next.length; st.more = !!next.more;
        const have = new Set(st.items.map(i => i.id)); const fresh = visible(next).filter(i => !have.has(i.id));
        st.items.push(...fresh); list.push(...fresh);
        return st.more || fresh.length > 0;
      });
    },
  };
  const kind = () => cur().kind === 'tv' ? 'tv' : 'radio';
  const shownItems = q => { let l = st.items || []; if (st.group) l = l.filter(i => i.group === st.group); if (q) { const ql = q.toLowerCase(); l = l.filter(i => i.name.toLowerCase().includes(ql)); } return l === st.items ? st.items.slice() : l; };
  async function fetchList() {
    st.items = null; st.error = false; overlay.refresh(view);
    try { const got = await cur().load(0, st.sort); st.items = visible(got); st.off = got.raw || got.length; st.more = !!got.more; }
    catch { st.error = true; }
    overlay.refresh(view);
  }
  if (seed && seed.length && variants.length === 1) { st.items = seed.slice(); st.off = seed.raw || seed.length; st.more = !!seed.more; }
  overlay.open(view);
  if (!st.items) fetchList();
}

function countryBtn(a2) {
  const btn = el('button', 'country'); btn.type = 'button';
  btn.append(el('span', 'flag', flag(a2)), el('span', 'c-name', cName(a2)));
  const n = state.radioCounts && state.radioCounts[a2]; if (n) btn.append(el('small', '', num(n)));
  btn.addEventListener('click', async () => { await overlay.closeAll(); setCountry(a2); scrollTo({ top: 0, behavior: reducedMotion ? 'auto' : 'smooth' }); });
  return btn;
}
function openCountries(cont = '') {
  const st = { cont };
  const all = Object.values(BY_A2).filter(c => c.cont !== 'AN').sort((a, b) => a.he.localeCompare(b.he, 'he'));
  const view = {
    title: 'בחירת מדינה', placeholder: 'שם המדינה',
    tools: () => [seg([['', 'הכול'], ...CONTINENTS], st.cont, c => { st.cont = c; overlay.refresh(view); })],
    render(body, q) {
      const list = all.filter(c => (!st.cont || c.cont === st.cont) && (!q || c.he.includes(q) || c.a2 === q.toUpperCase()));
      if (!list.length) { body.append(el('p', 'empty', `לא מצאנו מדינה בשם "${q}".`)); return; }
      const wrap = el('div', 'countries'); list.forEach(c => wrap.append(countryBtn(c.a2))); body.append(wrap);
    },
  };
  overlay.open(view);
}

function openSearch() {
  let run = 0;
  const view = {
    title: 'חיפוש', placeholder: 'תחנה, ערוץ או מדינה', focus: true,
    render(b, q) {
      const my = ++run;
      if (q.length < 2) { b.append(el('p', 'empty', 'חפשו תחנת רדיו, ערוץ טלוויזיה או מדינה. למשל: גלגלצ, BBC, יפן.')); return; }
      const cs = Object.values(BY_A2).filter(c => c.he.includes(q)).slice(0, 6);
      if (cs.length) { const w = el('div', 'countries'); cs.forEach(c => w.append(countryBtn(c.a2))); b.append(el('h3', 'group-title', 'מדינות'), w); }
      const mk = (title, kind, n) => { const box = el('div'); const g = el('div', 'grid ' + kind); g.append(...skeletons(kind, n)); box.append(el('h3', 'group-title', title), g); b.append(box); return box; };
      const rBox = mk('רדיו', 'radio', 6), tBox = mk('טלוויזיה', 'tv', 4); const empty = {};
      const fill = (box, title, kind, items, failed) => {
        if (my !== run) return; box.textContent = '';
        if (failed) { box.append(el('h3', 'group-title', title), el('p', 'empty', 'החיפוש לא הצליח. בדקו את החיבור ונסו שוב.')); return; }
        items = visible(items);
        if (!items.length) { empty[kind] = 1; if (empty.radio && empty.tv && !cs.length) b.replaceChildren(el('p', 'empty', `לא מצאנו שידור בשם "${q}". נסו שם אחר או איות באנגלית.`)); return; }
        const g = el('div', 'grid ' + kind); g.append(...items.slice(0, 60).map(it => cardNode(it, items))); box.append(el('h3', 'group-title', `${title} (${num(items.length)})`), g);
      };
      radioSearch({ name: q }, 80).then(r => fill(rBox, 'רדיו', 'radio', r), () => fill(rBox, 'רדיו', 'radio', [], true));
      tvList('index.m3u').then(all => { const ql = q.toLowerCase(); fill(tBox, 'טלוויזיה', 'tv', all.filter(c => c.name.toLowerCase().includes(ql))); }, () => fill(tBox, 'טלוויזיה', 'tv', [], true));
    },
  };
  overlay.open(view);
}

/* ================= browse hub ================= */
function tile(label, onClick, sub) {
  const b = el('button', 'tile'); b.type = 'button'; b.style.setProperty('--h', hash(label) % 360);
  b.append(el('span', 'tile-name', label)); if (sub) b.append(el('span', 'tile-sub', sub));
  b.addEventListener('click', onClick); return b;
}
function openBrowse() {
  overlay.open({
    title: 'גלו',
    render(body) {
      const section = (title, tiles) => { const g = el('div', 'tiles'); g.append(...tiles); body.append(el('h3', 'group-title', title), g); };
      section('מבט מהיר', [
        tile('מאזינים עכשיו', () => openList({ id: 'b', kind: 'radio', title: 'מאזינים להן ממש עכשיו', load: async () => cleanRadio(await radioApi('stations/lastclick/200?hidebroken=true')) })),
        tile('הכי מושמעות', () => openList({ id: 'b', kind: 'radio', title: 'התחנות הכי מושמעות בעולם', ...radioLoader({}) })),
        tile('איכות גבוהה', () => openList({ id: 'b', kind: 'radio', title: 'רדיו באיכות גבוהה', ...radioLoader({ bitrateMin: 256 }) })),
        tile('כל ערוצי הטלוויזיה', () => openList({ id: 'b', kind: 'tv', title: 'כל ערוצי הטלוויזיה', ...tvLoader('index.m3u') })),
        tile('היסטוריה', () => openList({ id: 'b', kind: 'mixed', title: 'היסטוריית האזנה וצפייה', load: async () => state.recent, emptyMsg: 'עוד לא ניגנתם כלום. בחרו תחנה והיא תופיע כאן.' })),
        tile('מועדפים', () => openList({ id: 'b', kind: 'mixed', title: 'המועדפים שלי', load: async () => state.favs, emptyMsg: 'אין עדיין מועדפים. לחצו על הכוכב ליד תחנה כדי לשמור אותה.' })),
      ]);
      section("ז'אנרים של רדיו", BROWSE_TAGS.map(t => tile(TAGS[t] || t, () => openList({ id: 'b', kind: 'radio', title: 'רדיו: ' + (TAGS[t] || t), ...radioLoader({ tag: t }) }))));
      section('קטגוריות טלוויזיה', Object.entries(TV_CAT).map(([c, name]) => tile(name, () => openList({ id: 'b', kind: 'tv', title: 'טלוויזיה: ' + name, ...tvLoader(`categories/${c}.m3u`) }))));
      section('לפי שפה', LANGS.map(([code, rb, he]) => tile(he, () => openList({ id: 'b', title: 'שידורים ב' + he, variants: [{ label: 'רדיו', kind: 'radio', ...radioLoader({ language: rb }) }, { label: 'טלוויזיה', kind: 'tv', ...tvLoader(`languages/${code}.m3u`) }] }))));
      section('לפי יבשת', CONTINENTS.map(([c, name]) => tile(name, () => openCountries(c), `${Object.values(BY_A2).filter(x => x.cont === c).length} מדינות`)));
    },
  });
}

/* ================= settings ================= */
function openSettings() {
  const view = {
    title: 'הגדרות',
    render(body) {
      const group = title => { body.append(el('h3', 'group-title', title)); const g = el('div', 'settings'); body.append(g); return g; };
      const rowBox = (g, label, desc, control) => { const r = el('div', 'set-row'); const t = el('div', 'set-text'); t.append(el('strong', '', label)); if (desc) t.append(el('small', '', desc)); r.append(t, control); g.append(r); };
      const toggle = (g, key, label, desc) => { const b = el('button', 'switch' + (S[key] ? ' is-on' : '')); b.type = 'button'; b.setAttribute('role', 'switch'); b.setAttribute('aria-checked', !!S[key]); b.setAttribute('aria-label', label); b.addEventListener('click', () => { setSetting(key, !S[key]); overlay.refresh(view); }); rowBox(g, label, desc, b); };
      const choice = (g, key, label, options, desc) => rowBox(g, label, desc, seg(options, S[key], v => { setSetting(key, v); overlay.refresh(view); }));
      const action = (g, label, desc, text, run, danger) => { const b = el('button', 'set-btn' + (danger ? ' is-danger' : ''), text); b.type = 'button'; b.addEventListener('click', run); rowBox(g, label, desc, b); };

      let g = group('מראה');
      const sw = el('div', 'swatches');
      for (const [k, c] of Object.entries(ACCENTS)) { const b = el('button', 'swatch' + (S.accent === k ? ' is-on' : '')); b.type = 'button'; b.style.background = c; b.setAttribute('aria-label', 'צבע דגש ' + k); b.addEventListener('click', () => { setSetting('accent', k); overlay.refresh(view); }); sw.append(b); }
      rowBox(g, 'צבע דגש', 'צובע כפתורים, את המדינה הנבחרת ואת אורות התחנות', sw);
      choice(g, 'bg', 'רקע', [['night', 'לילה כחול'], ['black', 'שחור מלא']], 'שחור מלא חוסך סוללה במסכי OLED');
      choice(g, 'cards', 'גודל הכרטיסים', [['compact', 'קטן'], ['normal', 'רגיל'], ['large', 'גדול']]);

      g = group('הגלובוס');
      toggle(g, 'spin', 'סיבוב איטי', 'הגלובוס מסתובב עד הנגיעה הראשונה');
      toggle(g, 'terminator', 'יום ולילה בזמן אמת', 'הצד החשוך של כדור הארץ מוצל לפי השעה');
      toggle(g, 'dots', 'אורות של תחנות', 'כל נקודת אור היא תחנת רדיו שאפשר ללחוץ עליה');

      g = group('ניגון');
      toggle(g, 'resume', 'להציג בפתיחה את התחנה האחרונה', 'התחנה תחכה בסרגל התחתון ללחיצה על נגן');
      toggle(g, 'autoskipRadio', 'לדלג על תחנת רדיו שלא עולה', 'מעבר אוטומטי לתחנה הבאה ברשימה');
      toggle(g, 'autoskipTv', 'לדלג על ערוץ טלוויזיה שלא עולה');
      toggle(g, 'hideGeo', 'להסתיר ערוצים שמוגבלים לפי אזור', 'ערוצים שמסומנים כחסומים מחוץ למדינה שלהם');
      toggle(g, 'logos', 'לוגואים לערוצי טלוויזיה', 'הורדה חד־פעמית של רשימת הלוגואים, מתעדכנת פעם בשבוע');

      g = group('פתיחת האפליקציה');
      choice(g, 'start', 'מדינת הפתיחה', [['last', 'האחרונה שבחרתי'], ['fixed', 'תמיד אותה מדינה']]);
      if (S.start === 'fixed') action(g, 'המדינה הקבועה', cName(S.startCc), 'להפוך את ' + cName(state.cc) + ' לקבועה', () => { setSetting('startCc', state.cc); overlay.refresh(view); toast('נשמר'); });

      g = group('התחנות שלי');
      action(g, 'הוספת תחנה או ערוץ', 'יש לכם כתובת שידור? הוסיפו אותה לרשימה אישית', 'הוספה', openAddStation);
      action(g, 'ייצוא', 'קובץ גיבוי של המועדפים, התחנות שהוספתם וההגדרות', 'הורדת קובץ', exportData);
      action(g, 'ייבוא', 'טעינת קובץ גיבוי ממכשיר אחר', 'בחירת קובץ', importData);

      g = group('ניקוי');
      action(g, 'היסטוריה', `${num(state.recent.length)} פריטים`, 'מחיקת ההיסטוריה', () => { state.recent = []; store.set('lg.recent', []); refreshLocalRows(); overlay.refresh(view); toast('ההיסטוריה נמחקה'); }, true);
      action(g, 'פריטים מוסתרים', `${num(state.hidden.size)} פריטים`, 'להחזיר את כולם', () => { state.hidden.clear(); store.set('lg.hidden', []); renderRows(); overlay.refresh(view); toast('כל הפריטים חזרו לרשימות'); });
      action(g, 'איפוס הגדרות', 'מחזיר את המראה והניגון לברירת המחדל. המועדפים נשארים', 'איפוס', () => { Object.assign(S, DEF); store.set('lg.settings', S); applySettings(); player.setVolume(1); globe.idle(); globe.draw(); loadDots(); renderRows(); overlay.refresh(view); toast('ההגדרות אופסו'); }, true);

      body.append(el('h3', 'group-title', 'קיצורי מקלדת'));
      const keys = el('dl', 'keys');
      for (const [k, d] of [['רווח', 'נגן או השהה'], ['N / P', 'הבא או הקודם'], ['M', 'השתקה'], ['F', 'מסך מלא בטלוויזיה'], ['/', 'חיפוש'], ['S', 'הפתיעו אותי'], ['Esc', 'חזרה']]) keys.append(el('dt', '', k), el('dd', '', d));
      body.append(keys);
    },
  };
  overlay.open(view);
}
function openAddStation() {
  overlay.open({
    title: 'הוספת תחנה',
    render(body) {
      const f = el('form', 'form'); let kind = 'radio';
      const name = el('input', 'field'); name.placeholder = 'שם התחנה'; name.required = true; name.maxLength = 60;
      const url = el('input', 'field'); url.placeholder = 'כתובת השידור, מתחילה ב־https://'; url.type = 'url'; url.required = true; url.dir = 'ltr';
      const kinds = el('div'); const paintKinds = () => kinds.replaceChildren(seg([['radio', 'רדיו'], ['tv', 'טלוויזיה']], kind, k => { kind = k; paintKinds(); })); paintKinds();
      const save = el('button', 'btn btn-primary', 'שמירה'); save.type = 'submit';
      f.append(name, url, kinds, el('p', 'form-note', 'דפדפנים מנגנים רק שידורים בכתובת מאובטחת (https). כתובת של קובץ m3u8 מתאימה גם לרדיו וגם לטלוויזיה.'), save);
      f.addEventListener('submit', e => {
        e.preventDefault(); const u = url.value.trim();
        if (!/^https:\/\/\S+$/i.test(u)) { toast('הכתובת צריכה להתחיל ב־https://'); url.focus(); return; }
        const it = { id: 'c:' + u, kind, name: name.value.trim(), url: u, logo: '', cc: '', tags: [], group: '', hls: /\.m3u8(\?|$)/i.test(u), custom: true };
        state.custom = [it, ...state.custom.filter(c => c.id !== it.id)]; store.set('lg.custom', state.custom);
        refreshLocalRows(); toast('נוסף לתחנות שלי'); overlay.back(); player.play(it, state.custom);
      });
      body.append(f);
    },
  });
}
function exportData() {
  const blob = new Blob([JSON.stringify({ app: 'live-globe', version: 2, favs: state.favs, custom: state.custom, hidden: [...state.hidden], settings: S }, null, 1)], { type: 'application/json' });
  const a = el('a'); a.href = URL.createObjectURL(blob); a.download = 'live-globe-backup.json'; document.body.append(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(a.href), 5000);
}
function importData() {
  const inp = el('input'); inp.type = 'file'; inp.accept = 'application/json,.json';
  inp.addEventListener('change', async () => {
    try {
      const d = JSON.parse(await inp.files[0].text()); if (d.app !== 'live-globe') throw new Error('not ours');
      const ok = i => i && typeof i.id === 'string' && typeof i.name === 'string' && /^https:/.test(i.url || '') && (i.kind === 'radio' || i.kind === 'tv');
      const merge = (mine, theirs) => { const have = new Set(mine.map(i => i.id)); return [...mine, ...(Array.isArray(theirs) ? theirs.filter(ok).filter(i => !have.has(i.id)).map(slim) : [])]; };
      state.favs = merge(state.favs, d.favs); state.custom = merge(state.custom, d.custom);
      store.set('lg.favs', state.favs); store.set('lg.custom', state.custom);
      if (d.settings && typeof d.settings === 'object') { for (const k of Object.keys(DEF)) if (typeof d.settings[k] === typeof DEF[k]) S[k] = d.settings[k]; store.set('lg.settings', S); applySettings(); globe.draw(); }
      refreshLocalRows(); toast('הגיבוי נטען');
    } catch { toast('הקובץ הזה אינו גיבוי של גלובוס חי'); }
  });
  inp.click();
}

/* ================= surprise & locate ================= */
async function surprise() {
  const btn = $('#btnSurprise'); btn.disabled = true;
  try {
    const wantTv = state.filter === 'tv' || (state.filter === 'all' && Math.random() < 0.3);
    let list;
    if (wantTv) list = shuffle(visible(await tvList('index.m3u')).filter(c => !c.geo && c.cc && BY_A2[c.cc])).slice(0, 12);
    else list = visible(await radioSearch({}, 14, 0, 'random')).filter(s => BY_A2[s.cc]);
    if (!list.length) throw new Error('empty');
    const pick = list[0];
    setCountry(pick.cc); toast(`${flag(pick.cc)} ${cName(pick.cc)}: ${pick.name}`); player.play(pick, list);
  } catch { toast('לא הצלחנו להגריל שידור. בדקו את החיבור ונסו שוב.'); }
  finally { btn.disabled = false; }
}
function locate() {
  if (!navigator.geolocation) { toast('הדפדפן לא תומך באיתור מיקום'); return; }
  navigator.geolocation.getCurrentPosition(p => {
    const cc = globe.countryAt(p.coords.longitude, p.coords.latitude);
    if (cc) setCountry(cc); else toast('לא הצלחנו לזהות את המדינה שלכם');
  }, () => toast('אין הרשאה למיקום. אפשר לבחור מדינה ידנית'), { maximumAge: 6e5, timeout: 8000 });
}

/* ================= toast ================= */
let toastT;
function toast(msg) { const t = $('#toast'); t.textContent = msg; t.hidden = false; clearTimeout(toastT); toastT = setTimeout(() => { t.hidden = true; }, 3200); }

/* ================= wiring ================= */
$('#btnSurprise').addEventListener('click', surprise);
$('#btnCountries').addEventListener('click', () => openCountries());
$('#btnSearch').addEventListener('click', openSearch);
$('#btnBrowse').addEventListener('click', openBrowse);
$('#btnSettings').addEventListener('click', openSettings);
$('#zoomIn').addEventListener('click', () => globe.zoomBy(1.4));
$('#zoomOut').addEventListener('click', () => globe.zoomBy(1 / 1.4));
$('#locate').addEventListener('click', locate);
$$('.chip').forEach(ch => ch.addEventListener('click', () => {
  state.filter = ch.dataset.filter;
  $$('.chip').forEach(c => { const on = c === ch; c.classList.toggle('is-on', on); c.setAttribute('aria-selected', on); });
  renderRows();
}));
addEventListener('scroll', () => $('#top').classList.toggle('is-solid', scrollY > 40), { passive: true });
addEventListener('keydown', e => {
  const typing = /^(INPUT|TEXTAREA|SELECT)$/.test(e.target.tagName);
  if (e.key === 'Escape') { if (!$('#sheet').hidden) sheet.close(); else if (!$('#tv').hidden && !$('#tv').classList.contains('is-mini')) player.closeTv(); else if (nowView.isOpen) nowView.close(); else if (overlay.isOpen) overlay.back(); return; }
  if (typing || e.ctrlKey || e.metaKey || e.altKey) return;
  const k = e.key.toLowerCase();
  if (k === ' ' && e.target.tagName !== 'BUTTON' && e.target.tagName !== 'A') { e.preventDefault(); player.toggle(); }
  else if (k === 'n') player.step(1); else if (k === 'p') player.step(-1);
  else if (k === 'm') player.mute();
  else if (k === 'f' && !$('#tv').hidden) player.tvFull();
  else if (k === 's' && !overlay.isOpen) surprise();
  else if (k === '/' && !overlay.isOpen && $('#tv').hidden) { e.preventDefault(); openSearch(); }
});

updateHero(); renderRows(); syncFavButtons(); syncSleep();

/* deep links: ?s=<station uuid>  ?t=<channel id>&c=<country>  ?c=<country> */
(async () => {
  const q = new URLSearchParams(location.search); const c = (q.get('c') || '').toUpperCase();
  try {
    if (BY_A2[c]) setCountry(c, { fly: false });
    if (q.get('s')) { const r = cleanRadio(await radioApi('stations/byuuid/' + encodeURIComponent(q.get('s')))); if (r[0]) { if (BY_A2[r[0].cc]) setCountry(r[0].cc, { fly: false }); player.play(r[0], r); } }
    else if (q.get('t') && BY_A2[c]) { const list = await tvCountry(c); const it = list.find(x => x.ch === q.get('t')); if (it) player.play(it, list); }
    else if (S.resume && state.recent[0] && state.recent[0].kind === 'radio') player.prime(state.recent[0], state.recent.filter(r => r.kind === 'radio'));
  } catch { /* a broken link just opens the home screen */ }
  if (q.has('s') || q.has('t') || q.has('c')) history.replaceState(null, '', location.pathname);
})();

setTimeout(loadDots, 1200); setTimeout(loadLogos, 2500);

if ('serviceWorker' in navigator && location.protocol === 'https:') navigator.serviceWorker.register('sw.js').catch(() => {});
})();
