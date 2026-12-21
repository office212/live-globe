# Live Globe (גלובוס חי) website: feature inventory

Source audited: `index.html`, `app.js`, `js/*.js` (boot, discover, fx, globe, library, modes, search, tvplus), `style.css`, `plus.css`, `features.json`, `sw.js`, `manifest.json`, `tools/*.html`, plus the loaders `aliases.js` / `countries.js` and `data/catalog.json` they read. Web version 3.1 (`app.js:4`). The `android/` folder was not consulted.

Every row is a user-visible behaviour found in the code. Line numbers point at the place that implements it. The **App** column is left as `—` for the caller to mark present / partly / missing. Where the code is ambiguous, the row says so.

Conventions: "sheet" = the bottom action sheet (`#sheet`); "page" = a full-screen overlay view with back arrow (`#overlay`); "toast" = the short status message at the bottom.

---

## 1. Home & globe

### Top bar, navigation chrome

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W1 | Brand link | "גלובוס חי" with pulsing red on-air dot; tapping reloads the home page | index.html:22, style.css:41-43 | — |
| W2 | Scrolled country pill | After scrolling past 60% of the viewport, the top bar shows flag + current country; tap scrolls to top | index.html:23, app.js:473, app.js:1294, app.js:1301, plus.css:68-69 | — |
| W3 | Type filter chips | Segmented chips הכול / רדיו / טלוויזיה filter the home rows (mixed rows filtered item by item); choice remembered | index.html:24-28, app.js:411, app.js:446, app.js:1296-1298 | — |
| W4 | Top icon: search | Opens the search page | index.html:30, app.js:1288 | — |
| W5 | Top icon: browse (גלו) | Opens the Browse hub; hidden on phones (<700px) where the tab bar has it | index.html:31, app.js:1289, plus.css:125 | — |
| W6 | Top icon: settings | Opens Settings | index.html:32, app.js:1290 | — |
| W7 | Top icon: more (עוד) | Opens the "More" sheet of modes and tools; hidden on phones | index.html:33, modes.js:140, plus.css:125 | — |
| W8 | Top bar solidifies on scroll | Transparent gradient over the hero, opaque with a divider after 40px of scroll | app.js:1301, style.css:40, plus.css:277 | — |
| W9 | Bottom tab bar (phones) | Five tabs under 700px wide: בית, גלו, חיפוש, ספרייה, עוד | index.html:194-200, modes.js:138-139, plus.css:117-130 | — |
| W10 | Tab "בית" | Closes every page and the full player, then scrolls home to the top | modes.js:138 | — |
| W11 | Tabs "גלו"/"חיפוש"/"ספרייה" | Close all pages, then open Browse / Search / Library; tab bar stays usable over list pages | modes.js:138, app.js:558 | — |
| W12 | Tab "עוד" | Opens the More sheet (same as W7) | modes.js:138 | — |
| W13 | Back-to-top button | Round "up" button appears only while scrolling up below 60% of the screen; hides after 2.6s | index.html:78, app.js:1295, app.js:1299-1305, plus.css:72-73, plus.css:266 | — |
| W14 | Network activity bar | Thin 3px animated accent line at the very top while any request is in flight | index.html:18, app.js:34-36, modes.js:142, plus.css:43-45 | — |
| W15 | Daily tip line | "טיפ: …" under the rows; 12 tips, one per day (by date) | index.html:75, modes.js:157-158 | — |
| W16 | Credits line | Static note crediting Radio Browser and iptv-org and explaining dead/geo-blocked streams | index.html:76 | — |

### Hero (country header)

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W17 | Greeting | "בוקר טוב / צהריים טובים / ערב טוב / לילה טוב" + profile name; adds "· ב<country> עכשיו <part of day>" when that country is ≥2h away | discover.js:11-13, discover.js:82-85 | — |
| W18 | Country title | Kicker "עכשיו על הגלובוס" with flag, huge country name (smaller font if >9 letters); browser tab title "גלובוס חי – <country>" | index.html:54-55, app.js:469-476 | — |
| W19 | Live counts subtitle | "N ערוצי טלוויזיה ו־M תחנות רדיו בשידור חי", with shimmer placeholders while loading; fallback "סובבו את הגלובוס ולחצו על מדינה" | app.js:477-490, plus.css:226-231 | — |
| W20 | Hero background photo | Country's Hebrew Wikipedia lead image faded behind the title (off in data saver or when setting off) | index.html:40, discover.js:114, plus.css:75-76 | — |
| W21 | "הפתיעו אותי" button | Plays a random broadcast: TV if filter is TV, 30% TV when filter is "all", else radio from random world stations; switches country and toasts "<flag> <country>: <name>" | index.html:58, app.js:1245-1259 | — |
| W22 | Surprise split arrow | Small ▾ button glued to "הפתיעו אותי" opens the surprise menu (see W272) | index.html:59, discover.js:235 | — |
| W23 | "בחירת מדינה" button | Opens the country picker page | index.html:60, app.js:1287 | — |
| W24 | Country info panel | Panel under the title (see section 2) | index.html:62, discover.js:80-115 | — |

### The globe

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W25 | 3D orthographic globe | Canvas globe from Natural-Earth 110m TopoJSON, HiDPI up to 2×, redraws on resize | globe.js:15, globe.js:34-41, globe.js:264-269 | — |
| W26 | Drag to rotate | One finger / mouse turns the globe (latitude clamped ±80°) | globe.js:191-199 | — |
| W27 | Pinch to zoom | Two fingers zoom 1×–8× | globe.js:175, globe.js:200-203 | — |
| W28 | Inertia | Globe keeps turning after a fling and slows down (off with reduced motion) | globe.js:157-167, globe.js:217 | — |
| W29 | Tap country | Selects the country: hero, rows, quick chips, info panel update; globe flies there | globe.js:215, app.js:500-511 | — |
| W30 | Tap station light | Plays that station (queue = other lights in its country), switches country without flying, toasts "<flag> <name>"; touch reach 16px, mouse 8px | globe.js:213-214 | — |
| W31 | Double tap to zoom | Second tap within 320ms zooms ×1.9 and centres on that point | globe.js:209-210 | — |
| W32 | Ctrl + mouse wheel zoom | Wheel zooms only with Ctrl held (or always in explore mode) | globe.js:223 | — |
| W33 | Hover tooltip (mouse) | Flag + country name + "N תחנות רדיו" + "האזנתם כאן"; on a light, the station name and country; hovered country lightens | globe.js:177-188, globe.js:78, index.html:49 | — |
| W34 | Auto-spin | Globe turns slowly until first touch; three speeds; paused when off-screen, tab hidden, reduced motion | globe.js:145-155 | — |
| W35 | Fly-to animation | 1.1s eased rotation to a country with a slight zoom-out on long flights | globe.js:128-144 | — |
| W36 | Selected-country glow | Selected country filled in accent colour with glow | globe.js:81 | — |
| W37 | "Now playing" marker | Red dot at the playing station (its coordinates or its country), pulsing ring while playing; else marks the selected country | globe.js:103, globe.js:109-113, globe.js:236-239 | — |
| W38 | Flight arc | Dashed animated line from the home country to what is playing (needs home country + setting on) | globe.js:104-108 | — |
| W39 | Day/night shading | Night side shaded by real sun position, refreshed every minute | globe.js:20-27, globe.js:79-80, globe.js:235 | — |
| W40 | Sun marker | Sun icon at the sub-solar point (only while day/night is on) | globe.js:99-102 | — |
| W41 | Graticule | Latitude/longitude grid lines | globe.js:65 | — |
| W42 | Starfield | 150 stars behind the globe, drifting with rotation (not in flat map, not in "paper" skin) | globe.js:13, globe.js:51-55 | — |
| W43 | Country labels | Hebrew country names drawn when zoom ≥1.7 (large countries first by area) | globe.js:91-98 | — |
| W44 | Globe skins | Five skins: night (לילה), ocean (אוקיינוס), mono (מונוכרום), neon (ניאון), paper (נייר) | globe.js:6-12 | — |
| W45 | Flat map projection | Natural Earth flat map; drag pans east/west, vertical pan when zoomed | globe.js:28-33, globe.js:197, plus.css:77 | — |
| W46 | Heat-map colouring | Countries tinted by log of radio-station count, with legend text | globe.js:69-77, globe.js:242-246 | — |
| W47 | "Visited" colouring | Countries in your passport tinted, legend "מדינות שהאזנתם להן: N" | globe.js:70-73, globe.js:245 | — |
| W48 | Station lights layer | Up to 600 (250 in saver) most-clicked geotagged stations world-wide, loaded 1.2s after start; up to 300 more for the selected country (not in saver); max 2,500 lights | app.js:521-533, app.js:1340, globe.js:247-252 | — |
| W49 | Light size by popularity | Dot radius grows with the station's click count and with zoom | globe.js:83-89, globe.js:248-249 | — |
| W50 | Zoom-in button | ＋ zooms ×1.4 | index.html:44, app.js:1291 | — |
| W51 | Zoom-out button | − zooms ÷1.4 | index.html:45, app.js:1292 | — |
| W52 | Locate button | Browser geolocation → selects the country you are in; toasts on no permission / unknown | index.html:46, app.js:1260-1268, app.js:1293 | — |
| W53 | Globe "more" sheet | Sheet "הגלובוס" with 10 actions (W54–W63) | index.html:47, discover.js:223-234 | — |
| W54 | → Explore mode | "מצב חקירה במסך מלא" (see W286) | discover.js:224 | — |
| W55 | → Country roulette | Globe spins two full turns and lands on a random country with >3 stations; toast "נחתנו ב<country>" | discover.js:225, globe.js:253-257 | — |
| W56 | → Flat map / back to globe | Toggles projection | discover.js:226 | — |
| W57 | → Heat map toggle | "מפת חום של תחנות" on/off | discover.js:227 | — |
| W58 | → Visited countries toggle | "המדינות שהאזנתי להן" on/off | discover.js:228 | — |
| W59 | → Time shift | Slider −12h…+12h in 0.5h steps moves the day/night line; "חזרה לעכשיו" resets | discover.js:217-222, discover.js:229, globe.js:277 | — |
| W60 | → Stations near me | Opens the near-me list (W282) | discover.js:230 | — |
| W61 | → Reset view | Zoom back to 1× and fly to the selected country | discover.js:231, globe.js:275 | — |
| W62 | → Save globe as image | Downloads `live-globe-<CC>.png` of the current globe | discover.js:232, globe.js:258-262 | — |
| W63 | → All globe settings | Opens Settings scrolled to the "הגלובוס" group | discover.js:233, app.js:1238 | — |

