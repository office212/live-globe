/* גלובוס חי — discovery: country panel, moods, daily picks, near me, world tour, games, explore mode, search, command palette, home editor. */
(() => {
'use strict';
const { $, $$, el, btn, S, state, store, raw, on, emit, hooks, player, toast, sheet, ask, page, seg, selectNode, overlay, defaults, setSetting, saveSettings, cName, flag, flagNode, BY_A2, CONTINENTS, TAGS, TV_CAT, LANGS, num, pick, shuffle, visible, radioSearch, radioApi, cleanRadio, tvList, tvCountry, defKinds, defFrom, openDesc, openList, cardNode, tile, setCountry, renderRows, fetchT, globe, nav, syncLock, searchResults, noMotion, debounce, ICON } = LG;
defaults({ cInfo: true, heroPhoto: true, weather: true, spot: true, hideGroups: [], tourSec: 45 });

/* ---------- moods, decades, time of day ---------- */
const MOODS = { calm: ['רגוע', ['chillout', 'ambient', 'lounge']], focus: ['מיקוד', ['classical', 'instrumental', 'piano']], energy: ['אנרגיה', ['dance', 'house', 'electronic']], party: ['מסיבה', ['disco', 'hits', 'latin']], nostalgia: ['נוסטלגיה', ['oldies', '80s', '70s']], romance: ['רומנטי', ['love', 'soul', 'jazz']], morning: ['בוקר טוב', ['pop', 'hits', 'news']], night: ['לילה טוב', ['ambient', 'classical', 'jazz']], workout: ['אימון', ['techno', 'rock', 'hip hop']], drive: ['נסיעה', ['rock', 'classic rock', 'pop']] };
defKinds.mood = v => MOODS[v] && ({ kind: 'radio', title: 'מצב רוח: ' + MOODS[v][0], sorts: null, load: async () => { const lists = await Promise.all(MOODS[v][1].map(t => radioSearch({ tag: t }, 40).catch(() => []))); const out = [], seen = new Set(); for (let i = 0; i < 40; i++) for (const l of lists) if (l[i] && !seen.has(l[i].id)) { seen.add(l[i].id); out.push(l[i]); } return out; } });
const DECADES = [['50s', 'שנות ה־50'], ['60s', 'שנות ה־60'], ['70s', 'שנות ה־70'], ['80s', 'שנות ה־80'], ['90s', 'שנות ה־90'], ['00s', 'שנות ה־2000'], ['2010s', 'העשור הקודם']];
const dayPart = () => { const h = new Date().getHours(); return h < 5 || h >= 21 ? ['night', 'לילה'] : h < 11 ? ['morning', 'בוקר'] : h < 16 ? ['energy', 'צהריים'] : ['calm', 'ערב']; };
const greeting = () => { const h = new Date().getHours(); return h < 5 || h >= 21 ? 'לילה טוב' : h < 12 ? 'בוקר טוב' : h < 17 ? 'צהריים טובים' : 'ערב טוב'; };
const dayPartIn = tz => { let h; try { h = +new Intl.DateTimeFormat('en-US', { timeZone: tz, hour: 'numeric', hour12: false }).format(new Date()) % 24; } catch { return ''; } return h < 5 || h >= 21 ? 'לילה' : h < 12 ? 'בוקר' : h < 17 ? 'צהריים' : 'ערב'; };

/* ---------- pins and the home editor ---------- */
const pins = () => store.get('lg.pins', []);
const isPinned = d => pins().some(p => p.k === d.k && p.v === d.v);
function togglePin(d) { const was = isPinned(d); store.set('lg.pins', was ? pins().filter(p => !(p.k === d.k && p.v === d.v)) : [...pins(), { k: d.k, v: d.v, title: d.title }].slice(-30)); renderRows(); toast(was ? 'הוסר מדף הבית' : 'הוצמד לדף הבית'); }
hooks.listTools.push(({ def }) => def.desc ? [btn('tool-btn' + (isPinned(def.desc) ? ' is-on' : ''), isPinned(def.desc) ? 'מוצמד לדף הבית' : 'הצמדה לדף הבית', () => { togglePin(def.desc); overlay.refresh(overlay.top()); }, 'pin')] : []);
const GROUPS = [['mine', 'שלי: המשך, מועדפים ואוספים'], ['country', 'המדינה שנבחרה'], ['pinned', 'רשימות שהצמדתי'], ['follow', 'מדינות במעקב'], ['now', 'מתאים לשעה הזו'], ['world', 'מהעולם'], ['hebrew', 'עברית ותוכן יהודי'], ['tv', 'קטגוריות טלוויזיה'], ['genres', "ז'אנרים של רדיו"]];
hooks.rows.push(defs => {
  const [mood, part] = dayPart(); const at = defs.findIndex(d => d.id === 'cradio') + 1;
  const extra = [
    ...pins().map(p => { const d = defFrom(p); if (d) d.group = 'pinned'; return d; }).filter(Boolean),
    ...store.get('lg.followC', []).filter(c => c !== state.cc && BY_A2[c]).slice(0, 4).map(c => Object.assign(defFrom({ k: 'cr', v: c }), { group: 'follow' })),
    Object.assign(defFrom({ k: 'mood', v: mood }), { id: 'daypart', group: 'now', title: `מתאים ל${part} הזה` }),
  ];
  defs.splice(at, 0, ...extra);
  return defs.filter(d => !S.hideGroups.includes(d.group || 'world'));
});
function openHomeEditor() {
  const view = { title: 'עריכת דף הבית', render(body) {
    body.append(el('p', 'form-note', 'בחרו אילו קבוצות של שורות יופיעו בדף הבית, וסדרו את הרשימות שהצמדתם.'));
    const g = el('div', 'settings');
    for (const [id, label] of GROUPS) { const shown = !S.hideGroups.includes(id); const sw = el('button', 'switch' + (shown ? ' is-on' : '')); sw.type = 'button'; sw.setAttribute('role', 'switch'); sw.setAttribute('aria-checked', shown); sw.setAttribute('aria-label', label);
      sw.addEventListener('click', () => { S.hideGroups = shown ? [...S.hideGroups, id] : S.hideGroups.filter(x => x !== id); saveSettings(); renderRows(); overlay.refresh(view); });
      const r = el('div', 'set-row'); const t = el('div', 'set-text'); t.append(el('strong', '', label)); r.append(t, sw); g.append(r); }
    body.append(g, el('h3', 'group-title', 'רשימות מוצמדות'));
    const list = pins(); if (!list.length) body.append(el('p', 'empty', 'עוד לא הצמדתם רשימות. פתחו ז\'אנר, שפה, מדינה או חיפוש ולחצו "הצמדה לדף הבית".'));
    list.forEach((p, i) => { const r = el('div', 'lib-row'); const t = el('span', 'lib-text'); t.append(el('strong', '', p.title || p.v));
      const move = d => { const a = pins(); const j = i + d; if (j < 0 || j >= a.length) return; [a[i], a[j]] = [a[j], a[i]]; store.set('lg.pins', a); renderRows(); overlay.refresh(view); };
      const up = btn('icon-btn sm', null, () => move(-1), 'up'); up.setAttribute('aria-label', 'למעלה'); const dn = btn('icon-btn sm', null, () => move(1), 'down'); dn.setAttribute('aria-label', 'למטה'); const x = btn('icon-btn sm', null, () => { togglePin(p); overlay.refresh(view); }, 'x'); x.setAttribute('aria-label', 'הסרה');
      r.append(t, up, dn, x); body.append(r); });
  } };
  overlay.open(view);
}

/* ---------- country panel: clock, weather, facts, neighbours, Wikipedia ---------- */
const WMO = { 0: 'בהיר', 1: 'בהיר ברובו', 2: 'מעונן חלקית', 3: 'מעונן', 45: 'ערפל', 48: 'ערפל', 51: 'טפטוף', 53: 'טפטוף', 55: 'טפטוף', 61: 'גשם קל', 63: 'גשם', 65: 'גשם חזק', 66: 'גשם קפוא', 67: 'גשם קפוא', 71: 'שלג קל', 73: 'שלג', 75: 'שלג כבד', 77: 'שלג', 80: 'ממטרים', 81: 'ממטרים', 82: 'ממטרים עזים', 85: 'ממטרי שלג', 86: 'ממטרי שלג', 95: 'סופת רעמים', 96: 'סופת ברד', 99: 'סופת ברד' };
const L3 = { heb: 'he', eng: 'en', ara: 'ar', rus: 'ru', fra: 'fr', spa: 'es', deu: 'de', ita: 'it', por: 'pt', tur: 'tr', ell: 'el', hin: 'hi', zho: 'zh', jpn: 'ja', kor: 'ko', nld: 'nl', pol: 'pl', ukr: 'uk', ron: 'ro', hun: 'hu', swe: 'sv', fas: 'fa', amh: 'am', yid: 'yi', nor: 'no', dan: 'da', fin: 'fi', ces: 'cs', bul: 'bg', srp: 'sr', hrv: 'hr', tha: 'th', vie: 'vi', ind: 'id', msa: 'ms', ben: 'bn', urd: 'ur', swa: 'sw', cat: 'ca', gle: 'ga', isl: 'is', kat: 'ka', hye: 'hy', aze: 'az', kaz: 'kk', tam: 'ta', afr: 'af' };
const dn = (type, code) => { try { const n = new Intl.DisplayNames(['he'], { type }).of(code); return n && n !== code ? n : ''; } catch { return ''; } };
const geoCache = raw.get('lg.geo', {}); const wxCache = new Map(); const wikiCache = new Map();
async function capitalOf(c, signal) {
  if (geoCache[c.a2]) return geoCache[c.a2];
  if (!c.capital) return null;
  const j = await (await fetchT(`https://geocoding-api.open-meteo.com/v1/search?name=${encodeURIComponent(c.capital)}&count=5&language=he`, 9000, signal)).json();
  const r = (j.results || []).find(x => x.country_code === c.a2) || (j.results || [])[0]; if (!r) return null;
  geoCache[c.a2] = { name: r.name, lat: r.latitude, lng: r.longitude, tz: r.timezone, pop: r.population || 0 }; raw.set('lg.geo', geoCache); return geoCache[c.a2];
}
async function weatherOf(c, signal) {
  const hit = wxCache.get(c.a2); if (hit && Date.now() - hit.at < 18e5) return hit.data;
  const cap = await capitalOf(c, signal).catch(() => null); const lat = cap ? cap.lat : c.lat, lng = cap ? cap.lng : c.lng;
  const data = await (await fetchT(`https://api.open-meteo.com/v1/forecast?latitude=${lat}&longitude=${lng}&current=temperature_2m,weather_code,is_day,wind_speed_10m&daily=temperature_2m_max,temperature_2m_min,weather_code,sunrise,sunset&forecast_days=3&timezone=auto`, 9000, signal)).json();
  data.cap = cap; wxCache.set(c.a2, { at: Date.now(), data }); return data;
}
async function wikiOf(c, signal) {
  if (wikiCache.has(c.a2)) return wikiCache.get(c.a2);
  const j = await (await fetchT(`https://he.wikipedia.org/w/api.php?action=query&prop=extracts%7Cpageimages%7Cinfo&inprop=url&exintro=1&explaintext=1&exsentences=3&titles=${encodeURIComponent(c.he)}&format=json&origin=*&pithumbsize=1200&redirects=1`, 9000, signal)).json();
  const p = Object.values((j.query && j.query.pages) || {})[0] || {}; const out = p.extract ? { text: p.extract.replace(/\s*\([^)]*[\u3040-\u30ff\u4e00-\u9fff\u0600-\u06ff][^)]*\)/g, '').trim(), img: p.thumbnail && p.thumbnail.source, url: p.fullurl } : null;
  wikiCache.set(c.a2, out); return out;
}
// countries that span several clocks: the capital's zone, until the geocoder confirms it
const CAP_TZ = { US: 'America/New_York', RU: 'Europe/Moscow', CA: 'America/Toronto', AU: 'Australia/Sydney', BR: 'America/Sao_Paulo', MX: 'America/Mexico_City', CN: 'Asia/Shanghai', ID: 'Asia/Jakarta', KZ: 'Asia/Almaty', AR: 'America/Argentina/Buenos_Aires', CL: 'America/Santiago', ES: 'Europe/Madrid', PT: 'Europe/Lisbon', CD: 'Africa/Kinshasa', MN: 'Asia/Ulaanbaatar', NZ: 'Pacific/Auckland', UA: 'Europe/Kyiv', EC: 'America/Guayaquil', MY: 'Asia/Kuala_Lumpur', UZ: 'Asia/Tashkent', GL: 'America/Nuuk', PG: 'Pacific/Port_Moresby', FR: 'Europe/Paris', GB: 'Europe/London', NL: 'Europe/Amsterdam', DK: 'Europe/Copenhagen', NO: 'Europe/Oslo', ZA: 'Africa/Johannesburg', IL: 'Asia/Jerusalem', DE: 'Europe/Berlin' };
const tzOf = c => (geoCache[c.a2] && geoCache[c.a2].tz) || CAP_TZ[c.a2] || c.tz;
const timeIn = (tz, opts = { hour: '2-digit', minute: '2-digit' }) => { try { return new Date().toLocaleTimeString('he', { ...opts, timeZone: tz }); } catch { return ''; } };
function hoursFromMe(tz) { try { const f = z => { const p = new Intl.DateTimeFormat('en-US', { timeZone: z, hour12: false, year: 'numeric', month: 'numeric', day: 'numeric', hour: 'numeric', minute: 'numeric' }).formatToParts(new Date()).reduce((a, x) => (a[x.type] = +x.value, a), {}); return Date.UTC(p.year, p.month - 1, p.day, p.hour % 24, p.minute); }; return Math.round((f(tz) - f(Intl.DateTimeFormat().resolvedOptions().timeZone)) / 36e5 * 2) / 2; } catch { return 0; } }
const followC = () => store.get('lg.followC', []);
function toggleFollow(cc) { const was = followC().includes(cc); store.set('lg.followC', was ? followC().filter(c => c !== cc) : [cc, ...followC()].slice(0, 12)); LG.renderQuick(); renderRows(); renderInfo(); toast(was ? `הפסקתם לעקוב אחרי ${cName(cc)}` : `${cName(cc)} במעקב: תופיע ראשונה ותקבל שורה בדף הבית`); }
let infoRun = 0, clockT = 0;
function renderInfo() {
  const box = $('#countryInfo'); const c = BY_A2[state.cc]; const my = ++infoRun; clearInterval(clockT);
  const who = LG.profileName && LG.profileName() ? `, ${LG.profileName()}` : '';
  // "בוקר טוב" above a country where it is evening reads wrong, so away from the listener's own clock the line also says what time of day it is there
  const greet = () => { const tz = tzOf(c), part = dayPartIn(tz); $('#heroGreet').textContent = greeting() + who + (part && Math.abs(hoursFromMe(tz)) >= 2 ? ` · ב${cName(c.a2)} עכשיו ${part}` : ''); };
  if (c) greet(); else $('#heroGreet').textContent = greeting() + who;
  const photo = $('#heroPhoto'); photo.classList.remove('is-on');
  box.hidden = !S.cInfo; if (!c) return;
  if (S.cInfo) {
    box.textContent = '';
    const clock = el('div', 'ci-clock'); const time = el('strong'); const diff = el('small'); clock.append(time, diff);
    const tick = () => { const tz = tzOf(c); time.textContent = timeIn(tz) || '--:--'; const d = hoursFromMe(tz); diff.textContent = d === 0 ? 'אותה שעה כמו אצלכם' : `${Math.abs(d)} שעות ${d > 0 ? 'לפניכם' : 'אחריכם'}`; };
    tick(); clockT = setInterval(tick, 20000);
    const sig = LG.countrySignal(); const wxOn = S.weather && !S.saver;
    const wx = el('div', 'ci-wx'); wx.hidden = !wxOn; if (wxOn) { wx.classList.add('is-loading'); wx.setAttribute('aria-busy', 'true'); wx.append(el('i', 'sk-line sk-big'), el('i', 'sk-line'), el('i', 'sk-line sk-short')); }
    const facts = el('div', 'ci-facts'); const fact = (k, v) => { if (v) { const s = el('span'); s.append(el('small', '', k), v); facts.append(s); } };
    fact('יבשת', (CONTINENTS.find(x => x[0] === c.cont) || [])[1]); fact('שפות', c.langs.map(l => dn('language', L3[l] || l)).filter(Boolean).slice(0, 3).join(', ')); fact('מטבע', dn('currency', c.cur)); fact('קידומת', c.phone);
    const acts = el('div', 'ci-acts'); const fol = followC().includes(c.a2);
    acts.append(btn('pill' + (fol ? ' is-fav' : ''), fol ? 'במעקב' : 'מעקב', () => toggleFollow(c.a2), fol ? 'starOn' : 'star'), btn('pill', 'שיתוף', () => LG.shareLink(`${location.origin}${location.pathname}?c=${c.a2}`, cName(c.a2), `רדיו וטלוויזיה מ${cName(c.a2)}`), 'share'));
    const blurb = el('p', 'ci-blurb is-loading'); blurb.append(el('i', 'sk-line'), el('i', 'sk-line'), el('i', 'sk-line sk-short'));
    const nb = el('div', 'ci-nb'); if (c.borders.length) { nb.append(el('small', '', 'מדינות שכנות')); for (const b of c.borders.filter(x => BY_A2[x])) { const x = btn('qchip', cName(b), () => setCountry(b)); x.prepend(flagNode(b)); nb.append(x); } }
    const top = el('div', 'ci-top'); top.append(clock, wx); box.append(top, facts, blurb, nb, acts);
    if (wxOn) weatherOf(c, sig).then(w => {
      if (my !== infoRun) return; if (!w.current) { wx.hidden = true; return; }
      wx.textContent = ''; wx.classList.remove('is-loading'); wx.removeAttribute('aria-busy');
      const d = w.daily || {}; const hm = s => (s || '').slice(11, 16);
      const ltr = t => `\u2066${t}\u2069`; // keep minus signs on the correct side inside right-to-left text
      wx.append(el('strong', '', ltr(`${Math.round(w.current.temperature_2m)}°`)), el('span', '', [WMO[w.current.weather_code] || '', w.cap ? `ב${w.cap.name}` : ''].filter(Boolean).join(' ')),
        el('small', '', d.sunrise ? `זריחה ${hm(d.sunrise[0])} · שקיעה ${hm(d.sunset[0])}` : ''),
        el('small', 'ci-days', (d.time || []).slice(1).map((t, i) => `${new Date(t).toLocaleDateString('he', { weekday: 'short' })} ${ltr(`${Math.round(d.temperature_2m_min[i + 1])}° עד ${Math.round(d.temperature_2m_max[i + 1])}°`.replace(' עד ', '…'))}`).join(' · ')));
      if (w.cap) { tick(); greet(); fact('בירה', w.cap.name); }
    }).catch(() => { if (my === infoRun) wx.hidden = true; });
    wikiOf(c, sig).then(w => { if (my !== infoRun) return; blurb.classList.remove('is-loading'); if (!w) { blurb.hidden = true; return; } blurb.textContent = w.text + ' '; if (w.url) { const a = el('a', 'link-btn', 'להמשך בוויקיפדיה'); a.href = w.url; a.target = '_blank'; a.rel = 'noopener'; blurb.append(a); } }).catch(() => { if (my === infoRun) blurb.hidden = true; });
  }
  if (S.heroPhoto && !S.saver) wikiOf(c, LG.countrySignal()).then(w => { if (my !== infoRun || !w || !w.img) return; const i = new Image(); i.referrerPolicy = 'no-referrer'; i.onload = () => { if (my === infoRun) { photo.style.backgroundImage = `url("${w.img.replace(/"/g, '%22')}")`; photo.classList.add('is-on'); } }; i.src = w.img; }).catch(() => {});
}
on('country', renderInfo); on('settings', debounce(renderInfo, 150));
function worldClock() {
  page('שעון עולמי', body => {
    const list = [...new Set([S.home, state.cc, ...followC(), ...state.visited])].filter(c => BY_A2[c]);
    body.append(el('p', 'form-note', 'השעה עכשיו במדינת הבית, במדינה שנבחרה ובמדינות שאתם עוקבים אחריהן.'));
    for (const cc of list) { const c = BY_A2[cc]; const tz = tzOf(c); const r = el('div', 'lib-row'); const t = el('span', 'lib-text'); const d = hoursFromMe(tz);
      t.append(el('strong', '', cName(cc)), el('small', '', d === 0 ? 'אותה שעה כמו אצלכם' : `${Math.abs(d)} שעות ${d > 0 ? 'לפניכם' : 'אחריכם'}`)); r.append(flagNode(cc, 'fl fl-lg'), t, el('strong', 'wc-time', timeIn(tz))); r.addEventListener('click', async () => { await overlay.closeAll(); setCountry(cc); }); body.append(r); }
  });
}

