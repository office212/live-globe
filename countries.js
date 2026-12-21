/* גלובוס חי: נתוני המדינות נמצאים עכשיו ב־data/catalog.json, הקובץ המשותף לאתר ולאפליקציה לאנדרואיד.
   הקובץ הזה רק טוען אותו. כל שורה: a2, he, continent, en, lat, lng, timezone, borders, currency, phone, languages, capital */
(function () {
  // data/catalog.json is the one shared list of countries and stations: this site and the Android app both read it.
  // Loaded synchronously so the rest of the page sees the same globals it always did.
  if (!window.LG_CATALOG) {
    var url = new URL("data/catalog.json", (document.currentScript && document.currentScript.src) || location.href).href;
    try { var x = new XMLHttpRequest(); x.open("GET", url, false); x.send(); window.LG_CATALOG = JSON.parse(x.responseText); }
    catch (e) { window.LG_CATALOG = { aliases: [], countries: {} }; }
  }
  window.COUNTRIES = window.LG_CATALOG.countries;
})();
