/* Live Globe: search helpers. Pure functions, no DOM, so the same file runs in the page and in Node tests.
   Three layers: the Hebrew alias dictionary (aliases.js), normalised matching, and a Hebrew-to-Latin consonant skeleton. */
(function (root) {
'use strict';
const ALIASES = root.LG_ALIASES || [];
const FINALS = { 'ך': 'כ', 'ם': 'מ', 'ן': 'נ', 'ף': 'פ', 'ץ': 'צ' };
const QUOTES = /['"`´\u2018\u2019\u201c\u201d\u05f3\u05f4]/g;
const isHe = s => /[\u05d0-\u05ea]/.test(s || '');
const fold = s => String(s || '').toLowerCase().normalize('NFKD').replace(/[\u0300-\u036f\u0591-\u05c7]/g, '').replace(/[ךםןףץ]/g, c => FINALS[c]);
// letters and digits only: quotes, hyphens, dots and spaces never matter ("גלי צה״ל" = "גליצהל", "גלגלץ" = "גלגלצ")
const norm = s => fold(s).replace(/[^\p{L}\p{N}]+/gu, '');
// words kept apart, used for dictionary name patterns and for the skeleton
const words = s => fold(s).replace(QUOTES, '').replace(/[^\p{L}\p{N}.]+/gu, ' ').replace(/\s*\.\s*(?!\d)/g, ' ').trim();

/* ---- consonant skeleton: "קול ברמה" and "Kol Barama" both become "kl brm" ---- */
const HE = { 'א': '', 'ב': 'b', 'ג': 'g', 'ד': 'd', 'ה': 'h', 'ו': '', 'ז': 'z', 'ח': 'h', 'ט': 't', 'י': '', 'כ': 'k', 'ל': 'l', 'מ': 'm', 'נ': 'n', 'ס': 's', 'ע': '', 'פ': 'p', 'צ': 'z', 'ק': 'k', 'ר': 'r', 'ש': 's', 'ת': 't' };
const squeeze = s => s.replace(/(.)\1+/g, '$1');
function skelWord(w) {
  if (/^\d+$/.test(w)) return w;
  let out;
  if (isHe(w)) {
    w = w.replace(/ה$/, '');
    out = [...w].map((c, i) => (c === 'ו' && i === 0 && w.length > 1 ? 'b' : (HE[c] != null ? HE[c] : (/[a-z0-9]/.test(c) ? c : '')))).join('');
  } else {
    out = w.replace(/sch|sh/g, 's').replace(/tch/g, 'c').replace(/ch|kh/g, 'h').replace(/tz|ts/g, 'z').replace(/ph/g, 'p').replace(/th/g, 't').replace(/ck|q|c/g, 'k').replace(/x/g, 'ks')
      .replace(/[fp]/g, 'p').replace(/[vw]/g, 'b').replace(/[aeiouyj]/g, '').replace(/h$/, '');
  }
  return squeeze(out);
}
const skeleton = s => words(s).replace(/\./g, '').split(' ').map(skelWord).filter(Boolean);
// every query word has to find a word in the name: equal, or a prefix when the query word is long enough
function skelMatch(qs, ns) {
  if (!qs.length || qs.join('').length < 2) return false;
  return qs.every(q => ns.some(n => n === q || (q.length >= 3 && n.startsWith(q))));
}

/* ---- duplicates and junk ---- */
const KEEP_PARAM = /^(id|sid|station|stream|channel|ch|mount|s|c|name|radio)$/i;
function urlKey(url) {
  let u = String(url || '').trim(); let query = '';
  const qi = u.search(/[?#]/); if (qi >= 0) { query = u.slice(qi + 1).split('#')[0]; u = u.slice(0, qi); }
  u = u.toLowerCase().replace(/^https?:\/\//, '').replace(/^www\./, '').replace(/:443(?=\/|$)/, '')
    .replace(/^\d+\.live\.streamtheworld\.com\//, 'stw/').replace(/^playerservices\.streamtheworld\.com\/api\/livestream-redirect\//, 'stw/')
    .replace(/\/(icecast\.audio|playlist\.m3u8|index\.m3u8|master\.m3u8|chunklist\.m3u8)$/, '').replace(/\/+$/, '');
  const keep = query.split('&').filter(p => KEEP_PARAM.test(p.split('=')[0]) && p.includes('=')).sort();
  return keep.length ? u + '?' + keep.join('&').toLowerCase() : u;
}
// "????? ?????? - Prayer Radio" keeps its readable half; a name with nothing readable comes back empty
function cleanName(name) {
  let n = String(name || '').replace(/[\u0000-\u001f\ufffd]/g, ' ');
  if (/\?{2,}|\ufffd/.test(name || '')) n = n.replace(/\?{2,}/g, ' ').replace(/(^|\s)\?(?=\s|$)/g, ' ').replace(/^[\s\-–—|:,.·]+|[\s\-–—|:,.·]+$/g, '');
  n = n.replace(/\s+/g, ' ').trim();
  return norm(n).length >= 2 ? n : '';
}
const isJunkName = name => /\?{2,}|\ufffd/.test(name || '') || !cleanName(name);

/* ---- the dictionary ---- */
const aliasKeys = a => [a.he, ...(a.aka || [])].map(n => ({ n: norm(n), w: ' ' + words(n) + ' ' })).filter(k => k.n);
const rx = s => { try { return s ? new RegExp(s, 'i') : null; } catch { return null; } };
const STATIONS = ALIASES.filter(a => a.id).map((a, i) => ({ ...a, cc: a.cc || 'IL', order: i, _url: rx(a.url), _name: rx(a.name), keys: aliasKeys(a) }));
const QUERIES = ALIASES.filter(a => !a.id && a.q).map((a, i) => ({ ...a, order: i, keys: aliasKeys(a) }));
const BY_ID = Object.fromEntries(STATIONS.map(a => [a.id, a]));
const BY_CH = Object.fromEntries(STATIONS.filter(a => a.ch).map(a => [a.ch.toLowerCase(), a]));
// which dictionary line, if any, is this station or channel?
function canonOf(it) {
  if (it.kind === 'tv') return BY_CH[(it.ch || '').toLowerCase()] || null;
  const cc = it.cc || ''; const key = urlKey(it.url); const nm = words(it.name);
  for (const a of STATIONS) {
    if (a.kind !== 'radio' || (cc && a.cc !== cc)) continue;
    if ((a._url && a._url.test(key)) || (a._name && a._name.test(nm))) return a;
  }
  return null;
}
function keyScore(keys, nq, wq) {
  let best = 0;
  for (const k of keys) {
    let s = 0;
    if (k.n === nq) s = 100; else if (k.n.startsWith(nq)) s = 80 - Math.min(15, k.n.length - nq.length); else if (nq.length >= 3 && k.n.includes(nq)) s = 55;
    else if (k.n.length >= 2 && wq.includes(k.w)) s = 40 + Math.min(10, k.n.length); // the alias appears in the query as whole words: "רדיו גלצ"
    if (s > best) best = s;
  }
  return best;
}
// dictionary lines that answer a query, best first
function aliasFind(q, kind) {
  const nq = norm(q); if (nq.length < 2) return [];
  const wq = ' ' + words(q) + ' ';
  const hits = STATIONS.filter(a => !kind || a.kind === kind).map(a => ({ a, s: keyScore(a.keys, nq, wq) })).filter(x => x.s > 0).sort((x, y) => y.s - x.s || x.a.order - y.a.order);
  return hits.filter(x => x.s >= hits[0].s - 30).map(x => x.a); // weak matches drop out when a strong one exists
}
// Latin searches to run in place of a Hebrew name ("בי בי סי" -> "BBC")
function aliasQueries(q) {
  const nq = norm(q); if (nq.length < 2) return [];
  return QUERIES.map(a => ({ a, s: keyScore(a.keys, nq, ' ' + words(q) + ' ') })).filter(x => x.s >= 70).sort((x, y) => y.s - x.s).map(x => x.a.q);
}
function lev(a, b) {
  if (Math.abs(a.length - b.length) > 2) return 9;
  let prev = Array.from({ length: b.length + 1 }, (_, i) => i);
  for (let i = 1; i <= a.length; i++) { const cur = [i]; for (let j = 1; j <= b.length; j++) cur[j] = Math.min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1)); prev = cur; }
  return prev[b.length];
}
// "did you mean": dictionary names within a typo or two of the query
function aliasNear(q, max = 6) {
  const nq = norm(q); if (nq.length < 2) return [];
  const qs = skeleton(q).join('');
  const out = [];
  for (const a of [...STATIONS, ...QUERIES]) {
    let best = 9;
    for (const k of a.keys) { const d = lev(nq, k.n); if (d < best) best = d; }
    if (qs.length >= 3 && [a.he, ...(a.aka || [])].some(n => skeleton(n).join('') === qs)) best = Math.min(best, 1);
    if (best <= (nq.length <= 5 ? 1 : 2)) out.push({ a, d: best });
  }
  return out.sort((x, y) => x.d - y.d || x.a.order - y.a.order).slice(0, max).map(x => x.a);
}

/* ---- matching a query against a list of stations or channels ---- */
// 4 = the name is the query, 3 = the name starts with the query, 2 = contains it, 1 = sounds like it (Hebrew query, Latin name), 0 = no match
function scoreItem(it, q) {
  const nq = norm(q); if (nq.length < 2) return 0;
  const names = [it.name, it.orig, it.alias].filter(Boolean);
  for (const n of names) if (norm(n) === nq) return 4;
  for (const n of names) if (norm(n).startsWith(nq)) return 3;
  for (const n of names) if (norm(n).includes(nq)) return 2;
  if (isHe(q)) { const qs = skeleton(q); for (const n of names) if (!isHe(n) && skelMatch(qs, skeleton(n))) return 1; }
  return 0;
}
function matchList(list, q, min = 1) {
  return list.map((it, i) => ({ it, s: scoreItem(it, q), i })).filter(x => x.s >= min).sort((x, y) => y.s - x.s || x.i - y.i).map(x => x.it);
}

/* ---- merging duplicates: same dictionary line, then same stream address, then same name in the same country ---- */
function dedupe(items) {
  const groupOf = new Map(); const groups = [];
  for (const it of items) {
    const keys = [];
    if (it.canon) keys.push('c:' + it.canon);
    const uk = urlKey(it.url); if (uk) keys.push('u:' + uk);
    const nk = norm(it.orig || it.name); if (!it.canon && nk.length >= 3) keys.push('n:' + nk + '|' + (it.cc || ''));
    let g = null; for (const k of keys) if (groupOf.has(k)) { g = groupOf.get(k); break; }
    // a dictionary station never merges into another dictionary station just because a name looks alike
    if (g && it.canon && g.canon && g.canon !== it.canon) g = null;
    if (!g) { g = { items: [], keys: new Set(), canon: it.canon || '' }; groups.push(g); }
    g.items.push(it); if (it.canon && !g.canon) g.canon = it.canon;
    for (const k of keys) { g.keys.add(k); if (!groupOf.has(k)) groupOf.set(k, g); }
  }
  return groups.map(g => {
    const best = g.items.length === 1 ? g.items[0] : g.items.map((it, i) => ({ it, i, s: quality(it) })).sort((x, y) => y.s - x.s || x.i - y.i)[0].it;
    if (!best.canon && g.items.length > 1) { const nm = g.items.map((it, i) => ({ it, i, s: nameScore(it) })).sort((x, y) => y.s - x.s || (x.it === best ? -1 : y.it === best ? 1 : x.i - y.i))[0].it; if (nm !== best && nm.name !== best.name) { best.orig = best.orig || best.name; best.name = nm.name; } }
    const seen = new Set([best.url]); const alts = [];
    for (const o of g.items) if (!seen.has(o.url)) { seen.add(o.url); alts.push(o); }
    best.dk = [...g.keys]; if (alts.length) best.alts = alts.slice(0, 4).map(a => ({ ...a, alts: undefined, dk: undefined }));
    best.clicks = Math.max(...g.items.map(o => o.clicks || 0)); best.votes = Math.max(...g.items.map(o => o.votes || 0));
    if (!best.pos) { const p = g.items.find(o => o.pos); if (p) best.pos = p.pos; }
    if (!best.logo) { const l = g.items.find(o => o.logo); if (l) best.logo = l.logo; }
    return best;
  });
}
// words of the name that also appear in the stream address: "Radios 100FM - 100% Workout" on .../100Workout/ beats a bare "Radios 100FM"
const inUrl = it => { const path = urlKey(it.url).replace(/^[^/]*/, ''); return [...new Set(words(it.orig || it.name).split(' '))].filter(w => w.length >= 3 && /^[a-z0-9]+$/.test(w) && path.includes(w)).length; };
const nameScore = it => inUrl(it) - (isJunkName(it.orig || it.name) ? 8 : 0) - (/[^\p{L}\p{N}\s.\-–'&()+!%]/u.test(it.name) ? 0.5 : 0);
function quality(it) {
  return (it.logo ? 4 : 0) + (it.codec && !/unknown/i.test(it.codec) && !it.hls ? 1.5 : 0) + Math.min(it.bitrate || 0, 320) / 160 + Math.log10((it.clicks || 0) + 1) - (isJunkName(it.orig || it.name) ? 2 : 0);
}

const api = { ALIASES, STATIONS, QUERIES, BY_ID, isHe, fold, norm, words, skeleton, skelMatch, urlKey, cleanName, isJunkName, canonOf, aliasFind, aliasQueries, aliasNear, scoreItem, matchList, dedupe, quality, nameScore };
root.LGS = api;
if (typeof module !== 'undefined' && module.exports) module.exports = api;
})(typeof window !== 'undefined' ? window : globalThis);
