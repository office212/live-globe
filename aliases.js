/*
  מילון הכינויים בעברית של "גלובוס חי"
  =====================================
  הקובץ הזה מחבר בין השם שאנשים מקלידים בעברית לבין התחנה או הערוץ במאגרים
  (Radio Browser לרדיו, iptv-org לטלוויזיה), ששם השמות כתובים בדרך כלל באותיות לטיניות.

  יש שני סוגי שורות:

  1. תחנה או ערוץ מסוים (יש לשורה id):
     id    מזהה קצר וייחודי באנגלית.
     kind  'radio' או 'tv'.
     he    השם שיוצג באפליקציה.
     aka   עוד דרכים לכתוב את השם, בעברית ובאנגלית. אין צורך בגרשיים, מקפים או אותיות סופיות:
           החיפוש מתעלם מהם ממילא.
     url   (רדיו) ביטוי רגולרי שמזהה את כתובת השידור, באותיות קטנות, בלי https ובלי פרמטרים.
     name  (רדיו) ביטוי רגולרי לשם התחנה במאגר, באותיות קטנות ובלי סימני פיסוק. מספיק אחד מהשניים.
     ch    (טלוויזיה) מזהה הערוץ ב-iptv-org, החלק שלפני ה-@ בשדה tvg-id.
     cc    קוד המדינה. ברירת המחדל IL.
     stream (רדיו, לא חובה) כתובת שידור ישירה ב-https. משמשת רק כשבמאגר אין לתחנה רשומה שאפשר לנגן
           מאתר מאובטח, למשל כשהרשומה היחידה במאגר היא בכתובת http.
     כל הרשומות במאגר שמתאימות לאותה שורה נחשבות לאותה תחנה: הן מוצגות פעם אחת, בשם שב-he.
     לכן הביטוי צריך להיות מדויק: 'glglz_mp3$' ולא 'glglz', כדי לא לבלוע את "גלגלצ רוק".

  2. תרגום חיפוש (אין id, יש q):
     he, aka  מה שמקלידים בעברית.
     q        מה לחפש במקומו במאגרים.

  הסדר קובע: כשכמה שורות מתאימות באותה מידה, זו שמופיעה קודם תוצג קודם.
  אחרי שינוי כדאי להריץ את בדיקת החיפוש: tools/search-check.html
*/
window.LG_ALIASES = [
  /* ---------- רדיו בישראל ---------- */
  { id: 'glglz', kind: 'radio', he: 'גלגלצ', aka: ['גלגל"צ', 'גלגלץ', 'Galgalatz', 'Glglz', '91.8'], url: 'glglz_mp3$|/glz/glglz/', name: '^(glglz|galgalatz|galgalatz 91\\.8 fm|גלגלצ|גלגלצ glglz)$' },
  { id: 'galatz', kind: 'radio', he: 'גלי צה"ל', aka: ['גלצ', 'גל"צ', 'גלי צהל', 'Galei Zahal', 'Galei Tzahal', 'Galatz', 'GLZ'], url: '/glz_mp3$|/glz/glz/', name: '^(galei (zahal|tzahal)|galatz|גלצ|גלי צהל)$' },
  { id: 'kan-bet', kind: 'radio', he: 'כאן רשת ב\'', aka: ['כאן ב', 'רשת ב', 'כאן רשת בית', 'Kan Bet', 'Reshet Bet', 'Kan Reshet Bet'], url: 'kan_bet\\b|kan_reshet_bet', name: '^kan (reshet )?bet$' },
  { id: 'kan-gimel', kind: 'radio', he: 'כאן גימל', aka: ['כאן ג', 'רשת ג', 'רשת גימל', 'Kan Gimel', 'Reshet Gimel'], url: 'kan_gimm?el', name: '^kan gimm?el( כאן גימל)?$' },
  { id: 'kan-88', kind: 'radio', he: 'כאן 88', aka: ['88FM', '88 אף אם', 'Kan 88', '88'], url: 'kan_88\\b', name: '^(kan ?88|כאן 88|88 kahn)$' },
  { id: 'kan-tarbut', kind: 'radio', he: 'כאן תרבות', aka: ['רשת א', 'כאן רשת א', 'Kan Tarbut', 'Reshet Aleph'], url: 'kan_tarbut', name: '^kan tarbut$' },
  { id: 'kan-reka', kind: 'radio', he: 'כאן רק"ע', aka: ['רקע', 'רשת קליטת עלייה', 'Kan Reka', 'REKA'], url: 'kan_reka', name: '^(כאן רקע )?kan reka$' },
  { id: 'kan-musica', kind: 'radio', he: 'כאן קול המוזיקה', aka: ['קול המוזיקה', 'Kan Kol HaMusica', 'Kol Hamusica'], url: 'kan_kol_hamusica', name: '^kan kol hamusica' },
  { id: '103fm', kind: 'radio', he: '103FM', aka: ['רדיו 103', '103 אף אם', 'רדיו ללא הפסקה', 'ללא הפסקה', 'Radio 103FM', '103'], url: '/103fm/', name: '^(radio )?103 ?fm$' },
  { id: 'radios', kind: 'radio', he: 'רדיוס 100FM', aka: ['רדיוס', 'רדיו 100', '100FM', 'Radios 100FM', 'Radius'], url: 'radios_100fm/audio', name: '^radios 100fm רדיוס$' },
  { id: 'eco99', kind: 'radio', he: 'אקו 99FM', aka: ['אקו', 'אקו 99', 'ECO99', 'ECO 99FM', '99FM'], url: '99fm_aac', name: '^(אקו )?eco ?99 ?fm$' },
  { id: 'lev-hamedina', kind: 'radio', he: 'רדיו לב המדינה 91FM', aka: ['לב המדינה', '91FM', 'Radio Lev Hamedina'], url: 'lev_hamedina|lev91fm', name: '^(91 ?fm|radio lev hamedina)$' },
  { id: 'kol-barama', kind: 'radio', he: 'קול ברמה', aka: ['רדיו קול ברמה', 'Kol Barama', '92.1'], url: '/kol_barama$|/kol_barama/live_audio$', name: '^(קול ברמה( kol barama)?|kol barama)$',
    stream: 'https://cdn.cybercdn.live/Kol_Barama/Live_Audio/icecast.audio' }, // the database lists this station at an http address only (18.12.2026)
  { id: 'kol-chai', kind: 'radio', he: 'קול חי', aka: ['רדיו קול חי', 'Kol Chai', 'Kol Hai', '93FM'], url: '93fm\\.co\\.il/live-new$', name: '^(קול חי( kol chai)?|(radio )?kol chai)$' },
  { id: 'kol-chai-music', kind: 'radio', he: 'קול חי מיוזיק', aka: ['Kol Chai Music'], url: '93fm\\.co\\.il/livemusic$', name: '^(קול חי מיוזיק( kol chai music)?|kol chai music)$' },
  { id: 'jerusalem-101', kind: 'radio', he: 'רדיו ירושלים 101FM', aka: ['רדיו ירושלים', '101FM', 'Radio Jerusalem'], url: 'stream/101fm$', name: '^101 ?fm radio jerusalem$' },
  { id: 'tlv-102', kind: 'radio', he: 'רדיו תל אביב 102FM', aka: ['רדיו תל אביב', 'תל אביב 102', '102FM', 'Radio Tel Aviv'], url: '102fm_aac', name: '^(רדיו תל אביב 102 fm|תל אביב tel aviv 102fm)$' },
  { id: 'galei-israel', kind: 'radio', he: 'גלי ישראל 94FM', aka: ['גלי ישראל', 'רדיו גלי ישראל', '94FM', 'Galei Israel'], url: 'galei_israel', name: '^94 ?fm רדיו גלי ישראל$' },
  { id: 'haifa-1075', kind: 'radio', he: 'רדיו חיפה 107.5FM', aka: ['רדיו חיפה', '107.5', 'Radio Haifa'], url: '/radiohaifa$', name: '^radio haifa( רדיו חיפה)?$' },
  { id: 'kol-rega', kind: 'radio', he: 'רדיו קול רגע 96FM', aka: ['קול רגע', '96FM', 'Kol Rega'], url: 'kol_rega', name: '^kol rega\\b' },
  { id: 'darom-97', kind: 'radio', he: 'רדיו דרום 97FM', aka: ['רדיו דרום', '97FM', 'Radio Darom'], url: 'darom_97fm', name: '^radio darom\\b' },
  { id: 'darom-1015', kind: 'radio', he: 'רדיו דרום 101.5FM', aka: ['דרום 101.5', '101.5FM'], url: 'darom_1015fm' },
  { id: '90fm', kind: 'radio', he: 'רדיו 90FM אמצע הדרך', aka: ['90FM', 'רדיו 90', 'אמצע הדרך', 'Radio 90FM'], url: 'emtza_haderech|stream/90fm$', name: '^radio 90 ?fm$' },
  { id: 'tzafon-1045', kind: 'radio', he: 'רדיו צפון 104.5FM', aka: ['רדיו צפון', 'צפון נון סטופ', '104.5', 'Radio Tzafon'], url: 'stream/1045fm$', name: '^104\\.5 ?fm radio\\b' },
  { id: 'ashams', kind: 'radio', he: 'רדיו א-שמס', aka: ['אשמס', 'א שמס', 'רדיו אשמס', 'A-Shams', 'Ashams', 'الشمس'], url: '/ashams/', name: 'a shams$' },
  { id: 'hakatze', kind: 'radio', he: 'רדיו הקצה', aka: ['הקצה', 'KZRadio', 'Hakatze'], url: 'kzradio_live', name: '^(הקצה hakatze|kzradio)$' },
  { id: 'kol-hagalil', kind: 'radio', he: 'רדיו קול הגליל העליון', aka: ['קול הגליל העליון', 'קול הגליל', 'Kol Hagalil'], url: 'stream/galil$', name: '^radio kol hagalil' },
  { id: 'radius-nostalgia', kind: 'radio', he: 'רדיוס נוסטלגי 96.3FM', aka: ['רדיוס נוסטלגי', 'נוסטלגי', '96.3', 'Radios Nostalgia'], url: 'nostalgia_963fm', name: '^radios nostalgia 96\\.3' },

  /* ---------- טלוויזיה בישראל ---------- */
  { id: 'kan-11', kind: 'tv', he: 'כאן 11', aka: ['כאן', 'ערוץ 11', 'ערוץ 1', 'הערוץ הראשון', 'Kan 11', 'Kan11'], ch: 'Kan11.il' },
  { id: 'keshet-12', kind: 'tv', he: 'קשת 12', aka: ['ערוץ 12', 'קשת', 'חדשות 12', 'Keshet 12', 'Channel 12', 'mako'], ch: 'Keshet12.il' },
  { id: 'reshet-13', kind: 'tv', he: 'רשת 13', aka: ['ערוץ 13', 'רשת', 'חדשות 13', 'Reshet 13', 'Channel 13'], ch: 'Channel13.il' },
  { id: 'now-14', kind: 'tv', he: 'עכשיו 14', aka: ['ערוץ 14', 'עכשיו', 'Now 14', 'Channel 14'], ch: 'Now14.il' },
  { id: 'i24-he', kind: 'tv', he: 'i24NEWS בעברית', aka: ['i24', 'איי 24', 'i24NEWS', 'i24 news'], ch: 'i24NEWSHebrew.il' },
  { id: 'i24-fr', kind: 'tv', he: 'i24NEWS בצרפתית', aka: ['i24', 'i24NEWS French'], ch: 'i24NEWSFrench.il' },
  { id: 'i24-ar', kind: 'tv', he: 'i24NEWS בערבית', aka: ['i24', 'i24NEWS Arabic'], ch: 'i24NEWSArabic.il' },
  { id: 'yeladim', kind: 'tv', he: 'ערוץ הילדים', aka: ['הילדים', 'Arutz HaYeladim', 'ערוץ 6'], ch: 'ArutzHaYeladim.il' },
  { id: 'sport5', kind: 'tv', he: 'ספורט 5', aka: ['ספורט5', 'ערוץ הספורט', 'ערוץ 5', 'Sport 5', '5Sport'], ch: '5Sport.il' },
  { id: 'sport5-plus', kind: 'tv', he: 'ספורט 5+', aka: ['ספורט 5 פלוס', '5Plus', 'Sport 5 Plus'], ch: '5Plus.il' },
  { id: 'sport5-live', kind: 'tv', he: 'ספורט 5 לייב', aka: ['5Live', 'Sport 5 Live'], ch: '5Live.il' },
  { id: 'sport5-gold', kind: 'tv', he: 'ספורט 5 גולד', aka: ['5Gold', 'Sport 5 Gold'], ch: '5Gold.il' },
  { id: 'sport5-stars', kind: 'tv', he: 'ספורט 5 סטארס', aka: ['5Stars', 'Sport 5 Stars'], ch: '5Stars.il' },
  { id: 'sport5-max', kind: 'tv', he: 'ספורט 5 מקס', aka: ['5Max', 'Sport 5 Max'], ch: '5Max.il' },
  { id: 'sport5-4k', kind: 'tv', he: 'ספורט 5 4K', aka: ['5Sport 4K'], ch: '5Sport4K.il' },
  { id: 'one', kind: 'tv', he: 'ONE', aka: ['וואן', 'ערוץ וואן', 'ערוץ ONE'], ch: 'One.il' },
  { id: 'one2', kind: 'tv', he: 'ONE 2', aka: ['וואן 2'], ch: 'One2.il' },
  { id: 'knesset', kind: 'tv', he: 'ערוץ הכנסת', aka: ['כנסת', 'ערוץ 99', 'Knesset Channel'], ch: 'KnessetChannel.il' },
  { id: 'kan-edu', kind: 'tv', he: 'כאן חינוכית', aka: ['חינוכית', 'הטלוויזיה החינוכית', 'ערוץ 23', 'Kan Educational'], ch: 'KanEducational.il' },
  { id: 'makan-33', kind: 'tv', he: 'מכאן 33', aka: ['מכאן', 'ערוץ 33', 'Makan 33'], ch: 'Makan33.il' },
  { id: 'channel-9', kind: 'tv', he: 'ערוץ 9', aka: ['ישראל פלוס', 'Channel 9'], ch: 'Channel9.il' },
  { id: 'channel-24', kind: 'tv', he: 'ערוץ 24', aka: ['מוזיקה 24', 'Channel 24'], ch: 'Channel24.il' },
  { id: 'hidabroot', kind: 'tv', he: 'הידברות', aka: ['ערוץ הידברות', 'Hidabroot'], ch: 'Hidabroot.il' },
  { id: 'eretz', kind: 'tv', he: 'ארץ נהדרת', aka: ['Eretz Nehederet'], ch: 'EretzNehederet.il' },
  { id: 'kochavim', kind: 'tv', he: 'ערוץ הכוכבים', aka: ['Arutz HaKochavim'], ch: 'ArutzHaKochavim.il' },
  { id: 'teva', kind: 'tv', he: 'ערוץ הטבע', aka: ['Arutz HaTeva'], ch: 'ArutzHaTeva.il' },
  { id: 'junior', kind: 'tv', he: 'ג\'וניור', aka: ['גוניור', 'Junior'], ch: 'Junior.il' },
  { id: 'logi', kind: 'tv', he: 'לוגי', aka: ['Logi'], ch: 'Logi.il' },
  { id: 'yoyo', kind: 'tv', he: 'יויו', aka: ['Yoyo'], ch: 'Yoyo.il' },
  { id: 'yalduti', kind: 'tv', he: 'ילדותי', aka: ['Yalduti'], ch: 'Yalduti.il' },
  { id: 'comedy', kind: 'tv', he: 'ערוץ הקומדיה', aka: ['קומדיה', 'Comedy Channel'], ch: 'ComedyChannel.il' },
  { id: 'economy', kind: 'tv', he: 'ערוץ הכלכלה', aka: ['כלכלה', 'Economy Channel'], ch: 'EconomyChannel.il' },
  { id: 'savri', kind: 'tv', he: 'סברי מרנן', aka: ['Savri Maranan'], ch: 'SavriMaranan.il' },
  { id: 'kabbalah-tv', kind: 'tv', he: 'קבלה לעם', aka: ['ערוץ הקבלה', 'Kabbalah'], ch: 'KabbalahforthePeopleIsrael.il' },

  /* ---------- תרגום חיפוש: שמות בינלאומיים שמקלידים בעברית ---------- */
  { he: 'בי בי סי', aka: ['ביביסי', 'בי.בי.סי'], q: 'BBC' },
  { he: 'סי אן אן', aka: ['סיאןאן', 'סי.אן.אן'], q: 'CNN' },
  { he: 'אל ג\'זירה', aka: ['אלגזירה', 'אל גזירה', 'אלג\'זירה'], q: 'Al Jazeera' },
  { he: 'פראנס 24', aka: ['פרנס 24', 'צרפת 24'], q: 'France 24' },
  { he: 'סקיי ניוז', aka: ['סקיי', 'סקאי ניוז'], q: 'Sky News' },
  { he: 'יורוניוז', aka: ['יורו ניוז'], q: 'Euronews' },
  { he: 'דויטשה וולה', aka: ['דויטשה ולה', 'די וי'], q: 'DW' },
  { he: 'בלומברג', aka: [], q: 'Bloomberg' },
  { he: 'נאס"א', aka: ['נאסא'], q: 'NASA' },
  { he: 'פוקס ניוז', aka: ['פוקס'], q: 'Fox' },
  { he: 'רדיו פרדייז', aka: ['רדיו פרדיס'], q: 'Radio Paradise' },
  { he: 'קלאסיק אף אם', aka: ['קלאסיק'], q: 'Classic FM' },
  { he: 'אם טי וי', aka: ['אמטיוי'], q: 'MTV' },
  { he: 'נשיונל ג\'יאוגרפיק', aka: ['נשיונל גיאוגרפיק', 'נשיונל'], q: 'National Geographic' },
  { he: 'אר טי', aka: ['רוסיה היום'], q: 'RT' },
];