### Quick countries, spotlight, rows

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W64 | Quick country chips | Horizontal flag chips: followed countries, then last 8 visited, then IL US GB FR DE IT ES GR JP BR IN CA AU TR MX AR NL KR (max 22); current one highlighted | app.js:93, app.js:491-497 | — |
| W65 | Today's picks (spotlight) | Three big tiles: "בולט ב<country>" (top TV channel of the country), "תחנת היום" (date-seeded from top 120 stations), "מדינת היום" (date-seeded country with >20 stations) | index.html:70, discover.js:126-139 | — |
| W66 | Row: "ממשיכים מאיפה שהפסקתם" | Recently played (history), hidden when empty | app.js:369 | — |
| W67 | Row: "המועדפים שלי" | Favourites, hidden when empty | app.js:370 | — |
| W68 | Row: "התחנות שהוספתי" | Custom stations, hidden when empty | app.js:371 | — |
| W69 | Rows: collections | One row per non-empty collection, right after custom stations | library.js:19 | — |
| W70 | Row: "טלוויזיה מ<country>" | TV channels of the selected country; message "לא מצאנו ערוצי טלוויזיה פתוחים…" when empty; loaded at once (feeds the hero count) | app.js:372, app.js:415 | — |
| W71 | Row: "רדיו מ<country>" | Radio of the selected country incl. dictionary stations with built-in streams; empty message | app.js:373, app.js:195-199, app.js:289 | — |
| W72 | Rows: pinned lists | Every pinned list (genre, category, language, country, search, mood…) as a row | discover.js:24 | — |
| W73 | Rows: followed countries | "רדיו מ<country>" for up to 4 followed countries (not the current one) | discover.js:25 | — |
| W74 | Row: time of day | "מתאים ל<בוקר/צהריים/ערב/לילה> הזה" mood mix chosen by the hour | discover.js:11, discover.js:26 | — |
| W75 | World rows | "מאזינים להן ממש עכשיו" (last 80 clicks), "התחנות הכי מושמעות בעולם", "במגמת עלייה", "הכי אהובות על המאזינים", "רדיו באיכות גבוהה" (≥256kbps) | app.js:374-375, app.js:378, app.js:380, app.js:382 | — |
| W76 | Hebrew rows | Radio in Hebrew, TV in Hebrew, "מוזיקה ותוכן יהודי" | app.js:377, app.js:384 | — |
| W77 | TV category rows | News ("ערוצי חדשות מכל העולם"), music, sports, kids, documentary, movies, entertainment, travel, cooking, science, religious, culture, comedy, animation, series, lifestyle, outdoor | app.js:376-386 | — |
| W78 | Genre rows | Radio: news, pop, rock, jazz, classical, electronic, hip hop, 80s, oldies, chillout, latin, world music, talk, sports, reggae, metal | app.js:379-386 | — |
| W79 | "עוד לגלות" collapse | Only "mine", country, pinned, followed, time-of-day + first 5 other rows show; the rest are chips (dot red=TV, accent=radio) with "להציג את כל N השורות" / "לצמצם" (remembered) | app.js:391-419 | — |
| W80 | Lazy row loading | Rows load when within 500px of the viewport, with shimmer skeleton cards | app.js:405-407, app.js:433, style.css:123-125 | — |
| W81 | Row dice | 🎲 in a row header plays a random live item from that row (rows with ≥3 items) | app.js:424-425, app.js:454 | — |
| W82 | Row scroll arrows | ‹ › page the row sideways; desktop (hover) ≥860px only | app.js:426-430, style.css:287 | — |
| W83 | "לכל הרשימה" | Opens the full list page (rows with >6 items or paged sources); rows show max 24 cards | app.js:431, app.js:452-453 | — |
| W84 | Row load error | "הרשימה לא נטענה. בדקו את החיבור לאינטרנט." + "לנסות שוב" | app.js:458-464 | — |
| W85 | Home-row groups can be hidden | See Home editor W287 | discover.js:29 | — |

### Cards (every station/channel tile)

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W86 | Card artwork | Station logo, else coloured gradient tile with 1–2 initials; TV cards 16:9 with iptv-org logo | app.js:322-336, style.css:106-111 | — |
| W87 | Quality badge | TV resolution (e.g. "720p") or "HQ" for radio ≥256kbps | app.js:341-342 | — |
| W88 | Card subtitle | Flag + Hebrew genre (radio) or TV category / "מוגבל לפי אזור" (TV), else country | app.js:206, app.js:263, app.js:344-345 | — |
| W89 | Tap card = play | Plays the item with the row/list as its queue | app.js:347 | — |
| W90 | Card "⋯" button | Opens the item action sheet (W303–W313); hover-only on desktop, always visible on touch | app.js:348, style.css:119-121 | — |
| W91 | Right-click / long-press on card | `contextmenu` opens the same action sheet. Ambiguous: Android Chrome fires contextmenu on long-press, iOS Safari does not | app.js:349 | — |
| W92 | Now-playing card mark | Accent ring + animated 3-bar equaliser badge on the card that is playing | app.js:352, app.js:357-360, plus.css:101-106 | — |
| W93 | Dead card dimming | Items that failed this session are faded (38%) everywhere | app.js:351, app.js:361, style.css:122 | — |
| W94 | "Played before" dot | Small accent dot before the name of anything you've listened to | library.js:222, plus.css:107 | — |
| W95 | Two-line names | Long names wrap to 2 lines instead of being cut | plus.css:273 | — |
| W96 | Hover zoom | Card scales 1.05 on hover/focus | style.css:104 | — |

## 2. Country

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W97 | Country picker page | "בחירת מדינה": all countries (except Antarctica) A→ת with flag and radio-station count | app.js:1054-1080 | — |
| W98 | Picker search | Field "שם המדינה, גם באנגלית": matches Hebrew, English, or 2-letter code, ignoring punctuation | app.js:1066, app.js:1071 | — |
| W99 | Picker continent filter | Segmented: הכול, אירופה, אסיה, צפון ומרכז אמריקה, דרום אמריקה, אפריקה, אוקיאניה | app.js:92, app.js:1072 | — |
| W100 | Picker reused as chooser | Same page picks home country, onboarding home, etc. | app.js:1067, app.js:1076 | — |
| W101 | Country switch cancels requests | Switching country aborts that country's pending loads | app.js:498-511 | — |
| W102 | Info panel: live local clock | Big HH:MM in the country's (capital's) time zone, ticks every 20s | discover.js:90-92, discover.js:72-75 | — |
| W103 | Info panel: time difference | "אותה שעה כמו אצלכם" or "N שעות לפניכם/אחריכם" (half hours supported) | discover.js:76, discover.js:91 | — |
| W104 | Info panel: weather now | Temperature °C, Hebrew condition (WMO codes), "ב<capital>"; from Open-Meteo, cached 30 min | discover.js:49, discover.js:60-65, discover.js:102-107 | — |
| W105 | Info panel: sunrise/sunset | "זריחה HH:MM · שקיעה HH:MM" | discover.js:108 | — |
| W106 | Info panel: 2-day forecast | "<weekday> min°…max°" for the next two days | discover.js:109 | — |
| W107 | Info panel: capital | Hebrew capital name from Open-Meteo geocoder (cached forever per country) | discover.js:53-59, discover.js:110 | — |
| W108 | Info panel: facts | Continent, up to 3 languages (Hebrew names via Intl), currency (Hebrew), dialling code | discover.js:95-96 | — |
| W109 | Info panel: Wikipedia summary | First 3 sentences of the Hebrew Wikipedia article + "להמשך בוויקיפדיה" link | discover.js:66-71, discover.js:112 | — |
| W110 | Info panel: neighbours | "מדינות שכנות" flag chips; tap switches country | discover.js:100 | — |
| W111 | Follow country | "מעקב"/"במעקב" pill; followed (max 12) appear first in quick chips and get a home row; toast explains | discover.js:77-78, discover.js:97-98 | — |
| W112 | Share country | "שיתוף" pill shares `?c=<CC>` link (share sheet or clipboard) | discover.js:98 | — |
| W113 | Info panel loading skeletons | Shimmer lines while weather/Wikipedia load; hidden on failure | discover.js:94, discover.js:99, plus.css:226-231 | — |
| W114 | World clock page | "שעון עולמי": home, selected, followed, visited countries with time and offset; tap a row to go there | discover.js:117-124 | — |

## 3. Radio player

