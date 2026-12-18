/* גלובוס חי — core: data, cards, rows, player, overlay views. Feature modules in js/ plug in through window.LG. */
(() => {
'use strict';
const LG = window.LG = { version: '3.1' };

/* ================= helpers ================= */
const $ = (s, r = document) => r.querySelector(s);
const $$ = (s, r = document) => [...r.querySelectorAll(s)];
const el = (tag, cls, text) => { const n = document.createElement(tag); if (cls) n.className = cls; if (text != null) n.textContent = text; return n; };
const raw = {
  get(k, d) { try { const v = localStorage.getItem(k); return v == null ? d : JSON.parse(v); } catch { return d; } },
  set(k, v) { try { localStorage.setItem(k, JSON.stringify(v)); return true; } catch { return false; } },
  del(k) { try { localStorage.removeItem(k); } catch { /* private mode */ } },
};
const PROFILE = raw.get('lg.profile', '') || '';
const pk = k => PROFILE ? k.replace(/^lg\./, `lg.${PROFILE}.`) : k; // every profile keeps its own data
const store = { get: (k, d) => raw.get(pk(k), d), set: (k, v) => raw.set(pk(k), v), del: k => raw.del(pk(k)) };
const hash = s => { let h = 0; for (let i = 0; i < s.length; i++) h = (h * 31 + s.charCodeAt(i)) >>> 0; return h; };
const shuffle = a => { for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(Math.random() * (i + 1)); [a[i], a[j]] = [a[j], a[i]]; } return a; };
const pick = a => a[Math.floor(Math.random() * a.length)];
const debounce = (fn, ms) => { let t; return (...a) => { clearTimeout(t); t = setTimeout(() => fn(...a), ms); }; };
const num = n => Number(n).toLocaleString('he');
const sysReduce = matchMedia('(prefers-reduced-motion: reduce)');
const noMotion = () => S.motion === 'off' || (S.motion === 'auto' && sysReduce.matches);
const bus = {};
const on = (e, f) => { (bus[e] = bus[e] || []).push(f); };
const emit = (e, ...a) => { for (const f of bus[e] || []) { try { f(...a); } catch (err) { console.error(err); } } };
const hooks = { rows: [], actions: [], settings: [], browse: [], card: [], listTools: [], fail: [], tvMenu: [], visible: [] };

async function fetchT(url, ms = 12000, signal) {
  const ctl = new AbortController();
  const t = setTimeout(() => ctl.abort(), ms);
  if (signal) { if (signal.aborted) ctl.abort(); else signal.addEventListener('abort', () => ctl.abort(), { once: true }); }
  emit('net', 1);
  try { const r = await fetch(url, { signal: ctl.signal }); if (!r.ok) throw new Error('HTTP ' + r.status); return r; }
  finally { clearTimeout(t); emit('net', -1); }
}
function download(name, data, type = 'application/octet-stream') {
  const blob = data instanceof Blob ? data : new Blob([data], { type });
  const a = el('a'); a.href = URL.createObjectURL(blob); a.download = name; document.body.append(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(a.href), 8000);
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
  gear: line('<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/>'),
  back: line('<path d="m9 6 6 6-6 6"/>'), down: line('<path d="m6 9 6 6 6-6"/>'), up: line('<path d="m6 15 6-6 6 6"/>'), x: line('<path d="M6 6l12 12M18 6 6 18"/>'),
  more: solid('<circle cx="12" cy="5" r="1.8"/><circle cx="12" cy="12" r="1.8"/><circle cx="12" cy="19" r="1.8"/>'),
  share: line('<circle cx="18" cy="5" r="2.5"/><circle cx="6" cy="12" r="2.5"/><circle cx="18" cy="19" r="2.5"/><path d="m8.2 10.8 7.6-4.6M8.2 13.2l7.6 4.6"/>'),
  moon: line('<path d="M20 14.5A8 8 0 1 1 9.5 4a6.500 6.500 0 0 0 10.500 10.500z"/>'),
  list: line('<path d="M4 6h16M4 12h16M4 18h16"/>'),
  pip: line('<rect x="3" y="5" width="18" height="14" rx="2"/><rect x="12" y="11" width="7" height="6" rx="1" fill="currentColor"/>'),
  full: line('<path d="M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5"/>'),
  mini: line('<path d="M9 4v5H4M15 4v5h5M9 20v-5H4M15 20v-5h5"/>'),
  dice: line('<rect x="4" y="4" width="16" height="16" rx="3"/><circle cx="9" cy="9" r="1" fill="currentColor"/><circle cx="15" cy="15" r="1" fill="currentColor"/><circle cx="15" cy="9" r="1" fill="currentColor"/><circle cx="9" cy="15" r="1" fill="currentColor"/>'),
  plus: line('<path d="M12 5v14M5 12h14"/>'), minus: line('<path d="M5 12h14"/>'), check: line('<path d="m5 12 5 5 9-10"/>'),
  locate: line('<circle cx="12" cy="12" r="4"/><path d="M12 2v4M12 18v4M2 12h4M18 12h4"/>'),
  link: line('<path d="M10 14a4 4 0 0 0 5.700 0l3-3a4 4 0 0 0-5.700-5.700l-1 1M14 10a4 4 0 0 0-5.700 0l-3 3A4 4 0 0 0 11 18.700l1-1"/>'),
  hide: line('<path d="M3 3l18 18M10.600 6.200A9.700 9.700 0 0 1 12 6c5 0 8.500 4 9.500 6a13 13 0 0 1-2.600 3.400M6.300 7.700A13 13 0 0 0 2.500 12c1 2 4.500 6 9.500 6 1.300 0 2.500-.3 3.600-.7"/>'),
  trash: line('<path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13"/>'),
  volume: line('<path d="M4 10v4h4l5 4V6L8 10z"/><path d="M16.500 9a4 4 0 0 1 0 6"/>'), mute: line('<path d="M4 10v4h4l5 4V6L8 10zM17 9.500l5 5M22 9.500l-5 5"/>'),
  globe: line('<circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18"/>'),
  similar: line('<circle cx="8" cy="12" r="5"/><circle cx="16" cy="12" r="5"/>'),
  home: line('<path d="M4 11 12 4l8 7v9h-5v-6H9v6H4z"/>'), folder: line('<path d="M3 6h7l2 3h9v10H3z"/>'), info: line('<circle cx="12" cy="12" r="9"/><path d="M12 11v6M12 7.500v.5"/>'),
  pin: line('<path d="M9 3h6l-1 6 4 4H6l4-4zM12 13v8"/>'), edit: line('<path d="M4 20h4L19 9l-4-4L4 16z"/>'), copy: line('<rect x="8" y="8" width="12" height="12" rx="2"/><path d="M16 8V4H4v12h4"/>'),
  clock: line('<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>'), chart: line('<path d="M4 20V10M10 20V4M16 20v-8M22 20H2"/>'), car: line('<path d="M3 13l2-6h14l2 6v5h-3v-2H6v2H3zM6 13h12"/>'),
  sliders: line('<path d="M4 6h10M18 6h2M4 12h4M12 12h8M4 18h12M20 18h0"/><circle cx="16" cy="6" r="2"/><circle cx="10" cy="12" r="2"/><circle cx="18" cy="18" r="2"/>'),
  camera: line('<path d="M4 8h3l2-3h6l2 3h3v11H4z"/><circle cx="12" cy="13" r="3.500"/>'), cast: line('<path d="M3 8V5h18v14h-7M3 12a7 7 0 0 1 7 7M3 16a3 3 0 0 1 3 3"/>'),
  grid: line('<rect x="4" y="4" width="7" height="7"/><rect x="13" y="4" width="7" height="7"/><rect x="4" y="13" width="7" height="7"/><rect x="13" y="13" width="7" height="7"/>'),
  thumb: line('<path d="M7 11v9H4v-9zM7 11l4-7c1.500 0 2.500 1 2.500 2.500V10h5.500l-1.500 10H7"/>'), mic: line('<rect x="9" y="3" width="6" height="11" rx="3"/><path d="M5 11a7 7 0 0 0 14 0M12 18v3"/>'),
  qr: line('<rect x="4" y="4" width="6" height="6"/><rect x="14" y="4" width="6" height="6"/><rect x="4" y="14" width="6" height="6"/><path d="M14 14h2v2M20 14v6h-4M14 20h0"/>'),
  user: line('<circle cx="12" cy="8" r="4"/><path d="M4 21a8 8 0 0 1 16 0"/>'), bell: line('<path d="M6 16V11a6 6 0 0 1 12 0v5l2 2H4zM10 21h4"/>'), wave: line('<path d="M3 12h2l2-6 3 12 3-9 2 5 2-2h4"/>'),
  target: line('<circle cx="12" cy="12" r="8"/><circle cx="12" cy="12" r="3"/><path d="M12 2v3M12 19v3M2 12h3M19 12h3"/>'), map: line('<path d="M3 6l6-2 6 2 6-2v14l-6 2-6-2-6 2zM9 4v14M15 6v14"/>'), game: line('<rect x="3" y="7" width="18" height="10" rx="4"/><path d="M8 10v4M6 12h4M16 11h0M18 13h0"/>'),
};
const fillIcons = (root = document) => $$('[data-icon]', root).forEach(n => { if (!n.firstChild) n.innerHTML = ICON[n.dataset.icon] || ''; });
fillIcons();
const btn = (cls, label, run, icon) => { const b = el('button', cls); b.type = 'button'; if (icon) b.innerHTML = ICON[icon] || ''; if (label != null) b.append(el('span', '', label)); if (run) b.addEventListener('click', run); return b; };

/* ================= static data ================= */
const BY_A2 = {};
for (const [n, c] of Object.entries(window.COUNTRIES)) BY_A2[c[0]] = { num: n, a2: c[0], he: c[1], cont: c[2], en: c[3], lat: c[4], lng: c[5], tz: c[6], borders: c[7] ? c[7].split(',') : [], cur: c[8], phone: c[9], langs: c[10] ? c[10].split(',') : [], capital: c[11] };
const cName = a2 => (BY_A2[a2] && BY_A2[a2].he) || '';
const flag = a2 => /^[A-Z]{2}$/.test(a2 || '') ? String.fromCodePoint(...[...a2].map(c => 0x1F1E6 + c.charCodeAt(0) - 65)) : '🌐';
const flagNode = (a2, cls = 'fl') => { const i = new Image(); i.className = cls; i.alt = ''; i.loading = 'lazy'; i.decoding = 'async'; if (BY_A2[a2]) { i.src = `vendor/flags/${a2}.svg`; i.onerror = () => i.remove(); } else i.hidden = true; return i; };
const CONTINENTS = [['EU', 'אירופה'], ['AS', 'אסיה'], ['NA', 'צפון ומרכז אמריקה'], ['SA', 'דרום אמריקה'], ['AF', 'אפריקה'], ['OC', 'אוקיאניה']];
const QUICK = ['IL', 'US', 'GB', 'FR', 'DE', 'IT', 'ES', 'GR', 'JP', 'BR', 'IN', 'CA', 'AU', 'TR', 'MX', 'AR', 'NL', 'KR'];
const TAGS = { news: 'חדשות', talk: 'דיבורים', pop: 'פופ', rock: 'רוק', jazz: "ג'אז", classical: 'קלאסית', electronic: 'אלקטרונית', dance: 'דאנס', house: 'האוס', techno: 'טכנו', trance: 'טראנס', 'hip hop': 'היפ הופ', hiphop: 'היפ הופ', rap: 'ראפ', rnb: 'אר אנד בי', soul: 'סול', funk: 'פאנק', reggae: 'רגאיי', blues: 'בלוז', country: 'קאנטרי', folk: 'פולק', metal: 'מטאל', indie: 'אינדי', alternative: 'אלטרנטיב', '50s': 'שנות ה־50', '60s': 'שנות ה־60', '70s': 'שנות ה־70', '80s': 'שנות ה־80', '90s': 'שנות ה־90', '00s': 'שנות ה־2000', '2010s': 'העשור הקודם', oldies: 'להיטי זהב', chillout: "צ'יל", ambient: 'אמביינט', lounge: "לאונג'", latin: 'לטינית', 'world music': 'מוזיקת עולם', soundtrack: 'פסקולים', children: 'ילדים', kids: 'ילדים', jewish: 'יהודית', sports: 'ספורט', sport: 'ספורט', comedy: 'קומדיה', instrumental: 'אינסטרומנטלי', disco: 'דיסקו', hits: 'להיטים', 'top 40': 'להיטים', music: 'מוזיקה', culture: 'תרבות', 'classic rock': 'רוק קלאסי', 'smooth jazz': "ג'אז רך", punk: 'פאנק רוק', gospel: 'גוספל', religious: 'דת', christian: 'נוצרית', salsa: 'סלסה', opera: 'אופרה', piano: 'פסנתר', relax: 'רגוע', israeli: 'ישראלית', 'public radio': 'רדיו ציבורי', variety: 'מגוון', 'adult contemporary': 'פופ למבוגרים', 'classic hits': 'להיטים קלאסיים', information: 'אקטואליה', 'news talk': 'חדשות ודיבורים', edm: 'אלקטרונית', christmas: 'חג המולד', tropical: 'טרופית', schlager: 'שלאגר', romantic: 'רומנטית', love: 'שירי אהבה', dubstep: 'דאבסטפ', 'drum and bass': 'דראם אנד בייס', acoustic: 'אקוסטי', anime: 'אנימה', 'k-pop': 'קיי־פופ', bollywood: 'בוליווד', arabic: 'ערבית', greek: 'יוונית', turkish: 'טורקית', mizrahi: 'מזרחית', torah: 'תורה', meditation: 'מדיטציה', sleep: 'שינה', study: 'לימודים', workout: 'אימון', party: 'מסיבה', 'easy listening': 'האזנה קלה', swing: 'סווינג', 'big band': 'ביג בנד', baroque: 'בארוק', lofi: 'לואו־פיי', 'lo-fi': 'לואו־פיי', synthwave: 'סינת׳ווייב', 'new age': 'ניו אייג׳', nature: 'צלילי טבע', 'eurodance': 'יורודאנס', club: 'מועדונים', 'deep house': 'דיפ האוס', drive: 'נסיעה', morning: 'בוקר', flac: 'FLAC' };
const BROWSE_TAGS = ['news', 'talk', 'pop', 'rock', 'hits', 'jazz', 'classical', 'electronic', 'dance', 'house', 'techno', 'trance', 'hip hop', 'rnb', 'soul', 'funk', 'reggae', 'blues', 'country', 'folk', 'metal', 'indie', 'alternative', 'oldies', 'chillout', 'ambient', 'lounge', 'latin', 'world music', 'soundtrack', 'children', 'jewish', 'sports', 'comedy', 'instrumental', 'disco', 'opera', 'gospel', 'bollywood', 'k-pop', 'anime', 'acoustic', 'lofi', 'synthwave', 'swing', 'meditation'];
const TV_CAT = { news: 'חדשות', general: 'כללי', entertainment: 'בידור', music: 'מוזיקה', sports: 'ספורט', kids: 'ילדים', movies: 'סרטים', series: 'סדרות', documentary: 'דוקו', culture: 'תרבות', education: 'חינוך', science: 'מדע', travel: 'טיולים', cooking: 'בישול', lifestyle: 'לייף סטייל', comedy: 'קומדיה', animation: 'אנימציה', family: 'משפחה', classic: 'קלאסיקות', outdoor: 'טבע ושטח', relax: 'רוגע', religious: 'דת ומסורת', business: 'עסקים', weather: 'מזג אוויר', auto: 'רכב', shop: 'קניות', legislative: 'פרלמנט', public: 'ערוצים ציבוריים', interactive: 'אינטראקטיבי', woman: 'נשים' };
const LANGS = [['heb', 'hebrew', 'עברית'], ['eng', 'english', 'אנגלית'], ['ara', 'arabic', 'ערבית'], ['rus', 'russian', 'רוסית'], ['fra', 'french', 'צרפתית'], ['spa', 'spanish', 'ספרדית'], ['deu', 'german', 'גרמנית'], ['ita', 'italian', 'איטלקית'], ['por', 'portuguese', 'פורטוגזית'], ['yid', 'yiddish', 'יידיש'], ['amh', 'amharic', 'אמהרית'], ['fas', 'persian', 'פרסית'], ['tur', 'turkish', 'טורקית'], ['ell', 'greek', 'יוונית'], ['hin', 'hindi', 'הינדי'], ['zho', 'chinese', 'סינית'], ['jpn', 'japanese', 'יפנית'], ['kor', 'korean', 'קוריאנית'], ['nld', 'dutch', 'הולנדית'], ['pol', 'polish', 'פולנית'], ['ukr', 'ukrainian', 'אוקראינית'], ['ron', 'romanian', 'רומנית'], ['hun', 'hungarian', 'הונגרית'], ['swe', 'swedish', 'שוודית']];
const FAME = /\b(kan ?11|kan ?educational|keshet|channel 1[1234]|reshet|i24 ?news|knesset|bbc|cnn|al ?jazeera|dw|france ?24|euronews|sky news|nasa|bloomberg|abc news|cbs news|nbc news|cnbc|red bull|rai ?(1|2|3|news)|tve|arte|nhk|trt|cgtn|wion|ndtv|africanews|tv5 ?monde|zdf|das erste|la 1|tf1|rtl|globo|pbs|cbc|cna|reuters|c-span|tagesschau|welt|n-tv|rtve|antena 3|ert|alpha|tvp|rtp|svt|nrk|yle|abc|fox)\b/i;

/* ================= settings & state ================= */
const DEF = { accent: 'amber', accentCustom: '#ffb547', accentDyn: false, theme: 'night', cards: 'normal', shape: 'square', radius: 'round', font: 'normal', contrast: false, motion: 'auto', listView: 'grid',
  proj: 'globe', skin: 'night', mapMode: 'none', spin: true, spinSpeed: 2, terminator: true, sun: true, grat: true, stars: true, labels: true, dots: true, home: '', arc: true,
  homeAll: false, resume: false, autoskipRadio: true, autoskipTv: false, hideGeo: false, logos: true, start: 'last', startCc: 'IL', volume: 1 };
const S = { ...DEF, ...store.get('lg.settings', {}) };
if (S.bg === 'black') { S.theme = 'black'; delete S.bg; }
const state = {
  cc: S.start === 'fixed' ? S.startCc : store.get('lg.cc', 'IL'),
  filter: store.get('lg.filter', 'all'),
  favs: store.get('lg.favs', []), recent: store.get('lg.recent', []), custom: store.get('lg.custom', []),
  hidden: new Set(store.get('lg.hidden', [])), visited: store.get('lg.visited', []),
  radioCounts: null, sleepUntil: 0, profile: PROFILE,
};
if (!BY_A2[state.cc]) state.cc = 'IL';
const dead = new Set();
let logoMap = null, accentNow = '#FFB547';
const ACCENTS = { amber: '#FFB547', red: '#FF6B6B', teal: '#3DDBD9', violet: '#B9A2FF', green: '#86E08A', pink: '#FF8AC4', orange: '#FF8A3D', blue: '#6FA8FF' };
const THEMES = [['night', 'לילה כחול'], ['black', 'שחור מלא'], ['purple', 'חצות סגול'], ['forest', 'יער'], ['sunset', 'שקיעה'], ['light', 'בהיר'], ['auto', 'לפי המכשיר']];
const defaults = d => { for (const k in d) { DEF[k] = d[k]; if (S[k] === undefined) S[k] = d[k]; } };
const saveSettings = () => store.set('lg.settings', S);
const inkFor = hex => { const m = /^#?([0-9a-f]{6})$/i.exec(hex || ''); if (!m) return '#141414'; const n = parseInt(m[1], 16); const l = (0.299 * (n >> 16) + 0.587 * ((n >> 8) & 255) + 0.114 * (n & 255)) / 255; return l > 0.55 ? '#141414' : '#ffffff'; };
function applySettings() {
  const r = document.documentElement; let theme = S.theme;
  if (theme === 'auto') theme = matchMedia('(prefers-color-scheme: light)').matches ? 'light' : 'night';
  Object.assign(r.dataset, { theme, accent: S.accent, cards: S.cards, shape: S.shape, radius: S.radius, font: S.font, contrast: S.contrast ? '1' : '', motion: S.motion });
  if (S.accent === 'custom') { r.style.setProperty('--accent', S.accentCustom); r.style.setProperty('--accent-ink', inkFor(S.accentCustom)); }
  else if (!(S.accentDyn && player.current)) { r.style.removeProperty('--accent'); r.style.removeProperty('--accent-ink'); }
  const cs = getComputedStyle(r); accentNow = cs.getPropertyValue('--accent').trim() || '#FFB547';
  $('meta[name=theme-color]').content = cs.getPropertyValue('--night').trim() || '#070A12';
  emit('settings');
}
function setSetting(k, v) {
  S[k] = v; saveSettings(); applySettings();
  if (k === 'hideGeo') renderRows();
  if (k === 'logos' && v) loadLogos();
  if (k === 'dots') { if (v) loadDots(); else globe.setDots([]); }
  if (k === 'spin' || k === 'spinSpeed') globe.spin();
  if (k === 'proj') globe.refresh();
  emit('setting:' + k, v);
  globe.draw();
}
matchMedia('(prefers-color-scheme: light)').addEventListener('change', () => { if (S.theme === 'auto') { applySettings(); globe.draw(); } });
const visible = items => { let l = items.filter(i => !state.hidden.has(i.id) && !(S.hideGeo && i.geo)); for (const h of hooks.visible) l = h(l); return l; };

/* ================= Radio Browser ================= */
let radioHosts = ['de1.api.radio-browser.info'];
fetchT('https://all.api.radio-browser.info/json/servers', 6000).then(r => r.json()).then(list => {
  const names = [...new Set(list.map(s => s.name).filter(Boolean))];
  if (names.length) radioHosts = shuffle(names);
}).catch(() => {});
async function radioApi(path, ms, signal) {
  let err;
  for (const host of radioHosts) {
    try { return await (await fetchT(`https://${host}/json/${path}`, ms, signal)).json(); }
    catch (e) { err = e; if (signal && signal.aborted) break; }
  }
  throw err || new Error('radio api');
}
function toRadio(s) {
  const tags = (s.tags || '').split(',').map(t => t.trim().toLowerCase()).filter(Boolean);
  const geo = s.geo_lat != null && s.geo_long != null ? [+s.geo_long, +s.geo_lat] : null;
  return {
    id: 'r:' + s.stationuuid, kind: 'radio', uuid: s.stationuuid,
    name: (s.name || '').trim(), url: s.url_resolved || s.url || '',
    logo: /^https:/.test(s.favicon || '') ? s.favicon : '',
    cc: (s.countrycode || '').toUpperCase(), tags: tags.slice(0, 8), hls: s.hls == 1,
    bitrate: +s.bitrate || 0, codec: s.codec || '', home: /^https?:/.test(s.homepage || '') ? s.homepage : '', pos: geo,
    region: (s.state || '').trim(), lang: (s.language || '').split(',')[0].trim(), votes: +s.votes || 0, clicks: +s.clickcount || 0, trend: +s.clicktrend || 0,
  };
}
// known stations get their dictionary name; broken names are repaired or dropped; duplicates are merged (js/search.js)
function canonise(it) {
  const c = LGS.canonOf(it);
  if (c) { it.canon = c.id; if (it.name !== c.he) it.orig = it.name; it.name = c.he; return it; }
  const clean = LGS.cleanName(it.name); if (!clean) return null;
  if (clean !== it.name) { it.orig = it.name; it.name = clean; }
  return it;
}
function cleanRadio(rawList) {
  const list = [];
  for (const s of rawList) { const it = toRadio(s); if (/^https:/.test(it.url) && canonise(it)) list.push(it); }
  const out = LGS.dedupe(list);
  out.raw = rawList.length;
  return out;
}
const RADIO_SORT = { '': ['clickcount', 'true'], votes: ['votes', 'true'], trend: ['clicktrend', 'true'], bitrate: ['bitrate', 'true'], name: ['name', 'false'], random: ['random', 'false'] };
async function radioSearch(params, limit = 60, offset = 0, sort = '', signal) {
  const [order, reverse] = RADIO_SORT[sort] || RADIO_SORT[''];
  const q = new URLSearchParams({ hidebroken: 'true', is_https: 'true', order, reverse, limit, offset, ...(S.saver && !params.bitrateMin ? { bitrateMax: 128 } : {}), ...params });
  const out = cleanRadio(await radioApi('stations/search?' + q, undefined, signal));
  out.more = out.raw >= limit;
  return out;
}
const radioLoader = (params, scoped) => ({ paged: true, sorts: 'radio', load: (off = 0, sort = '') => radioSearch(params, 100, off, sort, scoped ? countryCtl.signal : undefined) });
// dictionary stations with their own stream address fill in when the database has no playable record for them
function withBuiltins(list, cc) {
  const have = new Set(list.map(i => i.canon).filter(Boolean)); const { raw: r, more } = list;
  for (const a of LGS.STATIONS) if (a.kind === 'radio' && a.cc === cc && a.stream && !have.has(a.id)) list.push({ id: 'a:' + a.id, kind: 'radio', name: a.he, url: a.stream, logo: '', cc, tags: [], hls: /\.m3u8(\?|$)/i.test(a.stream), bitrate: 0, codec: '', home: '', pos: null, region: '', lang: '', votes: 0, clicks: 0, trend: 0, canon: a.id, builtin: true, dk: ['c:' + a.id] });
  list.raw = r; list.more = more; return list;
}
// every station of one country, loaded once: the search looks here for names the API cannot match
const poolCache = new Map();
function radioPool(cc) {
  if (!poolCache.has(cc)) { const p = radioSearch({ countrycode: cc }, 500).then(l => withBuiltins(l, cc)); p.catch(() => poolCache.delete(cc)); poolCache.set(cc, p); }
  return poolCache.get(cc);
}
const radioSub = it => { for (const t of it.tags || []) if (TAGS[t]) return TAGS[t]; return cName(it.cc); };

/* ================= iptv-org ================= */
const TV_BASE = 'https://iptv-org.github.io/iptv/';
const tvCache = new Map();
const qNum = q => parseInt(q, 10) || 0;
function parseM3U(text, { strict = true } = {}) {
  const out = []; const seen = new Set();
  let info = null, blocked = false;
  for (const rawLine of text.split(/\r?\n/)) {
    const ln = rawLine.trim();
    if (!ln) continue;
    if (ln.startsWith('#EXTINF')) {
      const attrs = {}; let m; const re = /([\w-]+)="([^"]*)"/g; let last = 0;
      while ((m = re.exec(ln))) { attrs[m[1]] = m[2]; last = re.lastIndex; }
      const comma = ln.indexOf(',', last);
      info = { attrs, name: comma >= 0 ? ln.slice(comma + 1).trim() : '' }; blocked = false;
    } else if (ln.startsWith('#EXTVLCOPT') || ln.startsWith('#KODIPROP')) {
      blocked = true; // needs custom headers a browser cannot send
    } else if (ln[0] !== '#') {
      const url = ln; const cur = info || { attrs: {}, name: '' }; info = null;
      if ((blocked && strict) || !/^https:/.test(url) || /\.mpd(\?|$)/i.test(url) || seen.has(url)) continue;
      const groups = (cur.attrs['group-title'] || '').toLowerCase().split(';').map(g => g.trim()).filter(Boolean);
      if (groups.includes('xxx')) continue;
      seen.add(url);
      const tid = cur.attrs['tvg-id'] || '';
      const cm = tid.match(/\.([a-z]{2})(?:@|$)/i);
      let cc = cm ? cm[1].toUpperCase() : ''; if (cc === 'UK') cc = 'GB';
      const quality = (cur.name.match(/\((\d{3,4}p)\)/) || [])[1] || '';
      const geo = /\[Geo-blocked\]/i.test(cur.name);
      const name = LGS.cleanName(cur.name.replace(/\s*\(\d{3,4}p\)/g, '').replace(/\s*\[[^\]]*\]/g, '')) || LGS.cleanName(cur.attrs['tvg-name']) || 'ערוץ ללא שם';
      const group = groups.find(g => TV_CAT[g]) || '';
      const known = LGS.canonOf({ kind: 'tv', ch: tid.split('@')[0] });
      out.push({ id: 't:' + url, kind: 'tv', ch: tid.split('@')[0], name: known ? known.he : name, ...(known ? { canon: known.id, orig: name } : {}), url, logo: /^https:/.test(cur.attrs['tvg-logo'] || '') ? cur.attrs['tvg-logo'] : '', cc, group, quality, geo, hls: /\.m3u8(\?|$)/i.test(url), fame: known ? 2 : FAME.test(name) ? 1 : 0, rank: known ? known.order : 999 });
    }
  }
  return tvSort(out, '');
}
function tvSort(list, sort) {
  const a = list.slice();
  if (sort === 'name') a.sort((x, y) => x.name.localeCompare(y.name));
  else if (sort === 'quality') a.sort((x, y) => qNum(y.quality) - qNum(x.quality));
  else if (sort === 'random') shuffle(a);
  else a.sort((x, y) => (x.geo - y.geo) || (y.fame - x.fame) || ((x.rank || 999) - (y.rank || 999)) || (Math.min(qNum(y.quality), 1080) - Math.min(qNum(x.quality), 1080))); // dictionary channels lead, in dictionary order
  return a;
}
function tvList(path) {
  if (!tvCache.has(path)) {
    const p = fetchT(TV_BASE + path, 30000).then(r => r.text()).then(t => parseM3U(t));
    p.catch(() => tvCache.delete(path));
    tvCache.set(path, p);
  }
  return tvCache.get(path);
}
const tvSoft = async path => { try { return await tvList(path); } catch (e) { if (/HTTP 404/.test(e.message)) return []; throw e; } };
const tvCountry = cc => tvSoft(`countries/${cc === 'GB' ? 'uk' : cc.toLowerCase()}.m3u`);
const tvLoader = path => ({ sorts: 'tv', load: async (off, sort) => tvSort(await tvSoft(path), sort) });
const tvSub = it => [TV_CAT[it.group], it.geo ? 'מוגבל לפי אזור' : ''].filter(Boolean).join(', ') || cName(it.cc);