/* ---------- spotlight: today's picks ---------- */
const daySeed = () => { const d = new Date(); return d.getFullYear() * 372 + d.getMonth() * 31 + d.getDate(); };
let spotRun = 0;
async function renderSpot() {
  const box = $('#spotlight'); box.hidden = !S.spot || S.hideGroups.includes('spot'); if (box.hidden) return; const my = ++spotRun; const seed = daySeed();
  const big = (kicker, it, list, onClick) => { const b = el('button', 'spot'); b.type = 'button'; b.style.setProperty('--h', LG.hash(it.name || kicker) % 360); const logo = LG.logo(it); if (logo) { const i = new Image(); i.alt = ''; i.referrerPolicy = 'no-referrer'; i.onerror = () => i.remove(); i.src = logo; i.className = 'spot-logo'; b.append(i); }
    const t = el('span', 'spot-text'); const sub = el('small'); if (BY_A2[it.cc]) sub.append(flagNode(it.cc)); sub.append(cName(it.cc) || ''); t.append(el('em', '', kicker), el('strong', '', it.name), sub); b.append(t); b.addEventListener('click', onClick || (() => player.play(it, list))); return b; };
  const slots = [el('div'), el('div'), el('div')]; box.replaceChildren(...slots);
  tvCountry(state.cc).then(l => { const v = visible(l); if (my === spotRun && v[0]) slots[0].replaceWith(big(`בולט ב${cName(state.cc)}`, v[0], v)); else slots[0].remove(); }).catch(() => slots[0].remove());
  radioSearch({}, 120).then(l => { const v = visible(l); if (my === spotRun && v.length) slots[1].replaceWith(big('תחנת היום', v[seed % v.length], v)); else slots[1].remove(); }).catch(() => slots[1].remove());
  const pool = Object.keys(state.radioCounts || {}).filter(c => BY_A2[c] && state.radioCounts[c] > 20).sort(); const cc = pool.length ? pool[seed % pool.length] : null;
  if (cc) slots[2].replaceWith(big('מדינת היום', { name: cName(cc), cc }, null, () => { setCountry(cc); scrollTo({ top: 0, behavior: noMotion() ? 'auto' : 'smooth' }); })); else slots[2].remove();
}
on('country', renderSpot); on('counts', renderSpot); on('setting:spot', renderSpot);