### Mini bar

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W115 | Bottom radio bar | Appears when radio plays: artwork, name, status, mute, favourite, next, play/pause; sits above the tab bar on phones | index.html:180-192, app.js:613-617, plus.css:124 | — |
| W116 | Bar status text | "מתחבר…" / "בשידור חי" (red) / "מושהה" / "התחנה לא זמינה כרגע" / "טוען…" while buffering, plus "· כיבוי בעוד N ד׳" when sleep timer runs | app.js:576-588, app.js:685 | — |
| W117 | Bar play/pause | Spinner while connecting, pause icon while playing | app.js:584-587, app.js:762 | — |
| W118 | Bar next | Next item in the queue (skips dead items, wraps) | app.js:668-673, app.js:763 | — |
| W119 | Bar favourite star | Toggles favourite of what is playing | app.js:764, app.js:788-792 | — |
| W120 | Bar mute | Mute/unmute (hidden on phones <700px) | fx.js:200-202, plus.css:127 | — |
| W121 | Tap bar → full player | Opens the expanded player | app.js:911 | — |
| W122 | Swipe on bar | Swipe sideways = next/previous station; swipe up = open full player | fx.js:204-210 | — |
| W123 | Mouse wheel on bar | Changes volume ±5% with toast "עוצמה N%" | fx.js:203 | — |
| W124 | Long-name marquee | Bar name scrolls back and forth when it does not fit | modes.js:153-154, plus.css:114 | — |

### Full player

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W125 | Full player screen | Big artwork, name, flag + country + codec/bitrate, live status at top | index.html:103-128, app.js:893-916 | — |
| W126 | Station-coloured background | Background gradient tinted with the station's hue | app.js:897, plus.css:146-147 | — |
| W127 | Tag chips | Up to 6 genre chips (Hebrew names first); tap opens that genre list | app.js:899 | — |
| W128 | Prev / play / next | Large controls; prev/next walk the queue | index.html:114-118, app.js:762-763 | — |
| W129 | Volume slider | 0–100%, remembered | index.html:119, app.js:756, app.js:779 | — |
| W130 | Favourite pill | "למועדפים"/"במועדפים" | index.html:122, app.js:791 | — |
| W131 | Sleep pill | "טיימר שינה" or "כיבוי בעוד N ד׳"; opens sleep sheet | index.html:123, app.js:796, app.js:912 | — |
| W132 | Share pill | Shares the station link | index.html:124, app.js:913 | — |
| W133 | "⋯" in full player | Item action sheet for the playing station | index.html:107, app.js:914 | — |
| W134 | Similar stations row | "תחנות דומות": same main genre, or same country if no tag; TV: same category | app.js:873-876, app.js:903-908 | — |
| W135 | Close full player | ▾ button, swipe down on header, Back, or Esc | app.js:911, fx.js:211 | — |
| W136 | Visualiser | Canvas under the controls: bars / wave / ring, tap cycles style (remembered); only with effects on and when the station allows audio processing, else note "התחנה הזו לא מאפשרת ויזואלייזר" | fx.js:165-197 | — |
| W137 | "אקולייזר" pill | Opens the EQ & effects page | fx.js:170 | — |
| W138 | "רעש רקע" pill | Opens background-noise sheet | fx.js:170 | — |
| W139 | "שידור למכשיר" pill | Cast/AirPlay picker for the audio element (Remote Playback API / webkit picker), else toast "הדפדפן הזה לא תומך…" | tvplus.js:71-77 | — |

### Sound & playback engine

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W140 | Equaliser & effects page | Page "אקולייזר ואפקטים" with master switch "אפקטים קוליים" (replays the station through Web Audio) | fx.js:135-145 | — |
| W141 | EQ presets | 7 presets: ללא, בס מוגבר, דיבור ברור, טרבל מוגבר, רוק, לילה שקט, קלאסי | fx.js:12, fx.js:146 | — |
| W142 | 5-band EQ | Vertical sliders בס 60Hz, נמוכים 250, אמצע 1k, גבוהים 4k, טרבל 12k; −12…+12 dB | fx.js:11, fx.js:147-154 | — |
| W143 | Volume boost | "מגבר עוצמה" 50%–200% | fx.js:157 | — |
| W144 | Balance | "איזון ימין ושמאל" −1…+1 | fx.js:157 | — |
| W145 | Mono | Downmix to mono ("נוח לאוזנייה אחת") | fx.js:158-159 | — |
| W146 | CORS fallback for effects | If a station refuses processing, it replays plainly and the EQ page says so | fx.js:30-35, fx.js:145 | — |
| W147 | Background noise mixer | Sheet "רעש רקע מרגיע": כבוי, רעש לבן, רעש ורוד, רעש חום, גשם, גלי ים, רוח, with separate volume slider. Note: choice saved but not restarted after reload | fx.js:115-133 | — |
| W148 | Tuning sound | Short dial-static burst when you change station by hand | fx.js:75-83, fx.js:92 | — |
| W149 | Fade-in | Volume rises over 0.9s when a station starts | fx.js:94-96 | — |
| W150 | Auto-reconnect | A stream that started then dropped is retried twice ("השידור נפל, מתחבר מחדש…"); also on stream end | fx.js:37-46 | — |
| W151 | Alternate source auto-switch | On failure tries merged duplicate streams, then same-name stations; toast "עברנו למקור חלופי של …" | fx.js:47-61 | — |
| W152 | Alternate sources list | Item-sheet action "מקורות חלופיים לתחנה" opens them as a list | fx.js:62 | — |
| W153 | Auto-skip dead items | If an item fails and auto-skip is on, moves to next in queue (max 4 in a row), toast "<name> לא עולה, עוברים הלאה" | app.js:661-667 | — |
| W154 | Connect timeout | 20s watchdog marks a stream dead if it never starts | app.js:635 | — |
| W155 | Per-station volume memory | Optional: each station returns at its last volume | fx.js:89-98 | — |
| W156 | "Still listening?" | After 2h or 4h with no touch/key, pauses and asks "עדיין מאזינים?" (continue / stop) | fx.js:106-113 | — |
| W157 | Autoplay at open | Optional: last radio station starts by itself on launch (if browser allows) | fx.js:231 | — |
| W158 | Resume last station | Optional: last radio station waits paused in the bar on launch ("לחצו על נגן כדי להמשיך") | app.js:622, app.js:1335 | — |
| W159 | Autoplay-blocked handling | If browser blocks play, shows paused "לחצו על נגן כדי להתחיל" instead of error | app.js:650 | — |
| W160 | HLS radio | `.m3u8` radio plays through lazily loaded hls.js | app.js:572-573, app.js:637-646 | — |
| W161 | Lock-screen / media keys | Media Session metadata (name, country, logo) and play/pause/next/previous/stop handlers | app.js:597, app.js:632-634, app.js:780-783 | — |
| W162 | Listen reported to directory | First successful play calls Radio Browser `url/<uuid>` (counts the click) | app.js:679 | — |
| W163 | History on first play | Item added to history (max 120) when it actually starts | app.js:311-314, app.js:678 | — |
| W164 | Dynamic accent colour | Optional: app accent changes to a colour derived from the station name | app.js:619, app.js:126 | — |
| W165 | One player for radio and TV | Starting TV hides the radio bar and closes the full player; starting radio closes the TV player; one media at a time | app.js:600-617 | — |

### Sleep timer

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W166 | Sleep timer sheet | "עצירת הניגון": בעוד 15/30/45/60/90/120 דקות, "עד סוף השעה", "מספר דקות אחר…" (1–720) | app.js:806-812 | — |
| W167 | Cancel timer | "ביטול הטיימר" appears first when a timer runs | app.js:810 | — |
| W168 | Timer action | Pauses playback (radio or TV) at the time, toast "טיימר השינה עצר את הניגון" | app.js:801-805 | — |
| W169 | Fade before stop | Volume ramps down over the last 12s (setting) | fx.js:99-104 | — |
| W170 | Timer countdown display | Bar status and pill show "כיבוי בעוד N ד׳"; not remembered after reload | app.js:795-796, app.js:582 | — |