async function loadLogos() {
  if (logoMap || !S.logos || S.saver || (navigator.connection && navigator.connection.saveData)) return;
  try {
    let map = null; const cache = 'caches' in window ? await caches.open('live-globe-data') : null;
    const hit = cache && await cache.match('logos-v1');
    if (hit && Date.now() - +(hit.headers.get('x-saved') || 0) < 7 * 864e5) map = await hit.json();
    if (!map) {
      const list = await (await fetchT('https://iptv-org.github.io/api/logos.json', 60000)).json();
      map = {}; const best = {};
      const score = l => (l.in_use === false ? -5 : 0) + (l.feed ? -1 : 0) + (/svg|png|webp/i.test(l.format || '') ? 1 : 0) - Math.abs((l.width || 300) - 400) / 1000;
      for (const l of list) { if (!l.channel || !/^https:/.test(l.url || '')) continue; const s = score(l); if (!(l.channel in best) || s > best[l.channel]) { best[l.channel] = s; map[l.channel] = l.url; } }
      if (cache) cache.put('logos-v1', new Response(JSON.stringify(map), { headers: { 'content-type': 'application/json', 'x-saved': String(Date.now()) } })).catch(() => {});
    }
    logoMap = map;
    $$('.card.tv[data-ch]').forEach(c => { const u = logoMap[c.dataset.ch]; const art = $('.art', c); if (u && art && !$('img', art)) addLogo(art, u); });
  } catch { /* cards keep their lettered tiles */ }
}

