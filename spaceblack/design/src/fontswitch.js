// Preview helper: ?f=Inter|Roboto|Manrope|Plex selects the typeface; shows it in the corner tag.
(function () {
  var names = { Inter: "Inter", Roboto: "Roboto", Manrope: "Manrope", Plex: "IBM Plex Sans" };
  var f = (new URLSearchParams(location.search).get("f")) || "Inter";
  if (!names[f]) f = "Inter";
  document.documentElement.style.setProperty("--font", '"SB ' + f + '"');
  var t = document.querySelector(".tag");
  if (t) t.textContent = "Typeface: " + names[f] + " · draft for type evaluation";
})();
