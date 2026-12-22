// What the website answers, for ParityTvSearchTest: runs the site's own search code (js/search.js and the functions
// taken as they are from app.js) over fixed lists and writes src/test/resources/search-site.json.
//   node android/app/src/test/node/search-site.mjs           use the saved lists
//   node android/app/src/test/node/search-site.mjs --fetch   download Radio Browser's answers and a cut of the world TV list first
import fs from 'node:fs'; import path from 'node:path'; import { fileURLToPath } from 'node:url'; import vm from 'node:vm'; import { execFileSync } from 'node:child_process';
const here = path.dirname(fileURLToPath(import.meta.url)); const root = path.resolve(here, '../../../../..'); const res = path.resolve(here, '../resources');
const read = f => fs.readFileSync(f, 'utf8');
export const QUERIES = ['קול ברמה', 'גלגלצ', 'גלגלץ', 'גלצ', 'גלי צהל', 'גלי צה"ל', 'בי בי סי', 'כאן', 'כאן 11', 'ערוץ 11', 'ערוץ 12', 'קשת', 'רשת 13', 'עכשיו 14', 'כאן גימל', 'רדיו 103', '100fm', 'אקו 99', 'קול חי', 'סי אן אן', 'פראנס 24', 'נאסא',
  'jazz', 'BBC', 'bbc news', 'CNN', 'News', 'Radio Paradise', 'Classic', 'NASA', 'Kids', 'galgalatz', 'kan', 'euronews', 'al jazeera', 'גלגלצצ', 'קול ברמע', 'כאן יא', 'galgalats', 'radio paradize', 'jaz', 'zzqqxx'];
const catalog = JSON.parse(read(path.join(root, 'data/catalog.json')));
const ctx = { console, URLSearchParams, setTimeout, clearTimeout }; ctx.globalThis = ctx; ctx.LG_ALIASES = catalog.aliases; vm.createContext(ctx);
vm.runInContext(read(path.join(root, 'js/search.js')), ctx);
const app = read(path.join(root, 'app.js'));
// a function or const, cut out of app.js by its braces
function cut(start) { const i = app.indexOf(start); if (i < 0) throw new Error('not in app.js: ' + start); let d = 0, seen = false; for (let j = app.indexOf('{', i + start.length - 1); j < app.length; j++) { if (app[j] === '{') { d++; seen = true; } if (app[j] === '}' && --d === 0 && seen) return app.slice(i, j + 1); } }
const line = start => { const i = app.indexOf('\n' + start) + 1; if (!i) throw new Error('not in app.js: ' + start); return app.slice(i, app.indexOf('\n', i)); };
const LATIN = ctx.LGS.aliasQueries;
const apiQueries = [...new Set(QUERIES.flatMap(q => [q, ...LATIN(q)]))];
const KEEP = ['stationuuid', 'name', 'url', 'url_resolved', 'favicon', 'tags', 'countrycode', 'state', 'language', 'codec', 'bitrate', 'hls', 'clickcount', 'votes', 'clicktrend', 'geo_lat', 'geo_long', 'homepage'];
if (process.argv.includes('--fetch')) {
  const get = u => execFileSync('curl', ['-sfL', '-m', '60', '--retry', '3', u], { maxBuffer: 1e9 }).toString();
  const api = {};
  for (const q of apiQueries) api[q] = JSON.parse(get('https://de1.api.radio-browser.info/json/stations/search?' + new URLSearchParams({ hidebroken: 'true', is_https: 'true', order: 'clickcount', reverse: 'true', limit: 80, offset: 0, name: q })))
    .map(s => Object.fromEntries(KEEP.filter(k => s[k] !== null && s[k] !== '').map(k => [k, k === 'favicon' ? 'https://x/l.png' : k === 'homepage' ? 'https://x/' : s[k]])));
  fs.writeFileSync(path.join(res, 'search-radio.json'), JSON.stringify(api));
  // the world TV list, cut to what the queries can touch plus every 25th channel
  const lines = get('https://iptv-org.github.io/iptv/index.m3u').split('\n'); const out = ['#EXTM3U']; let block = [], n = 0;
  const words = QUERIES.flatMap(q => [q, ...LATIN(q)]).map(w => ctx.LGS.norm(w)).filter(w => /^[a-z0-9]{2,}$/.test(w));
  for (const l of lines) { if (l.startsWith('#EXTM3U') || !l.trim()) continue; block.push(l); if (l[0] === '#') continue; const nm = ctx.LGS.norm((block[0].split(',').pop() || '')); if (n++ % 25 === 0 || words.some(w => nm.includes(w)) || /\.il[@"]/.test(block[0])) out.push(...block.map(x => x.replace(/tvg-logo="[^"]+"/, 'tvg-logo="https://x/l.png"'))); block = []; }
  fs.writeFileSync(path.join(res, 'search-tv.m3u'), out.join('\n') + '\n');
}
const il = JSON.parse(read(path.join(res, 'il.json'))).filter(s => /^https:/.test(s.url_resolved || s.url)).sort((a, b) => b.clickcount - a.clickcount);
Object.assign(ctx, { IL: il, API: JSON.parse(read(path.join(res, 'search-radio.json'))), TVIL: read(path.join(res, 'il.m3u')), TVALL: read(path.join(res, 'search-tv.m3u')), COUNTRY_ROWS: catalog.countries });
vm.runInContext(`
const BY_A2 = {}; for (const [n, c] of Object.entries(COUNTRY_ROWS)) BY_A2[c[0]] = { num: n, a2: c[0], he: c[1], en: c[3] };
const state = { cc: 'IL' }; const S = {}; const shuffle = a => a; const visible = l => l; const qNum = q => parseInt(q, 10) || 0; const dead = new Set();
${line('const TV_CAT')}
${line('const FAME')}
${cut('function toRadio(s) {')}
${cut('function canonise(it) {')}
${cut('function cleanRadio(rawList) {')}
${cut('function withBuiltins(list, cc) {')}
${cut('function parseM3U(text, { strict = true } = {}) {').slice(0)}
${cut('function tvSort(list, sort) {')}
const radioSearch = async p => cleanRadio(p.name !== undefined ? API[p.name] || [] : IL);
const radioPool = async cc => withBuiltins(await radioSearch({ countrycode: cc }), cc);
const tvCountry = async cc => cc === 'IL' ? parseM3U(TVIL) : []; const tvList = async () => parseM3U(TVALL);
${cut('async function searchFind(q, extra = {}) {')}
`.replace('parseM3U(text, { strict = true } = {}) ', 'parseM3U(text, { strict = true } = {}) '), ctx);
const out = {};
for (const q of QUERIES) {
  const r = await vm.runInContext('searchFind', ctx)(q, {});
  const tid = i => i.ch ? 't:' + i.ch.toLowerCase() : i.id.toLowerCase(); const uniq = l => [...new Set(l)];
  out[q] = { best: uniq(r.best.map(i => i.kind === 'tv' ? tid(i) : i.id)), radio: r.radio.map(i => i.id), names: r.radio.map(i => i.name), tv: uniq(r.tv.map(tid)), near: ctx.LGS.aliasNear(q).map(a => a.he) };
}
fs.writeFileSync(path.join(res, 'search-site.json'), JSON.stringify(out, null, 0));
for (const q of QUERIES) console.log(q, '| best', out[q].best.length, '| radio', out[q].radio.length, '| tv', out[q].tv.length, '| near', out[q].near.join(', '));