/* ================= list descriptors: anything that can be pinned, shared or reopened ================= */
const defKinds = {
  tag: v => ({ kind: 'radio', title: v === 'news' ? 'רדיו חדשות ואקטואליה' : 'רדיו: ' + (TAGS[v] || v), ...radioLoader({ tag: v }) }),
  cat: v => TV_CAT[v] && ({ kind: 'tv', title: 'טלוויזיה: ' + TV_CAT[v], ...tvLoader(`categories/${v}.m3u`) }),
  langr: v => { const L = LANGS.find(l => l[0] === v); return L && { kind: 'radio', title: 'רדיו ב' + L[2], ...radioLoader({ language: L[1] }) }; },
  langt: v => { const L = LANGS.find(l => l[0] === v); return L && { kind: 'tv', title: 'טלוויזיה ב' + L[2], ...tvLoader(`languages/${v}.m3u`) }; },
  cr: v => { if (!BY_A2[v]) return null; const base = radioLoader({ countrycode: v }, v === state.cc); return { kind: 'radio', title: 'רדיו מ' + cName(v), ...base, load: async (off = 0, sort = '') => { const l = await base.load(off, sort); return off === 0 ? withBuiltins(l, v) : l; } }; },
  ct: v => BY_A2[v] && ({ kind: 'tv', title: 'טלוויזיה מ' + cName(v), sorts: 'tv', load: async (off, sort) => tvSort(await tvCountry(v), sort) }),
  q: v => ({ kind: 'radio', title: `חיפוש: ${v}`, ...radioLoader({ name: v }) }),
  codec: v => ({ kind: 'radio', title: 'רדיו בפורמט ' + v, ...radioLoader({ codec: v }) }),
};
function defFrom(d) {
  const f = defKinds[d.k]; const def = f && f(d.v, d); if (!def) return null;
  def.id = `d-${d.k}-${d.v}`; def.desc = { k: d.k, v: d.v, title: d.title || def.title }; if (d.title) def.title = d.title;
  return def;
}
const openDesc = d => { const def = defFrom(d); if (def) openList(def); };

/* ================= favourites, history, hidden ================= */
const slim = it => ({ id: it.id, kind: it.kind, uuid: it.uuid, ch: it.ch, name: it.name, orig: it.orig, canon: it.canon, url: it.url, logo: it.logo, cc: it.cc, tags: it.tags, group: it.group, hls: it.hls, bitrate: it.bitrate, codec: it.codec, home: it.home, custom: it.custom, pos: it.pos, region: it.region, lang: it.lang });
const isFav = it => state.favs.some(f => f.id === it.id);
function toggleFav(it) {
  const was = isFav(it); const before = state.favs;
  state.favs = was ? state.favs.filter(f => f.id !== it.id) : [slim(it), ...state.favs];
  store.set('lg.favs', state.favs);
  toast(was ? 'הוסר מהמועדפים' : 'נוסף למועדפים', was ? { label: 'ביטול', run: () => { state.favs = before; store.set('lg.favs', before); syncFavButtons(); refreshLocalRows(); emit('favs'); } } : null);
  syncFavButtons(); refreshLocalRows(); emit('favs');
}
function addRecent(it) {
  state.recent = [{ ...slim(it), at: Date.now() }, ...state.recent.filter(r => r.id !== it.id)].slice(0, 120);
  store.set('lg.recent', state.recent);
}
function hideItem(it) {
  state.hidden.add(it.id); store.set('lg.hidden', [...state.hidden]);
  $$(`.card[data-id="${CSS.escape(it.id)}"]`).forEach(c => c.remove()); emit('hide', it);
  toast('הוסתר מהרשימות', { label: 'ביטול', run: () => { state.hidden.delete(it.id); store.set('lg.hidden', [...state.hidden]); renderRows(); } });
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
  const main = el('button', 'card-main'); main.type = 'button'; main.title = it.alias || it.name;
  const art = artNode(it);
  if (it.quality) art.append(el('span', 'badge', it.quality));
  else if (it.kind === 'radio' && it.bitrate >= 256) art.append(el('span', 'badge', 'HQ'));
  const live = el('span', 'badge badge-live'); live.append(el('i'), el('i'), el('i')); art.append(live);
  const sub = el('span', 'card-sub'); const subText = it.kind === 'radio' ? radioSub(it) : tvSub(it);
  if (BY_A2[it.cc]) sub.append(flagNode(it.cc)); sub.append(subText || '\u00a0');
  main.append(art, el('span', 'card-name', it.alias || it.name), sub);
  main.addEventListener('click', () => player.play(it, list));
  const more = btn('card-more', null, e => { e.stopPropagation(); itemSheet(it, list); }, 'more'); more.setAttribute('aria-label', `עוד פעולות: ${it.name}`);
  c.addEventListener('contextmenu', e => { e.preventDefault(); itemSheet(it, list); });
  c.append(main, more);
  if (dead.has(it.id)) c.classList.add('is-dead');
  if (player.current && player.current.id === it.id) c.classList.add('is-on');
  for (const h of hooks.card) h(c, it, list);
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
  const D = (k, v, extra) => Object.assign(defFrom({ k, v }), extra);
  const R = (id, title, params, extra) => ({ id, kind: 'radio', title, ...radioLoader(params), ...extra });
  let defs = [
    { id: 'recent', group: 'mine', kind: 'mixed', local: true, title: 'ממשיכים מאיפה שהפסקתם', load: async () => state.recent },
    { id: 'favs', group: 'mine', kind: 'mixed', local: true, title: 'המועדפים שלי', load: async () => state.favs },
    { id: 'custom', group: 'mine', kind: 'mixed', local: true, title: 'התחנות שהוספתי', load: async () => state.custom },
    D('ct', cc, { id: 'ctv', group: 'country', title: 'טלוויזיה ' + from, keep: true, emptyMsg: `לא מצאנו ערוצי טלוויזיה פתוחים ${from}.` }),
    D('cr', cc, { id: 'cradio', group: 'country', title: 'רדיו ' + from, keep: true, emptyMsg: `לא מצאנו תחנות רדיו פתוחות ${from}.` }),
    { id: 'live', group: 'world', kind: 'radio', title: 'מאזינים להן ממש עכשיו', load: async () => cleanRadio(await radioApi('stations/lastclick/80?hidebroken=true')) },
    R('wradio', 'התחנות הכי מושמעות בעולם', {}, { group: 'world' }),
    D('cat', 'news', { title: 'ערוצי חדשות מכל העולם', group: 'tv' }),
    D('langr', 'heb', { group: 'hebrew' }), D('langt', 'heb', { group: 'hebrew' }),
    R('trend', 'במגמת עלייה', {}, { group: 'world', sorts: null, load: (off = 0) => radioSearch({}, 100, off, 'trend') }),
    D('cat', 'music', { group: 'tv' }), D('tag', 'news', { group: 'genres' }), D('cat', 'sports', { group: 'tv' }), D('tag', 'pop', { group: 'genres' }), D('cat', 'kids', { group: 'tv' }), D('tag', 'rock', { group: 'genres' }),
    R('loved', 'הכי אהובות על המאזינים', {}, { group: 'world', sorts: null, load: (off = 0) => radioSearch({}, 100, off, 'votes') }),
    D('cat', 'documentary', { group: 'tv' }), D('tag', 'jazz', { group: 'genres' }), D('cat', 'movies', { group: 'tv' }), D('tag', 'classical', { group: 'genres' }), D('cat', 'entertainment', { group: 'tv' }), D('tag', 'electronic', { group: 'genres' }),
    R('hq', 'רדיו באיכות גבוהה', { bitrateMin: 256 }, { group: 'world' }),
    D('cat', 'travel', { group: 'tv' }), D('tag', 'hip hop', { group: 'genres' }), D('cat', 'cooking', { group: 'tv' }), D('tag', '80s', { group: 'genres' }), D('cat', 'science', { group: 'tv' }), D('tag', 'oldies', { group: 'genres' }),
    D('tag', 'jewish', { title: 'מוזיקה ותוכן יהודי', group: 'hebrew' }),
    D('cat', 'religious', { group: 'tv' }), D('tag', 'chillout', { group: 'genres' }), D('cat', 'culture', { group: 'tv' }), D('tag', 'latin', { group: 'genres' }), D('cat', 'comedy', { group: 'tv' }), D('tag', 'world music', { group: 'genres' }),
    D('cat', 'animation', { group: 'tv' }), D('tag', 'talk', { group: 'genres' }), D('cat', 'series', { group: 'tv' }), D('tag', 'sports', { group: 'genres' }), D('cat', 'lifestyle', { group: 'tv' }), D('tag', 'reggae', { group: 'genres' }), D('cat', 'outdoor', { group: 'tv' }), D('tag', 'metal', { group: 'genres' }),
  ];
  for (const h of hooks.rows) defs = h(defs) || defs;
  return defs;
}
const HOME_FIRST = new Set(['mine', 'country', 'pinned', 'follow', 'now']);
function moreRows(rest, open) {
  const box = el('section', 'more-rows' + (open ? ' is-open' : '')); const head = el('div', 'row-head');
  head.append(el('h2', '', 'עוד לגלות'), btn('row-more', open ? 'לצמצם' : `להציג את כל ${num(rest.length)} השורות`, () => { const y = scrollY; setSetting('homeAll', !open); renderRows(); scrollTo(0, y); }));
  box.append(head);
  if (!open) { const w = el('div', 'tags tags-start more-chips'); for (const d of rest) { const b = btn('tag', d.title, () => openList(d)); b.prepend(el('i', 'dot ' + (d.kind === 'tv' ? 'is-tv' : 'is-radio'))); w.append(b); } box.append(el('p', 'more-note', 'ז\'אנרים, קטגוריות טלוויזיה ורשימות מכל העולם. לחיצה פותחת את הרשימה המלאה.'), w); }
  return box;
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
  const seen = new Set(); const first = [], rest = []; let lead = 0;
  for (const def of rowDefs()) {
    if (!def || seen.has(def.id)) continue; seen.add(def.id);
    if (state.filter !== 'all' && def.kind !== 'mixed' && def.kind !== state.filter) continue;
    // forty rows are hard to take in: what is yours, the selected country and a few highlights stay; the rest waits behind one button
    (def.local || HOME_FIRST.has(def.group) || lead++ < 5 ? first : rest).push(def);
  }
  const mount = def => { const { node } = buildRow(def); if (def.local) { node.hidden = true; root.append(node); loadRow(def.id); } else if (def.id === 'ctv') { root.append(node); loadRow(def.id); } /* the hero counts its channels, so it cannot wait for scrolling */ else { root.append(node); rowObserver.observe(node); } };
  first.forEach(mount);
  if (rest.length && (S.homeAll || rest.length < 4)) { if (rest.length >= 4) root.append(moreRows(rest, true)); rest.forEach(mount); }
  else if (rest.length) root.append(moreRows(rest, false));
  emit('rows');
}
function buildRow(def, registry = rowState) {
  const node = el('section', 'row'); node.dataset.row = def.id;
  const head = el('div', 'row-head'); const sc = el('div', 'scroller'); const tools = el('div', 'row-tools');
  const dice = btn('row-arrow row-dice', null, () => { const items = (registry.get(def.id) || {}).items || []; const pool = items.filter(i => !dead.has(i.id)); if (pool.length) player.play(pick(pool), items); }, 'dice');
  dice.setAttribute('aria-label', `שידור אקראי מתוך ${def.title}`); dice.hidden = true; tools.append(dice);
  for (const [dir, label, d] of [[1, 'הקודמים', 'm9 6 6 6-6 6'], [-1, 'הבאים', 'm15 6-6 6 6 6']]) {
    const a = el('button', 'row-arrow row-scroll'); a.type = 'button'; a.setAttribute('aria-label', label); a.innerHTML = line(`<path d="${d}"/>`);
    a.addEventListener('click', () => sc.scrollBy({ left: dir * sc.clientWidth * 0.85, behavior: noMotion() ? 'auto' : 'smooth' }));
    tools.append(a);
  }
  const more = btn('row-more', 'לכל הרשימה', () => openList(def, (registry.get(def.id) || {}).items)); more.hidden = true; tools.append(more);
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
    emit('row', id, items);
  } catch {
    if (registry.get(id) !== rs) return;
    rs.failed = true; if (id === 'ctv' || id === 'cradio') updateHeroSub();
    sc.textContent = ''; sc.hidden = true;
    const note = el('p', 'row-note', 'הרשימה לא נטענה. בדקו את החיבור לאינטרנט.');
    note.append(btn('', 'לנסות שוב', () => { sc.hidden = false; sc.append(...skeletons(def.kind === 'tv' ? 'tv' : 'radio')); loadRow(id, registry); })); node.append(note);
  }
}
const refreshLocalRows = () => { for (const [id, rs] of rowState) if (rs.def.local) loadRow(id); };