/* ---------- near me, world tour, surprise menu ---------- */
function nearMe() { LG.locate(([lng, lat]) => openList({ id: 'near', kind: 'radio', title: 'תחנות ברדיוס 150 ק"מ ממני', sorts: null, load: () => radioSearch({ geo_lat: lat, geo_long: lng, geo_distance: 150000 }, 200), emptyMsg: 'לא מצאנו תחנות עם מיקום ידוע בסביבה שלכם.' })); }
const tour = (() => {
  const bar = $('#tourBar'); let t = 0, left = 0, on_ = false;
  async function hop() {
    const pool = Object.keys(state.radioCounts || {}).filter(c => BY_A2[c] && state.radioCounts[c] > 8 && c !== state.cc); if (!pool.length) return;
    const cc = pick(pool); setCountry(cc);
    try { const l = visible(await radioSearch({ countrycode: cc }, 30, 0, 'random')); if (on_ && l.length) player.play(l[0], l, { auto: true }); } catch { /* next hop will try again */ }
    left = S.tourSec;
  }
  function start() { if (on_) return; on_ = true; bar.hidden = false; document.body.classList.add('touring'); hop(); t = setInterval(() => { left--; $('#tourLeft').textContent = `הנחיתה הבאה בעוד ${Math.max(0, left)} שניות`; if (left <= 0) hop(); }, 1000); toast('יוצאים למסע סביב העולם'); }
  function stop() { on_ = false; clearInterval(t); bar.hidden = true; document.body.classList.remove('touring'); }
  $('#tourStop').addEventListener('click', stop); $('#tourNext').addEventListener('click', hop);
  return { start, stop, get on() { return on_; } };
})();
function surpriseMenu() {
  const p = pins().filter(x => x.k === 'tag');
  sheet.open('במה להפתיע?', [
    { icon: 'globe', label: 'רדיו מכל העולם', run: () => LG.surprise({ params: {} }) }, { icon: 'pip', label: 'ערוץ טלוויזיה אקראי', run: () => LG.surprise('tv') },
    { icon: 'target', label: `רק מ${cName(state.cc)}`, run: () => LG.surprise('country') }, { icon: 'star', label: 'מהמועדפים שלי', run: () => LG.surprise('favs') },
    p.length && { icon: 'pin', label: "מהז'אנרים שהצמדתי", run: () => LG.surprise({ params: { tag: pick(p).v } }) },
    { icon: 'dice', label: 'רולטת מדינות', hint: 'הגלובוס מסתובב ונוחת', run: () => { scrollTo({ top: 0 }); globe.roulette(); } },
    ...CONTINENTS.map(([c, name]) => ({ icon: 'map', label: `מדינה אקראית ב${name}`, run: () => { const pool = Object.values(BY_A2).filter(x => x.cont === c && (!state.radioCounts || state.radioCounts[x.a2] > 3)); if (pool.length) { setCountry(pick(pool).a2); LG.surprise('country'); } } })),
    { icon: 'compass', label: 'מסע סביב העולם', hint: 'מדינה חדשה כל כמה שניות', run: tour.start },
  ]);
}

