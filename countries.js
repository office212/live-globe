/* גלובוס חי: נתוני המדינות נמצאים עכשיו ב־data/catalog.json, הקובץ המשותף לאתר ולאפליקציה לאנדרואיד.
   הקובץ הזה רק טוען אותו. כל שורה: a2, he, continent, en, lat, lng, timezone, borders, currency, phone, languages, capital */
(function () {
  // data/catalog.json is the one shared list of countries and stations: this site and the Android app both read it.
  // Loaded synchronously so the rest of the page sees the same globals it always did.
  if (!window.LG_CATALOG) {
    var url = new URL("data/catalog.json", (document.currentScript && document.currentScript.src) || location.href).href;
    // network first, like the rest of the site; the last good copy is kept for offline visits,
    // because a synchronous request does not go through the service worker
    var text = null;
    try { var x = new XMLHttpRequest(); x.open("GET", url, false); x.send(); if (x.status === 200) { JSON.parse(x.responseText); text = x.responseText; } } catch (e) {}
    try { if (text) localStorage.setItem("lg-catalog", text); else text = localStorage.getItem("lg-catalog"); } catch (e) {}
    try { window.LG_CATALOG = JSON.parse(text); } catch (e) { window.LG_CATALOG = { aliases: [], countries: {} }; }
  }
  window.COUNTRIES = window.LG_CATALOG.countries;
})();