/* ================= hero & quick countries ================= */
function updateHero() {
  const name = cName(state.cc);
  const h = $('#heroTitle'); h.textContent = name; h.classList.toggle('is-long', name.length > 9);
  $('#heroFlag').replaceChildren(flagNode(state.cc, 'fl fl-hero'));
  $('#topCountry').replaceChildren(flagNode(state.cc), el('span', '', name));
  document.title = `גלובוס חי – ${name}`;
  updateHeroSub(); renderQuick();
}
function updateHeroSub() {
  const sub = $('#heroSub'); const parts = []; let busy = false;
  const wait = label => { busy = true; const w = el('span', 'sub-wait'); w.append(el('i', 'sk-num'), label); return w; };
  const tvRow = rowState.get('ctv');
  if (tvRow && tvRow.items === null && !tvRow.failed) parts.push(wait(' ערוצי טלוויזיה'));
  else if (tvRow && tvRow.items && tvRow.items.length) parts.push(`${num(tvRow.items.length)} ערוצי טלוויזיה`);
  if (!state.radioCounts && !state.countsFailed) parts.push(wait(' תחנות רדיו'));
  else { const rc = state.radioCounts && state.radioCounts[state.cc]; if (rc) parts.push(`${num(rc)} תחנות רדיו`); }
  sub.setAttribute('aria-busy', busy);
  if (!parts.length) { sub.textContent = 'סובבו את הגלובוס ולחצו על מדינה'; return; }
  sub.textContent = '';
  parts.forEach((p, i) => { if (i) sub.append(' ו־'); sub.append(p); });
  sub.append(busy ? '' : ' בשידור חי');
}
function renderQuick() {
  const follow = store.get('lg.followC', []);
  const list = [...new Set([...follow, ...state.visited, ...QUICK])].filter(a => BY_A2[a]).slice(0, 22);
  $('#quick').replaceChildren(...list.map(a2 => {
    const b = btn('qchip' + (a2 === state.cc ? ' is-on' : ''), cName(a2), () => setCountry(a2)); b.prepend(flagNode(a2)); return b;
  }));
}
// requests that belong to the selected country; switching country cancels the ones still in the air
let countryCtl = new AbortController();
function setCountry(cc, { fly = true } = {}) {
  if (!BY_A2[cc]) return;
  const changed = cc !== state.cc;
  if (changed) { countryCtl.abort(); countryCtl = new AbortController(); }
  state.cc = cc; store.set('lg.cc', cc);
  state.visited = [cc, ...state.visited.filter(c => c !== cc)].slice(0, 8); store.set('lg.visited', state.visited);
  if (changed) renderRows(); // first, so the hero never reads the previous country's rows
  updateHero();
  if (changed) loadCountryDots(cc);
  if (fly) globe.flyTo(cc);
  globe.draw(); emit('country', cc);
}
radioApi('countrycodes?hidebroken=true').then(list => {
  state.radioCounts = {}; for (const c of list) state.radioCounts[(c.name || '').toUpperCase()] = c.stationcount;
  updateHeroSub(); globe.draw(); emit('counts');
}).catch(() => { state.countsFailed = true; updateHeroSub(); });

/* ================= globe (real implementation lives in js/globe.js) ================= */
const noop = () => {};
const globe = LG.globe = { draw: noop, flyTo: noop, flyToPoint: noop, idle: noop, spin: noop, zoomBy: noop, setDots: noop, addDots: noop, refresh: noop, reset: noop, roulette: noop, exportPng: noop, countryAt: () => null, center: () => [0, 0], nearestDot: () => null };
const geoOk = s => s.pos && isFinite(s.pos[0]) && isFinite(s.pos[1]) && (s.pos[0] || s.pos[1]);
async function loadDots() {
  if (!S.dots) return;
  try {
    const q = new URLSearchParams({ has_geo_info: 'true', hidebroken: 'true', is_https: 'true', order: 'clickcount', reverse: 'true', limit: S.saver ? 250 : 600 });
    globe.setDots(visible(cleanRadio(await radioApi('stations/search?' + q, 40000))).filter(geoOk));
    loadCountryDots(state.cc);
  } catch { /* globe simply stays without station lights */ }
}
async function loadCountryDots(cc) {
  if (!S.dots || S.saver) return;
  const sig = countryCtl.signal;
  try { const dots = visible(await radioSearch({ countrycode: cc, has_geo_info: 'true' }, 300, 0, '', sig)).filter(geoOk); if (!sig.aborted) globe.addDots(dots); } catch { /* optional */ }
}

/* ================= back-button aware layers ================= */
const nav = (() => {
  // every open layer owns one history entry; `depth` is how many of ours sit behind us, so we never step out of the app
  const stack = []; let skip = 0, pending = 0, depth = (history.state && history.state.lg) || 0; const waiters = [];
  addEventListener('popstate', e => {
    depth = (e.state && e.state.lg) || 0; pending = Math.max(0, pending - 1);
    if (skip) { skip--; const w = waiters.shift(); if (w) w(); return; }
    const top = stack.pop(); if (top) top.close();
  });
  const settle = () => new Promise(res => { waiters.push(res); setTimeout(res, 500); });
  const goBack = n => { n = Math.min(n, depth - pending); if (n <= 0) return Promise.resolve(); pending += n; skip++; history.go(-n); return settle(); };
  return {
    push(close) { const l = { close }; stack.push(l); depth++; history.pushState({ lg: depth }, ''); return l; },
    drop(l) { const i = stack.indexOf(l); if (i < 0) return Promise.resolve(); stack.splice(i, 1); return goBack(1); },
    dropMany(layers) { let n = 0; for (const l of layers) { const i = stack.indexOf(l); if (i >= 0) { stack.splice(i, 1); n++; } } return goBack(n); },
    get depth() { return stack.length; },
  };
})();
function syncLock() {
  const tv = $('#tv');
  const modal = !$('#overlay').hidden || !$('#now').hidden || !$('#sheet').hidden || (!tv.hidden && !tv.classList.contains('is-mini')) || document.body.classList.contains('mode-on');
  document.body.classList.toggle('locked', modal);
  for (const id of ['#home', '#top']) { const n = $(id); if (n) n.inert = modal; }
  const tb = $('#tabbar'); if (tb) tb.inert = modal && ($('#overlay').hidden || !$('#sheet').hidden || !$('#now').hidden); // tabs stay usable over list views
  $('#overlay').inert = !$('#sheet').hidden || !$('#now').hidden;
}