/* ---------- guessing game ---------- */
function openGame(mode = 'country') {
  const st = { score: 0, best: store.get('lg.best.' + mode, 0), round: 0, cur: null, opts: [], done: false }; let view;
  async function next() {
    st.done = false; st.cur = null; overlay.refresh(view);
    try {
      const pool = shuffle(visible(await radioSearch({}, 60, 0, 'random')).filter(s => mode === 'country' ? BY_A2[s.cc] : LANGS.some(l => l[1] === s.lang)));
      if (!pool.length) throw 0; st.cur = pool[0]; st.round++;
      const right = mode === 'country' ? st.cur.cc : st.cur.lang; const all = mode === 'country' ? Object.keys(state.radioCounts || BY_A2).filter(c => BY_A2[c]) : LANGS.map(l => l[1]);
      st.opts = shuffle([right, ...shuffle(all.filter(x => x !== right)).slice(0, 3)]); player.play({ ...st.cur, name: 'תחנה מסתורית', alias: '', ghost: true, logo: '', tags: [], cc: '', pos: null }, null, { auto: true });
    } catch { toast('לא הצלחנו להגריל תחנה. נסו שוב'); }
    overlay.refresh(view);
  }
  const label = v => mode === 'country' ? cName(v) : (LANGS.find(l => l[1] === v) || [])[2];
  view = { title: mode === 'country' ? 'נחשו את המדינה' : 'נחשו את השפה', onClose: () => player.stop(),
    tools: () => [seg([['country', 'מדינה'], ['lang', 'שפה']], mode, m => { overlay.back().then(() => openGame(m)); })],
    render(body) {
      const kpi = el('div', 'kpis'); for (const [v, l] of [[st.score, 'ניקוד'], [st.best, 'שיא'], [st.round, 'סיבוב']]) { const k = el('div', 'kpi'); k.append(el('strong', '', num(v)), el('span', '', l)); kpi.append(k); } body.append(kpi);
      if (!st.cur) return body.append(el('p', 'empty', 'מגרילים תחנה…'));
      body.append(el('p', 'game-q', mode === 'country' ? 'מאיזו מדינה משדרת התחנה שמתנגנת?' : 'באיזו שפה משדרת התחנה שמתנגנת?'));
      const right = mode === 'country' ? st.cur.cc : st.cur.lang; const g = el('div', 'game-opts');
      for (const o of st.opts) { const b = btn('game-opt' + (st.done ? (o === right ? ' is-right' : o === st.pick ? ' is-wrong' : '') : ''), label(o), () => { if (st.done) return; st.done = true; st.pick = o; if (o === right) { st.score++; if (st.score > st.best) { st.best = st.score; store.set('lg.best.' + mode, st.best); } } else st.score = 0; overlay.refresh(view); }); if (mode === 'country') b.prepend(flagNode(o, 'fl fl-lg')); g.append(b); }
      body.append(g);
      if (st.done) { const a = el('div', 'hero-actions'); a.append(btn('btn btn-primary', 'התחנה הבאה', next), btn('btn btn-ghost', 'להוסיף למועדפים', () => LG.toggleFav(st.cur))); body.append(el('p', 'game-a', `${st.pick === right ? 'נכון!' : 'לא הפעם.'} זו ${st.cur.name}, ${cName(st.cur.cc)}.`), a); }
      else body.append(btn('link-btn', 'לדלג על התחנה', next));
    } };
  overlay.open(view).then(next);
}

