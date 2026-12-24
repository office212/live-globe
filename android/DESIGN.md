# The look of Live Globe, as the website does it

Read from `style.css`, `plus.css`, `app.js` and the live site at phone size (412 × 915) on 21.12.2026.
The Android app follows this; where it differs, it is to feel native, and the reason is written next to it.

## Palette (style.css `:root`)

| Token | Value | Where the site uses it |
|---|---|---|
| night | `#070A12` | page background, overlays, the full player fades into it, icon colour on the white play button |
| surface | `#0F1422` | radio bar (97%), tab bar (97%), cards in list mode on press, search field, settings rows, chips |
| raised | `#1A2133` | card art behind a logo, globe tool buttons (82%), segmented control (78%), sheets, top of the full player gradient |
| line | `#262F47` | every 1px border: bar top, chips, tags, fields, settings rows, info card |
| text | `#F2EFE8` | warm white, never pure white. Also the selected segment and the small play button |
| muted | `#8C93A6` | secondary lines, counts, section "see all", inactive tabs |
| accent | `#FFB547` | city-light amber: primary buttons, the big play button, the selected chip outline, kicker line, playing card outline, links |
| accent-ink | `#241500` | text and icons on amber |
| onair | `#FF4D4D` | "בשידור חי", the pulsing dot by the brand, the live badge on a playing card |

Card fallbacks are a two-stop gradient per name: `hsl(h 55% 30%) → hsl(h+40 60% 14%)` at 140°, with the initials in Karantina.

## Type

- **Karantina 700** for display only: the brand (30px), the country hero (76–120px, line-height .82), overlay titles (40px), the station in the full player (40–64px, .92), tile and spotlight titles (27–40px), clock and weather numbers (54px).
- **Heebo** for everything else: body 15–16px, card names 14px/500, subs 12–13px muted, row headings 19px/700, buttons 16px/700, chips and pills 14px/500, tab labels 12px.
- Line height 1.45 for body. Long names ellipsize on one line, or wrap to two in the player.

## Shape, borders, depth

- Radius **8** is the default: buttons, card art, fields, segmented control, settings rows, toasts. **12** for big cards (info card, spotlight). **14** for the full-player artwork. **16** for sheets (top corners). **999** for chips, pills, tags, the segmented track and round icon buttons.
- Borders are 1px `line`. Artwork has an inner 1px `rgba(255,255,255,.07)` ring. The playing card gets a 3px **accent** inner ring.
- Shadows only where something floats: full-player art `0 20px 60px rgba(0,0,0,.55)`, toasts and the mini TV `0 8–12px 30–40px rgba(0,0,0,.5–.7)`. Everything else is flat.
- No glass blur. "Glass" on the site is just colour at 78–97% over the night background.

## Spacing rhythm

Gutter 16px on phones. Rows 28px apart, heading to cards 8px, cards 12px apart. Buttons 46px tall, icon buttons 44px (38px on the globe), the radio bar 68px, the tab bar 56px. Everything sits on a 4px grid.

## Icons

24px line icons with a 2px stroke and round caps and joins (`app.js` `ICON`); play, pause, next and previous are solid. The app uses the same path data.

## Pieces

- **Top bar:** brand in Karantina 30 with the red on-air dot pulsing beside it; search and gear as bare 44px icon buttons. Background is a night-to-transparent gradient, so the globe shows through.
- **Globe tools:** a column of 38px round raised buttons at the inline end: zoom in, zoom out, locate, more.
- **Hero:** muted greeting, amber kicker with a flag ("עכשיו על הגלובוס"), the country in giant Karantina, a muted count line ("75 ערוצי טלוויזיה ו־173 תחנות רדיו בשידור חי"), then one amber primary button with a play icon and one ghost button (text at 14%).
- **Station card:** square art (8 radius), name 14/500, sub 12 muted with a small flag; badges (HQ, 1080p) top corner on night at 78%; red live badge with three bouncing bars when it plays.
- **List row (list mode):** 52px art, name over sub, 6px padding, 8 radius, surface on press.
- **Radio bar (mini player):** 68px, surface 97% with a 1px top line. 46px art (radius 6), name bold, status under it in red when live, muted otherwise. The play button is a **warm-white** 46px circle with a night icon (amber is kept for the big one), then next and a star.
- **Full player:** gradient from raised to night at 60%. Chevron down to close, "בשידור חי" in red centred at the top. Big art with a shadow, the name in Karantina, a muted line with flag and quality, tag pills, previous / big amber play (72px) / next, a volume slider in amber, then action pills (text at 10%, 40px, 999 radius).
- **Segmented control:** surface with a line border, radius 8, the selected segment raised with text in `text` and weight 500. On the top bar the segment track is 999 and the selected one is warm white with night text.
- **Settings:** a bordered list (radius 10) of rows on surface: title 500, help 13 muted, a 50×30 switch that turns amber.
- **Empty, loading, error:** muted text up to 50 characters a line, with an amber text button. Loading is a shimmering skeleton of cards, never a lone spinner on a page.
- **Tab bar on phones:** five icons with 12px labels, muted, the current one in text colour.

## Motion

Overlays fade in and rise 10px in 220ms ease-out; sheets rise 24px in 200ms. Cards scale to 1.05 on hover, buttons to .97 when pressed. The on-air dot pulses every 2.4s. Nothing bounces. Reduced motion turns all of it off.

## What the app does differently, and why

- The globe fills the screen instead of sitting in a square, so the top bar, hero and panels sit over it. They keep the site's colours and use the same night scrim to stay readable.
- The country opens in a bottom sheet over the globe rather than scrolling the page, so the globe stays in view. The globe slides up so the country stays visible above the sheet.
- Android back closes the top-most layer. Ripples replace hover.
- Country lists, list pages and the TV channel list can be read by category as well as in one list ("רשימה | קטגוריות", asked for by the owner). The website has the category only as a filter.
- The app has a page of open-source licences, drawn as the settings list. The website has no such page: its About page credits the country data and the settings icon, and the licence texts of what others made are in `vendor/`, `fonts/` and `data/`.