/* ================= player ================= */
const player = (() => {
  const audio = new Audio(); audio.preload = 'none';
  const video = $('#video');
  const bar = $('#bar'), tv = $('#tv');
  const medias = [];
  let hls = null, token = 0, queue = [], qi = -1, status = 'idle', watchdog = 0, autoSkips = 0, tvLayer = null, curAudio = audio, lastOpts = {}, prevItem = null;
  const api = { current: null, play, audioFor: null, get status() { return status; }, get queue() { return queue; }, get hls() { return hls; }, get prev() { return prevItem; }, audio, video, medias };
  audio.volume = video.volume = S.volume;

  let hlsLib;
  const loadHls = () => hlsLib || (hlsLib = new Promise((res, rej) => { const s = document.createElement('script'); s.src = 'vendor/hls.min.js'; s.onload = res; s.onerror = rej; document.head.append(s); }));
  const mediaOf = it => it.kind === 'tv' ? video : curAudio;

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
      const pb = $('#tvPlay'); pb.innerHTML = s === 'playing' || s === 'loading' ? ICON.pause : ICON.play; pb.setAttribute('aria-label', s === 'playing' || s === 'loading' ? 'השהה' : 'נגן');
      $('#tvBigPlay').hidden = s !== 'paused'; tv.classList.toggle('is-live', s === 'playing');
    }
    document.body.classList.toggle('is-playing', s === 'playing');
    if ('mediaSession' in navigator) navigator.mediaSession.playbackState = s === 'playing' ? 'playing' : s === 'paused' ? 'paused' : 'none';
    emit('status', s, it);
  }
  function teardown() {
    clearTimeout(watchdog);
    if (hls) { hls.destroy(); hls = null; }
    for (const m of medias) { m.pause(); m.removeAttribute('src'); m.load(); }
  }
  function showUi(it) {
    if (it.kind === 'tv') {
      bar.hidden = true; document.body.classList.remove('has-bar');
      if (!$('#now').hidden) nowView.close();
      if (tv.hidden) { tv.hidden = false; tv.classList.remove('is-mini'); tvLayer = nav.push(() => { tvLayer = null; closeTv(true); }); }
      $('#tvName').textContent = it.alias || it.name;
      $('#tvSub').replaceChildren(flagNode(it.cc), [cName(it.cc), TV_CAT[it.group]].filter(Boolean).join(' · '));
      tvLayout(true);
    } else {
      hideTv();
      bar.hidden = false; document.body.classList.add('has-bar');
      $('#barName').textContent = it.alias || it.name; $('#barArt').replaceChildren(artNode(it));
      nowView.fill();
    }
    if (S.accentDyn && S.accent !== 'custom') { const r = document.documentElement; r.style.setProperty('--accent', `hsl(${hash(it.name) % 360} 88% 70%)`); r.style.setProperty('--accent-ink', '#141414'); accentNow = getComputedStyle(r).getPropertyValue('--accent').trim(); }
    syncLock(); syncFavButtons(); markCards(); globe.draw();
  }
  function prime(it, list) { api.current = it; queue = list && list.length ? list : [it]; qi = queue.findIndex(q => q.id === it.id); curAudio = audio; showUi(it); setStatus('paused', 'לחצו על נגן כדי להמשיך'); }

  async function play(it, list, opts = {}) {
    const my = ++token; if (!opts.auto) autoSkips = 0;
    teardown();
    if (api.current && api.current.id !== it.id) prevItem = api.current;
    api.current = it; lastOpts = opts; queue = list && list.length ? list : [it]; qi = queue.findIndex(q => q.id === it.id);
    curAudio = (it.kind === 'radio' && api.audioFor && api.audioFor(it, opts)) || audio;
    const media = mediaOf(it);
    showUi(it); setStatus('loading'); emit('play', it, opts);
    if ('mediaSession' in navigator && window.MediaMetadata) {
      navigator.mediaSession.metadata = new MediaMetadata({ title: it.alias || it.name, artist: cName(it.cc) || 'גלובוס חי', album: 'גלובוס חי', artwork: it.logo ? [{ src: it.logo }] : [{ src: 'icon-512.png', sizes: '512x512', type: 'image/png' }] });
    }
    watchdog = setTimeout(() => { if (my === token && status === 'loading') fail(my); }, 20000);
    try {
      if (it.hls || /\.m3u8(\?|$)/i.test(it.url)) {
        await loadHls().catch(() => {});
        if (my !== token) return;
        if (window.Hls && Hls.isSupported()) {
          hls = new Hls({ maxBufferLength: 20, capLevelToPlayerSize: !!S.saver });
          hls.on(Hls.Events.ERROR, (_, d) => { if (d.fatal) fail(my); });
          hls.on(Hls.Events.MANIFEST_PARSED, () => emit('hls', hls, it));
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
    if (hls) { hls.destroy(); hls = null; }
    for (const h of hooks.fail) if (h(it, lastOpts, queue)) return; // a module took over: retry, alternate source…
    giveUp(it, my);
  }
  function giveUp(it, my = token) {
    if (my !== token || !api.current || api.current.id !== it.id) return;
    dead.add(it.id); markDead(it.id); emit('fail', it);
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
      autoSkips = 0; if (!api.current.ghost) { addRecent(api.current); loadRow('recent'); } emit('started', api.current);
      if (api.current.uuid) radioApi('url/' + api.current.uuid).catch(() => {}); // counts the listen for the open directory
    }
  }
  function wire(m) {
    medias.push(m);
    m.addEventListener('playing', () => onPlaying(m));
    m.addEventListener('waiting', () => { if (status === 'playing' && api.current && api.current.kind === 'radio') $('#barStatus').textContent = 'טוען…'; });
    m.addEventListener('pause', () => { if (status === 'playing' && api.current && m === mediaOf(api.current)) setStatus('paused'); });
    m.addEventListener('error', () => { if (m.getAttribute('src') && api.current && m === mediaOf(api.current)) fail(token); });
    m.addEventListener('ended', () => { if (api.current && m === mediaOf(api.current) && status === 'playing') emit('dropped', api.current); });
  }
  wire(audio); wire(video);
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
    tv.hidden = true; tv.classList.remove('is-mini', 'is-tall'); $('#tvList').hidden = true;
    if (document.fullscreenElement) document.exitFullscreen().catch(() => {});
    if (document.pictureInPictureElement) document.exitPictureInPicture().catch(() => {});
    if (tvLayer) { nav.drop(tvLayer); tvLayer = null; }
    syncLock(); emit('tv:close');
  }
  function closeTv(fromPop) {
    if (tv.hidden) return;
    if (fromPop) tvLayer = null;
    if (api.current && api.current.kind === 'tv') { token++; teardown(); api.current = null; status = 'idle'; document.body.classList.remove('is-playing'); markCards(); emit('status', 'idle', null); }
    hideTv();
  }
  function stop() { token++; teardown(); api.current = null; status = 'idle'; bar.hidden = true; document.body.classList.remove('has-bar', 'is-playing'); hideTv(); if (!$('#now').hidden) nowView.close(); markCards(); emit('status', 'idle', null); globe.draw(); }
  function setMini(on) {
    if (tv.hidden) return;
    tv.classList.toggle('is-mini', on); $('#tvList').hidden = true; tvLayout();
    if (on && tvLayer) { nav.drop(tvLayer); tvLayer = null; }
    if (!on && !tvLayer) tvLayer = nav.push(() => { tvLayer = null; closeTv(true); });
    syncLock(); emit('tv:mini', on);
  }
  /* Channel list. On an upright phone the player is laid out like a TV app: picture on top at 16:9, channel details and
     the list under it, always open. Sideways, on wide screens and in full screen the picture fills the window and the list is a drawer. */
  const tallMq = matchMedia('(orientation: portrait) and (max-width: 900px)');
  const tvTall = () => tallMq.matches && !tv.hidden && !tv.classList.contains('is-mini') && !document.fullscreenElement;
  let listFor = null;
  function tvListFill() {
    const box = $('#tvList');
    if (listFor !== queue || !box.firstChild) {
      listFor = queue;
      const input = el('input', 'field tv-list-q'); input.type = 'search'; input.placeholder = 'חיפוש ערוץ'; input.setAttribute('aria-label', 'חיפוש ערוץ ברשימה'); const items = el('div');
      box._paint = () => { const q = input.value.trim(); const rows = queue.map((q2, i) => [q2, i]).filter(([q2]) => !q || LGS.scoreItem(q2, q) || q2.name.toLowerCase().includes(q.toLowerCase())).slice(0, 400);
        items.replaceChildren(...rows.map(([q2, i]) => { const b = btn('tv-list-item' + (api.current && q2.id === api.current.id ? ' is-on' : '') + (dead.has(q2.id) ? ' is-dead' : ''), null, () => play(q2, queue)); b.append(el('small', '', String(i + 1)), el('span', '', q2.alias || q2.name)); if (q2.quality) b.append(el('em', '', q2.quality)); return b; }));
        if (!rows.length) items.append(el('p', 'empty', 'אין ערוץ כזה ברשימה')); };
      input.addEventListener('input', box._paint); box.replaceChildren(input, items);
    }
    box._paint(); const on = $('.is-on', box); if (on) { const top = on.offsetTop - box.clientHeight / 2; box.scrollTop = Math.max(0, top); }
  }
  function tvInfoFill() {
    const it = api.current; if (!it || it.kind !== 'tv') return;
    const meta = el('small'); meta.append(flagNode(it.cc), [cName(it.cc), TV_CAT[it.group], it.quality, it.geo ? 'מוגבל לפי אזור' : ''].filter(Boolean).join(' · '));
    const pos = el('small', 'tv-info-pos', queue.length > 1 ? `ערוץ ${num(qi + 1)} מתוך ${num(queue.length)}` : '');
    $('#tvInfo').replaceChildren(el('strong', '', it.alias || it.name), meta, pos);
  }
  function tvLayout(fresh) {
    if (tv.hidden) return;
    const tall = tvTall(), was = tv.classList.contains('is-tall'); tv.classList.toggle('is-tall', tall);
    if (tall) { tvInfoFill(); tvListFill(); $('#tvList').hidden = false; tv.classList.remove('is-idle'); }
    else if (was || fresh) $('#tvList').hidden = true;
  }
  tallMq.addEventListener('change', () => tvLayout()); document.addEventListener('fullscreenchange', () => tvLayout());
  function tvListToggle() {
    const box = $('#tvList'); if (tv.classList.contains('is-tall')) { $('.tv-list-q', box)?.focus(); return; }
    if (!box.hidden) { box.hidden = true; return; }
    tvListFill(); box.hidden = false; tvListFill();
  }
  function setVolume(v, quiet) { v = Math.max(0, Math.min(1, v)); for (const m of medias) { m.volume = v; m.muted = false; } S.volume = v; if (!quiet) saveSettings(); $('#volume').value = v; emit('volume', v); }
  function mute(force) { const m = force === undefined ? !audio.muted : force; for (const x of medias) x.muted = m; emit('mute', m); return m; }
  on('mute', m => { const b = $('#tvMute'); b.innerHTML = m ? ICON.mute : ICON.volume; b.setAttribute('aria-label', m ? 'ביטול השתקה' : 'השתקה'); b.classList.toggle('is-on', m); });
  on('volume', v => { const b = $('#tvMute'); b.innerHTML = ICON.volume; b.setAttribute('aria-label', 'השתקה'); b.classList.remove('is-on'); $('#tvVol').value = v; });
  $('#tvVol').value = S.volume; $('#tvVol').addEventListener('input', e => setVolume(+e.target.value));

  $('#barPlay').addEventListener('click', toggle); $('#nowPlay').addEventListener('click', toggle);
  $('#barNext').addEventListener('click', () => step(1)); $('#nowNext').addEventListener('click', () => step(1)); $('#nowPrev').addEventListener('click', () => step(-1));
  for (const id of ['#barFav', '#tvFav', '#nowFav']) $(id).addEventListener('click', () => api.current && toggleFav(api.current));
  $('#tvClose').addEventListener('click', () => closeTv()); $('#tvMiniClose').addEventListener('click', () => closeTv());
  $('#tvNext').addEventListener('click', () => step(1)); $('#tvPrev').addEventListener('click', () => step(-1)); $('#tvNextBtn').addEventListener('click', () => step(1));
  $('#tvListBtn').addEventListener('click', tvListToggle);
  $('#tvPlay').addEventListener('click', toggle); $('#tvBigPlay').addEventListener('click', toggle); $('#tvMute').addEventListener('click', () => mute());
  $('#tvLive').addEventListener('click', () => { if (status !== 'playing') toggle(); else if (LG.tvx) LG.tvx.goLive(); });
  $('#tvMini').addEventListener('click', () => setMini(true)); $('#tvMiniOpen').addEventListener('click', () => setMini(false));
  $('#tvMore').addEventListener('click', () => api.current && sheet.open(api.current.name, hooks.tvMenu.flatMap(h => h(api.current) || [])));
  $('#tvFull').addEventListener('click', () => {
    if (document.fullscreenElement) document.exitFullscreen();
    else if (tv.requestFullscreen) { const turn = tallMq.matches; tv.requestFullscreen().then(() => { if (turn && screen.orientation && screen.orientation.lock) screen.orientation.lock('landscape').catch(() => {}); }).catch(() => {}); } // from an upright phone, one tap gives a full sideways picture
    else if (video.webkitEnterFullscreen) video.webkitEnterFullscreen();
  });
  if (document.pictureInPictureEnabled) $('#tvPip').addEventListener('click', () => { (document.pictureInPictureElement ? document.exitPictureInPicture() : video.requestPictureInPicture()).catch(() => toast('תמונה בתוך תמונה לא זמינה לשידור הזה')); });
  else $('#tvPip').hidden = true;
  $('#volume').value = S.volume; $('#volume').addEventListener('input', e => setVolume(+e.target.value));
  if ('mediaSession' in navigator) {
    const set = (a, f) => { try { navigator.mediaSession.setActionHandler(a, f); } catch { /* unsupported action */ } };
    set('play', toggle); set('pause', toggle); set('nexttrack', () => step(1)); set('previoustrack', () => step(-1)); set('stop', stop);
  }
  Object.assign(api, { closeTv, step, toggle, pause, stop, prime, giveUp, setStatus, setMini, setVolume, mute, wire, mediaOf, replay: opts => api.current && play(api.current, queue, opts), tvFull: () => $('#tvFull').click() });
  return api;
})();

function syncFavButtons() {
  const it = player.current; const fav = !!it && isFav(it);
  for (const b of [$('#barFav'), $('#tvFav')]) { b.innerHTML = fav ? ICON.starOn : ICON.star; b.classList.toggle('is-fav', fav); b.setAttribute('aria-label', fav ? 'הסרה מהמועדפים' : 'הוספה למועדפים'); }
  const n = $('#nowFav'); n.innerHTML = (fav ? ICON.starOn : ICON.star) + `<span>${fav ? 'במועדפים' : 'למועדפים'}</span>`; n.classList.toggle('is-fav', fav);
}

/* ================= sleep timer ================= */
function sleepLabel() { if (!state.sleepUntil) return ''; const m = Math.max(1, Math.ceil((state.sleepUntil - Date.now()) / 60000)); return `כיבוי בעוד ${m} ד׳`; }
function syncSleep() { $('#nowSleep').innerHTML = ICON.moon + `<span>${sleepLabel() || 'טיימר שינה'}</span>`; $('#nowSleep').classList.toggle('is-fav', !!state.sleepUntil); }
function setSleep(mins) {
  state.sleepUntil = mins ? Date.now() + mins * 60000 : 0;
  toast(mins ? `הניגון ייעצר בעוד ${Math.round(mins)} דקות` : 'טיימר השינה בוטל'); syncSleep(); emit('sleep', state.sleepUntil);
}
setInterval(() => {
  if (!state.sleepUntil) return;
  if (Date.now() >= state.sleepUntil) { state.sleepUntil = 0; player.pause(); toast('טיימר השינה עצר את הניגון'); emit('sleep', 0); }
  syncSleep();
}, 5000);
function sleepSheet() {
  const acts = [15, 30, 45, 60, 90, 120].map(m => ({ icon: 'moon', label: `בעוד ${m} דקות`, run: () => setSleep(m) }));
  acts.push({ icon: 'clock', label: 'עד סוף השעה', run: () => { const d = new Date(); setSleep(60 - d.getMinutes() - d.getSeconds() / 60); } });
  acts.push({ icon: 'edit', label: 'מספר דקות אחר…', run: async () => { const v = await ask('בעוד כמה דקות לעצור?', { type: 'number', placeholder: 'למשל 25' }); if (+v > 0) setSleep(Math.min(+v, 720)); } });
  if (state.sleepUntil) acts.unshift({ icon: 'x', label: 'ביטול הטיימר', run: () => setSleep(0) });
  sheet.open('עצירת הניגון', acts);
}

/* ================= action sheet, prompts, toast ================= */
const sheet = (() => {
  const root = $('#sheet'); let layer = null, onClose = null;
  function close(fromPop) {
    if (root.hidden) return Promise.resolve();
    root.hidden = true; syncLock(); const l = layer; layer = null; const oc = onClose; onClose = null; if (oc) oc();
    return fromPop || !l ? Promise.resolve() : nav.drop(l);
  }
  function open(title, actions, opts = {}) {
    if (onClose) { const oc = onClose; onClose = null; oc(); }
    $('#sheetTitle').textContent = title; onClose = opts.onClose || null;
    const nodes = (actions || []).filter(Boolean).map(a => {
      const b = el(a.href ? 'a' : 'button', 'sheet-item' + (a.on ? ' is-on' : '') + (a.danger ? ' is-danger' : '')); if (a.href) { b.href = a.href; b.target = '_blank'; b.rel = 'noopener'; } else b.type = 'button';
      b.innerHTML = ICON[a.icon] || '<svg></svg>'; b.append(el('span', '', a.label)); if (a.hint) b.append(el('small', '', a.hint));
      b.addEventListener('click', async () => { const oc = onClose; onClose = null; await close(); if (a.run) a.run(); if (oc) oc(); });
      return b;
    });
    $('#sheetBody').replaceChildren(...(opts.node ? [opts.node] : []), ...nodes);
    if (root.hidden) { root.hidden = false; layer = nav.push(() => { layer = null; close(true); }); }
    syncLock();
  }
  $('#sheetBackdrop').addEventListener('click', () => close());
  return { open, close, get isOpen() { return !root.hidden; } };
})();
function ask(title, { value = '', placeholder = '', type = 'text', ok = 'אישור' } = {}) {
  return new Promise(res => {
    const f = el('form', 'sheet-form'); const i = el('input', 'field'); i.type = type; i.value = value; i.placeholder = placeholder; if (type === 'url') i.dir = 'ltr';
    const b = el('button', 'btn btn-primary', ok); b.type = 'submit'; f.append(i, b); let done = false;
    f.addEventListener('submit', async e => { e.preventDefault(); done = true; const v = i.value.trim(); await sheet.close(); res(v || null); });
    sheet.open(title, [], { node: f, onClose: () => { if (!done) res(null); } });
    setTimeout(() => i.focus(), 60);
  });
}
function confirmSheet(title, yes = 'אישור', danger = true) {
  return new Promise(res => {
    let done = false;
    sheet.open(title, [{ icon: danger ? 'trash' : 'check', label: yes, danger, run: () => { done = true; res(true); } }, { icon: 'x', label: 'ביטול', run: () => { done = true; res(false); } }], { onClose: () => { if (!done) res(false); } });
  });
}
let toastT;
function toast(msg, act) {
  const t = $('#toast'); t.replaceChildren(el('span', '', msg));
  if (act) t.append(btn('toast-act', act.label, () => { t.hidden = true; act.run(); }));
  t.hidden = false; clearTimeout(toastT); toastT = setTimeout(() => { t.hidden = true; }, act ? 6500 : 3200);
}