/* ---------- explore mode: turn the globe, the station under the crosshair plays ---------- */
const explore = (() => {
  const ui = $('#explore'); let layer = null, run = 0, lastId = '';
  const tune = debounce(async centre => {
    if (!layer) return; const my = ++run; const z = globe.zoom();
    try { globe.addDots(visible(await radioSearch({ geo_lat: centre[1], geo_long: centre[0], geo_distance: Math.round(600000 / z), has_geo_info: 'true' }, 80)).filter(s => s.pos)); } catch { /* keep what we have */ }
    if (my !== run || !layer) return;
    const d = globe.nearestDot(90); const cc = globe.countryAt(centre[0], centre[1]);
    $('#exploreName').textContent = d ? d.name : 'אין תחנה מתחת לכוונת'; $('#exploreSub').replaceChildren(...(d || cc ? [flagNode(d ? d.cc : cc), cName(d ? d.cc : cc)] : ['סובבו עוד קצת']));
    if (d && d.id !== lastId) { lastId = d.id; player.play(d, null, { auto: true }); }
  }, 350);
  on('globe:moveend', c => tune(c));
  function open() { if (layer) return; scrollTo({ top: 0 }); document.body.classList.add('explore'); ui.hidden = false; layer = nav.push(() => { layer = null; close(true); }); globe.refresh(); tune(globe.center()); toast('סובבו את הגלובוס: התחנה שמתחת לכוונת מתנגנת'); }
  function close(fromPop) { document.body.classList.remove('explore'); ui.hidden = true; const l = layer; layer = null; if (l && !fromPop) nav.drop(l); setTimeout(() => globe.refresh(), 50); const cc = globe.countryAt(...globe.center()); if (cc) setCountry(cc, { fly: false }); }
  $('#exploreExit').addEventListener('click', () => close()); $('#exploreIn').addEventListener('click', () => globe.zoomBy(1.5)); $('#exploreOut').addEventListener('click', () => globe.zoomBy(1 / 1.5));
  on('mode:exit', () => layer && close());
  return { open, close, get on() { return !!layer; } };
})();