## 4. TV player

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W171 | Full-screen TV layer | Black player with top bar (close ✕, name, flag · country · category, list, PiP, mini, favourite, ⋯) and bottom controls | index.html:131-170, app.js:605-612 | — |
| W172 | Upright-phone layout | Portrait ≤900px: 16:9 picture on top, controls row, info block (name, country · category · quality · "מוגבל לפי אזור", "ערוץ X מתוך Y"), channel list always open below | app.js:721-750, plus.css:248-258 | — |
| W173 | Landscape / wide layout | Picture fills window, list is a side drawer toggled by the list button | app.js:744-755, style.css:225 | — |
| W174 | Channel list | Numbered list of the queue with quality tag, current highlighted and scrolled into view, dead dimmed; max 400 rows | app.js:726-737, plus.css:164 | — |
| W175 | Channel list search | "חיפוש ערוץ" field filters the list (dictionary-aware matching) | app.js:730-733 | — |
| W176 | Play/pause | Control-row button; big centre ▶ appears when paused | index.html:149, index.html:157, app.js:593-594, app.js:768 | — |
| W177 | Mute | Mute button with muted icon state | index.html:158, app.js:757-759, app.js:768 | — |
| W178 | TV volume slider | Desktop only (hidden on touch and <700px) | index.html:159, app.js:760, plus.css:290 | — |
| W179 | Live badge | "חי" with pulsing dot; becomes "חזרה לשידור החי" when >25s behind; tap seeks to the live edge (or resumes if paused) | index.html:160, tvplus.js:120-128, app.js:769 | — |
| W180 | Previous / next buttons | "הקודם" / "הבא" zap through the queue | index.html:162-163, app.js:766 | — |
| W181 | Loading / error message | "מתחבר לשידור…"; on failure "הערוץ לא זמין כרגע. ייתכן שהוא חסום באזור שלכם." + "לערוץ הבא" button | index.html:151-154, app.js:589-593, app.js:766 | — |
| W182 | Fullscreen | Button toggles fullscreen; from an upright phone it also locks landscape; iOS falls back to native video fullscreen | index.html:164, app.js:772-776 | — |
| W183 | Rotate in fullscreen | Setting: lock to landscape whenever the TV goes fullscreen | tvplus.js:87 | — |
| W184 | Double-click for fullscreen | Double-click/tap on the video toggles fullscreen | tvplus.js:100 | — |
| W185 | Picture-in-picture button | Enters/exits PiP; hidden when the browser lacks PiP; toast if a stream refuses | index.html:139, app.js:777-778 | — |
| W186 | Auto PiP on leaving | Setting: video goes PiP automatically when the tab/app is left; Media Session "enterpictureinpicture" handler | tvplus.js:14, tvplus.js:225, tvplus.js:229 | — |
| W187 | Mini player | "מזעור" shrinks TV to a floating corner window above the bar; tap expands, ✕ closes; Back no longer closes it | index.html:140, index.html:168-169, app.js:714-720, style.css:231-238 | — |
| W188 | Drag mini player | Drag to any of 4 corners (tl/tr/bl/br), remembered | tvplus.js:102-111, plus.css:167 | — |
| W189 | Mini player size | Sheet: קטן / בינוני / גדול, remembered | tvplus.js:215, plus.css:166 | — |
| W190 | TV favourite star | Star in the TV top bar | index.html:141, app.js:764 | — |
| W191 | Auto-hide controls | Controls fade after 3.5s of no touch while playing (close ✕ stays); touch brings them back; not in upright layout | tvplus.js:88-91, plus.css:244-245 | — |
| W192 | Swipe sideways to zap | Horizontal swipe on the picture = next/previous channel | tvplus.js:116-119 | — |
| W193 | Swipe down to close | Vertical swipe down on picture or top bar closes the TV | tvplus.js:116-119 | — |
| W194 | Channel number entry | Typing digits (up to 4) shows a big number; after 1.4s jumps to that position in the list, else "אין ערוץ מספר N ברשימה" | tvplus.js:129-133, tvplus.js:138 | — |
| W195 | Last channel | "חזרה לערוץ הקודם" (menu or Backspace) plays the previous item; "עוד לא היה ערוץ קודם" | tvplus.js:134 | — |
| W196 | Keep screen on | Wake Lock while TV plays (and in car/clock modes) | tvplus.js:80-86 | — |
| W197 | TV ⋯ menu | Sheet with 17 actions (W198–W214) | index.html:142, app.js:771, tvplus.js:200-218 | — |
| W198 | → Picture quality | "איכות התמונה": אוטומטית + every HLS level as "<height>p" with kbps; toast if one level | tvplus.js:32-36 | — |
| W199 | → Audio track | "רצועת שמע" list from the HLS stream | tvplus.js:37-40 | — |
| W200 | → Subtitles | "כתוביות": בלי כתוביות + each subtitle track | tvplus.js:41-45 | — |
| W201 | → Aspect ratio | התאמה למסך / מילוי המסך / מתיחה (remembered) | tvplus.js:28, tvplus.js:204 | — |
| W202 | → Picture adjustments | Sheet "כוונוני תמונה": brightness, contrast, saturation sliders 0.5–1.6; night mode (warm/dim); reset | tvplus.js:10-27 | — |
| W203 | → Screenshot | Saves the current frame as PNG ("צילום המסך נשמר"), or "השידור הזה לא מאפשר צילום מסך" | tvplus.js:64-70 | — |
| W204 | → Multi-view | Opens multi-view with this channel (W216) | tvplus.js:207 | — |
| W205 | → Alternate sources | Up to 12 other streams of the same channel ("מקור N · 720p", geo hint) | tvplus.js:148, tvplus.js:159 | — |
| W206 | → Go live | Seeks to the live edge, toast "חזרנו לשידור החי" | tvplus.js:46-49 | — |
| W207 | → Previous channel | Same as W195 | tvplus.js:210 | — |
| W208 | → Audio only | Hides the picture (logo + "האזנה בלבד…"), drops HLS to lowest level | tvplus.js:97, tvplus.js:211 | — |
| W209 | → Cast to screen | Remote Playback / AirPlay picker for the video | tvplus.js:71-75, tvplus.js:212 | — |
| W210 | → Touch lock | Blocks all touches; unlock by long-press (1.1s) on the lock icon; toast explains | index.html:150, tvplus.js:92-96, tvplus.js:213 | — |
| W211 | → Stream stats | Overlay: resolution, bitrate, buffer seconds, dropped frames, latency, player (HLS/native), updated every second | index.html:147, tvplus.js:52-63 | — |
| W212 | → Mini player size | See W189 | tvplus.js:215 | — |
| W213 | → Sleep timer | Same sleep sheet as radio | tvplus.js:216 | — |
| W214 | → More actions | Item action sheet for the channel | tvplus.js:217 | — |
| W215 | TV alternate auto-switch | On failure, tries other streams with the same channel id (country list + global index); toast "עברנו למקור חלופי של הערוץ" | tvplus.js:147-158 | — |
| W216 | Multi-view | Up to 4 channels at once in a grid (2×2 on landscape); all muted except the tapped one (accent outline); ✕ removes; "הוספת ערוץ" sheet lists up to 40 channels from the source list; "סגירה"; opening it stops the main player | index.html:173-176, tvplus.js:161-197, plus.css:169-174 | — |
| W217 | Multi-view from any card | Item-sheet action "פתיחה במולטי־מסך" for TV items | tvplus.js:219 | — |
| W218 | Data-saver quality cap | HLS auto-quality capped at ≤480p and to player size when saver is on | app.js:641, tvplus.js:50 | — |
| W219 | Channel ordering | Dictionary channels first (כאן 11, קשת 12…), then well-known names, then by quality; geo-blocked last | app.js:98, app.js:244-250 | — |
| W220 | Geo-blocked marking | Channels tagged "[Geo-blocked]" show "מוגבל לפי אזור"; can be hidden by setting | app.js:235, app.js:263, app.js:142 | — |
| W221 | Unplayable sources skipped | Only https; no `.mpd`; entries needing custom headers and adult groups dropped | app.js:212-243 | — |
| W222 | Close TV | ✕, Back, Esc, swipe down; closing stops TV playback | app.js:707-712, app.js:765 | — |

## 5. Search

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W223 | Search page | "חיפוש", field "תחנה, ערוץ או מדינה" focused, results update 220ms after typing; 2+ characters needed | app.js:955, discover.js:238-263 | — |
| W224 | Recent searches | "חיפשתם לאחרונה" chips (last 10, saved 1.5s after typing) + "ניקוי החיפושים האחרונים" | discover.js:239-240, discover.js:255-256 | — |
| W225 | Search ideas | "רעיונות" chips: BBC, גלגלצ, Jazz, כאן, News, Radio Paradise, Classic, Kids, NASA, Lounge | discover.js:256 | — |
| W226 | Filter: type | Segmented הכול / רדיו / טלוויזיה | discover.js:243 | — |
| W227 | Filter: country | "כל המדינות" + current, visited, IL, US, GB, FR, DE | discover.js:244-245 | — |
| W228 | Filter: language (radio) | "כל השפות" + 24 languages | app.js:97, discover.js:246 | — |
| W229 | Filter: quality (radio) | כל איכות / 128 kbps ומעלה / 256 kbps ומעלה | discover.js:246 | — |
| W230 | Filter: TV category | "כל הקטגוריות" + 30 categories | app.js:96, discover.js:247 | — |
| W231 | Voice search | "חיפוש קולי" (he-IL speech recognition) fills the field | discover.js:248-249 | — |
| W232 | Pin search to home | "הצמדת החיפוש" makes the query a home row | discover.js:250 | — |
| W233 | Result: countries | Up to 6 matching countries with "N תחנות רדיו · M ערוצי טלוויזיה" (or "אין שידורים פתוחים") | app.js:1054-1062, app.js:1143-1144 | — |
| W234 | Result: "הכי מתאים" | Dictionary match first (e.g. כאן 11, גלגלצ) | app.js:1129-1131, app.js:1151 | — |
| W235 | Result: "אצלי בספרייה" | Matches among your favourites and custom stations | app.js:1147, app.js:1152 | — |
| W236 | Result: "רדיו" / "טלוויזיה" | Sections with counts, up to 60 cards each | app.js:1145, app.js:1153-1154 | — |
| W237 | Hebrew dictionary | 77 entries in data/catalog.json: 62 known stations/channels with Hebrew names and nicknames (e.g. "ערוץ 11"→כאן 11), 15 Hebrew→Latin query rewrites | search.js:57-73, aliases.js:1-16, data/catalog.json | — |
| W238 | Forgiving matching | Ignores quotes/geresh, hyphens, spaces, niqqud and final letters ("גלגלץ" = "גלגלצ") | search.js:6-13 | — |
| W239 | Hebrew sound matching | Hebrew query matches Latin names by consonant skeleton ("קול ברמה" ↔ "Kol Barama") | search.js:15-35, search.js:124 | — |
| W240 | Latin query rewrite | Hebrew spelling also searches its Latin form ("בי בי סי" → BBC) | search.js:91-95, app.js:1117 | — |
| W241 | "אולי התכוונתם ל…" | Typo-tolerant suggestions chips when nothing found | search.js:102-114, app.js:1159-1160 | — |
| W242 | No-results fallback | "לא מצאנו שידור בשם…" + "פופולרי בישראל" stations or a spelling tip | app.js:1157-1162 | — |
| W243 | Partial-failure notice | "חלק מהחיפוש לא הצליח…" when one source fails | app.js:1155 | — |
| W244 | Broad sources | Searches Israel's full station pool + current/filtered country pools + Radio Browser by name + the global TV index | app.js:1111-1140 | — |
| W245 | Duplicate merging & name repair | Same station from several entries shown once (others kept as alternates); garbled "????" names repaired or dropped | search.js:37-55, search.js:131-157, app.js:171-184 | — |
| W246 | Command palette | Ctrl/⌘+K page "לוח פקודות": ~40 named actions + favourites, countries, genres, TV categories and "חיפוש "<q>" בכל השידורים"; Enter runs the first | discover.js:265-285, discover.js:301-308, modes.js:214-216 | — |

