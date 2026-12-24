/* גלובוס חי — modes and app shell: car, clock, kids, TV navigation, profiles, alarms, onboarding, install, offline, about. */
(() => {
'use strict';
const { $, $$, el, btn, S, state, store, raw, on, emit, hooks, player, toast, sheet, ask, page, seg, overlay, defaults, setSetting, saveSettings, cName, flagNode, BY_A2, TV_CAT, TAGS, num, nav, syncLock, artNode, fetchT, radioApi, renderRows, defFrom, noMotion, ICON } = LG;
defaults({ kids: false, pin: '', hideCats: [], saver: false, tvMode: false, haptic: false, shake: false, tips: true, askProfile: false });

/* ---------- parental gate ---------- */
async function gate() {
  if (S.pin) { const v = await ask('קוד הורים', { type: 'password', placeholder: '4 ספרות' }); if (v === S.pin) return true; if (v !== null) toast('הקוד שגוי'); return false; }
  const a = 6 + Math.floor(Math.random() * 7), b = 4 + Math.floor(Math.random() * 6); const v = await ask(`שאלה להורים: כמה זה ${a} כפול ${b}?`, { type: 'number' });
  if (+v === a * b) return true; if (v !== null) toast('לא מדויק'); return false;
}
async function setKids(v) { if (!v && !(await gate())) return; setSetting('kids', v); document.body.classList.toggle('kids', v); renderRows(); toast(v ? 'מצב ילדים פעיל: רק תוכן לילדים' : 'יצאתם ממצב ילדים'); }
hooks.rows.push(defs => {
  if (S.kids) return [defs.find(d => d.id === 'favs'), ...['kids', 'animation', 'family', 'education'].map(c => defFrom({ k: 'cat', v: c })), defFrom({ k: 'tag', v: 'children' }), defFrom({ k: 'tag', v: 'kids', title: 'רדיו לילדים' })].filter(Boolean);
  return defs.filter(d => !(d.desc && d.desc.k === 'cat' && S.hideCats.includes(d.desc.v)));
});
hooks.visible.push(l => S.hideCats.length ? l.filter(i => !(i.kind === 'tv' && S.hideCats.includes(i.group))) : l);
function catsSheet() { sheet.open('קטגוריות טלוויזיה להסתרה', Object.entries(TV_CAT).map(([c, name]) => ({ icon: S.hideCats.includes(c) ? 'hide' : 'check', label: name, on: S.hideCats.includes(c), hint: S.hideCats.includes(c) ? 'מוסתרת' : '', run: () => { S.hideCats = S.hideCats.includes(c) ? S.hideCats.filter(x => x !== c) : [...S.hideCats, c]; saveSettings(); renderRows(); catsSheet(); } }))); }

/* ---------- full-screen modes: car and bedside clock ---------- */
const modeBox = $('#mode'); let modeLayer = null, modeT = 0, modeName = '';
function openMode(name, build) {
  closeMode(); modeName = name; modeBox.className = 'mode mode-' + name; modeBox.textContent = ''; build(modeBox); modeBox.hidden = false; document.body.classList.add('mode-on');
  modeLayer = nav.push(() => { modeLayer = null; closeMode(true); }); syncLock(); if (LG.syncWake) LG.syncWake();
}
function closeMode(fromPop) { if (modeBox.hidden) return; clearInterval(modeT); modeBox.hidden = true; modeBox.textContent = ''; modeName = ''; if (!$('#multi') || $('#multi').hidden) document.body.classList.remove('mode-on'); const l = modeLayer; modeLayer = null; if (l && !fromPop) nav.drop(l); syncLock(); if (LG.syncWake) LG.syncWake(); }
on('mode:exit', () => closeMode());
function carMode() {
  openMode('car', box => {
    const name = el('h2', 'car-name'), sub = el('p', 'car-sub'); const play = btn('car-play', null, () => player.current ? player.toggle() : state.favs[0] && player.play(state.favs[0], state.favs));
    const row = el('div', 'car-row'); row.append(btn('car-btn', null, () => player.step(-1), 'prev'), play, btn('car-btn', null, () => player.step(1), 'next'));
    const vol = el('div', 'car-row'); vol.append(btn('car-btn sm', null, () => player.setVolume(S.volume - 0.1), 'minus'), el('span', 'car-vol', 'עוצמה'), btn('car-btn sm', null, () => player.setVolume(S.volume + 0.1), 'plus'));
    const favs = el('div', 'car-favs'); for (const f of state.favs.slice(0, 8)) favs.append(btn('car-fav', f.alias || f.name, () => player.play(f, state.favs)));
    if (!state.favs.length) favs.append(el('p', 'car-sub', 'המועדפים שלכם יופיעו כאן ככפתורים גדולים.'));
    box.append(btn('icon-btn mode-x', null, () => closeMode(), 'x'), name, sub, row, vol, favs);
    const paint = () => { const it = player.current; name.textContent = it ? it.alias || it.name : 'בחרו תחנה'; sub.textContent = it ? [cName(it.cc), player.status === 'playing' ? 'בשידור חי' : player.status === 'loading' ? 'מתחבר…' : 'מושהה'].filter(Boolean).join(' · ') : ''; play.innerHTML = player.status === 'playing' ? ICON.pause : ICON.play; };
    paint(); modeT = setInterval(paint, 700);
  });
}
function clockMode() {
  openMode('clock', box => {
    const time = el('div', 'clock-time'), date = el('div', 'clock-date'), what = el('div', 'clock-what'); const inner = el('div', 'clock-inner'); inner.append(time, date, what);
    box.append(inner, btn('icon-btn mode-x', null, () => closeMode(), 'x')); box.addEventListener('click', e => { if (e.target.closest('.mode-x')) return; player.current && player.toggle(); });
    const paint = () => { const d = new Date(); time.textContent = d.toLocaleTimeString('he', { hour: '2-digit', minute: '2-digit' }); date.textContent = d.toLocaleDateString('he', { weekday: 'long', day: 'numeric', month: 'long' }); const it = player.current; what.textContent = it ? `${it.alias || it.name} · ${player.status === 'playing' ? 'מתנגן' : 'מושהה, הקישו להמשך'}` : 'הקישו על המסך כדי לנגן או להשהות'; inner.style.transform = `translate(${(d.getMinutes() % 5 - 2) * 6}px, ${(d.getMinutes() % 3 - 1) * 8}px)`; };
    paint(); modeT = setInterval(paint, 1000);
  });
}

/* ---------- alarms and reminders (while the app is open) ---------- */
let alarms = store.get('lg.alarms', []);
const saveAlarms = () => store.set('lg.alarms', alarms);
setInterval(() => {
  const d = new Date(); const hm = `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`; const day = d.toDateString();
  for (const a of alarms) if (a.on && a.time === hm && a.fired !== day) {
    a.fired = day; if (!a.daily) a.on = false; saveAlarms();
    if (a.item) player.play(a.item, [a.item]); toast(a.item ? `השעון המעורר: ${a.item.name}` : 'תזכורת: ' + (a.note || ''));
    if (window.Notification && Notification.permission === 'granted') { try { new Notification('גלובוס חי', { body: a.item ? `מנגנים את ${a.item.name}` : a.note || 'תזכורת', icon: 'icon-192.png' }); } catch { /* notifications are optional */ } }
  }
}, 15000);
function openAlarms() {
  const view = { title: 'שעון מעורר ותזכורות', render(body) {
    body.append(el('p', 'form-note', 'בשעה שתקבעו האפליקציה תנגן את התחנה. זה עובד כל עוד האפליקציה פתוחה, גם ברקע. דפדפנים חוסמים לפעמים ניגון בלי נגיעה, אז כדאי להשאיר תחנה מנגנת בשקט או במצב שעון.'));
    const add = btn('btn btn-primary', 'שעון מעורר חדש', async () => {
      const t = await ask('באיזו שעה?', { type: 'time', value: '07:00' }); if (!t) return; const it = player.current || state.favs[0]; if (!it) return toast('נגנו תחנה או שמרו מועדף, ואז קבעו שעון');
      alarms.push({ id: Date.now(), time: t, item: LG.slim(it), on: true, daily: true }); saveAlarms(); if (window.Notification && Notification.permission === 'default') Notification.requestPermission().catch(() => {}); overlay.refresh(view);
    });
    const rem = btn('btn btn-ghost', 'תזכורת לתוכנית', async () => { const t = await ask('באיזו שעה להזכיר?', { type: 'time' }); if (!t) return; const note = await ask('מה להזכיר?', { placeholder: 'למשל: החדשות בכאן ב' }); alarms.push({ id: Date.now(), time: t, note: note || 'תזכורת', item: player.current ? LG.slim(player.current) : null, on: true, daily: false }); saveAlarms(); overlay.refresh(view); });
    const a = el('div', 'hero-actions'); a.append(add, rem); body.append(a);
    if (!alarms.length) body.append(el('p', 'empty', 'אין שעונים מעוררים. השעון ישתמש בתחנה שמתנגנת עכשיו או במועדף הראשון.'));
    for (const al of alarms) { const r = el('div', 'lib-row'); const t = el('span', 'lib-text'); t.append(el('strong', '', al.time), el('small', '', [al.item ? al.item.name : al.note, al.daily ? 'כל יום' : 'פעם אחת'].filter(Boolean).join(' · ')));
      const sw = el('button', 'switch' + (al.on ? ' is-on' : '')); sw.type = 'button'; sw.setAttribute('role', 'switch'); sw.setAttribute('aria-checked', al.on); sw.setAttribute('aria-label', `שעון ${al.time}`); sw.addEventListener('click', () => { al.on = !al.on; al.fired = ''; saveAlarms(); overlay.refresh(view); });
      r.append(t, sw, btn('icon-btn sm', null, () => { alarms = alarms.filter(x => x !== al); saveAlarms(); overlay.refresh(view); }, 'trash')); body.append(r); }
  } };
  overlay.open(view);
}

/* ---------- profiles ---------- */
const profiles = () => raw.get('lg.profiles', []);
const COLORS = ['#FFB547', '#FF6B6B', '#3DDBD9', '#B9A2FF', '#86E08A', '#FF8AC4', '#6FA8FF'];
LG.profileName = () => { const p = profiles().find(x => x.id === state.profile); return p ? p.name : ''; };
function switchProfile(id) { raw.set('lg.profile', id); location.reload(); }
function avatar(p) { const a = el('span', 'avatar', (p ? p.name : 'א')[0]); a.style.background = p ? p.color : 'var(--raised)'; return a; }
function openProfiles() {
  const view = { title: 'מי מאזין?', render(body) {
    const g = el('div', 'profiles'); const card = (p, id, name) => { const b = el('button', 'profile' + (state.profile === id ? ' is-on' : '')); b.type = 'button'; b.append(avatar(p), el('strong', '', name), el('small', '', p && p.kid ? 'פרופיל ילדים' : state.profile === id ? 'פעיל עכשיו' : '')); b.addEventListener('click', () => state.profile === id ? overlay.back() : switchProfile(id)); return b; };
    g.append(card(null, '', 'ראשי')); for (const p of profiles()) g.append(card(p, p.id, p.name));
    const add = el('button', 'profile profile-add'); add.type = 'button'; add.innerHTML = ICON.plus; add.append(el('strong', '', 'פרופיל חדש'));
    add.addEventListener('click', async () => { const name = await ask('שם הפרופיל', { placeholder: 'למשל: אבא, נועה, סלון' }); if (!name) return; const kid = await LG.confirm('זה פרופיל לילדים?', 'כן, רק תוכן לילדים', false); const p = { id: 'p' + Date.now().toString(36), name: name.slice(0, 20), color: COLORS[profiles().length % COLORS.length], kid }; raw.set('lg.profiles', [...profiles(), p]); if (kid) raw.set(`lg.${p.id}.settings`, { kids: true }); switchProfile(p.id); });
    g.append(add); body.append(el('p', 'form-note', 'לכל פרופיל מועדפים, אוספים, היסטוריה והגדרות משלו.'), g);
    const cur = profiles().find(p => p.id === state.profile);
    if (cur) { const a = el('div', 'now-actions detail-acts'); a.append(btn('pill', 'שינוי שם', async () => { const n = await ask('שם הפרופיל', { value: cur.name }); if (n) { raw.set('lg.profiles', profiles().map(p => p.id === cur.id ? { ...p, name: n.slice(0, 20) } : p)); overlay.refresh(view); } }, 'edit'),
      btn('pill', 'החלפת צבע', () => { raw.set('lg.profiles', profiles().map(p => p.id === cur.id ? { ...p, color: COLORS[(COLORS.indexOf(p.color) + 1) % COLORS.length] } : p)); overlay.refresh(view); }, 'edit'),
      btn('pill', 'מחיקת הפרופיל', async () => { if (!await LG.confirm(`למחוק את הפרופיל "${cur.name}" עם כל מה ששמור בו?`, 'מחיקה')) return; try { for (const k of Object.keys(localStorage)) if (k.startsWith(`lg.${cur.id}.`)) localStorage.removeItem(k); } catch { /* private mode */ } raw.set('lg.profiles', profiles().filter(p => p.id !== cur.id)); switchProfile(''); }, 'trash')); body.append(a); }
    const sw = el('button', 'switch' + (raw.get('lg.askProfile', false) ? ' is-on' : '')); sw.type = 'button'; sw.setAttribute('role', 'switch'); sw.setAttribute('aria-checked', raw.get('lg.askProfile', false)); sw.setAttribute('aria-label', 'לשאול בכל פתיחה');
    sw.addEventListener('click', () => { raw.set('lg.askProfile', !raw.get('lg.askProfile', false)); overlay.refresh(view); });
    const r = el('div', 'set-row'); const t = el('div', 'set-text'); t.append(el('strong', '', 'לשאול "מי מאזין?" בכל פתיחה')); r.append(t, sw); const box = el('div', 'settings'); box.append(r); body.append(box);
  } };
  overlay.open(view);
}

/* ---------- floating mini player (Document Picture-in-Picture) ---------- */
async function floatPlayer() {
  if (!window.documentPictureInPicture) return toast('חלון צף נתמך כרגע בכרום ובאדג\' במחשב');
  try {
    const w = await documentPictureInPicture.requestWindow({ width: 340, height: 150 }); const d = w.document;
    d.body.style.cssText = 'margin:0;background:#0F1422;color:#F2EFE8;font-family:system-ui,sans-serif;display:flex;align-items:center;gap:10px;padding:14px;direction:rtl';
    const name = d.createElement('div'); name.style.cssText = 'flex:1;min-width:0;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis';
    const mk = (label, run) => { const b = d.createElement('button'); b.textContent = label; b.style.cssText = 'font:inherit;font-size:20px;width:44px;height:44px;border-radius:50%;border:0;background:#262F47;color:inherit;cursor:pointer'; b.onclick = run; return b; };
    const play = mk('▶', () => player.toggle()); d.body.append(name, mk('⏮', () => player.step(-1)), play, mk('⏭', () => player.step(1)));
    const paint = () => { name.textContent = player.current ? player.current.alias || player.current.name : 'גלובוס חי'; play.textContent = player.status === 'playing' ? '⏸' : '▶'; };
    paint(); const t = setInterval(paint, 600); w.addEventListener('pagehide', () => clearInterval(t));
  } catch { toast('לא הצלחנו לפתוח חלון צף'); }
}

/* ---------- TV mode: big type and arrow-key navigation ---------- */
function spatial(e) {
  const dir = { ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1] }[e.key]; if (!dir || /^(INPUT|TEXTAREA|SELECT)$/.test(e.target.tagName) || e.target.id === 'globe') return;
  const root = !$('#sheet').hidden ? $('#sheet') : !$('#overlay').hidden ? $('#overlay') : !$('#now').hidden ? $('#now') : document;
  const all = $$('button, a[href], input, select, [tabindex="0"]', root).filter(n => !n.disabled && n.offsetParent && !n.closest('[inert]')); const cur = document.activeElement; if (!all.length) return;
  if (!cur || cur === document.body || !all.includes(cur)) { all[0].focus(); e.preventDefault(); return; }
  const a = cur.getBoundingClientRect(); const ax = a.left + a.width / 2, ay = a.top + a.height / 2; let best = null, bd = Infinity;
  for (const n of all) { if (n === cur) continue; const b = n.getBoundingClientRect(); const dx = b.left + b.width / 2 - ax, dy = b.top + b.height / 2 - ay; const along = dx * dir[0] + dy * dir[1]; if (along <= 4) continue; const across = Math.abs(dx * dir[1]) + Math.abs(dy * dir[0]); const score = along + across * 2.4; if (score < bd) { bd = score; best = n; } }
  if (best) { e.preventDefault(); e.stopImmediatePropagation(); best.focus(); best.scrollIntoView({ block: 'nearest', inline: 'nearest', behavior: noMotion() ? 'auto' : 'smooth' }); }
}
addEventListener('keydown', e => { if (S.tvMode && $('#tv').hidden) spatial(e); }, true);

/* ---------- app shell: tab bar, more menu, network, install, update ---------- */
function moreMenu() {
  sheet.open('עוד', [
    { icon: 'user', label: 'פרופילים', hint: LG.profileName() || 'ראשי', run: openProfiles }, { icon: 'car', label: 'מצב נהיגה', hint: 'כפתורים גדולים', run: carMode }, { icon: 'clock', label: 'מצב שעון לילה', run: clockMode },
    { icon: 'bell', label: 'שעון מעורר ותזכורות', run: openAlarms }, { icon: 'target', label: 'מצב חקירה בגלובוס', run: () => LG.explore.open() }, { icon: 'compass', label: 'מסע סביב העולם', run: () => LG.tour.start() },
    { icon: 'game', label: 'משחק ניחושים', run: () => LG.openGame() }, { icon: 'chart', label: 'סטטיסטיקות ודרכון', run: () => LG.openStats() }, { icon: 'sliders', label: 'אקולייזר ואפקטים', run: () => LG.openEq() },
    { icon: 'pip', label: 'חלון צף לנגן', run: floatPlayer }, { icon: 'user', label: S.kids ? 'יציאה ממצב ילדים' : 'מצב ילדים', run: () => setKids(!S.kids) }, { icon: 'search', label: 'לוח פקודות', run: () => LG.openPalette() },
    installEvt && { icon: 'plus', label: 'התקנת האפליקציה', run: install }, { icon: 'info', label: 'מה חדש וכל היכולות', run: openFeatures }, { icon: 'gear', label: 'הגדרות', run: () => LG.openSettings() }, { icon: 'info', label: 'אודות ואבחון', run: openAbout },
  ]);
}
const TABS = { home: async () => { await overlay.closeAll(); LG.nowView.close(); scrollTo({ top: 0, behavior: noMotion() ? 'auto' : 'smooth' }); }, browse: async () => { await overlay.closeAll(); LG.views.browse(); }, search: async () => { await overlay.closeAll(); LG.views.search(); }, library: async () => { await overlay.closeAll(); LG.openLibrary(); }, more: moreMenu };
$$('#tabbar [data-tab]').forEach(b => b.addEventListener('click', () => TABS[b.dataset.tab]()));
$('#btnMore').addEventListener('click', moreMenu);
$('#kidsExit').addEventListener('click', () => setKids(false));
let pending = 0; on('net', d => { pending = Math.max(0, pending + d); $('#netBar').classList.toggle('is-on', pending > 0); });
const netBanner = $('#netBanner'); const netSync = () => { const off = navigator.onLine === false; if (!off && !netBanner.hidden) { toast('החיבור חזר'); renderRows(); } netBanner.hidden = !off; };
addEventListener('online', netSync); addEventListener('offline', netSync); netSync();
let installEvt = null; addEventListener('beforeinstallprompt', e => { e.preventDefault(); installEvt = e; });
function install() { if (installEvt) { installEvt.prompt(); installEvt = null; } else toast(/iphone|ipad/i.test(navigator.userAgent) ? 'באייפון: כפתור השיתוף ואז "הוספה למסך הבית"' : 'בתפריט הדפדפן: "התקנת האפליקציה" או "הוספה למסך הבית"'); }
on('sw', reg => { reg.addEventListener('updatefound', () => { const w = reg.installing; if (w) w.addEventListener('statechange', () => { if (w.state === 'activated' && navigator.serviceWorker.controller) toast('גרסה חדשה מוכנה', { label: 'רענון', run: () => location.reload() }); }); }); });
addEventListener('click', e => { if (S.haptic && navigator.vibrate && e.target.closest('button')) navigator.vibrate(8); }, true);
let lastShake = 0;
function onMotion(e) { const a = e.accelerationIncludingGravity; if (!S.shake || !a) return; if (Math.hypot(a.x || 0, a.y || 0, a.z || 0) > 30 && Date.now() - lastShake > 4000) { lastShake = Date.now(); LG.surprise(); } }
async function setShake(v) { if (v && window.DeviceMotionEvent && DeviceMotionEvent.requestPermission) { try { if (await DeviceMotionEvent.requestPermission() !== 'granted') return toast('אין הרשאה לחיישן התנועה'); } catch { return; } } setSetting('shake', v); }
addEventListener('devicemotion', onMotion);
const marquee = () => { const n = $('#barName'); n.classList.remove('is-long'); if (n.scrollWidth > n.clientWidth + 4) n.classList.add('is-long'); };
on('play', () => setTimeout(marquee, 60));

/* ---------- onboarding, what's new, tips, shortcuts, about ---------- */
const TIPS = ['לחיצה כפולה על הגלובוס מתקרבת לנקודה.', 'Ctrl+K פותח לוח פקודות: מדינה, ז\'אנר או פעולה בהקלדה אחת.', 'כל נקודת אור על הגלובוס היא תחנה. לחצו עליה והיא תתנגן.', 'בתפריט שלוש הנקודות של כל תחנה יש אוספים, פרטים, QR ושיתוף.', 'מקשי 1 עד 9 מנגנים את המועדפים לפי הסדר.', 'במצב חקירה, התחנה שמתחת לכוונת מתנגנת בזמן שמסובבים.', 'אפשר להצמיד כל ז\'אנר, שפה, מדינה או חיפוש לדף הבית.', 'גררו קובץ M3U לחלון כדי לייבא אותו כאוסף.', 'בנגן הטלוויזיה, הקלדת מספר קופצת לערוץ לפי מיקומו ברשימה.', 'החליקו ימינה או שמאלה על הסרגל התחתון כדי להחליף תחנה.', 'בהגדרות אפשר לבחור מדינת בית, וקשת תימתח ממנה אל מה שמתנגן.', 'בסטטיסטיקות מחכה לכם דרכון עם חותמת לכל מדינה שהאזנתם לה.'];
function showTip() { const t = $('#tip'); t.hidden = !S.tips; if (S.tips) t.textContent = 'טיפ: ' + TIPS[(new Date().getDate() + new Date().getMonth()) % TIPS.length]; }
let features = null;
const loadFeatures = () => features || (features = fetch('features.json').then(r => r.json()).catch(() => ({ groups: [] })));
function openFeatures() {
  page('מה חדש בגרסה 3', async body => {
    const data = await loadFeatures(); const total = data.groups.reduce((a, g) => a + g.items.length, 0);
    body.append(el('p', 'form-note', `בגרסה הזו נוספו ${num(total)} יכולות ואפשרויות. הנה כולן, לפי נושא.`));
    for (const g of data.groups) { body.append(el('h3', 'group-title', `${g.title} · ${g.items.length}`)); const ul = el('ul', 'feat'); for (const i of g.items) ul.append(el('li', '', i)); body.append(ul); }
  });
}
function openKeys() { page('קיצורי מקלדת', body => { const dl = el('dl', 'keys'); for (const k of LG.keys) if (k.desc) dl.append(el('dt', '', k.label || k.key.toUpperCase()), el('dd', '', k.desc)); body.append(dl); }); }
function openAbout() {
  page('אודות ואבחון', body => {
    body.append(el('p', 'form-note', `גלובוס חי, גרסה ${LG.version}. רדיו וטלוויזיה בשידור חי מכל העולם. האפליקציה לא מאחסנת ולא משדרת תוכן, היא מקשרת לשידורים פומביים.`));
    const dl = el('dl', 'facts'); const fact = (k, v) => dl.append(el('dt', '', k), el('dd', '', v)); body.append(el('h3', 'group-title', 'המאגר'), dl);
    radioApi('stats').then(s => { fact('תחנות רדיו במאגר', num(s.stations)); fact('מדינות', num(s.countries)); fact('שפות', num(s.languages)); fact('תגיות', num(s.tags)); fact('האזנות ביממה האחרונה', num(s.clicks_last_day)); }).catch(() => fact('המאגר', 'לא זמין כרגע'));
    body.append(el('h3', 'group-title', 'בדיקת חיבור'));
    const tests = [['מאגר הרדיו (Radio Browser)', () => radioApi('stats', 8000)], ['רשימות הטלוויזיה (iptv-org)', () => fetchT('https://iptv-org.github.io/iptv/countries/is.m3u', 8000)], ['מזג אוויר (Open-Meteo)', () => fetchT('https://api.open-meteo.com/v1/forecast?latitude=32&longitude=35&current=temperature_2m', 8000)], ['ויקיפדיה', () => fetchT('https://he.wikipedia.org/w/api.php?action=query&meta=siteinfo&format=json&origin=*', 8000)]];
    const box = el('div', 'settings'); body.append(box);
    for (const [name, run] of tests) { const r = el('div', 'set-row'); const t = el('div', 'set-text'); t.append(el('strong', '', name)); const out = el('small', 'diag', 'בודק…'); r.append(t, out); box.append(r); const t0 = performance.now(); run().then(() => { out.textContent = `תקין · ${Math.round(performance.now() - t0)} מ"ש`; out.classList.add('is-ok'); }, () => { out.textContent = 'לא זמין'; out.classList.add('is-bad'); }); }
    const src = el('p', 'form-note'); src.append('מקורות: '); for (const [n, u] of [['Radio Browser', 'https://www.radio-browser.info/'], ['iptv-org', 'https://github.com/iptv-org/iptv'], ['Open-Meteo', 'https://open-meteo.com/'], ['ויקיפדיה', 'https://he.wikipedia.org/']]) { const a = el('a', 'link-btn', n); a.href = u; a.target = '_blank'; a.rel = 'noopener'; src.append(a, ' · '); } body.append(el('h3', 'group-title', 'מקורות המידע'), src);
    // the notice of ODbL 4.3 for the table of countries in data/catalog.json, and the MIT notices; each licence opens as a file of this site
    const link = (n, u) => { const x = el('a', 'link-btn', n); x.href = u; x.target = '_blank'; x.rel = 'noopener'; return x; };
    const cred = el('p', 'form-note'); cred.append('נתוני המדינות (בירה, מטבע, שפות, קידומת, מיקום ושכנות) כוללים מידע מ־', link('mledoze/countries', 'https://github.com/mledoze/countries'), ', שזמין כאן ברישיון ', link('Open Database License (ODbL)', 'data/WORLD-COUNTRIES-LICENSE.txt'), '. גם ', link('הטבלה שלנו', 'data/catalog.json'), ' זמינה ברישיון הזה.');
    const mit = el('p', 'form-note'); mit.append('ברישיון MIT: שמות המדינות מ־', link('i18n-iso-countries', 'data/COUNTRY-NAMES-LICENSE.txt'), ', אזורי הזמן מ־', link('countries-and-timezones', 'data/TIMEZONES-LICENSE.txt'), ', היבשות מ־', link('countries-list', 'data/CONTINENTS-LICENSE.txt'), ' וסמל ההגדרות מ־', link('Feather', 'vendor/FEATHER-LICENSE.txt'), '.');
    body.append(el('h3', 'group-title', 'קרדיטים ורישיונות'), cred, mit);
    const a = el('div', 'now-actions detail-acts'); a.append(btn('pill', 'מה חדש וכל היכולות', openFeatures, 'info'), btn('pill', 'קיצורי מקלדת', openKeys, 'list'), btn('pill', 'התקנה', install, 'plus')); body.append(a);
  });
}
function onboarding() {
  const tz = Intl.DateTimeFormat().resolvedOptions().timeZone; const guess = (Object.values(BY_A2).find(c => c.tz === tz) || {}).a2 || state.cc; let home = guess; const picked = new Set();
  const view = { title: 'ברוכים הבאים', onClose: () => raw.set('lg.onboarded', LG.version), render(body) {
    body.append(el('p', 'form-note', 'גלובוס חי מביא רדיו וטלוויזיה בשידור חי מכל מדינה. שתי בחירות קצרות והכול מוכן.'), el('h3', 'group-title', 'איפה הבית?'));
    const hb = btn('qchip is-on', cName(home), () => LG.openCountries('', a2 => { home = a2; overlay.refresh(view); }, 'מדינת הבית')); hb.prepend(flagNode(home)); body.append(hb, el('h3', 'group-title', 'מה אוהבים לשמוע?'));
    const tags = el('div', 'tags tags-start'); for (const t of ['news', 'pop', 'rock', 'jazz', 'classical', 'electronic', 'hits', 'oldies', 'chillout', 'jewish', 'talk', 'hip hop', 'latin', 'sports']) tags.append(btn('tag' + (picked.has(t) ? ' is-on' : ''), TAGS[t], () => { picked.has(t) ? picked.delete(t) : picked.add(t); overlay.refresh(view); })); body.append(tags);
    const go = btn('btn btn-primary', 'יאללה, מתחילים', async () => { setSetting('home', home); if (picked.size) store.set('lg.pins', [...picked].map(t => ({ k: 'tag', v: t, title: 'רדיו: ' + TAGS[t] }))); await overlay.back(); LG.setCountry(home); toast('הכול מוכן. לחצו על מדינה בגלובוס או על "הפתיעו אותי"'); });
    const a = el('div', 'hero-actions'); a.append(go, btn('btn btn-ghost', 'לדלג', () => overlay.back())); body.append(a);
  } };
  overlay.open(view);
}

hooks.settings.push(({ group, toggle, action, again }) => {
  let g = group('מצבים ופרופילים');
  action(g, 'פרופילים', LG.profileName() || 'ראשי', 'מי מאזין?', openProfiles);
  action(g, 'מצב ילדים', S.kids ? 'פעיל: רק ערוצים ותחנות לילדים' : 'רק תוכן לילדים, והיציאה דורשת הורה', S.kids ? 'יציאה' : 'הפעלה', () => setKids(!S.kids).then(again));
  action(g, 'קוד הורים', S.pin ? 'הוגדר קוד' : 'בלי קוד, היציאה ממצב ילדים בשאלת חשבון', S.pin ? 'שינוי' : 'קביעת קוד', async () => { if (S.pin && !(await gate())) return; const v = await ask('קוד חדש בן 4 ספרות (ריק מבטל)', { type: 'password' }); if (v === null) { if (S.pin && await LG.confirm('לבטל את קוד ההורים?', 'ביטול הקוד')) { setSetting('pin', ''); again(); } return; } if (!/^\d{4}$/.test(v)) return toast('הקוד צריך להיות 4 ספרות'); setSetting('pin', v); again(); toast('הקוד נשמר'); });
  action(g, 'הסתרת קטגוריות טלוויזיה', S.hideCats.length ? `${S.hideCats.length} מוסתרות` : 'למשל קניות או דת', 'בחירה', catsSheet);
  toggle(g, 'saver', 'חיסכון בנתונים', 'רדיו עד 128kbps, וידאו עד 480p, בלי לוגואים, תמונות ומזג אוויר', () => renderRows());
  toggle(g, 'tvMode', 'מצב מסך טלוויזיה', 'טקסט גדול וניווט בחיצים של שלט או מקלדת', v => document.body.classList.toggle('tv-ui', v));
  action(g, 'מצב נהיגה', 'כפתורים ענקיים ומועדפים בלחיצה אחת', 'פתיחה', carMode);
  action(g, 'מצב שעון לילה', 'שעון גדול ועמום, המסך נשאר דולק', 'פתיחה', clockMode);
  action(g, 'שעון מעורר ותזכורות', alarms.filter(a => a.on).length ? `${alarms.filter(a => a.on).length} פעילים` : 'ניגון תחנה בשעה קבועה', 'פתיחה', openAlarms);
  action(g, 'חלון צף לנגן', 'נגן קטן שנשאר מעל כל החלונות (כרום ואדג\' במחשב)', 'פתיחה', floatPlayer);
  g = group('האפליקציה');
  action(g, 'התקנה למסך הבית', 'נפתחת כמו אפליקציה, עם קיצורי דרך', 'התקנה', install);
  toggle(g, 'haptic', 'רטט קל בלחיצות', 'במכשירים שתומכים');
  action(g, 'ניעור להפתעה', S.shake ? 'פעיל: נערו את הטלפון ותתנגן תחנה אקראית' : 'נערו את הטלפון ותתנגן תחנה אקראית', S.shake ? 'כיבוי' : 'הפעלה', () => setShake(!S.shake).then(again));
  toggle(g, 'tips', 'טיפ יומי בתחתית דף הבית', '', showTip);
  action(g, 'מה חדש וכל היכולות', 'הרשימה המלאה של גרסה 3', 'פתיחה', openFeatures);
  action(g, 'אודות ואבחון', 'גרסה, מקורות ובדיקת חיבור', 'פתיחה', openAbout);
});
LG.commands.push({ label: 'מצב נהיגה', icon: 'car', run: carMode }, { label: 'מצב שעון לילה', icon: 'clock', run: clockMode }, { label: 'שעון מעורר ותזכורות', icon: 'bell', run: openAlarms }, { label: 'פרופילים', icon: 'user', run: openProfiles }, { label: 'מצב ילדים', icon: 'user', run: () => setKids(!S.kids) },
  { label: 'חלון צף לנגן', icon: 'pip', run: floatPlayer }, { label: 'מה חדש וכל היכולות', icon: 'info', run: openFeatures }, { label: 'קיצורי מקלדת', icon: 'list', run: openKeys }, { label: 'אודות ואבחון', icon: 'info', run: openAbout }, { label: 'התקנת האפליקציה', icon: 'plus', run: install },
  { label: 'ערכת נושא בהירה או כהה', icon: 'moon', run: () => setSetting('theme', document.documentElement.dataset.theme === 'light' ? 'night' : 'light') }, { label: 'חיסכון בנתונים', icon: 'gear', run: () => { setSetting('saver', !S.saver); toast(S.saver ? 'חיסכון בנתונים פעיל' : 'חיסכון בנתונים כבוי'); } });
LG.keys.push({ key: '?', desc: 'כל קיצורי המקלדת', run: () => !overlay.isOpen && openKeys() }, { key: 'd', desc: 'מצב נהיגה', run: () => !overlay.isOpen && carMode() }, { key: 'h', desc: 'מצב שעון לילה', run: () => !overlay.isOpen && clockMode() }, { key: 't', desc: 'ערכה בהירה או כהה', run: () => setSetting('theme', document.documentElement.dataset.theme === 'light' ? 'night' : 'light') }, { key: 'u', desc: 'תפריט "עוד"', run: () => !overlay.isOpen && moreMenu() });
Object.assign(LG.views, { car: carMode, clock: clockMode, alarms: openAlarms, profiles: openProfiles, features: openFeatures, about: openAbout, keys: openKeys, more: moreMenu });
Object.assign(LG, { carMode, clockMode, openAlarms, openProfiles, openFeatures, openAbout, openKeys, moreMenu, setKids, floatPlayer, install });
on('boot', q => {
  document.body.classList.toggle('kids', S.kids); document.body.classList.toggle('tv-ui', S.tvMode); showTip();
  const hasView = q.get('view') || q.get('s') || q.get('t') || q.get('u') || location.hash;
  if (!hasView && raw.get('lg.askProfile', false) && profiles().length && !sessionStorage.getItem('lg.asked')) { sessionStorage.setItem('lg.asked', '1'); openProfiles(); }
  else if (!hasView && !raw.get('lg.onboarded') && !state.favs.length && !state.recent.length) onboarding();
  else if (!hasView && raw.get('lg.onboarded') !== LG.version) toast(`גלובוס חי התעדכן לגרסה ${LG.version}`, { label: 'מה חדש?', run: openFeatures });
  if (state.favs.length || state.recent.length || raw.get('lg.onboarded')) raw.set('lg.onboarded', LG.version);
});
})();