/* ---------- globe menu ---------- */
function timeSheet() {
  const r = el('input'); r.type = 'range'; r.min = -12; r.max = 12; r.step = 0.5; r.value = 0; r.setAttribute('aria-label', 'הזזת השעה'); const out = el('span', '', 'עכשיו');
  r.addEventListener('input', () => { const v = +r.value; globe.setTimeOffset(v); out.textContent = v === 0 ? 'עכשיו' : `${Math.abs(v)} שעות ${v > 0 ? 'קדימה' : 'אחורה'}`; });
  const box = el('label', 'sheet-range'); box.append(out, r);
  sheet.open('איפה יום ואיפה לילה', [{ icon: 'clock', label: 'חזרה לעכשיו', run: () => globe.setTimeOffset(0) }], { node: box, onClose: () => {} });
}
$('#globeMore').addEventListener('click', () => sheet.open('הגלובוס', [
  { icon: 'target', label: 'מצב חקירה במסך מלא', hint: 'התחנה שמתחת לכוונת מתנגנת', run: explore.open },
  { icon: 'dice', label: 'רולטת מדינות', run: globe.roulette },
  { icon: 'map', label: S.proj === 'flat' ? 'חזרה לגלובוס' : 'מפה שטוחה', run: () => setSetting('proj', S.proj === 'flat' ? 'globe' : 'flat') },
  { icon: 'chart', label: 'מפת חום של תחנות', on: S.mapMode === 'heat', run: () => setSetting('mapMode', S.mapMode === 'heat' ? 'none' : 'heat') },
  { icon: 'globe', label: 'המדינות שהאזנתי להן', on: S.mapMode === 'visited', run: () => setSetting('mapMode', S.mapMode === 'visited' ? 'none' : 'visited') },
  { icon: 'clock', label: 'להזיז את השעה', hint: 'איפה יום ואיפה לילה', run: timeSheet },
  { icon: 'locate', label: 'תחנות קרובות אליי', run: nearMe },
  { icon: 'home', label: 'איפוס התצוגה', run: globe.reset },
  { icon: 'camera', label: 'שמירת הגלובוס כתמונה', run: globe.exportPng },
  { icon: 'gear', label: 'כל הגדרות הגלובוס', run: () => LG.openSettings('הגלובוס') },
]));
$('#surpriseMore').addEventListener('click', surpriseMenu);