function shareUrl(it) {
  const u = new URL(location.origin + location.pathname);
  if (it.kind === 'radio' && it.uuid) u.searchParams.set('s', it.uuid);
  else if (it.kind === 'tv' && it.ch && it.cc) { u.searchParams.set('t', it.ch); u.searchParams.set('c', it.cc); }
  else { u.searchParams.set('u', it.url); u.searchParams.set('n', it.name); u.searchParams.set('k', it.kind); }
  return u.href;
}
function shareLink(url, title, text) {
  if (navigator.share) navigator.share({ title, text, url }).catch(() => {});
  else if (navigator.clipboard) navigator.clipboard.writeText(url).then(() => toast('הקישור הועתק'), () => toast(url));
  else toast(url);
}
const shareItem = it => shareLink(shareUrl(it), it.name, `${it.name} בשידור חי בגלובוס חי`);
function similarDef(it) {
  if (it.kind === 'radio') { const t = (it.tags || []).find(x => TAGS[x]) || (it.tags || [])[0]; return t ? defFrom({ k: 'tag', v: t, title: `עוד ${TAGS[t] || t}` }) : defFrom({ k: 'cr', v: it.cc }); }
  return it.group ? defFrom({ k: 'cat', v: it.group }) : null;
}
function itemSheet(it, list) {
  const sim = similarDef(it);
  sheet.open(it.alias || it.name, [
    { icon: 'play', label: 'ניגון', run: () => player.play(it, list) },
    { icon: isFav(it) ? 'starOn' : 'star', label: isFav(it) ? 'הסרה מהמועדפים' : 'הוספה למועדפים', run: () => toggleFav(it) },
    ...hooks.actions.flatMap(h => h(it, list) || []),
    { icon: 'share', label: 'שיתוף קישור', run: () => shareItem(it) },
    sim && { icon: 'similar', label: sim.title, run: () => openList(sim) },
    it.cc && BY_A2[it.cc] && { icon: 'globe', label: `מעבר אל ${cName(it.cc)}`, run: async () => { await overlay.closeAll(); nowView.close(); setCountry(it.cc); scrollTo({ top: 0 }); } },
    it.home && { icon: 'link', label: 'אתר התחנה', href: it.home },
    it.custom ? { icon: 'trash', label: 'מחיקת התחנה שהוספתי', danger: true, run: () => { state.custom = state.custom.filter(c => c.id !== it.id); store.set('lg.custom', state.custom); refreshLocalRows(); toast('התחנה נמחקה'); } }
      : { icon: 'hide', label: 'הסתרה מהרשימות', run: () => hideItem(it) },
  ]);
}

/* ================= expanded radio player ================= */
const nowView = (() => {
  const root = $('#now'); let layer = null; const reg = new Map();
  function fill() {
    const it = player.current; if (!it || it.kind !== 'radio') return;
    $('#nowArt').replaceChildren(artNode(it)); $('#nowName').textContent = it.alias || it.name; root.style.setProperty('--h', hash(it.name) % 360);
    $('#nowSub').replaceChildren(flagNode(it.cc), [cName(it.cc) || (it.custom ? 'תחנה שהוספתי' : ''), it.codec && it.bitrate ? `${it.codec} ${it.bitrate}kbps` : it.codec || ''].filter(Boolean).join('  ·  '));
    $('#nowTags').replaceChildren(...(it.tags || []).filter(t => TAGS[t] || !/\d+\s?k(bps)?$|^(aac|mp3|ogg|hls|fm|am)$|stations$|^.{1,2}$/.test(t)).sort((a, b) => !!TAGS[b] - !!TAGS[a]).slice(0, 6).map(t => btn('tag', TAGS[t] || t, () => openDesc({ k: 'tag', v: t }))));
    syncSleep(); emit('now', it);
    if (!root.hidden) similar();
  }
  function similar() {
    const it = player.current; const box = $('#nowSimilar'); if (!it) return;
    if (box.dataset.for === it.id) return; box.dataset.for = it.id; box.textContent = ''; reg.clear();
    const def = similarDef(it); if (!def) return;
    def.id = 'now-sim'; def.title = 'תחנות דומות'; box.append(buildRow(def, reg).node); loadRow('now-sim', reg);
  }
  function open() { if (!player.current || player.current.kind !== 'radio' || !root.hidden) return; root.hidden = false; layer = nav.push(() => { layer = null; close(true); }); syncLock(); fill(); similar(); emit('now:open'); }
  function close(fromPop) { if (root.hidden) return Promise.resolve(); root.hidden = true; syncLock(); const l = layer; layer = null; emit('now:close'); return fromPop || !l ? Promise.resolve() : nav.drop(l); }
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
    root.classList.remove('is-in'); void root.offsetWidth; root.classList.add('is-in');
  }
  function paint(v) {
    if (obs) { obs.disconnect(); obs = null; }
    const t = v.tools ? v.tools() : []; tools.replaceChildren(...t); tools.hidden = !t.length; edgeFade(tools);
    body.textContent = ''; v.render(body, v.q || '');
  }
  async function open(v) {
    if (nowView.isOpen) await nowView.close();
    if (top()) top().scroll = body.scrollTop;
    v.q = v.q || ''; v.layer = nav.push(() => back(true)); stack.push(v);
    root.hidden = false; syncLock(); show(v);
    if (v.focus) input.focus();
    return v;
  }
  function back(fromPop) {
    const v = stack.pop(); if (!v) return Promise.resolve();
    if (v.onClose) v.onClose();
    const p = fromPop ? Promise.resolve() : nav.drop(v.layer);
    if (top()) show(top()); else { root.hidden = true; if (obs) obs.disconnect(); syncLock(); }
    return p;
  }
  function closeAll() {
    if (!stack.length) return Promise.resolve();
    for (const v of stack) if (v.onClose) v.onClose();
    const layers = stack.map(v => v.layer); stack.length = 0; root.hidden = true; if (obs) obs.disconnect(); syncLock();
    return nav.dropMany(layers);
  }
  input.addEventListener('input', debounce(() => { const v = top(); if (!v) return; v.q = input.value.trim(); paint(v); }, 220));
  $('#overlayBack').addEventListener('click', () => back());
  function grid(container, items, kind, onEnd) {
    const g = el('div', `grid ${kind} is-${S.listView}`); const sentinel = el('div', 'sentinel'); container.append(g, sentinel);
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
  return { open, back, closeAll, grid, top, input, refresh(v) { if (top() === v) paint(v); }, get isOpen() { return !root.hidden; } };
})();
const page = (title, render, opts = {}) => overlay.open({ title, render, ...opts });

const seg = (options, value, onPick) => {
  const box = el('div', 'seg');
  for (const [val, label] of options) box.append(btn(val === value ? 'is-on' : '', label, () => onPick(val)));
  return box;
};
const selectNode = (options, value, onPick, label) => {
  const s = el('select', 'select'); s.setAttribute('aria-label', label);
  for (const [val, text] of options) { const o = el('option', '', text); o.value = val; if (val === value) o.selected = true; s.append(o); }
  s.addEventListener('change', () => onPick(s.value)); return s;
};

// a row that scrolls sideways fades at the edge where more is waiting, so a cut-off filter reads as "there is more"
function edgeFade(node) {
  const upd = () => { const max = node.scrollWidth - node.clientWidth, x = Math.abs(node.scrollLeft); node.classList.toggle('fade-end', max - x > 4); node.classList.toggle('fade-start', x > 4); };
  if (!node._fade) { node._fade = upd; node.addEventListener('scroll', upd, { passive: true }); if (window.ResizeObserver) new ResizeObserver(upd).observe(node); }
  requestAnimationFrame(upd);
}
// an empty screen invites the next step instead of leaving a blank page
function emptyNote(text, label, run, icon) { const box = el('div', 'empty-cta'); box.append(el('p', '', text)); if (label) box.append(btn('btn btn-primary', label, run, icon)); return box; }

/* one list view for every "see all" */
function openList(def, seed) {
  const variants = def.variants || [def];
  const st = { vi: 0, sort: '', group: '', flt: '', items: null, off: 0, more: false, error: false };
  const cur = () => variants[st.vi];
  const kind = () => cur().kind === 'tv' ? 'tv' : 'radio';
  const shownItems = q => {
    let l = st.items || [];
    if (st.group) l = l.filter(i => (i.kind === 'tv' ? i.group : i.region) === st.group);
    if (st.flt === 'hq') l = l.filter(i => i.bitrate >= 192); else if (st.flt === 'logo') l = l.filter(i => i.logo || (logoMap && logoMap[i.ch]));
    else if (st.flt === 'hd') l = l.filter(i => qNum(i.quality) >= 720); else if (st.flt === 'open') l = l.filter(i => !i.geo);
    else if (st.flt) l = l.filter(i => (i.codec || '').toUpperCase().includes(st.flt));
    if (q) l = LGS.norm(q).length >= 2 ? LGS.matchList(l, q) : l.filter(i => i.name.toLowerCase().includes(q.toLowerCase()));
    return l === st.items ? st.items.slice() : l;
  };
  const view = {
    title: def.title, placeholder: 'סינון לפי שם', def,
    tools() {
      const v = cur(); const t = []; const again = () => overlay.refresh(view);
      if (variants.length > 1) t.push(seg(variants.map((x, i) => [i, x.label]), st.vi, i => { st.vi = i; st.sort = ''; st.group = ''; st.flt = ''; fetchList(); }));
      if (v.sorts === 'radio') t.push(selectNode([['', 'הכי מושמעות'], ['votes', 'הכי אהובות'], ['trend', 'במגמת עלייה'], ['bitrate', 'איכות שמע'], ['name', 'לפי א-ב'], ['random', 'סדר אקראי']], st.sort, s => { st.sort = s; fetchList(); }, 'מיון'));
      if (v.sorts === 'tv') t.push(selectNode([['', 'מומלצים תחילה'], ['name', 'לפי א-ב'], ['quality', 'איכות תמונה'], ['random', 'סדר אקראי']], st.sort, s => { st.sort = s; fetchList(); }, 'מיון'));
      const groups = [...new Set((st.items || []).map(i => i.kind === 'tv' ? i.group : i.region).filter(Boolean))];
      if (groups.length > 1 && groups.length < 80) t.push(selectNode([['', kind() === 'tv' ? 'כל הקטגוריות' : 'כל האזורים'], ...groups.map(g => [g, TV_CAT[g] || g]).sort((a, b) => a[1].localeCompare(b[1], 'he'))], st.group, g => { st.group = g; again(); }, 'קבוצה'));
      if (st.items && v.kind !== 'mixed') t.push(selectNode(kind() === 'tv' ? [['', 'כל הערוצים'], ['hd', 'HD ומעלה'], ['open', 'בלי הגבלת אזור'], ['logo', 'עם לוגו']] : [['', 'כל התחנות'], ['hq', 'איכות גבוהה'], ['logo', 'עם לוגו'], ['MP3', 'MP3'], ['AAC', 'AAC']], st.flt, f => { st.flt = f; again(); }, 'סינון'));
      t.push(seg([['grid', 'כרטיסים'], ['list', 'רשימה'], ['large', 'גדול']], S.listView, m => { S.listView = m; saveSettings(); again(); }));
      if (st.items && st.items.length > 2) t.push(btn('tool-btn', 'אקראי', () => { const pool = shownItems(view.q).filter(i => !dead.has(i.id)); if (pool.length) player.play(pick(pool), pool); }, 'dice'));
      for (const h of hooks.listTools) t.push(...(h({ def: v, root: def, items: () => shownItems(view.q), view }) || []));
      if (st.items) t.push(el('span', 'tool-count', `${num(shownItems(view.q).length)}${st.more ? '+' : ''} פריטים`));
      return t;
    },
    render(body, q) {
      if (st.error) { const p = el('p', 'empty', 'הרשימה לא נטענה. בדקו את החיבור לאינטרנט. '); p.append(btn('link-btn', 'לנסות שוב', fetchList)); body.append(p); return; }
      if (!st.items) { const g = el('div', 'grid ' + kind()); g.append(...skeletons(kind(), 12)); body.append(g); return; }
      const list = shownItems(q);
      if (!list.length) { body.append(el('p', 'empty', q ? `אין ברשימה הזו תוצאה ל"${q}".` : (def.emptyMsg || 'הרשימה הזו ריקה כרגע.'))); return; }
      const v = cur();
      overlay.grid(body, list, kind(), q || st.group || st.flt || !v.paged || !st.more ? null : async () => {
        const next = await v.load(st.off, st.sort); st.off += next.raw || next.length; st.more = !!next.more;
        const have = new Set(st.items.map(i => i.id)); const keys = new Set(st.items.flatMap(i => i.dk || []));
        const fresh = visible(next).filter(i => !have.has(i.id) && !(i.dk || []).some(k => keys.has(k)));
        st.items.push(...fresh); list.push(...fresh);
        return st.more || fresh.length > 0;
      });
    },
  };
  async function fetchList() {
    st.items = null; st.error = false; overlay.refresh(view);
    try { const got = await cur().load(0, st.sort); st.items = visible(got); st.off = got.raw || got.length; st.more = !!got.more; }
    catch { st.error = true; }
    overlay.refresh(view);
  }
  view.reload = fetchList;
  if (seed && seed.length && variants.length === 1) { st.items = seed.slice(); st.off = seed.raw || seed.length; st.more = !!seed.more; }
  overlay.open(view);
  if (!st.items) fetchList();
  return view;
}

function countryBtn(a2, onPick, detail) {
  const b = el('button', 'country'); b.type = 'button';
  b.append(flagNode(a2, 'fl fl-lg'), el('span', 'c-name', cName(a2)));
  const n = state.radioCounts && state.radioCounts[a2];
  if (detail) { // search results spell out both numbers, so "139" is never mistaken for everything the country has
    const sm = el('small', 'c-detail'); const paint = tv => { sm.textContent = [n ? `${num(n)} תחנות רדיו` : '', tv ? `${num(tv)} ערוצי טלוויזיה` : ''].filter(Boolean).join(' · '); };
    paint(0); b.append(sm); b.classList.add('has-detail');
    tvCountry(a2).then(l => { const tv = visible(l).length; paint(tv); if (!n && !tv) sm.textContent = 'אין שידורים פתוחים'; }, () => {});
  } else if (n) { const sm = el('small', '', num(n)); sm.title = 'תחנות רדיו'; b.append(sm); }
  b.addEventListener('click', onPick ? () => onPick(a2) : async () => { await overlay.closeAll(); setCountry(a2); scrollTo({ top: 0, behavior: noMotion() ? 'auto' : 'smooth' }); });
  return b;
}
const matchCountry = (c, q) => { const n = LGS.norm(q); return (n.length >= 2 && (LGS.norm(c.he).includes(n) || LGS.norm(c.en).includes(n))) || c.he.includes(q) || c.a2 === q.toUpperCase(); };
function openCountries(cont = '', onPick, title = 'בחירת מדינה') {
  const st = { cont };
  const all = Object.values(BY_A2).filter(c => c.cont !== 'AN').sort((a, b) => a.he.localeCompare(b.he, 'he'));
  const view = {
    title, placeholder: 'שם המדינה, גם באנגלית',
    tools: () => [seg([['', 'הכול'], ...CONTINENTS], st.cont, c => { st.cont = c; overlay.refresh(view); })],
    render(body, q) {
      const list = all.filter(c => (!st.cont || c.cont === st.cont) && (!q || matchCountry(c, q)));
      if (!list.length) { body.append(el('p', 'empty', `לא מצאנו מדינה בשם "${q}".`)); return; }
      const wrap = el('div', 'countries'); list.forEach(c => wrap.append(countryBtn(c.a2, onPick && (async a2 => { await overlay.back(); onPick(a2); })))); body.append(wrap);
    },
  };
  overlay.open(view);
}

