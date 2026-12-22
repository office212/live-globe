/* Runs the website's own import, export and link code (js/library.js, app.js, js/search.js, unchanged) in Node, against files the app wrote,
   and makes the files the app is tested with.
     node android/tools/interop.js make   writes app/src/test/resources/site-*.{json,txt,m3u}, as the website makes them
     node android/tools/interop.js check  reads app/build/interop/app-*, written by ParityLibraryTest, the way the website would
   ParityLibraryTest covers the other direction. */
'use strict';
const fs = require('fs'), path = require('path'), vm = require('vm'), assert = require('assert');
const root = path.join(__dirname, '..', '..'); const read = f => fs.readFileSync(path.join(root, f), 'utf8');
const FIX = path.join(root, 'android/app/src/test/resources'), OUT = path.join(root, 'android/app/build/interop');
const between = (s, a, b) => { const i = s.indexOf(a); assert(i >= 0, 'not in the website any more: ' + a); const j = s.indexOf(b, i); assert(j > i, 'end not found: ' + b); return s.slice(i, j); };

/** a fresh browser with the site's code: its own state, storage and settings */
function site(opts = {}) {
  const g = { console, URL, URLSearchParams, Blob, Response, CompressionStream: opts.noGzip ? undefined : CompressionStream, DecompressionStream, TextEncoder, TextDecoder, btoa, atob, Uint8Array, location: { origin: 'https://office212.github.io', pathname: '/live-globe/', hash: '' } };
  g.window = g; vm.createContext(g);
  g.LG_CATALOG = JSON.parse(read('data/catalog.json'));
  const run = c => vm.runInContext(c, g); run(read('countries.js')); run(read('aliases.js')); run(read('js/search.js'));
  const app = read('app.js'), lib = read('js/library.js');
  const defaults = ['js/fx.js', 'js/tvplus.js', 'js/discover.js', 'js/modes.js'].map(f => /\ndefaults\((\{[^\n]*\})\);/.exec(read(f))[1]);
  run(`var LGS = window.LGS; var saved = {}; var toasts = [];
    var store = { get: (k, d) => k in saved ? JSON.parse(saved[k]) : d, set: (k, v) => { saved[k] = JSON.stringify(v); } };
    var toast = m => toasts.push(m), renderRows = () => {}, emit = () => {}, refreshLocalRows = () => {}, num = String, el = () => ({}), page = () => {}, btn = () => ({}), addEventListener = () => {};
    var state = { favs: [], custom: [], hidden: new Set(), recent: [] };`);
  run(between(app, 'const BY_A2 = {};', '\nconst flag ='));
  run(between(app, 'const TAGS = {', '\nconst BROWSE_TAGS')); run(between(app, 'const TV_CAT = {', '\nconst LANGS')); run(between(app, 'const FAME =', '\n'));
  run(between(app, "const DEF = {", '\nconst S = {')); run(`${defaults.map(d => `Object.assign(DEF, ${d});`).join('')} var S = JSON.parse(JSON.stringify(DEF)); var LG = { DEF, saveSettings() {}, applySettings() {}, globe: { refresh() {} } };`);
  run(between(app, 'const qNum =', '\nfunction tvList(')); run(between(app, 'const shuffle =', '\n')); run(between(app, 'const slim =', '\n'));
  run(between(app, 'function shareUrl(', '\nfunction shareLink('));
  run(between(lib, 'let cols =', 'function colSheet(')); run(between(lib, 'const esc =', '\n')); run(between(lib, 'const safeName =', '\n'));
  run(between(lib, 'const EXPORTS = {', 'const exportSheet =')); run(between(lib, 'const okItem =', 'async function importFile('));
  run(between(lib, 'const b64 =', 'async function transfer('));
  run(`var api = { state, S, DEF, saved, toasts, get cols() { return cols; }, setCols: c => { cols = c; }, newCol, backup, restore, pack, unpack, importPlaylist, EXPORTS, shareUrl, parseM3U, slim };`);
  return g.api;
}
const plain = x => JSON.parse(JSON.stringify(x));

/** a website library with a bit of everything */
function filled(opts) {
  const s = site(opts);
  const radio = { id: 'r:9617a958-0601-11e8-ae97-52543be04c81', kind: 'radio', uuid: '9617a958-0601-11e8-ae97-52543be04c81', name: 'גלגלצ', orig: 'Galgalatz', canon: 'glglz', url: 'https://glzwizzlv.bynetcdn.com/glglz_mp3', logo: '', cc: 'IL', tags: ['pop', 'hits'], hls: false, bitrate: 128, codec: 'MP3', home: 'https://glz.co.il/', pos: [34.75, 32.05], region: 'Tel Aviv', lang: 'hebrew' };
  const tv = s.parseM3U(read('android/app/src/test/resources/il.m3u')); const kan = tv.find(t => t.canon === 'kan-11'); assert(kan, 'כאן 11');
  const own = { id: 'c:https://example.com/live.m3u8', kind: 'tv', name: 'הערוץ של השכונה', url: 'https://example.com/live.m3u8', logo: '', cc: '', tags: [], group: '', hls: true, custom: true };
  const favs = [{ ...s.slim(radio), alias: 'הרדיו שלי', note: 'בבוקר "מוקדם"', pin: true }, { ...s.slim(kan), alias: '', note: '' }, s.slim(own)];
  s.state.favs = favs; s.state.custom = [own]; s.newCol('בוקר', [radio, kan]); s.newCol('ריק', []);
  s.state.hidden.add('r:hidden'); s.saved['lg.pins'] = JSON.stringify([{ k: 'tag', v: 'jazz', title: "רדיו: ג'אז" }, { k: 'cat', v: 'kids' }]); s.saved['lg.followC'] = JSON.stringify(['FR', 'JP']);
  Object.assign(s.S, { theme: 'light', accent: 'custom', accentCustom: '#336699', skin: 'neon', mapMode: 'heat', homeAll: true, listView: 'large', spinSpeed: 3, grat: false, home: 'IL', start: 'fixed', startCc: 'FR', volume: 0.6, eq: [3, 0, -2, 0, 5], hideCats: ['shop', 'religious'], hideGroups: ['world'], stillHours: 2, tourSec: 60, pin: '1234', tvFit: 'cover', saver: true });
  return s;
}