/* ---------- search with filters, recents and voice ---------- */
function openSearch(q0 = '') {
  const st = { kind: '', cc: '', lang: '', hq: '', cat: '' }; const recents = () => store.get('lg.searches', []);
  const remember = debounce(q => { if (q.length >= 2) store.set('lg.searches', [q, ...recents().filter(x => x !== q)].slice(0, 10)); }, 1500);
  const view = { title: 'חיפוש', placeholder: 'תחנה, ערוץ או מדינה', focus: true, q: q0,
    tools() {
      const again = () => overlay.refresh(view); const t = [seg([['', 'הכול'], ['radio', 'רדיו'], ['tv', 'טלוויזיה']], st.kind, v => { st.kind = v; again(); })];
      const ccs = [...new Set([state.cc, ...state.visited, 'IL', 'US', 'GB', 'FR', 'DE'])].filter(c => BY_A2[c]);
      t.push(selectNode([['', 'כל המדינות'], ...ccs.map(c => [c, cName(c)])], st.cc, v => { st.cc = v; again(); }, 'מדינה'));
      if (st.kind !== 'tv') t.push(selectNode([['', 'כל השפות'], ...LANGS.map(l => [l[1], l[2]])], st.lang, v => { st.lang = v; again(); }, 'שפה'), selectNode([['', 'כל איכות'], ['128', '128 kbps ומעלה'], ['256', '256 kbps ומעלה']], st.hq, v => { st.hq = v; again(); }, 'איכות'));
      if (st.kind !== 'radio') t.push(selectNode([['', 'כל הקטגוריות'], ...Object.entries(TV_CAT)], st.cat, v => { st.cat = v; again(); }, 'קטגוריה'));
      const SR = window.SpeechRecognition || window.webkitSpeechRecognition;
      if (SR) t.push(btn('tool-btn', 'חיפוש קולי', () => { try { const r = new SR(); r.lang = 'he-IL'; r.onresult = e => { const txt = e.results[0][0].transcript; overlay.input.value = txt; view.q = txt; again(); }; r.onerror = () => toast('לא הצלחנו לשמוע. נסו שוב'); r.start(); toast('מקשיבים…'); } catch { toast('החיפוש הקולי לא זמין'); } }, 'mic'));
      if (view.q && view.q.length >= 2) t.push(btn('tool-btn' + (isPinned({ k: 'q', v: view.q }) ? ' is-on' : ''), 'הצמדת החיפוש', () => { togglePin({ k: 'q', v: view.q, title: `חיפוש: ${view.q}` }); again(); }, 'pin'));
      return t;
    },
    render(b, q) {
      if (q.length < 2) {
        const chips = (title, list, x) => { if (!list.length) return; const w = el('div', 'tags tags-start'); for (const s of list) w.append(btn('tag', s, () => { overlay.input.value = s; view.q = s; overlay.refresh(view); })); b.append(el('h3', 'group-title', title), w); if (x) b.append(btn('link-btn', 'ניקוי החיפושים האחרונים', () => { store.set('lg.searches', []); overlay.refresh(view); })); };
        chips('חיפשתם לאחרונה', recents(), true); chips('רעיונות', ['BBC', 'גלגלצ', 'Jazz', 'כאן', 'News', 'Radio Paradise', 'Classic', 'Kids', 'NASA', 'Lounge']);
        b.append(el('p', 'empty', 'אפשר לסנן לפי מדינה, שפה, איכות וקטגוריה, ולהצמיד חיפוש לדף הבית.')); return;
      }
      remember(q);
      searchResults(b, q, { kind: st.kind, cc: st.cc, cat: st.cat, radio: { ...(st.cc ? { countrycode: st.cc } : {}), ...(st.lang ? { language: st.lang } : {}), ...(st.hq ? { bitrateMin: st.hq } : {}) } });
    } };
  overlay.open(view);
}