/* ================= browse hub ================= */
function tile(label, onClick, sub, icon) {
  const b = el('button', 'tile'); b.type = 'button'; b.style.setProperty('--h', hash(label) % 360);
  if (icon) { const i = el('span', 'tile-icon'); i.innerHTML = ICON[icon] || ''; b.append(i); }
  b.append(el('span', 'tile-name', label)); if (sub) b.append(el('span', 'tile-sub', sub));
  b.addEventListener('click', onClick); return b;
}
function openBrowse() {
  page('גלו', body => {
    const section = (title, tiles) => { const g = el('div', 'tiles'); g.append(...tiles); body.append(el('h3', 'group-title', title), g); return g; };
    section('מבט מהיר', [
      tile('מאזינים עכשיו', () => openList({ id: 'b', kind: 'radio', title: 'מאזינים להן ממש עכשיו', load: async () => cleanRadio(await radioApi('stations/lastclick/200?hidebroken=true')) })),
      tile('הכי מושמעות', () => openList({ id: 'b', kind: 'radio', title: 'התחנות הכי מושמעות בעולם', ...radioLoader({}) })),
      tile('חדשות במאגר', () => openList({ id: 'b', kind: 'radio', title: 'תחנות שנוספו או עודכנו לאחרונה', load: async () => cleanRadio(await radioApi('stations/lastchange/200?hidebroken=true')) })),
      tile('איכות גבוהה', () => openList({ id: 'b', kind: 'radio', title: 'רדיו באיכות גבוהה', ...radioLoader({ bitrateMin: 256 }) })),
      tile('כל ערוצי הטלוויזיה', () => openList({ id: 'b', kind: 'tv', title: 'כל ערוצי הטלוויזיה', ...tvLoader('index.m3u') })),
    ]);
    for (const h of hooks.browse) h({ body, section, tile });
    section("ז'אנרים של רדיו", BROWSE_TAGS.map(t => tile(TAGS[t] || t, () => openDesc({ k: 'tag', v: t }))));
    section('קטגוריות טלוויזיה', Object.entries(TV_CAT).map(([c, name]) => tile(name, () => openDesc({ k: 'cat', v: c }))));
    section('לפי שפה', LANGS.map(([code, , he]) => tile(he, () => openList({ id: 'b', title: 'שידורים ב' + he, variants: [{ label: 'רדיו', ...defFrom({ k: 'langr', v: code }) }, { label: 'טלוויזיה', ...defFrom({ k: 'langt', v: code }) }] }))));
    section('לפי פורמט שמע', ['MP3', 'AAC', 'AAC+', 'OGG', 'FLAC'].map(c => tile(c, () => openDesc({ k: 'codec', v: c }))));
    section('לפי יבשת', CONTINENTS.map(([c, name]) => tile(name, () => openCountries(c), `${Object.values(BY_A2).filter(x => x.cont === c).length} מדינות`)));
  });
}

/* ================= search (js/discover.js upgrades it) ================= */
/* Search. Three layers find a station (js/search.js): the Hebrew dictionary in aliases.js, matching that ignores
   quotes, hyphens, spaces and final letters, and a Hebrew-to-Latin sound match as a last resort. */
async function searchFind(q, extra = {}) {
  const want = k => !extra.kind || extra.kind === k; const rf = extra.radio || {};
  const passR = it => (!rf.countrycode || it.cc === rf.countrycode) && (!rf.bitrateMin || it.bitrate >= +rf.bitrateMin) && (!rf.language || (it.lang || '').toLowerCase().includes(String(rf.language).toLowerCase()));
  const passT = it => (!extra.cc || it.cc === extra.cc) && (!extra.cat || it.group === extra.cat);
  const soft = p => p.then(v => v, () => null);
  const hits = LGS.aliasFind(q).filter(a => want(a.kind) && (a.kind === 'tv' ? !extra.cc || a.cc === extra.cc : !rf.countrycode || a.cc === rf.countrycode)).slice(0, 8);
  const latin = LGS.aliasQueries(q); // "בי בי סי" also searches "BBC"
  const needIL = LGS.isHe(q) || hits.length > 0;
  const pools = [...new Set([...(needIL ? ['IL'] : []), ...hits.map(a => a.cc), rf.countrycode || state.cc])].filter(c => BY_A2[c]);
  const [radioPools, tvPools, apiLists, tvIndex] = await Promise.all([
    want('radio') ? Promise.all(pools.map(c => soft(radioPool(c)))) : [],
    want('tv') ? Promise.all(pools.map(c => soft(tvCountry(c)))) : [],
    want('radio') ? Promise.all([q, ...latin].map(t => soft(radioSearch({ name: t, ...rf }, 80)))) : [],
    want('tv') ? soft(tvList('index.m3u')) : null,
  ]);
  const failed = { radio: want('radio') && apiLists.every(l => !l) && radioPools.every(l => !l), tv: want('tv') && !tvIndex && tvPools.every(l => !l) };
  const rPool = radioPools.filter(Boolean).flat().filter(passR), tPool = tvPools.filter(Boolean).flat().filter(passT);
  const uniq = list => { const seen = new Set(); return list.filter(i => i && !seen.has(i.id) && seen.add(i.id)); };
  // 1. the dictionary's own answer
  const best = uniq(hits.map(a => (a.kind === 'tv' ? tPool : rPool).find(i => i.canon === a.id)));
  const bestIds = new Set(best.map(i => i.id)); const bestCanon = new Set(best.map(i => i.canon));
  const rest = l => uniq(l).filter(i => !bestIds.has(i.id) && !(i.canon && bestCanon.has(i.canon)));
  // 2. close matches from the country lists, then whatever the databases return for the text itself
  const rank = l => { const m = LGS.matchList(l, q, 2); const got = new Set(m); return [...m, ...l.filter(i => !got.has(i))]; };
  const api = LGS.dedupe(apiLists.filter(Boolean).flat());
  const radio = rest([...LGS.matchList(rPool, q, 2), ...rank(api), ...(LGS.isHe(q) ? LGS.matchList(rPool.filter(i => i.cc === 'IL'), q, 1) : [])]);
  const tvAll = (tvIndex || tPool).filter(passT);
  const tvHit = uniq([...LGS.matchList(tPool, q, 2), ...LGS.matchList(tvAll, q, 2), ...latin.flatMap(t => LGS.matchList(tvAll, t, 2)), ...(LGS.isHe(q) ? LGS.matchList(tPool.filter(i => i.cc === 'IL'), q, 1) : [])]);
  return { best: visible(best), radio: visible(radio), tv: visible(rest(tvHit)), failed, pool: visible(rPool.filter(i => i.cc === 'IL')).slice(0, 8) };
}
function searchResults(b, q, extra = {}) {
  const token = b.dataset.run = String(Math.random());
  const cs = extra.kind || extra.cat ? [] : Object.values(BY_A2).filter(c => matchCountry(c, q)).slice(0, 6);
  if (cs.length) { const w = el('div', 'countries is-wide'); cs.forEach(c => w.append(countryBtn(c.a2, null, true))); b.append(el('h3', 'group-title', 'מדינות'), w); }
  const section = (title, kind, items) => { const g = el('div', `grid ${kind} is-${S.listView}`); g.append(...items.slice(0, 60).map(it => cardNode(it, items))); const box = el('div', 'search-sec'); box.append(el('h3', 'group-title', `${title} (${num(items.length)})`), g); return box; };
  const nq = LGS.norm(q);
  const mine = visible([...state.favs, ...state.custom]).filter(i => LGS.scoreItem(i, q) >= 2 || i.name.toLowerCase().includes(q.toLowerCase()));
  const wait = el('div', 'search-wait'); const wg = el('div', 'grid radio'); wg.append(...skeletons('radio', 6)); wait.append(el('h3', 'group-title', 'מחפשים…'), wg); b.append(wait);
  searchFind(q, extra).then(r => {
    if (b.dataset.run !== token) return; wait.remove();
    if (r.best.length) b.append(section('הכי מתאים', r.best.every(i => i.kind === 'tv') ? 'tv' : 'radio', r.best));
    if (mine.length) b.append(section('אצלי בספרייה', 'radio', mine));
    if (r.radio.length) b.append(section('רדיו', 'radio', r.radio));
    if (r.tv.length) b.append(section('טלוויזיה', 'tv', r.tv));
    if (r.failed.radio || r.failed.tv) b.append(el('p', 'empty', 'חלק מהחיפוש לא הצליח. בדקו את החיבור ונסו שוב.'));
    if (r.best.length + r.radio.length + r.tv.length + mine.length + cs.length) return;
    // nothing found: say so, then offer the closest names we know and what people in Israel listen to
    b.append(el('p', 'empty', `לא מצאנו שידור בשם "${q}".`));
    const near = LGS.aliasNear(q);
    if (near.length) { const w = el('div', 'tags tags-start'); for (const a of near) w.append(btn('tag', a.he, () => { if (overlay.input) { overlay.input.value = a.he; overlay.input.dispatchEvent(new Event('input', { bubbles: true })); } })); b.append(el('h3', 'group-title', 'אולי התכוונתם ל…'), w); }
    if (r.pool.length) b.append(section('פופולרי בישראל', 'radio', r.pool));
    else if (!near.length) b.append(el('p', 'form-note', nq.length && LGS.isHe(q) ? 'אפשר לנסות את השם באותיות לטיניות, או לחפש מדינה.' : 'אפשר לנסות איות אחר, או לחפש מדינה.'));
  }, () => { if (b.dataset.run !== token) return; wait.remove(); b.append(el('p', 'empty', 'החיפוש לא הצליח. בדקו את החיבור ונסו שוב.')); });
}
function openSearch() {
  overlay.open({ title: 'חיפוש', placeholder: 'תחנה, ערוץ או מדינה', focus: true,
    render(b, q) { if (q.length < 2) b.append(el('p', 'empty', 'חפשו תחנת רדיו, ערוץ טלוויזיה או מדינה. למשל: גלגלצ, כאן 11, BBC, יפן.')); else searchResults(b, q); } });
}