## 6. Discover / browse

### Browse hub ("גלו")

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W247 | Browse page | Tile grid page "גלו", 3 tiles across on phones | app.js:1089-1106, plus.css:283-285 | — |
| W248 | Section "מבט מהיר" | מאזינים עכשיו (last 200 clicks), הכי מושמעות, חדשות במאגר (recently changed), איכות גבוהה, כל ערוצי הטלוויזיה | app.js:1092-1098 | — |
| W249 | Section "אצלי" | הספרייה שלי (N מועדפים), אוספים, היסטוריה, סטטיסטיקות (total time), הדרכון שלי (N מדינות) | library.js:344 | — |
| W250 | Section "לגלות" | מצב חקירה, מסע סביב העולם, נחשו את המדינה, נחשו את השפה, קרוב אליי, שעון עולמי, רולטת מדינות | discover.js:289 | — |
| W251 | Section "לפי מצב רוח" | 10 moods: רגוע, מיקוד, אנרגיה, מסיבה, נוסטלגיה, רומנטי, בוקר טוב, לילה טוב, אימון, נסיעה (each mixes 3 genres) | discover.js:8-9, discover.js:290 | — |
| W252 | Section "לפי עשור" | שנות ה־50, 60, 70, 80, 90, 2000, העשור הקודם | discover.js:10, discover.js:291 | — |
| W253 | Section "ז'אנרים של רדיו" | 46 genre tiles | app.js:95, app.js:1100 | — |
| W254 | Section "קטגוריות טלוויזיה" | 30 TV category tiles (חדשות, כללי, בידור, … נשים) | app.js:96, app.js:1101 | — |
| W255 | Section "לפי שפה" | 24 languages; list page has רדיו/טלוויזיה switch | app.js:1102 | — |
| W256 | Section "לפי פורמט שמע" | MP3, AAC, AAC+, OGG, FLAC | app.js:1103 | — |
| W257 | Section "לפי יבשת" | 6 continents with country count; opens picker filtered to that continent | app.js:1104 | — |

### Full list page ("לכל הרשימה" and every tile)

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W258 | List page | One page type for every list: name filter field "סינון לפי שם", tools row, card grid with infinite scroll (90 at a time) and server paging (100 per page) | app.js:957-970, app.js:996-1052 | — |
| W259 | Radio sort | הכי מושמעות / הכי אהובות / במגמת עלייה / איכות שמע / לפי א-ב / סדר אקראי (reloads from server) | app.js:185, app.js:1015 | — |
| W260 | TV sort | מומלצים תחילה / לפי א-ב / איכות תמונה / סדר אקראי | app.js:1016, app.js:244-250 | — |
| W261 | Group filter | TV: by category ("כל הקטגוריות"); radio: by region inside the country ("כל האזורים"); shown when 2–79 groups | app.js:1003, app.js:1017-1018 | — |
| W262 | Radio filter | כל התחנות / איכות גבוהה (≥192kbps) / עם לוגו / MP3 / AAC | app.js:1004-1006, app.js:1019 | — |
| W263 | TV filter | כל הערוצים / HD ומעלה (≥720p) / בלי הגבלת אזור / עם לוגו | app.js:1004-1005, app.js:1019 | — |
| W264 | View mode | כרטיסים / רשימה (dense rows) / גדול; remembered for all lists | app.js:1020, plus.css:109-113 | — |
| W265 | Random from list | "אקראי" plays a random live item from the filtered list | app.js:1021 | — |
| W266 | Save list as collection | "שמירה כאוסף" (first 300 items, name defaults to list title) | library.js:21 | — |
| W267 | Pin list to home | "הצמדה לדף הבית" / "מוצמד לדף הבית" (max 30 pins) | discover.js:16-19 | — |
| W268 | Item counter | "N פריטים" ("N+" when more pages exist) | app.js:1023 | — |
| W269 | Radio/TV variant switch | For language lists: רדיו / טלוויזיה segmented | app.js:1014, app.js:1102 | — |
| W270 | Edge fade on tool rows | Scrollable filter row fades at the edge where more is hidden | app.js:986-991, plus.css:267-268 | — |
| W271 | Empty / error states | "הרשימה הזו ריקה כרגע." / "אין ברשימה הזו תוצאה ל…" / load error + "לנסות שוב" | app.js:1027-1030 | — |

### Surprise, tour, games, explore

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W272 | Surprise menu | Sheet "במה להפתיע?" (W273–W280) | discover.js:156-166 | — |
| W273 | → Radio from anywhere | "רדיו מכל העולם" | discover.js:159 | — |
| W274 | → Random TV channel | "ערוץ טלוויזיה אקראי" (not geo-blocked) | discover.js:159, app.js:1252 | — |
| W275 | → Only this country | "רק מ<country>" | discover.js:160, app.js:1251 | — |
| W276 | → From favourites | "מהמועדפים שלי" ("אין עדיין מועדפים להגריל מהם" if none) | discover.js:160, app.js:1250 | — |
| W277 | → From pinned genres | "מהז'אנרים שהצמדתי" (only if a genre is pinned) | discover.js:161 | — |
| W278 | → Country roulette | Same as W55 | discover.js:162 | — |
| W279 | → Random country per continent | 6 items "מדינה אקראית ב<continent>": picks a country and plays a random station from it | discover.js:163 | — |
| W280 | → World tour | "מסע סביב העולם" | discover.js:164 | — |
| W281 | World tour | Every N seconds (default 45, 20–180) jumps to a random country with >8 stations and plays a random station; accent bar "הנחיתה הבאה בעוד N שניות" with "למדינה הבאה" and "עצירה" | index.html:66-69, discover.js:143-155 | — |
| W282 | Near me | "תחנות ברדיוס 150 ק"מ ממני" list from geolocation | discover.js:142 | — |
| W283 | Guess-the-country game | Plays a "תחנה מסתורית" (name/logo hidden); 4 flag options; score, personal best, round; "התחנה הבאה", "להוסיף למועדפים", "לדלג על התחנה"; reveal "נכון!/לא הפעם. זו <name>, <country>" | discover.js:168-195 | — |
| W284 | Guess-the-language game | Same with 4 language options; switch מדינה/שפה at top; separate best score | discover.js:170, discover.js:183 | — |
| W285 | Game stops playback on exit | Leaving the game page stops the mystery station | discover.js:182 | — |
| W286 | Explore mode | Full-screen globe with crosshair; after you stop turning, loads stations around the centre and plays the one under the crosshair; card shows its name/flag; ＋/− and "סיום"; exiting selects the country under the crosshair | index.html:81-89, discover.js:197-214, plus.css:132-144 | — |

### Home editor

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W287 | Home editor page | "עריכת דף הבית": switches for 9 row groups — שלי, המדינה שנבחרה, רשימות שהצמדתי, מדינות במעקב, מתאים לשעה הזו, מהעולם, עברית ותוכן יהודי, קטגוריות טלוויזיה, ז'אנרים של רדיו | discover.js:20, discover.js:31-37 | — |
| W288 | Reorder / remove pins | Pinned lists with ↑ ↓ ✕ | discover.js:38-43 | — |

## 7. Library

### Library page

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W289 | Library page | "הספרייה שלי" with 5 tabs: מועדפים, אוספים, היסטוריה, שהוספתי, מוסתרים, and a "חיפוש בספרייה" field | library.js:232-294 | — |
| W290 | Favourites list | Rows with art, name (alias), type · country · note; tap plays with favourites as queue; ⋯ per row; numbers 1–9 shown | library.js:227-231, library.js:251-261 | — |
| W291 | Pin favourite to top | 📌 toggles; pinned favourites listed first | library.js:252, library.js:256 | — |
| W292 | Manual reorder | ↑ / ↓ per favourite | library.js:254, library.js:256 | — |
| W293 | Sort favourites | "מיון…": לפי שם / לפי מדינה / רדיו ואז טלוויזיה (rewrites stored order) | library.js:239 | — |
| W294 | Multi-select | "בחירה מרובה" checkboxes, "נבחרו N"; then לאוסף / ייצוא / הסרה (with confirm) | library.js:240-241, library.js:259 | — |
| W295 | Export favourites | "ייצוא" format sheet | library.js:242 | — |
| W296 | Health check | "בדיקת תקינות": checks radio favourites against Radio Browser, updates moved URLs, dims dead; summary sheet (N תקינות / לא משדרות / כתובות עודכנו / כבר לא במאגר) | library.js:145-156, library.js:242 | — |
| W297 | Empty favourites | "אין עדיין מועדפים…" + "גלו תחנות" button | library.js:253 | — |
| W298 | Collections tab | Tiles per collection with item count; "אוסף חדש", "ייבוא קובץ", "ייבוא מכתובת" | library.js:244, library.js:262-266 | — |
| W299 | Inside a collection | "כל האוספים" back, "ניגון", "שינוי שם", "ייצוא", "שיתוף" (link/QR), "מחיקה" (confirm); ✕ removes an item | library.js:267-274 | — |
| W300 | History tab | Grouped by day ("היום", then weekday-date), time of play, ✕ deletes a single entry; tools "סטטיסטיקות", "דרכון"; empty state offers "הפתיעו אותי" | library.js:246, library.js:275-283 | — |
| W301 | "שהוספתי" tab | Custom stations with ✎ edit; "הוספת תחנה", "ייצוא" | library.js:245, library.js:284-286 | — |
| W302 | Hidden tab | Hidden items by name with "להחזיר" each | library.js:225-226, library.js:287-290 | — |

