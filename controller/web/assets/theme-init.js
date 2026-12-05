/* klob // Standard Design kit 2.0.0. Load in <head> without defer so the saved theme applies before first paint.
   The choice lives in a klob-theme cookie shared by klob.io sites, with localStorage as the fallback. */
(() => {
  let mode = null;
  try {
    mode = document.cookie.match(/(?:^|;\s*)klob-theme=(system|light|dark)(?:;|$)/)?.[1] ?? null;
    for (const key of ["klob-theme", "klob-design.theme", "klob-principles.theme", "klob.tokens.theme", "imperium-theme", "platonics-theme"]) {
      if (mode) break;
      mode = localStorage.getItem(key);
    }
  } catch {
    // CSS follows the system theme when browser storage is unavailable.
  }
  if (mode === "light" || mode === "dark") document.documentElement.dataset.theme = mode;
  else delete document.documentElement.dataset.theme;
})();
