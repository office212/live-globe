/* גלובוס חי: מילון הכינויים נמצא עכשיו ב־data/catalog.json (המפתח aliases), הקובץ המשותף לאתר ולאפליקציה לאנדרואיד.
   ההסבר איך מוסיפים שורה נמצא בראש הקובץ ההוא, במפתח _help. עריכה אחת שם מגיעה לשני הצדדים. */
(function () {
  // data/catalog.json is the one shared list of countries and stations: this site and the Android app both read it.
  // Loaded synchronously so the rest of the page sees the same globals it always did.
  if (!window.LG_CATALOG) {
    var url = new URL("data/catalog.json", (document.currentScript && document.currentScript.src) || location.href).href;
    try { var x = new XMLHttpRequest(); x.open("GET", url, false); x.send(); window.LG_CATALOG = JSON.parse(x.responseText); }
    catch (e) { window.LG_CATALOG = { aliases: [], countries: {} }; }
  }
  window.LG_ALIASES = window.LG_CATALOG.aliases;
})();
