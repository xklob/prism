/* klob // Standard Design kit 2.0.0. Include once with konami.css.
   Hidden easter egg. Keyboard: Up, Up, Down, Down, Left, Right, Left, Right, B, A. Escape exits.
   Touch: seven taps within three seconds on an element marked data-konami-taps (use the version label).
   Do not add a visible trigger or hint. The shared 404 page is the only place that shows the sequence. */
(() => {
  const root = document.documentElement;
  const code = ["arrowup", "arrowup", "arrowdown", "arrowdown", "arrowleft", "arrowright", "arrowleft", "arrowright", "b", "a"];
  const entered = [];
  const editors = 'input, textarea, select, [contenteditable]:not([contenteditable="false"]), [role="textbox"], [role="slider"], [role="menu"], [role="tablist"], [role="radiogroup"], [role="spinbutton"]';
  let taps = 0;
  let firstTap = 0;
  function setRainbow(enabled) {
    root.classList.toggle("psychedelic", enabled);
    for (const message of document.querySelectorAll("[data-konami-status]")) {
      message.textContent = enabled ? "Rainbow effect on. Press Escape to exit." : "Rainbow effect off.";
    }
  }
  function toggle() {
    entered.length = 0;
    taps = 0;
    setRainbow(!root.classList.contains("psychedelic"));
  }
  document.addEventListener("click", event => {
    if (root.classList.contains("psychedelic") && event.target.closest?.("[data-konami-exit]")) {
      entered.length = 0;
      taps = 0;
      setRainbow(false);
    }
  });
  // Taps use pointerup: iOS Safari does not send a click from plain text up to the document.
  document.addEventListener("pointerup", event => {
    if (event.isPrimary === false) return;
    if (!event.target.closest?.("[data-konami-taps]")) {
      taps = 0;
      return;
    }
    if (!taps || event.timeStamp - firstTap > 3000) {
      taps = 0;
      firstTap = event.timeStamp;
    }
    taps += 1;
    if (taps === 7) toggle();
  });
  document.addEventListener("keydown", event => {
    if (event.repeat) return;
    if (event.defaultPrevented || event.isComposing || event.altKey || event.ctrlKey || event.metaKey || event.shiftKey || document.querySelector('dialog[open], [aria-haspopup][aria-expanded="true"]')) {
      entered.length = 0;
      return;
    }
    if (event.key === "Escape") {
      entered.length = 0;
      if (root.classList.contains("psychedelic")) setRainbow(false);
      return;
    }
    if (event.target.closest?.(editors)) {
      entered.length = 0;
      return;
    }
    entered.push(event.key.toLowerCase());
    while (entered.length && !entered.every((key, index) => key === code[index])) entered.shift();
    if (entered.length >= 2 && event.key.startsWith("Arrow")) event.preventDefault();
    if (entered.length === code.length) toggle();
  });
  window.addEventListener("blur", () => { entered.length = 0; });
})();
