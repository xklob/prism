/* klob // Standard Design kit 2.0.0. Theme picker: System, Light, Dark, in that order.
   Put theme-init.js in <head>, load this file with defer, and add <div data-theme-picker></div> where the picker goes. */
(() => {
  const root = document.documentElement;
  const key = "klob-theme";
  const shared = /(^|\.)klob\.io$/.test(location.hostname);
  const choices = [
    ["system", "System theme", '<rect x="3" y="4" width="18" height="13" rx="1"/><path d="M8 21h8m-4-4v4"/>'],
    ["light", "Light theme", '<circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M2 12h2m16 0h2M4.9 4.9l1.4 1.4m11.4 11.4 1.4 1.4m0-14.2-1.4 1.4M6.3 17.7l-1.4 1.4"/>'],
    ["dark", "Dark theme", '<path d="M20.5 14.5A8.7 8.7 0 0 1 9.5 3.5a8.8 8.8 0 1 0 11 11Z"/>'],
  ];

  function current() {
    return root.dataset.theme === "light" || root.dataset.theme === "dark" ? root.dataset.theme : "system";
  }

  function paint() {
    for (const button of document.querySelectorAll("[data-theme-choice]")) {
      button.setAttribute("aria-pressed", String(button.dataset.themeChoice === current()));
    }
  }

  function setTheme(choice, save = true) {
    if (choice === "light" || choice === "dark") root.dataset.theme = choice;
    else {
      choice = "system";
      delete root.dataset.theme;
    }
    paint();
    if (save) {
      try {
        localStorage.setItem(key, choice);
        if (shared) document.cookie = key + "=" + choice + "; Domain=klob.io; Path=/; Max-Age=31536000; SameSite=Lax; Secure";
      } catch {
        // The current page still uses the chosen theme.
      }
    }
    root.dispatchEvent(new CustomEvent("klob-theme", {detail: choice}));
  }

  for (const picker of document.querySelectorAll("[data-theme-picker]")) {
    picker.classList.add("sd-theme-picker");
    if (!picker.hasAttribute("role")) picker.setAttribute("role", "group");
    if (!picker.hasAttribute("aria-label")) picker.setAttribute("aria-label", "Theme");
    if (picker.childElementCount) continue;
    for (const [choice, label, icon] of choices) {
      const button = document.createElement("button");
      button.type = "button";
      button.dataset.themeChoice = choice;
      button.title = label;
      button.setAttribute("aria-label", label);
      button.innerHTML = '<svg viewBox="0 0 24 24" aria-hidden="true">' + icon + "</svg>";
      picker.append(button);
    }
  }

  document.addEventListener("click", event => {
    const button = event.target.closest?.("[data-theme-choice]");
    if (button) setTheme(button.dataset.themeChoice);
  });
  window.addEventListener("storage", event => {
    if (event.key === key) setTheme(event.newValue, false);
  });
  paint();
})();