### Item action sheet (card ⋯ / right-click / now-player ⋯)

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W303 | Play | "ניגון" | app.js:880 | — |
| W304 | Favourite toggle | "הוספה למועדפים" / "הסרה מהמועדפים"; removal toast has "ביטול" (undo) | app.js:304-310, app.js:881 | — |
| W305 | Alternate sources (radio) | See W152 | fx.js:62 | — |
| W306 | Open in multi-view (TV) | See W217 | tvplus.js:219 | — |
| W307 | Add to collection | Sheet of collections (✓ toggles membership) + "אוסף חדש…" | library.js:12-18, library.js:20 | — |
| W308 | Full details | "פרטים מלאים" page (W314) | library.js:20 | — |
| W309 | Share link | "שיתוף קישור" | app.js:883 | — |
| W310 | Similar | "עוד <genre>" / "רדיו מ<country>" / TV category list | app.js:873-876, app.js:884 | — |
| W311 | Go to country | "מעבר אל <country>" closes pages and selects it | app.js:885 | — |
| W312 | Station website | "אתר התחנה" opens homepage (when known) | app.js:886 | — |
| W313 | Hide / delete | "הסתרה מהרשימות" with undo toast; for own stations "מחיקת התחנה שהוספתי" | app.js:315-319, app.js:887-888 | — |

### Details page

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W314 | Details page | Header art, name, flag/country, personal note | library.js:34-39 | — |
| W315 | Details actions | ניגון, למועדפים, לאוסף, הערה, שם משלי, הצבעה במאגר (radio), הצגה על הגלובוס (if coordinates) | library.js:40-45 | — |
| W316 | Personal note | Free text stored on the favourite (auto-favourites the item); shown in rows and tooltips | library.js:24-29, library.js:42, library.js:222 | — |
| W317 | Custom name (alias) | "שם משלי" replaces the displayed name everywhere | library.js:28, library.js:42 | — |
| W318 | Vote | Votes in Radio Browser ("ההצבעה נרשמה…" / once per 10 min) | library.js:43 | — |
| W319 | Show on globe | Closes pages and flies to the station's coordinates at 4× | library.js:44 | — |
| W320 | Facts list | סוג, מדינה, אזור, שפה, קטגוריה, תגיות, פורמט, קצב, איכות, הצבעות, האזנות ביממה, מגמה, מיקום, "האזנתם" (your time) | library.js:46-52 | — |
| W321 | Copy stream URL | "העתקת כתובת השידור" | library.js:54 | — |
| W322 | Open in external player | Downloads a one-line `.m3u` for VLC etc. | library.js:55 | — |
| W323 | Share | "שיתוף" link | library.js:56 | — |
| W324 | Share card image | 1080×1080 PNG "מאזינים עכשיו ל־<name>" shared as file or downloaded | library.js:62-74, library.js:56 | — |
| W325 | QR code | QR of the share link | library.js:32, library.js:58 | — |

### Own stations, import/export, transfer

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W326 | Add / edit own station | Form: name (≤60), https stream URL, logo URL, country (or none), רדיו/טלוויזיה; save plays it and adds to home row | library.js:297-323 | — |
| W327 | Test stream | "בדיקת השידור": m3u8 checked for #EXTM3U, audio checked for canplay within 10s | library.js:306-311 | — |
| W328 | Play from URL | "ניגון מכתובת": paste https URL, plays without saving (.m3u8 → TV) | library.js:324 | — |
| W329 | Export formats | M3U, PLS, CSV, OPML, full JSON backup | library.js:77-85 | — |
| W330 | Import file | JSON backup (merges favourites, custom, collections, pins, followed, settings) or M3U/M3U8/TXT → new collection (≤2,000) | library.js:86-107 | — |
| W331 | Import from URL | M3U link fetched and imported as collection | library.js:108-112 | — |
| W332 | Drag-and-drop import | Drop a file anywhere on the window | library.js:113-114 | — |
| W333 | Transfer to another device | Page with a link holding the whole library (gzip+base64 in `#import=`), share / copy buttons, QR when short enough (<2,400 chars) | library.js:116-137 | — |
| W334 | Share one collection | Same transfer link containing just that collection | library.js:270 | — |
| W335 | Import confirmation | Opening an import link asks "לייבא ספרייה עם N פריטים למכשיר הזה?" then merges | library.js:138-142 | — |
| W336 | Storage sheet | "אחסון במכשיר": library KB, cache MB, "ניקוי המטמון" | library.js:325-329 | — |

### Statistics, passport, achievements

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W337 | Listening tracker | Every 15s of playback adds time per item, country, genre/category, hour, day (keeps 300 items, 120 days) | library.js:159-172 | — |
| W338 | Stats page | "הסטטיסטיקות שלי": KPIs (total time, passport countries, stations & channels, streak days); empty message under 30s | library.js:186-189 | — |
| W339 | Top items | "הכי הרבה זמן" top 6 bars | library.js:191 | — |
| W340 | Top countries | "מדינות" top 6 with flags | library.js:192 | — |
| W341 | Top genres/categories | "ז'אנרים וקטגוריות" top 6 | library.js:193 | — |
| W342 | Hours of day | 24-column histogram "באילו שעות" | library.js:194 | — |
| W343 | Last 7 days | Bars per weekday | library.js:195-196 | — |
| W344 | Streak | Consecutive days with ≥1 min listening | library.js:175 | — |
| W345 | Achievements | 14 badges: האזנה ראשונה, שעה באוויר, עשר שעות, מאה שעות, תייר (5), גלובטרוטר (20), אזרח העולם (50), שש יבשות, ינשוף לילה, ציפור מוקדמת, שבוע רצוף, אספן (10 favs), מול המסך (1h TV), טעם רחב (8 genres) | library.js:176-182, library.js:197 | — |
| W346 | Achievement toast | "הישג חדש: <name>" with "לכל ההישגים" | library.js:184 | — |
| W347 | Passport page | "הדרכון שלי": stamp per country after 30s listening; per-continent progress bars "N/M"; grey/colour flag stamps; tap a stamp to go to that country | library.js:173, library.js:201-210 | — |
| W348 | Summary image | "סיכום כתמונה" 1080² PNG: total time, countries, items, streak, top 3 stations, top 3 countries | library.js:211-221 | — |
| W349 | Reset stats | "איפוס הסטטיסטיקות" (confirm) clears stats, passport, badges | library.js:198 | — |

## 8. Settings (page "הגדרות")