/* ================= settings ================= */
function openSettings(focusGroup) {
  const view = {
    title: 'הגדרות',
    render(body) {
      const again = () => overlay.refresh(view);
      const group = title => { const h = el('h3', 'group-title', title); body.append(h); const g = el('div', 'settings'); body.append(g); g.head = h; return g; };
      const rowBox = (g, label, desc, control) => { const r = el('div', 'set-row'); const t = el('div', 'set-text'); t.append(el('strong', '', label)); if (desc) t.append(el('small', '', desc)); r.append(t, control); g.append(r); return r; };
      const toggle = (g, key, label, desc, after) => { const b = el('button', 'switch' + (S[key] ? ' is-on' : '')); b.type = 'button'; b.setAttribute('role', 'switch'); b.setAttribute('aria-checked', !!S[key]); b.setAttribute('aria-label', label); b.addEventListener('click', () => { setSetting(key, !S[key]); if (after) after(S[key]); again(); }); return rowBox(g, label, desc, b); };
      const choice = (g, key, label, options, desc, after) => rowBox(g, label, desc, options.length > 4 ? selectNode(options, S[key], v => { setSetting(key, isNaN(v) || v === '' ? v : +v); if (after) after(); again(); }, label) : seg(options, S[key], v => { setSetting(key, v); if (after) after(); again(); }));
      const action = (g, label, desc, text, run, danger) => rowBox(g, label, desc, btn('set-btn' + (danger ? ' is-danger' : ''), text, run));
      const range = (g, key, label, min, max, step, desc, onInput) => { const i = el('input'); i.type = 'range'; i.min = min; i.max = max; i.step = step; i.value = S[key]; i.setAttribute('aria-label', label); i.addEventListener('input', () => { S[key] = +i.value; saveSettings(); if (onInput) onInput(+i.value); }); return rowBox(g, label, desc, i); };
      const ctx = { body, group, rowBox, toggle, choice, action, range, again, view };

      let g = group('מראה');
      choice(g, 'theme', 'ערכת נושא', THEMES, 'בהיר, כהה או לפי הגדרת המכשיר');
      const sw = el('div', 'swatches');
      for (const [k, c] of Object.entries(ACCENTS)) { const b = btn('swatch' + (S.accent === k ? ' is-on' : ''), null, () => { setSetting('accent', k); again(); }); b.style.background = c; b.setAttribute('aria-label', 'צבע דגש ' + k); sw.append(b); }
      const cp = el('input', 'swatch swatch-custom' + (S.accent === 'custom' ? ' is-on' : '')); cp.type = 'color'; cp.value = S.accentCustom; cp.setAttribute('aria-label', 'צבע דגש בבחירה חופשית');
      cp.addEventListener('input', () => { S.accentCustom = cp.value; setSetting('accent', 'custom'); }); cp.addEventListener('change', again); sw.append(cp);
      rowBox(g, 'צבע דגש', 'שמונה צבעים מוכנים או כל צבע שתבחרו', sw);
      toggle(g, 'accentDyn', 'צבע דגש לפי התחנה', 'הצבע מתחלף עם כל תחנה או ערוץ שמתנגן', v => { if (!v) applySettings(); });
      choice(g, 'cards', 'גודל הכרטיסים', [['compact', 'קטן'], ['normal', 'רגיל'], ['large', 'גדול']]);
      choice(g, 'shape', 'צורת כרטיסי הרדיו', [['square', 'ריבוע'], ['circle', 'עיגול']]);
      choice(g, 'radius', 'פינות', [['round', 'מעוגלות'], ['sharp', 'חדות']]);
      choice(g, 'font', 'גודל הטקסט', [['small', 'קטן'], ['normal', 'רגיל'], ['big', 'גדול'], ['huge', 'ענק']]);
      toggle(g, 'contrast', 'ניגודיות גבוהה', 'טקסט בהיר יותר וקווי מתאר ברורים');
      choice(g, 'motion', 'אנימציות', [['auto', 'לפי המכשיר'], ['on', 'תמיד'], ['off', 'בלי']]);

      g = group('הגלובוס');
      choice(g, 'proj', 'תצוגה', [['globe', 'גלובוס'], ['flat', 'מפה שטוחה']]);
      choice(g, 'skin', 'עיצוב', [['night', 'לילה'], ['ocean', 'אוקיינוס'], ['mono', 'מונוכרום'], ['neon', 'ניאון'], ['paper', 'נייר']]);
      choice(g, 'mapMode', 'צביעת מדינות', [['none', 'רגילה'], ['heat', 'לפי מספר התחנות'], ['visited', 'מדינות שהאזנתי להן']]);
      toggle(g, 'spin', 'סיבוב איטי', 'הגלובוס מסתובב עד הנגיעה הראשונה');
      choice(g, 'spinSpeed', 'מהירות הסיבוב', [[1, 'איטי'], [2, 'רגיל'], [3, 'מהיר']]);
      toggle(g, 'terminator', 'יום ולילה בזמן אמת', 'הצד החשוך של כדור הארץ מוצל לפי השעה');
      toggle(g, 'sun', 'סימון מיקום השמש');
      toggle(g, 'grat', 'קווי אורך ורוחב');
      toggle(g, 'stars', 'שמי כוכבים');
      toggle(g, 'labels', 'שמות מדינות בהתקרבות');
      toggle(g, 'dots', 'אורות של תחנות', 'כל נקודת אור היא תחנת רדיו שאפשר ללחוץ עליה');
      action(g, 'מדינת הבית', S.home ? cName(S.home) : 'לא נבחרה. ממנה נמתחת קשת אל התחנה שמתנגנת', S.home ? 'שינוי' : 'בחירה', () => openCountries('', a2 => { setSetting('home', a2); again(); toast('מדינת הבית: ' + cName(a2)); }, 'מדינת הבית'));
      toggle(g, 'arc', 'קשת מהבית אל התחנה', 'קו מעוף ממדינת הבית אל מה שמתנגן');

      g = group('ניגון');
      toggle(g, 'resume', 'להציג בפתיחה את התחנה האחרונה', 'התחנה תחכה בסרגל התחתון ללחיצה על נגן');
      toggle(g, 'autoskipRadio', 'לדלג על תחנת רדיו שלא עולה', 'מעבר אוטומטי לתחנה הבאה ברשימה');
      toggle(g, 'autoskipTv', 'לדלג על ערוץ טלוויזיה שלא עולה');
      toggle(g, 'hideGeo', 'להסתיר ערוצים שמוגבלים לפי אזור', 'ערוצים שמסומנים כחסומים מחוץ למדינה שלהם');
      toggle(g, 'logos', 'לוגואים לערוצי טלוויזיה', 'הורדה חד־פעמית של כ־3.7 מ"ב, מתעדכנת פעם בשבוע');
      ctx.playGroup = g;

      g = group('פתיחת האפליקציה');
      choice(g, 'start', 'מדינת הפתיחה', [['last', 'האחרונה שבחרתי'], ['fixed', 'תמיד אותה מדינה']]);
      if (S.start === 'fixed') action(g, 'המדינה הקבועה', cName(S.startCc), 'להפוך את ' + cName(state.cc) + ' לקבועה', () => { setSetting('startCc', state.cc); again(); toast('נשמר'); });
      ctx.startGroup = g;

      for (const h of hooks.settings) h(ctx);

      g = group('ניקוי');
      action(g, 'היסטוריה', `${num(state.recent.length)} פריטים`, 'מחיקת ההיסטוריה', async () => { if (!await confirmSheet('למחוק את כל ההיסטוריה?', 'מחיקה')) return; state.recent = []; store.set('lg.recent', []); refreshLocalRows(); again(); toast('ההיסטוריה נמחקה'); }, true);
      action(g, 'פריטים מוסתרים', `${num(state.hidden.size)} פריטים`, 'להחזיר את כולם', () => { state.hidden.clear(); store.set('lg.hidden', []); renderRows(); again(); toast('כל הפריטים חזרו לרשימות'); });
      action(g, 'איפוס הגדרות', 'מחזיר את המראה והניגון לברירת המחדל. המועדפים נשארים', 'איפוס', async () => { if (!await confirmSheet('לאפס את כל ההגדרות?', 'איפוס')) return; for (const k of Object.keys(S)) delete S[k]; Object.assign(S, DEF); saveSettings(); applySettings(); player.setVolume(1); globe.refresh(); globe.spin(); loadDots(); renderRows(); again(); toast('ההגדרות אופסו'); }, true);

      body.append(el('h3', 'group-title', 'קיצורי מקלדת'));
      const keys = el('dl', 'keys');
      for (const k of LG.keys) if (k.desc) keys.append(el('dt', '', k.label || k.key.toUpperCase()), el('dd', '', k.desc));
      body.append(keys);
      if (focusGroup) setTimeout(() => { const h = $$('.group-title', body).find(x => x.textContent === focusGroup); if (h) h.scrollIntoView(); }, 30);
    },
  };
  overlay.open(view);
}

/* ================= surprise & locate ================= */
async function surprise(mode) {
  const b = $('#btnSurprise'); b.disabled = true;
  try {
    const wantTv = mode === 'tv' || (!mode && (state.filter === 'tv' || (state.filter === 'all' && Math.random() < 0.3)));
    let list;
    if (mode === 'favs') list = shuffle(state.favs.slice());
    else if (mode === 'country') list = shuffle(visible(await radioSearch({ countrycode: state.cc }, 60, 0, 'random')));
    else if (wantTv) list = shuffle(visible(await tvList('index.m3u')).filter(c => !c.geo && c.cc && BY_A2[c.cc])).slice(0, 12);
    else list = visible(await radioSearch(mode && mode.params ? mode.params : {}, 14, 0, 'random')).filter(s => BY_A2[s.cc]);
    if (!list.length) throw new Error('empty');
    const it = list[0];
    if (BY_A2[it.cc]) setCountry(it.cc); toast(`${flag(it.cc)} ${cName(it.cc)}: ${it.name}`); player.play(it, list);
  } catch { toast(mode === 'favs' ? 'אין עדיין מועדפים להגריל מהם' : 'לא הצלחנו להגריל שידור. בדקו את החיבור ונסו שוב.'); }
  finally { b.disabled = false; }
}
function locate(cb) {
  if (!navigator.geolocation) { toast('הדפדפן לא תומך באיתור מיקום'); return; }
  navigator.geolocation.getCurrentPosition(p => {
    state.here = [p.coords.longitude, p.coords.latitude];
    if (cb) return cb(state.here);
    const cc = globe.countryAt(p.coords.longitude, p.coords.latitude);
    if (cc) setCountry(cc); else toast('לא הצלחנו לזהות את המדינה שלכם');
  }, () => toast('אין הרשאה למיקום. אפשר לבחור מדינה ידנית'), { maximumAge: 6e5, timeout: 8000 });
}

/* ================= keys & wiring ================= */
LG.keys = [
  { key: ' ', label: 'רווח', desc: 'נגן או השהה', run: () => player.toggle() },
  { key: 'n', desc: 'הבא', run: () => player.step(1) }, { key: 'p', desc: 'הקודם', run: () => player.step(-1) },
  { key: 'm', desc: 'השתקה', run: () => toast(player.mute() ? 'מושתק' : 'הקול חזר') },
  { key: 'f', desc: 'מסך מלא בטלוויזיה', run: () => !$('#tv').hidden && player.tvFull() },
  { key: 's', desc: 'הפתיעו אותי', run: () => !overlay.isOpen && surprise() },
  { key: '/', desc: 'חיפוש', run: () => LG.views.search() },
  { key: 'c', desc: 'בחירת מדינה', run: () => !overlay.isOpen && openCountries() },
  { key: 'b', desc: 'גלו', run: () => !overlay.isOpen && LG.views.browse() },
  { key: ',', desc: 'הגדרות', run: () => !overlay.isOpen && openSettings() },
  { key: 'r', desc: 'רולטת מדינות', run: () => !overlay.isOpen && globe.roulette() },
  { key: 'Escape', label: 'Esc', desc: 'חזרה' },
];
LG.views = { search: openSearch, browse: openBrowse, settings: openSettings, countries: () => openCountries() };
function wire() {
  $('#btnSurprise').addEventListener('click', () => surprise());
  $('#btnCountries').addEventListener('click', () => openCountries());
  $('#btnSearch').addEventListener('click', () => LG.views.search());
  $('#btnBrowse').addEventListener('click', () => LG.views.browse());
  $('#btnSettings').addEventListener('click', () => openSettings());
  $('#zoomIn').addEventListener('click', () => globe.zoomBy(1.4));
  $('#zoomOut').addEventListener('click', () => globe.zoomBy(1 / 1.4));
  $('#locate').addEventListener('click', () => locate());
  $('#topCountry').addEventListener('click', () => scrollTo({ top: 0, behavior: noMotion() ? 'auto' : 'smooth' }));
  $('#toTop').addEventListener('click', () => scrollTo({ top: 0, behavior: noMotion() ? 'auto' : 'smooth' }));
  const setFilter = f => { state.filter = f; store.set('lg.filter', f); $$('.chip').forEach(c => { const sel = c.dataset.filter === f; c.classList.toggle('is-on', sel); c.setAttribute('aria-selected', sel); }); };
  $$('.chip').forEach(ch => ch.addEventListener('click', () => { setFilter(ch.dataset.filter); renderRows(); }));
  setFilter(state.filter);
  let lastY = scrollY, upT = 0;
  addEventListener('scroll', () => {
    const y = scrollY; $('#top').classList.toggle('is-solid', y > 40); document.body.classList.toggle('scrolled', y > innerHeight * 0.6);
    if (y < lastY - 6 && y > innerHeight * 0.6) { document.body.classList.add('going-up'); clearTimeout(upT); upT = setTimeout(() => document.body.classList.remove('going-up'), 2600); }
    else if (y > lastY + 6 || y <= innerHeight * 0.6) document.body.classList.remove('going-up');
    lastY = y;
  }, { passive: true });
  addEventListener('keydown', e => {
    const typing = /^(INPUT|TEXTAREA|SELECT)$/.test(e.target.tagName);
    if (e.key === 'Escape') { if (document.body.classList.contains('mode-on')) emit('mode:exit'); else if (sheet.isOpen) sheet.close(); else if (!$('#tv').hidden && !$('#tv').classList.contains('is-mini')) player.closeTv(); else if (nowView.isOpen) nowView.close(); else if (overlay.isOpen) overlay.back(); return; }
    if (typing || e.ctrlKey || e.metaKey || e.altKey) return;
    if (e.key === ' ' && (e.target.tagName === 'BUTTON' || e.target.tagName === 'A')) return;
    const k = e.key.length === 1 ? e.key.toLowerCase() : e.key;
    const hit = LG.keys.find(x => x.key === k && x.run && (!x.when || x.when(e)));
    if (hit) { e.preventDefault(); hit.run(e); }
  });
}

Object.assign(LG, { $, $$, el, btn, raw, store, hash, shuffle, pick, debounce, num, noMotion, on, emit, hooks, fetchT, download, line, solid, ICON, fillIcons,
  BY_A2, cName, flag, flagNode, CONTINENTS, TAGS, BROWSE_TAGS, TV_CAT, LANGS, ACCENTS, THEMES, DEF, S, state, dead, defaults, saveSettings, applySettings, setSetting, visible, accent: () => accentNow,
  radioApi, radioSearch, radioLoader, radioPool, cleanRadio, countrySignal: () => countryCtl.signal, toRadio, radioSub, parseM3U, tvList, tvSoft, tvCountry, tvLoader, tvSort, tvSub, defKinds, defFrom, openDesc, searchFind,
  slim, isFav, toggleFav, addRecent, hideItem, artNode, cardNode, skeletons, markCards, rowDefs, renderRows, buildRow, loadRow, refreshLocalRows, rowState,
  updateHero, renderQuick, setCountry, loadDots, nav, syncLock, player, syncFavButtons, setSleep, sleepSheet, sheet, ask, confirm: confirmSheet, toast, shareUrl, shareLink, shareItem, similarDef, itemSheet,
  nowView, overlay, page, seg, selectNode, openList, emptyNote, edgeFade, countryBtn, openCountries, tile, openBrowse, searchResults, openSettings, surprise, locate, logo: it => it.logo || (logoMap && logoMap[it.ch]) || '' });

/* ================= start (called by js/boot.js once every module has registered) ================= */
LG.start = () => {
  applySettings(); wire(); updateHero(); renderRows(); syncFavButtons(); syncSleep(); globe.refresh();
  (async () => {
    const q = new URLSearchParams(location.search); const c = (q.get('c') || '').toUpperCase();
    if ([...q.keys()].length) history.replaceState(history.state, '', location.pathname + location.hash); // keep the address clean before any layer opens
    try {
      if (BY_A2[c]) setCountry(c, { fly: false });
      if (q.get('s')) { const r = cleanRadio(await radioApi('stations/byuuid/' + encodeURIComponent(q.get('s')))); if (r[0]) { if (BY_A2[r[0].cc]) setCountry(r[0].cc, { fly: false }); player.play(r[0], r); } }
      else if (q.get('t') && BY_A2[c]) { const list = await tvCountry(c); const it = list.find(x => x.ch === q.get('t')); if (it) player.play(it, list); }
      else if (/^https:\/\//i.test(q.get('u') || '')) { const u = q.get('u'); const it = { id: 'c:' + u, kind: q.get('k') === 'tv' ? 'tv' : 'radio', name: (q.get('n') || 'שידור משותף').slice(0, 80), url: u, logo: '', cc: '', tags: [], group: '', hls: /\.m3u8(\?|$)/i.test(u) }; player.prime(it, [it]); if (it.kind === 'tv') player.play(it, [it]); }
      else if (S.resume && state.recent[0] && state.recent[0].kind === 'radio') player.prime(state.recent[0], state.recent.filter(r => r.kind === 'radio'));
      if (q.get('view') && LG.views[q.get('view')]) LG.views[q.get('view')]();
    } catch { /* a broken link just opens the home screen */ }
    emit('boot', q);
  })();
  setTimeout(loadDots, 1200); setTimeout(loadLogos, 2500);
  if ('serviceWorker' in navigator && location.protocol === 'https:') navigator.serviceWorker.register('sw.js').then(reg => emit('sw', reg)).catch(() => {});
};
})();