async function make() {
  const s = filled();
  const w = (n, t) => fs.writeFileSync(path.join(FIX, n), t);
  w('site-backup.json', s.EXPORTS.json[1]());
  w('site-link.txt', 'https://office212.github.io/live-globe/#import=' + await s.pack(s.backup()));
  w('site-link-plain.txt', 'https://office212.github.io/live-globe/#import=' + await filled({ noGzip: true }).pack(s.backup())); // a browser without gzip: the "j" form
  w('site-share.json', JSON.stringify(s.state.favs.map(f => s.shareUrl(f)), null, 1));
  // what the site itself reads from a playlist, to compare with the app
  const m3u = '\ufeff#EXTM3U\r\n#EXTINF:-1 tvg-id="Kan11.il@SD" tvg-logo="https://a.example/k.png" group-title="News;General",כאן 11 (720p) [Geo-blocked]\r\nhttps://a.example/kan.m3u8\r\n#EXTINF:-1,Radio, with a comma\nhttps://a.example/live.mp3\n#EXTINF:-1 tvg-id="BBC.uk",BBC\n#EXTVLCOPT:http-user-agent=x\nhttps://a.example/bbc\nhttps://a.example/bare-fm\n#EXTINF:-1,plain\nhttp://a.example/plain.mp3\n#EXTINF:-1 group-title="XXX",no\nhttps://a.example/x\n#EXTINF:-1,again\nhttps://a.example/live.mp3\n';
  w('site-playlist.m3u', m3u); const p = site(); p.importPlaylist(m3u, 'הרשימה שלי.m3u8');
  w('site-playlist.json', JSON.stringify({ name: p.cols[0].name, items: p.cols[0].items.map(i => ({ id: i.id, kind: i.kind, name: i.name, url: i.url, logo: i.logo, cc: i.cc, ch: i.ch })) }, null, 1));
  console.log('website files written to', FIX);
}

async function check() {
  const o = n => fs.readFileSync(path.join(OUT, n), 'utf8'); const want = JSON.parse(o('app-expected.json'));
  for (const [what, data] of [['backup file', JSON.parse(o('app-backup.json'))], ['transfer link', await site().unpack(o('app-link.txt').split('#import=')[1])]]) {
    const s = site(); s.restore(data);
    assert.deepStrictEqual(plain(s.state.favs.map(f => f.id)), want.favs, what); assert.deepStrictEqual(plain(s.state.favs.filter(f => f.pin).map(f => f.id)), want.pinned);
    assert.strictEqual(s.state.favs[0].alias, want.alias); assert.strictEqual(s.state.favs[0].note, want.note); assert.deepStrictEqual(plain(s.state.favs[0].pos), want.pos);
    assert.deepStrictEqual(plain(s.state.custom.map(c => c.id)), want.custom);
    assert.deepStrictEqual(plain(s.cols.map(c => [c.name, c.items.map(i => i.id)])), want.cols);
    assert.deepStrictEqual(JSON.parse(s.saved['lg.pins']).map(p => p.k + ':' + p.v), want.pins); assert.deepStrictEqual(JSON.parse(s.saved['lg.followC']), want.followC);
    for (const k in want.settings) assert.deepStrictEqual(plain(s.S[k]), want.settings[k], `${what}: setting ${k}`);
    // every setting the app sends has the type the site expects: a wrong one would be dropped without a word
    for (const k in data.settings) { assert(k in s.DEF, 'the site has no setting ' + k); assert.strictEqual(typeof data.settings[k], typeof s.DEF[k], 'type of ' + k); }
    console.log('ok: the website reads the app\'s', what, `(${s.state.favs.length} favourites, ${s.cols.length} collections)`);
    // the same channel found on the site is the same favourite, so its star is on
    const live = s.parseM3U(read('android/app/src/test/resources/il.m3u')).find(t => t.canon === 'kan-11'); assert(s.state.favs.some(f => f.id === live.id), 'the site sees כאן 11 as a favourite');
  }
  const p = site(); p.importPlaylist(o('app-favourites.m3u'), 'favorites.m3u'); assert.deepStrictEqual(plain(p.cols[0].items.map(i => i.url)), want.m3u); console.log('ok: the website reads the app\'s M3U');
  for (const [l, q] of Object.entries(JSON.parse(o('app-share.json')))) { const u = new URL(l); assert.strictEqual(u.origin + u.pathname, 'https://office212.github.io/live-globe/'); assert.deepStrictEqual(Object.fromEntries(u.searchParams), q); }
  console.log('ok: the website reads the app\'s share links');
}
({ make, check }[process.argv[2]] || (() => { console.log('make | check'); process.exitCode = 2; }))().catch?.(e => { console.error(e); process.exitCode = 1; });