Defaults are in `app.js:101-103` and each module's `defaults({...})`. Order on the page: מראה, הגלובוס, ניגון, פתיחת האפליקציה, הספרייה שלי, מצבים ופרופילים, האפליקציה, ניקוי, קיצורי מקלדת.

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W350 | Theme | ערכת נושא: לילה כחול (default), שחור מלא, חצות סגול, יער, שקיעה, בהיר, לפי המכשיר (follows system light/dark live) | app.js:117, app.js:123, app.js:141, app.js:1185, plus.css:5-9 | — |
| W351 | Accent colour | 8 swatches amber (default), red, teal, violet, green, pink, orange, blue + free colour picker; text colour on accent auto-contrasted; darker variants in light theme | app.js:116, app.js:120, app.js:1186-1190, plus.css:10-19 | — |
| W352 | Accent per station | "צבע דגש לפי התחנה" (off) | app.js:1191 | — |
| W353 | Card size | גודל הכרטיסים: קטן / רגיל / גדול | app.js:1192, style.css:21-22 | — |
| W354 | Radio card shape | צורת כרטיסי הרדיו: ריבוע / עיגול | app.js:1193, plus.css:30-31 | — |
| W355 | Corners | פינות: מעוגלות / חדות | app.js:1194, plus.css:29 | — |
| W356 | Text size | גודל הטקסט: קטן / רגיל / גדול / ענק | app.js:1195, plus.css:32-34 | — |
| W357 | High contrast | ניגודיות גבוהה (off) | app.js:1196, plus.css:24-27 | — |
| W358 | Animations | אנימציות: לפי המכשיר / תמיד / בלי | app.js:24, app.js:1197, plus.css:28 | — |
| W359 | Globe view | תצוגה: גלובוס / מפה שטוחה | app.js:1200 | — |
| W360 | Globe skin | עיצוב: לילה / אוקיינוס / מונוכרום / ניאון / נייר | app.js:1201 | — |
| W361 | Country colouring | צביעת מדינות: רגילה / לפי מספר התחנות / מדינות שהאזנתי להן | app.js:1202 | — |
| W362 | Slow spin | סיבוב איטי (on) | app.js:1203 | — |
| W363 | Spin speed | מהירות הסיבוב: איטי / רגיל (default) / מהיר | app.js:1204 | — |
| W364 | Day/night | יום ולילה בזמן אמת (on) | app.js:1205 | — |
| W365 | Sun marker | סימון מיקום השמש (on) | app.js:1206 | — |
| W366 | Graticule | קווי אורך ורוחב (on) | app.js:1207 | — |
| W367 | Stars | שמי כוכבים (on) | app.js:1208 | — |
| W368 | Country labels | שמות מדינות בהתקרבות (on) | app.js:1209 | — |
| W369 | Station lights | אורות של תחנות (on) | app.js:1210 | — |
| W370 | Home country | מדינת הבית: בחירה / שינוי via picker (none by default) | app.js:1211 | — |
| W371 | Home→station arc | קשת מהבית אל התחנה (on) | app.js:1212 | — |
| W372 | Resume last station | להציג בפתיחה את התחנה האחרונה (off) | app.js:1215 | — |
| W373 | Skip dead radio | לדלג על תחנת רדיו שלא עולה (on) | app.js:1216 | — |
| W374 | Skip dead TV | לדלג על ערוץ טלוויזיה שלא עולה (off) | app.js:1217 | — |
| W375 | Hide geo-blocked | להסתיר ערוצים שמוגבלים לפי אזור (off) | app.js:1218 | — |
| W376 | TV logos | לוגואים לערוצי טלוויזיה (on; ~3.7MB once, refreshed weekly) | app.js:265-281, app.js:1219 | — |
| W377 | EQ & effects entry | אקולייזר ואפקטים: פעיל/כבוי → opens page | fx.js:220 | — |
| W378 | Tuning sound | צליל כיוונון במעבר תחנות (on) | fx.js:221 | — |
| W379 | Fade-in | כניסה הדרגתית (on) | fx.js:222 | — |
| W380 | Sleep fade | דעיכה לפני כיבוי (on) | fx.js:223 | — |
| W381 | Reconnect | חיבור מחדש אוטומטי (on) | fx.js:224 | — |
| W382 | Alternate source | מעבר למקור חלופי (on) | fx.js:225 | — |
| W383 | Per-station volume | לזכור עוצמה לכל תחנה (off) | fx.js:226 | — |
| W384 | Autoplay | להתחיל לנגן מיד בפתיחה (off) | fx.js:227 | — |
| W385 | Still listening | לשאול "עדיין מאזינים?": אף פעם (default) / אחרי שעתיים / אחרי 4 שעות | fx.js:228 | — |
| W386 | Background noise entry | רעש רקע מרגיע → sheet | fx.js:229 | — |
| W387 | TV auto-hide | להסתיר פקדים בזמן צפייה (on) | tvplus.js:221 | — |
| W388 | TV alternate | מקור חלופי לערוץ שלא עולה (on) | tvplus.js:222 | — |
| W389 | Keep screen on | לא לכבות את המסך בזמן צפייה (on) | tvplus.js:223 | — |
| W390 | Rotate in fullscreen | לסובב לרוחב במסך מלא (on) | tvplus.js:224 | — |
| W391 | Auto PiP | תמונה בתוך תמונה ביציאה מהלשונית (off) | tvplus.js:225 | — |
| W392 | Aspect ratio | יחס תמונה: התאמה למסך (default) / מילוי המסך / מתיחה | tvplus.js:226 | — |
| W393 | Start country | מדינת הפתיחה: האחרונה שבחרתי (default) / תמיד אותה מדינה (+ "להפוך את <current> לקבועה") | app.js:1223-1224 | — |
| W394 | Country panel | חלונית "על המדינה" (on) | discover.js:294 | — |
| W395 | Weather | מזג אוויר בבירה (on) | discover.js:295 | — |
| W396 | Hero photo | תמונת רקע של המדינה (on) | discover.js:296 | — |
| W397 | Today's picks | הבחירות של היום (on) | discover.js:297 | — |
| W398 | Home editor entry | עריכת דף הבית → page | discover.js:298 | — |
| W399 | Tour pace | קצב המסע סביב העולם: slider 20–180s step 5 (default 45) | discover.js:299 | — |
| W400 | Library group | ספרייה, הוספת תחנה או ערוץ, ניגון מכתובת, ייבוא, ייבוא פלייליסט מכתובת, ייצוא, העברה למכשיר אחר, בדיקת המועדפים, סטטיסטיקות/דרכון/הישגים, אחסון | library.js:331-343 | — |
| W401 | Modes group | פרופילים, מצב ילדים, קוד הורים, הסתרת קטגוריות טלוויזיה, חיסכון בנתונים, מצב מסך טלוויזיה, מצב נהיגה, מצב שעון לילה, שעון מעורר ותזכורות, חלון צף לנגן | modes.js:194-205 | — |
| W402 | App group | התקנה למסך הבית, רטט קל בלחיצות (off), ניעור להפתעה (off), טיפ יומי (on), מה חדש וכל היכולות, אודות ואבחון | modes.js:206-212 | — |
| W403 | Clear history | "מחיקת ההיסטוריה" with confirm | app.js:1230 | — |
| W404 | Restore all hidden | "להחזיר את כולם" | app.js:1231 | — |
| W405 | Reset settings | "איפוס" with confirm; favourites kept | app.js:1232 | — |
| W406 | Shortcut list in settings | "קיצורי מקלדת" list at the bottom | app.js:1234-1237 | — |

## 9. Modes & tools

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W407 | "עוד" sheet | 16 items: פרופילים, מצב נהיגה, מצב שעון לילה, שעון מעורר ותזכורות, מצב חקירה, מסע סביב העולם, משחק ניחושים, סטטיסטיקות ודרכון, אקולייזר, חלון צף לנגן, מצב ילדים, לוח פקודות, התקנה (when offered), מה חדש, הגדרות, אודות ואבחון | modes.js:129-137 | — |
| W408 | Profiles page | "מי מאזין?": ראשי + extra profiles with coloured initial avatar; tap switches (page reloads) | modes.js:78-90 | — |
| W409 | New profile | Name (≤20) + "זה פרופיל לילדים?"; kid profile starts in kids mode; 7 colours rotate | modes.js:80, modes.js:89 | — |
| W410 | Edit profile | שינוי שם, החלפת צבע, מחיקת הפרופיל (deletes its data, confirm) | modes.js:91-94 | — |
| W411 | Separate data per profile | Each profile has its own favourites, history, collections, settings, stats | app.js:15-17 | — |
| W412 | Ask "who's listening" at open | Switch "לשאול 'מי מאזין?' בכל פתיחה" (once per browser session) | modes.js:95-97, modes.js:223 | — |
| W413 | Kids mode | Home shows only favourites + TV kids/animation/family/education + radio children/kids; hides top icons, filter chips, tab bar, surprise menu, globe menu; "יציאה ממצב ילדים" button | modes.js:13-16, index.html:34, plus.css:70-71 | — |
| W414 | Parental gate | Leaving kids mode needs a math question (e.g. 7×8) or the 4-digit parent PIN | modes.js:8-12 | — |
| W415 | Parent PIN | Set / change / remove a 4-digit code | modes.js:198 | — |
| W416 | Hide TV categories | Sheet toggles any of 30 categories; hidden from rows, lists and search | modes.js:18-19, modes.js:199 | — |
| W417 | Data saver | Radio ≤128kbps, video ≤480p, no logos, no photos/weather, fewer globe lights | modes.js:200, app.js:188, app.js:266, app.js:524, discover.js:93 | — |
| W418 | TV-screen mode | Bigger type/cards and arrow-key spatial focus navigation (remote/keyboard) | modes.js:116-126, modes.js:201, plus.css:214-215 | — |
| W419 | Car mode | Full-screen: huge name, status, ⏮ ▶/⏸ ⏭, volume −/+ 10%, first 8 favourites as big buttons; play starts first favourite if idle | modes.js:29-40, plus.css:178-184 | — |
| W420 | Night clock mode | Big dim clock + date + what's playing; tap anywhere toggles play; text drifts to avoid burn-in; screen kept on | modes.js:41-48, plus.css:185-186 | — |
| W421 | Alarm clock | "שעון מעורר חדש": time (default 07:00), uses current station or first favourite, daily; on/off switch; delete. Works only while the app is open | modes.js:50-76 | — |
| W422 | Programme reminder | "תזכורת לתוכנית": time + text, one-off, plays current station if any | modes.js:68 | — |
| W423 | System notification | Alarm/reminder shows a browser notification if permission granted (asked when first alarm is set) | modes.js:58, modes.js:66 | — |
| W424 | Floating player window | Document Picture-in-Picture mini window (340×150) with name, ⏮ ▶ ⏭ (Chrome/Edge desktop only) | modes.js:102-114 | — |
| W425 | Haptics | Short vibration (8ms) on every button tap when enabled | modes.js:148 | — |
| W426 | Shake for surprise | Shaking the phone (>30 m/s², 4s cooldown) triggers "הפתיעו אותי"; asks motion permission on iOS | modes.js:149-152, modes.js:209 | — |
| W427 | Light/dark quick toggle | Command and `t` key switch between בהיר and לילה | modes.js:216-217 | — |
| W428 | Data-saver quick toggle | Command "חיסכון בנתונים" | modes.js:216 | — |

## 10. Keyboard

All shortcuts ignore keys while typing in a field and with Ctrl/Alt/Meta held (except Ctrl+K). Defined in `LG.keys`; shown in Settings and on the "קיצורי מקלדת" page.

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W429 | Space | Play / pause | app.js:1272 | — |
| W430 | N / P | Next / previous item | app.js:1273 | — |
| W431 | M | Mute toggle with toast | app.js:1274 | — |
| W432 | F | TV fullscreen | app.js:1275 | — |
| W433 | S | Surprise me | app.js:1276 | — |
| W434 | / | Search | app.js:1277 | — |
| W435 | C | Country picker | app.js:1278 | — |
| W436 | B | Browse | app.js:1279 | — |
| W437 | , | Settings | app.js:1280 | — |
| W438 | R | Country roulette | app.js:1281 | — |
| W439 | Esc | Back: exits mode → sheet → TV → full player → top page | app.js:1308 | — |
| W440 | ↑ / ↓ | Volume ±5% (when TV closed, not TV-screen mode, no page open) | fx.js:214-215 | — |
| W441 | E | Equaliser page | fx.js:216 | — |
| W442 | 1–9 | Play favourite #N (when TV not full) | fx.js:217 | — |
| W443 | ↑ / ↓, PgUp / PgDn in TV | Zap channels | tvplus.js:136-137 | — |
| W444 | 0–9 in TV | Type channel number | tvplus.js:138 | — |
| W445 | Backspace | Previous channel. Note: no TV-only condition, so it fires anywhere (outside fields) and replays the previous item, radio included | tvplus.js:139 | — |
| W446 | L / I / A in TV | Channel list / stream stats / cycle aspect ratio | tvplus.js:140-142 | — |
| W447 | Y | Library | library.js:345 | — |
| W448 | X | Toggle explore mode | discover.js:309 | — |
| W449 | G | Guessing game | discover.js:309 | — |
| W450 | Ctrl/⌘ + K | Command palette | discover.js:285 | — |
| W451 | ? | Keyboard shortcuts page | modes.js:217 | — |
| W452 | D / H | Car mode / night clock mode | modes.js:217 | — |
| W453 | T | Light/dark theme toggle | modes.js:217 | — |
| W454 | U | "More" sheet | modes.js:217 | — |
| W455 | Globe focused: arrows, + / = / −, Enter | Rotate (12°/zoom), zoom ×1.3, select the country at the centre | globe.js:224-233 | — |
| W456 | TV-screen mode arrows | Move focus spatially between buttons/cards | modes.js:117-126 | — |
| W457 | Palette Enter | Runs the first command | discover.js:283 | — |