/* ---------- command palette ---------- */
LG.commands = LG.commands || [];
function openPalette() {
  const view = { title: 'לוח פקודות', placeholder: 'מה לעשות? מדינה, ז\'אנר, מועדף או פעולה', focus: true,
    render(b, q) {
      const ql = q.toLowerCase(); const hit = s => !q || s.toLowerCase().includes(ql); const out = [];
      for (const c of LG.commands) if (hit(c.label)) out.push({ icon: c.icon || 'play', label: c.label, hint: c.hint || 'פעולה', run: c.run });
      if (q) {
        for (const f of [...state.favs, ...state.custom].filter(f => hit(f.alias || f.name)).slice(0, 6)) out.push({ icon: 'star', label: f.alias || f.name, hint: 'מהספרייה', run: () => player.play(f, state.favs) });
        for (const c of Object.values(BY_A2).filter(c => c.he.includes(q) || c.en.toLowerCase().includes(ql)).slice(0, 6)) out.push({ icon: 'globe', label: c.he, hint: 'מדינה', run: () => setCountry(c.a2) });
        for (const [t, name] of Object.entries(TAGS).filter(([t, n]) => n.includes(q) || t.includes(ql)).slice(0, 5)) out.push({ icon: 'wave', label: 'רדיו: ' + name, hint: "ז'אנר", run: () => openDesc({ k: 'tag', v: t }) });
        for (const [c, name] of Object.entries(TV_CAT).filter(([, n]) => n.includes(q)).slice(0, 4)) out.push({ icon: 'pip', label: 'טלוויזיה: ' + name, hint: 'קטגוריה', run: () => openDesc({ k: 'cat', v: c }) });
        out.push({ icon: 'search', label: `חיפוש "${q}" בכל השידורים`, hint: 'חיפוש', run: () => openSearch(q) });
      }
      const list = el('div', 'palette');
      out.slice(0, 40).forEach((a, i) => { const x = el('button', 'sheet-item' + (i === 0 && q ? ' is-on' : '')); x.type = 'button'; x.innerHTML = ICON[a.icon] || ''; x.append(el('span', '', a.label), el('small', '', a.hint)); x.addEventListener('click', async () => { await overlay.back(); a.run(); }); list.append(x); });
      b.append(list);
    } };
  overlay.open(view).then(() => { overlay.input.onkeydown = e => { if (e.key === 'Enter' && overlay.top() === view) { const first = $('.palette .sheet-item'); if (first) first.click(); } }; });
}
addEventListener('keydown', e => { if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') { e.preventDefault(); openPalette(); } });

/* ---------- registry: browse tiles, settings, commands, keys ---------- */
hooks.browse.push(({ section }) => {
  section('לגלות', [tile('מצב חקירה', async () => { await overlay.closeAll(); explore.open(); }, 'התחנה שמתחת לכוונת מתנגנת', 'target'), tile('מסע סביב העולם', async () => { await overlay.closeAll(); tour.start(); }, 'מדינה חדשה כל כמה שניות', 'compass'), tile('נחשו את המדינה', () => openGame('country'), 'משחק האזנה', 'game'), tile('נחשו את השפה', () => openGame('lang'), 'משחק האזנה', 'game'), tile('קרוב אליי', nearMe, 'לפי המיקום שלכם', 'locate'), tile('שעון עולמי', worldClock, '', 'clock'), tile('רולטת מדינות', async () => { await overlay.closeAll(); scrollTo({ top: 0 }); globe.roulette(); }, '', 'dice')]);
  section('לפי מצב רוח', Object.entries(MOODS).map(([k, v]) => tile(v[0], () => openDesc({ k: 'mood', v: k }))));
  section('לפי עשור', DECADES.map(([t, name]) => tile(name, () => openDesc({ k: 'tag', v: t, title: 'רדיו: ' + name }))));
});
hooks.settings.push(({ startGroup: g, toggle, action, range }) => {
  toggle(g, 'cInfo', 'חלונית "על המדינה"', 'שעון מקומי, מזג אוויר, שפות, מטבע, שכנות ותקציר מוויקיפדיה');
  toggle(g, 'weather', 'מזג אוויר בבירה', 'נתונים מ־Open-Meteo');
  toggle(g, 'heroPhoto', 'תמונת רקע של המדינה', 'תמונה מוויקיפדיה מאחורי שם המדינה');
  toggle(g, 'spot', 'הבחירות של היום', 'הערוץ הבולט במדינה, תחנת היום ומדינת היום');
  action(g, 'עריכת דף הבית', 'הסתרת קבוצות של שורות וסידור הרשימות המוצמדות', 'עריכה', openHomeEditor);
  range(g, 'tourSec', 'קצב המסע סביב העולם', 20, 180, 5, 'כמה שניות נשארים בכל מדינה');
});
LG.commands.push(
  { label: 'הפתיעו אותי', icon: 'dice', run: () => LG.surprise() }, { label: 'תפריט ההפתעות', icon: 'dice', run: surpriseMenu }, { label: 'מצב חקירה בגלובוס', icon: 'target', run: explore.open }, { label: 'מסע סביב העולם', icon: 'compass', run: tour.start },
  { label: 'רולטת מדינות', icon: 'dice', run: globe.roulette }, { label: 'נחשו את המדינה', icon: 'game', run: () => openGame('country') }, { label: 'נחשו את השפה', icon: 'game', run: () => openGame('lang') }, { label: 'תחנות קרובות אליי', icon: 'locate', run: nearMe },
  { label: 'שעון עולמי', icon: 'clock', run: worldClock }, { label: 'עריכת דף הבית', icon: 'edit', run: openHomeEditor }, { label: 'בחירת מדינה', icon: 'globe', run: () => LG.openCountries() }, { label: 'גלו', icon: 'compass', run: () => LG.views.browse() },
  { label: 'הספרייה שלי', icon: 'star', run: () => LG.openLibrary() }, { label: 'הסטטיסטיקות שלי', icon: 'chart', run: () => LG.openStats() }, { label: 'הדרכון שלי', icon: 'globe', run: () => LG.openPassport() }, { label: 'אקולייזר', icon: 'sliders', run: () => LG.openEq() },
  { label: 'רעש רקע מרגיע', icon: 'wave', run: () => LG.noiseSheet() }, { label: 'טיימר שינה', icon: 'moon', run: LG.sleepSheet }, { label: 'הגדרות', icon: 'gear', run: () => LG.openSettings() }, { label: 'מפה שטוחה או גלובוס', icon: 'map', run: () => setSetting('proj', S.proj === 'flat' ? 'globe' : 'flat') },
  { label: 'העברה למכשיר אחר', icon: 'qr', run: () => LG.transfer() }, { label: 'הוספת תחנה משלי', icon: 'plus', run: () => LG.editCustom() }, { label: 'ניגון מכתובת', icon: 'link', run: () => LG.playUrl() }, { label: 'עצירת הניגון', icon: 'x', run: () => player.stop() },
);
LG.keys.push({ key: 'x', desc: 'מצב חקירה בגלובוס', run: () => !overlay.isOpen && (explore.on ? explore.close() : explore.open()) }, { key: 'g', desc: 'משחק ניחושים', run: () => !overlay.isOpen && openGame() }, { key: 'k', label: 'Ctrl+K', desc: 'לוח פקודות', when: () => false, run: () => {} });
Object.assign(LG.views, { search: openSearch, palette: openPalette, game: () => openGame(), explore: explore.open, home: openHomeEditor, clock2: worldClock });
Object.assign(LG, { MOODS, tour, explore, openGame, nearMe, surpriseMenu, openHomeEditor, worldClock, openPalette, togglePin, isPinned, renderInfo, renderSpot, greeting });
on('boot', q => { renderInfo(); renderSpot(); if (q.get('do') === 'surprise') LG.surprise(); if (q.get('do') === 'tour') tour.start(); if (q.get('filter')) { const c = $(`.chip[data-filter="${q.get('filter')}"]`); if (c) c.click(); } });
})();