## 11. URL & sharing

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W458 | `?c=<CC>` | Opens on that country (no fly animation) | app.js:1328, app.js:1331 | — |
| W459 | `?s=<stationuuid>` | Fetches the Radio Browser station, switches to its country and plays it | app.js:1332 | — |
| W460 | `?t=<tvg-id>&c=<CC>` | Finds the channel in that country's list and plays it | app.js:1333 | — |
| W461 | `?u=<https url>&n=<name>&k=tv\|radio` | Plays an arbitrary shared stream (radio is primed paused, TV starts) | app.js:1334 | — |
| W462 | `?view=<name>` | Opens a screen: search, browse, settings, countries, eq, library, stats, passport, add, palette, game, explore, home (editor), clock2 (world clock), car, clock, alarms, profiles, features, about, keys, more | app.js:1284, app.js:1336, fx.js:232, library.js:346, discover.js:310, modes.js:218 | — |
| W463 | `?do=surprise` / `?do=tour` | Starts a surprise / the world tour on open | discover.js:312 | — |
| W464 | `?filter=all\|radio\|tv` | Sets the home type filter | discover.js:312 | — |
| W465 | `#import=<z\|j…>` | Library transfer link (gzip or plain, base64url); asks before merging | library.js:117-142 | — |
| W466 | Clean address | Query is removed from the address bar right after it is read | app.js:1329, library.js:140 | — |
| W467 | Share links | Station → `?s=`, TV → `?t=&c=`, other → `?u=&n=&k=`; country → `?c=` | app.js:860-866, discover.js:98 | — |
| W468 | Share mechanism | Native share sheet; else copy to clipboard ("הקישור הועתק"); else show URL in toast | app.js:867-871 | — |
| W469 | Back button integration | Every page/sheet/player/mode owns a history entry; Android Back closes the top layer, never leaves the app | app.js:535-552 | — |

## 12. Remembered between visits

All in `localStorage`. Keys marked "per profile" become `lg.<profileId>.<key>` for non-main profiles (app.js:15-17). No IndexedDB is used.

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W470 | `lg.settings` (per profile) | Every setting incl. volume, list view, EQ bands/preset, noise, picture adjustments, mini size/corner, hidden groups/categories, PIN, tour pace, "show all rows" | app.js:104, app.js:119 | — |
| W471 | `lg.cc` | Last selected country (used when start = last) | app.js:107, app.js:504 | — |
| W472 | `lg.filter` | הכול/רדיו/טלוויזיה choice | app.js:108, app.js:1296 | — |
| W473 | `lg.favs` | Favourites in order, with alias, note, pin | app.js:109, app.js:307 | — |
| W474 | `lg.recent` | History, 120 items with timestamps | app.js:109, app.js:311-314 | — |
| W475 | `lg.custom` | Own stations | app.js:109 | — |
| W476 | `lg.hidden` + `lg.hiddenInfo` | Hidden item ids and their names | app.js:110, library.js:225-226 | — |
| W477 | `lg.visited` | Last 8 countries | app.js:110, app.js:505 | — |
| W478 | `lg.cols` | Collections | library.js:9-10 | — |
| W479 | `lg.pins` | Pinned lists (≤30) | discover.js:16-18 | — |
| W480 | `lg.followC` | Followed countries (≤12) | discover.js:77-78 | — |
| W481 | `lg.searches` | Last 10 searches | discover.js:239-240 | — |
| W482 | `lg.volFor` | Per-station volume | fx.js:89, fx.js:98 | — |
| W483 | `lg.stats` / `lg.badges` | Listening statistics and earned achievements | library.js:159, library.js:183 | — |
| W484 | `lg.best.country` / `lg.best.lang` | Game high scores | discover.js:170 | — |
| W485 | `lg.alarms` | Alarms and reminders | modes.js:51-52 | — |
| W486 | `lg.profiles`, `lg.profile`, `lg.askProfile` | Profile list, active profile, ask-at-open (shared, not per profile) | app.js:15, modes.js:79-82, modes.js:95 | — |
| W487 | `lg.onboarded` | Version last seen (drives onboarding and "updated" toast) | modes.js:184, modes.js:224-226 | — |
| W488 | `lg.geo` | Geocoded capital per country (shared) | discover.js:52, discover.js:58 | — |
| W489 | `lg-catalog` | Last good copy of data/catalog.json (dictionary + countries) for offline | aliases.js:10-13, countries.js:10-13 | — |
| W490 | Cache `live-globe-data` / `logos-v1` | TV logo map, refreshed after 7 days | app.js:268-277 | — |
| W491 | Session only: `lg.asked` | "Who's listening" asked once per browser session | modes.js:223 | — |
| W492 | Not remembered | Sleep timer, dead-stream marks, globe time shift, playing background noise, current queue | app.js:111, app.js:114, globe.js:16, fx.js:117 | — |

## 13. Offline & PWA

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W493 | Web app manifest | Name/short name "גלובוס חי", RTL Hebrew, standalone, any orientation, dark theme colour, 192/512/maskable icons | manifest.json:1-49 | — |
| W494 | App-icon shortcuts | הפתיעו אותי (`?do=surprise`), חיפוש (`?view=search`), הספרייה שלי (`?view=library`), טלוויזיה (`?filter=tv`) | manifest.json:30-71 | — |
| W495 | Service worker | Network-first app shell (4s timeout when a copy exists), vendor/fonts/png cache-first, streams and directories never cached | sw.js:1-28, app.js:1341 | — |
| W496 | Update prompt | "גרסה חדשה מוכנה" toast with "רענון" | modes.js:147 | — |
| W497 | Install | Install button uses the browser prompt; otherwise instructions (iPhone: Share → Add to Home Screen) | modes.js:145-146, modes.js:207 | — |
| W498 | Offline banner | Red banner "אין חיבור לאינטרנט…"; when back, toast "החיבור חזר" and rows reload | index.html:19, modes.js:143-144 | — |
| W499 | Offline catalog | Countries and dictionary load from the cached copy when offline | aliases.js:6-15 | — |

## 14. Other

| # | Feature | What it does (one line) | Where in code (file:line) | App |
|---|---|---|---|---|
| W500 | Onboarding | First visit (no favourites/history): "ברוכים הבאים", home country guessed from time zone (changeable), 14 taste chips pinned as home rows, "יאללה, מתחילים" / "לדלג" | modes.js:182-192, modes.js:224 | — |
| W501 | "Updated" toast | "גלובוס חי התעדכן לגרסה X" with "מה חדש?" | modes.js:225 | — |
| W502 | What's new page | "מה חדש בגרסה 3": all groups and items from features.json (11 groups) | features.json, modes.js:159-167 | — |
| W503 | Keyboard shortcuts page | "קיצורי מקלדת" list | modes.js:168 | — |
| W504 | About & diagnostics | Version, legal note, Radio Browser stats (stations, countries, languages, tags, clicks/24h), live checks of Radio Browser, iptv-org, Open-Meteo, Wikipedia with ms, source links, buttons מה חדש / קיצורי מקלדת / התקנה | modes.js:169-181 | — |
| W505 | Toasts | Plain (3.2s) or with action button (6.5s): undo, "לכל ההישגים", "רענון", "מה חדש?" | app.js:853-858 | — |
| W506 | Confirm sheets | Destructive actions ask first (red action + "ביטול") | app.js:847-852 | — |
| W507 | Text-input sheets | Names, minutes, PIN, URLs asked in a bottom-sheet form | app.js:838-846 | — |
| W508 | Accessibility | Background made inert under dialogs, ARIA roles/labels, focus outlines, skip link, reduced-motion respected | app.js:553-560, index.html:17, style.css:33, style.css:289-291 | — |
| W509 | Layout transitions | Pages slide/fade in, sheets rise | plus.css:64-66 | — |
| W510 | Real flag images | SVG flags from vendor/flags (emoji only on share images) | app.js:91 | — |
| W511 | Data: Radio Browser | Random mirror from server list; search, lastclick, lastchange, countrycodes, byuuid, click count, vote, stats; only https & non-broken | app.js:145-157, app.js:186-192 | — |
| W512 | Data: iptv-org | Country, category, language and index M3U playlists (30s timeout, cached per session) + logos.json | app.js:208-262, app.js:265-281 | — |
| W513 | Data: Open-Meteo | Capital geocoding and 3-day forecast | discover.js:53-65 | — |
| W514 | Data: Wikipedia (he) | Country summary, link and lead image | discover.js:66-71 | — |
| W515 | Data: local files | data/catalog.json (250 countries + 77 dictionary lines), countries-110m TopoJSON, features.json, hls.js loaded on demand, qrcode.js | index.html:213-217, sw.js:4-8 | — |
| W516 | Developer tools (not for users) | tools/live-check.html (app in phone frame with test buttons), tools/search-check.html (21 Hebrew search cases, 6 acceptance), tools/probe.html (raw Radio Browser query) | tools/live-check.html:1-43, tools/search-check.html:1-49, tools/probe.html:1-13 | — |


---

Total: 516 rows (W1–W516).
